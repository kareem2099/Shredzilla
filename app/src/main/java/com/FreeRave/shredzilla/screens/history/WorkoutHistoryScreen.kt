package com.FreeRave.shredzilla.screens.history

import com.FreeRave.shredzilla.localization.workoutListText

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.catalogText

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.models.WorkoutLog
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassChip
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassDialog
import com.FreeRave.shredzilla.ui.glass.GlassIconButton
import com.FreeRave.shredzilla.ui.glass.GlassSettingsGroup
import com.FreeRave.shredzilla.ui.glass.GlassSettingsRow
import com.FreeRave.shredzilla.ui.glass.GlassTopBar
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.utils.formatDuration
import com.FreeRave.shredzilla.utils.formatStoredWeight

/** Every finished workout, newest first. */
@Composable
fun WorkoutHistoryScreen(logs: List<WorkoutLog>, unitSystem: UnitSystem, onOpenLog: (String) -> Unit, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(title = AppText.text(R.string.text_history), eyebrow = AppText.quantity(R.plurals.count_workouts, logs.size), onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (logs.isEmpty()) {
                item {
                    GlassSettingsGroup {
                        GlassSettingsRow(
                            icon = Icons.Filled.History,
                            title = AppText.text(R.string.text_no_workouts_yet),
                            subtitle = AppText.text(R.string.text_open_a_list_and_tap_start_workout_finished_workouts_land_here),
                            onClick = onBack,
                            showChevron = false
                        )
                    }
                }
            }
            items(logs, key = { it.id }) { log -> WorkoutLogCard(log, unitSystem, onClick = { onOpenLog(log.id) }) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkoutLogCard(log: WorkoutLog, unitSystem: UnitSystem, onClick: () -> Unit) {
    val palette = MaterialTheme.glass
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GlassDefaults.CardShape)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column {
            Text(workoutListText(log.listName), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
            Text(workoutDateLabel(log.startedAtMillis), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GlassChip(text = formatDuration(log.durationMillis))
            GlassChip(text = AppText.quantity(R.plurals.count_sets, log.setCount))
            if (log.volumeKg > 0) GlassChip(text = formatStoredWeight(log.volumeKg, unitSystem))
            if (log.records.isNotEmpty()) GlassChip(text = "🏆 ${log.records.size}", highlighted = true)
        }
    }
}

/** One saved workout as its share card; can be shared again or deleted. */
@Composable
fun WorkoutLogScreen(log: WorkoutLog?, unitSystem: UnitSystem, onDelete: () -> Unit, onBack: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = log?.listName?.let(::workoutListText) ?: AppText.text(R.string.text_workout),
            eyebrow = log?.let { workoutDateLabel(it.startedAtMillis) },
            onBack = onBack,
            actions = {
                if (log != null) GlassIconButton(Icons.Filled.DeleteOutline, contentDescription = AppText.text(R.string.text_delete_workout), onClick = { confirmDelete = true })
            }
        )
        if (log != null) {
            WorkoutLogContent(
                log = log,
                unitSystem = unitSystem,
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
    }
    if (confirmDelete) {
        GlassDialog(
            title = AppText.text(R.string.text_delete_this_workout),
            message = AppText.text(R.string.text_it_s_removed_from_your_history_the_sets_you_logged_stay_in_each_e),
            confirmText = AppText.text(R.string.text_delete),
            destructive = true,
            icon = rememberVectorPainter(Icons.Filled.DeleteOutline),
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}
