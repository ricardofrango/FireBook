package com.ricardofrango.firebook.offline

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class PackageRefreshPolicyTest {

    private val now = Instant.parse("2026-12-04T12:00:00Z")
    private val age = 6.hours

    @Test
    fun neverPrepared_isNotDue() = assertFalse(isPackageDue(null, now, age))

    @Test
    fun justDownloaded_isNotDue() = assertFalse(isPackageDue(now - 1.hours, now, age))

    @Test
    fun exactlyTheAge_isDue() = assertTrue(isPackageDue(now - age, now, age))

    @Test
    fun olderThanTheAge_isDue() = assertTrue(isPackageDue(now - 7.hours, now, age))

    @Test
    fun futureStamp_beyondTheAge_isDue() = assertTrue(isPackageDue(now + 7.hours, now, age))

    @Test
    fun futureStamp_withinTheAge_isNotDue() = assertFalse(isPackageDue(now + 1.hours, now, age))
}
