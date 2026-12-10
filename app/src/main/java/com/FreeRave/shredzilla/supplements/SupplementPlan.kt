package com.FreeRave.shredzilla.supplements

import com.FreeRave.shredzilla.R
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import java.util.UUID

enum class PortionUnit(val label: Int) {
    CAPSULE(R.string.sup_capsule), SCOOP(R.string.sup_scoop), TABLET(R.string.sup_tablet),
    G(R.string.sup_g), MG(R.string.sup_mg), ML(R.string.sup_ml)
}
enum class Timing(val label: Int, val premium: Boolean = false) {
    CLOCK(R.string.sup_clock), BREAKFAST(R.string.sup_breakfast), LUNCH(R.string.sup_lunch),
    DINNER(R.string.sup_dinner), BED(R.string.sup_bed), BEFORE(R.string.sup_before, true), AFTER(R.string.sup_after, true)
}
enum class DayRule(val label: Int) { CUSTOM(R.string.sup_days), TRAINING(R.string.sup_training), REST(R.string.sup_rest) }

data class Slot(
    val id: String = UUID.randomUUID().toString(),
    val quantity: BigDecimal,
    val timing: Timing,
    val time: LocalTime,
    val offset: Int,
    val days: Set<DayOfWeek>,
    val rule: DayRule = DayRule.CUSTOM
) {
    fun due(day: LocalDate, finish: Instant?, zone: ZoneId, trainingDays: Set<DayOfWeek> = emptySet()): Instant? {
        val matches = when (rule) {
            DayRule.CUSTOM -> day.dayOfWeek in days
            // An actual finished workout on [day] always counts as a training day, even on an unscheduled weekday.
            DayRule.TRAINING -> day.dayOfWeek in trainingDays || finish != null
            DayRule.REST -> day.dayOfWeek !in trainingDays
        }
        if (!matches) return null
        if (timing == Timing.AFTER) return finish?.plusSeconds(offset * 60L)
        val anchor = day.atTime(time).atZone(zone)
        return when (timing) {
            Timing.BEFORE -> anchor.minusMinutes(offset.toLong())
            Timing.BREAKFAST, Timing.LUNCH, Timing.DINNER -> anchor.plusMinutes(offset.toLong())
            Timing.BED -> anchor.minusMinutes(offset.toLong())
            else -> anchor
        }.toInstant()
    }

    /** True when this post-workout slot is scheduled for [day] and still waiting for a workout to finish. */
    fun isWaitingPostWorkout(day: LocalDate, finish: Instant?, trainingDays: Set<DayOfWeek> = emptySet()): Boolean {
        if (timing != Timing.AFTER || finish != null) return false
        return when (rule) {
            DayRule.CUSTOM -> day.dayOfWeek in days
            DayRule.TRAINING -> day.dayOfWeek in trainingDays
            DayRule.REST -> day.dayOfWeek !in trainingDays
        }
    }

    /** Number of days per week this slot is scheduled to fire. */
    fun activeDaysPerWeek(trainingDays: Set<DayOfWeek>): Int = when (rule) {
        DayRule.CUSTOM -> days.size
        DayRule.TRAINING -> trainingDays.size
        DayRule.REST -> (7 - trainingDays.size).coerceAtLeast(0)
    }
}

data class Supplement(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val unit: PortionUnit,
    val slots: List<Slot>,
    val balance: BigDecimal?,
    val capacity: BigDecimal?,
    val paused: Boolean = false,
    val routine: String = "",
    val note: String = ""
)

data class Dose(val item: String, val slot: String, val day: LocalDate) {
    val key get() = "$item/$slot/$day"
}

data class Entry(
    val dose: Dose,
    val taken: Boolean,
    val quantity: BigDecimal,
    val debited: BigDecimal,
    val name: String,
    val unit: PortionUnit,
    val at: Long
)

enum class DayStatus { TAKEN, MISSED, PENDING_TODAY, NONE }

data class DayAdherence(val day: LocalDate, val status: DayStatus)

data class SevenDayAdherence(val days: List<DayAdherence>, val percent: Int?)

