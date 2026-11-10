package com.ricardofrango.firebook.presentation.customerform

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.customers.CustomerStatus
import com.ricardofrango.firebook.customers.domain.Contact
import com.ricardofrango.firebook.customers.domain.Customer
import com.ricardofrango.firebook.customers.domain.CustomerDraft
import com.ricardofrango.firebook.customers.domain.SaveError
import com.ricardofrango.firebook.presentation.common.label
import com.ricardofrango.firebook.presentation.components.ConfirmDialog
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.FieldPair
import com.ricardofrango.firebook.presentation.components.FireBookSelectField
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.FormGroupTitle
import com.ricardofrango.firebook.presentation.components.FormSheet
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.components.SwitchRow
import com.ricardofrango.firebook.presentation.components.rememberFormSheetController
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_cancel
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.customer_form_contact_name_hint
import firebook.app.shared.generated.resources.customer_form_contact_number
import firebook.app.shared.generated.resources.customer_form_contact_role_hint
import firebook.app.shared.generated.resources.customer_form_saving
import firebook.app.shared.generated.resources.action_close
import firebook.app.shared.generated.resources.customer_data_consent
import firebook.app.shared.generated.resources.customer_form_add_contact
import firebook.app.shared.generated.resources.customer_form_city
import firebook.app.shared.generated.resources.customer_form_confirm_block
import firebook.app.shared.generated.resources.customer_form_confirm_block_action
import firebook.app.shared.generated.resources.customer_form_confirm_block_title
import firebook.app.shared.generated.resources.customer_form_confirm_inactive
import firebook.app.shared.generated.resources.customer_form_confirm_inactive_action
import firebook.app.shared.generated.resources.customer_form_confirm_inactive_title
import firebook.app.shared.generated.resources.customer_form_contact_name
import firebook.app.shared.generated.resources.customer_form_contact_role
import firebook.app.shared.generated.resources.customer_form_district
import firebook.app.shared.generated.resources.customer_form_edit_title
import firebook.app.shared.generated.resources.customer_form_email
import firebook.app.shared.generated.resources.customer_form_error_contact_name
import firebook.app.shared.generated.resources.customer_form_error_missing_name
import firebook.app.shared.generated.resources.customer_form_error_missing_number
import firebook.app.shared.generated.resources.customer_form_error_number_in_use
import firebook.app.shared.generated.resources.customer_form_error_postal_code
import firebook.app.shared.generated.resources.customer_form_error_save
import firebook.app.shared.generated.resources.customer_form_error_tax_number
import firebook.app.shared.generated.resources.customer_form_error_too_long
import firebook.app.shared.generated.resources.customer_form_municipality
import firebook.app.shared.generated.resources.customer_form_name
import firebook.app.shared.generated.resources.customer_form_new_title
import firebook.app.shared.generated.resources.customer_form_no_contacts
import firebook.app.shared.generated.resources.customer_form_number
import firebook.app.shared.generated.resources.customer_form_number_hint
import firebook.app.shared.generated.resources.customer_form_phone
import firebook.app.shared.generated.resources.customer_form_phone_hint
import firebook.app.shared.generated.resources.customer_form_postal_code
import firebook.app.shared.generated.resources.customer_form_remove_contact
import firebook.app.shared.generated.resources.customer_form_save
import firebook.app.shared.generated.resources.customer_form_street
import firebook.app.shared.generated.resources.customer_form_street_hint
import firebook.app.shared.generated.resources.customer_form_tax_number
import firebook.app.shared.generated.resources.customer_form_tax_number_hint
import firebook.app.shared.generated.resources.customer_report_email
import firebook.app.shared.generated.resources.customer_section_additional_contacts
import firebook.app.shared.generated.resources.customer_section_admin_notes
import firebook.app.shared.generated.resources.customer_section_billing_address
import firebook.app.shared.generated.resources.customer_section_identification
import firebook.app.shared.generated.resources.customer_section_main_contact
import firebook.app.shared.generated.resources.customer_section_preferences
import firebook.app.shared.generated.resources.customer_section_status
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.login_error_invalid_email
import firebook.app.shared.generated.resources.user_form_error_not_found
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * "Novo cliente" or "Editar cliente" ([editing]). Full screen on phones; a side panel over [background] on wide screens.
 * [onSaved] gets the saved customer before the form closes.
 */
