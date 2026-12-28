package com.FreeRave.shredzilla.notifications

import com.FreeRave.shredzilla.localization.AppText

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.FreeRave.shredzilla.MainActivity
import com.FreeRave.shredzilla.R

/**
 * Reminder notifications, one Android channel per kind so each can be silenced on its own in
 * the system settings too. The rest timer keeps its own channels in NotificationUtils.
 */
object AppNotifications {
    /** Intent extra with an app route to open, read by MainActivity. */
    const val EXTRA_OPEN_ROUTE = "openRoute"
    private const val BRAND_COLOR = 0xFF7C4DFF.toInt()

    enum class Kind(
        val channelId: String,
        private val channelNameResource: Int,
        private val descriptionResource: Int,
        val notificationId: Int,
        val importance: Int = NotificationManager.IMPORTANCE_DEFAULT
    ) {
        INACTIVE("workout_reminders", R.string.text_workout_reminders, R.string.text_a_nudge_after_the_days_without_training_you_chose, 201),
        WEEKLY_GOAL("weekly_goal", R.string.text_weekly_goal, R.string.text_when_your_weekly_goal_needs_a_workout_every_day_that_s_left, 202),
        MEASUREMENTS("measurements", R.string.text_body_measurements, R.string.text_when_it_s_time_to_measure_again_weekly_or_monthly, 203),
        PRO_TIME("pro_time", R.string.text_pro_time, R.string.text_shortly_before_your_pro_hours_from_ads_run_out, 204),
        DELOAD("deload_alerts", R.string.deload_notif_channel_name, R.string.deload_notif_channel_desc, 205),
        COMMUNITY("community_rewards", R.string.community_notif_channel_name, R.string.community_notif_channel_desc, 206, NotificationManager.IMPORTANCE_HIGH);

        val channelName: String get() = AppText.text(channelNameResource)
        val description: String get() = AppText.text(descriptionResource)
    }

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        Kind.entries.forEach { kind ->
            manager.createNotificationChannel(
                NotificationChannel(kind.channelId, kind.channelName, kind.importance).apply {
                    description = kind.description
                }
            )
        }
    }

    fun enabled(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun show(context: Context, kind: Kind, title: String, text: String, route: String?, silent: Boolean = false): Boolean {
        createChannels(context)
        if (!enabled(context)) return false
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply { route?.let { putExtra(EXTRA_OPEN_ROUTE, it) } }
        val pending = PendingIntent.getActivity(
            context, kind.notificationId, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(context, kind.channelId)
            .setSmallIcon(R.drawable.ic_dumbbell)
            .setColor(BRAND_COLOR)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setSilent(silent)
            .setContentIntent(pending)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(kind.notificationId, notification)
            true
        } catch (e: SecurityException) {
            Log.w("AppNotifications", "Notification permission missing", e)
            false
        }
    }
}
