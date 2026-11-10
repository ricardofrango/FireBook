package com.ricardofrango.firebook.presentation.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.domain.SearchCustomersUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The customer list. Searching asks the server, a moment after the user stops typing. */
class CustomersViewModel(private val searchCustomersUseCase: SearchCustomersUseCase) : ViewModel() {

    private val _uiState = MutableStateFlow<CustomersUiState>(CustomersUiState.Loading)
    val uiState: StateFlow<CustomersUiState> = _uiState.asStateFlow()

    private val _filter = MutableStateFlow(CustomersFilter())
    val filter: StateFlow<CustomersFilter> = _filter.asStateFlow()

    private var searchJob: Job? = null

    init {
        search()
    }

    fun onQueryChanged(query: String) {
        _filter.value = _filter.value.copy(query = query)
        search(delayMillis = SEARCH_DELAY_MILLIS)
    }

    fun onStatusChanged(status: CustomerStatus?) {
        _filter.value = _filter.value.copy(status = status)
        search()
    }

    fun clearFilter() {
        _filter.value = CustomersFilter()
        search()
    }

    /** Loads again. With [quietly], the current list stays on screen meanwhile (for example when coming back to it). */
    fun refresh(quietly: Boolean = false) = search(quietly = quietly)

    private fun search(delayMillis: Long = 0, quietly: Boolean = false) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (delayMillis > 0) delay(delayMillis)
            if (!quietly || _uiState.value !is CustomersUiState.Content) _uiState.value = CustomersUiState.Loading
            val filter = _filter.value
            _uiState.value = when (val result = searchCustomersUseCase(filter.query, filter.status)) {
                is LoadResult.Loaded -> CustomersUiState.Content(
                    customers = result.value.items,
                    filtered = filter.query.isNotBlank() || filter.status != null,
                )
                LoadResult.NoConnection -> CustomersUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.NotFound, LoadResult.UnexpectedError -> CustomersUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }

    companion object {
        const val SEARCH_DELAY_MILLIS = 300L
    }
}
