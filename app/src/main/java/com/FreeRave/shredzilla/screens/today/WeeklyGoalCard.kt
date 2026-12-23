package com.FreeRave.shredzilla.screens.today

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassChip
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.utils.DeloadOutcomeSummary
import com.FreeRave.shredzilla.utils.DeloadPeriod
import com.FreeRave.shredzilla.utils.DeloadRecommendation
import com.FreeRave.shredzilla.utils.DeloadSignalKind
import com.FreeRave.shredzilla.utils.DeloadStyle
import com.FreeRave.shredzilla.utils.ReadinessLevel
import com.FreeRave.shredzilla.utils.WeeklyProgress

fun DeloadStyle.localizedTitle(): String = when (this) {
    DeloadStyle.CLASSIC -> AppText.text(R.string.deload_style_classic)
    DeloadStyle.VOLUME_CUT -> AppText.text(R.string.deload_style_volume_cut)
    DeloadStyle.TECHNIQUE -> AppText.text(R.string.deload_style_technique)
}

fun DeloadStyle.localizedDescription(): String = when (this) {
    DeloadStyle.CLASSIC -> AppText.text(R.string.deload_style_classic_desc)
    DeloadStyle.VOLUME_CUT -> AppText.text(R.string.deload_style_volume_cut_desc)
    DeloadStyle.TECHNIQUE -> AppText.text(R.string.deload_style_technique_desc)
}

fun ReadinessLevel.localizedTitle(): String = when (this) {
    ReadinessLevel.FRESH -> AppText.text(R.string.readiness_fresh)
    ReadinessLevel.TIRED -> AppText.text(R.string.readiness_tired)
    ReadinessLevel.DRAINED -> AppText.text(R.string.readiness_drained)
}

