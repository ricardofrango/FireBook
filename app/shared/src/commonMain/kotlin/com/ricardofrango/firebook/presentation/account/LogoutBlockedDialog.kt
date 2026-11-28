package com.ricardofrango.firebook.presentation.account

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_close
import firebook.app.shared.generated.resources.logout_blocked_message
import firebook.app.shared.generated.resources.logout_blocked_offline_message
import firebook.app.shared.generated.resources.logout_blocked_sending
import firebook.app.shared.generated.resources.logout_blocked_title
import firebook.app.shared.generated.resources.sync_send_now
import org.jetbrains.compose.resources.stringResource

/**
 * Logout refused while changes wait on the device ([LogoutBlocked]). Online it offers "Enviar agora"; offline it only
 * says the changes must be sent first. Closes by itself once everything is sent.
 */
@Composable
fun LogoutBlockedDialog(blocked: LogoutBlocked, onSendNow: () -> Unit, onDismiss: () -> Unit) {
    val close: @Composable () -> Unit = {
        TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.action_close), style = MaterialTheme.typography.labelLarge)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.logout_blocked_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            val message = if (blocked.online) Res.string.logout_blocked_message else Res.string.logout_blocked_offline_message
            Text(stringResource(message, blocked.pending), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        },
        confirmButton = {
            if (blocked.online) {
                Button(
                    onClick = onSendNow,
                    enabled = !blocked.sending,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    val label = if (blocked.sending) Res.string.logout_blocked_sending else Res.string.sync_send_now
                    Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                }
            } else {
                close()
            }
        },
        dismissButton = if (blocked.online) close else null,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
    )
}
