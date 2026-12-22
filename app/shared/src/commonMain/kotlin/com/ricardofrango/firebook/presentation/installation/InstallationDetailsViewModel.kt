package com.ricardofrango.firebook.presentation.installation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.extinguishers.ExtinguisherStatus
import com.ricardofrango.firebook.extinguishers.domain.ListExtinguishersUseCase
import com.ricardofrango.firebook.presentation.components.ReportOpening
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.visits.domain.GetReportPdfUseCase
import com.ricardofrango.firebook.visits.domain.ListInstallationReportsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** An installation with its customer and usual technician, and the first of its extinguishers. */
class InstallationDetailsViewModel(
    private val installationId: String,
    private val getInstallationUseCase: GetInstallationUseCase,
    private val listExtinguishersUseCase: ListExtinguishersUseCase,
    private val listReportsUseCase: ListInstallationReportsUseCase,
    getReportPdfUseCase: GetReportPdfUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<InstallationDetailsUiState>(InstallationDetailsUiState.Loading)
    val uiState: StateFlow<InstallationDetailsUiState> = _uiState.asStateFlow()

    private val _extinguishers = MutableStateFlow<InstallationExtinguishers>(InstallationExtinguishers.Loading)
    val extinguishers: StateFlow<InstallationExtinguishers> = _extinguishers.asStateFlow()

    private val _reports = MutableStateFlow<InstallationReports>(InstallationReports.Loading)
    val reports: StateFlow<InstallationReports> = _reports.asStateFlow()

    /** Opening one of the reports, from the section or from the full list (see [ReportOpening]). */
    val reportOpening = ReportOpening(viewModelScope, getReportPdfUseCase)

    /** The loaded installation, for the edit form. */
    val installation: Installation? get() = (_uiState.value as? InstallationDetailsUiState.Content)?.installation

    init {
        refresh()
    }

    fun refresh(quietly: Boolean = false) {
        if (!quietly || _uiState.value !is InstallationDetailsUiState.Content) _uiState.value = InstallationDetailsUiState.Loading
        if (!quietly || _extinguishers.value !is InstallationExtinguishers.Loaded) _extinguishers.value = InstallationExtinguishers.Loading
        viewModelScope.launch {
            _extinguishers.value = when (val result = listExtinguishersUseCase(installationId)) {
                is LoadResult.Loaded -> InstallationExtinguishers.Loaded(
                    first = result.value.take(PREVIEW_SIZE),
                    count = result.value.count { it.status != ExtinguisherStatus.TRANSFERRED },
                    hasMore = result.value.size > PREVIEW_SIZE,
                )
                LoadResult.NoConnection -> InstallationExtinguishers.Error(LoadError.NO_CONNECTION)
                else -> InstallationExtinguishers.Error(LoadError.UNEXPECTED)
            }
        }
        if (!quietly || _reports.value !is InstallationReports.Loaded) _reports.value = InstallationReports.Loading
        viewModelScope.launch {
            _reports.value = when (val result = listReportsUseCase(installationId)) {
                is LoadResult.Loaded -> InstallationReports.Loaded(first = result.value.take(REPORTS_PREVIEW_SIZE), all = result.value)
                LoadResult.NoConnection -> InstallationReports.Error(LoadError.NO_CONNECTION)
                else -> InstallationReports.Error(LoadError.UNEXPECTED)
            }
        }
        viewModelScope.launch {
            _uiState.value = when (val result = getInstallationUseCase(installationId)) {
                is LoadResult.Loaded -> InstallationDetailsUiState.Content(result.value)
                LoadResult.NotFound -> InstallationDetailsUiState.Error(LoadError.NOT_FOUND)
                LoadResult.NoConnection -> InstallationDetailsUiState.Error(LoadError.NO_CONNECTION)
                LoadResult.UnexpectedError -> InstallationDetailsUiState.Error(LoadError.UNEXPECTED)
            }
        }
    }

    companion object {
        /** How many extinguishers the details show before "Ver todos". */
        const val PREVIEW_SIZE = 3

        /** How many reports the details show before "Ver todos". */
        const val REPORTS_PREVIEW_SIZE = 5
    }
}
