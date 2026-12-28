package com.FreeRave.shredzilla.screens.sets

import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.auth.composables.TextFormField
import com.FreeRave.shredzilla.models.exerciseIdOf
import com.FreeRave.shredzilla.models.exerciseCatalog
import com.FreeRave.shredzilla.models.catalogNameForId
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.glass.GlassSearchField
import com.FreeRave.shredzilla.ui.glass.GlassSelectableCard
import com.FreeRave.shredzilla.ui.glass.GlassSelectionIndicator
import com.FreeRave.shredzilla.ui.glass.GlassTopBar
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.ui.theme.glass

private val NameSuggestions: List<String> get() = listOf(AppText.text(R.string.text_push_day), AppText.text(R.string.text_pull_day), AppText.text(R.string.text_leg_day), AppText.text(R.string.text_upper_body), AppText.text(R.string.text_full_body))

/**
 * Create a workout list, or edit one when [isEditing]. The user's own exercises ([exerciseNames])
 * come first, then the whole catalog filterable by muscle, and a typed name can be created on the
 * spot. Selection is tracked by id; [onSave] gets the chosen names in order.
 */
@Composable
fun CreateNewListScreen(
    exerciseNames: List<String>,
    onNavigateBack: () -> Unit,
    onSave: (listName: String, exerciseNames: List<String>) -> Unit,
    isEditing: Boolean = false,
    initialName: String = "",
    initialSelectedIds: List<String> = emptyList()
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var selectedIds by rememberSaveable { mutableStateOf(initialSelectedIds) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedMuscle by rememberSaveable { mutableStateOf<String?>(null) }
    // Names typed and created here, before they're saved anywhere
    var created by rememberSaveable { mutableStateOf(listOf<String>()) }
    val palette = MaterialTheme.glass
    val focusManager = LocalFocusManager.current
    val mine = remember(created, exerciseNames) { (created + exerciseNames).distinctBy(::exerciseIdOf) }
    val mineIds = remember(mine) { mine.map(::exerciseIdOf).toSet() }
    val nameOf: (String) -> String = { id ->
        mine.find { exerciseIdOf(it) == id } ?: catalogNameForId(id) ?: id.split('_').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
    }

    // A new list needs at least one exercise; an existing one may be emptied on purpose
    val missing = when {
        name.isBlank() -> AppText.text(R.string.text_give_your_list_a_name)
        selectedIds.isEmpty() && !isEditing -> AppText.text(R.string.text_pick_at_least_one_exercise)
        else -> null
    }
    val catalogGroups = remember(com.FreeRave.shredzilla.community.ExerciseCatalogRegistry.revision) {
        com.FreeRave.shredzilla.community.ExerciseCatalogRegistry.allCatalogGroups()
    }
    val typed = query.trim()
    val sections = remember(typed, selectedMuscle, mine, mineIds, catalogGroups, AppText.locale) {
        fun matches(n: String) = typed.isEmpty() || com.FreeRave.shredzilla.community.ExerciseNames.matchesSearch(n, typed)
        when {
            typed.isNotEmpty() -> listOf(AppText.text(R.string.list_your_exercises) to mine.filter(::matches)) +
                catalogGroups.map { group -> catalogText(group.muscle) to group.exercises.filter { exerciseIdOf(it) !in mineIds && matches(it) } }
            selectedMuscle != null -> catalogGroups.filter { it.muscle == selectedMuscle }.map { catalogText(it.muscle) to it.exercises }
            else -> listOf(AppText.text(R.string.list_your_exercises) to mine) +
                catalogGroups.map { group -> catalogText(group.muscle) to group.exercises.filter { exerciseIdOf(it) !in mineIds } }
        }.filter { it.second.isNotEmpty() }
    }
    val existing = com.FreeRave.shredzilla.community.rememberExistingExercise(typed, mine)
    val newName = remember(typed) { com.FreeRave.shredzilla.community.sanitizeExerciseName(typed) }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        GlassTopBar(
            title = if (isEditing) AppText.text(R.string.text_edit_list) else AppText.text(R.string.text_new_list),
            eyebrow = AppText.text(R.string.text_your_lists),
            onBack = onNavigateBack
        )
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) { detectDragGestures { _, _ -> focusManager.clearFocus() } },
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "nameCard") {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    TextFormField(
                        value = name,
                        onValueChange = { name = it },
                        label = AppText.text(R.string.text_list_name),
                        imeAction = ImeAction.Done,
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.ListAlt, contentDescription = null) }
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NameSuggestions.forEach { suggestion ->
                            GlassFilterChip(text = suggestion, selected = name == suggestion, onClick = { name = suggestion })
                        }
                    }
                }
            }
            item(key = "exercisesHeader") {
                Row(modifier = Modifier.padding(start = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        AppText.text(R.string.text_exercises).uppercase(AppText.locale),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.contentMuted,
                        modifier = Modifier.weight(1f)
                    )
                    Text(AppText.text(R.string.text_value_selected, selectedIds.size), style = MaterialTheme.typography.labelMedium, color = palette.accent)
                }
            }
            item(key = "searchField") {
                GlassSearchField(query = query, onQueryChange = { query = it }, placeholder = AppText.text(R.string.text_search_or_type_a_new_name))
            }
            if (typed.isEmpty()) {
                item(key = "muscleFilters") {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassFilterChip(text = AppText.text(R.string.text_all), selected = selectedMuscle == null, onClick = { selectedMuscle = null })
                        exerciseCatalog.forEach { group ->
                            GlassFilterChip(
                                text = catalogText(group.muscle),
                                selected = selectedMuscle == group.muscle,
                                onClick = { selectedMuscle = group.muscle }
                            )
                        }
                    }
                }
            }
            if (existing != null) {
                item(key = "existing") {
                    val id = exerciseIdOf(existing.canonicalName)
                    com.FreeRave.shredzilla.community.ExistingExerciseCard(
                        match = existing,
                        actionText = if (id in selectedIds) null else AppText.text(R.string.community_duplicate_use_cta),
                        onAction = {
                            selectedIds = selectedIds + id
                            query = ""
                        }
                    )
                }
            } else if (newName != null) {
                item(key = "createCustom") {
                    GlassFilterChip(
                        text = AppText.text(R.string.workout_add_new_exercise, newName),
                        selected = false,
                        onClick = {
                            created = created + newName
                            selectedIds = selectedIds + exerciseIdOf(newName)
                            query = ""
                        }
                    )
                }
            }
            sections.forEach { (title, names) ->
                item(key = "header-$title") {
                    Text(
                        title.uppercase(AppText.locale),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.contentMuted,
                        modifier = Modifier.padding(start = 8.dp, top = 6.dp)
                    )
                }
                items(names, key = { "$title-$it" }) { exerciseName ->
                    val id = exerciseIdOf(exerciseName)
                    val isSelected = id in selectedIds
                    GlassSelectableCard(
                        selected = isSelected,
                        role = Role.Checkbox,
                        onClick = { selectedIds = if (isSelected) selectedIds - id else selectedIds + id },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            catalogText(exerciseName),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.content,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        GlassSelectionIndicator(selected = isSelected)
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            GlassPrimaryButton(
                text = missing ?: if (isEditing) AppText.text(R.string.text_save_changes) else AppText.text(R.string.text_create_list),
                enabled = missing == null,
                onClick = { onSave(name.trim(), selectedIds.map(nameOf)) }
            )
        }
    }
}

@Preview
@Composable
private fun CreateNewListScreenPreview() {
    ShredzillaTheme {
        CreateNewListScreen(
            exerciseNames = listOf("Bench Press", "Squat", "Deadlift"),
            onNavigateBack = {},
            onSave = { _, _ -> },
            isEditing = true,
            initialName = "Push day",
            initialSelectedIds = listOf("bench_press")
        )
    }
}
