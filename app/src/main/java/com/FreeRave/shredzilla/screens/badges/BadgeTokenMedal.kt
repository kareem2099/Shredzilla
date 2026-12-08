package com.FreeRave.shredzilla.screens.badges

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.badges.Badge
import com.FreeRave.shredzilla.badges.BadgeIds
import com.FreeRave.shredzilla.badges.BadgeStatus
import com.FreeRave.shredzilla.badges.BadgeTier
import com.FreeRave.shredzilla.badges.FOUNDING
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.ui.theme.glass
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Minimal geometric token medal for DotShredzilla (`• DSZ`), inspired by Apple Watch & Strava:
 * - BRONZE: double-ring metallic disc
 * - SILVER: smooth rounded hexagon
 * - GOLD: clean athletic shield
 * - SPECIAL: rounded 8-point crest with soft outer glow
 */
@Composable
fun BadgeTokenMedal(status: BadgeStatus, size: Int, modifier: Modifier = Modifier) {
    val palette = MaterialTheme.glass
    val tier = status.badge.tier
    val colors = tier.colors()
    val earned = status.isEarned
    val icon = badgeVectorIcon(status.badge)
    val microCode = badgeMicroCode(status.badge)
    val showMark = size >= 52

    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) / 2f

            if (earned) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.first().copy(alpha = if (tier == BadgeTier.SPECIAL) 0.42f else 0.30f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = r * 1.12f
                    ),
                    radius = r * 1.12f,
                    center = Offset(cx, cy)
                )
            }

            val outerStroke = (r * 0.085f).coerceAtLeast(1.8.dp.toPx())
            val outerR = r - outerStroke
            val innerR = outerR - outerStroke * 1.55f

            val fillBrush = if (earned) {
                Brush.linearGradient(
                    colors = listOf(colors.first().copy(alpha = 0.24f), colors.last().copy(alpha = 0.10f)),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            } else {
                Brush.linearGradient(listOf(palette.fill, palette.fill))
            }

            val borderBrush = if (earned) {
                Brush.linearGradient(colors = colors, start = Offset(0f, 0f), end = Offset(w, h))
            } else {
                Brush.linearGradient(listOf(palette.border.copy(alpha = 0.45f), palette.border.copy(alpha = 0.25f)))
            }

            val innerHairline = if (earned) {
                colors.first().copy(alpha = 0.32f)
            } else {
                palette.border.copy(alpha = 0.16f)
            }

            when (tier) {
                BadgeTier.BRONZE -> {
                    drawCircle(brush = fillBrush, radius = outerR, center = Offset(cx, cy))
                    drawCircle(brush = borderBrush, radius = outerR, center = Offset(cx, cy), style = Stroke(width = outerStroke))
                    drawCircle(color = innerHairline, radius = innerR, center = Offset(cx, cy), style = Stroke(width = 1.dp.toPx()))
                }
                BadgeTier.SILVER -> {
                    val outerHex = roundedPolygonPath(cx, cy, outerR, sides = 6, cornerFraction = 0.24f, startAngleDeg = -90.0)
                    val innerHex = roundedPolygonPath(cx, cy, innerR, sides = 6, cornerFraction = 0.24f, startAngleDeg = -90.0)
                    drawPath(outerHex, brush = fillBrush)
                    drawPath(outerHex, brush = borderBrush, style = Stroke(width = outerStroke, join = StrokeJoin.Round, cap = StrokeCap.Round))
                    drawPath(innerHex, color = innerHairline, style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round))
                }
                BadgeTier.GOLD -> {
                    val outerShield = minimalShieldPath(cx, cy, outerR)
                    val innerShield = minimalShieldPath(cx, cy, innerR)
                    drawPath(outerShield, brush = fillBrush)
                    drawPath(outerShield, brush = borderBrush, style = Stroke(width = outerStroke, join = StrokeJoin.Round, cap = StrokeCap.Round))
                    drawPath(innerShield, color = innerHairline, style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round))
                }
                BadgeTier.SPECIAL -> {
                    val outerOct = roundedPolygonPath(cx, cy, outerR, sides = 8, cornerFraction = 0.22f, startAngleDeg = -67.5)
                    val innerOct = roundedPolygonPath(cx, cy, innerR, sides = 8, cornerFraction = 0.22f, startAngleDeg = -67.5)
                    drawPath(outerOct, brush = fillBrush)
                    drawPath(outerOct, brush = borderBrush, style = Stroke(width = outerStroke, join = StrokeJoin.Round, cap = StrokeCap.Round))
                    drawPath(innerOct, color = innerHairline, style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round))
                }
            }
        }

        val iconTint = if (earned) colors.first() else palette.contentMuted
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.alpha(if (earned) 1f else 0.34f)
        ) {
            if (showMark && size >= 96 && microCode != null) {
                Text(
                    text = microCode,
                    fontSize = (size * 0.105f).sp,
                    lineHeight = (size * 0.11f).sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp,
                    color = iconTint
                )
                Spacer(Modifier.height(2.dp))
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size((size * if (showMark) 0.36f else 0.48f).dp)
            )
            if (showMark) {
                Spacer(Modifier.height((size * 0.02f).dp))
                Text(
                    text = "• DSZ",
                    fontSize = (size * 0.125f).coerceAtLeast(7.5f).sp,
                    lineHeight = (size * 0.13f).coerceAtLeast(8f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    color = if (earned) colors.first().copy(alpha = 0.92f) else palette.contentMuted
                )
            }
        }

        if (!earned && size >= 44) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = AppText.text(R.string.extra_locked),
                tint = palette.contentMuted,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size * 0.24f).dp)
            )
        }
    }
}

