package com.quare.blitzsplit.core.expenses.domain.model

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

// Why: the day of a bill in the device's time zone, which the group's list groups by and "Quando" names.
object SpentDay {
    fun dateOf(
        epochMillis: Long,
        timeZone: TimeZone,
    ): LocalDate = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone).date

    // Why: the first instant of the day, which every UI formats as that day's date.
    fun startOf(
        date: LocalDate,
        timeZone: TimeZone,
    ): Long = date.atStartOfDayIn(timeZone).toEpochMilliseconds()

    /*
     * Why: a time the clocks skip or repeat that day is read as if they hadn't moved yet, as kotlinx-datetime always
     * did before it asked for the choice: a bill at 02:30 on the night the clocks jump to 03:00 lands at 03:30.
     */
    fun millisOf(
        date: LocalDate,
        time: LocalTime,
        timeZone: TimeZone,
    ): Long = LocalDateTime(date, time)
        .toInstant(
            timeZone = timeZone,
            onTransition = TransitionHandler.USE_OFFSET_BEFORE,
        ).toEpochMilliseconds()

    fun relativeDayOf(
        date: LocalDate,
        nowMillis: Long,
        timeZone: TimeZone,
    ): RelativeDay {
        val today = dateOf(nowMillis, timeZone)
        return when (date) {
            today -> RelativeDay.TODAY
            today.minus(DatePeriod(days = 1)) -> RelativeDay.YESTERDAY
            else -> RelativeDay.OTHER
        }
    }

    // Why: "Hoje" or "Ontem" for the moment a bill was spent, as a bill's own screen and its form name it.
    fun relativeDayOf(
        epochMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone,
    ): RelativeDay = relativeDayOf(
        date = dateOf(epochMillis, timeZone),
        nowMillis = nowMillis,
        timeZone = timeZone,
    )
}

// Why: injected so tests pick the time zone the days are counted in.
fun interface CurrentTimeZone {
    operator fun invoke(): TimeZone
}
