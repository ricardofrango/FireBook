package com.ricardofrango.firebook.presentation.changepassword

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.presentation.account.LogoutBlockedDialog
import com.ricardofrango.firebook.presentation.account.LogoutErrorDialog
import com.ricardofrango.firebook.presentation.components.BrandPanel
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.FireBookLogo
import com.ricardofrango.firebook.presentation.components.LinkButton
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PasswordTextField
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SuccessAlert
import com.ricardofrango.firebook.presentation.components.WideLayoutMinWidth
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.presentation.theme.FireBookTheme
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.change_password_changed
import firebook.app.shared.generated.resources.change_password_confirm
import firebook.app.shared.generated.resources.change_password_current
import firebook.app.shared.generated.resources.change_password_error_mismatch
import firebook.app.shared.generated.resources.change_password_error_same
import firebook.app.shared.generated.resources.change_password_error_too_short
import firebook.app.shared.generated.resources.change_password_error_wrong
import firebook.app.shared.generated.resources.change_password_forced_lead
import firebook.app.shared.generated.resources.change_password_forced_title
import firebook.app.shared.generated.resources.change_password_new
import firebook.app.shared.generated.resources.change_password_rule
import firebook.app.shared.generated.resources.change_password_submit
import firebook.app.shared.generated.resources.change_password_title
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.home_logout
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.login_hide_password
import firebook.app.shared.generated.resources.login_show_password
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Change password. [forced]: right after logging in with a temporary password, with no navigation, only
 * "Terminar sessão" (the app moves on by itself once it is changed). Otherwise reached from the home page, with [onBack].
 */
@Composable
fun ChangePasswordScreen(forced: Boolean, onBack: () -> Unit = {}, viewModel: ChangePasswordViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val logoutBlocked by viewModel.logoutBlocked.collectAsStateWithLifecycle()
    // The forced screen's logout is refused while changes made offline wait on the device, as the account menu's is
    logoutBlocked?.let { blocked ->
        LogoutBlockedDialog(blocked, onSendNow = { viewModel.sendNow() }, onDismiss = viewModel::dismissLogoutBlocked)
    }
    // Logout needs the server: with no connection the session stays
    val logoutError by viewModel.logoutError.collectAsStateWithLifecycle()
    logoutError?.let { LogoutErrorDialog(it, onDismiss = viewModel::dismissLogoutBlocked) }
    ChangePasswordContent(
        forced = forced,
        uiState = uiState,
        onChange = viewModel::change,
        onInputChanged = viewModel::onInputChanged,
        onLogout = { viewModel.logout() },
        onBack = onBack,
    )
}

@Composable
fun ChangePasswordContent(
    forced: Boolean,
    uiState: ChangePasswordUiState,
    onChange: (current: String, new: String, confirmation: String) -> Unit,
    onInputChanged: () -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit,
) {
    if (forced) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (maxWidth >= WideLayoutMinWidth) {
                Row(modifier = Modifier.fillMaxSize()) {
                    BrandPanel(modifier = Modifier.width(520.dp).fillMaxHeight())
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(modifier = Modifier.width(400.dp)) {
                            ForcedHeader(wide = true)
                            Form(uiState, onChange, onInputChanged)
                            LogoutLink(onLogout)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()) {
                        FireBookLogo(markSize = 48.dp, markCornerRadius = 14.dp, fontSize = 24.sp, lineHeight = 32.sp)
                        ForcedHeader(wide = false, modifier = Modifier.padding(top = 32.dp))
                        Form(uiState, onChange, onInputChanged)
                        LogoutLink(onLogout)
                    }
                }
            }
        }
    } else if (LocalWideLayout.current) {
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState())) {
            BackButton(onBack, enabled = uiState != ChangePasswordUiState.Saving, modifier = Modifier.padding(start = 24.dp, top = 24.dp))
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 16.dp), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .width(480.dp)
                        .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                        .padding(40.dp),
                ) {
                    VoluntaryTitle()
                    Form(uiState, onChange, onInputChanged)
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Row(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BackButton(onBack, enabled = uiState != ChangePasswordUiState.Saving)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
            ) {
                VoluntaryTitle()
                Form(uiState, onChange, onInputChanged)
            }
        }
    }
}

