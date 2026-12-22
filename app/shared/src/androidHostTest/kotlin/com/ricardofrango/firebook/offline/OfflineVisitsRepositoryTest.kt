package com.ricardofrango.firebook.offline

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.network.ApiJson
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import com.ricardofrango.firebook.users.api.SignerResponse
import com.ricardofrango.firebook.users.api.SignersResponse
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.FakeVisitsRepository
import com.ricardofrango.firebook.visits.VisitBlockerKind
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.WorkshopKind
import com.ricardofrango.firebook.visits.api.OfflineInstallationDto
import com.ricardofrango.firebook.visits.api.OfflinePackageResponse
import com.ricardofrango.firebook.visits.api.OpenVisitRequest
import com.ricardofrango.firebook.visits.api.PlannedExtinguisherDto
import com.ricardofrango.firebook.visits.api.RejectionReasonDto
import com.ricardofrango.firebook.visits.api.SubmitVisitRequest
import com.ricardofrango.firebook.visits.api.VisitExtinguisherDto
import com.ricardofrango.firebook.visits.api.VisitInstallationDto
import com.ricardofrango.firebook.visits.api.VisitPreparationResponse
import com.ricardofrango.firebook.visits.api.VisitRecordDto
import com.ricardofrango.firebook.visits.api.VisitSignaturesDto
import com.ricardofrango.firebook.visits.api.WorkshopDto
import com.ricardofrango.firebook.visits.domain.Signer
import com.ricardofrango.firebook.visits.domain.Signers
import com.ricardofrango.firebook.visits.domain.VisitBlocker
import com.ricardofrango.firebook.visits.domain.AddToVisitResult
import com.ricardofrango.firebook.visits.domain.NewVisitExtinguisher
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitRecord
import com.ricardofrango.firebook.visits.domain.VisitPreparation
import com.ricardofrango.firebook.visits.domain.VisitSignatures
import com.ricardofrango.firebook.visits.domain.VisitSubmission
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.Instant

class OfflineVisitsRepositoryTest {

    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { FireBookDatabase.Schema.create(it) }
    private val store = OfflineVisitStore(FireBookDatabase(driver), ApiJson)
    private val online = FakeVisitsRepository()

    // 23:30 UTC on 1 July is already 2 July in Lisbon (summer time, UTC+1)
    private val now = Instant.parse("2026-07-01T23:30:00Z")
    private val clock = object : Clock {
        override fun now() = now
    }
    private var nextId = 0
    private var technician: UserRef? = UserRef("u1", "Ana Mendes")
    private val repository = OfflineVisitsRepository(store, online, { technician }, clock, { "id-${++nextId}" })

    private val workshop = WorkshopDto(id = "w1", kind = WorkshopKind.FIXED, name = "Oficina")
    private val installation = VisitInstallationDto("i1", "Padaria", "c1", "Cliente", "100")

    private fun packageExtinguisher(id: String) = VisitExtinguisherDto(
        id = id, number = "N-$id", agent = ExtinguisherAgent.entries.first(),
        status = VisitExtinguisherStatus.PLANNED, record = VisitRecordDto(),
    )

    private fun downloadPackage(signers: SignersResponse = SignersResponse(emptyList(), emptyList())) = store.replacePackage(
        OfflinePackageResponse(
            downloadedAt = "2026-07-01T08:00:00Z",
            installations = listOf(
                OfflineInstallationDto(
                    preparation = VisitPreparationResponse(
                        installation = installation, extinguisherCount = 2,
                        annualMaintenance = listOf(PlannedExtinguisherDto("e1", "N-e1"), PlannedExtinguisherDto("e2", "N-e2")),
                        charges = listOf(PlannedExtinguisherDto("e1", "N-e1")), hydraulicTests = emptyList(), newForecast = emptyList(),
                        workshops = listOf(workshop), contacts = emptyList(),
                    ),
                    extinguishers = listOf(packageExtinguisher("e1"), packageExtinguisher("e2")),
                ),
            ),
            workshops = listOf(workshop),
            rejectionReasons = listOf(RejectionReasonDto("R1", "Corroido")),
            signers = signers,
        ),
    )

