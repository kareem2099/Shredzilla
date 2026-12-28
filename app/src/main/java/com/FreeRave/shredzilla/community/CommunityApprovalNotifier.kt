package com.FreeRave.shredzilla.community

import android.app.NotificationManager
import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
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
 * Registers this phone for the server's pushes about a suggested exercise, and makes sure each piece
 * of news is told once: as a notification while the app is away, or as a dialog when it's open.
 */
object CommunityApprovalNotifier {
    private const val PREFS_NAME = "community_approval_alerts"
    private const val KEY_NOTIFIED_IDS = "notified_submission_ids"
    private const val KEY_CELEBRATED_IDS = "celebrated_submission_ids"
    private const val TAG = "CommunityApproval"
    private const val NEWS_AGE_MS = 30L * 24 * 60 * 60 * 1000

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

    /**
     * What to tell the contributor now: an approval, or a note, they haven't been shown yet. Marks it
     * as shown. Older news stays quiet, so a new phone doesn't replay every approval ever.
     */
    fun takeNews(context: Context, submissions: List<ExerciseSubmissionSummary>, now: Long = System.currentTimeMillis()): ExerciseSubmissionSummary? =
        submissions.firstOrNull { sub ->
            if (sub.status == "pending" || (sub.newsAtMillis > 0L && now - sub.newsAtMillis > NEWS_AGE_MS)) return@firstOrNull false
            val newApproval = sub.status == "approved" && markCelebrationShown(context, sub.id)
            val newNote = sub.note.isNotBlank() && markCelebrationShown(context, sub.noteKey)
            newApproval || newNote
        }

    /**
     * The dialog is telling them right now: takes the same news out of the notification shade, and keeps
     * a push that is still on its way from repeating it.
     */
    fun newsSeen(context: Context, submission: ExerciseSubmissionSummary) {
        if (submission.status == "approved") markNotificationShown(context, submission.id)
        if (submission.note.isNotBlank()) markNotificationShown(context, submission.noteKey)
        runCatching {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.activeNotifications
                .filter { it.notification.channelId == AppNotifications.Kind.COMMUNITY.channelId }
                .forEach { manager.cancel(it.tag, it.id) }
        }
    }
}

/** What the reviewer changed and wrote, under a suggestion: the new name and their note, if any. */
@Composable
fun SubmissionRemarks(submission: ExerciseSubmissionSummary, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.glass
    submission.renamedFrom?.let { typed ->
        Text(
            text = AppText.text(R.string.community_renamed, typed, submission.name),
            style = MaterialTheme.typography.bodySmall,
            color = palette.contentMuted,
            modifier = modifier.fillMaxWidth()
        )
    }
    if (submission.note.isNotBlank()) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.accent.copy(alpha = 0.12f))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                Text(
                    text = AppText.text(R.string.community_note_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent
                )
            }
            // Their own words, in whatever language they were written: each keeps its own direction
            Text(
                text = submission.note,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                color = palette.content,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Shown once when a suggestion is reviewed. Approved: thanks them and shows their Contributor badge
 * and 6 free Pro hours. Not added, or a note sent later: says so kindly, with the reviewer's note.
 */
@Composable
fun ExerciseApprovedCelebrationDialog(
    submission: ExerciseSubmissionSummary,
    onViewCommunity: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = MaterialTheme.glass
    val context = LocalContext.current
    LaunchedEffect(submission.id, submission.noteKey) { CommunityApprovalNotifier.newsSeen(context, submission) }
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clip(GlassDefaults.CardShape)
                .background(
                    Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom))
                )
                .verticalScroll(rememberScrollState()), // a long note on a small phone
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val approved = submission.status == "approved"
            GlassIconBadge(
                painter = rememberVectorPainter(if (approved) Icons.Filled.EmojiEvents else Icons.AutoMirrored.Filled.Chat),
                size = 64.dp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Text(
                text = AppText.text(if (approved) R.string.community_approved_dialog_title else R.string.community_reviewed_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = palette.content,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = AppText.text(
                    if (approved) R.string.community_approved_dialog_body else R.string.community_reviewed_body,
                    submission.name
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.contentMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (approved) Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                GlassChip(
                    text = AppText.text(R.string.community_approved_gift_pill),
                    highlighted = true
                )
            }
            SubmissionRemarks(submission)
            GlassPrimaryButton(
                text = AppText.text(R.string.community_approved_view_cta),
                onClick = onViewCommunity
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = AppText.text(if (approved) R.string.community_approved_dismiss_cta else R.string.text_ok),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.contentMuted
                )
            }
        }
    }
}
