package com.ricardofrango.firebook

import com.ricardofrango.firebook.database.TestDatabase
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlin.test.*

class ApplicationTest {

    @Test
    fun testRoot() = testApplication {
        environment {
            config = TestDatabase.newServerConfig()
        }
        application {
            module()
        }
        val response = client.get("/")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("Hello, Ktor!", response.bodyAsText())
    }

    @Test
    fun health_returnsOkWhenDatabaseIsReachable() = testApplication {
        environment {
            config = TestDatabase.newServerConfig()
        }
        application {
            module()
        }
        val response = client.get("/health")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("OK", response.bodyAsText())
    }

    @Test
    fun cors_allowsConfiguredOriginOnly() = testApplication {
        environment {
            config = TestDatabase.newServerConfig(extra = arrayOf("firebook.cors.allowedOrigins" to "http://localhost:8081"))
        }
        application {
            module()
        }
        val preflight: suspend (String, String) -> HttpResponse = { origin, method ->
            client.options("/auth/login") {
                header(HttpHeaders.Origin, origin)
                header(HttpHeaders.AccessControlRequestMethod, method)
                // The headers the web app sends
                header(HttpHeaders.AccessControlRequestHeaders, "authorization, content-type, x-session-id")
            }
        }

        // Every method the web app uses: photos are deleted with DELETE
        for (method in listOf("GET", "POST", "PUT", "DELETE")) {
            val allowed = preflight("http://localhost:8081", method)
            assertEquals(HttpStatusCode.OK, allowed.status, method)
            assertEquals("http://localhost:8081", allowed.headers[HttpHeaders.AccessControlAllowOrigin])
        }

        val refused = preflight("https://evil.example.com", "POST")
        assertEquals(HttpStatusCode.Forbidden, refused.status)
        assertNull(refused.headers[HttpHeaders.AccessControlAllowOrigin])
    }
}
