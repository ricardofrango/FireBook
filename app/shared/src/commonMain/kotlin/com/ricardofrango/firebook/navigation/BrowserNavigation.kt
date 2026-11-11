package com.ricardofrango.firebook.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController

/**
 * On the web, keeps the browser's address and history in step with [navController]: each screen has its own address
 * (the route's serial name, "#cliente/<id>"), the browser's back button goes back a screen, and opening or reloading
 * an address opens that screen. Elsewhere it does nothing. Call it after the `NavHost` of [navController].
 */
@Composable
expect fun BindBrowserNavigation(navController: NavHostController)