    private val complete = VisitRecord(result = VisitResult.APPROVED, checks = CheckCode.entries.associateWith { CheckValue.YES })

    private val signatures = VisitSubmission(technicianSignature = "M1 1", savedTechnicianSignature = false, customerSignature = "M2 2", customerName = "Sr. Cliente")

    private suspend fun openVisit(): String {
        downloadPackage()
        val opened = assertIs<VisitChangeResult.Changed>(repository.open("i1", "w1", true, setOf("e1"), emptySet()))
        return opened.visit.id
    }

    @Test
    fun open_offline_createsTheVisitAndOneChange() = runTest {
        downloadPackage()

        val result = assertIs<VisitChangeResult.Changed>(repository.open("i1", "w1", true, setOf("e1"), emptySet()))

        val visit = result.visit
        assertEquals("id-1", visit.id)
        assertEquals(CalendarDate(2026, 7, 2), visit.visitDate)
        assertEquals(technician, visit.technician)
        assertEquals(VisitStatus.IN_PROGRESS, visit.status)
        assertEquals(listOf("e1", "e2"), visit.extinguishers.map { it.id })
        assertEquals(setOf(VisitOperation.ANNUAL_MAINTENANCE, VisitOperation.CHARGE), visit.extinguishers[0].plannedOperations)
        assertEquals(setOf(VisitOperation.ANNUAL_MAINTENANCE), visit.extinguishers[1].plannedOperations)
        assertEquals(visit.extinguishers[0].plannedOperations, visit.extinguishers[0].record.operations)
        assertEquals(listOf(VisitBlocker("e1", VisitBlockerKind.UNVERIFIED, 1), VisitBlocker("e2", VisitBlockerKind.UNVERIFIED, 1)), visit.blockers)
        assertEquals(emptyList(), online.opened)

        val change = store.pending().single().change
        assertEquals(ChangeKind.OPEN, change.kind)
        assertEquals("id-1", change.visitId)
        assertEquals("POST", change.method)
        assertEquals("installations/i1/visits", change.path)
        assertEquals(null, change.ifMatch)
        assertEquals(
            OpenVisitRequest("w1", true, listOf("e1"), emptyList(), visitId = "id-1", visitDate = "2026-07-02"),
            ApiJson.decodeFromString(OpenVisitRequest.serializer(), change.body!!),
        )
        // Read back from the device
        assertEquals(visit, assertIs<LoadResult.Loaded<*>>(repository.visitInProgress("i1")).value)
    }

    @Test
    fun save_updatesStatusAndBlockers_andEnqueuesWithIfMatch() = runTest {
        val visitId = openVisit()

        val partial = VisitRecord(result = VisitResult.APPROVED, checks = mapOf(CheckCode.CV to CheckValue.YES))
        val first = assertIs<VisitChangeResult.Changed>(repository.saveRecord(visitId, "e1", partial)).visit
        val e1 = first.extinguishers.first { it.id == "e1" }
        assertEquals(VisitExtinguisherStatus.APPROVED, e1.status)
        assertEquals(partial, e1.record)
        assertEquals(
            listOf(VisitBlocker("e1", VisitBlockerKind.MISSING_CHECKS, CheckCode.entries.size - 1), VisitBlocker("e2", VisitBlockerKind.UNVERIFIED, 1)),
            first.blockers,
        )

        val second = assertIs<VisitChangeResult.Changed>(repository.saveRecord(visitId, "e1", complete)).visit
        assertEquals(listOf(VisitBlocker("e2", VisitBlockerKind.UNVERIFIED, 1)), second.blockers)

        val saves = store.pending().map { it.change }.filter { it.kind == ChangeKind.SAVE_RECORD }
        assertEquals(listOf(0, 1), saves.map { it.ifMatch })
        assertEquals("PUT", saves[0].method)
        assertEquals("visits/$visitId/extinguishers/e1", saves[0].path)
        assertEquals(VisitRecordDto(result = VisitResult.APPROVED, checks = mapOf(CheckCode.CV to CheckValue.YES)), ApiJson.decodeFromString(VisitRecordDto.serializer(), saves[0].body!!))
        assertEquals(2, store.visit(visitId)!!.extinguishers.first { it.id == "e1" }.version)
        assertEquals(emptyList(), online.saved)
    }

