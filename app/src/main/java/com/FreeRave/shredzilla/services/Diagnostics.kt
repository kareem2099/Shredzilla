package com.FreeRave.shredzilla.services

import android.content.Context
import androidx.core.content.edit
import com.FreeRave.shredzilla.BuildConfig
import com.FreeRave.shredzilla.localization.AppText
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * The one switch for everything the app reports about itself: crash reports (Crashlytics) and usage
 * stats (Analytics). In the EEA, the UK and Switzerland it stays off until the user says yes (see
 * [PrivacyRegion]); elsewhere it's on until they turn it off in Settings. Kept on the device, not
 * the account, so it applies before anyone signs in. Never carries weights, measurements or other
 * training data.
 *
 * Both SDKs are off in the manifest, so nothing is sent before [apply] has read the answer.
 */
object Diagnostics {
    private const val PREFS = "privacy"
    private const val KEY_SHARE = "share_diagnostics"

    /** Debug and test builds never report, whatever the switch says. */
    private val allowedInBuild: Boolean get() = !BuildConfig.DEBUG && !BuildConfig.AD_TEST_DEVICE

    /** What the user chose, or null while they haven't. */
    private fun choice(context: Context): Boolean? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY_SHARE)) prefs.getBoolean(KEY_SHARE, false) else null
    }

    fun isShared(context: Context): Boolean = shares(choice(context), PrivacyRegion.mustAskFirst(context))

    /** The user is somewhere they must be asked, and hasn't answered yet. */
    fun needsAnswer(context: Context): Boolean = choice(context) == null && PrivacyRegion.mustAskFirst(context)

    /** An answer always wins; without one, silence is only a yes where nobody has to be asked. */
    internal fun shares(choice: Boolean?, mustAskFirst: Boolean): Boolean = choice ?: !mustAskFirst

    fun setShared(context: Context, shared: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(KEY_SHARE, shared) }
        apply(context)
    }

    /** Applies the switch to Crashlytics and Analytics; called at startup and whenever it changes. */
    fun apply(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) return
        val on = allowedInBuild && isShared(context)
        FirebaseCrashlytics.getInstance().apply {
            isCrashlyticsCollectionEnabled = on
            // Crashes are kept on the phone while this is off, and a later yes would send them
            if (on) setCustomKey("app_locale", AppText.locale.toLanguageTag()) else deleteUnsentReports()
        }
        FirebaseAnalytics.getInstance(context).setAnalyticsCollectionEnabled(on)
    }
}
