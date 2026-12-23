package com.FreeRave.shredzilla.pro

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.FreeRave.shredzilla.BuildConfig
import com.FreeRave.shredzilla.utils.AdMobIds
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions
import java.security.MessageDigest

/**
 * The only ads in the app: optional rewarded ads the user starts from the Pro page.
 *
 * AdMob collects and shares device data as soon as it runs, so nothing here happens by itself: the
 * SDK isn't started and no ad is loaded until the user taps "Watch ad". The privacy policy promises
 * exactly that. Don't preload, and don't call [MobileAds] anywhere else.
 */
object RewardedAds {
    private const val TAG = "RewardedAds"

    /** AdMob ads expire an hour after loading. */
    private const val AD_LIFETIME_MS = 55 * 60_000L

    enum class LoadState { IDLE, LOADING, READY, FAILED }

    var loadState by mutableStateOf(LoadState.IDLE)
        private set

    private class Request(val activity: Activity, val userId: String, val onRewarded: () -> Unit, val onClosed: () -> Unit)

    private var started = false
    private var ad: RewardedAd? = null
    private var loadedAt = 0L

    /** The tap waiting for its ad to load; null once it plays, fails or the user leaves the page. */
    private var pending: Request? = null

    /**
     * The user tapped "Watch ad": starts AdMob if needed, loads an ad and plays it for [userId] (the
     * Firebase uid). AdMob then calls our server, which checks Google's signature and banks the hour
     * on that account. [onRewarded] runs when the ad was watched to the end; [onClosed] always runs
     * when it's gone or couldn't be shown.
     */
    fun watch(activity: Activity, userId: String, onRewarded: () -> Unit, onClosed: () -> Unit) {
        val request = Request(activity, userId, onRewarded, onClosed)
        val ready = ad?.takeIf { SystemClock.elapsedRealtime() - loadedAt < AD_LIFETIME_MS }
        if (ready != null) return show(ready, request)
        ad = null
        pending = request
        if (loadState != LoadState.LOADING) load(activity.applicationContext)
    }

    /** The user left the page while an ad was loading: it mustn't pop up over another screen. */
    fun cancelPending() {
        pending = null
    }

    private fun load(context: Context) {
        start(context)
        loadState = LoadState.LOADING
        RewardedAd.load(context, AdMobIds.REWARDED_AD_UNIT_ID, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(loaded: RewardedAd) {
                ad = loaded
                loadedAt = SystemClock.elapsedRealtime()
                loadState = LoadState.READY
                // Without a waiting tap the ad is kept for the next one
                pending?.let { request ->
                    pending = null
                    show(loaded, request)
                }
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                Log.w(TAG, "Rewarded ad failed to load: ${error.message}")
                ad = null
                loadState = LoadState.FAILED
                pending?.onClosed?.invoke()
                pending = null
            }
        })
    }

    private fun show(current: RewardedAd, request: Request) {
        ad = null
        loadState = LoadState.IDLE
        current.setServerSideVerificationOptions(ServerSideVerificationOptions.Builder().setUserId(request.userId).build())
        current.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = request.onClosed()

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "Rewarded ad failed to show: ${error.message}")
                request.onClosed()
            }
        }
        current.show(request.activity) { request.onRewarded() }
    }

    private fun start(context: Context) {
        if (started) return
        started = true
        // Debug builds use the real ad unit, so the server-side reward callback can be tested end to
        // end, but always mark this device as a test device: AdMob then serves labelled test ads and
        // a developer's own views never count as real impressions.
        if (BuildConfig.AD_TEST_DEVICE) {
            MobileAds.setRequestConfiguration(
                RequestConfiguration.Builder().setTestDeviceIds(listOf(testDeviceId(context))).build()
            )
        }
        MobileAds.initialize(context) {}
    }

    /** AdMob's test-device id: the MD5 of this app's ANDROID_ID, upper-case hex. */
    @SuppressLint("HardwareIds")
    private fun testDeviceId(context: Context): String {
        val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        return MessageDigest.getInstance("MD5").digest(androidId.toByteArray()).joinToString("") { "%02X".format(it) }
    }
}
