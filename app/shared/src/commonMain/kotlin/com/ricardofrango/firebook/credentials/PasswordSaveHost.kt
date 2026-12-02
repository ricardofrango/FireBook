package com.ricardofrango.firebook.credentials

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import org.koin.compose.koinInject

/**
 * Passes the save requests from the view models to the platform's [PasswordSaver]. It sits at the root of the app,
 * not on the login or change password screens: those close as soon as the session changes, which would cancel a save
 * started there. Requests are handled one at a time, in order.
 */
@Composable
fun PasswordSaveHost() {
    val requests = koinInject<PasswordSaveRequests>()
    val saver = rememberPasswordSaver()
    LaunchedEffect(requests, saver) {
        requests.requests.collect { saver.save(it) }
    }
}
