package com.ricardofrango.firebook.presentation.extinguisherform

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.ExtinguisherAgent
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherDraft
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherField
import com.ricardofrango.firebook.extinguishers.domain.FieldError
import com.ricardofrango.firebook.extinguishers.domain.SaveFailure
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeError
import com.ricardofrango.firebook.presentation.common.label
import com.ricardofrango.firebook.presentation.components.DateField
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.FieldPair
import com.ricardofrango.firebook.presentation.components.FireBookSelectField
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.FormGroupTitle
import com.ricardofrango.firebook.presentation.components.FormSheet
import com.ricardofrango.firebook.presentation.components.rememberFormSheetController
import com.ricardofrango.firebook.presentation.customerform.Field
import com.ricardofrango.firebook.presentation.customerform.Footer
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_cancel
import firebook.app.shared.generated.resources.action_close
import firebook.app.shared.generated.resources.action_ok
import firebook.app.shared.generated.resources.customer_form_error_save
import firebook.app.shared.generated.resources.customer_form_error_too_long
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.extinguisher_brand
import firebook.app.shared.generated.resources.extinguisher_capacity
import firebook.app.shared.generated.resources.extinguisher_error_not_found
import firebook.app.shared.generated.resources.extinguisher_error_replacement
import firebook.app.shared.generated.resources.extinguisher_error_status_changed
import firebook.app.shared.generated.resources.extinguisher_form_agent
import firebook.app.shared.generated.resources.extinguisher_form_agent_description
import firebook.app.shared.generated.resources.extinguisher_form_agent_description_hint
import firebook.app.shared.generated.resources.extinguisher_form_brand_hint
import firebook.app.shared.generated.resources.extinguisher_form_choose_date
import firebook.app.shared.generated.resources.extinguisher_form_date_hint
import firebook.app.shared.generated.resources.extinguisher_form_edit_title
import firebook.app.shared.generated.resources.extinguisher_form_error_agent_description
import firebook.app.shared.generated.resources.extinguisher_form_error_charge_before_manufacture
import firebook.app.shared.generated.resources.extinguisher_form_error_fields_one
import firebook.app.shared.generated.resources.extinguisher_form_error_fields_other
import firebook.app.shared.generated.resources.extinguisher_form_error_future_date
import firebook.app.shared.generated.resources.extinguisher_form_error_hydraulic_before_manufacture
import firebook.app.shared.generated.resources.extinguisher_form_error_invalid_date
import firebook.app.shared.generated.resources.extinguisher_form_error_invalid_number
import firebook.app.shared.generated.resources.extinguisher_form_error_missing_number
import firebook.app.shared.generated.resources.extinguisher_form_error_number_in_use
import firebook.app.shared.generated.resources.extinguisher_form_error_serial_in_use
import firebook.app.shared.generated.resources.extinguisher_form_expected_weight
import firebook.app.shared.generated.resources.extinguisher_form_installation
import firebook.app.shared.generated.resources.extinguisher_form_location_hint
import firebook.app.shared.generated.resources.extinguisher_form_new_title
import firebook.app.shared.generated.resources.extinguisher_form_nominal_charge
import firebook.app.shared.generated.resources.extinguisher_form_number
import firebook.app.shared.generated.resources.extinguisher_form_number_hint
import firebook.app.shared.generated.resources.extinguisher_form_pressure
import firebook.app.shared.generated.resources.extinguisher_form_registry_hint
import firebook.app.shared.generated.resources.extinguisher_form_serial_hint
import firebook.app.shared.generated.resources.extinguisher_form_tare
import firebook.app.shared.generated.resources.extinguisher_form_unit
import firebook.app.shared.generated.resources.extinguisher_in_service_on
import firebook.app.shared.generated.resources.extinguisher_last_charge
import firebook.app.shared.generated.resources.extinguisher_last_hydraulic_test
import firebook.app.shared.generated.resources.extinguisher_location_detail
import firebook.app.shared.generated.resources.extinguisher_manufactured_on
import firebook.app.shared.generated.resources.extinguisher_registry_number
import firebook.app.shared.generated.resources.extinguisher_section_characteristics
import firebook.app.shared.generated.resources.extinguisher_section_dates
import firebook.app.shared.generated.resources.extinguisher_section_identification
import firebook.app.shared.generated.resources.extinguisher_section_location
import firebook.app.shared.generated.resources.extinguisher_section_notes
import firebook.app.shared.generated.resources.extinguisher_serial_number
import firebook.app.shared.generated.resources.installation_customer
import firebook.app.shared.generated.resources.installation_form_block
import firebook.app.shared.generated.resources.installation_form_building
import firebook.app.shared.generated.resources.installation_form_floor
import firebook.app.shared.generated.resources.installation_form_zone
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * "Novo extintor" in an installation, or "Editar extintor" ([editing]). With [replacesId], the new extinguisher
 * replaces that one once saved. Full screen on phones; a side panel over [background] on wide screens.
 */
