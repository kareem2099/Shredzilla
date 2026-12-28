package com.FreeRave.shredzilla.community

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.ui.glass.GlassDialog
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** What became of a report, so the app never thanks anyone for one that didn't leave the phone. */
internal enum class ReportOutcome(@param:StringRes val message: Int) {
    SENT(R.string.split_report_sent),
    /** No answer from the server: Firestore keeps the report and sends it once the phone is online. */
    QUEUED(R.string.report_queued),
    FAILED(R.string.report_failed)
}

private const val SERVER_WAIT_MS = 8_000L

internal suspend fun reportOutcome(waitMs: Long = SERVER_WAIT_MS, send: suspend () -> Unit): ReportOutcome = try {
    if (withTimeoutOrNull(waitMs) { send() } == null) ReportOutcome.QUEUED else ReportOutcome.SENT
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    ReportOutcome.FAILED
}

/** Google Play UGC compliance: puts shared content in the review queue. */
private suspend fun sendReport(uid: String, targetType: String, targetId: String, reason: String): ReportOutcome = reportOutcome {
    Firebase.firestore.collection("contentReports").add(
        mapOf(
            "reporterUid" to uid,
            "targetType" to targetType,
            "targetId" to targetId,
            "reason" to reason,
            "createdAt" to Timestamp.now()
        )
    ).await()
}

/** Why an exercise is reported; [stored] is what the reviewer reads. */
private enum class ExerciseReportReason(val stored: String, @param:StringRes val label: Int) {
    OFFENSIVE("Offensive or spam", R.string.report_reason_offensive),
    WRONG("Wrong name or muscle", R.string.report_reason_wrong),
    DUPLICATE("Same as another exercise", R.string.report_reason_duplicate)
}

@Composable
fun ReportSplitDialog(uid: String, code: String, onDismiss: () -> Unit) = ReportDialog(
    title = AppText.text(R.string.split_report_dialog_title),
    message = AppText.text(R.string.split_report_dialog_body),
    send = { sendReport(uid, "split", code, "User reported split from in-app preview") },
    onDismiss = onDismiss
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportExerciseDialog(uid: String, exercise: CommunityExercise, onDismiss: () -> Unit) {
    var reason by remember(exercise.id) { mutableStateOf(ExerciseReportReason.OFFENSIVE) }
    ReportDialog(
        title = AppText.text(R.string.report_exercise_title, catalogText(exercise.name)),
        message = AppText.text(R.string.report_exercise_body),
        send = { sendReport(uid, "exercise", exercise.id, reason.stored) },
        onDismiss = onDismiss
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ExerciseReportReason.entries.forEach { option ->
                GlassFilterChip(text = AppText.text(option.label), selected = reason == option, onClick = { reason = option })
            }
        }
    }
}

@Composable
private fun ReportDialog(
    title: String,
    message: String,
    send: suspend () -> ReportOutcome,
    onDismiss: () -> Unit,
    content: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    GlassDialog(
        title = title,
        message = message,
        confirmText = AppText.text(R.string.report_action),
        icon = rememberVectorPainter(Icons.Filled.Flag),
        confirmLoading = sending,
        content = content,
        onConfirm = {
            if (!sending) {
                sending = true
                scope.launch {
                    val outcome = send()
                    Toast.makeText(context, AppText.text(outcome.message), Toast.LENGTH_LONG).show()
                    sending = false
                    if (outcome != ReportOutcome.FAILED) onDismiss()
                }
            }
        },
        onDismiss = onDismiss
    )
}
