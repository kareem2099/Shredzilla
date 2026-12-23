package com.FreeRave.shredzilla.screens.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.BuildConfig
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassIconBadge
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.glass.GlassSettingsGroup
import com.FreeRave.shredzilla.ui.glass.GlassSettingsRow
import com.FreeRave.shredzilla.ui.glass.GlassSubpageScaffold
import com.FreeRave.shredzilla.ui.theme.glass
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val SUPPORT_EMAIL = "support@dotsuite.dev"
private val SUPPORTED_DOC_LANGS = setOf("en", "ar", "de", "fr", "ru")

private fun docLang(): String = AppText.locale.language.lowercase().takeIf { it in SUPPORTED_DOC_LANGS } ?: "en"
private fun termsUrl(): String = "https://dotsuite.dev/${docLang()}/dotshredzilla/terms"
internal fun privacyUrl(): String = "https://dotsuite.dev/${docLang()}/privacy#dotshredzilla"

private enum class FeedbackCategory(val wireValue: String, val labelRes: Int) {
    BUG("bug", R.string.help_cat_bug),
    FEATURE("feature", R.string.help_cat_feature),
    QUESTION("question", R.string.help_cat_question);

    val label: String get() = AppText.text(labelRes)
}

private data class FaqItem(val questionRes: Int, val answerRes: Int)

private val faqItems = listOf(
    FaqItem(R.string.help_faq_rp_q, R.string.help_faq_rp_a),
    FaqItem(R.string.help_faq_warmup_q, R.string.help_faq_warmup_a),
    FaqItem(R.string.help_faq_1rm_q, R.string.help_faq_1rm_a),
    FaqItem(R.string.help_faq_lock_q, R.string.help_faq_lock_a),
    FaqItem(R.string.help_faq_offline_q, R.string.help_faq_offline_a),
)

