package com.FreeRave.shredzilla.auth

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import android.util.Patterns
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.auth.composables.AuthScaffold
import com.FreeRave.shredzilla.auth.composables.AuthSwitchPrompt
import com.FreeRave.shredzilla.auth.composables.TextFormField
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme

@Composable
fun ForgotPasswordScreen(
    onSendResetEmail: (String) -> Unit,
    onNavigateBack: () -> Unit,
    isLoading: Boolean = false,
    isEmailSent: Boolean = false
) {
    var email      by rememberSaveable { mutableStateOf("") }
    var emailError by rememberSaveable { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current

    fun attemptReset() {
        focusManager.clearFocus()
        emailError = when {
            email.isBlank() -> AppText.text(R.string.text_email_is_required)
            !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> AppText.text(R.string.text_please_enter_a_valid_email_address)
            else -> null
        }
        if (emailError == null) onSendResetEmail(email.trim())
    }

    AuthScaffold(
        title = if (isEmailSent) AppText.text(R.string.text_check_your_inbox) else AppText.text(R.string.text_forgot_password),
        subtitle = if (isEmailSent) {
            AppText.text(R.string.text_we_sent_a_reset_link_to_value_follow_it_to_set_a_new_password, email.trim())
        } else {
            AppText.text(R.string.text_enter_the_email_linked_to_your_account_and_we_ll_send_you_a_reset)
        },
        icon = rememberVectorPainter(if (isEmailSent) Icons.Filled.MarkEmailRead else Icons.Filled.LockReset)
    ) {
        AnimatedContent(
            targetState = isEmailSent,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.92f)) togetherWith fadeOut() },
            label = "forgotPasswordState"
        ) { sent ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                if (sent) {
                    GlassPrimaryButton(text = AppText.text(R.string.text_back_to_login), onClick = onNavigateBack)
                } else {
                    TextFormField(
                        value = email,
                        onValueChange = { email = it; emailError = null },
                        label = AppText.text(R.string.text_email),
                        enabled = !isLoading,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done,
                        isError = emailError != null,
                        errorMessage = emailError,
                        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                        keyboardActions = KeyboardActions(onDone = { if (!isLoading) attemptReset() })
                    )
                    GlassPrimaryButton(text = AppText.text(R.string.text_send_reset_link), onClick = ::attemptReset, loading = isLoading)
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        if (isEmailSent) {
            AuthSwitchPrompt(
                prompt = AppText.text(R.string.text_didn_t_get_the_email),
                action = AppText.text(R.string.text_resend),
                onClick = { onSendResetEmail(email.trim()) },
                enabled = !isLoading
            )
        } else {
            AuthSwitchPrompt(
                prompt = AppText.text(R.string.text_remembered_it),
                action = AppText.text(R.string.text_back_to_login),
                onClick = onNavigateBack,
                enabled = !isLoading
            )
        }
    }
}

@Preview(name = "Forgot Password — Input")
@Composable
private fun ForgotPasswordPreview() {
    ShredzillaTheme(dynamicColor = false) {
        ForgotPasswordScreen(onSendResetEmail = {}, onNavigateBack = {})
    }
}

@Preview(name = "Forgot Password — Sent")
@Composable
private fun ForgotPasswordSentPreview() {
    ShredzillaTheme(dynamicColor = false) {
        ForgotPasswordScreen(onSendResetEmail = {}, onNavigateBack = {}, isEmailSent = true)
    }
}
