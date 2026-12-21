package com.ricardofrango.firebook.presentation.signature

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.presentation.components.BackLink
import com.ricardofrango.firebook.presentation.components.DetailsTopBar
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.HintText
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.components.SuccessAlert
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.presentation.theme.FireBookTheme
import com.ricardofrango.firebook.presentation.visit.SignatureDialog
import com.ricardofrango.firebook.presentation.visit.SignaturePad
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.my_signature_error_too_long
import firebook.app.shared.generated.resources.my_signature_lead
import firebook.app.shared.generated.resources.my_signature_new
import firebook.app.shared.generated.resources.my_signature_none
import firebook.app.shared.generated.resources.my_signature_offline
import firebook.app.shared.generated.resources.my_signature_save
import firebook.app.shared.generated.resources.my_signature_saved
import firebook.app.shared.generated.resources.my_signature_saved_label
import firebook.app.shared.generated.resources.my_signature_sign
import firebook.app.shared.generated.resources.my_signature_sign_again
import firebook.app.shared.generated.resources.my_signature_title
import firebook.app.shared.generated.resources.visit_signature_signed
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** "A minha assinatura": the user's saved signature, and the full-screen pad to draw a new one. */
@Composable
fun MySignatureScreen(onBack: () -> Unit, viewModel: MySignatureViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    MySignatureContent(uiState, viewModel::onDraftChange, viewModel::save, viewModel::load, onBack)
}

@Composable
fun MySignatureContent(
    uiState: MySignatureUiState,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    val wide = LocalWideLayout.current
    val title = stringResource(Res.string.my_signature_title)
    var signing by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars)) {
        if (!wide) DetailsTopBar(title, stringResource(Res.string.action_back), onBack)
        if (uiState.loading || uiState.saving) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 48.dp else 20.dp, vertical = if (wide) 32.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (wide) {
                BackLink(stringResource(Res.string.action_back), onBack)
                Text(title, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
            }
            Column(modifier = Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                HintText(stringResource(Res.string.my_signature_lead))
                if (uiState.loaded) {
                    Signature(uiState)
                    if (uiState.justSaved) SuccessAlert(stringResource(Res.string.my_signature_saved))
                    uiState.error?.let { Error(it) }
                    SecondaryButton(
                        text = stringResource(if (uiState.saved == null && uiState.draft.isBlank()) Res.string.my_signature_sign else Res.string.my_signature_sign_again),
                        onClick = { signing = true },
                        enabled = !uiState.saving,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PrimaryButton(
                        text = stringResource(Res.string.my_signature_save),
                        onClick = onSave,
                        enabled = uiState.draft.isNotBlank() || uiState.saving,
                        loading = uiState.saving,
                        loadingDescription = stringResource(Res.string.loading),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else if (!uiState.loading) {
                    // The signature lives on the server: with no connection there is nothing to show or save
                    uiState.error?.let { Error(it) }
                    SecondaryButton(stringResource(Res.string.action_retry), onClick = onRetry, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
    if (signing) {
        // The same full-screen pad as the visit's signatures, in landscape
        SignatureDialog(title, uiState.draft, onPathChange = onDraftChange, onDone = { signing = false })
    }
}

/** The new signature if one was drawn and not saved yet, otherwise the saved one, otherwise "Ainda não guardou…". */
@Composable
private fun Signature(uiState: MySignatureUiState) {
    val shown = uiState.draft.ifBlank { uiState.saved.orEmpty() }
    if (shown.isBlank()) {
        Text(stringResource(Res.string.my_signature_none), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val label = stringResource(if (uiState.draft.isNotBlank()) Res.string.my_signature_new else Res.string.my_signature_saved_label)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(modifier = Modifier.widthIn(max = 480.dp)) {
            SignaturePad(
                path = shown,
                onChange = {},
                description = label,
                state = stringResource(Res.string.visit_signature_signed),
                enabled = false,
            )
        }
    }
}

@Composable
private fun Error(error: MySignatureError) {
    when (error) {
        MySignatureError.NO_CONNECTION -> ErrorAlert(stringResource(Res.string.my_signature_offline), icon = FireBookIcons.Offline)
        MySignatureError.TOO_LONG -> ErrorAlert(stringResource(Res.string.my_signature_error_too_long))
        MySignatureError.UNEXPECTED -> ErrorAlert(stringResource(Res.string.error_unexpected))
    }
}

@Preview
@Composable
private fun NoSignaturePreview() {
    FireBookTheme { MySignatureContent(MySignatureUiState(loading = false, loaded = true), {}, {}, {}, {}) }
}

@Preview
@Composable
private fun SavedPreview() {
    FireBookTheme { MySignatureContent(MySignatureUiState(loading = false, loaded = true, saved = "M10 20 L300 100 L590 20"), {}, {}, {}, {}) }
}

@Preview
@Composable
private fun OfflinePreview() {
    FireBookTheme { MySignatureContent(MySignatureUiState(loading = false, error = MySignatureError.NO_CONNECTION), {}, {}, {}, {}) }
}