@Composable
fun CustomerFormScreen(editing: Customer?, onClose: () -> Unit, onSaved: (Customer) -> Unit, background: @Composable () -> Unit) {
    val viewModel = koinViewModel<CustomerFormViewModel>(key = "customer-form-${editing?.id ?: "new"}") { parametersOf(editing) }
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sheet = rememberFormSheetController()
    var confirmStatus by remember { mutableStateOf(false) }
    LaunchedEffect(uiState) {
        (uiState as? CustomerFormUiState.Saved)?.let {
            onSaved(it.customer)
            sheet.close()
        }
    }
    val saving = uiState == CustomerFormUiState.Saving || uiState is CustomerFormUiState.Saved
    val error = (uiState as? CustomerFormUiState.Error)?.error

    FormSheet(
        controller = sheet,
        title = stringResource(if (editing == null) Res.string.customer_form_new_title else Res.string.customer_form_edit_title),
        closeDescription = stringResource(Res.string.action_close),
        closeEnabled = !saving,
        onClosed = onClose,
        background = background,
        footer = {
            Footer(
                saving = saving,
                failedToConnect = error == SaveError.NO_CONNECTION,
                onCancel = sheet::close,
                onSave = { if (viewModel.needsStatusConfirmation) confirmStatus = true else viewModel.save() },
            )
        },
    ) {
        CustomerFormFields(draft, error, enabled = !saving, viewModel)
    }

    if (confirmStatus) {
        val name = draft.name.ifBlank { editing?.name.orEmpty() }
        val blocking = draft.status == CustomerStatus.BLOCKED
        ConfirmDialog(
            message = stringResource(if (blocking) Res.string.customer_form_confirm_block_title else Res.string.customer_form_confirm_inactive_title, name) +
                "\n\n" + stringResource(if (blocking) Res.string.customer_form_confirm_block else Res.string.customer_form_confirm_inactive),
            confirmText = stringResource(if (blocking) Res.string.customer_form_confirm_block_action else Res.string.customer_form_confirm_inactive_action),
            dismissText = stringResource(Res.string.action_cancel),
            onConfirm = {
                confirmStatus = false
                viewModel.save()
            },
            onDismiss = { confirmStatus = false },
        )
    }
}

@Composable
internal fun RowScope.Footer(saving: Boolean, failedToConnect: Boolean, onCancel: () -> Unit, onSave: () -> Unit) {
    val wide = LocalWideLayout.current
    val buttonModifier = if (wide) Modifier.widthIn(min = 160.dp) else Modifier.weight(1f)
    SecondaryButton(stringResource(Res.string.action_cancel), onClick = onCancel, enabled = !saving, modifier = buttonModifier)
    PrimaryButton(
        text = stringResource(
            when {
                saving -> Res.string.customer_form_saving
                failedToConnect -> Res.string.action_retry
                else -> Res.string.customer_form_save
            },
        ),
        onClick = onSave,
        loading = saving,
        loadingDescription = stringResource(Res.string.loading),
        modifier = buttonModifier,
    )
}

