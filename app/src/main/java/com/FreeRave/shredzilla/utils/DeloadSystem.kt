package com.FreeRave.shredzilla.utils

import androidx.compose.runtime.compositionLocalOf
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.models.SetEntry
import com.FreeRave.shredzilla.models.SetType
import com.FreeRave.shredzilla.models.Tempo
import com.FreeRave.shredzilla.models.workingSetCount
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Supported auto-nudge intervals in weeks; 0 means manual-only (never auto-nudge on week count). */
val DeloadCycleOptions = listOf(4, 5, 6, 8, 0)

/** Quick load percentage presets so users can customize beyond the 3 starter templates. */
val DeloadLoadPercentOptions = listOf(50, 60, 70, 80, 85)

/** Set types allowed during a deload period — high-intensity intensifiers stay hidden to keep fatigue low. */
val DeloadAllowedSetTypes = listOf(SetType.NORMAL, SetType.WARMUP)

/** Optional short tempo options in Technique deload (Off or 1s). */
val DeloadTechniqueTempoOptions: List<Int?> = listOf(null, 1)

/**
 * Starter deload templates. Users can override [loadPercent] directly in their plan.
 * [key] is persisted in Firestore (`users/{uid}.deloadStyle`), so keep it stable.
 */
enum class DeloadStyle(
    val key: String,
    val loadPercent: Int,
    val volumePercent: Int
) {
    /** Classic template: ~60% load and ~half the sets. */
    CLASSIC("classic", loadPercent = 60, volumePercent = 50),
    /** Volume-cut template: keep load closer (~85%) while cutting sets in half. */
    VOLUME_CUT("volume_cut", loadPercent = 85, volumePercent = 50),
    /** Light technique template: ~50% load with crisp form and controlled reps. */
    TECHNIQUE("technique", loadPercent = 50, volumePercent = 70);

    companion object {
        fun fromStored(key: String?): DeloadStyle =
            entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

/** How the coach eases you back into normal training on the first session after a deload period. */
enum class DeloadReturnMode(val key: String) {
    /** Return right to your pre-deload working load & reps (consolidate first, don't force an immediate jump). */
    MATCH_LAST("match_last"),
    /** Ease back at ~90% of pre-deload load on the first session back. */
    RAMP_BACK("ramp_back"),
    /** Resume normal double progression (+1 rep / +load step) immediately. */
    PUSH_FORWARD("push_forward");

    companion object {
        fun fromStored(key: String?): DeloadReturnMode =
            entries.firstOrNull { it.key == key } ?: MATCH_LAST
    }
}

/** Optional quick readiness check-in on Today to pair subjective feel with training data. */
enum class ReadinessLevel(val key: String) {
    FRESH("fresh"),
    TIRED("tired"),
    DRAINED("drained");

    companion object {
        fun fromStored(key: String?): ReadinessLevel? =
            entries.firstOrNull { it.key == key }
    }
}

/**
 * An explicit deload window ([startDate]..[endDate], inclusive `yyyy-MM-dd`).
 * Using exact dates prevents mid-week activation from retroactively marking earlier heavy sessions
 * in the same calendar week as deload sets.
 */
data class DeloadPeriod(
    val startDate: String,
    val endDate: String,
    val style: DeloadStyle = DeloadStyle.CLASSIC,
    val loadPercent: Int = style.loadPercent,
    val returnMode: DeloadReturnMode = DeloadReturnMode.MATCH_LAST
) {
    fun contains(dayKey: String): Boolean = dayKey in startDate..endDate
}

/** Current day's deload status & active configuration, provided across the app via [LocalDeloadState]. */
data class DeloadState(
    val isDeloadActive: Boolean = false,
    val style: DeloadStyle = DeloadStyle.CLASSIC,
    val loadPercent: Int = style.loadPercent,
    val returnMode: DeloadReturnMode = DeloadReturnMode.MATCH_LAST,
    val activePeriod: DeloadPeriod? = null,
    val upcomingPeriod: DeloadPeriod? = null
) {
    /** Backward-compatible alias used across composables. */
    val isDeloadWeek: Boolean get() = isDeloadActive
}

val LocalDeloadState = compositionLocalOf { DeloadState() }

/** Creates a 7-day [DeloadPeriod] starting on [startMillis] (inclusive through +6 days). */
fun createSevenDayDeloadPeriod(
    startMillis: Long,
    style: DeloadStyle,
    loadPercent: Int = style.loadPercent,
    returnMode: DeloadReturnMode = DeloadReturnMode.MATCH_LAST
): DeloadPeriod {
    val start = dateKeyOf(startMillis)
    val end = Calendar.getInstance().apply {
        timeInMillis = startMillis
        add(Calendar.DAY_OF_YEAR, 6)
    }.timeInMillis.let(::dateKeyOf)
    return DeloadPeriod(
        startDate = start,
        endDate = end,
        style = style,
        loadPercent = loadPercent.coerceIn(40, 95),
        returnMode = returnMode
    )
}

/** Start of next calendar week (first day of next week using [firstDayOfWeek]). */
fun nextWeekStartMillis(
    now: Long = System.currentTimeMillis(),
    firstDayOfWeek: Int = Calendar.getInstance().firstDayOfWeek
): Long =
    Calendar.getInstance().apply {
        timeInMillis = weekStartOf(now, firstDayOfWeek)
        add(Calendar.WEEK_OF_YEAR, 1)
    }.timeInMillis

/** Timestamp shifted back by [daysAgo] calendar days (used when backdating a deload that already started). */
fun daysAgoMillis(daysAgo: Int, now: Long = System.currentTimeMillis()): Long =
    Calendar.getInstance().apply {
        timeInMillis = now
        add(Calendar.DAY_OF_YEAR, -daysAgo.coerceAtLeast(0))
    }.timeInMillis

/**
 * A legacy deload week is stored as the date of its first day, in whatever week start the device
 * used when it was saved. It always covers those 7 days, so it stays right after the user picks
 * another first day of the week. Null for a malformed key.
 */
fun legacyDeloadWeekEnd(weekKey: String): String? = shiftDateKey(weekKey, 6)

/** The week (starting on [firstDayOfWeek]) a legacy deload week counts as: the one holding most of its days. */
fun legacyDeloadWeekKey(weekKey: String, firstDayOfWeek: Int): String? =
    shiftDateKey(weekKey, 3)?.let { weekKeyForDayKey(it, firstDayOfWeek) }

/**
 * True if [dayKey] (`yyyy-MM-dd`) falls inside an explicit [DeloadPeriod], OR (for legacy accounts
 * before date-range periods existed) inside the 7 days of a week in [legacyDeloadWeeks] that no
 * explicit [DeloadPeriod] overlaps. Independent of the user's week start.
 */
fun isDeloadDate(
    dayKey: String,
    periods: List<DeloadPeriod>,
    legacyDeloadWeeks: Set<String> = emptySet()
): Boolean {
    if (periods.any { it.contains(dayKey) }) return true
    return legacyDeloadWeeks.any { start ->
        val end = legacyDeloadWeekEnd(start) ?: return@any false
        // An explicit period overlapping that week wins, so earlier heavy sessions in it are NOT
        // retroactively treated as deload
        dayKey in start..end && periods.none { p -> p.startDate <= end && p.endDate >= start }
    }
}

/** True when [this] set was logged during a deload (either stamped directly on the set or falling inside a deload window). */
fun LoggedSet.isDeloadSet(
    periods: List<DeloadPeriod>,
    legacyDeloadWeeks: Set<String> = emptySet()
): Boolean = deload || isDeloadDate(dateKey, periods, legacyDeloadWeeks)

/** Active period covering [todayKey], if any. */
fun activeDeloadPeriod(periods: List<DeloadPeriod>, todayKey: String): DeloadPeriod? =
    periods.lastOrNull { it.contains(todayKey) }

/** Next scheduled future period starting strictly after [todayKey], if any. */
fun upcomingDeloadPeriod(periods: List<DeloadPeriod>, todayKey: String): DeloadPeriod? =
    periods.filter { it.startDate > todayKey }.minByOrNull { it.startDate }

/** Most recently finished period strictly before [todayKey], if any. */
fun lastFinishedDeloadPeriod(periods: List<DeloadPeriod>, todayKey: String): DeloadPeriod? =
    periods.filter { it.endDate < todayKey }.maxByOrNull { it.endDate }

/**
 * Single source of truth for which [DeloadReturnMode] governs the current return-to-training
 * session, shared by `WorkoutController`, `ExerciseDetailScreen`, and `MainAppContainer`.
 * Always follows the most recently finished period's saved return mode so scheduling a future
 * period with different settings never alters the return plan of a just-completed deload.
 */
fun effectiveReturnModeFor(
    periods: List<DeloadPeriod>,
    todayKey: String,
    fallbackReturnMode: DeloadReturnMode,
    isPro: Boolean
): DeloadReturnMode =
    if (!isPro) DeloadReturnMode.MATCH_LAST
    else lastFinishedDeloadPeriod(periods, todayKey)?.returnMode ?: fallbackReturnMode

/**
 * Inserts [incoming] into [existing] while resolving any bidirectional date overlap:
 * - Non-overlapping periods are kept untouched.
 * - An overlapping period that ALREADY started before [incoming] (`p.startDate < incoming.startDate`
 *   and `p.startDate <= todayKey`) is trimmed to end the day before [incoming.startDate] so past
 *   deload history under it stays classified properly.
 * - Any other overlapping period (including conflicting future scheduled periods like 7..13 when
 *   starting 5..11) is replaced cleanly by [incoming].
 */
fun mergeDeloadPeriods(
    existing: List<DeloadPeriod>,
    incoming: DeloadPeriod,
    todayKey: String
): List<DeloadPeriod> {
    val dayBeforeIncoming = shiftDateKey(incoming.startDate, -1)
    val startingNow = incoming.startDate <= todayKey
    val kept = existing.mapNotNull { p ->
        val overlaps = p.startDate <= incoming.endDate && incoming.startDate <= p.endDate
        when {
            // Starting an active deload replaces any unstarted future scheduled week so the user
            // doesn't end up with an accidental back-to-back 14-day deload.
            startingNow && p.startDate > todayKey -> null
            !overlaps -> p
            p.startDate < incoming.startDate && p.startDate <= todayKey && dayBeforeIncoming != null && dayBeforeIncoming >= p.startDate ->
                p.copy(endDate = dayBeforeIncoming)
            else -> null
        }
    }
    return (kept + incoming).sortedBy { it.startDate }
}

/** Shifts a `yyyy-MM-dd` key by [deltaDays], or returns null if malformed. */
fun shiftDateKey(dayKey: String, deltaDays: Int): String? = runCatching {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val ms = sdf.parse(dayKey)?.time ?: return null
    Calendar.getInstance().apply {
        timeInMillis = ms
        add(Calendar.DAY_OF_YEAR, deltaDays)
    }.timeInMillis.let(::dateKeyOf)
}.getOrNull()

/**
 * Strips high-intensity set modifiers (To failure, Drop set, Rest-pause, 1½ reps, Peak, long
 * tempo holds/eccentrics) so a deload period keeps training fatigue low.
 */
/**
 * Whether the set-logging/editing sheet should restrict heavy intensifiers (Drop, Rest-Pause,
 * 1.5x, Peak, heavy tempo). Applies to new sets during an active deload, and to edits of sets
 * that belong to a deload — while leaving edits of historical normal-week sets untouched.
 */
fun shouldApplyDeloadGuard(
    isDeloadWeek: Boolean,
    isEditing: Boolean,
    isDeloadSet: Boolean
): Boolean = if (isEditing) isDeloadSet else isDeloadWeek

fun sanitizeForDeload(entry: SetEntry, style: DeloadStyle = DeloadStyle.CLASSIC): SetEntry {
    val cleanType = if (entry.setType == SetType.WARMUP) SetType.WARMUP else SetType.NORMAL
    val cleanTempo = if (style == DeloadStyle.TECHNIQUE) {
        Tempo(
            eccentricSeconds = entry.tempo.eccentricSeconds?.coerceAtMost(1),
            pauseSeconds = entry.tempo.pauseSeconds?.coerceAtMost(1)
        )
    } else {
        Tempo()
    }
    return entry.copy(
        setType = cleanType,
        peak = false,
        drops = emptyList(),
        restPauses = emptyList(),
        tempo = cleanTempo
    )
}

/**
 * Scales a working [SetEntry] down for a deload using [style] and [loadPercent] (defaults to
 * [style.loadPercent]), stripping intensifiers and NEVER increasing load above [base].
 *
 * - Weighted lifts snap cleanly to gym increments (`2.5 kg` / `5 lb`, or `0.5 kg` / `1 lb` for
 *   very light loads smaller than one standard step) and never exceed [base.weight].
 * - Plate-stack machines reduce [plates] (never increasing) and drop top-of-stack [stackAdded]
 *   so extra add-on weight isn't left sitting on a deloaded stack.
 */
fun deloadEntry(
    base: SetEntry,
    style: DeloadStyle,
    unitSystem: UnitSystem,
    loadPercent: Int = style.loadPercent
): SetEntry {
    val clean = sanitizeForDeload(base, style).copy(setType = SetType.NORMAL, notes = "")
    val factor = loadPercent.coerceIn(40, 95) / 100.0
    return when {
        clean.plates != null -> {
            val scaledPlates = (clean.plates * factor).roundToInt()
                .coerceIn(1, clean.plates.coerceAtLeast(1))
            clean.copy(plates = scaledPlates, stackAdded = 0.0)
        }
        clean.bodyweight -> {
            if (clean.weight > 0.0) {
                val scaledAdded = scaleWeightNeverHigher(clean.weight, factor, unitSystem, perSide = false, allowZero = true)
                clean.copy(weight = scaledAdded)
            } else {
                val scaledReps = (clean.reps * 0.7).roundToInt().coerceIn(1, clean.reps.coerceAtLeast(1))
                clean.copy(reps = scaledReps)
            }
        }
        clean.weight > 0.0 -> {
            val scaledWeight = scaleWeightNeverHigher(clean.weight, factor, unitSystem, perSide = clean.perSide, allowZero = false)
            clean.copy(weight = scaledWeight)
        }
        else -> {
            val scaledReps = (clean.reps * 0.7).roundToInt().coerceIn(1, clean.reps.coerceAtLeast(1))
            clean.copy(reps = scaledReps)
        }
    }
}

/** Scales [base] to [percent]% (used for `RAMP_BACK` 90% return session) without ever exceeding [base] or carrying over intensifiers. */
fun rampBackEntry(base: SetEntry, unitSystem: UnitSystem, percent: Int = 90): SetEntry {
    val clean = base.copy(
        setType = SetType.NORMAL,
        drops = emptyList(),
        restPauses = emptyList(),
        peak = false,
        deload = false,
        notes = ""
    )
    val factor = percent / 100.0
    return when {
        clean.plates != null -> {
            val scaled = (clean.plates * factor).roundToInt().coerceIn(1, clean.plates.coerceAtLeast(1))
            clean.copy(plates = scaled, stackAdded = if (scaled < clean.plates) 0.0 else clean.stackAdded)
        }
        clean.bodyweight && clean.weight > 0.0 ->
            clean.copy(weight = scaleWeightNeverHigher(clean.weight, factor, unitSystem, perSide = false, allowZero = true))
        clean.weight > 0.0 ->
            clean.copy(weight = scaleWeightNeverHigher(clean.weight, factor, unitSystem, perSide = clean.perSide, allowZero = false))
        else -> clean
    }
}

/**
 * Scales a list's target working-set range during a deload (e.g. `3..4` -> `2..2` at 50%).
 */
fun deloadTargetSets(target: IntRange?, style: DeloadStyle = DeloadStyle.CLASSIC): IntRange? {
    if (target == null) return null
    val factor = style.volumePercent / 100.0
    val min = ceil(target.first * factor).toInt().coerceAtLeast(1)
    val max = ceil(target.last * factor).toInt().coerceAtLeast(min)
    return min..max
}

/** One exercise row inside the pre-activation Deload Plan Preview sheet. */
data class DeloadPreviewItem(
    val exerciseId: String,
    val exerciseName: String,
    val beforeEntry: SetEntry,
    val afterEntry: SetEntry,
    val beforeSets: Int,
    val afterSets: Int
)

/**
 * Infers the deload working-set target (e.g. `2..2` from 3 prior working sets at 50%) for one
 * exercise from its latest non-deload session within the last 45 days, or null when no normal
 * history exists. Shared by [buildDeloadPreview] and live workout execution for lists without
 * explicit target sets so preview and execution always match.
 */
fun inferredDeloadTargetSetsForExercise(
    sets: List<LoggedSet>,
    style: DeloadStyle,
    periods: List<DeloadPeriod>,
    legacyDeloadWeeks: Set<String>,
    now: Long = System.currentTimeMillis()
): IntRange? {
    val cutoff = now - TimeUnit.DAYS.toMillis(45)
    val nonDeload = sets.filter {
        it.timestampMillis >= cutoff &&
            it.setType != SetType.WARMUP &&
            !it.isDeloadSet(periods, legacyDeloadWeeks)
    }
    val lastSession = nonDeload.groupBy { it.dateKey }.maxByOrNull { it.key }?.value ?: return null
    val beforeSets = lastSession.workingSetCount().coerceAtLeast(1)
    val afterSets = ceil(beforeSets * style.volumePercent / 100.0).toInt().coerceIn(1, beforeSets)
    return afterSets..afterSets
}

/**
 * Builds a concrete Before -> After preview across the user's recent exercises so they see exact
 * weights, reps, and set counts (inferred from their last normal session when no list target exists)
 * before activating a deload.
 */
fun buildDeloadPreview(
    history: Map<String, List<LoggedSet>>,
    exerciseNameOf: (String) -> String,
    unitSystem: UnitSystem,
    style: DeloadStyle,
    loadPercent: Int,
    periods: List<DeloadPeriod>,
    legacyDeloadWeeks: Set<String>,
    now: Long = System.currentTimeMillis(),
    maxItems: Int = 8
): List<DeloadPreviewItem> {
    val cutoff = now - TimeUnit.DAYS.toMillis(45)
    return history.entries.mapNotNull { (exId, sets) ->
        val nonDeload = sets.filter {
            it.timestampMillis >= cutoff &&
                it.setType != SetType.WARMUP &&
                !it.isDeloadSet(periods, legacyDeloadWeeks)
        }
        val lastSession = nonDeload.groupBy { it.dateKey }.maxByOrNull { it.key }?.value ?: return@mapNotNull null
        val top = lastSession.maxWithOrNull(compareBy<LoggedSet> { it.plates?.toDouble() ?: it.weightKg }.thenBy { it.reps })
            ?: return@mapNotNull null
        val beforeEntry = top.toEntry(unitSystem).copy(notes = "")
        val afterEntry = deloadEntry(beforeEntry, style, unitSystem, loadPercent)
        val beforeSets = lastSession.workingSetCount().coerceAtLeast(1)
        val afterSets = inferredDeloadTargetSetsForExercise(sets, style, periods, legacyDeloadWeeks, now)?.first
            ?: ceil(beforeSets * style.volumePercent / 100.0).toInt().coerceIn(1, beforeSets)
        top.timestampMillis to DeloadPreviewItem(
            exerciseId = exId,
            exerciseName = exerciseNameOf(exId),
            beforeEntry = beforeEntry,
            afterEntry = afterEntry,
            beforeSets = beforeSets,
            afterSets = afterSets
        )
    }.sortedByDescending { it.first }.take(maxItems).map { it.second }
}

/** Reasons explaining why a deload is (or isn't) suggested right now. */
enum class DeloadSignalKind {
    PERFORMANCE_AND_VOLUME,
    PERFORMANCE_DIP,
    VOLUME_SPIKE,
    SUBJECTIVE_FATIGUE,
    CYCLE_DUE,
    HIGH_HEATMAP_LOAD,
    NOT_ENOUGH_DATA,
    ON_TRACK
}

data class DeloadRecommendation(
    val suggested: Boolean,
    val kind: DeloadSignalKind,
    val volumeDeltaPercent: Int = 0,
    val dippedExercises: Int = 0,
    val hardWeeks: Int = 0,
    val fatiguedMuscles: Int = 0
)

/**
 * Transparent, multi-signal deload recommendation combining:
 * 1. Recent performance trend (estimated 1RM dip across the last 2 sessions on 2+ exercises)
 * 2. Personal weekly volume vs the user's own 4-week baseline (+25% spike)
 * 3. Optional subjective readiness check-in (`DRAINED`, or `TIRED` paired with elevated load)
 * 4. Hard-week training cycle (`weeksSinceDeload >= deloadCycleWeeks`)
 */
fun analyzeDeloadNeed(
    history: Map<String, List<LoggedSet>>,
    weeklyProgress: WeeklyProgress,
    readiness: ReadinessLevel? = null,
    periods: List<DeloadPeriod> = emptyList(),
    legacyDeloadWeeks: Set<String> = emptySet(),
    now: Long = System.currentTimeMillis(),
    firstDayOfWeek: Int = Calendar.getInstance().firstDayOfWeek
): DeloadRecommendation {
    if (weeklyProgress.isDeloadWeek) {
        return DeloadRecommendation(suggested = false, kind = DeloadSignalKind.ON_TRACK, hardWeeks = weeklyProgress.weeksSinceDeload)
    }

    val todayKey = dateKeyOf(now)
    val allWorking = history.values.flatten().filter { it.setType != SetType.WARMUP }
    val distinctWeeks = allWorking.mapNotNull { weekKeyForDayKey(it.dateKey, firstDayOfWeek) }.toSet()
    // Exclude deload sets from the 7-day fatigue heatmap so a light deload doesn't re-trigger fatigue
    val nonDeloadHistory = history.mapValues { (_, sets) -> sets.filter { !it.isDeloadSet(periods, legacyDeloadWeeks) } }
    val heatmap = muscleHeatmap(nonDeloadHistory, now)
    val fatiguedCount = heatmap.count { it.status == RecoveryStatus.FATIGUED }

    // Most recently completed deload end date before today (explicit period or legacy calendar week)
    val lastFinishedPeriodEnd = lastFinishedDeloadPeriod(periods, todayKey)?.endDate
    val lastFinishedLegacyEnd = legacyDeloadWeeks
        .mapNotNull { wk -> shiftDateKey(wk, 6)?.takeIf { it < todayKey } }
        .maxOrNull()
    val lastFinishedDeloadEnd = listOfNotNull(lastFinishedPeriodEnd, lastFinishedLegacyEnd).maxOrNull()
    val hasPostDeloadNormalWork = lastFinishedDeloadEnd == null || allWorking.any {
        it.dateKey > lastFinishedDeloadEnd && !it.isDeloadSet(periods, legacyDeloadWeeks)
    }

    // Count exercises whose latest 2 RECENT normal sessions (within 21 days, same load mode, after
    // any completed deload) dipped > 5% in e1RM. Discontinued lifts or kg/plates switches are ignored.
    val recentDipCutoff = shiftDateKey(todayKey, -21)
    val dippedCount = history.values.count { sets ->
        val normalSessions = sets
            .filter {
                it.setType != SetType.WARMUP &&
                    !it.isDeloadSet(periods, legacyDeloadWeeks) &&
                    !it.bodyweight &&
                    (lastFinishedDeloadEnd == null || it.dateKey > lastFinishedDeloadEnd)
            }
            .groupBy { it.dateKey }
            .entries
            .sortedBy { it.key }
        if (normalSessions.size < 2) return@count false
        if (recentDipCutoff != null && normalSessions.last().key < recentDipCutoff) return@count false
        val latestIsPlates = normalSessions.last().value.any { it.plates != null }
        val sameModeSessions = normalSessions.filter { (_, daySets) -> daySets.any { (it.plates != null) == latestIsPlates } }
        if (sameModeSessions.size < 2) return@count false
        fun bestScore(daySets: List<LoggedSet>): Double = daySets
            .filter { (it.plates != null) == latestIsPlates }
            .maxOfOrNull { s ->
                val load = s.plates?.toDouble() ?: s.weightKg
                if (load <= 0) 0.0 else load * (1.0 + s.reps / 30.0)
            } ?: 0.0
        val prev = bestScore(sameModeSessions[sameModeSessions.lastIndex - 1].value)
        val curr = bestScore(sameModeSessions.last().value)
        prev > 0.0 && curr < prev * 0.95
    }

    // Personal weekly volume comparison (this week vs user's own 4 most recent prior non-deload weeks),
    // counting paired unilateral L+R sets via workingSetCount() so unilateral lifts aren't double-counted.
    val setsByWeek = mutableMapOf<String, Int>()
    allWorking
        .filter { !it.isDeloadSet(periods, legacyDeloadWeeks) }
        .groupBy { it.exerciseId to it.dateKey }
        .forEach { (key, daySets) ->
            val wk = weekKeyForDayKey(key.second, firstDayOfWeek) ?: return@forEach
            setsByWeek[wk] = (setsByWeek[wk] ?: 0) + daySets.workingSetCount()
        }
    val thisWeekSets = setsByWeek[weeklyProgress.thisWeekKey] ?: 0
    // Sort chronologically newest-first before taking the 4 most recent prior weeks (ISO keys sort chronologically)
    val priorWeeks = setsByWeek
        .filterKeys { it < weeklyProgress.thisWeekKey }
        .entries
        .sortedByDescending { it.key }
        .take(4)
        .map { it.value }
    val baselineAvg = if (priorWeeks.size >= 2) priorWeeks.average() else 0.0
    val volumeDeltaPct = if (baselineAvg >= 6.0) (((thisWeekSets - baselineAvg) / baselineAvg) * 100.0).roundToInt() else 0

    // Subjective check-in takes immediate priority if user feels drained
    if (readiness == ReadinessLevel.DRAINED) {
        return DeloadRecommendation(true, DeloadSignalKind.SUBJECTIVE_FATIGUE, volumeDeltaPct, dippedCount, weeklyProgress.weeksSinceDeload, fatiguedCount)
    }
    if (dippedCount >= 2 && volumeDeltaPct >= 20) {
        return DeloadRecommendation(true, DeloadSignalKind.PERFORMANCE_AND_VOLUME, volumeDeltaPct, dippedCount, weeklyProgress.weeksSinceDeload, fatiguedCount)
    }
    if (dippedCount >= 2) {
        return DeloadRecommendation(true, DeloadSignalKind.PERFORMANCE_DIP, volumeDeltaPct, dippedCount, weeklyProgress.weeksSinceDeload, fatiguedCount)
    }
    if (readiness == ReadinessLevel.TIRED && (volumeDeltaPct >= 15 || fatiguedCount >= 2 || weeklyProgress.weeksSinceDeload >= 3)) {
        return DeloadRecommendation(true, DeloadSignalKind.SUBJECTIVE_FATIGUE, volumeDeltaPct, dippedCount, weeklyProgress.weeksSinceDeload, fatiguedCount)
    }
    if (weeklyProgress.deloadDue) {
        return DeloadRecommendation(true, DeloadSignalKind.CYCLE_DUE, volumeDeltaPct, dippedCount, weeklyProgress.weeksSinceDeload, fatiguedCount)
    }
    if (hasPostDeloadNormalWork && volumeDeltaPct >= 30 && thisWeekSets >= 18) {
        return DeloadRecommendation(true, DeloadSignalKind.VOLUME_SPIKE, volumeDeltaPct, dippedCount, weeklyProgress.weeksSinceDeload, fatiguedCount)
    }
    if (hasPostDeloadNormalWork && fatiguedCount >= 3) {
        return DeloadRecommendation(true, DeloadSignalKind.HIGH_HEATMAP_LOAD, volumeDeltaPct, dippedCount, weeklyProgress.weeksSinceDeload, fatiguedCount)
    }
    if (distinctWeeks.size < 2) {
        return DeloadRecommendation(false, DeloadSignalKind.NOT_ENOUGH_DATA, 0, 0, weeklyProgress.weeksSinceDeload, fatiguedCount)
    }
    return DeloadRecommendation(false, DeloadSignalKind.ON_TRACK, volumeDeltaPct, dippedCount, weeklyProgress.weeksSinceDeload, fatiguedCount)
}

/** True when 3 or more muscle groups are currently in high 7-day volume in the heatmap. */
fun isFatigueDeloadSuggested(heat: List<MuscleHeat>): Boolean =
    heat.count { it.status == RecoveryStatus.FATIGUED } >= 3

/** Latest working session before [beforeMillis], skipping deload dates whenever normal training history exists. */
fun lastNonDeloadSession(
    sets: List<LoggedSet>,
    beforeMillis: Long,
    deloadWeeks: Set<String> = emptySet(),
    periods: List<DeloadPeriod> = emptyList()
): List<LoggedSet> {
    val prior = sets.filter { it.timestampMillis < beforeMillis && it.setType != SetType.WARMUP }
    if (prior.isEmpty()) return emptyList()
    val pool = prior.filter { !it.isDeloadSet(periods, deloadWeeks) }.ifEmpty { prior }
    return pool.groupBy { it.dateKey }.maxByOrNull { it.key }?.value?.sortedBy { it.timestampMillis }.orEmpty()
}

/** Summary of the user's most recently completed deload (actual volume reduction + comeback PR check). */
data class DeloadOutcomeSummary(
    val period: DeloadPeriod,
    val deloadSets: Int,
    val preDeloadSets: Int,
    val loadDropPercent: Int,
    val comebackSessions: Int
)

fun computeDeloadOutcome(
    history: Map<String, List<LoggedSet>>,
    periods: List<DeloadPeriod>,
    todayKey: String
): DeloadOutcomeSummary? {
    val last = lastFinishedDeloadPeriod(periods, todayKey) ?: return null
    val endDate = runCatching { java.time.LocalDate.parse(last.endDate) }.getOrNull() ?: return null
    val todayDate = runCatching { java.time.LocalDate.parse(todayKey) }.getOrNull() ?: return null
    val daysSinceEnd = java.time.temporal.ChronoUnit.DAYS.between(endDate, todayDate)
    if (daysSinceEnd !in 1L..14L) return null

    val preStart = shiftDateKey(last.startDate, -7) ?: return null
    val preEnd = shiftDateKey(last.startDate, -1) ?: return null
    val working = history.values.flatten().filter { it.setType != SetType.WARMUP }
    val deloadList = working.filter { it.dateKey in last.startDate..last.endDate }
    val preList = working.filter { it.dateKey in preStart..preEnd }
    val preSets = preList.groupBy { it.exerciseId to it.dateKey }.values.sumOf { it.workingSetCount() }
    if (preSets == 0) return null
    val deloadSets = deloadList.groupBy { it.exerciseId to it.dateKey }.values.sumOf { it.workingSetCount() }
    val comebackDays = working.filter { it.dateKey > last.endDate && it.dateKey <= todayKey }.map { it.dateKey }.toSet()
    val preVol = preList.sumOf { it.volumeKg }
    val deloadVol = deloadList.sumOf { it.volumeKg }
    val dropPct = when {
        preVol > 0.0 -> (((preVol - deloadVol) / preVol) * 100.0).roundToInt().coerceIn(0, 100)
        else -> (((preSets - deloadSets).toDouble() / preSets) * 100.0).roundToInt().coerceIn(0, 100)
    }
    return DeloadOutcomeSummary(
        period = last,
        deloadSets = deloadSets,
        preDeloadSets = preSets,
        loadDropPercent = dropPct,
        comebackSessions = comebackDays.size
    )
}

/** Maps a stored `yyyy-MM-dd` day key to its week key (`weekKeyOf`), or null if malformed. */
fun weekKeyForDayKey(
    dayKey: String,
    firstDayOfWeek: Int = Calendar.getInstance().firstDayOfWeek
): String? = try {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dayKey)?.time?.let { weekKeyOf(it, firstDayOfWeek) }
} catch (_: Exception) {
    null
}

/**
 * Scales [weight] by [factor] and snaps to clean gym increments, strictly guaranteeing the result
 * is NEVER heavier than [weight] (even for tiny loads like 1 kg or 2.5 kg dumbbells).
 */
private fun scaleWeightNeverHigher(
    weight: Double,
    factor: Double,
    unitSystem: UnitSystem,
    perSide: Boolean,
    allowZero: Boolean
): Double {
    val raw = weight * factor
    val stdStep = (if (unitSystem == UnitSystem.IMPERIAL) 5.0 else 2.5) * (if (perSide) 2.0 else 1.0)
    val microStep = (if (unitSystem == UnitSystem.IMPERIAL) 1.0 else 0.5) * (if (perSide) 2.0 else 1.0)
    val step = if (raw < stdStep) microStep else stdStep
    val nearest = (raw / step).roundToInt() * step
    val bounded = if (nearest > weight) floor(raw / step) * step else nearest
    return if (allowZero) {
        bounded.coerceIn(0.0, weight)
    } else {
        val minVal = minOf(step, weight)
        bounded.coerceIn(minVal, weight)
    }
}

/**
 * Single source of truth for prefilling a new set across RecordSetSheet, ExerciseDetailScreen,
 * WorkoutScreen, and Lock-Screen quick logging.
 *
 * - If the user already logged a set today, preserves their chosen load/reps (still sanitized for
 *   deload when a deload is active).
 * - During an active deload (when [applyDeloadScaling] is true), scales from the **top working set**
 *   of the latest non-deload session — the exact same baseline [suggestNextSet] uses — so screen,
 *   coach, and lock-screen notification always agree.
 * - If an exercise only has deload-period sets (e.g. added mid-deload with no normal history),
 *   keeps the user's latest chosen load instead of re-deloading it day after day.
 * - On a `MATCH_LAST` or `RAMP_BACK` return session right after a deload, prefills the return target.
 */
fun resolveInitialSetEntry(
    history: List<LoggedSet>,
    unitSystem: UnitSystem,
    todayKey: String,
    isDeloadActive: Boolean,
    applyDeloadScaling: Boolean,
    deloadStyle: DeloadStyle,
    deloadLoadPercent: Int,
    deloadPeriods: List<DeloadPeriod> = emptyList(),
    legacyDeloadWeeks: Set<String> = emptySet(),
    suggestion: SetSuggestion? = null
): SetEntry {
    // Only working sets logged today override the target — logging a warm-up (e.g. 40 kg) must
    // never replace the working target (e.g. 60 kg deload or 100 kg normal). Also, if a deload
    // ended early today, ignore earlier deload-stamped sets from this morning.
    val todayWorkingSet = history
        .filter {
            it.dateKey == todayKey &&
                it.setType != SetType.WARMUP &&
                (isDeloadActive || !it.isDeloadSet(deloadPeriods, legacyDeloadWeeks))
        }
        .maxByOrNull { it.timestampMillis }
    if (todayWorkingSet != null) {
        val next = todayWorkingSet.nextEntry(unitSystem)
        return if (isDeloadActive) sanitizeForDeload(next, deloadStyle) else next
    }

    val nonDeloadWorking = history.filter {
        it.setType != SetType.WARMUP && !it.isDeloadSet(deloadPeriods, legacyDeloadWeeks)
    }

    if (isDeloadActive) {
        if (applyDeloadScaling && nonDeloadWorking.isNotEmpty()) {
            // Use the exact same reference as suggestNextSet: top working set of the latest normal session
            val lastNormalSession = nonDeloadWorking.groupBy { it.dateKey }.maxByOrNull { it.key }?.value.orEmpty()
            val topNormal = lastNormalSession.maxWithOrNull(
                compareBy<LoggedSet> { it.plates?.toDouble() ?: it.weightKg }.thenBy { it.reps }
            )
            if (topNormal != null) {
                val baseEntry = topNormal.toEntry(unitSystem).copy(notes = "")
                return deloadEntry(baseEntry, deloadStyle, unitSystem, deloadLoadPercent)
            }
        }
        // No non-deload baseline (e.g. exercise first logged during deload) or scaling disabled:
        // preserve the user's latest logged working load instead of compounding deloads!
        val latestWorking = history.filter { it.setType != SetType.WARMUP }.maxByOrNull { it.timestampMillis }
            ?: history.maxByOrNull { it.timestampMillis }
        val raw = latestWorking?.nextEntry(unitSystem) ?: SetEntry()
        return sanitizeForDeload(raw, deloadStyle)
    }

    if (suggestion?.isReturnFromDeload == true &&
        (suggestion.returnMode == DeloadReturnMode.RAMP_BACK || suggestion.returnMode == DeloadReturnMode.MATCH_LAST)
    ) {
        return suggestion.next
    }

    val nonDeloadLatest = nonDeloadWorking.maxByOrNull { it.timestampMillis }
        ?: history.filter { !it.isDeloadSet(deloadPeriods, legacyDeloadWeeks) }.maxByOrNull { it.timestampMillis }
        ?: history.maxByOrNull { it.timestampMillis }
    return nonDeloadLatest?.nextEntry(unitSystem) ?: SetEntry()
}
