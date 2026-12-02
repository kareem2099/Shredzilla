package com.FreeRave.shredzilla.auth

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import com.google.firebase.firestore.SetOptions
import com.google.firebase.auth.userProfileChangeRequest

/** Sign-up couldn't finish, so the half-created account was removed again. AuthErrorMapper keys off this text. */
internal const val ACCOUNT_SETUP_FAILED = "Account setup failed"
private const val ONBOARDING_WRITE_TIMEOUT_MS = 2_500L

class FirebaseEmailPasswordAuth {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    internal val db: FirebaseFirestore = FirebaseFirestore.getInstance() // Made internal

    suspend fun createUser(name: String, email: String, pass: String): Result<FirebaseUser> {
        return try {
            val authResult = auth.createUserWithEmailAndPassword(email, pass).await()
            val firebaseUser = authResult.user
            if (firebaseUser != null) {
                try {
                    // The app reads the name from the auth profile (greeting, settings), so set it there too
                    firebaseUser.updateProfile(userProfileChangeRequest { displayName = name }).await()
                    // The profile is written to the device first and syncs on its own; waiting for the
                    // server here used to hang on a weak connection and then undo the new account
                    val user = hashMapOf(
                        "uid" to firebaseUser.uid,
                        "name" to name,
                        "email" to email
                    )
                    db.collection("users").document(firebaseUser.uid).set(user, SetOptions.merge())
                        .addOnFailureListener { e -> Log.e("Auth", "Profile write failed", e) }
                    Result.success(firebaseUser)
                } catch (e: Exception) {
                    // If profile setup fails, rollback the Firebase Auth creation
                    try {
                        firebaseUser.delete().await()
                    } catch (deleteException: Exception) {
                        Log.e("Auth", "Rollback failed: ${deleteException.message}")
                    } finally {
                        // Ensure the device isn't left signed in if rollback delete also failed (e.g. offline)
                        auth.signOut()
                    }
                    Result.failure(Exception(ACCOUNT_SETUP_FAILED, e))
                }
            } else {
                Result.failure(Exception("Firebase user was null after creation."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInUser(email: String, pass: String): Result<FirebaseUser> {
        return try {
            val result = auth.signInWithEmailAndPassword(email, pass).await()
            val user = result.user ?: return Result.failure(Exception("Firebase user was null after sign-in."))
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getCurrentUser(): FirebaseUser? {
        return auth.currentUser
    }

    fun signOut() {
        auth.signOut()
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserOnboardingData(userId: String, data: Map<String, Any>): Result<Unit> {
        return try {
            val task = db.collection("users").document(userId)
                .set(data, SetOptions.merge())
                .addOnFailureListener { e -> Log.e("Auth", "Onboarding write failed", e) }
            try {
                withTimeout(ONBOARDING_WRITE_TIMEOUT_MS) { task.await() }
            } catch (e: TimeoutCancellationException) {
                // Firestore already queued the write in its local persistent cache; don't trap the user offline
                Log.w("Auth", "Onboarding write timed out waiting for server; continuing with local cache", e)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getUserData(userId: String): Result<Map<String, Any>?> {
        return UserFirestoreHelper.getUserData(userId)
    }
}
