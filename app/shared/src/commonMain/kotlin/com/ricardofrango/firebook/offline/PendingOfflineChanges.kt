package com.ricardofrango.firebook.offline

/**
 * How many changes made with no connection wait on this device to be sent. Logout asks for a confirmation when there
 * are any. None on iOS and the web, and on Android when the offline database is not open.
 */
fun interface PendingOfflineChanges {
    suspend fun count(): Int
}
