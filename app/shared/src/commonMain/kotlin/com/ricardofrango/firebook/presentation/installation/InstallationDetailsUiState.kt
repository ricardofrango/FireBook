package com.ricardofrango.firebook.presentation.installation

import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.presentation.customers.LoadError

/** State of an installation's details. */
sealed interface InstallationDetailsUiState {
    data object Loading : InstallationDetailsUiState
    data class Error(val error: LoadError) : InstallationDetailsUiState
    data class Content(val installation: Installation) : InstallationDetailsUiState
}
