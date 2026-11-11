package com.ricardofrango.firebook.presentation.installationform

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.customers.InstallationStatus
import com.ricardofrango.firebook.customers.MaintenancePeriodicity
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.customers.domain.InstallationDraft
import com.ricardofrango.firebook.customers.domain.SaveError
import com.ricardofrango.firebook.customers.domain.Technician
import com.ricardofrango.firebook.presentation.common.label
import com.ricardofrango.firebook.presentation.common.monthName
import com.ricardofrango.firebook.presentation.components.DateField
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import com.ricardofrango.firebook.presentation.components.FieldPair
import com.ricardofrango.firebook.presentation.components.FireBookSelectField
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.FormGroupTitle
import com.ricardofrango.firebook.presentation.components.FormSheet
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.components.rememberFormSheetController
import com.ricardofrango.firebook.presentation.customerform.Field
import com.ricardofrango.firebook.presentation.customerform.Footer
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_cancel
import firebook.app.shared.generated.resources.action_close
import firebook.app.shared.generated.resources.action_ok
import firebook.app.shared.generated.resources.extinguisher_form_clear_date
import firebook.app.shared.generated.resources.extinguisher_form_date_hint
import firebook.app.shared.generated.resources.installation_form_error_last_maintenance
import firebook.app.shared.generated.resources.installation_form_last_maintenance_hint
import firebook.app.shared.generated.resources.installation_last_maintenance
import firebook.app.shared.generated.resources.customer_form_city
import firebook.app.shared.generated.resources.customer_form_contact_name
import firebook.app.shared.generated.resources.customer_form_error_postal_code
import firebook.app.shared.generated.resources.customer_form_error_save
import firebook.app.shared.generated.resources.customer_form_error_too_long
import firebook.app.shared.generated.resources.customer_form_phone
import firebook.app.shared.generated.resources.customer_form_phone_hint
import firebook.app.shared.generated.resources.customer_form_postal_code
import firebook.app.shared.generated.resources.customer_form_save
import firebook.app.shared.generated.resources.customer_form_street_hint
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.installation_access_instructions
import firebook.app.shared.generated.resources.installation_address
import firebook.app.shared.generated.resources.installation_customer
import firebook.app.shared.generated.resources.installation_form_block
import firebook.app.shared.generated.resources.installation_form_building
import firebook.app.shared.generated.resources.installation_form_coordinates
import firebook.app.shared.generated.resources.installation_form_coordinates_hint
import firebook.app.shared.generated.resources.installation_form_edit_title
import firebook.app.shared.generated.resources.installation_form_error_coordinates
import firebook.app.shared.generated.resources.installation_form_error_missing_name
import firebook.app.shared.generated.resources.installation_form_error_technician
import firebook.app.shared.generated.resources.installation_form_floor
import firebook.app.shared.generated.resources.installation_form_name
import firebook.app.shared.generated.resources.installation_form_name_hint
import firebook.app.shared.generated.resources.installation_form_new_title
import firebook.app.shared.generated.resources.installation_form_status
import firebook.app.shared.generated.resources.installation_form_zone
import firebook.app.shared.generated.resources.installation_form_zone_hint
import firebook.app.shared.generated.resources.installation_none
import firebook.app.shared.generated.resources.installation_periodicity
import firebook.app.shared.generated.resources.installation_planned_month
import firebook.app.shared.generated.resources.installation_section_access
import firebook.app.shared.generated.resources.installation_section_location
import firebook.app.shared.generated.resources.installation_section_maintenance
import firebook.app.shared.generated.resources.installation_section_site_contact
import firebook.app.shared.generated.resources.installation_section_technical_notes
import firebook.app.shared.generated.resources.installation_undefined
import firebook.app.shared.generated.resources.installation_usual_technician
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.user_form_error_not_found
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * "Nova instalação" for a customer, or "Editar instalação" ([editing]). Full screen on phones; a side panel over
 * [background] on wide screens.
 */
