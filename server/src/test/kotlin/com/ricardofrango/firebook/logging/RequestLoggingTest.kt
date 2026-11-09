package com.ricardofrango.firebook.logging

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.AppenderBase
import com.ricardofrango.firebook.api.ApiHeaders
import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.auth.api.RefreshRequest
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.module
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.testing.*
import org.slf4j.LoggerFactory
import kotlin.test.*

class RequestLoggingTest {

    /** A request log line: its message and its fields, copied when it was written. */
    private data class Line(val level: Level, val message: String, val fields: Map<String, String>)

    private val lines = mutableListOf<Line>()
    private val requestLogger = LoggerFactory.getLogger("com.ricardofrango.firebook.RequestLog") as Logger
    private val appender = object : AppenderBase<ILoggingEvent>() {
        override fun append(event: ILoggingEvent) {
            synchronized(lines) { lines += Line(event.level, event.formattedMessage, event.mdcPropertyMap.toMap()) }
        }
    }

    @BeforeTest
    fun startCapture() {
        appender.start()
        requestLogger.addAppender(appender)
    }

    @AfterTest
    fun stopCapture() {
        requestLogger.detachAppender(appender)
        appender.stop()
    }

    private fun loggingTest(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        environment {
            config = TestDatabase.newServerConfig(
                extra = arrayOf(
                    "firebook.auth.bootstrapAdmin.email" to ADMIN_EMAIL,
                    "firebook.auth.bootstrapAdmin.password" to ADMIN_PASSWORD,
                ),
            )
        }
        application { module() }
        startApplication()
        block(createClient { install(ContentNegotiation) { json() } })
    }

    private suspend fun HttpClient.login(password: String = ADMIN_PASSWORD) = post("/auth/login") {
        header(ApiHeaders.APP_SESSION_ID, APP_SESSION)
        contentType(ContentType.Application.Json)
        setBody(LoginRequest(ADMIN_EMAIL, password))
    }

    private fun line(path: String, index: Int = 0) = synchronized(lines) { lines.filter { it.fields["path"] == path } }[index]

    @Test
    fun signedInRequests_logUserSessionAndAppSession() = loggingTest { client ->
        val auth = client.login().body<AuthResponse>()
        val me = client.get("/auth/me") {
            header(ApiHeaders.APP_SESSION_ID, APP_SESSION)
            bearerAuth(auth.accessToken)
        }
        assertEquals(HttpStatusCode.OK, me.status)

        val login = line("/auth/login")
        val meLine = line("/auth/me")
        assertEquals(auth.user.id, login.fields["userId"])
        assertEquals(APP_SESSION, login.fields["appSessionId"])
        assertEquals("POST", login.fields["method"])
        assertEquals("200", login.fields["status"])
        assertNotNull(login.fields["durationMs"]?.toLongOrNull())
        // The login opens the session that the next request uses
        assertNotNull(login.fields["sessionId"])
        assertEquals(login.fields["sessionId"], meLine.fields["sessionId"])
        assertEquals(auth.user.id, meLine.fields["userId"])
        assertEquals(APP_SESSION, meLine.fields["appSessionId"])
        assertEquals("GET /auth/me 200 ${meLine.fields["durationMs"]} ms", meLine.message)
        assertEquals(Level.INFO, meLine.level)
    }

    @Test
    fun refresh_logsTheSessionItContinues() = loggingTest { client ->
        val auth = client.login().body<AuthResponse>()
        client.post("/auth/refresh") {
            contentType(ContentType.Application.Json)
            setBody(RefreshRequest(auth.refreshToken))
        }

        assertEquals(line("/auth/login").fields["sessionId"], line("/auth/refresh").fields["sessionId"])
        assertEquals(auth.user.id, line("/auth/refresh").fields["userId"])
    }

    @Test
    fun failedLogin_hasNoUserOrSession() = loggingTest { client ->
        client.login(password = "wrong-password-123")

        val login = line("/auth/login")
        assertEquals("401", login.fields["status"])
        assertNull(login.fields["userId"])
        assertNull(login.fields["sessionId"])
        assertEquals(APP_SESSION, login.fields["appSessionId"])
    }

    @Test
    fun everyResponse_hasTheLoggedRequestId() = loggingTest { client ->
        val first = client.get("/health")
        val second = client.get("/health")

        val firstId = first.headers[ApiHeaders.REQUEST_ID]
        assertNotNull(firstId)
        assertNotEquals(firstId, second.headers[ApiHeaders.REQUEST_ID])
        assertEquals(firstId, line("/health", 0).fields["requestId"])
        assertEquals(second.headers[ApiHeaders.REQUEST_ID], line("/health", 1).fields["requestId"])
    }

    @Test
    fun appSessionId_thatIsNotAUuid_isNotLogged() = loggingTest { client ->
        client.get("/health") { header(ApiHeaders.APP_SESSION_ID, "not-a-uuid status=200 userId=someone") }

        assertNull(line("/health").fields["appSessionId"])
    }

    @Test
    fun logs_neverContainTokensOrPasswords() = loggingTest { client ->
        val auth = client.login().body<AuthResponse>()
        client.get("/auth/me?token=${auth.accessToken}") { bearerAuth(auth.accessToken) }
        client.post("/auth/refresh") {
            contentType(ContentType.Application.Json)
            setBody(RefreshRequest(auth.refreshToken))
        }

        val secrets = listOf(ADMIN_PASSWORD, auth.accessToken, auth.refreshToken, auth.refreshToken.substringAfter('.'))
        val logged = synchronized(lines) { lines.flatMap { listOf(it.message) + it.fields.values } }
        assertEquals(3, synchronized(lines) { lines.size })
        secrets.forEach { secret -> assertTrue(logged.none { it.contains(secret) }, "A secret was logged") }
        // The query string is not logged
        assertEquals("/auth/me", line("/auth/me").fields["path"])
    }

    private companion object {
        const val ADMIN_EMAIL = "admin@alarmes24.pt"
        const val ADMIN_PASSWORD = "admin-password-123"
        const val APP_SESSION = "0b8a3c52-6f1e-4a4f-9d2b-7c1e5f9a2d10"
    }
}