/** This week's workouts against the weekly goal, streak, readiness check-in, and deload plan entry. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeklyGoalCard(
    progress: WeeklyProgress,
    onOpenDeloadPlan: () -> Unit,
    modifier: Modifier = Modifier,
    activePeriod: DeloadPeriod? = null,
    upcomingPeriod: DeloadPeriod? = null,
    todayReadiness: ReadinessLevel? = null,
    /** Null hides the check-in: body data isn't allowed on this account. */
    onReadinessChange: ((ReadinessLevel?) -> Unit)? = {},
    outcomeSummary: DeloadOutcomeSummary? = null,
    recommendation: DeloadRecommendation? = null,
    todayKey: String = com.FreeRave.shredzilla.utils.dateKeyOf(System.currentTimeMillis()),
    onOpenTraining: () -> Unit = {},
    onEditWeeklyGoal: () -> Unit = {}
) {
    val palette = MaterialTheme.glass
    val goal = progress.goal
    val periodDays = activePeriod?.takeIf { progress.isDeloadWeek }?.let { period ->
        runCatching {
            val start = LocalDate.parse(period.startDate)
            val total = (ChronoUnit.DAYS.between(start, LocalDate.parse(period.endDate)) + 1).toInt().coerceAtLeast(1)
            val day = (ChronoUnit.DAYS.between(start, LocalDate.parse(todayKey)) + 1).toInt().coerceIn(1, total)
            day to total
        }.getOrNull()
    }
    val ringLabel = when {
        periodDays != null -> AppText.text(R.string.deload_day_progress, periodDays.first, periodDays.second)
        progress.isDeloadWeek -> AppText.text(R.string.deload_workout_banner_title)
        goal != null -> "${progress.workoutsThisWeek}/$goal"
        else -> "${progress.workoutsThisWeek}"
    }
    val ringFraction = when {
        periodDays != null -> periodDays.first.toFloat() / periodDays.second
        progress.isDeloadWeek -> 0f
        goal == null || goal == 0 -> 0f
        else -> (progress.workoutsThisWeek.toFloat() / goal).coerceAtMost(1f)
    }

    GlassCard(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onEditWeeklyGoal)
                    .clearAndSetSemantics {
                        contentDescription = ringLabel
                        progressBarRangeInfo = ProgressBarRangeInfo(ringFraction, 0f..1f)
                    }
            ) {
                val fraction = ringFraction
                Canvas(Modifier.size(88.dp)) {
                    val stroke = 8.dp.toPx()
                    val inset = Offset(stroke / 2, stroke / 2)
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(palette.border.copy(alpha = 0.3f), 0f, 360f, false, inset, arcSize, style = Stroke(stroke))
                    drawArc(
                        Brush.sweepGradient(palette.accentGradient),
                        -90f, 360f * fraction, false, inset, arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                }
                Text(
                    ringLabel,
                    modifier = Modifier.padding(10.dp),
                    textAlign = TextAlign.Center,
                    style = if (progress.isDeloadWeek) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = palette.content
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    when {
                        progress.isDeloadWeek -> AppText.text(R.string.deload_workout_banner_title)
                        goal != null && progress.workoutsThisWeek >= goal -> AppText.text(R.string.text_weekly_goal_done)
                        else -> AppText.text(R.string.text_workouts_this_week)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.content
                )
                Text(
                    when {
                        progress.isDeloadWeek && activePeriod != null ->
                            AppText.text(R.string.deload_active_details, formatDeloadDate(activePeriod.endDate))
                        progress.isDeloadWeek ->
                            AppText.text(R.string.deload_streak_paused)
                        progress.streakWeeks > 0 ->
                            AppText.text(R.string.text_value_week_streak, progress.streakWeeks)
                        else ->
                            AppText.text(R.string.text_hit_your_goal_to_start_a_streak)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.contentMuted
                )
            }
            IconButton(onClick = onEditWeeklyGoal) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = AppText.text(R.string.weekly_goal_edit_action),
                    tint = palette.contentMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            if (!progress.isDeloadWeek) GlassChip(
                text = if (progress.deloadCycleWeeks > 0) {
                    AppText.text(R.string.text_week_value_value, progress.weeksSinceDeload + 1, progress.deloadCycleWeeks)
                } else {
                    AppText.text(R.string.deload_week_manual_chip, progress.weeksSinceDeload + 1)
                }
            )
            GlassFilterChip(
                text = when {
                    progress.isDeloadWeek -> AppText.text(R.string.deload_manage_action)
                    upcomingPeriod != null -> AppText.text(R.string.deload_manage_action)
                    else -> AppText.text(R.string.deload_plan_button)
                },
                selected = progress.isDeloadWeek,
                onClick = onOpenDeloadPlan,
                modifier = Modifier.heightIn(min = 48.dp)
            )
            if (upcomingPeriod != null && !progress.isDeloadWeek) {
                GlassChip(
                    text = AppText.text(R.string.deload_scheduled_chip, formatDeloadWindow(upcomingPeriod)),
                    highlighted = true
                )
            }
        }

        if (progress.isDeloadWeek) {
            Text(AppText.text(R.string.deload_streak_paused), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
            com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton(AppText.text(R.string.deload_training_action), onOpenTraining)
        } else if (outcomeSummary != null && outcomeSummary.comebackSessions == 0) {
            Text(AppText.text(R.string.deload_return_ready_title), fontWeight = FontWeight.Bold, color = palette.content)
            Text(AppText.text(R.string.deload_return_ready_body), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
            com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton(AppText.text(R.string.deload_training_action), onOpenTraining)
        }

        // Quick optional readiness check-in so subjective fatigue pairs with training metrics
        if (onReadinessChange != null) HorizontalDivider(color = palette.border.copy(alpha = 0.22f))
        if (onReadinessChange != null) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                AppText.text(R.string.readiness_checkin_title),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.contentMuted
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                ReadinessLevel.entries.forEach { level ->
                    val selected = todayReadiness == level
                    GlassFilterChip(
                        text = level.localizedTitle(),
                        selected = selected,
                        onClick = { onReadinessChange(if (selected) null else level) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            if (recommendation?.kind == DeloadSignalKind.NOT_ENOUGH_DATA && todayReadiness == null && !progress.isDeloadWeek) {
                Text(
                    AppText.text(R.string.deload_signal_not_enough_data),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.contentMuted
                )
            }
        }

        if (outcomeSummary != null && !progress.isDeloadWeek) {
            HorizontalDivider(color = palette.border.copy(alpha = 0.22f))
            Text(
                AppText.text(
                    R.string.deload_outcome_summary,
                    outcomeSummary.loadDropPercent,
                    outcomeSummary.comebackSessions
                ),
                style = MaterialTheme.typography.bodySmall,
                color = palette.accent
            )
        }
    }
}

/**
 * Transparent, multi-signal deload suggestion card explaining *why* a lighter week is suggested
 * (performance dip, personal volume jump, low readiness, cycle due, or high 7-day muscle volume).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeloadReminderCard(
    recommendation: DeloadRecommendation,
    onPreviewPlan: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.glass
    val title = when (recommendation.kind) {
        DeloadSignalKind.PERFORMANCE_AND_VOLUME,
        DeloadSignalKind.PERFORMANCE_DIP -> AppText.text(R.string.deload_signal_perf_title)
        DeloadSignalKind.SUBJECTIVE_FATIGUE -> AppText.text(R.string.deload_signal_readiness_title)
        DeloadSignalKind.VOLUME_SPIKE,
        DeloadSignalKind.HIGH_HEATMAP_LOAD -> AppText.text(R.string.deload_fatigue_title)
        else -> AppText.text(R.string.text_time_for_a_deload_week)
    }
    val body = when (recommendation.kind) {
        DeloadSignalKind.PERFORMANCE_AND_VOLUME ->
            AppText.text(R.string.deload_signal_perf_and_vol_body, recommendation.dippedExercises, recommendation.volumeDeltaPercent)
        DeloadSignalKind.PERFORMANCE_DIP ->
            AppText.text(R.string.deload_signal_perf_body, recommendation.dippedExercises)
        DeloadSignalKind.VOLUME_SPIKE ->
            AppText.text(R.string.deload_signal_vol_body, recommendation.volumeDeltaPercent)
        DeloadSignalKind.SUBJECTIVE_FATIGUE ->
            AppText.text(R.string.deload_signal_readiness_body)
        DeloadSignalKind.HIGH_HEATMAP_LOAD ->
            AppText.text(R.string.deload_fatigue_body, recommendation.fatiguedMuscles)
        else ->
            AppText.text(R.string.deload_signal_cycle_body, recommendation.hardWeeks)
    }

    GlassCard(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SelfImprovement, contentDescription = null, tint = palette.accent)
            Spacer(Modifier.width(10.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.content
            )
        }
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.contentMuted
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            GlassFilterChip(text = AppText.text(R.string.deload_preview_cta), selected = true, onClick = onPreviewPlan)
            TextButton(onClick = onDismiss) { Text(AppText.text(R.string.text_not_now), color = palette.contentMuted) }
        }
    }
}
