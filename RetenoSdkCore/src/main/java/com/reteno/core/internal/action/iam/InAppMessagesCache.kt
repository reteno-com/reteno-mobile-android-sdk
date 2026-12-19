package com.reteno.core.internal.action.iam

import com.reteno.core.data.local.database.DatabaseTransactions
import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerInAppMessages
import com.reteno.core.data.local.database.schema.InAppMessageSchema
import com.reteno.core.data.local.mappers.toDB
import com.reteno.core.data.local.model.iam.InAppMessageDb
import com.reteno.core.data.remote.model.iam.message.InAppMessage
import com.reteno.core.internal.coroutine.RetenoDispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class InAppMessagesCache(
    private val inAppDb: RetenoDatabaseManagerInAppMessages,
    private val transactions: DatabaseTransactions,
    private val dispatchers: RetenoDispatchers
) {

    private val writes = Mutex()

    suspend fun load(): List<InAppMessageDb> = withContext(dispatchers.io) { inAppDb.getInAppMessages() }

    suspend fun replaceAll(messages: List<InAppMessage>) = writes.withLock {
        withContext(dispatchers.io) {
            transactions.transaction(InAppMessageSchema.TABLE_NAME) {
                inAppDb.deleteAllInAppMessages()
                inAppDb.insertInAppMessages(ordinaryRows(messages))
            }
        }
    }

    suspend fun update(messages: List<InAppMessage>) = writes.withLock {
        withContext(dispatchers.io) {
            val rows = ordinaryRows(messages)
            transactions.transaction(InAppMessageSchema.TABLE_NAME) {
                inAppDb.deleteInAppMessages(rows)
                inAppDb.insertInAppMessages(rows)
            }
        }
    }

    private fun ordinaryRows(messages: List<InAppMessage>): List<InAppMessageDb> =
        messages.filter { it.delivery == null }.map { it.toDB() }
}
