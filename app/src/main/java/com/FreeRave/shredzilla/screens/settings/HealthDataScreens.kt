package com.FreeRave.shredzilla.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.services.HealthAccess
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassDialog
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.glass.GlassSubpageScaffold
import com.FreeRave.shredzilla.ui.theme.glass

/** Which body-data dialog is open; see [com.FreeRave.shredzilla.services.HealthData]. */
enum class HealthStep { NONE, QUESTION, CONFIRM_DELETE, TOO_YOUNG }

@Composable
fun HealthDataDialogs(
    step: HealthStep,
    busy: Boolean,
    onAllow: () -> Unit,
    onRefuse: () -> Unit,
    onDelete: () -> Unit,
    /** Closed without choosing: nothing is saved or deleted. */
    onDismiss: () -> Unit
) {
    when (step) {
        HealthStep.NONE -> Unit
        HealthStep.QUESTION -> ConsentDialog(
            title = AppText.text(R.string.health_question_title),
            message = AppText.text(R.string.health_question_message),
            yes = AppText.text(R.string.health_question_yes),
            no = AppText.text(R.string.health_question_no),
            onYes = onAllow,
            onNo = onRefuse,
            onDismiss = onDismiss,
            busy = busy
        )
        HealthStep.CONFIRM_DELETE -> GlassDialog(
            title = AppText.text(R.string.health_delete_title),
            message = AppText.text(R.string.health_delete_message),
            confirmText = AppText.text(R.string.health_delete_confirm),
            onConfirm = onDelete,
            onDismiss = onDismiss,
            destructive = true,
            confirmLoading = busy
        )
        HealthStep.TOO_YOUNG -> GlassDialog(
            title = AppText.text(R.string.health_young_title),
            message = AppText.text(R.string.health_young_message),
            confirmText = AppText.text(R.string.health_young_delete),
            onConfirm = onDelete,
            onDismiss = onDismiss,
            dismissText = AppText.text(R.string.text_close),
            destructive = true,
            confirmLoading = busy
        )
    }
}

/** Shows [content] when body data is allowed, or a page saying why it isn't and how to change that. */
@Composable
fun HealthGate(
    /** Null while the account is still loading. */
    access: HealthAccess?,
    title: String,
    onChoose: () -> Unit,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    if (access == HealthAccess.ALLOWED) return content()
    val palette = MaterialTheme.glass
    GlassSubpageScaffold(title = title, onBack = onBack) {
        if (access == null) return@GlassSubpageScaffold
        val young = access == HealthAccess.TOO_YOUNG
        GlassCard(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = palette.accent)
            Text(
                AppText.text(if (young) R.string.health_young_message else R.string.health_locked_message),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.content
            )
            if (!young) GlassPrimaryButton(text = AppText.text(R.string.health_locked_action), onClick = onChoose)
        }
    }
}

/** Stands in for a body-data card on Today until the user allows it. */
@Composable
fun HealthLockedCard(title: String, onClick: () -> Unit) {
    val palette = MaterialTheme.glass
    GlassCard(Modifier.fillMaxWidth().clip(GlassDefaults.CardShape).clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = palette.contentMuted)
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
                Text(AppText.text(R.string.health_locked_message), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
            }
        }
    }
}

/** The same question inside onboarding, between age and the height and weight rulers. */
@Composable
fun HealthQuestionCard(answer: Boolean?, onAnswer: (Boolean) -> Unit) {
    val palette = MaterialTheme.glass
    val links = LocalUriHandler.current
    GlassCard(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            AppText.text(R.string.health_question_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.content
        )
        Text(AppText.text(R.string.health_question_message), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
        TextButton(onClick = { runCatching { links.openUri(privacyUrl()) } }) {
            Text(AppText.text(R.string.text_privacy_policy), color = palette.accent)
        }
        // Nothing is picked for them, and both answers look the same
        GlassFilterChip(AppText.text(R.string.health_question_yes), selected = answer == true, onClick = { onAnswer(true) }, modifier = Modifier.fillMaxWidth())
        GlassFilterChip(AppText.text(R.string.health_question_no), selected = answer == false, onClick = { onAnswer(false) }, modifier = Modifier.fillMaxWidth())
    }
}
