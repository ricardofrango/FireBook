package com.ricardofrango.firebook.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController

/** Only the web has a browser history. */
@Composable
actual fun BindBrowserNavigation(navController: NavHostController) = Unit
