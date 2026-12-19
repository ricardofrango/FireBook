package com.ricardofrango.firebook.presentation.visit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.presentation.components.ReportOpening
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.domain.GetReportPdfUseCase
import com.ricardofrango.firebook.visits.domain.GetVisitUseCase
import com.ricardofrango.firebook.visits.domain.ValidateVisitUseCase
import com.ricardofrango.firebook.visits.domain.Visit
import com.ricardofrango.firebook.visits.domain.VisitChangeResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * A submitted visit under review (REQUIREMENTS sections 3.2 and 13): what was recorded, the signatures, and the
 * corrections made since; "Validar manutenção" closes it and the registry follows.
 */
class VisitReviewViewModel(
    private val visitId: String,
    private val getVisitUseCase: GetVisitUseCase,
    private val validateVisitUseCase: ValidateVisitUseCase,
    getReportPdfUseCase: GetReportPdfUseCase,
) : ViewModel() {

    /** Opening the visit's report once validated; the screen shows the PDF (see [ReportOpening]). */
    val reportOpening = ReportOpening(viewModelScope, getReportPdfUseCase)

    private val _uiState = MutableStateFlow<VisitReviewUiState>(VisitReviewUiState.Loading)
    val uiState: StateFlow<VisitReviewUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** [quietly] keeps the visit on screen while it reloads, and through a failed reload. */
    fun load(quietly: Boolean = false) {
        val keep = quietly && _uiState.value is VisitReviewUiState.Content
        if (!keep) _uiState.value = VisitReviewUiState.Loading
        viewModelScope.launch {
            when (val result = getVisitUseCase(visitId)) {
                is LoadResult.Loaded -> show(result.value)
                LoadResult.NotFound -> _uiState.value = VisitReviewUiState.Error(LoadError.NOT_FOUND)
                LoadResult.NoConnection -> if (!keep) _uiState.value = VisitReviewUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.UnexpectedError -> if (!keep) _uiState.value = VisitReviewUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }

    /** The visit as corrected in an extinguisher opened from here. */
    fun show(visit: Visit) {
        _uiState.value = (_uiState.value as? VisitReviewUiState.Content)?.copy(visit = visit) ?: VisitReviewUiState.Content(visit)
    }

    fun validate() {
        val state = _uiState.value as? VisitReviewUiState.Content ?: return
        if (state.validating || !state.canValidate) return
        _uiState.value = state.copy(validating = true, error = null)
        viewModelScope.launch {
            _uiState.value = when (val result = validateVisitUseCase(visitId)) {
                is VisitChangeResult.Changed -> VisitReviewUiState.Content(result.visit, justValidated = true)
                is VisitChangeResult.Failed -> state.copy(validating = false, error = result.error)
            }
        }
    }
}
