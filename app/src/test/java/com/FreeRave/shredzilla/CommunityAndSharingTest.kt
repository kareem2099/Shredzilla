package com.FreeRave.shredzilla

import com.FreeRave.shredzilla.badges.BadgeInput
import com.FreeRave.shredzilla.badges.BadgeStats
import com.FreeRave.shredzilla.badges.evaluateBadges
import com.FreeRave.shredzilla.community.CommunityExercise
import com.FreeRave.shredzilla.community.CustomExerciseMeta
import com.FreeRave.shredzilla.community.ExerciseCatalogRegistry
import com.FreeRave.shredzilla.community.ExerciseLoadMode
import com.FreeRave.shredzilla.community.ExerciseSource
import com.FreeRave.shredzilla.community.QrCodeGenerator
import com.FreeRave.shredzilla.community.extractSplitCode
import com.FreeRave.shredzilla.community.formatShareCode
import com.FreeRave.shredzilla.community.generateShareCode
import com.FreeRave.shredzilla.community.parseCommunityCatalogMaps
import com.FreeRave.shredzilla.community.parseSharedSplitMap
import com.FreeRave.shredzilla.community.sanitizeContributorName
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.models.exerciseIdOf
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.utils.muscleHeatmap
import com.FreeRave.shredzilla.utils.muscleOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommunityAndSharingTest {

    @After
    fun resetRegistry() {
        ExerciseCatalogRegistry.setCommunityExercises(emptyList())
        ExerciseCatalogRegistry.clearCustomExerciseMeta()
    }

    @Test
    fun customAndCommunityExercisesPowerMuscleHeatmapAndLocalization() {
        val customId = exerciseIdOf("Pendulum Squat")
        ExerciseCatalogRegistry.putCustomExerciseMeta(
            CustomExerciseMeta(customId, "Pendulum Squat", "Legs", ExerciseLoadMode.PLATES)
        )
        assertEquals("Legs", muscleOf(customId))

        val now = 1_765_000_000_000L
        val history = mapOf(
            customId to List(4) { i ->
                LoggedSet(
                    docId = "s$i",
                    exerciseId = customId,
                    reps = 10,
                    weightKg = 0.0,
                    plates = 4,
                    notes = "",
                    timestampMillis = now - i * 60_000L,
                    dateKey = "2026-12-27"
                )
            }
        )
        val heat = muscleHeatmap(history, now).first { it.muscle == "Legs" }
        assertEquals(4, heat.sets7d)

        val community = parseCommunityCatalogMaps(
            listOf(
                mapOf(
                    "id" to "bayesian_curl",
                    "name" to "Bayesian Curl",
                    "muscle" to "Biceps",
                    "loadMode" to "weight",
                    "names" to mapOf("ar" to "بايسبس بايزيان بالكابل", "de" to "Bayesian-Curl")
                )
            )
        )
        ExerciseCatalogRegistry.setCommunityExercises(community)
        assertEquals("Biceps", muscleOf("bayesian_curl"))
        assertEquals("بايسبس بايزيان بالكابل", ExerciseCatalogRegistry.localizedCommunityName("Bayesian Curl", "ar"))
        assertEquals("Bayesian-Curl", ExerciseCatalogRegistry.localizedCommunityName("Bayesian Curl", "de"))
        assertTrue(
            ExerciseCatalogRegistry.allCatalogGroups()
                .first { it.muscle == "Biceps" }
                .exercises.contains("Bayesian Curl")
        )
    }

    @Test
    fun contributorBadgeUnlocksWhenAnExerciseIsApproved() {
        val baseInput = BadgeInput(
            now = 1_765_000_000_000L,
            unitSystem = UnitSystem.METRIC,
            history = emptyMap(),
            workoutLogs = emptyList(),
            records = emptyMap(),
            measurements = emptyList(),
            streakWeeks = 0,
            weeklyGoalMet = false,
            deloadWeeks = emptySet(),
            lists = emptyList(),
            ownsLifetime = false,
            supporterTips = 0,
            foundingNumber = null,
            stats = BadgeStats(),
            events = emptyList(),
            earned = emptyMap(),
            approvedContributions = 0
        )
        assertFalse(evaluateBadges(baseInput).first { it.badge.id == "contributor" }.isEarned)
        assertTrue(evaluateBadges(baseInput.copy(approvedContributions = 1)).first { it.badge.id == "contributor" }.isEarned)
    }

    @Test
    fun splitCodeExtractionAndParsingHandleCodesUrlsAndDeepLinks() {
        assertEquals("A7K9M2", extractSplitCode("a7k9m2"))
        assertEquals("A7K9M2", extractSplitCode("  A7K-9M2 "))
        assertEquals("A7K9M2", extractSplitCode("https://dotsuite.dev/split/A7K9M2?ref=whatsapp"))
        assertEquals("A7K9M2", extractSplitCode("dotshredzilla://split/a7k-9m2"))
        assertNull(extractSplitCode("O0I1AB")) // ambiguous chars rejected
        assertNull(extractSplitCode("SHORT"))
        assertNull(extractSplitCode("https://example.com/other"))

        val generated = generateShareCode()
        assertEquals(6, generated.length)
        assertEquals(generated, extractSplitCode(formatShareCode(generated)))

        val parsed = parseSharedSplitMap(
            "A7K9M2",
            mapOf(
                "title" to "Push Day",
                "creatorName" to "Kareem",
                "targetSetsMin" to 3,
                "targetSetsMax" to 4,
                "importCount" to 12,
                "exercises" to listOf(
                    mapOf("id" to "bench_press", "name" to "Bench Press", "muscle" to "Chest"),
                    mapOf("id" to "lateral_raise", "name" to "Lateral Raise", "muscle" to "Shoulders")
                )
            )
        )
        assertNotNull(parsed)
        assertEquals("Push Day", parsed!!.title)
        assertEquals("Kareem", parsed.creatorName)
        assertEquals(3..4, parsed.targetSetsRange)
        assertEquals(2, parsed.exercises.size)
        assertEquals("https://dotsuite.dev/split/A7K9M2", parsed.shareUrl)
    }

    @Test
    fun qrCodeGeneratorBuildsValidMatrixWithFinderAndTimingPatterns() {
        val url = "https://dotsuite.dev/split/A7K9M2"
        val matrix = QrCodeGenerator.encode(url)
        val n = matrix.size
        // 33 bytes at Level M fits in Version 3 (29x29)
        assertEquals(29, n)
        // Center of all 3 finder patterns must be dark
        assertTrue(matrix[3][3])
        assertTrue(matrix[3][n - 4])
        assertTrue(matrix[n - 4][3])
        // Separator ring around top-left finder must be light
        for (i in 0..7) {
            assertFalse(matrix[7][i])
            assertFalse(matrix[i][7])
        }
        // Standard dark module at (8, n - 8)
        assertTrue(matrix[n - 8][8])
        // Timing pattern alternates dark/light along row 6 and col 6
        for (i in 8 until n - 8) {
            assertEquals(i % 2 == 0, matrix[6][i])
            assertEquals(i % 2 == 0, matrix[i][6])
        }
    }

    @Test
    fun duplicateDetectionAndContributorAttributionWorkAcrossCatalogSources() {
        val community = parseCommunityCatalogMaps(
            listOf(
                mapOf(
                    "id" to "pendulum_squat",
                    "name" to "Pendulum Squat",
                    "muscle" to "Legs",
                    "loadMode" to "plates",
                    "addedBy" to "Kareem",
                    "names" to mapOf("ar" to "سكوات البندول", "de" to "Pendulum-Kniebeuge")
                )
            )
        )
        ExerciseCatalogRegistry.setCommunityExercises(community)
        assertEquals("Kareem", ExerciseCatalogRegistry.contributorForExercise("pendulum_squat"))
        assertEquals("kareem", sanitizeContributorName("kareem@dotsuite.dev"))

        // Built-in match (case-insensitive & hyphen tolerant)
        val benchMatch = ExerciseCatalogRegistry.findExistingExerciseMatch("  bench-press ")
        assertNotNull(benchMatch)
        assertEquals(ExerciseSource.BUILT_IN, benchMatch!!.source)
        assertEquals("Chest", benchMatch.muscle)

        // Community match via plural English and via Arabic translation
        val pluralMatch = ExerciseCatalogRegistry.findExistingExerciseMatch("pendulum squats", languageCode = "en")
        assertNotNull(pluralMatch)
        assertEquals(ExerciseSource.COMMUNITY, pluralMatch!!.source)
        assertEquals("Legs", pluralMatch.muscle)

        val arabicMatch = ExerciseCatalogRegistry.findExistingExerciseMatch("سكوات البندول", languageCode = "ar")
        assertNotNull(arabicMatch)
        assertEquals(ExerciseSource.COMMUNITY, arabicMatch!!.source)
        assertEquals("سكوات البندول", arabicMatch.displayName)

        // Custom exercise match
        val customMatch = ExerciseCatalogRegistry.findExistingExerciseMatch(
            "My Secret Curl",
            customNames = listOf("My Secret Curl")
        )
        assertNotNull(customMatch)
        assertEquals(ExerciseSource.CUSTOM, customMatch!!.source)

        // Brand-new exercise should not match
        assertNull(ExerciseCatalogRegistry.findExistingExerciseMatch("Zero Gravity Squat"))
    }

    @Test
    fun defaultLoadModeAppliesOnlyOnFirstLoggedSet() {
        val community = parseCommunityCatalogMaps(
            listOf(
                mapOf("id" to "pendulum_squat", "name" to "Pendulum Squat", "muscle" to "Legs", "loadMode" to "plates"),
                mapOf("id" to "ring_dip", "name" to "Ring Dip", "muscle" to "Chest", "loadMode" to "bodyweight"),
                mapOf("id" to "plate_row", "name" to "Plate Row", "muscle" to "Back", "loadMode" to "per_side")
            )
        )
        ExerciseCatalogRegistry.setCommunityExercises(community)
        assertEquals(ExerciseLoadMode.PLATES, ExerciseCatalogRegistry.loadModeForExercise("pendulum_squat"))
        assertEquals(ExerciseLoadMode.BODYWEIGHT, ExerciseCatalogRegistry.loadModeForExercise("ring_dip"))
        assertEquals(ExerciseLoadMode.PER_SIDE, ExerciseCatalogRegistry.loadModeForExercise("plate_row"))

        val base = com.FreeRave.shredzilla.models.SetEntry(reps = 8, weight = 0.0)
        val platesDefault = com.FreeRave.shredzilla.workout.WorkoutController.applyDefaultLoadMode(
            base, hasHistory = false, loadMode = ExerciseLoadMode.PLATES
        )
        assertEquals(1, platesDefault.plates)
        assertFalse(platesDefault.bodyweight)

        val bwDefault = com.FreeRave.shredzilla.workout.WorkoutController.applyDefaultLoadMode(
            base, hasHistory = false, loadMode = ExerciseLoadMode.BODYWEIGHT
        )
        assertTrue(bwDefault.bodyweight)
        assertNull(bwDefault.plates)

        val perSideDefault = com.FreeRave.shredzilla.workout.WorkoutController.applyDefaultLoadMode(
            base, hasHistory = false, loadMode = ExerciseLoadMode.PER_SIDE
        )
        assertTrue(perSideDefault.perSide)

        // Once the user has logged history, never override their recorded load style
        val preserved = com.FreeRave.shredzilla.workout.WorkoutController.applyDefaultLoadMode(
            base.copy(weight = 60.0), hasHistory = true, loadMode = ExerciseLoadMode.PLATES
        )
        assertNull(preserved.plates)
        assertEquals(60.0, preserved.weight, 0.001)
    }
}
