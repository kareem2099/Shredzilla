package com.FreeRave.shredzilla.navigation

import com.FreeRave.shredzilla.localization.catalogText

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class BottomNavItem(val route: String, private val labelText: String, val icon: ImageVector) {
    val label: String get() = catalogText(labelText)

    object Sets : BottomNavItem(AppRoutes.SETS, "Workout", Icons.Filled.FitnessCenter)
    object Today : BottomNavItem("today_screen", "Today", Icons.Filled.CalendarToday)
    object Progress : BottomNavItem(AppRoutes.PROGRESS, "Progress", Icons.Filled.Insights)
    object Settings : BottomNavItem(AppRoutes.SETTINGS, "Settings", Icons.Filled.Settings)
}

val bottomNavItems = listOf(BottomNavItem.Sets, BottomNavItem.Today, BottomNavItem.Progress, BottomNavItem.Settings)
