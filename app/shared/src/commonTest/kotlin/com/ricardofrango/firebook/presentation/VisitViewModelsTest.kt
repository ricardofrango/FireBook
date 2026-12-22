package com.ricardofrango.firebook.presentation

import androidx.compose.ui.geometry.Offset
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.GetCurrentUserUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.visits.domain.VisitSignatures
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.presentation.visit.ConcludeStep
import com.ricardofrango.firebook.presentation.visit.MeasureField
import com.ricardofrango.firebook.presentation.visit.RecordDone
import com.ricardofrango.firebook.presentation.visit.RecordStep
import com.ricardofrango.firebook.presentation.visit.StartStep
import com.ricardofrango.firebook.presentation.visit.VisitConcludeUiState
import com.ricardofrango.firebook.presentation.visit.VisitConcludeViewModel
import com.ricardofrango.firebook.presentation.visit.VisitFilter
import com.ricardofrango.firebook.presentation.visit.VisitRecordUiState
import com.ricardofrango.firebook.presentation.visit.VisitRecordViewModel
import com.ricardofrango.firebook.presentation.visit.VisitReviewUiState
import com.ricardofrango.firebook.presentation.visit.VisitReviewViewModel
import com.ricardofrango.firebook.presentation.visit.VisitValidationUiState
import com.ricardofrango.firebook.presentation.visit.VisitValidationViewModel
import com.ricardofrango.firebook.presentation.visit.VisitStartUiState
import com.ricardofrango.firebook.presentation.visit.VisitStartViewModel
import com.ricardofrango.firebook.presentation.visit.VisitUiState
import com.ricardofrango.firebook.presentation.visit.VisitViewModel
import com.ricardofrango.firebook.presentation.visit.appendStroke
import com.ricardofrango.firebook.presentation.visit.parseStrokes
import com.ricardofrango.firebook.visits.CheckCode
import com.ricardofrango.firebook.visits.CheckValue
import com.ricardofrango.firebook.visits.FakeVisitsRepository
import com.ricardofrango.firebook.visits.QuickOutcome
import com.ricardofrango.firebook.visits.VisitExtinguisherStatus
import com.ricardofrango.firebook.visits.VisitOperation
import com.ricardofrango.firebook.visits.VisitResult
import com.ricardofrango.firebook.visits.VisitStatus
import com.ricardofrango.firebook.visits.domain.AddToVisitResult
import com.ricardofrango.firebook.visits.domain.AddVisitExtinguisherUseCase
import com.ricardofrango.firebook.visits.domain.CorrectVisitRecordUseCase
import com.ricardofrango.firebook.visits.domain.GetSignersUseCase
import com.ricardofrango.firebook.visits.domain.ListVisitsAwaitingValidationUseCase
import com.ricardofrango.firebook.visits.domain.Signer
import com.ricardofrango.firebook.visits.domain.Signers
import com.ricardofrango.firebook.visits.domain.ValidateVisitUseCase
import com.ricardofrango.firebook.visits.domain.ExtinguisherElsewhere
import com.ricardofrango.firebook.visits.domain.GetReportPdfUseCase
import com.ricardofrango.firebook.visits.domain.GetVisitUseCase
import com.ricardofrango.firebook.presentation.components.ReportOpenState
import com.ricardofrango.firebook.visits.testReport
import kotlinx.coroutines.flow.first
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import com.ricardofrango.firebook.visits.domain.Rejection
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.OpenVisitUseCase
import com.ricardofrango.firebook.visits.domain.PrepareVisitUseCase
import com.ricardofrango.firebook.visits.domain.SaveVisitRecordUseCase
import com.ricardofrango.firebook.visits.domain.SubmitVisitUseCase
import com.ricardofrango.firebook.visits.domain.VisitError
import com.ricardofrango.firebook.visits.domain.VisitRecord
import com.ricardofrango.firebook.visits.testPreparation
import com.ricardofrango.firebook.visits.testVisit
import com.ricardofrango.firebook.visits.testVisitExtinguisher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VisitViewModelsTest : ViewModelTest() {
    private val repository = FakeVisitsRepository()

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    private fun startViewModel() = VisitStartViewModel("i1", PrepareVisitUseCase(repository), OpenVisitUseCase(repository))
    private fun listViewModel() = VisitViewModel("v1", GetVisitUseCase(repository), AddVisitExtinguisherUseCase(repository))
    private fun recordViewModel(extinguisherId: String = "e1", canCorrect: Boolean = false) = VisitRecordViewModel(
        "v1", extinguisherId, GetVisitUseCase(repository), SaveVisitRecordUseCase(repository), CorrectVisitRecordUseCase(repository), canCorrect,
    )
    private fun reviewViewModel() = VisitReviewViewModel("v1", GetVisitUseCase(repository), ValidateVisitUseCase(repository), GetReportPdfUseCase(repository))

    /** A visit awaiting validation: both extinguishers approved, the second one a replacement recorded on site. */
    private fun submittedVisit() = testVisit(
        testVisitExtinguisher("e1", VisitExtinguisherStatus.APPROVED, VisitRecord(finalWeightKg = 9.6, result = VisitResult.APPROVED)),
        testVisitExtinguisher("e2", VisitExtinguisherStatus.REPLACED, VisitRecord(outcome = QuickOutcome.REPLACED, replacedById = "e1")),
        status = VisitStatus.SUBMITTED, blockers = emptyList(),
    )
    private val auth = FakeAuthRepository()
    private fun concludeViewModel() = VisitConcludeViewModel(
        "v1", GetVisitUseCase(repository), SubmitVisitUseCase(repository), GetSignersUseCase(repository),
        ObserveSignedInUserUseCase(auth), GetCurrentUserUseCase(auth),
    )

    private val ana = Signer("t1", "Ana Responsável", "M5 5")
    private val rui = Signer("t2", "Rui Responsável", "M6 6")
    private val carla = Signer("c1", "Carla Coordenadora", "M7 7")

    /** A visit with nothing left to verify, on its signatures step. */
    private fun TestScope.signingViewModel(): VisitConcludeViewModel {
        repository.visit = testVisit(testVisitExtinguisher("e1", VisitExtinguisherStatus.APPROVED, VisitRecord(result = VisitResult.APPROVED)))
        val viewModel = concludeViewModel()
        testScheduler.advanceUntilIdle()
        viewModel.toSignatures()
        return viewModel
    }

    private fun VisitConcludeViewModel.content() = uiState.value as VisitConcludeUiState.Content

    private fun VisitRecordViewModel.content() = uiState.value as VisitRecordUiState.Content

    @Test
    fun start_withAVisitInProgress_continuesIt() = runTest(dispatcher) {
        repository.preparationResult = LoadResult.Loaded(testPreparation(visitInProgressId = "v9"))
        val viewModel = startViewModel()
        testScheduler.advanceUntilIdle()
        assertEquals("v9", viewModel.openedVisitId.value)
    }

    @Test
    fun start_correctsTheForecast_thenOpensWithTheChosenWorkshop() = runTest(dispatcher) {
        val viewModel = startViewModel()
        testScheduler.advanceUntilIdle()
        viewModel.correct()
        viewModel.toggleCharge("e3")
        viewModel.confirmPlan()
        assertEquals(StartStep.OPEN, (viewModel.uiState.value as VisitStartUiState.Content).step)
        viewModel.selectWorkshop("w2")
        viewModel.toggleContactsConfirmed()
        viewModel.open()
        testScheduler.advanceUntilIdle()

        assertEquals(FakeVisitsRepository.OpenCall("i1", "w2", true, setOf("e2"), setOf("e3")), repository.opened.single())
        assertEquals("v1", viewModel.openedVisitId.value)
    }

    @Test
    fun start_whenSomeoneOpenedOneMeanwhile_goesToThatOne() = runTest(dispatcher) {
        val viewModel = startViewModel()
        testScheduler.advanceUntilIdle()
        viewModel.confirmPlan()
        repository.failNext = VisitError.VISIT_IN_PROGRESS
        repository.preparationResult = LoadResult.Loaded(testPreparation(visitInProgressId = "v7"))
        viewModel.open()
        testScheduler.advanceUntilIdle()
        assertEquals("v7", viewModel.openedVisitId.value)
    }

    @Test
    fun list_filtersBySearchQuickFilterAndStatus() = runTest(dispatcher) {
        repository.visit = testVisit(
            testVisitExtinguisher("e1", VisitExtinguisherStatus.APPROVED),
            testVisitExtinguisher("e2", VisitExtinguisherStatus.REJECTED),
            testVisitExtinguisher("e3"),
        )
        val viewModel = listViewModel()
        testScheduler.advanceUntilIdle()
        val ids = { (viewModel.uiState.value as VisitUiState.Content).shown.map { it.id } }

        viewModel.selectFilter(VisitFilter.PENDING)
        assertEquals(listOf("e3"), ids())
        viewModel.selectFilter(VisitFilter.DONE)
        assertEquals(listOf("e1", "e2"), ids())
        viewModel.selectStatus(VisitExtinguisherStatus.REJECTED)
        assertEquals(listOf("e2"), ids())
        viewModel.selectStatus(null)
        viewModel.onQueryChanged("PQ-e1")
        assertEquals(listOf("e1"), ids())
        assertEquals(1, (viewModel.uiState.value as VisitUiState.Content).counts[VisitExtinguisherStatus.REJECTED])
    }

    @Test
    fun list_addsAnExtinguisherOnSite_orMovesTheOneFoundElsewhere() = runTest(dispatcher) {
        val viewModel = listViewModel()
        testScheduler.advanceUntilIdle()

        viewModel.openAdd()
        viewModel.updateAdd { it.copy(number = " 13 ", capacity = "x") }
        viewModel.confirmAdd()
        assertTrue(viewModel.add.value!!.capacityInvalid)

        val elsewhere = ExtinguisherElsewhere("e9", "07", ExtinguisherAgent.POWDER_ABC, 6.0, null, "Armazém A", "Armazéns Silva", "Maia")
        repository.addResult = AddToVisitResult.Elsewhere(elsewhere)
        viewModel.updateAdd { it.copy(capacity = "6") }
        viewModel.confirmAdd()
        testScheduler.advanceUntilIdle()
        assertEquals("13", repository.added.single().number)
        assertEquals(elsewhere, viewModel.add.value?.elsewhere)

        viewModel.moveHere()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("e9"), repository.moved)
        assertNull(viewModel.add.value)
        assertEquals(4, (viewModel.uiState.value as VisitUiState.Content).visit.extinguishers.size)
    }

    @Test
    fun record_startsWithThePlannedOperations_andWalksTheSteps() = runTest(dispatcher) {
        val viewModel = recordViewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(setOf(VisitOperation.ANNUAL_MAINTENANCE), viewModel.content().draft.operations)

        viewModel.saveAndNext()
        testScheduler.advanceUntilIdle()
        assertEquals(RecordStep.MEASURES, viewModel.content().step)

        viewModel.copyPrevious(MeasureField.WEIGHT)
        viewModel.updateMeasures { it.copy(pressureBar = "12,1") }
        viewModel.saveAndNext()
        testScheduler.advanceUntilIdle()
        assertEquals(RecordStep.CHECKS_FIRST, viewModel.content().step)
        val saved = repository.saved.last().second
        assertEquals(12.1, saved.pressureBar)
        assertEquals(9.8, saved.finalWeightKg)

        assertTrue(viewModel.previousStep())
        assertEquals(RecordStep.MEASURES, viewModel.content().step)
    }

    @Test
    fun record_anInvalidMeasure_staysOnTheMeasures() = runTest(dispatcher) {
        val viewModel = recordViewModel()
        testScheduler.advanceUntilIdle()
        viewModel.goTo(RecordStep.CHECKS_FIRST)
        viewModel.updateMeasures { it.copy(pressureBar = "abc") }
        viewModel.saveAndNext()
        testScheduler.advanceUntilIdle()
        assertEquals(RecordStep.MEASURES, viewModel.content().step)
        assertTrue(repository.saved.isEmpty())
    }

    @Test
    fun record_allYesKeepsTheAnswersGiven() = runTest(dispatcher) {
        val viewModel = recordViewModel()
        testScheduler.advanceUntilIdle()
        viewModel.setCheck(CheckCode.MD, CheckValue.NO)
        viewModel.allChecksYes()
        val checks = viewModel.content().draft.checks
        assertEquals(CheckCode.entries.size, checks.size)
        assertEquals(CheckValue.NO, checks[CheckCode.MD])
        assertEquals(CheckValue.YES, checks[CheckCode.CV])
    }

    @Test
    fun record_rejectionAddsItsStep_andABlockingReasonMakesApvUnavailable() = runTest(dispatcher) {
        val viewModel = recordViewModel()
        testScheduler.advanceUntilIdle()
        assertFalse(RecordStep.REJECTIONS in viewModel.content().steps)

        viewModel.setResult(VisitResult.REJECTED)
        assertEquals(RecordStep.REJECTIONS, viewModel.content().steps.last())
        viewModel.addRejection("corrosion")
        assertEquals("Recipiente", viewModel.content().draft.rejections.single().component)
        assertTrue(viewModel.content().approveBlocked)

        viewModel.setResult(VisitResult.APPROVED)
        assertEquals(VisitResult.REJECTED, viewModel.content().draft.result)
    }

    @Test
    fun record_afterTheLastStep_goesToTheNextExtinguisherStillToVerify() = runTest(dispatcher) {
        repository.visit = testVisit(
            testVisitExtinguisher("e1"),
            testVisitExtinguisher("e2", VisitExtinguisherStatus.APPROVED),
            testVisitExtinguisher("e3"),
        )
        val viewModel = recordViewModel()
        testScheduler.advanceUntilIdle()
        viewModel.setResult(VisitResult.APPROVED)
        viewModel.goTo(RecordStep.RESULT)
        viewModel.saveAndNext()
        testScheduler.advanceUntilIdle()
        assertEquals(RecordDone.Next("e3"), viewModel.done.value)
        assertEquals(VisitExtinguisherStatus.APPROVED, repository.visit.extinguishers.first().status)
    }

    @Test
    fun record_withoutConnection_keepsTheChangesUnsent_untilSentAgain() = runTest(dispatcher) {
        val viewModel = recordViewModel()
        testScheduler.advanceUntilIdle()
        viewModel.setObservations("Pó compactado")
        repository.failNext = VisitError.NO_CONNECTION
        viewModel.saveAndNext()
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.content().unsent)
        assertEquals(RecordStep.IDENTIFICATION, viewModel.content().step)

        viewModel.retrySave()
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.content().unsent)
        assertEquals("Pó compactado", repository.saved.single().second.observations)
    }

    @Test
    fun record_quickOutcomeSavesAtOnce_andMovesOn() = runTest(dispatcher) {
        val viewModel = recordViewModel()
        testScheduler.advanceUntilIdle()
        viewModel.quickOutcome(QuickOutcome.REPLACED, replacedById = "e3")
        testScheduler.advanceUntilIdle()
        val saved = repository.saved.single().second
        assertEquals(QuickOutcome.REPLACED, saved.outcome)
        assertEquals("e3", saved.replacedById)
        assertNull(saved.result)
        assertEquals(RecordDone.Next("e2"), viewModel.done.value)
    }

    @Test
    fun record_seesExtinguishersAddedFromTheList_withoutLosingWhatIsOnScreen() = runTest(dispatcher) {
        val viewModel = recordViewModel()
        testScheduler.advanceUntilIdle()
        viewModel.setObservations("Nota")
        viewModel.visitChanged(testVisit(testVisitExtinguisher("e1"), testVisitExtinguisher("e2"), testVisitExtinguisher("e3"), testVisitExtinguisher("e4", addedOnSite = true)))
        assertEquals(4, viewModel.content().visit.extinguishers.size)
        assertEquals("Nota", viewModel.content().draft.observations)
    }

    @Test
    fun correction_onASubmittedVisit_needsAChangeAndAReason() = runTest(dispatcher) {
        repository.visit = submittedVisit()
        val viewModel = recordViewModel(canCorrect = true)
        var shown: Visit? = null
        viewModel.onSaved = { shown = it }
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.content().correcting)
        assertTrue(viewModel.content().editable)
        assertFalse(viewModel.hasChanges())

        viewModel.updateMeasures { it.copy(finalWeightKg = "9,8") }
        assertTrue(viewModel.hasChanges())
        // The usual save does nothing: a submitted visit changes only through a correction
        viewModel.saveAll()
        testScheduler.advanceUntilIdle()
        assertTrue(repository.saved.isEmpty())

        viewModel.saveCorrection("  ")
        testScheduler.advanceUntilIdle()
        assertEquals(VisitError.MISSING_REASON, viewModel.content().error)
        assertNull(viewModel.done.value)

        viewModel.saveCorrection(" Peso trocado com o do nº 02 ")
        testScheduler.advanceUntilIdle()
        val correction = repository.visit.corrections.single()
        assertEquals("Peso trocado com o do nº 02", correction.reason)
        assertEquals(9.8, repository.visit.extinguishers.first().record.finalWeightKg)
        assertEquals(RecordDone.BackToList, viewModel.done.value)
        assertEquals(1, shown?.corrections?.size)
    }

    @Test
    fun correction_isForThoseWhoValidate_andNeverForAReplacement() = runTest(dispatcher) {
        repository.visit = submittedVisit()
        val technician = recordViewModel()
        val replaced = recordViewModel("e2", canCorrect = true)
        testScheduler.advanceUntilIdle()
        assertFalse(technician.content().correcting)
        assertFalse(technician.content().editable)
        assertTrue(replaced.content().correcting)
        assertFalse(replaced.content().editable)

        // Once validated nobody corrects it
        repository.visit = repository.visit.copy(status = VisitStatus.VALIDATED)
        val afterwards = recordViewModel(canCorrect = true)
        testScheduler.advanceUntilIdle()
        assertFalse(afterwards.content().editable)
    }

    @Test
    fun correction_refusedByTheServer_staysOnScreenWithTheError() = runTest(dispatcher) {
        repository.visit = submittedVisit()
        val viewModel = recordViewModel(canCorrect = true)
        testScheduler.advanceUntilIdle()
        viewModel.setObservations("Selo novo")
        repository.failNext = VisitError.NOT_SUBMITTED
        viewModel.saveCorrection("Faltava a observação")
        testScheduler.advanceUntilIdle()
        assertEquals(VisitError.NOT_SUBMITTED, viewModel.content().error)
        assertEquals("Selo novo", viewModel.content().draft.observations)
        assertNull(viewModel.done.value)
    }

    @Test
    fun validationList_showsTheVisitsAwaiting_andKeepsThemThroughAFailedReload() = runTest(dispatcher) {
        val viewModel = VisitValidationViewModel(ListVisitsAwaitingValidationUseCase(repository))
        assertEquals(VisitValidationUiState.Loading, viewModel.uiState.value)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("v1"), (viewModel.uiState.value as VisitValidationUiState.Content).visits.map { it.id })

        repository.awaiting = LoadResult.NoConnection
        viewModel.load(quietly = true)
        testScheduler.advanceUntilIdle()
        assertIs<VisitValidationUiState.Content>(viewModel.uiState.value)

        viewModel.load()
        testScheduler.advanceUntilIdle()
        assertEquals(VisitValidationUiState.Error(LoadError.NO_CONNECTION), viewModel.uiState.value)
    }

    @Test
    fun review_validatesTheVisit_once() = runTest(dispatcher) {
        repository.visit = submittedVisit()
        val viewModel = reviewViewModel()
        testScheduler.advanceUntilIdle()
        fun content() = viewModel.uiState.value as VisitReviewUiState.Content
        assertTrue(content().canValidate)

        repository.failNext = VisitError.NO_CONNECTION
        viewModel.validate()
        testScheduler.advanceUntilIdle()
        assertEquals(VisitError.NO_CONNECTION, content().error)
        assertTrue(content().canValidate)

        viewModel.validate()
        testScheduler.advanceUntilIdle()
        assertEquals(VisitStatus.VALIDATED, content().visit.status)
        assertTrue(content().justValidated)
        assertFalse(content().canValidate)
        assertEquals("Rui Costa", content().visit.validatedBy?.name)
        viewModel.validate()
        testScheduler.advanceUntilIdle()
        assertEquals(1, repository.validated)
    }

    @Test
    fun validate_showsTheReportCard_withNumber() = runTest(dispatcher) {
        repository.visit = submittedVisit()
        repository.reportOnValidate = testReport()
        val viewModel = reviewViewModel()
        testScheduler.advanceUntilIdle()
        assertNull((viewModel.uiState.value as VisitReviewUiState.Content).visit.report)

        viewModel.validate()
        testScheduler.advanceUntilIdle()
        val report = assertNotNull((viewModel.uiState.value as VisitReviewUiState.Content).visit.report)
        assertEquals("PROV 2026/0001", report.number)
        assertTrue(report.provisional)
        assertEquals("Ana Silva", report.issuedByName)
    }

    @Test
    fun openReport_staysOpeningUntilTheScreenReportsBack() = runTest(dispatcher) {
        repository.pdf = LoadResult.Loaded(byteArrayOf(1, 2, 3))
        val opening = reviewViewModel().reportOpening
        testScheduler.advanceUntilIdle()
        assertEquals(ReportOpenState.Idle, opening.state.value)

        assertTrue(opening.open("v1", "report.pdf"))
        assertEquals(ReportOpenState.Opening("v1"), opening.state.value)
        assertFalse(opening.open("v1", "report.pdf"), "A second tap while it loads does nothing")
        testScheduler.advanceUntilIdle()

        val pdf = assertNotNull(opening.pending.value)
        assertEquals("report.pdf", pdf.fileName)
        assertEquals(listOf<Byte>(1, 2, 3), pdf.bytes.toList())
        assertEquals(ReportOpenState.Opening("v1"), opening.state.value)
        assertFalse(opening.open("v1", "report.pdf"), "A second tap while the PDF waits for the screen does nothing")

        assertTrue(opening.claim(pdf))
        assertFalse(opening.claim(pdf), "Only one screen takes it")
        assertNull(opening.pending.value)
        opening.opened(pdf)
        assertEquals(ReportOpenState.Idle, opening.state.value)
    }

    @Test
    fun openReport_droppedWhenTheScreenGoesAway() = runTest(dispatcher) {
        repository.pdf = LoadResult.Loaded(byteArrayOf(1))
        val opening = reviewViewModel().reportOpening
        testScheduler.advanceUntilIdle()
        opening.open("v1", "report.pdf")
        testScheduler.advanceUntilIdle()
        assertNotNull(opening.pending.value)

        opening.dispose()

        assertNull(opening.pending.value)
        assertEquals(ReportOpenState.Idle, opening.state.value)
    }

    @Test
    fun openReport_droppedWhenTheScreenGoesAwayWhileLoading() = runTest(dispatcher) {
        repository.pdf = LoadResult.Loaded(byteArrayOf(1))
        val opening = reviewViewModel().reportOpening
        testScheduler.advanceUntilIdle()
        opening.open("v1", "report.pdf")

        opening.dispose()
        testScheduler.advanceUntilIdle()

        assertNull(opening.pending.value, "A PDF that arrives after the screen left is never offered")
        assertEquals(ReportOpenState.Idle, opening.state.value)
    }

    @Test
    fun openReport_openerCouldNotShowIt_failsWithRetry() = runTest(dispatcher) {
        repository.pdf = LoadResult.Loaded(byteArrayOf(1))
        val opening = reviewViewModel().reportOpening
        testScheduler.advanceUntilIdle()
        opening.open("v1", "report.pdf")
        testScheduler.advanceUntilIdle()
        val pdf = assertNotNull(opening.pending.value)

        assertTrue(opening.claim(pdf))
        opening.failed(pdf)

        assertEquals(ReportOpenState.Failed(LoadError.UNEXPECTED, "v1", "report.pdf"), opening.state.value)
        assertTrue(opening.open("v1", "report.pdf"), "Tentar novamente starts again")
    }

    @Test
    fun openReport_failure_offersRetry() = runTest(dispatcher) {
        repository.pdf = LoadResult.NoConnection
        val opening = reviewViewModel().reportOpening
        testScheduler.advanceUntilIdle()

        opening.open("v1", "report.pdf")
        testScheduler.advanceUntilIdle()
        assertEquals(ReportOpenState.Failed(LoadError.NO_CONNECTION, "v1", "report.pdf"), opening.state.value)

        repository.pdf = LoadResult.Loaded(byteArrayOf(9))
        assertTrue(opening.open("v1", "report.pdf"))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf<Byte>(9), opening.pending.value!!.bytes.toList())
    }

    @Test
    fun review_showsACorrectionMadeInAnExtinguisherOpenedFromIt() = runTest(dispatcher) {
        repository.visit = submittedVisit()
        val review = reviewViewModel()
        val record = recordViewModel(canCorrect = true)
        record.onSaved = review::show
        testScheduler.advanceUntilIdle()
        record.setObservations("Selo novo")
        record.saveCorrection("Faltava a observação")
        testScheduler.advanceUntilIdle()
        assertEquals("Faltava a observação", (review.uiState.value as VisitReviewUiState.Content).visit.corrections.single().reason)
    }

    @Test
    fun correctUseCase_refusesApvWithABlockingReason() = runTest(dispatcher) {
        val visit = submittedVisit()
        val contradictory = VisitRecord(result = VisitResult.APPROVED, rejections = listOf(Rejection("corrosion")))
        val result = CorrectVisitRecordUseCase(repository)(visit, "e1", contradictory, "Engano")
        assertEquals(VisitChangeResult.Failed(VisitError.INVALID_RECORD), result)
    }

    @Test
    fun conclude_isBlockedWhileExtinguishersAreLeft() = runTest(dispatcher) {
        val viewModel = concludeViewModel()
        testScheduler.advanceUntilIdle()
        val state = viewModel.uiState.value as VisitConcludeUiState.Content
        assertTrue(state.blocked)
        viewModel.toSignatures()
        assertEquals(ConcludeStep.SUMMARY, (viewModel.uiState.value as VisitConcludeUiState.Content).step)
    }

    @Test
    fun conclude_showsWhatAnExtinguisherOpenedFromItSaved() = runTest(dispatcher) {
        val viewModel = concludeViewModel()
        testScheduler.advanceUntilIdle()
        assertTrue((viewModel.uiState.value as VisitConcludeUiState.Content).blocked)

        // The last one left, saved on its own screen: concluding is no longer blocked, without reloading
        val done = testVisit(*Array(3) { testVisitExtinguisher("e${it + 1}", VisitExtinguisherStatus.APPROVED) })
        viewModel.show(done)
        assertFalse((viewModel.uiState.value as VisitConcludeUiState.Content).blocked)

        // Never while signing: the signatures stay
        viewModel.toSignatures()
        viewModel.setCustomerName("Sofia Silva")
        viewModel.show(testVisit())
        val signing = viewModel.uiState.value as VisitConcludeUiState.Content
        assertEquals(ConcludeStep.SIGNATURES, signing.step)
        assertEquals("Sofia Silva", signing.customerName)
        assertFalse(signing.blocked)
    }

    @Test
    fun conclude_needsTheTechnicianAndCustomerSignatures_thenSubmits() = runTest(dispatcher) {
        val approved = VisitRecord(result = VisitResult.APPROVED)
        repository.visit = testVisit(testVisitExtinguisher("e1", VisitExtinguisherStatus.APPROVED, approved))
        val viewModel = concludeViewModel()
        testScheduler.advanceUntilIdle()
        viewModel.toSignatures()
        val content = { viewModel.uiState.value as VisitConcludeUiState.Content }
        assertEquals(ConcludeStep.SIGNATURES, content().step)

        viewModel.setTechnicianSignature("M1 1 L2 2")
        viewModel.setCustomerSignature("M3 3 L4 4")
        assertFalse(content().canSubmit)
        viewModel.setCustomerName(" Sofia Silva ")
        assertTrue(content().canSubmit)

        viewModel.submit()
        testScheduler.advanceUntilIdle()
        assertEquals(ConcludeStep.SUBMITTED, content().step)
        assertEquals(VisitStatus.SUBMITTED, content().visit.status)
        val submission = repository.submitted.single()
        assertEquals("Sofia Silva", submission.customerName)
        assertEquals("M1 1 L2 2", submission.technicianSignature)
        assertFalse(submission.savedTechnicianSignature)
        assertFalse(viewModel.back())
    }

    @Test
    fun conclude_oneSignerEach_isChosenAutomatically() = runTest(dispatcher) {
        repository.signersResult = LoadResult.Loaded(Signers(listOf(ana), listOf(carla)))
        val viewModel = signingViewModel()

        assertEquals("t1", viewModel.content().technicianInChargeId)
        assertEquals("c1", viewModel.content().coordinatorId)
        viewModel.setTechnicianSignature("M1 1")
        viewModel.setCustomerSignature("M2 2")
        viewModel.setCustomerName("Sofia Silva")
        assertTrue(viewModel.content().canSubmit)

        viewModel.submit()
        testScheduler.advanceUntilIdle()
        val submission = repository.submitted.single()
        assertEquals("t1", submission.technicianInChargeId)
        assertEquals("c1", submission.coordinatorId)
    }

    @Test
    fun conclude_severalSigners_mustBeChosenBeforeSubmitting() = runTest(dispatcher) {
        repository.signersResult = LoadResult.Loaded(Signers(listOf(ana, rui), listOf(carla, ana)))
        val viewModel = signingViewModel()
        viewModel.setTechnicianSignature("M1 1")
        viewModel.setCustomerSignature("M2 2")
        viewModel.setCustomerName("Sofia Silva")

        assertNull(viewModel.content().technicianInChargeId)
        assertNull(viewModel.content().coordinatorId)
        assertFalse(viewModel.content().canSubmit)
        viewModel.submit()
        testScheduler.advanceUntilIdle()
        assertEquals(emptyList(), repository.submitted)

        viewModel.chooseTechnicianInCharge("t2")
        assertFalse(viewModel.content().canSubmit)
        // The same person may sign both lines
        viewModel.chooseCoordinator("t1")
        assertTrue(viewModel.content().canSubmit)
        // Only someone offered can be chosen
        viewModel.chooseCoordinator("nobody")
        assertEquals("t1", viewModel.content().coordinatorId)

        viewModel.submit()
        testScheduler.advanceUntilIdle()
        val submission = repository.submitted.single()
        assertEquals("t2", submission.technicianInChargeId)
        assertEquals("t1", submission.coordinatorId)
    }

    @Test
    fun conclude_noSigners_leavesThoseLinesBlank_andStillSubmits() = runTest(dispatcher) {
        repository.signersResult = LoadResult.Loaded(Signers(emptyList(), emptyList()))
        val viewModel = signingViewModel()

        assertEquals(emptyList(), viewModel.content().techniciansInCharge)
        assertEquals(emptyList(), viewModel.content().coordinators)
        viewModel.setTechnicianSignature("M1 1")
        viewModel.setCustomerSignature("M2 2")
        viewModel.setCustomerName("Sofia Silva")
        assertTrue(viewModel.content().canSubmit)

        viewModel.submit()
        testScheduler.advanceUntilIdle()
        val submission = repository.submitted.single()
        assertNull(submission.technicianInChargeId)
        assertNull(submission.coordinatorId)
        assertEquals(ConcludeStep.SUBMITTED, viewModel.content().step)
    }

    @Test
    fun conclude_withASavedSignature_usesIt_andNeedsNoPad() = runTest(dispatcher) {
        auth.signIn(testUser.copy(hasSignature = true, signature = "M9 9"))
        auth.currentUserResult = CurrentUserResult.Success(testUser.copy(hasSignature = true, signature = "M9 9"))
        val viewModel = signingViewModel()

        assertEquals("M9 9", viewModel.content().savedTechnicianSignature)
        viewModel.setCustomerSignature("M2 2")
        viewModel.setCustomerName("Sofia Silva")
        assertTrue(viewModel.content().canSubmit)

        viewModel.submit()
        testScheduler.advanceUntilIdle()
        val submission = repository.submitted.single()
        assertTrue(submission.savedTechnicianSignature)
        assertEquals("M9 9", submission.technicianSignature)
    }

    @Test
    fun conclude_online_takesTheSavedSignatureTheServerHolds() = runTest(dispatcher) {
        // Saved from another device since this one last heard from the server
        auth.signIn(testUser)
        auth.currentUserResult = CurrentUserResult.Success(testUser.copy(hasSignature = true, signature = "M8 8"))
        val viewModel = signingViewModel()

        assertEquals("M8 8", viewModel.content().savedTechnicianSignature)
    }

    @Test
    fun conclude_offline_takesTheSavedSignatureKeptWithTheSession() = runTest(dispatcher) {
        auth.signIn(testUser.copy(hasSignature = true, signature = "M9 9"))
        auth.currentUserResult = CurrentUserResult.NoConnection
        val viewModel = signingViewModel()

        assertEquals("M9 9", viewModel.content().savedTechnicianSignature)
    }

    @Test
    fun conclude_aVisitConcludedAgain_keepsWhatWasSigned() = runTest(dispatcher) {
        // Its submission was refused for its signers: the customer signed on site and is gone
        val approved = testVisitExtinguisher("e1", VisitExtinguisherStatus.APPROVED, VisitRecord(result = VisitResult.APPROVED))
        auth.signIn(testUser)
        repository.visit = testVisit(approved).copy(
            signatures = VisitSignatures("M1 1", null, null, "M2 2", "Sofia Silva"), submittedBy = UserRef(testUser.id, testUser.name),
        )
        val viewModel = concludeViewModel()
        testScheduler.advanceUntilIdle()

        val content = viewModel.content()
        assertEquals("M1 1", content.technicianSignature)
        assertEquals("M2 2", content.customerSignature)
        assertEquals("Sofia Silva", content.customerName)
    }

    @Test
    fun conclude_again_byAnotherTechnician_keepsOnlyWhatTheCustomerSigned() = runTest(dispatcher) {
        val approved = testVisitExtinguisher("e1", VisitExtinguisherStatus.APPROVED, VisitRecord(result = VisitResult.APPROVED))
        auth.signIn(testUser)
        repository.visit = testVisit(approved).copy(
            signatures = VisitSignatures("M1 1", null, null, "M2 2", "Sofia Silva"), submittedBy = UserRef("someone-else", "Bruno Dias"),
        )
        val viewModel = concludeViewModel()
        testScheduler.advanceUntilIdle()

        val content = viewModel.content()
        assertEquals("", content.technicianSignature)
        assertEquals("M2 2", content.customerSignature)
        assertEquals("Sofia Silva", content.customerName)
    }

    @Test
    fun conclude_namesTheSignedInTechnician_notWhoOpenedTheVisit() = runTest(dispatcher) {
        auth.signIn(testUser)
        val viewModel = signingViewModel()

        assertEquals("Ana Mendes", viewModel.content().visit.technician.name)
        assertEquals("Ana Silva", viewModel.content().technicianName)
    }

    @Test
    fun conclude_aSavedSignatureArrivingLate_neverReplacesTheOneDrawn() = runTest(dispatcher) {
        auth.signIn(testUser)
        auth.currentUserGate = CompletableDeferred()
        auth.currentUserResult = CurrentUserResult.Success(testUser.copy(hasSignature = true, signature = "M8 8"))
        val viewModel = signingViewModel()
        viewModel.setTechnicianSignature("M1 1")

        auth.currentUserGate?.complete(Unit)
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.content().usesSavedSignature)
        viewModel.setCustomerSignature("M2 2")
        viewModel.setCustomerName("Sofia Silva")
        viewModel.submit()
        testScheduler.advanceUntilIdle()
        val submission = repository.submitted.single()
        assertEquals("M1 1", submission.technicianSignature)
        assertFalse(submission.savedTechnicianSignature)
    }

    @Test
    fun conclude_aSavedSignatureArrivingWhileThePadIsOpen_waitsForIt() = runTest(dispatcher) {
        auth.signIn(testUser)
        auth.currentUserGate = CompletableDeferred()
        auth.currentUserResult = CurrentUserResult.Success(testUser.copy(hasSignature = true, signature = "M8 8"))
        val viewModel = signingViewModel()
        viewModel.setTechnicianSigning(true)

        auth.currentUserGate?.complete(Unit)
        testScheduler.advanceUntilIdle()

        // The pad stays, even with no stroke finished yet
        assertFalse(viewModel.content().usesSavedSignature)
        viewModel.setTechnicianSignature("M1 1")
        viewModel.setTechnicianSigning(false)
        assertEquals("M1 1", viewModel.content().technicianSignatureUsed)
        // Cleared, with the pad closed, the saved one is used
        viewModel.setTechnicianSignature("")
        assertEquals("M8 8", viewModel.content().technicianSignatureUsed)
    }

    @Test
    fun conclude_loadedAgain_refreshesTheVisit_andKeepsWhatWasSignedAndChosen() = runTest(dispatcher) {
        repository.signersResult = LoadResult.Loaded(Signers(listOf(ana, rui), listOf(carla, ana)))
        val viewModel = signingViewModel()
        viewModel.setTechnicianSignature("M1 1")
        viewModel.setCustomerSignature("M2 2")
        viewModel.setCustomerName("Sofia Silva")
        viewModel.chooseTechnicianInCharge("t2")
        viewModel.chooseCoordinator("c1")
        assertTrue(viewModel.back())
        repository.visit = repository.visit.copy(visitDate = CalendarDate(2026, 11, 12))

        viewModel.load()
        // Never back to the loading state, which would drop them
        assertIs<VisitConcludeUiState.Content>(viewModel.uiState.value)
        testScheduler.advanceUntilIdle()

        val content = viewModel.content()
        assertEquals(CalendarDate(2026, 11, 12), content.visit.visitDate)
        assertEquals(ConcludeStep.SUMMARY, content.step)
        assertEquals(listOf("M1 1", "M2 2", "Sofia Silva"), listOf(content.technicianSignature, content.customerSignature, content.customerName))
        assertEquals(listOf("t2", "c1"), listOf(content.technicianInChargeId, content.coordinatorId))
        viewModel.toSignatures()
        assertTrue(viewModel.content().canSubmit)

        // A failed refresh keeps them too
        repository.loadError = LoadResult.NoConnection
        viewModel.back()
        viewModel.load()
        testScheduler.advanceUntilIdle()
        assertEquals("M2 2", viewModel.content().customerSignature)
    }

    @Test
    fun conclude_aFailedSubmission_keepsWhatTheServerAnsweredMeanwhile() = runTest(dispatcher) {
        auth.signIn(testUser.copy(hasSignature = true, signature = "M9 9"))
        auth.currentUserGate = CompletableDeferred()
        auth.currentUserResult = CurrentUserResult.Success(testUser.copy(hasSignature = true, signature = "M8 8"))
        repository.signersOnDeviceResult = Signers(listOf(ana), emptyList())
        repository.signersGate = CompletableDeferred()
        val viewModel = signingViewModel()
        viewModel.setCustomerSignature("M2 2")
        viewModel.setCustomerName("Sofia Silva")
        repository.submitGate = CompletableDeferred()
        repository.failNext = VisitError.NO_CONNECTION
        viewModel.submit()
        testScheduler.advanceUntilIdle()

        // Both answers arrive while the submission is being sent
        repository.signersResult = LoadResult.Loaded(Signers(listOf(rui), emptyList()))
        repository.signersGate?.complete(Unit)
        auth.currentUserGate?.complete(Unit)
        testScheduler.advanceUntilIdle()
        repository.submitGate?.complete(Unit)
        testScheduler.advanceUntilIdle()

        val content = viewModel.content()
        assertEquals(VisitError.NO_CONNECTION, content.error)
        assertFalse(content.submitting)
        assertEquals("M8 8", content.savedTechnicianSignature)
        assertEquals("t2", content.technicianInChargeId)
    }

    @Test
    fun conclude_withNoSavedSignature_needsThePad() = runTest(dispatcher) {
        auth.signIn(testUser)
        val viewModel = signingViewModel()

        assertNull(viewModel.content().savedTechnicianSignature)
        viewModel.setCustomerSignature("M2 2")
        viewModel.setCustomerName("Sofia Silva")
        assertFalse(viewModel.content().canSubmit)
        viewModel.setTechnicianSignature("M1 1")
        assertTrue(viewModel.content().canSubmit)

        viewModel.submit()
        testScheduler.advanceUntilIdle()
        assertFalse(repository.submitted.single().savedTechnicianSignature)
    }

    @Test
    fun conclude_aSignerRefused_reloadsTheSignersToChooseAgain() = runTest(dispatcher) {
        repository.signersResult = LoadResult.Loaded(Signers(listOf(ana), emptyList()))
        val viewModel = signingViewModel()
        viewModel.setTechnicianSignature("M1 1")
        viewModel.setCustomerSignature("M2 2")
        viewModel.setCustomerName("Sofia Silva")

        // Ana can no longer sign; Rui can
        repository.signersResult = LoadResult.Loaded(Signers(listOf(rui), emptyList()))
        repository.failNext = VisitError.INVALID_SIGNER
        viewModel.submit()
        testScheduler.advanceUntilIdle()

        assertEquals(VisitError.INVALID_SIGNER, viewModel.content().error)
        assertEquals(ConcludeStep.SIGNATURES, viewModel.content().step)
        assertEquals(listOf(rui), viewModel.content().techniciansInCharge)
        assertEquals("t2", viewModel.content().technicianInChargeId)
        // What was signed stays
        assertEquals("Sofia Silva", viewModel.content().customerName)
    }

    @Test
    fun conclude_isShownBeforeTheServerAnswers_withTheSignersOnTheDevice() = runTest(dispatcher) {
        auth.signIn(testUser.copy(hasSignature = true, signature = "M9 9"))
        auth.currentUserGate = CompletableDeferred()
        repository.signersGate = CompletableDeferred()
        repository.signersOnDeviceResult = Signers(listOf(ana), listOf(carla))
        val viewModel = signingViewModel()

        // The server has not answered: the device's signers and the signature kept with the session
        assertEquals(listOf(ana), viewModel.content().techniciansInCharge)
        assertEquals("t1", viewModel.content().technicianInChargeId)
        assertEquals("M9 9", viewModel.content().savedTechnicianSignature)
        assertFalse(viewModel.content().signersLoading)

        // Then it answers: Ana can no longer sign, Rui can; the saved signature was replaced elsewhere
        repository.signersResult = LoadResult.Loaded(Signers(listOf(rui), listOf(carla)))
        auth.currentUserResult = CurrentUserResult.Success(testUser.copy(hasSignature = true, signature = "M8 8"))
        repository.signersGate?.complete(Unit)
        auth.currentUserGate?.complete(Unit)
        testScheduler.advanceUntilIdle()

        assertEquals("t2", viewModel.content().technicianInChargeId)
        assertEquals("M8 8", viewModel.content().savedTechnicianSignature)
    }

    @Test
    fun conclude_freshSigners_dropARefusedChoice_keepAValidOne_andWhatWasDrawn() = runTest(dispatcher) {
        repository.signersGate = CompletableDeferred()
        repository.signersOnDeviceResult = Signers(listOf(ana, rui), listOf(carla, ana))
        val viewModel = signingViewModel()
        viewModel.chooseTechnicianInCharge("t1")
        viewModel.chooseCoordinator("c1")
        viewModel.setCustomerSignature("M2 2")
        viewModel.setCustomerName("Sofia Silva")

        val tiago = Signer("t3", "Tiago Responsável", "M4 4")
        repository.signersResult = LoadResult.Loaded(Signers(listOf(rui, tiago), listOf(carla, rui)))
        repository.signersGate?.complete(Unit)
        testScheduler.advanceUntilIdle()

        val content = viewModel.content()
        assertNull(content.technicianInChargeId)
        assertEquals("c1", content.coordinatorId)
        assertEquals("M2 2", content.customerSignature)
        assertEquals("Sofia Silva", content.customerName)
        assertEquals(ConcludeStep.SIGNATURES, content.step)
    }

    @Test
    fun conclude_withNoSignersOnTheDevice_onlyTheSignerSectionsWait() = runTest(dispatcher) {
        repository.signersGate = CompletableDeferred()
        repository.signersResult = LoadResult.NoConnection
        val viewModel = signingViewModel()

        assertTrue(viewModel.content().signersLoading)
        viewModel.setTechnicianSignature("M1 1")
        viewModel.setCustomerSignature("M2 2")
        viewModel.setCustomerName("Sofia Silva")
        assertFalse(viewModel.content().canSubmit)

        repository.signersGate?.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.content().signersLoading)
        assertTrue(viewModel.content().signersFailed)
        // Concluding is allowed, with those lines blank; the screen says so and still offers the retry
        assertTrue(viewModel.content().canSubmit)

        repository.signersGate = null
        repository.signersResult = LoadResult.Loaded(Signers(listOf(ana), emptyList()))
        viewModel.retrySigners()
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.content().signersFailed)
        assertEquals("t1", viewModel.content().technicianInChargeId)
        assertTrue(viewModel.content().canSubmit)
    }

    @Test
    fun conclude_whenTheSignersCannotBeObtained_submitsWithTheirLinesBlank() = runTest(dispatcher) {
        repository.signersResult = LoadResult.NoConnection
        val viewModel = signingViewModel()
        viewModel.setTechnicianSignature("M1 1")
        viewModel.setCustomerSignature("M2 2")
        viewModel.setCustomerName("Sofia Silva")
        assertTrue(viewModel.content().signersFailed)

        viewModel.submit()
        testScheduler.advanceUntilIdle()

        assertEquals(ConcludeStep.SUBMITTED, viewModel.content().step)
        val submission = repository.submitted.single()
        assertNull(submission.technicianInChargeId)
        assertNull(submission.coordinatorId)
    }

    @Test
    fun conclude_aSubmittedVisitOpensOnItsState() = runTest(dispatcher) {
        repository.visit = testVisit(testVisitExtinguisher("e1", VisitExtinguisherStatus.APPROVED), status = VisitStatus.SUBMITTED, blockers = emptyList())
        val viewModel = concludeViewModel()
        testScheduler.advanceUntilIdle()
        assertIs<VisitConcludeUiState.Content>(viewModel.uiState.value)
        assertEquals(ConcludeStep.SUBMITTED, (viewModel.uiState.value as VisitConcludeUiState.Content).step)
    }

    @Test
    fun signatureStrokes_roundTripThroughSvgPathData() {
        val path = appendStroke(appendStroke("", listOf(Offset(10f, 20f), Offset(12.4f, 22.6f))), listOf(Offset(700f, -5f), Offset(30f, 40f)))
        assertEquals("M10 20 L12 23 M600 0 L30 40", path)
        assertEquals(listOf(listOf(Offset(10f, 20f), Offset(12f, 23f)), listOf(Offset(600f, 0f), Offset(30f, 40f))), parseStrokes(path))
    }
}
