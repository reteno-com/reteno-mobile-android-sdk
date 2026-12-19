package com.reteno.core.internal.action.iam

import com.reteno.core.data.remote.api.ApiContract
import com.reteno.core.data.remote.api.HttpMethod
import com.reteno.core.data.remote.mapper.fromJson
import com.reteno.core.data.remote.mapper.toJson
import com.reteno.core.data.remote.model.iam.message.InAppDelivery
import com.reteno.core.data.remote.model.iam.message.InAppDeliveryContentRequest
import com.reteno.core.data.remote.model.iam.message.InAppMessage
import com.reteno.core.data.remote.model.iam.message.InAppMessageContent
import com.reteno.core.data.remote.model.iam.message.InAppMessagesContentRequest
import com.reteno.core.data.remote.model.iam.message.InAppMessagesContentResponse
import com.reteno.core.internal.action.trace.ActionRunner
import com.reteno.core.internal.action.trace.ActionTrace
import com.reteno.core.internal.iam.InAppMessagesState
import com.reteno.core.internal.network.ApiResult
import com.reteno.core.internal.network.SuspendApiClient

internal interface AuthorizeInAppDelivery {
    suspend operator fun invoke(message: InAppMessage, delivery: InAppDelivery): Result<Boolean>
}

internal class AuthorizeInAppDeliveryAction(
    private val api: SuspendApiClient,
    private val state: InAppMessagesState,
    private val clock: () -> Long,
    private val runner: ActionRunner
) : AuthorizeInAppDelivery {

    override suspend operator fun invoke(
        message: InAppMessage,
        delivery: InAppDelivery
    ): Result<Boolean> = runner("AuthorizeInAppDelivery") {
        args("messageId" to message.messageId)
        authorize(message, delivery)
    }

    private suspend fun ActionTrace.authorize(message: InAppMessage, delivery: InAppDelivery): Boolean {
        val usable = step<Boolean>(
            "check delivery is unused and unexpired in in-app state",
            detail = { if (it) "usable" else "used or expired" }
        ) {
            !state.isDeliveryRetired(delivery.iid) && clock() < delivery.expiresAt
        }
        if (!usable) return false
        val request = InAppMessagesContentRequest(
            messages = listOf(InAppDeliveryContentRequest(delivery.iid, message.messageInstanceId))
        )
        val response = step("load delivery content from server") {
            api.request(HttpMethod.POST, ApiContract.InAppMessages.GetInAppMessagesContent, request.toJson())
        }
        if (response is ApiResult.Failure) {
            if (response.statusCode == HTTP_NOT_FOUND) {
                step("retire delivery the server no longer offers in in-app state") {
                    state.retireDelivery(delivery.iid)
                }
            }
            return false
        }
        val body = (response as ApiResult.Success).body
        val content = step<InAppMessageContent?>(
            "read delivery content from server response",
            detail = { if (it == null) "no content for this delivery" else "content found" }
        ) {
            body.fromJson<InAppMessagesContentResponse>().contents.firstOrNull {
                it.iid == delivery.iid && it.messageInstanceId == message.messageInstanceId
            }
        } ?: return false
        message.content = content
        return true
    }
}

private const val HTTP_NOT_FOUND = 404
