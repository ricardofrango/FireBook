package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.auth.FakeAuthRepository
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.auth.domain.SaveSignatureResult
import com.ricardofrango.firebook.auth.domain.SaveSignatureUseCase
import com.ricardofrango.firebook.auth.testUser
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.config.Environment
import com.ricardofrango.firebook.offline.FakePendingOfflineChanges
import com.ricardofrango.firebook.presentation.account.AccountViewModel
import com.ricardofrango.firebook.presentation.account.LogoutBlocked
import com.ricardofrango.firebook.presentation.account.SignatureError
import com.ricardofrango.firebook.presentation.account.SignatureUiState
import com.ricardofrango.firebook.presentation.theme.ThemeChoice
import com.ricardofrango.firebook.presentation.theme.ThemeSettings
import com.ricardofrango.firebook.settings.InMemoryDeviceSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountViewModelTest : ViewModelTest() {

    private val saved = "M10 20 L30 40"
    private val drawn = "M50 60 L70 80"
    private val repository = FakeAuthRepository()
    private val settings = InMemoryDeviceSettings()
    private val theme = ThemeSettings(settings)

    private fun viewModel(
        user: AuthUser = testUser,
        pending: FakePendingOfflineChanges = FakePendingOfflineChanges(),
    ): AccountViewModel {
        repository.isSignedIn.value = true
        repository.signedInUser.value = user
        return AccountViewModel(
            ObserveSignedInUserUseCase(repository),
            LogoutUseCase(repository),
            pending,
            SaveSignatureUseCase(repository),
            theme,
            AppConfig.create("stg", "https://stg.example.com", appVersion = "2.4.0 (318)"),
        )
    }

    @BeforeTest
    fun before() = setUp()

    @AfterTest
    fun after() = tearDown()

    // Header

    @Test
    fun profileSummary_isTheSignedInUser_withEveryProfile() = runTest(dispatcher) {
        val user = testUser.copy(roles = setOf(Role.COORDINATOR_TECHNICIAN, Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN))
        val viewModel = viewModel(user)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(user, state.user)
        assertEquals(Environment.STG, state.environment)
        assertEquals("2.4.0 (318)", state.version)
    }

    // "Dados offline": technician profiles only

    @Test
    fun offlineData_isShownToTechnicianProfiles() = runTest(dispatcher) {
        val viewModel = viewModel(testUser.copy(roles = setOf(Role.MAINTENANCE_TECHNICIAN)))
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.showsOfflineData)
    }

    @Test
    fun offlineData_isShownWhenOneOfSeveralProfilesIsATechnicians() = runTest(dispatcher) {
        val viewModel = viewModel(testUser.copy(roles = setOf(Role.ADMINISTRATOR, Role.TECHNICIAN_IN_CHARGE)))
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.showsOfflineData)
    }

    @Test
    fun offlineData_isNotShownToAnAdministrator() = runTest(dispatcher) {
        val viewModel = viewModel(testUser.copy(roles = setOf(Role.ADMINISTRATOR)))
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.uiState.value.showsOfflineData)
    }

    // "Assinatura"

    @Test
    fun signature_saved_isTheOneKeptWithTheSession() = runTest(dispatcher) {
        val viewModel = viewModel(testUser.copy(hasSignature = true, signature = saved))
        testScheduler.advanceUntilIdle()

        assertEquals(SignatureUiState(saved = saved), viewModel.uiState.value.signature)
        assertTrue(viewModel.uiState.value.signature.canSign)
    }

    @Test
    fun signature_none() = runTest(dispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        assertEquals(SignatureUiState(), viewModel.uiState.value.signature)
    }

    @Test
    fun signature_drawn_isSaved_showingSavingMeanwhile() = runTest(dispatcher) {
        val viewModel = viewModel(testUser.copy(hasSignature = true, signature = saved))
        testScheduler.advanceUntilIdle()

        viewModel.sign(drawn)
        // Saving: the drawing is shown and no other can be started
        val saving = viewModel.uiState.value.signature
        assertEquals(SignatureUiState(saved = saved, draft = drawn, saving = true), saving)
        assertFalse(saving.canSign)
        viewModel.sign("M1 1 L2 2")
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(drawn), repository.savedSignatures)
        assertEquals(SignatureUiState(saved = drawn, justSaved = true), viewModel.uiState.value.signature)
    }

    @Test
    fun signature_blank_isNotSent() = runTest(dispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.sign("  ")
        testScheduler.advanceUntilIdle()

        assertTrue(repository.savedSignatures.isEmpty())
        assertEquals(SignatureUiState(), viewModel.uiState.value.signature)
    }

    @Test
    fun signature_saveError_keepsTheDrawing_andRetrySendsItAgain() = runTest(dispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        repository.saveSignatureResult = SaveSignatureResult.UnexpectedError
        viewModel.sign(drawn)
        testScheduler.advanceUntilIdle()
        assertEquals(SignatureUiState(draft = drawn, error = SignatureError.UNEXPECTED), viewModel.uiState.value.signature)

        repository.saveSignatureResult = SaveSignatureResult.Saved
        viewModel.retrySignature()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(drawn, drawn), repository.savedSignatures)
        assertEquals(SignatureUiState(saved = drawn, justSaved = true), viewModel.uiState.value.signature)
    }

    @Test
    fun signature_tooLong_dropsTheDrawing_toBeDrawnAgain() = runTest(dispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        repository.saveSignatureResult = SaveSignatureResult.TooLong
        viewModel.sign(drawn)
        testScheduler.advanceUntilIdle()

        assertEquals(SignatureUiState(error = SignatureError.TOO_LONG), viewModel.uiState.value.signature)
        assertTrue(viewModel.uiState.value.signature.canSign)
    }

    @Test
    fun signature_withNoConnection_saysSo_andKeepsTheDrawing() = runTest(dispatcher) {
        val viewModel = viewModel(testUser.copy(hasSignature = true, signature = saved))
        testScheduler.advanceUntilIdle()

        repository.saveSignatureResult = SaveSignatureResult.NoConnection
        viewModel.sign(drawn)
        testScheduler.advanceUntilIdle()

        assertEquals(SignatureUiState(saved = saved, draft = drawn, error = SignatureError.NO_CONNECTION), viewModel.uiState.value.signature)
    }

    @Test
    fun offline_theSavedSignatureStays_andSigningWaitsForAConnection() = runTest(dispatcher) {
        val pending = FakePendingOfflineChanges(online = false)
        val viewModel = viewModel(testUser.copy(hasSignature = true, signature = saved), pending)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.online)
        assertEquals(SignatureUiState(saved = saved, online = false), state.signature)
        assertFalse(state.signature.canSign)

        pending.isOnline.value = true
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.signature.canSign)
    }

    @Test
    fun signature_banners_areClearedWhenTheScreenIsLeft() = runTest(dispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.sign(drawn)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.signature.justSaved)
        viewModel.leaveScreen()
        assertEquals(SignatureUiState(saved = drawn), viewModel.uiState.value.signature)

        repository.saveSignatureResult = SaveSignatureResult.UnexpectedError
        viewModel.sign(saved)
        testScheduler.advanceUntilIdle()
        assertEquals(SignatureError.UNEXPECTED, viewModel.uiState.value.signature.error)
        viewModel.leaveScreen()
        assertEquals(SignatureUiState(saved = drawn), viewModel.uiState.value.signature)
    }

    @Test
    fun signature_nextSign_clearsTheLastBanner() = runTest(dispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.sign(drawn)
        testScheduler.advanceUntilIdle()

        repository.saveSignatureResult = SaveSignatureResult.TooLong
        viewModel.sign(saved)
        assertFalse(viewModel.uiState.value.signature.justSaved)
        testScheduler.advanceUntilIdle()
        assertEquals(SignatureUiState(saved = drawn, error = SignatureError.TOO_LONG), viewModel.uiState.value.signature)
    }

    // "Dados offline": the signed-in technician's changes, and whether another technician's wait too

    @Test
    fun offlineData_countsOnlyTheSignedInTechniciansChanges() = runTest(dispatcher) {
        val pending = FakePendingOfflineChanges(pending = 3, others = 2)
        val viewModel = viewModel(pending = pending)
        testScheduler.advanceUntilIdle()

        assertEquals(3, viewModel.uiState.value.pendingMine)
        assertTrue(viewModel.uiState.value.othersWaiting)

        pending.others.value = 0
        pending.pending.value = 0
        testScheduler.advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.pendingMine)
        assertFalse(viewModel.uiState.value.othersWaiting)
    }

    // "Aparência"

    @Test
    fun theme_isTheSystemsUntilChosen() = runTest(dispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(ThemeChoice.SYSTEM, viewModel.uiState.value.theme)
    }

    @Test
    fun theme_chosen_isAppliedAppWide_andKeptOnTheDevice() = runTest(dispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.chooseTheme(ThemeChoice.DARK)
        testScheduler.advanceUntilIdle()

        assertEquals(ThemeChoice.DARK, viewModel.uiState.value.theme)
        // The app's theme follows the same setting at once
        assertEquals(ThemeChoice.DARK, theme.choice.value)
        // And a later run of the app reads it back
        assertEquals(ThemeChoice.DARK, ThemeSettings(settings).choice.value)
    }

    // "Terminar sessão"

    @Test
    fun logout_withChangesWaiting_showsTheWarning_andSendNowRunsASync() = runTest(dispatcher) {
        val pending = FakePendingOfflineChanges(pending = 3, online = true)
        val viewModel = viewModel(pending = pending)

        viewModel.logout()
        testScheduler.advanceUntilIdle()
        assertEquals(LogoutBlocked(mine = 3, othersWaiting = false, online = true, sending = false), viewModel.logoutBlocked.value)
        assertEquals(0, repository.logoutCalls)

        viewModel.sendNow()
        testScheduler.advanceUntilIdle()
        assertEquals(1, pending.passes)
        assertNull(viewModel.logoutBlocked.value)
    }

    @Test
    fun logout_withNothingWaiting_endsTheSession() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.logout()
        testScheduler.advanceUntilIdle()

        assertNull(viewModel.logoutBlocked.value)
        assertEquals(1, repository.logoutCalls)
        assertEquals(false, repository.isSignedIn.value)
    }
}
