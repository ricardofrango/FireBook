package com.ricardofrango.firebook.presentation.installation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.presentation.common.RefreshOnReturn
import com.ricardofrango.firebook.presentation.components.BackLink
import com.ricardofrango.firebook.presentation.components.DetailSection
import com.ricardofrango.firebook.presentation.components.DetailsTopBar
import com.ricardofrango.firebook.presentation.components.LinkButton
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.ProvisionalChip
import com.ricardofrango.firebook.presentation.components.ReportOpenError
import com.ricardofrango.firebook.presentation.components.ReportOpenState
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.components.rememberReportOpening
import com.ricardofrango.firebook.presentation.components.visitDateText
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.visits.domain.Report
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.report_number
import firebook.app.shared.generated.resources.reports_empty
import firebook.app.shared.generated.resources.reports_error_load
import firebook.app.shared.generated.resources.reports_row_summary
import firebook.app.shared.generated.resources.reports_section
import firebook.app.shared.generated.resources.reports_view_all
import org.jetbrains.compose.resources.stringResource

/** "Relatórios": the newest reports of the installation, "Ver todos" when there are more, and the empty text. */
@Composable
internal fun ReportsSection(
    state: InstallationReports,
    opening: ReportOpenState,
    onOpen: (Report) -> Unit,
    onOpenAll: () -> Unit,
    onRetry: () -> Unit,
) {
    DetailSection(stringResource(Res.string.reports_section), modifier = Modifier.padding(bottom = 16.dp)) {
        when (state) {
            InstallationReports.Loading -> Column(modifier = Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBlock(16.dp, Modifier.fillMaxWidth(0.4f))
                SkeletonBlock(14.dp, Modifier.fillMaxWidth(0.7f))
            }
            is InstallationReports.Error -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.reports_error_load),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(vertical = 16.dp),
                )
                LinkButton(stringResource(Res.string.action_retry), onClick = onRetry)
            }
            is InstallationReports.Loaded -> if (state.first.isEmpty()) {
                Text(
                    stringResource(Res.string.reports_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                ReportRows(state.first, opening, onOpen)
                if (state.hasMore) {
                    TextButton(onClick = onOpenAll, modifier = Modifier.heightIn(min = 48.dp).padding(vertical = 4.dp)) {
                        Text(stringResource(Res.string.reports_view_all), style = MaterialTheme.typography.labelLarge)
                        Icon(FireBookIcons.ChevronRight, contentDescription = null, modifier = Modifier.padding(start = 4.dp).size(18.dp))
                    }
                }
            }
        }
    }
}

/** The rows of [reports], and why the last one asked for could not be opened, if it is one of them. */
@Composable
private fun ReportRows(reports: List<Report>, opening: ReportOpenState, onOpen: (Report) -> Unit) {
    reports.forEachIndexed { index, report ->
        ReportRow(report, opening is ReportOpenState.Opening && opening.visitId == report.visitId, divider = index < reports.lastIndex) { onOpen(report) }
    }
    if (opening is ReportOpenState.Failed && reports.any { it.visitId == opening.visitId }) {
        ReportOpenError(opening.error, modifier = Modifier.padding(vertical = 8.dp))
        LinkButton(stringResource(Res.string.action_retry), onClick = { reports.firstOrNull { it.visitId == opening.visitId }?.let(onOpen) })
    }
}

/** "PROV 2026/0001", "18/12/2026 · 12 APV · 1 REJ" and a PDF icon (a spinner while it opens). */
@Composable
private fun ReportRow(report: Report, opening: Boolean, divider: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(enabled = !opening, onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(report.number, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f, fill = false))
                if (report.provisional) ProvisionalChip()
            }
            Text(
                stringResource(Res.string.reports_row_summary, visitDateText(report.visitDate), report.approved, report.rejected),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (opening) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 3.dp)
        } else {
            Icon(FireBookIcons.Pdf, contentDescription = stringResource(Res.string.report_number, report.number), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        }
    }
    if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** "Relatórios" in full, from "Ver todos": every report of the installation, newest first. */
@Composable
fun InstallationReportsScreen(viewModel: InstallationDetailsViewModel, onBack: () -> Unit) {
    val reports by viewModel.reports.collectAsStateWithLifecycle()
    val opening by viewModel.reportOpening.state.collectAsStateWithLifecycle()
    val openReport = rememberReportOpening(viewModel.reportOpening)
    RefreshOnReturn { viewModel.refresh(quietly = true) }
    val wide = LocalWideLayout.current
    val title = stringResource(Res.string.reports_section)
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars)) {
        if (!wide) DetailsTopBar(title, stringResource(Res.string.action_back), onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = if (wide) 32.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (wide) {
                BackLink((viewModel.installation?.name).orEmpty(), onBack)
                Text(title, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
            }
            Column(modifier = if (wide) Modifier.widthIn(max = 860.dp) else Modifier) {
                when (val state = reports) {
                    InstallationReports.Loading -> repeat(3) { SkeletonBlock(72.dp, Modifier.fillMaxWidth().padding(bottom = 8.dp)) }
                    is InstallationReports.Error -> LoadErrorState(
                        icon = if (state.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                        title = stringResource(Res.string.reports_error_load),
                        message = stringResource(if (state.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
                        retryText = stringResource(Res.string.action_retry),
                        onRetry = { viewModel.refresh() },
                    )
                    is InstallationReports.Loaded -> DetailSection(title) {
                        if (state.all.isEmpty()) {
                            Text(
                                stringResource(Res.string.reports_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        } else {
                            ReportRows(state.all, opening) { openReport(it.visitId, it.fileName) }
                        }
                    }
                }
            }
        }
    }
}
