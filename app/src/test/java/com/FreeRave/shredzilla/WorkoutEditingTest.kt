package com.FreeRave.shredzilla

import com.FreeRave.shredzilla.data.SetDocFields
import com.FreeRave.shredzilla.models.DropStep
import com.FreeRave.shredzilla.models.ExerciseDisplayInfo
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.models.RestPauseStep
import com.FreeRave.shredzilla.models.SetEntry
import com.FreeRave.shredzilla.models.SetType
import com.FreeRave.shredzilla.models.Side
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.screens.workout.peakCandidate
import com.FreeRave.shredzilla.utils.suggestNextSet
import com.FreeRave.shredzilla.workout.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutEditingTest {
    private fun session(vararg ids: String) = WorkoutSession("list", "Arms", 0L).apply {
        exercises = ids.map { ExerciseDisplayInfo(it, it) }
    }

    @Test fun `adding puts the exercise after the current one and opens it`() {
        val s = session("a", "b", "c")
        s.addExercise("x")
        assertEquals(listOf("a", "x", "b", "c"), s.exerciseIds)
        assertEquals(1, s.currentIndex)
    }

    @Test fun `adding after a superset keeps the pair together`() {
        val s = session("a", "b", "c", "d").apply { supersetStarts = listOf(0, 2) }
        s.addExercise("x")
        assertEquals(listOf("a", "b", "x", "c", "d"), s.exerciseIds)
        assertEquals(listOf(0, 3), s.supersetStarts)
    }

    @Test fun `adding an exercise already in the workout just opens it`() {
        val s = session("a", "b", "c")
        s.addExercise("c")
        assertNull(s.exerciseIds)
        assertEquals(2, s.currentIndex)
    }

    @Test fun `swapping replaces the current exercise in place`() {
        val s = session("a", "b", "c").apply { currentIndex = 1 }
        s.swapCurrent("x", keepCurrent = false)
        assertEquals(listOf("a", "x", "c"), s.exerciseIds)
        assertEquals(1, s.currentIndex)
    }

    @Test fun `swapping an exercise with sets keeps it and adds the new one after`() {
        val s = session("a", "b").apply { currentIndex = 0 }
        s.swapCurrent("x", keepCurrent = true)
        assertEquals(listOf("a", "x", "b"), s.exerciseIds)
        assertEquals(1, s.currentIndex)
    }

    @Test fun `removing unlinks its superset and shifts the rest`() {
        val s = session("a", "b", "c", "d", "e").apply {
            supersetStarts = listOf(0, 3)
            currentIndex = 4
        }
        s.removeExercise(1)
        assertEquals(listOf("a", "c", "d", "e"), s.exerciseIds)
        assertEquals(listOf(2), s.supersetStarts)
        assertEquals(3, s.currentIndex)
    }

    @Test fun `the last exercise can't be removed`() {
        val s = session("a")
        s.removeExercise(0)
        assertNull(s.exerciseIds)
    }

    private fun set(reps: Int, type: SetType = SetType.NORMAL, side: Side? = null, peak: Boolean = false) =
        LoggedSet("$reps$type$side", "2026-11-30", "curl", reps, 15.0, "", 0L, side = side, setType = type, peak = peak)

    @Test fun `a last set with fewer reps is a peak candidate`() =
        assertEquals(5, peakCandidate(listOf(set(12), set(10), set(5)))?.reps)

    @Test fun `no question when the last set held its reps or there is only one`() {
        assertNull(peakCandidate(listOf(set(10), set(10))))
        assertNull(peakCandidate(listOf(set(8))))
        assertNull(peakCandidate(listOf(set(10, type = SetType.WARMUP), set(8))))
    }

    @Test fun `a set already marked peak isn't asked about again`() =
        assertNull(peakCandidate(listOf(set(10), set(6, peak = true))))

    @Test fun `one-sided sets compare with the same side`() =
        assertNull(peakCandidate(listOf(set(10, side = Side.LEFT), set(6, side = Side.RIGHT))))

    @Test fun `drops add to the volume and stay out of plates' kilograms`() {
        val weighted = set(10).copy(setType = SetType.DROP, drops = listOf(DropStep(10.0, 6)))
        assertEquals(10 * 15.0 + 6 * 10.0, weighted.volumeKg, 0.001)
        val stack = LoggedSet("p", "2026-11-30", "curl", 8, 0.0, "", 0L, plates = 10, setType = SetType.DROP, drops = listOf(DropStep(8.0, 5)))
        assertEquals(8 * 10.0 + 5 * 8.0, stack.volume, 0.001)
        assertEquals(0.0, stack.volumeKg, 0.0)
    }

    @Test fun `new set fields are written only when used, in kilograms`() {
        val plain = SetDocFields.extrasOf(SetEntry(reps = 8, plates = 12))
        assertFalse(plain.keys.any { it in listOf("stackAdded", "drops", "peak") })

        val toKg = { lb: Double -> lb / 2 }
        val stack = SetDocFields.extrasOf(SetEntry(reps = 8, plates = 15, stackAdded = 10.0, peak = true), toKg)
        assertEquals(5.0, stack["stackAdded"])
        assertEquals(true, stack["peak"])

        val drop = SetDocFields.extrasOf(SetEntry(reps = 8, weight = 40.0, setType = SetType.DROP, drops = listOf(DropStep(30.0, 6))), toKg)
        assertEquals(listOf(mapOf("load" to 15.0, "reps" to 6L)), drop["drops"])
    }

    @Test fun `stored drops skip broken entries`() =
        assertEquals(
            listOf(DropStep(8.0, 5)),
            SetDocFields.dropsOf(listOf(mapOf("load" to 8L, "reps" to 5L), mapOf("load" to "x"), "junk", mapOf("load" to 4.0, "reps" to 0L)))
        )

    @Test fun `rest-pause extra reps stay separate from straight reps, volume and progression`() {
        val rpSet = LoggedSet(
            docId = "rp1",
            dateKey = "2026-11-30",
            exerciseId = "bench_press",
            reps = 7,
            weightKg = 80.0,
            notes = "",
            timestampMillis = 0L,
            setType = SetType.REST_PAUSE,
            restPauses = listOf(RestPauseStep(10, 3), RestPauseStep(15, 2))
        )
        // Main set stays 7 reps (not 7+3+2=12); volume counts only the 7 straight reps
        assertEquals(7, rpSet.reps)
        assertEquals(5, rpSet.restPauses.sumOf { it.reps })
        assertEquals(7 * 80.0, rpSet.volumeKg, 0.001)
        assertEquals(7 * 80.0, rpSet.volume, 0.001)

        // Progression sees 7 straight reps (aims for 8 at 80 kg), never jumping load as if 12 reps were hit
        val suggestion = suggestNextSet(listOf(rpSet), UnitSystem.METRIC)
        assertEquals(8, suggestion?.next?.reps)
        assertEquals(80.0, suggestion?.next?.weight ?: 0.0, 0.001)
    }

    @Test fun `rest-pause rounds serialize cleanly and skip broken entries`() {
        val extras = SetDocFields.extrasOf(
            SetEntry(reps = 7, weight = 80.0, setType = SetType.REST_PAUSE, restPauses = listOf(RestPauseStep(10, 3), RestPauseStep(15, 2)))
        )
        assertEquals(
            listOf(mapOf("pauseSeconds" to 10L, "reps" to 3L), mapOf("pauseSeconds" to 15L, "reps" to 2L)),
            extras["restPauses"]
        )
        assertEquals(
            listOf(RestPauseStep(10, 3)),
            SetDocFields.restPausesOf(listOf(mapOf("pauseSeconds" to 10L, "reps" to 3L), mapOf("pauseSeconds" to 0L, "reps" to 2L), "bad"))
        )
    }
}

class ExerciseCatalogNamesTest {
    @Test fun `catalog ids map back to their spelling`() {
        org.junit.Assert.assertEquals("Leg Press", com.FreeRave.shredzilla.models.catalogNameForId("leg_press"))
        org.junit.Assert.assertEquals("Close-Grip Row", com.FreeRave.shredzilla.models.catalogNameForId("close-grip_row"))
        org.junit.Assert.assertNull(com.FreeRave.shredzilla.models.catalogNameForId("my_own_machine"))
    }
}