    private fun version(visitId: String, extinguisherId: String) = store.visit(visitId)!!.extinguishers.first { it.id == extinguisherId }.version

    private fun saves() = store.pending().count { it.change.kind == ChangeKind.SAVE_RECORD }

    /** Saves [first], then [second], and checks that [second] neither moved the version nor queued anything. */
    private suspend fun assertSecondSaveIsANoOp(first: VisitRecord, second: VisitRecord) {
        val visitId = openVisit()
        assertIs<VisitChangeResult.Changed>(repository.saveRecord(visitId, "e1", first))
        assertEquals(1, version(visitId, "e1"))
        assertEquals(1, saves())

        assertIs<VisitChangeResult.Changed>(repository.saveRecord(visitId, "e1", second))

        assertEquals(1, version(visitId, "e1"))
        assertEquals(1, saves())
    }

    @Test
    fun save_onlyTrailingWhitespaceInNotes_isANoOp() = runTest {
        assertSecondSaveIsANoOp(complete.copy(observations = "Pino ok"), complete.copy(observations = "Pino ok  \n"))
    }

    @Test
    fun save_pressureThatRoundsTheSame_isANoOp() = runTest {
        assertSecondSaveIsANoOp(complete.copy(pressureBar = 5.123), complete.copy(pressureBar = 5.124))
    }

    @Test
    fun save_operationalOnSiteWithApproved_isANoOp() = runTest {
        assertSecondSaveIsANoOp(complete, complete.copy(operationalOnSite = true))
    }

    @Test
    fun save_realChange_advancesTheVersion() = runTest {
        val visitId = openVisit()
        repository.saveRecord(visitId, "e1", complete.copy(pressureBar = 5.12))

        val changed = assertIs<VisitChangeResult.Changed>(repository.saveRecord(visitId, "e1", complete.copy(pressureBar = 5.13))).visit

        assertEquals(5.13, changed.extinguishers.first { it.id == "e1" }.record.pressureBar)
        assertEquals(2, version(visitId, "e1"))
        assertEquals(listOf(0, 1), store.pending().filter { it.change.kind == ChangeKind.SAVE_RECORD }.map { it.change.ifMatch })
    }

    @Test
    fun submit_withBlockers_isRefusedLocally() = runTest {
        val visitId = openVisit()
        repository.saveRecord(visitId, "e1", complete)

        assertEquals(VisitChangeResult.Failed(VisitError.INCOMPLETE), repository.submit(visitId, signatures))

        repository.saveRecord(visitId, "e2", complete)
        assertEquals(VisitChangeResult.Failed(VisitError.MISSING_SIGNATURE), repository.submit(visitId, signatures.copy(customerSignature = " ")))
        assertEquals(VisitChangeResult.Failed(VisitError.MISSING_SIGNATURE), repository.submit(visitId, signatures.copy(technicianSignature = "")))

        assertEquals(VisitStatus.IN_PROGRESS, store.visit(visitId)!!.status)
        assertEquals(emptyList(), store.pending().filter { it.change.kind == ChangeKind.SUBMIT })
        assertEquals(emptyList(), online.submitted)
    }

