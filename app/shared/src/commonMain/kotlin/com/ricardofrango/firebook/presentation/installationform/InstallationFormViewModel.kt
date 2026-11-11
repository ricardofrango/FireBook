package com.ricardofrango.firebook.presentation.installationform

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ricardofrango.firebook.common.LoadResult
import com.ricardofrango.firebook.customers.domain.GetTechniciansUseCase
import com.ricardofrango.firebook.customers.domain.Installation
import com.ricardofrango.firebook.customers.domain.InstallationDraft
import com.ricardofrango.firebook.customers.domain.SaveInstallationUseCase
import com.ricardofrango.firebook.customers.domain.SaveResult
import com.ricardofrango.firebook.customers.domain.Technician
import com.ricardofrango.firebook.customers.domain.formatCoordinates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** "Nova instalação" for a customer, or "Editar instalação" for [editing]. Loads the technicians to choose from. */
class InstallationFormViewModel(
    val customerId: String,
    val customerName: String,
    val editing: Installation?,
    private val saveInstallationUseCase: SaveInstallationUseCase,
    private val getTechniciansUseCase: GetTechniciansUseCase,
) : ViewModel() {

    private val _draft = MutableStateFlow(editing?.toDraft() ?: InstallationDraft())
    val draft: StateFlow<InstallationDraft> = _draft.asStateFlow()

    private val _uiState = MutableStateFlow<InstallationFormUiState>(InstallationFormUiState.Idle)
    val uiState: StateFlow<InstallationFormUiState> = _uiState.asStateFlow()

    private val _technicians = MutableStateFlow(listOfNotNull(editing?.usualTechnician?.let { Technician(it.id, it.name, com.ricardofrango.firebook.auth.Role.MAINTENANCE_TECHNICIAN) }))

    /** Choices for "Técnico habitual". Keeps the current one even if they are no longer an active technician. */
    val technicians: StateFlow<List<Technician>> = _technicians.asStateFlow()

    init {
        viewModelScope.launch {
            val result = getTechniciansUseCase()
            if (result is LoadResult.Loaded) {
                val current = editing?.usualTechnician
                _technicians.value = result.value +
                    listOfNotNull(current?.takeIf { c -> result.value.none { it.id == c.id } }?.let { Technician(it.id, it.name, com.ricardofrango.firebook.auth.Role.MAINTENANCE_TECHNICIAN) })
            }
        }
    }

    fun update(change: (InstallationDraft) -> InstallationDraft) {
        _draft.value = change(_draft.value)
        if (_uiState.value is InstallationFormUiState.Error) _uiState.value = InstallationFormUiState.Idle
    }

    fun save() {
        if (_uiState.value == InstallationFormUiState.Saving) return
        _uiState.value = InstallationFormUiState.Saving
        viewModelScope.launch {
            _uiState.value = when (val result = saveInstallationUseCase(customerId, editing?.id, _draft.value)) {
                is SaveResult.Saved -> InstallationFormUiState.Saved(result.value)
                is SaveResult.Failed -> InstallationFormUiState.Error(result.error)
            }
        }
    }
}

private fun Installation.toDraft() = InstallationDraft(
    name = name,
    address = address,
    building = building.orEmpty(),
    block = block.orEmpty(),
    floor = floor.orEmpty(),
    zone = zone.orEmpty(),
    coordinates = if (latitude != null && longitude != null) formatCoordinates(latitude, longitude) else "",
    accessInstructions = accessInstructions.orEmpty(),
    siteContactName = siteContactName.orEmpty(),
    siteContactPhone = siteContactPhone.orEmpty(),
    periodicity = periodicity,
    plannedMonth = plannedMonth,
    usualTechnicianId = usualTechnician?.id,
    status = status,
    technicalNotes = technicalNotes.orEmpty(),
    lastMaintenanceOn = lastMaintenanceOn?.format().orEmpty(),
)
