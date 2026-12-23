package com.FreeRave.shredzilla.screens.stats

import com.FreeRave.shredzilla.localization.catalogText

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import androidx.compose.material.icons.filled.Timer
import com.FreeRave.shredzilla.models.WorkoutLog
import com.FreeRave.shredzilla.utils.formatTrainingTime
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.FreeRave.shredzilla.composables.ProgressChartCanvas
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.pro.LocalProAccess
import com.FreeRave.shredzilla.pro.ProCrown
import com.FreeRave.shredzilla.pro.ProGold
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassChip
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassStatTile
import com.FreeRave.shredzilla.ui.glass.GlassTopBar
import com.FreeRave.shredzilla.ui.glass.glassSurface
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.utils.MonthlySummary
import com.FreeRave.shredzilla.utils.RECOMMENDED_WEEKLY_SETS
import com.FreeRave.shredzilla.utils.StrengthTrend
import com.FreeRave.shredzilla.utils.buildWorkoutCsv
import com.FreeRave.shredzilla.utils.formatStoredWeight
import com.FreeRave.shredzilla.utils.formatWeightNumber
import com.FreeRave.shredzilla.utils.kgToDisplay
import com.FreeRave.shredzilla.utils.monthlySummary
import com.FreeRave.shredzilla.utils.muscleHeatmap
import com.FreeRave.shredzilla.utils.muscleWeeks
import com.FreeRave.shredzilla.utils.shareCsvExport
import com.FreeRave.shredzilla.utils.shareImage
import com.FreeRave.shredzilla.utils.strengthTrends
import com.FreeRave.shredzilla.utils.weekKeyOf
import com.FreeRave.shredzilla.utils.weeklyTotals
import com.FreeRave.shredzilla.utils.weightUnit
import com.FreeRave.shredzilla.viewmodels.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Pro stats over the loaded 90 days: hard sets per muscle against the usual 10–20 a week,
 * estimated 1RM per exercise and an 8-week view of sets and volume. Without Pro the real
 * numbers are shown blurred behind the unlock card.
 */
@Composable
fun StatsScreen(
    history: Map<String, List<LoggedSet>>,
    unitSystem: UnitSystem,
    exerciseName: (exerciseId: String) -> String,
    onBack: () -> Unit,
    workouts: List<WorkoutLog> = emptyList(),
    deloadWeeks: Set<String> = emptySet(),
    deloadPeriods: List<com.FreeRave.shredzilla.utils.DeloadPeriod> = emptyList(),
    supplementEntries: List<com.FreeRave.shredzilla.supplements.Entry> = emptyList(),
    firstDayOfWeek: Int = java.util.Calendar.getInstance().firstDayOfWeek,
) {
    val pro = LocalProAccess.current
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            GlassTopBar(title = AppText.text(R.string.text_training_stats), eyebrow = AppText.text(R.string.text_pro), onBack = onBack)
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (pro.isPro) Modifier.verticalScroll(rememberScrollState()) else Modifier.blur(14.dp))
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp, bottom = 32.dp)
            ) {
                StatsContent(history, workouts, unitSystem, exerciseName, deloadWeeks, deloadPeriods, supplementEntries, firstDayOfWeek)
            }
        }
        if (!pro.isPro) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp)
                    .glassSurface(MaterialTheme.glass.copy(fill = MaterialTheme.glass.backgroundBottom.copy(alpha = 0.85f)))
                    .padding(24.dp)
            ) {
                ProCrown(size = 64.dp)
                Text(AppText.text(R.string.text_your_stats_are_ready), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = MaterialTheme.glass.content)
                Text(
                    AppText.text(R.string.text_see_sets_per_muscle_your_strength_trend_and_weekly_volume_with_pr),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.glass.contentMuted,
                    textAlign = TextAlign.Center
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(GlassDefaults.ButtonHeight)
                        .clip(GlassDefaults.ControlShape)
                        .background(Brush.horizontalGradient(ProGold))
                        .clickable(onClick = pro.openPro)
                ) {
                    Text(AppText.text(R.string.text_unlock_with_pro), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFF2A1A00))
                }
            }
        }
    }
}

