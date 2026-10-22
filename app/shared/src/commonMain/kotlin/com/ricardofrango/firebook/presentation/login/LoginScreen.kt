package com.ricardofrango.firebook.presentation.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.app_name
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.login_email
import firebook.app.shared.generated.resources.login_error_invalid_credentials
import firebook.app.shared.generated.resources.login_error_invalid_email
import firebook.app.shared.generated.resources.login_error_missing_fields
import firebook.app.shared.generated.resources.login_error_server_not_configured
import firebook.app.shared.generated.resources.login_error_too_many_attempts
import firebook.app.shared.generated.resources.login_hide_password
import firebook.app.shared.generated.resources.login_password
import firebook.app.shared.generated.resources.login_show_password
import firebook.app.shared.generated.resources.login_submit
import firebook.app.shared.generated.resources.login_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun LoginScreen(viewModel: LoginViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LoginContent(
        uiState = uiState,
        onLogin = viewModel::login,
        onInputChanged = viewModel::onInputChanged,
    )
}

@Composable
fun LoginContent(
    uiState: LoginUiState,
    onLogin: (email: String, password: String) -> Unit,
    onInputChanged: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    // Not saveable: the password must not be written to saved instance state
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    val isLoading = uiState == LoginUiState.Loading
    val error = (uiState as? LoginUiState.Error)?.error
    val submit = { onLogin(email, password) }

    Box(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            // Same layout on phones and on the web: a centered form with a maximum width
            modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(Res.string.app_name), style = MaterialTheme.typography.headlineLarge)
            Text(stringResource(Res.string.login_title), style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = email,
                onValueChange = { email = it; onInputChanged() },
                label = { Text(stringResource(Res.string.login_email)) },
                singleLine = true,
                enabled = !isLoading,
                isError = error == LoginError.INVALID_EMAIL || (error == LoginError.MISSING_FIELDS && email.isBlank()),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it; onInputChanged() },
                label = { Text(stringResource(Res.string.login_password)) },
                singleLine = true,
                enabled = !isLoading,
                isError = error == LoginError.MISSING_FIELDS && password.isEmpty(),
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { passwordVisible = !passwordVisible }) {
                        Text(stringResource(if (passwordVisible) Res.string.login_hide_password else Res.string.login_show_password))
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )

            if (error != null) {
                Text(
                    text = stringResource(error.message()),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            Button(onClick = submit, enabled = !isLoading, modifier = Modifier.fillMaxWidth()) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(Res.string.login_submit))
                }
            }
        }
    }
}

private fun LoginError.message(): StringResource = when (this) {
    LoginError.MISSING_FIELDS -> Res.string.login_error_missing_fields
    LoginError.INVALID_EMAIL -> Res.string.login_error_invalid_email
    LoginError.INVALID_CREDENTIALS -> Res.string.login_error_invalid_credentials
    LoginError.TOO_MANY_ATTEMPTS -> Res.string.login_error_too_many_attempts
    LoginError.NO_CONNECTION -> Res.string.error_no_connection
    LoginError.SERVER_NOT_CONFIGURED -> Res.string.login_error_server_not_configured
    LoginError.UNEXPECTED -> Res.string.error_unexpected
}

@Preview
@Composable
private fun LoginIdlePreview() {
    MaterialTheme { LoginContent(LoginUiState.Idle, onLogin = { _, _ -> }, onInputChanged = {}) }
}

@Preview
@Composable
private fun LoginLoadingPreview() {
    MaterialTheme { LoginContent(LoginUiState.Loading, onLogin = { _, _ -> }, onInputChanged = {}) }
}

@Preview
@Composable
private fun LoginErrorPreview() {
    MaterialTheme {
        LoginContent(LoginUiState.Error(LoginError.INVALID_CREDENTIALS), onLogin = { _, _ -> }, onInputChanged = {})
    }
}
