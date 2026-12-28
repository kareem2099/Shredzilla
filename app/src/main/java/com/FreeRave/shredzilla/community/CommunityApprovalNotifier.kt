package com.FreeRave.shredzilla.community

import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.navigation.AppRoutes
import com.FreeRave.shredzilla.notifications.AppNotifications
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassChip
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassIconBadge
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.theme.glass
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import com.google.firebase.messaging.FirebaseMessaging

/**
 * Handles FCM token registration for background approval push notifications and deduplicated
 * local notifications + in-app celebration modals when a user's suggested exercise is approved.
 */
object CommunityApprovalNotifier {
    private const val PREFS_NAME = "community_approval_alerts"
    private const val KEY_NOTIFIED_IDS = "notified_submission_ids"
    private const val KEY_CELEBRATED_IDS = "celebrated_submission_ids"
    private const val TAG = "CommunityApproval"

    /** Saves the current FCM registration token + app language on `users/{uid}` for localized approval pushes. */
    @Suppress("DEPRECATION")
    fun syncFcmTokenAndLocale(context: Context, uid: String, localeTag: String) {
        if (runCatching { FirebaseApp.getApps(context).isEmpty() }.getOrDefault(true)) return
        val lang = localeTag.substringBefore('-').lowercase().ifBlank { "en" }
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                val cleanToken = token?.trim().orEmpty()
                if (cleanToken.isNotBlank()) {
                    Firebase.firestore.collection("users").document(uid)
                        .set(mapOf("fcmToken" to cleanToken, "appLocale" to lang), SetOptions.merge())
                }
            }.addOnFailureListener { e ->
                Log.d(TAG, "FCM token fetch skipped: ${e.message}")
            }
        }
    }

    /** Called by `MyFirebaseMessagingService.onNewToken` when FCM rotates the device token. */
    fun saveFcmToken(uid: String, token: String) {
        val clean = token.trim()
        if (clean.isBlank()) return
        runCatching {
            Firebase.firestore.collection("users").document(uid)
                .set(mapOf("fcmToken" to clean), SetOptions.merge())
        }
    }

    /** Returns true the first time [submissionId] triggers an OS notification; false thereafter. */
    fun markNotificationShown(context: Context, submissionId: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val seen = prefs.getStringSet(KEY_NOTIFIED_IDS, emptySet()).orEmpty()
        if (submissionId in seen) return false
        prefs.edit().putStringSet(KEY_NOTIFIED_IDS, seen + submissionId).apply()
        return true
    }

    /** Returns true the first time [submissionId] triggers the in-app celebration dialog; false thereafter. */
    fun markCelebrationShown(context: Context, submissionId: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val seen = prefs.getStringSet(KEY_CELEBRATED_IDS, emptySet()).orEmpty()
        if (submissionId in seen) return false
        prefs.edit().putStringSet(KEY_CELEBRATED_IDS, seen + submissionId).apply()
        return true
    }

    /** Fires a high-priority Android notification thanking the contributor if not already notified. */
    fun notifyApprovedExercise(context: Context, submission: ExerciseSubmissionSummary) {
        if (!markNotificationShown(context, submission.id)) return
        val title = AppText.text(R.string.community_approved_notif_title)
        val body = AppText.text(R.string.community_approved_notif_body, submission.name)
        AppNotifications.show(
            context = context,
            kind = AppNotifications.Kind.COMMUNITY,
            title = title,
            text = body,
            route = "${AppRoutes.EXERCISE_LIST_SCREEN}?tab=community"
        )
    }
}

/**
 * Celebratory in-app modal shown once when a user's suggested exercise is approved, thanking them
 * and highlighting their Contributor badge + 6 free Pro hours gift.
 */
@Composable
fun ExerciseApprovedCelebrationDialog(
    submission: ExerciseSubmissionSummary,
    onViewCommunity: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = MaterialTheme.glass
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clip(GlassDefaults.CardShape)
                .background(
                    Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom))
                ),
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            GlassIconBadge(
                painter = rememberVectorPainter(Icons.Filled.EmojiEvents),
                size = 64.dp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Text(
                text = AppText.text(R.string.community_approved_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = palette.content,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = AppText.text(R.string.community_approved_dialog_body, submission.name),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.contentMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                GlassChip(
                    text = AppText.text(R.string.community_approved_gift_pill),
                    highlighted = true
                )
            }
            GlassPrimaryButton(
                text = AppText.text(R.string.community_approved_view_cta),
                onClick = onViewCommunity
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = AppText.text(R.string.community_approved_dismiss_cta),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.contentMuted
                )
            }
        }
    }
}
