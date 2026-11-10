package com.ricardofrango.firebook.presentation.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Calls [onReturn] each time the screen is shown again, for example after going back from a form that changed
 * its data. Not on the first showing: the ViewModel already loads then.
 */
@Composable
fun RefreshOnReturn(onReturn: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (shown) onReturn() else shown = true
        onPauseOrDispose { }
    }
}
