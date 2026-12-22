package com.quare.blitzsplit.core.expenses.domain

import com.quare.blitzsplit.core.expenses.domain.model.SpentDay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZoneContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

// Why: only the jvm target has a time zone database in tests, and a fixed offset never moves its clocks.
class SpentDayClockChangeTest {
    private val newYork = TimeZoneContext.System.get("America/New_York")

    @Test
    fun `GIVEN a time the clocks skip WHEN reading its moment THEN reads it as if they had not moved yet`() {
        // Given
        val date = LocalDate(
            year = 2026,
            month = 3,
            day = 8,
        )
        val time = LocalTime(
            hour = 2,
            minute = 30,
        )

        // When
        val millis = SpentDay.millisOf(
            date = date,
            time = time,
            timeZone = newYork,
        )

        // Then
        assertEquals(Instant.parse("2026-03-08T07:30:00Z").toEpochMilliseconds(), millis)
    }

    @Test
    fun `GIVEN a time the clocks repeat WHEN reading its moment THEN reads the first of the two`() {
        // Given
        val date = LocalDate(
            year = 2026,
            month = 11,
            day = 1,
        )
        val time = LocalTime(
            hour = 1,
            minute = 30,
        )

        // When
        val millis = SpentDay.millisOf(
            date = date,
            time = time,
            timeZone = newYork,
        )

        // Then
        assertEquals(Instant.parse("2026-11-01T05:30:00Z").toEpochMilliseconds(), millis)
    }
}
