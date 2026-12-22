package com.ricardofrango.firebook.presentation.userform

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.presentation.common.label
import com.ricardofrango.firebook.presentation.components.ConfirmDialog
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.FireBookTextField
import com.ricardofrango.firebook.presentation.components.HintText
import com.ricardofrango.firebook.presentation.components.IconBadge
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.components.SwitchRow
import com.ricardofrango.firebook.presentation.main.SCREEN_TRANSITION_MILLIS
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.presentation.theme.FireBookTheme
import com.ricardofrango.firebook.users.domain.ManagedUser
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_cancel
import firebook.app.shared.generated.resources.action_close
import firebook.app.shared.generated.resources.action_copied
import firebook.app.shared.generated.resources.action_copy
import firebook.app.shared.generated.resources.action_done
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.login_error_invalid_email
import firebook.app.shared.generated.resources.temporary_password_created_title
import firebook.app.shared.generated.resources.temporary_password_label
import firebook.app.shared.generated.resources.temporary_password_note
import firebook.app.shared.generated.resources.temporary_password_reset_title
import firebook.app.shared.generated.resources.user_form_active
import firebook.app.shared.generated.resources.user_form_confirm_deactivate
import firebook.app.shared.generated.resources.user_form_confirm_deactivate_action
import firebook.app.shared.generated.resources.user_form_confirm_reset
import firebook.app.shared.generated.resources.user_form_confirm_reset_action
import firebook.app.shared.generated.resources.user_form_create
import firebook.app.shared.generated.resources.user_form_edit_title
import firebook.app.shared.generated.resources.user_form_email
import firebook.app.shared.generated.resources.user_form_error_email_in_use
import firebook.app.shared.generated.resources.user_form_error_last_administrator
import firebook.app.shared.generated.resources.user_form_error_missing_name
import firebook.app.shared.generated.resources.user_form_error_missing_role
import firebook.app.shared.generated.resources.user_form_error_not_found
import firebook.app.shared.generated.resources.user_form_name
import firebook.app.shared.generated.resources.user_form_new_title
import firebook.app.shared.generated.resources.user_form_own_account
import firebook.app.shared.generated.resources.user_form_reset_password
import firebook.app.shared.generated.resources.user_form_nif
import firebook.app.shared.generated.resources.user_form_role
import firebook.app.shared.generated.resources.user_form_nif_required
import firebook.app.shared.generated.resources.user_form_error_missing_nif
import firebook.app.shared.generated.resources.user_form_error_invalid_nif
import firebook.app.shared.generated.resources.customer_form_tax_number_hint
import firebook.app.shared.generated.resources.user_form_save
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * "Novo utilizador" or "Editar utilizador" ([editing]). Full screen on phones; on wide screens a side panel over
 * [background] (the user list). After creating a user or resetting a password, shows the temporary password once.
 *
 * @param onUsersChanged Called when the list must be reloaded: a user was created, edited, or had the password reset.
 */
@Composable
fun UserFormScreen(
    editing: ManagedUser?,
    onClose: () -> Unit,
    onUsersChanged: () -> Unit,
    background: @Composable () -> Unit,
) {
    val viewModel = koinViewModel<UserFormViewModel>(key = "user-form-${editing?.id ?: "new"}") { parametersOf(editing) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState) {
        if (uiState is UserFormUiState.TemporaryPassword || uiState == UserFormUiState.Saved) onUsersChanged()
    }
    UserFormContent(
        editing = editing,
        isOwnAccount = viewModel.isOwnAccount,
        uiState = uiState,
        onCreate = viewModel::create,
        onSave = viewModel::save,
        onResetPassword = viewModel::resetPassword,
        onInputChanged = viewModel::onInputChanged,
        onClose = onClose,
        background = background,
    )
}

