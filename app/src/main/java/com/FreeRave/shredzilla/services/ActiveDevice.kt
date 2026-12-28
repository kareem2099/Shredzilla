package com.FreeRave.shredzilla.services

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * One phone at a time per account, so two phones never mix their data. The phone that signed in last
 * is written on `users/{uid}.activeDevice`; any other phone sees that and signs itself out. The id is
 * random, made by the app, and never leaves this account.
 */
object ActiveDevice {
    private const val TAG = "ActiveDevice"
    private const val FIELD = "activeDevice"
    /** Set by hand in the Firebase console, only on the account Google Play's reviewers use. */
    private const val FIELD_SHARED = "sharedTestAccount"
    private const val PREFS = "active_device"
    private const val KEY_JUST_SIGNED_IN = "just_signed_in_uid"
    private const val UPLOAD_WAIT_MS = 10_000L
    private const val SIGN_OUT_WAIT_MS = 2_500L
    private const val SERVER_WAIT_S = 15L

    enum class Verdict { STAY, CLAIM, LEAVE }

    /** Set when this phone was signed out because the account moved to another one; the login page explains it. */
    var movedAway by mutableStateOf(false)

    /** Set when signing in here signed the account out of another phone; the app says so once. */
    var tookOver by mutableStateOf(false)

    /** True while this phone saves what it still has before signing out; the app shows that instead of its screens. */
    var leaving by mutableStateOf(false)

    /**
     * What this phone should do given the phone named on the account. Only the server's word counts:
     * a cached copy may name a phone that has been replaced since.
     */
    internal fun judge(mine: String, justSignedIn: Boolean, onAccount: String?, confirmedByServer: Boolean): Verdict = when {
        !confirmedByServer || onAccount == mine -> Verdict.STAY
        justSignedIn || onAccount == null -> Verdict.CLAIM
        else -> Verdict.LEAVE
    }

    /** Kept out of backups: a phone restored from this one must not pass for it. */
    @Synchronized
    private fun id(context: Context): String {
        val file = File(context.noBackupFilesDir, "device_id")
        runCatching { file.readText().trim() }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }
        return UUID.randomUUID().toString().also { fresh ->
            runCatching { file.writeText(fresh) }.onFailure { Log.w(TAG, "Couldn't keep the device id", it) }
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Call right after someone signs in or signs up here: this phone takes the account over. */
    fun signedIn(context: Context, uid: String) {
        movedAway = false
        tookOver = false
        prefs(context).edit { putString(KEY_JUST_SIGNED_IN, uid) }
    }

    /** Follows the account; [onConfirmed] runs once this is its phone, [onMoved] once if another phone has taken it. */
    fun watch(context: Context, uid: String, onConfirmed: () -> Unit, onMoved: () -> Unit): ListenerRegistration {
        val mine = id(context)
        val doc = Firebase.firestore.collection("users").document(uid)
        var done = false
        var told = false
        // Metadata changes too: without them, a cached copy the server then confirms sends no second event
        return doc.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            // No profile document: the account is being deleted, and a write here would bring it back
            if (error != null || snapshot == null || !snapshot.exists() || done) return@addSnapshotListener
            val confirmed = !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()
            // Google's reviewers open one test account on several phones at once
            if (snapshot.getBoolean(FIELD_SHARED) == true) {
                if (confirmed) onConfirmed()
                return@addSnapshotListener
            }
            val onAccount = (snapshot.get(FIELD) as? Map<*, *>)?.get("id") as? String
            val justSignedIn = prefs(context).getString(KEY_JUST_SIGNED_IN, null) == uid
            when (judge(mine, justSignedIn, onAccount, confirmed)) {
                Verdict.STAY -> if (confirmed) {
                    if (justSignedIn) prefs(context).edit { remove(KEY_JUST_SIGNED_IN) }
                    onConfirmed()
                }
                Verdict.CLAIM -> doc.set(mapOf(FIELD to mapOf("id" to mine, "since" to FieldValue.serverTimestamp())), SetOptions.merge())
                    .addOnSuccessListener {
                        // Nobody named before: the first sign-in, or the other phone had already signed out
                        if (onAccount != null && !told) {
                            told = true
                            tookOver = true
                        }
                    }
                    .addOnFailureListener { Log.w(TAG, "Couldn't take the account over", it) }
                Verdict.LEAVE -> {
                    done = true
                    onMoved()
                }
            }
        }
    }

    /**
     * For background work on a phone nobody has opened since the account moved: asks the server whether
     * another phone is named now. Blocks, so not for the main thread. Without an answer it says no: being
     * offline never silences anyone. Signing out is left to [watch], when the app is opened.
     */
    fun isReplaced(context: Context, uid: String): Boolean = runCatching {
        val account = Tasks.await(
            Firebase.firestore.collection("users").document(uid).get(Source.SERVER), SERVER_WAIT_S, TimeUnit.SECONDS
        )
        val justSignedIn = prefs(context).getString(KEY_JUST_SIGNED_IN, null) == uid
        account.getBoolean(FIELD_SHARED) != true &&
            judge(id(context), justSignedIn, (account.get(FIELD) as? Map<*, *>)?.get("id") as? String, true) == Verdict.LEAVE
    }.getOrDefault(false)

    /** A new push token, saved only while the account isn't on another phone: that one gets the messages. */
    fun savePushToken(context: Context, uid: String, token: String) {
        val clean = token.trim().ifEmpty { return }
        val mine = id(context)
        val doc = Firebase.firestore.collection("users").document(uid)
        Firebase.firestore.runTransaction { tx ->
            val account = tx.get(doc)
            val onAccount = (account.get(FIELD) as? Map<*, *>)?.get("id") as? String
            if (account.exists() && (onAccount == null || onAccount == mine || account.getBoolean(FIELD_SHARED) == true)) {
                tx.update(doc, "fcmToken", clean)
            }
        }.addOnFailureListener { Log.d(TAG, "Push token not saved now, the app does it when it opens: ${it.message}") }
    }

    /**
     * Before leaving an account that moved to another phone: gives what was logged here time to reach
     * the server. Whatever doesn't make it stays on this phone and is sent at the next sign-in here.
     */
    suspend fun uploadBeforeLeaving() {
        withTimeoutOrNull(UPLOAD_WAIT_MS) { runCatching { Firebase.firestore.waitForPendingWrites().await() } }
        forgetPushToken()
    }

    /**
     * Before a normal sign-out: this phone stops being the account's phone and stops getting its
     * messages. A transaction, so offline it does nothing instead of waiting in the queue and
     * clearing another phone's sign-in later.
     */
    suspend fun release(context: Context, uid: String) {
        val mine = id(context)
        val db = Firebase.firestore
        val doc = db.collection("users").document(uid)
        withTimeoutOrNull(SIGN_OUT_WAIT_MS) {
            runCatching {
                db.runTransaction { tx ->
                    if ((tx.get(doc).get(FIELD) as? Map<*, *>)?.get("id") == mine) {
                        tx.update(doc, mapOf(FIELD to FieldValue.delete(), "fcmToken" to FieldValue.delete()))
                    }
                }.await()
            }
        }
        forgetPushToken()
    }

    @Suppress("DEPRECATION")
    private fun forgetPushToken() {
        runCatching { FirebaseMessaging.getInstance().deleteToken() }
    }
}
