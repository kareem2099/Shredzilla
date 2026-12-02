package com.FreeRave.shredzilla.auth

import com.FreeRave.shredzilla.localization.AppText

import android.util.Patterns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.auth.composables.AuthScaffold
import com.FreeRave.shredzilla.auth.composables.AuthSwitchPrompt
import com.FreeRave.shredzilla.auth.composables.PasswordFormField
import com.FreeRave.shredzilla.auth.composables.TextFormField
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassDefaults
import com.FreeRave.shredzilla.ui.glass.GlassDividerWithText
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.theme.GoogleButtonBg
import com.FreeRave.shredzilla.ui.theme.GoogleButtonContent
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.ui.theme.glass

@Composable
fun LoginScreen(
    onLoginClick: (String, String) -> Unit,
    onGoogleSignInClick: () -> Unit,
    onNavigateToRegister: () -> Unit,
    onNavigateToForgotPassword: () -> Unit,
    isLoading: Boolean = false,
    isGoogleLoading: Boolean = false
) {
    var email         by rememberSaveable { mutableStateOf("") }
    var password      by rememberSaveable { mutableStateOf("") }
    var emailError    by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordError by rememberSaveable { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    val palette      = MaterialTheme.glass
    val busy         = isLoading || isGoogleLoading

    // Focus chain: Email → Password
    val passwordFocusRequester = remember { FocusRequester() }

    // Single source of truth for login validation — called from both keyboard onDone and button onClick
    fun attemptLogin() {
        focusManager.clearFocus()
        val trimmedEmail = email.trim()
        emailError = when {
            trimmedEmail.isEmpty() -> AppText.text(R.string.text_email_is_required)
            !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() -> AppText.text(R.string.text_please_enter_a_valid_email_address)
            else -> null
        }
        passwordError = if (password.isBlank()) AppText.text(R.string.text_please_enter_both_email_and_password) else null
        if (emailError == null && passwordError == null) {
            onLoginClick(trimmedEmail, password)
        }
    }

    AuthScaffold(title = "Shredzilla", subtitle = AppText.text(R.string.text_welcome_back_let_s_get_to_work)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            TextFormField(
                value = email,
                onValueChange = { email = it; emailError = null },
                label = AppText.text(R.string.text_email),
                enabled = !busy,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                isError = emailError != null,
                errorMessage = emailError,
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                keyboardActions = KeyboardActions(onNext = { passwordFocusRequester.requestFocus() })
            )

            PasswordFormField(
                value = password,
                onValueChange = { password = it; passwordError = null },
                label = AppText.text(R.string.text_password),
                enabled = !busy,
                imeAction = ImeAction.Done,
                modifier = Modifier.focusRequester(passwordFocusRequester),
                isError = passwordError != null,
                errorMessage = passwordError,
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                keyboardActions = KeyboardActions(onDone = { if (!busy) attemptLogin() })
            )

            TextButton(
                onClick = onNavigateToForgotPassword,
                enabled = !busy,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(AppText.text(R.string.text_forgot_password_77), color = palette.accent, style = MaterialTheme.typography.labelLarge)
            }

            GlassPrimaryButton(
                text = AppText.text(R.string.text_login),
                onClick = ::attemptLogin,
                enabled = !isGoogleLoading,
                loading = isLoading
            )
        }

        Spacer(Modifier.height(24.dp))
        GlassDividerWithText(AppText.text(R.string.text_or_continue_with))
        Spacer(Modifier.height(24.dp))

        GoogleSignInButton(onClick = onGoogleSignInClick, enabled = !busy, loading = isGoogleLoading)

        Spacer(Modifier.height(20.dp))

        AuthSwitchPrompt(
            prompt = AppText.text(R.string.text_don_t_have_an_account),
            action = AppText.text(R.string.text_register),
            onClick = onNavigateToRegister,
            enabled = !busy
        )
    }
}

/** White Google button — colours and logo follow Google's sign-in branding guidelines. */
@Composable
private fun GoogleSignInButton(onClick: () -> Unit, enabled: Boolean, loading: Boolean = false) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(GlassDefaults.ButtonHeight),
        shape = GlassDefaults.ControlShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = GoogleButtonBg,
            contentColor = GoogleButtonContent,
            disabledContainerColor = GoogleButtonBg.copy(alpha = if (loading) 0.9f else 0.6f),
            disabledContentColor = GoogleButtonContent.copy(alpha = 0.4f)
        )
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = GoogleButtonContent
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_google),
                    contentDescription = null,
                    tint = Color.Unspecified, // preserve the 4-color logo
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(AppText.text(R.string.text_sign_in_with_google), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Preview(name = "Login")
@Composable
private fun LoginScreenPreview() {
    ShredzillaTheme(dynamicColor = false) {
        LoginScreen(
            onLoginClick = { _, _ -> },
            onGoogleSignInClick = {},
            onNavigateToRegister = {},
            onNavigateToForgotPassword = {}
        )
    }
}

@Preview(name = "Login Loading")
@Composable
private fun LoginScreenLoadingPreview() {
    ShredzillaTheme(dynamicColor = false) {
        LoginScreen(
            onLoginClick = { _, _ -> },
            onGoogleSignInClick = {},
            onNavigateToRegister = {},
            onNavigateToForgotPassword = {},
            isLoading = true
        )
    }
}
