package com.FreeRave.shredzilla

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Test builds aren't installed from Google Play, so Play Integrity can't vouch for them: they use
 * a debug token instead. It is printed to Logcat once and must be added in the Firebase console
 * (App Check, Manage debug tokens) before App Check is enforced.
 */
internal fun appCheckProviderFactory(): AppCheckProviderFactory = DebugAppCheckProviderFactory.getInstance()
