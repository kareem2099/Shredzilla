package com.FreeRave.shredzilla.screens.settings

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.catalogText

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.FreeRave.shredzilla.notifications.WorkoutNotificationStyle
import com.FreeRave.shredzilla.pro.LocalProAccess
import com.FreeRave.shredzilla.pro.ProPill
import com.FreeRave.shredzilla.ui.glass.glassSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.notifications.NotificationChoices
import com.FreeRave.shredzilla.notifications.rememberNotificationPermission
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassChip
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassFootnote
import com.FreeRave.shredzilla.ui.glass.GlassIconBadge
import com.FreeRave.shredzilla.ui.glass.GlassNumberRow
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.glass.GlassSubpageScaffold
import com.FreeRave.shredzilla.ui.glass.glassSwitchColors
import com.FreeRave.shredzilla.ui.theme.glass
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val REMINDER_OFF = "Never"
private val ReminderDayRange = 1..8
internal val ReminderHours = listOf(7, 9, 12, 15, 17, 18, 19, 20, 21)

/** The inactivity reminder is stored as "Never" or "N day(s) inactive" in Firestore ("workoutReminder"). */
fun parseReminderDays(setting: String): Int? = setting.substringBefore(' ').toIntOrNull()
fun reminderSettingOf(days: Int?): String =
    days?.let { "$it ${if (it == 1) "day" else "days"} inactive" } ?: REMINDER_OFF

private fun hourLabel(hour: Int): String = LocalTime.of(hour, 0).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

/**
 * Every notification in one place: the permission itself, the rest timer, and each reminder with
 * its own switch. Changes save as they're made.
 */
@Composable
fun NotificationSettingsScreen(
    choices: NotificationChoices,
    hasWeeklyGoal: Boolean,
    measurementRhythm: String,
    onChange: (NotificationChoices) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val palette = MaterialTheme.glass
    val permission = rememberNotificationPermission()
    val pro = LocalProAccess.current

    GlassSubpageScaffold(title = AppText.text(R.string.text_notifications), eyebrow = AppText.text(R.string.text_settings), onBack = onNavigateBack) {
        if (!permission.granted) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.error.copy(alpha = 0.5f), GlassDefaults.CardShape)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = palette.error, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(AppText.text(R.string.text_notifications_are_off), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
                        Text(
                            AppText.text(R.string.text_the_rest_timer_can_t_show_on_your_lock_screen_and_no_reminder_bel),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.contentMuted
                        )
                    }
                }
                GlassPrimaryButton(text = AppText.text(R.string.text_turn_on_notifications_695), onClick = permission::request)
            }
        }

        InfoRow(
            icon = Icons.Filled.Timer,
            title = AppText.text(R.string.text_rest_timer),
            subtitle = AppText.text(R.string.text_a_countdown_on_the_lock_screen_while_you_rest_and_an_alert_when_i),
            status = if (permission.granted) AppText.text(R.string.text_on) else AppText.text(R.string.text_off)
        )

        GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SwitchRow(
                icon = Icons.Filled.FitnessCenter,
                title = AppText.text(R.string.text_workout_notification),
                subtitle = AppText.text(R.string.text_log_sets_see_your_rest_and_move_on_from_the_lock_screen_during_a),
                checked = choices.workoutNotification,
                onCheckedChange = { onChange(choices.copy(workoutNotification = it)) }
            )
            AnimatedVisibility(visible = choices.workoutNotification) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(AppText.text(R.string.text_look), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.content)
                    WorkoutNotificationStyle.entries.forEach { style ->
                        StylePreviewCard(
                            style = style,
                            selected = choices.workoutStyle == style && (!style.isPro || pro.isPro),
                            locked = style.isPro && !pro.isPro,
                            onClick = { if (style.isPro && !pro.isPro) pro.openPro() else onChange(choices.copy(workoutStyle = style)) }
                        )
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SwitchRow(
                icon = Icons.Filled.NotificationsActive,
                title = AppText.text(R.string.text_workout_reminder),
                subtitle = AppText.text(R.string.text_a_nudge_after_a_few_days_without_training_with_your_next_list_rea),
                checked = choices.reminderDays != null,
                onCheckedChange = { on -> onChange(choices.copy(reminderDays = if (on) NotificationChoices.DEFAULT_REMINDER_DAYS else null)) }
            )
            AnimatedVisibility(visible = choices.reminderDays != null) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val days = choices.reminderDays ?: NotificationChoices.DEFAULT_REMINDER_DAYS
                    Text(
                        AppText.text(R.string.after_count_without_training, AppText.quantity(R.plurals.count_days, days)),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.content
                    )
                    GlassNumberRow(range = ReminderDayRange, selected = choices.reminderDays, onSelect = { onChange(choices.copy(reminderDays = it)) })
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SwitchRow(
                icon = Icons.Filled.EmojiEvents,
                title = AppText.text(R.string.text_weekly_goal),
                subtitle = if (hasWeeklyGoal) AppText.text(R.string.text_when_your_goal_needs_a_workout_on_every_day_that_s_left_so_the_st)
                else AppText.text(R.string.text_set_a_weekly_goal_during_setup_to_use_this),
                checked = choices.weeklyGoal && hasWeeklyGoal,
                enabled = hasWeeklyGoal,
                onCheckedChange = { onChange(choices.copy(weeklyGoal = it)) }
            )
            SwitchRow(
                icon = Icons.Filled.Straighten,
                title = AppText.text(R.string.text_body_measurements),
                subtitle = AppText.text(R.string.text_when_it_s_time_to_measure_again_value_from_the_body_page, measurementRhythm.lowercase()),
                checked = choices.measurements,
                onCheckedChange = { onChange(choices.copy(measurements = it)) }
            )
            SwitchRow(
                icon = Icons.Filled.SelfImprovement,
                title = AppText.text(R.string.deload_notif_channel_name),
                subtitle = AppText.text(R.string.deload_notif_channel_desc),
                checked = choices.deloadAlerts,
                onCheckedChange = { onChange(choices.copy(deloadAlerts = it)) }
            )
            SwitchRow(
                icon = Icons.Filled.WorkspacePremium,
                title = AppText.text(R.string.text_pro_time_ending),
                subtitle = AppText.text(R.string.text_ten_minutes_before_your_pro_hours_from_ads_run_out),
                checked = choices.proEnding,
                onCheckedChange = { onChange(choices.copy(proEnding = it)) }
            )
        }

        GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(AppText.text(R.string.text_remind_me_at), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ReminderHours.forEach { hour ->
                    GlassFilterChip(text = hourLabel(hour), selected = choices.reminderHour == hour, onClick = { onChange(choices.copy(reminderHour = hour)) })
                }
            }
            Text(
                AppText.text(R.string.text_workout_weekly_goal_and_measurement_reminders_arrive_around_this),
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentMuted
            )
        }

        GlassFootnote(AppText.text(R.string.text_reminders_are_checked_on_your_phone_also_without_internet_each_ki))
        Spacer(Modifier.padding(4.dp))
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val palette = MaterialTheme.glass
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlassIconBadge(painter = rememberVectorPainter(icon), size = 44.dp)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (enabled) palette.content else palette.contentMuted)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled, colors = glassSwitchColors())
    }
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, subtitle: String, status: String) {
    val palette = MaterialTheme.glass
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconBadge(painter = rememberVectorPainter(icon), size = 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.content)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
            }
            Spacer(Modifier.width(8.dp))
            GlassChip(text = status, highlighted = status == AppText.text(R.string.text_on))
        }
    }
}

