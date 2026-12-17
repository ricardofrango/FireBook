package com.ricardofrango.firebook.network

import com.ricardofrango.firebook.auth.InMemoryTokenStorage
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.config.Environment
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * A sleeping stg server (Railway serverless) answers its first request with a 502 or 503 while it wakes. Reads are
 * tried again; writes never, so a change is not applied twice.
 */
class ColdStartRetryTest {

    private val requests = mutableListOf<HttpMethod>()
    private var replies = mutableListOf<HttpStatusCode>()
    private var offline = false

    private val client = createHttpClient(
        AppConfig(Environment.DEV, "http://api.test"),
        SessionStore(InMemoryTokenStorage()),
        AppSession("app-session-1"),
        MockEngine { request ->
            requests += request.method
            if (offline) throw IOException("no connection")
            respond("{}", replies.removeFirstOrNull() ?: HttpStatusCode.OK)
        },
        coldStartRetryDelayMs = 1,
    )

    @Test
    fun aRead_isTriedAgain_whileTheServerWakes() = runTest {
        replies = mutableListOf(HttpStatusCode.BadGateway, HttpStatusCode.ServiceUnavailable)

        val response = client.get("installations")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(3, requests.size)
    }

    @Test
    fun aRead_givesUpAfterThreeMoreTries() = runTest {
        replies = MutableList(10) { HttpStatusCode.BadGateway }

        val response = client.get("installations")

        assertEquals(HttpStatusCode.BadGateway, response.status)
        assertEquals(4, requests.size)
    }

    @Test
    fun aWrite_isNeverTriedAgain() = runTest {
        replies = mutableListOf(HttpStatusCode.BadGateway, HttpStatusCode.ServiceUnavailable)

        assertEquals(HttpStatusCode.BadGateway, client.post("visits/v1/submit").status)
        assertEquals(HttpStatusCode.ServiceUnavailable, client.put("visits/v1/extinguishers/e1").status)

        assertEquals(listOf(HttpMethod.Post, HttpMethod.Put), requests)
    }

    @Test
    fun otherServerErrors_areNotTriedAgain() = runTest {
        replies = mutableListOf(HttpStatusCode.InternalServerError)

        assertEquals(HttpStatusCode.InternalServerError, client.get("installations").status)
        assertEquals(1, requests.size)
    }

    @Test
    fun noConnection_failsAtOnce_soTheOfflineDataShowsWithoutWaiting() = runTest {
        offline = true

        assertFailsWith<IOException> { client.get("installations") }
        assertEquals(1, requests.size)
    }
}
