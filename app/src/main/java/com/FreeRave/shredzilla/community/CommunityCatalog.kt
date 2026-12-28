package com.FreeRave.shredzilla.community

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.models.CatalogGroup
import com.FreeRave.shredzilla.models.exerciseCatalog
import com.FreeRave.shredzilla.models.exerciseIdOf
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

/** How a custom or community exercise is typically loaded. */
enum class ExerciseLoadMode(val key: String, val labelRes: Int) {
    WEIGHT("weight", R.string.community_load_weight),
    PLATES("plates", R.string.community_load_plates),
    BODYWEIGHT("bodyweight", R.string.community_load_bodyweight),
    PER_SIDE("per_side", R.string.community_load_per_side);

    companion object {
        fun fromStored(raw: String?): ExerciseLoadMode =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: WEIGHT
    }
}

/** User-owned metadata for a custom exercise so Muscle Heatmap & Stats classify it accurately. */
data class CustomExerciseMeta(
    val id: String,
    val name: String,
    val muscle: String,
    val loadMode: ExerciseLoadMode = ExerciseLoadMode.WEIGHT
)

/** Approved community exercise synced live from Firestore `catalog/community_exercises`. */
data class CommunityExercise(
    val id: String,
    val name: String,
    val muscle: String,
    val loadMode: ExerciseLoadMode = ExerciseLoadMode.WEIGHT,
    /** Optional localized names keyed by ISO 639-1 code (`ar`, `de`, `fr`, `ru`, `en`). */
    val names: Map<String, String> = emptyMap()
) {
    fun localizedName(languageCode: String): String {
        val code = languageCode.substringBefore('-').lowercase()
        return names[code]?.takeIf { it.isNotBlank() } ?: name
    }
}

/** One exercise suggestion submitted by the signed-in user, with live moderation status. */
data class ExerciseSubmissionSummary(
    val id: String,
    val name: String,
    val muscle: String,
    val loadMode: ExerciseLoadMode = ExerciseLoadMode.WEIGHT,
    /** `"pending"`, `"approved"`, or `"rejected"`. */
    val status: String = "pending",
    val createdAtMillis: Long = 0L
)

/**
 * Runtime registry merging the built-in catalog, live OTA community exercises (cached 24h locally),
 * and the signed-in user's custom exercise muscle tags. Kept thread-safe and Compose-observable.
 */
object ExerciseCatalogRegistry {
    private const val PREFS_NAME = "community_catalog_cache"
    private const val KEY_JSON = "entries_json"
    private const val KEY_FETCHED_AT = "fetched_at"
    private const val CACHE_TTL_MS = 24L * 60 * 60 * 1000
    private const val TAG = "CommunityCatalog"

    val validMuscles: List<String> = exerciseCatalog.map { it.muscle }

    private val lock = Any()
    private var communityList: List<CommunityExercise> = emptyList()
    private var communityById: Map<String, CommunityExercise> = emptyMap()
    private var customMetaById: Map<String, CustomExerciseMeta> = emptyMap()

    /** Incremented on any catalog update so Compose remember() blocks recompute cleanly. */
    var revision by mutableIntStateOf(0)
        private set

    fun setCommunityExercises(entries: List<CommunityExercise>) {
        val cleaned = entries
            .filter { it.name.isNotBlank() && it.muscle in validMuscles }
            .distinctBy { it.id.ifBlank { exerciseIdOf(it.name) } }
            .map { it.copy(id = it.id.ifBlank { exerciseIdOf(it.name) }) }
        synchronized(lock) {
            communityList = cleaned
            communityById = cleaned.associateBy { it.id }
        }
        revision++
    }

    fun setCustomExerciseMeta(entries: Map<String, CustomExerciseMeta>) {
        val cleaned = entries.filterValues { it.muscle in validMuscles }
        synchronized(lock) {
            customMetaById = cleaned
        }
        revision++
    }

    fun putCustomExerciseMeta(meta: CustomExerciseMeta) {
        if (meta.muscle !in validMuscles) return
        synchronized(lock) {
            customMetaById = customMetaById + (meta.id to meta)
        }
        revision++
    }

