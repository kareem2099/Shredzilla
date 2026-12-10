package com.FreeRave.shredzilla.screens.workout

import com.FreeRave.shredzilla.localization.workoutListText

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.catalogText

import com.FreeRave.shredzilla.pro.LocalProAccess
import com.FreeRave.shredzilla.pro.ProLockedCard
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.composables.RestTimerBar
import com.FreeRave.shredzilla.models.ExerciseDisplayInfo
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.models.SetEntry
import com.FreeRave.shredzilla.models.WorkoutExerciseSummary
import com.FreeRave.shredzilla.models.WorkoutLog
import com.FreeRave.shredzilla.models.WorkoutPr
import com.FreeRave.shredzilla.models.setLoad
import com.FreeRave.shredzilla.models.SetType
import com.FreeRave.shredzilla.utils.changeSinceLast
import com.FreeRave.shredzilla.utils.sidePrefix
import java.text.SimpleDateFormat
import java.util.Locale
import com.FreeRave.shredzilla.models.workingSetCount
import com.FreeRave.shredzilla.models.completedSetCount
import com.FreeRave.shredzilla.models.setNumbers
import com.FreeRave.shredzilla.workout.WorkoutSession
import com.FreeRave.shredzilla.screens.history.WorkoutLogContent
import com.FreeRave.shredzilla.models.setsRangeLabel
import com.FreeRave.shredzilla.screens.exercises.composables.ExercisePickerSheet
import com.FreeRave.shredzilla.screens.exercises.composables.RecordSetSheet
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassChip
import com.FreeRave.shredzilla.ui.glass.GlassDialog
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassIconBadge
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.glass.GlassTopBar
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.utils.SetPrefill
import com.FreeRave.shredzilla.utils.formatEntry
import com.FreeRave.shredzilla.utils.formatDuration
import com.FreeRave.shredzilla.utils.formatLoad
import com.FreeRave.shredzilla.utils.personalRecordIds
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.IconButton
import com.FreeRave.shredzilla.utils.DeloadStyle
import com.FreeRave.shredzilla.utils.lastNonDeloadSession
import com.FreeRave.shredzilla.utils.setDetailsLabel
import com.FreeRave.shredzilla.utils.toEntry
import kotlinx.coroutines.delay

/** The session as it's saved and shown in history; PRs use the trophy rule from the exercise page. */
internal fun buildWorkoutLog(
    listName: String,
    startedAt: Long,
    finishedAt: Long,
    exercises: List<ExerciseDisplayInfo>,
    sessionSets: Map<String, List<LoggedSet>>,
    recordIds: Set<String>
): WorkoutLog {
    val allSets = sessionSets.values.flatten()
    return WorkoutLog(
        listName = listName,
        startedAtMillis = startedAt,
        durationMillis = finishedAt - startedAt,
        setCount = sessionSets.values.sumOf { it.workingSetCount() },
        volumeKg = allSets.sumOf { it.volumeKg },
        exercises = exercises.map { exercise ->
            val sets = sessionSets[exercise.id].orEmpty()
            val best = sets.maxWithOrNull(compareBy<LoggedSet> { it.plates?.toDouble() ?: it.weightKg }.thenBy { it.reps })
            WorkoutExerciseSummary(exercise.id, exercise.name, sets.workingSetCount(), best?.setLoad)
        },
        records = exercises.flatMap { exercise ->
            sessionSets[exercise.id].orEmpty().filter { it.docId in recordIds }.map { WorkoutPr(exercise.name, it.setLoad) }
        }
    )
}

/**
 * Guided session through one list: the current exercise with this session's sets, a progression
 * hint, one big button that logs a set (starting the rest timer) and moves on once the target is
 * met, then a summary. The session is every set logged since it started.
 *
 * Two neighbouring exercises can be linked as a superset: a set of the first jumps straight to the
 * second without rest, and a set of the second starts the rest and goes back to the first.
 */
