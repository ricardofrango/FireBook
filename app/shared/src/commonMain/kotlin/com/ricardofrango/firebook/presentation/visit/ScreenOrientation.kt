package com.ricardofrango.firebook.presentation.visit

import androidx.compose.runtime.Composable

/**
 * Keeps the screen in landscape while this is composed, and gives the orientation back when it leaves. The signing
 * pad is wide, so it is signed sideways. Android locks the activity; iOS and the web keep their own orientation.
 */
@Composable
expect fun LockLandscape()
