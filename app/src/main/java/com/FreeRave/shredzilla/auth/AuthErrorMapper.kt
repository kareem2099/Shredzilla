package com.FreeRave.shredzilla.auth

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException

/**
 * Converts Firebase Auth exceptions into short, user-readable messages.
 *
 * Firebase throws [FirebaseAuthException] with machine-readable error codes
 * (e.g. "ERROR_EMAIL_ALREADY_IN_USE"). Raw messages from the SDK are either
 * too technical or expose internal details. This mapper converts them to
 * friendly one-liners suitable for Toasts / inline error labels.
 *
 * Usage:
 *   val msg = AuthErrorMapper.getMessage(exception)
 *   Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
 */
object AuthErrorMapper {

    fun getMessage(throwable: Throwable?): String {
        if (throwable == null) return AppText.text(R.string.text_an_unexpected_error_occurred)

        if (throwable is GetCredentialCancellationException) {
            return AppText.text(R.string.text_sign_in_cancelled)
        }

        if (throwable is FirebaseTooManyRequestsException) {
            return AppText.text(R.string.text_too_many_failed_attempts_please_wait_a_moment_and_try_again)
        }

        if (throwable is FirebaseNetworkException) {
            return AppText.text(R.string.text_network_error_check_your_connection_and_try_again)
        }

        // FirebaseAuthException carries a typed error code — always prefer it
        if (throwable is FirebaseAuthException) {
            return when (throwable.errorCode) {
                // ── Login errors ──────────────────────────────────────────────
                "ERROR_INVALID_EMAIL"              -> AppText.text(R.string.text_that_doesn_t_look_like_a_valid_email_address)
                "ERROR_USER_NOT_FOUND"             -> AppText.text(R.string.text_no_account_found_with_this_email)
                "ERROR_WRONG_PASSWORD"             -> AppText.text(R.string.text_incorrect_password_please_try_again)
                "ERROR_INVALID_CREDENTIAL"         -> AppText.text(R.string.text_incorrect_email_or_password)   // New unified code (SDK ≥ 22.3)
                "ERROR_USER_DISABLED"              -> AppText.text(R.string.text_this_account_has_been_disabled_contact_support)
                "ERROR_TOO_MANY_REQUESTS"          -> AppText.text(R.string.text_too_many_failed_attempts_please_wait_a_moment_and_try_again)
                "ERROR_OPERATION_NOT_ALLOWED"      -> AppText.text(R.string.text_email_password_sign_in_is_not_enabled_contact_support)
                "ERROR_USER_TOKEN_EXPIRED"         -> AppText.text(R.string.text_your_session_has_expired_please_log_in_again)
                "ERROR_NETWORK_REQUEST_FAILED"     -> AppText.text(R.string.text_network_error_check_your_connection_and_try_again)

                // ── Registration errors ───────────────────────────────────────
                "ERROR_EMAIL_ALREADY_IN_USE"       -> AppText.text(R.string.text_an_account_with_this_email_already_exists_try_logging_in)
                "ERROR_WEAK_PASSWORD"              -> AppText.text(R.string.text_password_is_too_weak_use_at_least_6_characters)
                "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
                    AppText.text(R.string.text_an_account_already_exists_with_a_different_sign_in_method)

                // ── Password reset errors ─────────────────────────────────────
                "ERROR_MISSING_EMAIL"              -> AppText.text(R.string.text_please_enter_your_email_address)

                // ── Fallback: log the raw code for debugging, show generic msg ─
                else -> AppText.text(R.string.text_something_went_wrong_value_please_try_again, throwable.errorCode)
            }
        }

        // Non-Firebase exceptions (network, Firestore, etc.) — use a safe fallback
        val msg = throwable.message ?: ""
        return when {
            msg.startsWith(ACCOUNT_SETUP_FAILED) ->
                AppText.text(R.string.text_we_couldn_t_finish_creating_your_account_check_your_connection_an)
            msg.contains("network", ignoreCase = true) ||
            msg.contains("offline", ignoreCase = true) ||
            msg.contains("timeout", ignoreCase = true) ||
            msg.contains("unable to resolve host", ignoreCase = true) ->
                AppText.text(R.string.text_network_error_check_your_connection_and_try_again)
            msg.isNotBlank() -> msg   // pass through clean messages we wrote ourselves
            else -> AppText.text(R.string.text_an_unexpected_error_occurred_please_try_again)
        }
    }
}
