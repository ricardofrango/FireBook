package com.ricardofrango.firebook.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.request.get
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertNull

class ApiCallsTest {
    @Test
    fun sendOrNull_treatsAnErrorAsNoConnection() = runTest {
        // What Ktor throws on the web when a fetch fails: an Error, not an Exception
        val client = HttpClient(MockEngine { throw Error("Fail to fetch") })

        assertNull(sendOrNull { client.get("http://api.test/extinguishers/e1") })
    }
}
