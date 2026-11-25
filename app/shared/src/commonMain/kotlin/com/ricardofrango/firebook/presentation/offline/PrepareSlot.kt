package com.ricardofrango.firebook.presentation.offline

import androidx.compose.runtime.Composable

/** Where the home screen shows the "Preparar para sair" card: on Android only (offline visits are not on iOS or the web). */
@Composable
expect fun OfflinePrepareSlot()
