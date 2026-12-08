package com.FreeRave.shredzilla.workout

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.FreeRave.shredzilla.models.ExerciseDisplayInfo
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.models.completedSetCount
import java.util.concurrent.TimeUnit

/**
 * A guided workout through one list. It lives outside the screen so the notification can log sets
 * while the phone is locked; the sets themselves are simply everything logged since [startedAt].
 */
class WorkoutSession(
    val listId: String,
    listName: String,
    /** History timestamps are whole seconds, so the session starts on a whole second too. */
    val startedAt: Long,
) {
    var listName by mutableStateOf(listName)
    var exercises by mutableStateOf<List<ExerciseDisplayInfo>>(emptyList())
    /**
     * This workout's own exercise ids once one was added, swapped or removed mid-workout; null
     * while it simply follows the list. The list itself only changes when the user asks for that.
     */
    var exerciseIds by mutableStateOf<List<String>?>(null)
    /** Suggested sets per exercise (from a program), or null for hand-made lists. */
    var targetSets by mutableStateOf<IntRange?>(null)
    /** Per-exercise inferred set targets (used during deloads for hand-made lists without saved targetSets). */
    var exerciseTargetSets by mutableStateOf<Map<String, IntRange>>(emptyMap())
    var currentIndex by mutableIntStateOf(0)
    /** Index of each superset's first exercise; it's paired with the one right after it. */
    var supersetStarts by mutableStateOf(emptyList<Int>())
    var finishedAt by mutableLongStateOf(0L)
    /** Reps added or taken away from the notification before logging the next set. */
    var repsAdjust by mutableIntStateOf(0)

    val isFinished: Boolean get() = finishedAt > 0

    fun partnerOf(index: Int): Int? = when {
        index in supersetStarts -> index + 1
        index - 1 in supersetStarts -> index - 1
        else -> null
    }

    val current: ExerciseDisplayInfo? get() = exercises.getOrNull(currentIndex.coerceIn(0, (exercises.size - 1).coerceAtLeast(0)))
    /** A superset moves on as one block. */
    val blockEnd: Int get() = maxOf(currentIndex, partnerOf(currentIndex) ?: currentIndex)
    val isLastBlock: Boolean get() = blockEnd >= exercises.lastIndex
    val nextExercise: ExerciseDisplayInfo? get() = exercises.getOrNull(blockEnd + 1)

    fun sessionSets(history: Map<String, List<LoggedSet>>): Map<String, List<LoggedSet>> =
        exercises.associate { exercise ->
            exercise.id to history[exercise.id].orEmpty().filter { it.timestampMillis >= startedAt }.sortedBy { it.timestampMillis }
        }

    /** Effective target set range for [exerciseId]: explicit list target first, then per-exercise inferred target. */
    fun targetSetsFor(exerciseId: String): IntRange? = targetSets ?: exerciseTargetSets[exerciseId]

    /** The target is met for the whole block (both halves of a superset); a left/right set counts once both sides are in. */
    fun targetMet(sessionSets: Map<String, List<LoggedSet>>): Boolean {
        val exercise = current ?: return false
        val target = targetSetsFor(exercise.id) ?: return false
        val partner = partnerOf(currentIndex)?.let(exercises::getOrNull)
        val partnerTarget = partner?.let { targetSetsFor(it.id) }
        return sessionSets[exercise.id].orEmpty().completedSetCount() >= target.first &&
            (partner == null || (partnerTarget != null && sessionSets[partner.id].orEmpty().completedSetCount() >= partnerTarget.first))
    }

    private val currentIds: List<String> get() = exerciseIds ?: exercises.map { it.id }

    /** Adds [id] right after the current block and moves to it; an exercise already in the workout is just opened. */
    fun addExercise(id: String) {
        val ids = currentIds
        ids.indexOf(id).takeIf { it >= 0 }?.let { existing ->
            currentIndex = existing
            return
        }
        val at = (blockEnd + 1).coerceAtMost(ids.size)
        exerciseIds = ids.toMutableList().apply { add(at, id) }
        supersetStarts = supersetStarts.map { if (it >= at) it + 1 else it }
        currentIndex = at
        repsAdjust = 0
    }

    /**
     * Puts [id] in place of the current exercise. With [keepCurrent] (sets already logged on it)
     * the current one stays and [id] is added after it instead, so those sets stay in the workout.
     */
    fun swapCurrent(id: String, keepCurrent: Boolean) {
        val ids = currentIds
        if (keepCurrent || id in ids || currentIndex !in ids.indices) return addExercise(id)
        exerciseIds = ids.toMutableList().apply { set(currentIndex, id) }
        repsAdjust = 0
    }

    /** Takes the exercise at [index] out of this workout; a superset it was part of is unlinked. */
    fun removeExercise(index: Int) {
        val ids = currentIds
        if (index !in ids.indices || ids.size <= 1) return
        exerciseIds = ids.toMutableList().apply { removeAt(index) }
        supersetStarts = supersetStarts.filter { it != index && it != index - 1 }.map { if (it > index) it - 1 else it }
        if (index < currentIndex) currentIndex-- else currentIndex = currentIndex.coerceAtMost(ids.size - 2)
        repsAdjust = 0
    }

    fun moveToNext() {
        if (!isLastBlock) {
            currentIndex = blockEnd + 1
            repsAdjust = 0
        }
    }

    companion object {
        fun startNow(listId: String, listName: String) = WorkoutSession(listId, listName, System.currentTimeMillis() / 1000 * 1000)
    }
}

/** Keeps the running session across process death, like the screen's saved state used to. */
class WorkoutSessionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("workout_session", Context.MODE_PRIVATE)

    fun save(session: WorkoutSession?) = prefs.edit {
        if (session == null) {
            clear()
            return@edit
        }
        putString("listId", session.listId)
        putString("listName", session.listName)
        putLong("startedAt", session.startedAt)
        putInt("currentIndex", session.currentIndex)
        putString("supersets", session.supersetStarts.joinToString(","))
        putLong("finishedAt", session.finishedAt)
        putString("exerciseIds", session.exerciseIds?.joinToString(","))
    }

    /** The saved session if it started within the last [MAX_AGE_HOURS] hours. */
    fun restore(): WorkoutSession? {
        val listId = prefs.getString("listId", null) ?: return null
        val startedAt = prefs.getLong("startedAt", 0L)
        if (System.currentTimeMillis() - startedAt > TimeUnit.HOURS.toMillis(MAX_AGE_HOURS)) {
            save(null)
            return null
        }
        return WorkoutSession(listId, prefs.getString("listName", null) ?: AppText.text(R.string.text_workout), startedAt).apply {
            currentIndex = prefs.getInt("currentIndex", 0)
            supersetStarts = prefs.getString("supersets", "").orEmpty().split(',').mapNotNull { it.toIntOrNull() }
            finishedAt = prefs.getLong("finishedAt", 0L)
            exerciseIds = prefs.getString("exerciseIds", null)?.split(',')?.filter { it.isNotEmpty() }?.takeIf { it.isNotEmpty() }
        }
    }

    private companion object {
        const val MAX_AGE_HOURS = 6L
    }
}
