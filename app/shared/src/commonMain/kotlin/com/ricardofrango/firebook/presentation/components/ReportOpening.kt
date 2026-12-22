package com.ricardofrango.firebook.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.reports.rememberPdfOpener
import com.ricardofrango.firebook.visits.domain.GetReportPdfUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/** Where opening a report stands, shared by the visit, the installation and the extinguisher's history. */
sealed interface ReportOpenState {
    data object Idle : ReportOpenState

    /** The PDF of [visitId] is being loaded. */
    data class Opening(val visitId: String) : ReportOpenState

    /** The PDF of [visitId] could not be loaded or shown; asking again with [visitId] and [fileName] is "Tentar novamente". */
    data class Failed(val error: LoadError, val visitId: String, val fileName: String) : ReportOpenState
}

/** A PDF loaded and waiting for the screen's [com.ricardofrango.firebook.reports.PdfOpener] to show it. */
class ReportPdf(val visitId: String, val fileName: String, val bytes: ByteArray)

/**
 * Loads a report's PDF for a view model. The bytes wait in [pending] for the screen's
 * [com.ricardofrango.firebook.reports.PdfOpener] (it belongs to the composition), and the state stays
 * [ReportOpenState.Opening] until the screen reports back with [opened] or [failed] (see [rememberReportOpening]), so a
 * second tap in between does nothing. One report is opened at a time: [open] does nothing while one is in progress.
 */
class ReportOpening(private val scope: CoroutineScope, private val getPdf: GetReportPdfUseCase) {
    private val _state = MutableStateFlow<ReportOpenState>(ReportOpenState.Idle)
    val state: StateFlow<ReportOpenState> = _state.asStateFlow()

    private val _pending = MutableStateFlow<ReportPdf?>(null)

    /** The loaded PDF the screen has yet to take with [claim]; at most one. */
    val pending: StateFlow<ReportPdf?> = _pending.asStateFlow()

    private var loading: Job? = null

    /** Returns whether it started, so the screen reserves a tab (see `PdfOpener.prepare`) only for a call that goes on. */
    fun open(visitId: String, fileName: String): Boolean {
        if (_state.value is ReportOpenState.Opening) return false
        _state.value = ReportOpenState.Opening(visitId)
        loading = scope.launch {
            when (val result = getPdf(visitId)) {
                is LoadResult.Loaded -> _pending.value = ReportPdf(visitId, fileName, result.value)
                LoadResult.NoConnection -> _state.value = ReportOpenState.Failed(LoadError.NO_CONNECTION, visitId, fileName)
                LoadResult.NotFound, LoadResult.UnexpectedError -> _state.value = ReportOpenState.Failed(LoadError.UNEXPECTED, visitId, fileName)
            }
        }
        return true
    }

    /** Takes [pdf] to show it; false if another screen already did or it was dropped. */
    fun claim(pdf: ReportPdf): Boolean = _pending.compareAndSet(pdf, null)

    /** The screen showed [pdf]. */
    fun opened(pdf: ReportPdf) {
        _state.compareAndSet(ReportOpenState.Opening(pdf.visitId), ReportOpenState.Idle)
    }

    /** The screen could not show [pdf]. */
    fun failed(pdf: ReportPdf) {
        _state.value = ReportOpenState.Failed(LoadError.UNEXPECTED, pdf.visitId, pdf.fileName)
    }

    /** The screen went away: what was loading or waiting is dropped, so it never opens unasked later. */
    fun dispose() {
        loading?.cancel()
        _pending.value = null
        if (_state.value is ReportOpenState.Opening) _state.value = ReportOpenState.Idle
    }
}

/** The name a report PDF is saved as when only its number is known, such as `Relatorio-PROV-2026-0001.pdf`. */
fun reportFileName(number: String): String = "Relatorio-" + number.map { if (it.isLetterOrDigit()) it else '-' }.joinToString("").trim('-') + ".pdf"

/**
 * Connects [opening] to the platform's PDF opener and returns what a click calls: it reserves the window (the web
 * needs that inside the click), then loads. A tab reserved is always closed again, on a failure and when the screen
 * goes away.
 */
@Composable
fun rememberReportOpening(opening: ReportOpening): (visitId: String, fileName: String) -> Unit {
    val opener = rememberPdfOpener()
    LaunchedEffect(opening, opener) {
        opening.pending.filterNotNull().collect { pdf ->
            if (!opening.claim(pdf)) return@collect
            if (opener.open(pdf.fileName, pdf.bytes)) {
                opening.opened(pdf)
            } else {
                opener.cancel()
                opening.failed(pdf)
            }
        }
    }
    LaunchedEffect(opening, opener) {
        opening.state.collect { if (it is ReportOpenState.Failed) opener.cancel() }
    }
    DisposableEffect(opening, opener) {
        onDispose {
            opener.cancel()
            opening.dispose()
        }
    }
    return remember(opening, opener) {
        { visitId, fileName ->
            if (opening.state.value !is ReportOpenState.Opening) {
                opener.prepare()
                opening.open(visitId, fileName)
            }
        }
    }
}
