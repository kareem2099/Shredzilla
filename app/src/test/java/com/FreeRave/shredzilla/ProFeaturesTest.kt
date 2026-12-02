package com.FreeRave.shredzilla

import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.models.RestPauseStep
import com.FreeRave.shredzilla.models.SetType
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.utils.RecoveryStatus
import com.FreeRave.shredzilla.utils.StrengthTier
import com.FreeRave.shredzilla.utils.buildWorkoutCsv
import com.FreeRave.shredzilla.utils.generateWarmUps
import com.FreeRave.shredzilla.utils.monthlySummary
import com.FreeRave.shredzilla.utils.muscleHeatmap
import com.FreeRave.shredzilla.utils.strengthRatingFor
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProFeaturesTest {

    @Test
    fun warmUpGeneratorProducesAscendingRampForHeavyMetricLift() {
        val steps = generateWarmUps(workingWeight = 100.0, unitSystem = UnitSystem.METRIC, perSide = false)
        assertEquals(4, steps.size)
        assertTrue(steps.first().isEmptyBar)
        assertEquals(20.0, steps.first().weight, 0.01)
        assertEquals(10, steps.first().reps)
        // Strictly ascending and below working weight
        for (i in 1 until steps.size) {
            assertTrue(steps[i].weight > steps[i - 1].weight)
        }
        assertTrue(steps.last().weight < 100.0)
    }

    @Test
    fun warmUpGeneratorReturnsEmptyForLightWeight() {
        assertTrue(generateWarmUps(20.0, UnitSystem.METRIC).isEmpty())
        assertTrue(generateWarmUps(45.0, UnitSystem.IMPERIAL).isEmpty())
    }

    @Test
    fun warmUpGeneratorHandlesPerSideLoadingWithoutEmptyBar() {
        val steps = generateWarmUps(workingWeight = 80.0, unitSystem = UnitSystem.METRIC, perSide = true)
        assertTrue(steps.isNotEmpty())
        assertTrue(steps.none { it.isEmptyBar })
        assertTrue(steps.all { it.weight % 5.0 == 0.0 })
    }

    @Test
    fun strengthStandardsRateBenchPressAcrossTiersAndGender() {
        val beginner = strengthRatingFor("bench_press", estimatedOneRepMaxKg = 50.0, bodyWeightKg = 80, gender = "Male")
        assertEquals(StrengthTier.BEGINNER, beginner?.tier)
        assertEquals(StrengthTier.NOVICE, beginner?.nextTier)

        val intermediate = strengthRatingFor("bench_press", estimatedOneRepMaxKg = 90.0, bodyWeightKg = 80, gender = "Male")
        assertEquals(StrengthTier.INTERMEDIATE, intermediate?.tier)
        assertEquals(1.125, intermediate!!.ratio, 0.001)

        val elite = strengthRatingFor("bench_press", estimatedOneRepMaxKg = 150.0, bodyWeightKg = 80, gender = "Male")
        assertEquals(StrengthTier.ELITE, elite?.tier)
        assertNull(elite?.nextTier)
        assertEquals(1f, elite!!.progressInTier, 0.001f)

        // Female standards adjust appropriately for the same ratio
        val femaleIntermediate = strengthRatingFor("bench_press", estimatedOneRepMaxKg = 55.0, bodyWeightKg = 60, gender = "Female")
        assertNotNull(femaleIntermediate)
        assertTrue(femaleIntermediate!!.tier.ordinal >= StrengthTier.ADVANCED.ordinal)

        // Unknown exercise or zero BW returns null
        assertNull(strengthRatingFor("custom_exercise_xyz", 100.0, 80))
        assertNull(strengthRatingFor("bench_press", 100.0, 0))
    }

    @Test
    fun muscleHeatmapClassifiesFreshActiveAndFatiguedOver7Days() {
        val now = 1_700_000_000_000L
        val twoDaysAgo = now - TimeUnit.DAYS.toMillis(2)
        val tenDaysAgo = now - TimeUnit.DAYS.toMillis(10)

        val chestSets = (1..16).map { i ->
            LoggedSet("c$i", "2026-11-10", "bench_press", 8, 80.0, "", twoDaysAgo + i * 1000L)
        }
        val backSets = (1..5).map { i ->
            LoggedSet("b$i", "2026-11-10", "lat_pulldown", 10, 60.0, "", twoDaysAgo + i * 1000L)
        }
        // Old sets (> 7 days) and warm-ups shouldn't add heat
        val oldAndWarmupLegs = listOf(
            LoggedSet("l1", "2026-11-01", "squat", 8, 100.0, "", tenDaysAgo),
            LoggedSet("l2", "2026-11-10", "squat", 10, 40.0, "", twoDaysAgo, setType = SetType.WARMUP)
        )

        val heat = muscleHeatmap(
            mapOf("bench_press" to chestSets, "lat_pulldown" to backSets, "squat" to oldAndWarmupLegs),
            now = now
        ).associateBy { it.muscle }

        assertEquals(RecoveryStatus.FATIGUED, heat["Chest"]?.status)
        assertEquals(16, heat["Chest"]?.sets7d)
        assertEquals(RecoveryStatus.ACTIVE, heat["Back"]?.status)
        assertEquals(5, heat["Back"]?.sets7d)
        assertEquals(RecoveryStatus.FRESH, heat["Legs"]?.status)
        assertEquals(0, heat["Legs"]?.sets7d)
    }

    @Test
    fun monthlySummaryAndCsvExportWorkProperly() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 15, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val sets = listOf(
            LoggedSet(
                docId = "s1",
                dateKey = "2026-11-15",
                exerciseId = "bench_press",
                reps = 8,
                weightKg = 80.0,
                notes = "Paused, \"clean\" reps",
                timestampMillis = now - 60_000L,
                setType = SetType.REST_PAUSE,
                restPauses = listOf(RestPauseStep(10, 3), RestPauseStep(15, 2))
            ),
            LoggedSet(
                docId = "s2",
                dateKey = "2026-11-15",
                exerciseId = "bench_press",
                reps = 10,
                weightKg = 40.0,
                notes = "",
                timestampMillis = now - 120_000L,
                setType = SetType.WARMUP
            )
        )
        val history = mapOf("bench_press" to sets)

        val summary = monthlySummary(history, emptyList(), now = now, locale = Locale.US)
        assertEquals("November 2026", summary.monthLabel)
        assertEquals(1, summary.workouts)
        assertEquals(1, summary.sets) // warm-up excluded
        assertEquals(640.0, summary.volumeKg, 0.01) // only main reps (8 * 80)
        assertEquals("Chest", summary.topMuscle)

        val csv = buildWorkoutCsv(history, { "Bench Press" }, UnitSystem.METRIC)
        val lines = csv.trim().lines()
        assertEquals("Date,Exercise,Reps,Weight,Unit,Plates,SetType,RestPauseReps,Notes", lines[0])
        assertEquals(3, lines.size)
        // First data row is newest (s1), with RFC 4180 escaped notes and 5 rest-pause reps
        assertTrue(lines[1].contains("2026-11-15,Bench Press,8,80,kg,,REST_PAUSE,5,\"Paused, \"\"clean\"\" reps\""))
    }
}
