package com.reteno.core.data.remote.model.iam.message

import com.google.gson.JsonObject
import com.reteno.core.data.remote.model.iam.displayrules.DisplayRules

data class InAppMessage(
    val messageId: Long,
    val messageInstanceId: Long,
    val displayRulesJson: JsonObject,
    val displayRules: DisplayRules,
    var content: InAppMessageContent? = null,
    var lastShowTime: Long? = null,
    var showCount: Long = 0,
    val delivery: InAppDelivery? = null,
    val priority: Int = DEFAULT_IN_APP_PRIORITY
)

data class InAppDelivery(
    val iid: String,
    val expiresAt: Long
)

internal const val DEFAULT_IN_APP_PRIORITY = 10
