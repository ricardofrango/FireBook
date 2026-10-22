package com.ricardofrango.firebook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.config.Environment
import com.ricardofrango.firebook.presentation.app.AppUiState
import com.ricardofrango.firebook.presentation.app.AppViewModel
import com.ricardofrango.firebook.presentation.home.HomeScreen
import com.ricardofrango.firebook.presentation.login.LoginScreen
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Serializable
private data object LoginRoute

@Serializable
private data object HomeRoute

/**
 * Root of the app on Android, iOS, and the web. Platform entry points call [initKoin] first.
 *
 * Shows login when there is no session and the home screen otherwise. When the session ends
 * (logout, or a refresh the server rejects), the back stack is cleared and login is shown again.
 */
@Composable
fun App() {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            val viewModel = koinViewModel<AppViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val environment = koinInject<AppConfig>().environment
            val navController = rememberNavController()
            val startRoute: Any = remember { uiState.route() }

            Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                if (environment != Environment.PROD) EnvironmentBanner(environment)
                NavHost(navController = navController, startDestination = startRoute) {
                    composable<LoginRoute> { LoginScreen() }
                    composable<HomeRoute> { HomeScreen() }
                }
            }

            LaunchedEffect(uiState) {
                val route = uiState.route()
                if (navController.currentDestination?.hasRoute(route::class) != true) {
                    navController.navigate(route) {
                        // Drops the previous screens and their ViewModels, so no data of the old session remains
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                }
            }
        }
    }
}

private fun AppUiState.route(): Any = when (this) {
    AppUiState.SignedIn -> HomeRoute
    AppUiState.SignedOut -> LoginRoute
}

/** Shows the environment name in dev and stg builds, so they are not mistaken for prod. */
@Composable
private fun EnvironmentBanner(environment: Environment) {
    Text(
        text = environment.id.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onTertiary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.tertiary)
            .padding(vertical = 2.dp),
    )
}
