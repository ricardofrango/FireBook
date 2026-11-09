package com.ricardofrango.firebook.presentation.login

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.FireBookLogo
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.LinkButton
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.presentation.theme.FireBookTheme
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.company_name
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.login_create_account
import firebook.app.shared.generated.resources.login_email
import firebook.app.shared.generated.resources.login_error_invalid_credentials
import firebook.app.shared.generated.resources.login_error_invalid_email
import firebook.app.shared.generated.resources.login_error_missing_fields
import firebook.app.shared.generated.resources.login_error_server_not_configured
import firebook.app.shared.generated.resources.login_error_too_many_attempts
import firebook.app.shared.generated.resources.login_forgot_password
import firebook.app.shared.generated.resources.login_hide_password
import firebook.app.shared.generated.resources.login_or
import firebook.app.shared.generated.resources.login_password
import firebook.app.shared.generated.resources.login_show_password
import firebook.app.shared.generated.resources.login_submit
import firebook.app.shared.generated.resources.login_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun LoginScreen(
    onForgotPassword: () -> Unit,
    onCreateAccount: () -> Unit,
    viewModel: LoginViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LoginContent(
        uiState = uiState,
        onLogin = viewModel::login,
        onInputChanged = viewModel::onInputChanged,
        onForgotPassword = onForgotPassword,
        onCreateAccount = onCreateAccount,
    )
}

@Composable
fun LoginContent(
    uiState: LoginUiState,
    onLogin: (email: String, password: String) -> Unit,
    onInputChanged: () -> Unit,
    onForgotPassword: () -> Unit,
    onCreateAccount: () -> Unit,
) {
    val actions = LoginActions(onLogin, onInputChanged, onForgotPassword, onCreateAccount)
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (maxWidth >= WideLayoutMinWidth) {
            // Web and tablets: brand panel on the left, form centered on the right
            Row(modifier = Modifier.fillMaxSize()) {
                BrandPanel(modifier = Modifier.width(520.dp).fillMaxHeight())
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LoginForm(uiState, actions, wide = true, modifier = Modifier.width(400.dp))
                }
            }
        } else {
            // Phones and narrow windows: logo above a single column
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
                    LoginForm(uiState, actions, wide = false, modifier = Modifier.padding(top = 40.dp))
                }
            }
        }
    }
}

@Composable
private fun LoginForm(
    uiState: LoginUiState,
    actions: LoginActions,
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    var email by rememberSaveable { mutableStateOf("") }
    // Not saveable: the password must not be written to saved instance state
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    val isLoading = uiState == LoginUiState.Loading
    val error = (uiState as? LoginUiState.Error)?.error
    val submit = { actions.onLogin(email, password) }

    // Field errors: missing fields mark each empty field; the message goes under the last marked field
    val emailMissing = error == LoginError.MISSING_FIELDS && email.isBlank()
    val passwordMissing = error == LoginError.MISSING_FIELDS && password.isEmpty()
    val missingMessage = stringResource(Res.string.login_error_missing_fields)
    val emailMessage = when {
        error == LoginError.INVALID_EMAIL -> stringResource(Res.string.login_error_invalid_email)
        emailMissing && !passwordMissing -> missingMessage
        else -> null
    }
    val passwordMessage = if (passwordMissing) missingMessage else null

    Column(modifier = modifier) {
        Text(
            stringResource(Res.string.login_title),
            style = if (wide) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Column(modifier = Modifier.padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            FireBookTextField(
                value = email,
                onValueChange = { email = it; actions.onInputChanged() },
                label = stringResource(Res.string.login_email),
                enabled = !isLoading,
                isError = emailMissing || error == LoginError.INVALID_EMAIL,
                errorMessage = emailMessage,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
            FireBookTextField(
                value = password,
                onValueChange = { password = it; actions.onInputChanged() },
                label = stringResource(Res.string.login_password),
                enabled = !isLoading,
                isError = passwordMissing,
                errorMessage = passwordMessage,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                trailing = {
                    TextButton(
                        onClick = { passwordVisible = !passwordVisible },
                        enabled = !isLoading,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            stringResource(if (passwordVisible) Res.string.login_hide_password else Res.string.login_show_password),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                },
            )
        }

        if (error != null && error.isShownAsAlert()) {
            ErrorAlert(
                message = stringResource(error.message()),
                icon = if (error == LoginError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                modifier = Modifier.padding(top = 20.dp),
            )
        }

        PrimaryButton(
            text = stringResource(Res.string.login_submit),
            onClick = submit,
            // After too many attempts the button stays off until the user changes the form
            enabled = error != LoginError.TOO_MANY_ATTEMPTS,
            loading = isLoading,
            loadingDescription = stringResource(Res.string.loading),
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        )
        LinkButton(
            text = stringResource(Res.string.login_forgot_password),
            onClick = actions.onForgotPassword,
            enabled = !isLoading,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = if (wide) 12.dp else 8.dp),
        )
        OrDivider(modifier = Modifier.padding(top = 12.dp))
        SecondaryButton(
            text = stringResource(Res.string.login_create_account),
            onClick = actions.onCreateAccount,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
    }
}

/** Line, "ou", line: separates signing in from creating an account. */
@Composable
private fun OrDivider(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            stringResource(Res.string.login_or),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** What the login form can do, passed down as one value. */
private class LoginActions(
    val onLogin: (email: String, password: String) -> Unit,
    val onInputChanged: () -> Unit,
    val onForgotPassword: () -> Unit,
    val onCreateAccount: () -> Unit,
)

/** Left panel of the wide layout. Always the brand navy, also in dark theme, so the white text keeps its contrast. */
@Composable
private fun BrandPanel(modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(BrandNavy).clipToBounds()) {
        Icon(
            FireBookIcons.Flame,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.08f),
            modifier = Modifier.size(420.dp).align(Alignment.BottomEnd).offset(x = 80.dp, y = 60.dp),
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(56.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            FireBookLogo(
                markSize = 56.dp,
                markCornerRadius = 16.dp,
                fontSize = 32.sp,
                lineHeight = 40.sp,
                color = Color.White,
            )
            Text(
                stringResource(Res.string.company_name),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

/** Errors about a field are shown under the field; the others in the block above the button. */
private fun LoginError.isShownAsAlert() = this != LoginError.MISSING_FIELDS && this != LoginError.INVALID_EMAIL

private val WideLayoutMinWidth = 840.dp
private val BrandNavy = Color(0xFF1D3557)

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
    FireBookTheme { LoginContent(LoginUiState.Idle, onLogin = { _, _ -> }, onInputChanged = {}, onForgotPassword = {}, onCreateAccount = {}) }
}

@Preview
@Composable
private fun LoginLoadingPreview() {
    FireBookTheme { LoginContent(LoginUiState.Loading, onLogin = { _, _ -> }, onInputChanged = {}, onForgotPassword = {}, onCreateAccount = {}) }
}

@Preview
@Composable
private fun LoginErrorPreview() {
    FireBookTheme {
        LoginContent(LoginUiState.Error(LoginError.INVALID_CREDENTIALS), onLogin = { _, _ -> }, onInputChanged = {}, onForgotPassword = {}, onCreateAccount = {})
    }
}
