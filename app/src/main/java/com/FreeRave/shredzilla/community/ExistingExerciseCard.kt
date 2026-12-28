package com.FreeRave.shredzilla.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.localization.catalogText
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.theme.glass

/** The exercise [typed] already names, in any language or spelling, or null when it's really new. */
@Composable
fun rememberExistingExercise(typed: String, ownExercises: List<String>): ExistingExerciseMatch? =
    remember(typed, ownExercises, ExerciseCatalogRegistry.revision, AppText.locale) {
        ExerciseCatalogRegistry.findExistingExerciseMatch(
            rawName = typed,
            customNames = ownExercises,
            languageCode = AppText.locale.language,
            localizedBuiltinLookup = ::catalogText
        )
    }

/**
 * "This one already exists": says where the exercise is and takes the user to it. Shown wherever
 * a name can be typed to create an exercise, so the same one is never added twice.
 */
@Composable
fun ExistingExerciseCard(
    match: ExistingExerciseMatch,
    actionText: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.glass
    val where = when (match.source) {
        ExerciseSource.BUILT_IN -> AppText.text(R.string.exercises_tab_all)
        ExerciseSource.COMMUNITY -> AppText.text(R.string.exercises_tab_community)
        ExerciseSource.CUSTOM -> AppText.text(R.string.exercises_tab_mine)
    }
    GlassCard(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = AppText.text(R.string.community_duplicate_found_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.content
                )
                Text(
                    text = if (match.muscle != null) {
                        AppText.text(R.string.community_duplicate_found_body_muscle, match.displayName, where, catalogText(match.muscle))
                    } else {
                        AppText.text(R.string.community_duplicate_found_body, match.displayName, where)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.contentMuted
                )
            }
        }
        if (actionText != null) GlassFilterChip(text = actionText, selected = true, onClick = onAction)
    }
}
