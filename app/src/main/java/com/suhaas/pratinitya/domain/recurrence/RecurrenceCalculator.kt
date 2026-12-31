package com.suhaas.pratinitya.domain.recurrence

import com.suhaas.pratinitya.domain.model.RecurrenceFrequency
import com.suhaas.pratinitya.domain.model.RecurrenceMode
import com.suhaas.pratinitya.domain.model.RecurrenceRule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

object RecurrenceCalculator {

    /**
     * Computes the next scheduled [LocalDate] for [rule], or `null` if non-recurring
     * or past [RecurrenceRule.endDateEpochDay].
     */
    fun nextOccurrenceDate(
        rule: RecurrenceRule,
        scheduledDate: LocalDate?,
        completionDate: LocalDate,
        weekStartDay: DayOfWeek = DayOfWeek.MONDAY
    ): LocalDate? {
        if (!rule.isRecurring) return null
        val frequency = rule.frequency ?: return null
        val interval = rule.interval.coerceAtLeast(1).toLong()

        val nextDate = when (rule.mode) {
            RecurrenceMode.NONE -> return null
            RecurrenceMode.AFTER_COMPLETION -> addFrequency(
                base = completionDate,
                frequency = frequency,
                interval = interval,
                daysOfWeek = emptySet(),
                dayOfMonth = null,
                weekStartDay = weekStartDay
            )
            RecurrenceMode.FIXED_SCHEDULE -> {
                val anchor = scheduledDate ?: completionDate
                val pinnedDayOfMonth = when (frequency) {
                    RecurrenceFrequency.MONTHLY, RecurrenceFrequency.YEARLY ->
                        rule.dayOfMonth ?: anchor.dayOfMonth
                    else -> rule.dayOfMonth
                }
                var candidate = addFrequency(
                    base = anchor,
                    frequency = frequency,
                    interval = interval,
                    daysOfWeek = rule.daysOfWeek,
                    dayOfMonth = pinnedDayOfMonth,
                    weekStartDay = weekStartDay
                )
                // If an overdue fixed-schedule task is completed late (e.g., yesterday's daily
                // task checked off this morning), catch up to the earliest occurrence on or after
                // completionDate so today's occurrence is never skipped.
                while (candidate.isBefore(completionDate)) {
                    candidate = addFrequency(
                        base = candidate,
                        frequency = frequency,
                        interval = interval,
                        daysOfWeek = rule.daysOfWeek,
                        dayOfMonth = pinnedDayOfMonth,
                        weekStartDay = weekStartDay
                    )
                }
                candidate
            }
        }

        val endEpochDay = rule.endDateEpochDay
        if (endEpochDay != null && nextDate.toEpochDay() > endEpochDay) {
            return null
        }
        return nextDate
    }

    private fun addFrequency(
        base: LocalDate,
        frequency: RecurrenceFrequency,
        interval: Long,
        daysOfWeek: Set<DayOfWeek>,
        dayOfMonth: Int?,
        weekStartDay: DayOfWeek
    ): LocalDate = when (frequency) {
        RecurrenceFrequency.DAILY -> base.plusDays(interval)
        RecurrenceFrequency.WEEKLY -> nextWeeklyDate(base, interval, daysOfWeek, weekStartDay)
        RecurrenceFrequency.MONTHLY -> {
            val targetMonth = base.plusMonths(interval)
            val desiredDay = (dayOfMonth ?: base.dayOfMonth).coerceIn(1, targetMonth.lengthOfMonth())
            targetMonth.withDayOfMonth(desiredDay)
        }
        RecurrenceFrequency.YEARLY -> {
            val targetYear = base.plusYears(interval)
            val desiredDay = (dayOfMonth ?: base.dayOfMonth).coerceIn(1, targetYear.lengthOfMonth())
            targetYear.withDayOfMonth(desiredDay)
        }
    }

    private fun nextWeeklyDate(
        base: LocalDate,
        intervalWeeks: Long,
        daysOfWeek: Set<DayOfWeek>,
        weekStartDay: DayOfWeek
    ): LocalDate {
        if (daysOfWeek.isEmpty()) {
            return base.plusWeeks(intervalWeeks)
        }
        fun offsetInWeek(day: DayOfWeek): Int = (day.value - weekStartDay.value + 7) % 7
        val baseOffset = offsetInWeek(base.dayOfWeek)
        val sortedDays = daysOfWeek.sortedBy { offsetInWeek(it) }
        val laterInSameWeek = sortedDays.firstOrNull { offsetInWeek(it) > baseOffset }
        return if (laterInSameWeek != null) {
            base.with(TemporalAdjusters.next(laterInSameWeek))
        } else {
            val startOfCurrentWeek = base.with(TemporalAdjusters.previousOrSame(weekStartDay))
            val targetWeekStart = startOfCurrentWeek.plusWeeks(intervalWeeks)
            val firstTargetDay = sortedDays.first()
            targetWeekStart.with(TemporalAdjusters.nextOrSame(firstTargetDay))
        }
    }
}
