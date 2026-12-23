package com.FreeRave.shredzilla.services

import android.content.Context
import androidx.core.content.edit
import com.FreeRave.shredzilla.pro.AdConsent

/** What the app may do with body data on this account, on this phone. */
enum class HealthAccess {
    ALLOWED,
    /** Must be asked and hasn't answered: body features stay off until they do. */
    ASK,
    /** Said no, or took a yes back. Nothing is saved. */
    REFUSED,
    /** Somewhere they'd have to be asked, but too young to agree themselves. */
    TOO_YOUNG,
}

/**
 * Permission to save body data: height, weight, measurements, readiness check-ins and supplements.
 * Those are health data, so in the EEA, the UK and Switzerland they need a separate yes (see
 * [PrivacyRegion]). Workouts, the rest timer and records are the service itself and never depend on it.
 *
 * The answer lives in the account ([FIELD_CONSENT]), next to the data it covers.
 */
object HealthData {
    const val FIELD_CONSENT = "healthDataConsent"
    const val FIELD_CONSENT_AT = "healthDataConsentAt"

    private const val PREFS = "privacy"
    private fun offKey(uid: String) = "health_off_$uid"

    /** A no counts everywhere, also after moving; without an answer it depends on where they are. */
    fun access(choice: Boolean?, mustAskFirst: Boolean, age: Int?): HealthAccess = when {
        mustAskFirst && AdConsent.isUnderAgeOfConsent(age) -> HealthAccess.TOO_YOUNG
        choice == false -> HealthAccess.REFUSED
        choice == true || !mustAskFirst -> HealthAccess.ALLOWED
        else -> HealthAccess.ASK
    }

    /** For supplement reminders, which run without the app open and can't read the account. */
    fun rememberOff(context: Context, uid: String, off: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { if (off) putBoolean(offKey(uid), true) else remove(offKey(uid)) }

    fun isOff(context: Context, uid: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(offKey(uid), false)
}
