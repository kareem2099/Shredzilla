package com.FreeRave.shredzilla.localization

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.os.LocaleListCompat
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassSettingsRow
import com.FreeRave.shredzilla.ui.theme.glass

private val languageNames = linkedMapOf(
    "en" to "English",
    "ar" to "العربية",
    "de" to "Deutsch",
    "fr" to "Français",
    "ru" to "Русский"
)

/** The Android per-app language API persists the selection and recreates the activity. */
@Composable
fun LanguageSettingsRow() {
    var showPicker by remember { mutableStateOf(false) }
    val configuration = LocalConfiguration.current
    val selected = remember(configuration) {
        AppCompatDelegate.getApplicationLocales()[0]?.language.orEmpty()
    }
    GlassSettingsRow(
        icon = Icons.Filled.Language,
        title = AppText.text(R.string.language),
        value = languageNames[selected] ?: AppText.text(R.string.system_language),
        onClick = { showPicker = true }
    )
    if (showPicker) {
        val palette = MaterialTheme.glass
        Dialog(onDismissRequest = { showPicker = false }) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(GlassDefaults.CardShape)
                    .background(
                        Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom))
                    ),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = AppText.text(R.string.language),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.content,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val options = linkedMapOf("" to AppText.text(R.string.system_language)) + languageNames
                    options.forEach { (tag, label) ->
                        val isSelected = tag == selected
                        val select = {
                            showPicker = false
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) palette.accent.copy(alpha = 0.16f) else Color.Transparent)
                                .selectable(selected = isSelected, onClick = select, role = Role.RadioButton)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = palette.accent,
                                    unselectedColor = palette.contentMuted
                                )
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = palette.content,
                                modifier = Modifier.padding(start = 10.dp)
                            )
                        }
                    }
                }
                TextButton(
                    onClick = { showPicker = false },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(AppText.text(R.string.text_cancel), color = palette.contentMuted)
                }
            }
        }
    }
}
