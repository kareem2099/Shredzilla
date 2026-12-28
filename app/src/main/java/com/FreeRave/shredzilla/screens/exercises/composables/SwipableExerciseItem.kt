package com.FreeRave.shredzilla.screens.exercises.composables

import com.FreeRave.shredzilla.localization.catalogText

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.ui.glass.GlassChip
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.glassSurface
import com.FreeRave.shredzilla.ui.theme.glass

/**
 * Exercise row: tap to open, "+" to record a set, swipe towards the start to delete, and an
 * optional leading [dragHandle] for lists that can be reordered.
 * The swipe only *asks* to delete: the card springs back and [onDelete] shows the confirmation,
 * so cancelling never leaves an invisible row behind.
 */
@Composable
fun SwipableExerciseListItem(
    exerciseName: String,
    lastPerformed: String?,
    onDelete: () -> Unit,
    onRecord: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    swipeEnabled: Boolean = true,
    swipeLabel: String = AppText.text(R.string.text_delete),
    swipeIcon: ImageVector = Icons.Filled.DeleteOutline,
    swipeDestructive: Boolean = true,
    onAddToList: (() -> Unit)? = null,
    inListCount: Int = 0,
    progress: String? = null,
    progressDone: Boolean = false,
    contributorBadge: String? = null,
    /** Shared by another user: offers to report it. */
    onReport: (() -> Unit)? = null,
    dragHandle: (@Composable () -> Unit)? = null
) {
    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onDelete()
            dismissState.reset()
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = swipeEnabled,
        backgroundContent = {
            // Only paint the action layer mid-swipe, otherwise it bleeds through the translucent card
            if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                SwipeActionBackground(label = swipeLabel, icon = swipeIcon, destructive = swipeDestructive)
            }
        }
    ) {
        ExerciseCard(
            name = exerciseName,
            lastPerformed = lastPerformed,
            progress = progress,
            progressDone = progressDone,
            contributorBadge = contributorBadge,
            onReport = onReport,
            onClick = onClick,
            onRecord = onRecord,
            onAddToList = onAddToList,
            inListCount = inListCount,
            dragHandle = dragHandle
        )
    }
}

@Composable
private fun SwipeActionBackground(label: String, icon: ImageVector, destructive: Boolean) {
    val palette = MaterialTheme.glass
    val tint = if (destructive) palette.error else palette.contentMuted
    Box(
        contentAlignment = Alignment.CenterEnd,
        modifier = Modifier
            .fillMaxSize()
            .clip(GlassDefaults.CardShape)
            .background(tint.copy(alpha = if (destructive) 0.25f else 0.16f))
            .padding(horizontal = 24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = tint, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Icon(icon, contentDescription = null, tint = tint)
        }
    }
}

@Composable
private fun ExerciseCard(
    name: String,
    lastPerformed: String?,
    progress: String?,
    progressDone: Boolean,
    contributorBadge: String?,
    onReport: (() -> Unit)?,
    onClick: () -> Unit,
    onRecord: () -> Unit,
    onAddToList: (() -> Unit)?,
    inListCount: Int,
    dragHandle: (@Composable () -> Unit)?
) {
    val palette = MaterialTheme.glass
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(palette, GlassDefaults.CardShape)
            .clickable(onClick = onClick)
            .padding(start = if (dragHandle != null) 4.dp else 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        dragHandle?.invoke()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                catalogText(name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = lastPerformed?.let { AppText.text(R.string.text_last_done_value, it.replaceFirstChar(Char::lowercase)) } ?: AppText.text(R.string.text_not_done_yet),
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentMuted
            )
            if (!contributorBadge.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WorkspacePremium,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = contributorBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onReport != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onReport)
                        .heightIn(min = 36.dp)
                        .padding(end = 12.dp)
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = null, tint = palette.contentMuted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(AppText.text(R.string.report_action), style = MaterialTheme.typography.labelMedium, color = palette.contentMuted)
                }
            }
        }
        if (progress != null) {
            GlassChip(text = progress, highlighted = progressDone)
            Spacer(Modifier.width(10.dp))
        }
        if (onAddToList != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .glassSurface(palette, CircleShape)
                    .clickable(role = Role.Button, onClick = onAddToList)
            ) {
                Icon(
                    imageVector = if (inListCount > 0) Icons.AutoMirrored.Filled.PlaylistAddCheck else Icons.AutoMirrored.Filled.PlaylistAdd,
                    contentDescription = AppText.text(R.string.exercise_add_to_list),
                    tint = if (inListCount > 0) palette.accent else palette.contentMuted
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(palette.accentGradient))
                .clickable(role = Role.Button, onClick = onRecord)
        ) {
            Icon(Icons.Filled.Add, contentDescription = AppText.text(R.string.text_record_a_set_of_value, name), tint = palette.onAccent)
        }
    }
}
