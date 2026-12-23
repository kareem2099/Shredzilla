package com.FreeRave.shredzilla.screens.settings

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.onboarding.WeeklyGoalPicker
import com.FreeRave.shredzilla.onboarding.nudgeDaysFor
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassFootnote
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.glass.GlassSubpageScaffold
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.utils.WeekStartDay
import java.text.SimpleDateFormat
import java.util.Calendar

private const val DEFAULT_DAYS_PER_WEEK = 3

fun WeekStartDay.localizedLabel(): String = when (this) {
    WeekStartDay.AUTO -> AppText.text(R.string.week_start_auto)
    WeekStartDay.SATURDAY -> AppText.text(R.string.week_start_saturday)
    WeekStartDay.SUNDAY -> AppText.text(R.string.week_start_sunday)
    WeekStartDay.MONDAY -> AppText.text(R.string.week_start_monday)
}

/** The weekly goal from onboarding: days per week, inactivity nudge, and week start day. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeklyGoalSettingsScreen(
    daysPerWeek: Int?,
    weekStartDay: WeekStartDay = WeekStartDay.AUTO,
    onSave: (daysPerWeek: Int, nudgeDays: Int, weekStartDay: WeekStartDay) -> Unit,
    onNavigateBack: () -> Unit
) {
    val palette = MaterialTheme.glass
    var chosen by rememberSaveable { mutableIntStateOf(daysPerWeek ?: DEFAULT_DAYS_PER_WEEK) }
    var chosenWeekStart by rememberSaveable { mutableStateOf(weekStartDay) }
    val autoDefaultDayName = remember(AppText.locale) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        SimpleDateFormat("EEEE", AppText.locale).format(cal.time)
    }

    GlassSubpageScaffold(
        title = AppText.text(R.string.text_weekly_goal),
        eyebrow = AppText.text(R.string.text_settings),
        onBack = onNavigateBack,
        bottomBar = {
            GlassPrimaryButton(
                text = AppText.text(R.string.text_save),
                onClick = { onSave(chosen, nudgeDaysFor(chosen), chosenWeekStart) }
            )
        }
    ) {
        WeeklyGoalPicker(chosen, onSelect = { chosen = it })
        GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = AppText.text(R.string.week_start_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.content
            )
            Text(
                text = AppText.text(R.string.week_start_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentMuted
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WeekStartDay.entries.forEach { option ->
                    GlassFilterChip(
                        text = option.localizedLabel(),
                        selected = chosenWeekStart == option,
                        onClick = { chosenWeekStart = option }
                    )
                }
            }
            if (chosenWeekStart == WeekStartDay.AUTO) {
                Text(
                    text = AppText.text(R.string.week_start_auto_hint, autoDefaultDayName),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.contentMuted
                )
            }
        }
        GlassFootnote(AppText.text(R.string.text_your_streak_and_the_weekly_goal_card_on_today_follow_this_goal))
    }
}

@Preview
@Composable
private fun WeeklyGoalSettingsPreview() {
    ShredzillaTheme {
        WeeklyGoalSettingsScreen(daysPerWeek = 4, onSave = { _, _, _ -> }, onNavigateBack = {})
    }
}
