package com.ricardofrango.firebook.presentation.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class FormatDateTest {

    @Test
    fun winterIsUtc() {
        assertEquals("10/11/2026", formatDate(Instant.parse("2026-11-10T23:30:00Z")))
        assertEquals("01/01/2027", formatDate(Instant.parse("2027-01-01T00:00:00Z")))
    }

    @Test
    fun summerIsOneHourAhead() {
        // 23:30 UTC in July is already the next day in Lisbon
        assertEquals("16/07/2026", formatDate(Instant.parse("2026-07-15T23:30:00Z")))
    }

    @Test
    fun clockChanges() {
        // 2026: summer time from 29 March 01:00 UTC to 25 October 01:00 UTC
        assertEquals("28/03/2026", formatDate(Instant.parse("2026-03-28T23:30:00Z")))
        assertEquals("30/03/2026", formatDate(Instant.parse("2026-03-29T23:30:00Z")))
        assertEquals("25/10/2026", formatDate(Instant.parse("2026-10-24T23:30:00Z")))
        assertEquals("25/10/2026", formatDate(Instant.parse("2026-10-25T23:30:00Z")))
    }

    @Test
    fun leapDay() {
        assertEquals("29/02/2028", formatDate(Instant.parse("2028-02-29T12:00:00Z")))
    }
}
