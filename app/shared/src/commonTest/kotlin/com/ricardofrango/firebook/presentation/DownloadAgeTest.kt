package com.ricardofrango.firebook.presentation

import com.ricardofrango.firebook.presentation.account.DownloadAge
import com.ricardofrango.firebook.presentation.account.downloadAge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class DownloadAgeTest {

    @Test
    fun underAMinute_isNow() {
        assertEquals(DownloadAge.Now, downloadAge(40.seconds))
        // A clock a little behind the download time is still "now"
        assertEquals(DownloadAge.Now, downloadAge((-5).seconds))
    }

    @Test
    fun minutes_thenHours_thenDays() {
        assertEquals(DownloadAge.Minutes(1), downloadAge(61.seconds))
        assertEquals(DownloadAge.Minutes(59), downloadAge(59.minutes + 59.seconds))
        assertEquals(DownloadAge.Hours(2), downloadAge(2.hours + 30.minutes))
        assertEquals(DownloadAge.Hours(23), downloadAge(23.hours + 59.minutes))
        assertEquals(DownloadAge.Days(3), downloadAge(3.days + 4.hours))
    }
}
