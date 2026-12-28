package com.FreeRave.shredzilla.models

import com.FreeRave.shredzilla.localization.catalogText

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList

import com.google.firebase.Timestamp // Import Firebase Timestamp

/**
 * One set as stored in Firestore under users/{uid}/dailyActivity/{dateKey}/recordedSets/{docId}.
 * [dateKey] ("yyyy-MM-dd") plus [docId] is everything needed to edit or delete it.
 */
data class LoggedSet(
    val docId: String,
    val dateKey: String,
    val exerciseId: String,
    val reps: Int,
    val weightKg: Double,
    val notes: String,
    val timestampMillis: Long,
    /** Set on weight-stack machines logged by plate count; [weightKg] is 0 then. */
    val plates: Int? = null,
    /** One leg / arm at a time; null for both sides together. */
    val side: Side? = null,
    /** Bodyweight exercise; [weightKg] is any weight added on top (0 for none). */
    val bodyweight: Boolean = false,
    val setType: SetType = SetType.NORMAL,
    val tempo: Tempo = Tempo(),
    /** Plate-loaded machine loaded on both sides; [weightKg] is the total of both. */
    val perSide: Boolean = false,
    /** Kilograms put on top of a maxed-out stack, on top of [plates]. */
    val stackAddedKg: Double = 0.0,
    /** A drop set's lighter rounds after the first, in [DropStep.load] kg (plates on a stack). */
    val drops: List<DropStep> = emptyList(),
    /** Rest-pause mini-sets after short pauses. Kept separate from [reps], volume and PRs. */
    val restPauses: List<RestPauseStep> = emptyList(),
    /** The last set of an exercise taken to failure. */
    val peak: Boolean = false,
    /** True when this set was logged during a deload, preserved even if that deload ends early. */
    val deload: Boolean = false
) {
    /** What the chart sums: kg for free weights, plates for stack machines, reps for bodyweight work. Warm-ups add nothing. */
    val volume: Double get() = when {
        setType == SetType.WARMUP -> 0.0
        bodyweight -> (reps + drops.sumOf { it.reps }).toDouble()
        else -> reps * (plates?.toDouble() ?: movedKg) + drops.sumOf { it.reps * if (plates != null) it.load else movedKgOf(it.load, perSide, side) }
    }

    /** Kilograms moved, for "Volume" labels; warm-ups don't count. */
    val volumeKg: Double get() = when {
        setType == SetType.WARMUP -> 0.0
        plates != null -> 0.0
        else -> reps * movedKg + drops.sumOf { it.reps * movedKgOf(it.load, perSide, side) }
    }

    /** Load one rep moves: one arm or leg on a per-side machine only moves its own side's plates. */
    private val movedKg: Double get() = movedKgOf(weightKg, perSide, side)
}

/**
 * One drop after a drop set's first round: the lighter load and the reps done with it. [load] is
 * a plate count when the set is logged in plates, otherwise a weight (the user's unit while typing,
 * kilograms once stored).
 */
data class DropStep(val load: Double, val reps: Int)

/**
 * One mini-set after a short rest-pause break: the pause duration in seconds and the extra reps
 * done with the same load. Never merged into the main set's reps so progression and PRs stay safe.
 */
data class RestPauseStep(val pauseSeconds: Int, val reps: Int)

/** What kind of set it was. Warm-ups are logged but left out of set counts, volume and records. */
enum class SetType(private val labelText: String, private val stored: String) {
    NORMAL("Normal", "normal"),
    WARMUP("Warm-up", "warmup"),
    REST_PAUSE("Rest-pause", "rest_pause"),
    DROP("Drop set", "drop"),
    FAILURE("To failure", "failure"),
    /** Down all the way, up halfway, down again, then all the way up: one rep. */
    ONE_AND_HALF("1½ reps", "one_and_half");

    val label: String get() =
        if (this == ONE_AND_HALF) com.FreeRave.shredzilla.localization.AppText.text(com.FreeRave.shredzilla.R.string.set_type_one_and_half)
        else catalogText(labelText)


    val storedValue: String get() = stored

    companion object {
        fun fromStored(value: String?): SetType = entries.find { it.stored == value } ?: NORMAL
    }
}

/** Seconds spent lowering the weight and holding at the squeeze; null when not tracked. */
data class Tempo(val eccentricSeconds: Int? = null, val pauseSeconds: Int? = null) {
    val isSet: Boolean get() = eccentricSeconds != null || pauseSeconds != null
}

/**
 * What the user enters for one set. [weight] is in the user's unit; weight-stack machines are
 * logged as a [plates] count instead, and [weight] is ignored then. For [bodyweight] work
 * [weight] is what's added on top, e.g. a plate held during back extensions.
 */