@Composable
fun WorkoutScreen(
    /** The running workout; it outlives this screen so the notification can keep logging. */
    session: WorkoutSession,
    history: Map<String, List<LoggedSet>>,
    unitSystem: UnitSystem,
    isTimerRunning: Boolean,
    timerRemainingSeconds: Int,
    timerTotalSeconds: Int,
    onCloseTimer: () -> Unit,
    prefillFor: (exerciseName: String) -> SetPrefill,
    /** Logs a set for the current exercise; the session handles supersets and the rest. */
    onRecordSet: (entry: SetEntry) -> Unit,
    /** Saves the workout; the screen then shows the summary. */
    onFinishWorkout: () -> Unit,
    onLeave: () -> Unit,
    /** Every exercise name in the library, to add or swap one in mid-workout. */
    exerciseLibrary: List<String> = emptyList(),
    onAddExercise: (name: String, alsoInList: Boolean) -> Unit = { _, _ -> },
    /** [keepCurrent]: the current exercise has sets in this workout, so the new one goes after it. */
    onSwapExercise: (name: String, keepCurrent: Boolean, alsoInList: Boolean) -> Unit = { _, _, _ -> },
    onRemoveExercise: (index: Int) -> Unit = {},
    onUpdateSet: (set: LoggedSet, entry: SetEntry) -> Unit = { _, _ -> },
    onDeleteSet: (set: LoggedSet) -> Unit = {},
    onLogWarmUp: ((exerciseName: String, entry: SetEntry) -> Unit)? = null,
    isDeloadWeek: Boolean = false,
    deloadStyle: DeloadStyle = DeloadStyle.CLASSIC,
    deloadLoadPercent: Int = deloadStyle.loadPercent,
    deloadWeeks: Set<String> = emptySet(),
    deloadPeriods: List<com.FreeRave.shredzilla.utils.DeloadPeriod> = emptyList()
) {
    val listName = session.listName
    val exercises = session.exercises
    val pro = LocalProAccess.current
    val effectiveStyle = if (pro.isPro) deloadStyle else DeloadStyle.CLASSIC
    val startedAt = session.startedAt
    val finishedAt = session.finishedAt
    var isSheetOpen by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var editingSet by remember { mutableStateOf<LoggedSet?>(null) }
    var picker by remember { mutableStateOf<ExercisePick?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }
    // Moving on from an exercise first asks about a peak set; the move waits until that's answered
    var peakQuestions by remember { mutableStateOf<List<Pair<String, LoggedSet>>>(emptyList()) }
    var afterPeak by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun partnerOf(index: Int): Int? = session.partnerOf(index)

    val sessionSets = remember(history, exercises) { session.sessionSets(history) }
    val recordIds = remember(history, exercises) { exercises.flatMap { personalRecordIds(history[it.id].orEmpty()) }.toSet() }
    val totalSessionSets = sessionSets.values.sumOf { it.workingSetCount() }

    /** Runs [action] once any peak question about the current block is answered (skipped during deload weeks). */
    fun afterPeakCheck(action: () -> Unit) {
        if (isDeloadWeek) {
            action()
            return
        }
        val block = listOfNotNull(session.current, partnerOf(session.currentIndex)?.let(exercises::getOrNull))
        val questions = block.mapNotNull { exercise -> peakCandidate(sessionSets[exercise.id].orEmpty())?.let { exercise.name to it } }
        if (questions.isEmpty()) action() else {
            peakQuestions = questions
            afterPeak = action
        }
    }

    fun requestFinish() {
        when {
            finishedAt > 0 || totalSessionSets == 0 -> onLeave() // nothing logged: just leave
            else -> afterPeakCheck { confirmFinish = true }
        }
    }
    BackHandler(onBack = ::requestFinish)

    val exercise = exercises.getOrNull(session.currentIndex.coerceIn(0, (exercises.size - 1).coerceAtLeast(0)))
    if (finishedAt > 0 || exercise == null) {
        val log = buildWorkoutLog(listName, startedAt, finishedAt.takeIf { it > 0 } ?: startedAt, exercises, sessionSets, recordIds)
        WorkoutSummary(log, unitSystem, onDone = onLeave)
        return
    }

    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(1000)
            value = System.currentTimeMillis()
        }
    }
    val doneSets = sessionSets[exercise.id].orEmpty()
    // The latest non-deload earlier session of this exercise, warm-ups left out, to beat set by set
    val lastSession = remember(history, exercise.id, deloadWeeks, deloadPeriods) {
        lastNonDeloadSession(history[exercise.id].orEmpty(), startedAt, deloadWeeks, deloadPeriods)
    }
    val partner = partnerOf(session.currentIndex)?.let(exercises::getOrNull)
    // A superset moves on as one block
    val blockEnd = maxOf(session.currentIndex, partnerOf(session.currentIndex) ?: session.currentIndex)
    val isLast = blockEnd >= exercises.lastIndex
    val nextExercise = exercises.getOrNull(blockEnd + 1)
    // Toward the target a left/right set only counts once both sides are in, so the last right side isn't skipped
    val targetSets = session.targetSetsFor(exercise.id)
    val doneCount = doneSets.completedSetCount()
    val targetMet = session.targetMet(sessionSets)
    val canLinkNext = partner == null && session.currentIndex < exercises.lastIndex && partnerOf(session.currentIndex + 1) == null
    val prefill = prefillFor(exercise.name)

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = workoutListText(listName),
            eyebrow = AppText.text(R.string.text_workout_value, formatDuration(now - startedAt)),
            onBack = ::requestFinish,
            actions = { GlassFilterChip(text = AppText.text(R.string.text_finish), selected = true, onClick = ::requestFinish) }
        )
        if (isTimerRunning) {
            RestTimerBar(remainingSeconds = timerRemainingSeconds, totalSeconds = timerTotalSeconds, onClose = onCloseTimer)
        }
        ExerciseStrip(
            exercises = exercises,
            currentIndex = session.currentIndex,
            setsDone = { sessionSets[it].orEmpty().completedSetCount() },
            isInSuperset = { partnerOf(it) != null },
            onSelect = { session.currentIndex = it },
            onAdd = { picker = ExercisePick.ADD }
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            if (isDeloadWeek) {
                val palette = MaterialTheme.glass
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.SelfImprovement, contentDescription = null, tint = palette.accent)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                AppText.text(R.string.deload_workout_banner_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.content
                            )
                            Text(
                                if (pro.isPro) {
                                    AppText.text(R.string.deload_workout_banner_sub, deloadLoadPercent)
                                } else {
                                    AppText.text(R.string.deload_workout_banner_free)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.contentMuted
                            )
                        }
                    }
                }
            }
            if (isDeloadWeek && targetMet) {
                Text(AppText.text(R.string.deload_finished_target), color = MaterialTheme.glass.accent,
                    style = MaterialTheme.typography.bodyMedium)
            }
            CurrentExerciseCard(
                position = AppText.text(R.string.text_exercise_value_of_value, session.currentIndex + 1, exercises.size),
                name = exercise.name,
                targetSets = targetSets,
                doneSets = doneSets,
                recordIds = recordIds,
                suggestion = prefill.suggestion?.let {
                    when {
                        it.isDeload -> AppText.text(R.string.deload_coach_try, formatEntry(it.next, unitSystem)) +
                            " · " +
                            AppText.text(R.string.deload_coach_based_on, it.deloadLoadPercent ?: deloadLoadPercent, formatEntry(it.basedOn, unitSystem))
                        it.isReturnFromDeload -> AppText.text(R.string.deload_return_coach_try, formatEntry(it.next, unitSystem))
                        else -> AppText.text(R.string.text_try_value_last_session_value, formatEntry(it.next, unitSystem), formatEntry(it.basedOn, unitSystem))
                    }
                },
                unitSystem = unitSystem,
                lastSession = lastSession,
                onEditSet = { editingSet = it },
                onSwap = { picker = ExercisePick.SWAP },
                // An exercise with sets in this workout stays, so its sets stay in the summary
                onRemove = { confirmRemove = true }.takeIf { doneSets.isEmpty() && exercises.size > 1 },
                isDeloadWeek = isDeloadWeek,
                superset = {
                    when {
                        partner != null -> GlassFilterChip(
                            text = AppText.text(R.string.text_superset_with_value, catalogText(partner.name)),
                            selected = true,
                            onClick = { session.supersetStarts = session.supersetStarts - minOf(session.currentIndex, partnerOf(session.currentIndex)!!) }
                        )
                        canLinkNext -> GlassFilterChip(
                            text = AppText.text(R.string.text_superset_with_value_842, catalogText(exercises[session.currentIndex + 1].name)),
                            selected = false,
                            onClick = { session.supersetStarts = session.supersetStarts + session.currentIndex }
                        )
                    }
                }
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Once the target is met the main button moves on; logging more stays one tap away
            when {
                targetMet && isLast -> GlassPrimaryButton(text = AppText.text(R.string.text_finish_workout), onClick = ::requestFinish)
                targetMet -> GlassPrimaryButton(text = AppText.text(R.string.text_next_value, catalogText(nextExercise?.name)), onClick = { afterPeakCheck { session.currentIndex = blockEnd + 1 } })
                else -> GlassPrimaryButton(
                    // Mid-pair on a one-sided exercise, the next tap is the other side of the same set
                    text = prefill.initial.side?.let { AppText.text(R.string.text_log_value_side, it.label.lowercase()) } ?: AppText.text(R.string.text_log_set_value, doneCount + 1),
                    onClick = { isSheetOpen = true }
                )
            }
            val secondary: Pair<String, () -> Unit>? = when {
                targetMet -> AppText.text(R.string.text_log_another_set) to { isSheetOpen = true }
                !isLast -> AppText.text(R.string.text_skip_to_value, catalogText(nextExercise?.name)) to { afterPeakCheck { session.currentIndex = blockEnd + 1 } }
                totalSessionSets > 0 -> AppText.text(R.string.text_finish_workout) to ::requestFinish
                else -> null
            }
            secondary?.let { (text, action) ->
                TextButton(onClick = action) { Text(text, color = MaterialTheme.glass.contentMuted) }
            }
        }
    }

    RecordSetSheet(
        exerciseName = exercise.name.takeIf { isSheetOpen },
        unitSystem = unitSystem,
        initial = prefill.initial,
        suggestion = prefill.suggestion,
        onRecordSet = { _, entry -> onRecordSet(entry) },
        onLogWarmUp = onLogWarmUp,
        onDismiss = { isSheetOpen = false }
    )

    editingSet?.let { set ->
        RecordSetSheet(
            exerciseName = exercises.find { it.id == set.exerciseId }?.name ?: exercise.name,
            unitSystem = unitSystem,
            initial = set.toEntry(unitSystem),
            isEditing = true,
            isDeloadSet = isDeloadWeek || set.deload,
            onRecordSet = { _, entry -> onUpdateSet(set, entry) },
            onDelete = { onDeleteSet(set) },
            onDismiss = { editingSet = null }
        )
    }

    picker?.let { pick ->
        ExercisePickerSheet(
            title = if (pick == ExercisePick.SWAP) AppText.text(R.string.workout_swap_title, catalogText(exercise.name)) else AppText.text(R.string.workout_add_title),
            myExercises = exerciseLibrary,
            alreadyIn = exercises.map { it.id }.toSet(),
            alreadyInLabel = AppText.text(R.string.workout_in_this_workout),
            alsoInListOption = true,
            onPick = { name, alsoInList ->
                if (pick == ExercisePick.SWAP) onSwapExercise(name, doneSets.isNotEmpty(), alsoInList) else onAddExercise(name, alsoInList)
            },
            onDismiss = { picker = null }
        )
    }

    if (confirmRemove) {
        GlassDialog(
            title = AppText.text(R.string.workout_remove_title, catalogText(exercise.name)),
            message = AppText.text(R.string.workout_remove_message),
            confirmText = AppText.text(R.string.workout_remove),
            onConfirm = {
                confirmRemove = false
                onRemoveExercise(session.currentIndex)
            },
            onDismiss = { confirmRemove = false }
        )
    }

    peakQuestions.firstOrNull()?.let { (name, set) ->
        fun answered() {
            peakQuestions = peakQuestions.drop(1)
            if (peakQuestions.isEmpty()) {
                afterPeak?.invoke()
                afterPeak = null
            }
        }
        GlassDialog(
            title = AppText.text(R.string.peak_question_title),
            message = AppText.text(R.string.peak_question_message, catalogText(name), formatLoad(set.setLoad, unitSystem)),
            confirmText = AppText.text(R.string.peak_question_yes),
            dismissText = AppText.text(R.string.peak_question_no),
            onConfirm = {
                onUpdateSet(set, set.toEntry(unitSystem).copy(peak = true))
                answered()
            },
            onDismiss = ::answered
        )
    }

    if (confirmFinish) {
        GlassDialog(
            title = AppText.text(R.string.text_finish_workout_849),
            message = AppText.text(R.string.logged_sets_time, AppText.quantity(R.plurals.count_sets, totalSessionSets), formatDuration(now - startedAt)),
            confirmText = AppText.text(R.string.text_finish),
            dismissText = AppText.text(R.string.text_keep_going),
            icon = rememberVectorPainter(Icons.Filled.EmojiEvents),
            onConfirm = {
                confirmFinish = false
                onFinishWorkout()
            },
            onDismiss = { confirmFinish = false }
        )
    }
}