private fun badgeVectorIcon(badge: Badge): ImageVector = when {
    badge.id.startsWith("supplement_") -> Icons.Filled.Medication
    badge.id == "first_set" -> Icons.Filled.FitnessCenter
    badge.id == "first_workout" -> Icons.Filled.Flag
    badge.id == "days_10" -> Icons.Filled.CalendarMonth
    badge.id == "days_50" -> Icons.Filled.EventAvailable
    badge.id == "days_100" -> Icons.Filled.WorkspacePremium
    badge.id == "sets_500" -> Icons.Filled.Layers
    badge.id == "sets_2500" -> Icons.Filled.Architecture
    badge.id == "split_starter" -> Icons.Filled.ViewAgenda
    badge.id == "split_week" -> Icons.Filled.Loop
    badge.id == BadgeIds.SUPERSET -> Icons.Filled.Link
    badge.id == "one_side" -> Icons.Filled.SwapHoriz
    badge.id == "tempo" -> Icons.Filled.Timer
    badge.id == "weighted_bw" -> Icons.Filled.AccessibilityNew
    badge.id == BadgeIds.POCKET_LOGGER -> Icons.Filled.NotificationsActive
    badge.id == "early_bird" -> Icons.Filled.WbSunny
    badge.id == "night_owl" -> Icons.Filled.DarkMode
    badge.id == "first_pr" -> Icons.Filled.EmojiEvents
    badge.id == "prs_25" -> Icons.AutoMirrored.Filled.TrendingUp
    badge.id.startsWith("club_") -> Icons.Filled.MilitaryTech
    badge.id == "ten_tonnes" -> Icons.Filled.Scale
    badge.id == "goal_week" -> Icons.Filled.CheckCircle
    badge.id == "streak_4" -> Icons.Filled.LocalFireDepartment
    badge.id == "streak_12" -> Icons.Filled.Bolt
    badge.id == "streak_26" -> Icons.Filled.AutoAwesome
    badge.id == "deload" -> Icons.Filled.SelfImprovement
    badge.id == "deload_trained" -> Icons.Filled.BatteryChargingFull
    badge.id == "deload_3" -> Icons.Filled.Balance
    badge.id == "deload_comeback" -> Icons.Filled.RocketLaunch
    badge.id == "deload_6" -> Icons.Filled.Verified
    badge.id == "first_measure" -> Icons.Filled.Straighten
    badge.id == "measure_10" -> Icons.Filled.Insights
    badge.id == "measure_90" -> Icons.Filled.Timeline
    badge.id == FOUNDING -> Icons.Filled.Star
    badge.id == "pro_life" -> Icons.Filled.WorkspacePremium
    badge.id == "supporter_1" -> Icons.Filled.Favorite
    badge.id == "supporter_3" -> Icons.Filled.VolunteerActivism
    badge.id == "supporter_10" -> Icons.Filled.Diamond
    badge.id.startsWith("event_") -> Icons.Filled.Celebration
    else -> Icons.Filled.EmojiEvents
}

