package com.FreeRave.shredzilla.screens.settings

import com.FreeRave.shredzilla.localization.catalogText

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.BuildConfig
import com.FreeRave.shredzilla.screens.account.composables.ProfileAvatar
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.pro.ProGoldSolid
import com.FreeRave.shredzilla.notifications.AppNotifications
import androidx.compose.ui.platform.LocalContext
import com.FreeRave.shredzilla.pro.ProPill
import com.FreeRave.shredzilla.pro.ProSource
import com.FreeRave.shredzilla.pro.formatRemaining
import com.FreeRave.shredzilla.screens.pro.SupporterBadge
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassSettingsGroup
import com.FreeRave.shredzilla.ui.glass.GlassSettingsRow
import com.FreeRave.shredzilla.ui.glass.GlassTopBar
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.utils.formatRestDuration
import com.FreeRave.shredzilla.utils.parseRestPreference

/** Settings tab root: profile card on top, then grouped preferences. */
@Composable
fun SettingsScreen(
    userName: String?,
    userEmail: String?,
    profileImagePath: String?,
    unitSystem: UnitSystem,
    lengthUnit: LengthUnit = LengthUnit.CENTIMETRES,
    themeSetting: ThemeSetting,
    workoutReminderSetting: String,
    restTimePreference: String,
    onNavigateToAccount: () -> Unit,
    onNavigateToUnitSettings: () -> Unit,
    onNavigateToWorkoutReminders: () -> Unit,
    onNavigateToDefaultRestTimeSettings: () -> Unit,
    onNavigateToThemeSettings: () -> Unit,
    proSource: ProSource,
    proRemainingMillis: Long,
    isSupporter: Boolean,
    onNavigateToPro: () -> Unit,
    onNavigateToSupport: () -> Unit = onNavigateToPro,
    badgeEmojis: List<String> = emptyList(),
    badgeCountLabel: String = "",
    onNavigateToBadges: () -> Unit = {},
    aboutYouSummary: String? = null,
    onNavigateToAboutYou: () -> Unit = {},
    weeklyGoalDays: Int? = null,
    weekStartDay: com.FreeRave.shredzilla.utils.WeekStartDay = com.FreeRave.shredzilla.utils.WeekStartDay.AUTO,
    onNavigateToWeeklyGoal: () -> Unit = {},
    onNavigateToHelpFeedback: () -> Unit = {},
    /** Crash reports and usage stats; see [com.FreeRave.shredzilla.services.Diagnostics]. */
    shareDiagnostics: Boolean = true,
    onShareDiagnosticsChange: (Boolean) -> Unit = {},
    /** Reopens Google's ad consent message; null where nobody has to be asked. */
    onOpenAdChoices: (() -> Unit)? = null,
    /** Whether body data may be saved; null hides the row, where nobody has to be asked. */
    healthDataOn: Boolean? = null,
    onOpenHealthChoice: () -> Unit = {}
) {
    val palette = MaterialTheme.glass
    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(title = AppText.text(R.string.text_settings))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            ProfileCard(userName, userEmail, profileImagePath, isSupporter, badgeEmojis, onClick = onNavigateToAccount)

            GlassSettingsGroup(title = AppText.text(R.string.text_pro)) {
                GlassSettingsRow(
                    icon = Icons.Filled.WorkspacePremium,
                    title = AppText.text(R.string.text_dotshredzilla_pro),
                    subtitle = when (proSource) {
                        ProSource.LIFETIME -> AppText.text(R.string.text_pro_for_life_thank_you)
                        ProSource.AD_TIME -> AppText.text(R.string.text_pro_on_value_left, formatRemaining(proRemainingMillis))
                        ProSource.NONE -> AppText.text(R.string.text_coach_insights_stats_and_themes)
                    },
                    tint = ProGoldSolid,
                    onClick = onNavigateToPro,
                    trailing = { if (proSource == ProSource.NONE) ProPill(text = AppText.text(R.string.text_get)) else ProPill() }
                )
                GlassSettingsRow(
                    icon = Icons.Filled.VolunteerActivism,
                    title = AppText.text(R.string.text_support_the_developer),
                    subtitle = AppText.text(R.string.text_pre_workout_shot_protein_scoop_or_a_creatine_tub),
                    onClick = onNavigateToSupport
                )
            }

            GlassSettingsGroup(title = AppText.text(R.string.text_workout)) {
                GlassSettingsRow(
                    icon = Icons.Filled.Person,
                    title = AppText.text(R.string.text_about_you),
                    subtitle = aboutYouSummary ?: AppText.text(R.string.text_gender_age_height_and_weight),
                    onClick = onNavigateToAboutYou
                )
                GlassSettingsRow(
                    icon = Icons.Filled.Flag,
                    title = AppText.text(R.string.text_weekly_goal),
                    // Under the title: with a week start this is too long to sit beside it
                    subtitle = buildString {
                        append(
                            weeklyGoalDays?.let {
                                if (it == 7) catalogText("Every day") else AppText.text(R.string.text_value_days_a_week, it)
                            } ?: AppText.text(R.string.text_not_set)
                        )
                        if (weekStartDay != com.FreeRave.shredzilla.utils.WeekStartDay.AUTO) {
                            append(" · ")
                            append(weekStartDay.localizedLabel())
                        }
                    },
                    onClick = onNavigateToWeeklyGoal
                )
                GlassSettingsRow(
                    icon = Icons.Filled.NotificationsActive,
                    title = AppText.text(R.string.text_notifications),
                    value = if (!AppNotifications.enabled(LocalContext.current)) AppText.text(R.string.text_off) else reminderLabel(workoutReminderSetting),
                    onClick = onNavigateToWorkoutReminders
                )
                GlassSettingsRow(
                    icon = Icons.Filled.Timer,
                    title = AppText.text(R.string.text_rest_between_sets),
                    value = formatRestDuration(parseRestPreference(restTimePreference)),
                    onClick = onNavigateToDefaultRestTimeSettings
                )
            }

            GlassSettingsGroup(title = AppText.text(R.string.text_preferences)) {
                com.FreeRave.shredzilla.localization.LanguageSettingsRow()
                GlassSettingsRow(
                    icon = Icons.Filled.Straighten,
                    title = AppText.text(R.string.text_units),
                    value = "${unitSystem.symbol} · ${lengthUnit.symbol}",
                    onClick = onNavigateToUnitSettings
                )
                GlassSettingsRow(
                    icon = Icons.Filled.BrightnessAuto,
                    title = AppText.text(R.string.text_theme),
                    value = themeSetting.displayName,
                    onClick = onNavigateToThemeSettings
                )
            }

            GlassSettingsGroup(title = AppText.text(R.string.privacy_group)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = palette.accent)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(AppText.text(R.string.diagnostics_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.content)
                        Text(AppText.text(R.string.diagnostics_subtitle), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = shareDiagnostics, onCheckedChange = onShareDiagnosticsChange, colors = com.FreeRave.shredzilla.ui.glass.glassSwitchColors())
                }
                if (healthDataOn != null) {
                    GlassSettingsRow(
                        icon = Icons.Filled.MonitorHeart,
                        title = AppText.text(R.string.health_row_title),
                        subtitle = AppText.text(if (healthDataOn) R.string.health_row_on else R.string.health_row_off),
                        onClick = onOpenHealthChoice
                    )
                }
                if (onOpenAdChoices != null) {
                    GlassSettingsRow(
                        icon = Icons.Filled.Tune,
                        title = AppText.text(R.string.ad_choices_title),
                        subtitle = AppText.text(R.string.ad_choices_subtitle),
                        onClick = onOpenAdChoices
                    )
                }
            }

            GlassSettingsGroup(title = AppText.text(R.string.text_about)) {
                GlassSettingsRow(
                    icon = Icons.AutoMirrored.Filled.HelpOutline,
                    title = AppText.text(R.string.text_help_feedback),
                    onClick = onNavigateToHelpFeedback
                )
            }

            Text(
                text = "Shredzilla ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.contentMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** "Never" stays as is; "3 days inactive" reads better as "After 3 days". */
internal fun reminderLabel(setting: String): String =
    parseReminderDays(setting)?.let { AppText.text(R.string.after_days, it) }
        ?: catalogText("Never")

@Composable
private fun ProfileCard(userName: String?, userEmail: String?, imagePath: String?, isSupporter: Boolean, badgeEmojis: List<String>, onClick: () -> Unit) {
    val palette = MaterialTheme.glass
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GlassDefaults.CardShape)
            .clickable(onClick = onClick),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(imagePath = imagePath, name = userName ?: userEmail, size = 60.dp)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = userName?.takeIf { it.isNotBlank() } ?: AppText.text(R.string.text_set_your_name),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (userEmail != null) {
                    Text(userEmail, style = MaterialTheme.typography.bodySmall, color = palette.contentMuted, maxLines = 1)
                }
                if (isSupporter) SupporterBadge(modifier = Modifier.padding(top = 6.dp))
                // Best badges first, as a quick show of what you've earned
                if (badgeEmojis.isNotEmpty()) {
                    Text(badgeEmojis.joinToString("  "), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = AppText.text(R.string.text_account), tint = palette.contentMuted)
        }
    }
}

@Preview
@Composable
private fun SettingsScreenPreview() {
    ShredzillaTheme {
        SettingsScreen(
            userName = "Alex Doe",
            userEmail = "alex@example.com",
            profileImagePath = null,
            unitSystem = UnitSystem.METRIC,
            themeSetting = ThemeSetting.SYSTEM,
            workoutReminderSetting = "3 days inactive",
            restTimePreference = "2min",
            onNavigateToAccount = {},
            onNavigateToUnitSettings = {},
            onNavigateToWorkoutReminders = {},
            onNavigateToDefaultRestTimeSettings = {},
            onNavigateToThemeSettings = {},
            proSource = ProSource.NONE,
            proRemainingMillis = 0L,
            isSupporter = true,
            onNavigateToPro = {}
        )
    }
}
