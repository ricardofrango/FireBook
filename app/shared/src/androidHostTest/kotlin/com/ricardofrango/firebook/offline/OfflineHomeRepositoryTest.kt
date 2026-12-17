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
    private val repository = OfflineHomeRepository(store, clock)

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

    private fun openVisit(
        installationId: String,
        status: VisitStatus = VisitStatus.IN_PROGRESS,
        visitDate: String = "2026-12-14",
    ) = VisitResponse(
        id = "v-$installationId",
        installation = VisitInstallationDto(installationId, "Instalação", "c1", "Cliente", "1"),
        status = status,
        workshop = workshop,
        technician = UserRefDto("tech-1", "Técnico"),
        openedAt = "2026-12-14T09:00:00Z",
        visitDate = visitDate,
        extinguishers = emptyList(),
        blockers = emptyList(),
        rejectionReasons = listOf(RejectionReasonDto("R1", "Corroido")),
    )

    @Test
    fun noPackage_isNull() = runTest {
        assertNull(repository.load())
    }

    @Test
    fun listsTheInstallations_byCustomerThenName_andFlagsTheVisitState() = runTest {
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
        assertEquals(listOf(OfflineVisitState.IN_PROGRESS, OfflineVisitState.NOT_STARTED), home.installations.map { it.visitState })
        assertEquals("Edifício", home.installations.first().installationName)
    }

    @Test
    fun aVisitConcludedThisMonth_withItsSubmitQueued_isSubmitWaiting() = runTest {
        store.replacePackage(
            OfflinePackageResponse(
                downloadedAt = downloadedAt.toString(),
                installations = listOf(installation("i1", "Alfa", "Edifício")),
                workshops = listOf(workshop),
                rejectionReasons = listOf(RejectionReasonDto("R1", "Corroido")),
            ),
        )
        store.saveAndEnqueue(
            openVisit("i1", status = VisitStatus.SUBMITTED),
            OutboxChange(ChangeKind.SUBMIT, "v-i1", "POST", "visits/v-i1/submit", "{}", ifMatch = null),
            owner = "tech-1",
        )

        assertEquals(OfflineVisitState.SUBMIT_WAITING, repository.load()!!.installations.single().visitState)
    }

    @Test
    fun aVisitConcludedThisMonth_whoseChangesWereRefusedOrInConflict_isSubmitRefused() = runTest {
        store.replacePackage(
            OfflinePackageResponse(
                downloadedAt = downloadedAt.toString(),
                installations = listOf(installation("i1", "Alfa", "Edifício"), installation("i2", "Beta", "Edifício")),
                workshops = listOf(workshop),
                rejectionReasons = listOf(RejectionReasonDto("R1", "Corroido")),
            ),
        )
        listOf("i1", "i2").forEach { id ->
            store.saveAndEnqueue(
                openVisit(id, status = VisitStatus.SUBMITTED),
                OutboxChange(ChangeKind.SUBMIT, "v-$id", "POST", "visits/v-$id/submit", "{}", ifMatch = null),
                owner = "tech-1",
            )
        }
        val (refused, conflict) = store.pending()
        store.markRefused(refused.seq, "invalid_request", "Pedido inválido")
        store.markFailed(conflict.seq, "visit_changed", conflict = true)

        // Sending it again on its own would not help: the user must look at it on the "Sincronização" screen
        val states = repository.load()!!.installations.map { it.visitState }
        assertEquals(listOf(OfflineVisitState.SUBMIT_REFUSED, OfflineVisitState.SUBMIT_REFUSED), states)
    }

    @Test
    fun aVisitConcludedThisMonth_whoseSubmitWasSent_isSent() = runTest {
        store.replacePackage(
            OfflinePackageResponse(
                downloadedAt = downloadedAt.toString(),
                installations = listOf(installation("i1", "Alfa", "Edifício")),
                workshops = listOf(workshop),
                rejectionReasons = listOf(RejectionReasonDto("R1", "Corroido")),
            ),
        )
        store.saveVisit(openVisit("i1", status = VisitStatus.SUBMITTED))

        assertEquals(OfflineVisitState.SENT, repository.load()!!.installations.single().visitState)
    }

    @Test
    fun aVisitFromAnotherMonth_doesNotCountForThisOne() = runTest {
        store.replacePackage(
            OfflinePackageResponse(
                downloadedAt = downloadedAt.toString(),
                installations = listOf(installation("i1", "Alfa", "Edifício")),
                workshops = listOf(workshop),
                rejectionReasons = listOf(RejectionReasonDto("R1", "Corroido")),
            ),
        )
        store.saveVisit(openVisit("i1", status = VisitStatus.SUBMITTED, visitDate = "2026-11-20"))

        assertEquals(OfflineVisitState.NOT_STARTED, repository.load()!!.installations.single().visitState)
    }
}
