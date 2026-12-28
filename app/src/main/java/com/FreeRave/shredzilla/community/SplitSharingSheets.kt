package com.FreeRave.shredzilla.community

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.models.setsRangeLabel
import com.FreeRave.shredzilla.auth.composables.TextFormField
import com.FreeRave.shredzilla.ui.glass.GlassBottomSheet
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassChip
import com.FreeRave.shredzilla.ui.glass.GlassDialog
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.theme.glass
import kotlinx.coroutines.launch

/**
 * Shares one workout list as a public link + 6-character code + scannable QR code. Nothing goes
 * online until the user taps to create the link, their name is added only if they turn it on, and
 * they can stop sharing here at any time. A list keeps the same link however often this opens.
 * Never shares personal weights, reps, or private notes.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShareSplitSheet(
    uid: String?,
    listId: String,
    splitTitle: String,
    exercises: List<SharedSplitExercise>,
    targetSets: IntRange?,
    creatorName: String?,
    onDismiss: () -> Unit
) {
    val palette = MaterialTheme.glass
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showName by rememberSaveable { mutableStateOf(false) }
    var sharedSplit by remember { mutableStateOf<SharedSplit?>(null) }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf<() -> Unit>({}) }
    var confirmStop by remember { mutableStateOf(false) }

    fun toast(res: Int) = Toast.makeText(context, AppText.text(res), Toast.LENGTH_SHORT).show()

    /** Runs one request with the spinner on; if it fails, the sheet offers to try the same thing again. */
    fun attempt(request: suspend (uid: String) -> Result<Unit>) {
        retry = { attempt(request) }
        errorMsg = null
        if (uid == null) {
            loading = false
            errorMsg = AppText.text(R.string.split_share_error)
            return
        }
        loading = true
        scope.launch {
            request(uid).onFailure { errorMsg = AppText.text(R.string.split_share_error) }
            loading = false
        }
    }

    fun publish() = attempt { me ->
        SplitSharingRepository.publishSplit(me, listId, splitTitle, exercises, targetSets, creatorName, showName).map { sharedSplit = it }
    }

    LaunchedEffect(uid, listId) {
        attempt { me ->
            SplitSharingRepository.findShared(me, listId, splitTitle).map { found ->
                sharedSplit = found
                showName = found?.creatorName != null
            }
        }
    }

    GlassBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = AppText.text(R.string.split_share_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.content,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = splitTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.accent,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth()
            )

            when {
                loading -> Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = palette.accent)
                }
                errorMsg != null -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(errorMsg!!, style = MaterialTheme.typography.bodyMedium, color = palette.contentMuted)
                        GlassPrimaryButton(text = AppText.text(R.string.split_share_retry), onClick = { retry() })
                    }
                }
                sharedSplit == null -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = AppText.text(R.string.split_create_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.contentMuted
                        )
                    }
                    if (!creatorName.isNullOrBlank()) {
                        ShowNameCard(creatorName = creatorName, checked = showName, onCheckedChange = { showName = it })
                    }
                    GlassPrimaryButton(
                        text = AppText.text(R.string.split_create_link),
                        enabled = exercises.isNotEmpty(),
                        onClick = ::publish
                    )
                    PrivacyNote()
                }
                else -> {
                    val split = sharedSplit!!
                    val listChanged = split.title != splitTitle.trim().take(80) || split.targetSetsRange != targetSets ||
                        split.exercises.map { it.id } != exercises.map { it.id }.distinct().take(40)
                    if (listChanged && exercises.isNotEmpty()) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = AppText.text(R.string.split_changed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.content
                            )
                            GlassFilterChip(
                                text = AppText.text(R.string.split_update_link),
                                selected = true,
                                onClick = {
                                    attempt {
                                        SplitSharingRepository.updateSplit(split, splitTitle, exercises, targetSets).map {
                                            sharedSplit = it
                                            toast(R.string.split_updated)
                                        }
                                    }
                                }
                            )
                        }
                    }
                    GlassQrCard(payload = split.shareUrl)
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = split.formattedCode,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 3.sp,
                            color = palette.content,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = split.shareUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.contentMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassFilterChip(
                                text = AppText.text(R.string.split_copy_code),
                                selected = false,
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("DotShredzilla Split Code", split.formattedCode))
                                    Toast.makeText(context, AppText.text(R.string.split_code_copied), Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.heightIn(min = 40.dp)
                            )
                            GlassFilterChip(
                                text = AppText.text(R.string.split_share_link),
                                selected = true,
                                onClick = {
                                    val shareText = AppText.text(
                                        R.string.split_share_message,
                                        split.title,
                                        split.formattedCode,
                                        split.shareUrl
                                    )
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, AppText.text(R.string.split_share_title)))
                                },
                                modifier = Modifier.heightIn(min = 40.dp)
                            )
                        }
                    }

                    if (!creatorName.isNullOrBlank()) {
                        ShowNameCard(
                            creatorName = creatorName,
                            checked = showName,
                            onCheckedChange = { checked ->
                                showName = checked
                                scope.launch {
                                    SplitSharingRepository.updateCreatorVisibility(split.code, creatorName, checked).onFailure {
                                        // Never let the switch say something the public page doesn't
                                        showName = !checked
                                        toast(R.string.split_share_error)
                                    }
                                }
                            }
                        )
                    }
                    PrivacyNote()
                    TextButton(onClick = { confirmStop = true }) {
                        Text(AppText.text(R.string.split_stop), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (confirmStop) {
        GlassDialog(
            title = AppText.text(R.string.split_stop_title),
            message = AppText.text(R.string.split_stop_body),
            confirmText = AppText.text(R.string.split_stop),
            destructive = true,
            onConfirm = {
                confirmStop = false
                sharedSplit?.let { split ->
                    attempt { me ->
                        SplitSharingRepository.stopSharing(me, listId, split).map {
                            sharedSplit = null
                            showName = false
                            toast(R.string.split_stopped)
                        }
                    }
                }
            },
            onDismiss = { confirmStop = false }
        )
    }
}

@Composable
private fun PrivacyNote() {
    Text(
        text = AppText.text(R.string.split_privacy_note),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.glass.contentMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ShowNameCard(creatorName: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val palette = MaterialTheme.glass
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = AppText.text(R.string.split_show_name_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.content
                )
                Text(
                    text = AppText.text(R.string.split_show_name_subtitle, creatorName),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.contentMuted
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedThumbColor = palette.onAccent, checkedTrackColor = palette.accent)
            )
        }
    }
}

