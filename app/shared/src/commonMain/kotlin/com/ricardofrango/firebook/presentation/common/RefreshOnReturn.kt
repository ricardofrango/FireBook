package com.ricardofrango.firebook.presentation.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Calls [onReturn] each time the screen is shown again, for example after going back from a screen that changed
 * its data. Not on the first showing: the ViewModel already loads then.
 *
 * Leaving a screen removes it from composition, so whether it was already shown is kept with [rememberSaveable],
 * which the navigation keeps for screens in the back stack; plain `remember` would start over on the way back.
 */
@Composable
fun RefreshOnReturn(onReturn: () -> Unit) {
    var shown by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (shown) onReturn() else shown = true
        onPauseOrDispose { }
    }
}
