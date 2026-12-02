package com.FreeRave.shredzilla.screens.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.utils.MuscleHeat
import com.FreeRave.shredzilla.utils.RecoveryStatus

private val FatiguedColor = Color(0xFFFF5A5F)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuscleHeatmapCard(
    heatmap: List<MuscleHeat>,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.glass
    val heatByMuscle = remember(heatmap) { heatmap.associateBy { it.muscle } }
    var selectedMuscle by remember { mutableStateOf<String?>(null) }

    fun colorFor(muscle: String): Color {
        val item = heatByMuscle[muscle] ?: return palette.content.copy(alpha = 0.10f)
        return when (item.status) {
            RecoveryStatus.FRESH -> palette.content.copy(alpha = 0.10f)
            RecoveryStatus.ACTIVE -> lerp(palette.accent.copy(alpha = 0.35f), palette.accent, item.intensity.coerceIn(0.25f, 1f))
            RecoveryStatus.FATIGUED -> lerp(palette.accent, FatiguedColor, 0.72f)
        }
    }

    GlassCard(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            AppText.text(R.string.heatmap_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.content
        )
        Text(
            AppText.text(R.string.heatmap_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = palette.contentMuted
        )

        // Front & Back body map side-by-side
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BodyMapColumn(
                label = AppText.text(R.string.heatmap_front),
                isBack = false,
                selectedMuscle = selectedMuscle,
                colorFor = ::colorFor,
                neutralColor = palette.content.copy(alpha = 0.12f),
                highlightStroke = palette.content,
                modifier = Modifier.weight(1f)
            )
            BodyMapColumn(
                label = AppText.text(R.string.heatmap_back),
                isBack = true,
                selectedMuscle = selectedMuscle,
                colorFor = ::colorFor,
                neutralColor = palette.content.copy(alpha = 0.12f),
                highlightStroke = palette.content,
                modifier = Modifier.weight(1f)
            )
        }

        // Legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(palette.content.copy(alpha = 0.18f), AppText.text(R.string.heatmap_status_fresh))
            LegendDot(palette.accent, AppText.text(R.string.heatmap_status_active))
            LegendDot(FatiguedColor, AppText.text(R.string.heatmap_status_fatigued))
        }

        // Interactive muscle summary chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            heatmap.forEach { item ->
                val isSelected = selectedMuscle == item.muscle
                val statusLabel = when (item.status) {
                    RecoveryStatus.FRESH -> AppText.text(R.string.heatmap_status_fresh)
                    RecoveryStatus.ACTIVE -> "${item.sets7d}"
                    RecoveryStatus.FATIGUED -> "${item.sets7d} 🔥"
                }
                GlassFilterChip(
                    text = "${catalogText(item.muscle)} · $statusLabel",
                    selected = isSelected,
                    onClick = { selectedMuscle = if (isSelected) null else item.muscle }
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.glass.contentMuted)
    }
}

@Composable
private fun BodyMapColumn(
    label: String,
    isBack: Boolean,
    selectedMuscle: String?,
    colorFor: (String) -> Color,
    neutralColor: Color,
    highlightStroke: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            drawBodySilhouette(
                isBack = isBack,
                selectedMuscle = selectedMuscle,
                colorFor = colorFor,
                neutralColor = neutralColor,
                highlightStroke = highlightStroke
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.glass.contentMuted,
            textAlign = TextAlign.Center
        )
    }
}

private fun DrawScope.drawBodySilhouette(
    isBack: Boolean,
    selectedMuscle: String?,
    colorFor: (String) -> Color,
    neutralColor: Color,
    highlightStroke: Color
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val u = minOf(w / 100f, h / 160f)

    fun region(muscle: String, left: Float, top: Float, width: Float, height: Float, radius: Float = 6f) {
        val rectTopLeft = Offset(cx + left * u, top * u)
        val rectSize = Size(width * u, height * u)
        val corner = CornerRadius(radius * u, radius * u)
        drawRoundRect(color = colorFor(muscle), topLeft = rectTopLeft, size = rectSize, cornerRadius = corner)
        if (selectedMuscle == muscle) {
            drawRoundRect(
                color = highlightStroke,
                topLeft = rectTopLeft,
                size = rectSize,
                cornerRadius = corner,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }

    // Head & neck (neutral)
    drawCircle(color = neutralColor, radius = 10f * u, center = Offset(cx, 14f * u))
    drawRoundRect(
        color = neutralColor,
        topLeft = Offset(cx - 4.5f * u, 24f * u),
        size = Size(9f * u, 7f * u),
        cornerRadius = CornerRadius(3f * u, 3f * u)
    )

    // Shoulders (delts) — visible on both front & back
    region("Shoulders", left = -28f, top = 31f, width = 11f, height = 14f, radius = 5.5f)
    region("Shoulders", left = 17f, top = 31f, width = 11f, height = 14f, radius = 5.5f)

    if (!isBack) {
        // Front torso: Chest + Core
        region("Chest", left = -16f, top = 32f, width = 15f, height = 18f, radius = 5f)
        region("Chest", left = 1f, top = 32f, width = 15f, height = 18f, radius = 5f)
        region("Core", left = -12f, top = 52f, width = 24f, height = 28f, radius = 5f)

        // Upper arms: Biceps
        region("Biceps", left = -29f, top = 47f, width = 10f, height = 20f, radius = 4.5f)
        region("Biceps", left = 19f, top = 47f, width = 10f, height = 20f, radius = 4.5f)
    } else {
        // Back torso: Upper & mid Back + Lower Back
        region("Back", left = -16f, top = 31f, width = 32f, height = 27f, radius = 6f)
        region("Back", left = -12f, top = 60f, width = 24f, height = 19f, radius = 5f)

        // Upper arms: Triceps
        region("Triceps", left = -29f, top = 47f, width = 10f, height = 20f, radius = 4.5f)
        region("Triceps", left = 19f, top = 47f, width = 10f, height = 20f, radius = 4.5f)
    }

    // Forearms (both views)
    region("Forearms", left = -31f, top = 69f, width = 8.5f, height = 22f, radius = 4f)
    region("Forearms", left = 22.5f, top = 69f, width = 8.5f, height = 22f, radius = 4f)

    // Legs (Quads + Calves on front; Glutes + Hamstrings + Calves on back)
    if (isBack) {
        region("Legs", left = -14f, top = 81f, width = 13f, height = 14f, radius = 5.5f)
        region("Legs", left = 1f, top = 81f, width = 13f, height = 14f, radius = 5.5f)
        region("Legs", left = -14f, top = 97f, width = 12f, height = 26f, radius = 5f)
        region("Legs", left = 2f, top = 97f, width = 12f, height = 26f, radius = 5f)
    } else {
        region("Legs", left = -14f, top = 83f, width = 12.5f, height = 39f, radius = 5.5f)
        region("Legs", left = 1.5f, top = 83f, width = 12.5f, height = 39f, radius = 5.5f)
    }
    // Lower legs (Calves)
    region("Legs", left = -13f, top = 125f, width = 10.5f, height = 28f, radius = 4.5f)
    region("Legs", left = 2.5f, top = 125f, width = 10.5f, height = 28f, radius = 4.5f)
}
