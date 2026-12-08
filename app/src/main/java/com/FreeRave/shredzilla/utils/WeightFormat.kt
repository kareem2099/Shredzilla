package com.FreeRave.shredzilla.utils

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import com.FreeRave.shredzilla.models.DropStep
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.models.RestPauseStep
import com.FreeRave.shredzilla.models.SetEntry
import com.FreeRave.shredzilla.models.SetLoad
import com.FreeRave.shredzilla.models.SetType
import com.FreeRave.shredzilla.models.Tempo
import com.FreeRave.shredzilla.models.Side
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import java.util.Locale

/** Firestore always stores weights in kilograms; the user's unit only affects input and display. */
const val KG_PER_LB = 0.45359237

fun UnitSystem.weightUnit(): String = symbol

/** Stored kilograms → the number the user expects to see in their unit. */
fun kgToDisplay(weightKg: Double, unitSystem: UnitSystem): Double =
    if (unitSystem == UnitSystem.IMPERIAL) weightKg / KG_PER_LB else weightKg

/** Inverse of [kgToDisplay], for saving what the user typed. */
fun displayToKg(weight: Double, unitSystem: UnitSystem): Double =
    if (unitSystem == UnitSystem.IMPERIAL) weight * KG_PER_LB else weight

/** A weight already in the user's unit, e.g. a value they're typing: 35.0 → "35 kg". */
fun formatWeight(weight: Double, unitSystem: UnitSystem): String = "${formatWeightNumber(weight)} ${unitSystem.weightUnit()}"

/** A weight as stored in Firestore (kg), converted and labelled for the user's unit. */
fun formatStoredWeight(weightKg: Double, unitSystem: UnitSystem): String =
    formatWeight(kgToDisplay(weightKg, unitSystem), unitSystem)

/** Number part only: whole values without decimals, otherwise one decimal ("2.5"). */
fun formatWeightNumber(weight: Double): String {
    // Round first: kg↔lbs round-trips leave noise like 99.99999 that should read "100"
    val rounded = Math.round(weight * 10) / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else String.format(Locale.US, "%.1f", rounded)
}

fun platesLabel(plates: Int): String = AppText.quantity(R.plurals.count_plates, plates)

/**
 * The load of a stored set: "6 plates" on a weight stack, "Bodyweight" / "BW + 10 kg" for
 * bodyweight work, otherwise its weight in the user's unit.
 */
fun formatSetLoad(
    weightKg: Double,
    plates: Int?,
    unitSystem: UnitSystem,
    bodyweight: Boolean = false,
    perSide: Boolean = false,
    stackAddedKg: Double = 0.0
): String = when {
    bodyweight -> bodyweightLabel(weightKg, unitSystem, stored = true)
    plates != null && stackAddedKg > 0 -> AppText.text(R.string.plates_plus_weight, platesLabel(plates), formatStoredWeight(stackAddedKg, unitSystem))
    plates != null -> platesLabel(plates)
    perSide -> AppText.text(R.string.text_value_side_939, formatStoredWeight(weightKg / 2, unitSystem))
    else -> formatStoredWeight(weightKg, unitSystem)
}

/**
 * "Peak · Drop set · ↓ 10 plates × 6 · 5s down · 2s hold", or null for a plain set. [drops] are
 * stored drops (kg, or plates when [plates] is true).
 */
fun setDetailsLabel(
    setType: SetType,
    tempo: Tempo,
    drops: List<DropStep> = emptyList(),
    plates: Boolean = false,
    unitSystem: UnitSystem = UnitSystem.METRIC,
    peak: Boolean = false,
    restPauses: List<RestPauseStep> = emptyList()
): String? = listOfNotNull(
    AppText.text(R.string.peak_set).takeIf { peak },
    setType.takeIf { it != SetType.NORMAL && !(it == SetType.REST_PAUSE && restPauses.isNotEmpty()) }?.label,
    dropsLabel(drops, plates, unitSystem),
    restPausesLabel(restPauses),
    tempo.eccentricSeconds?.let { AppText.text(R.string.text_values_down, it) },
    tempo.pauseSeconds?.let { AppText.text(R.string.text_values_hold, it) }
).joinToString(" · ").ifEmpty { null }

