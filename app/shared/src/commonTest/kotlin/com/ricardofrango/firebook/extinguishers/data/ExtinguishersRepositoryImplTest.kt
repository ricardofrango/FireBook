package com.ricardofrango.firebook.extinguishers.data

import kotlin.test.assertContentEquals
import kotlin.time.Instant
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.extinguishers.testJpeg
import com.ricardofrango.firebook.extinguishers.domain.PhotoError
import com.ricardofrango.firebook.extinguishers.domain.PhotoChangeResult
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherPhoto
import com.ricardofrango.firebook.extinguishers.api.PhotoDto
import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.auth.InMemoryTokenStorage
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.auth.data.SessionTokens
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.config.Environment
import com.ricardofrango.firebook.customers.api.AddressDto
import com.ricardofrango.firebook.customers.api.InstallationOptionResponse
import com.ricardofrango.firebook.customers.api.UserRefDto
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.DueStatus
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.ExtinguisherEventType
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.extinguishers.api.DueDto
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherEventDto
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherRequest
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherResponse
import com.ricardofrango.firebook.extinguishers.api.ExtinguisherSummaryResponse
import com.ricardofrango.firebook.extinguishers.api.InstallationRefDto
import com.ricardofrango.firebook.extinguishers.api.ReplaceRequest
import com.ricardofrango.firebook.extinguishers.api.StatusReasonRequest
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherDraft
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherField
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherFilter
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSaveResult
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSummary
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherValues
import com.ricardofrango.firebook.extinguishers.domain.FieldError
import com.ricardofrango.firebook.extinguishers.domain.InstallationOption
import com.ricardofrango.firebook.extinguishers.domain.SaveFailure
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeError
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeResult
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.network.AppSession
import com.ricardofrango.firebook.network.createHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ExtinguishersRepositoryImplTest {
    private val requests = mutableListOf<HttpRequestData>()
    private var handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = { error("No response set") }

    private fun repository(): ExtinguishersRepositoryImpl {
        val sessionStore = SessionStore(InMemoryTokenStorage(SessionTokens("access", "refresh")))
        val engine = MockEngine { request ->
            requests += request
            handler(request)
        }
        return ExtinguishersRepositoryImpl(createHttpClient(AppConfig(Environment.DEV, "http://api.test"), sessionStore, AppSession("app"), engine))
    }

    private fun MockRequestHandleScope.json(status: HttpStatusCode, body: String) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    private fun MockRequestHandleScope.error(status: HttpStatusCode, code: String) = json(status, ApiJson.encodeToString(ErrorResponse(code, "x")))

    private val ana = UserRefDto("u1", "Ana")
    private val bakery = InstallationRefDto("i2", "Padaria", "c1", "Silva")
    private val response = ExtinguisherResponse(
        id = "e1", installation = InstallationRefDto("i1", "Armazém A", "c1", "Silva"), number = "07", registryNumber = null,
        serialNumber = "SN-1", brand = null, agent = ExtinguisherAgent.CO2, agentDescription = null, capacity = 5.0, capacityUnit = CapacityUnit.KG,
        pressureBar = null, tareKg = 9.8, nominalChargeKg = null, expectedWeightKg = null,
        manufacturedOn = "2019-03-14", inServiceOn = null, lastHydraulicTestOn = "2022-01-12", lastChargeOn = null,
        building = null, block = null, floor = "0", zone = null, locationDetail = null, notes = null,
        status = ExtinguisherStatus.ACTIVE, replaces = null, replacedBy = null,
        lastEvent = ExtinguisherEventDto(ExtinguisherEventType.TRANSFERRED, null, "2026-11-02T10:00:00Z", ana, toInstallation = bakery),
        nextHydraulicTest = DueDto("2032-01-12", DueStatus.OK), nextCharge = DueDto("2027-01-01", DueStatus.DUE_SOON),
        createdAt = "2026-11-10T10:00:00Z", createdBy = ana, updatedAt = "2026-11-10T10:00:00Z", updatedBy = ana,
    )

    private fun values(draft: ExtinguisherDraft = ExtinguisherDraft(number = " 07 ", serialNumber = " ", capacity = "5")) =
        ExtinguisherValues(draft, 5.0, null, 9.8, null, null, CalendarDate(2019, 3, 14), null, null, null)

    @Test
    fun list_sendsQueryAndFilter_andMapsTransfers() = runTest {
        handler = {
            json(
                HttpStatusCode.OK,
                ApiJson.encodeToString(
                    listOf(
                        ExtinguisherSummaryResponse(
                            "e1", "07", null, null, ExtinguisherAgent.WATER, null, 9.0, CapacityUnit.LITRES, null, null, "0", null, null,
                            ExtinguisherStatus.TRANSFERRED, DueDto(null, DueStatus.UNKNOWN), DueDto("2025-01-01", DueStatus.OVERDUE), transferredTo = bakery,
                        ),
                    ),
                ),
            )
        }

        val list = assertIs<LoadResult.Loaded<List<ExtinguisherSummary>>>(repository().list("i1", "07", ExtinguisherFilter.OUT_OF_SERVICE)).value

        val url = requests.single().url
        assertEquals("/installations/i1/extinguishers", url.encodedPath)
        assertEquals("07", url.parameters["query"])
        assertEquals("out_of_service", url.parameters["filter"])
        assertEquals("Padaria", list.single().transferredTo?.name)
        assertEquals(CalendarDate(2025, 1, 1), list.single().nextCharge.date)
    }

    @Test
    fun extinguisher_mapsDatesAndTheLatestChange() = runTest {
        handler = { json(HttpStatusCode.OK, ApiJson.encodeToString(response)) }

        val extinguisher = assertIs<LoadResult.Loaded<Extinguisher>>(repository().extinguisher("e1")).value

        assertEquals(CalendarDate(2019, 3, 14), extinguisher.manufacturedOn)
        assertNull(extinguisher.lastChargeOn)
        assertEquals(DueStatus.DUE_SOON, extinguisher.nextCharge.status)
        assertEquals("Padaria", extinguisher.lastEvent?.toInstallation?.name)
    }

    @Test
    fun save_postsOrPuts_withIsoDatesAndBlanksAsNull() = runTest {
        handler = { json(HttpStatusCode.Created, ApiJson.encodeToString(response)) }
        assertIs<ExtinguisherSaveResult.Saved>(repository().save("i1", null, values()))
        handler = { json(HttpStatusCode.OK, ApiJson.encodeToString(response)) }
        assertIs<ExtinguisherSaveResult.Saved>(repository().save("i1", "e1", values()))

        assertEquals(HttpMethod.Post, requests[0].method)
        assertEquals("/installations/i1/extinguishers", requests[0].url.encodedPath)
        assertEquals(HttpMethod.Put, requests[1].method)
        assertEquals("/extinguishers/e1", requests[1].url.encodedPath)
        val body = ApiJson.decodeFromString<ExtinguisherRequest>(requests[0].body.toByteArray().decodeToString())
        assertEquals("07", body.number)
        assertNull(body.serialNumber)
        assertEquals(5.0, body.capacity)
        assertEquals(CapacityUnit.KG, body.capacityUnit)
        assertEquals("2019-03-14", body.manufacturedOn)
    }

    @Test
    fun save_mapsErrorsToFields() = runTest {
        val cases = mapOf(
            ErrorCodes.EXTINGUISHER_NUMBER_IN_USE to ExtinguisherSaveResult.Invalid(mapOf(ExtinguisherField.NUMBER to FieldError.IN_USE)),
            ErrorCodes.SERIAL_NUMBER_IN_USE to ExtinguisherSaveResult.Invalid(mapOf(ExtinguisherField.SERIAL_NUMBER to FieldError.IN_USE)),
            ErrorCodes.TEXT_TOO_LONG to ExtinguisherSaveResult.Failed(SaveFailure.TEXT_TOO_LONG),
            ErrorCodes.INVALID_DATE to ExtinguisherSaveResult.Failed(SaveFailure.UNEXPECTED),
        )
        for ((code, expected) in cases) {
            handler = { error(if (code.endsWith("in_use")) HttpStatusCode.Conflict else HttpStatusCode.BadRequest, code) }
            assertEquals(expected, repository().save("i1", null, values()), code)
        }
        handler = { throw RuntimeException("offline") }
        assertEquals(ExtinguisherSaveResult.Failed(SaveFailure.NO_CONNECTION), repository().save("i1", null, values()))
    }

    @Test
    fun statusChanges_postToTheirEndpoints() = runTest {
        handler = { json(HttpStatusCode.OK, ApiJson.encodeToString(response)) }
        val repository = repository()

        assertIs<StatusChangeResult.Changed>(repository.remove("e1", "Avaria"))
        repository.reactivate("e1")
        repository.replace("e1", "e2")

        assertEquals(listOf("/extinguishers/e1/remove", "/extinguishers/e1/reactivate", "/extinguishers/e1/replace"), requests.map { it.url.encodedPath })
        assertEquals(StatusReasonRequest("Avaria"), ApiJson.decodeFromString<StatusReasonRequest>(requests[0].body.toByteArray().decodeToString()))
        assertEquals(ReplaceRequest("e2"), ApiJson.decodeFromString<ReplaceRequest>(requests[2].body.toByteArray().decodeToString()))

        handler = { error(HttpStatusCode.Conflict, ErrorCodes.INVALID_STATUS_CHANGE) }
        assertEquals(StatusChangeResult.Failed(StatusChangeError.INVALID_STATUS_CHANGE), repository.scrap("e1", "x"))
        handler = { error(HttpStatusCode.Conflict, ErrorCodes.EXTINGUISHER_NUMBER_IN_USE) }
        assertEquals(StatusChangeResult.Failed(StatusChangeError.NUMBER_IN_USE), repository.transfer("e1", "i2"))
    }

    @Test
    fun searchInstallations() = runTest {
        handler = { json(HttpStatusCode.OK, ApiJson.encodeToString(listOf(InstallationOptionResponse("i2", "Padaria", "c2", "Sol", AddressDto(city = "Lisboa"))))) }

        val options = assertIs<LoadResult.Loaded<List<InstallationOption>>>(repository().searchInstallations("pad")).value

        assertEquals("pad", requests.single().url.parameters["query"])
        assertEquals("Lisboa", options.single().address.city)
    }

    @Test
    fun photos_loadUploadAndDelete() = runTest {
        val withPhoto = response.copy(photos = listOf(PhotoDto(PhotoKind.EQUIPMENT, "p1", "image/jpeg", 7, "2026-09-14T10:00:00Z", ana)))
        handler = { request ->
            when (request.method) {
                HttpMethod.Get -> respond(testJpeg, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "image/jpeg"))
                HttpMethod.Put -> json(HttpStatusCode.OK, ApiJson.encodeToString(withPhoto))
                else -> json(HttpStatusCode.OK, ApiJson.encodeToString(response))
            }
        }

        assertContentEquals(testJpeg, assertIs<LoadResult.Loaded<ByteArray>>(repository().photo("e1", PhotoKind.EQUIPMENT)).value)
        val uploaded = assertIs<PhotoChangeResult.Changed>(repository().uploadPhoto("e1", PhotoKind.EQUIPMENT, testJpeg) {}).extinguisher
        assertEquals(listOf(ExtinguisherPhoto(PhotoKind.EQUIPMENT, "p1", Instant.parse("2026-09-14T10:00:00Z"), UserRef("u1", "Ana"))), uploaded.photos)
        assertIs<PhotoChangeResult.Changed>(repository().deletePhoto("e1", PhotoKind.LOCATION))

        assertEquals(
            listOf("GET /extinguishers/e1/photos/equipment", "PUT /extinguishers/e1/photos/equipment", "DELETE /extinguishers/e1/photos/location"),
            requests.map { "${it.method.value} ${it.url.encodedPath}" },
        )
        assertEquals("image/jpeg", requests[1].body.contentType?.toString())
    }

    @Test
    fun photos_mapErrors() = runTest {
        suspend fun uploadAnswering(status: HttpStatusCode, code: String): PhotoChangeResult {
            handler = { error(status, code) }
            return repository().uploadPhoto("e1", PhotoKind.EQUIPMENT, testJpeg) {}
        }

        assertEquals(PhotoChangeResult.Failed(PhotoError.UNSUPPORTED_TYPE), uploadAnswering(HttpStatusCode.UnsupportedMediaType, ErrorCodes.UNSUPPORTED_FILE_TYPE))
        assertEquals(PhotoChangeResult.Failed(PhotoError.TOO_LARGE), uploadAnswering(HttpStatusCode.PayloadTooLarge, ErrorCodes.FILE_TOO_LARGE))
        assertEquals(PhotoChangeResult.Failed(PhotoError.NO_CONNECTION), uploadAnswering(HttpStatusCode.ServiceUnavailable, ErrorCodes.STORAGE_UNAVAILABLE))
        handler = { error(HttpStatusCode.NotFound, ErrorCodes.NOT_FOUND) }
        assertEquals(LoadResult.NotFound, repository().photo("e1", PhotoKind.LOCATION))
    }
}