@Composable
fun InstallationFormScreen(
    customerId: String,
    customerName: String,
    editing: Installation?,
    onClose: () -> Unit,
    onSaved: (Installation) -> Unit,
    background: @Composable () -> Unit,
) {
    val viewModel = koinViewModel<InstallationFormViewModel>(key = "installation-form-${editing?.id ?: "new-$customerId"}") {
        parametersOf(customerId, customerName, editing)
    }
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val technicians by viewModel.technicians.collectAsStateWithLifecycle()
    val sheet = rememberFormSheetController()
    LaunchedEffect(uiState) {
        (uiState as? InstallationFormUiState.Saved)?.let {
            onSaved(it.installation)
            sheet.close()
        }
    }
    val saving = uiState == InstallationFormUiState.Saving || uiState is InstallationFormUiState.Saved
    val error = (uiState as? InstallationFormUiState.Error)?.error

    FormSheet(
        controller = sheet,
        title = stringResource(if (editing == null) Res.string.installation_form_new_title else Res.string.installation_form_edit_title),
        closeDescription = stringResource(Res.string.action_close),
        closeEnabled = !saving,
        onClosed = onClose,
        background = background,
        footer = { Footer(saving, failedToConnect = error == SaveError.NO_CONNECTION, onCancel = sheet::close, onSave = viewModel::save) },
    ) {
        Fields(customerName, draft, technicians, error, enabled = !saving, update = viewModel::update)
    }
}

