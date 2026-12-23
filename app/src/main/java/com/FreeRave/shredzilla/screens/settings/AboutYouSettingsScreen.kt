package com.FreeRave.shredzilla.screens.settings

import com.FreeRave.shredzilla.localization.catalogText

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.onboarding.AgeRange
import com.FreeRave.shredzilla.onboarding.CM_PER_INCH
import com.FreeRave.shredzilla.onboarding.HeightRangeCm
import com.FreeRave.shredzilla.onboarding.HeightRangeIn
import com.FreeRave.shredzilla.onboarding.LB_PER_KG
import com.FreeRave.shredzilla.onboarding.MetricCard
import com.FreeRave.shredzilla.onboarding.WeightRangeKg
import com.FreeRave.shredzilla.onboarding.WeightRangeLb
import com.FreeRave.shredzilla.onboarding.defaultHeightCm
import com.FreeRave.shredzilla.onboarding.defaultWeightKg
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassFootnote
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.glass.GlassSubpageScaffold
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.utils.formatHeight

private val Genders = listOf("Male", "Female")
private const val DEFAULT_AGE = 25

/**
 * The answers from onboarding's first two steps: gender (which also picks the palette), age,
 * height and weight. Shown in the account's units; values are kept in centimetres and kilograms.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutYouSettingsScreen(
    gender: String?,
    age: Int?,
    heightCm: Int?,
    weightKg: Int?,
    weightUnit: UnitSystem,
    lengthUnit: LengthUnit,
    /** False hides height and weight, and saves them as null (left alone). */
    bodyAllowed: Boolean = true,
    onSave: (gender: String, age: Int, heightCm: Int?, weightKg: Int?) -> Unit,
    onNavigateBack: () -> Unit
) {
    var chosenGender by rememberSaveable { mutableStateOf(gender ?: Genders.first()) }
    var chosenAge by rememberSaveable { mutableIntStateOf(age ?: DEFAULT_AGE) }
    var chosenHeightCm by rememberSaveable { mutableIntStateOf(heightCm ?: defaultHeightCm(gender)) }
    var chosenWeightKg by rememberSaveable { mutableIntStateOf(weightKg ?: defaultWeightKg(gender)) }
    val inches = lengthUnit == LengthUnit.INCHES
    val pounds = weightUnit == UnitSystem.IMPERIAL
    val palette = MaterialTheme.glass

    GlassSubpageScaffold(
        title = AppText.text(R.string.text_about_you),
        eyebrow = AppText.text(R.string.text_settings),
        onBack = onNavigateBack,
        bottomBar = {
            GlassPrimaryButton(text = AppText.text(R.string.text_save), onClick = { onSave(chosenGender, chosenAge, chosenHeightCm.takeIf { bodyAllowed }, chosenWeightKg.takeIf { bodyAllowed }) })
        }
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(AppText.text(R.string.text_gender), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
            Spacer(Modifier.height(4.dp))
            Text(AppText.text(R.string.text_also_picks_the_app_s_colors), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Genders.forEach { option ->
                    GlassFilterChip(text = catalogText(option), selected = option == chosenGender, onClick = { chosenGender = option })
                }
            }
        }
        MetricCard(Icons.Filled.Cake, AppText.text(R.string.text_age), chosenAge, AppText.text(R.string.text_years), AgeRange) { chosenAge = it }
        if (bodyAllowed) {
            MetricCard(
                icon = Icons.Filled.Height,
                label = AppText.text(R.string.text_height),
                value = if (inches) Math.round(chosenHeightCm / CM_PER_INCH).toInt() else chosenHeightCm,
                unit = if (inches) "" else LengthUnit.CENTIMETRES.symbol,
                range = if (inches) HeightRangeIn else HeightRangeCm,
                display = { if (inches) formatHeight(Math.round(it * CM_PER_INCH).toInt(), LengthUnit.INCHES) else it.toString() },
            ) { chosenHeightCm = if (inches) Math.round(it * CM_PER_INCH).toInt() else it }
            MetricCard(
                icon = Icons.Filled.MonitorWeight,
                label = AppText.text(R.string.text_weight),
                value = if (pounds) Math.round(chosenWeightKg * LB_PER_KG).toInt() else chosenWeightKg,
                unit = weightUnit.symbol,
                range = if (pounds) WeightRangeLb else WeightRangeKg,
            ) { chosenWeightKg = if (pounds) Math.round(it / LB_PER_KG).toInt() else it }
        }
        GlassFootnote(AppText.text(R.string.text_units_are_in_settings_units_to_track_your_weight_over_time_log_it))
    }
}

/** "Male · 25 · 176 cm · 75 kg" for the Settings row; null when nothing is known yet. */
fun aboutYouSummary(gender: String?, age: Int?, heightCm: Int?, weightKg: Int?, weightUnit: UnitSystem, lengthUnit: LengthUnit): String? {
    val parts = listOfNotNull(
        gender?.let(::catalogText),
        age?.let { "$it" },
        heightCm?.let { formatHeight(it, lengthUnit) },
        weightKg?.let { if (weightUnit == UnitSystem.IMPERIAL) "${Math.round(it * LB_PER_KG)} ${UnitSystem.IMPERIAL.symbol}" else "$it ${UnitSystem.METRIC.symbol}" },
    )
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@Preview
@Composable
private fun AboutYouSettingsPreview() {
    ShredzillaTheme {
        AboutYouSettingsScreen(
            gender = "Male", age = 25, heightCm = 176, weightKg = 75,
            weightUnit = UnitSystem.METRIC, lengthUnit = LengthUnit.CENTIMETRES,
            onSave = { _, _, _, _ -> }, onNavigateBack = {}
        )
    }
}
