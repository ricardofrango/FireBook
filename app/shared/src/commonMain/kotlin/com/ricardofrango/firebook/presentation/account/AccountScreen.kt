package com.ricardofrango.firebook.presentation.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.auth.Role as Profile
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.config.Environment
import com.ricardofrango.firebook.presentation.common.label
import com.ricardofrango.firebook.presentation.components.DetailsTopBar
import com.ricardofrango.firebook.presentation.components.ErrorAlert
import com.ricardofrango.firebook.presentation.components.InitialsAvatar
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.components.SegmentedControl
import com.ricardofrango.firebook.presentation.components.SuccessAlert
import com.ricardofrango.firebook.presentation.offline.LocalOpenSync
import com.ricardofrango.firebook.presentation.offline.PrepareViewModel
import com.ricardofrango.firebook.presentation.offline.offlineModeEnabled
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.presentation.theme.FireBookTheme
import com.ricardofrango.firebook.presentation.theme.ThemeChoice
import com.ricardofrango.firebook.presentation.theme.WarningColors
import com.ricardofrango.firebook.presentation.visit.SignatureDialog
import com.ricardofrango.firebook.presentation.visit.SignaturePad
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.account_about
import firebook.app.shared.generated.resources.account_appearance
import firebook.app.shared.generated.resources.account_environment
import firebook.app.shared.generated.resources.account_managed_by_admin
import firebook.app.shared.generated.resources.account_offline_banner
import firebook.app.shared.generated.resources.account_security
import firebook.app.shared.generated.resources.account_signature
import firebook.app.shared.generated.resources.account_signature_error
import firebook.app.shared.generated.resources.account_signature_lead
import firebook.app.shared.generated.resources.account_signature_needs_connection
import firebook.app.shared.generated.resources.account_signature_saving
import firebook.app.shared.generated.resources.account_signature_saving_button
import firebook.app.shared.generated.resources.account_theme_dark
import firebook.app.shared.generated.resources.account_theme_light
import firebook.app.shared.generated.resources.account_theme_system
import firebook.app.shared.generated.resources.account_title
import firebook.app.shared.generated.resources.account_version
import firebook.app.shared.generated.resources.action_back
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.change_password_title
import firebook.app.shared.generated.resources.environment_dev
import firebook.app.shared.generated.resources.environment_prod
import firebook.app.shared.generated.resources.environment_stg
import firebook.app.shared.generated.resources.home_logout
import firebook.app.shared.generated.resources.my_signature_error_too_long
import firebook.app.shared.generated.resources.my_signature_none
import firebook.app.shared.generated.resources.my_signature_saved
import firebook.app.shared.generated.resources.my_signature_sign
import firebook.app.shared.generated.resources.my_signature_sign_again
import firebook.app.shared.generated.resources.my_signature_title
import firebook.app.shared.generated.resources.visit_signature_signed
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** What "A minha conta" leads to. */
class AccountActions(
    val onBack: () -> Unit,
    /** The pad was closed with this drawing: save it as the user's signature. */
    val onSign: (path: String) -> Unit,
    val onRetrySignature: () -> Unit,
    val onChangePassword: () -> Unit,
    val onChooseTheme: (ThemeChoice) -> Unit,
    val onLogout: () -> Unit,
)

/**
 * "A minha conta": who the user is, their signature, "Alterar palavra-passe", the offline data (technicians, Android),
 * the theme of this device, the app's version, and "Terminar sessão". One column with a back bar on phones; two columns
 * beside the rail on wide screens. [viewModel] is the navigation's, which also hosts the logout dialogs.
 */
@Composable
fun AccountScreen(viewModel: AccountViewModel, onBack: () -> Unit, onChangePassword: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val actions = AccountActions(
        onBack = onBack,
        onSign = viewModel::sign,
        onRetrySignature = viewModel::retrySignature,
        onChangePassword = onChangePassword,
        onChooseTheme = viewModel::chooseTheme,
        onLogout = { viewModel.logout() },
    )
    // The offline data lives on Android only, and only technicians take visits out
    val offlineData: (@Composable () -> Unit)? = if (uiState.showsOfflineData && offlineModeEnabled) {
        {
            val openPending = LocalOpenSync.current
            AccountOfflineData(koinViewModel<PrepareViewModel>(), uiState.pendingMine, uiState.othersWaiting, uiState.online, onOpenPending = openPending)
        }
    } else {
        null
    }
    // One view model serves the whole session: the screen's banners end with it
    DisposableEffect(viewModel) { onDispose { viewModel.leaveScreen() } }
    AccountContent(uiState, actions, offlineData)
}

