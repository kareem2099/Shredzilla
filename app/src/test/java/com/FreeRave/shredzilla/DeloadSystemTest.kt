package com.FreeRave.shredzilla

import com.FreeRave.shredzilla.badges.BadgeInput
import com.FreeRave.shredzilla.badges.BadgeStats
import com.FreeRave.shredzilla.badges.evaluateBadges
import com.FreeRave.shredzilla.models.DropStep
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.models.RestPauseStep
import com.FreeRave.shredzilla.models.SetEntry
import com.FreeRave.shredzilla.models.SetType
import com.FreeRave.shredzilla.models.Tempo
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.utils.DeloadPeriod
import com.FreeRave.shredzilla.utils.DeloadReturnMode
import com.FreeRave.shredzilla.utils.DeloadSignalKind
import com.FreeRave.shredzilla.utils.DeloadStyle
import com.FreeRave.shredzilla.utils.MuscleHeat
import com.FreeRave.shredzilla.utils.ReadinessLevel
import com.FreeRave.shredzilla.utils.RecoveryStatus
import com.FreeRave.shredzilla.utils.activeDeloadPeriod
import com.FreeRave.shredzilla.utils.analyzeDeloadNeed
import com.FreeRave.shredzilla.utils.buildDeloadPreview
import com.FreeRave.shredzilla.utils.shouldApplyDeloadGuard
import com.FreeRave.shredzilla.utils.computeDeloadOutcome
import com.FreeRave.shredzilla.utils.createSevenDayDeloadPeriod
import com.FreeRave.shredzilla.utils.daysAgoMillis
import com.FreeRave.shredzilla.utils.deloadEntry
import com.FreeRave.shredzilla.utils.deloadTargetSets
import com.FreeRave.shredzilla.utils.effectiveReturnModeFor
import com.FreeRave.shredzilla.utils.inferredDeloadTargetSetsForExercise
import com.FreeRave.shredzilla.utils.isDeloadDate
import com.FreeRave.shredzilla.utils.isFatigueDeloadSuggested
import com.FreeRave.shredzilla.utils.lastNonDeloadSession
import com.FreeRave.shredzilla.utils.mergeDeloadPeriods
import com.FreeRave.shredzilla.utils.resolveInitialSetEntry
import com.FreeRave.shredzilla.utils.sanitizeForDeload
import com.FreeRave.shredzilla.utils.suggestNextSet
import com.FreeRave.shredzilla.utils.weekKeyForDayKey
import com.FreeRave.shredzilla.utils.weeklyProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

class DeloadSystemTest {

    @Test
    fun deloadEntry_scalesBarbellWeightsCleanlyInMetricAndImperial() {
        val baseMetric = SetEntry(reps = 8, weight = 100.0)
        assertEquals(60.0, deloadEntry(baseMetric, DeloadStyle.CLASSIC, UnitSystem.METRIC).weight, 0.001)
        assertEquals(85.0, deloadEntry(baseMetric, DeloadStyle.VOLUME_CUT, UnitSystem.METRIC).weight, 0.001)
        assertEquals(50.0, deloadEntry(baseMetric, DeloadStyle.TECHNIQUE, UnitSystem.METRIC).weight, 0.001)

        // 80 kg * 60% = 48.0 -> snaps cleanly to 47.5 kg (2.5 kg step)
        assertEquals(47.5, deloadEntry(SetEntry(reps = 8, weight = 80.0), DeloadStyle.CLASSIC, UnitSystem.METRIC).weight, 0.001)

        // 225 lb * 60% = 135 lb (5 lb step)
        assertEquals(135.0, deloadEntry(SetEntry(reps = 8, weight = 225.0), DeloadStyle.CLASSIC, UnitSystem.IMPERIAL).weight, 0.001)
    }

    @Test
    fun deloadEntry_keepsPerSideWeightsOnCleanSingleSideSteps() {
        // 40 kg total (20 kg per side) * 60% = 24 kg -> snaps to 25 kg total (12.5 kg per side)
        val perSide = SetEntry(reps = 10, weight = 40.0, perSide = true)
        val scaled = deloadEntry(perSide, DeloadStyle.CLASSIC, UnitSystem.METRIC)
        assertEquals(25.0, scaled.weight, 0.001)
        assertTrue(scaled.perSide)
    }

    @Test
    fun deloadEntry_scalesPlateStacksAndBodyweightSets() {
        val stack = SetEntry(reps = 10, weight = 0.0, plates = 12)
        assertEquals(7, deloadEntry(stack, DeloadStyle.CLASSIC, UnitSystem.METRIC).plates)
        assertEquals(10, deloadEntry(stack, DeloadStyle.VOLUME_CUT, UnitSystem.METRIC).plates)

        val bw = SetEntry(reps = 10, weight = 0.0, bodyweight = true)
        assertEquals(7, deloadEntry(bw, DeloadStyle.CLASSIC, UnitSystem.METRIC).reps)

        val weightedBw = SetEntry(reps = 8, weight = 20.0, bodyweight = true)
        assertEquals(12.5, deloadEntry(weightedBw, DeloadStyle.CLASSIC, UnitSystem.METRIC).weight, 0.001)
    }

    @Test
    fun deloadTargetSets_halvesClassicAndPreservesMinimumOne() {
        assertEquals(2..2, deloadTargetSets(3..4, DeloadStyle.CLASSIC))
        assertEquals(2..3, deloadTargetSets(4..5, DeloadStyle.CLASSIC))
        assertEquals(1..1, deloadTargetSets(1..1, DeloadStyle.CLASSIC))
        assertEquals(3..3, deloadTargetSets(3..4, DeloadStyle.TECHNIQUE))
    }

    @Test
    fun suggestNextSet_deloadWeekScalesDownAndNextNormalWeekSkipsDeloadHistory() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val hardDay = "2026-11-10"
        val deloadDay = "2026-11-17"
        val returnDay = "2026-11-24"
        val deloadWeekKey = requireNotNull(weekKeyForDayKey(deloadDay))

        val history = listOf(
            LoggedSet(docId = "1", exerciseId = "bench_press", dateKey = hardDay, timestampMillis = sdf.parse(hardDay)!!.time, reps = 8, weightKg = 100.0, notes = ""),
            LoggedSet(docId = "2", exerciseId = "bench_press", dateKey = deloadDay, timestampMillis = sdf.parse(deloadDay)!!.time, reps = 8, weightKg = 60.0, notes = ""),
        )

