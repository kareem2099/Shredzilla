package com.FreeRave.shredzilla.pro

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.FreeRave.shredzilla.BuildConfig
import com.FreeRave.shredzilla.services.PrivacyRegion
import com.google.android.gms.ads.AgeRestrictedTreatment
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.FormError
import com.google.android.ump.UserMessagingPlatform

/**
 * Google's consent message for ads (UMP), which people in the EEA, the UK and Switzerland must see
 * before an ad is requested. Google decides who sees it; everyone else goes straight to the ad.
 *
 * It only runs after "Watch ad" or "Ad choices" is tapped, like the rest of AdMob: see [RewardedAds].
 * The message itself is made in AdMob (Privacy & messaging) and must be published there for this
 * app. Until it is, Google reports that no consent is needed and nobody is asked.
 */
object AdConsent {
    private const val TAG = "AdConsent"
    private const val PREFS = "privacy"
    private const val KEY_HAS_CHOICES = "ad_choices_available"

    /** Below this age nobody can agree to ad tracking anywhere in the EEA (the age varies, 16 at most). */
    private const val AGE_OF_CONSENT = 16
    private const val ADULT_AGE = 18

    fun isUnderAgeOfConsent(age: Int?): Boolean = age != null && age < AGE_OF_CONSENT

    /** Restricted, non-personalized ads for anyone too young to agree, and teen treatment up to 18. */
    fun treatmentFor(age: Int?): AgeRestrictedTreatment = when {
        age == null -> AgeRestrictedTreatment.UNSPECIFIED
        isUnderAgeOfConsent(age) -> AgeRestrictedTreatment.CHILD
        age < ADULT_AGE -> AgeRestrictedTreatment.TEEN
        else -> AgeRestrictedTreatment.UNSPECIFIED
    }

    /**
     * Asks Google whether consent is needed and shows its message if so, unless [stillWanted] says
     * the user has left by then. [onResult] gets true when an ad may be requested, which includes
     * people who refused: they get ads that don't use their data.
     */
    fun gather(activity: Activity, age: Int?, stillWanted: () -> Boolean, onResult: (canRequestAds: Boolean) -> Unit) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        info.requestConsentInfoUpdate(activity, parameters(activity, age), {
            rememberChoices(activity, info)
            if (!stillWanted() || activity.isFinishing || activity.isDestroyed) {
                onResult(false)
            } else {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    logError("Consent message", error)
                    rememberChoices(activity, info)
                    onResult(info.canRequestAds())
                }
            }
        }, { error ->
            // Offline: an answer given earlier still counts
            logError("Consent check", error)
            onResult(info.canRequestAds())
        })
    }

    /** Whether Settings should offer "Ad choices"; known once an ad has been asked for on this phone. */
    fun hasChoices(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_HAS_CHOICES, false)

    /** Reopens Google's message so an earlier answer can be changed. [onDone] gets false if it couldn't open. */
    fun showChoices(activity: Activity, age: Int?, onDone: (shown: Boolean) -> Unit) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        info.requestConsentInfoUpdate(activity, parameters(activity, age), {
            rememberChoices(activity, info)
            if (activity.isFinishing || activity.isDestroyed) return@requestConsentInfoUpdate
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
                logError("Ad choices", error)
                // Loaded under the old answer
                RewardedAds.discard()
                onDone(error == null)
            }
        }, { error ->
            logError("Consent check", error)
            onDone(false)
        })
    }

    private fun parameters(activity: Activity, age: Int?): ConsentRequestParameters {
        val builder = ConsentRequestParameters.Builder().setTagForUnderAgeOfConsent(isUnderAgeOfConsent(age))
        if (BuildConfig.AD_TEST_DEVICE) {
            val geography = when (PrivacyRegion.testRegion()) {
                null -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_DISABLED
                "EEA" -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA
                else -> ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_OTHER
            }
            builder.setConsentDebugSettings(
                ConsentDebugSettings.Builder(activity)
                    .addTestDeviceHashedId(RewardedAds.testDeviceId(activity))
                    .setDebugGeography(geography)
                    .build()
            )
        }
        return builder.build()
    }

    private fun rememberChoices(context: Context, info: ConsentInformation) {
        val required = info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(KEY_HAS_CHOICES, required) }
    }

    private fun logError(step: String, error: FormError?) {
        if (error != null) Log.w(TAG, "$step: ${error.errorCode} ${error.message}")
    }
}