data class SetEntry(
    val reps: Int = 1,
    val weight: Double = 0.0,
    val plates: Int? = null,
    val notes: String = "",
    val side: Side? = null,
    val bodyweight: Boolean = false,
    val setType: SetType = SetType.NORMAL,
    val tempo: Tempo = Tempo(),
    /** Plate-loaded on both sides: [weight] is still the total, the sheet shows half of it per side. */
    val perSide: Boolean = false,
    /** Weight on top of a maxed-out stack, in the user's unit; only with [plates]. */
    val stackAdded: Double = 0.0,
    /** A drop set's lighter rounds; plates when [plates] is set, otherwise weight in the user's unit. */
    val drops: List<DropStep> = emptyList(),
    /** Rest-pause mini-sets kept separate from the main [reps]. */
    val restPauses: List<RestPauseStep> = emptyList(),
    /** Last set of the exercise, taken to failure. */
    val peak: Boolean = false,
    /** Marked true when logged during a deload so ending a deload early doesn't reclassify it as heavy. */
    val deload: Boolean = false
)

/** For exercises trained one leg or arm at a time. Stored as "left" / "right" on the set. */
enum class Side(private val labelText: String, private val stored: String) {
    LEFT("Left", "left"),
    RIGHT("Right", "right");

    val label: String get() = catalogText(labelText)


    val opposite: Side get() = if (this == LEFT) RIGHT else LEFT
    val storedValue: String get() = stored

    companion object {
        fun fromStored(value: String?): Side? = entries.find { it.stored == value }
    }
}

/**
 * Sets as the user counts them: a left and a right set together make one, so "3 sets" of a
 * single-leg exercise is three per leg.
 */
/** [weightKg] is the total of both sides for per-side sets, so a one-sided set moves half of it. */
fun movedKgOf(weightKg: Double, perSide: Boolean, side: Side?): Double = if (perSide && side != null) weightKg / 2 else weightKg

/**
 * Set numbers in the order the sets were logged, counted the same way as [workingSetCount]:
 * a left and a right set share a number (1, 1, 2, 2), sets done with both sides continue from
 * there, and warm-ups get 0.
 */
fun <T> setNumbers(sets: List<T>, side: (T) -> Side?, isWarmup: (T) -> Boolean): List<Int> {
    var both = 0
    var left = 0
    var right = 0
    return sets.map { set ->
        if (isWarmup(set)) return@map 0
        when (side(set)) {
            null -> { both++; both + maxOf(left, right) }
            Side.LEFT -> { left++; both + left }
            Side.RIGHT -> { right++; both + right }
        }
    }
}

/**
 * Sets finished toward a target: a one-sided set only counts once both sides are logged, so
 * Left, Right, Left is one finished set plus a half, not two.
 */
fun List<LoggedSet>.completedSetCount(): Int {
    val working = filter { it.setType != SetType.WARMUP }
    return working.count { it.side == null } + minOf(working.count { it.side == Side.LEFT }, working.count { it.side == Side.RIGHT })
}

fun List<LoggedSet>.workingSetCount(): Int {
    val working = filter { it.setType != SetType.WARMUP }
    return working.count { it.side == null } + maxOf(working.count { it.side == Side.LEFT }, working.count { it.side == Side.RIGHT })
}

// Data class for an exercise item
data class ExerciseItem(
    val id: String,
    val name: String,
    val description: String,
    val videoUrl: String?, // Nullable if not all exercises have videos
    val targetMuscles: List<String>,
    val equipmentNeeded: List<String>,
    val difficulty: String, // e.g., "Beginner", "Intermediate", "Advanced"
    var isSelected: Boolean = false // isSelected might be more of a UI concern for selection screens
)