    @Test
    fun submit_queuedAfterTheSaves() = runTest {
        val visitId = openVisit()
        repository.saveRecord(visitId, "e1", complete)
        repository.saveRecord(visitId, "e2", complete)

        val submitted = assertIs<VisitChangeResult.Changed>(repository.submit(visitId, signatures)).visit

        assertEquals(VisitStatus.SUBMITTED, submitted.status)
        assertEquals(now, submitted.submittedAt)
        assertEquals(technician, submitted.submittedBy)
        assertEquals(VisitSignatures("M1 1", null, null, "M2 2", "Sr. Cliente"), submitted.signatures)
        assertEquals(
            listOf(ChangeKind.OPEN, ChangeKind.SAVE_RECORD, ChangeKind.SAVE_RECORD, ChangeKind.SUBMIT),
            store.pending().map { it.change.kind },
        )
        val submit = store.pending().last().change
        assertEquals("POST", submit.method)
        assertEquals("visits/$visitId/submit", submit.path)
        assertEquals(VisitChangeResult.Failed(VisitError.NOT_IN_PROGRESS), repository.saveRecord(visitId, "e1", complete))
    }

    @Test
    fun submit_byAnotherTechnician_recordsWhoSubmitted_notWhoOpened_evenOnceReopened() = runTest {
        val visitId = openVisit()
        repository.saveRecord(visitId, "e1", complete)
        repository.saveRecord(visitId, "e2", complete)
        // Ana's changes were sent; Bruno concludes on the same device
        store.pending().forEach { store.remove(it.seq) }
        technician = UserRef("u2", "Bruno Dias")

        val submitted = assertIs<VisitChangeResult.Changed>(repository.submit(visitId, signatures)).visit

        assertEquals(UserRef("u1", "Ana Mendes"), submitted.technician)
        assertEquals(UserRef("u2", "Bruno Dias"), submitted.submittedBy)
        // "Concluir de novo" still knows whose signature the visit holds
        store.reopenSubmission(visitId)
        assertEquals("u2", store.visit(visitId)?.submittedBy?.id)
    }

    @Test
    fun submit_withTheSavedSignatureAndChosenSigners_queuesTheIds_andLeavesTheSignatureToTheServer() = runTest {
        val visitId = openVisit()
        repository.saveRecord(visitId, "e1", complete)
        repository.saveRecord(visitId, "e2", complete)
        val submission = signatures.copy(technicianSignature = "M9 9", savedTechnicianSignature = true, technicianInChargeId = "t1", coordinatorId = "c1")

        val submitted = assertIs<VisitChangeResult.Changed>(repository.submit(visitId, submission)).visit

        // The device shows the signature used; the server takes the saved one
        assertEquals("M9 9", submitted.signatures?.technician)
        val request = ApiJson.decodeFromString(SubmitVisitRequest.serializer(), store.pending().last().change.body!!)
        assertEquals(SubmitVisitRequest(VisitSignaturesDto(null, null, null, "M2 2", "Sr. Cliente"), "t1", "c1"), request)
        assertEquals("t1", store.visit(visitId)?.technicianInChargeId)
        assertEquals("c1", store.visit(visitId)?.coordinatorId)
    }

    @Test
    fun submit_resent_isTheSameOnlyWithTheSameSigners() = runTest {
        val visitId = openVisit()
        repository.saveRecord(visitId, "e1", complete)
        repository.saveRecord(visitId, "e2", complete)
        val submission = signatures.copy(technicianInChargeId = "t1", coordinatorId = "c1")
        assertIs<VisitChangeResult.Changed>(repository.submit(visitId, submission))

        assertIs<VisitChangeResult.Changed>(repository.submit(visitId, submission))
        assertEquals(VisitChangeResult.Failed(VisitError.NOT_IN_PROGRESS), repository.submit(visitId, submission.copy(coordinatorId = "c2")))
        assertEquals(VisitChangeResult.Failed(VisitError.NOT_IN_PROGRESS), repository.submit(visitId, submission.copy(technicianInChargeId = null)))
        assertEquals(1, store.pending().count { it.change.kind == ChangeKind.SUBMIT })
    }

