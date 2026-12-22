package com.ricardofrango.firebook.presentation.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.auth.domain.SaveSignatureResult
import com.ricardofrango.firebook.auth.domain.SaveSignatureUseCase
import com.ricardofrango.firebook.auth.domain.TECHNICIAN_PROFILES
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.offline.PendingOfflineChanges
import com.ricardofrango.firebook.presentation.theme.ThemeChoice
import com.ricardofrango.firebook.presentation.theme.ThemeSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * "A minha conta" and the avatar that opens it: who is signed in, their signature, the theme of this device, and logout.
 * When the session ends the app returns to login (see AppViewModel).
 *
 * The saved signature is the one kept with the session, so it shows with no connection; saving a new one needs the
 * server. Logout is refused while changes made offline wait on the device ([logoutBlocked], see [LogoutGuard]).
 */
class AccountViewModel(
    observeSignedInUserUseCase: ObserveSignedInUserUseCase,
    logoutUseCase: LogoutUseCase,
    pendingOfflineChanges: PendingOfflineChanges,
    private val saveSignatureUseCase: SaveSignatureUseCase,
    private val themeSettings: ThemeSettings,
    config: AppConfig,
) : ViewModel() {

    /** Null until the user is loaded (the dashboard loads it after a restart). */
    val user: StateFlow<AuthUser?> = observeSignedInUserUseCase()

    private val _uiState = MutableStateFlow(
        AccountUiState(theme = themeSettings.choice.value, version = config.appVersion, environment = config.environment).withUser(user.value),
    )
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    private val guard = LogoutGuard(pendingOfflineChanges, logoutUseCase, viewModelScope)

    /** While logout is refused: how many changes wait and whether they can be sent now. Null otherwise. */
    val logoutBlocked: StateFlow<LogoutBlocked?> = guard.blocked

    /** Why the last logout did not end the session: it needs a connection, or the server failed. Null otherwise. */
    val logoutError: StateFlow<LogoutError?> = guard.error

    init {
        viewModelScope.launch { user.collect { user -> _uiState.update { it.withUser(user) } } }
        viewModelScope.launch { themeSettings.choice.collect { theme -> _uiState.update { it.copy(theme = theme) } } }
        viewModelScope.launch {
            pendingOfflineChanges.changes.collect { changes ->
                _uiState.update { it.copy(pendingMine = changes.mine, othersWaiting = changes.others > 0) }
            }
        }
        viewModelScope.launch {
            pendingOfflineChanges.online.collect { online ->
                _uiState.update { it.copy(online = online, signature = it.signature.copy(online = online)) }
            }
        }
    }

    private fun AccountUiState.withUser(user: AuthUser?) = copy(
        user = user,
        showsOfflineData = user?.holdsAny(TECHNICIAN_PROFILES) == true,
        signature = signature.copy(saved = user?.signature?.takeIf { user.hasSignature && it.isNotBlank() }),
    )

    /** The pad was closed with [path] drawn: saves it in place of the saved signature. Blank or while saving: nothing. */
    fun sign(path: String) {
        if (path.isBlank() || _uiState.value.signature.saving) return
        save(path)
    }

    /** "Tentar novamente" after a failed save: sends the same drawing again. */
    fun retrySignature() {
        val signature = _uiState.value.signature
        if (signature.draft.isBlank() || signature.saving) return
        save(signature.draft)
    }

    private fun save(path: String) {
        updateSignature { it.copy(draft = path, saving = true, justSaved = false, error = null) }
        viewModelScope.launch {
            val result = saveSignatureUseCase(path)
            updateSignature {
                when (result) {
                    SaveSignatureResult.Saved -> it.copy(saved = path, draft = "", saving = false, justSaved = true)
                    SaveSignatureResult.Missing -> it.copy(draft = "", saving = false)
                    SaveSignatureResult.TooLong -> it.copy(draft = "", saving = false, error = SignatureError.TOO_LONG)
                    SaveSignatureResult.NoConnection -> it.copy(saving = false, error = SignatureError.NO_CONNECTION)
                    SaveSignatureResult.UnexpectedError -> it.copy(saving = false, error = SignatureError.UNEXPECTED)
                }
            }
        }
    }

    /**
     * The screen was left: its banners ("Assinatura guardada.", a failed save) and an unsaved drawing are dropped, so the
     * next visit starts clean. One view model serves the whole session. A save still running is left to finish.
     */
    fun leaveScreen() = updateSignature { if (it.saving) it else it.copy(draft = "", justSaved = false, error = null) }

    private fun updateSignature(change: (SignatureUiState) -> SignatureUiState) =
        _uiState.update { it.copy(signature = change(it.signature)) }

    /** "Aparência": applies [choice] to the whole app at once and keeps it on this device. */
    fun chooseTheme(choice: ThemeChoice) = themeSettings.choose(choice)

    /** "Terminar sessão": logs out through the server, or refuses while changes wait to be sent or with no connection. */
    fun logout(): Job = guard.logout()

    /** "Enviar agora" on the refusal: a sync pass. */
    fun sendNow(): Job? = guard.sendNow()

    fun dismissLogoutBlocked() = guard.dismiss()
}
