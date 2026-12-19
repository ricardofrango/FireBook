package com.ricardofrango.firebook.presentation.extinguisher

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.extinguishers.PhotoKind
import com.ricardofrango.firebook.extinguishers.domain.DeletePhotoUseCase
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherPhoto
import com.ricardofrango.firebook.extinguishers.domain.GetPhotoUseCase
import com.ricardofrango.firebook.extinguishers.domain.PhotoChangeResult
import com.ricardofrango.firebook.extinguishers.domain.PhotoError
import com.ricardofrango.firebook.extinguishers.domain.UploadPhotoUseCase
import com.ricardofrango.firebook.extinguishers.domain.ChangeExtinguisherStatusUseCase
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherFilter
import com.ricardofrango.firebook.extinguishers.domain.GetExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.ListExtinguishersUseCase
import com.ricardofrango.firebook.extinguishers.domain.SearchInstallationsUseCase
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeError
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeResult
import com.ricardofrango.firebook.visits.domain.GetExtinguisherHistoryUseCase
import com.ricardofrango.firebook.visits.domain.GetReportPdfUseCase
import com.ricardofrango.firebook.presentation.components.ReportOpening
import com.ricardofrango.firebook.presentation.customers.LoadError
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** An extinguisher, its photos, and the registry changes started from "Mais ações". */
class ExtinguisherDetailsViewModel(
    private val extinguisherId: String,
    private val getExtinguisherUseCase: GetExtinguisherUseCase,
    private val listExtinguishersUseCase: ListExtinguishersUseCase,
    private val searchInstallationsUseCase: SearchInstallationsUseCase,
    private val changeStatusUseCase: ChangeExtinguisherStatusUseCase,
    private val getPhotoUseCase: GetPhotoUseCase,
    private val uploadPhotoUseCase: UploadPhotoUseCase,
    private val deletePhotoUseCase: DeletePhotoUseCase,
    private val getHistoryUseCase: GetExtinguisherHistoryUseCase,
    getReportPdfUseCase: GetReportPdfUseCase,
) : ViewModel() {

    /** Opening the report of a visit in the history (see [ReportOpening]). */
    val reportOpening = ReportOpening(viewModelScope, getReportPdfUseCase)

    private val _history = MutableStateFlow<ExtinguisherHistoryState>(ExtinguisherHistoryState.Loading)
    val history: StateFlow<ExtinguisherHistoryState> = _history.asStateFlow()

    private val _uiState = MutableStateFlow<ExtinguisherDetailsUiState>(ExtinguisherDetailsUiState.Loading)
    val uiState: StateFlow<ExtinguisherDetailsUiState> = _uiState.asStateFlow()

    private val _dialog = MutableStateFlow<StatusDialog?>(null)
    val dialog: StateFlow<StatusDialog?> = _dialog.asStateFlow()

    private val _photos = MutableStateFlow(PhotoKind.entries.associateWith<PhotoKind, PhotoSlot> { PhotoSlot.Empty })
    val photos: StateFlow<Map<PhotoKind, PhotoSlot>> = _photos.asStateFlow()

    private val _viewer = MutableStateFlow<PhotoViewer?>(null)
    val viewer: StateFlow<PhotoViewer?> = _viewer.asStateFlow()

    /** The loaded extinguisher, for the edit form. */
    val extinguisher: Extinguisher? get() = (_uiState.value as? ExtinguisherDetailsUiState.Content)?.extinguisher

    private var searchJob: Job? = null

    init {
        refresh()
    }

    /** Loads the history again; it is kept on screen while it reloads. */
    fun loadHistory() {
        if (_history.value !is ExtinguisherHistoryState.Content) _history.value = ExtinguisherHistoryState.Loading
        viewModelScope.launch {
            _history.value = when (val result = getHistoryUseCase(extinguisherId)) {
                is LoadResult.Loaded -> ExtinguisherHistoryState.Content(result.value)
                LoadResult.NotFound -> ExtinguisherHistoryState.Content(emptyList())
                LoadResult.NoConnection -> ExtinguisherHistoryState.Error(LoadError.NO_CONNECTION)
                LoadResult.UnexpectedError -> ExtinguisherHistoryState.Error(LoadError.UNEXPECTED)
            }
        }
    }

    fun refresh(quietly: Boolean = false) {
        loadHistory()
        if (!quietly || _uiState.value !is ExtinguisherDetailsUiState.Content) _uiState.value = ExtinguisherDetailsUiState.Loading
        viewModelScope.launch {
            _uiState.value = when (val result = getExtinguisherUseCase(extinguisherId)) {
                is LoadResult.Loaded -> show(result.value)
                LoadResult.NotFound -> ExtinguisherDetailsUiState.Error(LoadError.NOT_FOUND)
                LoadResult.NoConnection -> ExtinguisherDetailsUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.UnexpectedError -> ExtinguisherDetailsUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }

    fun openRemove() {
        _dialog.value = StatusDialog.Remove()
    }

    fun openReactivate() {
        _dialog.value = StatusDialog.Reactivate()
    }

    fun openScrap() {
        _dialog.value = StatusDialog.Scrap()
    }

    fun openReplace() {
        _dialog.value = StatusDialog.Replace()
        loadReplacementCandidates()
    }

    fun openTransfer() {
        _dialog.value = StatusDialog.Transfer()
    }

    fun closeDialog() {
        if (_dialog.value?.working == true) return
        searchJob?.cancel()
        _dialog.value = null
    }

    fun onReasonChanged(reason: String) {
        _dialog.value = when (val dialog = _dialog.value) {
            is StatusDialog.Remove -> dialog.copy(reason = reason, error = null)
            is StatusDialog.Scrap -> dialog.copy(reason = reason, error = null)
            else -> dialog
        }
    }

    fun onQueryChanged(query: String) {
        when (val dialog = _dialog.value) {
            is StatusDialog.Replace -> _dialog.value = dialog.copy(query = query)
            is StatusDialog.Transfer -> {
                _dialog.value = dialog.copy(query = query, error = null)
                searchDestinations(delayMillis = SEARCH_DELAY_MILLIS)
            }
            else -> Unit
        }
    }

    fun select(id: String) {
        _dialog.value = when (val dialog = _dialog.value) {
            is StatusDialog.Replace -> dialog.copy(selectedId = id, error = null)
            is StatusDialog.Transfer -> dialog.copy(selectedId = id, error = null)
            else -> dialog
        }
    }

    fun retryLoading() {
        when (_dialog.value) {
            is StatusDialog.Replace -> loadReplacementCandidates()
            is StatusDialog.Transfer -> searchDestinations()
            else -> Unit
        }
    }

    /** Asks the server for the change in the open dialog. On success the dialog closes and the details update. */
    fun confirm() {
        val dialog = _dialog.value ?: return
        if (dialog.working) return
        val id = extinguisherId
        val change: suspend () -> StatusChangeResult = when (dialog) {
            is StatusDialog.Remove -> { { changeStatusUseCase.remove(id, dialog.reason) } }
            is StatusDialog.Reactivate -> { { changeStatusUseCase.reactivate(id) } }
            is StatusDialog.Scrap -> { { changeStatusUseCase.scrap(id, dialog.reason) } }
            is StatusDialog.Replace -> dialog.selectedId?.let { replacement -> { changeStatusUseCase.replace(id, replacement) } } ?: return
            is StatusDialog.Transfer -> dialog.selectedId?.let { destination -> { changeStatusUseCase.transfer(id, destination) } } ?: return
        }
        _dialog.value = dialog.withWork(working = true, error = null)
        viewModelScope.launch {
            when (val result = change()) {
                is StatusChangeResult.Changed -> {
                    _uiState.value = show(result.extinguisher)
                    _dialog.value = null
                }
                is StatusChangeResult.Failed -> _dialog.value = _dialog.value?.withWork(working = false, error = result.error)
            }
        }
    }

    /** Sends [image], picked for the [kind] slot, as its new photo. */
    fun uploadPhoto(kind: PhotoKind, image: ByteArray) {
        if (_photos.value[kind] is PhotoSlot.Uploading) return
        setSlot(kind, PhotoSlot.Uploading(0f))
        viewModelScope.launch {
            val result = uploadPhotoUseCase(extinguisherId, kind, image) { progress ->
                if (_photos.value[kind] is PhotoSlot.Uploading) setSlot(kind, PhotoSlot.Uploading(progress))
            }
            when (result) {
                is PhotoChangeResult.Changed -> {
                    // The image just sent is shown as is, without downloading it again
                    result.extinguisher.photos.firstOrNull { it.kind == kind }?.let { setSlot(kind, PhotoSlot.Shown(it, image)) }
                    _uiState.value = show(result.extinguisher)
                }
                is PhotoChangeResult.Failed -> setSlot(kind, PhotoSlot.UploadFailed(result.error, image))
            }
        }
    }

    /** A photo picked on the device could not be read. */
    fun onPhotoUnreadable(kind: PhotoKind) {
        setSlot(kind, PhotoSlot.UploadFailed(PhotoError.UNSUPPORTED_TYPE, image = null))
    }

    /** "Tentar novamente" on a slot: sends the image again, or loads the thumbnail again. */
    fun retryPhoto(kind: PhotoKind) {
        when (val slot = _photos.value[kind]) {
            is PhotoSlot.UploadFailed -> if (slot.canRetry) uploadPhoto(kind, slot.image!!)
            is PhotoSlot.LoadFailed -> loadPhoto(slot.photo)
            else -> Unit
        }
    }

    fun openPhoto(kind: PhotoKind) {
        if (_photos.value[kind] is PhotoSlot.Shown) _viewer.value = PhotoViewer(kind)
    }

    fun closePhoto() {
        if (_viewer.value?.deleting == true) return
        _viewer.value = null
    }

    fun askDeletePhoto() {
        _viewer.value = _viewer.value?.copy(confirmingDelete = true, deleteError = null)
    }

    fun cancelDeletePhoto() {
        if (_viewer.value?.deleting == true) return
        _viewer.value = _viewer.value?.copy(confirmingDelete = false, deleteError = null)
    }

    /** Deletes the open photo; it stays in the history. On success the viewer closes. */
    fun deletePhoto() {
        val viewer = _viewer.value ?: return
        if (viewer.deleting) return
        _viewer.value = viewer.copy(deleting = true, deleteError = null)
        viewModelScope.launch {
            when (val result = deletePhotoUseCase(extinguisherId, viewer.kind)) {
                is PhotoChangeResult.Changed -> {
                    _viewer.value = null
                    _uiState.value = show(result.extinguisher)
                }
                is PhotoChangeResult.Failed -> _viewer.value = _viewer.value?.copy(deleting = false, deleteError = result.error)
            }
        }
    }

    /** The details of [extinguisher], loading the thumbnails of photos not shown yet. */
    private fun show(extinguisher: Extinguisher): ExtinguisherDetailsUiState.Content {
        PhotoKind.entries.forEach { kind ->
            val photo = extinguisher.photos.firstOrNull { it.kind == kind }
            when (val slot = _photos.value[kind]) {
                // An upload's outcome decides the slot
                is PhotoSlot.Uploading, is PhotoSlot.UploadFailed -> Unit
                else -> when {
                    photo == null -> setSlot(kind, PhotoSlot.Empty)
                    slot.photoId() != photo.id || slot is PhotoSlot.LoadFailed -> loadPhoto(photo)
                }
            }
        }
        return ExtinguisherDetailsUiState.Content(extinguisher)
    }

    private fun loadPhoto(photo: ExtinguisherPhoto) {
        setSlot(photo.kind, PhotoSlot.Loading(photo))
        viewModelScope.launch {
            val result = getPhotoUseCase(extinguisherId, photo.kind)
            // Replaced or deleted meanwhile
            if ((_photos.value[photo.kind] as? PhotoSlot.Loading)?.photo?.id != photo.id) return@launch
            setSlot(photo.kind, if (result is LoadResult.Loaded) PhotoSlot.Shown(photo, result.value) else PhotoSlot.LoadFailed(photo))
        }
    }

    private fun setSlot(kind: PhotoKind, slot: PhotoSlot) {
        _photos.value = _photos.value + (kind to slot)
    }

    private fun PhotoSlot?.photoId(): String? = when (this) {
        is PhotoSlot.Loading -> photo.id
        is PhotoSlot.Shown -> photo.id
        is PhotoSlot.LoadFailed -> photo.id
        else -> null
    }

    private fun loadReplacementCandidates() {
        val current = extinguisher ?: return
        _dialog.value = (_dialog.value as? StatusDialog.Replace)?.copy(candidates = null, loadError = null) ?: return
        viewModelScope.launch {
            val result = listExtinguishersUseCase(current.installation.id, filter = ExtinguisherFilter.ACTIVE)
            val dialog = _dialog.value as? StatusDialog.Replace ?: return@launch
            _dialog.value = when (result) {
                is LoadResult.Loaded -> dialog.copy(candidates = result.value.filter { it.id != current.id && it.status == ExtinguisherStatus.ACTIVE })
                LoadResult.NoConnection -> dialog.copy(loadError = LoadError.NO_CONNECTION)
                else -> dialog.copy(loadError = LoadError.UNEXPECTED)
            }
        }
    }

    private fun searchDestinations(delayMillis: Long = 0) {
        val currentInstallation = extinguisher?.installation?.id
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (delayMillis > 0) delay(delayMillis)
            val query = (_dialog.value as? StatusDialog.Transfer)?.query ?: return@launch
            _dialog.value = (_dialog.value as? StatusDialog.Transfer)?.copy(searching = true, loadError = null) ?: return@launch
            val result = searchInstallationsUseCase(query)
            val dialog = _dialog.value as? StatusDialog.Transfer ?: return@launch
            _dialog.value = when (result) {
                is LoadResult.Loaded -> {
                    val options = result.value.filter { it.id != currentInstallation }
                    dialog.copy(
                        options = if (query.isBlank()) null else options,
                        searching = false,
                        selectedId = dialog.selectedId?.takeIf { selected -> options.any { it.id == selected } },
                    )
                }
                LoadResult.NoConnection -> dialog.copy(searching = false, loadError = LoadError.NO_CONNECTION)
                else -> dialog.copy(searching = false, loadError = LoadError.UNEXPECTED)
            }
        }
    }

    companion object {
        const val SEARCH_DELAY_MILLIS = 300L
    }
}

private fun StatusDialog.withWork(working: Boolean, error: StatusChangeError?): StatusDialog = when (this) {
    is StatusDialog.Remove -> copy(working = working, error = error)
    is StatusDialog.Reactivate -> copy(working = working, error = error)
    is StatusDialog.Scrap -> copy(working = working, error = error)
    is StatusDialog.Replace -> copy(working = working, error = error)
    is StatusDialog.Transfer -> copy(working = working, error = error)
}
