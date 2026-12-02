package com.FreeRave.shredzilla.auth

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import android.util.Patterns
import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.auth.composables.AuthScaffold
import com.FreeRave.shredzilla.auth.composables.AuthSwitchPrompt
import com.FreeRave.shredzilla.auth.composables.PasswordFormField
import com.FreeRave.shredzilla.auth.composables.PasswordStrengthIndicator
import com.FreeRave.shredzilla.auth.composables.TextFormField
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme
import com.FreeRave.shredzilla.ui.theme.glass

// App-specific terms and privacy are hosted by DotSuite in five languages.
private val SUPPORTED_DOC_LANGS = setOf("en", "ar", "de", "fr", "ru")
private fun docLang(): String = AppText.locale.language.lowercase().takeIf { it in SUPPORTED_DOC_LANGS } ?: "en"
private fun termsUrl(): String = "https://dotsuite.dev/${docLang()}/dotshredzilla/terms"
private fun privacyUrl(): String = "https://dotsuite.dev/${docLang()}/privacy#dotshredzilla"
private const val MIN_PASSWORD_LENGTH = 6

@Composable
fun RegisterScreen(
    onRegisterClick: (String, String, String, String) -> Unit,
    onNavigateToLogin: () -> Unit,
    isLoading: Boolean = false
) {
    var name            by rememberSaveable { mutableStateOf("") }
    var email           by rememberSaveable { mutableStateOf("") }
    var password        by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var tosAccepted     by rememberSaveable { mutableStateOf(false) }

    var nameError     by rememberSaveable { mutableStateOf<String?>(null) }
    var emailError    by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordError by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmError  by rememberSaveable { mutableStateOf<String?>(null) }

    val context      = LocalContext.current
    val focusManager = LocalFocusManager.current

    // Live check: flag as soon as the confirmation diverges, not only after pressing the button
    val passwordsMismatch = confirmPassword.isNotEmpty() && confirmPassword != password
    val effectiveConfirmError = if (passwordsMismatch) AppText.text(R.string.text_passwords_do_not_match_92) else confirmError

    // Focus chain: Name → Email → Password → ConfirmPassword → Done
    val emailFocusRequester           = remember { FocusRequester() }
    val passwordFocusRequester        = remember { FocusRequester() }
    val confirmPasswordFocusRequester = remember { FocusRequester() }

    // Single source of truth for register validation — called from both keyboard onDone and button onClick
    fun attemptRegister() {
        focusManager.clearFocus()
        val trimmedName = name.trim()
        val trimmedEmail = email.trim()

        nameError = if (trimmedName.isEmpty()) AppText.text(R.string.text_name_can_t_be_empty) else null
        emailError = when {
            trimmedEmail.isEmpty() -> AppText.text(R.string.text_email_is_required)
            !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() -> AppText.text(R.string.text_please_enter_a_valid_email_address)
            else -> null
        }
        passwordError = if (password.length < MIN_PASSWORD_LENGTH) {
            AppText.text(R.string.text_password_must_be_at_least_value_characters, MIN_PASSWORD_LENGTH)
        } else null
        confirmError = when {
            confirmPassword.isEmpty() || confirmPassword != password -> AppText.text(R.string.text_passwords_do_not_match_92)
            else -> null
        }

        if (nameError != null || emailError != null || passwordError != null || confirmError != null) return
        if (!tosAccepted) {
            Toast.makeText(context, AppText.text(R.string.text_please_accept_the_terms_of_service_to_continue), Toast.LENGTH_SHORT).show()
            return
        }
        onRegisterClick(trimmedName, trimmedEmail, password, confirmPassword)
    }

    AuthScaffold(title = AppText.text(R.string.text_create_account), subtitle = AppText.text(R.string.text_start_your_transformation_today)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            TextFormField(
                value = name,
                onValueChange = { name = it; nameError = null },
                label = AppText.text(R.string.text_name),
                enabled = !isLoading,
                isError = nameError != null,
                errorMessage = nameError,
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                keyboardActions = KeyboardActions(onNext = { emailFocusRequester.requestFocus() })
            )

            TextFormField(
                value = email,
                onValueChange = { email = it; emailError = null },
                label = AppText.text(R.string.text_email),
                enabled = !isLoading,
                keyboardType = KeyboardType.Email,
                modifier = Modifier.focusRequester(emailFocusRequester),
                isError = emailError != null,
                errorMessage = emailError,
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                keyboardActions = KeyboardActions(onNext = { passwordFocusRequester.requestFocus() })
            )

            PasswordFormField(
                value = password,
                onValueChange = { password = it; passwordError = null },
                label = AppText.text(R.string.text_password),
                enabled = !isLoading,
                imeAction = ImeAction.Next,
                modifier = Modifier.focusRequester(passwordFocusRequester),
                isError = passwordError != null,
                errorMessage = passwordError,
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                keyboardActions = KeyboardActions(onNext = { confirmPasswordFocusRequester.requestFocus() })
            )

            PasswordStrengthIndicator(password = password)

            PasswordFormField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it; confirmError = null },
                label = AppText.text(R.string.text_confirm_password),
                enabled = !isLoading,
                modifier = Modifier.focusRequester(confirmPasswordFocusRequester),
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                keyboardActions = KeyboardActions(onDone = { if (!isLoading) attemptRegister() }),
                isError = effectiveConfirmError != null,
                errorMessage = effectiveConfirmError
            )

            TermsCheckbox(checked = tosAccepted, onCheckedChange = { tosAccepted = it }, enabled = !isLoading)

            GlassPrimaryButton(
                text = AppText.text(R.string.text_create_account),
                onClick = ::attemptRegister,
                enabled = tosAccepted,
                loading = isLoading
            )
        }

        Spacer(Modifier.height(20.dp))

        AuthSwitchPrompt(
            prompt = AppText.text(R.string.text_already_have_an_account),
            action = AppText.text(R.string.text_login),
            onClick = onNavigateToLogin,
            enabled = !isLoading
        )
    }
}

@Composable
private fun TermsCheckbox(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean) {
    val palette = MaterialTheme.glass
    val linkStyle = TextLinkStyles(
        style = SpanStyle(color = palette.accent, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline)
    )
    val termsText = buildAnnotatedString {
        append(AppText.text(R.string.text_i_agree_to_the))
        withLink(LinkAnnotation.Url(termsUrl(), linkStyle)) { append(AppText.text(R.string.text_terms_of_service)) }
        append(AppText.text(R.string.text_and))
        withLink(LinkAnnotation.Url(privacyUrl(), linkStyle)) { append(AppText.text(R.string.text_privacy_policy)) }
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = palette.accent,
                uncheckedColor = palette.contentMuted,
                checkmarkColor = palette.onAccent,
                disabledCheckedColor = palette.accent.copy(alpha = 0.4f),
                disabledUncheckedColor = palette.content.copy(alpha = 0.2f)
            )
        )
        Text(
            text = termsText,
            color = palette.contentMuted,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 14.dp)
        )
    }
}

@Preview(name = "Register")
@Composable
private fun RegisterScreenPreview() {
    ShredzillaTheme(dynamicColor = false) {
        RegisterScreen(onRegisterClick = { _, _, _, _ -> }, onNavigateToLogin = {})
    }
}

@Preview(name = "Register Loading")
@Composable
private fun RegisterScreenLoadingPreview() {
    ShredzillaTheme(dynamicColor = false) {
        RegisterScreen(onRegisterClick = { _, _, _, _ -> }, onNavigateToLogin = {}, isLoading = true)
    }
}
