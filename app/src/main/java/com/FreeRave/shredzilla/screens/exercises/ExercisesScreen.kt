package com.FreeRave.shredzilla.screens.exercises

import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import com.FreeRave.shredzilla.models.SetEntry
import com.FreeRave.shredzilla.utils.SetPrefill
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.VisibilityOff
import com.FreeRave.shredzilla.models.catalogNameForId
import com.FreeRave.shredzilla.models.exerciseCatalog
import com.FreeRave.shredzilla.models.exerciseIdOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import com.FreeRave.shredzilla.community.CommunityExercise
import com.FreeRave.shredzilla.community.CreateExerciseSheet
import com.FreeRave.shredzilla.community.ExerciseCatalogRegistry
import com.FreeRave.shredzilla.community.ExerciseLoadMode
import com.FreeRave.shredzilla.community.ExerciseSubmissionSummary
import com.FreeRave.shredzilla.models.CatalogGroup
import com.FreeRave.shredzilla.ui.glass.GlassChip
import com.FreeRave.shredzilla.ui.glass.GlassIconButton
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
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
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.composables.RestTimerBar
import com.FreeRave.shredzilla.models.ExerciseDisplayInfo
import com.FreeRave.shredzilla.models.UserExerciseList
import com.FreeRave.shredzilla.screens.exercises.composables.AddToListSheet
import com.FreeRave.shredzilla.screens.exercises.composables.RecordSetSheet
import com.FreeRave.shredzilla.screens.exercises.composables.SwipableExerciseListItem
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassDialog
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassIconBadge
import com.FreeRave.shredzilla.ui.glass.GlassSearchField
import com.FreeRave.shredzilla.ui.glass.GlassTopBar
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.ui.theme.glass

enum class SortOption(private val labelResource: Int) {
    MOST_RECENTLY_DONE(R.string.text_recent),
    ALPHABETICAL(R.string.text_a_z);

    val label: String get() = AppText.text(labelResource)
}

/**
 * Exercises in two tabs plus unified search. "My exercises" fills itself (anything logged, in a
 * list or created) and can be sorted and hidden; "All exercises" is the whole catalog by muscle.
 * Typing in the search bar always searches both together and lets you create a new exercise on
 * the spot without switching tabs.
 */
