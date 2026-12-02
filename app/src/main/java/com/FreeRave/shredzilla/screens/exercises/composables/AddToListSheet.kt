package com.FreeRave.shredzilla.screens.exercises.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.localization.workoutListText
import com.FreeRave.shredzilla.models.UserExerciseList
import com.FreeRave.shredzilla.models.exerciseIdOf
import com.FreeRave.shredzilla.ui.glass.GlassBottomSheet
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.glass.GlassSelectableCard
import com.FreeRave.shredzilla.ui.glass.GlassSelectionIndicator
import com.FreeRave.shredzilla.ui.glass.GlassSettingsGroup
import com.FreeRave.shredzilla.ui.glass.GlassSettingsRow
import com.FreeRave.shredzilla.ui.theme.glass

/**
 * Lets the user add (or remove) one exercise directly into any of their workout lists,
 * or start a brand-new list with this exercise already picked.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToListSheet(
    exerciseName: String?,
    lists: List<UserExerciseList>,
    onToggleList: (listId: String, exerciseName: String, currentlyInList: Boolean) -> Unit,
    onCreateNewList: (exerciseName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val name = exerciseName ?: return
    val exerciseId = exerciseIdOf(name)
    val palette = MaterialTheme.glass

    GlassBottomSheet(
        onDismiss = onDismiss,
        title = AppText.text(R.string.exercise_add_to_list_title, catalogText(name))
    ) {
        if (lists.isEmpty()) {
            GlassSettingsGroup {
                GlassSettingsRow(
                    icon = Icons.Filled.Add,
                    title = AppText.text(R.string.text_create_your_first_list),
                    subtitle = AppText.text(R.string.text_group_exercises_into_a_workout_like_push_day),
                    onClick = {
                        onDismiss()
                        onCreateNewList(name)
                    }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(lists, key = { it.id }) { list ->
                    val isInList = exerciseId in list.exerciseIds
                    GlassSelectableCard(
                        selected = isInList,
                        role = Role.Checkbox,
                        onClick = { onToggleList(list.id, name, isInList) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ListAlt,
                            contentDescription = null,
                            tint = if (isInList) palette.accent else palette.contentMuted
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = workoutListText(list.name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.content,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = AppText.quantity(R.plurals.count_exercises, list.exerciseIds.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.contentMuted
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        GlassSelectionIndicator(selected = isInList)
                    }
                }
                item(key = "new-list") {
                    GlassSettingsGroup {
                        GlassSettingsRow(
                            icon = Icons.Filled.Add,
                            title = AppText.text(R.string.text_new_list),
                            onClick = {
                                onDismiss()
                                onCreateNewList(name)
                            }
                        )
                    }
                }
            }
            GlassPrimaryButton(text = AppText.text(R.string.text_done), onClick = onDismiss)
        }
    }
}
