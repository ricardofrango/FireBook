package com.ricardofrango.firebook.planning.routes

import com.ricardofrango.firebook.auth.api.AuthResponse
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.api.LoginRequest
import com.ricardofrango.firebook.customers.api.AddressDto
import com.ricardofrango.firebook.customers.api.CustomerRequest
import com.ricardofrango.firebook.customers.api.CustomerResponse
import com.ricardofrango.firebook.customers.api.InstallationRequest
import com.ricardofrango.firebook.customers.api.InstallationResponse
import com.ricardofrango.firebook.database.TestDatabase
import com.ricardofrango.firebook.module
import com.ricardofrango.firebook.planning.AlertKind
import com.ricardofrango.firebook.planning.MaintenanceStatus
import com.ricardofrango.firebook.planning.api.DueExtinguishersResponse
import com.ricardofrango.firebook.planning.api.PlanningCountsDto
import com.ricardofrango.firebook.planning.api.PlanningListResponse
import com.ricardofrango.firebook.planning.api.PlanningSummaryResponse
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.testing.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.test.*

class PlanningRoutesTest {
    // The server uses the real clock: dates here are relative to today in Lisbon
    private val today = LocalDate.now(ZoneId.of("Europe/Lisbon"))
    private val thisMonth = YearMonth.from(today)

    private fun planningTest(block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        environment {
            config = TestDatabase.newServerConfig(
                extra = arrayOf("firebook.auth.bootstrapAdmin.email" to ADMIN_EMAIL, "firebook.auth.bootstrapAdmin.password" to ADMIN_PASSWORD),
            )
        }
        application { module() }
        startApplication()
        block(createClient { install(ContentNegotiation) { json() } })
    }

    private suspend fun HttpClient.token() = post("/auth/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginRequest(ADMIN_EMAIL, ADMIN_PASSWORD))
    }.body<AuthResponse>().accessToken

    private suspend fun HttpClient.installation(token: String, customerId: String, request: InstallationRequest) =
        post("/customers/$customerId/installations") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(request)
        }

    @Test
    fun installations_keepTheLastMaintenance_andShowTheNext() = planningTest { client ->
        val admin = client.token()
        val customer = client.post("/customers") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CustomerRequest(number = "1042", name = "Silva"))
        }.body<CustomerResponse>()

        // Annual, planned this month, done a year ago this month: due now
        val lastYear = thisMonth.minusYears(1).atDay(5)
        val due = client.installation(admin, customer.id, InstallationRequest(name = "Armazém", plannedMonth = thisMonth.monthValue, lastMaintenanceOn = lastYear.toString()))
            .body<InstallationResponse>()
        assertEquals(lastYear.toString(), due.lastMaintenanceOn)
        assertEquals(thisMonth.toString(), due.nextMaintenance?.month)
        assertEquals(MaintenanceStatus.DUE, due.nextMaintenance?.status)

        val future = client.installation(admin, customer.id, InstallationRequest(name = "X", lastMaintenanceOn = today.plusDays(1).toString()))
        assertEquals(HttpStatusCode.BadRequest, future.status)
        assertEquals(ErrorCodes.INVALID_DATE, future.body<ErrorResponse>().code)
        assertEquals(ErrorCodes.INVALID_DATE, client.installation(admin, customer.id, InstallationRequest(name = "X", lastMaintenanceOn = "ontem")).body<ErrorResponse>().code)
    }

    @Test
    fun listingAndSummary() = planningTest { client ->
        val admin = client.token()
        val customer = client.post("/customers") {
            bearerAuth(admin)
            contentType(ContentType.Application.Json)
            setBody(CustomerRequest(number = "1042", name = "Silva", billingAddress = AddressDto(city = "Porto")))
        }.body<CustomerResponse>()
        client.installation(admin, customer.id, InstallationRequest(name = "Este mês", address = AddressDto(city = "Porto"), plannedMonth = thisMonth.monthValue))
        client.installation(admin, customer.id, InstallationRequest(name = "Atrasada", address = AddressDto(city = "Lisboa"), lastMaintenanceOn = today.minusYears(2).toString()))
        client.installation(admin, customer.id, InstallationRequest(name = "Sem plano"))

        suspend fun list(parameters: String) = client.get("/planning$parameters") { bearerAuth(admin) }.body<PlanningListResponse>()

        val month = list("")
        assertEquals(listOf("Este mês"), month.items.map { it.installationName })
        assertEquals(PlanningCountsDto(month = 1, overdue = 1, unscheduled = 1), month.counts)
        assertEquals(listOf("Lisboa", "Porto"), month.cities)
        assertEquals(AlertKind.MONTH.takeIf { today != thisMonth.atEndOfMonth() } ?: AlertKind.DEADLINE, month.items.single().alert?.kind)
        assertEquals("1042", month.items.single().customerNumber)
        assertEquals(listOf("Atrasada"), list("?view=overdue").items.map { it.installationName })
        assertEquals(listOf("Sem plano"), list("?view=unscheduled").items.map { it.installationName })
        assertEquals(listOf("Este mês"), list("?view=month&year=${thisMonth.plusYears(1).year}&month=${thisMonth.monthValue}").items.map { it.installationName })
        assertTrue(list("?view=overdue&city=Porto").items.isEmpty())
        assertTrue(list("?technician=none&query=este").items.isNotEmpty())

        val bad = client.get("/planning?view=later") { bearerAuth(admin) }
        assertEquals(HttpStatusCode.BadRequest, bad.status)
        assertEquals(HttpStatusCode.BadRequest, client.get("/planning?month=13") { bearerAuth(admin) }.status)
        assertEquals(HttpStatusCode.BadRequest, client.get("/planning?technician=x") { bearerAuth(admin) }.status)

        val summary = client.get("/planning/summary") { bearerAuth(admin) }.body<PlanningSummaryResponse>()
        assertEquals(thisMonth.toString(), summary.month)
        assertEquals(1, summary.dueThisMonth)
        assertEquals(1, summary.overdue)
        assertEquals(1, summary.unscheduled)
        assertEquals(listOf("Atrasada", "Este mês"), summary.alerts.map { it.installationName })
        assertEquals(HttpStatusCode.Unauthorized, client.get("/planning/summary").status)

        val due = client.get("/planning/extinguishers?view=overdue") { bearerAuth(admin) }.body<DueExtinguishersResponse>()
        assertEquals(0, due.dueSoon + due.overdue)
        assertEquals(HttpStatusCode.BadRequest, client.get("/planning/extinguishers?view=x") { bearerAuth(admin) }.status)
    }

    private companion object {
        const val ADMIN_EMAIL = "admin@alarmes24.pt"
        const val ADMIN_PASSWORD = "admin-password-123"
    }
}