/** "+5 reps rest-pause (10s→3, 15s→2)" for stored rest-pause rounds, or null without any. */
fun restPausesLabel(restPauses: List<RestPauseStep>): String? {
    if (restPauses.isEmpty()) return null
    val totalBonus = restPauses.sumOf { it.reps }
    val breakdown = restPauses.joinToString(", ") { step -> "${step.pauseSeconds}s→${step.reps}" }
    return AppText.text(R.string.rest_pause_bonus_summary, AppText.quantity(R.plurals.count_reps, totalBonus), breakdown)
}

/** "↓ 10 plates × 6 · ↓ 8 plates × 5" for stored drops, or null without any. */
fun dropsLabel(drops: List<DropStep>, plates: Boolean, unitSystem: UnitSystem): String? =
    drops.takeIf { it.isNotEmpty() }?.joinToString(" · ") { drop ->
        val load = if (plates) platesLabel(drop.load.toInt()) else formatStoredWeight(drop.load, unitSystem)
        "↓ $load × ${drop.reps}"
    }

/** "Bodyweight", or "BW + 10 kg" with added weight ([stored] kg, or already in the user's unit). */
fun bodyweightLabel(addedWeight: Double, unitSystem: UnitSystem, stored: Boolean): String = when {
    addedWeight <= 0 -> AppText.text(R.string.text_bodyweight)
    stored -> AppText.text(R.string.text_bw_value, formatStoredWeight(addedWeight, unitSystem))
    else -> AppText.text(R.string.text_bw_value_943, formatWeight(addedWeight, unitSystem))
}

/** A logged set as sheet input, e.g. to edit it or to start the next set from it. */
fun LoggedSet.toEntry(unitSystem: UnitSystem): SetEntry =
    SetEntry(
        reps = reps,
        weight = kgToDisplay(weightKg, unitSystem),
        plates = plates,
        notes = notes,
        side = side,
        bodyweight = bodyweight,
        setType = setType,
        tempo = tempo,
        perSide = perSide,
        stackAdded = kgToDisplay(stackAddedKg, unitSystem),
        drops = if (plates != null) drops else drops.map { it.copy(load = kgToDisplay(it.load, unitSystem)) },
        restPauses = restPauses,
        peak = peak,
        deload = deload
    )

/**
 * Where the set after this one starts: same load and tempo, no notes, a normal set (a warm-up or
 * drop set is rarely followed by another), and the other side for one-sided work.
 */
fun LoggedSet.nextEntry(unitSystem: UnitSystem): SetEntry =
    toEntry(unitSystem).copy(notes = "", side = side?.opposite, setType = SetType.NORMAL, drops = emptyList(), restPauses = emptyList(), peak = false, deload = false)

/** "Left · " in front of a one-sided set, nothing otherwise. */
fun sidePrefix(side: Side?): String = side?.let { "${it.label} · " }.orEmpty()

/** A set as typed (user's unit), e.g. "60 kg × 10", "6 plates × 12", or "15 reps" for bodyweight. */
fun formatEntry(entry: SetEntry, unitSystem: UnitSystem): String = when {
    entry.bodyweight -> "${bodyweightLabel(entry.weight, unitSystem, stored = false)} × ${entry.reps}"
    entry.plates != null && entry.stackAdded > 0 -> "${AppText.text(R.string.plates_plus_weight, platesLabel(entry.plates), formatWeight(entry.stackAdded, unitSystem))} × ${entry.reps}"
    entry.plates != null -> "${platesLabel(entry.plates)} × ${entry.reps}"
    entry.perSide && entry.weight > 0 -> AppText.text(R.string.text_value_side_value, formatWeight(entry.weight / 2, unitSystem), entry.reps)
    entry.weight > 0 -> "${formatWeight(entry.weight, unitSystem)} × ${entry.reps}"
    else -> AppText.quantity(R.plurals.count_reps, entry.reps)
}

/** A stored set's load and reps, e.g. "60 kg × 10" or "6 plates × 12". */
fun formatLoad(load: SetLoad, unitSystem: UnitSystem): String =
    "${formatSetLoad(load.weightKg, load.plates, unitSystem, load.bodyweight, load.perSide, load.stackAddedKg)} × ${load.reps}"
