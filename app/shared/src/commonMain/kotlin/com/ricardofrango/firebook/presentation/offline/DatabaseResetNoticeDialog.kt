package com.ricardofrango.firebook.presentation.offline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.presentation.components.CenteredDialog
import com.ricardofrango.firebook.presentation.components.DialogBody
import com.ricardofrango.firebook.presentation.components.DialogTitle
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.offline_reset_ok
import firebook.app.shared.generated.resources.offline_reset_message
import firebook.app.shared.generated.resources.offline_reset_title
import org.jetbrains.compose.resources.stringResource

/**
 * Tells the technician that the data on this device could not be opened and was deleted, with the changes not yet
 * sent. Closed only with its button, so it is not dismissed by a stray tap; [onAcknowledge] clears the notice.
 */
@Composable
fun DatabaseResetNoticeDialog(onAcknowledge: () -> Unit) {
    CenteredDialog(onDismiss = {}, working = false) {
        DialogTitle(stringResource(Res.string.offline_reset_title))
        DialogBody(stringResource(Res.string.offline_reset_message))
        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onAcknowledge, shape = MaterialTheme.shapes.medium, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.offline_reset_ok), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
