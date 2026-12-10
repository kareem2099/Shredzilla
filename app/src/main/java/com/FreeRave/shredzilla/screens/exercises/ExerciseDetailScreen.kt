package com.FreeRave.shredzilla.screens.exercises

import com.FreeRave.shredzilla.localization.catalogText

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import com.FreeRave.shredzilla.models.SetEntry
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.composables.ProgressChartCanvas
import com.FreeRave.shredzilla.models.ExerciseItem
import com.FreeRave.shredzilla.models.LoggedSet
import com.FreeRave.shredzilla.models.UserExerciseList
import com.FreeRave.shredzilla.models.exerciseIdOf
import com.FreeRave.shredzilla.pro.LocalProAccess
import com.FreeRave.shredzilla.pro.ProLockedCard
import com.FreeRave.shredzilla.pro.ProPill
import com.FreeRave.shredzilla.screens.exercises.composables.AddToListSheet
import com.FreeRave.shredzilla.screens.exercises.composables.RecordSetSheet
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassChip
import com.FreeRave.shredzilla.ui.glass.GlassDialog
import com.FreeRave.shredzilla.ui.glass.GlassFab
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassIconBadge
import com.FreeRave.shredzilla.ui.glass.GlassIconButton
import com.FreeRave.shredzilla.ui.glass.GlassStatTile
import com.FreeRave.shredzilla.ui.glass.GlassTopBar
import com.FreeRave.shredzilla.ui.glass.glassSurface
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.utils.DeloadPeriod
import com.FreeRave.shredzilla.utils.DeloadReturnMode
import com.FreeRave.shredzilla.utils.DeloadStyle
import com.FreeRave.shredzilla.utils.isDeloadSet
import com.FreeRave.shredzilla.utils.StrengthRating
import com.FreeRave.shredzilla.utils.dateKeyOf
import com.FreeRave.shredzilla.utils.resolveInitialSetEntry
import com.FreeRave.shredzilla.utils.formatStoredWeight
import com.FreeRave.shredzilla.utils.formatWeightNumber
import com.FreeRave.shredzilla.utils.formatSetLoad
import com.FreeRave.shredzilla.utils.platesLabel
import com.FreeRave.shredzilla.utils.strengthRatingFor
import com.FreeRave.shredzilla.utils.toEntry
import com.FreeRave.shredzilla.utils.nextEntry
import com.FreeRave.shredzilla.utils.sidePrefix
import com.FreeRave.shredzilla.utils.setDetailsLabel
import com.FreeRave.shredzilla.utils.suggestNextSet
import com.FreeRave.shredzilla.utils.personalRecordIds
import com.FreeRave.shredzilla.viewmodels.MainViewModel
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Epley estimate of a one-rep max: load × (1 + reps / 30). Works for kg and for plate counts alike. */
private fun estimatedOneRepMax(load: Double, reps: Int): Double = if (reps <= 1) load else load * (1 + reps / 30.0)

private fun dayLabel(dateKey: String): String {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: return dateKey
    val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(System.currentTimeMillis())
    val yesterdayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        .format(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1))
    return when (dateKey) {
        todayKey -> AppText.text(R.string.text_today)
        yesterdayKey -> AppText.text(R.string.text_yesterday)
        else -> SimpleDateFormat("EEE, MMM d", AppText.locale).format(date)
    }
}

/**
 * One exercise: what it is (for built-in exercises), how it's trending, and every set from the
 * last 90 days, which can be edited or deleted. Works for any exercise in the user's library.
 */