@Composable
fun UserFormContent(
    editing: ManagedUser?,
    isOwnAccount: Boolean,
    uiState: UserFormUiState,
    onCreate: (name: String, email: String, roles: Set<Role>, nif: String) -> Unit,
    onSave: (name: String, email: String, roles: Set<Role>, active: Boolean, nif: String) -> Unit,
    onResetPassword: () -> Unit,
    onInputChanged: () -> Unit,
    onClose: () -> Unit,
    background: @Composable () -> Unit = {},
) {
    val wide = LocalWideLayout.current
    // Wide screens: the panel (or dialog) slides in from the right over the list and slides out before closing.
    // Phones: the whole screen slides, as every navigation does (see NavTransitions).
    val overlayState = remember { MutableTransitionState(false).apply { targetState = true } }
    val close: () -> Unit = if (wide) {
        { overlayState.targetState = false }
    } else {
        onClose
    }
    LaunchedEffect(overlayState.isIdle, overlayState.currentState) {
        if (wide && overlayState.isIdle && !overlayState.currentState && !overlayState.targetState) onClose()
    }
    LaunchedEffect(uiState) {
        if (uiState == UserFormUiState.Saved) close()
    }

    if (uiState is UserFormUiState.TemporaryPassword) {
        if (wide) {
            Overlay(overlayState, background, onDismiss = close) { visibility ->
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .then(with(visibility) { Modifier.animateEnterExit(enter = fadeIn(tween(SCREEN_TRANSITION_MILLIS)), exit = fadeOut(tween(SCREEN_TRANSITION_MILLIS))) })
                        .width(560.dp)
                        .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.extraLarge)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .padding(40.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    TemporaryPassword(uiState, wide = true)
                    PrimaryButton(stringResource(Res.string.action_done), onClick = close, modifier = Modifier.align(Alignment.End).widthIn(min = 240.dp))
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) { TemporaryPassword(uiState, wide = false) }
                Footer { PrimaryButton(stringResource(Res.string.action_done), onClick = onClose, modifier = Modifier.fillMaxWidth()) }
            }
        }
        return
    }

    val saving = uiState == UserFormUiState.Saving
    val error = (uiState as? UserFormUiState.Error)?.error
    var name by rememberSaveable { mutableStateOf(editing?.name.orEmpty()) }
    var email by rememberSaveable { mutableStateOf(editing?.email.orEmpty()) }
    // The ids of the ticked profiles, comma separated: a plain string survives the screen being recreated
    var rolesText by rememberSaveable { mutableStateOf(editing?.roles.orEmpty().joinToString(",") { it.id }) }
    val roles = rolesText.split(",").mapNotNull { id -> Role.entries.firstOrNull { it.id == id } }.toSet()
    var nif by rememberSaveable { mutableStateOf(editing?.nif.orEmpty()) }
    var active by rememberSaveable { mutableStateOf(editing?.active ?: true) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmDeactivate by remember { mutableStateOf(false) }
    val title = stringResource(if (editing == null) Res.string.user_form_new_title else Res.string.user_form_edit_title)
    val submit = {
        when {
            editing == null -> onCreate(name, email, roles, nif)
            // Deactivating ends the user's sessions, so it is confirmed first
            editing.active && !active -> confirmDeactivate = true
            else -> onSave(name, email, roles, active, nif)
        }
    }

    val fields: @Composable ColumnScope.() -> Unit = {
        FireBookTextField(
            value = name,
            onValueChange = { name = it; onInputChanged() },
            label = stringResource(Res.string.user_form_name),
            enabled = !saving,
            isError = error == UserFormError.MISSING_NAME,
            errorMessage = stringResource(Res.string.user_form_error_missing_name),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        FireBookTextField(
            value = email,
            onValueChange = { email = it; onInputChanged() },
            label = stringResource(Res.string.user_form_email),
            enabled = !saving,
            isError = error == UserFormError.INVALID_EMAIL || error == UserFormError.EMAIL_IN_USE,
            errorMessage = stringResource(
                if (error == UserFormError.EMAIL_IN_USE) Res.string.user_form_error_email_in_use else Res.string.login_error_invalid_email,
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
        )
        RoleCheckboxes(
            selected = roles,
            onToggle = { role ->
                val next = if (role in roles) roles - role else roles + role
                rolesText = next.joinToString(",") { it.id }
                onInputChanged()
            },
            enabled = !saving && !isOwnAccount,
            isError = error == UserFormError.MISSING_ROLE || error == UserFormError.LAST_ADMINISTRATOR,
            errorMessage = if (error == UserFormError.MISSING_ROLE) stringResource(Res.string.user_form_error_missing_role) else null,
        )
        FireBookTextField(
            value = nif,
            onValueChange = { nif = it; onInputChanged() },
            label = stringResource(if (Role.TECHNICIAN_IN_CHARGE in roles) Res.string.user_form_nif_required else Res.string.user_form_nif),
            enabled = !saving,
            isError = error == UserFormError.MISSING_NIF || error == UserFormError.INVALID_NIF,
            errorMessage = stringResource(if (error == UserFormError.MISSING_NIF) Res.string.user_form_error_missing_nif else Res.string.user_form_error_invalid_nif),
            placeholder = stringResource(Res.string.customer_form_tax_number_hint),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        )
        if (editing != null) {
            SwitchRow(
                label = stringResource(Res.string.user_form_active),
                checked = active,
                onCheckedChange = { active = it; onInputChanged() },
                enabled = !saving && !isOwnAccount,
            )
            if (isOwnAccount) HintText(stringResource(Res.string.user_form_own_account))
            if (error == UserFormError.LAST_ADMINISTRATOR) ErrorAlert(stringResource(Res.string.user_form_error_last_administrator))
            if (!isOwnAccount) {
                OutlinedButton(
                    onClick = { confirmReset = true },
                    enabled = !saving,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 4.dp),
                ) { Text(stringResource(Res.string.user_form_reset_password), style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
    val alert: @Composable () -> Unit = {
        error?.generalMessage()?.let { message ->
            ErrorAlert(stringResource(message), icon = if (error == UserFormError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error)
        }
    }
    val primary: @Composable (Modifier) -> Unit = { modifier ->
        PrimaryButton(
            text = stringResource(if (editing == null) Res.string.user_form_create else Res.string.user_form_save),
            onClick = submit,
            loading = saving,
            loadingDescription = stringResource(Res.string.loading),
            modifier = modifier,
        )
    }
    val cancel: @Composable (Modifier) -> Unit = { modifier ->
        SecondaryButton(stringResource(Res.string.action_cancel), onClick = close, enabled = !saving, modifier = modifier)
    }

    if (wide) {
        Overlay(overlayState, background, onDismiss = { if (!saving) close() }) { visibility ->
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(480.dp)
                    .fillMaxHeight()
                    .then(
                        with(visibility) {
                            Modifier.animateEnterExit(
                                enter = slideInHorizontally(tween(SCREEN_TRANSITION_MILLIS)) { it },
                                exit = slideOutHorizontally(tween(SCREEN_TRANSITION_MILLIS)) { it },
                            )
                        },
                    ),
            ) {
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f).semantics { heading() })
                        IconButton(onClick = close, enabled = !saving) {
                            Icon(FireBookIcons.Close, contentDescription = stringResource(Res.string.action_close))
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        content = fields,
                    )
                    Footer {
                        alert()
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            cancel(Modifier.weight(1f))
                            primary(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Row(modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, enabled = !saving) {
                    Icon(FireBookIcons.Back, contentDescription = stringResource(Res.string.action_back))
                }
                Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
            }
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = fields,
            )
            Footer {
                alert()
                primary(Modifier.fillMaxWidth())
                cancel(Modifier.fillMaxWidth())
            }
        }
    }

    if (confirmReset && editing != null) {
        ConfirmDialog(
            message = stringResource(Res.string.user_form_confirm_reset, editing.name),
            confirmText = stringResource(Res.string.user_form_confirm_reset_action),
            dismissText = stringResource(Res.string.action_cancel),
            onConfirm = {
                confirmReset = false
                onResetPassword()
            },
            onDismiss = { confirmReset = false },
        )
    }
    if (confirmDeactivate && editing != null) {
        ConfirmDialog(
            message = stringResource(Res.string.user_form_confirm_deactivate, editing.name),
            confirmText = stringResource(Res.string.user_form_confirm_deactivate_action),
            dismissText = stringResource(Res.string.action_cancel),
            onConfirm = {
                confirmDeactivate = false
                onSave(name, email, roles, active, nif)
            },
            onDismiss = { confirmDeactivate = false },
        )
    }
}

/** The profiles to tick, one checkbox each: a user may hold several. */
@Composable
private fun RoleCheckboxes(selected: Set<Role>, onToggle: (Role) -> Unit, enabled: Boolean, isError: Boolean, errorMessage: String?) {
    Column {
        Text(
            stringResource(Res.string.user_form_role),
            style = MaterialTheme.typography.labelLarge,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Role.entries.forEach { role ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(value = role in selected, enabled = enabled, role = androidx.compose.ui.semantics.Role.Checkbox) { onToggle(role) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(checked = role in selected, onCheckedChange = null, enabled = enabled)
                Text(stringResource(role.label()), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        if (errorMessage != null) Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

/** The temporary password, shown once: easy to read aloud, with "Copiar" and a reminder to hand it over. */
@Composable
private fun ColumnScope.TemporaryPassword(state: UserFormUiState.TemporaryPassword, wide: Boolean) {
    @Suppress("DEPRECATION") // LocalClipboard needs a platform ClipEntry; the text clipboard works on every platform
    val clipboard = LocalClipboardManager.current
    var copied by remember(state.password) { mutableStateOf(false) }

    IconBadge(FireBookIcons.Key, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, size = 56.dp)
    Text(
        stringResource(if (state.reset) Res.string.temporary_password_reset_title else Res.string.temporary_password_created_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { heading() },
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.temporary_password_label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            groupForReading(state.password),
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 24.sp, letterSpacing = 1.5.sp),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
                .border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large)
                .padding(horizontal = 12.dp, vertical = 24.dp),
        )
    }
    OutlinedButton(
        onClick = {
            clipboard.setText(AnnotatedString(state.password))
            copied = true
        },
        shape = MaterialTheme.shapes.medium,
        border = if (copied) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (copied) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            contentColor = if (copied) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
        ),
        modifier = (if (wide) Modifier.widthIn(min = 200.dp) else Modifier.fillMaxWidth()).heightIn(min = 56.dp),
    ) {
        Icon(if (copied) FireBookIcons.Check else FireBookIcons.Copy, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(
            stringResource(if (copied) Res.string.action_copied else Res.string.action_copy),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
    HintText(stringResource(Res.string.temporary_password_note))
}

/** Splits the password into groups of four characters, so it is easier to read and type: "Kd7W q2Lm 9Vt4 Rz8B". */
internal fun groupForReading(password: String): String = password.chunked(4).joinToString(" ")

/**
 * Wide layouts: [background] with a scrim over it, shown and hidden with [visibleState]; clicking the scrim calls
 * [onDismiss]. [content] gets the visibility scope to animate itself (the panel slides, the dialog fades).
 */
@Composable
private fun Overlay(
    visibleState: MutableTransitionState<Boolean>,
    background: @Composable () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable BoxScope.(AnimatedVisibilityScope) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        background()
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn(tween(SCREEN_TRANSITION_MILLIS)),
            exit = fadeOut(tween(SCREEN_TRANSITION_MILLIS)),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
                )
                content(this@AnimatedVisibility)
            }
        }
    }
}

@Composable
private fun Footer(content: @Composable ColumnScope.() -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

private fun UserFormError.generalMessage() = when (this) {
    UserFormError.OWN_ACCOUNT -> Res.string.user_form_own_account
    UserFormError.NOT_FOUND -> Res.string.user_form_error_not_found
    UserFormError.NO_CONNECTION -> Res.string.error_no_connection
    UserFormError.UNEXPECTED -> Res.string.error_unexpected
    // Shown next to the field it concerns
    UserFormError.MISSING_NAME, UserFormError.INVALID_EMAIL, UserFormError.MISSING_ROLE, UserFormError.MISSING_NIF, UserFormError.INVALID_NIF,
    UserFormError.EMAIL_IN_USE, UserFormError.LAST_ADMINISTRATOR -> null
}

private val previewUser = ManagedUser("2", "bruno.carvalho@alarmes24.pt", "Bruno Carvalho", setOf(Role.TECHNICIAN_IN_CHARGE, Role.MAINTENANCE_TECHNICIAN), active = true, mustChangePassword = false, nif = "123456789")

@Preview
@Composable
private fun NewUserPreview() {
    FireBookTheme { UserFormContent(null, false, UserFormUiState.Idle, { _, _, _, _ -> }, { _, _, _, _, _ -> }, {}, {}, {}) }
}

@Preview
@Composable
private fun EditUserPreview() {
    FireBookTheme { UserFormContent(previewUser, false, UserFormUiState.Idle, { _, _, _, _ -> }, { _, _, _, _, _ -> }, {}, {}, {}) }
}

@Preview
@Composable
private fun TemporaryPasswordPreview() {
    FireBookTheme {
        UserFormContent(null, false, UserFormUiState.TemporaryPassword("Kd7Wq2Lm9Vt4Rz8B", reset = false), { _, _, _, _ -> }, { _, _, _, _, _ -> }, {}, {}, {})
    }
}
