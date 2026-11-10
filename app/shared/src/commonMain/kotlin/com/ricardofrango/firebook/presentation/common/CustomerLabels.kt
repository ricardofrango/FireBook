package com.ricardofrango.firebook.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.presentation.components.Chip
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.customer_installations_count_one
import firebook.app.shared.generated.resources.customer_installations_count_other
import firebook.app.shared.generated.resources.customer_status_active
import firebook.app.shared.generated.resources.customer_status_blocked
import firebook.app.shared.generated.resources.customer_status_inactive
import firebook.app.shared.generated.resources.installation_status_active
import firebook.app.shared.generated.resources.installation_status_inactive
import firebook.app.shared.generated.resources.month_1
import firebook.app.shared.generated.resources.month_10
import firebook.app.shared.generated.resources.month_11
import firebook.app.shared.generated.resources.month_12
import firebook.app.shared.generated.resources.month_2
import firebook.app.shared.generated.resources.month_3
import firebook.app.shared.generated.resources.month_4
import firebook.app.shared.generated.resources.month_5
import firebook.app.shared.generated.resources.month_6
import firebook.app.shared.generated.resources.month_7
import firebook.app.shared.generated.resources.month_8
import firebook.app.shared.generated.resources.month_9
import firebook.app.shared.generated.resources.periodicity_annual
import firebook.app.shared.generated.resources.periodicity_monthly
import firebook.app.shared.generated.resources.periodicity_quarterly
import firebook.app.shared.generated.resources.periodicity_semiannual
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

fun CustomerStatus.label(): StringResource = when (this) {
    CustomerStatus.ACTIVE -> Res.string.customer_status_active
    CustomerStatus.INACTIVE -> Res.string.customer_status_inactive
    CustomerStatus.BLOCKED -> Res.string.customer_status_blocked
}

fun InstallationStatus.label(): StringResource = when (this) {
    InstallationStatus.ACTIVE -> Res.string.installation_status_active
    InstallationStatus.INACTIVE -> Res.string.installation_status_inactive
}

fun MaintenancePeriodicity.label(): StringResource = when (this) {
    MaintenancePeriodicity.ANNUAL -> Res.string.periodicity_annual
    MaintenancePeriodicity.SEMIANNUAL -> Res.string.periodicity_semiannual
    MaintenancePeriodicity.QUARTERLY -> Res.string.periodicity_quarterly
    MaintenancePeriodicity.MONTHLY -> Res.string.periodicity_monthly
}

/** Name of [month] (1 to 12) in lowercase, as used inside sentences: "março". */
fun monthName(month: Int): StringResource = when (month) {
    1 -> Res.string.month_1
    2 -> Res.string.month_2
    3 -> Res.string.month_3
    4 -> Res.string.month_4
    5 -> Res.string.month_5
    6 -> Res.string.month_6
    7 -> Res.string.month_7
    8 -> Res.string.month_8
    9 -> Res.string.month_9
    10 -> Res.string.month_10
    11 -> Res.string.month_11
    else -> Res.string.month_12
}

@Composable
fun installationCount(count: Int): String = stringResource(
    if (count == 1) Res.string.customer_installations_count_one else Res.string.customer_installations_count_other,
    count,
)

/**
 * Customer status chip. "Bloqueado" also has a padlock and its own color, so it is not told apart by color alone.
 */
@Composable
fun CustomerStatusChip(status: CustomerStatus) {
    val colors = MaterialTheme.colorScheme
    when (status) {
        CustomerStatus.ACTIVE -> Chip(stringResource(status.label()), colors.primaryContainer, colors.onPrimaryContainer)
        CustomerStatus.INACTIVE -> Chip(stringResource(status.label()), colors.surfaceVariant, colors.onSurfaceVariant)
        CustomerStatus.BLOCKED -> Row(
            modifier = Modifier.background(colors.tertiaryContainer, MaterialTheme.shapes.small).padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(FireBookIcons.Lock, contentDescription = null, tint = colors.onTertiaryContainer, modifier = Modifier.size(14.dp))
            Text(
                stringResource(status.label()),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onTertiaryContainer,
            )
        }
    }
}

@Composable
fun InstallationStatusChip(status: InstallationStatus) {
    val colors = MaterialTheme.colorScheme
    when (status) {
        InstallationStatus.ACTIVE -> Chip(stringResource(status.label()), colors.primaryContainer, colors.onPrimaryContainer)
        InstallationStatus.INACTIVE -> Chip(stringResource(status.label()), colors.surfaceVariant, colors.onSurfaceVariant)
    }
}

/** "10/11/2026": the date of [instant] in Portugal (mainland), the format the company uses. */
fun formatDate(instant: Instant): String {
    // Portugal is UTC+0 in winter and UTC+1 in summer (last Sunday of March to last Sunday of October)
    val utcDays = (instant.epochSeconds).floorDiv(86_400L)
    val (year, month, _) = civilFromDays(utcDays)
    val offsetHours = if (isPortugueseSummerTime(instant.epochSeconds, year)) 1 else 0
    val (y, m, d) = civilFromDays((instant.epochSeconds + offsetHours * 3_600L).floorDiv(86_400L))
    check(month in 1..12)
    return "${d.toString().padStart(2, '0')}/${m.toString().padStart(2, '0')}/$y"
}

private fun isPortugueseSummerTime(epochSeconds: Long, year: Int): Boolean {
    val start = lastSundayAtOneUtc(year, 3)
    val end = lastSundayAtOneUtc(year, 10)
    return epochSeconds in start until end
}

/** 01:00 UTC on the last Sunday of [month], when Portugal changes the clock. */
private fun lastSundayAtOneUtc(year: Int, month: Int): Long {
    val lastDay = daysFromCivil(year, month + 1, 1) - 1
    // 1970-01-01 was a Thursday; Sunday is 3 days later
    val dayOfWeek = (lastDay - 3).mod(7L)
    return (lastDay - dayOfWeek) * 86_400L + 3_600L
}

// Howard Hinnant's civil calendar algorithms, for dates without a date library
private fun civilFromDays(days: Long): Triple<Int, Int, Int> {
    val z = days + 719_468
    val era = (z).floorDiv(146_097L)
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
    val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
    val y = (yoe + era * 400 + if (m <= 2) 1 else 0).toInt()
    return Triple(y, m, d)
}

private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
    val (y, m) = if (month > 12) (year + 1) to (month - 12) else year to month
    val yy = (if (m <= 2) y - 1 else y).toLong()
    val era = (yy).floorDiv(400L)
    val yoe = yy - era * 400
    val mp = (m + 9) % 12
    val doy = (153 * mp + 2) / 5 + day - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146_097 + doe - 719_468
}
