package com.FreeRave.shredzilla.screens.settings

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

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
        title = AppText.text(R.string.text_weekly_goal),
        eyebrow = AppText.text(R.string.text_settings),
        onBack = onNavigateBack,
        bottomBar = { GlassPrimaryButton(text = AppText.text(R.string.text_save), onClick = { onSave(chosen, nudgeDaysFor(chosen)) }) }
    ) {
        WeeklyGoalPicker(chosen, onSelect = { chosen = it })
        GlassFootnote(AppText.text(R.string.text_your_streak_and_the_weekly_goal_card_on_today_follow_this_goal))
    }
}

@Preview
@Composable
private fun WeeklyGoalSettingsPreview() {
    ShredzillaTheme {
        WeeklyGoalSettingsScreen(daysPerWeek = 4, onSave = { _, _ -> }, onNavigateBack = {})
    }
}
