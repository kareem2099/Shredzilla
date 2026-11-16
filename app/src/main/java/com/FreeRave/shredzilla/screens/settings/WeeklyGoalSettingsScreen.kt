package com.FreeRave.shredzilla.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import com.FreeRave.shredzilla.onboarding.WeeklyGoalPicker
import com.FreeRave.shredzilla.onboarding.nudgeDaysFor
import com.FreeRave.shredzilla.ui.glass.GlassFootnote
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.glass.GlassSubpageScaffold
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme

private const val DEFAULT_DAYS_PER_WEEK = 3

/** The weekly goal from onboarding: days per week, which also sets the inactivity nudge. */
@Composable
fun WeeklyGoalSettingsScreen(
    daysPerWeek: Int?,
    onSave: (daysPerWeek: Int, nudgeDays: Int) -> Unit,
    onNavigateBack: () -> Unit
) {
    var chosen by rememberSaveable { mutableIntStateOf(daysPerWeek ?: DEFAULT_DAYS_PER_WEEK) }

    GlassSubpageScaffold(
        title = "Weekly goal",
        eyebrow = "Settings",
        onBack = onNavigateBack,
        bottomBar = { GlassPrimaryButton(text = "Save", onClick = { onSave(chosen, nudgeDaysFor(chosen)) }) }
    ) {
        WeeklyGoalPicker(chosen, onSelect = { chosen = it })
        GlassFootnote("Your streak and the weekly goal card on Today follow this goal.")
    }
}

@Preview
@Composable
private fun WeeklyGoalSettingsPreview() {
    ShredzillaTheme {
        WeeklyGoalSettingsScreen(daysPerWeek = 4, onSave = { _, _ -> }, onNavigateBack = {})
    }
}
