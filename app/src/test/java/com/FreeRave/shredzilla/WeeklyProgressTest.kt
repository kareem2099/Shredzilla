package com.FreeRave.shredzilla

import com.FreeRave.shredzilla.notifications.NotificationChoices
import com.FreeRave.shredzilla.notifications.Reminder
import com.FreeRave.shredzilla.notifications.ReminderRules
import com.FreeRave.shredzilla.notifications.SentLog
import com.FreeRave.shredzilla.notifications.TrainingSnapshot
import com.FreeRave.shredzilla.utils.WeekStartDay
import com.FreeRave.shredzilla.utils.dateKeyOf
import com.FreeRave.shredzilla.utils.nextWeekStartMillis
import com.FreeRave.shredzilla.utils.weeklyProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Calendar
import java.util.Locale

class WeeklyProgressTest {

    private fun millisOf(dateKey: String): Long =
        requireNotNull(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)).time + 12 * 3_600_000L

    @Test
    fun saturdayStartCountsSatSunTueThuAsFourWorkoutsEvenUnderUsLocale() {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            // 2026-12-05 = Sat, 2026-12-06 = Sun, 2026-12-08 = Tue, 2026-12-10 = Thu
            val trainingDays = setOf("2026-12-05", "2026-12-06", "2026-12-08", "2026-12-10")
            val thursday = millisOf("2026-12-10")

            val satProgress = weeklyProgress(
                trainingDayKeys = trainingDays,
                goal = 4,
                deloadWeeks = emptySet(),
                now = thursday,
                firstDayOfWeek = Calendar.SATURDAY
            )
            assertEquals("2026-12-05", satProgress.thisWeekKey)
            assertEquals(4, satProgress.workoutsThisWeek)
            assertEquals(1, satProgress.streakWeeks)

            val sunProgress = weeklyProgress(
                trainingDayKeys = trainingDays,
                goal = 4,
                deloadWeeks = emptySet(),
                now = thursday,
                firstDayOfWeek = Calendar.SUNDAY
            )
            assertEquals("2026-12-06", sunProgress.thisWeekKey)
            assertEquals(3, sunProgress.workoutsThisWeek)
            assertEquals(0, sunProgress.streakWeeks)

            val monProgress = weeklyProgress(
                trainingDayKeys = trainingDays,
                goal = 4,
                deloadWeeks = emptySet(),
                now = thursday,
                firstDayOfWeek = Calendar.MONDAY
            )
            assertEquals("2026-12-07", monProgress.thisWeekKey)
            assertEquals(2, monProgress.workoutsThisWeek)
            assertEquals(0, monProgress.streakWeeks)
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun nextWeekStartRespectsChosenFirstDayOfWeek() {
        val thursday = millisOf("2026-12-10")
        assertEquals("2026-12-12", dateKeyOf(nextWeekStartMillis(thursday, Calendar.SATURDAY)))
        assertEquals("2026-12-13", dateKeyOf(nextWeekStartMillis(thursday, Calendar.SUNDAY)))
        assertEquals("2026-12-14", dateKeyOf(nextWeekStartMillis(thursday, Calendar.MONDAY)))
    }

    @Test
    fun weekStartDayStoredValueRoundTrip() {
        assertEquals(WeekStartDay.AUTO, WeekStartDay.fromStored(null))
        assertEquals(WeekStartDay.AUTO, WeekStartDay.fromStored("unknown"))
        assertEquals(WeekStartDay.SATURDAY, WeekStartDay.fromStored("saturday"))
        assertEquals(WeekStartDay.SUNDAY, WeekStartDay.fromStored("SUNDAY"))
        assertEquals(WeekStartDay.MONDAY, WeekStartDay.fromStored("monday"))
    }

    @Test
    fun reminderRulesUsesSnapshotWeekStartDayByDefault() {
        // Sat + Sun + Tue + Thu trained, checking on Friday 2026-12-11 (last day of a Sat-Fri week)
        val friday = LocalDate.of(2026, 12, 11)
        val trainingDays = setOf("2026-12-05", "2026-12-06", "2026-12-08", "2026-12-10")
        val choices = NotificationChoices(reminderDays = null, weeklyGoal = true, measurements = false, deloadAlerts = false)

        // Under Saturday week start: goal of 4 is already met (Sat/Sun/Tue/Thu = 4) -> no reminder
        val satReminders = ReminderRules.dueToday(
            snapshot = TrainingSnapshot(trainingDays = trainingDays, weeklyGoal = 4, weekStartDay = WeekStartDay.SATURDAY),
            choices = choices,
            sent = SentLog(),
            today = friday
        )
        assertFalse(satReminders.any { it is Reminder.GoalAtRisk })

        // Under Sunday week start: only Sun/Tue/Thu = 3 in this week, and on Saturday 2026-12-12 (last day of Sun-Sat week)
        // missing = 1 and daysLeft = 1 -> GoalAtRisk fires!
        val saturdayEndOfSunWeek = LocalDate.of(2026, 12, 12)
        val sunReminders = ReminderRules.dueToday(
            snapshot = TrainingSnapshot(trainingDays = trainingDays, weeklyGoal = 4, weekStartDay = WeekStartDay.SUNDAY),
            choices = choices,
            sent = SentLog(),
            today = saturdayEndOfSunWeek
        )
        assertTrue(sunReminders.any { it is Reminder.GoalAtRisk && it.missing == 1 && it.daysLeft == 1 })
    }

    // A legacy deload week saved by an Egyptian phone starts on Saturday 2026-12-12 and covers Sat..Fri
    @Test
    fun legacyDeloadWeekKeepsItsDatesAfterTheWeekStartChanges() {
        val legacy = setOf("2026-12-12")
        val mon = Calendar.MONDAY
        assertTrue(com.FreeRave.shredzilla.utils.isDeloadDate("2026-12-12", emptyList(), legacy))
        assertTrue(com.FreeRave.shredzilla.utils.isDeloadDate("2026-12-18", emptyList(), legacy))
        assertFalse(com.FreeRave.shredzilla.utils.isDeloadDate("2026-12-19", emptyList(), legacy))
        assertFalse(com.FreeRave.shredzilla.utils.isDeloadDate("2026-12-11", emptyList(), legacy))
        // With Monday weeks it counts as the week of Monday 2026-12-14, which holds most of its days
        assertEquals("2026-12-14", com.FreeRave.shredzilla.utils.legacyDeloadWeekKey("2026-12-12", mon))
        val progress = weeklyProgress(
            trainingDayKeys = emptySet(), goal = 3, deloadWeeks = legacy,
            now = millisOf("2026-12-16"), firstDayOfWeek = mon
        )
        assertTrue(progress.isDeloadWeek)
    }

    @Test
    fun anExplicitPeriodOverlappingALegacyWeekLimitsItToThePeriodDates() {
        val legacy = setOf("2026-12-12")
        val period = listOf(com.FreeRave.shredzilla.utils.DeloadPeriod(startDate = "2026-12-15", endDate = "2026-12-18"))
        assertFalse(com.FreeRave.shredzilla.utils.isDeloadDate("2026-12-13", period, legacy))
        assertTrue(com.FreeRave.shredzilla.utils.isDeloadDate("2026-12-16", period, legacy))
    }
}