    @Test
    fun signers_offline_comeFromThePackage_evenAfterARestart() = runTest {
        downloadPackage(SignersResponse(listOf(SignerResponse("t1", "Ana", "M5 5")), listOf(SignerResponse("c1", "Carla", "M7 7"))))
        online.signersResult = LoadResult.NoConnection

        // A restart: a new store and repository over the same database
        val restarted = OfflineVisitsRepository(OfflineVisitStore(FireBookDatabase(driver), ApiJson), online, { technician }, clock, { "x" })

        assertEquals(LoadResult.Loaded(Signers(listOf(Signer("t1", "Ana", "M5 5")), listOf(Signer("c1", "Carla", "M7 7")))), restarted.signers())
    }

    @Test
    fun signers_online_areTheServers_andRefreshThePackage() = runTest {
        downloadPackage(SignersResponse(listOf(SignerResponse("t1", "Ana", "M5 5")), emptyList()))
        val fresh = Signers(listOf(Signer("t2", "Rui", "M6 6")), listOf(Signer("c1", "Carla", "M7 7")))
        online.signersResult = LoadResult.Loaded(fresh)

        assertEquals(LoadResult.Loaded(fresh), repository.signers())

        // Offline later: the fresh list, kept with the package
        online.signersResult = LoadResult.NoConnection
        assertEquals(LoadResult.Loaded(fresh), repository.signers())
    }

    @Test
    fun signers_whenTheServerFails_comeFromThePackage() = runTest {
        downloadPackage(SignersResponse(listOf(SignerResponse("t1", "Ana", "M5 5")), emptyList()))
        val kept = LoadResult.Loaded(Signers(listOf(Signer("t1", "Ana", "M5 5")), emptyList()))

        // A 5xx while the server starts, or a captive portal answering something else
        online.signersResult = LoadResult.UnexpectedError
        assertEquals(kept, repository.signers())
        online.signersResult = LoadResult.NotFound
        assertEquals(kept, repository.signers())
        assertEquals(kept.value, repository.signersOnDevice())
    }

    @Test
    fun signers_withNoPackage_areTheServers() = runTest {
        online.signersResult = LoadResult.Loaded(Signers(listOf(Signer("t1", "Ana", "M5 5")), emptyList()))

        assertEquals(online.signersResult, repository.signers())
    }

    @Test
    fun validate_visitOnlyOnDevice_isNoConnection() = runTest {
        val visitId = openVisit()

        assertEquals(VisitChangeResult.Failed(VisitError.NO_CONNECTION), repository.validate(visitId))
        assertEquals(VisitChangeResult.Failed(VisitError.NO_CONNECTION), repository.correctRecord(visitId, "e1", complete, "motivo"))
        assertEquals(0, online.validated)

        assertIs<VisitChangeResult.Changed>(repository.validate("server-visit"))
        assertEquals(1, online.validated)
    }

    @Test
    fun preparation_notDownloadedAndOffline_isNoConnection() = runTest {
        online.preparationResult = LoadResult.NoConnection

        assertEquals(LoadResult.NoConnection, repository.preparation("i9"))
    }

    // I-2: duplicates refused on the device, as the server and the online form do

    private fun newExtinguisher(number: String, serial: String? = null) =
        NewVisitExtinguisher(number, serial, ExtinguisherAgent.entries.first(), null, null, null, null)

    @Test
    fun add_numberOrSerialAlreadyInTheInstallation_isRefusedOnTheDevice() = runTest {
        val visitId = openVisit()

        // A number of the package's extinguishers, whatever the case and spaces
        assertEquals(AddToVisitResult.Failed(VisitError.NUMBER_IN_USE), repository.addExtinguisher(visitId, newExtinguisher(" n-E1 ")))

        assertIs<AddToVisitResult.Added>(repository.addExtinguisher(visitId, newExtinguisher("9", serial = "S-100")))
        // One already added in this visit
        assertEquals(AddToVisitResult.Failed(VisitError.NUMBER_IN_USE), repository.addExtinguisher(visitId, newExtinguisher("9")))
        assertEquals(AddToVisitResult.Failed(VisitError.SERIAL_NUMBER_IN_USE), repository.addExtinguisher(visitId, newExtinguisher("10", serial = " s-100")))

        assertEquals(listOf(ChangeKind.OPEN, ChangeKind.ADD_EXTINGUISHER), store.pending().map { it.change.kind })
        assertEquals(emptyList(), online.added)
    }

