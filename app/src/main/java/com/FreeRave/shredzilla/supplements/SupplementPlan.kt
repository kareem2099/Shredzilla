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

    /** Whether [day] is one of this slot's days, whatever the time and even before a workout finishes. */
    fun isScheduled(day: LocalDate, finish: Instant?, trainingDays: Set<DayOfWeek> = emptySet()): Boolean = when (rule) {
        DayRule.CUSTOM -> day.dayOfWeek in days
        DayRule.TRAINING -> day.dayOfWeek in trainingDays || finish != null
        DayRule.REST -> day.dayOfWeek !in trainingDays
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
    val trainingDays: Set<DayOfWeek> = emptySet(),
    /** Tombstones (`dose.key` -> millis) so an undo on one phone isn't resurrected by another phone's sync. */
    val deletedDoses: Map<String, Long> = emptyMap(),
    /** Tombstones (`item.id` -> millis) so a deleted supplement isn't resurrected by another phone's sync. */
    val deletedItems: Map<String, Long> = emptyMap()
) {
    fun record(dose: Dose, taken: Boolean, at: Long): Planner {
        if (entries.any { it.dose == dose }) return this
        val item = items.find { it.id == dose.item && !it.paused } ?: return this
        val slot = item.slots.find { it.id == dose.slot } ?: return this
        val debit = if (taken) item.balance?.min(slot.quantity) ?: BigDecimal.ZERO else BigDecimal.ZERO
        return copy(
            items = items.map { if (it == item) it.copy(balance = it.balance?.minus(debit)) else it },
            entries = entries + Entry(dose, taken, slot.quantity, debit, item.name, item.unit, at),
            deletedDoses = deletedDoses - dose.key
        )
    }

    /** Every dose planned for [day], for logging one that was taken but never ticked. Paused ones too: they may have run then. */
    fun scheduledOn(day: LocalDate): List<Pair<Supplement, Slot>> = items.flatMap { item ->
        item.slots.filter { it.isScheduled(day, finishes[day], trainingDays) }.map { item to it }
    }

    /** Logs a dose of an earlier day. It's dated to that day, not to now, so streaks and history stay right. */
    fun recordPast(dose: Dose, taken: Boolean, zone: ZoneId): Planner {
        val item = items.find { it.id == dose.item } ?: return this
        val slot = item.slots.find { it.id == dose.slot } ?: return this
        val planned = slot.due(dose.day, finishes[dose.day], zone, trainingDays) ?: dose.day.atTime(slot.time).atZone(zone).toInstant()
        // Logged again after an undo: it has to be newer than that undo, or another phone's copy of the undo removes it
        val at = maxOf(planned.toEpochMilli(), deletedDoses[dose.key]?.plus(1L) ?: Long.MIN_VALUE)
        val logged = copy(items = items.map { if (it.id == item.id) it.copy(paused = false) else it })
            .record(dose, taken, at)
        return logged.copy(items = logged.items.map { if (it.id == item.id) it.copy(paused = item.paused) else it })
    }

    /** The last day [item] was taken. Matches the name too, so deleting and adding it again keeps the date. */
    fun lastTaken(item: Supplement): LocalDate? = entries
        .filter { it.taken && (it.dose.item == item.id || sameName(it.name, item.name)) }
        .maxOfOrNull { it.dose.day }

    /** Supplements in the log that aren't on the list anymore, with the day each was last taken; latest first. */
    fun stopped(): List<Pair<String, LocalDate>> = entries
        .filter { e -> e.taken && items.none { it.id == e.dose.item || sameName(it.name, e.name) } }
        .groupBy { it.name.trim().lowercase() }
        .map { (_, log) -> log.maxBy { it.dose.day }.let { it.name.trim() to it.dose.day } }
        .sortedByDescending { it.second }

    private fun sameName(a: String, b: String) = a.trim().equals(b.trim(), ignoreCase = true)

    fun undo(dose: Dose, at: Long = System.currentTimeMillis()): Planner {
        val entry = entries.find { it.dose == dose } ?: return this
        val tombstoneAt = maxOf(at, entry.at + 1L)
        return copy(
            items = items.map { if (it.id == dose.item) it.copy(balance = it.balance?.plus(entry.debited)) else it },
            entries = entries - entry,
            deletedDoses = deletedDoses + (dose.key to tombstoneAt)
        )
    }

    /** Removes a supplement from the active schedule while keeping past logged history intact for badges. */
    fun deleteItem(itemId: String, at: Long = System.currentTimeMillis()): Planner = copy(
        items = items.filterNot { it.id == itemId },
        deletedItems = deletedItems + (itemId to at)
    )

    /** Whether any active supplement was planned for [day]. */
    private fun isPlanned(day: LocalDate, today: LocalDate): Boolean = items.filterNot { it.paused }.any { item ->
        item.slots.any { s ->
            s.isScheduled(day, finishes[day], trainingDays) &&
                // Past rest days with no workout never had a post-workout dose due.
                (s.timing != Timing.AFTER || !day.isBefore(today) || day in finishes)
        }
    }

    /**
     * Days with at least one taken dose, ending today (or before it if today isn't logged yet). A day
     * with nothing planned neither counts nor breaks it, so training-day supplements can have a
     * streak too; [MAX_FREE_DAYS] such days in a row is a real stop.
     */
    fun streakDays(today: LocalDate): Int {
        val takenDays = entries.filter { it.taken }.mapTo(hashSetOf()) { it.dose.day }
        val first = takenDays.minOrNull() ?: return 0
        var cursor = if (today in takenDays) today else today.minusDays(1)
        var count = 0
        var free = 0
        while (cursor >= first) {
            if (cursor in takenDays) {
                count++
                free = 0
            } else if (isPlanned(cursor, today) || ++free >= MAX_FREE_DAYS) break
            cursor = cursor.minusDays(1)
        }
        return count
    }

    /** Last 7 days (today-6..today) dot summary and overall % across scheduled days since first log. */
    fun sevenDayAdherence(today: LocalDate): SevenDayAdherence {
        val takenDays = entries.filter { it.taken }.mapTo(hashSetOf()) { it.dose.day }
        val firstEntryDay = entries.minOfOrNull { it.dose.day }
        var scheduledCount = 0
        var takenCount = 0
        val days = (6L downTo 0L).map { offset ->
            val d = today.minusDays(offset)
            val hasSchedule = isPlanned(d, today)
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

    private companion object {
        /** A weekly supplement has six free days in a row. */
        const val MAX_FREE_DAYS = 7
    }
}
