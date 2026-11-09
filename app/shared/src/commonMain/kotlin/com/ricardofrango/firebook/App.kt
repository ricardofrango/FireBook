package com.ricardofrango.firebook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ricardofrango.firebook.presentation.theme.EnvironmentColors
import com.ricardofrango.firebook.presentation.theme.FireBookTheme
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
import com.ricardofrango.firebook.presentation.comingsoon.ComingSoonScreen
import com.ricardofrango.firebook.presentation.home.HomeScreen
import com.ricardofrango.firebook.presentation.login.LoginScreen
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.login_create_account
import firebook.app.shared.generated.resources.login_forgot_password
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Serializable
private data object LoginRoute

@Serializable
private data object HomeRoute

// Temporary: both show ComingSoonScreen until FOUND-005 (forgot password) and FOUND-008 (create account)
@Serializable
private data object ForgotPasswordRoute

@Serializable
private data object CreateAccountRoute

/**
 * Root of the app on Android, iOS, and the web. Platform entry points call [initKoin] first.
 *
 * Shows login when there is no session and the home screen otherwise. When the session ends
 * (logout, or a refresh the server rejects), the back stack is cleared and login is shown again.
 */
@Composable
fun App() {
    FireBookTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val viewModel = koinViewModel<AppViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val environment = koinInject<AppConfig>().environment
            val navController = rememberNavController()
            val startRoute: Any = remember { uiState.route() }

            // Screens handle the bottom insets themselves (keyboard, navigation bar)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            ) {
                if (environment != Environment.PROD) EnvironmentBanner(environment)
                NavHost(navController = navController, startDestination = startRoute) {
                    composable<LoginRoute> {
                        LoginScreen(
                            onForgotPassword = { navController.navigate(ForgotPasswordRoute) },
                            onCreateAccount = { navController.navigate(CreateAccountRoute) },
                        )
                    }
                    composable<ForgotPasswordRoute> {
                        ComingSoonScreen(stringResource(Res.string.login_forgot_password), onBack = navController::popBackStack)
                    }
                    composable<CreateAccountRoute> {
                        ComingSoonScreen(stringResource(Res.string.login_create_account), onBack = navController::popBackStack)
                    }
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

/** Shows the environment name in dev and stg builds, so they are not mistaken for prod. Not shown in prod. */
@Composable
private fun EnvironmentBanner(environment: Environment) {
    val (background, content) = when (environment) {
        Environment.STG -> EnvironmentColors.Stg to EnvironmentColors.OnStg
        else -> EnvironmentColors.Dev to EnvironmentColors.OnDev
    }
    Text(
        text = environment.id.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp),
        color = content,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .padding(vertical = 4.dp),
    )
}