        // During the deload week itself: suggests 60% of the real 100 kg session
        val duringDeload = suggestNextSet(
            history = history.take(1),
            unitSystem = UnitSystem.METRIC,
            deloadWeeks = setOf(deloadWeekKey),
            isDeloadWeek = true,
            deloadStyle = DeloadStyle.CLASSIC,
            now = sdf.parse(deloadDay)!!.time
        )
        assertNotNull(duringDeload)
        assertTrue(duringDeload!!.isDeload)
        assertEquals(60.0, duringDeload.next.weight, 0.001)
        assertEquals(100.0, duringDeload.basedOn.weight, 0.001)

        // The week after deload: default MATCH_LAST skips the light 60 kg deload session and matches 100 kg x 8
        val afterMatch = suggestNextSet(
            history = history,
            unitSystem = UnitSystem.METRIC,
            deloadWeeks = setOf(deloadWeekKey),
            isDeloadWeek = false,
            deloadReturnMode = DeloadReturnMode.MATCH_LAST,
            now = sdf.parse(returnDay)!!.time
        )
        assertNotNull(afterMatch)
        assertFalse(afterMatch!!.isDeload)
        assertTrue(afterMatch.isReturnFromDeload)
        assertEquals(100.0, afterMatch.next.weight, 0.001)
        assertEquals(8, afterMatch.next.reps)

        // RAMP_BACK eases in at ~90% (90 kg x 8)
        val afterRamp = suggestNextSet(
            history = history,
            unitSystem = UnitSystem.METRIC,
            deloadWeeks = setOf(deloadWeekKey),
            isDeloadWeek = false,
            deloadReturnMode = DeloadReturnMode.RAMP_BACK,
            now = sdf.parse(returnDay)!!.time
        )
        assertNotNull(afterRamp)
        assertTrue(afterRamp!!.isReturnFromDeload)
        assertEquals(90.0, afterRamp.next.weight, 0.001)
        assertEquals(8, afterRamp.next.reps)

