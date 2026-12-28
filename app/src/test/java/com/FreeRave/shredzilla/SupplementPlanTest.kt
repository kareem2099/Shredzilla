package com.FreeRave.shredzilla

import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.supplements.*
import com.FreeRave.shredzilla.utils.buildWorkoutCsv
import java.math.BigDecimal
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class SupplementPlanTest {
    private val day = LocalDate.of(2026,12,6)
    private val slot = Slot(quantity = BigDecimal("0.5"),timing = Timing.CLOCK,time = LocalTime.NOON,
        offset = 0,days = setOf(day.dayOfWeek))
    private val item = Supplement(name = "Powder",unit = PortionUnit.SCOOP,slots = listOf(slot),
        balance = BigDecimal("0.25"),capacity = BigDecimal.TEN)
    private val dose = Dose(item.id,slot.id,day)
    @Test fun repeatedTapAndUndoRestoreActualBalance() {
        val original = Planner(items = listOf(item))
        val taken = original.record(dose,true,10)
        assertEquals(0,taken.items.single().balance!!.signum())
        assertSame(taken,taken.record(dose,true,11))
        val undone = taken.undo(dose, at = 20)
        assertEquals(original.items, undone.items)
        assertEquals(original.entries, undone.entries)
        assertEquals(20L, undone.deletedDoses[dose.key])
    }

    @Test fun twoPhonesOfflineMergePerDoseAndRespectUndoAndDeleteTombstones() {
        val slotA = Slot(id = "sA", quantity = BigDecimal("5"), timing = Timing.CLOCK, time = LocalTime.of(9, 0), offset = 0, days = DayOfWeek.entries.toSet())
        val slotB = Slot(id = "sB", quantity = BigDecimal("1"), timing = Timing.CLOCK, time = LocalTime.of(21, 0), offset = 0, days = DayOfWeek.entries.toSet())
        val creatine = Supplement(id = "creatine", name = "Creatine", unit = PortionUnit.G, slots = listOf(slotA), balance = null, capacity = null)
        val magnesium = Supplement(id = "mag", name = "Magnesium", unit = PortionUnit.CAPSULE, slots = listOf(slotB), balance = null, capacity = null)
        val base = Planner(items = listOf(creatine, magnesium))

        // Phone 1 logs Creatine at t=100; Phone 2 logs Magnesium offline at t=200
        val doseCreatine = Dose(creatine.id, slotA.id, day)
        val doseMag = Dose(magnesium.id, slotB.id, day)
        val phone1 = base.record(doseCreatine, true, 100)
        val phone2 = base.record(doseMag, true, 200)

        val merged = SupplementStore.mergePlanners(phone1, localUpdated = 100, remote = phone2, remoteUpdated = 200)
        assertEquals(2, merged.planner.entries.size)
        assertTrue(merged.planner.entries.any { it.dose == doseCreatine })
        assertTrue(merged.planner.entries.any { it.dose == doseMag })
        assertTrue(merged.shouldPushLocal)

        // Phone 1 undoes Creatine at t=300; merging with older remote that still has Creatine at t=100 keeps it undone
        val undonePhone1 = phone1.undo(doseCreatine, at = 300)
        val afterUndoMerge = SupplementStore.mergePlanners(undonePhone1, localUpdated = 300, remote = phone1, remoteUpdated = 100)
        assertTrue(afterUndoMerge.planner.entries.none { it.dose == doseCreatine })

        // Phone 1 deletes Magnesium at t=400; merging with Phone 2 keeps Magnesium deleted
        val deletedPhone1 = base.deleteItem(magnesium.id, at = 400)
        val afterDeleteMerge = SupplementStore.mergePlanners(deletedPhone1, localUpdated = 400, remote = phone2, remoteUpdated = 500)
        assertEquals(listOf(creatine.id), afterDeleteMerge.planner.items.map { it.id })
    }
    @Test fun skippingNeverConsumesStockAndPausedSchedulesIgnoreActions() {
        val plan = Planner(items = listOf(item))
        assertEquals(item,plan.record(dose,false,10).items.single())
        val paused = plan.copy(items = listOf(item.copy(paused = true)))
        assertSame(paused,paused.record(dose,true,10))
    }
    @Test fun postWorkoutWaitsForCompletionAndBeforeWorkoutCanCrossMidnight() {
        val zone = ZoneOffset.UTC
        val after = slot.copy(timing = Timing.AFTER,offset = 15)
        val finish = Instant.parse("2026-12-06T18:30:00Z")
        assertNull(after.due(day,null,zone))
        assertEquals(finish.plusSeconds(900),after.due(day,finish,zone))
        val before = slot.copy(time = LocalTime.of(0,10),offset = 30,timing = Timing.BEFORE)
        assertEquals(Instant.parse("2026-12-05T23:40:00Z"),before.due(day,null,zone))
        assertNull(before.due(day.plusDays(1),null,zone))
    }
    @Test fun ArabicAndEuropeanFractionsAreAcceptedWithoutAmbiguousGrouping() {
        assertEquals(BigDecimal("0.5"),decimal("٠٫٥"))
        assertEquals(BigDecimal("1.25"),decimal("1,25"))
        assertNull(decimal("1,000.5"))
    }
    @Test fun deleteItemRemovesScheduleButPreservesHistoryEntries() {
        val taken = Planner(items = listOf(item)).record(dose, true, 10)
        val afterDelete = taken.deleteItem(item.id)
        assertTrue(afterDelete.items.isEmpty())
        assertEquals(1, afterDelete.entries.size)
        assertEquals("Powder", afterDelete.entries.single().name)
    }
    @Test fun streakDaysCountsConsecutiveDaysEndingTodayOrYesterday() {
        val dailySlot = slot.copy(days = DayOfWeek.entries.toSet())
        val dailyItem = item.copy(slots = listOf(dailySlot), balance = null)
        var plan = Planner(items = listOf(dailyItem))
        // Taken 3 days ago, 2 days ago, yesterday (today pending) -> streak = 3
        plan = plan.record(Dose(dailyItem.id, dailySlot.id, day.minusDays(3)), true, 1)
            .record(Dose(dailyItem.id, dailySlot.id, day.minusDays(2)), true, 2)
            .record(Dose(dailyItem.id, dailySlot.id, day.minusDays(1)), true, 3)
        assertEquals(3, plan.streakDays(day))
        // Taking today extends streak to 4
        val withToday = plan.record(Dose(dailyItem.id, dailySlot.id, day), true, 4)
        assertEquals(4, withToday.streakDays(day))
        // Gap yesterday resets streak to 0 when today isn't taken
        val gapped = Planner(items = listOf(dailyItem))
            .record(Dose(dailyItem.id, dailySlot.id, day.minusDays(2)), true, 1)
        assertEquals(0, gapped.streakDays(day))
    }
    @Test fun sevenDayAdherenceReportsStatusesAndPercent() {
        val dailySlot = slot.copy(days = DayOfWeek.entries.toSet())
        val dailyItem = item.copy(slots = listOf(dailySlot), balance = null)
        // Brand-new user with no logs yet: no fake MISSED days before starting!
        val brandNew = Planner(items = listOf(dailyItem)).sevenDayAdherence(day)
        assertNull(brandNew.percent)
        assertEquals(DayStatus.PENDING_TODAY, brandNew.days.last().status)
        assertTrue(brandNew.days.dropLast(1).all { it.status == DayStatus.NONE })

        // Started 4 days ago, took day-4, day-2, day-1 (missed day-3; days before day-4 are NONE)
        val plan = Planner(items = listOf(dailyItem))
            .record(Dose(dailyItem.id, dailySlot.id, day.minusDays(4)), true, 1)
            .record(Dose(dailyItem.id, dailySlot.id, day.minusDays(2)), true, 2)
            .record(Dose(dailyItem.id, dailySlot.id, day.minusDays(1)), true, 3)
        val adherence = plan.sevenDayAdherence(day)
        assertEquals(7, adherence.days.size)
        assertEquals(DayStatus.PENDING_TODAY, adherence.days.last().status)
        // 3 taken out of 4 active days since first log (day-4..day-1) = 75%
        assertEquals(75, adherence.percent)
    }
    @Test fun wholeNumberAcceptsArabicIndicDigitsAndClampsEstimatedDaysLeftOverflow() {
        assertEquals(15, wholeNumber("١٥"))
        assertEquals(30, wholeNumber(" 30 "))
        assertNull(wholeNumber("-5"))
        // Huge balance + tiny fractional dose must clamp to 9999 instead of overflowing Int
        val tinySlot = slot.copy(quantity = BigDecimal("0.001"), days = setOf(DayOfWeek.MONDAY))
        val huge = item.copy(slots = listOf(tinySlot), balance = BigDecimal("999999999"))
        assertEquals(9999, Planner(items = listOf(huge)).estimatedDaysLeft(huge))
    }
    @Test fun estimatedDaysLeftHandlesDailyCustomTrainingAndPaused() {
        val dailySlot = slot.copy(quantity = BigDecimal("5"), days = DayOfWeek.entries.toSet())
        val creatine = Supplement(
            name = "Creatine",
            unit = PortionUnit.G,
            slots = listOf(dailySlot),
            balance = BigDecimal("150"),
            capacity = BigDecimal("300")
        )
        val plan = Planner(
            items = listOf(creatine),
            trainingDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
        )
        assertEquals(30, plan.estimatedDaysLeft(creatine))

        // Training-days-only (3 days/week * 1 scoop = 3/7 scoop/day): 6 scoops -> 14 days
        val preSlot = slot.copy(quantity = BigDecimal.ONE, rule = DayRule.TRAINING, days = emptySet())
        val pre = creatine.copy(name = "Pre", unit = PortionUnit.SCOOP, slots = listOf(preSlot), balance = BigDecimal("6"))
        assertEquals(14, plan.estimatedDaysLeft(pre))

        // Paused or zero balance -> null
        assertNull(plan.estimatedDaysLeft(creatine.copy(paused = true)))
        assertNull(plan.estimatedDaysLeft(creatine.copy(balance = BigDecimal.ZERO)))
    }
    @Test fun unifiedCsvAppendsSupplementsSectionAndEscapesFormulas() {
        val entry = Entry(
            dose = Dose("i1", "s1", day),
            taken = true,
            quantity = BigDecimal("5.0"),
            debited = BigDecimal("5.0"),
            name = "=Creatine, Mono",
            unit = PortionUnit.G,
            at = Instant.parse("2026-12-06T09:00:00Z").toEpochMilli()
        )
        val csv = buildWorkoutCsv(emptyMap(), { it }, UnitSystem.METRIC, listOf(entry))
        assertTrue(csv.contains("# Supplements"))
        assertTrue(csv.contains("Date,Supplement,Quantity,Unit,Status,LoggedAt"))
        assertTrue(csv.contains("2026-12-06,\"'=Creatine, Mono\",5,g,taken,2026-12-06T09:00:00Z"))

        // Empty supplements keeps output unchanged (no # Supplements section)
        val workoutsOnly = buildWorkoutCsv(emptyMap(), { it }, UnitSystem.METRIC)
        assertFalse(workoutsOnly.contains("# Supplements"))
    }
    @Test fun actualFinishedWorkoutUnlocksTrainingDayPostWorkoutSlotEvenOnUnscheduledDay() {
        val zone = ZoneOffset.UTC
        val trainingAfter = slot.copy(
            timing = Timing.AFTER,
            offset = 15,
            rule = DayRule.TRAINING,
            days = emptySet()
        )
        // User scheduled only Monday as training day, but actually trained on Sunday (day)
        val trainingDays = setOf(DayOfWeek.MONDAY)
        assertFalse(trainingAfter.isWaitingPostWorkout(day, finish = null, trainingDays = trainingDays))
        assertNull(trainingAfter.due(day, finish = null, zone = zone, trainingDays = trainingDays))

        val finish = Instant.parse("2026-12-06T17:00:00Z")
        assertEquals(finish.plusSeconds(900), trainingAfter.due(day, finish = finish, zone = zone, trainingDays = trainingDays))
        assertFalse(trainingAfter.isWaitingPostWorkout(day, finish = finish, trainingDays = trainingDays))

        // On a scheduled training day with no finish yet, it IS waiting
        val monday = LocalDate.of(2026, 12, 7)
        assertTrue(trainingAfter.isWaitingPostWorkout(monday, finish = null, trainingDays = trainingDays))
    }

    @Test fun scenario_afterWorkoutSupplementDoesNotPenalizeRestDaysInAdherence() {
        val creatineSlot = Slot(
            id = "after-slot",
            quantity = BigDecimal("5"),
            timing = Timing.AFTER,
            time = LocalTime.NOON,
            offset = 0,
            days = DayOfWeek.entries.toSet(),
            rule = DayRule.CUSTOM
        )
        val creatine = Supplement(
            id = "creatine",
            name = "Creatine",
            unit = PortionUnit.G,
            slots = listOf(creatineSlot),
            balance = BigDecimal("300"),
            capacity = BigDecimal("300")
        )
        val dMinus3 = day.minusDays(3) // trained + took
        val dMinus2 = day.minusDays(2) // REST day (no workout finish) -> must NOT count as MISSED!
        val dMinus1 = day.minusDays(1) // trained + forgot -> MISSED!
        val plan = Planner(
            items = listOf(creatine),
            finishes = mapOf(
                dMinus3 to Instant.parse("2026-12-03T18:00:00Z"),
                dMinus1 to Instant.parse("2026-12-05T18:00:00Z")
            )
        ).record(Dose(creatine.id, creatineSlot.id, dMinus3), taken = true, at = 100L)

        val adherence = plan.sevenDayAdherence(day)
        val byDay = adherence.days.associate { it.day to it.status }
        assertEquals(DayStatus.TAKEN, byDay[dMinus3])
        assertEquals(DayStatus.NONE, byDay[dMinus2])
        assertEquals(DayStatus.MISSED, byDay[dMinus1])
        assertEquals(DayStatus.PENDING_TODAY, byDay[day])
        // 1 taken out of 2 actual workout days (dMinus3, dMinus1) = 50% (NOT 1/3 = 33%)
        assertEquals(50, adherence.percent)
    }

    @Test fun scenario_twoPhoneCloudSyncNeverWipesItemsWhenFreshPhoneRecordsWorkoutFinish() {
        val creatine = Supplement(
            id = "creatine",
            name = "Creatine",
            unit = PortionUnit.G,
            slots = listOf(slot.copy(id = "s1", quantity = BigDecimal("5"), timing = Timing.AFTER)),
            balance = BigDecimal("250"),
            capacity = BigDecimal("300")
        )
        val phoneARemote = Planner(
            items = listOf(creatine),
            finishes = mapOf(day.minusDays(1) to Instant.parse("2026-12-05T17:00:00Z")),
            trainingDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
        )
        // Fresh Phone B synced today's workout finish locally BEFORE cloud read returned (localUpdated = 0L)
        val todayFinish = Instant.parse("2026-12-06T16:30:00Z")
        val phoneBLocal = Planner(finishes = mapOf(day to todayFinish))

        val merged = SupplementStore.mergePlanners(
            local = phoneBLocal,
            localUpdated = 0L,
            remote = phoneARemote,
            remoteUpdated = 1_000L
        )
        assertTrue(merged.appliedRemote)
        assertEquals(1, merged.planner.items.size)
        assertEquals("Creatine", merged.planner.items.single().name)
        assertEquals(todayFinish, merged.planner.finishes[day])
        assertEquals(Instant.parse("2026-12-05T17:00:00Z"), merged.planner.finishes[day.minusDays(1)])

        // Reverse: Phone A has newer local edits, Phone B added a finish remotely -> union keeps both!
        val phoneAEdited = phoneARemote.copy(items = phoneARemote.items + item)
        val mergedNewerLocal = SupplementStore.mergePlanners(
            local = phoneAEdited,
            localUpdated = 2_000L,
            remote = phoneARemote.copy(finishes = phoneARemote.finishes + (day to todayFinish)),
            remoteUpdated = 1_500L
        )
        assertEquals(2, mergedNewerLocal.planner.items.size)
        assertEquals(todayFinish, mergedNewerLocal.planner.finishes[day])
        assertTrue(mergedNewerLocal.shouldPushLocal)
    }

    @Test fun scenario_manualTakeOnWaitingPostWorkoutDoseShowsInOccurrencesAndUndoesCleanly() {
        val afterSlot = slot.copy(id = "after", timing = Timing.AFTER, offset = 0, days = DayOfWeek.entries.toSet())
        val creatine = Supplement(
            id = "creatine",
            name = "Creatine",
            unit = PortionUnit.G,
            slots = listOf(afterSlot),
            balance = BigDecimal("10"),
            capacity = BigDecimal("10")
        )
        val doseToday = Dose(creatine.id, afterSlot.id, day)
        // User trained outside the app (no finish recorded) and tapped Take on waiting card
        val takenAt = Instant.parse("2026-12-06T14:00:00Z").toEpochMilli()
        val initial = Planner(items = listOf(creatine))
        assertTrue(afterSlot.isWaitingPostWorkout(day, initial.finishes[day], initial.trainingDays))

        val taken = initial.record(doseToday, taken = true, at = takenAt)
        assertEquals(BigDecimal("9.5"), taken.items.single().balance)
        val occs = SupplementAlerts.occurrences(taken, day)
        assertEquals(1, occs.size)
        assertEquals(doseToday, occs.single().dose)

        // Undo restores balance and removes occurrence until workout finishes
        val undone = taken.undo(doseToday)
        assertEquals(BigDecimal("10.0"), undone.items.single().balance)
        assertTrue(SupplementAlerts.occurrences(undone, day).isEmpty())
    }

    @Test fun scenario_fullStockLifecycleTrackDepleteRefillAndStopTracking() {
        val dailySlot = slot.copy(id = "daily", quantity = BigDecimal("5"), days = DayOfWeek.entries.toSet())
        val creatine = Supplement(
            id = "creatine",
            name = "Creatine",
            unit = PortionUnit.G,
            slots = listOf(dailySlot),
            balance = BigDecimal("10"),
            capacity = BigDecimal("10")
        )
        var plan = Planner(items = listOf(creatine))
        assertEquals(2, plan.estimatedDaysLeft(plan.items.single()))

        // Day 1 & Day 2 deplete pack to exactly 0 (never negative)
        plan = plan.record(Dose(creatine.id, dailySlot.id, day.minusDays(1)), true, 1L)
        assertEquals(BigDecimal("5"), plan.items.single().balance)
        assertEquals(1, plan.estimatedDaysLeft(plan.items.single()))

        plan = plan.record(Dose(creatine.id, dailySlot.id, day), true, 2L)
        assertEquals(0, plan.items.single().balance!!.signum())
        assertNull(plan.estimatedDaysLeft(plan.items.single()))

        // Refill to 300 g -> 60 days left
        plan = plan.copy(items = plan.items.map { it.copy(balance = BigDecimal("300"), capacity = BigDecimal("300")) })
        assertEquals(60, plan.estimatedDaysLeft(plan.items.single()))

        // Stop tracking -> balance/capacity cleared, further takes keep balance null
        plan = plan.copy(items = plan.items.map { it.copy(balance = null, capacity = null) })
        plan = plan.record(Dose(creatine.id, dailySlot.id, day.plusDays(1)), true, 3L)
        assertNull(plan.items.single().balance)
        assertNull(plan.estimatedDaysLeft(plan.items.single()))
    }

    @Test fun scenario_workoutFinishedBeforeAddingCreatineUnlocksImmediatelyAndComputesOffset() {
        val zone = ZoneOffset.UTC
        val workoutDoneAt = Instant.parse("2026-12-06T16:45:00Z")
        // User finished a deload workout BEFORE adding Creatine -> finishes[day] is preserved
        val beforeAdding = Planner(finishes = mapOf(day to workoutDoneAt))
        val creatineSlot = Slot(
            id = "post",
            quantity = BigDecimal("5"),
            timing = Timing.AFTER,
            time = LocalTime.NOON,
            offset = 15,
            days = DayOfWeek.entries.toSet(),
            rule = DayRule.CUSTOM
        )
        val creatine = Supplement(
            id = "creatine",
            name = "Creatine",
            unit = PortionUnit.G,
            slots = listOf(creatineSlot),
            balance = BigDecimal("300"),
            capacity = BigDecimal("300")
        )
        val afterAdding = beforeAdding.copy(items = listOf(creatine))
        assertFalse(creatineSlot.isWaitingPostWorkout(day, afterAdding.finishes[day], afterAdding.trainingDays))
        assertEquals(
            workoutDoneAt.plusSeconds(15 * 60L),
            creatineSlot.due(day, afterAdding.finishes[day], zone, afterAdding.trainingDays)
        )
        // Taking deducts stock; deleting item later still preserves streak & CSV history
        val taken = afterAdding.record(Dose(creatine.id, creatineSlot.id, day), taken = true, at = 100L)
        assertEquals(BigDecimal("295"), taken.items.single().balance)
        assertEquals(1, taken.streakDays(day))
        val afterDelete = taken.deleteItem(creatine.id)
        assertTrue(afterDelete.items.isEmpty())
        assertEquals(1, afterDelete.streakDays(day))
        assertEquals(1, afterDelete.entries.size)
    }

    @Test fun aForgottenDayCanBeLoggedLaterAndRepairsTheStreak() {
        val daily = slot.copy(days = DayOfWeek.entries.toSet())
        val creatine = item.copy(slots = listOf(daily), balance = BigDecimal("5"))
        val gapped = Planner(items = listOf(creatine))
            .record(Dose(creatine.id, daily.id, day.minusDays(3)), true, 1)
            .record(Dose(creatine.id, daily.id, day.minusDays(1)), true, 3)
        assertEquals(1, gapped.streakDays(day))
        val forgotten = Dose(creatine.id, daily.id, day.minusDays(2))
        val fixed = gapped.recordPast(forgotten, true, ZoneOffset.UTC)
        assertEquals(3, fixed.streakDays(day))
        // Dated to its own day, not to the moment it was logged
        assertEquals(Instant.parse("2026-12-04T12:00:00Z").toEpochMilli(), fixed.entries.last().at)
        val undone = fixed.undo(forgotten)
        assertEquals(gapped.items, undone.items)
        assertEquals(gapped.entries, undone.entries)
        assertTrue(forgotten.key in undone.deletedDoses)
        assertSame(fixed.entries, fixed.recordPast(forgotten, false, ZoneOffset.UTC).entries)
    }
    @Test fun aPastDoseLoggedAgainAfterAnUndoSurvivesTheNextSync() {
        val daily = slot.copy(quantity = BigDecimal.ONE, days = DayOfWeek.entries.toSet())
        val creatine = item.copy(slots = listOf(daily), balance = BigDecimal("30"))
        val past = Dose(creatine.id, daily.id, day.minusDays(2))
        val now = day.atTime(18, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val undone = Planner(items = listOf(creatine)).recordPast(past, true, ZoneOffset.UTC).undo(past, at = now)
        val again = undone.recordPast(past, true, ZoneOffset.UTC)
        // The other copy still holds the undo
        val merged = SupplementStore.mergePlanners(again, now + 1, undone, now).planner
        assertEquals(listOf(past), merged.entries.map { it.dose })
        assertEquals(BigDecimal("29"), merged.items.single().balance)
    }
    @Test fun aPausedSupplementCanStillBeLoggedForAnEarlierDay() {
        val paused = item.copy(paused = true)
        val plan = Planner(items = listOf(paused))
        assertEquals(listOf(paused to slot), plan.scheduledOn(day))
        assertTrue(plan.scheduledOn(day.minusDays(1)).isEmpty())
        val logged = plan.recordPast(dose, true, ZoneOffset.UTC)
        assertEquals(day, logged.lastTaken(paused))
        assertTrue(logged.items.single().paused)
    }
    @Test fun lastTakenIgnoresSkipsAndSurvivesDeletingAndAddingAgain() {
        val daily = slot.copy(days = DayOfWeek.entries.toSet())
        val ash = item.copy(name = "Ashwagandha", slots = listOf(daily), balance = null)
        val plan = Planner(items = listOf(ash))
            .record(Dose(ash.id, daily.id, day.minusDays(12)), true, 1)
            .record(Dose(ash.id, daily.id, day.minusDays(2)), false, 2)
        assertEquals(day.minusDays(12), plan.lastTaken(ash))
        assertTrue(plan.stopped().isEmpty())
        val deleted = plan.deleteItem(ash.id)
        assertEquals(listOf("Ashwagandha" to day.minusDays(12)), deleted.stopped())
        val again = ash.copy(id = "new", name = " ashwagandha")
        val readded = deleted.copy(items = listOf(again))
        assertEquals(day.minusDays(12), readded.lastTaken(again))
        assertTrue(readded.stopped().isEmpty())
    }
    @Test fun aReminderThatMissedItsTimeStillComes() {
        fun at(time: String) = Instant.parse("2026-12-06T${time}:00Z")
        // The 08:00 alarm is late, or the phone was off, and the app opens at 08:02
        assertTrue(SupplementAlerts.isOverdue(at("08:00"), at("08:02"), awaited = at("08:00")))
        assertTrue(SupplementAlerts.isOverdue(at("08:01"), at("08:02"), awaited = at("08:00")))
        // Added at 08:30 for 08:00, while the next alarm is at 20:00: not a missed one
        assertEquals(false, SupplementAlerts.isOverdue(at("08:00"), at("08:30"), awaited = at("20:00")))
        assertEquals(false, SupplementAlerts.isOverdue(at("08:00"), at("08:30"), awaited = null))
        assertEquals(false, SupplementAlerts.isOverdue(at("09:00"), at("08:30"), awaited = at("08:00")))
    }
    @Test fun theEveningCheckWaitsForTheLastDoseButStaysBeforeMidnight() {
        fun at(time: String) = Instant.parse("2026-12-06T${time}:00Z")
        fun check(vararg times: String) = SupplementAlerts.checkTime(times.map(::at), day, ZoneOffset.UTC)
        assertNull(check())
        assertEquals(at("21:00"), check("08:00", "13:00"))
        assertEquals(at("22:30"), check("08:00", "21:30"))
        assertEquals(at("23:30"), check("23:15"))
    }
    @Test fun daysWithNothingPlannedNeitherBreakNorExtendTheStreak() {
        // day is a Sunday: planned on Sundays and Wednesdays only
        val twice = slot.copy(days = setOf(DayOfWeek.SUNDAY, DayOfWeek.WEDNESDAY))
        val pre = item.copy(slots = listOf(twice), balance = null)
        fun Planner.take(ago: Long) = record(Dose(pre.id, twice.id, day.minusDays(ago)), true, ago)
        val steady = Planner(items = listOf(pre)).take(11).take(7).take(4)
        assertEquals(3, steady.streakDays(day))
        assertEquals(4, steady.take(0).streakDays(day))
        // Missing a planned Wednesday still ends it
        assertEquals(1, Planner(items = listOf(pre)).take(7).take(0).streakDays(day))
        // A paused supplement plans nothing, but a whole week off isn't a streak
        val stopped = steady.copy(items = listOf(pre.copy(paused = true)))
        assertEquals(0, stopped.streakDays(day.plusDays(10)))
    }
}