private enum class ExerciseTab { MINE, ALL, COMMUNITY }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExercisesScreen(
    exercisesDisplayInfo: List<ExerciseDisplayInfo>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onCreateExercise: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onDeleteExercise: (String) -> Unit,
    onRecordExercise: (exerciseName: String, entry: SetEntry) -> Unit,
    /** Where a new set starts (the last one logged) and what to try next. */
    prefillFor: (exerciseName: String) -> SetPrefill,
    isTimerRunning: Boolean,
    timerRemainingSeconds: Int,
    timerTotalSeconds: Int,
    onCloseTimer: () -> Unit,
    unitSystem: UnitSystem,
    onOpenExercise: (exerciseName: String) -> Unit,
    userLists: List<UserExerciseList> = emptyList(),
    onToggleExerciseInList: (listId: String, exerciseName: String, currentlyInList: Boolean) -> Unit = { _, _, _ -> },
    onCreateNewListWithExercise: (exerciseName: String) -> Unit = {},
    onLogWarmUp: ((exerciseName: String, entry: SetEntry) -> Unit)? = null,
    onCreateExerciseWithMeta: ((name: String, muscle: String, loadMode: ExerciseLoadMode, shareWithCommunity: Boolean, creditName: String?) -> Unit)? = null,
    currentUserUid: String? = null,
    contributorName: String? = null
) {
    val context = LocalContext.current
    val catalogGroups = remember(ExerciseCatalogRegistry.revision) { ExerciseCatalogRegistry.allCatalogGroups() }
    val communityExercises = remember(ExerciseCatalogRegistry.revision) { ExerciseCatalogRegistry.communityExercisesList() }
    var userSubmissions by remember { mutableStateOf<List<ExerciseSubmissionSummary>>(emptyList()) }
    DisposableEffect(currentUserUid, AppText.locale) {
        val reg = currentUserUid?.let { uid ->
            ExerciseCatalogRegistry.listenUserSubmissions(context, uid, AppText.locale.language) { userSubmissions = it }
        }
        onDispose { reg?.remove() }
    }
    var sortOption by rememberSaveable { mutableStateOf(SortOption.MOST_RECENTLY_DONE) }
    var activeTab by rememberSaveable {
        mutableStateOf(if (exercisesDisplayInfo.isEmpty() && searchQuery.isBlank()) ExerciseTab.ALL else ExerciseTab.MINE)
    }
    androidx.compose.runtime.LaunchedEffect(com.FreeRave.shredzilla.notifications.PendingNavigation.openExercisesCommunityTab) {
        if (com.FreeRave.shredzilla.notifications.PendingNavigation.openExercisesCommunityTab) {
            com.FreeRave.shredzilla.notifications.PendingNavigation.openExercisesCommunityTab = false
            activeTab = ExerciseTab.COMMUNITY
        }
    }
    androidx.compose.runtime.LaunchedEffect(activeTab) {
        if (activeTab == ExerciseTab.COMMUNITY) {
            ExerciseCatalogRegistry.syncCommunityCatalog(context, force = true)
        }
    }
    var muscle by rememberSaveable { mutableStateOf<String?>(null) }
    var exerciseToRecord by remember { mutableStateOf<String?>(null) }
    var exerciseToDelete by remember { mutableStateOf<String?>(null) }
    var exerciseForList by remember { mutableStateOf<String?>(null) }
    var exerciseToReport by remember { mutableStateOf<CommunityExercise?>(null) }
    var createSheetInitialName by remember { mutableStateOf<String?>(null) }
    var createSheetShareDefault by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val trimmedQuery = searchQuery.trim()
    val isSearching = trimmedQuery.isNotEmpty()
    val listCountByExerciseId = remember(userLists) {
        buildMap<String, Int> {
            userLists.forEach { list ->
                list.exerciseIds.distinct().forEach { id -> put(id, (get(id) ?: 0) + 1) }
            }
        }
    }

    val sortedExercises = remember(sortOption, exercisesDisplayInfo, AppText.locale) {
        val collator = java.text.Collator.getInstance(AppText.locale)
        when (sortOption) {
            // Never-done exercises sink to the bottom, then alphabetical among themselves
            SortOption.MOST_RECENTLY_DONE -> exercisesDisplayInfo.sortedWith(
                compareByDescending<ExerciseDisplayInfo> { it.lastPerformedMillis ?: Long.MIN_VALUE }
                    .thenComparator { a, b -> collator.compare(catalogText(a.name), catalogText(b.name)) }
            )
            SortOption.ALPHABETICAL -> exercisesDisplayInfo.sortedWith { a, b ->
                collator.compare(catalogText(a.name), catalogText(b.name))
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassTopBar(
                title = AppText.text(R.string.text_exercises),
                eyebrow = AppText.quantity(R.plurals.count_exercises, exercisesDisplayInfo.size),
                onBack = onNavigateBack,
                actions = {
                    GlassIconButton(
                        icon = Icons.Filled.Add,
                        contentDescription = AppText.text(R.string.community_create_title),
                        onClick = {
                            createSheetShareDefault = activeTab == ExerciseTab.COMMUNITY
                            createSheetInitialName = trimmedQuery
                        }
                    )
                }
            )
            if (isTimerRunning) {
                RestTimerBar(remainingSeconds = timerRemainingSeconds, totalSeconds = timerTotalSeconds, onClose = onCloseTimer)
            }
            Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassSearchField(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = AppText.text(R.string.text_search_or_type_a_new_name)
                )
                if (!isSearching) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlassFilterChip(
                            text = AppText.text(R.string.exercises_tab_mine),
                            selected = activeTab == ExerciseTab.MINE,
                            onClick = { activeTab = ExerciseTab.MINE }
                        )
                        GlassFilterChip(
                            text = AppText.text(R.string.exercises_tab_all),
                            selected = activeTab == ExerciseTab.ALL,
                            onClick = { activeTab = ExerciseTab.ALL }
                        )
                        GlassFilterChip(
                            text = AppText.text(R.string.exercises_tab_community),
                            selected = activeTab == ExerciseTab.COMMUNITY,
                            onClick = { activeTab = ExerciseTab.COMMUNITY }
                        )
                    }
                    when (activeTab) {
                        ExerciseTab.MINE -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SortOption.entries.forEach { option ->
                                GlassFilterChip(text = option.label, selected = sortOption == option, onClick = { sortOption = option })
                            }
                        }
                        ExerciseTab.ALL -> Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassFilterChip(text = AppText.text(R.string.text_all), selected = muscle == null, onClick = { muscle = null })
                            catalogGroups.forEach { group ->
                                GlassFilterChip(text = catalogText(group.muscle), selected = muscle == group.muscle, onClick = { muscle = group.muscle })
                            }
                        }
                        ExerciseTab.COMMUNITY -> Unit
                    }
                }
            }

            when {
                isSearching -> UnifiedSearchList(
                    query = trimmedQuery,
                    myExercises = sortedExercises,
                    catalogGroups = catalogGroups,
                    listCountByExerciseId = listCountByExerciseId,
                    onOpen = onOpenExercise,
                    onRecord = { exerciseToRecord = it },
                    onAddToList = { exerciseForList = it },
                    onHide = { exerciseToDelete = it },
                    onCreate = { name ->
                        if (onCreateExerciseWithMeta != null) {
                            createSheetShareDefault = false
                            createSheetInitialName = name
                        } else {
                            onCreateExercise(name)
                            onSearchQueryChange("")
                            activeTab = ExerciseTab.MINE
                        }
                    },
                    onScroll = { focusManager.clearFocus() }
                )
                activeTab == ExerciseTab.ALL -> AllExercisesList(
                    muscle = muscle,
                    catalogGroups = catalogGroups,
                    mine = exercisesDisplayInfo.associateBy { it.id },
                    listCountByExerciseId = listCountByExerciseId,
                    onOpen = onOpenExercise,
                    onRecord = { exerciseToRecord = it },
                    onAddToList = { exerciseForList = it },
                    onSuggestExercise = {
                        createSheetShareDefault = true
                        createSheetInitialName = ""
                    },
                    onScroll = { focusManager.clearFocus() }
                )
                activeTab == ExerciseTab.COMMUNITY -> CommunityExercisesList(
                    communityExercises = communityExercises,
                    userSubmissions = userSubmissions,
                    mine = exercisesDisplayInfo.associateBy { it.id },
                    listCountByExerciseId = listCountByExerciseId,
                    onSuggestExercise = {
                        createSheetShareDefault = true
                        createSheetInitialName = ""
                    },
                    onOpen = onOpenExercise,
                    onRecord = { exerciseToRecord = it },
                    onAddToList = { exerciseForList = it },
                    onReport = if (currentUserUid != null) { ex -> exerciseToReport = ex } else null,
                    onScroll = { focusManager.clearFocus() }
                )
                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        // Dragging the list dismisses the keyboard, like most search UIs
                        .pointerInput(Unit) { detectDragGestures { _, _ -> focusManager.clearFocus() } },
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (sortedExercises.isEmpty()) {
                        item { EmptyLibraryCard(onBrowseAll = { activeTab = ExerciseTab.ALL }) }
                    }
                    items(sortedExercises, key = { it.id }, contentType = { "exercise" }) { exercise ->
                        SwipableExerciseListItem(
                            exerciseName = exercise.name,
                            lastPerformed = exercise.lastPerformed,
                            onDelete = { exerciseToDelete = exercise.name },
                            onRecord = { exerciseToRecord = exercise.name },
                            onClick = { onOpenExercise(exercise.name) },
                            onAddToList = { exerciseForList = exercise.name },
                            inListCount = listCountByExerciseId[exercise.id] ?: 0,
                            swipeLabel = AppText.text(R.string.exercise_hide),
                            swipeIcon = Icons.Filled.VisibilityOff,
                            swipeDestructive = false,
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    val prefill = exerciseToRecord?.let(prefillFor) ?: SetPrefill()
    RecordSetSheet(
        exerciseName = exerciseToRecord,
        unitSystem = unitSystem,
        onRecordSet = onRecordExercise,
        onLogWarmUp = onLogWarmUp,
        initial = prefill.initial,
        suggestion = prefill.suggestion,
        onDismiss = { exerciseToRecord = null }
    )

    AddToListSheet(
        exerciseName = exerciseForList,
        lists = userLists,
        onToggleList = onToggleExerciseInList,
        onCreateNewList = onCreateNewListWithExercise,
        onDismiss = { exerciseForList = null }
    )

    exerciseToReport?.let { exercise ->
        if (currentUserUid != null) com.FreeRave.shredzilla.community.ReportExerciseDialog(
            uid = currentUserUid,
            exercise = exercise,
            onDismiss = { exerciseToReport = null }
        )
    }

    exerciseToDelete?.let { name ->
        GlassDialog(
            title = AppText.text(R.string.exercise_hide_title, catalogText(name)),
            message = AppText.text(R.string.exercise_hide_message),
            confirmText = AppText.text(R.string.exercise_hide),
            icon = rememberVectorPainter(Icons.Filled.VisibilityOff),
            onConfirm = {
                onDeleteExercise(name)
                exerciseToDelete = null
            },
            onDismiss = { exerciseToDelete = null }
        )
    }

    createSheetInitialName?.let { initial ->
        CreateExerciseSheet(
            initialName = initial,
            initialMuscle = muscle,
            initialShareWithCommunity = createSheetShareDefault,
            existingUserExercises = remember(exercisesDisplayInfo) { exercisesDisplayInfo.map { it.name } },
            contributorName = contributorName,
            onOpenExisting = { existingCanonical ->
                createSheetInitialName = null
                onSearchQueryChange("")
                onOpenExercise(existingCanonical)
            },
            onDismiss = { createSheetInitialName = null },
            onConfirm = { name, chosenMuscle, loadMode, share, creditName ->
                if (onCreateExerciseWithMeta != null) {
                    onCreateExerciseWithMeta(name, chosenMuscle, loadMode, share, creditName)
                } else {
                    onCreateExercise(name)
                }
                createSheetInitialName = null
                onSearchQueryChange("")
                if (!share) activeTab = ExerciseTab.MINE
            }
        )
    }
}

/** Unified search across My exercises first, then the rest of the catalog, plus instant creation. */
@Composable
private fun UnifiedSearchList(
    query: String,
    myExercises: List<ExerciseDisplayInfo>,
    catalogGroups: List<CatalogGroup>,
    listCountByExerciseId: Map<String, Int>,
    onOpen: (String) -> Unit,
    onRecord: (String) -> Unit,
    onAddToList: (String) -> Unit,
    onHide: (String) -> Unit,
    onCreate: (String) -> Unit,
    onScroll: () -> Unit
) {
    val palette = MaterialTheme.glass
    val collator = remember(AppText.locale) { java.text.Collator.getInstance(AppText.locale) }
    fun matches(name: String) = com.FreeRave.shredzilla.community.ExerciseNames.matchesSearch(name, query)

    val myIds = remember(myExercises) { myExercises.map { it.id }.toSet() }
    val matchingMine = remember(query, myExercises, AppText.locale) {
        myExercises.filter { matches(it.name) }
    }
    val matchingCatalog = remember(query, myIds, catalogGroups, AppText.locale) {
        catalogGroups.flatMap { it.exercises }
            .distinctBy(::exerciseIdOf)
            .filter { exerciseIdOf(it) !in myIds && matches(it) }
            .sortedWith { a, b -> collator.compare(catalogText(a), catalogText(b)) }
    }
    val existing = com.FreeRave.shredzilla.community.rememberExistingExercise(query, remember(myExercises) { myExercises.map { it.name } })
    val newName = remember(query) { com.FreeRave.shredzilla.community.sanitizeExerciseName(query) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectDragGestures { _, _ -> onScroll() } },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (existing != null) {
            item(key = "existing") {
                com.FreeRave.shredzilla.community.ExistingExerciseCard(
                    match = existing,
                    actionText = AppText.text(R.string.community_duplicate_open_cta),
                    onAction = { onOpen(existing.canonicalName) }
                )
            }
        } else if (newName != null) {
            item(key = "create") {
                GlassFilterChip(text = AppText.text(R.string.workout_add_new_exercise, newName), selected = false, onClick = { onCreate(newName) })
            }
        }
        if (matchingMine.isNotEmpty()) {
            item(key = "header-mine") {
                Text(
                    AppText.text(R.string.exercises_tab_mine).uppercase(AppText.locale),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.contentMuted,
                    modifier = Modifier.padding(start = 8.dp, top = 6.dp)
                )
            }
            items(matchingMine, key = { "mine-${it.id}" }, contentType = { "exercise" }) { exercise ->
                SwipableExerciseListItem(
                    exerciseName = exercise.name,
                    lastPerformed = exercise.lastPerformed,
                    onDelete = { onHide(exercise.name) },
                    onRecord = { onRecord(exercise.name) },
                    onClick = { onOpen(exercise.name) },
                    onAddToList = { onAddToList(exercise.name) },
                    inListCount = listCountByExerciseId[exercise.id] ?: 0,
                    swipeLabel = AppText.text(R.string.exercise_hide),
                    swipeIcon = Icons.Filled.VisibilityOff,
                    swipeDestructive = false
                )
            }
        }
        if (matchingCatalog.isNotEmpty()) {
            item(key = "header-catalog") {
                Text(
                    AppText.text(R.string.exercises_tab_all).uppercase(AppText.locale),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.contentMuted,
                    modifier = Modifier.padding(start = 8.dp, top = 6.dp)
                )
            }
            items(matchingCatalog, key = { "cat-$it" }, contentType = { "catalog" }) { name ->
                val id = exerciseIdOf(name)
                val addedBy = ExerciseCatalogRegistry.contributorForExercise(id)
                SwipableExerciseListItem(
                    exerciseName = name,
                    lastPerformed = null,
                    onDelete = {},
                    onRecord = { onRecord(name) },
                    onClick = { onOpen(name) },
                    onAddToList = { onAddToList(name) },
                    inListCount = listCountByExerciseId[id] ?: 0,
                    contributorBadge = addedBy?.let { AppText.text(R.string.community_added_by, it) },
                    swipeEnabled = false
                )
            }
        }
    }
}

/** The whole catalog plus the user's own custom exercises, grouped by muscle. */
@Composable
private fun AllExercisesList(
    muscle: String?,
    catalogGroups: List<CatalogGroup>,
    mine: Map<String, ExerciseDisplayInfo>,
    listCountByExerciseId: Map<String, Int>,
    onOpen: (String) -> Unit,
    onRecord: (String) -> Unit,
    onAddToList: (String) -> Unit,
    onSuggestExercise: () -> Unit,
    onScroll: () -> Unit
) {
    val palette = MaterialTheme.glass
    val collator = remember(AppText.locale) { java.text.Collator.getInstance(AppText.locale) }
    val groups: List<Pair<String, List<String>>> = remember(muscle, catalogGroups, mine, AppText.locale) {
        val catalogIds = catalogGroups.flatMap { it.exercises }.mapTo(hashSetOf(), ::exerciseIdOf)
        val customByMuscle = mine.values
            .filter { it.id !in catalogIds }
            .groupBy { ExerciseCatalogRegistry.muscleForExercise(it.id) }
        val mergedGroups = catalogGroups.map { group ->
            val extras = customByMuscle[group.muscle].orEmpty().map { it.name }
            group.muscle to (group.exercises + extras).distinctBy(::exerciseIdOf)
        }
        when {
            muscle != null -> mergedGroups.filter { it.first == muscle }.map { catalogText(it.first) to it.second }
            else -> mergedGroups.map { catalogText(it.first) to it.second } +
                listOf(AppText.text(R.string.exercises_custom) to customByMuscle[null].orEmpty().map { it.name })
        }.map { (title, names) -> title to names.sortedWith { a, b -> collator.compare(catalogText(a), catalogText(b)) } }
            .filter { it.second.isNotEmpty() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectDragGestures { _, _ -> onScroll() } },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        groups.forEach { (title, names) ->
            item(key = "header-$title") {
                Text(
                    title.uppercase(AppText.locale),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.contentMuted,
                    modifier = Modifier.padding(start = 8.dp, top = 6.dp)
                )
            }
            items(names, key = { "$title-$it" }) { name ->
                val id = exerciseIdOf(name)
                val own = mine[id]
                val addedBy = ExerciseCatalogRegistry.contributorForExercise(id)
                SwipableExerciseListItem(
                    exerciseName = name,
                    lastPerformed = own?.lastPerformed,
                    onDelete = {},
                    onRecord = { onRecord(name) },
                    onClick = { onOpen(name) },
                    onAddToList = { onAddToList(name) },
                    inListCount = listCountByExerciseId[id] ?: 0,
                    contributorBadge = addedBy?.let { AppText.text(R.string.community_added_by, it) },
                    swipeEnabled = false
                )
            }
        }
        item(key = "suggest-footer") {
            GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = AppText.text(R.string.community_missing_footer),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.content
                )
                Text(
                    text = AppText.text(R.string.community_suggest_toggle_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.contentMuted
                )
                GlassFilterChip(
                    text = AppText.text(R.string.community_suggest_cta),
                    selected = true,
                    onClick = onSuggestExercise
                )
            }
        }
    }
}

