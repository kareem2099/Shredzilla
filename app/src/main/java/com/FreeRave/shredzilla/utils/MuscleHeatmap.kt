package com.FreeRave.shredzilla.utils

import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.models.exerciseCatalog
import com.FreeRave.shredzilla.models.workingSetCount
import java.util.concurrent.TimeUnit

/** Recovery state of a muscle group based on rolling 7-day hard set load. */
enum class RecoveryStatus { FRESH, ACTIVE, FATIGUED }

/** 7-day rolling load and recovery status for one muscle group. */
data class MuscleHeat(
    val muscle: String,
    val sets7d: Int,
    /** Normalized 0f..1f heat intensity for coloring the body map. */
    val intensity: Float,
    val status: RecoveryStatus
)

private val SEVEN_DAYS_MILLIS = TimeUnit.DAYS.toMillis(7)

/**
 * Rolling 7-day working set count per catalog muscle group (`Legs`, `Chest`, `Back`, `Shoulders`,
 * `Biceps`, `Triceps`, `Forearms`, `Core`) so every region on the front/back body map has a value.
 */
fun muscleHeatmap(
    history: Map<String, List<LoggedSet>>,
    now: Long = System.currentTimeMillis()
): List<MuscleHeat> {
    val cutoff = now - SEVEN_DAYS_MILLIS
    val setsByMuscle = mutableMapOf<String, Int>()

    history.forEach { (exerciseId, sets) ->
        val recent = sets.filter { it.timestampMillis in cutoff..now }
        if (recent.isEmpty()) return@forEach
        val count = recent.groupBy { it.dateKey }.values.sumOf { it.workingSetCount() }
        if (count > 0) {
            val muscle = muscleOf(exerciseId)
            setsByMuscle[muscle] = (setsByMuscle[muscle] ?: 0) + count
        }
    }

    return exerciseCatalog.map { group ->
        val count = setsByMuscle[group.muscle] ?: 0
        val status = when {
            count == 0 -> RecoveryStatus.FRESH
            count >= 16 -> RecoveryStatus.FATIGUED
            else -> RecoveryStatus.ACTIVE
        }
        MuscleHeat(
            muscle = group.muscle,
            sets7d = count,
            intensity = (count / 18f).coerceIn(0f, 1f),
            status = status
        )
    }
}
