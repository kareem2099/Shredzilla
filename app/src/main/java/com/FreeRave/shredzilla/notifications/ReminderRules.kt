package com.FreeRave.shredzilla.notifications

import com.FreeRave.shredzilla.utils.DeloadPeriod
import com.FreeRave.shredzilla.utils.DeloadReturnMode
import com.FreeRave.shredzilla.utils.WeekStartDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** What the background check knows about the user's training, mirrored from the app (see [ReminderStore]). */
data class TrainingSnapshot(
    /** Date keys ("yyyy-MM-dd") of recent days with at least one working set. */
    val trainingDays: Set<String> = emptySet(),
    val weeklyGoal: Int? = null,
    val weekStartDay: WeekStartDay = WeekStartDay.AUTO,
    /** Week keys (first day of the week) marked as deload weeks (legacy fallback). */
    val deloadWeeks: Set<String> = emptySet(),
    /** Explicit date-range deload periods (startDate..endDate), including scheduled future ones. */
    val deloadPeriods: List<DeloadPeriod> = emptyList(),
    val lastMeasurementMillis: Long? = null,
    val measurementCadenceDays: Int = 7,
    /** The list to suggest next, e.g. the day after the last workout's day of a split. */
    val nextListId: String? = null,
    val nextListName: String? = null,
)

/** The user's notification choices. [reminderDays] null means the inactivity reminder is off. */
data class NotificationChoices(
    val reminderDays: Int? = null,
    val reminderHour: Int = DEFAULT_REMINDER_HOUR,
    val weeklyGoal: Boolean = true,
    val measurements: Boolean = true,
    val deloadAlerts: Boolean = true,
    val proEnding: Boolean = true,
    /** The live notification during a workout, and how it looks. */
    val workoutNotification: Boolean = true,
    val workoutStyle: WorkoutNotificationStyle = WorkoutNotificationStyle.DETAILED,
) {
    companion object {
        const val DEFAULT_REMINDER_HOUR = 18
        const val DEFAULT_REMINDER_DAYS = 3
    }
}

/** When each kind was last sent, so none of them repeats every day. */
data class SentLog(
    val inactivityDay: String? = null,
    val goalWeek: String? = null,
    val measurementDay: String? = null,
    val deloadStartedDate: String? = null,
    val deloadEndedDate: String? = null,
)

sealed interface Reminder {
    data class Inactive(val daysSince: Int, val nextListId: String?, val nextListName: String?) : Reminder
    data class GoalAtRisk(val missing: Int, val daysLeft: Int) : Reminder
    data class MeasurementDue(val daysSince: Int) : Reminder
    data class DeloadStarted(val startDate: String, val loadPercent: Int, val startedToday: Boolean = true, val endDate: String = com.FreeRave.shredzilla.utils.shiftDateKey(startDate, 6) ?: startDate) : Reminder
    data class DeloadEnded(val endDate: String, val returnMode: DeloadReturnMode) : Reminder
}

/**
 * Decides the day's reminders. Kept free of Android so it can be unit tested; [firstDayOfWeek]
 * follows the device locale like the rest of the app.
 */
object ReminderRules {
    private const val DAY_STARTS = 8
    private const val LAST_LOUD_HOUR = 22

    /** Night, when nothing should make a sound. Someone who chose an earlier reminder hour is up by then. */
    fun isQuiet(hour: Int, chosenHour: Int = DAY_STARTS): Boolean = hour !in minOf(DAY_STARTS, chosenHour)..LAST_LOUD_HOUR

    /**
     * When the next daily check belongs: always at the chosen [hour], never "24 hours after the last
     * one", which gets later with every delay. A check the system hasn't run yet today, though it was
     * [promised] for an hour that has passed, comes in a few minutes instead of being lost.
     */
    fun nextCheck(now: LocalDateTime, hour: Int, lastCheck: LocalDate?, promised: Boolean): LocalDateTime {
        val today = now.toLocalDate()
        val atHour = today.atTime(hour, 0)
        return when {
            atHour.isAfter(now) -> atHour
            promised && lastCheck != null && lastCheck < today && !isQuiet(now.hour, hour) -> now.plusMinutes(OVERDUE_CHECK_MINUTES)
            else -> atHour.plusDays(1)
        }
    }

    fun dueToday(
        snapshot: TrainingSnapshot,
        choices: NotificationChoices,
        sent: SentLog,
        today: LocalDate,
        firstDayOfWeek: DayOfWeek = snapshot.weekStartDay.resolveJavaDayOfWeek(),
    ): List<Reminder> = listOfNotNull(
        inactivity(snapshot, choices, sent, today),
        goalAtRisk(snapshot, choices, sent, today, firstDayOfWeek),
        measurementDue(snapshot, choices, sent, today),
        deloadStarted(snapshot, choices, sent, today),
        deloadEnded(snapshot, choices, sent, today),
    )

