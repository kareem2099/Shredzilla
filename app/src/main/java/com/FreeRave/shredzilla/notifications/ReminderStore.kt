package com.FreeRave.shredzilla.notifications

import android.content.Context
import androidx.core.content.edit
import com.FreeRave.shredzilla.utils.DeloadPeriod
import com.FreeRave.shredzilla.utils.DeloadReturnMode
import com.FreeRave.shredzilla.utils.DeloadStyle
import com.FreeRave.shredzilla.utils.WeekStartDay

/**
 * The app's latest training snapshot and notification choices, kept on the device so the
 * background check works without the app open, offline and without reading Firestore.
 */
class ReminderStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    fun saveSnapshot(s: TrainingSnapshot) = prefs.edit {
        putStringSet(K_DAYS, s.trainingDays)
        putInt(K_GOAL, s.weeklyGoal ?: 0)
        putString(K_WEEK_START, s.weekStartDay.storedValue)
        putStringSet(K_DELOAD, s.deloadWeeks)
        putStringSet(K_DELOAD_PERIODS, encodeDeloadPeriods(s.deloadPeriods))
        putLong(K_LAST_MEASURE, s.lastMeasurementMillis ?: 0L)
        putInt(K_CADENCE, s.measurementCadenceDays)
        putString(K_NEXT_ID, s.nextListId)
        putString(K_NEXT_NAME, s.nextListName)
    }

    fun snapshot() = TrainingSnapshot(
        trainingDays = prefs.getStringSet(K_DAYS, emptySet()).orEmpty(),
        weeklyGoal = prefs.getInt(K_GOAL, 0).takeIf { it > 0 },
        weekStartDay = WeekStartDay.fromStored(prefs.getString(K_WEEK_START, null)),
        deloadWeeks = prefs.getStringSet(K_DELOAD, emptySet()).orEmpty(),
        deloadPeriods = decodeDeloadPeriods(prefs.getStringSet(K_DELOAD_PERIODS, emptySet()).orEmpty()),
        lastMeasurementMillis = prefs.getLong(K_LAST_MEASURE, 0L).takeIf { it > 0 },
        measurementCadenceDays = prefs.getInt(K_CADENCE, 7),
        nextListId = prefs.getString(K_NEXT_ID, null),
        nextListName = prefs.getString(K_NEXT_NAME, null),
    )

    fun saveChoices(c: NotificationChoices) = prefs.edit {
        putInt(K_REMINDER_DAYS, c.reminderDays ?: 0)
        putInt(K_HOUR, c.reminderHour)
        putBoolean(K_NOTIFY_GOAL, c.weeklyGoal)
        putBoolean(K_NOTIFY_MEASURE, c.measurements)
        putBoolean(K_NOTIFY_DELOAD, c.deloadAlerts)
        putBoolean(K_NOTIFY_PRO, c.proEnding)
    }

    fun choices() = NotificationChoices(
        reminderDays = prefs.getInt(K_REMINDER_DAYS, 0).takeIf { it > 0 },
        reminderHour = prefs.getInt(K_HOUR, NotificationChoices.DEFAULT_REMINDER_HOUR),
        weeklyGoal = prefs.getBoolean(K_NOTIFY_GOAL, true),
        measurements = prefs.getBoolean(K_NOTIFY_MEASURE, true),
        deloadAlerts = prefs.getBoolean(K_NOTIFY_DELOAD, true),
        proEnding = prefs.getBoolean(K_NOTIFY_PRO, true),
    )

    fun sent() = SentLog(
        inactivityDay = prefs.getString(K_SENT_INACTIVE, null),
        goalWeek = prefs.getString(K_SENT_GOAL, null),
        measurementDay = prefs.getString(K_SENT_MEASURE, null),
        deloadStartedDate = prefs.getString(K_SENT_DELOAD_START, null),
        deloadEndedDate = prefs.getString(K_SENT_DELOAD_END, null),
    )

    fun markSent(reminder: Reminder, todayKey: String, weekKey: String) = prefs.edit {
        when (reminder) {
            is Reminder.Inactive -> putString(K_SENT_INACTIVE, todayKey)
            is Reminder.GoalAtRisk -> putString(K_SENT_GOAL, weekKey)
            is Reminder.MeasurementDue -> putString(K_SENT_MEASURE, todayKey)
            is Reminder.DeloadStarted -> putString(K_SENT_DELOAD_START, reminder.startDate)
            is Reminder.DeloadEnded -> putString(K_SENT_DELOAD_END, reminder.endDate)
        }
    }

    /** Ad-earned Pro end time (0 when none) and lifetime ownership, for the "Pro ends soon" alert. */
    fun saveProTime(untilMillis: Long, ownsLifetime: Boolean) = prefs.edit {
        putLong(K_PRO_UNTIL, untilMillis)
        putBoolean(K_LIFETIME, ownsLifetime)
    }
    val proUntilMillis: Long get() = prefs.getLong(K_PRO_UNTIL, 0L)
    val ownsLifetime: Boolean get() = prefs.getBoolean(K_LIFETIME, false)

    /** Hour the daily check was scheduled for, to reschedule only when it changes. */
    var scheduledHour: Int
        get() = prefs.getInt(K_SCHEDULED_HOUR, -1)
        set(value) = prefs.edit { putInt(K_SCHEDULED_HOUR, value) }

    /** The last day the daily check ran, so one the system is late with isn't dropped. */
    var lastCheckDay: java.time.LocalDate?
        get() = prefs.getString(K_LAST_CHECK, null)?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
        set(value) = prefs.edit { putString(K_LAST_CHECK, value?.toString()) }

    /** Asked once automatically; after that only from the notification settings. */
    var permissionPrompted: Boolean
        get() = prefs.getBoolean(K_PROMPTED, false)
        set(value) = prefs.edit { putBoolean(K_PROMPTED, value) }

    fun clear() = prefs.edit { clear() }

    private companion object {
        const val K_DAYS = "training_days"
        const val K_GOAL = "weekly_goal"
        const val K_WEEK_START = "week_start_day"
        const val K_DELOAD = "deload_weeks"
        const val K_DELOAD_PERIODS = "deload_periods"
        const val K_LAST_MEASURE = "last_measurement"
        const val K_CADENCE = "measurement_cadence"
        const val K_NEXT_ID = "next_list_id"
        const val K_NEXT_NAME = "next_list_name"
        const val K_REMINDER_DAYS = "reminder_days"
        const val K_HOUR = "reminder_hour"
        const val K_NOTIFY_GOAL = "notify_goal"
        const val K_NOTIFY_MEASURE = "notify_measure"
        const val K_NOTIFY_DELOAD = "notify_deload"
        const val K_NOTIFY_PRO = "notify_pro"
        const val K_SENT_INACTIVE = "sent_inactive"
        const val K_SENT_GOAL = "sent_goal"
        const val K_SENT_MEASURE = "sent_measure"
        const val K_SENT_DELOAD_START = "sent_deload_start"
        const val K_SENT_DELOAD_END = "sent_deload_end"
        const val K_PROMPTED = "permission_prompted"
        const val K_PRO_UNTIL = "pro_until"
        const val K_LIFETIME = "owns_lifetime"
        const val K_SCHEDULED_HOUR = "scheduled_hour"
        const val K_LAST_CHECK = "last_check_day"
    }
}

internal fun encodeDeloadPeriods(periods: List<DeloadPeriod>): Set<String> =
    periods.map { "${it.startDate}|${it.endDate}|${it.style.key}|${it.loadPercent}|${it.returnMode.key}" }.toSet()

internal fun decodeDeloadPeriods(encoded: Set<String>): List<DeloadPeriod> =
    encoded.mapNotNull { raw ->
        val parts = raw.split("|")
        if (parts.size >= 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            val style = DeloadStyle.fromStored(parts.getOrNull(2))
            val pct = parts.getOrNull(3)?.toIntOrNull()?.coerceIn(40, 95) ?: style.loadPercent
            val ret = DeloadReturnMode.fromStored(parts.getOrNull(4))
            DeloadPeriod(
                startDate = parts[0],
                endDate = parts[1],
                style = style,
                loadPercent = pct,
                returnMode = ret
            )
        } else null
    }.sortedBy { it.startDate }