/** A small mock of the workout notification in [style], so the choice is visual. */
@Composable
private fun StylePreviewCard(style: WorkoutNotificationStyle, selected: Boolean, locked: Boolean, onClick: () -> Unit) {
    val palette = MaterialTheme.glass
    val shape = RoundedCornerShape(18.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .glassSurface(palette, shape)
            .border(if (selected) 2.dp else 0.dp, if (selected) palette.accent else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(style.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.content)
                    if (style.isPro) ProPill()
                }
                Text(style.description, style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
            }
            when {
                selected -> Icon(Icons.Filled.CheckCircle, contentDescription = AppText.text(R.string.text_selected), tint = palette.accent)
                locked -> Icon(Icons.Filled.Lock, contentDescription = AppText.text(R.string.text_pro), tint = palette.contentMuted)
            }
        }
        // The mock notification
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.content.copy(alpha = 0.06f))
                .padding(10.dp)
        ) {
            val title = MaterialTheme.typography.labelLarge
            val body = MaterialTheme.typography.labelMedium
            when (style) {
                WorkoutNotificationStyle.DETAILED -> {
                    MockLine(AppText.text(R.string.text_lat_pulldown_set_3_of_3), "0:45", title, palette.content)
                    Text(AppText.text(R.string.text_resting_next_9_plates_8), style = body, color = palette.contentMuted)
                    Text(AppText.text(R.string.text_today_8_plates_14_9_plates_7), style = body, color = palette.contentMuted)
                    Text(AppText.text(R.string.text_up_next_seated_row_12_sets_2_records), style = body, color = palette.contentMuted)
                    MockButtons(AppText.text(R.string.text_log_9_8), AppText.text(R.string.text_1_rep), AppText.text(R.string.text_edit))
                }
                WorkoutNotificationStyle.COMPACT -> {
                    MockLine(AppText.text(R.string.text_lat_pulldown_set_3_of_3), "0:45", title, palette.content)
                    Text(AppText.text(R.string.text_ready_9_plates_8), style = body, color = palette.contentMuted)
                    MockButtons(AppText.text(R.string.text_log_9_8), AppText.text(R.string.text_edit))
                }
                WorkoutNotificationStyle.FOCUS -> {
                    MockLine(AppText.text(R.string.text_rest_lat_pulldown), "0:45", MaterialTheme.typography.titleMedium, palette.content)
                    Text(AppText.text(R.string.text_next_9_plates_8), style = body, color = palette.contentMuted)
                    MockButtons(AppText.text(R.string.text_log_9_8), AppText.text(R.string.text_1_rep), AppText.text(R.string.text_skip_rest))
                }
                WorkoutNotificationStyle.PROGRESS -> {
                    MockLine(AppText.text(R.string.text_lat_pulldown_set_3_of_3), "12/21", title, palette.content)
                    Text(AppText.text(R.string.text_12_of_21_sets_ready_9_plates_8), style = body, color = palette.contentMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        listOf(1f, 1f, 1f, 0.33f, 0f, 0f, 0f).forEach { done ->
                            Row(
                                Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(palette.content.copy(alpha = 0.12f))
                            ) {
                                if (done > 0f) Box(Modifier.fillMaxWidth(done).height(6.dp).background(palette.accent))
                            }
                        }
                    }
                    MockButtons(AppText.text(R.string.text_log_9_8), AppText.text(R.string.text_1_rep), AppText.text(R.string.text_edit))
                }
            }
        }
    }
}

@Composable
private fun MockLine(text: String, trailing: String, style: androidx.compose.ui.text.TextStyle, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = style, fontWeight = FontWeight.SemiBold, color = color, modifier = Modifier.weight(1f), maxLines = 1)
        Text(trailing, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.glass.accent)
    }
}

@Composable
private fun MockButtons(vararg labels: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 2.dp)) {
        labels.forEach { Text(it, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.glass.accent) }
    }
}
