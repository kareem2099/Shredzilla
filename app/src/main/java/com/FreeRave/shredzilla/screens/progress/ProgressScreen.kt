package com.FreeRave.shredzilla.screens.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.models.catalogNameForId
import com.FreeRave.shredzilla.pro.ProPill
import com.FreeRave.shredzilla.composables.ProgressChartCanvas
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassChip
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassIconBadge
import com.FreeRave.shredzilla.ui.glass.GlassTopBar
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.viewmodels.MainViewModel
import kotlin.math.roundToInt

/**
 * Progress hub: everything about how your training is trending — strength/volume chart,
 * Pro training stats (heatmap, 1RM, 8-week trends, Wrapped, CSV), history, PRs, body measurements,
 * and your 40 • DSZ badges.
 */
@Composable
fun ProgressScreen(
    analyticsGraphData: Map<String, List<MainViewModel.ChartDataPoint>>,
    isAnalyticsLoading: Boolean,
    workoutCount: Int,
    recordCount: Int,
    measurementCount: Int,
    badgeSummary: String,
    onOpenHistory: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenBody: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenBadges: () -> Unit,
    modifier: Modifier = Modifier
) {
    val featured = remember(analyticsGraphData) {
        analyticsGraphData.entries.maxByOrNull { it.value.size }?.takeIf { it.value.size > 1 }
    }

    Column(modifier = modifier.fillMaxSize()) {
        GlassTopBar(title = AppText.text(R.string.text_progress))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "progressChart") {
                ProgressChartCard(
                    exerciseName = featured?.key?.toDisplayName(),
                    dataPoints = featured?.value,
                    isLoading = isAnalyticsLoading
                )
            }
            item(key = "trainingStats") {
                ProgressNavCard(
                    icon = Icons.Filled.Insights,
                    title = AppText.text(R.string.text_training_stats),
                    subtitle = AppText.text(R.string.text_sets_per_muscle_strength_trend_and_weekly_volume),
                    onClick = onOpenStats,
                    badge = { ProPill() }
                )
            }
            item(key = "shortcuts") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProgressShortcutTile(
                        icon = Icons.Filled.History,
                        title = AppText.text(R.string.text_history),
                        subtitle = AppText.quantity(R.plurals.count_workouts, workoutCount),
                        onClick = onOpenHistory,
                        modifier = Modifier.weight(1f)
                    )
                    ProgressShortcutTile(
                        icon = Icons.Filled.EmojiEvents,
                        title = AppText.text(R.string.text_records),
                        subtitle = AppText.quantity(R.plurals.count_exercises, recordCount),
                        onClick = onOpenRecords,
                        modifier = Modifier.weight(1f)
                    )
                    ProgressShortcutTile(
                        icon = Icons.Filled.Straighten,
                        title = AppText.text(R.string.text_body),
                        subtitle = AppText.quantity(R.plurals.count_entries, measurementCount),
                        onClick = onOpenBody,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item(key = "badges") {
                ProgressNavCard(
                    icon = Icons.Filled.MilitaryTech,
                    title = AppText.text(R.string.text_badges),
                    subtitle = badgeSummary.ifBlank { AppText.text(R.string.text_milestones_strength_clubs_and_events) },
                    onClick = onOpenBadges
                )
            }
        }
    }
}

private fun String.toDisplayName(): String =
    catalogNameForId(this) ?: split('_').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

private fun trendPercent(points: List<MainViewModel.ChartDataPoint>): Int? {
    val first = points.first().totalVolume
    if (first <= 0.0) return null
    return ((points.last().totalVolume - first) / first * 100).roundToInt()
}

@Composable
private fun ProgressChartCard(
    exerciseName: String?,
    dataPoints: List<MainViewModel.ChartDataPoint>?,
    isLoading: Boolean
) {
    val palette = MaterialTheme.glass
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    AppText.text(R.string.text_progress),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.content
                )
                Text(
                    text = exerciseName?.let { AppText.text(R.string.text_value_volume_per_session, catalogText(it)) }
                        ?: AppText.text(R.string.text_your_training_volume_over_time),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.contentMuted
                )
            }
            dataPoints?.let { trendPercent(it) }?.let { change ->
                GlassChip(text = "${if (change >= 0) "+" else ""}$change%", highlighted = change >= 0)
            }
        }
        when {
            isLoading -> Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = palette.accent)
            }
            dataPoints != null -> ProgressChartCanvas(dataPoints, Modifier.fillMaxWidth().height(160.dp))
            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                GlassIconBadge(painter = rememberVectorPainter(Icons.Filled.Insights), size = 48.dp)
                Spacer(Modifier.width(14.dp))
                Text(
                    text = AppText.text(R.string.text_log_a_couple_of_workouts_and_your_progress_chart_shows_up_here),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.contentMuted
                )
            }
        }
    }
}

@Composable
private fun ProgressNavCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    badge: (@Composable () -> Unit)? = null
) {
    val palette = MaterialTheme.glass
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GlassDefaults.CardShape)
            .clickable(onClick = onClick),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconBadge(painter = rememberVectorPainter(icon), size = 52.dp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
                    badge?.invoke()
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.contentMuted)
        }
    }
}

@Composable
private fun ProgressShortcutTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.glass
    GlassCard(
        modifier = modifier
            .clip(GlassDefaults.CardShape)
            .clickable(onClick = onClick),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassIconBadge(painter = rememberVectorPainter(icon), size = 44.dp)
        Column {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
