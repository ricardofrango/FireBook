package com.ricardofrango.firebook.presentation.extinguishers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherFilter
import com.ricardofrango.firebook.extinguishers.domain.ListExtinguishersUseCase
import com.ricardofrango.firebook.presentation.customers.LoadError
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** An installation's extinguishers. Searching asks the server, a moment after the user stops typing. */
class ExtinguishersViewModel(
    val installationId: String,
    private val listExtinguishersUseCase: ListExtinguishersUseCase,
    private val getInstallationUseCase: GetInstallationUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ExtinguishersUiState>(ExtinguishersUiState.Loading)
    val uiState: StateFlow<ExtinguishersUiState> = _uiState.asStateFlow()

    private val _filter = MutableStateFlow(ExtinguishersFilter())
    val filter: StateFlow<ExtinguishersFilter> = _filter.asStateFlow()

    private val _header = MutableStateFlow<ListHeader?>(null)
    val header: StateFlow<ListHeader?> = _header.asStateFlow()

    private var searchJob: Job? = null

    init {
        loadHeader()
        search()
    }

    fun onQueryChanged(query: String) {
        _filter.value = _filter.value.copy(query = query)
        search(delayMillis = SEARCH_DELAY_MILLIS)
    }

    fun onFilterChanged(filter: ExtinguisherFilter) {
        _filter.value = _filter.value.copy(filter = filter)
        search()
    }

    fun clearFilter() {
        _filter.value = ExtinguishersFilter()
        search()
    }

    /** Loads again. With [quietly], the current list stays on screen meanwhile (for example when coming back to it). */
    fun refresh(quietly: Boolean = false) {
        if (_header.value == null) loadHeader()
        search(quietly = quietly)
    }

    private fun loadHeader() {
        viewModelScope.launch {
            (getInstallationUseCase(installationId) as? LoadResult.Loaded)?.value?.let { _header.value = ListHeader(it.name, it.customerName) }
        }
    }

    private fun search(delayMillis: Long = 0, quietly: Boolean = false) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (delayMillis > 0) delay(delayMillis)
            if (!quietly || _uiState.value !is ExtinguishersUiState.Content) _uiState.value = ExtinguishersUiState.Loading
            val filter = _filter.value
            _uiState.value = when (val result = listExtinguishersUseCase(installationId, filter.query, filter.filter)) {
                is LoadResult.Loaded -> ExtinguishersUiState.Content(
                    extinguishers = result.value,
                    filtered = filter.query.isNotBlank() || filter.filter != ExtinguisherFilter.ALL,
                )
                LoadResult.NotFound -> ExtinguishersUiState.Error(LoadError.NOT_FOUND)
                LoadResult.NoConnection -> ExtinguishersUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.UnexpectedError -> ExtinguishersUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }

    companion object {
        const val SEARCH_DELAY_MILLIS = 300L
    }
}
