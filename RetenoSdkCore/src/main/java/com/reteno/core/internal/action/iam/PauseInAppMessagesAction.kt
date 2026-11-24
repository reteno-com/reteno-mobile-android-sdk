package com.reteno.core.internal.action.iam

import com.reteno.core.data.remote.model.iam.message.InAppMessage
import com.reteno.core.internal.action.trace.ActionRunner
import com.reteno.core.internal.action.trace.ActionTrace
import com.reteno.core.internal.iam.InAppMessagesState

internal interface PauseInAppMessages {
    suspend operator fun invoke(paused: Boolean): Result<Unit>
}

internal class PauseInAppMessagesAction(
    private val state: InAppMessagesState,
    private val display: InAppDisplay,
    private val authorizeDelivery: AuthorizeInAppDelivery,
    private val runner: ActionRunner
) : PauseInAppMessages {

    override suspend operator fun invoke(paused: Boolean): Result<Unit> = runner("PauseInAppMessages") {
        args("paused" to paused)
        val postponed = step<InAppMessage?>(
            "apply pause to in-app state",
            detail = { if (it == null) "nothing postponed to show" else "show postponed ${it.messageId}" }
        ) {
            state.setPaused(paused)
        }
        if (postponed != null) {
            showPostponed(postponed)
        }
    }

    private suspend fun ActionTrace.showPostponed(message: InAppMessage) {
        val delivery = message.delivery
        if (delivery != null) {
            val allowed = authorizeDelivery(message, delivery).getOrDefault(false)
            if (!allowed) return
        }
        step("pass postponed in-app message to display") {
            display.show(message)
        }
    }
}
