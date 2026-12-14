package com.ricardofrango.firebook.offline

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.WorkshopKind
import com.ricardofrango.firebook.visits.api.OfflineInstallationDto
import com.ricardofrango.firebook.visits.api.OfflinePackageResponse
import com.ricardofrango.firebook.visits.api.RejectionReasonDto
import com.ricardofrango.firebook.visits.api.VisitInstallationDto
import com.ricardofrango.firebook.visits.api.VisitPreparationResponse
import com.ricardofrango.firebook.visits.api.VisitResponse
import com.ricardofrango.firebook.visits.api.WorkshopDto
import com.ricardofrango.firebook.customers.api.UserRefDto
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant

class OfflineHomeRepositoryTest {

    private class FakeClock(var now: Instant) : Clock {
        override fun now(): Instant = now
    }

    private val downloadedAt = Instant.parse("2026-12-14T08:00:00Z")
    private val clock = FakeClock(downloadedAt)
    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FireBookDatabase.Schema.create(it) }
    private val store = OfflineVisitStore(FireBookDatabase(driver), ApiJson, clock)
    private val repository = OfflineHomeRepository(store)

    private val workshop = WorkshopDto(id = "w1", kind = WorkshopKind.FIXED, name = "Oficina")

    private fun installation(id: String, customer: String, name: String) = OfflineInstallationDto(
        preparation = VisitPreparationResponse(
            installation = VisitInstallationDto(id = id, name = name, customerId = "c-$customer", customerName = customer, customerNumber = "1"),
            extinguisherCount = 0,
            annualMaintenance = emptyList(),
            charges = emptyList(),
            hydraulicTests = emptyList(),
            newForecast = emptyList(),
            workshops = listOf(workshop),
            contacts = emptyList(),
        ),
        extinguishers = emptyList(),
    )

    private fun openVisit(installationId: String) = VisitResponse(
        id = "v-$installationId",
        installation = VisitInstallationDto(installationId, "Instalação", "c1", "Cliente", "1"),
        status = VisitStatus.IN_PROGRESS,
        workshop = workshop,
        technician = UserRefDto("tech-1", "Técnico"),
        openedAt = "2026-12-14T09:00:00Z",
        visitDate = "2026-12-14",
        extinguishers = emptyList(),
        blockers = emptyList(),
        rejectionReasons = listOf(RejectionReasonDto("R1", "Corroido")),
    )

    @Test
    fun noPackage_isNull() = runTest {
        assertNull(repository.load())
    }

    @Test
    fun listsTheInstallations_byCustomerThenName_andFlagsTheOpenVisits() = runTest {
        store.replacePackage(
            OfflinePackageResponse(
                downloadedAt = downloadedAt.toString(),
                installations = listOf(installation("i1", "Bravo", "Bomba"), installation("i2", "Alfa", "Edifício")),
                workshops = listOf(workshop),
                rejectionReasons = listOf(RejectionReasonDto("R1", "Corroido")),
            ),
        )
        store.saveVisit(openVisit("i2"))

        val home = repository.load()!!

        assertEquals(downloadedAt, home.downloadedAt)
        assertEquals(listOf("i2", "i1"), home.installations.map { it.id })
        assertEquals(listOf("Alfa", "Bravo"), home.installations.map { it.customerName })
        assertEquals(listOf(true, false), home.installations.map { it.visitInProgress })
        assertEquals("Edifício", home.installations.first().installationName)
    }
}
