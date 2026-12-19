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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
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
 * Loads a report's PDF for a view model. The bytes are handed to the screen as a one-shot event on [pdfs], because
 * the platform opener belongs to the composition; the screen reports back with [failed] if it could not show them
 * (see [rememberReportOpening]). One report is opened at a time: [open] does nothing while one is loading.
 */
class ReportOpening(private val scope: CoroutineScope, private val getPdf: GetReportPdfUseCase) {
    private val _state = MutableStateFlow<ReportOpenState>(ReportOpenState.Idle)
    val state: StateFlow<ReportOpenState> = _state.asStateFlow()

    private val _pdfs = Channel<ReportPdf>(Channel.BUFFERED)
    val pdfs: Flow<ReportPdf> = _pdfs.receiveAsFlow()

    /** Returns whether it started, so the screen reserves a tab (see `PdfOpener.prepare`) only for a call that goes on. */
    fun open(visitId: String, fileName: String): Boolean {
        if (_state.value is ReportOpenState.Opening) return false
        _state.value = ReportOpenState.Opening(visitId)
        scope.launch {
            when (val result = getPdf(visitId)) {
                is LoadResult.Loaded -> {
                    _state.value = ReportOpenState.Idle
                    _pdfs.send(ReportPdf(visitId, fileName, result.value))
                }
                LoadResult.NoConnection -> _state.value = ReportOpenState.Failed(LoadError.NO_CONNECTION, visitId, fileName)
                LoadResult.NotFound, LoadResult.UnexpectedError -> _state.value = ReportOpenState.Failed(LoadError.UNEXPECTED, visitId, fileName)
            }
        }
        return true
    }

    /** The screen could not show the PDF it was given. */
    fun failed(pdf: ReportPdf) {
        _state.value = ReportOpenState.Failed(LoadError.UNEXPECTED, pdf.visitId, pdf.fileName)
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
        opening.pdfs.collect { pdf ->
            if (!opener.open(pdf.fileName, pdf.bytes)) {
                opener.cancel()
                opening.failed(pdf)
            }
        }
    }
    LaunchedEffect(opening, opener) {
        opening.state.collect { if (it is ReportOpenState.Failed) opener.cancel() }
    }
    DisposableEffect(opener) { onDispose { opener.cancel() } }
    return remember(opening, opener) {
        { visitId, fileName ->
            if (opening.state.value !is ReportOpenState.Opening) {
                opener.prepare()
                opening.open(visitId, fileName)
            }
        }
    }
}