@Composable
private fun ColumnScope.Fields(
    customerName: String,
    draft: InstallationDraft,
    technicians: List<Technician>,
    error: SaveError?,
    enabled: Boolean,
    update: ((InstallationDraft) -> InstallationDraft) -> Unit,
) {
    error?.generalMessage()?.let { ErrorAlert(stringResource(it), icon = if (error == SaveError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error) }
    // The customer cannot change; shown so the office knows where the installation goes
    FireBookTextField(value = customerName, onValueChange = {}, label = stringResource(Res.string.installation_customer), enabled = false, minHeight = 56.dp, modifier = Modifier.fillMaxWidth())

    FormGroupTitle(stringResource(Res.string.installation_section_location))
    Field(
        draft.name, { v -> update { it.copy(name = v) } }, stringResource(Res.string.installation_form_name), enabled,
        placeholder = stringResource(Res.string.installation_form_name_hint),
        error = if (error == SaveError.MISSING_NAME) stringResource(Res.string.installation_form_error_missing_name) else null,
    )
    Field(draft.address.street.orEmpty(), { v -> update { it.copy(address = it.address.copy(street = v)) } }, stringResource(Res.string.installation_address), enabled, placeholder = stringResource(Res.string.customer_form_street_hint))
    FieldPair(
        first = { m ->
            Field(
                draft.address.postalCode.orEmpty(), { v -> update { it.copy(address = it.address.copy(postalCode = v)) } }, stringResource(Res.string.customer_form_postal_code), enabled,
                modifier = m, placeholder = "0000-000", keyboardType = KeyboardType.Number,
                error = if (error == SaveError.INVALID_POSTAL_CODE) stringResource(Res.string.customer_form_error_postal_code) else null,
            )
        },
        second = { m -> Field(draft.address.city.orEmpty(), { v -> update { it.copy(address = it.address.copy(city = v)) } }, stringResource(Res.string.customer_form_city), enabled, modifier = m) },
    )
    FieldPair(
        first = { m -> Field(draft.building, { v -> update { it.copy(building = v) } }, stringResource(Res.string.installation_form_building), enabled, modifier = m) },
        second = { m -> Field(draft.block, { v -> update { it.copy(block = v) } }, stringResource(Res.string.installation_form_block), enabled, modifier = m) },
    )
    FieldPair(
        first = { m -> Field(draft.floor, { v -> update { it.copy(floor = v) } }, stringResource(Res.string.installation_form_floor), enabled, modifier = m) },
        second = { m -> Field(draft.zone, { v -> update { it.copy(zone = v) } }, stringResource(Res.string.installation_form_zone), enabled, modifier = m, placeholder = stringResource(Res.string.installation_form_zone_hint)) },
    )
    Field(
        draft.coordinates, { v -> update { it.copy(coordinates = v) } }, stringResource(Res.string.installation_form_coordinates), enabled,
        placeholder = stringResource(Res.string.installation_form_coordinates_hint),
        error = if (error == SaveError.INVALID_COORDINATES) stringResource(Res.string.installation_form_error_coordinates) else null,
    )

    FormGroupTitle(stringResource(Res.string.installation_section_access))
    Field(draft.accessInstructions, { v -> update { it.copy(accessInstructions = v) } }, stringResource(Res.string.installation_access_instructions), enabled, multiLine = true)

    FormGroupTitle(stringResource(Res.string.installation_section_site_contact))
    Field(draft.siteContactName, { v -> update { it.copy(siteContactName = v) } }, stringResource(Res.string.customer_form_contact_name), enabled)
    Field(draft.siteContactPhone, { v -> update { it.copy(siteContactPhone = v) } }, stringResource(Res.string.customer_form_phone), enabled, placeholder = stringResource(Res.string.customer_form_phone_hint), keyboardType = KeyboardType.Phone)

    FormGroupTitle(stringResource(Res.string.installation_section_maintenance))
    FireBookSelectField(
        label = stringResource(Res.string.installation_periodicity),
        selected = draft.periodicity,
        options = MaintenancePeriodicity.entries,
        optionLabel = { stringResource(it.label()) },
        onSelect = { p -> update { it.copy(periodicity = p) } },
        placeholder = "",
        enabled = enabled,
        height = 56.dp,
    )
    val undefined = stringResource(Res.string.installation_undefined)
    FireBookSelectField(
        label = stringResource(Res.string.installation_planned_month),
        selected = draft.plannedMonth,
        options = listOf<Int?>(null) + (1..12).toList(),
        optionLabel = { month -> month?.let { stringResource(monthName(it)).replaceFirstChar { c -> c.uppercase() } } ?: undefined },
        onSelect = { m -> update { it.copy(plannedMonth = m) } },
        placeholder = undefined,
        enabled = enabled,
        height = 56.dp,
    )
    DateField(
        value = draft.lastMaintenanceOn,
        onValueChange = { v -> update { it.copy(lastMaintenanceOn = v) } },
        label = stringResource(Res.string.installation_last_maintenance),
        placeholder = stringResource(Res.string.extinguisher_form_date_hint),
        clearDescription = stringResource(Res.string.extinguisher_form_clear_date),
        confirmText = stringResource(Res.string.action_ok),
        dismissText = stringResource(Res.string.action_cancel),
        enabled = enabled,
        errorMessage = if (error == SaveError.INVALID_DATE) stringResource(Res.string.installation_form_error_last_maintenance) else null,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        stringResource(Res.string.installation_form_last_maintenance_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
    val none = stringResource(Res.string.installation_none)
    FireBookSelectField(
        label = stringResource(Res.string.installation_usual_technician),
        selected = technicians.firstOrNull { it.id == draft.usualTechnicianId },
        options = listOf<Technician?>(null) + technicians,
        optionLabel = { it?.name ?: none },
        onSelect = { t -> update { it.copy(usualTechnicianId = t?.id) } },
        placeholder = none,
        enabled = enabled,
        isError = error == SaveError.INVALID_TECHNICIAN,
        errorMessage = if (error == SaveError.INVALID_TECHNICIAN) stringResource(Res.string.installation_form_error_technician) else null,
        height = 56.dp,
    )
    FireBookSelectField(
        label = stringResource(Res.string.installation_form_status),
        selected = draft.status,
        options = InstallationStatus.entries,
        optionLabel = { stringResource(it.label()) },
        onSelect = { s -> update { it.copy(status = s) } },
        placeholder = "",
        enabled = enabled,
        height = 56.dp,
    )

    FormGroupTitle(stringResource(Res.string.installation_section_technical_notes))
    Field(draft.technicalNotes, { v -> update { it.copy(technicalNotes = v) } }, stringResource(Res.string.installation_section_technical_notes), enabled, multiLine = true)
}

private fun SaveError.generalMessage() = when (this) {
    SaveError.NO_CONNECTION -> Res.string.customer_form_error_save
    SaveError.UNEXPECTED -> Res.string.error_unexpected
    SaveError.NOT_FOUND -> Res.string.user_form_error_not_found
    SaveError.TEXT_TOO_LONG -> Res.string.customer_form_error_too_long
    else -> null
}