@Composable
fun ExtinguisherFormScreen(
    installationId: String,
    editing: Extinguisher?,
    replacesId: String?,
    onClose: () -> Unit,
    onSaved: (Extinguisher) -> Unit,
    background: @Composable () -> Unit,
) {
    val viewModel = koinViewModel<ExtinguisherFormViewModel>(key = "extinguisher-form-${editing?.id ?: "new-$installationId-$replacesId"}") {
        parametersOf(installationId, editing, replacesId)
    }
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val header by viewModel.header.collectAsStateWithLifecycle()
    val sheet = rememberFormSheetController()
    LaunchedEffect(uiState) {
        (uiState as? ExtinguisherFormUiState.Saved)?.let {
            onSaved(it.extinguisher)
            sheet.close()
        }
    }
    val saving = uiState == ExtinguisherFormUiState.Saving || uiState is ExtinguisherFormUiState.Saved
    val state = uiState

    FormSheet(
        controller = sheet,
        title = if (editing == null) stringResource(Res.string.extinguisher_form_new_title) else stringResource(Res.string.extinguisher_form_edit_title, editing.number),
        closeDescription = stringResource(Res.string.action_close),
        closeEnabled = !saving,
        onClosed = onClose,
        background = background,
        footer = {
            Footer(
                saving,
                failedToConnect = (state as? ExtinguisherFormUiState.Error)?.failure == SaveFailure.NO_CONNECTION ||
                    (state as? ExtinguisherFormUiState.ReplaceFailed)?.error == StatusChangeError.NO_CONNECTION,
                onCancel = sheet::close,
                onSave = viewModel::save,
            )
        },
    ) {
        Fields(header, draft, state, enabled = !saving, update = viewModel::update)
    }
}

