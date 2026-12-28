package com.FreeRave.shredzilla.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.auth.composables.TextFormField
import com.FreeRave.shredzilla.ui.glass.GlassBottomSheet
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.theme.glass

/**
 * Sheet for creating a custom exercise with a muscle group (so Muscle Heatmap & Stats count it
 * right away), preferred load style, and an optional 1-tap community suggestion that earns the
 * Contributor badge + 6 free Pro hours once approved.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateExerciseSheet(
    initialName: String,
    initialMuscle: String? = null,
    initialShareWithCommunity: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (name: String, muscle: String, loadMode: ExerciseLoadMode, shareWithCommunity: Boolean) -> Unit
) {
    val palette = MaterialTheme.glass
    var name by rememberSaveable(initialName) { mutableStateOf(initialName.trim()) }
    var selectedMuscle by rememberSaveable(initialMuscle) {
        mutableStateOf(
            initialMuscle?.takeIf { it in ExerciseCatalogRegistry.validMuscles }
                ?: ExerciseCatalogRegistry.validMuscles.first()
        )
    }
    var selectedLoad by rememberSaveable { mutableStateOf(ExerciseLoadMode.WEIGHT) }
    var shareWithCommunity by rememberSaveable(initialShareWithCommunity) { mutableStateOf(initialShareWithCommunity) }

    val cleanName = sanitizeExerciseName(name)

    GlassBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = AppText.text(R.string.community_create_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.content
            )
            TextFormField(
                value = name,
                onValueChange = { if (it.length <= 80) name = it },
                label = AppText.text(R.string.community_exercise_name_label)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = AppText.text(R.string.community_muscle_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.content
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExerciseCatalogRegistry.validMuscles.forEach { muscle ->
                        GlassFilterChip(
                            text = catalogText(muscle),
                            selected = selectedMuscle == muscle,
                            onClick = { selectedMuscle = muscle },
                            modifier = Modifier.heightIn(min = 38.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = AppText.text(R.string.community_load_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.content
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExerciseLoadMode.entries.forEach { mode ->
                        GlassFilterChip(
                            text = AppText.text(mode.labelRes),
                            selected = selectedLoad == mode,
                            onClick = { selectedLoad = mode },
                            modifier = Modifier.heightIn(min = 38.dp)
                        )
                    }
                }
            }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = AppText.text(R.string.community_suggest_toggle_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.content
                        )
                        Text(
                            text = AppText.text(R.string.community_suggest_toggle_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.contentMuted
                        )
                    }
                    Switch(
                        checked = shareWithCommunity,
                        onCheckedChange = { shareWithCommunity = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        )
                    )
                }
            }
            GlassPrimaryButton(
                text = AppText.text(R.string.text_save),
                enabled = cleanName != null,
                onClick = {
                    val finalName = cleanName ?: return@GlassPrimaryButton
                    onConfirm(finalName, selectedMuscle, selectedLoad, shareWithCommunity)
                }
            )
        }
    }
}
