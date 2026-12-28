package com.FreeRave.shredzilla

import com.FreeRave.shredzilla.models.UserExerciseList
import com.FreeRave.shredzilla.navigation.nextListAfter
import com.FreeRave.shredzilla.notifications.NotificationChoices
import com.FreeRave.shredzilla.notifications.Reminder
import com.FreeRave.shredzilla.notifications.ReminderRules
import com.FreeRave.shredzilla.notifications.SentLog
import com.FreeRave.shredzilla.notifications.TrainingSnapshot
import com.FreeRave.shredzilla.notifications.decodeDeloadPeriods
import com.FreeRave.shredzilla.notifications.encodeDeloadPeriods
import com.FreeRave.shredzilla.screens.settings.ReminderHours
import com.FreeRave.shredzilla.utils.DeloadPeriod
import com.FreeRave.shredzilla.utils.DeloadReturnMode
import com.FreeRave.shredzilla.utils.DeloadStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderRulesTest {
    private val sat = DayOfWeek.SATURDAY // week starts Saturday, like the user's phone
    private val sunday = LocalDate.of(2026, 11, 8)
    private val on = NotificationChoices(reminderDays = 3)

    @Test fun `inactivity waits for the chosen days`() {
        val snap = TrainingSnapshot(trainingDays = setOf("2026-11-06"))
        assertNull(ReminderRules.inactivity(snap, on, SentLog(), sunday)) // 2 days
        assertEquals(3, ReminderRules.inactivity(snap, on, SentLog(), sunday.plusDays(1))?.daysSince)
    }

    @Test fun `inactivity repeats every N days, not daily`() {
        val snap = TrainingSnapshot(trainingDays = setOf("2026-11-01"))
        val sent = SentLog(inactivityDay = "2026-11-04")
        assertNull(ReminderRules.inactivity(snap, on, sent, LocalDate.of(2026, 11, 6)))
        assertEquals(6, ReminderRules.inactivity(snap, on, sent, LocalDate.of(2026, 11, 7))?.daysSince)
    }

    @Test fun `inactivity is off when the reminder is off`() =
        assertNull(ReminderRules.inactivity(TrainingSnapshot(trainingDays = setOf("2026-10-01")), NotificationChoices(), SentLog(), sunday))

    @Test fun `goal alert on the day every remaining day is needed`() {
        // Week Sat 7 – Fri 13, goal 3, one workout so far. Thursday: 2 days left, 2 missing
        val snap = TrainingSnapshot(trainingDays = setOf("2026-11-07"), weeklyGoal = 3)
        assertNull(ReminderRules.goalAtRisk(snap, on, SentLog(), LocalDate.of(2026, 11, 11), sat))
        assertEquals(Reminder.GoalAtRisk(2, 2), ReminderRules.goalAtRisk(snap, on, SentLog(), LocalDate.of(2026, 11, 12), sat))
    }

    @Test fun `no goal alert after training today, in a deload week, or twice a week`() {
        val thursday = LocalDate.of(2026, 11, 12)
        val base = TrainingSnapshot(trainingDays = setOf("2026-11-07"), weeklyGoal = 3)
        assertNull(ReminderRules.goalAtRisk(base.copy(trainingDays = base.trainingDays + "2026-11-12"), on, SentLog(), thursday, sat))
        assertNull(ReminderRules.goalAtRisk(base.copy(deloadWeeks = setOf("2026-11-07")), on, SentLog(), thursday, sat))
        assertNull(ReminderRules.goalAtRisk(base, on, SentLog(goalWeek = "2026-11-07"), thursday, sat))
    }

    @Test fun `no goal alert during explicit deload period, even mid-week without legacy deloadWeeks`() {
        val thursday = LocalDate.of(2026, 11, 12)
        val period = DeloadPeriod(startDate = "2026-11-12", endDate = "2026-11-18")
        val snap = TrainingSnapshot(
            trainingDays = setOf("2026-11-07"),
            weeklyGoal = 3,
            deloadPeriods = listOf(period)
        )
        // Thursday (inside Thu..Wed deload): suppressed even though 2 workouts are missing with 2 days left
        assertNull(ReminderRules.goalAtRisk(snap, on, SentLog(), thursday, sat))
        // Thursday Nov 19 is in week Nov 14..20, which contains endDate Nov 18 -> streak is already protected by WeeklyProgress
        val nextThursday = LocalDate.of(2026, 11, 19)
        val sameProtectedWeekSnap = snap.copy(trainingDays = setOf("2026-11-14"))
        assertNull(ReminderRules.goalAtRisk(sameProtectedWeekSnap, on, SentLog(), nextThursday, sat))
        // Following clean non-deload week (Nov 21..27): goal alert resumes normally
        val cleanWeekThursday = LocalDate.of(2026, 11, 26)
        val cleanWeekSnap = snap.copy(trainingDays = setOf("2026-11-21"))
        assertEquals(Reminder.GoalAtRisk(2, 2), ReminderRules.goalAtRisk(cleanWeekSnap, on, SentLog(), cleanWeekThursday, sat))
    }

    @Test fun `deload periods round-trip cleanly for ReminderStore persistence`() {
        val periods = listOf(
            DeloadPeriod(startDate = "2026-11-12", endDate = "2026-11-18", style = DeloadStyle.VOLUME_CUT, loadPercent = 80, returnMode = DeloadReturnMode.RAMP_BACK),
            DeloadPeriod(startDate = "2026-12-01", endDate = "2026-12-07", style = DeloadStyle.CLASSIC, loadPercent = 60, returnMode = DeloadReturnMode.MATCH_LAST),
        )
        val decoded = decodeDeloadPeriods(encodeDeloadPeriods(periods))
        assertEquals(2, decoded.size)
        assertEquals("2026-11-12", decoded[0].startDate)
        assertEquals("2026-11-18", decoded[0].endDate)
        assertEquals(DeloadStyle.VOLUME_CUT, decoded[0].style)
        assertEquals(80, decoded[0].loadPercent)
        assertEquals(DeloadReturnMode.RAMP_BACK, decoded[0].returnMode)
        assertEquals("2026-12-01", decoded[1].startDate)
        assertEquals("2026-12-07", decoded[1].endDate)

        // Legacy 2-field format still decodes cleanly
        val legacy = decodeDeloadPeriods(setOf("2026-10-01|2026-10-07"))
        assertEquals(1, legacy.size)
        assertEquals("2026-10-01", legacy[0].startDate)
        assertEquals("2026-10-07", legacy[0].endDate)
    }

    @Test fun `deload start and end notifications fire once on exact transition days`() {
        val period = DeloadPeriod(
            startDate = "2026-11-12",
            endDate = "2026-11-18",
            style = DeloadStyle.CLASSIC,
            loadPercent = 65,
            returnMode = DeloadReturnMode.RAMP_BACK
        )
        val snap = TrainingSnapshot(deloadPeriods = listOf(period))

        // Day before start: nothing
        assertNull(ReminderRules.deloadStarted(snap, on, SentLog(), LocalDate.of(2026, 11, 11)))
        // Start day (activated before daily check): fires with startedToday = true
        assertEquals(
            Reminder.DeloadStarted("2026-11-12", 65, startedToday = true),
            ReminderRules.deloadStarted(snap, on, SentLog(), LocalDate.of(2026, 11, 12))
        )
        // Activated AFTER Thursday's check -> first check happens Friday (Nov 13): STILL fires with startedToday = false!
        assertEquals(
            Reminder.DeloadStarted("2026-11-12", 65, startedToday = false),
            ReminderRules.deloadStarted(snap, on, SentLog(), LocalDate.of(2026, 11, 13))
        )
        // Once sent, never repeats on remaining days of the period
        assertNull(ReminderRules.deloadStarted(snap, on, SentLog(deloadStartedDate = "2026-11-12"), LocalDate.of(2026, 11, 14)))
        // After period ends: never sends a stale start alert
        assertNull(ReminderRules.deloadStarted(snap, on, SentLog(), LocalDate.of(2026, 11, 19)))
        // Disabled in choices: suppressed
        assertNull(ReminderRules.deloadStarted(snap, on.copy(deloadAlerts = false), SentLog(), LocalDate.of(2026, 11, 12)))

        // Last day of deload (Nov 18): NOT ended yet
        assertNull(ReminderRules.deloadEnded(snap, on, SentLog(), LocalDate.of(2026, 11, 18)))
        // First day back (Nov 19): fires once with RAMP_BACK
        assertEquals(
            Reminder.DeloadEnded("2026-11-18", DeloadReturnMode.RAMP_BACK),
            ReminderRules.deloadEnded(snap, on, SentLog(), LocalDate.of(2026, 11, 19))
        )
        // Delayed check (Nov 20 / Nov 21, within 3-day grace window) when not yet sent: STILL fires!
        assertEquals(
            Reminder.DeloadEnded("2026-11-18", DeloadReturnMode.RAMP_BACK),
            ReminderRules.deloadEnded(snap, on, SentLog(), LocalDate.of(2026, 11, 20))
        )
        assertEquals(
            Reminder.DeloadEnded("2026-11-18", DeloadReturnMode.RAMP_BACK),
            ReminderRules.deloadEnded(snap, on, SentLog(), LocalDate.of(2026, 11, 21))
        )
        // Already sent: suppressed
        assertNull(ReminderRules.deloadEnded(snap, on, SentLog(deloadEndedDate = "2026-11-18"), LocalDate.of(2026, 11, 20)))
        // Beyond 3-day grace window (Nov 22): stale -> suppressed
        assertNull(ReminderRules.deloadEnded(snap, on, SentLog(), LocalDate.of(2026, 11, 22)))
        // Suppressed if a new deload period is already active on Nov 19
        val backToBack = snap.copy(deloadPeriods = listOf(period, DeloadPeriod("2026-11-19", "2026-11-25")))
        assertNull(ReminderRules.deloadEnded(backToBack, on, SentLog(), LocalDate.of(2026, 11, 19)))
        // Disabled in choices: suppressed
        assertNull(ReminderRules.deloadEnded(snap, on.copy(deloadAlerts = false), SentLog(), LocalDate.of(2026, 11, 19)))
    }

    @Test fun `measurement reminder follows the rhythm`() {
        val taken = LocalDate.of(2026, 11, 1).atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val snap = TrainingSnapshot(lastMeasurementMillis = taken, measurementCadenceDays = 7)
        assertNull(ReminderRules.measurementDue(snap, on, SentLog(), LocalDate.of(2026, 11, 7)))
        assertEquals(7, ReminderRules.measurementDue(snap, on, SentLog(), sunday)?.daysSince)
        assertNull(ReminderRules.measurementDue(snap, on, SentLog(measurementDay = "2026-11-08"), LocalDate.of(2026, 11, 10)))
    }

    @Test fun `next list is the next day of the split`() {
        val lists = listOf("Split · Chest", "Split · Back", "Split · Legs", "Arms").mapIndexed { i, n -> UserExerciseList("$i", n, emptyList()) }
        assertEquals("Split · Legs", nextListAfter("Split · Back", lists)?.name)
        assertEquals("Split · Chest", nextListAfter("Split · Legs", lists)?.name)
        assertEquals("Arms", nextListAfter("Arms", lists)?.name)
        assertEquals("Split · Chest", nextListAfter(null, lists)?.name)
    }
    @Test fun `delayed start notification carries the actual shortened end date`() {
        val period = DeloadPeriod("2026-11-12", "2026-11-14")
        val reminder = ReminderRules.deloadStarted(
            TrainingSnapshot(deloadPeriods = listOf(period)), on, SentLog(), LocalDate.of(2026, 11, 13)
        )
        assertEquals("2026-11-14", reminder?.endDate)
        assertEquals(false, reminder?.startedToday)
    }

    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, day, hour, minute)

    @Test fun `the daily check goes back to the chosen hour however late the last one was`() {
        assertEquals(at(11, 18), ReminderRules.nextCheck(at(10, 19, 40), 18, LocalDate.of(2026, 12, 10), promised = true))
        // Ran after midnight: still the same day's hour
        assertEquals(at(11, 18), ReminderRules.nextCheck(at(11, 0, 30), 18, LocalDate.of(2026, 12, 11), promised = true))
        assertEquals(at(10, 18), ReminderRules.nextCheck(at(10, 9), 18, LocalDate.of(2026, 12, 9), promised = true))
    }

    @Test fun `opening the app just after the hour doesn't lose the day's check`() {
        assertEquals(at(10, 18, 8), ReminderRules.nextCheck(at(10, 18, 3), 18, LocalDate.of(2026, 12, 9), promised = true))
        // Never promised: just turned on, or the hour was just changed
        assertEquals(at(11, 18), ReminderRules.nextCheck(at(10, 20), 18, null, promised = true))
        assertEquals(at(11, 18), ReminderRules.nextCheck(at(10, 20), 18, LocalDate.of(2026, 12, 9), promised = false))
        // Too late at night to make up for it
        assertEquals(at(11, 18), ReminderRules.nextCheck(at(10, 23, 30), 18, LocalDate.of(2026, 12, 9), promised = true))
    }

    @Test fun `every hour that can be chosen is loud enough to remind`() {
        ReminderHours.forEach { assertEquals("$it:00", false, ReminderRules.isQuiet(it, it)) }
        assertEquals(true, ReminderRules.isQuiet(7, 18))
        assertEquals(true, ReminderRules.isQuiet(4))
        assertEquals(true, ReminderRules.isQuiet(23, 7))
    }
}
