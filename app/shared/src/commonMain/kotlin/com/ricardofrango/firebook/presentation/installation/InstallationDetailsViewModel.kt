package com.ricardofrango.firebook.presentation.installation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.presentation.customers.LoadError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** An installation with its customer and usual technician. */
class InstallationDetailsViewModel(
    private val installationId: String,
    private val getInstallationUseCase: GetInstallationUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<InstallationDetailsUiState>(InstallationDetailsUiState.Loading)
    val uiState: StateFlow<InstallationDetailsUiState> = _uiState.asStateFlow()

    /** The loaded installation, for the edit form. */
    val installation: Installation? get() = (_uiState.value as? InstallationDetailsUiState.Content)?.installation

    init {
        refresh()
    }

    fun refresh(quietly: Boolean = false) {
        if (!quietly || _uiState.value !is InstallationDetailsUiState.Content) _uiState.value = InstallationDetailsUiState.Loading
        viewModelScope.launch {
            _uiState.value = when (val result = getInstallationUseCase(installationId)) {
                is LoadResult.Loaded -> InstallationDetailsUiState.Content(result.value)
                LoadResult.NotFound -> InstallationDetailsUiState.Error(LoadError.NOT_FOUND)
                LoadResult.NoConnection -> InstallationDetailsUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.UnexpectedError -> InstallationDetailsUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }
}
