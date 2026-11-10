package com.ricardofrango.firebook.presentation.extinguisher

import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSummary
import com.ricardofrango.firebook.extinguishers.domain.InstallationOption
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeError
import com.ricardofrango.firebook.presentation.customers.LoadError

/** State of an extinguisher's details. */
sealed interface ExtinguisherDetailsUiState {
    data object Loading : ExtinguisherDetailsUiState
    data class Error(val error: LoadError) : ExtinguisherDetailsUiState
    data class Content(val extinguisher: Extinguisher) : ExtinguisherDetailsUiState
}

/** The registry change being confirmed, from "Mais ações". [working] while the server is asked; [error] when it refused. */
sealed interface StatusDialog {
    val working: Boolean
    val error: StatusChangeError?

    /** "Retirar temporariamente", with an optional reason. */
    data class Remove(val reason: String = "", override val working: Boolean = false, override val error: StatusChangeError? = null) : StatusDialog

    data class Reactivate(override val working: Boolean = false, override val error: StatusChangeError? = null) : StatusDialog

    /** "Abater", with a required reason. */
    data class Scrap(val reason: String = "", override val working: Boolean = false, override val error: StatusChangeError? = null) : StatusDialog

    /**
     * "Substituir": choose another active extinguisher of the installation. [candidates] is null while loading;
     * [loadError] when they could not be loaded.
     */
    data class Replace(
        val query: String = "",
        val candidates: List<ExtinguisherSummary>? = null,
        val loadError: LoadError? = null,
        val selectedId: String? = null,
        override val working: Boolean = false,
        override val error: StatusChangeError? = null,
    ) : StatusDialog {
        /** The candidates whose number or serial number contains [query]. */
        val shown: List<ExtinguisherSummary>
            get() = candidates.orEmpty().filter { c ->
                query.isBlank() || listOfNotNull(c.number, c.serialNumber).any { it.contains(query.trim(), ignoreCase = true) }
            }
    }

    /** "Transferir": search an installation by customer or name. [options] is null until something is searched. */
    data class Transfer(
        val query: String = "",
        val options: List<InstallationOption>? = null,
        val searching: Boolean = false,
        val loadError: LoadError? = null,
        val selectedId: String? = null,
        override val working: Boolean = false,
        override val error: StatusChangeError? = null,
    ) : StatusDialog
}
