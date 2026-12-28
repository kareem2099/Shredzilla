package com.FreeRave.shredzilla.navigation

import com.FreeRave.shredzilla.services.ActiveDevice
import com.FreeRave.shredzilla.services.HealthData
import com.FreeRave.shredzilla.ui.glass.GlassDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.FreeRave.shredzilla.services.PrivacyRegion
import com.google.firebase.firestore.FieldValue
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import android.util.Log
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.auth.*
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.onboarding.*
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.ui.theme.ThemeManager
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

import androidx.lifecycle.viewmodel.compose.viewModel
import com.FreeRave.shredzilla.viewmodels.MainViewModel

private val onboardingSteps = setOf(
    AppRoutes.GENDER_SELECTION,
    AppRoutes.PHYSICAL_DETAILS,
    AppRoutes.REST_TIME_SELECTION,
    AppRoutes.WEEKLY_GOAL_SELECTION
)

@Composable
fun AppNavigationHost(
    navController: NavHostController,
    startDestination: String,
    firebaseEmailAuthManager: FirebaseEmailPasswordAuth,
    firebaseGoogleAuthManager: FirebaseGoogleAuth,
    mainViewModel: MainViewModel = viewModel()
) {
    var isLoading by rememberSaveable { mutableStateOf(false) }
    var isGoogleLoading by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    // Email and Google sign-in finish the same way: read the profile to find where the user
    // belongs, go there, then run afterRouting (Google saves its profile fields only after that
    // read). Each button keeps its own spinner until routing is done.
    fun signIn(
        isGoogle: Boolean = false,
        silentFailure: (Throwable) -> Boolean = { false },
        afterRouting: (FirebaseUser) -> Unit = {},
        attempt: suspend () -> Result<FirebaseUser>,
    ) {
        if (isLoading || isGoogleLoading) return // double-tap guard
        if (isGoogle) isGoogleLoading = true else isLoading = true
        mainViewModel.viewModelScope.launch {
            try {
                attempt()
                    .onSuccess { user ->
                        ActiveDevice.signedIn(context, user.uid)
                        // Signed in: go in even if the profile can't be read yet. A brand-new account
                        // starts onboarding; a returning one opens the app and syncs when it can.
                        val isNew = user.metadata?.let { kotlin.math.abs(it.lastSignInTimestamp - it.creationTimestamp) < 10_000 } ?: false
                        val dest = mainViewModel.resolveStartDestination(user.uid).getOrElse {
                            if (isNew) AppRoutes.ONBOARDING else AppRoutes.FITNESS_MAIN
                        }
                        afterRouting(user)
                        navController.navigate(dest) {
                            popUpTo(navController.graph.id) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                    .onFailure { e ->
                        if (!silentFailure(e)) Toast.makeText(context, AuthErrorMapper.getMessage(e), Toast.LENGTH_LONG).show()
                    }
            } finally {
                if (isGoogle) isGoogleLoading = false else isLoading = false
            }
        }
    }

    // Back navigation across onboarding steps — also works when resuming mid-way with an empty back stack
    fun navigateBackOnboarding(currentStep: String, previousStep: String) {
        if (navController.previousBackStackEntry != null) {
            navController.popBackStack()
        } else {
            navController.navigate(previousStep) {
                popUpTo(currentStep) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    // Every onboarding step saves its answers the same way: guard double taps, write, then advance.
    // On failure the user stays on the step so they can retry.
    fun saveOnboardingStep(data: Map<String, Any>, onSaved: () -> Unit) {
        val userId = firebaseEmailAuthManager.getCurrentUser()?.uid ?: return
        if (isLoading) return
        isLoading = true
        mainViewModel.viewModelScope.launch {
            val result = firebaseEmailAuthManager.updateUserOnboardingData(userId, data)
            isLoading = false
            if (result.isSuccess) onSaved()
            else Toast.makeText(context, AuthErrorMapper.getMessage(result.exceptionOrNull()), Toast.LENGTH_SHORT).show()
        }
    }

    // ShredzillaTheme no longer takes genderTheme or darkTheme directly
    ShredzillaTheme { 
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            // NavHost can only start on a direct child, so resuming onboarding mid-way (e.g. after the app
            // was closed on step 3) starts the onboarding graph itself at that step
            val resumedOnboardingStep = startDestination.takeIf { it in onboardingSteps }
            NavHost(
                navController = navController,
                startDestination = if (resumedOnboardingStep != null) AppRoutes.ONBOARDING else startDestination
            ) {
                navigation(startDestination = AppRoutes.LOGIN, route = AppRoutes.AUTH) {
                    composable(AppRoutes.LOGIN) {
                        if (ActiveDevice.movedAway) {
                            GlassDialog(
                                title = AppText.text(R.string.account_moved_title),
                                message = AppText.text(R.string.account_moved_body),
                                confirmText = AppText.text(R.string.text_ok),
                                dismissText = null,
                                icon = rememberVectorPainter(Icons.Filled.PhonelinkLock),
                                onConfirm = { ActiveDevice.movedAway = false },
                                onDismiss = { ActiveDevice.movedAway = false }
                            )
                        }
                        LoginScreen(
                            onLoginClick = { email, password ->
                                signIn { firebaseEmailAuthManager.signInUser(email, password) }
                            },
                            // Cancelling the Google sheet isn't an error worth a toast (locale-independent type check)
                            onGoogleSignInClick = { signIn(
                                isGoogle = true,
                                silentFailure = { it is GetCredentialCancellationException },
                                afterRouting = firebaseGoogleAuthManager::saveProfile,
                            ) { firebaseGoogleAuthManager.signInWithGoogle() } },
                            onNavigateToRegister = { navController.navigate(AppRoutes.REGISTER) },
                            onNavigateToForgotPassword = { navController.navigate(AppRoutes.FORGOT_PASSWORD) },
                            isLoading = isLoading,
                            isGoogleLoading = isGoogleLoading
                        )
                    }
                    composable(AppRoutes.REGISTER) {
                        RegisterScreen(
                            onRegisterClick = { name, email, password, _ ->
                                if (isLoading) return@RegisterScreen  // double-tap guard
                                isLoading = true                      // set synchronously before launch
                                mainViewModel.viewModelScope.launch {
                                    val result = firebaseEmailAuthManager.createUser(name, email, password)
                                    if (result.isSuccess) {
                                        result.getOrNull()?.let { ActiveDevice.signedIn(context, it.uid) }
                                        ThemeManager.currentGenderTheme = null
                                        navController.navigate(AppRoutes.ONBOARDING) {
                                            popUpTo(navController.graph.id) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    } else {
                                        Toast.makeText(
                                            context,
                                            AuthErrorMapper.getMessage(result.exceptionOrNull()),
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                    isLoading = false
                                }
                            },
                            onNavigateToLogin = { navController.popBackStack() },
                            isLoading = isLoading
                        )
                    }
                    composable(AppRoutes.FORGOT_PASSWORD) {
                        var isEmailSent by rememberSaveable { mutableStateOf(false) }
                        ForgotPasswordScreen(
                            onSendResetEmail = { email ->
                                if (isLoading) return@ForgotPasswordScreen  // double-tap guard
                                isLoading = true                             // set synchronously before launch
                                val wasAlreadySent = isEmailSent
                                mainViewModel.viewModelScope.launch {
                                    val result = firebaseEmailAuthManager.sendPasswordResetEmail(email)
                                    if (result.isSuccess) {
                                        isEmailSent = true
                                        if (wasAlreadySent) {
                                            Toast.makeText(
                                                context,
                                                AppText.text(
                                                    R.string.text_we_sent_a_reset_link_to_value_follow_it_to_set_a_new_password,
                                                    email
                                                ),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    } else {
                                        Toast.makeText(
                                            context,
                                            AuthErrorMapper.getMessage(result.exceptionOrNull()),
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                    isLoading = false
                                }
                            },
                            onNavigateBack = { navController.popBackStack() },
                            isLoading = isLoading,
                            isEmailSent = isEmailSent
                        )
                    }
                } // end auth navigation

                navigation(startDestination = resumedOnboardingStep ?: AppRoutes.GENDER_SELECTION, route = AppRoutes.ONBOARDING) {
                    composable(AppRoutes.GENDER_SELECTION) {
                        GenderSelectionScreen(
                            isLoading = isLoading,
                            onSignOut = {
                                if (isLoading) return@GenderSelectionScreen
                                isLoading = true
                                mainViewModel.viewModelScope.launch {
                                    try {
                                        firebaseEmailAuthManager.signOut()
                                        firebaseGoogleAuthManager.signOut()
                                        mainViewModel.clearSession()
                                        mainViewModel.updateStartDestination(AppRoutes.AUTH)
                                        navController.navigate(AppRoutes.AUTH) {
                                            popUpTo(navController.graph.id) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            },
                            onGenderSelected = { gender ->
                                ThemeManager.currentGenderTheme = gender
                                saveOnboardingStep(mapOf("gender" to gender)) {
                                    navController.navigate(AppRoutes.PHYSICAL_DETAILS)
                                }
                            }
                        )
                    }
                    composable(AppRoutes.PHYSICAL_DETAILS) {
                        val mustAskHealth = remember { PrivacyRegion.mustAskFirst(context) }
                        PhysicalDetailsScreen(
                            isLoading = isLoading,
                            mustAskHealth = mustAskHealth,
                            onBack = { navigateBackOnboarding(AppRoutes.PHYSICAL_DETAILS, AppRoutes.GENDER_SELECTION) },
                            onDetailsSubmitted = { age, heightCm, weightKg, weightUnit, lengthUnit, healthAnswer ->
                                // Height/weight have always been stored as doubles, in cm and kg; the
                                // units picked here become the account's units
                                val details = buildMap<String, Any> {
                                    put("age", age)
                                    // Null means not allowed: coming back to say no, or to a younger age,
                                    // also removes what an earlier yes on this page saved
                                    put("height", heightCm?.toDouble() ?: FieldValue.delete())
                                    put("weight", weightKg?.toDouble() ?: FieldValue.delete())
                                    put("unitSystem", weightUnit.name)
                                    put("lengthUnit", lengthUnit.storedValue)
                                    if (mustAskHealth) {
                                        put(HealthData.FIELD_CONSENT, healthAnswer ?: FieldValue.delete())
                                        put(HealthData.FIELD_CONSENT_AT, if (healthAnswer != null) FieldValue.serverTimestamp() else FieldValue.delete())
                                    }
                                }
                                saveOnboardingStep(details) { navController.navigate(AppRoutes.REST_TIME_SELECTION) }
                            }
                        )
                    }
                    composable(AppRoutes.REST_TIME_SELECTION) {
                        RestTimeScreen(
                            isLoading = isLoading,
                            onBack = { navigateBackOnboarding(AppRoutes.REST_TIME_SELECTION, AppRoutes.PHYSICAL_DETAILS) },
                            onRestTimeSelected = { restTime ->
                                // No exercise picking here: My exercises fill themselves from the first workout on
                                saveOnboardingStep(mapOf("restTimePreference" to restTime)) {
                                    navController.navigate(AppRoutes.WEEKLY_GOAL_SELECTION)
                                }
                            }
                        )
                    }
                    composable(AppRoutes.WEEKLY_GOAL_SELECTION) {
                        WeeklyGoalScreen(
                            isLoading = isLoading,
                            onBack = { navigateBackOnboarding(AppRoutes.WEEKLY_GOAL_SELECTION, AppRoutes.REST_TIME_SELECTION) },
                            onWeeklyGoalSelected = { frequency, nudgeDays ->
                                saveOnboardingStep(mapOf("weeklyGoalFrequency" to frequency, "nudgeDays" to nudgeDays)) {
                                    firebaseEmailAuthManager.getCurrentUser()?.uid?.let { uid ->
                                        mainViewModel.rememberOnboarded(uid, ThemeManager.currentGenderTheme)
                                    }
                                    navController.navigate(AppRoutes.FITNESS_MAIN) {
                                        popUpTo(navController.graph.id) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            }
                        )
                    }
                }

                composable(AppRoutes.FITNESS_MAIN) {
                    MainAppContainer(
                        mainNavController = navController,
                        firebaseEmailAuthManager = firebaseEmailAuthManager, // Explicitly matching param name
                        firebaseGoogleAuthManager = firebaseGoogleAuthManager // Explicitly matching param name
                    )
                }
            }  // end NavHost
        }
    }
}

// MainAppScaffold has been moved to MainAppContainer.kt
// Ensure MainAppContainer is imported and used in AppNavigationHost where MainAppScaffold was.