/** Compact milestone code shown inside the large detail token for numbered/tiered badges. */
private fun badgeMicroCode(badge: Badge): String? = when {
    badge.id == FOUNDING && badge.title.contains('#') -> "#${badge.title.substringAfter('#')}"
    badge.id == "days_10" -> "10D"
    badge.id == "days_50" -> "50D"
    badge.id == "days_100" -> "100D"
    badge.id == "sets_500" -> "500"
    badge.id == "sets_2500" -> "2.5K"
    badge.id == "prs_25" -> "25 PR"
    badge.id.startsWith("club_") -> badge.title.substringBefore(' ')
    badge.id == "ten_tonnes" -> "10T"
    badge.id == "streak_4" -> "4W"
    badge.id == "streak_12" -> "12W"
    badge.id == "streak_26" -> "26W"
    badge.id == "deload_3" -> "3×"
    badge.id == "deload_6" -> "6×"
    badge.id == "measure_10" -> "10×"
    badge.id == "measure_90" -> "90D"
    else -> null
}

/** Smooth regular polygon with quadratic-bezier rounded vertices. */
private fun roundedPolygonPath(
    cx: Float,
    cy: Float,
    radius: Float,
    sides: Int,
    cornerFraction: Float,
    startAngleDeg: Double
): Path {
    val pts = Array(sides) { i ->
        val angle = (startAngleDeg + i * 360.0 / sides) * PI / 180.0
        Offset(cx + (radius * cos(angle)).toFloat(), cy + (radius * sin(angle)).toFloat())
    }
    return Path().apply {
        for (i in 0 until sides) {
            val prev = pts[(i - 1 + sides) % sides]
            val curr = pts[i]
            val next = pts[(i + 1) % sides]
            val start = Offset(
                curr.x + (prev.x - curr.x) * cornerFraction,
                curr.y + (prev.y - curr.y) * cornerFraction
            )
            val end = Offset(
                curr.x + (next.x - curr.x) * cornerFraction,
                curr.y + (next.y - curr.y) * cornerFraction
            )
            if (i == 0) moveTo(start.x, start.y) else lineTo(start.x, start.y)
            quadraticTo(curr.x, curr.y, end.x, end.y)
        }
        close()
    }
}

/** Minimal geometric athletic shield silhouette centered at (cx, cy). */
private fun minimalShieldPath(cx: Float, cy: Float, r: Float): Path {
    val top = cy - r * 0.92f
    val shoulderY = cy - r * 0.72f
    val midY = cy + r * 0.16f
    val bottom = cy + r * 0.98f
    val halfW = r * 0.86f
    return Path().apply {
        moveTo(cx, top)
        quadraticTo(cx + halfW * 0.52f, top, cx + halfW, shoulderY)
        lineTo(cx + halfW * 0.94f, midY)
        quadraticTo(cx + halfW * 0.80f, cy + r * 0.68f, cx, bottom)
        quadraticTo(cx - halfW * 0.80f, cy + r * 0.68f, cx - halfW * 0.94f, midY)
        lineTo(cx - halfW, shoulderY)
        quadraticTo(cx - halfW * 0.52f, top, cx, top)
        close()
    }
}
