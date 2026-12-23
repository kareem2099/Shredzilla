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
 * stats (Analytics). On by default; turned off in Settings, nothing is sent from that device. Kept on
 * the device, not the account, so it applies before anyone signs in. Never carries weights,
 * measurements or other training data.
 */
object Diagnostics {
    private const val PREFS = "privacy"
    private const val KEY_SHARE = "share_diagnostics"

    /** Debug and test builds never report, whatever the switch says. */
    private val allowedInBuild: Boolean get() = !BuildConfig.DEBUG && !BuildConfig.AD_TEST_DEVICE

    fun isShared(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SHARE, true)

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
            if (on) setCustomKey("app_locale", AppText.locale.toLanguageTag())
        }
        // Debug builds already have Analytics off in the manifest; only store builds are switched here
        if (allowedInBuild) FirebaseAnalytics.getInstance(context).setAnalyticsCollectionEnabled(on)
    }
}
