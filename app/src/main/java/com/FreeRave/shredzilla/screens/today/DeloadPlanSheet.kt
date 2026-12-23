package com.FreeRave.shredzilla.screens.today

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.pro.LocalProAccess
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.ui.glass.*
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.utils.*
import java.text.SimpleDateFormat
import java.util.Locale

fun DeloadReturnMode.localizedTitle(): String = when (this) {
    DeloadReturnMode.MATCH_LAST -> AppText.text(R.string.deload_return_match)
    DeloadReturnMode.RAMP_BACK -> AppText.text(R.string.deload_return_ramp)
    DeloadReturnMode.PUSH_FORWARD -> AppText.text(R.string.deload_return_push)
}

fun DeloadReturnMode.localizedDescription(): String = when (this) {
    DeloadReturnMode.MATCH_LAST -> AppText.text(R.string.deload_return_match_desc)
    DeloadReturnMode.RAMP_BACK -> AppText.text(R.string.deload_return_ramp_desc)
    DeloadReturnMode.PUSH_FORWARD -> AppText.text(R.string.deload_return_push_desc)
}

fun formatDeloadDate(dayKey: String): String = runCatching {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dayKey) ?: return dayKey
    java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, AppText.locale).format(date)
}.getOrDefault(dayKey)

fun formatDeloadWindow(period: DeloadPeriod): String =
    "${formatDeloadDate(period.startDate)} – ${formatDeloadDate(period.endDate)}"

private enum class DeloadStartChoice { TODAY, YESTERDAY, TWO_DAYS_AGO, NEXT_WEEK }

