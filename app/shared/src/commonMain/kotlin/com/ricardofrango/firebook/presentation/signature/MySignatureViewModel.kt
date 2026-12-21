package com.ricardofrango.firebook.presentation.signature

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.auth.domain.CurrentUserResult
import com.ricardofrango.firebook.auth.domain.GetCurrentUserUseCase
import com.ricardofrango.firebook.auth.domain.SaveSignatureResult
import com.ricardofrango.firebook.auth.domain.SaveSignatureUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * "A minha assinatura": shows the signed-in user's saved signature and saves a new one, drawn once and then used on
 * every maintenance they conclude. Online only: the signature lives on the server.
 */
class MySignatureViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val saveSignatureUseCase: SaveSignatureUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MySignatureUiState())
    val uiState: StateFlow<MySignatureUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** Loads the saved signature from the server. */
    fun load() {
        _uiState.value = _uiState.value.copy(loading = true, error = null)
        viewModelScope.launch {
            _uiState.value = when (val result = getCurrentUserUseCase()) {
                is CurrentUserResult.Success -> _uiState.value.copy(
                    loading = false,
                    loaded = true,
                    saved = result.user.signature?.takeIf { result.user.hasSignature && it.isNotBlank() },
                )
                CurrentUserResult.NoConnection -> _uiState.value.copy(loading = false, error = MySignatureError.NO_CONNECTION)
                CurrentUserResult.UnexpectedError -> _uiState.value.copy(loading = false, error = MySignatureError.UNEXPECTED)
                // The app is already returning to login
                CurrentUserResult.SignedOut -> _uiState.value.copy(loading = false)
            }
        }
    }

    /** The pad changed the new signature to [path] (blank when cleared). */
    fun onDraftChange(path: String) {
        _uiState.value = _uiState.value.copy(draft = path, justSaved = false, error = null)
    }

    /** Saves the drawn signature in place of the saved one. */
    fun save() {
        val current = _uiState.value
        if (current.saving || current.draft.isBlank()) return
        _uiState.value = current.copy(saving = true, error = null, justSaved = false)
        viewModelScope.launch {
            val draft = current.draft
            _uiState.value = when (saveSignatureUseCase(draft)) {
                SaveSignatureResult.Saved -> _uiState.value.copy(saving = false, saved = draft, draft = "", justSaved = true)
                SaveSignatureResult.Missing -> _uiState.value.copy(saving = false)
                SaveSignatureResult.TooLong -> _uiState.value.copy(saving = false, error = MySignatureError.TOO_LONG)
                SaveSignatureResult.NoConnection -> _uiState.value.copy(saving = false, error = MySignatureError.NO_CONNECTION)
                SaveSignatureResult.UnexpectedError -> _uiState.value.copy(saving = false, error = MySignatureError.UNEXPECTED)
            }
        }
    }
}
