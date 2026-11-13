package com.ricardofrango.firebook.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class CalendarDateTest {

    @Test
    fun readsAndWritesBothFormats() {
        val date = CalendarDate(2019, 3, 14)
        assertEquals("2019-03-14", date.toIso())
        assertEquals("14/03/2019", date.format())
        assertEquals(date, CalendarDate.parseIso("2019-03-14"))
        assertEquals(date, CalendarDate.parse("14/03/2019"))
        assertEquals(date, CalendarDate.parse(" 14-3-2019 "))
        assertEquals(date, CalendarDate.parse("14.03.2019"))
    }

    @Test
    fun refusesDatesThatDoNotExist() {
        assertNull(CalendarDate.parse("31/02/2026"))
        assertNull(CalendarDate.parse("29/02/2027"))
        assertNull(CalendarDate.parse("00/01/2026"))
        assertNull(CalendarDate.parse("14/13/2026"))
        assertNull(CalendarDate.parse("14/03/19"))
        assertNull(CalendarDate.parse("ontem"))
        assertNull(CalendarDate.parseIso("2026-02-30"))
        assertEquals(CalendarDate(2028, 2, 29), CalendarDate.parse("29/02/2028"))
    }

    @Test
    fun epochDaysRoundTripAndOrder() {
        assertEquals(0L, CalendarDate(1970, 1, 1).epochDay)
        val date = CalendarDate(2026, 11, 10)
        assertEquals(date, CalendarDate.ofEpochDay(date.epochDay))
        assertTrue(CalendarDate(2026, 11, 10) < CalendarDate(2026, 11, 11))
        assertTrue(CalendarDate(2025, 12, 31) < CalendarDate(2026, 1, 1))
    }

    @Test
    fun dayInPortugal() {
        assertEquals(CalendarDate(2026, 11, 10), CalendarDate.inPortugal(Instant.parse("2026-11-10T23:30:00Z")))
        assertEquals(CalendarDate(2026, 7, 16), CalendarDate.inPortugal(Instant.parse("2026-07-15T23:30:00Z")))
    }
}

class CalendarMonthTest {
    @Test
    fun parsesAddsAndCompares() {
        val november = CalendarMonth(2026, 11)
        assertEquals(november, CalendarMonth.parse("2026-11"))
        assertEquals("2026-11", november.toString())
        assertEquals(CalendarMonth(2027, 1), november.plus(2))
        assertEquals(CalendarMonth(2025, 12), november.plus(-11))
        assertEquals(14, CalendarMonth(2028, 1).monthsSince(november))
        assertEquals(CalendarMonth(2026, 3), CalendarMonth.of(CalendarDate(2026, 3, 29)))
        assertNull(CalendarMonth.parse("2026-13"))
        assertNull(CalendarMonth.parse("novembro"))
    }

    @Test
    fun timeInPortugalFollowsSummerTime() {
        // Winter: UTC; summer: UTC+1
        assertEquals("09:40", timeInPortugal(Instant.parse("2026-11-11T09:40:00Z")))
        assertEquals("10:05", timeInPortugal(Instant.parse("2026-07-01T09:05:00Z")))
        assertEquals("00:30", timeInPortugal(Instant.parse("2026-07-01T23:30:00Z")))
    }
}