@Composable
private fun StatsContent(
    history: Map<String, List<LoggedSet>>,
    workouts: List<WorkoutLog>,
    unitSystem: UnitSystem,
    exerciseName: (String) -> String,
    deloadWeeks: Set<String>,
    deloadPeriods: List<com.FreeRave.shredzilla.utils.DeloadPeriod>,
    supplementEntries: List<com.FreeRave.shredzilla.supplements.Entry>,
    firstDayOfWeek: Int
) {
    val heatmap = remember(history) { muscleHeatmap(history) }
    val muscles = remember(history, firstDayOfWeek) { muscleWeeks(history, firstDayOfWeek = firstDayOfWeek) }
    val weeks = remember(history, workouts, firstDayOfWeek) { weeklyTotals(history, workouts, firstDayOfWeek = firstDayOfWeek) }
    val trends = remember(history) { strengthTrends(history) }
    val monthly = remember(history, workouts) { monthlySummary(history, workouts) }
    val thisWeek = weeks.last()
    val lastWeek = weeks.getOrNull(weeks.size - 2)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassStatTile(Icons.Filled.FitnessCenter, AppText.text(R.string.text_sets_this_week) + delta(thisWeek.sets, lastWeek?.sets), thisWeek.sets.toString(), Modifier.weight(1f))
        GlassStatTile(Icons.Filled.Timer, AppText.text(R.string.text_time_this_week), formatTrainingTime(thisWeek.trainingMillis), Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassStatTile(Icons.Filled.CalendarMonth, AppText.text(R.string.text_training_days), thisWeek.trainingDays.toString(), Modifier.weight(1f))
        GlassStatTile(
            Icons.Filled.Scale,
            AppText.text(R.string.text_volume_value_777, unitSystem.weightUnit()),
            if (thisWeek.volumeKg > 0) compact(kgToDisplay(thisWeek.volumeKg, unitSystem)) else "—",
            Modifier.weight(1f)
        )
    }

    MuscleHeatmapCard(heatmap)
    MuscleCard(muscles)
    StrengthCard(trends, unitSystem, exerciseName)
    WeeksCard(weeks, unitSystem, deloadWeeks, deloadPeriods, firstDayOfWeek)
    MonthlyWrappedCard(monthly, unitSystem)
    ExportCsvCard(
        hasData = history.values.any { it.isNotEmpty() } || supplementEntries.isNotEmpty(),
        onExport = {
            scope.launch {
                val csv = buildWorkoutCsv(history, exerciseName, unitSystem, supplementEntries)
                shareCsvExport(context, csv, AppText.text(R.string.export_csv_chooser))
            }
        }
    )
}

private fun delta(now: Int, before: Int?): String {
    if (before == null || now == before) return ""
    return if (now > before) " ▲${now - before}" else " ▼${before - now}"
}

private fun compact(value: Double): String =
    if (value >= 10_000) "${formatWeightNumber(value / 1000)}k" else value.roundToInt().toString()

