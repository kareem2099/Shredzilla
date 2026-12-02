package com.FreeRave.shredzilla.screens.account

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import com.FreeRave.shredzilla.auth.composables.TextFormField
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassFootnote
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.glass.GlassSubpageScaffold
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme

@Composable
fun UpdateUsernameScreen(
    onNavigateBack: () -> Unit,
    currentUsername: String?,
    isUpdatingUsername: Boolean,
    onUpdateUsername: (String, () -> Unit, (Exception) -> Unit) -> Unit
) {
    var username by rememberSaveable { mutableStateOf(currentUsername.orEmpty()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val unchanged = username.trim() == currentUsername.orEmpty().trim()

    fun save() {
        val name = username.trim()
        if (name.isEmpty()) {
            error = AppText.text(R.string.text_name_can_t_be_empty)
            return
        }
        onUpdateUsername(
            name,
            {
                Toast.makeText(context, AppText.text(R.string.text_name_updated), Toast.LENGTH_SHORT).show()
                onNavigateBack()
            },
            { e -> Toast.makeText(context, AppText.text(R.string.text_couldn_t_update_name_value, e.message), Toast.LENGTH_LONG).show() }
        )
    }

    GlassSubpageScaffold(
        title = AppText.text(R.string.text_your_name),
        eyebrow = AppText.text(R.string.text_account),
        onBack = onNavigateBack,
        bottomBar = {
            GlassPrimaryButton(text = AppText.text(R.string.text_save), onClick = ::save, enabled = !unchanged, loading = isUpdatingUsername)
        }
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            TextFormField(
                value = username,
                onValueChange = { username = it; error = null },
                label = AppText.text(R.string.text_name),
                enabled = !isUpdatingUsername,
                imeAction = ImeAction.Done,
                isError = error != null,
                errorMessage = error,
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                keyboardActions = KeyboardActions(onDone = { if (!unchanged && !isUpdatingUsername) save() })
            )
        }
        GlassFootnote(AppText.text(R.string.text_this_is_the_name_we_greet_you_with_on_the_sets_tab))
    }
}

@Preview
@Composable
private fun UpdateUsernameScreenPreview() {
    ShredzillaTheme {
        UpdateUsernameScreen(onNavigateBack = {}, currentUsername = "Alex", isUpdatingUsername = false, onUpdateUsername = { _, _, _ -> })
    }
}
