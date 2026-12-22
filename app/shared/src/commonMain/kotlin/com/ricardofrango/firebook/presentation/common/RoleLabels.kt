package com.ricardofrango.firebook.presentation.common

import com.ricardofrango.firebook.auth.Role
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.role_administrative
import firebook.app.shared.generated.resources.role_administrator
import firebook.app.shared.generated.resources.role_coordinator_technician
import firebook.app.shared.generated.resources.role_maintenance_technician
import firebook.app.shared.generated.resources.role_technician_in_charge
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Name of the profile shown to users. */
fun Role.label(): StringResource = when (this) {
    Role.ADMINISTRATOR -> Res.string.role_administrator
    Role.COORDINATOR_TECHNICIAN -> Res.string.role_coordinator_technician
    Role.TECHNICIAN_IN_CHARGE -> Res.string.role_technician_in_charge
    Role.MAINTENANCE_TECHNICIAN -> Res.string.role_maintenance_technician
    Role.ADMINISTRATIVE -> Res.string.role_administrative
}

/** The names of [this] profiles in the order of [Role], separated by commas: "Técnico responsável, Técnico de Manutenção". */
@Composable
fun Set<Role>.joinedLabels(): String = sortedBy { it.ordinal }.map { stringResource(it.label()) }.joinToString(", ")