/** Community tab: hero CTA to suggest exercises, live submission tracker, and live OTA community lifts. */
@Composable
private fun CommunityExercisesList(
    communityExercises: List<CommunityExercise>,
    userSubmissions: List<ExerciseSubmissionSummary>,
    mine: Map<String, ExerciseDisplayInfo>,
    listCountByExerciseId: Map<String, Int>,
    onSuggestExercise: () -> Unit,
    onOpen: (String) -> Unit,
    onRecord: (String) -> Unit,
    onAddToList: (String) -> Unit,
    onReport: ((CommunityExercise) -> Unit)?,
    onScroll: () -> Unit
) {
    val palette = MaterialTheme.glass
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectDragGestures { _, _ -> onScroll() } },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "community-hero") {
            GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassIconBadge(painter = rememberVectorPainter(Icons.Filled.Public), size = 44.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = AppText.text(R.string.community_hero_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.content
                        )
                        Text(
                            text = AppText.text(R.string.community_hero_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.contentMuted
                        )
                    }
                }
                GlassPrimaryButton(
                    text = AppText.text(R.string.community_suggest_cta),
                    onClick = onSuggestExercise
                )
            }
        }

        if (userSubmissions.isNotEmpty()) {
            item(key = "header-submissions") {
                Text(
                    AppText.text(R.string.community_your_suggestions).uppercase(AppText.locale),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.contentMuted,
                    modifier = Modifier.padding(start = 8.dp, top = 4.dp)
                )
            }
            item(key = "submissions-card") {
                GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    userSubmissions.forEach { sub ->
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = sub.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.content
                                    )
                                    if (sub.muscle.isNotBlank()) {
                                        Text(
                                            text = catalogText(sub.muscle),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.contentMuted
                                        )
                                    }
                                }
                                val statusText = when (sub.status) {
                                    "approved" -> AppText.text(R.string.community_status_approved)
                                    "rejected" -> AppText.text(R.string.community_status_rejected)
                                    else -> AppText.text(R.string.community_status_pending)
                                }
                                GlassChip(text = statusText, highlighted = sub.status == "approved")
                            }
                            com.FreeRave.shredzilla.community.SubmissionRemarks(sub)
                        }
                    }
                }
            }
        }

        item(key = "header-community-lifts") {
            Text(
                AppText.text(R.string.community_added_section).uppercase(AppText.locale),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.contentMuted,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
            )
        }

        if (communityExercises.isEmpty()) {
            item(key = "community-empty") {
                GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = AppText.text(R.string.community_empty_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.content
                    )
                    Text(
                        text = AppText.text(R.string.community_empty_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.contentMuted
                    )
                }
            }
        } else {
            items(communityExercises, key = { "comm-${it.id}" }) { ex ->
                val own = mine[ex.id]
                SwipableExerciseListItem(
                    exerciseName = ex.name,
                    lastPerformed = own?.lastPerformed,
                    onDelete = {},
                    onRecord = { onRecord(ex.name) },
                    onClick = { onOpen(ex.name) },
                    onAddToList = { onAddToList(ex.name) },
                    inListCount = listCountByExerciseId[ex.id] ?: 0,
                    contributorBadge = ex.addedBy.takeIf { it.isNotBlank() }?.let { AppText.text(R.string.community_added_by, it) },
                    onReport = onReport?.let { report -> { report(ex) } },
                    swipeEnabled = false
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(onBrowseAll: () -> Unit) {
    val palette = MaterialTheme.glass
    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassIconBadge(
            painter = rememberVectorPainter(Icons.Filled.SearchOff),
            size = 56.dp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Text(
            text = AppText.text(R.string.exercises_mine_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.content,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Text(
            text = AppText.text(R.string.exercises_mine_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.contentMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        GlassFilterChip(text = AppText.text(R.string.exercises_tab_all), selected = false, onClick = onBrowseAll, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Preview
@Composable
private fun ExercisesScreenPreview() {
    ShredzillaTheme {
        ExercisesScreen(
            exercisesDisplayInfo = listOf(
                ExerciseDisplayInfo(id = "bench", name = "Bench Press", lastPerformed = "Today"),
                ExerciseDisplayInfo(id = "squat", name = "Squat", lastPerformed = "Yesterday"),
                ExerciseDisplayInfo(id = "deadlift", name = "Deadlift")
            ),
            searchQuery = "",
            onSearchQueryChange = {},
            onCreateExercise = {},
            onNavigateBack = {},
            onDeleteExercise = {},
            onRecordExercise = { _, _ -> },
            prefillFor = { SetPrefill() },
            isTimerRunning = true,
            timerRemainingSeconds = 30,
            timerTotalSeconds = 60,
            onCloseTimer = {},
            unitSystem = UnitSystem.METRIC,
            onOpenExercise = {}
        )
    }
}