    // I-4: the device's open visit comes before the server

    @Test
    fun open_installationNoLongerInThePackage_withAVisitOnTheDevice_doesNotGoOnline() = runTest {
        val visitId = openVisit()
        // A later "Preparar para sair" no longer carries the installation
        store.replacePackage(OfflinePackageResponse("2026-07-02T08:00:00Z", emptyList(), listOf(workshop), emptyList()))

        assertEquals(VisitChangeResult.Failed(VisitError.VISIT_IN_PROGRESS), repository.open("i1", "w1", true, emptySet(), emptySet()))
        assertEquals(emptyList(), online.opened)
        // The start screen leads to the visit on the device
        assertEquals(visitId, assertIs<LoadResult.Loaded<*>>(repository.preparation("i1")).value.let { (it as com.ricardofrango.firebook.visits.domain.VisitPreparation).visitInProgressId })
    }

    // I-1: a visit with another technician's changes queued

    @Test
    fun visitOpenedByA_belongsToA_andBCannotChangeItWhileAsChangesWait() = runTest {
        val visitId = openVisit()
        assertEquals("u1", store.visitOwner(visitId))

        technician = UserRef("u2", "Bruno")
        assertEquals(VisitChangeResult.Failed(VisitError.OTHER_TECHNICIAN), repository.saveRecord(visitId, "e1", complete))
        assertEquals(AddToVisitResult.Failed(VisitError.OTHER_TECHNICIAN), repository.addExtinguisher(visitId, newExtinguisher("9")))
        assertEquals(listOf(ChangeKind.OPEN), store.pending().map { it.change.kind })
        assertEquals("u1", store.visitOwner(visitId))
    }

    // N-4: while the signed-in user is unknown, nothing is queued

    @Test
    fun unknownSignedInUser_isRefused_andNothingIsQueued() = runTest {
        val visitId = openVisit()

        technician = null
        assertEquals(VisitChangeResult.Failed(VisitError.USER_UNKNOWN), repository.saveRecord(visitId, "e1", complete))
        assertEquals(AddToVisitResult.Failed(VisitError.USER_UNKNOWN), repository.addExtinguisher(visitId, newExtinguisher("9")))
        assertEquals(VisitChangeResult.Failed(VisitError.USER_UNKNOWN), repository.submit(visitId, signatures))

        assertEquals(listOf(ChangeKind.OPEN), store.pending().map { it.change.kind })
        // Not kept under the stored owner either: the visit and its owner are unchanged
        assertEquals("u1", store.visitOwner(visitId))
        assertEquals(VisitExtinguisherStatus.PLANNED, store.visit(visitId)!!.extinguishers.first { it.id == "e1" }.status)
        assertEquals(emptyList(), online.opened)
    }

    @Test
    fun unknownSignedInUser_cannotOpenAVisit() = runTest {
        downloadPackage()
        technician = null

        assertEquals(VisitChangeResult.Failed(VisitError.USER_UNKNOWN), repository.open("i1", "w1", true, emptySet(), emptySet()))
        assertEquals(emptyList(), store.pending())
        assertEquals(emptyList(), online.opened)
    }

    // N-6: the start screen leads to the device's visit with no connection

    @Test
    fun preparation_offline_outsideThePackage_withAVisitOnTheDevice_leadsToThatVisit() = runTest {
        val visitId = openVisit()
        store.replacePackage(OfflinePackageResponse("2026-07-02T08:00:00Z", emptyList(), listOf(workshop), emptyList()))
        online.preparationResult = LoadResult.NoConnection

        val preparation = assertIs<LoadResult.Loaded<VisitPreparation>>(repository.preparation("i1")).value

        assertEquals(visitId, preparation.visitInProgressId)
        assertEquals("Padaria", preparation.installation.name)
        assertEquals(2, preparation.extinguisherCount)
    }
}
