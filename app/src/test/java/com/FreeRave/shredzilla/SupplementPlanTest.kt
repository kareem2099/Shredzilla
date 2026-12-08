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
        assertEquals(original,taken.undo(dose))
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
}
