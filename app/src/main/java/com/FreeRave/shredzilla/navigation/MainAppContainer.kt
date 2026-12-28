package com.FreeRave.shredzilla.navigation

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.catalogText

import com.FreeRave.shredzilla.utils.weeklyProgress
import com.FreeRave.shredzilla.models.SetType
import com.FreeRave.shredzilla.screens.body.BodyMeasurementsScreen
import com.FreeRave.shredzilla.screens.body.MeasurementEntryScreen
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.FreeRave.shredzilla.screens.workout.WorkoutScreen
import com.FreeRave.shredzilla.models.UserExerciseList
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import com.FreeRave.shredzilla.composables.PrCelebration
import com.FreeRave.shredzilla.composables.PrCelebrationBanner
import com.FreeRave.shredzilla.utils.formatEntry
import com.FreeRave.shredzilla.utils.RecordCheck
import com.FreeRave.shredzilla.utils.checkRecord
import com.FreeRave.shredzilla.utils.displayToKg
import com.FreeRave.shredzilla.utils.recordsToBackfill
import com.FreeRave.shredzilla.models.RecordSet
import com.FreeRave.shredzilla.models.workingSetCount
import com.FreeRave.shredzilla.models.completedSetCount
import com.FreeRave.shredzilla.models.bodyWeightAfterDelete
import com.FreeRave.shredzilla.models.bodyWeightAfterSave
import com.FreeRave.shredzilla.screens.history.PersonalRecordsScreen
import com.FreeRave.shredzilla.screens.history.WorkoutHistoryScreen
import com.FreeRave.shredzilla.screens.history.WorkoutLogScreen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import com.FreeRave.shredzilla.composables.OfflineBanner
import com.FreeRave.shredzilla.utils.rememberIsOnline
import com.FreeRave.shredzilla.models.SetEntry
import com.FreeRave.shredzilla.utils.nextEntry
import com.FreeRave.shredzilla.utils.DeloadReturnMode
import com.FreeRave.shredzilla.utils.DeloadState
import com.FreeRave.shredzilla.utils.DeloadStyle
import com.FreeRave.shredzilla.utils.LocalDeloadState
import com.FreeRave.shredzilla.utils.activeDeloadPeriod
import com.FreeRave.shredzilla.utils.analyzeDeloadNeed
import com.FreeRave.shredzilla.utils.computeDeloadOutcome
import com.FreeRave.shredzilla.utils.effectiveReturnModeFor
import com.FreeRave.shredzilla.utils.inferredDeloadTargetSetsForExercise
import com.FreeRave.shredzilla.utils.upcomingDeloadPeriod
import com.FreeRave.shredzilla.screens.today.DeloadPlanSheet
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.FreeRave.shredzilla.utils.RecoveryStatus
import com.FreeRave.shredzilla.utils.SetPrefill
import com.FreeRave.shredzilla.utils.deloadTargetSets
import com.FreeRave.shredzilla.utils.isFatigueDeloadSuggested
import com.FreeRave.shredzilla.utils.muscleHeatmap
import com.FreeRave.shredzilla.utils.suggestNextSet
import com.FreeRave.shredzilla.models.initialGlobalExerciseList
import com.FreeRave.shredzilla.models.exerciseIdOf
import com.FreeRave.shredzilla.models.catalogNameForId
import android.util.Log
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.FreeRave.shredzilla.viewmodels.MainViewModel
import com.FreeRave.shredzilla.auth.FirebaseEmailPasswordAuth
import com.FreeRave.shredzilla.auth.FirebaseGoogleAuth
import com.FreeRave.shredzilla.composables.AppBottomNavigationBar
import com.FreeRave.shredzilla.ui.glass.GlassBackground
import com.FreeRave.shredzilla.models.ExerciseDisplayInfo
import com.FreeRave.shredzilla.screens.account.AccountScreen
import com.FreeRave.shredzilla.screens.account.UpdateUsernameScreen
import com.FreeRave.shredzilla.screens.exercises.ExerciseDetailScreen
import com.FreeRave.shredzilla.screens.exercises.ExercisesScreen
import com.FreeRave.shredzilla.screens.pro.ProScreen
import com.FreeRave.shredzilla.screens.settings.HelpFeedbackScreen
import com.FreeRave.shredzilla.screens.badges.BadgesScreen
import com.FreeRave.shredzilla.notifications.PendingNavigation
import com.FreeRave.shredzilla.notifications.ReminderScheduler
import com.FreeRave.shredzilla.notifications.ReminderStore
import com.FreeRave.shredzilla.notifications.TrainingSnapshot
import com.FreeRave.shredzilla.notifications.rememberNotificationPermission
import com.FreeRave.shredzilla.screens.pro.SupportScreen
import com.FreeRave.shredzilla.screens.stats.StatsScreen
import com.FreeRave.shredzilla.pro.BillingEvent
import com.FreeRave.shredzilla.pro.LocalProAccess
import com.FreeRave.shredzilla.pro.AdConsent
import com.FreeRave.shredzilla.pro.findActivity
import com.FreeRave.shredzilla.screens.settings.DiagnosticsQuestion
import com.FreeRave.shredzilla.screens.settings.HealthDataDialogs
import com.FreeRave.shredzilla.screens.settings.HealthGate
import com.FreeRave.shredzilla.screens.settings.HealthLockedCard
import com.FreeRave.shredzilla.screens.settings.HealthStep
import com.FreeRave.shredzilla.services.Diagnostics
import com.FreeRave.shredzilla.services.HealthAccess
import com.FreeRave.shredzilla.services.HealthData
import com.FreeRave.shredzilla.services.PrivacyRegion
import com.FreeRave.shredzilla.pro.rememberProAccess
import com.FreeRave.shredzilla.ui.theme.AccentTheme
import com.FreeRave.shredzilla.ui.glass.GlassDialog
import com.FreeRave.shredzilla.screens.settings.*
import com.FreeRave.shredzilla.screens.sets.CreateNewListScreen
import com.FreeRave.shredzilla.screens.sets.ExerciseListDetailScreen
import com.FreeRave.shredzilla.screens.sets.SetGraphScreen
import com.FreeRave.shredzilla.screens.progress.ProgressScreen
import com.FreeRave.shredzilla.screens.today.TodayScreen
import com.FreeRave.shredzilla.ui.theme.ThemeManager
import com.google.firebase.Timestamp
import com.google.firebase.firestore.firestore
import com.google.firebase.Firebase
import kotlinx.coroutines.launch
import java.util.*
import java.util.concurrent.TimeUnit
import android.widget.Toast
import com.FreeRave.shredzilla.utils.dateKeyOf
import com.FreeRave.shredzilla.screens.programs.ProgramsScreen
import com.FreeRave.shredzilla.models.workoutPrograms
import com.FreeRave.shredzilla.models.recommendedProgramId
import com.FreeRave.shredzilla.services.ActiveDevice
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.ui.graphics.vector.rememberVectorPainter