data class Planner(
    val items: List<Supplement> = emptyList(),
    val entries: List<Entry> = emptyList(),
    val finishes: Map<LocalDate, Instant> = emptyMap(),
    val trainingDays: Set<DayOfWeek> = emptySet()
) {
    fun record(dose: Dose, taken: Boolean, at: Long): Planner {
        if (entries.any { it.dose == dose }) return this
        val item = items.find { it.id == dose.item && !it.paused } ?: return this
        val slot = item.slots.find { it.id == dose.slot } ?: return this
        val debit = if (taken) item.balance?.min(slot.quantity) ?: BigDecimal.ZERO else BigDecimal.ZERO
        return copy(
            items = items.map { if (it == item) it.copy(balance = it.balance?.minus(debit)) else it },
            entries = entries + Entry(dose, taken, slot.quantity, debit, item.name, item.unit, at)
        )
    }

    fun undo(dose: Dose): Planner {
        val entry = entries.find { it.dose == dose } ?: return this
        return copy(
            items = items.map { if (it.id == dose.item) it.copy(balance = it.balance?.plus(entry.debited)) else it },
            entries = entries - entry
        )
    }

    /** Removes a supplement from the active schedule while keeping past logged history intact for badges. */
    fun deleteItem(itemId: String): Planner = copy(items = items.filterNot { it.id == itemId })

    /** Consecutive days with at least one taken dose, ending today (or yesterday if today isn't logged yet). */
    fun streakDays(today: LocalDate): Int {
        val takenDays = entries.filter { it.taken }.mapTo(hashSetOf()) { it.dose.day }
        if (takenDays.isEmpty()) return 0
        var cursor = if (today in takenDays) today else today.minusDays(1)
        if (cursor !in takenDays) return 0
        var count = 0
        while (cursor in takenDays) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }

    /** Last 7 days (today-6..today) dot summary and overall % across scheduled days since first log. */
    fun sevenDayAdherence(today: LocalDate): SevenDayAdherence {
        val takenDays = entries.filter { it.taken }.mapTo(hashSetOf()) { it.dose.day }
        val firstEntryDay = entries.minOfOrNull { it.dose.day }
        val activeItems = items.filterNot { it.paused }
        var scheduledCount = 0
        var takenCount = 0
        val days = (6L downTo 0L).map { offset ->
            val d = today.minusDays(offset)
            val hasSchedule = activeItems.any { item ->
                item.slots.any { s ->
                    val dayMatches = when (s.rule) {
                        DayRule.CUSTOM -> d.dayOfWeek in s.days
                        DayRule.TRAINING -> d.dayOfWeek in trainingDays || d in finishes
                        DayRule.REST -> d.dayOfWeek !in trainingDays
                    }
                    if (!dayMatches) false
                    // Past rest days with no workout never had a post-workout dose due.
                    else if (s.timing == Timing.AFTER && d.isBefore(today)) d in finishes
                    else true
                }
            }
            val status = when {
                d in takenDays -> {
                    scheduledCount++
                    takenCount++
                    DayStatus.TAKEN
                }
                !hasSchedule -> DayStatus.NONE
                d == today -> DayStatus.PENDING_TODAY
                firstEntryDay == null || d < firstEntryDay -> DayStatus.NONE
                else -> {
                    scheduledCount++
                    DayStatus.MISSED
                }
            }
            DayAdherence(d, status)
        }
        val pct = if (scheduledCount > 0) ((takenCount * 100.0) / scheduledCount).toInt().coerceIn(0, 100) else null
        return SevenDayAdherence(days, pct)
    }

    /** Estimated days of stock remaining for [item] based on its weekly schedule, or null when not estimable. */
    fun estimatedDaysLeft(item: Supplement): Int? {
        val balance = item.balance ?: return null
        if (item.paused || balance.signum() <= 0) return null
        val weeklyUsage = item.slots.fold(BigDecimal.ZERO) { acc, slot ->
            val days = slot.activeDaysPerWeek(trainingDays)
            if (days <= 0) acc else acc.add(slot.quantity.multiply(BigDecimal.valueOf(days.toLong())))
        }
        if (weeklyUsage.signum() <= 0) return null
        val dailyAvg = weeklyUsage.divide(BigDecimal.valueOf(7), 6, RoundingMode.HALF_UP)
        if (dailyAvg.signum() <= 0) return null
        return balance.divide(dailyAvg, 0, RoundingMode.FLOOR)
            .min(BigDecimal.valueOf(9999))
            .toInt()
            .coerceAtLeast(0)
    }
}
