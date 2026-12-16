package com.ricardofrango.firebook.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.ricardofrango.firebook.presentation.components.FireBookMark
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import com.ricardofrango.firebook.presentation.components.WideLayoutMinWidth
import com.ricardofrango.firebook.presentation.theme.FireBookIcons
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.nav_customers
import firebook.app.shared.generated.resources.nav_home
import firebook.app.shared.generated.resources.nav_planning
import firebook.app.shared.generated.resources.nav_users
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The sections of the signed-in app. "Clientes" and "Planeamento" are for every profile; "Utilizadores" for
 * administrators only.
 */
enum class MainTab(val label: StringResource, val icon: ImageVector) {
    HOME(Res.string.nav_home, FireBookIcons.Home),
    CUSTOMERS(Res.string.nav_customers, FireBookIcons.Building),
    PLANNING(Res.string.nav_planning, FireBookIcons.Calendar),
    USERS(Res.string.nav_users, FireBookIcons.Users),
}

/**
 * Navigation of the signed-in app on wide screens: a rail with the flame, fixed at the side while the screens
 * change. On phones the shell adds nothing: the tab screens carry their own [MainBottomBar], so it slides with them.
 * Provides [LocalWideLayout] to the [content].
 *
 * @param selectedTab The highlighted section in the rail; null highlights none (for example while changing the password).
 * @param account The account menu, at the bottom of the rail (on phones it is in the home screen's toolbar).
 */
@Composable
fun MainShell(
    selectedTab: MainTab?,
    tabs: List<MainTab>,
    onSelect: (MainTab) -> Unit,
    account: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val wide = maxWidth >= WideLayoutMinWidth
        CompositionLocalProvider(LocalWideLayout provides wide) {
            Row(modifier = Modifier.fillMaxSize()) {
                // One tree for both layouts: a rotation that makes the window wide must not rebuild the content and lose its state
                if (wide) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        header = { FireBookMark(size = 40.dp, cornerRadius = 12.dp, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)) },
                        modifier = Modifier.width(88.dp),
                    ) {
                        tabs.forEach { tab ->
                            NavigationRailItem(
                                selected = tab == selectedTab,
                                onClick = { onSelect(tab) },
                                icon = { Icon(tab.icon, contentDescription = null) },
                                label = { Text(stringResource(tab.label), style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationRailItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Box(modifier = Modifier.padding(bottom = 16.dp)) { account() }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                // Clipped, so screens sliding in and out do not draw over the rail
                Box(modifier = Modifier.weight(1f).fillMaxHeight().clipToBounds()) { content() }
            }
        }
    }
}

/**
 * A tab screen ("Início", "Utilizadores") on phones: [content] above the bottom navigation bar, with [tab] selected.
 * The bar is part of the screen, so it slides in and out with it. On wide screens only [content], next to the rail.
 */
@Composable
fun TabScreen(tab: MainTab, tabs: List<MainTab>, onSelect: (MainTab) -> Unit, content: @Composable () -> Unit) {
    if (LocalWideLayout.current) {
        content()
    } else {
        Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
            MainBottomBar(tab, tabs, onSelect)
        }
    }
}

/** The bottom navigation bar of phones, with [selectedTab] highlighted. */
@Composable
fun MainBottomBar(selectedTab: MainTab, tabs: List<MainTab>, onSelect: (MainTab) -> Unit) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            tabs.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selectedTab,
                    onClick = { if (tab != selectedTab) onSelect(tab) },
                    icon = { Icon(tab.icon, contentDescription = null) },
                    label = { Text(stringResource(tab.label), style = MaterialTheme.typography.labelMedium) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}