@Composable
fun ExerciseDetailScreen(
    exerciseName: String,
    info: ExerciseItem?,
    history: List<LoggedSet>,
    volumeTrend: List<MainViewModel.ChartDataPoint>,
    isLoading: Boolean,
    unitSystem: UnitSystem,
    onBack: () -> Unit,
    onRecordSet: (SetEntry) -> Unit,
    onUpdateSet: (set: LoggedSet, entry: SetEntry) -> Unit,
    onDeleteSet: (LoggedSet) -> Unit,
    userLists: List<UserExerciseList> = emptyList(),
    onToggleExerciseInList: (listId: String, exerciseName: String, currentlyInList: Boolean) -> Unit = { _, _, _ -> },
    onCreateNewListWithExercise: (exerciseName: String) -> Unit = {},
    customRestSeconds: Int? = null,
    onSetCustomRestSeconds: (Int?) -> Unit = {},
    bodyWeightKg: Int? = null,
    gender: String? = null,
    onLogWarmUp: ((SetEntry) -> Unit)? = null,
    deloadWeeks: Set<String> = emptySet(),
    deloadPeriods: List<DeloadPeriod> = emptyList(),
    isDeloadWeek: Boolean = false,
    deloadStyle: DeloadStyle = DeloadStyle.CLASSIC,
    deloadLoadPercent: Int = deloadStyle.loadPercent,
    deloadReturnMode: DeloadReturnMode = DeloadReturnMode.MATCH_LAST,
    todayKey: String = dateKeyOf(System.currentTimeMillis())
) {
    // The set being edited while the sheet is open; null means logging a new one
    var sheetFor by remember { mutableStateOf<LoggedSet?>(null) }
    var isSheetOpen by remember { mutableStateOf(false) }
    var isListSheetOpen by remember { mutableStateOf(false) }
    var setToDelete by remember { mutableStateOf<LoggedSet?>(null) }
    val exerciseId = remember(exerciseName) { exerciseIdOf(exerciseName) }
    val isInAnyList = remember(userLists, exerciseId) { userLists.any { exerciseId in it.exerciseIds } }

    val sessions = remember(history) { history.groupBy { it.dateKey } } // newest day first
    // Plate counts aren't kilograms, so kg stats only look at weighted sets
    val weightedSets = remember(history) { history.filter { it.plates == null && !it.bodyweight } }
    val bestSet = remember(history) { weightedSets.maxByOrNull { it.weightKg } }
    val mostPlates = remember(history) { history.mapNotNull { it.plates }.maxOrNull() }
    val bestOneRepMaxKg = remember(history) { weightedSets.maxOfOrNull { estimatedOneRepMax(it.weightKg, it.reps) } }
    val bestOneRepMaxPlates = remember(history) {
        history.mapNotNull { set -> set.plates?.let { estimatedOneRepMax(it.toDouble(), set.reps) } }.maxOrNull()
    }
    val recordIds = remember(history) { personalRecordIds(history) }
    val pro = LocalProAccess.current
    val strengthRating = remember(exerciseId, bestOneRepMaxKg, bodyWeightKg, gender) {
        if (bestOneRepMaxKg != null && bodyWeightKg != null) {
            strengthRatingFor(exerciseId, bestOneRepMaxKg, bodyWeightKg, gender)
        } else null
    }

    fun openSheet(editing: LoggedSet?) {
        sheetFor = editing
        isSheetOpen = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassTopBar(
                title = catalogText(exerciseName),
                eyebrow = AppText.text(R.string.text_exercise),
                onBack = onBack,
                actions = {
                    GlassIconButton(
                        icon = if (isInAnyList) Icons.AutoMirrored.Filled.PlaylistAddCheck else Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = AppText.text(R.string.exercise_add_to_list),
                        onClick = { isListSheetOpen = true }
                    )
                }
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (info != null) item { AboutCard(info) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassStatTile(Icons.Filled.EventAvailable, AppText.text(R.string.text_sessions), sessions.size.toString(), Modifier.weight(1f))
                        // Bodyweight-only exercises have no heaviest load; their best is the most reps
                        val heaviest = bestSet?.let { formatStoredWeight(it.weightKg, unitSystem) } ?: mostPlates?.let(::platesLabel)
                        val mostReps = history.filter { it.bodyweight }.maxOfOrNull { it.reps }
                        GlassStatTile(
                            Icons.Filled.FitnessCenter,
                            if (heaviest == null && mostReps != null) AppText.text(R.string.text_most_reps) else AppText.text(R.string.text_heaviest),
                            heaviest ?: mostReps?.toString() ?: "—",
                            Modifier.weight(1f)
                        )
                        GlassStatTile(
                            Icons.Filled.EmojiEvents, AppText.text(R.string.text_est_1rm),
                            bestOneRepMaxKg?.let { formatStoredWeight(it, unitSystem) }
                                ?: bestOneRepMaxPlates?.let { AppText.text(R.string.text_value_plates, formatWeightNumber(it)) }
                                ?: "—",
                            Modifier.weight(1f)
                        )
                    }
                }
                if (strengthRating != null) {
                    item {
                        if (pro.isPro) {
                            StrengthStandardCard(rating = strengthRating, unitSystem = unitSystem)
                        } else {
                            ProLockedCard(
                                title = AppText.text(R.string.strength_standard_title),
                                description = AppText.text(R.string.strength_standard_desc)
                            )
                        }
                    }
                }
                item {
                    CustomRestCard(
                        selectedSeconds = customRestSeconds,
                        isPro = pro.isPro,
                        onSelect = { seconds ->
                            if (seconds != null && !pro.isPro) pro.openPro() else onSetCustomRestSeconds(seconds)
                        }
                    )
                }
                if (volumeTrend.size > 1) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(AppText.text(R.string.text_volume_per_session), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.glass.content)
                            ProgressChartCanvas(volumeTrend, Modifier.fillMaxWidth().height(150.dp))
                        }
                    }
                }
                item {
                    Text(
                        AppText.text(R.string.text_history),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.glass.content,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                when {
                    isLoading && history.isEmpty() -> item {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.glass.accent)
                        }
                    }
                    history.isEmpty() -> item { EmptyHistoryCard() }
                    else -> items(sessions.entries.toList(), key = { it.key }) { (dateKey, sets) ->
                        SessionCard(
                            dateKey = dateKey,
                            sets = sets.sortedBy { it.timestampMillis },
                            unitSystem = unitSystem,
                            recordIds = recordIds,
                            onEdit = ::openSheet,
                            onDelete = { setToDelete = it }
                        )
                    }
                }
            }
        }
        GlassFab(
            icon = Icons.Filled.Add,
            text = AppText.text(R.string.text_log_set),
            onClick = { openSheet(null) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(20.dp)
        )
    }

    val editing = sheetFor
    val detailSuggestion = remember(history, unitSystem, deloadWeeks, deloadPeriods, isDeloadWeek, deloadStyle, deloadLoadPercent, deloadReturnMode, pro.isPro, todayKey) {
        suggestNextSet(
            history = history,
            unitSystem = unitSystem,
            deloadWeeks = deloadWeeks,
            deloadPeriods = deloadPeriods,
            isDeloadWeek = isDeloadWeek && pro.isPro,
            deloadStyle = deloadStyle,
            deloadLoadPercent = deloadLoadPercent,
            deloadReturnMode = deloadReturnMode
        )
    }
    val initialNewSet = remember(history, unitSystem, deloadWeeks, deloadPeriods, isDeloadWeek, deloadStyle, deloadLoadPercent, detailSuggestion, pro.isPro, todayKey) {
        resolveInitialSetEntry(
            history = history,
            unitSystem = unitSystem,
            todayKey = todayKey,
            isDeloadActive = isDeloadWeek,
            applyDeloadScaling = pro.isPro,
            deloadStyle = deloadStyle,
            deloadLoadPercent = deloadLoadPercent,
            deloadPeriods = deloadPeriods,
            legacyDeloadWeeks = deloadWeeks,
            suggestion = detailSuggestion
        )
    }
    RecordSetSheet(
        exerciseName = exerciseName.takeIf { isSheetOpen },
        unitSystem = unitSystem,
        isEditing = editing != null,
        isDeloadSet = editing?.isDeloadSet(deloadPeriods, deloadWeeks) == true,
        initial = editing?.toEntry(unitSystem) ?: initialNewSet,
        suggestion = detailSuggestion,
        onRecordSet = { _, entry ->
            if (editing != null) onUpdateSet(editing, entry) else onRecordSet(entry)
        },
        onLogWarmUp = onLogWarmUp?.let { log -> { _, entry -> log(entry) } },
        onDismiss = { isSheetOpen = false; sheetFor = null }
    )

    AddToListSheet(
        exerciseName = exerciseName.takeIf { isListSheetOpen },
        lists = userLists,
        onToggleList = onToggleExerciseInList,
        onCreateNewList = onCreateNewListWithExercise,
        onDismiss = { isListSheetOpen = false }
    )

    setToDelete?.let { set ->
        GlassDialog(
            title = AppText.text(R.string.text_delete_this_set),
            message = AppText.text(R.string.text_value_reps_value_on_value_this_can_t_be_undone, set.reps, formatSetLoad(set.weightKg, set.plates, unitSystem, set.bodyweight, set.perSide), dayLabel(set.dateKey)),
            confirmText = AppText.text(R.string.text_delete),
            destructive = true,
            icon = rememberVectorPainter(Icons.Filled.DeleteOutline),
            onConfirm = {
                onDeleteSet(set)
                setToDelete = null
            },
            onDismiss = { setToDelete = null }
        )
    }
}

