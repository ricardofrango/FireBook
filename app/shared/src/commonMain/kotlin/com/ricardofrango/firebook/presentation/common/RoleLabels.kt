package com.ricardofrango.firebook.presentation.common

import com.ricardofrango.firebook.auth.Role
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.role_administrative
import firebook.app.shared.generated.resources.role_administrator
import firebook.app.shared.generated.resources.role_coordinator_technician
import firebook.app.shared.generated.resources.role_maintenance_technician
import org.jetbrains.compose.resources.StringResource

/** Name of the profile shown to users. */
fun Role.label(): StringResource = when (this) {
    Role.ADMINISTRATOR -> Res.string.role_administrator
    Role.COORDINATOR_TECHNICIAN -> Res.string.role_coordinator_technician
    Role.MAINTENANCE_TECHNICIAN -> Res.string.role_maintenance_technician
    Role.ADMINISTRATIVE -> Res.string.role_administrative
}
