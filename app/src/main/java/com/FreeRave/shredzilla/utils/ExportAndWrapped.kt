package com.FreeRave.shredzilla.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.models.SetType
import com.FreeRave.shredzilla.models.WorkoutLog
import com.FreeRave.shredzilla.models.workingSetCount
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Aggregated current-month training recap for the shareable Monthly Wrapped card. */
data class MonthlySummary(
    val monthLabel: String,
    val workouts: Int,
    val sets: Int,
    val volumeKg: Double,
    val topMuscle: String?,
    val prs: Int,
    val trainingMillis: Long
)

/** Computes the current calendar month's training recap from [history] and [workouts]. */
fun monthlySummary(
    history: Map<String, List<LoggedSet>>,
    workouts: List<WorkoutLog>,
    now: Long = System.currentTimeMillis(),
    locale: Locale = AppText.locale
): MonthlySummary {
    val startOfMonth = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val monthLabel = SimpleDateFormat("MMMM yyyy", locale).format(Date(now))
    val monthSets = history.values.flatten().filter { it.timestampMillis in startOfMonth..now }
    val monthWorkouts = workouts.filter { it.startedAtMillis in startOfMonth..now }

    val workingSets = monthSets.groupBy { it.exerciseId to it.dateKey }.values.sumOf { it.workingSetCount() }
    val trainingDays = monthSets.filter { it.setType != SetType.WARMUP }.map { it.dateKey }.distinct().size
    val workoutCount = maxOf(monthWorkouts.size, trainingDays)
    val volumeKg = monthSets.sumOf { it.volumeKg }

    val setsByMuscle = mutableMapOf<String, Int>()
    monthSets.groupBy { it.exerciseId }.forEach { (exerciseId, sets) ->
        val count = sets.groupBy { it.dateKey }.values.sumOf { it.workingSetCount() }
        if (count > 0) {
            val muscle = muscleOf(exerciseId)
            setsByMuscle[muscle] = (setsByMuscle[muscle] ?: 0) + count
        }
    }
    val topMuscle = setsByMuscle.entries.maxByOrNull { it.value }?.key

    val prIds = history.values.flatMap { personalRecordIds(it) }.toSet()
    val prsInMonth = maxOf(
        monthWorkouts.sumOf { it.records.size },
        monthSets.count { it.docId in prIds }
    )

    val trainingMillis = trainingMillisByDay(monthSets, monthWorkouts).values.sum()

    return MonthlySummary(
        monthLabel = monthLabel,
        workouts = workoutCount,
        sets = workingSets,
        volumeKg = volumeKg,
        topMuscle = topMuscle,
        prs = prsInMonth,
        trainingMillis = trainingMillis
    )
}

/**
 * Builds an RFC 4180 CSV spreadsheet of every logged set in [history], newest first,
 * formatted in the user's [unitSystem]. When [supplementEntries] is non-empty, appends a
 * `# Supplements` section so a single export backs up both training and supplement logs.
 */
fun buildWorkoutCsv(
    history: Map<String, List<LoggedSet>>,
    exerciseName: (String) -> String,
    unitSystem: UnitSystem,
    supplementEntries: List<com.FreeRave.shredzilla.supplements.Entry> = emptyList()
): String {
    val unit = if (unitSystem == UnitSystem.IMPERIAL) "lb" else "kg"
    val allSets = history.values.flatten().sortedByDescending { it.timestampMillis }
    val sb = StringBuilder()
    sb.appendLine("Date,Exercise,Reps,Weight,Unit,Plates,SetType,RestPauseReps,Notes")
    for (set in allSets) {
        val displayWeight = when {
            set.plates != null -> ""
            set.bodyweight && set.weightKg == 0.0 -> "BW"
            else -> formatWeightNumber(kgToDisplay(set.weightKg, unitSystem))
        }
        val platesCell = set.plates?.toString().orEmpty()
        val rpReps = set.restPauses.sumOf { it.reps }.takeIf { it > 0 }?.toString().orEmpty()
        sb.append(csvEscape(set.dateKey)).append(',')
            .append(csvEscape(exerciseName(set.exerciseId))).append(',')
            .append(set.reps).append(',')
            .append(csvEscape(displayWeight)).append(',')
            .append(if (set.plates != null) "plates" else unit).append(',')
            .append(platesCell).append(',')
            .append(set.setType.name).append(',')
            .append(rpReps).append(',')
            .appendLine(csvEscape(set.notes))
    }
    if (supplementEntries.isNotEmpty()) {
        val sortedEntries = supplementEntries.sortedWith(
            compareByDescending<com.FreeRave.shredzilla.supplements.Entry> { it.dose.day }
                .thenByDescending { it.at }
        )
        sb.appendLine()
        sb.appendLine("# Supplements")
        sb.appendLine("Date,Supplement,Quantity,Unit,Status,LoggedAt")
        for (entry in sortedEntries) {
            sb.append(csvEscape(entry.dose.day.toString())).append(',')
                .append(csvEscape(entry.name)).append(',')
                .append(csvEscape(entry.quantity.stripTrailingZeros().toPlainString())).append(',')
                .append(csvEscape(entry.unit.name.lowercase(Locale.ROOT))).append(',')
                .append(if (entry.taken) "taken" else "skipped").append(',')
                .appendLine(java.time.Instant.ofEpochMilli(entry.at).toString())
        }
    }
    return sb.toString()
}

private fun csvEscape(value: String): String {
    val first = value.firstOrNull()
    val safe = if (first != null && (first == '=' || first == '+' || first == '-' || first == '@')) "'$value" else value
    if (safe.none { it == ',' || it == '"' || it == '\n' || it == '\r' }) return safe
    return "\"${safe.replace("\"", "\"\"")}\""
}

/** Writes [csvContent] to `cache/exports/` and launches the system share sheet. */
suspend fun shareCsvExport(context: Context, csvContent: String, chooserTitle: String) {
    val uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "dotshredzilla_workouts.csv")
        file.writeText(csvContent, Charsets.UTF_8)
        FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
    }
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/csv")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
