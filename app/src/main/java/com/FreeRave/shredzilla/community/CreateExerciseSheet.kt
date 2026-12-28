package com.FreeRave.shredzilla.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
 * right away), preferred load style, duplicate detection against the catalog, and an optional
 * 1-tap community suggestion that earns the Contributor badge + 6 free Pro hours once approved.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateExerciseSheet(
    initialName: String,
    initialMuscle: String? = null,
    initialShareWithCommunity: Boolean = false,
    existingUserExercises: List<String> = emptyList(),
    contributorName: String? = null,
    onOpenExisting: ((String) -> Unit)? = null,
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
    val existingMatch = remember(name, existingUserExercises, ExerciseCatalogRegistry.revision, AppText.locale) {
        ExerciseCatalogRegistry.findExistingExerciseMatch(
            rawName = name,
            customNames = existingUserExercises,
            languageCode = AppText.locale.language,
            localizedBuiltinLookup = ::catalogText
        )
    }
    val cleanContributor = remember(contributorName) { sanitizeContributorName(contributorName) }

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
            if (existingMatch != null) {
                val sourceLabel = when (existingMatch.source) {
                    ExerciseSource.BUILT_IN -> AppText.text(R.string.exercises_tab_all)
                    ExerciseSource.COMMUNITY -> AppText.text(R.string.exercises_tab_community)
                    ExerciseSource.CUSTOM -> AppText.text(R.string.exercises_tab_mine)
                }
                val locationBody = if (existingMatch.muscle != null) {
                    AppText.text(
                        R.string.community_duplicate_found_body_muscle,
                        existingMatch.displayName,
                        sourceLabel,
                        catalogText(existingMatch.muscle)
                    )
                } else {
                    AppText.text(
                        R.string.community_duplicate_found_body,
                        existingMatch.displayName,
                        sourceLabel
                    )
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = AppText.text(R.string.community_duplicate_found_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.content
                            )
                            Text(
                                text = locationBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.contentMuted
                            )
                        }
                    }
                    if (onOpenExisting != null) {
                        GlassFilterChip(
                            text = AppText.text(R.string.community_duplicate_open_cta),
                            selected = true,
                            onClick = { onOpenExisting(existingMatch.canonicalName) }
                        )
                    }
                }
            }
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
            GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        checked = shareWithCommunity && existingMatch == null,
                        enabled = existingMatch == null,
                        onCheckedChange = { shareWithCommunity = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        )
                    )
                }
                if (shareWithCommunity && existingMatch == null && cleanContributor.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = AppText.text(R.string.community_credit_preview, cleanContributor),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent
                        )
                    }
                }
            }
            GlassPrimaryButton(
                text = AppText.text(R.string.text_save),
                enabled = cleanName != null && existingMatch == null,
                onClick = {
                    val finalName = cleanName ?: return@GlassPrimaryButton
                    onConfirm(finalName, selectedMuscle, selectedLoad, shareWithCommunity)
                }
            )
        }
    }
}
