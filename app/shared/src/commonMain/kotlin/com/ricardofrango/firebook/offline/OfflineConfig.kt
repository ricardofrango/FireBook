package com.ricardofrango.firebook.offline

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** Settings of the offline package on the device. */
object OfflineConfig {
    /**
     * How old the stored offline package may be before it is downloaded again (when a connection is available).
     * The office's changes reach the technician at the next refresh after this age.
     */
    val packageMaxAge: Duration = 6.hours
}
