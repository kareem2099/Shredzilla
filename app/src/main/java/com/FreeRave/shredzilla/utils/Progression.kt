package com.FreeRave.shredzilla.utils

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.catalogText

import kotlin.math.abs
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.models.PersonalRecord
import com.FreeRave.shredzilla.models.RecordSet
import com.FreeRave.shredzilla.models.SetType
import com.FreeRave.shredzilla.models.SetEntry
import com.FreeRave.shredzilla.screens.settings.UnitSystem

// Double progression: earn reps at a load up to the top of the range, then add load and start over
private const val REP_RANGE_BOTTOM = 8
private const val REP_RANGE_TOP = 12
private const val LOAD_EPSILON = 1e-6

/** What a new set starts from: the last set logged, plus a progression hint when there's history. */
data class SetPrefill(val initial: SetEntry = SetEntry(), val suggestion: SetSuggestion? = null)

/** A suggested next set and the last-session set it builds on. */
data class SetSuggestion(
    val next: SetEntry,
    val basedOn: SetEntry,
    val isDeload: Boolean = false,
    val deloadStyle: DeloadStyle? = null,
    val deloadLoadPercent: Int? = null,
    val isReturnFromDeload: Boolean = false,
    val returnMode: DeloadReturnMode? = null
)

/** Plate-counted and weighted sets aren't comparable, so records are tracked per kind. */
private val LoggedSet.isPlates: Boolean get() = plates != null
private val LoggedSet.load: Double get() = plates?.toDouble() ?: weightKg
/** Bodyweight sets have no comparable load (added weight isn't the whole load), so they hold no records. */
private val LoggedSet.countsForRecords: Boolean get() = !bodyweight && setType != SetType.WARMUP && load > 0

/**
 * Doc ids of the best record set per day: sets that beat every earlier set of the same exercise
 * (heavier, or more reps at the same load). The first loaded set of each kind isn't a record,
 * there was nothing to beat yet. [history] must be one exercise's sets, in any order.
 */
fun personalRecordIds(history: List<LoggedSet>): Set<String> {
    // Each record beats the one before, so the last record of a day is that day's best;
    // marking only it keeps one trophy per exercise and kind instead of one on every set
    val recordOfDay = linkedMapOf<Pair<String, Boolean>, String>()
    val best = mutableMapOf<Boolean, Pair<Double, Int>>()
    history.filter { it.countsForRecords }.sortedBy { it.timestampMillis }.forEach { set ->
        val previous = best[set.isPlates]
        if (previous == null || beats(set.load, set.reps, previous.first, previous.second)) {
            if (previous != null) recordOfDay[set.dateKey to set.isPlates] = set.docId
            best[set.isPlates] = set.load to set.reps
        }
    }
    return recordOfDay.values.toSet()
}

/**
 * A record is the heaviest load; at the same load, more reps beat it. So 9 plates × 8 after
 * 9 plates × 7 is a new best, while 8 plates × 12 isn't.
 */
private fun beats(load: Double, reps: Int, bestLoad: Double, bestReps: Int): Boolean =
    load > bestLoad + LOAD_EPSILON || (abs(load - bestLoad) <= LOAD_EPSILON && reps > bestReps)

private val bestFirst = compareBy<LoggedSet> { it.load }.thenBy { it.reps }

enum class RecordCheck { NONE, FIRST, BEATEN }

/**
 * How logging [entry] (user's unit) compares with the exercise's best of the same kind, from the
 * all-time [stored] record and the loaded [history]. FIRST means there's nothing to beat yet:
 * worth storing, not worth a celebration.
 */
