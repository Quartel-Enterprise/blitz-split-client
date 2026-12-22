package com.quare.blitzsplit.core.groups.domain

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.toInstant

/*
 * Why: the epoch millis of a wall clock time in a zone, so the reminder tests read as dates and not as numbers. A time
 * the zone's clocks skip or repeat fails here on purpose, rather than being adjusted as GroupReminder does: a test of a
 * clock change states its moment as an Instant (GroupReminderClockChangeTest), never through this helper.
 */
internal fun millisAt(
    year: Int,
    month: Int,
    day: Int,
    hour: Int = 0,
    minute: Int = 0,
    timeZone: TimeZone = TimeZone.UTC,
): Long = LocalDateTime(
    year = year,
    month = month,
    day = day,
    hour = hour,
    minute = minute,
).toInstant(
    timeZone = timeZone,
    onTransition = TransitionHandler.REJECT_TRANSITIONS,
).toEpochMilliseconds()
