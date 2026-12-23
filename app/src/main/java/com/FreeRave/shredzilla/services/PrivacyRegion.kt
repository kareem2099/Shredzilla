package com.FreeRave.shredzilla.services

import android.content.Context
import android.content.res.Resources
import android.icu.util.TimeZone
import android.telephony.TelephonyManager
import com.FreeRave.shredzilla.BuildConfig

/**
 * Whether this phone looks like it's in a place where people must be asked before the app reports
 * anything: the EEA, the UK or Switzerland. Worked out on the device from settings that need no
 * permission; the location is never read. One match is enough, because asking someone who didn't
 * need it costs a tap, and not asking someone who did breaks their rights.
 */
object PrivacyRegion {
    /** EU countries, then Iceland, Liechtenstein and Norway (EEA), the UK and Switzerland. */
    private val ASK_FIRST = setOf(
        "AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR", "DE", "GR", "HU", "IE", "IT", "LV", "LT", "LU",
        "MT", "NL", "PL", "PT", "RO", "SK", "SI", "ES", "SE",
        "IS", "LI", "NO", "GB", "CH"
    )

    /** Test builds only: `adb shell setprop debug.shredzilla.region EEA` (or OTHER); a phone restart clears it. */
    private const val TEST_REGION = "debug.shredzilla.region"

    fun mustAskFirst(context: Context): Boolean {
        testRegion()?.let { return it == "EEA" }
        val phone = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        return anyAsksFirst(
            listOf(
                phone?.simCountryIso,
                phone?.networkCountryIso,
                // The phone's region, not the language picked inside the app
                Resources.getSystem().configuration.locales[0]?.country,
                runCatching { TimeZone.getRegion(TimeZone.getDefault().id) }.getOrNull()
            )
        )
    }

    internal fun anyAsksFirst(countries: List<String?>): Boolean =
        countries.any { it?.uppercase(java.util.Locale.ROOT) in ASK_FIRST }

    /** The region a test build pretends to be in, or null; always null in the store build. */
    fun testRegion(): String? {
        if (!BuildConfig.AD_TEST_DEVICE) return null
        return runCatching {
            ProcessBuilder("getprop", TEST_REGION).start().inputStream.bufferedReader().use { it.readText().trim() }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}