// Data classes (ExerciseDisplayInfo, UserExerciseList, RecordedSet) are now expected
// to be defined in UserDataManager.kt or a shared models package.
// If they were previously defined here, those definitions are removed.
// For this refactoring, we assume they are accessible via their original package
// or UserDataManager will provide access if they are moved there.

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContainer(
    mainNavController: NavHostController,
    firebaseEmailAuthManager: FirebaseEmailPasswordAuth,
    firebaseGoogleAuthManager: FirebaseGoogleAuth,
    mainViewModel: MainViewModel = viewModel()
) {
    val bottomBarNavController = rememberNavController()
    val context = LocalContext.current
    val db = Firebase.firestore // db instance for operations not yet moved to UserDataManager (like create/edit list)

    val userDataManager = mainViewModel.userDataManager
    val timerManager = mainViewModel.timerManager
    val trainingHistory = mainViewModel.trainingHistory

    LaunchedEffect(userDataManager.userRestTimePreference) {
        timerManager.updateTotalSecondsFromPreference()
    }

    val currentUser = firebaseEmailAuthManager.getCurrentUser()

    /** Leaves the account. When it moved to another phone, what was logged here is sent first. */
    fun signOut(movedToAnotherPhone: Boolean = false) {
        if (ActiveDevice.leaving) return
        val uid = currentUser?.uid
        ActiveDevice.leaving = movedToAnotherPhone
        mainViewModel.viewModelScope.launch {
            try {
                if (movedToAnotherPhone) {
                    mainViewModel.workout.finish() // a workout in progress is saved, not thrown away
                    ActiveDevice.uploadBeforeLeaving()
                } else if (uid != null) {
                    ActiveDevice.release(context, uid)
                }
                uid?.let { com.FreeRave.shredzilla.supplements.SupplementAlerts.stop(context, it) }
                firebaseEmailAuthManager.signOut()
                firebaseGoogleAuthManager.signOut()
                mainViewModel.clearSession() // the next account must not see this one's data
                mainViewModel.updateStartDestination(AppRoutes.AUTH)
                ActiveDevice.movedAway = movedToAnotherPhone
                mainNavController.navigate(AppRoutes.AUTH) {
                    popUpTo(mainNavController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            } finally {
                ActiveDevice.leaving = false
            }
        }
    }

    // --- Body data (height, weight, measurements, readiness, supplements): off until allowed where that's needed ---
    val healthRegion = remember { PrivacyRegion.mustAskFirst(context) }
    // Null while the account loads, but only where people must be asked: elsewhere nothing waits
    val healthAccess = if (userDataManager.badgesLoaded || !healthRegion) {
        HealthData.access(userDataManager.healthChoice, healthRegion, userDataManager.userAge)
    } else null
    val healthOn = healthAccess == HealthAccess.ALLOWED
    var healthStep by remember(currentUser?.uid) { mutableStateOf(HealthStep.NONE) }
    var healthAsked by rememberSaveable(currentUser?.uid) { mutableStateOf(false) }
    var healthBusy by remember { mutableStateOf(false) }
    LaunchedEffect(healthOn, trainingHistory.healthAllowed) { trainingHistory.healthAllowed = healthOn }
    LaunchedEffect(currentUser?.uid, healthAccess) {
        val uid = currentUser?.uid ?: return@LaunchedEffect
        val access = healthAccess ?: return@LaunchedEffect
        HealthData.rememberOff(context, uid, access != HealthAccess.ALLOWED)
        val supplements = com.FreeRave.shredzilla.supplements.SupplementStore(context, uid)
        com.FreeRave.shredzilla.supplements.SupplementAlerts.sync(context, uid) // stops the reminders when it's off
        when (access) {
            HealthAccess.ALLOWED -> supplements.syncWithCloud { com.FreeRave.shredzilla.supplements.SupplementAlerts.sync(context, uid) }
            // A no is only saved once the account's body data is gone, maybe from another phone
            HealthAccess.REFUSED -> {
                supplements.clearLocal()
                supplements.dropRefusedCloudCopy()
            }
            HealthAccess.ASK -> if (!healthAsked) {
                healthAsked = true
                healthStep = HealthStep.QUESTION
            }
            HealthAccess.TOO_YOUNG -> Unit
        }
    }
    fun openHealthChoice() {
        healthStep = when (healthAccess) {
            HealthAccess.ALLOWED -> HealthStep.CONFIRM_DELETE
            HealthAccess.TOO_YOUNG -> HealthStep.TOO_YOUNG
            HealthAccess.ASK, HealthAccess.REFUSED -> HealthStep.QUESTION
            null -> HealthStep.NONE
        }
    }
    fun healthTask(failure: Int, task: suspend (uid: String) -> Unit) {
        val uid = currentUser?.uid ?: return
        if (healthBusy) return
        healthBusy = true
        mainViewModel.viewModelScope.launch {
            try {
                task(uid)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                Log.w("HealthData", "Body data change failed", e)
                Toast.makeText(context, AppText.text(failure), Toast.LENGTH_LONG).show()
            } finally {
                healthBusy = false
            }
        }
    }
    // A no with body data already saved deletes it, so that's confirmed first
    fun refuseHealthData() = healthTask(R.string.health_save_failed) { uid ->
        val local = com.FreeRave.shredzilla.supplements.SupplementStore(context, uid).read()
        if (local.items.isNotEmpty() || local.entries.isNotEmpty() || userDataManager.hasHealthData(uid)) {
            healthStep = HealthStep.CONFIRM_DELETE
        } else {
            userDataManager.saveHealthChoice(false, currentUser)
            healthStep = HealthStep.NONE
        }
    }
    fun deleteHealthData() = healthTask(R.string.health_delete_failed) { uid ->
        userDataManager.deleteHealthData(uid, recordNo = healthAccess != HealthAccess.TOO_YOUNG)
        com.FreeRave.shredzilla.supplements.SupplementStore(context, uid).clearLocal()
        com.FreeRave.shredzilla.supplements.SupplementAlerts.stop(context, uid)
        healthStep = HealthStep.NONE
        Toast.makeText(context, AppText.text(R.string.health_deleted), Toast.LENGTH_SHORT).show()
    }
    val billing = mainViewModel.billing

    val proAccess = rememberProAccess(
        ownsLifetime = billing.ownsProLifetime,
        bank = userDataManager.adTimeBank,
        supporterTips = userDataManager.supporterTips,
        openPro = remember(bottomBarNavController) { { bottomBarNavController.navigate(AppRoutes.PRO) { launchSingleTop = true } } }
    )
    // Accent themes are Pro; when Pro ends the profile's own colors come back, and the choice is kept
    LaunchedEffect(proAccess.isPro, userDataManager.accentThemeKey) {
        ThemeManager.accentTheme = if (proAccess.isPro) AccentTheme.fromStored(userDataManager.accentThemeKey) else null
    }

    val tipReporter = remember { com.FreeRave.shredzilla.pro.TipReporter(context.applicationContext) }
    // Purchases can finish while the user is elsewhere (pending payments, restores), so listen app-wide
    var billingMessage by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(billing) {
        billing.events.collect { event ->
            billingMessage = when (event) {
                BillingEvent.ProUnlocked -> AppText.text(R.string.text_welcome_to_pro) to AppText.text(R.string.text_every_pro_feature_is_unlocked_for_life_thank_you_for_backing_dots)
                is BillingEvent.TipReceived -> {
                    userDataManager.noteSupporterTip()
                    firebaseEmailAuthManager.getCurrentUser()?.uid?.let { uid ->
                        tipReporter.report(uid, event.tip.productId, event.purchaseToken)
                    }
                    AppText.text(R.string.text_thank_you) to AppText.text(R.string.text_your_value_keeps_dotshredzilla_growing_you_re_now_a_supporter, catalogText(event.tip.title.lowercase()))
                }
                BillingEvent.Pending -> AppText.text(R.string.text_payment_pending) to AppText.text(R.string.text_google_play_will_finish_this_purchase_when_the_payment_clears_it)
                is BillingEvent.Failed -> AppText.text(R.string.text_purchase_didn_t_complete) to event.message
            }
        }
    }
    fun buy(productId: String) {
        context.findActivity()?.let { billing.buy(it, productId) }
    }

    LaunchedEffect(currentUser?.uid) {
        userDataManager.setupFirestoreListeners(currentUser)
        trainingHistory.start(currentUser?.uid)
        currentUser?.uid?.let { uid ->
            launch { tipReporter.sendPending(uid) } // tips bought while the server couldn't be reached
            mainViewModel.loadHistoricalAnalytics(uid)
        }
    }

    val analyticsData by mainViewModel.analyticsGraphData.collectAsState()
    val activeDays = remember(analyticsData) {
        analyticsData.values.flatten().map { it.timestampDate }.toSet()
    }

    // Live day key that automatically ticks at local midnight AND refreshes on app foreground resume
    val todayKey = rememberLiveTodayKey()
    val exerciseHistory by mainViewModel.exerciseHistory.collectAsState()
    val setsDoneToday = remember(exerciseHistory, todayKey) {
        exerciseHistory.mapValues { (_, sets) -> sets.filter { it.dateKey == todayKey }.completedSetCount() }
    }

    // A training day is any day with a working set; warm-ups alone don't make a workout
    val activeDeloadPeriod = remember(userDataManager.deloadPeriods, todayKey) {
        activeDeloadPeriod(userDataManager.deloadPeriods, todayKey)
    }
    val upcomingDeloadPeriod = remember(userDataManager.deloadPeriods, todayKey) {
        upcomingDeloadPeriod(userDataManager.deloadPeriods, todayKey)
    }
    val todayReadiness = userDataManager.readinessLevel.takeIf { healthOn && userDataManager.readinessDate == todayKey }
    val firstDayOfWeek = userDataManager.weekStartDay.resolveCalendarDay()
    val weeklyProgress = remember(
        exerciseHistory,
        userDataManager.userWeeklyGoalDays,
        userDataManager.weekStartDay,
        userDataManager.deloadWeeks,
        userDataManager.deloadPeriods,
        userDataManager.deloadCycleWeeks,
        proAccess.isPro,
        todayKey
    ) {
        val trainingDays = exerciseHistory.values.flatten().filter { it.setType != SetType.WARMUP }.map { it.dateKey }.toSet()
        val cycleWeeks = if (proAccess.isPro) userDataManager.deloadCycleWeeks else com.FreeRave.shredzilla.utils.DELOAD_EVERY_WEEKS
        weeklyProgress(
            trainingDayKeys = trainingDays,
            goal = userDataManager.userWeeklyGoalDays,
            deloadWeeks = userDataManager.deloadWeeks,
            deloadCycleWeeks = cycleWeeks,
            deloadPeriods = userDataManager.deloadPeriods,
            firstDayOfWeek = firstDayOfWeek
        )
    }
    val deloadRecommendation = remember(
        exerciseHistory,
        weeklyProgress,
        todayReadiness,
        userDataManager.deloadPeriods,
        userDataManager.deloadWeeks,
        userDataManager.weekStartDay,
        todayKey
    ) {
        analyzeDeloadNeed(
            history = exerciseHistory,
            weeklyProgress = weeklyProgress,
            readiness = todayReadiness,
            periods = userDataManager.deloadPeriods,
            legacyDeloadWeeks = userDataManager.deloadWeeks,
            firstDayOfWeek = firstDayOfWeek
        )
    }
    val deloadOutcome = remember(exerciseHistory, userDataManager.deloadPeriods, todayKey) {
        computeDeloadOutcome(exerciseHistory, userDataManager.deloadPeriods, todayKey)
    }
    var showDeloadPlanSheet by remember { mutableStateOf(false) }
    var sharingList by remember { mutableStateOf<UserExerciseList?>(null) }
    var showImportSplitSheet by remember { mutableStateOf(false) }
    var importSplitInitialCode by remember { mutableStateOf<String?>(null) }
    var celebratingApproval by remember { mutableStateOf<com.FreeRave.shredzilla.community.ExerciseSubmissionSummary?>(null) }
    val communityScope = rememberCoroutineScope()

    // One phone per account: this one follows the account and signs out when another takes it over
    var isAccountPhone by remember(currentUser?.uid) { mutableStateOf(false) }
    DisposableEffect(currentUser?.uid) {
        val watching = currentUser?.uid?.let { uid ->
            ActiveDevice.watch(
                context, uid,
                onConfirmed = { isAccountPhone = true },
                onMoved = { signOut(movedToAnotherPhone = true) }
            )
        }
        onDispose { watching?.remove() }
    }

    LaunchedEffect(currentUser?.uid, AppText.locale) {
        if (currentUser != null) com.FreeRave.shredzilla.community.ExerciseCatalogRegistry.syncCommunityCatalog(context)
    }
    LaunchedEffect(Unit) { com.FreeRave.shredzilla.community.ExerciseNames.prepare() }
    // Only the account's own phone may register for its messages, never one that is about to be signed out
    LaunchedEffect(currentUser?.uid, AppText.locale, isAccountPhone) {
        val uid = currentUser?.uid
        if (uid != null && isAccountPhone) {
            com.FreeRave.shredzilla.community.CommunityApprovalNotifier.syncFcmTokenAndLocale(
                context,
                uid,
                AppText.locale.toLanguageTag()
            )
        }
    }

    DisposableEffect(currentUser?.uid, AppText.locale) {
        val uid = currentUser?.uid
        val reg = uid?.let {
            com.FreeRave.shredzilla.community.ExerciseCatalogRegistry.listenUserSubmissions(
                context = context,
                uid = it,
                languageCode = AppText.locale.language
            ) { submissions ->
                val news = com.FreeRave.shredzilla.community.CommunityApprovalNotifier.takeNews(context, submissions)
                if (news != null) {
                    if (news.status == "approved") {
                        com.FreeRave.shredzilla.community.ExerciseCatalogRegistry.syncCommunityCatalog(context, force = true)
                    }
                    celebratingApproval = news
                }
            }
        }
        onDispose { reg?.remove() }
    }

    val searchQuery by mainViewModel.searchQuery.collectAsState()

    // Same shape everywhere an exercise is listed: library, list detail
    fun displayInfoFor(exerciseName: String): ExerciseDisplayInfo {
        val id = exerciseIdOf(exerciseName)
        val lastPerformed = userDataManager.lastPerformedTimestampsMap[id]
        return ExerciseDisplayInfo(
            id = id,
            name = exerciseName,
            lastPerformed = formatLastPerformedTimestamp(lastPerformed),
            lastPerformedMillis = lastPerformed?.toDate()?.time
        )
    }

    val exerciseDisplayList by remember {
        derivedStateOf {
            userDataManager.masterExerciseList.map(::displayInfoFor)
        }
    }

    fun exerciseNameFor(exerciseId: String): String =
        userDataManager.masterExerciseList.find { exerciseIdOf(it) == exerciseId }
            ?: initialGlobalExerciseList.find { it.id == exerciseId }?.name
            ?: catalogNameForId(exerciseId)
            ?: exerciseId.split('_').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

    // Records started with this feature, so older bests are filled in from the loaded history.
    // Only after the records snapshot arrived, or every best would look new.
    LaunchedEffect(exerciseHistory, trainingHistory.recordsLoaded) {
        if (!trainingHistory.recordsLoaded) return@LaunchedEffect
        exerciseHistory.forEach { (exerciseId, sets) ->
            recordsToBackfill(sets, trainingHistory.personalRecords[exerciseId]).forEach { (isPlates, record) ->
                trainingHistory.saveRecord(exerciseId, exerciseNameFor(exerciseId), isPlates, record)
            }
        }
    }

    // A list's exercises in its saved order; ids no longer in the library are skipped
    // Every exercise in a list shows, even one hidden from "My exercises"
    fun exercisesOf(list: UserExerciseList?): List<ExerciseDisplayInfo> =
        list?.exerciseIds.orEmpty().distinct().map { exerciseId -> displayInfoFor(exerciseNameFor(exerciseId)) }

    fun targetSetsOf(list: UserExerciseList?): IntRange? {
        val base = list?.targetSetsMin?.let { min -> min..(list.targetSetsMax ?: min) } ?: return null
        val style = if (proAccess.isPro) activeDeloadPeriod?.style ?: userDataManager.deloadStyle else DeloadStyle.CLASSIC
        return if (weeklyProgress.isDeloadWeek) deloadTargetSets(base, style) else base
    }

    // For custom lists without saved targetSets, apply the exact inferred deload set targets shown in DeloadPlanSheet
    val inferredDeloadTargets: Map<String, IntRange> = remember(
        weeklyProgress.isDeloadWeek,
        exerciseHistory,
        activeDeloadPeriod,
        userDataManager.deloadStyle,
        userDataManager.deloadPeriods,
        userDataManager.deloadWeeks,
        proAccess.isPro,
        todayKey
    ) {
        if (!weeklyProgress.isDeloadWeek) return@remember emptyMap()
        val style = if (proAccess.isPro) activeDeloadPeriod?.style ?: userDataManager.deloadStyle else DeloadStyle.CLASSIC
        exerciseHistory.mapNotNull { (exId, sets) ->
            inferredDeloadTargetSetsForExercise(
                sets = sets,
                style = style,
                periods = userDataManager.deloadPeriods,
                legacyDeloadWeeks = userDataManager.deloadWeeks
            )?.let { exId to it }
        }.toMap()
    }

    fun openExercise(exerciseName: String) {
        bottomBarNavController.navigate(AppRoutes.EXERCISE_DETAIL.replace("{exerciseId}", android.net.Uri.encode(exerciseIdOf(exerciseName))))
    }

    fun toggleExerciseInList(listId: String, exerciseName: String, currentlyInList: Boolean) {
        val exId = exerciseIdOf(exerciseName)
        if (currentlyInList) {
            userDataManager.removeExerciseFromList(listId, exId, currentUser)
        } else {
            val list = userDataManager.userExerciseLists.find { it.id == listId } ?: return
            if (exId !in list.exerciseIds) {
                userDataManager.ensureInLibrary(listOf(exerciseName))
                userDataManager.updateListOrder(listId, list.exerciseIds + exId, currentUser)
            }
        }
    }

    fun createNewListWithExercise(exerciseName: String) {
        userDataManager.ensureInLibrary(listOf(exerciseName))
        bottomBarNavController.navigate("${AppRoutes.CREATE_NEW_LIST}?exerciseId=${exerciseIdOf(exerciseName)}")
    }

    // Any set change makes the progress chart and exercise history stale, so reload them
    fun refreshHistory() {
        currentUser?.uid?.let { mainViewModel.loadHistoricalAnalytics(it, force = true) }
    }

    val workout = mainViewModel.workout
    val badges = mainViewModel.badges
    val healthUid = currentUser?.uid?.takeIf { healthOn }
    val allBadgeStatuses = badges.statuses + com.FreeRave.shredzilla.supplements.accountSupplementBadges(healthUid)
    val badgeCount = allBadgeStatuses.filter { it.badge.category != com.FreeRave.shredzilla.badges.BadgeCategory.EVENTS || it.isEarned }
    val earnedBadgeEmojis = allBadgeStatuses.filter { it.isEarned }
        .sortedWith(compareByDescending<com.FreeRave.shredzilla.badges.BadgeStatus> { it.badge.tier.ordinal }.thenByDescending { it.earnedAtMillis ?: 0L })
        .map { it.badge.emoji }

    // --- Notifications: permission, the on-device snapshot the daily check reads, and taps ---
    val reminderStore = remember { ReminderStore(context) }
    val notificationPermission = rememberNotificationPermission()
    var showNotificationExplainer by remember { mutableStateOf(false) }

    // --- Privacy choices: crash reports and usage stats, and Google's ad consent ---
    var shareDiagnostics by remember { mutableStateOf(Diagnostics.isShared(context)) }
    var askDiagnostics by remember { mutableStateOf(Diagnostics.needsAnswer(context)) }
    fun setShareDiagnostics(shared: Boolean) {
        shareDiagnostics = shared
        askDiagnostics = false
        Diagnostics.setShared(context, shared)
    }
    fun openAdChoices() {
        val activity = context.findActivity() ?: return
        AdConsent.showChoices(activity, userDataManager.userAge) { shown ->
            if (!shown) Toast.makeText(context, AppText.text(R.string.ad_choices_failed), Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(userDataManager.notificationChoices, userDataManager.badgesLoaded) {
        // Until the profile is read these are the defaults, and would move the reminder to their hour
        if (!userDataManager.badgesLoaded) return@LaunchedEffect
        reminderStore.saveChoices(userDataManager.notificationChoices)
        ReminderScheduler.syncDaily(context)
        ReminderScheduler.syncProEnding(context)
    }
    LaunchedEffect(exerciseHistory, trainingHistory.workoutLogs, userDataManager.userExerciseLists, userDataManager.userWeeklyGoalDays,
        userDataManager.weekStartDay, userDataManager.deloadWeeks, userDataManager.deloadPeriods, trainingHistory.measurements, userDataManager.measurementCadence) {
        val lists = userDataManager.userExerciseLists
        val nextList = nextListAfter(trainingHistory.workoutLogs.firstOrNull()?.listName, lists)
        reminderStore.saveSnapshot(
            TrainingSnapshot(
                trainingDays = exerciseHistory.values.flatten().filter { it.setType != SetType.WARMUP }.map { it.dateKey }.toSet(),
                weeklyGoal = userDataManager.userWeeklyGoalDays,
                weekStartDay = userDataManager.weekStartDay,
                deloadWeeks = userDataManager.deloadWeeks,
                deloadPeriods = userDataManager.deloadPeriods,
                lastMeasurementMillis = trainingHistory.measurements.maxOfOrNull { it.takenAtMillis },
                measurementCadenceDays = userDataManager.measurementCadence.days,
                nextListId = nextList?.id,
                nextListName = nextList?.name,
            )
        )
        if (userDataManager.deloadPeriods.isNotEmpty()) {
            ReminderScheduler.syncDaily(context)
        }
    }
    // Keep My Supplements' post-workout trigger in sync with today's completed workouts (including
    // workouts finished before adding a supplement, synced from another phone, or logged without guided mode).
    LaunchedEffect(currentUser?.uid, trainingHistory.workoutLogs, exerciseHistory, workout.session != null) {
        val uid = currentUser?.uid ?: return@LaunchedEffect
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.LocalDate.now(zone)
        val todayKey = dateKeyOf(System.currentTimeMillis())
        val todayLogFinishedAt = trainingHistory.workoutLogs
            .map { it.startedAtMillis + it.durationMillis.coerceAtLeast(0L) }
            .filter { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() == today }
            .maxOrNull()
        val finishedAt = todayLogFinishedAt ?: if (workout.session == null) {
            exerciseHistory.values.flatten()
                .filter { it.dateKey == todayKey && it.setType != SetType.WARMUP }
                .maxOfOrNull { it.timestampMillis }
        } else null
        if (finishedAt != null) {
            com.FreeRave.shredzilla.supplements.SupplementAlerts.syncWorkoutFinish(context, uid, finishedAt, deliver = false)
        }
    }
    LaunchedEffect(userDataManager.adTimeBank.untilMillis, billing.ownsProLifetime) {
        reminderStore.saveProTime(userDataManager.adTimeBank.untilMillis, billing.ownsProLifetime)
        ReminderScheduler.syncProEnding(context)
    }
    // The workout notification's Finish button: save it here, the workout screen then shows the summary
    LaunchedEffect(PendingNavigation.finishWorkout) {
        if (PendingNavigation.finishWorkout) {
            PendingNavigation.finishWorkout = false
            workout.finish()
        }
    }
    // A tapped notification's screen, once the app is up
    LaunchedEffect(PendingNavigation.route) {
        val route = PendingNavigation.route ?: return@LaunchedEffect
        PendingNavigation.route = null
        runCatching { bottomBarNavController.navigate(route) { launchSingleTop = true } }
            .onFailure { Log.w("Notifications", "Can't open $route", it) }
    }
    // A tapped dotsuite.dev/split/{code} App Link or dotshredzilla://split/{code} deep link
    LaunchedEffect(PendingNavigation.splitCode) {
        val code = PendingNavigation.splitCode ?: return@LaunchedEffect
        PendingNavigation.splitCode = null
        importSplitInitialCode = code
        showImportSplitSheet = true
    }

    // The first rest is when the lock-screen timer matters, so that's when to ask for notifications
    fun afterRestStarted(rested: Boolean) {
        if (rested && !notificationPermission.granted && !reminderStore.permissionPrompted) showNotificationExplainer = true
    }

    fun logSet(exName: String, entry: SetEntry, startRest: Boolean = true) = afterRestStarted(workout.logSet(exName, entry, startRest))

    val recordSetAndStartTimerAction: (String, SetEntry) -> Unit = { exName, entry -> logSet(exName, entry) }
    val logWarmUpAction: (String, SetEntry) -> Unit = { exName, entry -> logSet(exName, entry, startRest = false) }

    // A new set starts from the last one logged, so machine exercises stay in plates and the load is
    // ready; the suggestion is the progression step from the last session
    fun prefillFor(exerciseName: String): SetPrefill = workout.prefillFor(exerciseName)

    val navBackStackEntry by bottomBarNavController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    // Only the tab roots show the bar; every pushed page (settings sub-pages, details, editors) hides it
    val showBottomBar = bottomNavItems.any { it.route == currentRoute }

    // One shared backdrop for every tab, so switching tabs never flashes a new background.
    // Screens draw their own status-bar inset (top bars); the bottom bar handles the nav-bar inset.
    val isOnline = rememberIsOnline()
    val effectiveDeloadStyle = if (proAccess.isPro) activeDeloadPeriod?.style ?: userDataManager.deloadStyle else DeloadStyle.CLASSIC
    val effectiveDeloadLoadPct = if (proAccess.isPro) activeDeloadPeriod?.loadPercent ?: userDataManager.deloadLoadPercent else DeloadStyle.CLASSIC.loadPercent
    val effectiveDeloadReturn = effectiveReturnModeFor(
        periods = userDataManager.deloadPeriods,
        todayKey = todayKey,
        fallbackReturnMode = userDataManager.deloadReturnMode,
        isPro = proAccess.isPro
    )
    val deloadState = DeloadState(
        isDeloadActive = weeklyProgress.isDeloadWeek,
        style = effectiveDeloadStyle,
        loadPercent = effectiveDeloadLoadPct,
        returnMode = effectiveDeloadReturn,
        activePeriod = activeDeloadPeriod,
        upcomingPeriod = upcomingDeloadPeriod
    )
    CompositionLocalProvider(LocalProAccess provides proAccess, LocalDeloadState provides deloadState) {
    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0.dp),
            // Pushes content down instead of covering it; the banner takes over the status-bar inset
            topBar = {
                AnimatedVisibility(visible = !isOnline, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    OfflineBanner()
                }
            },
            bottomBar = { if (showBottomBar) AppBottomNavigationBar(navController = bottomBarNavController) }
        ) { innerPadding ->
            NavHost(
                navController = bottomBarNavController,
                startDestination = BottomNavItem.Sets.route,
                modifier = Modifier
                    .padding(innerPadding)
                    .then(if (isOnline) Modifier else Modifier.consumeWindowInsets(WindowInsets.statusBars))
            ) {
                composable(BottomNavItem.Today.route) {
                    TodayScreen(
                        modifier = Modifier.fillMaxSize(),
                        activeDays = activeDays,
                        totalReps = userDataManager.todayTotalReps,
                        userDataManager.todayTotalSets,
                        userDataManager.todayUniqueExercises,
                        userDataManager.todayRecordedSetsList,
                        userDataManager.userUnitSystem,
                        onDateSelected = { selectedDate ->
                            currentUser?.uid?.let { uid ->
                                userDataManager.loadSetsForDate(uid, selectedDate)
                            }
                        },
                        onNavigateToExerciseDetail = ::openExercise,
                        weeklyProgress = weeklyProgress,
                        showDeloadReminder = deloadRecommendation.suggested && (
                            userDataManager.deloadReminderDismissedWeek != weeklyProgress.thisWeekKey ||
                                todayReadiness == com.FreeRave.shredzilla.utils.ReadinessLevel.DRAINED
                            ),
                        onOpenDeloadPlan = { showDeloadPlanSheet = true },
                        onDismissDeloadReminder = {
                            userDataManager.dismissDeloadReminder(weeklyProgress.thisWeekKey, currentUser)
                        },
                        workouts = trainingHistory.workoutLogs,
                        deloadRecommendation = deloadRecommendation,
                        activeDeloadPeriod = activeDeloadPeriod,
                        upcomingDeloadPeriod = upcomingDeloadPeriod,
                        todayReadiness = todayReadiness,
                        onReadinessChange = if (healthOn) { level -> userDataManager.updateTodayReadiness(level, todayKey, currentUser) } else null,
                        deloadOutcome = deloadOutcome,
                        onOpenTraining = { bottomBarNavController.navigate(BottomNavItem.Sets.route) { launchSingleTop = true } },
                        onEditWeeklyGoal = { bottomBarNavController.navigate(AppRoutes.WEEKLY_GOAL_SETTINGS) },
                        firstDayOfWeek = firstDayOfWeek,
                        todayKey = todayKey,
                        supplements = when (healthAccess) {
                            HealthAccess.ALLOWED -> {
                                {
                                    currentUser?.uid?.let { uid ->
                                        com.FreeRave.shredzilla.supplements.SupplementSummaryCard(uid) {
                                            bottomBarNavController.navigate(AppRoutes.SUPPLEMENTS) { launchSingleTop = true }
                                        }
                                    }
                                }
                            }
                            HealthAccess.ASK, HealthAccess.REFUSED -> {
                                { HealthLockedCard(AppText.text(R.string.sup_title), ::openHealthChoice) }
                            }
                            HealthAccess.TOO_YOUNG, null -> null
                        }
                    )
                }
                composable(BottomNavItem.Sets.route) {
                    val activeSession = workout.session?.takeIf { !it.isFinished }

                    SetGraphScreen(
                        exerciseCount = userDataManager.masterExerciseList.size,
                        userExerciseLists = userDataManager.userExerciseLists,
                        userName = currentUser?.displayName,
                        onNavigateToExerciseList = { bottomBarNavController.navigate(AppRoutes.EXERCISE_LIST_SCREEN) },
                        onOpenPrograms = { bottomBarNavController.navigate(AppRoutes.PROGRAMS) },
                        recommendedProgramName = recommendedProgramId(userDataManager.userWeeklyGoalDays)
                            ?.let { id -> workoutPrograms.first { it.id == id }.name },
                        onNavigateToCreateNewList = { bottomBarNavController.navigate(AppRoutes.CREATE_NEW_LIST) },
                        onNavigateToExerciseListDetail = { listId, listName ->
                            bottomBarNavController.navigate(
                                AppRoutes.EXERCISE_LIST_DETAIL
                                    .replace("{listId}", listId)
                                    .replace("{listName}", android.net.Uri.encode(listName)) // "Push/Pull" would break the route
                            )
                        },
                        isTimerRunning = timerManager.isTimerRunning,
                        timerRemainingSeconds = timerManager.timerRemainingSeconds,
                        timerTotalSeconds = timerManager.timerTotalSeconds,
                        onCloseTimer = { timerManager.stopRestTimer() },
                        activeWorkoutName = activeSession?.listName,
                        activeWorkoutStartedAt = activeSession?.startedAt,
                        activeWorkoutCurrentExercise = activeSession?.current?.name,
                        onResumeWorkout = {
                            activeSession?.let { s ->
                                bottomBarNavController.navigate(AppRoutes.WORKOUT.replace("{listId}", s.listId)) {
                                    launchSingleTop = true
                                }
                            }
                        },
                        onOpenImportSplit = {
                            importSplitInitialCode = null
                            showImportSplitSheet = true
                        }
                    )
                }
                composable(BottomNavItem.Progress.route) {
                    val isAnalyticsLoading by mainViewModel.isAnalyticsLoading.collectAsState()
                    ProgressScreen(
                        analyticsGraphData = analyticsData,
                        isAnalyticsLoading = isAnalyticsLoading,
                        workoutCount = trainingHistory.workoutLogs.size,
                        recordCount = trainingHistory.personalRecords.size,
                        measurementCount = trainingHistory.measurements.size,
                        badgeSummary = AppText.text(R.string.text_value_of_value_earned, earnedBadgeEmojis.size, badgeCount.size) + earnedBadgeEmojis.take(4).joinToString("") { " $it" },
                        onOpenHistory = { bottomBarNavController.navigate(AppRoutes.WORKOUT_HISTORY) },
                        onOpenRecords = { bottomBarNavController.navigate(AppRoutes.PERSONAL_RECORDS) },
                        onOpenBody = { bottomBarNavController.navigate(AppRoutes.BODY_MEASUREMENTS) },
                        onOpenStats = { bottomBarNavController.navigate(AppRoutes.STATS) },
                        onOpenBadges = { bottomBarNavController.navigate(AppRoutes.BADGES) }
                    )
                }
                composable(AppRoutes.EXERCISE_LIST_SCREEN) {
                    ExercisesScreen(
                        exercisesDisplayInfo = exerciseDisplayList,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { mainViewModel.updateSearchQuery(it) },
                        onCreateExercise = { name -> userDataManager.ensureInLibrary(listOf(name)) },
                        onNavigateBack = { bottomBarNavController.popBackStack() },
                        onDeleteExercise = { exerciseName -> userDataManager.deleteExerciseFromFirestore(exerciseName) },
                        onRecordExercise = recordSetAndStartTimerAction,
                        prefillFor = ::prefillFor,
                        isTimerRunning = timerManager.isTimerRunning,
                        timerRemainingSeconds = timerManager.timerRemainingSeconds,
                        timerTotalSeconds = timerManager.timerTotalSeconds,
                        onCloseTimer = { timerManager.stopRestTimer() },
                        unitSystem = userDataManager.userUnitSystem,
                        onOpenExercise = ::openExercise,
                        userLists = userDataManager.userExerciseLists,
                        onToggleExerciseInList = ::toggleExerciseInList,
                        onCreateNewListWithExercise = ::createNewListWithExercise,
                        onLogWarmUp = logWarmUpAction,
                        onCreateExerciseWithMeta = { name, chosenMuscle, loadMode, shareWithCommunity, creditName ->
                            userDataManager.saveCustomExercise(name, chosenMuscle, loadMode, currentUser)
                            if (shareWithCommunity) {
                                val uid = currentUser?.uid
                                if (uid != null) {
                                    communityScope.launch {
                                        com.FreeRave.shredzilla.community.ExerciseCatalogRegistry
                                            .submitExerciseSuggestion(
                                                uid = uid,
                                                name = name,
                                                muscle = chosenMuscle,
                                                loadMode = loadMode,
                                                localeTag = AppText.locale.toLanguageTag(),
                                                contributorName = creditName
                                            )
                                            .onSuccess {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    AppText.text(R.string.community_suggest_sent),
                                                    android.widget.Toast.LENGTH_LONG
                                                ).show()
                                            }
                                            .onFailure { err ->
                                                val msg = if (err is com.FreeRave.shredzilla.community.ExerciseCatalogRegistry.PendingLimitExceededException) {
                                                    AppText.text(
                                                        R.string.community_suggest_pending_limit,
                                                        com.FreeRave.shredzilla.community.ExerciseCatalogRegistry.MAX_PENDING_SUBMISSIONS
                                                    )
                                                } else {
                                                    AppText.text(R.string.community_suggest_failed)
                                                }
                                                android.widget.Toast.makeText(
                                                    context,
                                                    msg,
                                                    android.widget.Toast.LENGTH_LONG
                                                ).show()
                                            }
                                    }
                                }
                            }
                        },
                        currentUserUid = currentUser?.uid,
                        contributorName = currentUser?.displayName
                    )
                }
                composable(AppRoutes.SETTINGS) {
                    val currentGender = ThemeManager.currentGenderTheme ?: "Male"
                    val effectiveThemeSetting = ThemeManager.getEffectiveThemeSetting(currentGender, userDataManager.themePreferenceMale, userDataManager.themePreferenceFemale)
                    SettingsScreen(
                        userName = currentUser?.displayName,
                        userEmail = currentUser?.email,
                        profileImagePath = userDataManager.userProfileImageLocalPath,
                        unitSystem = userDataManager.userUnitSystem,
                        lengthUnit = userDataManager.userLengthUnit,
                        themeSetting = effectiveThemeSetting,
                        workoutReminderSetting = userDataManager.userWorkoutReminderSetting,
                        restTimePreference = userDataManager.userRestTimePreference,
                        onNavigateToAccount = { bottomBarNavController.navigate(AppRoutes.ACCOUNT_SETTINGS) },
                        onNavigateToUnitSettings = { bottomBarNavController.navigate(AppRoutes.UNIT_SETTINGS) },
                        onNavigateToWorkoutReminders = { bottomBarNavController.navigate(AppRoutes.WORKOUT_REMINDERS) },
                        onNavigateToDefaultRestTimeSettings = { bottomBarNavController.navigate(AppRoutes.DEFAULT_REST_TIME_SETTINGS) },
                        onNavigateToThemeSettings = { bottomBarNavController.navigate(AppRoutes.THEME_SETTINGS) },
                        proSource = proAccess.source,
                        proRemainingMillis = userDataManager.adTimeBank.remainingMillis(System.currentTimeMillis()),
                        isSupporter = proAccess.isSupporter,
                        onNavigateToPro = proAccess.openPro,
                        onNavigateToSupport = { bottomBarNavController.navigate(AppRoutes.SUPPORT) },
                        badgeEmojis = earnedBadgeEmojis.take(6),
                        badgeCountLabel = "${earnedBadgeEmojis.size}/${badgeCount.size}",
                        onNavigateToBadges = { bottomBarNavController.navigate(AppRoutes.BADGES) },
                        aboutYouSummary = aboutYouSummary(
                            ThemeManager.currentGenderTheme, userDataManager.userAge, userDataManager.userHeightCm.takeIf { healthOn },
                            userDataManager.userBodyWeightKg.takeIf { healthOn }, userDataManager.userUnitSystem, userDataManager.userLengthUnit
                        ),
                        onNavigateToAboutYou = { bottomBarNavController.navigate(AppRoutes.ABOUT_YOU_SETTINGS) },
                        weeklyGoalDays = userDataManager.userWeeklyGoalDays,
                        weekStartDay = userDataManager.weekStartDay,
                        onNavigateToWeeklyGoal = { bottomBarNavController.navigate(AppRoutes.WEEKLY_GOAL_SETTINGS) },
                        onNavigateToHelpFeedback = { bottomBarNavController.navigate(AppRoutes.HELP_FEEDBACK) },
                        shareDiagnostics = shareDiagnostics,
                        onShareDiagnosticsChange = ::setShareDiagnostics,
                        onOpenAdChoices = if (AdConsent.hasChoices(context)) ::openAdChoices else null,
                        healthDataOn = healthOn.takeIf { healthAccess != null && (healthRegion || userDataManager.healthChoice != null) },
                        onOpenHealthChoice = ::openHealthChoice
                    )
                }
                composable(AppRoutes.HELP_FEEDBACK) {
                    HelpFeedbackScreen(
                        userId = currentUser?.uid,
                        userEmail = currentUser?.email,
                        onBack = { bottomBarNavController.popBackStack() }
                    )
                }
                composable(AppRoutes.ACCOUNT_SETTINGS) {
                    val user = firebaseEmailAuthManager.getCurrentUser()
                    AccountScreen(
                        onNavigateBack = { bottomBarNavController.popBackStack() },
                        onSignOut = { signOut() },
                        onNavigateToUpdateUsername = { bottomBarNavController.navigate(AppRoutes.UPDATE_USERNAME) },
                        userEmail = user?.email,
                        userName = user?.displayName,
                        profileImageUrl = userDataManager.userProfileImageLocalPath,
                        isDeletingAccount = mainViewModel.isDeletingAccount,
                        onUpdateProfileImagePathInFirestore = { newPath -> userDataManager.updateProfileImagePathInFirestore(newPath, currentUser) },
                        onDeleteAccount = { onSuccess, onError ->
                            mainViewModel.deleteUserAccount(
                                onSuccess = {
                                    user?.uid?.let { uid ->
                                        com.FreeRave.shredzilla.supplements.SupplementAlerts.stop(context, uid)
                                        // Cloud subcollection users/{uid}/supplements is removed server-side by deleteAccountData.
                                        context.deleteSharedPreferences("supplements_$uid")
                                    }
                                    userDataManager.clearAllListeners()
                                    onSuccess()
                                },
                                onError = onError
                            )
                        }
                    )
                }
                composable(AppRoutes.UPDATE_USERNAME) {
                    val user = firebaseEmailAuthManager.getCurrentUser()
                    UpdateUsernameScreen(
                        onNavigateBack = { bottomBarNavController.popBackStack() }, 
                        currentUsername = user?.displayName,
                        isUpdatingUsername = mainViewModel.isUpdatingUsername,
                        onUpdateUsername = { newUsername, onSuccess, onError ->
                            mainViewModel.updateUsername(newUsername, onSuccess, onError)
                        }
                    )
                }
                composable(AppRoutes.UNIT_SETTINGS) {
                    UnitSettingsScreen(
                        onNavigateBack = { bottomBarNavController.popBackStack() },
                        weightUnit = userDataManager.userUnitSystem,
                        lengthUnit = userDataManager.userLengthUnit,
                        onWeightUnitChange = { unit ->
                            userDataManager.userUnitSystem = unit
                            userDataManager.updateUserSetting(currentUser?.uid, "unitSystem", unit.name)
                        },
                        onLengthUnitChange = { unit ->
                            userDataManager.userLengthUnit = unit
                            userDataManager.updateUserSetting(currentUser?.uid, "lengthUnit", unit.storedValue)
                        }
                    )
                }
                composable(AppRoutes.WORKOUT_REMINDERS) {
                    NotificationSettingsScreen(
                        choices = userDataManager.notificationChoices,
                        hasWeeklyGoal = userDataManager.userWeeklyGoalDays != null,
                        measurementRhythm = userDataManager.measurementCadence.label,
                        onChange = { choices -> userDataManager.updateNotificationChoices(choices, currentUser) },
                        onNavigateBack = { bottomBarNavController.popBackStack() }
                    )
                }
                composable(AppRoutes.DEFAULT_REST_TIME_SETTINGS) {
                    DefaultRestTimeSettingsScreen(userDataManager.userRestTimePreference, { newPreference ->
                        userDataManager.userRestTimePreference = newPreference
                        userDataManager.updateUserSetting(currentUser?.uid, "restTimePreference", newPreference)
                        bottomBarNavController.popBackStack()
                    }, { bottomBarNavController.popBackStack() })
                }
                composable(AppRoutes.ABOUT_YOU_SETTINGS) {
                    AboutYouSettingsScreen(
                        gender = ThemeManager.currentGenderTheme,
                        age = userDataManager.userAge,
                        heightCm = userDataManager.userHeightCm,
                        weightKg = userDataManager.userBodyWeightKg,
                        weightUnit = userDataManager.userUnitSystem,
                        lengthUnit = userDataManager.userLengthUnit,
                        bodyAllowed = healthOn,
                        onSave = { gender, age, heightCm, weightKg ->
                            userDataManager.updateAboutYou(gender, age, heightCm, weightKg, currentUser)
                            // The palette follows the gender, and the device copy used at startup must too
                            ThemeManager.currentGenderTheme = gender
                            currentUser?.uid?.let { mainViewModel.rememberOnboarded(it, gender) }
                            bottomBarNavController.popBackStack()
                        },
                        onNavigateBack = { bottomBarNavController.popBackStack() }
                    )
                }
                composable(AppRoutes.WEEKLY_GOAL_SETTINGS) {
                    WeeklyGoalSettingsScreen(
                        daysPerWeek = userDataManager.userWeeklyGoalDays,
                        weekStartDay = userDataManager.weekStartDay,
                        onSave = { days, nudgeDays, weekStart ->
                            userDataManager.updateWeeklyGoal(days, nudgeDays, currentUser, weekStart)
                            bottomBarNavController.popBackStack()
                        },
                        onNavigateBack = { bottomBarNavController.popBackStack() }
                    )
                }
                composable(AppRoutes.THEME_SETTINGS) {
                    val currentGender = ThemeManager.currentGenderTheme ?: "Male"
                    val currentThemeForGender = if (currentGender == "Male") userDataManager.themePreferenceMale else userDataManager.themePreferenceFemale
                    ThemeSettingsScreen(
                        onNavigateBack = { bottomBarNavController.popBackStack() },
                        currentThemeSetting = currentThemeForGender,
                        onThemeSettingChange = { newThemeSetting ->
                            val fieldToUpdate = if (currentGender == "Male") "themePreferenceMale" else "themePreferenceFemale"
                            if (currentGender == "Male") userDataManager.themePreferenceMale = newThemeSetting else userDataManager.themePreferenceFemale = newThemeSetting
                            ThemeManager.updateThemePreferenceForGender(currentGender, newThemeSetting)
                            userDataManager.updateUserSetting(currentUser?.uid, fieldToUpdate, newThemeSetting.name)
                        },
                        accentTheme = AccentTheme.fromStored(userDataManager.accentThemeKey),
                        onAccentThemeChange = { theme -> userDataManager.updateAccentTheme(theme?.storedValue, currentUser) }
                    )
                }
                composable(
                    route = "${AppRoutes.CREATE_NEW_LIST}?exerciseId={exerciseId}",
                    arguments = listOf(
                        androidx.navigation.navArgument("exerciseId") {
                            type = androidx.navigation.NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { backStackEntry ->
                    val preselectedId = backStackEntry.arguments?.getString("exerciseId").orEmpty()
                    CreateNewListScreen(
                        exerciseNames = userDataManager.masterExerciseList,
                        onNavigateBack = { bottomBarNavController.popBackStack() },
                        onSave = { listName, names ->
                            userDataManager.ensureInLibrary(names)
                            userDataManager.createNewList(listName, names.map(::exerciseIdOf), currentUser)
                            bottomBarNavController.popBackStack()
                        },
                        initialSelectedIds = if (preselectedId.isNotEmpty()) listOf(preselectedId) else emptyList()
                    )
                }
                composable(
                    route = AppRoutes.EXERCISE_LIST_DETAIL,
                    arguments = listOf(
                        androidx.navigation.navArgument("listId") { type = androidx.navigation.NavType.StringType },
                        androidx.navigation.navArgument("listName") { type = androidx.navigation.NavType.StringType }
                    )
                ) { backStackEntry ->
                    val listId = backStackEntry.arguments?.getString("listId") ?: ""
                    val listName = backStackEntry.arguments?.getString("listName") ?: AppText.text(R.string.text_workout_list)

                    val selectedList = userDataManager.userExerciseLists.find { it.id == listId }

                    ExerciseListDetailScreen(
                        // The route arg is the name at navigation time; prefer the live one so a rename shows
                        listName = selectedList?.name ?: listName,
                        exercises = exercisesOf(selectedList),
                        targetSets = targetSetsOf(selectedList),
                        setsDoneToday = setsDoneToday,
                        unitSystem = userDataManager.userUnitSystem,
                        isTimerRunning = timerManager.isTimerRunning,
                        timerRemainingSeconds = timerManager.timerRemainingSeconds,
                        timerTotalSeconds = timerManager.timerTotalSeconds,
                        onCloseTimer = { timerManager.stopRestTimer() },
                        onNavigateBack = { bottomBarNavController.popBackStack() },
                        onEditList = { bottomBarNavController.navigate(AppRoutes.EDIT_LIST_SCREEN.replace("{listId}", listId)) },
                        onDeleteList = {
                            userDataManager.deleteList(listId, currentUser)
                            bottomBarNavController.popBackStack()
                        },
                        onOpenExercise = ::openExercise,
                        onRecordExercise = recordSetAndStartTimerAction,
                        prefillFor = ::prefillFor,
                        onRemoveExercise = { name -> userDataManager.removeExerciseFromList(listId, exerciseIdOf(name), currentUser) },
                        onReorderExercises = { ids -> userDataManager.updateListOrder(listId, ids, currentUser) },
                        onStartWorkout = { bottomBarNavController.navigate(AppRoutes.WORKOUT.replace("{listId}", listId)) },
                        myExercises = userDataManager.masterExerciseList,
                        onAddExercises = { names ->
                            val ids = selectedList?.exerciseIds.orEmpty()
                            val newNames = names.distinctBy(::exerciseIdOf).filter { exerciseIdOf(it) !in ids }
                            if (selectedList != null && newNames.isNotEmpty()) {
                                userDataManager.ensureInLibrary(newNames)
                                userDataManager.updateListOrder(listId, ids + newNames.map(::exerciseIdOf), currentUser)
                            }
                        },
                        onLogWarmUp = logWarmUpAction,
                        exerciseTargetSets = inferredDeloadTargets,
                        onShareList = selectedList?.let { list -> { sharingList = list } }
                    )
                }
                composable(
                    route = AppRoutes.EDIT_LIST_SCREEN,
                    arguments = listOf(androidx.navigation.navArgument("listId") { type = androidx.navigation.NavType.StringType })
                ) { backStackEntry ->
                    val listIdToEdit = backStackEntry.arguments?.getString("listId")
                    val listToEdit = userDataManager.userExerciseLists.find { it.id == listIdToEdit }


                    if (listToEdit != null) {
                        CreateNewListScreen(
                            exerciseNames = userDataManager.masterExerciseList,
                            onNavigateBack = { bottomBarNavController.popBackStack() },
                            onSave = { listName, names ->
                                userDataManager.ensureInLibrary(names)
                                userDataManager.updateList(listToEdit.id, listName, names.map(::exerciseIdOf), currentUser)
                                bottomBarNavController.popBackStack()
                            },
                            isEditing = true,
                            initialName = listToEdit.name,
                            initialSelectedIds = listToEdit.exerciseIds
                        )
                    } else {
                        Log.e("Navigation", "Attempted to edit non-existent list with ID: $listIdToEdit")
                        bottomBarNavController.popBackStack()
                    }
                }
                composable(AppRoutes.PROGRAMS) {
                    ProgramsScreen(
                        recommendedProgramId = recommendedProgramId(userDataManager.userWeeklyGoalDays),
                        // A program counts as added while any of its day lists ("PPL · …") exists
                        addedProgramIds = workoutPrograms.filter { program ->
                            userDataManager.userExerciseLists.any { it.name.startsWith("${program.shortName} · ") }
                        }.map { it.id }.toSet(),
                        onAddProgram = { program, level ->
                            userDataManager.addProgram(program, level, currentUser)
                            Toast.makeText(context, AppText.text(R.string.text_value_added_to_your_lists, catalogText(program.name)), Toast.LENGTH_SHORT).show()
                            bottomBarNavController.popBackStack()
                        },
                        onNavigateBack = { bottomBarNavController.popBackStack() }
                    )
                }
                composable(
                    route = AppRoutes.WORKOUT,
                    arguments = listOf(androidx.navigation.navArgument("listId") { type = androidx.navigation.NavType.StringType })
                ) { backStackEntry ->
                    val listId = backStackEntry.arguments?.getString("listId").orEmpty()
                    val workoutList = userDataManager.userExerciseLists.find { it.id == listId }
                    val listName = workoutList?.name ?: AppText.text(R.string.text_workout)
                    val listExercises = exercisesOf(workoutList)
                    val session = remember(listId) { workout.start(listId, listName, listExercises, targetSetsOf(workoutList), inferredDeloadTargets) }
                    // The list's exercises, unless this workout added, swapped or removed some of its own
                    val sessionExercises = session.exerciseIds?.map { id -> displayInfoFor(exerciseNameFor(id)) } ?: listExercises
                    // Keep the running session in step with edits to the list, after composition
                    SideEffect {
                        session.listName = listName
                        session.exercises = sessionExercises
                        session.targetSets = targetSetsOf(workoutList)
                        session.exerciseTargetSets = inferredDeloadTargets
                    }
                    /** Optionally the list follows too, in the workout's new order. */
                    fun saveToList(alsoInList: Boolean) {
                        val ids = session.exerciseIds ?: return
                        if (alsoInList && workoutList != null) userDataManager.updateListOrder(listId, ids, currentUser)
                    }
                    WorkoutScreen(
                        session = session,
                        exerciseLibrary = userDataManager.masterExerciseList,
                        onAddExercise = { name, alsoInList ->
                            userDataManager.ensureInLibrary(listOf(name))
                            session.addExercise(exerciseIdOf(name))
                            saveToList(alsoInList)
                        },
                        onSwapExercise = { name, keepCurrent, alsoInList ->
                            userDataManager.ensureInLibrary(listOf(name))
                            session.swapCurrent(exerciseIdOf(name), keepCurrent)
                            saveToList(alsoInList)
                        },
                        onRemoveExercise = { index -> session.removeExercise(index) },
                        onUpdateSet = { set, entry -> userDataManager.updateSet(set.dateKey, set.docId, entry, currentUser, onDone = ::refreshHistory) },
                        onDeleteSet = { set -> userDataManager.deleteSet(set.dateKey, set.docId, currentUser, onDone = ::refreshHistory) },
                        history = exerciseHistory,
                        unitSystem = userDataManager.userUnitSystem,
                        isTimerRunning = timerManager.isTimerRunning,
                        timerRemainingSeconds = timerManager.timerRemainingSeconds,
                        timerTotalSeconds = timerManager.timerTotalSeconds,
                        onCloseTimer = { timerManager.stopRestTimer() },
                        prefillFor = ::prefillFor,
                        onRecordSet = { entry -> afterRestStarted(workout.logInWorkout(entry)) },
                        onFinishWorkout = { workout.finish() },
                        onLeave = {
                            workout.end()
                            bottomBarNavController.popBackStack()
                        },
                        onLogWarmUp = logWarmUpAction,
                        isDeloadWeek = weeklyProgress.isDeloadWeek,
                        deloadStyle = effectiveDeloadStyle,
                        deloadLoadPercent = effectiveDeloadLoadPct,
                        deloadWeeks = userDataManager.deloadWeeks,
                        deloadPeriods = userDataManager.deloadPeriods
                    )
                }
                composable(AppRoutes.WORKOUT_HISTORY) {
                    WorkoutHistoryScreen(
                        logs = trainingHistory.workoutLogs,
                        unitSystem = userDataManager.userUnitSystem,
                        onOpenLog = { id -> bottomBarNavController.navigate(AppRoutes.WORKOUT_LOG.replace("{logId}", id)) },
                        onBack = { bottomBarNavController.popBackStack() }
                    )
                }
                composable(
                    route = AppRoutes.WORKOUT_LOG,
                    arguments = listOf(androidx.navigation.navArgument("logId") { type = androidx.navigation.NavType.StringType })
                ) { backStackEntry ->
                    val logId = backStackEntry.arguments?.getString("logId")
                    WorkoutLogScreen(
                        log = trainingHistory.workoutLogs.find { it.id == logId },
                        unitSystem = userDataManager.userUnitSystem,
                        onDelete = {
                            logId?.let(trainingHistory::deleteWorkout)
                            bottomBarNavController.popBackStack()
                        },
                        onBack = { bottomBarNavController.popBackStack() }
                    )
                }
                composable(AppRoutes.PERSONAL_RECORDS) {
                    PersonalRecordsScreen(
                        records = trainingHistory.personalRecords.values.toList(),
                        unitSystem = userDataManager.userUnitSystem,
                        onOpenExercise = ::openExercise,
                        onDeleteRecord = trainingHistory::deleteRecord,
                        onBack = { bottomBarNavController.popBackStack() }
                    )
                }
                composable(AppRoutes.BODY_MEASUREMENTS) {
                    fun openEntry(id: String) = bottomBarNavController.navigate(AppRoutes.MEASUREMENT_ENTRY.replace("{measurementId}", id))
                    HealthGate(healthAccess, AppText.text(R.string.text_body), ::openHealthChoice, { bottomBarNavController.popBackStack() }) {
                        BodyMeasurementsScreen(
                            measurements = trainingHistory.measurements,
                            unitSystem = userDataManager.userUnitSystem,
                            lengthUnit = userDataManager.userLengthUnit,
                            cadence = userDataManager.measurementCadence,
                            onCadenceChange = { userDataManager.updateMeasurementCadence(it, currentUser) },
                            onNew = { openEntry("new") },
                            onOpen = ::openEntry,
                            onBack = { bottomBarNavController.popBackStack() }
                        )
                    }
                }
                composable(
                    route = AppRoutes.MEASUREMENT_ENTRY,
                    arguments = listOf(androidx.navigation.navArgument("measurementId") { type = androidx.navigation.NavType.StringType })
                ) { backStackEntry ->
                    val measurementId = backStackEntry.arguments?.getString("measurementId")
                    val existing = trainingHistory.measurements.find { it.id == measurementId }
                    HealthGate(healthAccess, AppText.text(R.string.text_body), ::openHealthChoice, { bottomBarNavController.popBackStack() }) {
                        MeasurementEntryScreen(
                            existing = existing,
                            // Hints come from the session before this one, or the latest when adding a new one
                            previous = trainingHistory.measurements.firstOrNull {
                                it.id != measurementId && (existing == null || it.takenAtMillis < existing.takenAtMillis)
                            },
                            unitSystem = userDataManager.userUnitSystem,
                            lengthUnit = userDataManager.userLengthUnit,
                            cadence = userDataManager.measurementCadence,
                            onSave = { measurement ->
                                val newWeight = bodyWeightAfterSave(trainingHistory.measurements, measurement)
                                if (trainingHistory.saveMeasurement(measurement)) {
                                    // About you's weight follows the newest body weight logged here
                                    newWeight?.let { userDataManager.updateBodyWeight(it, currentUser) }
                                    bottomBarNavController.popBackStack()
                                } else {
                                    // Stays open, so the typed numbers aren't lost
                                    Toast.makeText(context, AppText.text(R.string.measurement_save_failed), Toast.LENGTH_LONG).show()
                                }
                            },
                            onDelete = existing?.let { entry ->
                                {
                                    bodyWeightAfterDelete(trainingHistory.measurements, entry)
                                        ?.let { userDataManager.updateBodyWeight(it, currentUser) }
                                    trainingHistory.deleteMeasurement(entry.id)
                                    bottomBarNavController.popBackStack()
                                }
                            },
                            onBack = { bottomBarNavController.popBackStack() }
                        )
                    }
                }
                composable(AppRoutes.STATS) {
                    val supplementEntries = currentUser?.uid
                        ?.takeIf { healthOn }
                        ?.let { com.FreeRave.shredzilla.supplements.rememberPlanner(it).second.entries }
                        .orEmpty()
                    StatsScreen(
                        history = exerciseHistory,
                        unitSystem = userDataManager.userUnitSystem,
                        exerciseName = ::exerciseNameFor,
                        onBack = { bottomBarNavController.popBackStack() },
                        workouts = trainingHistory.workoutLogs,
                        deloadWeeks = userDataManager.deloadWeeks,
                        deloadPeriods = userDataManager.deloadPeriods,
                        supplementEntries = supplementEntries,
                        firstDayOfWeek = firstDayOfWeek
                    )
                }
                composable(AppRoutes.SUPPLEMENTS + "?item={item}", arguments = listOf(
                    androidx.navigation.navArgument("item") { type = androidx.navigation.NavType.StringType; nullable = true; defaultValue = null }
                )) { entry ->
                    HealthGate(healthAccess, AppText.text(R.string.sup_title), ::openHealthChoice, { bottomBarNavController.popBackStack() }) {
                        currentUser?.uid?.let { uid -> com.FreeRave.shredzilla.supplements.SupplementScreen(uid,entry.arguments?.getString("item")) { bottomBarNavController.popBackStack() } }
                    }
                }
                composable(AppRoutes.PRO) {
                    ProScreen(
                        proSource = proAccess.source,
                        adTimeBank = userDataManager.adTimeBank,
                        supporterTips = userDataManager.supporterTips,
                        prices = billing.prices,
                        storeAvailable = billing.storeAvailable,
                        onBuy = ::buy,
                        onRestore = {
                            billing.restorePurchases()
                            Toast.makeText(context, AppText.text(R.string.text_checking_google_play_for_your_purchases), Toast.LENGTH_SHORT).show()
                        },
                        userId = currentUser?.uid,
                        userAge = userDataManager.userAge,
                        onBack = { bottomBarNavController.popBackStack() },
                        onOpenSupport = { bottomBarNavController.navigate(AppRoutes.SUPPORT) { launchSingleTop = true } }
                    )
                }
                composable(AppRoutes.BADGES) {
                    BadgesScreen(
                        statuses = badges.statuses + com.FreeRave.shredzilla.supplements.accountSupplementBadges(healthUid),
                        unitSystem = userDataManager.userUnitSystem,
                        onBack = { bottomBarNavController.popBackStack() }
                    )
                }
                composable(AppRoutes.SUPPORT) {
                    SupportScreen(
                        supporterTips = userDataManager.supporterTips,
                        prices = billing.prices,
                        onBuy = ::buy,
                        onOpenPro = proAccess.openPro,
                        onBack = { bottomBarNavController.popBackStack() }
                    )
                }
                composable(
                    route = AppRoutes.EXERCISE_DETAIL,
                    arguments = listOf(androidx.navigation.navArgument("exerciseId") { type = androidx.navigation.NavType.StringType })
                ) { backStackEntry ->
                    val exerciseId = backStackEntry.arguments?.getString("exerciseId").orEmpty()
                    val builtIn = initialGlobalExerciseList.find { it.id == exerciseId }
                    // Library name first, then built-in, catalog spelling ("Pull-Up"), or a readable version of the id
                    val exerciseName = exerciseNameFor(exerciseId)
                    val isHistoryLoading by mainViewModel.isAnalyticsLoading.collectAsState()

                    ExerciseDetailScreen(
                        exerciseName = exerciseName,
                        info = builtIn,
                        history = exerciseHistory[exerciseId].orEmpty(),
                        volumeTrend = analyticsData[exerciseId].orEmpty(),
                        isLoading = isHistoryLoading,
                        unitSystem = userDataManager.userUnitSystem,
                        onBack = { bottomBarNavController.popBackStack() },
                        onRecordSet = { entry -> recordSetAndStartTimerAction(exerciseName, entry) },
                        onUpdateSet = { set, entry ->
                            userDataManager.updateSet(set.dateKey, set.docId, entry, currentUser, onDone = ::refreshHistory)
                        },
                        onDeleteSet = { set -> userDataManager.deleteSet(set.dateKey, set.docId, currentUser, onDone = ::refreshHistory) },
                        userLists = userDataManager.userExerciseLists,
                        onToggleExerciseInList = ::toggleExerciseInList,
                        onCreateNewListWithExercise = ::createNewListWithExercise,
                        customRestSeconds = userDataManager.exerciseRestTimes[exerciseId],
                        onSetCustomRestSeconds = { secs -> userDataManager.setExerciseRestTime(exerciseId, secs, currentUser) },
                        bodyWeightKg = userDataManager.userBodyWeightKg.takeIf { healthOn },
                        gender = ThemeManager.currentGenderTheme,
                        onLogWarmUp = { entry -> logSet(exerciseName, entry, startRest = false) },
                        deloadWeeks = userDataManager.deloadWeeks,
                        deloadPeriods = userDataManager.deloadPeriods,
                        isDeloadWeek = weeklyProgress.isDeloadWeek,
                        deloadStyle = effectiveDeloadStyle,
                        deloadLoadPercent = effectiveDeloadLoadPct,
                        deloadReturnMode = effectiveDeloadReturn,
                        todayKey = todayKey
                    )
                }
            }
        }
        // A record first, then any badge it unlocked
        PrCelebrationBanner(
            celebration = workout.celebration ?: badges.celebration,
            onDismiss = { if (workout.celebration != null) workout.celebration = null else badges.dismissCelebration() },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
    if (showDeloadPlanSheet) {
        DeloadPlanSheet(
            history = exerciseHistory,
            exerciseNameOf = ::exerciseNameFor,
            unitSystem = userDataManager.userUnitSystem,
            activePeriod = activeDeloadPeriod,
            upcomingPeriod = upcomingDeloadPeriod,
            isDeloadActive = weeklyProgress.isDeloadWeek,
            initialStyle = effectiveDeloadStyle,
            initialLoadPercent = effectiveDeloadLoadPct,
            initialReturnMode = effectiveDeloadReturn,
            deloadCycleWeeks = if (proAccess.isPro) userDataManager.deloadCycleWeeks else com.FreeRave.shredzilla.utils.DELOAD_EVERY_WEEKS,
            deloadPeriods = userDataManager.deloadPeriods,
            legacyDeloadWeeks = userDataManager.deloadWeeks,
            onStartOrUpdatePeriod = { period ->
                userDataManager.startDeloadPeriod(period, currentUser, todayKey)
                android.widget.Toast.makeText(context, AppText.text(
                    if (period.startDate > todayKey) R.string.deload_saved_scheduled else R.string.deload_saved_active,
                    if (period.startDate > todayKey) com.FreeRave.shredzilla.screens.today.formatDeloadWindow(period)
                    else com.FreeRave.shredzilla.screens.today.formatDeloadDate(period.endDate)
                ), android.widget.Toast.LENGTH_LONG).show()
            },
            onEndActiveDeload = {
                userDataManager.endActiveDeloadEarly(todayKey, currentUser)
                android.widget.Toast.makeText(context, AppText.text(R.string.deload_saved_ended), android.widget.Toast.LENGTH_LONG).show()
            },
            onCancelUpcomingDeload = { startDate ->
                userDataManager.cancelUpcomingDeload(startDate, currentUser)
                android.widget.Toast.makeText(context, AppText.text(R.string.deload_saved_cancelled), android.widget.Toast.LENGTH_LONG).show()
            },
            onDeloadCycleChange = { weeks -> userDataManager.updateDeloadCycleWeeks(weeks, currentUser) },
            onDismiss = { showDeloadPlanSheet = false },
            firstDayOfWeek = firstDayOfWeek
        )
    }
    sharingList?.let { listToShare ->
        val splitExercises = remember(listToShare, userDataManager.masterExerciseList) {
            listToShare.exerciseIds.map { exId ->
                val exName = exerciseNameFor(exId)
                val muscle = com.FreeRave.shredzilla.utils.muscleOf(exId)
                    .takeIf { it in com.FreeRave.shredzilla.community.ExerciseCatalogRegistry.validMuscles }
                com.FreeRave.shredzilla.community.SharedSplitExercise(id = exId, name = exName, muscle = muscle)
            }
        }
        com.FreeRave.shredzilla.community.ShareSplitSheet(
            uid = currentUser?.uid,
            listId = listToShare.id,
            splitTitle = listToShare.name,
            exercises = splitExercises,
            targetSets = targetSetsOf(listToShare),
            creatorName = currentUser?.displayName,
            onDismiss = { sharingList = null }
        )
    }
    if (showImportSplitSheet) {
        com.FreeRave.shredzilla.community.ImportSplitSheet(
            uid = currentUser?.uid,
            initialCode = importSplitInitialCode,
            onImport = { split ->
                split.exercises.forEach { ex ->
                    val muscle = ex.muscle
                    if (muscle != null && com.FreeRave.shredzilla.models.catalogNameForId(ex.id) == null) {
                        userDataManager.saveCustomExercise(
                            ex.name,
                            muscle,
                            com.FreeRave.shredzilla.community.ExerciseLoadMode.WEIGHT,
                            currentUser
                        )
                    } else {
                        userDataManager.ensureInLibrary(listOf(ex.name))
                    }
                }
                userDataManager.createNewList(
                    listName = split.title,
                    selectedExerciseIds = split.exercises.map { it.id },
                    currentUser = currentUser,
                    targetSets = split.targetSetsRange
                )
                showImportSplitSheet = false
                importSplitInitialCode = null
                android.widget.Toast.makeText(
                    context,
                    AppText.text(R.string.split_imported_toast, split.title),
                    android.widget.Toast.LENGTH_LONG
                ).show()
            },
            onDismiss = {
                showImportSplitSheet = false
                importSplitInitialCode = null
            }
        )
    }
    celebratingApproval?.let { approvedSub ->
        com.FreeRave.shredzilla.community.ExerciseApprovedCelebrationDialog(
            submission = approvedSub,
            onViewCommunity = {
                celebratingApproval = null
                PendingNavigation.openExercisesCommunityTab = true
                bottomBarNavController.navigate(AppRoutes.EXERCISE_LIST_SCREEN) {
                    launchSingleTop = true
                }
            },
            onDismiss = { celebratingApproval = null }
        )
    }
    if (ActiveDevice.leaving) {
        GlassDialog(
            title = AppText.text(R.string.account_moved_title),
            message = AppText.text(R.string.account_moved_saving),
            confirmText = AppText.text(R.string.text_ok),
            dismissText = null,
            confirmLoading = true, // nothing to tap: it closes when everything is saved
            onConfirm = {},
            onDismiss = {}
        )
    }
    if (ActiveDevice.tookOver && !ActiveDevice.leaving && celebratingApproval == null && healthStep == HealthStep.NONE) {
        GlassDialog(
            title = AppText.text(R.string.account_took_over_title),
            message = AppText.text(R.string.account_took_over_body),
            confirmText = AppText.text(R.string.text_ok),
            dismissText = null,
            icon = rememberVectorPainter(Icons.Filled.PhonelinkLock),
            onConfirm = { ActiveDevice.tookOver = false },
            onDismiss = { ActiveDevice.tookOver = false }
        )
    }
    HealthDataDialogs(
        step = healthStep,
        busy = healthBusy,
        onAllow = {
            userDataManager.saveHealthChoice(true, currentUser)
            healthStep = HealthStep.NONE
        },
        onRefuse = ::refuseHealthData,
        onDelete = ::deleteHealthData,
        onDismiss = { healthStep = HealthStep.NONE }
    )
    // Waits for the profile: someone too young to agree isn't asked, and reporting stays off for them
    if (askDiagnostics && healthStep == HealthStep.NONE && userDataManager.badgesLoaded && !AdConsent.isUnderAgeOfConsent(userDataManager.userAge)) {
        DiagnosticsQuestion(onAnswer = ::setShareDiagnostics)
    }
    if (showNotificationExplainer) {
        GlassDialog(
            title = AppText.text(R.string.text_turn_on_notifications),
            message = AppText.text(R.string.text_then_the_rest_timer_shows_on_your_lock_screen_and_buzzes_when_it),
            confirmText = AppText.text(R.string.text_turn_on),
            dismissText = AppText.text(R.string.text_not_now),
            onConfirm = {
                showNotificationExplainer = false
                notificationPermission.request()
            },
            onDismiss = {
                showNotificationExplainer = false
                reminderStore.permissionPrompted = true
            }
        )
    }
    billingMessage?.let { (title, message) ->
        GlassDialog(
            title = title,
            message = message,
            confirmText = AppText.text(R.string.text_nice),
            onConfirm = { billingMessage = null },
            onDismiss = { billingMessage = null },
            dismissText = AppText.text(R.string.text_close)
        )
    }
    }
}

// This function might also be moved to a utils package or within UserDataManager if it's only used with its data
internal fun formatLastPerformedTimestamp(timestamp: Timestamp?): String? {
    if (timestamp == null) return null
    val today = Calendar.getInstance(); val lastPerformedDate = Calendar.getInstance().apply { time = timestamp.toDate() }
    today.set(Calendar.HOUR_OF_DAY, 0); today.set(Calendar.MINUTE, 0); today.set(Calendar.SECOND, 0); today.set(Calendar.MILLISECOND, 0)
    lastPerformedDate.set(Calendar.HOUR_OF_DAY, 0); lastPerformedDate.set(Calendar.MINUTE, 0); lastPerformedDate.set(Calendar.SECOND, 0); lastPerformedDate.set(Calendar.MILLISECOND, 0)
    val diffInDays = TimeUnit.MILLISECONDS.toDays(today.timeInMillis - lastPerformedDate.timeInMillis).toInt()
    return when (diffInDays) { 0 -> AppText.text(R.string.text_today); 1 -> AppText.text(R.string.text_yesterday); else -> AppText.text(R.string.text_value_days_ago, diffInDays) }
}

/**
 * The list to suggest after a workout on [lastListName]: the next day of the same split
 * ("Split · Back" after "Split · Chest"), wrapping around; the same list otherwise; the first
 * list when there's no workout yet. [lists] is in display order, which keeps split days in order.
 */
internal fun nextListAfter(lastListName: String?, lists: List<UserExerciseList>): UserExerciseList? {
    if (lastListName == null) return lists.firstOrNull()
    val last = lists.find { it.name == lastListName } ?: return lists.firstOrNull()
    val prefix = last.name.substringBefore(" · ", missingDelimiterValue = "").takeIf { it.isNotEmpty() } ?: return last
    val days = lists.filter { it.name.startsWith("$prefix · ") }
    return days.getOrNull((days.indexOf(last) + 1) % days.size)
}

/**
 * Emits today's `yyyy-MM-dd` key and automatically updates at local midnight AND whenever the app
 * resumes to the foreground, so scheduled/ending deload windows and daily progress never go stale.
 */
@Composable
private fun rememberLiveTodayKey(): String {
    var todayKey by remember { mutableStateOf(dateKeyOf(System.currentTimeMillis())) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val current = dateKeyOf(System.currentTimeMillis())
                if (current != todayKey) todayKey = current
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(todayKey) {
        val now = Calendar.getInstance()
        val nextMidnight = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 1)
            set(Calendar.MILLISECOND, 0)
        }
        val waitMs = (nextMidnight.timeInMillis - now.timeInMillis).coerceAtLeast(1_000L)
        delay(waitMs)
        todayKey = dateKeyOf(System.currentTimeMillis())
    }
    return todayKey
}
