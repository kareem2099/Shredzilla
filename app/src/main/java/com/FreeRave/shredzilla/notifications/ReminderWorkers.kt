package com.FreeRave.shredzilla.notifications

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import android.content.Context
import android.net.Uri
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.FreeRave.shredzilla.navigation.AppRoutes
import com.FreeRave.shredzilla.navigation.BottomNavItem
import com.FreeRave.shredzilla.services.ActiveDevice
import com.FreeRave.shredzilla.supplements.SupplementAlerts
import com.FreeRave.shredzilla.utils.DeloadReturnMode
import com.google.firebase.auth.FirebaseAuth
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit

/** Once a day at the chosen hour: inactivity, weekly goal and measurement reminders. */
class DailyReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val store = ReminderStore(applicationContext)
        store.lastCheckDay = LocalDate.now()
        try {
            when {
                // This phone was replaced but not opened since: what it knows about the training is old
                ActiveDevice.isReplaced(applicationContext, uid) -> {
                    SupplementAlerts.stop(applicationContext, uid)
                    ReminderScheduler.cancelProEnding(applicationContext)
                }
                // A run the system deferred into the night waits for the next day instead of waking anyone
                !ReminderRules.isQuiet(LocalDateTime.now().hour, store.choices().reminderHour) -> postDue(store)
            }
        } finally {
            ReminderScheduler.syncDaily(applicationContext) // back to the chosen hour, however late this one was
        }
        return Result.success()
    }

    private fun postDue(store: ReminderStore) {
        val today = LocalDate.now()
        val snapshot = store.snapshot()
        val firstDayOfWeek = snapshot.weekStartDay.resolveJavaDayOfWeek()
        val weekKey = today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)).toString()
        val isPro = store.ownsLifetime || store.proUntilMillis > System.currentTimeMillis()
        ReminderRules.dueToday(snapshot, store.choices(), store.sent(), today, firstDayOfWeek).forEach { reminder ->
            if (post(applicationContext, reminder, isPro)) {
                store.markSent(reminder, today.toString(), weekKey)
            }
        }
    }

    private fun post(context: Context, reminder: Reminder, isPro: Boolean): Boolean = when (reminder) {
        is Reminder.Inactive -> AppNotifications.show(
            context, AppNotifications.Kind.INACTIVE,
            title = AppText.text(R.string.text_value_days_since_your_last_workout, reminder.daysSince),
            text = reminder.nextListName?.let { AppText.text(R.string.text_next_up_value_tap_to_open_it, com.FreeRave.shredzilla.localization.workoutListText(it)) }
                ?: AppText.text(R.string.text_your_lists_are_ready_when_you_are_even_a_short_session_keeps_the),
            route = reminder.nextListId?.let { id ->
                AppRoutes.EXERCISE_LIST_DETAIL.replace("{listId}", id).replace("{listName}", Uri.encode(reminder.nextListName.orEmpty()))
            } ?: AppRoutes.SETS,
        )
        is Reminder.GoalAtRisk -> AppNotifications.show(
            context, AppNotifications.Kind.WEEKLY_GOAL,
            title = if (reminder.missing == 1) AppText.text(R.string.text_one_workout_left_for_your_weekly_goal) else AppText.text(R.string.text_value_workouts_left_this_week, reminder.missing),
            text = if (reminder.daysLeft == 1) AppText.text(R.string.text_today_is_the_last_day_of_the_week_train_today_to_hit_your_goal)
                else AppText.text(R.string.text_there_are_value_days_left_so_every_one_counts_to_hit_your_goal, reminder.daysLeft),
            route = AppRoutes.SETS,
        )
        is Reminder.MeasurementDue -> AppNotifications.show(
            context, AppNotifications.Kind.MEASUREMENTS,
            title = AppText.text(R.string.text_time_to_measure),
            text = AppText.text(R.string.text_it_s_been_value_days_since_your_last_measurements_same_time_of_da, reminder.daysSince),
            route = AppRoutes.MEASUREMENT_ENTRY.replace("{measurementId}", "new"),
        )
        is Reminder.DeloadStarted -> AppNotifications.show(
            context, AppNotifications.Kind.DELOAD,
            title = if (reminder.startedToday) AppText.text(R.string.deload_notif_started_title) else AppText.text(R.string.deload_notif_active_title),
            text = AppText.text(R.string.deload_notif_started_body, runCatching {
                java.time.LocalDate.parse(reminder.endDate).format(
                    java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(AppText.locale)
                )
            }.getOrDefault(reminder.endDate)),
            route = BottomNavItem.Today.route,
        )
        is Reminder.DeloadEnded -> {
            val effectiveReturn = if (isPro) reminder.returnMode else DeloadReturnMode.MATCH_LAST
            AppNotifications.show(
                context, AppNotifications.Kind.DELOAD,
                title = AppText.text(R.string.deload_notif_ended_title),
                text = when (effectiveReturn) {
                    DeloadReturnMode.MATCH_LAST -> AppText.text(R.string.deload_notif_ended_match)
                    DeloadReturnMode.RAMP_BACK -> AppText.text(R.string.deload_notif_ended_ramp)
                    DeloadReturnMode.PUSH_FORWARD -> AppText.text(R.string.deload_notif_ended_push)
                },
                route = BottomNavItem.Today.route,
            )
        }
    }
}

