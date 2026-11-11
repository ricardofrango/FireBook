package com.ricardofrango.firebook.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.ExperimentalBrowserHistoryApi
import androidx.navigation.NavHostController
import androidx.navigation.bindToBrowserNavigation

@OptIn(ExperimentalBrowserHistoryApi::class)
@Composable
actual fun BindBrowserNavigation(navController: NavHostController) {
    // Runs until the navigation leaves the screen (for example on logout), then the next one binds
    LaunchedEffect(navController) { navController.bindToBrowserNavigation() }
}