fun checkRecord(history: List<LoggedSet>, stored: PersonalRecord?, entry: SetEntry, unitSystem: UnitSystem): RecordCheck {
    val isPlates = entry.plates != null
    val load = entry.plates?.toDouble() ?: displayToKg(entry.weight, unitSystem)
    if (load <= 0 || entry.bodyweight || entry.setType == SetType.WARMUP) return RecordCheck.NONE
    val storedBest = (if (isPlates) stored?.mostPlates else stored?.heaviest)?.let { it.load to it.reps }
    val historyBest = history.filter { it.isPlates == isPlates && it.countsForRecords }.maxWithOrNull(bestFirst)?.let { it.load to it.reps }
    val previousBest = listOfNotNull(storedBest, historyBest).maxWithOrNull(compareBy<Pair<Double, Int>> { it.first }.thenBy { it.second })
        ?: return RecordCheck.FIRST
    return if (beats(load, entry.reps, previousBest.first, previousBest.second)) RecordCheck.BEATEN else RecordCheck.NONE
}

/** Bests in [history] (per kind: true = plates) that the [stored] record doesn't cover yet. */
fun recordsToBackfill(history: List<LoggedSet>, stored: PersonalRecord?): List<Pair<Boolean, RecordSet>> =
    listOf(false, true).mapNotNull { isPlates ->
        val best = history.filter { it.isPlates == isPlates && it.countsForRecords }
            .maxWithOrNull(bestFirst) ?: return@mapNotNull null
        val storedBest = if (isPlates) stored?.mostPlates else stored?.heaviest
        if (storedBest != null && !beats(best.load, best.reps, storedBest.load, storedBest.reps)) null
        else isPlates to RecordSet(best.load, best.reps, best.timestampMillis)
    }

/**
 * Next step from the last non-deload session before today: one more rep on its top set, or, once
 * that set reached [REP_RANGE_TOP] reps, a bit more load back at [REP_RANGE_BOTTOM].
 *
 * - During an active deload ([isDeloadWeek] == true): scales the last normal session down using
 *   [deloadStyle] and [deloadLoadPercent] (never increasing load).
 * - On the first normal session after a finished deload: follows [deloadReturnMode]
 *   (`MATCH_LAST` consolidates at pre-deload load/reps, `RAMP_BACK` eases in at ~90%,
 *   `PUSH_FORWARD` resumes standard progression immediately).
 */
