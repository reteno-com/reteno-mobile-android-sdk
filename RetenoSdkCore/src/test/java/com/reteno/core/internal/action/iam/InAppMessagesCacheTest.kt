package com.reteno.core.internal.action.iam

import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerInAppMessages
import com.reteno.core.data.local.model.iam.InAppMessageDb
import com.reteno.core.fixtures.FakeDatabaseTransactions
import com.reteno.core.fixtures.stubDelivery
import com.reteno.core.fixtures.stubInAppMessage
import com.reteno.core.fixtures.testDispatchers
import com.reteno.test.given
import com.reteno.test.runUnitTest
import com.reteno.test.then
import com.reteno.test.whenn
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifyOrder
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class InAppMessagesCacheTest {

    private class SutFixture(scope: TestScope) {
        val inAppDb = mockk<RetenoDatabaseManagerInAppMessages>(relaxed = true)
        val transactions = FakeDatabaseTransactions()
        val writes = mutableListOf<String>()
        val sut = InAppMessagesCache(inAppDb, transactions, scope.testDispatchers())

        fun recordWrites() {
            every { inAppDb.deleteAllInAppMessages() } answers { writes += "delete all ${transactionState()}" }
            every { inAppDb.deleteInAppMessages(any()) } answers { writes += "delete ${transactionState()}" }
            every { inAppDb.insertInAppMessages(any()) } answers { writes += "insert ${transactionState()}" }
        }

        private fun transactionState() = if (transactions.isOpen) "in transaction" else "outside transaction"
    }

    @Test
    fun `should not save deliveries when updating cached messages`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        val messages = listOf(
            stubInAppMessage(messageId = 1),
            stubInAppMessage(messageId = 2, delivery = stubDelivery())
        )

        whenn()
        fixture.sut.update(messages)

        then()
        val ordinaryOnly: (List<InAppMessageDb>) -> Boolean = { rows -> rows.map { it.messageId } == listOf(1L) }
        verifyOrder {
            fixture.inAppDb.deleteInAppMessages(match(ordinaryOnly))
            fixture.inAppDb.insertInAppMessages(match(ordinaryOnly))
        }
    }

    @Test
    fun `should replace every cached message in one transaction`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        fixture.recordWrites()

        whenn()
        fixture.sut.replaceAll(listOf(stubInAppMessage(messageId = 1)))

        then()
        assertEquals(listOf("delete all in transaction", "insert in transaction"), fixture.writes)
        assertEquals(listOf(IN_APP_MESSAGE_TABLE), fixture.transactions.tables)
    }

    @Test
    fun `should update cached messages in one transaction`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        fixture.recordWrites()

        whenn()
        fixture.sut.update(listOf(stubInAppMessage(messageId = 1)))

        then()
        assertEquals(listOf("delete in transaction", "insert in transaction"), fixture.writes)
        assertEquals(listOf(IN_APP_MESSAGE_TABLE), fixture.transactions.tables)
    }

    companion object {
        private const val IN_APP_MESSAGE_TABLE = "InAppMessage"
    }
}
