package com.ricardofrango.firebook.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ricardofrango.firebook.auth.Role
import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.presentation.common.label
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.action_retry
import firebook.app.shared.generated.resources.error_no_connection
import firebook.app.shared.generated.resources.error_unexpected
import firebook.app.shared.generated.resources.home_error_load_user
import firebook.app.shared.generated.resources.home_greeting
import firebook.app.shared.generated.resources.home_logout
import firebook.app.shared.generated.resources.home_signed_in_as
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen(viewModel: HomeViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(uiState = uiState, onRetry = viewModel::loadUser, onLogout = viewModel::logout)
}

@Composable
fun HomeContent(
    uiState: HomeUiState,
    onRetry: () -> Unit,
    onLogout: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (uiState) {
                HomeUiState.Loading -> CircularProgressIndicator()
                is HomeUiState.Content -> {
                    Text(
                        stringResource(Res.string.home_greeting, uiState.user.name),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(stringResource(Res.string.home_signed_in_as, stringResource(uiState.user.role.label())))
                    Text(uiState.user.email, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.home_logout))
                    }
                }
                is HomeUiState.Error -> {
                    Text(stringResource(Res.string.home_error_load_user), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(
                            when (uiState.error) {
                                HomeError.NO_CONNECTION -> Res.string.error_no_connection
                                HomeError.UNEXPECTED -> Res.string.error_unexpected
                            },
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.action_retry))
                    }
                    OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.home_logout))
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun HomeContentPreview() {
    MaterialTheme {
        HomeContent(
            uiState = HomeUiState.Content(AuthUser("1", "ana@example.com", "Ana Silva", Role.MAINTENANCE_TECHNICIAN)),
            onRetry = {},
            onLogout = {},
        )
    }
}

@Preview
@Composable
private fun HomeErrorPreview() {
    MaterialTheme { HomeContent(HomeUiState.Error(HomeError.NO_CONNECTION), onRetry = {}, onLogout = {}) }
}
