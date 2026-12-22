package com.ricardofrango.firebook.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import platform.UIKit.UIUserInterfaceStyle

/**
 * Makes UIKit's own chrome (the status bar above all) follow the theme chosen in "A minha conta": with "Escuro" on a
 * light iPhone the status bar text turns light, and the other way round. Set on the window, which owns the status bar
 * (the app is hosted by SwiftUI), and on the Compose view controller. "Sistema" lets the system decide again.
 */
@Composable
internal fun InterfaceStyleFollowsTheme() {
    val controller = LocalUIViewController.current
    val choice by koinInject<ThemeSettings>().choice.collectAsState()
    LaunchedEffect(choice) {
        val style = when (choice) {
            ThemeChoice.SYSTEM -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
            ThemeChoice.LIGHT -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
            ThemeChoice.DARK -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
        }
        controller.overrideUserInterfaceStyle = style
        // At the first composition the view may not be in its window yet
        repeat(WINDOW_TRIES) {
            controller.view.window?.let { window ->
                window.overrideUserInterfaceStyle = style
                return@LaunchedEffect
            }
            delay(WINDOW_WAIT_MS)
        }
    }
}

private const val WINDOW_TRIES = 60
private const val WINDOW_WAIT_MS = 50L