// List of initial exercises - this can be the master list
val initialGlobalExerciseList: SnapshotStateList<ExerciseItem> = mutableStateListOf(
    ExerciseItem(
        id = "bench_press",
        name = "Bench Press",
        description = "A compound exercise that targets the pectoralis major, anterior deltoids, and triceps. Lie on a bench with feet flat on the floor. Grip the barbell slightly wider than shoulder-width. Lower the bar to your mid-chest and press it back up.",
        videoUrl = "https://cdnl.iconscout.com/lottie/premium/thumb/man-doing-barbell-bench-press-exercise-for-chest-animation-download-in-lottie-json-gif-static-svg-file-formats--front-men-workout-male-gym-exercises-pack-fitness-animations-8971869.mp4", // Example video URL
        targetMuscles = listOf("Chest", "Shoulders", "Triceps"),
        equipmentNeeded = listOf("Barbell", "Bench"),
        difficulty = "Intermediate"
    ),
    ExerciseItem(
        id = "squat",
        name = "Squat",
        description = "A compound exercise that primarily targets the quadriceps, hamstrings, and glutes. Stand with feet shoulder-width apart, barbell resting on your upper back. Lower your hips as if sitting in a chair, keeping your back straight and chest up. Go as low as comfortable and return to the starting position.",
        videoUrl = "https://www.youtube.com/watch?v=ultWZbUMPL8", // Example video URL
        targetMuscles = listOf("Quadriceps", "Hamstrings", "Glutes", "Core"),
        equipmentNeeded = listOf("Barbell", "Squat Rack (optional)"),
        difficulty = "Intermediate"
    ),
    ExerciseItem(
        id = "deadlift",
        name = "Deadlift",
        description = "A compound exercise that works multiple muscle groups, including the back, legs, and core. Stand with mid-foot under the barbell. Bend at the hips and knees to grip the bar, keeping your back straight. Lift the bar by extending your hips and knees, keeping the bar close to your body.",
        videoUrl = "https://www.youtube.com/watch?v=ytGaGIn3SjE", // Example video URL
        targetMuscles = listOf("Back", "Hamstrings", "Glutes", "Traps", "Forearms"),
        equipmentNeeded = listOf("Barbell"),
        difficulty = "Advanced"
    ),
    ExerciseItem(
        id = "pull_up",
        name = "Pull-Up",
        description = "An upper-body compound exercise that targets the latissimus dorsi, biceps, and forearms. Hang from a pull-up bar with an overhand grip, slightly wider than shoulder-width. Pull your body up until your chin is over the bar. Lower yourself slowly.",
        videoUrl = "https://www.youtube.com/watch?v=eGo4IYlbE5g", // Example video URL
        targetMuscles = listOf("Lats", "Biceps", "Forearms", "Upper Back"),
        equipmentNeeded = listOf("Pull-up Bar"),
        difficulty = "Intermediate"
    ),
    ExerciseItem(
        id = "push_up",
        name = "Push-Up",
        description = "A bodyweight exercise that targets the chest, shoulders, and triceps. Start in a plank position with hands shoulder-width apart. Lower your body until your chest nearly touches the floor, then push back up.",
        videoUrl = "https://www.youtube.com/watch?v=IODxDxX7oi4", // Example video URL
        targetMuscles = listOf("Chest", "Shoulders", "Triceps", "Core"),
        equipmentNeeded = listOf("None"),
        difficulty = "Beginner"
    )
// Add more exercises here if the app supports a larger predefined list
)

// Data class for a user's exercise list
data class UserExerciseList(
    val id: String,
    val name: String,
    val exerciseIds: List<String>,
    val lastPerformed: Timestamp? = null,
    /** Suggested sets per exercise when the list came from a program; null for hand-made lists. */
    val targetSetsMin: Int? = null,
    val targetSetsMax: Int? = null
)

// Data class for a recorded set
data class RecordedSet(
    val exerciseName: String,
    val setNumber: Int,
    val reps: Int,
    val weight: Float,
    val notes: String? = null,
    val timestamp: Timestamp = Timestamp.now(),
    val exerciseId: String,
    val firestoreDocId: String? = null,
    val plates: Int? = null,
    val side: Side? = null,
    val bodyweight: Boolean = false,
    val setType: SetType = SetType.NORMAL,
    val tempo: Tempo = Tempo(),
    val perSide: Boolean = false,
    val stackAddedKg: Double = 0.0,
    val drops: List<DropStep> = emptyList(),
    val restPauses: List<RestPauseStep> = emptyList(),
    val peak: Boolean = false,
    val deload: Boolean = false
)

/**
 * Firestore document id / analytics key for an exercise name, e.g. "Bench Press" -> "bench_press".
 * "/" would split the document path, and ".", ".." and "__x__" are reserved, so none of them may
 * stay in an id. Names without those keep the id they always had.
 * functions/community.js makes the same ids: change both together.
 */
fun exerciseIdOf(name: String): String =
    name.lowercase().replace(" ", "_").replace("/", "_").let { id ->
        if (id == "." || id == ".." || (id.startsWith("__") && id.endsWith("__"))) "x$id" else id
    }

// Data class for exercise display information
data class ExerciseDisplayInfo(
    val id: String,
    val name: String,
    val lastPerformed: String? = null,
    val lastPerformedMillis: Long? = null, // for sorting; lastPerformed is the human label
    val recordedSets: List<RecordedSet> = emptyList()
)