@Composable
private fun ExerciseStrip(
    exercises: List<ExerciseDisplayInfo>,
    currentIndex: Int,
    setsDone: (exerciseId: String) -> Int,
    isInSuperset: (index: Int) -> Boolean,
    onSelect: (Int) -> Unit,
    onAdd: () -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex) { listState.animateScrollToItem(currentIndex) }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(exercises, key = { _, it -> it.id }) { index, exercise ->
            val done = setsDone(exercise.id)
            val name = if (isInSuperset(index)) "⇄ ${catalogText(exercise.name)}" else catalogText(exercise.name)
            GlassFilterChip(
                text = if (done > 0) "$name · $done" else name,
                selected = index == currentIndex,
                onClick = { onSelect(index) }
            )
        }
        item(key = "add") {
            GlassFilterChip(text = "+ " + AppText.text(R.string.workout_add_exercise), selected = false, onClick = onAdd)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CurrentExerciseCard(
    position: String,
    name: String,
    targetSets: IntRange?,
    doneSets: List<LoggedSet>,
    recordIds: Set<String>,
    suggestion: String?,
    unitSystem: UnitSystem,
    lastSession: List<LoggedSet>,
    onEditSet: (LoggedSet) -> Unit,
    onSwap: () -> Unit,
    onRemove: (() -> Unit)?,
    isDeloadWeek: Boolean = false,
    superset: @Composable () -> Unit
) {
    val palette = MaterialTheme.glass
    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(position, style = MaterialTheme.typography.labelLarge, color = palette.contentMuted)
                Text(catalogText(name), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = palette.content)
            }
            IconButton(onClick = onSwap) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = AppText.text(R.string.workout_swap), tint = palette.contentMuted)
            }
            onRemove?.let { remove ->
                IconButton(onClick = remove) {
                    Icon(Icons.Filled.RemoveCircleOutline, contentDescription = AppText.text(R.string.workout_remove), tint = palette.contentMuted)
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (targetSets != null) {
                GlassChip(text = AppText.text(R.string.text_target_value, setsRangeLabel(targetSets.first, targetSets.last)), highlighted = doneSets.completedSetCount() >= targetSets.first)
            }
            GlassChip(text = AppText.text(R.string.text_value_done, doneSets.completedSetCount()))
        }
        superset()
        val isPro = LocalProAccess.current.isPro
        if (!isPro && (suggestion != null || lastSession.isNotEmpty())) {
            ProLockedCard(title = AppText.text(R.string.text_coach_last_time), description = AppText.text(R.string.text_your_suggested_next_set_last_session_s_sets_and_2_reps_on_every_s))
        }
        if (isPro && suggestion != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.TipsAndUpdates, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                Text(suggestion, style = MaterialTheme.typography.bodyMedium, color = palette.content)
            }
        }
        if (isPro && lastSession.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    AppText.text(R.string.text_last_time_value, lastSessionLabel(lastSession.first().dateKey)),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.contentMuted
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    lastSession.forEach { set -> GlassChip(text = sidePrefix(set.side) + formatLoad(set.setLoad, unitSystem)) }
                }
            }
        }
        if (doneSets.isEmpty()) {
            Text(AppText.text(R.string.text_no_sets_yet_log_your_first_one_when_you_re_ready), style = MaterialTheme.typography.bodyMedium, color = palette.contentMuted)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val numbers = setNumbers(doneSets, { it.side }, { it.setType == SetType.WARMUP })
                Text(AppText.text(R.string.workout_tap_set_to_edit), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
                doneSets.forEachIndexed { index, set ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onEditSet(set) }) {
                        // A left/right pair shares its number (Set 1 · Left, Set 1 · Right); warm-ups aren't numbered.
                        // The comparison is with the same side's matching set from last time.
                        val isWarmup = set.setType == SetType.WARMUP
                        val sideIndex = doneSets.take(index + 1).count { it.side == set.side && it.setType != SetType.WARMUP }
                        val previous = if (isWarmup) null else lastSession.filter { it.side == set.side }.getOrNull(sideIndex - 1)
                        Text(
                            (if (isWarmup) AppText.text(R.string.text_warm_up) else AppText.text(R.string.text_set_value, numbers[index])) + set.side?.let { " · ${it.label}" }.orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.contentMuted,
                            modifier = Modifier.weight(0.4f)
                        )
                        Text(
                            formatLoad(set.setLoad, unitSystem),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.content,
                            modifier = Modifier.weight(0.6f)
                        )
                        changeSinceLast(set, previous, unitSystem)?.takeIf { isPro && !isDeloadWeek }?.let { change ->
                            Text(
                                change,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (change.startsWith("+")) palette.accent else palette.contentMuted,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                        if (set.peak) {
                            Text("🔥", modifier = Modifier.padding(horizontal = 2.dp))
                        }
                        if (set.docId in recordIds) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = AppText.text(R.string.text_personal_record), tint = palette.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                    setDetailsLabel(set.setType, set.tempo, set.drops, set.plates != null, unitSystem, set.peak, set.restPauses)?.let { details ->
                        Text(details, style = MaterialTheme.typography.labelMedium, color = palette.accent)
                    }
                }
            }
        }
    }
}

