package com.ricardofrango.firebook.presentation.customer

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.domain.Address
import com.ricardofrango.firebook.customers.domain.AuditInfo
import com.ricardofrango.firebook.customers.domain.Contact
import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.customers.domain.InstallationSummary
import com.ricardofrango.firebook.customers.domain.UserRef
import com.ricardofrango.firebook.presentation.common.AddressBlock
import com.ricardofrango.firebook.presentation.common.BlockedCustomerNotice
import com.ricardofrango.firebook.presentation.common.ContactBlock
import com.ricardofrango.firebook.presentation.common.CustomerStatusChip
import com.ricardofrango.firebook.presentation.common.isEmpty
import com.ricardofrango.firebook.presentation.common.placeSummary
import com.ricardofrango.firebook.presentation.common.InstallationStatusChip
import com.ricardofrango.firebook.presentation.common.RefreshOnReturn
import com.ricardofrango.firebook.presentation.common.formatDate
import com.ricardofrango.firebook.presentation.common.monthName
import com.ricardofrango.firebook.presentation.components.BackLink
import com.ricardofrango.firebook.presentation.components.EditIconButton
import com.ricardofrango.firebook.presentation.components.DetailRow
import com.ricardofrango.firebook.presentation.components.DetailRows
import com.ricardofrango.firebook.presentation.components.DetailSection
import com.ricardofrango.firebook.presentation.components.DetailsTopBar
import com.ricardofrango.firebook.presentation.components.LoadErrorState
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.NavigationRow
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.customers.LoadError
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.presentation.theme.FireBookTheme
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.customer_additional_contact
import firebook.app.shared.generated.resources.customer_additional_contact_label
import firebook.app.shared.generated.resources.customer_audit
import firebook.app.shared.generated.resources.customer_data_consent
import firebook.app.shared.generated.resources.customer_main_contact
import firebook.app.shared.generated.resources.customer_main_contact_label
import firebook.app.shared.generated.resources.customer_report_email
import firebook.app.shared.generated.resources.customer_edit
import firebook.app.shared.generated.resources.customer_error_load
import firebook.app.shared.generated.resources.customer_error_not_found
import firebook.app.shared.generated.resources.customer_no_installations
import firebook.app.shared.generated.resources.customer_no_installations_hint
import firebook.app.shared.generated.resources.customer_number
import firebook.app.shared.generated.resources.customer_number_tax
import firebook.app.shared.generated.resources.customer_section_admin_notes
import firebook.app.shared.generated.resources.customer_section_billing_address
import firebook.app.shared.generated.resources.customer_section_contacts
import firebook.app.shared.generated.resources.customer_section_installations
import firebook.app.shared.generated.resources.customer_section_preferences
import firebook.app.shared.generated.resources.customers_title
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.installation_month_undefined
import firebook.app.shared.generated.resources.installation_new
import firebook.app.shared.generated.resources.installation_planned_in
import firebook.app.shared.generated.resources.no
import firebook.app.shared.generated.resources.yes
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/**
 * A customer: address, contacts, preferences, notes, and installations. [canEdit] shows "Editar cliente" and
 * "Nova instalação", and the administrative notes (technicians only look up the rest).
 */
@Composable
fun CustomerDetailsScreen(
    viewModel: CustomerDetailsViewModel,
    canEdit: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenInstallation: (InstallationSummary) -> Unit,
    onCreateInstallation: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    RefreshOnReturn { viewModel.refresh(quietly = true) }
    CustomerDetailsContent(uiState, canEdit, onBack, onEdit, onOpenInstallation, onCreateInstallation, onRetry = { viewModel.refresh() })
}

