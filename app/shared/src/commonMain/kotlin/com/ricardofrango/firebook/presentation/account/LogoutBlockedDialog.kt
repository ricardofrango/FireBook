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
import com.ricardofrango.firebook.presentation.components.MessageDialog
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_close
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.logout_blocked_message
import firebook.app.shared.generated.resources.logout_blocked_offline_message
import firebook.app.shared.generated.resources.logout_blocked_other_technician
import firebook.app.shared.generated.resources.logout_blocked_other_technician_only
import firebook.app.shared.generated.resources.logout_blocked_sending
import firebook.app.shared.generated.resources.logout_blocked_title
import firebook.app.shared.generated.resources.logout_no_connection
import firebook.app.shared.generated.resources.sync_send_now
import org.jetbrains.compose.resources.stringResource

/**
 * Logout refused while changes wait on the device ([LogoutBlocked]). The count is the signed-in technician's changes
 * only; changes of another technician are mentioned apart, never counted as this user's. "Enviar agora" is offered when
 * online and this technician has changes to send. Closes by itself once everything is sent.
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
            val message = if (blocked.mine == 0) {
                stringResource(Res.string.logout_blocked_other_technician_only)
            } else {
                val mine = if (blocked.online) Res.string.logout_blocked_message else Res.string.logout_blocked_offline_message
                val others = if (blocked.othersWaiting) "\n\n" + stringResource(Res.string.logout_blocked_other_technician) else ""
                stringResource(mine, blocked.mine) + others
            }
            Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        },
        confirmButton = {
            if (blocked.canSend) {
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
        dismissButton = if (blocked.canSend) close else null,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
    )
}

/** Logout did not end the session: it needs a connection ([LogoutError.NO_CONNECTION]), or the server failed. */
@Composable
fun LogoutErrorDialog(error: LogoutError, onDismiss: () -> Unit) {
    val message = when (error) {
        LogoutError.NO_CONNECTION -> Res.string.logout_no_connection
        LogoutError.UNEXPECTED -> Res.string.error_unexpected
    }
    MessageDialog(
        title = stringResource(Res.string.logout_blocked_title),
        message = stringResource(message),
        closeText = stringResource(Res.string.action_close),
        onDismiss = onDismiss,
    )
}
