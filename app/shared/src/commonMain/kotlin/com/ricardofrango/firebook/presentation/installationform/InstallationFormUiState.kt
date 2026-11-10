package com.ricardofrango.firebook.presentation.installationform

import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.customers.domain.SaveError

/** State of the new installation and edit installation form. The typed values are in `InstallationFormViewModel.draft`. */
sealed interface InstallationFormUiState {
    data object Idle : InstallationFormUiState
    data object Saving : InstallationFormUiState
    data class Error(val error: SaveError) : InstallationFormUiState

    /** Saved; the form closes. */
    data class Saved(val installation: Installation) : InstallationFormUiState
}
