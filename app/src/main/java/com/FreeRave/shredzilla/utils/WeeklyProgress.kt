package com.FreeRave.shredzilla.utils

import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Hard training weeks in a row after which a deload week is suggested. */
const val DELOAD_EVERY_WEEKS = 6

/** How far back the streak can see: the loaded history covers about 90 days. */
private const val MAX_WEEKS_BACK = 12

/**
 * Which day starts the user's training week for weekly goals, streaks, calendar, stats, and reminders.
 * [AUTO] follows the device locale's default first day of week.
 */
enum class WeekStartDay(
    val storedValue: String,
    val calendarDay: Int?,
    val javaDayOfWeek: DayOfWeek?
) {
    AUTO("auto", null, null),
    SATURDAY("saturday", Calendar.SATURDAY, DayOfWeek.SATURDAY),
    SUNDAY("sunday", Calendar.SUNDAY, DayOfWeek.SUNDAY),
    MONDAY("monday", Calendar.MONDAY, DayOfWeek.MONDAY);

    fun resolveCalendarDay(): Int = calendarDay ?: Calendar.getInstance().firstDayOfWeek

    fun resolveJavaDayOfWeek(): DayOfWeek =
        javaDayOfWeek ?: WeekFields.of(Locale.getDefault()).firstDayOfWeek

    companion object {
        fun fromStored(value: String?): WeekStartDay =
            entries.firstOrNull { it.storedValue.equals(value, ignoreCase = true) } ?: AUTO
    }
}

/** Midnight of the first day of the week containing [millis], using [firstDayOfWeek] (defaults to device locale). */
fun weekStartOf(
    millis: Long,
    firstDayOfWeek: Int = Calendar.getInstance().firstDayOfWeek
): Long = Calendar.getInstance().apply {
    this.firstDayOfWeek = firstDayOfWeek
    timeInMillis = startOfDay(Date(millis))
    while (get(Calendar.DAY_OF_WEEK) != firstDayOfWeek) add(Calendar.DAY_OF_MONTH, -1)
}.timeInMillis

/** Week id stored for deload weeks: the date key of its first day. */
fun weekKeyOf(
    millis: Long,
    firstDayOfWeek: Int = Calendar.getInstance().firstDayOfWeek
): String = dateKeyOf(weekStartOf(millis, firstDayOfWeek))

data class WeeklyProgress(
    val thisWeekKey: String,
    val workoutsThisWeek: Int,
    val goal: Int?,
    /** Weeks in a row that met the goal; deload weeks pause it without breaking it. */
    val streakWeeks: Int,
    /** Full training weeks in a row before this one, since the last deload or week off. */
    val weeksSinceDeload: Int,
    val isDeloadWeek: Boolean,
    /** Hard weeks before suggesting a deload; 0 means manual-only. */
    val deloadCycleWeeks: Int = DELOAD_EVERY_WEEKS
) {
    val deloadDue: Boolean
        get() = !isDeloadWeek && deloadCycleWeeks > 0 && weeksSinceDeload >= deloadCycleWeeks
}

/**
 * [trainingDayKeys] are the day keys ("yyyy-MM-dd") with at least one working set. Without a
 * [goal], any week with a workout counts towards the streak.
 */
fun weeklyProgress(
    trainingDayKeys: Set<String>,
    goal: Int?,
    deloadWeeks: Set<String>,
    now: Long = System.currentTimeMillis(),
    deloadCycleWeeks: Int = DELOAD_EVERY_WEEKS,
    deloadPeriods: List<DeloadPeriod> = emptyList(),
    firstDayOfWeek: Int = Calendar.getInstance().firstDayOfWeek
): WeeklyProgress {
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val workoutsPerWeek = trainingDayKeys
        .mapNotNull { key -> parser.parse(key)?.time?.let { weekKeyOf(it, firstDayOfWeek) } }
        .groupingBy { it }.eachCount()
    val weekKeys = (0..MAX_WEEKS_BACK).map { weeksAgo ->
        weekKeyOf(
            Calendar.getInstance().apply { timeInMillis = now; add(Calendar.WEEK_OF_YEAR, -weeksAgo) }.timeInMillis,
            firstDayOfWeek
        )
    }
    val thisWeek = weekKeys.first()
    val todayKey = dateKeyOf(now)
    val needed = goal ?: 1
    // A "hard" training week requires at least 2 sessions (or hitting a 1-day goal), so a single
    // stray light set doesn't inflate the consecutive hard-weeks deload counter.
    val hardWeekThreshold = if (goal != null) minOf(needed, 2) else 2

    fun isWeekDeload(weekKey: String): Boolean {
        if (deloadWeeks.any { legacyDeloadWeekKey(it, firstDayOfWeek) == weekKey }) return true
        return deloadPeriods.any { p ->
            weekKeyForDayKey(p.startDate, firstDayOfWeek) == weekKey ||
                weekKeyForDayKey(p.endDate, firstDayOfWeek) == weekKey
        }
    }

    // The current week is still in progress: it adds to the streak once met, but never breaks it
    var streak = if ((workoutsPerWeek[thisWeek] ?: 0) >= needed) 1 else 0
    for (week in weekKeys.drop(1)) {
        when {
            (workoutsPerWeek[week] ?: 0) >= needed -> streak++
            isWeekDeload(week) -> continue
            else -> break
        }
    }
    // A deload or a light/off week resets the hard-weeks count
    val weeksSinceDeload = weekKeys.drop(1)
        .takeWhile { week -> !isWeekDeload(week) && (workoutsPerWeek[week] ?: 0) >= hardWeekThreshold }
        .size

    return WeeklyProgress(
        thisWeekKey = thisWeek,
        workoutsThisWeek = workoutsPerWeek[thisWeek] ?: 0,
        goal = goal,
        streakWeeks = streak,
        weeksSinceDeload = weeksSinceDeload,
        isDeloadWeek = isDeloadDate(todayKey, deloadPeriods, deloadWeeks),
        deloadCycleWeeks = deloadCycleWeeks
    )
}
