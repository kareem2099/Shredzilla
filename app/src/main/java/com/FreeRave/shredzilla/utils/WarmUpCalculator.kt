package com.FreeRave.shredzilla.utils

import com.FreeRave.shredzilla.screens.settings.UnitSystem
import kotlin.math.round

/** One auto-generated warm-up ramp set in the user's current display unit. */
data class WarmUpStep(val weight: Double, val reps: Int, val isEmptyBar: Boolean = false)

/**
 * Builds a progressive warm-up ramp up to [workingWeight] (already in [unitSystem]):
 * empty bar / ~40% × 10, ~60% × 5, ~75% × 3, and (for heavier lifts) ~88% × 1.
 * Returns empty when the working weight is light enough that warm-up steps wouldn't help.
 */
fun generateWarmUps(
    workingWeight: Double,
    unitSystem: UnitSystem,
    perSide: Boolean = false
): List<WarmUpStep> {
    val step = (if (unitSystem == UnitSystem.IMPERIAL) 5.0 else 2.5) * (if (perSide) 2 else 1)
    val barWeight = if (perSide) 0.0 else if (unitSystem == UnitSystem.IMPERIAL) 45.0 else 20.0
    val minWorking = if (perSide) step * 4 else if (unitSystem == UnitSystem.IMPERIAL) 65.0 else 30.0
    if (workingWeight < minWorking) return emptyList()

    fun snap(raw: Double): Double = (round(raw / step) * step).coerceAtLeast(barWeight)

    val heavyThreshold = if (unitSystem == UnitSystem.IMPERIAL) 135.0 else 60.0
    val candidates = buildList {
        if (!perSide && barWeight > 0 && barWeight < workingWeight * 0.75) {
            add(WarmUpStep(weight = barWeight, reps = 10, isEmptyBar = true))
        } else {
            add(WarmUpStep(weight = snap(workingWeight * 0.40), reps = 10))
        }
        add(WarmUpStep(weight = snap(workingWeight * 0.60), reps = 5))
        add(WarmUpStep(weight = snap(workingWeight * 0.75), reps = 3))
        if (workingWeight >= heavyThreshold) {
            add(WarmUpStep(weight = snap(workingWeight * 0.88), reps = 1))
        }
    }

    // Keep only strictly ascending warm-up loads below the working weight
    val result = mutableListOf<WarmUpStep>()
    for (candidate in candidates) {
        if (candidate.weight <= 0.0 || candidate.weight >= workingWeight - step * 0.5) continue
        if (result.lastOrNull()?.weight == candidate.weight) continue
        result.add(candidate)
    }
    return result
}