    fun clearCustomExerciseMeta() {
        synchronized(lock) {
            customMetaById = emptyMap()
        }
        revision++
    }

    /** Built-in catalog merged with approved community exercises (deduplicated by canonical id). */
    fun allCatalogGroups(): List<CatalogGroup> {
        val extras = synchronized(lock) { communityList }
        if (extras.isEmpty()) return exerciseCatalog
        val builtInIds = exerciseCatalog.flatMap { it.exercises }.mapTo(hashSetOf(), ::exerciseIdOf)
        val byMuscle = extras.filter { it.id !in builtInIds }.groupBy { it.muscle }
        return exerciseCatalog.map { group ->
            val added = byMuscle[group.muscle].orEmpty().map { it.name }
            if (added.isEmpty()) group else group.copy(exercises = group.exercises + added)
        }
    }

    /** Returns the muscle group for a custom or community exercise, or null to let built-in lookup run. */
    fun muscleForExercise(exerciseId: String): String? = synchronized(lock) {
        customMetaById[exerciseId]?.muscle ?: communityById[exerciseId]?.muscle
    }

    /** Returns a localized display name if [canonicalName] came from the community catalog. */
    fun localizedCommunityName(canonicalName: String, languageCode: String): String? {
        val id = exerciseIdOf(canonicalName)
        return synchronized(lock) { communityById[id]?.localizedName(languageCode) }
    }

    fun catalogNameForId(id: String): String? = synchronized(lock) {
        communityById[id]?.name ?: customMetaById[id]?.name
    }

    /** Approved exercises contributed by the community (live OTA). */
    fun communityExercisesList(): List<CommunityExercise> = synchronized(lock) { communityList }

    /**
     * Listens to the signed-in user's own exercise suggestions so they can track In review /
     * Approved status live without needing any Firestore composite index.
     */
    fun listenUserSubmissions(
        context: Context,
        uid: String,
        onUpdate: (List<ExerciseSubmissionSummary>) -> Unit
    ): ListenerRegistration? {
        if (runCatching { FirebaseApp.getApps(context).isEmpty() }.getOrDefault(true)) return null
        return runCatching {
            Firebase.firestore.collection("exerciseSubmissions")
                .whereEqualTo("uid", uid)
                .addSnapshotListener { snap, e ->
                    if (e != null || snap == null) return@addSnapshotListener
                    val items = snap.documents.mapNotNull { doc ->
                        val name = doc.getString("name")?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val muscle = doc.getString("muscle")?.trim().orEmpty()
                        val loadMode = ExerciseLoadMode.fromStored(doc.getString("loadMode"))
                        val status = doc.getString("status")?.trim()?.lowercase().orEmpty().ifBlank { "pending" }
                        val created = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                        ExerciseSubmissionSummary(
                            id = doc.id,
                            name = name,
                            muscle = muscle,
                            loadMode = loadMode,
                            status = status,
                            createdAtMillis = created
                        )
                    }.sortedByDescending { it.createdAtMillis }
                    onUpdate(items)
                }
        }.getOrNull()
    }

    /**
     * Loads cached community exercises immediately (offline-first) and refreshes from Firestore
     * `catalog/community_exercises` at most once every 24 hours.
     */
    fun syncCommunityCatalog(context: Context, force: Boolean = false) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getString(KEY_JSON, null)?.let { cached ->
            val parsed = parseCommunityCatalogJson(cached)
            if (parsed.isNotEmpty()) setCommunityExercises(parsed)
        }
        val lastFetched = prefs.getLong(KEY_FETCHED_AT, 0L)
        if (!force && System.currentTimeMillis() - lastFetched < CACHE_TTL_MS) return
        if (runCatching { FirebaseApp.getApps(context).isEmpty() }.getOrDefault(true)) return

