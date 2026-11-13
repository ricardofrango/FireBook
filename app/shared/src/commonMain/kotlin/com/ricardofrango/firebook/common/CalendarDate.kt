package com.ricardofrango.firebook.common

import kotlin.time.Clock
import kotlin.time.Instant

/**
 * A calendar day, without a time or time zone. The apps have no date library, so this does the little date
 * arithmetic they need: reading and writing ISO dates ("2026-11-10") and the company's format ("10/11/2026"),
 * and finding the day in Portugal.
 */
data class CalendarDate(val year: Int, val month: Int, val day: Int) : Comparable<CalendarDate> {

    /** Days since 1970-01-01. */
    val epochDay: Long get() = daysFromCivil(year, month, day)

    /** "2026-11-10", as the server sends and receives dates. */
    fun toIso(): String = "${year.toString().padStart(4, '0')}-${month.pad()}-${day.pad()}"

    /** "10/11/2026", as the company writes dates. */
    fun format(): String = "${day.pad()}/${month.pad()}/$year"

    override fun compareTo(other: CalendarDate): Int = epochDay.compareTo(other.epochDay)

    companion object {
        fun ofEpochDay(epochDay: Long): CalendarDate {
            val (y, m, d) = civilFromDays(epochDay)
            return CalendarDate(y, m, d)
        }

        /** Reads "2026-11-10"; null when it is not a real date in that form. */
        fun parseIso(text: String): CalendarDate? {
            val match = ISO.matchEntire(text.trim()) ?: return null
            return valid(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
        }

        /** Reads "10/11/2026" (also "10-11-2026" or "10.11.2026"); null when it is not a real date in that form. */
        fun parse(text: String): CalendarDate? {
            val match = TYPED.matchEntire(text.trim()) ?: return null
            return valid(match.groupValues[3].toInt(), match.groupValues[2].toInt(), match.groupValues[1].toInt())
        }

        /** The day [instant] falls on in Portugal (mainland). */
        fun inPortugal(instant: Instant): CalendarDate {
            val utcDay = instant.epochSeconds.floorDiv(86_400L)
            val offsetHours = if (isPortugueseSummerTime(instant.epochSeconds, civilFromDays(utcDay).first)) 1 else 0
            return ofEpochDay((instant.epochSeconds + offsetHours * 3_600L).floorDiv(86_400L))
        }

        /** Today in Portugal. */
        fun today(clock: Clock = Clock.System): CalendarDate = inPortugal(clock.now())

        private fun valid(year: Int, month: Int, day: Int): CalendarDate? {
            if (month !in 1..12 || day < 1) return null
            val date = CalendarDate(year, month, day)
            // 31/02 would roll over into March; a real date reads back the same
            return date.takeIf { ofEpochDay(it.epochDay) == it }
        }

        private val ISO = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$")
        private val TYPED = Regex("^(\\d{1,2})[/.-](\\d{1,2})[/.-](\\d{4})$")
    }
}

private fun Int.pad() = toString().padStart(2, '0')

/** "09:52": the time of [instant] in Portugal (mainland). */
fun timeInPortugal(instant: Instant): String {
    val utcDay = instant.epochSeconds.floorDiv(86_400L)
    val offsetHours = if (isPortugueseSummerTime(instant.epochSeconds, civilFromDays(utcDay).first)) 1 else 0
    val secondsOfDay = (instant.epochSeconds + offsetHours * 3_600L).mod(86_400L).toInt()
    return "${(secondsOfDay / 3_600).pad()}:${(secondsOfDay / 60 % 60).pad()}"
}

// Portugal is UTC+0 in winter and UTC+1 in summer (last Sunday of March to last Sunday of October)
private fun isPortugueseSummerTime(epochSeconds: Long, year: Int): Boolean =
    epochSeconds in lastSundayAtOneUtc(year, 3) until lastSundayAtOneUtc(year, 10)

/** 01:00 UTC on the last Sunday of [month], when Portugal changes the clock. */
private fun lastSundayAtOneUtc(year: Int, month: Int): Long {
    val lastDay = daysFromCivil(year, month + 1, 1) - 1
    // 1970-01-01 was a Thursday; Sunday is 3 days later
    val dayOfWeek = (lastDay - 3).mod(7L)
    return (lastDay - dayOfWeek) * 86_400L + 3_600L
}

// Howard Hinnant's civil calendar algorithms, for dates without a date library
private fun civilFromDays(days: Long): Triple<Int, Int, Int> {
    val z = days + 719_468
    val era = z.floorDiv(146_097L)
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
    val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
    val y = (yoe + era * 400 + if (m <= 2) 1 else 0).toInt()
    return Triple(y, m, d)
}

private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
    val (y, m) = if (month > 12) (year + 1) to (month - 12) else year to month
    val yy = (if (m <= 2) y - 1 else y).toLong()
    val era = yy.floorDiv(400L)
    val yoe = yy - era * 400
    val mp = (m + 9) % 12
    val doy = (153 * mp + 2) / 5 + day - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146_097 + doe - 719_468
}

/** A month of a year, as the server sends it ("2026-11"). */
data class CalendarMonth(val year: Int, val month: Int) : Comparable<CalendarMonth> {
    init {
        require(month in 1..12) { "Month must be 1 to 12, was $month" }
    }

    fun plus(months: Int): CalendarMonth {
        val index = year * 12 + (month - 1) + months
        return CalendarMonth(index.floorDiv(12), index.mod(12) + 1)
    }

    /** Whole months from [other] to this one. */
    fun monthsSince(other: CalendarMonth): Int = (year * 12 + month) - (other.year * 12 + other.month)

    override fun compareTo(other: CalendarMonth): Int = monthsSince(other)

    override fun toString(): String = "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}"

    companion object {
        fun of(date: CalendarDate) = CalendarMonth(date.year, date.month)

        /** Reads "2026-11"; null when it is not a month. */
        fun parse(text: String): CalendarMonth? {
            val parts = text.trim().split('-')
            if (parts.size != 2) return null
            val year = parts[0].toIntOrNull() ?: return null
            val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
            return CalendarMonth(year, month)
        }
    }
}
