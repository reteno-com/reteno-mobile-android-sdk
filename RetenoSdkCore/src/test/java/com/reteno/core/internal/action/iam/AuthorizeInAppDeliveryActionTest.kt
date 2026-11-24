package com.reteno.core.internal.action.iam

import com.google.gson.JsonParser
import com.reteno.core.data.remote.api.ApiContract
import com.reteno.core.data.remote.api.HttpMethod
import com.reteno.core.fixtures.FakeRestClient
import com.reteno.core.fixtures.SentRequest
import com.reteno.core.fixtures.TestActionRunner
import com.reteno.core.fixtures.api
import com.reteno.core.fixtures.stubDelivery
import com.reteno.core.fixtures.stubInAppMessage
import com.reteno.core.fixtures.testDispatchers
import com.reteno.core.internal.iam.InAppMessagesStateImpl
import com.reteno.test.given
import com.reteno.test.runUnitTest
import com.reteno.test.then
import com.reteno.test.whenn
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

internal class AuthorizeInAppDeliveryActionTest {

    private class SutFixture(scope: TestScope) {
        val rest = FakeRestClient()
        val state = InAppMessagesStateImpl()
        val traced = TestActionRunner(scope)
        var now = NOW
        val delivery = stubDelivery(iid = DELIVERY_IID, expiresAt = EXPIRES_AT)
        val message = stubInAppMessage(messageId = 5, content = null, delivery = delivery).copy(messageInstanceId = 15)
        val sut = AuthorizeInAppDeliveryAction(
            api = rest.api(scope.testDispatchers()),
            state = state,
            clock = { now },
            runner = traced.runner
        )

        suspend fun authorize() = sut(message, delivery)
    }

    @Test
    fun `should ask server for content of the delivery by its iid and message instance`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        fixture.rest.succeedWith(CONTENT_JSON)

        whenn()
        fixture.authorize()

        then()
        val expected = SentRequest(
            method = HttpMethod.POST,
            contract = ApiContract.InAppMessages.GetInAppMessagesContent,
            body = """{"messages":[{"iid":"$DELIVERY_IID","messageInstanceId":15}]}"""
        )
        assertEquals(listOf(expected), fixture.rest.requests)
    }

    @Test
    fun `should attach content of the delivery with its personalisation`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        fixture.rest.succeedWith(CONTENT_JSON)

        whenn()
        val authorized = fixture.authorize().getOrThrow()

        then()
        assertTrue(authorized)
        assertEquals(JsonParser.parseString("""{"order":"order-1"}"""), fixture.message.content?.personalisation)
    }

    @Test
    fun `should not ask server for content of a delivery already used`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        fixture.state.retireDelivery(DELIVERY_IID)

        whenn()
        val authorized = fixture.authorize().getOrThrow()

        then()
        assertFalse(authorized)
        assertTrue(fixture.rest.requests.isEmpty())
    }

    @Test
    fun `should not ask server for content of an expired delivery`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        fixture.now = EXPIRES_AT

        whenn()
        val authorized = fixture.authorize().getOrThrow()

        then()
        assertFalse(authorized)
        assertTrue(fixture.rest.requests.isEmpty())
    }

    @Test
    fun `should retire delivery the server no longer offers`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        fixture.rest.failWith(404)

        whenn()
        val authorized = fixture.authorize().getOrThrow()

        then()
        assertFalse(authorized)
        assertTrue(fixture.state.isDeliveryRetired(DELIVERY_IID))
    }

    @Test
    fun `should keep delivery for a later try when server cannot be reached`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        fixture.rest.failOffline()

        whenn()
        val authorized = fixture.authorize().getOrThrow()

        then()
        assertFalse(authorized)
        assertFalse(fixture.state.isDeliveryRetired(DELIVERY_IID))
    }

    @Test
    fun `should keep delivery for a later try when server fails`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        fixture.rest.failWith(500)

        whenn()
        val authorized = fixture.authorize().getOrThrow()

        then()
        assertFalse(authorized)
        assertFalse(fixture.state.isDeliveryRetired(DELIVERY_IID))
    }

    @Test
    fun `should ignore content of another delivery or message instance`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        fixture.rest.succeedWith(
            """{"contents":[""" +
                """{"iid":"other","messageInstanceId":15,"layoutType":"FULL","model":{}},""" +
                """{"iid":"$DELIVERY_IID","messageInstanceId":16,"layoutType":"FULL","model":{}}]}"""
        )

        whenn()
        val authorized = fixture.authorize().getOrThrow()

        then()
        assertFalse(authorized)
        assertNull(fixture.message.content)
    }

    @Test
    fun `should fail when content response cannot be read`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        fixture.rest.succeedWith("{not json")

        whenn()
        val result = fixture.authorize()

        then()
        assertTrue(result.isFailure)
        assertNull(fixture.message.content)
    }

    @Test
    fun `should not trace delivery iid or personalisation`() = runUnitTest {
        given()
        val fixture = SutFixture(this)
        fixture.rest.succeedWith(CONTENT_JSON)

        whenn()
        fixture.authorize()

        then()
        assertTrue(fixture.traced.sink.lines.none { it.contains(DELIVERY_IID) || it.contains("order-1") })
    }

    private companion object {
        const val DELIVERY_IID = "11111111-1111-4111-8111-111111111111"
        const val NOW = 1_000L
        const val EXPIRES_AT = 2_000L
        const val CONTENT_JSON = """{"contents":[{"iid":"$DELIVERY_IID","messageInstanceId":15,""" +
            """"layoutType":"FULL","model":{},"personalisation":{"order":"order-1"}}]}"""
    }
}