private val CustomRestOptions = listOf(null, 45, 60, 90, 120, 180, 300)

private fun restOptionLabel(seconds: Int?): String = when (seconds) {
    null -> AppText.text(R.string.custom_rest_default)
    60 -> "1m"
    120 -> "2m"
    180 -> "3m"
    300 -> "5m"
    else -> AppText.text(R.string.seconds_short, seconds)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomRestCard(
    selectedSeconds: Int?,
    isPro: Boolean,
    onSelect: (Int?) -> Unit
) {
    val palette = MaterialTheme.glass
    val effectiveSelected = if (isPro) selectedSeconds else null
    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Timer, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
            Text(
                AppText.text(R.string.custom_rest_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.content,
                modifier = Modifier.weight(1f)
            )
            if (!isPro) ProPill()
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CustomRestOptions.forEach { option ->
                GlassFilterChip(
                    text = restOptionLabel(option),
                    selected = effectiveSelected == option,
                    onClick = { onSelect(option) }
                )
            }
        }
        Text(
            AppText.text(R.string.custom_rest_hint),
            style = MaterialTheme.typography.bodySmall,
            color = palette.contentMuted
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StrengthStandardCard(rating: StrengthRating, unitSystem: UnitSystem) {
    val palette = MaterialTheme.glass
    val animatedProgress by animateFloatAsState(rating.progressInTier, tween(700), label = "strengthTier")
    val ratioLabel = String.format(AppText.locale, "%.2f", rating.ratio)

    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.MilitaryTech, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
            Text(
                AppText.text(R.string.strength_standard_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.content,
                modifier = Modifier.weight(1f)
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GlassChip(text = rating.tier.label, highlighted = true)
            GlassChip(text = AppText.text(R.string.strength_ratio_bw, ratioLabel))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(palette.content.copy(alpha = 0.08f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress.coerceIn(0.05f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(5.dp))
                    .background(Brush.horizontalGradient(palette.accentGradient))
            )
        }
        val subtitle = if (rating.nextTier != null && rating.nextTargetKg != null) {
            AppText.text(
                R.string.strength_next_target,
                rating.nextTier.label,
                formatStoredWeight(rating.nextTargetKg, unitSystem)
            )
        } else {
            AppText.text(R.string.strength_top_tier)
        }
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutCard(info: ExerciseItem) {
    val palette = MaterialTheme.glass
    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(AppText.text(R.string.text_about), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content, modifier = Modifier.weight(1f))
            GlassChip(text = catalogText(info.difficulty), highlighted = true)
        }
        Text(catalogText(info.description), style = MaterialTheme.typography.bodyMedium, color = palette.contentMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            info.targetMuscles.take(3).forEach { GlassChip(text = catalogText(it)) }
        }
        if (info.equipmentNeeded.isNotEmpty()) {
            Text(
                AppText.text(R.string.text_equipment_value, info.equipmentNeeded.joinToString { catalogText(it) }),
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentMuted
            )
        }
    }
}

@Composable
private fun SessionCard(
    dateKey: String,
    sets: List<LoggedSet>,
    unitSystem: UnitSystem,
    recordIds: Set<String>,
    onEdit: (LoggedSet) -> Unit,
    onDelete: (LoggedSet) -> Unit
) {
    val palette = MaterialTheme.glass
    val volumeKg = sets.sumOf { it.volumeKg }
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(dayLabel(dateKey), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.content, modifier = Modifier.weight(1f))
            Text(
                if (volumeKg > 0) AppText.text(R.string.text_volume_value, formatStoredWeight(volumeKg, unitSystem)) else AppText.quantity(R.plurals.count_sets, sets.size),
                style = MaterialTheme.typography.labelMedium,
                color = palette.contentMuted
            )
        }
        sets.forEachIndexed { index, set ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEdit(set) }
                    .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(28.dp).glassSurface(palette, CircleShape)) {
                    Text("${index + 1}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = palette.accent)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            AppText.text(R.string.text_valuevalue_value_reps, sidePrefix(set.side), formatSetLoad(set.weightKg, set.plates, unitSystem, set.bodyweight, set.perSide, set.stackAddedKg), set.reps),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.content
                        )
                        if (set.docId in recordIds) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = AppText.text(R.string.text_personal_record), tint = palette.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                    setDetailsLabel(set.setType, set.tempo, set.drops, set.plates != null, unitSystem, set.peak, set.restPauses)?.let { details ->
                        Text(details, style = MaterialTheme.typography.labelMedium, color = palette.accent)
                    }
                    if (set.notes.isNotBlank()) {
                        Text(
                            text = set.notes.trim(),
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDirection = androidx.compose.ui.text.style.TextDirection.Content
                            ),
                            color = palette.contentMuted,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                IconButton(onClick = { onDelete(set) }) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = AppText.text(R.string.text_delete_set), tint = palette.contentMuted)
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard() {
    val palette = MaterialTheme.glass
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconBadge(painter = rememberVectorPainter(Icons.Filled.History), size = 48.dp)
            Spacer(Modifier.width(14.dp))
            Text(
                AppText.text(R.string.text_no_sets_in_the_last_90_days_tap_log_set_to_record_your_first_one),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.contentMuted
            )
        }
    }
}

@Preview
@Composable
private fun ExerciseDetailScreenPreview() {
    ShredzillaTheme {
        ExerciseDetailScreen(
            exerciseName = "Bench Press",
            info = null,
            history = listOf(
                LoggedSet("a", "2026-11-04", "bench_press", 8, 60.0, "", 2),
                LoggedSet("b", "2026-11-04", "bench_press", 6, 65.0, "Felt strong", 3)
            ),
            volumeTrend = emptyList(),
            isLoading = false,
            unitSystem = UnitSystem.METRIC,
            onBack = {},
            onRecordSet = {},
            onUpdateSet = { _, _ -> },
            onDeleteSet = {}
        )
    }
}