@Composable
fun AccountContent(uiState: AccountUiState, actions: AccountActions, offlineData: (@Composable () -> Unit)? = null) {
    val wide = LocalWideLayout.current
    val title = stringResource(Res.string.account_title)
    var signing by remember { mutableStateOf(false) }
    var drawing by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.navigationBars)) {
        if (!wide) DetailsTopBar(title, stringResource(Res.string.action_back), actions.onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) 40.dp else 16.dp, vertical = if (wide) 32.dp else 4.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (wide) {
                Text(title, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
            }
            if (!uiState.online && offlineModeEnabled) AccountWarningBanner(stringResource(Res.string.account_offline_banner), FireBookIcons.Offline)

            val signature: @Composable () -> Unit = { SignatureSection(uiState.signature, actions, onSign = { signing = true }) }
            val left: @Composable ColumnScope.() -> Unit = {
                uiState.user?.let { ProfileCard(it) }
                signature()
                AccountSection(stringResource(Res.string.account_security)) {
                    AccountCard {
                        NavigationRow(FireBookIcons.Key, stringResource(Res.string.change_password_title), actions.onChangePassword)
                    }
                }
            }
            val right: @Composable ColumnScope.() -> Unit = {
                offlineData?.invoke()
                AppearanceSection(uiState.theme, actions.onChooseTheme)
                AboutSection(uiState.version, uiState.environment)
                LogoutButton(actions.onLogout)
            }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp), content = left)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp), content = right)
                }
            } else {
                left()
                right()
            }
        }
    }
    if (signing) {
        // The same full-screen pad as the visit's signatures, in landscape; closing it saves what was drawn
        SignatureDialog(stringResource(Res.string.my_signature_title), drawing, onPathChange = { drawing = it }, onDone = {
            signing = false
            actions.onSign(drawing)
            drawing = ""
        })
    }
}

