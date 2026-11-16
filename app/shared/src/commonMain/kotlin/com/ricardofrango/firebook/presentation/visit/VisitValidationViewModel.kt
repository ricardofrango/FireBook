package com.ricardofrango.firebook.presentation.visit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.domain.ListVisitsAwaitingValidationUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** "Validação de manutenções": the visits awaiting validation, for coordinators and administrators. */
class VisitValidationViewModel(private val listUseCase: ListVisitsAwaitingValidationUseCase) : ViewModel() {

    private val _uiState = MutableStateFlow<VisitValidationUiState>(VisitValidationUiState.Loading)
    val uiState: StateFlow<VisitValidationUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** [quietly] keeps the list on screen while it reloads, and through a failed reload. */
    fun load(quietly: Boolean = false) {
        val keep = quietly && _uiState.value is VisitValidationUiState.Content
        if (!keep) _uiState.value = VisitValidationUiState.Loading
        viewModelScope.launch {
            when (val result = listUseCase()) {
                is LoadResult.Loaded -> _uiState.value = VisitValidationUiState.Content(result.value)
                LoadResult.NoConnection -> if (!keep) _uiState.value = VisitValidationUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.NotFound, LoadResult.UnexpectedError -> if (!keep) _uiState.value = VisitValidationUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }
}