@Composable
fun CustomerDetailsContent(
    uiState: CustomerDetailsUiState,
    canEdit: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenInstallation: (InstallationSummary) -> Unit,
    onCreateInstallation: () -> Unit,
    onRetry: () -> Unit,
) {
    val wide = LocalWideLayout.current
    val customer = (uiState as? CustomerDetailsUiState.Content)?.customer
    val back = stringResource(Res.string.action_back)
    // Above the system navigation bar: there is no bottom bar to keep the content clear of it
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars)) {
        if (!wide) {
            DetailsTopBar(customer?.name.orEmpty(), back, onBack) {
                if (canEdit && customer != null) EditIconButton(stringResource(Res.string.customer_edit), onEdit)
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = if (wide) 32.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (wide) BackLink(stringResource(Res.string.customers_title), onBack)
            when (uiState) {
                CustomerDetailsUiState.Loading -> Skeleton(wide)
                is CustomerDetailsUiState.Error -> LoadErrorState(
                    icon = if (uiState.error == LoadError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                    title = stringResource(if (uiState.error == LoadError.NOT_FOUND) Res.string.customer_error_not_found else Res.string.customer_error_load),
                    message = stringResource(if (uiState.error == LoadError.NO_CONNECTION) Res.string.error_no_connection else Res.string.error_unexpected),
                    retryText = if (uiState.error == LoadError.NOT_FOUND) null else stringResource(Res.string.action_retry),
                    onRetry = onRetry,
                    modifier = Modifier.padding(top = if (wide) 0.dp else 32.dp),
                )
                is CustomerDetailsUiState.Content -> Details(uiState.customer, canEdit, wide, onEdit, onOpenInstallation, onCreateInstallation)
            }
        }
    }
}

@Composable
private fun ColumnScope.Details(
    customer: Customer,
    canEdit: Boolean,
    wide: Boolean,
    onEdit: () -> Unit,
    onOpenInstallation: (InstallationSummary) -> Unit,
    onCreateInstallation: () -> Unit,
) {
    val subtitle = if (customer.taxNumber != null) {
        stringResource(Res.string.customer_number_tax, customer.number, customer.taxNumber)
    } else {
        stringResource(Res.string.customer_number, customer.number)
    }
    if (wide) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(customer.name, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
                StatusLine(customer.status, subtitle, Modifier.padding(top = 6.dp))
            }
            if (canEdit) EditIconButton(stringResource(Res.string.customer_edit), onEdit)
        }
        if (customer.status == CustomerStatus.BLOCKED) BlockedCustomerNotice()
        // Two columns, as in the design: address and contacts, then preferences and notes
        val sections: List<@Composable (Modifier) -> Unit> = listOfNotNull(
            if (customer.billingAddress.isEmpty()) null else { m -> AddressSection(customer.billingAddress, m) },
            if (customer.hasContacts()) { m -> ContactsSection(customer, m) } else null,
            { m -> PreferencesSection(customer, m) },
            if (canEdit && !customer.adminNotes.isNullOrBlank()) { m -> NotesSection(customer.adminNotes, m) } else null,
        )
        sections.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.height(IntrinsicSize.Max)) {
                row.forEach { section -> section(Modifier.weight(1f).fillMaxHeight()) }
                if (row.size == 1) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            }
        }
    } else {
        StatusLine(customer.status, subtitle)
        if (customer.status == CustomerStatus.BLOCKED) BlockedCustomerNotice()
        if (!customer.billingAddress.isEmpty()) AddressSection(customer.billingAddress)
        if (customer.hasContacts()) ContactsSection(customer)
        PreferencesSection(customer)
        if (canEdit && !customer.adminNotes.isNullOrBlank()) NotesSection(customer.adminNotes)
    }
    InstallationsSection(customer.installations, canEdit, onOpenInstallation, onCreateInstallation)
    Text(
        stringResource(
            Res.string.customer_audit,
            formatDate(customer.audit.createdAt),
            customer.audit.createdBy.name,
            formatDate(customer.audit.updatedAt),
            customer.audit.updatedBy.name,
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 16.dp),
    )
}

