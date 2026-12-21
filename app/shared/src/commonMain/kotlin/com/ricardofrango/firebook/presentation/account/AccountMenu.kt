package com.ricardofrango.firebook.presentation.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.presentation.common.joinedLabels
import com.ricardofrango.firebook.presentation.components.InitialsAvatar
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.account_menu
import firebook.app.shared.generated.resources.change_password_title
import firebook.app.shared.generated.resources.home_logout
import firebook.app.shared.generated.resources.my_signature_title
import org.jetbrains.compose.resources.stringResource

/**
 * The user's initials, opening the account menu: their name and profile, "Alterar palavra-passe", "A minha assinatura", and "Terminar
 * sessão". In the toolbar on phones and at the bottom of the rail on wide screens.
 */
@Composable
fun AccountButton(user: AuthUser?, onChangePassword: () -> Unit, onMySignature: () -> Unit, onLogout: () -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { open = true }, enabled = user != null) {
            if (user != null) {
                InitialsAvatar(user.name, size = 36.dp)
            } else {
                Icon(FireBookIcons.Users, contentDescription = stringResource(Res.string.account_menu))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = MaterialTheme.colorScheme.surface) {
            if (user != null) {
                Row(
                    modifier = Modifier.widthIn(min = 240.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    InitialsAvatar(user.name)
                    Column {
                        Text(user.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(user.roles.joinedLabels(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.change_password_title), style = MaterialTheme.typography.bodyLarge) },
                leadingIcon = { Icon(FireBookIcons.Key, contentDescription = null, modifier = Modifier.size(20.dp)) },
                onClick = {
                    open = false
                    onChangePassword()
                },
                modifier = Modifier.heightIn(min = 48.dp),
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.my_signature_title), style = MaterialTheme.typography.bodyLarge) },
                leadingIcon = { Icon(FireBookIcons.Edit, contentDescription = null, modifier = Modifier.size(20.dp)) },
                onClick = {
                    open = false
                    onMySignature()
                },
                modifier = Modifier.heightIn(min = 48.dp),
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.home_logout), style = MaterialTheme.typography.bodyLarge) },
                leadingIcon = { Icon(FireBookIcons.Logout, contentDescription = null, modifier = Modifier.size(20.dp)) },
                onClick = {
                    open = false
                    onLogout()
                },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}
