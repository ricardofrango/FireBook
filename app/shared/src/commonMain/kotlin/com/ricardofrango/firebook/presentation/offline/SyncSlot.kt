package com.ricardofrango.firebook.presentation.offline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** Opens the "Sincronização" screen; provided by the navigation host. */
val LocalOpenSync = staticCompositionLocalOf<() -> Unit> { {} }

/** Opens the conclusion of a visit ("Concluir manutenção"); provided by the navigation host. */
val LocalOpenVisitConclusion = staticCompositionLocalOf<(visitId: String) -> Unit> { {} }

/** True when the offline mode is on: Android only. iOS and the web keep the visit screens as they were. */
expect val offlineModeEnabled: Boolean

/** The sync status chip for the home and visit top bars: on Android only, nothing elsewhere. */
@Composable
expect fun OfflineSyncChipSlot(modifier: Modifier = Modifier)

/**
 * Once, at the root of the app: on Android, the notice that the data on the device was deleted (its key was lost),
 * until the technician closes it. Nothing elsewhere.
 */
@Composable
expect fun OfflineNoticeSlot()

/** The content of the `sincronizacao` route: the sync screen on Android, nothing elsewhere (the route is never opened). */
@Composable
expect fun OfflineSyncScreenSlot(onBack: () -> Unit)
