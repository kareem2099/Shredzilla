package com.FreeRave.shredzilla.utils

import com.FreeRave.shredzilla.localization.catalogText

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import com.FreeRave.shredzilla.models.BodyMeasurement
import com.FreeRave.shredzilla.models.MeasurementSite
import com.FreeRave.shredzilla.models.MeasurementSlot
import com.FreeRave.shredzilla.models.Side
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.screens.settings.LengthUnit
import kotlin.math.abs

private const val WEIGHT_NOISE_KG = 0.5
private const val LENGTH_NOISE_CM = 0.5
private const val IMBALANCE_WORTH_MENTIONING_CM = 2.0

/** Good = the change people usually train for (bigger arms, smaller waist); null = neither. */
enum class InsightTone { GOOD, WATCH, NEUTRAL }

data class BodyChange(val label: String, val change: String, val tone: InsightTone)

/** What changed and what it likely means, from the user's own measurements. */
data class BodyInsights(
    val verdict: String?,
    val changes: List<BodyChange>,
    val sinceFirst: List<BodyChange>,
    val firstDateMillis: Long?,
    val imbalance: String?
)

/** Average of the sides measured for [site] in [m], e.g. both arms. */
private fun siteAverage(m: BodyMeasurement, site: MeasurementSite): Double? =
    site.slots.mapNotNull { m.valueOf(it) }.takeIf { it.isNotEmpty() }?.average()

/** Sites summarised in insights; growth is the goal everywhere except the waist. */
private val TrackedSites = listOf(
    MeasurementSite.WAIST, MeasurementSite.CHEST, MeasurementSite.ARM_FLEXED, MeasurementSite.FOREARM,
    MeasurementSite.THIGH, MeasurementSite.CALF
)

private fun changes(from: BodyMeasurement, to: BodyMeasurement, unitSystem: UnitSystem, lengthUnit: LengthUnit): List<BodyChange> = buildList {
    val fromKg = from.bodyWeightKg
    val toKg = to.bodyWeightKg
    if (fromKg != null && toKg != null && abs(toKg - fromKg) >= WEIGHT_NOISE_KG) {
        val diff = kgToDisplay(toKg - fromKg, unitSystem)
        add(BodyChange(AppText.text(R.string.text_weight), "${if (diff > 0) "+" else "−"}${formatWeight(abs(diff), unitSystem)}", InsightTone.NEUTRAL))
    }
    TrackedSites.forEach { site ->
        val before = siteAverage(from, site) ?: return@forEach
        val after = siteAverage(to, site) ?: return@forEach
        val diffCm = after - before
        if (abs(diffCm) < LENGTH_NOISE_CM) return@forEach
        val grewIsGood = site != MeasurementSite.WAIST
        add(
            BodyChange(
                label = site.label.substringBefore(" ("),
                change = "${if (diffCm > 0) "+" else "−"}${formatLength(abs(diffCm), lengthUnit)}",
                tone = if ((diffCm > 0) == grewIsGood) InsightTone.GOOD else InsightTone.WATCH
            )
        )
    }
}

/** Reads weight against waist (and arms): the usual signs of lean gain, fat gain or fat loss. */
private fun verdictOf(from: BodyMeasurement, to: BodyMeasurement): String? {
    val weight = to.bodyWeightKg?.let { t -> from.bodyWeightKg?.let { t - it } }
    val waist = siteAverage(to, MeasurementSite.WAIST)?.let { t -> siteAverage(from, MeasurementSite.WAIST)?.let { t - it } }
    val arms = siteAverage(to, MeasurementSite.ARM_FLEXED)?.let { t -> siteAverage(from, MeasurementSite.ARM_FLEXED)?.let { t - it } }
    val weightUp = weight != null && weight >= WEIGHT_NOISE_KG
    val weightDown = weight != null && weight <= -WEIGHT_NOISE_KG
    val waistUp = waist != null && waist >= LENGTH_NOISE_CM
    val waistDown = waist != null && waist <= -LENGTH_NOISE_CM
    val armsUp = arms != null && arms >= LENGTH_NOISE_CM
    val armsDown = arms != null && arms <= -LENGTH_NOISE_CM
    return when {
        weightUp && waist != null && !waistUp -> AppText.text(R.string.text_lean_gain_weight_went_up_while_the_waist_held_or_shrank_that_s_mo)
        weightUp && waistUp -> AppText.text(R.string.text_weight_and_waist_both_went_up_so_part_of_the_gain_is_fat_if_that)
        weightDown && waistDown -> AppText.text(R.string.text_fat_loss_weight_and_waist_are_both_down)
        weightDown && armsDown -> AppText.text(R.string.text_weight_dropped_along_with_arm_size_keep_protein_high_and_keep_tra)
        !weightUp && !weightDown && waistDown && armsUp -> AppText.text(R.string.text_recomposition_about_the_same_weight_a_smaller_waist_and_bigger_ar)
        else -> null
    }
}

/** The biggest right-vs-left gap worth acting on, e.g. "Right thigh is 5 cm bigger than the left". */
private fun imbalanceOf(latest: BodyMeasurement, lengthUnit: LengthUnit): String? =
    MeasurementSite.entries.filter { it.sided }.mapNotNull { site ->
        val right = latest.valueOf(MeasurementSlot(site, Side.RIGHT)) ?: return@mapNotNull null
        val left = latest.valueOf(MeasurementSlot(site, Side.LEFT)) ?: return@mapNotNull null
        Triple(site, right - left, abs(right - left))
    }.filter { it.third >= IMBALANCE_WORTH_MENTIONING_CM }.maxByOrNull { it.third }?.let { (site, diff, gap) ->
        val bigger = catalogText(if (diff > 0) "Right" else "Left")
        val smaller = catalogText(if (diff > 0) "Left" else "Right")
        AppText.text(R.string.text_value_value_is_value_bigger_than_the_value, bigger, site.label.lowercase(AppText.locale), formatLength(gap, lengthUnit), smaller) +
            AppText.text(R.string.text_train_it_one_side_at_a_time_start_with_the_value_side_and_match_i, smaller)
    }

/** [measurements] newest first. Needs two sessions for changes; the imbalance works from one. */
fun bodyInsights(measurements: List<BodyMeasurement>, unitSystem: UnitSystem, lengthUnit: LengthUnit): BodyInsights? {
    val latest = measurements.firstOrNull() ?: return null
    val previous = measurements.getOrNull(1)
    val first = measurements.last().takeIf { measurements.size > 2 }
    return BodyInsights(
        verdict = previous?.let { verdictOf(it, latest) },
        changes = previous?.let { changes(it, latest, unitSystem, lengthUnit) }.orEmpty(),
        sinceFirst = first?.let { changes(it, latest, unitSystem, lengthUnit) }.orEmpty(),
        firstDateMillis = first?.takenAtMillis,
        imbalance = imbalanceOf(latest, lengthUnit)
    )
}