/** Ten minutes before ad-earned Pro time runs out. */
class ProEndingWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val store = ReminderStore(applicationContext)
        val left = store.proUntilMillis - System.currentTimeMillis()
        // Rescheduled whenever the time changes; this still checks it wasn't extended or bought outright
        if (store.ownsLifetime || !store.choices().proEnding || left <= 0 || left > ReminderScheduler.PRO_WARNING_MS + 60_000) return Result.success()
        AppNotifications.show(
            applicationContext, AppNotifications.Kind.PRO_TIME,
            title = AppText.text(R.string.text_pro_ends_in_value_minutes, TimeUnit.MILLISECONDS.toMinutes(left).coerceAtLeast(1)),
            text = AppText.text(R.string.text_watch_an_ad_for_another_hour_or_keep_pro_for_life),
            route = AppRoutes.PRO,
            silent = ReminderRules.isQuiet(LocalDateTime.now().hour),
        )
        return Result.success()
    }
}

object ReminderScheduler {
    private const val DAILY = "daily_reminders"
    private const val PRO_ENDING = "pro_ending"
    val PRO_WARNING_MS = TimeUnit.MINUTES.toMillis(10)

    /** Schedules (or stops) the next daily check, always at the chosen hour. Safe to call any time, also from the check itself. */
    fun syncDaily(context: Context) {
        val store = ReminderStore(context)
        val choices = store.choices()
        val work = WorkManager.getInstance(context)
        if (choices.reminderDays == null && !choices.weeklyGoal && !choices.measurements && !choices.deloadAlerts) {
            work.cancelUniqueWork(DAILY)
            store.scheduledHour = -1
            return
        }
        val next = ReminderRules.nextCheck(
            now = LocalDateTime.now(),
            hour = choices.reminderHour,
            lastCheck = store.lastCheckDay,
            promised = store.scheduledHour == choices.reminderHour,
        )
        val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
            .setNextScheduleTimeOverride(next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
            .build()
        // UPDATE leaves a check that is running now alone and only sets the time of the next one
        work.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.UPDATE, request)
        store.scheduledHour = choices.reminderHour
    }

    /** Re-times the "Pro ends soon" alert for the current ad time, or cancels it. */
    fun syncProEnding(context: Context) {
        val store = ReminderStore(context)
        val work = WorkManager.getInstance(context)
        val fireIn = store.proUntilMillis - PRO_WARNING_MS - System.currentTimeMillis()
        if (store.ownsLifetime || !store.choices().proEnding || fireIn <= 0) {
            work.cancelUniqueWork(PRO_ENDING)
            return
        }
        work.enqueueUniqueWork(
            PRO_ENDING,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<ProEndingWorker>().setInitialDelay(fireIn, TimeUnit.MILLISECONDS).build()
        )
    }

    fun cancelProEnding(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PRO_ENDING)
    }

    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(DAILY)
        cancelProEnding(context)
    }
}
