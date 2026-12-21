package com.ricardofrango.firebook.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.planning.domain.PlanningEntry
import com.ricardofrango.firebook.planning.domain.PlanningSummary
import com.ricardofrango.firebook.planning.domain.PlanningView
import com.ricardofrango.firebook.presentation.account.AccountButton
import com.ricardofrango.firebook.presentation.common.AlertTag
import com.ricardofrango.firebook.presentation.common.CustomerStatusChip
import com.ricardofrango.firebook.presentation.common.RefreshOnReturn
import com.ricardofrango.firebook.presentation.common.monthOfYear
import com.ricardofrango.firebook.presentation.components.FireBookLogo
import com.ricardofrango.firebook.presentation.components.IconBadge
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.SegmentedControl
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.offline.OfflinePrepareSlot
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.common.timeInPortugal
import com.ricardofrango.firebook.presentation.common.formatDate
import com.ricardofrango.firebook.offline.OfflineHome
import com.ricardofrango.firebook.offline.OfflineVisitState
import com.ricardofrango.firebook.presentation.offline.OfflineSyncChipSlot
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.home_offline_continue
import firebook.app.shared.generated.resources.home_offline_refused
import firebook.app.shared.generated.resources.home_offline_sending
import firebook.app.shared.generated.resources.home_offline_sent
import firebook.app.shared.generated.resources.home_offline_empty
import firebook.app.shared.generated.resources.home_offline_status
import firebook.app.shared.generated.resources.visit_start
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.dashboard_alerts
import firebook.app.shared.generated.resources.dashboard_alerts_order
import firebook.app.shared.generated.resources.dashboard_all
import firebook.app.shared.generated.resources.dashboard_awaiting_validation
import firebook.app.shared.generated.resources.dashboard_due_this_month
import firebook.app.shared.generated.resources.dashboard_view_validation
import firebook.app.shared.generated.resources.dashboard_error_load
import firebook.app.shared.generated.resources.dashboard_extinguishers_due
import firebook.app.shared.generated.resources.dashboard_mine
import firebook.app.shared.generated.resources.dashboard_no_alerts
import firebook.app.shared.generated.resources.dashboard_no_alerts_hint
import firebook.app.shared.generated.resources.dashboard_overdue
import firebook.app.shared.generated.resources.dashboard_unscheduled
import firebook.app.shared.generated.resources.dashboard_view_extinguishers
import firebook.app.shared.generated.resources.dashboard_view_list
import firebook.app.shared.generated.resources.dashboard_view_planning
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.home_greeting
import firebook.app.shared.generated.resources.planning_column_customer
import firebook.app.shared.generated.resources.planning_column_month
import firebook.app.shared.generated.resources.planning_column_technician
import firebook.app.shared.generated.resources.planning_filter_city
import firebook.app.shared.generated.resources.planning_no_technician
import firebook.app.shared.generated.resources.due_extinguishers_column_alert
import org.jetbrains.compose.resources.stringResource

/** Where the dashboard leads: the planning views, "Extintores a vencer", the visits to validate, and an installation. */
class HomeActions(
    val onOpenPlanning: (PlanningView) -> Unit,
    val onOpenDueExtinguishers: () -> Unit,
    val onOpenValidation: () -> Unit = {},
    val onOpenInstallation: (installationId: String) -> Unit,
    val onChangePassword: () -> Unit,
    val onMySignature: () -> Unit,
    val onLogout: () -> Unit,
    /** Starts a visit of an installation of the offline package, from the device (no connection needed). */
    val onStartOfflineVisit: (installationId: String) -> Unit = {},
)

/**
 * "Início": the dashboard (REQUIREMENTS sections 5.2 and 12.2) with this month's counts and the alerts, and the
 * account menu in the toolbar on phones (on wide screens it is in the rail).
 */
@Composable
fun HomeScreen(viewModel: HomeViewModel, account: AuthUser?, actions: HomeActions) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    RefreshOnReturn { viewModel.load(quietly = true) }
    HomeContent(uiState, account, actions, onRetry = { viewModel.load() }, onMineChanged = viewModel::onMineChanged)
}