private fun lastSessionLabel(dateKey: String): String {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: return dateKey
    return SimpleDateFormat("EEE, MMM d", AppText.locale).format(date)
}

@Composable
private fun WorkoutSummary(log: WorkoutLog, unitSystem: UnitSystem, onDone: () -> Unit) {
    val palette = MaterialTheme.glass
    BackHandler(onBack = onDone)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        GlassIconBadge(painter = rememberVectorPainter(Icons.Filled.EmojiEvents), size = 72.dp)
        Text(AppText.text(R.string.text_nice_work), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = palette.content)
        WorkoutLogContent(log = log, unitSystem = unitSystem, onDone = onDone)
    }
}

private enum class ExercisePick { ADD, SWAP }

/**
 * The last working set, when it's the one a peak question is about: at least two sets on the
 * same side, the last with fewer reps than the one before it, and not marked yet.
 */
internal fun peakCandidate(sets: List<LoggedSet>): LoggedSet? {
    val last = sets.lastOrNull { it.setType != SetType.WARMUP } ?: return null
    val sameSide = sets.filter { it.setType != SetType.WARMUP && it.side == last.side }
    val previous = sameSide.getOrNull(sameSide.size - 2) ?: return null
    return last.takeIf { !it.peak && it.reps < previous.reps }
}
