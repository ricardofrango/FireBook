package com.ricardofrango.firebook.offline

import kotlin.time.Duration
import kotlin.time.Instant

/**
 * True when the stored offline package should be downloaded again. No package stored means nothing is due: the
 * package is only refreshed for a technician who has prepared it once. A package at least [maxAge] old is due, and so
 * is one stamped more than [maxAge] in the future (the device clock was moved back), so it cannot stay "fresh" until
 * the clock catches up. So is a package without its signers, whatever its age ([hasSigners] false): a build before they
 * were kept downloaded it, and with no connection no one could be chosen to sign.
 */
fun isPackageDue(downloadedAt: Instant?, now: Instant, maxAge: Duration, hasSigners: Boolean): Boolean {
    if (downloadedAt == null) return false
    if (!hasSigners) return true
    val age = now - downloadedAt
    return age >= maxAge || -age > maxAge
}