@Composable
private fun StatusLine(status: CustomerStatus, text: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CustomerStatusChip(status)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Street, then "postal code city", then "municipality · district", as plain lines. */
internal fun Address.lines(): List<String> = listOfNotNull(
    street,
    listOfNotNull(postalCode, city).joinToString(" ").takeIf { it.isNotBlank() },
    listOfNotNull(municipality, district).joinToString(" · ").takeIf { it.isNotBlank() },
)

private fun Customer.hasContacts() = (listOf(mainContact) + additionalContacts).any { c -> listOf(c.name, c.phone, c.email).any { !it.isNullOrBlank() } }

@Composable
private fun AddressSection(address: Address, modifier: Modifier = Modifier) {
    DetailSection(stringResource(Res.string.customer_section_billing_address), modifier) { AddressBlock(address) }
}

@Composable
private fun ContactsSection(customer: Customer, modifier: Modifier = Modifier) {
    val contacts = listOf(customer.mainContact) + customer.additionalContacts
    DetailSection(stringResource(Res.string.customer_section_contacts), modifier) {
        contacts.forEachIndexed { index, contact ->
            if (listOf(contact.name, contact.phone, contact.email).all { it.isNullOrBlank() }) return@forEachIndexed
            val main = index == 0
            val label = contact.name?.let {
                stringResource(if (main) Res.string.customer_main_contact_label else Res.string.customer_additional_contact_label, it)
            } ?: stringResource(if (main) Res.string.customer_main_contact else Res.string.customer_additional_contact)
            ContactBlock(label, contact.role, contact.phone, contact.email, divider = index < contacts.lastIndex)
        }
    }
}

@Composable
private fun PreferencesSection(customer: Customer, modifier: Modifier = Modifier) {
    val yes = stringResource(Res.string.yes)
    val no = stringResource(Res.string.no)
    DetailSection(stringResource(Res.string.customer_section_preferences), modifier) {
        DetailRows(
            stringResource(Res.string.customer_report_email) to (if (customer.reportEmailConsent) yes else no),
            stringResource(Res.string.customer_data_consent) to (if (customer.dataProcessingConsent) yes else no),
        )
    }
}

@Composable
private fun NotesSection(notes: String, modifier: Modifier = Modifier) {
    DetailSection(stringResource(Res.string.customer_section_admin_notes), modifier) { DetailRow(null, notes, divider = false) }
}

@Composable
private fun InstallationsSection(
    installations: List<InstallationSummary>,
    canEdit: Boolean,
    onOpen: (InstallationSummary) -> Unit,
    onCreate: () -> Unit,
) {
    DetailSection(
        title = stringResource(Res.string.customer_section_installations, installations.size),
        action = if (canEdit && installations.isNotEmpty()) {
            { TextButton(onClick = onCreate, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.installation_new), style = MaterialTheme.typography.labelLarge) } }
        } else {
            null
        },
    ) {
        if (installations.isEmpty()) {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.customer_no_installations), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                if (canEdit) {
                    Text(stringResource(Res.string.customer_no_installations_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    OutlinedButton(onClick = onCreate, shape = MaterialTheme.shapes.medium, modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp)) {
                        Icon(FireBookIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(Res.string.installation_new), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        } else {
            installations.forEachIndexed { index, installation ->
                val month = installation.plannedMonth?.let { stringResource(Res.string.installation_planned_in, stringResource(monthName(it))) }
                    ?: stringResource(Res.string.installation_month_undefined)
                val place = placeSummary(installation.building, installation.block, installation.floor, installation.zone)
                NavigationRow(
                    title = installation.name,
                    lines = if (LocalWideLayout.current) {
                        listOf(listOf(place, month).filter { it.isNotBlank() }.joinToString(" · "))
                    } else {
                        listOf(place, month)
                    },
                    onClick = { onOpen(installation) },
                    divider = index < installations.lastIndex,
                    trailing = if (installation.status == InstallationStatus.INACTIVE) {
                        { InstallationStatusChip(installation.status) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun Skeleton(wide: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (wide) SkeletonBlock(40.dp, Modifier.fillMaxWidth(0.5f))
        SkeletonBlock(24.dp, Modifier.fillMaxWidth(0.4f))
        repeat(3) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SkeletonBlock(14.dp, Modifier.fillMaxWidth(0.3f))
                SkeletonBlock(18.dp, Modifier.fillMaxWidth(0.8f))
            }
        }
    }
}

private val previewCustomer = Customer(
    id = "1", number = "1042", name = "Armazéns Silva & Filhos, Lda.", taxNumber = "501234567",
    billingAddress = Address("Rua da Indústria, 120", "4470-000", "Maia", "Maia", "Porto"),
    mainContact = Contact("Rui Silva", null, "+351 229 000 000", "faturacao@silvaefilhos.pt"),
    additionalContacts = listOf(Contact("Maria Costa", "Contabilidade", "912 000 000", null)),
    status = CustomerStatus.ACTIVE, adminNotes = "Pagamento a 30 dias.", reportEmailConsent = true, dataProcessingConsent = true,
    audit = AuditInfo(Instant.parse("2026-11-10T10:00:00Z"), UserRef("a", "Ana Mendes"), Instant.parse("2026-11-12T10:00:00Z"), UserRef("b", "Bruno Carvalho")),
    installations = listOf(InstallationSummary("i1", "Armazém A — Receção", Address("Rua da Indústria, 120"), MaintenancePeriodicity.ANNUAL, 3, InstallationStatus.ACTIVE)),
)

@Preview
@Composable
private fun CustomerDetailsPreview() {
    FireBookTheme { CustomerDetailsContent(CustomerDetailsUiState.Content(previewCustomer), true, {}, {}, {}, {}, {}) }
}
