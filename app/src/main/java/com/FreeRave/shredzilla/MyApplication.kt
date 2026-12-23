package com.FreeRave.shredzilla

import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import android.app.Application

/** No forced ads anywhere: AdMob only serves the optional rewarded ads that earn Pro time. */
class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        com.FreeRave.shredzilla.localization.AppText.initialize(this)
        resetUnusableAuthKey()
        installAppCheck()
        // AdMob is deliberately not started here: see RewardedAds
    }

    /**
     * App Check attaches a token to every Firebase request proving it comes from this app on a
     * genuine device, so the API key alone can't be used by a script. The provider depends on the
     * build type (src/release: Play Integrity, src/debug and src/minifiedDebug: debug tokens).
     * Installed before anything uses Firebase so the first requests already carry a token.
     */
    private fun installAppCheck() {
        FirebaseApp.initializeApp(this)
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(appCheckProviderFactory())
        // Crash reports and usage stats: store builds only, and only while the user's switch is on
        com.FreeRave.shredzilla.services.Diagnostics.apply(this)
    }

    /**
     * Firebase Auth encrypts the saved sign-in with a key in the Android Keystore. A backup restore
     * or device transfer can bring back its keyset file without that key, and then no sign-in can be
     * saved: the app forgets the user every time it closes. When no sign-in is saved there is
     * nothing the old keyset protects, so it's removed before Firebase Auth starts and Firebase
     * creates a working one with the next sign-in.
     */
    private fun resetUnusableAuthKey() {
        val suffix = "W0RFRkFVTFRd+MTo1MDE0ODU1MzU4MzY6YW5kcm9pZDoxZjVhNDk4MjIwNGI0YjY1Mjc5Yzk5"
        val store = getSharedPreferences("com.google.firebase.auth.api.Store.$suffix", MODE_PRIVATE)
        if (store.contains("com.google.firebase.auth.FIREBASE_USER")) return
        val crypto = "com.google.firebase.auth.api.crypto.$suffix"
        if (getSharedPreferences(crypto, MODE_PRIVATE).all.isNotEmpty()) {
            deleteSharedPreferences(crypto)
            android.util.Log.i("MyApplication", "No saved sign-in; reset Firebase Auth's keyset")
        }
    }
}
