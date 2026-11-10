package com.ricardofrango.firebook.presentation.extinguisherform

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.extinguishers.CapacityUnit
import com.ricardofrango.firebook.extinguishers.domain.ChangeExtinguisherStatusUseCase
import com.ricardofrango.firebook.extinguishers.domain.Extinguisher
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherDraft
import com.ricardofrango.firebook.extinguishers.domain.ExtinguisherSaveResult
import com.ricardofrango.firebook.extinguishers.domain.SaveExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.StatusChangeResult
import com.ricardofrango.firebook.presentation.common.formatDecimal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * "Novo extintor" in [installationId], or "Editar extintor" for [editing]. A new extinguisher starts with the
 * installation's building, block, floor, and zone. With [replacesId] (from "Substituir" → "Criar novo extintor"),
 * the new extinguisher then takes that one's place.
 */
class ExtinguisherFormViewModel(
    val installationId: String,
    val editing: Extinguisher?,
    private val replacesId: String?,
    private val saveExtinguisherUseCase: SaveExtinguisherUseCase,
    private val changeStatusUseCase: ChangeExtinguisherStatusUseCase,
    private val getInstallationUseCase: GetInstallationUseCase,
) : ViewModel() {

    private val _draft = MutableStateFlow(editing?.toDraft() ?: ExtinguisherDraft())
    val draft: StateFlow<ExtinguisherDraft> = _draft.asStateFlow()

    private val _uiState = MutableStateFlow<ExtinguisherFormUiState>(ExtinguisherFormUiState.Idle)
    val uiState: StateFlow<ExtinguisherFormUiState> = _uiState.asStateFlow()

    private val _header = MutableStateFlow(editing?.let { FormHeader(it.installation.name, it.installation.customerName) })
    val header: StateFlow<FormHeader?> = _header.asStateFlow()

    /** The extinguisher already created, when only the replacement is left to do. */
    private var created: Extinguisher? = null

    init {
        if (editing == null) {
            viewModelScope.launch {
                val installation = (getInstallationUseCase(installationId) as? LoadResult.Loaded)?.value ?: return@launch
                _header.value = FormHeader(installation.name, installation.customerName)
                // Only where the user has not typed anything yet
                _draft.value = _draft.value.let { d ->
                    d.copy(
                        building = d.building.ifEmpty { installation.building.orEmpty() },
                        block = d.block.ifEmpty { installation.block.orEmpty() },
                        floor = d.floor.ifEmpty { installation.floor.orEmpty() },
                        zone = d.zone.ifEmpty { installation.zone.orEmpty() },
                    )
                }
            }
        }
    }

    fun update(change: (ExtinguisherDraft) -> ExtinguisherDraft) {
        _draft.value = change(_draft.value)
        // Field errors stay until saving again, so the user sees what is left to correct
        if (_uiState.value is ExtinguisherFormUiState.Error) _uiState.value = ExtinguisherFormUiState.Idle
    }

    fun save() {
        if (_uiState.value == ExtinguisherFormUiState.Saving) return
        _uiState.value = ExtinguisherFormUiState.Saving
        viewModelScope.launch {
            val saved = created ?: when (val result = saveExtinguisherUseCase(installationId, editing?.id, _draft.value)) {
                is ExtinguisherSaveResult.Saved -> result.extinguisher
                is ExtinguisherSaveResult.Invalid -> {
                    _uiState.value = ExtinguisherFormUiState.Invalid(result.fields)
                    return@launch
                }
                is ExtinguisherSaveResult.Failed -> {
                    _uiState.value = ExtinguisherFormUiState.Error(result.failure)
                    return@launch
                }
            }
            if (replacesId == null || editing != null) {
                _uiState.value = ExtinguisherFormUiState.Saved(saved)
                return@launch
            }
            created = saved
            _uiState.value = when (val result = changeStatusUseCase.replace(replacesId, saved.id)) {
                is StatusChangeResult.Changed -> ExtinguisherFormUiState.Saved(saved)
                is StatusChangeResult.Failed -> ExtinguisherFormUiState.ReplaceFailed(result.error)
            }
        }
    }
}

private fun Double?.text() = this?.let(::formatDecimal).orEmpty()

private fun Extinguisher.toDraft() = ExtinguisherDraft(
    number = number,
    registryNumber = registryNumber.orEmpty(),
    serialNumber = serialNumber.orEmpty(),
    brand = brand.orEmpty(),
    agent = agent,
    agentDescription = agentDescription.orEmpty(),
    capacity = capacity.text(),
    capacityUnit = capacityUnit ?: CapacityUnit.KG,
    pressureBar = pressureBar.text(),
    tareKg = tareKg.text(),
    nominalChargeKg = nominalChargeKg.text(),
    expectedWeightKg = expectedWeightKg.text(),
    manufacturedOn = manufacturedOn?.format().orEmpty(),
    inServiceOn = inServiceOn?.format().orEmpty(),
    lastHydraulicTestOn = lastHydraulicTestOn?.format().orEmpty(),
    lastChargeOn = lastChargeOn?.format().orEmpty(),
    building = building.orEmpty(),
    block = block.orEmpty(),
    floor = floor.orEmpty(),
    zone = zone.orEmpty(),
    locationDetail = locationDetail.orEmpty(),
    notes = notes.orEmpty(),
)