@Composable
private fun ColumnScope.Fields(
    header: FormHeader?,
    draft: ExtinguisherDraft,
    state: ExtinguisherFormUiState,
    enabled: Boolean,
    update: ((ExtinguisherDraft) -> ExtinguisherDraft) -> Unit,
) {
    val fields = (state as? ExtinguisherFormUiState.Invalid)?.fields.orEmpty()
    @Composable
    fun error(field: ExtinguisherField): String? = fields[field]?.let { stringResource(it.message(field)) }

    when (state) {
        is ExtinguisherFormUiState.Invalid -> if (fields.size > 1) {
            ErrorAlert(stringResource(Res.string.extinguisher_form_error_fields_other, fields.size))
        } else {
            ErrorAlert(stringResource(Res.string.extinguisher_form_error_fields_one))
        }
        is ExtinguisherFormUiState.Error -> ErrorAlert(
            stringResource(state.failure.message()),
            icon = if (state.failure == SaveFailure.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
        )
        is ExtinguisherFormUiState.ReplaceFailed -> ErrorAlert(
            stringResource(state.error.message()),
            icon = if (state.error == StatusChangeError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
        )
        else -> Unit
    }
    // Where the extinguisher goes; it cannot change here (transfers do that)
    if (header != null) {
        ReadOnly(stringResource(Res.string.extinguisher_form_installation), header.installationName)
        ReadOnly(stringResource(Res.string.installation_customer), header.customerName)
    }

    FormGroupTitle(stringResource(Res.string.extinguisher_section_identification))
    Field(
        draft.number, { v -> update { it.copy(number = v) } }, stringResource(Res.string.extinguisher_form_number), enabled,
        placeholder = stringResource(Res.string.extinguisher_form_number_hint), error = error(ExtinguisherField.NUMBER),
    )
    Field(draft.registryNumber, { v -> update { it.copy(registryNumber = v) } }, stringResource(Res.string.extinguisher_registry_number), enabled, placeholder = stringResource(Res.string.extinguisher_form_registry_hint))
    Field(
        draft.serialNumber, { v -> update { it.copy(serialNumber = v) } }, stringResource(Res.string.extinguisher_serial_number), enabled,
        placeholder = stringResource(Res.string.extinguisher_form_serial_hint), error = error(ExtinguisherField.SERIAL_NUMBER),
    )
    Field(draft.brand, { v -> update { it.copy(brand = v) } }, stringResource(Res.string.extinguisher_brand), enabled, placeholder = stringResource(Res.string.extinguisher_form_brand_hint))

    FormGroupTitle(stringResource(Res.string.extinguisher_section_characteristics))
    FireBookSelectField(
        label = stringResource(Res.string.extinguisher_form_agent),
        selected = draft.agent,
        options = ExtinguisherAgent.entries,
        optionLabel = { stringResource(it.label()) },
        onSelect = { a -> update { it.copy(agent = a) } },
        placeholder = "",
        enabled = enabled,
        height = 56.dp,
    )
    if (draft.agent == ExtinguisherAgent.OTHER) {
        Field(
            draft.agentDescription, { v -> update { it.copy(agentDescription = v) } }, stringResource(Res.string.extinguisher_form_agent_description), enabled,
            placeholder = stringResource(Res.string.extinguisher_form_agent_description_hint), error = error(ExtinguisherField.AGENT_DESCRIPTION),
        )
    }
    FieldPair(
        firstWeight = 1.4f,
        first = { m ->
            Field(draft.capacity, { v -> update { it.copy(capacity = v) } }, stringResource(Res.string.extinguisher_capacity), enabled, modifier = m, keyboardType = KeyboardType.Decimal, error = error(ExtinguisherField.CAPACITY))
        },
        second = { m ->
            FireBookSelectField(
                label = stringResource(Res.string.extinguisher_form_unit),
                selected = draft.capacityUnit,
                options = CapacityUnit.entries,
                optionLabel = { stringResource(it.label()) },
                onSelect = { u -> update { it.copy(capacityUnit = u) } },
                placeholder = "",
                enabled = enabled,
                height = 56.dp,
                modifier = m,
            )
        },
    )
    Field(draft.pressureBar, { v -> update { it.copy(pressureBar = v) } }, stringResource(Res.string.extinguisher_form_pressure), enabled, keyboardType = KeyboardType.Decimal, error = error(ExtinguisherField.PRESSURE))
    FieldPair(
        first = { m -> Field(draft.tareKg, { v -> update { it.copy(tareKg = v) } }, stringResource(Res.string.extinguisher_form_tare), enabled, modifier = m, keyboardType = KeyboardType.Decimal, error = error(ExtinguisherField.TARE)) },
        second = { m ->
            Field(draft.nominalChargeKg, { v -> update { it.copy(nominalChargeKg = v) } }, stringResource(Res.string.extinguisher_form_nominal_charge), enabled, modifier = m, keyboardType = KeyboardType.Decimal, error = error(ExtinguisherField.NOMINAL_CHARGE))
        },
    )
    Field(draft.expectedWeightKg, { v -> update { it.copy(expectedWeightKg = v) } }, stringResource(Res.string.extinguisher_form_expected_weight), enabled, keyboardType = KeyboardType.Decimal, error = error(ExtinguisherField.EXPECTED_WEIGHT))

    FormGroupTitle(stringResource(Res.string.extinguisher_section_dates))
    Date(draft.manufacturedOn, { v -> update { it.copy(manufacturedOn = v) } }, Res.string.extinguisher_manufactured_on, enabled, error(ExtinguisherField.MANUFACTURED_ON))
    Date(draft.inServiceOn, { v -> update { it.copy(inServiceOn = v) } }, Res.string.extinguisher_in_service_on, enabled, error(ExtinguisherField.IN_SERVICE_ON))
    Date(draft.lastHydraulicTestOn, { v -> update { it.copy(lastHydraulicTestOn = v) } }, Res.string.extinguisher_last_hydraulic_test, enabled, error(ExtinguisherField.LAST_HYDRAULIC_TEST_ON))
    Date(draft.lastChargeOn, { v -> update { it.copy(lastChargeOn = v) } }, Res.string.extinguisher_last_charge, enabled, error(ExtinguisherField.LAST_CHARGE_ON))

    FormGroupTitle(stringResource(Res.string.extinguisher_section_location))
    FieldPair(
        first = { m -> Field(draft.building, { v -> update { it.copy(building = v) } }, stringResource(Res.string.installation_form_building), enabled, modifier = m) },
        second = { m -> Field(draft.block, { v -> update { it.copy(block = v) } }, stringResource(Res.string.installation_form_block), enabled, modifier = m) },
    )
    FieldPair(
        first = { m -> Field(draft.floor, { v -> update { it.copy(floor = v) } }, stringResource(Res.string.installation_form_floor), enabled, modifier = m) },
        second = { m -> Field(draft.zone, { v -> update { it.copy(zone = v) } }, stringResource(Res.string.installation_form_zone), enabled, modifier = m) },
    )
    Field(draft.locationDetail, { v -> update { it.copy(locationDetail = v) } }, stringResource(Res.string.extinguisher_location_detail), enabled, placeholder = stringResource(Res.string.extinguisher_form_location_hint))

    FormGroupTitle(stringResource(Res.string.extinguisher_section_notes))
    Field(draft.notes, { v -> update { it.copy(notes = v) } }, stringResource(Res.string.extinguisher_section_notes), enabled, multiLine = true)
}

@Composable
private fun ReadOnly(label: String, value: String) {
    FireBookTextField(value = value, onValueChange = {}, label = label, enabled = false, minHeight = 56.dp, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun Date(value: String, onValueChange: (String) -> Unit, label: StringResource, enabled: Boolean, error: String?) {
    DateField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(label),
        placeholder = stringResource(Res.string.extinguisher_form_date_hint),
        chooseDescription = stringResource(Res.string.extinguisher_form_choose_date) + " — " + stringResource(label),
        confirmText = stringResource(Res.string.action_ok),
        dismissText = stringResource(Res.string.action_cancel),
        enabled = enabled,
        errorMessage = error,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun FieldError.message(field: ExtinguisherField): StringResource = when (this) {
    FieldError.REQUIRED -> if (field == ExtinguisherField.AGENT_DESCRIPTION) Res.string.extinguisher_form_error_agent_description else Res.string.extinguisher_form_error_missing_number
    FieldError.IN_USE -> if (field == ExtinguisherField.SERIAL_NUMBER) Res.string.extinguisher_form_error_serial_in_use else Res.string.extinguisher_form_error_number_in_use
    FieldError.INVALID_NUMBER -> Res.string.extinguisher_form_error_invalid_number
    FieldError.INVALID_DATE -> Res.string.extinguisher_form_error_invalid_date
    FieldError.FUTURE_DATE -> Res.string.extinguisher_form_error_future_date
    FieldError.BEFORE_MANUFACTURE ->
        if (field == ExtinguisherField.LAST_CHARGE_ON) Res.string.extinguisher_form_error_charge_before_manufacture else Res.string.extinguisher_form_error_hydraulic_before_manufacture
}

private fun SaveFailure.message(): StringResource = when (this) {
    SaveFailure.TEXT_TOO_LONG -> Res.string.customer_form_error_too_long
    SaveFailure.NOT_FOUND -> Res.string.extinguisher_error_not_found
    SaveFailure.NO_CONNECTION -> Res.string.customer_form_error_save
    SaveFailure.UNEXPECTED -> Res.string.error_unexpected
}

private fun StatusChangeError.message(): StringResource = when (this) {
    StatusChangeError.NO_CONNECTION -> Res.string.customer_form_error_save
    StatusChangeError.INVALID_REPLACEMENT -> Res.string.extinguisher_error_replacement
    StatusChangeError.INVALID_STATUS_CHANGE -> Res.string.extinguisher_error_status_changed
    else -> Res.string.error_unexpected
}
