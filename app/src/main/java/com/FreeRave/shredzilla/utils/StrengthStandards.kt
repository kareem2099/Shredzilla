package com.FreeRave.shredzilla.utils

import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText

/** Strength classification tier from Beginner up to Elite, relative to body weight. */
enum class StrengthTier(val labelRes: Int) {
    BEGINNER(R.string.strength_tier_beginner),
    NOVICE(R.string.strength_tier_novice),
    INTERMEDIATE(R.string.strength_tier_intermediate),
    ADVANCED(R.string.strength_tier_advanced),
    ELITE(R.string.strength_tier_elite);

    val label: String get() = AppText.text(labelRes)
}

/**
 * Strength standard evaluation for one lift:
 * [ratio] is estimated 1RM divided by body weight, [nextTier]/[nextTargetKg] show the next milestone
 * (null when already [StrengthTier.ELITE]), and [progressInTier] is 0f..1f within the current band.
 */
data class StrengthRating(
    val tier: StrengthTier,
    val ratio: Double,
    val nextTier: StrengthTier?,
    val nextTargetKg: Double?,
    val progressInTier: Float
)

/**
 * Cutoff ratios (1RM / body weight) to enter Novice, Intermediate, Advanced, and Elite.
 * Below Novice is Beginner.
 */
private data class RatioBenchmarks(
    val novice: Double,
    val intermediate: Double,
    val advanced: Double,
    val elite: Double
) {
    fun scaled(factor: Double) = RatioBenchmarks(
        novice = novice * factor,
        intermediate = intermediate * factor,
        advanced = advanced * factor,
        elite = elite * factor
    )
}

// Male baseline ratios (well-established strength-level standards for total load in kg / BW kg).
// Female benchmarks scale appropriately (~0.68 for upper body, ~0.78 for lower body).
private data class ExerciseStandard(val male: RatioBenchmarks, val femaleScale: Double)

private val standardsByExerciseId: Map<String, ExerciseStandard> = mapOf(
    // Chest
    "bench_press" to ExerciseStandard(RatioBenchmarks(0.75, 1.00, 1.35, 1.75), 0.65),
    "incline_bench_press" to ExerciseStandard(RatioBenchmarks(0.65, 0.88, 1.18, 1.50), 0.65),
    "dumbbell_bench_press" to ExerciseStandard(RatioBenchmarks(0.60, 0.85, 1.15, 1.45), 0.65),
    "incline_dumbbell_press" to ExerciseStandard(RatioBenchmarks(0.55, 0.78, 1.05, 1.35), 0.65),
    "close_grip_bench_press" to ExerciseStandard(RatioBenchmarks(0.65, 0.90, 1.20, 1.55), 0.65),
    // Legs
    "squat" to ExerciseStandard(RatioBenchmarks(1.00, 1.35, 1.75, 2.25), 0.78),
    "hack_squat" to ExerciseStandard(RatioBenchmarks(1.10, 1.50, 2.00, 2.55), 0.78),
    "leg_press" to ExerciseStandard(RatioBenchmarks(1.60, 2.30, 3.10, 4.00), 0.78),
    "bulgarian_split_squat" to ExerciseStandard(RatioBenchmarks(0.45, 0.70, 0.95, 1.25), 0.78),
    "romanian_deadlift" to ExerciseStandard(RatioBenchmarks(0.95, 1.30, 1.70, 2.15), 0.78),
    "hip_thrust" to ExerciseStandard(RatioBenchmarks(1.10, 1.60, 2.15, 2.75), 0.85),
    // Back
    "deadlift" to ExerciseStandard(RatioBenchmarks(1.25, 1.65, 2.15, 2.65), 0.78),
    "barbell_row" to ExerciseStandard(RatioBenchmarks(0.65, 0.90, 1.15, 1.45), 0.68),
    "t_bar_row" to ExerciseStandard(RatioBenchmarks(0.65, 0.90, 1.18, 1.50), 0.68),
    "lat_pulldown" to ExerciseStandard(RatioBenchmarks(0.65, 0.90, 1.15, 1.45), 0.68),
    "seated_row" to ExerciseStandard(RatioBenchmarks(0.65, 0.90, 1.15, 1.45), 0.68),
    // Shoulders
    "overhead_press" to ExerciseStandard(RatioBenchmarks(0.45, 0.65, 0.88, 1.12), 0.62),
    "dumbbell_shoulder_press" to ExerciseStandard(RatioBenchmarks(0.42, 0.60, 0.82, 1.05), 0.62),
    // Arms
    "bicep_curl" to ExerciseStandard(RatioBenchmarks(0.35, 0.50, 0.68, 0.88), 0.62),
    "hammer_curl" to ExerciseStandard(RatioBenchmarks(0.35, 0.50, 0.68, 0.88), 0.62),
    "skull_crusher" to ExerciseStandard(RatioBenchmarks(0.35, 0.52, 0.70, 0.90), 0.62),
    "tricep_pushdown" to ExerciseStandard(RatioBenchmarks(0.38, 0.55, 0.75, 0.95), 0.65),
)

/**
 * Evaluates [estimatedOneRepMaxKg] against [bodyWeightKg] and [gender] ("Female" uses female ratios).
 * Returns null if the lift has no standard or body weight / 1RM are non-positive.
 */
fun strengthRatingFor(
    exerciseId: String,
    estimatedOneRepMaxKg: Double,
    bodyWeightKg: Int,
    gender: String? = null
): StrengthRating? {
    if (estimatedOneRepMaxKg <= 0.0 || bodyWeightKg <= 0) return null
    val spec = standardsByExerciseId[exerciseId] ?: return null
    val isFemale = gender.equals("Female", ignoreCase = true)
    val b = if (isFemale) spec.male.scaled(spec.femaleScale) else spec.male
    val ratio = estimatedOneRepMaxKg / bodyWeightKg.toDouble()

    return when {
        ratio < b.novice -> StrengthRating(
            tier = StrengthTier.BEGINNER,
            ratio = ratio,
            nextTier = StrengthTier.NOVICE,
            nextTargetKg = b.novice * bodyWeightKg,
            progressInTier = (ratio / b.novice).toFloat().coerceIn(0f, 1f)
        )
        ratio < b.intermediate -> StrengthRating(
            tier = StrengthTier.NOVICE,
            ratio = ratio,
            nextTier = StrengthTier.INTERMEDIATE,
            nextTargetKg = b.intermediate * bodyWeightKg,
            progressInTier = ((ratio - b.novice) / (b.intermediate - b.novice)).toFloat().coerceIn(0f, 1f)
        )
        ratio < b.advanced -> StrengthRating(
            tier = StrengthTier.INTERMEDIATE,
            ratio = ratio,
            nextTier = StrengthTier.ADVANCED,
            nextTargetKg = b.advanced * bodyWeightKg,
            progressInTier = ((ratio - b.intermediate) / (b.advanced - b.intermediate)).toFloat().coerceIn(0f, 1f)
        )
        ratio < b.elite -> StrengthRating(
            tier = StrengthTier.ADVANCED,
            ratio = ratio,
            nextTier = StrengthTier.ELITE,
            nextTargetKg = b.elite * bodyWeightKg,
            progressInTier = ((ratio - b.advanced) / (b.elite - b.advanced)).toFloat().coerceIn(0f, 1f)
        )
        else -> StrengthRating(
            tier = StrengthTier.ELITE,
            ratio = ratio,
            nextTier = null,
            nextTargetKg = null,
            progressInTier = 1f
        )
    }
}
