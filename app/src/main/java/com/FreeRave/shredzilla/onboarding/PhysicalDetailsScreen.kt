package com.FreeRave.shredzilla.onboarding

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.mutableStateOf
import com.FreeRave.shredzilla.screens.settings.HealthQuestionCard
import com.FreeRave.shredzilla.screens.settings.LengthUnit
import com.FreeRave.shredzilla.services.HealthAccess
import com.FreeRave.shredzilla.services.HealthData
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.utils.formatHeight
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.onboarding.components.OnboardingScaffold
import com.FreeRave.shredzilla.onboarding.components.RulerPicker
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassIconBadge
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.ui.theme.ThemeManager
import com.FreeRave.shredzilla.ui.theme.glass

internal val AgeRange = 13..100
internal val HeightRangeCm = 120..230
internal val HeightRangeIn = 47..91
internal val WeightRangeKg = 30..250
internal val WeightRangeLb = 66..550
internal const val CM_PER_INCH = 2.54
internal const val LB_PER_KG = 2.20462

/** Starting points near typical values so most people only nudge the rulers a little. */
internal fun defaultHeightCm(gender: String?) = if (gender == "Female") 163 else 176
internal fun defaultWeightKg(gender: String?) = if (gender == "Female") 60 else 75

/**
 * Step 2 — age, height and weight on snapping rulers instead of free-text fields. Where [mustAskHealth]
 * is true, height and weight only show after a yes to saving body data, and never under 16; they're
 * then null, and so is the answer when it wasn't asked.
 */
@Composable
fun PhysicalDetailsScreen(
    onDetailsSubmitted: (age: Int, heightCm: Int?, weightKg: Int?, weightUnit: UnitSystem, lengthUnit: LengthUnit, healthAnswer: Boolean?) -> Unit,
    onBack: () -> Unit,
    isLoading: Boolean = false,
    mustAskHealth: Boolean = false
) {
    val gender = ThemeManager.currentGenderTheme
    var age      by rememberSaveable { mutableIntStateOf(25) }
    // Kept in centimetres and kilograms; the rulers show the chosen units, starting from the phone's region
    var heightCm by rememberSaveable { mutableIntStateOf(defaultHeightCm(gender)) }
    var weightKg by rememberSaveable { mutableIntStateOf(defaultWeightKg(gender)) }
    var lengthUnit by rememberSaveable { mutableStateOf(LengthUnit.forLocale()) }
    var weightUnit by rememberSaveable { mutableStateOf(UnitSystem.forLocale()) }
    val inches = lengthUnit == LengthUnit.INCHES
    val pounds = weightUnit == UnitSystem.IMPERIAL
    var healthAnswer by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val access = HealthData.access(healthAnswer, mustAskHealth, age)
    val askHealth = mustAskHealth && access != HealthAccess.TOO_YOUNG
    val bodyAllowed = access == HealthAccess.ALLOWED

    OnboardingScaffold(
        step = 2,
        title = AppText.text(R.string.text_tell_us_about_you),
        subtitle = AppText.text(R.string.text_swipe_the_rulers_we_use_this_to_personalise_your_progress_and_tar),
        ctaText = AppText.text(R.string.text_continue),
        ctaLoading = isLoading,
        onBack = onBack,
        ctaEnabled = access != HealthAccess.ASK,
        onCta = {
            onDetailsSubmitted(
                age, heightCm.takeIf { bodyAllowed }, weightKg.takeIf { bodyAllowed }, weightUnit, lengthUnit,
                healthAnswer.takeIf { askHealth }
            )
        }
    ) {
        MetricCard(Icons.Filled.Cake, AppText.text(R.string.text_age), age, AppText.text(R.string.text_years), AgeRange) { age = it }
        if (askHealth) HealthQuestionCard(answer = healthAnswer, onAnswer = { healthAnswer = it })
        if (bodyAllowed) {
            MetricCard(
                icon = Icons.Filled.Height,
                label = AppText.text(R.string.text_height),
                value = if (inches) Math.round(heightCm / CM_PER_INCH).toInt() else heightCm,
                unit = if (inches) "" else LengthUnit.CENTIMETRES.symbol,
                range = if (inches) HeightRangeIn else HeightRangeCm,
                display = { if (inches) formatHeight(Math.round(it * CM_PER_INCH).toInt(), LengthUnit.INCHES) else it.toString() },
                units = listOf(LengthUnit.CENTIMETRES.symbol, AppText.text(R.string.unit_feet_inches)),
                selectedUnit = if (inches) 1 else 0,
                onUnitChange = { lengthUnit = if (it == 1) LengthUnit.INCHES else LengthUnit.CENTIMETRES },
            ) { heightCm = if (inches) Math.round(it * CM_PER_INCH).toInt() else it }
            MetricCard(
                icon = Icons.Filled.MonitorWeight,
                label = AppText.text(R.string.text_weight),
                value = if (pounds) Math.round(weightKg * LB_PER_KG).toInt() else weightKg,
                unit = weightUnit.symbol,
                range = if (pounds) WeightRangeLb else WeightRangeKg,
                units = listOf(UnitSystem.METRIC.symbol, UnitSystem.IMPERIAL.symbol),
                selectedUnit = if (pounds) 1 else 0,
                onUnitChange = { weightUnit = if (it == 1) UnitSystem.IMPERIAL else UnitSystem.METRIC },
            ) { weightKg = if (pounds) Math.round(it / LB_PER_KG).toInt() else it }
            Text(
                AppText.text(R.string.text_you_can_change_units_any_time_in_settings_units),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.glass.contentMuted,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

/** One value on a snapping ruler; also used by Settings, About you. */
@Composable
internal fun MetricCard(
    icon: ImageVector,
    label: String,
    value: Int,
    unit: String,
    range: IntRange,
    display: (Int) -> String = { it.toString() },
    units: List<String> = emptyList(),
    selectedUnit: Int = 0,
    onUnitChange: (Int) -> Unit = {},
    onValueChange: (Int) -> Unit
) {
    val palette = MaterialTheme.glass
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(top = 16.dp, bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconBadge(painter = rememberVectorPainter(icon), size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = palette.contentMuted,
                modifier = Modifier.weight(1f)
            )
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    (slideInVertically { it * direction } + fadeIn()) togetherWith
                        (slideOutVertically { -it * direction } + fadeOut())
                },
                label = "${label}Value"
            ) { shown ->
                Text(
                    text = display(shown),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.content
                )
            }
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(text = unit, style = MaterialTheme.typography.titleSmall, color = palette.accent)
            }
        }
        if (units.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 70.dp, top = 6.dp)
            ) {
                units.forEachIndexed { index, name ->
                    GlassFilterChip(text = name, selected = index == selectedUnit, onClick = { onUnitChange(index) })
                }
            }
        }
        // Keyed by range so switching units rebuilds the ruler at the converted value
        androidx.compose.runtime.key(range) {
            RulerPicker(value = value.coerceIn(range), range = range, onValueChange = onValueChange)
        }
    }
}

@Preview
@Composable
private fun PhysicalDetailsPreview() {
    ShredzillaTheme {
        PhysicalDetailsScreen(onDetailsSubmitted = { _, _, _, _, _, _ -> }, onBack = {})
    }
}
