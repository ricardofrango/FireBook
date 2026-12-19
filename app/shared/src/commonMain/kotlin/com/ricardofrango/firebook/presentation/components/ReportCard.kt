package com.ricardofrango.firebook.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.common.CalendarDate
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.common.IconChip
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.presentation.visit.VisitCard
import com.ricardofrango.firebook.visits.domain.Report
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.report_issued
import firebook.app.shared.generated.resources.report_open
import firebook.app.shared.generated.resources.report_preparing
import firebook.app.shared.generated.resources.report_provisional
import firebook.app.shared.generated.resources.report_title
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** "Relatório" card of a validated visit: the number, who issued it and when, "Provisório" when not official, and "Abrir relatório". */
@Composable
fun ReportCard(report: Report, state: ReportOpenState, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val wide = LocalWideLayout.current
    val opening = state is ReportOpenState.Opening && state.visitId == report.visitId
    VisitCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(Res.string.report_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (report.provisional) ProvisionalChip()
            }
            Text(report.number, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                stringResource(Res.string.report_issued, issuedOn(report.issuedAt), report.issuedByName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state is ReportOpenState.Failed && state.visitId == report.visitId) ReportOpenError(state.error)
            PrimaryButton(
                text = stringResource(if (opening) Res.string.report_preparing else if (state is ReportOpenState.Failed && state.visitId == report.visitId) Res.string.action_retry else Res.string.report_open),
                onClick = onOpen,
                loading = opening,
                loadingDescription = stringResource(Res.string.loading),
                modifier = if (wide) Modifier.widthIn(min = 240.dp) else Modifier.fillMaxWidth(),
            )
        }
    }
}

/** The "Provisório" chip of a report whose numbering is not official yet. */
@Composable
fun ProvisionalChip() {
    IconChip(stringResource(Res.string.report_provisional), FireBookIcons.Clock, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
}

/** Why a report could not be opened. */
@Composable
fun ReportOpenError(error: LoadError, modifier: Modifier = Modifier) {
    ErrorAlert(
        stringResource(if (error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
        modifier = modifier,
        icon = if (error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
    )
}

/** "18/12/2026", the day [issuedAt] (an ISO instant) falls on in Portugal; the text itself when it cannot be read. */
fun issuedOn(issuedAt: String): String = runCatching { CalendarDate.inPortugal(Instant.parse(issuedAt)).format() }.getOrDefault(issuedAt)

/** "18/12/2026" for [visitDate], an ISO date. */
fun visitDateText(visitDate: String): String = CalendarDate.parseIso(visitDate)?.format() ?: visitDate