@Composable
private fun MuscleCard(muscles: List<com.FreeRave.shredzilla.utils.MuscleWeek>) {
    val palette = MaterialTheme.glass
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(AppText.text(R.string.text_sets_per_muscle_this_week), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
        Text(
            AppText.text(R.string.text_most_guidelines_aim_for_value_value_hard_sets_per_muscle_a_week_t, RECOMMENDED_WEEKLY_SETS.first, RECOMMENDED_WEEKLY_SETS.last),
            style = MaterialTheme.typography.bodySmall,
            color = palette.contentMuted
        )
        if (muscles.isEmpty()) {
            Text(AppText.text(R.string.text_log_a_few_sets_this_week_to_see_the_split), style = MaterialTheme.typography.bodyMedium, color = palette.contentMuted)
        }
        val scaleMax = maxOf(24, muscles.maxOfOrNull { maxOf(it.thisWeek, it.lastWeek) } ?: 0).toFloat()
        muscles.forEach { m ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(catalogText(m.muscle), style = MaterialTheme.typography.labelLarge, color = palette.content, modifier = Modifier.weight(1f))
                    val status = when {
                        m.thisWeek >= RECOMMENDED_WEEKLY_SETS.last + 1 -> AppText.text(R.string.text_high)
                        m.thisWeek >= RECOMMENDED_WEEKLY_SETS.first -> AppText.text(R.string.text_on_target)
                        else -> AppText.text(R.string.text_value_to_go, RECOMMENDED_WEEKLY_SETS.first - m.thisWeek)
                    }
                    Text(AppText.text(R.string.text_value_sets_value, m.thisWeek, status), style = MaterialTheme.typography.labelMedium, color = palette.contentMuted)
                }
                val fill by animateFloatAsState(m.thisWeek / scaleMax, tween(800), label = "muscle${m.muscle}")
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.content.copy(alpha = 0.07f))
                ) {
                    val w = maxWidth
                    // Recommended band
                    Box(
                        Modifier
                            .offset(x = w * (RECOMMENDED_WEEKLY_SETS.first / scaleMax))
                            .width(w * ((RECOMMENDED_WEEKLY_SETS.last - RECOMMENDED_WEEKLY_SETS.first) / scaleMax))
                            .fillMaxHeight()
                            .background(palette.accent.copy(alpha = 0.14f))
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(fill.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Brush.horizontalGradient(palette.accentGradient))
                    )
                    if (m.lastWeek > 0) {
                        Box(
                            Modifier
                                .offset(x = w * (m.lastWeek / scaleMax).coerceAtMost(1f) - 1.dp)
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(palette.content.copy(alpha = 0.7f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StrengthCard(trends: List<StrengthTrend>, unitSystem: UnitSystem, exerciseName: (String) -> String) {
    val palette = MaterialTheme.glass
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(trends) { if (trends.none { it.exerciseId == selectedId }) selectedId = trends.firstOrNull()?.exerciseId }
    val trend = trends.find { it.exerciseId == selectedId } ?: trends.firstOrNull()

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(AppText.text(R.string.text_strength_trend), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
        if (trend == null) {
            Text(AppText.text(R.string.text_train_an_exercise_with_weight_on_two_different_days_to_see_its_es), style = MaterialTheme.typography.bodyMedium, color = palette.contentMuted)
            return@GlassCard
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            trends.take(12).forEach { t ->
                GlassFilterChip(text = exerciseName(t.exerciseId), selected = t.exerciseId == trend.exerciseId, onClick = { selectedId = t.exerciseId })
            }
        }
        fun label(v: Double) = if (trend.isPlates) AppText.text(R.string.text_value_plates_791, formatWeightNumber(v)) else formatStoredWeight(v, unitSystem)
        val change = trend.latest - trend.first
        val percent = if (trend.first > 0) (change / trend.first * 100).roundToInt() else 0
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(AppText.text(R.string.text_estimated_1rm), style = MaterialTheme.typography.labelMedium, color = palette.contentMuted)
                Text(label(trend.latest), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = palette.content)
            }
            Text(
                when {
                    abs(change) < 0.05 -> AppText.text(R.string.text_holding_steady)
                    change > 0 -> "▲ ${label(change)} (+$percent%)"
                    else -> "▼ ${label(-change)} ($percent%)"
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (change > 0) palette.accent else palette.contentMuted
            )
        }
        ProgressChartCanvas(
            dataPoints = trend.points.map { MainViewModel.ChartDataPoint(it.dayMillis, it.estimatedMax) },
            modifier = Modifier.fillMaxWidth().height(150.dp)
        )
        val fmt = remember { SimpleDateFormat("d MMM", AppText.locale) }
        Row {
            Text(fmt.format(Date(trend.points.first().dayMillis)), style = MaterialTheme.typography.labelSmall, color = palette.contentMuted, modifier = Modifier.weight(1f))
            Text(AppText.text(R.string.text_best_value, label(trend.best)), style = MaterialTheme.typography.labelSmall, color = palette.contentMuted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Text(fmt.format(Date(trend.points.last().dayMillis)), style = MaterialTheme.typography.labelSmall, color = palette.contentMuted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        Text(
            AppText.text(R.string.text_estimated_from_your_best_set_each_day_load_1_reps_30_a_guide_to_y),
            style = MaterialTheme.typography.bodySmall,
            color = palette.contentMuted
        )
    }
}

private enum class WeekMetric(private val titleResource: Int) {
    SETS(R.string.text_sets), TIME(R.string.text_time), VOLUME(R.string.text_volume);
    val title: String get() = AppText.text(titleResource)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeksCard(
    weeks: List<com.FreeRave.shredzilla.utils.WeekTotals>,
    unitSystem: UnitSystem,
    deloadWeeks: Set<String> = emptySet(),
    deloadPeriods: List<com.FreeRave.shredzilla.utils.DeloadPeriod> = emptyList(),
    firstDayOfWeek: Int = java.util.Calendar.getInstance().firstDayOfWeek
) {
    val palette = MaterialTheme.glass
    var metric by rememberSaveable { mutableStateOf(WeekMetric.SETS) }
    val values = weeks.map {
        when (metric) {
            WeekMetric.SETS -> it.sets.toDouble()
            WeekMetric.TIME -> it.trainingMillis / 60_000.0
            WeekMetric.VOLUME -> kgToDisplay(it.volumeKg, unitSystem)
        }
    }
    fun valueLabel(v: Double) = if (metric == WeekMetric.TIME) formatTrainingTime((v * 60_000).toLong()) else compact(v)
    val max = values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    val fmt = remember { SimpleDateFormat("d/M", AppText.locale) }
    val deloadFlags = remember(weeks, deloadWeeks, deloadPeriods, firstDayOfWeek) {
        weeks.map { wk ->
            val wkKey = weekKeyOf(wk.weekStartMillis, firstDayOfWeek)
            deloadWeeks.any { com.FreeRave.shredzilla.utils.legacyDeloadWeekKey(it, firstDayOfWeek) == wkKey } || deloadPeriods.any { p ->
                com.FreeRave.shredzilla.utils.weekKeyForDayKey(p.startDate, firstDayOfWeek) == wkKey ||
                    com.FreeRave.shredzilla.utils.weekKeyForDayKey(p.endDate, firstDayOfWeek) == wkKey
            }
        }
    }
    val deloadTint = Color(0xFF4ECDC4)

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                AppText.text(R.string.text_last_8_weeks),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.content,
                modifier = Modifier.weight(1f)
            )
            if (deloadFlags.any { it }) {
                Text(
                    AppText.text(R.string.deload_stats_legend),
                    style = MaterialTheme.typography.labelSmall,
                    color = deloadTint
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WeekMetric.entries.forEach { m ->
                GlassFilterChip(text = m.title, selected = metric == m, onClick = { metric = m })
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth().height(150.dp)
        ) {
            weeks.forEachIndexed { i, week ->
                val current = i == weeks.lastIndex
                val isDeload = deloadFlags[i]
                val target = (values[i] / max).toFloat()
                val h by animateFloatAsState(target, tween(700, delayMillis = i * 40), label = "week$i")
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
                    Text(
                        when {
                            values[i] > 0 -> valueLabel(values[i])
                            isDeload -> "🧘"
                            else -> ""
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDeload) deloadTint else if (current) palette.content else palette.contentMuted,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(h.coerceIn(0.02f, 1f))
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                .background(
                                    when {
                                        isDeload -> Brush.verticalGradient(listOf(deloadTint.copy(alpha = 0.85f), deloadTint.copy(alpha = 0.35f)))
                                        current -> Brush.verticalGradient(palette.accentGradient)
                                        else -> Brush.verticalGradient(listOf(palette.accent.copy(alpha = 0.45f), palette.accent.copy(alpha = 0.2f)))
                                    }
                                )
                        )
                    }
                }
            }
        }
        Row {
            weeks.forEachIndexed { i, week ->
                Text(
                    if (i == weeks.lastIndex) AppText.text(R.string.text_now) else fmt.format(Date(week.weekStartMillis)),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.contentMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MonthlyWrappedCard(summary: MonthlySummary, unitSystem: UnitSystem) {
    val palette = MaterialTheme.glass
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cardLayer = rememberGraphicsLayer()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    cardLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(cardLayer)
                }
                .clip(GlassDefaults.CardShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            palette.backgroundTop,
                            palette.backgroundBottom,
                            palette.accent.copy(alpha = 0.25f)
                        )
                    )
                )
                .glassSurface(palette)
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        AppText.text(R.string.wrapped_title).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent
                    )
                    Text(
                        summary.monthLabel,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = palette.content
                    )
                }
                Text(
                    "DotShredzilla",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.contentMuted
                )
            }

            if (summary.sets == 0 && summary.workouts == 0) {
                Text(
                    AppText.text(R.string.wrapped_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.contentMuted
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WrappedStatBox(
                        label = AppText.text(R.string.text_training_days),
                        value = summary.workouts.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    WrappedStatBox(
                        label = AppText.text(R.string.text_sets),
                        value = summary.sets.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WrappedStatBox(
                        label = AppText.text(R.string.text_volume_value_777, unitSystem.weightUnit()),
                        value = if (summary.volumeKg > 0) compact(kgToDisplay(summary.volumeKg, unitSystem)) else "—",
                        modifier = Modifier.weight(1f)
                    )
                    WrappedStatBox(
                        label = AppText.text(R.string.text_time),
                        value = formatTrainingTime(summary.trainingMillis),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    summary.topMuscle?.let { top ->
                        GlassChip(text = AppText.text(R.string.wrapped_top_muscle, catalogText(top)), highlighted = true)
                    }
                    if (summary.prs > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                            Text(
                                "${summary.prs} PR",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.content
                            )
                        }
                    }
                }
            }
        }

        if (summary.sets > 0 || summary.workouts > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(GlassDefaults.ButtonHeight)
                    .glassSurface(palette, GlassDefaults.ControlShape)
                    .clickable(role = Role.Button) {
                        scope.launch {
                            shareImage(
                                context = context,
                                image = cardLayer.toImageBitmap().asAndroidBitmap(),
                                backgroundColor = palette.backgroundBottom.toArgb(),
                                chooserTitle = AppText.text(R.string.wrapped_share_chooser)
                            )
                        }
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, tint = palette.content, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    AppText.text(R.string.wrapped_share),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.content
                )
            }
        }
    }
}

@Composable
private fun WrappedStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.glass
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.content.copy(alpha = 0.06f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.contentMuted, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = palette.content)
    }
}

@Composable
private fun ExportCsvCard(hasData: Boolean, onExport: () -> Unit) {
    val palette = MaterialTheme.glass
    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            AppText.text(R.string.export_csv_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.content
        )
        Text(
            AppText.text(R.string.export_csv_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = palette.contentMuted
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(GlassDefaults.ButtonHeight)
                .glassSurface(palette, GlassDefaults.ControlShape)
                .clickable(enabled = hasData, role = Role.Button, onClick = onExport),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Download,
                contentDescription = null,
                tint = if (hasData) palette.accent else palette.contentMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                AppText.text(R.string.export_csv_button),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (hasData) palette.content else palette.contentMuted
            )
        }
    }
}