fun suggestNextSet(
    history: List<LoggedSet>,
    unitSystem: UnitSystem,
    deloadWeeks: Set<String> = emptySet(),
    isDeloadWeek: Boolean = false,
    deloadStyle: DeloadStyle = DeloadStyle.CLASSIC,
    now: Long = System.currentTimeMillis(),
    deloadPeriods: List<DeloadPeriod> = emptyList(),
    deloadLoadPercent: Int = deloadStyle.loadPercent,
    deloadReturnMode: DeloadReturnMode = DeloadReturnMode.MATCH_LAST
): SetSuggestion? {
    val todayKey = dateKeyOf(now)
    val priorWorking = history.filter { it.dateKey != todayKey && it.setType != SetType.WARMUP }
    if (priorWorking.isEmpty()) return null
    val nonDeload = priorWorking.filter { set ->
        !set.isDeloadSet(deloadPeriods, deloadWeeks)
    }
    if (isDeloadWeek) {
        // Never compound-deload an already-deloaded set when no normal non-deload baseline exists
        if (nonDeload.isEmpty()) return null
        val lastNormalSession = nonDeload.groupBy { it.dateKey }.maxByOrNull { it.key }?.value ?: return null
        val topNormal = lastNormalSession.maxWith(compareBy<LoggedSet> { it.load }.thenBy { it.reps })
        val baseNormal = topNormal.toEntry(unitSystem).copy(notes = "")
        return SetSuggestion(
            next = deloadEntry(baseNormal, deloadStyle, unitSystem, deloadLoadPercent),
            basedOn = baseNormal,
            isDeload = true,
            deloadStyle = deloadStyle,
            deloadLoadPercent = deloadLoadPercent
        )
    }

    val pool = nonDeload.ifEmpty { priorWorking }
    // Date keys are yyyy-MM-dd, so the largest one is the latest day
    val lastSessionEntry = pool.groupBy { it.dateKey }.maxByOrNull { it.key } ?: return null
    val lastNormalDate = lastSessionEntry.key
    val lastSession = lastSessionEntry.value
    val top = lastSession.maxWith(compareBy<LoggedSet> { it.load }.thenBy { it.reps })
    val base = top.toEntry(unitSystem).copy(notes = "")

    // Check if this is the user's FIRST normal session back after a deload (i.e. a normal pre-deload
    // baseline exists, and a deload happened strictly after [lastNormalDate] and before [todayKey])
    val latestPriorSet = priorWorking.maxByOrNull { it.dateKey }
    val justFinishedDeload = nonDeload.isNotEmpty() && (
        (latestPriorSet != null && latestPriorSet.dateKey > lastNormalDate &&
            latestPriorSet.isDeloadSet(deloadPeriods, deloadWeeks)) ||
            deloadPeriods.any { it.endDate < todayKey && it.endDate > lastNormalDate }
        )

    if (justFinishedDeload && deloadReturnMode != DeloadReturnMode.PUSH_FORWARD) {
        val cleanBase = base.copy(
            setType = SetType.NORMAL,
            drops = emptyList(),
            restPauses = emptyList(),
            peak = false,
            deload = false,
            notes = ""
        )
        val returnNext = when (deloadReturnMode) {
            DeloadReturnMode.MATCH_LAST -> cleanBase
            DeloadReturnMode.RAMP_BACK -> rampBackEntry(cleanBase, unitSystem, percent = 90)
            DeloadReturnMode.PUSH_FORWARD -> cleanBase
        }
        return SetSuggestion(
            next = returnNext,
            basedOn = cleanBase,
            isReturnFromDeload = true,
            returnMode = deloadReturnMode
        )
    }

    val next = when {
        top.reps < REP_RANGE_TOP -> base.copy(reps = top.reps + 1)
        top.plates != null -> base.copy(plates = top.plates + 1, reps = REP_RANGE_BOTTOM)
        // Plate-loaded on both sides: the smallest jump is one small plate per side
        top.weightKg > 0 -> base.copy(weight = base.weight + weightStep(unitSystem) * (if (top.perSide) 2 else 1), reps = REP_RANGE_BOTTOM)
        else -> base.copy(reps = top.reps + 1) // bodyweight: just keep adding reps
    }
    return SetSuggestion(next = next, basedOn = base)
}

/** Smallest usual jump on a barbell: a pair of 1.25 kg or 2.5 lb plates. */
private fun weightStep(unitSystem: UnitSystem): Double = if (unitSystem == UnitSystem.IMPERIAL) 5.0 else 2.5

/**
 * How [set] compares with the matching set of the last session: more load wins over reps, so
 * "+1 plate" or "+2.5 kg" when the load changed, otherwise "+2 reps" / "−1 rep", or "Same".
 * Null when there's no comparable set (none last time, or a different kind of load).
 */
fun changeSinceLast(set: LoggedSet, previous: LoggedSet?, unitSystem: UnitSystem): String? {
    if (previous == null || set.isPlates != previous.isPlates || set.bodyweight != previous.bodyweight) return null
    val loadChange = set.load - previous.load
    val repChange = set.reps - previous.reps
    fun signed(value: String, positive: Boolean) = if (positive) "+$value" else "−$value"
    return when {
        loadChange > LOAD_EPSILON || loadChange < -LOAD_EPSILON -> {
            val amount = kotlin.math.abs(loadChange)
            val label = if (set.isPlates) platesLabel(amount.toInt()) else formatWeight(kgToDisplay(amount, unitSystem), unitSystem)
            signed(label, loadChange > 0)
        }
        repChange != 0 -> signed(AppText.quantity(R.plurals.count_reps, kotlin.math.abs(repChange)), repChange > 0)
        else -> AppText.text(R.string.text_same)
    }
}
