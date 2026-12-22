package com.ricardofrango.firebook.presentation.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.presentation.components.LinkButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.offline.PrepareError
import com.ricardofrango.firebook.presentation.offline.PrepareUiState
import com.ricardofrango.firebook.presentation.offline.PrepareViewModel
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.account_offline_data
import firebook.app.shared.generated.resources.account_offline_last
import firebook.app.shared.generated.resources.account_offline_age_days_one
import firebook.app.shared.generated.resources.account_offline_age_days_other
import firebook.app.shared.generated.resources.account_offline_age_hours_one
import firebook.app.shared.generated.resources.account_offline_age_hours_other
import firebook.app.shared.generated.resources.account_offline_age_minutes_one
import firebook.app.shared.generated.resources.account_offline_age_minutes_other
import firebook.app.shared.generated.resources.account_offline_age_now
import firebook.app.shared.generated.resources.logout_blocked_other_technician
import firebook.app.shared.generated.resources.account_offline_needs_connection
import firebook.app.shared.generated.resources.account_offline_never
import firebook.app.shared.generated.resources.account_offline_pending_link
import firebook.app.shared.generated.resources.account_offline_pending_none
import firebook.app.shared.generated.resources.account_offline_pending_one
import firebook.app.shared.generated.resources.account_offline_pending_other
import firebook.app.shared.generated.resources.account_offline_refresh
import firebook.app.shared.generated.resources.account_offline_refreshing
import firebook.app.shared.generated.resources.offline_prepare_error_failed
import firebook.app.shared.generated.resources.offline_prepare_error_no_connection
import firebook.app.shared.generated.resources.offline_prepare_stale
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** How long ago the offline package was downloaded, as "Última transferência" says it. */
sealed interface DownloadAge {
    data object Now : DownloadAge
    data class Minutes(val count: Int) : DownloadAge
    data class Hours(val count: Int) : DownloadAge
    data class Days(val count: Int) : DownloadAge
}

/** [elapsed] since the download, in whole minutes, hours or days ("agora" under a minute, or with a clock behind). */
fun downloadAge(elapsed: Duration): DownloadAge = when {
    elapsed < 1.minutes -> DownloadAge.Now
    elapsed < 1.hours -> DownloadAge.Minutes(elapsed.inWholeMinutes.toInt())
    elapsed < 1.days -> DownloadAge.Hours(elapsed.inWholeHours.toInt())
    else -> DownloadAge.Days(elapsed.inWholeDays.toInt())
}

/**
 * "Dados offline" in "A minha conta": when the package was last downloaded, the signed-in technician's changes waiting
 * on the device ([pendingMine], opening "Alterações pendentes"), whether another technician's wait too
 * ([othersWaiting]), and "Atualizar dados offline". The same download as the home's "Preparar para sair" card
 * ([PrepareViewModel]); the counts and the connection come from [AccountUiState].
 */
@Composable
fun AccountOfflineData(prepare: PrepareViewModel, pendingMine: Int, othersWaiting: Boolean, online: Boolean, onOpenPending: () -> Unit) {
    val prepareState by prepare.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { prepare.refresh() }
    AccountOfflineDataContent(prepareState, pendingMine, othersWaiting, online, onRefresh = { prepare.prepare() }, onOpenPending = onOpenPending)
}

@Composable
fun AccountOfflineDataContent(
    prepare: PrepareUiState,
    pending: Int,
    othersWaiting: Boolean,
    online: Boolean,
    onRefresh: () -> Unit,
    onOpenPending: () -> Unit,
    now: Instant = Clock.System.now(),
) {
    val colors = MaterialTheme.colorScheme
    AccountSection(stringResource(Res.string.account_offline_data)) {
        AccountCard {
            val last = prepare.lastDownloadedAt
            AccountValueRow(
                stringResource(Res.string.account_offline_last),
                if (last == null) stringResource(Res.string.account_offline_never) else downloadAgeText(downloadAge(now - last)),
            )
            val pendingText = when (pending) {
                0 -> stringResource(Res.string.account_offline_pending_none)
                1 -> stringResource(Res.string.account_offline_pending_one)
                else -> stringResource(Res.string.account_offline_pending_other, pending)
            }
            AccountValueRow(pendingText, "", divider = true, trailing = if (pending > 0) {
                { LinkButton(stringResource(Res.string.account_offline_pending_link), onClick = onOpenPending) }
            } else {
                null
            })
            if (othersWaiting) {
                Text(
                    stringResource(Res.string.logout_blocked_other_technician),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                )
            }
            HorizontalDivider(color = colors.outlineVariant)
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                if (prepare.stale) Text(stringResource(Res.string.offline_prepare_stale), style = MaterialTheme.typography.bodyMedium, color = colors.error)
                prepare.error?.let { error ->
                    Text(
                        stringResource(if (error == PrepareError.NO_CONNECTION) Res.string.offline_prepare_error_no_connection else Res.string.offline_prepare_error_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.error,
                    )
                }
                if (prepare.working) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.primary, trackColor = colors.surfaceVariant)
                }
                SecondaryButton(
                    stringResource(if (prepare.working) Res.string.account_offline_refreshing else Res.string.account_offline_refresh),
                    onClick = onRefresh,
                    enabled = online && !prepare.working,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!online) {
                    Text(
                        stringResource(Res.string.account_offline_needs_connection),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
    }
}

@Composable
private fun downloadAgeText(age: DownloadAge): String = when (age) {
    DownloadAge.Now -> stringResource(Res.string.account_offline_age_now)
    is DownloadAge.Minutes -> if (age.count == 1) stringResource(Res.string.account_offline_age_minutes_one) else stringResource(Res.string.account_offline_age_minutes_other, age.count)
    is DownloadAge.Hours -> if (age.count == 1) stringResource(Res.string.account_offline_age_hours_one) else stringResource(Res.string.account_offline_age_hours_other, age.count)
    is DownloadAge.Days -> if (age.count == 1) stringResource(Res.string.account_offline_age_days_one) else stringResource(Res.string.account_offline_age_days_other, age.count)
}
