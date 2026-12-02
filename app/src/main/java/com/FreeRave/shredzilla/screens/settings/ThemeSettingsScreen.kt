package com.FreeRave.shredzilla.screens.settings

import com.FreeRave.shredzilla.localization.catalogText

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.pro.LocalProAccess
import com.FreeRave.shredzilla.pro.ProPill
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.theme.AccentTheme
import com.FreeRave.shredzilla.ui.theme.glass
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import com.FreeRave.shredzilla.ui.glass.GlassFootnote
import com.FreeRave.shredzilla.ui.glass.GlassOptionCard
import com.FreeRave.shredzilla.ui.glass.GlassSubpageScaffold
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme

/** Stored by [name] in Firestore ("themePreferenceMale"/"themePreferenceFemale"), so keep names stable. */
enum class ThemeSetting(private val displayNameText: String, private val descriptionText: String, val icon: ImageVector) {
    LIGHT("Light", "Bright glass, easy in daylight", Icons.Filled.LightMode),
    DARK("Dark", "Deep glass, easy on the eyes", Icons.Filled.DarkMode),
    SYSTEM("System default", "Follow your phone's setting", Icons.Filled.BrightnessAuto);

    val displayName: String get() = catalogText(displayNameText)

    val description: String get() = catalogText(descriptionText)


}

/** Theme picker; applies instantly so the user sees the result while choosing. */
@Composable
fun ThemeSettingsScreen(
    onNavigateBack: () -> Unit,
    currentThemeSetting: ThemeSetting,
    onThemeSettingChange: (ThemeSetting) -> Unit,
    accentTheme: AccentTheme? = null,
    onAccentThemeChange: (AccentTheme?) -> Unit = {}
) {
    var selected by remember { mutableStateOf(currentThemeSetting) }
    val pro = LocalProAccess.current

    GlassSubpageScaffold(title = AppText.text(R.string.text_theme), eyebrow = AppText.text(R.string.text_settings), onBack = onNavigateBack) {
        ThemeSetting.entries.forEach { setting ->
            GlassOptionCard(
                icon = setting.icon,
                title = setting.displayName,
                subtitle = setting.description,
                selected = selected == setting,
                onClick = {
                    selected = setting
                    onThemeSettingChange(setting)
                }
            )
        }
        GlassFootnote(AppText.text(R.string.text_light_and_dark_follow_the_profile_you_picked_during_setup))

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AppText.text(R.string.text_accent), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.glass.content)
                ProPill()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                AccentSwatch(
                    label = AppText.text(R.string.text_profile),
                    colors = listOf(MaterialTheme.glass.accent, MaterialTheme.glass.accent),
                    selected = accentTheme == null || !pro.isPro,
                    locked = false,
                    onClick = { onAccentThemeChange(null) },
                    modifier = Modifier.weight(1f)
                )
                AccentTheme.entries.forEach { theme ->
                    AccentSwatch(
                        label = theme.title,
                        colors = theme.gradient,
                        selected = pro.isPro && accentTheme == theme,
                        locked = !pro.isPro,
                        onClick = { if (pro.isPro) onAccentThemeChange(theme) else pro.openPro() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Text(
                if (pro.isPro) AppText.text(R.string.text_recolors_buttons_highlights_and_the_background_glow_across_the_ap)
                else AppText.text(R.string.text_pro_recolors_buttons_highlights_and_the_background_glow_your_pick),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.glass.contentMuted
            )
        }
    }
}

@Composable
private fun AccentSwatch(
    label: String,
    colors: List<Color>,
    selected: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.glass
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .border(2.dp, if (selected) palette.content else Color.Transparent, CircleShape)
                .padding(4.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(colors))
        ) {
            when {
                selected -> Icon(Icons.Filled.Check, contentDescription = AppText.text(R.string.text_selected), tint = Color.White, modifier = Modifier.size(18.dp))
                locked -> Icon(Icons.Filled.Lock, contentDescription = AppText.text(R.string.text_pro), tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(15.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.content else palette.contentMuted,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview
@Composable
private fun ThemeSettingsScreenPreview() {
    ShredzillaTheme {
        ThemeSettingsScreen(onNavigateBack = {}, currentThemeSetting = ThemeSetting.SYSTEM, onThemeSettingChange = {})
    }
}
