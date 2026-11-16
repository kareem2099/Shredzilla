package com.FreeRave.shredzilla.pro

import android.content.Context
import android.util.Log
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

/**
 * Sends each supporter tip to the recordTip Cloud Function, which asks Google Play whether the
 * purchase is real and only then counts it on the account. Tips that can't be sent yet (offline,
 * Play unreachable) are kept on the device and sent again on the next start; the server counts
 * each purchase once, so sending one twice is harmless.
 */
class TipReporter(context: Context) {
    private val prefs = context.getSharedPreferences("pending_tips", Context.MODE_PRIVATE)
    private val functions = FirebaseFunctions.getInstance("us-central1")

    private data class Pending(val uid: String, val productId: String, val purchaseToken: String)

    /** Keeps the tip, then tries to send it right away. */
    suspend fun report(uid: String, productId: String, purchaseToken: String) {
        save(load().filterNot { it.purchaseToken == purchaseToken } + Pending(uid, productId, purchaseToken))
        sendPending(uid)
    }

    /** Sends the tips this account bought that the server hasn't seen yet. */
    suspend fun sendPending(uid: String) {
        for (tip in load().filter { it.uid == uid }) {
            if (!send(tip)) return // the server or network isn't reachable; try again next start
            save(load().filterNot { it.purchaseToken == tip.purchaseToken })
        }
    }

    /** True when the server gave its answer (counted, already counted, or not a real purchase). */
    private suspend fun send(tip: Pending): Boolean = try {
        functions.getHttpsCallable("recordTip")
            .call(mapOf("productId" to tip.productId, "purchaseToken" to tip.purchaseToken))
            .await()
        true
    } catch (e: FirebaseFunctionsException) {
        when (e.code) {
            // Answers about this purchase itself: sending it again won't change them
            FirebaseFunctionsException.Code.INVALID_ARGUMENT, FirebaseFunctionsException.Code.NOT_FOUND -> true
            else -> false.also { Log.w(TAG, "Tip not sent yet: ${e.code}") }
        }
    } catch (e: Exception) {
        Log.w(TAG, "Tip not sent yet", e)
        false
    }

    private fun load(): List<Pending> = runCatching {
        val array = JSONArray(prefs.getString(KEY, "[]"))
        (0 until array.length()).map { i ->
            array.getJSONObject(i).run { Pending(getString("uid"), getString("productId"), getString("purchaseToken")) }
        }
    }.getOrDefault(emptyList())

    private fun save(tips: List<Pending>) {
        val array = JSONArray()
        tips.forEach { array.put(JSONObject().put("uid", it.uid).put("productId", it.productId).put("purchaseToken", it.purchaseToken)) }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private companion object {
        const val TAG = "TipReporter"
        const val KEY = "pending"
    }
}