    /** After N days without training, then again every N days while the break lasts. */
    fun inactivity(snapshot: TrainingSnapshot, choices: NotificationChoices, sent: SentLog, today: LocalDate): Reminder.Inactive? {
        val every = choices.reminderDays ?: return null
        val lastDay = snapshot.trainingDays.mapNotNull(::parse).maxOrNull() ?: return null
        val daysSince = days(lastDay, today)
        if (daysSince < every) return null
        val lastSent = sent.inactivityDay?.let(::parse)
        if (lastSent != null && lastSent >= lastDay && days(lastSent, today) < every) return null
        return Reminder.Inactive(daysSince.toInt(), snapshot.nextListId, snapshot.nextListName)
    }

    /**
     * Once a week, on the day the goal needs a workout every remaining day. Not when today already
     * has a workout, in a deload week, or when the goal can't be reached any more.
     */
    fun goalAtRisk(
        snapshot: TrainingSnapshot,
        choices: NotificationChoices,
        sent: SentLog,
        today: LocalDate,
        firstDayOfWeek: DayOfWeek,
    ): Reminder.GoalAtRisk? {
        if (!choices.weeklyGoal) return null
        val goal = snapshot.weeklyGoal ?: return null
        val weekStart = today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        val weekEndExclusive = weekStart.plusDays(7)
        val weekKey = weekStart.toString()
        val todayKey = today.toString()
        val weekProtectedByDeload = snapshot.deloadPeriods.any { p ->
            if (p.contains(todayKey)) return@any true
            val start = parse(p.startDate)
            val end = parse(p.endDate)
            (start != null && start >= weekStart && start < weekEndExclusive) ||
                (end != null && end >= weekStart && end < weekEndExclusive)
        }
        if (weekProtectedByDeload) return null
        if (weekKey in snapshot.deloadWeeks || sent.goalWeek == weekKey) return null
        if (todayKey in snapshot.trainingDays) return null
        val done = snapshot.trainingDays.mapNotNull(::parse).count { it >= weekStart && it < weekStart.plusDays(7) }
        val missing = goal - done
        val daysLeft = (7 - days(weekStart, today)).toInt() // today included
        return if (missing in 1..daysLeft && missing == daysLeft) Reminder.GoalAtRisk(missing, daysLeft) else null
    }

    /** When the chosen weekly or monthly rhythm has passed since the last measurement; once per rhythm. */
    fun measurementDue(snapshot: TrainingSnapshot, choices: NotificationChoices, sent: SentLog, today: LocalDate): Reminder.MeasurementDue? {
        if (!choices.measurements) return null
        val last = snapshot.lastMeasurementMillis?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
            ?: return null
        val daysSince = days(last, today)
        if (daysSince < snapshot.measurementCadenceDays) return null
        val lastSent = sent.measurementDay?.let(::parse)
        if (lastSent != null && lastSent >= last && days(lastSent, today) < snapshot.measurementCadenceDays) return null
        return Reminder.MeasurementDue(daysSince.toInt())
    }

    /**
     * Fires once per active deload period on the first daily check while it's active (so activating
     * a deload after today's check hour still notifies on the next day's check without losing it).
     */
    fun deloadStarted(snapshot: TrainingSnapshot, choices: NotificationChoices, sent: SentLog, today: LocalDate): Reminder.DeloadStarted? {
        if (!choices.deloadAlerts) return null
        val todayKey = today.toString()
        val active = snapshot.deloadPeriods.lastOrNull { it.contains(todayKey) } ?: return null
        if (sent.deloadStartedDate == active.startDate) return null
        return Reminder.DeloadStarted(
            startDate = active.startDate,
            loadPercent = active.loadPercent,
            startedToday = active.startDate == todayKey,
            endDate = active.endDate
        )
    }

    /**
     * Fires once per finished deload period within [DELOAD_END_GRACE_DAYS] days after it ends
     * (tolerating Doze/WorkManager delays), and never while another deload period is active.
     */
    fun deloadEnded(snapshot: TrainingSnapshot, choices: NotificationChoices, sent: SentLog, today: LocalDate): Reminder.DeloadEnded? {
        if (!choices.deloadAlerts) return null
        val todayKey = today.toString()
        if (snapshot.deloadPeriods.any { it.contains(todayKey) }) return null
        val finished = snapshot.deloadPeriods
            .filter { period ->
                val end = parse(period.endDate) ?: return@filter false
                days(end, today) in 1L..DELOAD_END_GRACE_DAYS
            }
            .maxByOrNull { it.endDate }
            ?: return null
        if (sent.deloadEndedDate == finished.endDate) return null
        return Reminder.DeloadEnded(finished.endDate, finished.returnMode)
    }

    private const val DELOAD_END_GRACE_DAYS = 3L
    private const val OVERDUE_CHECK_MINUTES = 5L
    private fun parse(key: String): LocalDate? = runCatching { LocalDate.parse(key) }.getOrNull()
    private fun days(from: LocalDate, to: LocalDate): Long = ChronoUnit.DAYS.between(from, to)
}