/** Avatar, name, email, every profile, and who changes them. */
@Composable
private fun ProfileCard(user: AuthUser) {
    val colors = MaterialTheme.colorScheme
    AccountCard(padded = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            InitialsAvatar(
                user.name,
                size = 56.dp,
                container = colors.primaryContainer,
                content = colors.onPrimaryContainer,
                textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(user.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                if (user.email.isNotBlank()) Text(user.email, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            user.roles.sortedBy { it.ordinal }.forEach { ProfileChip(it) }
        }
        Text(stringResource(Res.string.account_managed_by_admin), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun ProfileChip(profile: Profile) {
    Text(
        stringResource(profile.label()),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/**
 * "Assinatura": the saved signature (or the one being saved), "Assinar" / "Assinar novamente" opening the pad, and
 * what went wrong. Saving needs a connection.
 */
@Composable
private fun SignatureSection(state: SignatureUiState, actions: AccountActions, onSign: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    AccountSection(stringResource(Res.string.account_signature)) {
        AccountCard(padded = true) {
            Text(stringResource(Res.string.account_signature_lead), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            when {
                state.error == SignatureError.NO_CONNECTION || !state.online ->
                    AccountWarningBanner(stringResource(Res.string.account_signature_needs_connection), FireBookIcons.Offline)
                state.error == SignatureError.TOO_LONG -> ErrorAlert(stringResource(Res.string.my_signature_error_too_long))
                state.error == SignatureError.UNEXPECTED -> ErrorAlert(stringResource(Res.string.account_signature_error))
                state.justSaved -> SuccessAlert(stringResource(Res.string.my_signature_saved))
            }
            // While saving, the drawing being saved; otherwise the saved one
            val shown = if (state.saving) state.draft else state.saved.orEmpty()
            if (shown.isBlank()) {
                EmptySignature()
            } else {
                Box(modifier = Modifier.fillMaxWidth().alpha(if (state.saving) 0.55f else 1f)) {
                    SignaturePad(
                        path = shown,
                        onChange = {},
                        description = stringResource(Res.string.account_signature),
                        state = stringResource(Res.string.visit_signature_signed),
                        enabled = false,
                    )
                }
            }
            when {
                state.saving -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.primary, trackColor = colors.surfaceVariant)
                    Text(
                        stringResource(Res.string.account_signature_saving),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    SecondaryButton(stringResource(Res.string.account_signature_saving_button), onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth())
                }
                // The drawing was not saved: send it again
                state.draft.isNotBlank() && state.error != null ->
                    PrimaryButton(stringResource(Res.string.action_retry), onClick = actions.onRetrySignature, enabled = state.online, modifier = Modifier.fillMaxWidth())
                state.saved == null ->
                    PrimaryButton(stringResource(Res.string.my_signature_sign), onClick = onSign, enabled = state.canSign, modifier = Modifier.fillMaxWidth())
                else ->
                    SecondaryButton(stringResource(Res.string.my_signature_sign_again), onClick = onSign, enabled = state.canSign, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** "Ainda não guardou a sua assinatura.", in the dashed outline of the signature box. */
@Composable
private fun EmptySignature() {
    val colors = MaterialTheme.colorScheme
    val outline = colors.outline
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f)
            .background(colors.surfaceVariant, MaterialTheme.shapes.medium)
            .drawBehind {
                val radius = 12.dp.toPx()
                drawRoundRect(
                    color = outline,
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                )
            }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(Res.string.my_signature_none), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** "Aparência": Sistema, Claro or Escuro, applied at once. */
@Composable
private fun AppearanceSection(theme: ThemeChoice, onChoose: (ThemeChoice) -> Unit) {
    val choices = listOf(ThemeChoice.SYSTEM, ThemeChoice.LIGHT, ThemeChoice.DARK)
    val labels = listOf(
        stringResource(Res.string.account_theme_system),
        stringResource(Res.string.account_theme_light),
        stringResource(Res.string.account_theme_dark),
    )
    AccountSection(stringResource(Res.string.account_appearance)) {
        SegmentedControl(labels, selected = choices.indexOf(theme), onSelect = { onChoose(choices[it]) }, modifier = Modifier.fillMaxWidth())
    }
}

/** "Sobre": the app's version (when the platform tells it) and the environment it was built for. */
@Composable
private fun AboutSection(version: String, environment: Environment) {
    val environmentLabel = when (environment) {
        Environment.DEV -> Res.string.environment_dev
        Environment.STG -> Res.string.environment_stg
        Environment.PROD -> Res.string.environment_prod
    }
    AccountSection(stringResource(Res.string.account_about)) {
        AccountCard {
            if (version.isNotBlank()) AccountValueRow(stringResource(Res.string.account_version), version)
            AccountValueRow(stringResource(Res.string.account_environment), stringResource(environmentLabel), divider = version.isNotBlank())
        }
    }
}

@Composable
private fun LogoutButton(onLogout: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onLogout,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = colors.errorContainer, contentColor = colors.onErrorContainer),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        Icon(FireBookIcons.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(stringResource(Res.string.home_logout), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
    }
}

// Building blocks of the design: a titled section, a card, its rows, and the amber banner

@Composable
internal fun AccountSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp).semantics { heading() },
        )
        content()
    }
}

@Composable
internal fun AccountCard(padded: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, shape)
            .border(1.dp, colors.outlineVariant, shape)
            .then(if (padded) Modifier.padding(16.dp) else Modifier),
        verticalArrangement = if (padded) Arrangement.spacedBy(12.dp) else Arrangement.Top,
        content = content,
    )
}

@Composable
internal fun AccountValueRow(label: String, value: String, divider: Boolean = false, trailing: (@Composable () -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    if (divider) HorizontalDivider(color = colors.outlineVariant)
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, modifier = Modifier.weight(1f))
        if (value.isNotEmpty()) Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        trailing?.invoke()
    }
}

@Composable
private fun NavigationRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, modifier = Modifier.weight(1f))
        Icon(FireBookIcons.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

/** Amber notice (no connection): the warning colours of the alert legend, in light and dark. */
@Composable
internal fun AccountWarningBanner(message: String, icon: ImageVector) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val container = if (dark) WarningColors.DarkContainer else WarningColors.Container
    val content: Color = if (dark) WarningColors.DarkOnContainer else WarningColors.OnContainer
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(container, MaterialTheme.shapes.medium)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = content)
    }
}

private val previewActions = AccountActions({}, {}, {}, {}, {}, {})
private val previewUser = AuthUser(
    id = "1",
    email = "rui.costa@alarmes24.pt",
    name = "Rui Costa",
    roles = setOf(Profile.MAINTENANCE_TECHNICIAN),
    hasSignature = true,
    signature = "M40 150 C90 40 140 40 170 120 S260 170 300 80 S420 60 560 110",
)

@Preview
@Composable
private fun TechnicianDarkPreview() {
    FireBookTheme(darkTheme = true) {
        AccountContent(
            AccountUiState(user = previewUser, signature = SignatureUiState(saved = previewUser.signature), showsOfflineData = true, theme = ThemeChoice.DARK, version = "1.0 (318)"),
            previewActions,
        )
    }
}

@Preview
@Composable
private fun NoSignatureOfflinePreview() {
    FireBookTheme {
        AccountContent(
            AccountUiState(user = previewUser.copy(hasSignature = false, signature = null), signature = SignatureUiState(online = false), online = false),
            previewActions,
        )
    }
}

@Preview
@Composable
private fun SaveErrorPreview() {
    FireBookTheme {
        AccountContent(
            AccountUiState(user = previewUser, signature = SignatureUiState(draft = "M10 10 L50 50", error = SignatureError.UNEXPECTED)),
            previewActions,
        )
    }
}