private fun buildDiagnostics(userId: String?): String = buildString {
    appendLine("App: DotShredzilla ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
    appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
    appendLine("Language: ${AppText.locale.toLanguageTag()}")
    if (!userId.isNullOrBlank()) append("User: ${userId.take(8)}")
}.trim()

/**
 * Help & feedback page: in-app feedback submission (saved under the signed-in user's Firestore
 * subcollection), direct email to support@dotsuite.dev, expandable FAQs, Play Store rating/sharing,
 * legal links, and one-tap diagnostics copy.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HelpFeedbackScreen(
    userId: String?,
    userEmail: String?,
    onBack: () -> Unit
) {
    val palette = MaterialTheme.glass
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var category by rememberSaveable { mutableStateOf(FeedbackCategory.BUG) }
    var message by rememberSaveable { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusError by remember { mutableStateOf(false) }

    val diagnostics = remember(userId) { buildDiagnostics(userId) }

    GlassSubpageScaffold(
        title = AppText.text(R.string.text_help_feedback),
        eyebrow = AppText.text(R.string.help_feedback_eyebrow),
        onBack = onBack
    ) {
        // 1. Send feedback card
        GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                AppText.text(R.string.help_send_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.content
            )
            Text(
                AppText.text(R.string.help_send_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentMuted
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FeedbackCategory.entries.forEach { option ->
                    GlassFilterChip(
                        text = option.label,
                        selected = category == option,
                        onClick = { category = option }
                    )
                }
            }
            OutlinedTextField(
                value = message,
                onValueChange = {
                    message = it
                    statusMessage = null
                },
                placeholder = { Text(AppText.text(R.string.help_message_hint), color = palette.contentMuted) },
                textStyle = androidx.compose.material3.LocalTextStyle.current.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content),
                minLines = 3,
                maxLines = 6,
                shape = GlassDefaults.ControlShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.content,
                    unfocusedTextColor = palette.content,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.border,
                    focusedContainerColor = palette.fill,
                    unfocusedContainerColor = palette.fill,
                    cursorColor = palette.accent
                ),
                modifier = Modifier.fillMaxWidth()
            )
            if (statusMessage != null) {
                Text(
                    statusMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (statusError) MaterialTheme.colorScheme.error else palette.accent
                )
            }
            GlassPrimaryButton(
                text = if (isSending) AppText.text(R.string.help_sending) else AppText.text(R.string.help_send_button),
                enabled = !isSending && message.trim().isNotEmpty(),
                onClick = {
                    val trimmed = message.trim()
                    if (trimmed.isEmpty()) return@GlassPrimaryButton
                    if (userId.isNullOrBlank()) {
                        openSupportEmail(context, category, trimmed, diagnostics)
                        return@GlassPrimaryButton
                    }
                    isSending = true
                    statusMessage = null
                    scope.launch {
                        val result = runCatching {
                            val payload = hashMapOf<String, Any>(
                                "uid" to userId,
                                "category" to category.wireValue,
                                "message" to trimmed,
                                "appVersion" to BuildConfig.VERSION_NAME,
                                "versionCode" to BuildConfig.VERSION_CODE,
                                "device" to "${Build.MANUFACTURER} ${Build.MODEL}",
                                "androidSdk" to Build.VERSION.SDK_INT,
                                "language" to AppText.locale.toLanguageTag(),
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                            if (!userEmail.isNullOrBlank()) payload["userEmail"] = userEmail
                            FirebaseFirestore.getInstance()
                                .collection("feedback")
                                .add(payload)
                                .await()
                        }
                        isSending = false
                        if (result.isSuccess) {
                            message = ""
                            statusError = false
                            statusMessage = AppText.text(R.string.help_sent_thanks)
                            Toast.makeText(context, AppText.text(R.string.help_sent_thanks), Toast.LENGTH_SHORT).show()
                        } else {
                            statusError = true
                            statusMessage = AppText.text(R.string.help_send_failed)
                        }
                    }
                }
            )
            HorizontalDivider(
                color = palette.border.copy(alpha = 0.5f),
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { openSupportEmail(context, category, message.trim(), diagnostics) }
                    .padding(vertical = 6.dp)
            ) {
                GlassIconBadge(painter = rememberVectorPainter(Icons.Filled.Email), size = 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        AppText.text(R.string.help_email_support),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.content
                    )
                    Text(
                        SUPPORT_EMAIL,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.contentMuted
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.contentMuted
                )
            }
        }

        // 2. Quick FAQ accordion
        FaqCard()

        // 3. Rate & Share
        GlassSettingsGroup(title = AppText.text(R.string.help_community_title)) {
            GlassSettingsRow(
                icon = Icons.Filled.StarRate,
                title = AppText.text(R.string.help_rate_app),
                onClick = { openPlayStore(context) }
            )
            GlassSettingsRow(
                icon = Icons.Filled.Share,
                title = AppText.text(R.string.help_share_app),
                onClick = { shareApp(context) }
            )
        }

        // 4. Legal & diagnostics
        GlassSettingsGroup(title = AppText.text(R.string.help_legal_title)) {
            GlassSettingsRow(
                icon = Icons.Filled.PrivacyTip,
                title = AppText.text(R.string.text_privacy_policy),
                onClick = { openUrl(context, privacyUrl()) }
            )
            GlassSettingsRow(
                icon = Icons.Filled.Description,
                title = AppText.text(R.string.text_terms_of_service),
                onClick = { openUrl(context, termsUrl()) }
            )
            GlassSettingsRow(
                icon = Icons.Filled.ContentCopy,
                title = AppText.text(R.string.help_copy_diagnostics),
                subtitle = AppText.text(R.string.help_app_version_value, BuildConfig.VERSION_NAME),
                onClick = {
                    copyToClipboard(context, "DotShredzilla diagnostics", diagnostics)
                    Toast.makeText(context, AppText.text(R.string.help_diagnostics_copied), Toast.LENGTH_SHORT).show()
                }
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun FaqCard() {
    val palette = MaterialTheme.glass
    var expandedIndex by rememberSaveable { mutableStateOf<Int?>(null) }

    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            AppText.text(R.string.help_faq_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.content,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        faqItems.forEachIndexed { index, item ->
            val isOpen = expandedIndex == index
            if (index > 0) {
                HorizontalDivider(color = palette.border.copy(alpha = 0.5f))
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expandedIndex = if (isOpen) null else index }
                    .padding(vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        AppText.text(item.questionRes),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.content,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (isOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = palette.contentMuted
                    )
                }
                AnimatedVisibility(visible = isOpen) {
                    Text(
                        AppText.text(item.answerRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.contentMuted,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

private fun openSupportEmail(
    context: Context,
    category: FeedbackCategory,
    draftMessage: String,
    diagnostics: String
) {
    val subject = "[DotShredzilla ${BuildConfig.VERSION_NAME}] ${category.label}"
    val body = buildString {
        if (draftMessage.isNotBlank()) {
            appendLine(draftMessage)
            appendLine()
        }
        appendLine("---")
        append(diagnostics)
    }
    val uri = Uri.parse(
        "mailto:$SUPPORT_EMAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
    )
    val intent = Intent(Intent.ACTION_SENDTO, uri)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        copyToClipboard(context, "Support email", SUPPORT_EMAIL)
        Toast.makeText(context, AppText.text(R.string.help_email_copied), Toast.LENGTH_SHORT).show()
    }
}

private fun openPlayStore(context: Context) {
    val pkg = context.packageName
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
    } catch (_: ActivityNotFoundException) {
        openUrl(context, "https://play.google.com/store/apps/details?id=$pkg")
    }
}

private fun shareApp(context: Context) {
    val link = "https://play.google.com/store/apps/details?id=${context.packageName}"
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, AppText.text(R.string.help_share_message, link))
    context.startActivity(Intent.createChooser(send, AppText.text(R.string.help_share_app)))
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
