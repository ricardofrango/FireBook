package com.ricardofrango.firebook.presentation.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import com.ricardofrango.firebook.common.CalendarMonth
import com.ricardofrango.firebook.planning.AlertKind
import com.ricardofrango.firebook.planning.MaintenanceStatus
import com.ricardofrango.firebook.planning.domain.MaintenanceAlert
import com.ricardofrango.firebook.planning.domain.NextMaintenance
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.presentation.theme.WarningColors
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.alert_before
import firebook.app.shared.generated.resources.alert_deadline
import firebook.app.shared.generated.resources.alert_month
import firebook.app.shared.generated.resources.alert_overdue
import firebook.app.shared.generated.resources.maintenance_status_due
import firebook.app.shared.generated.resources.maintenance_status_overdue
import firebook.app.shared.generated.resources.maintenance_status_overdue_months_one
import firebook.app.shared.generated.resources.maintenance_status_overdue_months_other
import firebook.app.shared.generated.resources.maintenance_status_scheduled
import firebook.app.shared.generated.resources.maintenance_status_unscheduled
import firebook.app.shared.generated.resources.planning_month_of_year
import org.jetbrains.compose.resources.stringResource

/** "novembro de 2026", or "Novembro de 2026" with [capitalized] (at the start of a line). */
@Composable
fun monthOfYear(month: CalendarMonth, capitalized: Boolean = false): String {
    val text = stringResource(Res.string.planning_month_of_year, stringResource(monthName(month.month)), month.year)
    return if (capitalized) text.replaceFirstChar { it.uppercase() } else text
}

/**
 * Where a maintenance stands: "Prevista", "Este mês", "Em atraso há 2 meses" (counted to [currentMonth]), or
 * "Por agendar". Each with its own icon, so it is not told apart by colour alone.
 */
@Composable
fun MaintenanceStatusTag(next: NextMaintenance, currentMonth: CalendarMonth) {
    val colors = MaterialTheme.colorScheme
    when (next.status) {
        MaintenanceStatus.SCHEDULED -> IconChip(stringResource(Res.string.maintenance_status_scheduled), FireBookIcons.Check, colors.primaryContainer, colors.onPrimaryContainer)
        MaintenanceStatus.DUE -> IconChip(stringResource(Res.string.maintenance_status_due), FireBookIcons.Calendar, colors.primaryContainer, colors.onPrimaryContainer)
        MaintenanceStatus.OVERDUE -> {
            val months = next.month?.let { currentMonth.monthsSince(it) } ?: 0
            val text = when {
                months <= 0 -> stringResource(Res.string.maintenance_status_overdue)
                months == 1 -> stringResource(Res.string.maintenance_status_overdue_months_one, months)
                else -> stringResource(Res.string.maintenance_status_overdue_months_other, months)
            }
            IconChip(text, FireBookIcons.Error, colors.errorContainer, colors.onErrorContainer)
        }
        MaintenanceStatus.UNSCHEDULED -> IconChip(stringResource(Res.string.maintenance_status_unscheduled), FireBookIcons.Info, colors.surfaceVariant, colors.onSurfaceVariant)
    }
}

/** An alert tag, with the colours and icons of the alert legend. */
@Composable
fun AlertTag(alert: MaintenanceAlert) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    when (alert.kind) {
        AlertKind.BEFORE -> {
            val text = stringResource(Res.string.alert_before, alert.daysBefore ?: 0)
            // The nearest stage (30 days) in amber; earlier ones neutral
            if ((alert.daysBefore ?: 0) <= 30) {
                IconChip(
                    text, FireBookIcons.Clock,
                    if (dark) WarningColors.DarkContainer else WarningColors.Container,
                    if (dark) WarningColors.DarkOnContainer else WarningColors.OnContainer,
                )
            } else {
                IconChip(text, FireBookIcons.Clock, colors.surfaceVariant, colors.onSurface)
            }
        }
        AlertKind.MONTH -> IconChip(stringResource(Res.string.alert_month), FireBookIcons.Calendar, colors.primaryContainer, colors.onPrimaryContainer)
        AlertKind.DEADLINE -> IconChip(stringResource(Res.string.alert_deadline), FireBookIcons.Bell, colors.tertiaryContainer, colors.onTertiaryContainer)
        AlertKind.OVERDUE -> IconChip(stringResource(Res.string.alert_overdue), FireBookIcons.Error, colors.errorContainer, colors.onErrorContainer)
    }
}
