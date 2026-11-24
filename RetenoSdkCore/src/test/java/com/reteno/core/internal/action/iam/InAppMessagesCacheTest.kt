package com.reteno.core.internal.action.iam

import com.reteno.core.data.local.database.manager.RetenoDatabaseManagerInAppMessages
import com.reteno.core.data.local.model.iam.InAppMessageDb
import com.reteno.core.fixtures.stubDelivery
import com.reteno.core.fixtures.stubInAppMessage
import com.reteno.core.fixtures.testDispatchers
import com.reteno.test.given
import com.reteno.test.runUnitTest
import com.reteno.test.then
import com.reteno.test.whenn
import io.mockk.mockk
import io.mockk.verifyOrder
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.Test

internal class InAppMessagesCacheTest {

    private class SutFixture(scope: TestScope) {
        val inAppDb = mockk<RetenoDatabaseManagerInAppMessages>(relaxed = true)
        val sut = InAppMessagesCache(inAppDb, scope.testDispatchers())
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
}