@Composable
fun HomeContent(uiState: HomeUiState, account: AuthUser?, actions: HomeActions, onRetry: () -> Unit, onMineChanged: (Boolean) -> Unit) {
    val wide = LocalWideLayout.current
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (!wide) {
            Row(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                FireBookLogo(markSize = 32.dp, markCornerRadius = 10.dp, fontSize = 20.sp, lineHeight = 28.sp)
                Box(modifier = Modifier.weight(1f))
                OfflineSyncChipSlot()
                AccountButton(account, actions.onChangePassword, actions.onMySignature, actions.onLogout)
            }
        }
        if (uiState == HomeUiState.Loading || (uiState as? HomeUiState.Content)?.refreshing == true) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant)
        } else if (!wide) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = if (wide) 40.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (wide) 24.dp else 16.dp),
        ) {
            when (uiState) {
                HomeUiState.Loading -> Loading(wide)
                is HomeUiState.Error -> LoadErrorState(
                    icon = if (uiState.error == HomeError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                    title = stringResource(Res.string.dashboard_error_load),
                    message = stringResource(if (uiState.error == HomeError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
                    retryText = stringResource(Res.string.action_retry),
                    onRetry = onRetry,
                    modifier = Modifier.padding(top = if (wide) 0.dp else 32.dp),
                )
                is HomeUiState.Content -> Dashboard(uiState, wide, actions, onMineChanged)
                is HomeUiState.Offline -> OfflineDashboard(uiState.home, actions)
            }
        }
    }
}

/** Without a connection: the installations of the downloaded package, to start from the device. */
@Composable
private fun OfflineDashboard(home: OfflineHome, actions: HomeActions) {
    Text(
        stringResource(Res.string.home_offline_status, formatDate(home.downloadedAt), timeInPortugal(home.downloadedAt)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OfflinePrepareSlot()
    if (home.installations.isEmpty()) {
        Text(stringResource(Res.string.home_offline_empty), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    home.installations.forEach { item ->
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(item.installationName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(item.customerName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            when (item.visitState) {
                OfflineVisitState.SUBMIT_WAITING -> Text(
                    stringResource(Res.string.home_offline_sending),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OfflineVisitState.SUBMIT_REFUSED -> Text(
                    stringResource(Res.string.home_offline_refused),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                OfflineVisitState.SENT -> Text(
                    stringResource(Res.string.home_offline_sent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OfflineVisitState.IN_PROGRESS, OfflineVisitState.NOT_STARTED -> PrimaryButton(
                    text = stringResource(if (item.visitState == OfflineVisitState.IN_PROGRESS) Res.string.home_offline_continue else Res.string.visit_start),
                    onClick = { actions.onStartOfflineVisit(item.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.Dashboard(state: HomeUiState.Content, wide: Boolean, actions: HomeActions, onMineChanged: (Boolean) -> Unit) {
    val summary = state.summary
    if (wide) OfflineSyncChipSlot(Modifier.align(Alignment.End))
    Text(
        stringResource(Res.string.home_greeting, state.user.name.trim().substringBefore(' ')),
        style = if (wide) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.semantics { heading() },
    )
    if (state.canChooseMine) {
        SegmentedControl(
            options = listOf(stringResource(Res.string.dashboard_mine), stringResource(Res.string.dashboard_all)),
            selected = if (state.mine) 0 else 1,
            onSelect = { onMineChanged(it == 0) },
            modifier = if (wide) Modifier.width(320.dp) else Modifier.fillMaxWidth(),
        )
    }
    val cards: List<@Composable (Modifier) -> Unit> = listOfNotNull(
        { m -> SummaryCard(summary.dueThisMonth, stringResource(Res.string.dashboard_due_this_month), stringResource(Res.string.dashboard_view_list), wide, m) { actions.onOpenPlanning(PlanningView.MONTH) } },
        { m -> SummaryCard(summary.overdue, stringResource(Res.string.dashboard_overdue), stringResource(Res.string.dashboard_view_list), wide, m, emphasis = summary.overdue > 0) { actions.onOpenPlanning(PlanningView.OVERDUE) } },
        { m -> SummaryCard(summary.unscheduled, stringResource(Res.string.dashboard_unscheduled), stringResource(Res.string.dashboard_view_list), wide, m) { actions.onOpenPlanning(PlanningView.UNSCHEDULED) } },
        { m -> SummaryCard(summary.extinguishersDue, stringResource(Res.string.dashboard_extinguishers_due), stringResource(Res.string.dashboard_view_extinguishers), wide, m) { actions.onOpenDueExtinguishers() } },
        // Coordinators and administrators: the visits submitted and waiting for them
        if (state.canValidateVisits) {
            { m -> SummaryCard(summary.visitsAwaitingValidation, stringResource(Res.string.dashboard_awaiting_validation), stringResource(Res.string.dashboard_view_validation), wide, m) { actions.onOpenValidation() } }
        } else {
            null
        },
    )
    if (wide) {
        Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(16.dp)) { cards.forEach { it(Modifier.weight(1f).fillMaxHeight()) } }
    } else {
        // Cards in a row as tall as the tallest
        cards.chunked(2).forEach { pair ->
            Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) { pair.forEach { it(Modifier.weight(1f).fillMaxHeight()) } }
        }
    }
    Alerts(summary, wide, actions)
    OfflinePrepareSlot()
}

/** A count with its label; the whole card opens the matching list. */
@Composable
private fun SummaryCard(count: Int, label: String, linkText: String, wide: Boolean, modifier: Modifier, emphasis: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .background(colors.surface, MaterialTheme.shapes.large)
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.large)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            count.toString(),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (emphasis) colors.error else colors.onSurface,
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, minLines = 2)
        if (wide) {
            Row(modifier = Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(linkText, style = MaterialTheme.typography.labelLarge, color = colors.primary)
                Icon(FireBookIcons.ChevronRight, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun Alerts(summary: PlanningSummary, wide: Boolean, actions: HomeActions) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(Res.string.dashboard_alerts), style = MaterialTheme.typography.titleMedium, color = colors.onSurface, modifier = Modifier.semantics { heading() })
                if (wide) Text(stringResource(Res.string.dashboard_alerts_order), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            TextButton(onClick = { actions.onOpenPlanning(PlanningView.MONTH) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.dashboard_view_planning), style = MaterialTheme.typography.labelLarge)
            }
        }
        val card = Modifier
            .fillMaxWidth()
            .background(colors.surface, MaterialTheme.shapes.large)
            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.large)
            .clip(MaterialTheme.shapes.large)
        if (summary.alerts.isEmpty()) {
            Column(modifier = card.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IconBadge(FireBookIcons.Bell, colors.surfaceVariant, colors.onSurfaceVariant, size = 48.dp)
                Text(stringResource(Res.string.dashboard_no_alerts), style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Text(stringResource(Res.string.dashboard_no_alerts_hint, 60), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            return
        }
        Column(modifier = card) {
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).background(colors.surfaceVariant).padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    HeaderCell(stringResource(Res.string.planning_column_customer), 2.4f)
                    HeaderCell(stringResource(Res.string.planning_filter_city), 1f)
                    HeaderCell(stringResource(Res.string.planning_column_month), 1.2f)
                    HeaderCell(stringResource(Res.string.planning_column_technician), 1.2f)
                    HeaderCell(stringResource(Res.string.due_extinguishers_column_alert), 1.6f)
                }
            }
            summary.alerts.forEachIndexed { index, entry ->
                if (index > 0 || wide) HorizontalDivider(color = colors.outlineVariant)
                if (wide) AlertTableRow(entry) { actions.onOpenInstallation(entry.installationId) } else AlertListRow(entry) { actions.onOpenInstallation(entry.installationId) }
            }
        }
    }
}

@Composable
private fun RowScope.HeaderCell(text: String, weight: Float) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(weight))
}

@Composable
private fun dueMonthText(entry: PlanningEntry): String = entry.nextMaintenance.month?.let { monthOfYear(it, capitalized = true) } ?: "—"

@Composable
private fun technicianText(entry: PlanningEntry): String = entry.technician?.name ?: stringResource(Res.string.planning_no_technician)

/** An alert on phones: customer, installation and city, due month and technician, the alert and blocked tags. */
@Composable
private fun AlertListRow(entry: PlanningEntry, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entry.customerName, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(entry.installationName, entry.city).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${dueMonthText(entry)} · ${technicianText(entry)}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            FlowRow(modifier = Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                entry.alert?.let { AlertTag(it) }
                if (entry.customerStatus == CustomerStatus.BLOCKED) CustomerStatusChip(entry.customerStatus)
            }
        }
        Icon(FireBookIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun AlertTableRow(entry: PlanningEntry, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(modifier = Modifier.weight(2.4f)) {
            Text(entry.customerName, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(entry.installationName, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(entry.city ?: "—", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(dueMonthText(entry), style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, modifier = Modifier.weight(1.2f))
        Text(technicianText(entry), style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.2f))
        FlowRow(modifier = Modifier.weight(1.6f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            entry.alert?.let { AlertTag(it) }
            if (entry.customerStatus == CustomerStatus.BLOCKED) CustomerStatusChip(entry.customerStatus)
        }
        Icon(FireBookIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun Loading(wide: Boolean) {
    SkeletonBlock(32.dp, Modifier.fillMaxWidth(0.4f))
    val cards = if (wide) 4 else 2
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(cards) {
            Column(
                modifier = Modifier.weight(1f).background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SkeletonBlock(28.dp, Modifier.fillMaxWidth(0.3f))
                SkeletonBlock(14.dp, Modifier.fillMaxWidth(0.8f))
            }
        }
    }
    repeat(3) { SkeletonBlock(56.dp, Modifier.fillMaxWidth()) }
}
