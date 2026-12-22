package com.quare.blitzsplit.core.groups.domain

import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.groups.domain.model.ReminderKind
import kotlinx.datetime.TimeZoneContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

// Why: only the jvm target has a time zone database in tests, and a fixed offset never moves its clocks.
class GroupReminderClockChangeTest {
    private val newYork = TimeZoneContext.System.get("America/New_York")

    @Test
    fun `GIVEN a reminder at a time the clocks skip WHEN finding when it last fired THEN it fired an hour later`() {
        // Given
        val sundayAtHalfPastTwo = GroupReminder.Default.copy(
            kind = ReminderKind.WEEKLY,
            day = 7,
            minute = 150,
        )
        val noonThatSunday = Instant.parse("2026-03-08T16:00:00Z").toEpochMilliseconds()

        // When
        val lastOccurrence = sundayAtHalfPastTwo.findLastOccurrenceAtOrBefore(
            nowMillis = noonThatSunday,
            timeZone = newYork,
        )

        // Then
        assertEquals(Instant.parse("2026-03-08T07:30:00Z").toEpochMilliseconds(), lastOccurrence)
    }
}
