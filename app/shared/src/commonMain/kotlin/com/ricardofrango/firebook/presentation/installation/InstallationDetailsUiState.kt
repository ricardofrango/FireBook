package com.ricardofrango.firebook.presentation.installation

import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSummary
import com.ricardofrango.firebook.presentation.customers.LoadError

/** State of an installation's details. */
sealed interface InstallationDetailsUiState {
    data object Loading : InstallationDetailsUiState
    data class Error(val error: LoadError) : InstallationDetailsUiState
    data class Content(val installation: Installation) : InstallationDetailsUiState
}

/** The installation's extinguishers, shown in a section of its details. */
sealed interface InstallationExtinguishers {
    data object Loading : InstallationExtinguishers
    data class Error(val error: LoadError) : InstallationExtinguishers

    /**
     * @property count How many are in the installation now (transferred ones not counted).
     * @property hasMore Whether the list has more than [first].
     */
    data class Loaded(val first: List<ExtinguisherSummary>, val count: Int, val hasMore: Boolean = false) : InstallationExtinguishers
}
