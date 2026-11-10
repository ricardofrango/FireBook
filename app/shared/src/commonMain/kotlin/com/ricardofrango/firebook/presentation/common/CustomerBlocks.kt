package com.ricardofrango.firebook.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.address_district
import firebook.app.shared.generated.resources.address_municipality
import firebook.app.shared.generated.resources.address_municipality_district
import firebook.app.shared.generated.resources.customer_blocked_message
import firebook.app.shared.generated.resources.customer_blocked_title
import org.jetbrains.compose.resources.stringResource

/**
 * Shown on a blocked customer's details and installations: there is an unpaid invoice, and the technician must tell
 * the customer that maintenance can only be done once it is paid (the client's rule, REQUIREMENTS section 4.2).
 */
@Composable
fun BlockedCustomerNotice(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.tertiaryContainer, MaterialTheme.shapes.medium)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(FireBookIcons.Lock, contentDescription = null, tint = colors.onTertiaryContainer, modifier = Modifier.size(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(Res.string.customer_blocked_title), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = colors.onTertiaryContainer)
            Text(stringResource(Res.string.customer_blocked_message), style = MaterialTheme.typography.bodyMedium, color = colors.onTertiaryContainer)
        }
    }
}

/** An address as in the designs: street, "postal code city", then "Concelho: … · Distrito: …" in a lighter color. */
@Composable
fun AddressBlock(address: Address, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(vertical = 10.dp)) {
        address.street?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface) }
        listOfNotNull(address.postalCode, address.city).joinToString(" ").takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        }
        val region = when {
            address.municipality != null && address.district != null -> stringResource(Res.string.address_municipality_district, address.municipality, address.district)
            address.municipality != null -> stringResource(Res.string.address_municipality, address.municipality)
            address.district != null -> stringResource(Res.string.address_district, address.district)
            else -> null
        }
        region?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Whether [AddressBlock] would show anything. */
fun Address.isEmpty() = listOf(street, postalCode, city, municipality, district).all { it.isNullOrBlank() }

/**
 * A contact: "[label]" over its role, then the phone and email as links that open the dialer and the email app.
 * [divider] separates it from the next contact.
 */
@Composable
fun ContactBlock(label: String, role: String?, phone: String?, email: String?, divider: Boolean) {
    val uriHandler = LocalUriHandler.current
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        role?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface) }
        phone?.let { value -> ContactLink(FireBookIcons.Phone, value) { uriHandler.openUri("tel:" + value.filterNot { it.isWhitespace() }) } }
        email?.let { value -> ContactLink(FireBookIcons.Mail, value) { uriHandler.openUri("mailto:$value") } }
    }
    if (divider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun ContactLink(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.heightIn(min = 40.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** "Edifício · Bloco · Piso · Zona" of an installation, with the parts it has. */
fun placeSummary(building: String?, block: String?, floor: String?, zone: String?): String =
    listOfNotNull(building, block?.prefixedIfNumber("Bloco"), floor?.prefixedIfNumber("Piso"), zone).joinToString(" · ")

/** "2" becomes "Bloco 2"; text the office typed in full ("Bloco 2", "Rés-do-chão") stays as it is. */
private fun String.prefixedIfNumber(word: String) = if (firstOrNull()?.let { it.isDigit() || it == '-' } == true) "$word $this" else this