/** A ready-to-use plan first; advanced choices stay optional and are committed only on Save. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeloadPlanSheet(
    history: Map<String, List<LoggedSet>>,
    exerciseNameOf: (String) -> String,
    unitSystem: UnitSystem,
    activePeriod: DeloadPeriod?,
    upcomingPeriod: DeloadPeriod?,
    isDeloadActive: Boolean,
    initialStyle: DeloadStyle,
    initialLoadPercent: Int,
    initialReturnMode: DeloadReturnMode,
    deloadCycleWeeks: Int,
    deloadPeriods: List<DeloadPeriod>,
    legacyDeloadWeeks: Set<String>,
    onStartOrUpdatePeriod: (DeloadPeriod) -> Unit,
    onEndActiveDeload: () -> Unit,
    onCancelUpcomingDeload: (startDate: String) -> Unit,
    onDeloadCycleChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    firstDayOfWeek: Int = java.util.Calendar.getInstance().firstDayOfWeek
) {
    val palette = MaterialTheme.glass
    val pro = LocalProAccess.current
    fun close() = onDismiss()

    val now = remember { System.currentTimeMillis() }
    val editable = activePeriod ?: upcomingPeriod
    var startChoice by rememberSaveable {
        mutableStateOf(if (upcomingPeriod != null) DeloadStartChoice.NEXT_WEEK else DeloadStartChoice.TODAY)
    }
    var selectedStyle by rememberSaveable {
        mutableStateOf(if (pro.isPro) editable?.style ?: initialStyle else DeloadStyle.CLASSIC)
    }
    var selectedLoadPct by rememberSaveable {
        mutableIntStateOf(if (pro.isPro) editable?.loadPercent ?: initialLoadPercent else DeloadStyle.CLASSIC.loadPercent)
    }
    var selectedReturn by rememberSaveable {
        mutableStateOf(if (pro.isPro) editable?.returnMode ?: initialReturnMode else DeloadReturnMode.MATCH_LAST)
    }
    var selectedCycle by rememberSaveable { mutableIntStateOf(deloadCycleWeeks) }
    var showAdvanced by rememberSaveable { mutableStateOf(false) }
    var showExplanation by rememberSaveable { mutableStateOf(false) }
    var showAllExercises by rememberSaveable { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }
    var pendingCancelDate by remember { mutableStateOf<String?>(null) }

    // Recheck access at commit as well: ad-earned Pro can expire while the sheet is open.
    val style = if (pro.isPro) selectedStyle else DeloadStyle.CLASSIC
    val loadPct = if (pro.isPro) selectedLoadPct else DeloadStyle.CLASSIC.loadPercent
    val returnMode = if (pro.isPro) selectedReturn else DeloadReturnMode.MATCH_LAST
    val plannedPeriod = remember(startChoice, style, loadPct, returnMode, activePeriod, upcomingPeriod, now, firstDayOfWeek) {
        val existing = activePeriod ?: upcomingPeriod?.takeIf { startChoice == DeloadStartChoice.NEXT_WEEK }
        existing?.copy(style = style, loadPercent = loadPct, returnMode = returnMode)
            ?: createSevenDayDeloadPeriod(
                when (startChoice) {
                    DeloadStartChoice.TODAY -> now
                    DeloadStartChoice.YESTERDAY -> daysAgoMillis(1, now)
                    DeloadStartChoice.TWO_DAYS_AGO -> daysAgoMillis(2, now)
                    DeloadStartChoice.NEXT_WEEK -> nextWeekStartMillis(now, firstDayOfWeek)
                },
                style, loadPct, returnMode
            )
    }
    // When backdating to yesterday / 2 days ago, preview excludes those light days so the real heavy baseline is shown.
    val previewPeriods = remember(startChoice, deloadPeriods, plannedPeriod, now) {
        if (startChoice == DeloadStartChoice.YESTERDAY || startChoice == DeloadStartChoice.TWO_DAYS_AGO) {
            mergeDeloadPeriods(deloadPeriods, plannedPeriod, dateKeyOf(now))
        } else {
            deloadPeriods
        }
    }
    val preview = remember(history, unitSystem, style, loadPct, previewPeriods, legacyDeloadWeeks) {
        buildDeloadPreview(history, exerciseNameOf, unitSystem, style, loadPct, previewPeriods, legacyDeloadWeeks, now)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(0.9f)
                .heightIn(max = minOf(620.dp, (LocalConfiguration.current.screenHeightDp * 0.72f).dp))
                .testTag("deload-plan-dialog"),
            shape = RoundedCornerShape(28.dp),
            color = palette.backgroundBottom,
            contentColor = palette.content,
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag("deload-plan-scroll"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.SelfImprovement, null, tint = palette.accent)
                        Text(AppText.text(R.string.deload_sheet_title), style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { showExplanation = !showExplanation }) {
                            Icon(Icons.Filled.Info, contentDescription = AppText.text(R.string.deload_learn_more), tint = palette.accent)
                        }
                    }
                    Text(AppText.text(R.string.deload_intro), style = MaterialTheme.typography.bodyMedium)
                    if (showExplanation) Text(AppText.text(R.string.deload_explainer), style = MaterialTheme.typography.bodyMedium)

                    PlanCard(AppText.text(R.string.deload_summary_title)) {
                        Text(formatDeloadWindow(plannedPeriod), fontWeight = FontWeight.SemiBold, color = palette.accent)
                        Text(AppText.text(if (pro.isPro) R.string.deload_summary_pro else R.string.deload_summary_free, loadPct))
                        Text(returnMode.localizedTitle(), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
                    }

                    PlanCard(AppText.text(R.string.deload_preview_title)) {
                        if (!pro.isPro) Text(AppText.text(R.string.deload_preview_free), style = MaterialTheme.typography.bodySmall)
                        if (preview.isEmpty()) {
                            Text(AppText.text(R.string.deload_preview_empty), style = MaterialTheme.typography.bodyMedium)
                        } else {
                            preview.take(if (showAllExercises) preview.size else 2).forEach { item ->
                                PreviewRow(item, unitSystem)
                            }
                            if (preview.size > 2) PlanTextButton(onClick = { showAllExercises = !showAllExercises }) {
                                Text(AppText.text(if (showAllExercises) R.string.deload_preview_less else R.string.deload_preview_more))
                            }
                        }
                    }

                    if (!isDeloadActive) {
                        PlanCard(AppText.text(R.string.deload_when_title)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PlanChoice(AppText.text(R.string.deload_start_today), startChoice == DeloadStartChoice.TODAY) {
                                    startChoice = DeloadStartChoice.TODAY
                                }
                                PlanChoice(AppText.text(R.string.deload_start_yesterday), startChoice == DeloadStartChoice.YESTERDAY) {
                                    startChoice = DeloadStartChoice.YESTERDAY
                                }
                                PlanChoice(AppText.text(R.string.deload_start_two_days_ago), startChoice == DeloadStartChoice.TWO_DAYS_AGO) {
                                    startChoice = DeloadStartChoice.TWO_DAYS_AGO
                                }
                                PlanChoice(AppText.text(R.string.deload_start_next_week), startChoice == DeloadStartChoice.NEXT_WEEK) {
                                    startChoice = DeloadStartChoice.NEXT_WEEK
                                }
                            }
                            if (startChoice == DeloadStartChoice.YESTERDAY || startChoice == DeloadStartChoice.TWO_DAYS_AGO) {
                                Text(AppText.text(R.string.deload_backdate_hint), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
                            }
                        }
                    }

                    PlanTextButton(onClick = { showAdvanced = !showAdvanced }, modifier = Modifier.testTag("deload-customize")) {
                        Text(AppText.text(if (showAdvanced) R.string.deload_customize_hide else R.string.deload_customize))
                    }
                    if (showAdvanced) {
                        Text(AppText.text(R.string.deload_draft_hint), style = MaterialTheme.typography.bodySmall)
                        if (!pro.isPro) {
                            PlanCard(AppText.text(R.string.deload_customize)) {
                                Text(AppText.text(R.string.deload_customize_pro))
                                PlanTextButton(onClick = { close(); pro.openPro() }) { Text(AppText.text(R.string.pro_feature_deload_title)) }
                            }
                        } else {
                            PlanCard(AppText.text(R.string.deload_style_title)) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DeloadStyle.entries.forEach { option ->
                                        PlanChoice(option.localizedTitle(), selectedStyle == option) {
                                            selectedStyle = option; selectedLoadPct = option.loadPercent
                                        }
                                    }
                                }
                                Text(style.localizedDescription(), style = MaterialTheme.typography.bodySmall)
                                Text(AppText.text(R.string.deload_load_percent_title), fontWeight = FontWeight.SemiBold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DeloadLoadPercentOptions.forEach { pct ->
                                        PlanChoice(AppText.text(R.string.deload_percent_option, pct), selectedLoadPct == pct) { selectedLoadPct = pct }
                                    }
                                }
                                Text(AppText.text(R.string.deload_load_explanation, loadPct, 100 - loadPct), style = MaterialTheme.typography.bodySmall)
                            }
                            PlanCard(AppText.text(R.string.deload_return_title)) {
                                DeloadReturnMode.entries.forEach { mode ->
                                    PlanChoice(mode.localizedTitle(), selectedReturn == mode) { selectedReturn = mode }
                                }
                                Text(selectedReturn.localizedDescription(), style = MaterialTheme.typography.bodySmall)
                            }
                            PlanCard(AppText.text(R.string.deload_cycle_title)) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DeloadCycleOptions.forEach { cycle ->
                                        PlanChoice(
                                            if (cycle == 0) AppText.text(R.string.deload_cycle_manual)
                                            else AppText.text(R.string.deload_cycle_every_weeks, cycle), selectedCycle == cycle
                                        ) { selectedCycle = cycle }
                                    }
                                }
                            }
                        }
                    }
                    if (upcomingPeriod != null) {
                        Text(AppText.text(R.string.deload_scheduled_chip, formatDeloadWindow(upcomingPeriod)), style = MaterialTheme.typography.bodySmall)
                        PlanTextButton(onClick = { pendingCancelDate = upcomingPeriod.startDate }) { Text(AppText.text(R.string.deload_cancel_scheduled)) }
                    }
                    if (isDeloadActive) PlanTextButton(onClick = { confirmEnd = true }) {
                        Text(AppText.text(R.string.deload_end_early), color = palette.contentMuted)
                    }
                    Spacer(Modifier.height(4.dp))
                }
                HorizontalDivider(Modifier.padding(vertical = 10.dp), color = palette.border)
                // Kept outside the scroll area so the primary action remains reachable on small screens.
                GlassPrimaryButton(
                    text = AppText.text(when {
                        isDeloadActive || (upcomingPeriod != null && startChoice == DeloadStartChoice.NEXT_WEEK) -> R.string.deload_update_active
                        startChoice == DeloadStartChoice.NEXT_WEEK -> R.string.deload_schedule_action
                        else -> R.string.deload_start_action
                    }),
                    onClick = {
                        onStartOrUpdatePeriod(plannedPeriod)
                        if (pro.isPro && selectedCycle != deloadCycleWeeks) onDeloadCycleChange(selectedCycle)
                        close()
                    }, modifier = Modifier.testTag("deload-save")
                )
                PlanTextButton(onClick = ::close, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(AppText.text(R.string.text_cancel))
                }
            }
        }
    }
    if (confirmEnd) GlassDialog(
        title = AppText.text(R.string.deload_end_confirm_title), message = AppText.text(R.string.deload_end_confirm_body),
        confirmText = AppText.text(R.string.deload_end_early), dismissText = AppText.text(R.string.deload_keep_active),
        onConfirm = { confirmEnd = false; onEndActiveDeload(); close() }, onDismiss = { confirmEnd = false }
    )
    pendingCancelDate?.let { startDate ->
        GlassDialog(
            title = AppText.text(R.string.deload_cancel_confirm_title), message = AppText.text(R.string.deload_cancel_confirm_body),
            confirmText = AppText.text(R.string.deload_cancel_scheduled), dismissText = AppText.text(R.string.deload_keep_scheduled),
            onConfirm = { pendingCancelDate = null; onCancelUpcomingDeload(startDate); close() },
            onDismiss = { pendingCancelDate = null }
        )
    }
}

@Composable
private fun PlanCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
        content()
    }
}

@Composable
private fun PlanChoice(text: String, selected: Boolean, onClick: () -> Unit) {
    GlassFilterChip(text, selected, onClick, Modifier.heightIn(min = 48.dp))
}

@Composable
private fun PreviewRow(item: DeloadPreviewItem, unitSystem: UnitSystem) {
    val palette = MaterialTheme.glass
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HorizontalDivider(color = palette.border.copy(alpha = 0.3f))
        Text(catalogText(item.exerciseName), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        // Explicit labels work in RTL, at large font sizes and with long translated exercise names.
        Text(AppText.text(R.string.deload_preview_before), style = MaterialTheme.typography.labelMedium, color = palette.contentMuted)
        Text(AppText.text(R.string.deload_preview_work, formatEntry(item.beforeEntry, unitSystem), item.beforeSets))
        Text(AppText.text(R.string.deload_preview_during), style = MaterialTheme.typography.labelMedium, color = palette.accent)
        Text(AppText.text(R.string.deload_preview_work, formatEntry(item.afterEntry, unitSystem), item.afterSets), color = palette.accent)
    }
}

/** Comfortable touch and text padding, including at larger font sizes. */
@Composable
private fun PlanTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    TextButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) {
        ProvideTextStyle(MaterialTheme.typography.bodyMedium) { content() }
    }
}
