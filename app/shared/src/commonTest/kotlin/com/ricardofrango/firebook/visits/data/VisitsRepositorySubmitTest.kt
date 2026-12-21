package com.ricardofrango.firebook.visits.data

import com.ricardofrango.firebook.auth.InMemoryTokenStorage
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.auth.data.SessionTokens
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.config.Environment
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.network.AppSession
import com.ricardofrango.firebook.network.createHttpClient
import com.ricardofrango.firebook.users.api.SignerResponse
import com.ricardofrango.firebook.users.api.SignersResponse
import com.ricardofrango.firebook.visits.api.SubmitVisitRequest
import com.ricardofrango.firebook.visits.api.VisitSignaturesDto
import com.ricardofrango.firebook.visits.domain.Signer
import com.ricardofrango.firebook.visits.domain.Signers
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitSubmission
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class VisitsRepositorySubmitTest {
    private val requests = mutableListOf<HttpRequestData>()

    private fun repository(status: HttpStatusCode, body: String): VisitsRepositoryImpl {
        val engine = MockEngine { request ->
            requests += request
            respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val sessionStore = SessionStore(InMemoryTokenStorage(SessionTokens("access", "refresh")))
        val client = createHttpClient(AppConfig(Environment.DEV, "http://api.test"), sessionStore, AppSession("app"), engine, coldStartRetryDelayMs = 1)
        return VisitsRepositoryImpl(client)
    }

    private fun HttpRequestData.text(): String =
        (body as? TextContent)?.text ?: (body as OutgoingContent.ByteArrayContent).bytes().decodeToString()

    private val submission = VisitSubmission(
        technicianSignature = "M9 9", savedTechnicianSignature = true, customerSignature = "M2 2", customerName = "Sofia",
        technicianInChargeId = "t1", coordinatorId = "c1",
    )

    @Test
    fun submit_sendsTheChosenSigners_andLeavesOutTheSavedSignature() = runTest {
        repository(HttpStatusCode.BadRequest, """{"code":"invalid_signer","message":"x"}""").submit("v1", submission)

        val sent = ApiJson.decodeFromString(SubmitVisitRequest.serializer(), requests.single().text())
        assertEquals(SubmitVisitRequest(VisitSignaturesDto(null, null, null, "M2 2", "Sofia"), "t1", "c1"), sent)
    }

    @Test
    fun submit_sendsADrawnSignature() = runTest {
        repository(HttpStatusCode.BadRequest, """{"code":"x","message":"x"}""")
            .submit("v1", submission.copy(technicianSignature = "M1 1", savedTechnicianSignature = false, technicianInChargeId = null, coordinatorId = null))

        val sent = ApiJson.decodeFromString(SubmitVisitRequest.serializer(), requests.single().text())
        assertEquals(SubmitVisitRequest(VisitSignaturesDto("M1 1", null, null, "M2 2", "Sofia")), sent)
    }

    @Test
    fun submit_aSignerWhoCannotSign_isInvalidSigner() = runTest {
        val result = repository(HttpStatusCode.BadRequest, """{"code":"invalid_signer","message":"x"}""").submit("v1", submission)

        assertEquals(VisitChangeResult.Failed(VisitError.INVALID_SIGNER), result)
    }

    @Test
    fun signers_areReadFromTheServer() = runTest {
        val body = ApiJson.encodeToString(SignersResponse.serializer(), SignersResponse(listOf(SignerResponse("t1", "Ana", "M5 5")), emptyList()))

        val result = repository(HttpStatusCode.OK, body).signers()

        assertEquals(LoadResult.Loaded(Signers(listOf(Signer("t1", "Ana", "M5 5")), emptyList())), result)
        assertEquals("/signers", requests.single().url.encodedPath)
    }
}