@Composable
private fun ColumnScope.CustomerFormFields(draft: CustomerDraft, error: SaveError?, enabled: Boolean, viewModel: CustomerFormViewModel) {
    val update = viewModel::update
    error?.generalMessage()?.let { ErrorAlert(stringResource(it), icon = if (error == SaveError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error) }

    FormGroupTitle(stringResource(Res.string.customer_section_identification))
    Field(
        draft.number, { v -> update { it.copy(number = v) } }, stringResource(Res.string.customer_form_number), enabled,
        placeholder = stringResource(Res.string.customer_form_number_hint),
        error = when (error) {
            SaveError.MISSING_NUMBER -> stringResource(Res.string.customer_form_error_missing_number)
            SaveError.NUMBER_IN_USE -> stringResource(Res.string.customer_form_error_number_in_use)
            else -> null
        },
    )
    Field(
        draft.name, { v -> update { it.copy(name = v) } }, stringResource(Res.string.customer_form_name), enabled,
        error = if (error == SaveError.MISSING_NAME) stringResource(Res.string.customer_form_error_missing_name) else null,
    )
    Field(
        draft.taxNumber, { v -> update { it.copy(taxNumber = v) } }, stringResource(Res.string.customer_form_tax_number), enabled,
        placeholder = stringResource(Res.string.customer_form_tax_number_hint),
        keyboardType = KeyboardType.Number,
        error = if (error == SaveError.INVALID_TAX_NUMBER) stringResource(Res.string.customer_form_error_tax_number) else null,
    )

    FormGroupTitle(stringResource(Res.string.customer_section_billing_address))
    val address = draft.billingAddress
    Field(address.street.orEmpty(), { v -> update { it.copy(billingAddress = it.billingAddress.copy(street = v)) } }, stringResource(Res.string.customer_form_street), enabled, placeholder = stringResource(Res.string.customer_form_street_hint))
    FieldPair(
        first = { m ->
            Field(
                address.postalCode.orEmpty(), { v -> update { it.copy(billingAddress = it.billingAddress.copy(postalCode = v)) } }, stringResource(Res.string.customer_form_postal_code), enabled,
                placeholder = "0000-000", modifier = m, keyboardType = KeyboardType.Number,
                error = if (error == SaveError.INVALID_POSTAL_CODE) stringResource(Res.string.customer_form_error_postal_code) else null,
            )
        },
        second = { m -> Field(address.city.orEmpty(), { v -> update { it.copy(billingAddress = it.billingAddress.copy(city = v)) } }, stringResource(Res.string.customer_form_city), enabled, modifier = m) },
    )
    FieldPair(
        first = { m -> Field(address.municipality.orEmpty(), { v -> update { it.copy(billingAddress = it.billingAddress.copy(municipality = v)) } }, stringResource(Res.string.customer_form_municipality), enabled, modifier = m) },
        second = { m -> Field(address.district.orEmpty(), { v -> update { it.copy(billingAddress = it.billingAddress.copy(district = v)) } }, stringResource(Res.string.customer_form_district), enabled, modifier = m) },
    )

    FormGroupTitle(stringResource(Res.string.customer_section_main_contact))
    val contact = draft.mainContact
    val emailError = if (error == SaveError.INVALID_EMAIL) stringResource(Res.string.login_error_invalid_email) else null
    Field(contact.name.orEmpty(), { v -> update { it.copy(mainContact = it.mainContact.copy(name = v)) } }, stringResource(Res.string.customer_form_contact_name), enabled)
    Field(contact.phone.orEmpty(), { v -> update { it.copy(mainContact = it.mainContact.copy(phone = v)) } }, stringResource(Res.string.customer_form_phone), enabled, placeholder = stringResource(Res.string.customer_form_phone_hint), keyboardType = KeyboardType.Phone)
    Field(
        contact.email.orEmpty(), { v -> update { it.copy(mainContact = it.mainContact.copy(email = v)) } }, stringResource(Res.string.customer_form_email), enabled,
        keyboardType = KeyboardType.Email,
        error = emailError?.takeIf { !contact.email.isNullOrBlank() },
    )

    FormGroupTitle(stringResource(Res.string.customer_section_additional_contacts))
    if (draft.additionalContacts.isEmpty()) {
        Text(stringResource(Res.string.customer_form_no_contacts), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    draft.additionalContacts.forEachIndexed { index, additional ->
        ContactCard(index, additional, enabled, error, viewModel)
    }
    OutlinedButton(
        onClick = viewModel::addContact,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Icon(FireBookIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(Res.string.customer_form_add_contact), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
    }

    FormGroupTitle(stringResource(Res.string.customer_section_status))
    FireBookSelectField(
        label = stringResource(Res.string.customer_section_status),
        selected = draft.status,
        options = CustomerStatus.entries,
        optionLabel = { stringResource(it.label()) },
        onSelect = { status -> update { it.copy(status = status) } },
        placeholder = "",
        enabled = enabled,
        height = 56.dp,
    )

    FormGroupTitle(stringResource(Res.string.customer_section_preferences))
    SwitchRow(stringResource(Res.string.customer_report_email), draft.reportEmailConsent, { v -> update { it.copy(reportEmailConsent = v) } }, enabled = enabled)
    SwitchRow(stringResource(Res.string.customer_data_consent), draft.dataProcessingConsent, { v -> update { it.copy(dataProcessingConsent = v) } }, enabled = enabled)

    FormGroupTitle(stringResource(Res.string.customer_section_admin_notes))
    Field(draft.adminNotes, { v -> update { it.copy(adminNotes = v) } }, stringResource(Res.string.customer_section_admin_notes), enabled, multiLine = true)
}

/** One additional contact: name, function, phone, email, and a remove button. */
@Composable
private fun ContactCard(index: Int, contact: Contact, enabled: Boolean, error: SaveError?, viewModel: CustomerFormViewModel) {
    val change = { transform: (Contact) -> Contact -> viewModel.updateContact(index, transform) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.customer_form_contact_number, index + 1),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            IconButton(onClick = { viewModel.removeContact(index) }, enabled = enabled) {
                Icon(FireBookIcons.Delete, contentDescription = stringResource(Res.string.customer_form_remove_contact), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Field(
            contact.name.orEmpty(), { v -> change { it.copy(name = v) } }, stringResource(Res.string.customer_form_contact_name), enabled,
            placeholder = stringResource(Res.string.customer_form_contact_name_hint),
            error = if (error == SaveError.MISSING_CONTACT_NAME && contact.name.isNullOrBlank()) stringResource(Res.string.customer_form_error_contact_name) else null,
        )
        Field(contact.role.orEmpty(), { v -> change { it.copy(role = v) } }, stringResource(Res.string.customer_form_contact_role), enabled, placeholder = stringResource(Res.string.customer_form_contact_role_hint))
        val phoneField: @Composable (Modifier) -> Unit = { m ->
            Field(contact.phone.orEmpty(), { v -> change { it.copy(phone = v) } }, stringResource(Res.string.customer_form_phone), enabled, modifier = m, keyboardType = KeyboardType.Phone)
        }
        val emailField: @Composable (Modifier) -> Unit = { m ->
            Field(
                contact.email.orEmpty(), { v -> change { it.copy(email = v) } }, stringResource(Res.string.customer_form_email), enabled, modifier = m,
                keyboardType = KeyboardType.Email,
                error = if (error == SaveError.INVALID_EMAIL && !contact.email.isNullOrBlank()) stringResource(Res.string.login_error_invalid_email) else null,
            )
        }
        // Side by side only in the wide side panel; on phones a phone number would be cut off
        if (LocalWideLayout.current) {
            FieldPair(first = phoneField, second = emailField)
        } else {
            phoneField(Modifier.fillMaxWidth())
            emailField(Modifier.fillMaxWidth())
        }
    }
}

/** A form field: 56dp tall, label inside, error under it. */
@Composable
internal fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier.fillMaxWidth(),
    placeholder: String? = null,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    multiLine: Boolean = false,
) {
    FireBookTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        enabled = enabled,
        placeholder = placeholder,
        isError = error != null,
        errorMessage = error,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        minHeight = 56.dp,
        singleLine = !multiLine,
        minLines = if (multiLine) 3 else 1,
        modifier = modifier,
    )
}

private fun SaveError.generalMessage() = when (this) {
    SaveError.NO_CONNECTION -> Res.string.customer_form_error_save
    SaveError.UNEXPECTED -> Res.string.error_unexpected
    SaveError.NOT_FOUND -> Res.string.user_form_error_not_found
    SaveError.TEXT_TOO_LONG -> Res.string.customer_form_error_too_long
    // Shown next to the field they concern
    else -> null
}
