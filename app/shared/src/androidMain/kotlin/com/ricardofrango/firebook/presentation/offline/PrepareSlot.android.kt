package com.ricardofrango.firebook.presentation.offline

import androidx.compose.runtime.Composable
import org.koin.compose.viewmodel.koinViewModel

@Composable
actual fun OfflinePrepareSlot() {
    PrepareCard(koinViewModel<PrepareViewModel>())
}
