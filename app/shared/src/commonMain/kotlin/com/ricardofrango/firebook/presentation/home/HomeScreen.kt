package com.ricardofrango.firebook.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.presentation.common.label
import com.ricardofrango.firebook.presentation.components.FireBookLogo
import com.ricardofrango.firebook.presentation.components.FireBookMark
import com.ricardofrango.firebook.presentation.components.PrimaryButton
import com.ricardofrango.firebook.presentation.components.SecondaryButton
import com.ricardofrango.firebook.presentation.components.SkeletonBlock
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import com.ricardofrango.firebook.presentation.theme.FireBookTheme
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.home_email
import firebook.app.shared.generated.resources.home_error_load_user
import firebook.app.shared.generated.resources.home_greeting
import firebook.app.shared.generated.resources.home_logout
import firebook.app.shared.generated.resources.home_signed_in_as
import firebook.app.shared.generated.resources.loading
import firebook.app.shared.generated.resources.nav_home
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen(viewModel: HomeViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(uiState = uiState, onRetry = viewModel::loadUser, onLogout = viewModel::logout)
}

/**
 * Shell of the signed-in app: bottom navigation on phones, navigation rail on wide screens.
 * For now the only destination is the home page; the menus of each profile come with their features.
 */
@Composable
fun HomeContent(
    uiState: HomeUiState,
    onRetry: () -> Unit,
    onLogout: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val wide = maxWidth >= WideLayoutMinWidth
        if (wide) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    header = { FireBookMark(size = 40.dp, cornerRadius = 12.dp, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)) },
                    modifier = Modifier.width(88.dp),
                ) {
                    NavigationRailItem(
                        selected = true,
                        onClick = {},
                        icon = { Icon(FireBookIcons.Home, contentDescription = null) },
                        label = { Text(stringResource(Res.string.nav_home), style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationRailItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    LoadingBar(uiState)
                    Box(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 56.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        HomeBody(uiState, onRetry, onLogout, wide = true, modifier = Modifier.width(640.dp))
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FireBookLogo(markSize = 32.dp, markCornerRadius = 10.dp, fontSize = 20.sp, lineHeight = 28.sp)
                }
                LoadingBar(uiState)
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    HomeBody(uiState, onRetry, onLogout, wide = false, modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth())
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    NavigationBarItem(
                        selected = true,
                        onClick = {},
                        icon = { Icon(FireBookIcons.Home, contentDescription = null) },
                        label = { Text(stringResource(Res.string.nav_home), style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingBar(uiState: HomeUiState) {
    if (uiState == HomeUiState.Loading) {
        val description = stringResource(Res.string.loading)
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(3.dp).semantics { contentDescription = description },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    } else {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun HomeBody(
    uiState: HomeUiState,
    onRetry: () -> Unit,
    onLogout: () -> Unit,
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(if (wide) 24.dp else 20.dp)) {
        when (uiState) {
            HomeUiState.Loading -> LoadingPlaceholder(wide)
            is HomeUiState.Content -> UserDetails(uiState.user, onLogout, wide)
            is HomeUiState.Error -> LoadError(uiState.error, onRetry, onLogout, wide)
        }
    }
}

@Composable
private fun ColumnScope.LoadingPlaceholder(wide: Boolean) {
    SkeletonBlock(height = if (wide) 40.dp else 36.dp, modifier = Modifier.fillMaxWidth(0.6f))
    InfoCard(wide) {
        SkeletonBlock(16.dp, Modifier.fillMaxWidth(0.55f))
        SkeletonBlock(22.dp, Modifier.fillMaxWidth(0.8f))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SkeletonBlock(16.dp, Modifier.fillMaxWidth(0.4f))
        SkeletonBlock(20.dp, Modifier.fillMaxWidth(0.9f))
    }
}

@Composable
private fun ColumnScope.UserDetails(user: AuthUser, onLogout: () -> Unit, wide: Boolean) {
    Text(
        stringResource(Res.string.home_greeting, user.firstName()),
        style = if (wide) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.semantics { heading() },
    )
    InfoCard(wide) {
        Text(stringResource(Res.string.home_signed_in_as), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stringResource(user.role.label()),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = if (wide) 20.sp else 18.sp, lineHeight = if (wide) 28.sp else 24.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(stringResource(Res.string.home_email), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(user.email, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
    SecondaryButton(
        text = stringResource(Res.string.home_logout),
        onClick = onLogout,
        modifier = if (wide) Modifier.widthIn(min = 200.dp) else Modifier.fillMaxWidth(),
    )
}

@Composable
private fun LoadError(error: HomeError, onRetry: () -> Unit, onLogout: () -> Unit, wide: Boolean) {
    val content: @Composable ColumnScope.() -> Unit = {
        Box(
            modifier = Modifier.size(64.dp).background(MaterialTheme.colorScheme.errorContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (error == HomeError.NO_CONNECTION) FireBookIcons.Offline else FireBookIcons.Error,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(32.dp),
            )
        }
        Text(
            stringResource(Res.string.home_error_load_user),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(
                when (error) {
                    HomeError.NO_CONNECTION -> Res.string.error_no_connection
                    HomeError.UNEXPECTED -> Res.string.error_unexpected
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (wide) {
            FlowRow(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrimaryButton(stringResource(Res.string.action_retry), onClick = onRetry, modifier = Modifier.widthIn(min = 200.dp))
                SecondaryButton(stringResource(Res.string.home_logout), onClick = onLogout, modifier = Modifier.widthIn(min = 200.dp))
            }
        } else {
            PrimaryButton(stringResource(Res.string.action_retry), onClick = onRetry, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            SecondaryButton(stringResource(Res.string.home_logout), onClick = onLogout, modifier = Modifier.fillMaxWidth())
        }
    }
    val errorModifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
    if (wide) {
        Column(
            modifier = errorModifier.widthIn(max = 560.dp).card(cornerPadding = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    } else {
        Column(modifier = errorModifier.padding(top = 48.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    }
}

@Composable
private fun InfoCard(wide: Boolean, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().card(cornerPadding = if (wide) 24.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun Modifier.card(cornerPadding: Dp): Modifier = this
    .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    .padding(cornerPadding)

/** First word of the name, for the greeting ("Olá, Ana"). */
private fun AuthUser.firstName(): String = name.trim().substringBefore(' ').ifEmpty { name }

private val WideLayoutMinWidth = 840.dp

private val previewUser = AuthUser("1", "ana.mendes@alarmes24.pt", "Ana Mendes", Role.MAINTENANCE_TECHNICIAN)

@Preview
@Composable
private fun HomeContentPreview() {
    FireBookTheme { HomeContent(HomeUiState.Content(previewUser), onRetry = {}, onLogout = {}) }
}

@Preview
@Composable
private fun HomeLoadingPreview() {
    FireBookTheme { HomeContent(HomeUiState.Loading, onRetry = {}, onLogout = {}) }
}

@Preview
@Composable
private fun HomeErrorPreview() {
    FireBookTheme { HomeContent(HomeUiState.Error(HomeError.NO_CONNECTION), onRetry = {}, onLogout = {}) }
}