@Composable
private fun ForcedHeader(wide: Boolean, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            stringResource(Res.string.change_password_forced_title),
            style = if (wide) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(Res.string.change_password_forced_lead),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun VoluntaryTitle() {
    Text(
        stringResource(Res.string.change_password_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.semantics { heading() },
    )
}

/** The three fields, the field errors, and the button. The passwords are never saved to the screen's saved state. */
@Composable
private fun Form(
    uiState: ChangePasswordUiState,
    onChange: (current: String, new: String, confirmation: String) -> Unit,
    onInputChanged: () -> Unit,
) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val saving = uiState == ChangePasswordUiState.Saving
    val error = (uiState as? ChangePasswordUiState.Error)?.error
    val canSubmit = current.isNotEmpty() && new.isNotEmpty() && confirmation.isNotEmpty() && !saving
    val submit = { if (canSubmit) onChange(current, new, confirmation) }
    val show = stringResource(Res.string.login_show_password)
    val hide = stringResource(Res.string.login_hide_password)

    // After a voluntary change the fields are emptied, so the confirmation is the only thing left
    LaunchedEffect(uiState) {
        if (uiState == ChangePasswordUiState.Changed) {
            current = ""
            new = ""
            confirmation = ""
        }
    }

    Column(modifier = Modifier.padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PasswordTextField(
            value = current,
            onValueChange = { current = it; onInputChanged() },
            label = stringResource(Res.string.change_password_current),
            showLabel = show,
            hideLabel = hide,
            enabled = !saving,
            isError = error == ChangePasswordError.WRONG_CURRENT,
            errorMessage = stringResource(Res.string.change_password_error_wrong),
        )
        Column {
            val newError = when (error) {
                ChangePasswordError.TOO_SHORT -> stringResource(Res.string.change_password_error_too_short)
                ChangePasswordError.SAME_AS_CURRENT -> stringResource(Res.string.change_password_error_same)
                else -> null
            }
            PasswordTextField(
                value = new,
                onValueChange = { new = it; onInputChanged() },
                label = stringResource(Res.string.change_password_new),
                showLabel = show,
                hideLabel = hide,
                enabled = !saving,
                isError = newError != null,
                errorMessage = newError,
            )
            if (newError == null) {
                Row(modifier = Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(FireBookIcons.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(stringResource(Res.string.change_password_rule), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        PasswordTextField(
            value = confirmation,
            onValueChange = { confirmation = it; onInputChanged() },
            label = stringResource(Res.string.change_password_confirm),
            showLabel = show,
            hideLabel = hide,
            enabled = !saving,
            isError = error == ChangePasswordError.MISMATCH,
            errorMessage = stringResource(Res.string.change_password_error_mismatch),
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
    }
    when (error) {
        ChangePasswordError.NO_CONNECTION -> ErrorAlert(stringResource(Res.string.error_no_connection), icon = FireBookIcons.Offline, modifier = Modifier.padding(top = 20.dp))
        ChangePasswordError.UNEXPECTED -> ErrorAlert(stringResource(Res.string.error_unexpected), modifier = Modifier.padding(top = 20.dp))
        else -> Unit
    }
    if (uiState == ChangePasswordUiState.Changed) {
        SuccessAlert(stringResource(Res.string.change_password_changed), modifier = Modifier.padding(top = 24.dp))
    }
    PrimaryButton(
        text = stringResource(Res.string.change_password_submit),
        onClick = submit,
        enabled = canSubmit || saving,
        loading = saving,
        loadingDescription = stringResource(Res.string.loading),
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
    )
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.LogoutLink(onLogout: () -> Unit) {
    LinkButton(
        text = stringResource(Res.string.home_logout),
        onClick = onLogout,
        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp),
    )
}

@Composable
private fun BackButton(onBack: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    IconButton(onClick = onBack, enabled = enabled, modifier = modifier) {
        Icon(FireBookIcons.Back, contentDescription = stringResource(Res.string.action_back))
    }
}

@Preview
@Composable
private fun ForcedPreview() {
    FireBookTheme { ChangePasswordContent(true, ChangePasswordUiState.Idle, { _, _, _ -> }, {}, {}, {}) }
}

@Preview
@Composable
private fun VoluntaryErrorPreview() {
    FireBookTheme { ChangePasswordContent(false, ChangePasswordUiState.Error(ChangePasswordError.MISMATCH), { _, _, _ -> }, {}, {}, {}) }
}
