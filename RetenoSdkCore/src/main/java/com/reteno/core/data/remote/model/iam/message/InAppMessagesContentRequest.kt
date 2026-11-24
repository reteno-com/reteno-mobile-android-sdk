package com.reteno.core.data.remote.model.iam.message

import com.google.gson.annotations.SerializedName

data class InAppMessagesContentRequest(
    @SerializedName("messageInstanceIds")
    val messageInstanceIds: List<Long>? = null,
    @SerializedName("messages")
    val messages: List<InAppDeliveryContentRequest>? = null
)

data class InAppDeliveryContentRequest(
    @SerializedName("iid")
    val iid: String,
    @SerializedName("messageInstanceId")
    val messageInstanceId: Long
)
