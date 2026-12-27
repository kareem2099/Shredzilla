package com.FreeRave.shredzilla.screens.sets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.composables.RestTimerBar
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.localization.workoutListText
import com.FreeRave.shredzilla.models.UserExerciseList
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassIconBadge
import com.FreeRave.shredzilla.ui.glass.GlassTopBar
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.utils.formatDuration
import kotlinx.coroutines.delay
import java.util.Calendar

/**
 * Workout home tab: jump straight into your workout lists, resume an active session, browse the
 * exercise library, or pick a ready-made program. Analytics, PRs, history, body measurements and
 * badges live in the dedicated Progress tab; daily log and supplements live in Today.
 */
@Composable
fun SetGraphScreen(
    exerciseCount: Int,
    userExerciseLists: List<UserExerciseList>,
    userName: String?,
    onNavigateToExerciseList: () -> Unit,
    onOpenPrograms: () -> Unit,
    recommendedProgramName: String?,
    onNavigateToCreateNewList: () -> Unit,
    onNavigateToExerciseListDetail: (listId: String, listName: String) -> Unit,
    isTimerRunning: Boolean,
    timerRemainingSeconds: Int,
    timerTotalSeconds: Int,
    onCloseTimer: () -> Unit,
    activeWorkoutName: String? = null,
    activeWorkoutStartedAt: Long? = null,
    activeWorkoutCurrentExercise: String? = null,
    onResumeWorkout: () -> Unit = {},
    onOpenImportSplit: () -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            eyebrow = greeting(),
            title = userName?.substringBefore(' ')?.takeIf { it.isNotBlank() } ?: "Shredzilla"
        )
        if (isTimerRunning) {
            RestTimerBar(remainingSeconds = timerRemainingSeconds, totalSeconds = timerTotalSeconds, onClose = onCloseTimer)
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (activeWorkoutName != null && activeWorkoutStartedAt != null) {
                item(key = "activeWorkout") {
                    ActiveWorkoutBanner(
                        listName = activeWorkoutName,
                        startedAt = activeWorkoutStartedAt,
                        currentExercise = activeWorkoutCurrentExercise,
                        onResume = onResumeWorkout
                    )
                }
            }
            item(key = "listsHeader") {
                ListsHeader(
                    onCreateList = onNavigateToCreateNewList,
                    onImportSplit = onOpenImportSplit
                )
            }
            if (userExerciseLists.isEmpty()) {
                item(key = "emptyLists") {
                    NavigationCard(
                        icon = Icons.Filled.Add,
                        title = AppText.text(R.string.text_create_your_first_list),
                        subtitle = AppText.text(R.string.text_group_exercises_into_a_workout_like_push_day),
                        onClick = onNavigateToCreateNewList
                    )
                }
            } else {
                items(userExerciseLists, key = { it.id }) { list ->
                    val count = list.exerciseIds.size
                    NavigationCard(
                        icon = Icons.AutoMirrored.Filled.ListAlt,
                        title = workoutListText(list.name),
                        subtitle = AppText.quantity(R.plurals.count_exercises, count),
                        onClick = { onNavigateToExerciseListDetail(list.id, list.name) }
                    )
                }
            }
            item(key = "exercises") {
                NavigationCard(
                    icon = Icons.Filled.FitnessCenter,
                    title = AppText.text(R.string.text_exercises),
                    subtitle = AppText.quantity(R.plurals.count_exercises, exerciseCount),
                    onClick = onNavigateToExerciseList
                )
            }
            item(key = "programs") {
                NavigationCard(
                    icon = Icons.Filled.AutoAwesome,
                    title = AppText.text(R.string.text_start_a_program),
                    subtitle = recommendedProgramName?.let {
                        AppText.text(R.string.text_recommended_for_you_value, catalogText(it))
                    } ?: AppText.text(R.string.text_ready_made_splits_for_every_level),
                    onClick = onOpenPrograms
                )
            }
        }
    }
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> AppText.text(R.string.text_good_morning)
    in 12..16 -> AppText.text(R.string.text_good_afternoon)
    else -> AppText.text(R.string.text_good_evening)
}

@Composable
private fun ActiveWorkoutBanner(
    listName: String,
    startedAt: Long,
    currentExercise: String?,
    onResume: () -> Unit
) {
    val palette = MaterialTheme.glass
    val now by produceState(System.currentTimeMillis(), startedAt) {
        while (true) {
            delay(1000)
            value = System.currentTimeMillis()
        }
    }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GlassDefaults.CardShape)
            .clickable(onClick = onResume),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(palette.accentGradient))
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${AppText.text(R.string.text_workout_in_progress)} · ${formatDuration((now - startedAt).coerceAtLeast(0L))}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent
                )
                Text(
                    workoutListText(listName),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.content
                )
                if (currentExercise != null) {
                    Text(
                        catalogText(currentExercise),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.contentMuted
                    )
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.accent)
        }
    }
}

@Composable
private fun ListsHeader(onCreateList: () -> Unit, onImportSplit: () -> Unit = {}) {
    val palette = MaterialTheme.glass
    Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            AppText.text(R.string.text_your_lists),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = palette.content,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onImportSplit) {
            Icon(Icons.Filled.Download, contentDescription = null, tint = palette.contentMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(AppText.text(R.string.split_import_short), color = palette.contentMuted, fontWeight = FontWeight.SemiBold)
        }
        TextButton(onClick = onCreateList) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(AppText.text(R.string.text_new_list), color = palette.accent, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun NavigationCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    badge: (@Composable () -> Unit)? = null
) {
    val palette = MaterialTheme.glass
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GlassDefaults.CardShape)
            .clickable(onClick = onClick),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconBadge(painter = rememberVectorPainter(icon), size = 52.dp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
                    badge?.invoke()
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = palette.contentMuted)
        }
    }
}

@Preview
@Composable
private fun SetGraphScreenPreview() {
    ShredzillaTheme {
        SetGraphScreen(
            exerciseCount = 10,
            userExerciseLists = listOf(
                UserExerciseList("1", "Upper Body A", listOf("ex1", "ex2")),
                UserExerciseList("2", "Leg Day", listOf("ex3", "ex4", "ex5"))
            ),
            userName = "Alex",
            onNavigateToExerciseList = {},
            onOpenPrograms = {},
            recommendedProgramName = "Push / Pull / Legs",
            onNavigateToCreateNewList = {},
            onNavigateToExerciseListDetail = { _, _ -> },
            isTimerRunning = true,
            timerRemainingSeconds = 45,
            timerTotalSeconds = 60,
            onCloseTimer = {}
        )
    }
}
