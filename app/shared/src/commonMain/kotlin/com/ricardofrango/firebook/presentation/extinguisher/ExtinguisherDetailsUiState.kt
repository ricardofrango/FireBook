package com.ricardofrango.firebook.presentation.extinguisher

import com.ricardofrango.firebook.visits.domain.ExtinguisherHistoryItem

import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherPhoto
import com.ricardofrango.firebook.extinguishers.domain.PhotoError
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

/** The validated visits of the extinguisher, in its "Histórico". */
sealed interface ExtinguisherHistoryState {
    data object Loading : ExtinguisherHistoryState
    data class Error(val error: LoadError) : ExtinguisherHistoryState
    data class Content(val items: List<ExtinguisherHistoryItem>) : ExtinguisherHistoryState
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

/** What a photo slot of "Fotografias" shows. */
sealed interface PhotoSlot {
    /** No photo: "Adicionar foto" for managers, "Sem foto" for everyone else. */
    data object Empty : PhotoSlot

    data class Loading(val photo: ExtinguisherPhoto) : PhotoSlot

    class Shown(val photo: ExtinguisherPhoto, val image: ByteArray) : PhotoSlot

    /** The image could not be loaded: "Tentar novamente". */
    data class LoadFailed(val photo: ExtinguisherPhoto) : PhotoSlot

    /** A photo being sent; [progress] from 0 to 1. */
    data class Uploading(val progress: Float) : PhotoSlot

    /** Sending failed. [image] is kept to send it again when the error is the connection's. */
    class UploadFailed(val error: PhotoError, val image: ByteArray?) : PhotoSlot {
        /** Whether "Tentar novamente" sends the same image again; otherwise another photo must be chosen. */
        val canRetry: Boolean get() = image != null && (error == PhotoError.NO_CONNECTION || error == PhotoError.UNEXPECTED)
    }
}

/** A photo opened full screen. [confirmingDelete] while "Eliminar" asks for confirmation; [deleteError] when it failed. */
data class PhotoViewer(
    val kind: PhotoKind,
    val confirmingDelete: Boolean = false,
    val deleting: Boolean = false,
    val deleteError: PhotoError? = null,
)