        runCatching {
            Firebase.firestore.collection("catalog").document("community_exercises").get()
                .addOnSuccessListener { doc ->
                    val raw = doc.get("exercises") as? List<*> ?: emptyList<Any>()
                    val parsed = parseCommunityCatalogMaps(raw)
                    setCommunityExercises(parsed)
                    prefs.edit()
                        .putString(KEY_JSON, serializeCommunityCatalogJson(parsed))
                        .putLong(KEY_FETCHED_AT, System.currentTimeMillis())
                        .apply()
                }
                .addOnFailureListener { e -> Log.d(TAG, "Community catalog refresh skipped: ${e.message}") }
        }
    }

    /** Validates and submits a user's custom exercise suggestion for admin moderation. */
    suspend fun submitExerciseSuggestion(
        uid: String,
        name: String,
        muscle: String,
        loadMode: ExerciseLoadMode,
        localeTag: String
    ): Result<Unit> = runCatching {
        val cleanName = sanitizeExerciseName(name)
            ?: error("Exercise name must be between 2 and 80 characters.")
        require(muscle in validMuscles) { "Invalid muscle group: $muscle" }
        val payload = hashMapOf(
            "uid" to uid,
            "name" to cleanName,
            "normalizedId" to exerciseIdOf(cleanName),
            "muscle" to muscle,
            "loadMode" to loadMode.key,
            "locale" to localeTag.take(12),
            "status" to "pending",
            "createdAt" to Timestamp.now()
        )
        Firebase.firestore.collection("exerciseSubmissions").add(payload).await()
    }
}

internal fun sanitizeExerciseName(raw: String): String? {
    val cleaned = raw.trim().replace(Regex("\\s+"), " ")
    return cleaned.takeIf { it.length in 2..80 }
}

internal fun parseCommunityCatalogMaps(rawList: List<*>): List<CommunityExercise> =
    rawList.mapNotNull { entry ->
        val map = entry as? Map<*, *> ?: return@mapNotNull null
        val name = (map["name"] as? String)?.trim()?.takeIf { it.length in 2..80 } ?: return@mapNotNull null
        val muscle = (map["muscle"] as? String)?.trim() ?: return@mapNotNull null
        if (muscle !in ExerciseCatalogRegistry.validMuscles) return@mapNotNull null
        val id = (map["id"] as? String)?.trim()?.takeIf { it.isNotBlank() } ?: exerciseIdOf(name)
        val loadMode = ExerciseLoadMode.fromStored(map["loadMode"] as? String)
        val namesMap = (map["names"] as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
            val ks = (k as? String)?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val vs = (v as? String)?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            ks to vs
        }?.toMap().orEmpty()
        CommunityExercise(id = id, name = name, muscle = muscle, loadMode = loadMode, names = namesMap)
    }

internal fun serializeCommunityCatalogJson(entries: List<CommunityExercise>): String =
    JSONArray(entries.map { e ->
        JSONObject()
            .put("id", e.id)
            .put("name", e.name)
            .put("muscle", e.muscle)
            .put("loadMode", e.loadMode.key)
            .put("names", JSONObject(e.names))
    }).toString()

internal fun parseCommunityCatalogJson(raw: String): List<CommunityExercise> = runCatching {
    val arr = JSONArray(raw)
    (0 until arr.length()).mapNotNull { idx ->
        val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
        val name = obj.optString("name").trim().takeIf { it.length in 2..80 } ?: return@mapNotNull null
        val muscle = obj.optString("muscle").trim()
        if (muscle !in ExerciseCatalogRegistry.validMuscles) return@mapNotNull null
        val id = obj.optString("id").trim().ifBlank { exerciseIdOf(name) }
        val loadMode = ExerciseLoadMode.fromStored(obj.optString("loadMode"))
        val namesObj = obj.optJSONObject("names")
        val names = buildMap {
            namesObj?.keys()?.forEach { k ->
                val v = namesObj.optString(k).trim()
                if (v.isNotBlank()) put(k, v)
            }
        }
        CommunityExercise(id = id, name = name, muscle = muscle, loadMode = loadMode, names = names)
    }
}.getOrDefault(emptyList())
