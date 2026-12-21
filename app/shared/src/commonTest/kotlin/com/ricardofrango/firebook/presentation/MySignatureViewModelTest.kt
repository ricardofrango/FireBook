package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.GetCurrentUserUseCase
import com.ricardofrango.firebook.auth.domain.SaveSignatureResult
import com.ricardofrango.firebook.auth.domain.SaveSignatureUseCase
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.presentation.signature.MySignatureError
import com.ricardofrango.firebook.presentation.signature.MySignatureUiState
import com.ricardofrango.firebook.presentation.signature.MySignatureViewModel
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MySignatureViewModelTest : ViewModelTest() {

    private val saved = "M10 20 L30 40"
    private val drawn = "M50 60 L70 80"
    private val repository = FakeAuthRepository()

    private fun viewModel() = MySignatureViewModel(GetCurrentUserUseCase(repository), SaveSignatureUseCase(repository))

    private fun withSavedSignature() {
        repository.currentUserResult = CurrentUserResult.Success(testUser.copy(hasSignature = true, signature = saved))
    }

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    @Test
    fun loadsTheSavedSignature() = runTest(dispatcher) {
        withSavedSignature()
        val viewModel = viewModel()
        assertEquals(MySignatureUiState(loading = true), viewModel.uiState.value)

        testScheduler.advanceUntilIdle()

        assertEquals(MySignatureUiState(loading = false, loaded = true, saved = saved), viewModel.uiState.value)
    }

    @Test
    fun noSignatureSavedYet() = runTest(dispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        assertEquals(MySignatureUiState(loading = false, loaded = true), viewModel.uiState.value)
    }

    @Test
    fun offline_saysSo_andLoadsOnRetry() = runTest(dispatcher) {
        repository.currentUserResult = CurrentUserResult.NoConnection
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(MySignatureUiState(loading = false, error = MySignatureError.NO_CONNECTION), viewModel.uiState.value)

        withSavedSignature()
        viewModel.load()
        testScheduler.advanceUntilIdle()
        assertEquals(MySignatureUiState(loading = false, loaded = true, saved = saved), viewModel.uiState.value)
    }

    @Test
    fun savesTheFirstSignature() = runTest(dispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onDraftChange(drawn)
        viewModel.save()
        assertTrue(viewModel.uiState.value.saving)
        // A second tap while saving is ignored
        viewModel.save()
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(drawn), repository.savedSignatures)
        assertEquals(MySignatureUiState(loading = false, loaded = true, saved = drawn, justSaved = true), viewModel.uiState.value)
    }

    @Test
    fun replacesTheSavedSignature() = runTest(dispatcher) {
        withSavedSignature()
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.onDraftChange(drawn)
        assertEquals(saved, viewModel.uiState.value.saved)
        viewModel.save()
        testScheduler.advanceUntilIdle()

        assertEquals(drawn, viewModel.uiState.value.saved)
        assertEquals("", viewModel.uiState.value.draft)
    }

    @Test
    fun savingNothing_doesNotCallTheServer() = runTest(dispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.save()
        testScheduler.advanceUntilIdle()

        assertTrue(repository.savedSignatures.isEmpty())
    }

    @Test
    fun saveErrors_keepTheDrawing_andAreClearedByDrawingAgain() = runTest(dispatcher) {
        withSavedSignature()
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onDraftChange(drawn)

        val cases = mapOf(
            SaveSignatureResult.NoConnection to MySignatureError.NO_CONNECTION,
            SaveSignatureResult.TooLong to MySignatureError.TOO_LONG,
            SaveSignatureResult.UnexpectedError to MySignatureError.UNEXPECTED,
        )
        cases.forEach { (result, error) ->
            repository.saveSignatureResult = result
            viewModel.save()
            testScheduler.advanceUntilIdle()
            assertEquals(MySignatureUiState(loading = false, loaded = true, saved = saved, draft = drawn, error = error), viewModel.uiState.value)
        }

        viewModel.onDraftChange("")
        assertEquals(MySignatureUiState(loading = false, loaded = true, saved = saved), viewModel.uiState.value)
    }
}
