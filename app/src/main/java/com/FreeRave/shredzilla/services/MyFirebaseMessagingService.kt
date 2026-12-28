package com.FreeRave.shredzilla.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.FreeRave.shredzilla.MainActivity // Assuming MainActivity is your entry point
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.community.CommunityApprovalNotifier
import com.FreeRave.shredzilla.navigation.AppRoutes
import com.FreeRave.shredzilla.notifications.AppNotifications
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class MyFirebaseMessagingService : FirebaseMessagingService() {

    private val TAG = "MyFirebaseMsgService"

    @Suppress("DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull() ?: return
        ActiveDevice.savePushToken(applicationContext, uid, token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        Log.d(TAG, "From: ${remoteMessage.from}")

        val data = remoteMessage.data
        if (data["type"] == "exercise_approved") {
            val submissionId = data["submissionId"].orEmpty()
            val title = remoteMessage.notification?.title
                ?: com.FreeRave.shredzilla.localization.AppText.text(R.string.community_approved_notif_title)
            val exerciseName = data["exerciseName"].orEmpty()
            val body = remoteMessage.notification?.body
                ?: com.FreeRave.shredzilla.localization.AppText.text(R.string.community_approved_notif_body, exerciseName)
            val route = data["openRoute"]?.takeIf { it.isNotBlank() }
                ?: "${AppRoutes.EXERCISE_LIST_SCREEN}?tab=community"
            if (submissionId.isBlank() || CommunityApprovalNotifier.markNotificationShown(applicationContext, submissionId)) {
                AppNotifications.show(applicationContext, AppNotifications.Kind.COMMUNITY, title, body, route)
            }
            return
        }

        if (data["type"] == "exercise_note") {
            val alreadyShown = data["noteKey"]?.takeIf { it.isNotBlank() }
                ?.let { !CommunityApprovalNotifier.markNotificationShown(applicationContext, it) } ?: false
            val body = remoteMessage.notification?.body
            if (!alreadyShown && !body.isNullOrBlank()) {
                val title = remoteMessage.notification?.title
                    ?: com.FreeRave.shredzilla.localization.AppText.text(R.string.community_reviewed_title)
                AppNotifications.show(
                    applicationContext, AppNotifications.Kind.COMMUNITY, title, body,
                    data["openRoute"]?.takeIf { it.isNotBlank() } ?: "${AppRoutes.EXERCISE_LIST_SCREEN}?tab=community"
                )
            }
            return
        }

        // Check if message contains a notification payload.
        remoteMessage.notification?.let {
            Log.d(TAG, "Message Notification Body: ${it.body}")
            sendNotification(it.title, it.body)
        }
    }

    private fun sendNotification(messageTitle: String?, messageBody: String?) {
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_ONE_SHOT
        }
        val pendingIntent = PendingIntent.getActivity(this, 0 /* Request code */, intent, pendingIntentFlags)

        val channelId = getString(R.string.default_notification_channel_id)
        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notificationBuilder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_dumbbell)
            .setColor(getColor(R.color.notification_accent))
            .setContentTitle(messageTitle ?: getString(R.string.app_name))
            .setContentText(messageBody)
            .setAutoCancel(true)
            .setSound(defaultSoundUri)
            .setContentIntent(pendingIntent)

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Since android Oreo notification channel is needed.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId,
                com.FreeRave.shredzilla.localization.AppText.text(R.string.text_notifications),
                NotificationManager.IMPORTANCE_DEFAULT)
            notificationManager.createNotificationChannel(channel)
        }

        notificationManager.notify(0 /* ID of notification */, notificationBuilder.build())
    }
}