        // PUSH_FORWARD resumes normal double progression immediately (100 kg x 9)
        val afterPush = suggestNextSet(
            history = history,
            unitSystem = UnitSystem.METRIC,
            deloadWeeks = setOf(deloadWeekKey),
            isDeloadWeek = false,
            deloadReturnMode = DeloadReturnMode.PUSH_FORWARD,
            now = sdf.parse(returnDay)!!.time
        )
        assertNotNull(afterPush)
        assertFalse(afterPush!!.isDeload)
        assertEquals(100.0, afterPush.next.weight, 0.001)
        assertEquals(9, afterPush.next.reps)
    }

    @Test
    fun weeklyProgress_respectsCustomCycleAndManualOnly() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val now = sdf.parse("2026-12-05")!!.time
        val days = (1..4).map { weeksAgo ->
            java.util.Calendar.getInstance().apply {
                timeInMillis = now
                add(java.util.Calendar.WEEK_OF_YEAR, -weeksAgo)
            }.time.let(sdf::format)
        }.toSet()
        val fourWeek = weeklyProgress(days, goal = 1, deloadWeeks = emptySet(), now = now, deloadCycleWeeks = 4)
        assertTrue(fourWeek.deloadDue)
        val sixWeek = weeklyProgress(days, goal = 1, deloadWeeks = emptySet(), now = now, deloadCycleWeeks = 6)
        assertFalse(sixWeek.deloadDue)
        val manual = weeklyProgress(days, goal = 1, deloadWeeks = emptySet(), now = now, deloadCycleWeeks = 0)
        assertFalse(manual.deloadDue)
    }

    @Test
    fun fatigueDeloadSuggested_triggersAtThreeFatiguedMuscles() {
        val twoFatigued = listOf(
            MuscleHeat("Chest", 18, 1f, RecoveryStatus.FATIGUED),
            MuscleHeat("Back", 17, 0.94f, RecoveryStatus.FATIGUED),
            MuscleHeat("Legs", 10, 0.55f, RecoveryStatus.ACTIVE),
        )
        assertFalse(isFatigueDeloadSuggested(twoFatigued))
        val threeFatigued = twoFatigued + MuscleHeat("Shoulders", 16, 0.89f, RecoveryStatus.FATIGUED)
        assertTrue(isFatigueDeloadSuggested(threeFatigued))
    }

    @Test
    fun sanitizeForDeload_stripsIntensifiersAndCapsTempoByStyle() {
        val intense = SetEntry(
            reps = 8,
            weight = 100.0,
            setType = SetType.REST_PAUSE,
            peak = true,
            drops = listOf(DropStep(80.0, 8)),
            restPauses = listOf(RestPauseStep(15, 3)),
            tempo = Tempo(eccentricSeconds = 5, pauseSeconds = 5)
        )

        val classic = sanitizeForDeload(intense, DeloadStyle.CLASSIC)
        assertEquals(SetType.NORMAL, classic.setType)
        assertFalse(classic.peak)
        assertTrue(classic.drops.isEmpty())
        assertTrue(classic.restPauses.isEmpty())
        assertEquals(null, classic.tempo.eccentricSeconds)
        assertEquals(null, classic.tempo.pauseSeconds)

        val technique = sanitizeForDeload(intense, DeloadStyle.TECHNIQUE)
        assertEquals(SetType.NORMAL, technique.setType)
        assertFalse(technique.peak)
        assertEquals(1, technique.tempo.eccentricSeconds)
        assertEquals(1, technique.tempo.pauseSeconds)

        // Warm-up stays Warm-up
        val warmUp = sanitizeForDeload(SetEntry(reps = 10, weight = 40.0, setType = SetType.WARMUP), DeloadStyle.CLASSIC)
        assertEquals(SetType.WARMUP, warmUp.setType)
    }

    @Test
    fun lastNonDeloadSession_skipsDeloadWeekForLastTimeComparison() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val hardDay = "2026-11-10"
        val deloadDay = "2026-11-17"
        val returnDay = "2026-11-24"
        val deloadWeekKey = requireNotNull(weekKeyForDayKey(deloadDay))
        val sets = listOf(
            LoggedSet(docId = "1", exerciseId = "squat", dateKey = hardDay, timestampMillis = sdf.parse(hardDay)!!.time, reps = 6, weightKg = 120.0, notes = ""),
            LoggedSet(docId = "2", exerciseId = "squat", dateKey = deloadDay, timestampMillis = sdf.parse(deloadDay)!!.time, reps = 6, weightKg = 72.5, notes = ""),
        )
        val last = lastNonDeloadSession(sets, beforeMillis = sdf.parse(returnDay)!!.time, deloadWeeks = setOf(deloadWeekKey))
        assertEquals(1, last.size)
        assertEquals(hardDay, last.first().dateKey)
        assertEquals(120.0, last.first().weightKg, 0.001)
    }

    @Test
    fun deloadBadges_evaluateActiveRecoveryCountAndSupercompensation() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val preDay = "2026-11-10"
        val deloadDay = "2026-11-17"
        val prDay = "2026-11-24"
        val deloadWeekKey = requireNotNull(weekKeyForDayKey(deloadDay))
        val sets = mapOf(
            "bench_press" to listOf(
                LoggedSet(docId = "1", exerciseId = "bench_press", dateKey = preDay, timestampMillis = sdf.parse(preDay)!!.time, reps = 8, weightKg = 100.0, notes = ""),
                LoggedSet(docId = "2", exerciseId = "bench_press", dateKey = deloadDay, timestampMillis = sdf.parse(deloadDay)!!.time, reps = 8, weightKg = 60.0, notes = ""),
                LoggedSet(docId = "3", exerciseId = "bench_press", dateKey = prDay, timestampMillis = sdf.parse(prDay)!!.time, reps = 8, weightKg = 105.0, notes = ""),
            )
        )
        val statuses = evaluateBadges(
            BadgeInput(
                now = sdf.parse(prDay)!!.time,
                unitSystem = UnitSystem.METRIC,
                history = sets,
                workoutLogs = emptyList(),
                records = emptyMap(),
                measurements = emptyList(),
                streakWeeks = 0,
                weeklyGoalMet = false,
                deloadWeeks = setOf(deloadWeekKey, "2026-09-20", "2026-08-02"),
                lists = emptyList(),
                ownsLifetime = false,
                supporterTips = 0,
                foundingNumber = null,
                stats = BadgeStats(),
                events = emptyList(),
                earned = emptyMap()
            )
        ).associateBy { it.badge.id }

        assertTrue(statuses["deload"]!!.isEarned)
        assertTrue(statuses["deload_trained"]!!.isEarned)
        assertTrue(statuses["deload_3"]!!.isEarned)
        assertTrue(statuses["deload_comeback"]!!.isEarned)
        assertFalse(statuses["deload_6"]!!.isEarned)
        assertEquals(3, statuses["deload_6"]!!.current)
    }

    @Test
    fun deloadEntry_neverIncreasesTinyLoadsAndClearsStackAdded() {
        val tinyMetric = SetEntry(reps = 15, weight = 1.0)
        val scaledMetric = deloadEntry(tinyMetric, DeloadStyle.CLASSIC, UnitSystem.METRIC)
        assertTrue("1 kg deload must never exceed 1 kg (was ${scaledMetric.weight})", scaledMetric.weight <= 1.0)
        assertEquals(0.5, scaledMetric.weight, 0.001)

        val tinyImperial = SetEntry(reps = 15, weight = 2.0)
        val scaledImperial = deloadEntry(tinyImperial, DeloadStyle.CLASSIC, UnitSystem.IMPERIAL)
        assertTrue("2 lb deload must never exceed 2 lb (was ${scaledImperial.weight})", scaledImperial.weight <= 2.0)
        assertEquals(1.0, scaledImperial.weight, 0.001)

        val stackWithAddon = SetEntry(reps = 10, weight = 0.0, plates = 10, stackAdded = 5.0)
        val scaledStack = deloadEntry(stackWithAddon, DeloadStyle.CLASSIC, UnitSystem.METRIC)
        assertEquals(6, scaledStack.plates)
        assertEquals(0.0, scaledStack.stackAdded, 0.001)
    }

    @Test
    fun resolveInitialSetEntry_unifiesPrefillWithDeloadAndPreservesManualEditToday() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val preDay = "2026-11-10"
        val today = "2026-11-17"
        val period = DeloadPeriod(startDate = today, endDate = "2026-11-23", style = DeloadStyle.CLASSIC, loadPercent = 60)
        val priorOnly = listOf(
            LoggedSet(docId = "1", exerciseId = "bench_press", dateKey = preDay, timestampMillis = sdf.parse(preDay)!!.time, reps = 8, weightKg = 100.0, notes = "")
        )

        // First set today during deload: prefill (and lock-screen quickEntry) MUST be scaled to 60 kg, NOT 100 kg!
        val firstSet = resolveInitialSetEntry(
            history = priorOnly,
            unitSystem = UnitSystem.METRIC,
            todayKey = today,
            isDeloadActive = true,
            applyDeloadScaling = true,
            deloadStyle = DeloadStyle.CLASSIC,
            deloadLoadPercent = 60,
            deloadPeriods = listOf(period)
        )
        assertEquals(60.0, firstSet.weight, 0.001)

        // After user manually logs 70 kg today, next set today preserves their 70 kg edit!
        val withManualToday = priorOnly + LoggedSet(
            docId = "2", exerciseId = "bench_press", dateKey = today, timestampMillis = sdf.parse(today)!!.time + 1000, reps = 8, weightKg = 70.0, notes = ""
        )
        val secondSet = resolveInitialSetEntry(
            history = withManualToday,
            unitSystem = UnitSystem.METRIC,
            todayKey = today,
            isDeloadActive = true,
            applyDeloadScaling = true,
            deloadStyle = DeloadStyle.CLASSIC,
            deloadLoadPercent = 60,
            deloadPeriods = listOf(period)
        )
        assertEquals(70.0, secondSet.weight, 0.001)
    }

    @Test
    fun midWeekDeloadPeriod_doesNotRetroactivelyExcludeEarlierHeavySessions() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val monday = "2026-11-16"
        val thursday = "2026-11-19"
        val period = DeloadPeriod(startDate = thursday, endDate = "2026-11-25", style = DeloadStyle.CLASSIC, loadPercent = 60)

        assertFalse(isDeloadDate(monday, listOf(period)))
        assertTrue(isDeloadDate(thursday, listOf(period)))

        val history = listOf(
            LoggedSet(docId = "1", exerciseId = "squat", dateKey = monday, timestampMillis = sdf.parse(monday)!!.time, reps = 5, weightKg = 140.0, notes = "")
        )
        val deloadSuggestion = suggestNextSet(
            history = history,
            unitSystem = UnitSystem.METRIC,
            deloadPeriods = listOf(period),
            isDeloadWeek = true,
            deloadStyle = DeloadStyle.CLASSIC,
            deloadLoadPercent = 60,
            now = sdf.parse(thursday)!!.time
        )
        assertNotNull(deloadSuggestion)
        assertEquals(140.0, deloadSuggestion!!.basedOn.weight, 0.001)
        assertEquals(85.0, deloadSuggestion.next.weight, 0.001)
    }

    @Test
    fun weeklyProgress_ignoresSingleStrayDayWhenGoalIsHigher() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val now = sdf.parse("2026-12-05")!!.time
        // Only 1 stray training day in each of the last 4 weeks, while goal = 4 days/week -> should NOT count as 4 hard weeks!
        val strayDays = (1..4).map { weeksAgo ->
            java.util.Calendar.getInstance().apply {
                timeInMillis = now
                add(java.util.Calendar.WEEK_OF_YEAR, -weeksAgo)
            }.time.let(sdf::format)
        }.toSet()
        val progress = weeklyProgress(strayDays, goal = 4, deloadWeeks = emptySet(), now = now, deloadCycleWeeks = 4)
        assertEquals(0, progress.weeksSinceDeload)
        assertFalse(progress.deloadDue)
    }

    @Test
    fun analyzeDeloadNeed_distinguishesPerformanceDipReadinessAndLowData() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val now = sdf.parse("2026-12-05")!!.time
        val wp = weeklyProgress(emptySet(), goal = 4, deloadWeeks = emptySet(), now = now)

        val lowData = analyzeDeloadNeed(emptyMap(), wp, readiness = null, now = now)
        assertFalse(lowData.suggested)
        assertEquals(DeloadSignalKind.NOT_ENOUGH_DATA, lowData.kind)

        val drained = analyzeDeloadNeed(emptyMap(), wp, readiness = ReadinessLevel.DRAINED, now = now)
        assertTrue(drained.suggested)
        assertEquals(DeloadSignalKind.SUBJECTIVE_FATIGUE, drained.kind)

        val d1 = "2026-11-28"
        val d2 = "2026-12-03"
        val dippedHistory = mapOf(
            "bench_press" to listOf(
                LoggedSet(docId = "1", exerciseId = "bench_press", dateKey = d1, timestampMillis = sdf.parse(d1)!!.time, reps = 8, weightKg = 100.0, notes = ""),
                LoggedSet(docId = "2", exerciseId = "bench_press", dateKey = d2, timestampMillis = sdf.parse(d2)!!.time, reps = 6, weightKg = 90.0, notes = "")
            ),
            "squat" to listOf(
                LoggedSet(docId = "3", exerciseId = "squat", dateKey = d1, timestampMillis = sdf.parse(d1)!!.time, reps = 8, weightKg = 120.0, notes = ""),
                LoggedSet(docId = "4", exerciseId = "squat", dateKey = d2, timestampMillis = sdf.parse(d2)!!.time, reps = 6, weightKg = 105.0, notes = "")
            )
        )
        val perfDip = analyzeDeloadNeed(dippedHistory, wp, readiness = null, now = now)
        assertTrue(perfDip.suggested)
        assertEquals(DeloadSignalKind.PERFORMANCE_DIP, perfDip.kind)
        assertEquals(2, perfDip.dippedExercises)
    }

    @Test
    fun buildDeloadPreview_infersSetCountsWithoutTargetSets() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val now = sdf.parse("2026-12-05")!!.time
        val day = "2026-12-03"
        val t = sdf.parse(day)!!.time
        val history = mapOf(
            "bench_press" to listOf(
                LoggedSet(docId = "1", exerciseId = "bench_press", dateKey = day, timestampMillis = t, reps = 8, weightKg = 100.0, notes = ""),
                LoggedSet(docId = "2", exerciseId = "bench_press", dateKey = day, timestampMillis = t + 1000, reps = 8, weightKg = 100.0, notes = ""),
                LoggedSet(docId = "3", exerciseId = "bench_press", dateKey = day, timestampMillis = t + 2000, reps = 8, weightKg = 100.0, notes = "")
            )
        )
        val preview = buildDeloadPreview(
            history = history,
            exerciseNameOf = { "Bench Press" },
            unitSystem = UnitSystem.METRIC,
            style = DeloadStyle.CLASSIC,
            loadPercent = 60,
            periods = emptyList(),
            legacyDeloadWeeks = emptySet(),
            now = now
        )
        assertEquals(1, preview.size)
        assertEquals(3, preview[0].beforeSets)
        assertEquals(2, preview[0].afterSets)
        assertEquals(100.0, preview[0].beforeEntry.weight, 0.001)
        assertEquals(60.0, preview[0].afterEntry.weight, 0.001)
    }

    @Test
    fun newExerciseLoggedDuringDeload_neverCompoundsDeloadOnNextDay() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val day1 = "2026-12-01"
        val day2 = "2026-12-02"
        val day3 = "2026-12-03"
        val period = DeloadPeriod(startDate = day1, endDate = "2026-12-07", style = DeloadStyle.CLASSIC, loadPercent = 60)

        val day1Only = listOf(
            LoggedSet(docId = "1", exerciseId = "new_lift", dateKey = day1, timestampMillis = sdf.parse(day1)!!.time, reps = 10, weightKg = 60.0, notes = "")
        )

        // Day 2: no non-deload baseline exists -> suggestion must be null and prefill must stay 60 kg (NOT 35 kg!)
        val day2Suggestion = suggestNextSet(
            history = day1Only,
            unitSystem = UnitSystem.METRIC,
            deloadPeriods = listOf(period),
            isDeloadWeek = true,
            deloadStyle = DeloadStyle.CLASSIC,
            deloadLoadPercent = 60,
            now = sdf.parse(day2)!!.time
        )
        assertEquals(null, day2Suggestion)

        val day2Initial = resolveInitialSetEntry(
            history = day1Only,
            unitSystem = UnitSystem.METRIC,
            todayKey = day2,
            isDeloadActive = true,
            applyDeloadScaling = true,
            deloadStyle = DeloadStyle.CLASSIC,
            deloadLoadPercent = 60,
            deloadPeriods = listOf(period),
            suggestion = day2Suggestion
        )
        assertEquals(60.0, day2Initial.weight, 0.001)

        // Day 3 after logging 60 kg again on Day 2: still 60 kg (never drops to 20 kg!)
        val day1And2 = day1Only + LoggedSet(docId = "2", exerciseId = "new_lift", dateKey = day2, timestampMillis = sdf.parse(day2)!!.time, reps = 10, weightKg = 60.0, notes = "")
        val day3Initial = resolveInitialSetEntry(
            history = day1And2,
            unitSystem = UnitSystem.METRIC,
            todayKey = day3,
            isDeloadActive = true,
            applyDeloadScaling = true,
            deloadStyle = DeloadStyle.CLASSIC,
            deloadLoadPercent = 60,
            deloadPeriods = listOf(period)
        )
        assertEquals(60.0, day3Initial.weight, 0.001)
    }

    @Test
    fun topSetVsBackoffSet_coachAndPrefillBothUseTopSetOfLastNormalSession() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val normalDay = "2026-11-28"
        val deloadDay = "2026-12-03"
        val t = sdf.parse(normalDay)!!.time
        val period = DeloadPeriod(startDate = deloadDay, endDate = "2026-12-09", style = DeloadStyle.CLASSIC, loadPercent = 60)

        // Set 1 = 100 kg x 8 (top set), Set 2 = 80 kg x 10 (lighter backoff/last set)
        val history = listOf(
            LoggedSet(docId = "1", exerciseId = "bench_press", dateKey = normalDay, timestampMillis = t, reps = 8, weightKg = 100.0, notes = ""),
            LoggedSet(docId = "2", exerciseId = "bench_press", dateKey = normalDay, timestampMillis = t + 60_000, reps = 10, weightKg = 80.0, notes = "")
        )

        val suggestion = suggestNextSet(
            history = history,
            unitSystem = UnitSystem.METRIC,
            deloadPeriods = listOf(period),
            isDeloadWeek = true,
            deloadStyle = DeloadStyle.CLASSIC,
            deloadLoadPercent = 60,
            now = sdf.parse(deloadDay)!!.time
        )
        assertNotNull(suggestion)
        assertEquals(60.0, suggestion!!.next.weight, 0.001)
        assertEquals(8, suggestion.next.reps)

        // Prefill (screen + lock-screen quickEntry) MUST also be 60 kg x 8, NOT 47.5 kg from the 80 kg backoff set!
        val initial = resolveInitialSetEntry(
            history = history,
            unitSystem = UnitSystem.METRIC,
            todayKey = deloadDay,
            isDeloadActive = true,
            applyDeloadScaling = true,
            deloadStyle = DeloadStyle.CLASSIC,
            deloadLoadPercent = 60,
            deloadPeriods = listOf(period),
            suggestion = suggestion
        )
        assertEquals(60.0, initial.weight, 0.001)
        assertEquals(8, initial.reps)

        // After user manually logs 55 kg today, next set today keeps their 55 kg edit
        val withManual = history + LoggedSet(docId = "3", exerciseId = "bench_press", dateKey = deloadDay, timestampMillis = sdf.parse(deloadDay)!!.time, reps = 8, weightKg = 55.0, notes = "")
        val secondToday = resolveInitialSetEntry(
            history = withManual,
            unitSystem = UnitSystem.METRIC,
            todayKey = deloadDay,
            isDeloadActive = true,
            applyDeloadScaling = true,
            deloadStyle = DeloadStyle.CLASSIC,
            deloadLoadPercent = 60,
            deloadPeriods = listOf(period),
            suggestion = suggestion
        )
        assertEquals(55.0, secondToday.weight, 0.001)
    }

    @Test
    fun analyzeDeloadNeed_weeklyBaselineIsOrderIndependent() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val now = sdf.parse("2026-12-05")!!.time
        val wp = weeklyProgress(emptySet(), goal = 4, deloadWeeks = emptySet(), now = now)

        // 5 prior weeks (oldest -> newest): 40, 40, 10, 10, 10 sets; current week = 20 sets.
        // True 4 most recent prior weeks = (40 + 10 + 10 + 10) / 4 = 17.5 -> +14% (NEVER -20%!).
        val countsByWeeksAgo = listOf(5 to 40, 4 to 40, 3 to 10, 2 to 10, 1 to 10, 0 to 20)
        val setsOldestFirst = countsByWeeksAgo.flatMap { (weeksAgo, count) ->
            val cal = java.util.Calendar.getInstance().apply {
                timeInMillis = now
                add(java.util.Calendar.WEEK_OF_YEAR, -weeksAgo)
            }
            val dayKey = sdf.format(cal.time)
            (1..count).map { i ->
                LoggedSet(
                    docId = "w${weeksAgo}_$i",
                    exerciseId = "bench_press",
                    dateKey = dayKey,
                    timestampMillis = cal.timeInMillis + i * 1000L,
                    reps = 8,
                    weightKg = 100.0,
                    notes = ""
                )
            }
        }
        val setsNewestFirst = setsOldestFirst.reversed()

        val recOldestFirst = analyzeDeloadNeed(mapOf("bench_press" to setsOldestFirst), wp, now = now)
        val recNewestFirst = analyzeDeloadNeed(mapOf("bench_press" to setsNewestFirst), wp, now = now)

        assertEquals(14, recOldestFirst.volumeDeltaPercent)
        assertEquals(14, recNewestFirst.volumeDeltaPercent)
    }

    @Test
    fun inferredDeloadTargetSets_matchesPreviewAndAppliesToWorkoutSessionWithoutListTarget() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val now = sdf.parse("2026-12-05")!!.time
        val priorDay = "2026-12-01"
        val t = sdf.parse(priorDay)!!.time
        val priorSets = listOf(
            LoggedSet(docId = "1", exerciseId = "bench_press", dateKey = priorDay, timestampMillis = t, reps = 8, weightKg = 100.0, notes = ""),
            LoggedSet(docId = "2", exerciseId = "bench_press", dateKey = priorDay, timestampMillis = t + 1000, reps = 8, weightKg = 100.0, notes = ""),
            LoggedSet(docId = "3", exerciseId = "bench_press", dateKey = priorDay, timestampMillis = t + 2000, reps = 8, weightKg = 100.0, notes = "")
        )

        val inferred = inferredDeloadTargetSetsForExercise(priorSets, DeloadStyle.CLASSIC, emptyList(), emptySet(), now)
        assertEquals(2..2, inferred)

        val session = com.FreeRave.shredzilla.workout.WorkoutSession("custom_list", "Push", now).apply {
            exercises = listOf(com.FreeRave.shredzilla.models.ExerciseDisplayInfo("bench_press", "Bench Press", null))
            targetSets = null // Hand-made list with NO saved targetSets
            exerciseTargetSets = mapOf("bench_press" to inferred!!)
        }
        assertEquals(2..2, session.targetSetsFor("bench_press"))

        val oneSetDone = mapOf("bench_press" to listOf(
            LoggedSet(docId = "d1", exerciseId = "bench_press", dateKey = "2026-12-05", timestampMillis = now + 1000, reps = 8, weightKg = 60.0, notes = "")
        ))
        assertFalse(session.targetMet(oneSetDone))

        val twoSetsDone = mapOf("bench_press" to (oneSetDone["bench_press"]!! +
            LoggedSet(docId = "d2", exerciseId = "bench_press", dateKey = "2026-12-05", timestampMillis = now + 2000, reps = 8, weightKg = 60.0, notes = "")))
        assertTrue(session.targetMet(twoSetsDone))
    }

    @Test
    fun unilateralThreePairs_infersTwoSetsAndPreviewsThreeToTwo() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val now = sdf.parse("2026-12-05")!!.time
        val day = "2026-12-01"
        val t = sdf.parse(day)!!.time
        // 3 sets per side = 6 stored rows (L+R x 3)
        val unilateralSets = listOf(
            LoggedSet(docId = "1L", exerciseId = "single_arm_row", dateKey = day, timestampMillis = t, reps = 10, weightKg = 30.0, notes = "", side = com.FreeRave.shredzilla.models.Side.LEFT),
            LoggedSet(docId = "1R", exerciseId = "single_arm_row", dateKey = day, timestampMillis = t + 1000, reps = 10, weightKg = 30.0, notes = "", side = com.FreeRave.shredzilla.models.Side.RIGHT),
            LoggedSet(docId = "2L", exerciseId = "single_arm_row", dateKey = day, timestampMillis = t + 2000, reps = 10, weightKg = 30.0, notes = "", side = com.FreeRave.shredzilla.models.Side.LEFT),
            LoggedSet(docId = "2R", exerciseId = "single_arm_row", dateKey = day, timestampMillis = t + 3000, reps = 10, weightKg = 30.0, notes = "", side = com.FreeRave.shredzilla.models.Side.RIGHT),
            LoggedSet(docId = "3L", exerciseId = "single_arm_row", dateKey = day, timestampMillis = t + 4000, reps = 10, weightKg = 30.0, notes = "", side = com.FreeRave.shredzilla.models.Side.LEFT),
            LoggedSet(docId = "3R", exerciseId = "single_arm_row", dateKey = day, timestampMillis = t + 5000, reps = 10, weightKg = 30.0, notes = "", side = com.FreeRave.shredzilla.models.Side.RIGHT),
        )

        val inferred = inferredDeloadTargetSetsForExercise(unilateralSets, DeloadStyle.CLASSIC, emptyList(), emptySet(), now)
        assertEquals(2..2, inferred)

        val preview = buildDeloadPreview(
            history = mapOf("single_arm_row" to unilateralSets),
            exerciseNameOf = { "Single-Arm Row" },
            unitSystem = UnitSystem.METRIC,
            style = DeloadStyle.CLASSIC,
            loadPercent = 60,
            periods = emptyList(),
            legacyDeloadWeeks = emptySet(),
            now = now
        )
        assertEquals(1, preview.size)
        assertEquals(3, preview[0].beforeSets)
        assertEquals(2, preview[0].afterSets)
    }

    @Test
    fun endingDeloadEarly_preservesDeloadClassificationOnLoggedSet() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val normalDay = "2026-11-28"
        val deloadDay = "2026-12-03"
        val returnDay = "2026-12-05"
        // User logged 100 kg normally, started deload on Dec 3, logged 60 kg (stamped deload=true),
        // then tapped "End deload early" on Dec 3 so the period was removed (periods = emptyList()).
        val history = listOf(
            LoggedSet(docId = "1", exerciseId = "bench_press", dateKey = normalDay, timestampMillis = sdf.parse(normalDay)!!.time, reps = 8, weightKg = 100.0, notes = ""),
            LoggedSet(docId = "2", exerciseId = "bench_press", dateKey = deloadDay, timestampMillis = sdf.parse(deloadDay)!!.time, reps = 8, weightKg = 60.0, notes = "", deload = true)
        )

        // Same day after ending deload early: prefill must skip the morning's deload-stamped 60 kg set and restore 100 kg!
        val sameDayNormal = resolveInitialSetEntry(
            history = history,
            unitSystem = UnitSystem.METRIC,
            todayKey = deloadDay,
            isDeloadActive = false,
            applyDeloadScaling = false,
            deloadStyle = DeloadStyle.CLASSIC,
            deloadLoadPercent = 60,
            deloadPeriods = emptyList()
        )
        assertEquals(100.0, sameDayNormal.weight, 0.001)

        // Next session after ending deload early: coach must base progression on 100 kg, NOT 60 kg!
        val nextSession = suggestNextSet(
            history = history,
            unitSystem = UnitSystem.METRIC,
            deloadPeriods = emptyList(),
            isDeloadWeek = false,
            deloadReturnMode = DeloadReturnMode.MATCH_LAST,
            now = sdf.parse(returnDay)!!.time
        )
        assertNotNull(nextSession)
        assertEquals(100.0, nextSession!!.basedOn.weight, 0.001)
        assertEquals(100.0, nextSession.next.weight, 0.001)
    }

    @Test
    fun mergeDeloadPeriods_replacesOverlappingFuturePeriodAndTrimsAlreadyStarted() {
        // Case 1: Future 7..13 (50%) exists; on day 5 user starts 5..11 (60%) -> day 7 MUST be 60%, NOT 50%!
        val existingFuture = listOf(DeloadPeriod("2026-12-07", "2026-12-13", DeloadStyle.TECHNIQUE, 50))
        val merged1 = mergeDeloadPeriods(
            existing = existingFuture,
            incoming = DeloadPeriod("2026-12-05", "2026-12-11", DeloadStyle.CLASSIC, 60),
            todayKey = "2026-12-05"
        )
        assertEquals(1, merged1.size)
        assertEquals(60, activeDeloadPeriod(merged1, "2026-12-07")?.loadPercent)

        // Case 2: Already-started 1..7 (50%) exists; on day 5 user starts 5..11 (60%) -> 1..4 kept, 5..11 active!
        val existingActive = listOf(DeloadPeriod("2026-12-01", "2026-12-07", DeloadStyle.TECHNIQUE, 50))
        val merged2 = mergeDeloadPeriods(
            existing = existingActive,
            incoming = DeloadPeriod("2026-12-05", "2026-12-11", DeloadStyle.CLASSIC, 60),
            todayKey = "2026-12-05"
        )
        assertEquals(2, merged2.size)
        assertEquals("2026-12-04", merged2[0].endDate)
        assertEquals(50, activeDeloadPeriod(merged2, "2026-12-03")?.loadPercent)
        assertEquals(60, activeDeloadPeriod(merged2, "2026-12-05")?.loadPercent)
    }

    @Test
    fun loggingWarmupToday_doesNotOverrideDeloadWorkingTarget() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val normalDay = "2026-11-28"
        val deloadDay = "2026-12-03"
        val period = DeloadPeriod(deloadDay, "2026-12-09", DeloadStyle.CLASSIC, 60)

        val withWarmupToday = listOf(
            LoggedSet(docId = "1", exerciseId = "bench_press", dateKey = normalDay, timestampMillis = sdf.parse(normalDay)!!.time, reps = 8, weightKg = 100.0, notes = ""),
            LoggedSet(docId = "w1", exerciseId = "bench_press", dateKey = deloadDay, timestampMillis = sdf.parse(deloadDay)!!.time, reps = 10, weightKg = 40.0, notes = "", setType = SetType.WARMUP)
        )

        // Only a 40 kg warm-up logged today -> working target MUST remain 60 kg, NOT 40 kg!
        val afterWarmup = resolveInitialSetEntry(
            history = withWarmupToday,
            unitSystem = UnitSystem.METRIC,
            todayKey = deloadDay,
            isDeloadActive = true,
            applyDeloadScaling = true,
            deloadStyle = DeloadStyle.CLASSIC,
            deloadLoadPercent = 60,
            deloadPeriods = listOf(period)
        )
        assertEquals(60.0, afterWarmup.weight, 0.001)

        // Once user logs a 55 kg working set today -> next set preserves 55 kg
        val withWorkingToday = withWarmupToday + LoggedSet(
            docId = "s1", exerciseId = "bench_press", dateKey = deloadDay, timestampMillis = sdf.parse(deloadDay)!!.time + 60_000, reps = 8, weightKg = 55.0, notes = "", setType = SetType.NORMAL
        )
        val afterWorking = resolveInitialSetEntry(
            history = withWorkingToday,
            unitSystem = UnitSystem.METRIC,
            todayKey = deloadDay,
            isDeloadActive = true,
            applyDeloadScaling = true,
            deloadStyle = DeloadStyle.CLASSIC,
            deloadLoadPercent = 60,
            deloadPeriods = listOf(period)
        )
        assertEquals(55.0, afterWorking.weight, 0.001)
    }

    @Test
    fun analyzeDeloadNeed_doesNotRecyclePreDeloadDipAfterCompletedDeload() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val d1 = "2026-11-20"
        val d2 = "2026-11-24"
        val deload = DeloadPeriod("2026-11-25", "2026-12-01", DeloadStyle.CLASSIC, 60)
        val afterDeload = sdf.parse("2026-12-02")!!.time

        val preDeloadDip = mapOf(
            "bench_press" to listOf(
                LoggedSet(docId = "1", exerciseId = "bench_press", dateKey = d1, timestampMillis = sdf.parse(d1)!!.time, reps = 8, weightKg = 100.0, notes = ""),
                LoggedSet(docId = "2", exerciseId = "bench_press", dateKey = d2, timestampMillis = sdf.parse(d2)!!.time, reps = 6, weightKg = 90.0, notes = "")
            ),
            "squat" to listOf(
                LoggedSet(docId = "3", exerciseId = "squat", dateKey = d1, timestampMillis = sdf.parse(d1)!!.time, reps = 8, weightKg = 120.0, notes = ""),
                LoggedSet(docId = "4", exerciseId = "squat", dateKey = d2, timestampMillis = sdf.parse(d2)!!.time, reps = 6, weightKg = 105.0, notes = "")
            )
        )
        val wp = weeklyProgress(setOf(d1, d2), goal = 4, deloadWeeks = emptySet(), now = afterDeload, deloadPeriods = listOf(deload))

        // Right after completing deload and checking in Fresh: old pre-deload dip must NOT re-trigger deload!
        val recFresh = analyzeDeloadNeed(preDeloadDip, wp, readiness = ReadinessLevel.FRESH, periods = listOf(deload), now = afterDeload)
        assertFalse(recFresh.suggested)

        // Fresh subjective signal (Drained) still triggers independently
        val recDrained = analyzeDeloadNeed(preDeloadDip, wp, readiness = ReadinessLevel.DRAINED, periods = listOf(deload), now = afterDeload)
        assertTrue(recDrained.suggested)
        assertEquals(DeloadSignalKind.SUBJECTIVE_FATIGUE, recDrained.kind)
    }

    @Test
    fun effectiveReturnModeFor_ignoresFutureScheduledPeriodReturnMode() {
        val finished = DeloadPeriod("2026-11-01", "2026-11-07", DeloadStyle.CLASSIC, 60, DeloadReturnMode.MATCH_LAST)
        val future = DeloadPeriod("2026-12-01", "2026-12-07", DeloadStyle.CLASSIC, 60, DeloadReturnMode.RAMP_BACK)
        val mode = effectiveReturnModeFor(
            periods = listOf(finished, future),
            todayKey = "2026-11-09",
            fallbackReturnMode = DeloadReturnMode.RAMP_BACK,
            isPro = true
        )
        assertEquals(DeloadReturnMode.MATCH_LAST, mode)
    }

    @Test
    fun deloadBadges_neverAwardForFutureScheduledDeloadPeriods() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val futurePeriod = DeloadPeriod("2026-12-12", "2026-12-18", DeloadStyle.CLASSIC, 60)

        fun evalOn(day: String) = evaluateBadges(
            BadgeInput(
                now = sdf.parse(day)!!.time,
                unitSystem = UnitSystem.METRIC,
                history = emptyMap(),
                workoutLogs = emptyList(),
                records = emptyMap(),
                measurements = emptyList(),
                streakWeeks = 0,
                weeklyGoalMet = false,
                deloadWeeks = emptySet(),
                deloadPeriods = listOf(futurePeriod),
                lists = emptyList(),
                ownsLifetime = false,
                supporterTips = 0,
                foundingNumber = null,
                stats = BadgeStats(),
                events = emptyList(),
                earned = emptyMap()
            )
        ).associateBy { it.badge.id }

        // On Dec 5 (before Dec 12 start): badge MUST NOT be awarded!
        val before = evalOn("2026-12-05")
        assertFalse(before["deload"]!!.isEarned)
        assertEquals(0, before["deload_3"]!!.current)

        // On Dec 12 (start date reached): badge IS earned!
        val onStart = evalOn("2026-12-12")
        assertTrue(onStart["deload"]!!.isEarned)
        assertEquals(1, onStart["deload_3"]!!.current)
    }

    @Test
    fun backdatedDeloadStart_excludesPriorLightDaysAndKeepsHeavyBaseline() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val heavyDay = "2026-12-03"
        val lightDay1 = "2026-12-05"
        val today = "2026-12-06"
        val now = sdf.parse(today)!!.time

        // User trained heavy at 100 kg on Dec 3, then did 2 light deload days (Dec 5 & Dec 6 at 60 kg)
        // before remembering to activate Deload. Backdating by 2 days covers Dec 4..Dec 10.
        val backdated = createSevenDayDeloadPeriod(daysAgoMillis(2, now), DeloadStyle.CLASSIC, 60)
        assertEquals("2026-12-04", backdated.startDate)
        assertEquals("2026-12-10", backdated.endDate)

        val history = mapOf(
            "bench_press" to listOf(
                LoggedSet(docId = "1", exerciseId = "bench_press", dateKey = heavyDay, timestampMillis = sdf.parse(heavyDay)!!.time, reps = 8, weightKg = 100.0, notes = ""),
                LoggedSet(docId = "2", exerciseId = "bench_press", dateKey = lightDay1, timestampMillis = sdf.parse(lightDay1)!!.time, reps = 8, weightKg = 60.0, notes = ""),
                LoggedSet(docId = "3", exerciseId = "bench_press", dateKey = today, timestampMillis = now, reps = 8, weightKg = 60.0, notes = "")
            )
        )
        val preview = buildDeloadPreview(
            history = history,
            exerciseNameOf = { "Bench Press" },
            unitSystem = UnitSystem.METRIC,
            style = DeloadStyle.CLASSIC,
            loadPercent = 60,
            periods = listOf(backdated),
            legacyDeloadWeeks = emptySet(),
            now = now
        )
        assertEquals(1, preview.size)
        // Must preview from Dec 3's 100 kg -> 60 kg, NOT from Dec 5's 60 kg -> 35 kg!
        assertEquals(100.0, preview[0].beforeEntry.weight, 0.001)
        assertEquals(60.0, preview[0].afterEntry.weight, 0.001)
    }

    @Test
    fun returnFromDeload_clearsIntensifiersAndNeverDoubleDeloadsNewExercises() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val period = DeloadPeriod(startDate = "2026-12-01", endDate = "2026-12-07", style = DeloadStyle.CLASSIC, loadPercent = 60, returnMode = DeloadReturnMode.RAMP_BACK)
        val returnDayMs = sdf.parse("2026-12-08")!!.time

        // 1) Pre-deload top set was a Drop set with Peak -> return suggestion must be clean NORMAL set!
        val dropHistory = listOf(
            LoggedSet(
                docId = "1", exerciseId = "bench_press", dateKey = "2026-11-28",
                timestampMillis = sdf.parse("2026-11-28")!!.time, reps = 8, weightKg = 100.0,
                setType = SetType.DROP, drops = listOf(DropStep(reps = 8, load = 80.0)), peak = true, notes = ""
            )
        )
        val returnSug = suggestNextSet(
            history = dropHistory,
            unitSystem = UnitSystem.METRIC,
            deloadPeriods = listOf(period),
            isDeloadWeek = false,
            deloadReturnMode = DeloadReturnMode.RAMP_BACK,
            now = returnDayMs
        )
        assertNotNull(returnSug)
        assertTrue(returnSug!!.isReturnFromDeload)
        assertEquals(SetType.NORMAL, returnSug.next.setType)
        assertTrue(returnSug.next.drops.isEmpty())
        assertFalse(returnSug.next.peak)
        assertEquals(90.0, returnSug.next.weight, 0.001)

        // 2) Brand-new exercise ONLY logged during deload must NOT be ramp-backed down another 10%!
        val deloadOnlyHistory = listOf(
            LoggedSet(
                docId = "2", exerciseId = "lateral_raise", dateKey = "2026-12-03",
                timestampMillis = sdf.parse("2026-12-03")!!.time, reps = 10, weightKg = 10.0,
                deload = true, notes = ""
            )
        )
        val newExSug = suggestNextSet(
            history = deloadOnlyHistory,
            unitSystem = UnitSystem.METRIC,
            deloadPeriods = listOf(period),
            isDeloadWeek = false,
            deloadReturnMode = DeloadReturnMode.RAMP_BACK,
            now = returnDayMs
        )
        assertNotNull(newExSug)
        assertFalse(newExSug!!.isReturnFromDeload)
        assertEquals(10.0, newExSug.next.weight, 0.001)
    }

    @Test
    fun mergeDeloadPeriods_startingNowReplacesUnstartedFutureScheduledPeriod() {
        val scheduled = DeloadPeriod(startDate = "2026-12-07", endDate = "2026-12-13", style = DeloadStyle.CLASSIC, loadPercent = 60)
        val startToday = DeloadPeriod(startDate = "2026-11-30", endDate = "2026-12-06", style = DeloadStyle.CLASSIC, loadPercent = 60)
        val merged = mergeDeloadPeriods(listOf(scheduled), startToday, todayKey = "2026-11-30")
        assertEquals(listOf(startToday), merged)
    }

    @Test
    fun deloadEntry_reducesExactStandardStepWeightInsteadOfLeaving100Percent() {
        val lightMetric = SetEntry(reps = 12, weight = 2.5)
        val scaledMetric = deloadEntry(lightMetric, DeloadStyle.CLASSIC, UnitSystem.METRIC, loadPercent = 60)
        assertEquals(1.5, scaledMetric.weight, 0.001)

        val lightImperial = SetEntry(reps = 12, weight = 5.0)
        val scaledImperial = deloadEntry(lightImperial, DeloadStyle.CLASSIC, UnitSystem.IMPERIAL, loadPercent = 60)
        assertEquals(3.0, scaledImperial.weight, 0.001)
    }

    @Test
    fun computeDeloadOutcome_fallsBackToWorkingSetsForPlateStackUsers() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val period = DeloadPeriod(startDate = "2026-12-01", endDate = "2026-12-07", style = DeloadStyle.CLASSIC, loadPercent = 60)
        val history = mapOf(
            "lat_pulldown" to listOf(
                LoggedSet(docId = "1", exerciseId = "lat_pulldown", dateKey = "2026-11-26", timestampMillis = sdf.parse("2026-11-26")!!.time, reps = 10, weightKg = 0.0, plates = 10, notes = ""),
                LoggedSet(docId = "2", exerciseId = "lat_pulldown", dateKey = "2026-11-26", timestampMillis = sdf.parse("2026-11-26")!!.time + 1000, reps = 10, weightKg = 0.0, plates = 10, notes = ""),
                LoggedSet(docId = "3", exerciseId = "lat_pulldown", dateKey = "2026-12-03", timestampMillis = sdf.parse("2026-12-03")!!.time, reps = 10, weightKg = 0.0, plates = 6, deload = true, notes = "")
            )
        )
        val outcome = computeDeloadOutcome(history, listOf(period), todayKey = "2026-12-08")
        assertNotNull(outcome)
        assertEquals(50, outcome!!.loadDropPercent)
    }

    @Test
    fun shouldApplyDeloadGuard_protectsDeloadEditsWithoutTouchingNormalHistory() {
        assertFalse(shouldApplyDeloadGuard(isDeloadWeek = false, isEditing = false, isDeloadSet = false))
        assertTrue(shouldApplyDeloadGuard(isDeloadWeek = true, isEditing = false, isDeloadSet = false))
        // Editing a normal historical set during a deload week must keep its intensifiers editable
        assertFalse(shouldApplyDeloadGuard(isDeloadWeek = true, isEditing = true, isDeloadSet = false))
        // Editing a set logged during a deload keeps deload guardrails active during and after deload
        assertTrue(shouldApplyDeloadGuard(isDeloadWeek = true, isEditing = true, isDeloadSet = true))
        assertTrue(shouldApplyDeloadGuard(isDeloadWeek = false, isEditing = true, isDeloadSet = true))
    }
}
