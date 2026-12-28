package com.FreeRave.shredzilla.screens.exercises.composables

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.auth.composables.TextFormField
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.models.exerciseCatalog
import com.FreeRave.shredzilla.models.exerciseIdOf
import com.FreeRave.shredzilla.ui.glass.GlassBottomSheet
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.glass.GlassSelectionIndicator
import com.FreeRave.shredzilla.ui.theme.glass

/** Which exercises the picker shows before anything is typed. */
private sealed interface PickerFilter {
    data object Mine : PickerFilter
    data object All : PickerFilter
    data class Muscle(val name: String) : PickerFilter
}

/**
 * Every exercise in one place: the user's own ([myExercises]) and the whole catalog by muscle.
 * Typing searches both, and a name that isn't there yet can be added as a new exercise. Used by
 * lists and the running workout, so an exercise never has to be added to a library first.
 *
 * [alreadyIn] holds ids that are already in the list or workout, marked with [alreadyInLabel].
 * With [alsoInListOption] the user can choose whether the list changes too (from a workout).
 * When [onPickMany] is provided, the sheet stays open so multiple exercises can be picked at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerSheet(
    title: String,
    myExercises: List<String>,
    onPick: (name: String, alsoInList: Boolean) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    alreadyIn: Set<String> = emptySet(),
    alreadyInLabel: String = "",
    alsoInListOption: Boolean = false,
    onPickMany: ((names: List<String>) -> Unit)? = null
) {
    val palette = MaterialTheme.glass
    val multiSelect = onPickMany != null
    var query by remember { mutableStateOf("") }
    var alsoInList by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf<PickerFilter>(if (myExercises.isEmpty()) PickerFilter.All else PickerFilter.Mine) }
    var pickedNames by remember { mutableStateOf(listOf<String>()) }
    var createdNames by remember { mutableStateOf(listOf<String>()) }

    val catalogGroups = remember(com.FreeRave.shredzilla.community.ExerciseCatalogRegistry.revision) {
        com.FreeRave.shredzilla.community.ExerciseCatalogRegistry.allCatalogGroups()
    }
    val everything = remember(myExercises, createdNames, catalogGroups) {
        (createdNames + myExercises + catalogGroups.flatMap { it.exercises }).distinctBy(::exerciseIdOf)
    }
    val pickedIds = remember(pickedNames) { pickedNames.map(::exerciseIdOf).toSet() }
    val typed = query.trim()
    val shown = remember(typed, filter, everything, myExercises, createdNames, catalogGroups, AppText.locale) {
        val collator = java.text.Collator.getInstance(AppText.locale)
        when {
            typed.isNotEmpty() -> everything.filter { com.FreeRave.shredzilla.community.ExerciseNames.matchesSearch(it, typed) }
            filter == PickerFilter.Mine -> (createdNames + myExercises).distinctBy(::exerciseIdOf)
            filter is PickerFilter.Muscle -> catalogGroups.find { it.muscle == (filter as PickerFilter.Muscle).name }?.exercises.orEmpty()
            else -> everything
        }.sortedWith { a, b -> collator.compare(catalogText(a), catalogText(b)) }
    }
    val existing = com.FreeRave.shredzilla.community.rememberExistingExercise(typed, remember(createdNames, myExercises) { createdNames + myExercises })
    val newName = remember(typed) { com.FreeRave.shredzilla.community.sanitizeExerciseName(typed) }

    fun handleTap(name: String, isNew: Boolean = false) {
        if (!multiSelect) {
            onPick(name, alsoInList)
            onDismiss()
            return
        }
        val id = exerciseIdOf(name)
        if (id in alreadyIn) return
        if (isNew) {
            createdNames = createdNames + name
            query = ""
        }
        pickedNames = if (id in pickedIds) pickedNames.filterNot { exerciseIdOf(it) == id } else pickedNames + name
    }

    GlassBottomSheet(onDismiss = onDismiss, title = title) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextFormField(
                value = query,
                onValueChange = { query = it },
                label = AppText.text(R.string.text_search_or_type_a_new_name),
                imeAction = ImeAction.Done,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) }
            )
            if (typed.isEmpty()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (myExercises.isNotEmpty() || createdNames.isNotEmpty()) {
                        GlassFilterChip(text = AppText.text(R.string.exercises_tab_mine), selected = filter == PickerFilter.Mine, onClick = { filter = PickerFilter.Mine })
                    }
                    GlassFilterChip(text = AppText.text(R.string.text_all), selected = filter == PickerFilter.All, onClick = { filter = PickerFilter.All })
                    exerciseCatalog.forEach { group ->
                        GlassFilterChip(text = catalogText(group.muscle), selected = filter == PickerFilter.Muscle(group.muscle), onClick = { filter = PickerFilter.Muscle(group.muscle) })
                    }
                }
            }
            if (alsoInListOption) {
                GlassFilterChip(text = AppText.text(R.string.workout_also_in_list), selected = alsoInList, onClick = { alsoInList = !alsoInList })
            }
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = if (multiSelect) 360.dp else 420.dp)) {
                if (existing != null) {
                    item(key = "existing-card") {
                        val id = exerciseIdOf(existing.canonicalName)
                        com.FreeRave.shredzilla.community.ExistingExerciseCard(
                            match = existing,
                            actionText = if (id in alreadyIn || id in pickedIds) null else AppText.text(R.string.community_duplicate_use_cta),
                            onAction = {
                                handleTap(existing.canonicalName)
                                query = ""
                            },
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                } else if (newName != null) {
                    item(key = "new") {
                        TextButton(onClick = { handleTap(newName, isNew = true) }) {
                            Text(AppText.text(R.string.workout_add_new_exercise, newName), color = palette.accent)
                        }
                    }
                }
                items(shown, key = { it }) { name ->
                    val id = exerciseIdOf(name)
                    val isAlreadyIn = id in alreadyIn
                    val isPicked = id in pickedIds
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !multiSelect || !isAlreadyIn) { handleTap(name) }
                            .padding(vertical = 12.dp, horizontal = 8.dp)
                    ) {
                        Text(
                            catalogText(name),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (multiSelect && isAlreadyIn) palette.contentMuted else palette.content,
                            modifier = Modifier.weight(1f)
                        )
                        if (isAlreadyIn) {
                            Text(alreadyInLabel, style = MaterialTheme.typography.labelMedium, color = palette.contentMuted)
                        } else if (multiSelect) {
                            Spacer(Modifier.width(12.dp))
                            GlassSelectionIndicator(selected = isPicked)
                        }
                    }
                }
            }
        }
        if (onPickMany != null) {
            GlassPrimaryButton(
                text = if (pickedNames.isEmpty()) AppText.text(R.string.text_done)
                else "${AppText.text(R.string.text_done)} · ${AppText.text(R.string.text_value_selected, pickedNames.size)}",
                enabled = pickedNames.isNotEmpty(),
                onClick = {
                    onPickMany(pickedNames)
                    onDismiss()
                }
            )
        }
    }
}
