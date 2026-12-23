package com.FreeRave.shredzilla.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.theme.glass

/**
 * A permission question, asked where the law says to ask first. Yes and No look the same on purpose:
 * saying no must be as easy as saying yes.
 */
@Composable
fun ConsentDialog(
    title: String,
    message: String,
    yes: String,
    no: String,
    onYes: () -> Unit,
    onNo: () -> Unit,
    onDismiss: () -> Unit,
    busy: Boolean = false
) {
    val palette = MaterialTheme.glass
    val links = LocalUriHandler.current
    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clip(GlassDefaults.CardShape)
                .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom))),
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                title,
                color = palette.content,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                message,
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            TextButton(
                onClick = { runCatching { links.openUri(privacyUrl()) } },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(AppText.text(R.string.text_privacy_policy), color = palette.accent)
            }
            GlassPrimaryButton(text = yes, onClick = onYes, enabled = !busy)
            GlassPrimaryButton(text = no, onClick = onNo, loading = busy)
        }
    }
}

/** Crash reports and usage stats; see [com.FreeRave.shredzilla.services.Diagnostics]. Closing it counts as no. */
@Composable
fun DiagnosticsQuestion(onAnswer: (share: Boolean) -> Unit) = ConsentDialog(
    title = AppText.text(R.string.diagnostics_question_title),
    message = AppText.text(R.string.diagnostics_question_message),
    yes = AppText.text(R.string.diagnostics_question_yes),
    no = AppText.text(R.string.diagnostics_question_no),
    onYes = { onAnswer(true) },
    onNo = { onAnswer(false) },
    onDismiss = { onAnswer(false) }
)