/**
 * Preview & 1-tap import sheet for a shared split code or `dotsuite.dev/split/{code}` link.
 * Exercises are translated into the user's app language via canonical IDs and include a UGC Report action.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportSplitSheet(
    uid: String?,
    initialCode: String? = null,
    onImport: (SharedSplit) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = MaterialTheme.glass
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var codeInput by rememberSaveable(initialCode) { mutableStateOf(initialCode.orEmpty()) }
    var preview by remember { mutableStateOf<SharedSplit?>(null) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }

    fun lookup(raw: String) {
        val valid = extractSplitCode(raw)
        if (valid == null) {
            errorMsg = AppText.text(R.string.split_invalid_code)
            preview = null
            return
        }
        loading = true
        errorMsg = null
        scope.launch {
            SplitSharingRepository.fetchSplit(valid)
                .onSuccess {
                    preview = it
                    loading = false
                }
                .onFailure {
                    preview = null
                    errorMsg = AppText.text(R.string.split_not_found)
                    loading = false
                }
        }
    }

    LaunchedEffect(initialCode) {
        if (!initialCode.isNullOrBlank()) lookup(initialCode)
    }

    GlassBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = AppText.text(R.string.split_import_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.content
            )
            TextFormField(
                value = codeInput,
                onValueChange = {
                    codeInput = it
                    errorMsg = null
                },
                label = AppText.text(R.string.split_code_input_label)
            )
            if (preview == null) {
                GlassPrimaryButton(
                    text = AppText.text(R.string.split_lookup_action),
                    enabled = !loading && codeInput.isNotBlank(),
                    onClick = { lookup(codeInput) }
                )
            }
            if (loading) {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent)
                }
            }
            errorMsg?.let { msg ->
                Text(text = msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            preview?.let { split ->
                GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = split.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.content
                            )
                            Text(
                                text = split.creatorName?.let { AppText.text(R.string.split_shared_by, it) }
                                    ?: AppText.text(R.string.split_shared_by_community),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.contentMuted
                            )
                        }
                        GlassChip(text = split.formattedCode, highlighted = true)
                    }
                    split.targetSetsRange?.let { range ->
                        Text(
                            text = AppText.text(R.string.split_target_sets_hint, setsRangeLabel(range.first, range.last)),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        split.exercises.forEachIndexed { idx, ex ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${idx + 1}.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.contentMuted
                                )
                                Text(
                                    text = catalogText(ex.name),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.content,
                                    modifier = Modifier.weight(1f)
                                )
                                ex.muscle?.let { m ->
                                    GlassChip(text = catalogText(m))
                                }
                            }
                        }
                    }
                }
                GlassPrimaryButton(
                    text = AppText.text(R.string.split_import_action),
                    onClick = {
                        SplitSharingRepository.incrementImportCount(split.code)
                        onImport(split)
                    }
                )
                if (uid != null) {
                    TextButton(
                        onClick = { showReportDialog = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.contentMuted)
                        Spacer(Modifier.width(6.dp))
                        Text(AppText.text(R.string.split_report_action), color = palette.contentMuted)
                    }
                }
            }
        }
    }

    val reported = preview
    if (showReportDialog && reported != null && uid != null) {
        ReportSplitDialog(uid = uid, code = reported.code, onDismiss = { showReportDialog = false })
    }
}
