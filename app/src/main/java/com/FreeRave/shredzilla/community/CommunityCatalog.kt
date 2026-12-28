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
    val names: Map<String, String> = emptyMap(),
    /** Optional contributor display name shown to motivate other lifters to contribute. */
    val addedBy: String = "",
    /** Ids this exercise had before it was renamed, so sets logged under them still find it. */
    val formerIds: List<String> = emptyList()
) {
    fun localizedName(languageCode: String): String {
        val code = languageCode.substringBefore('-').lowercase()
        return names[code]?.takeIf { it.isNotBlank() } ?: name
    }
}

enum class ExerciseSource { BUILT_IN, COMMUNITY, CUSTOM }

/** Describes where an already-existing exercise lives so users can jump straight to it instead of duplicating. */
data class ExistingExerciseMatch(
    val canonicalName: String,
    val displayName: String,
    val muscle: String?,
    val source: ExerciseSource
)

/** One exercise suggestion submitted by the signed-in user, with live moderation status. */
data class ExerciseSubmissionSummary(
    val id: String,
    val name: String,
    val muscle: String,
    val loadMode: ExerciseLoadMode = ExerciseLoadMode.WEIGHT,
    /** `"pending"`, `"approved"`, or `"rejected"`. */
    val status: String = "pending",
    val createdAtMillis: Long = 0L,
    /** What the reviewer wrote to this person, in their own words; blank when there's no note. */
    val note: String = "",
    /** When the note was written: a new note on an old suggestion is shown again. */
    val noteAtMillis: Long = 0L,
    /** The name the user typed when it was published under a different one, otherwise null. */
    val renamedFrom: String? = null,
    val reviewedAtMillis: Long = 0L
) {
    /** One note, one alert: editing it makes a new key. The server puts the same key in the push. */
    val noteKey: String get() = "$id:note:$noteAtMillis"
    val newsAtMillis: Long get() = maxOf(reviewedAtMillis, noteAtMillis)
}

/** Longest reviewer note, the same as in functions/community.js. */
internal const val MAX_NOTE_LENGTH = 400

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
        // The app finds everything by exerciseIdOf(name). Older catalog entries carry a different id
        // for names with a hyphen or brackets, or keep the one from before a rename.
        val cleaned = entries
            .filter { it.name.isNotBlank() && it.muscle in validMuscles }
            .map {
                val id = exerciseIdOf(it.name)
                it.copy(id = id, formerIds = (it.formerIds + it.id).filter { old -> old.isNotBlank() && old != id }.distinct())
            }
            .distinctBy { it.id }
        synchronized(lock) {
            communityList = cleaned
            communityById = cleaned.flatMap { e -> e.formerIds.map { it to e } }.toMap() + cleaned.associateBy { it.id }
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

    /** Maximum pending exercise suggestions a single user may have in review at once. */
    const val MAX_PENDING_SUBMISSIONS = 5

    class PendingLimitExceededException : IllegalStateException("Too many pending exercise suggestions.")

    /** Returns the muscle group for a custom or community exercise, or null to let built-in lookup run. */
    fun muscleForExercise(exerciseId: String): String? = synchronized(lock) {
        customMetaById[exerciseId]?.muscle ?: communityById[exerciseId]?.muscle
    }

    /** Returns the preferred load style for a custom or community exercise, or null to use default Weight. */
    fun loadModeForExercise(exerciseId: String): ExerciseLoadMode? = synchronized(lock) {
        customMetaById[exerciseId]?.loadMode ?: communityById[exerciseId]?.loadMode
    }

    /** Returns a localized display name if [canonicalName] came from the community catalog. */
    fun localizedCommunityName(canonicalName: String, languageCode: String): String? {
        val id = exerciseIdOf(canonicalName)
        return synchronized(lock) { communityById[id]?.localizedName(languageCode) }
    }

    /** Every name a community exercise goes by; empty for any other. */
    internal fun communityNames(canonicalName: String): List<String> = synchronized(lock) {
        communityById[exerciseIdOf(canonicalName)]?.let { listOf(it.name) + it.names.values }.orEmpty()
    }

    /** Returns the contributor's public display name if [exerciseId] came from the community catalog. */
    fun contributorForExercise(exerciseId: String): String? = synchronized(lock) {
        communityById[exerciseId]?.addedBy?.takeIf { it.isNotBlank() }
    }

    /**
     * Checks whether [rawName] already exists in the built-in catalog, live community catalog, or
     * the user's own custom exercises (matching canonical English, localized names, and minor
     * punctuation/plural variations) so we can point the lifter right to it instead of duplicating.
     * Only [customNames] counts as the user's own: one they removed from their library can be made again.
     */
    fun findExistingExerciseMatch(
        rawName: String,
        customNames: Collection<String> = emptyList(),
        languageCode: String = "en",
        localizedBuiltinLookup: (String) -> String = { it },
        builtInKeys: (String) -> List<String> = ExerciseNames::keysOfBuiltIn
    ): ExistingExerciseMatch? {
        val targetKey = normalizeExerciseLookupKey(rawName)
        if (targetKey.length < 2) return null

        // 1. Built-in catalog, by its name in every language and by what gyms call it
        for (group in exerciseCatalog) {
            for (exName in group.exercises) {
                if (builtInKeys(exName).any { lookupKeysMatch(targetKey, it) }) {
                    return ExistingExerciseMatch(
                        canonicalName = exName,
                        displayName = localizedBuiltinLookup(exName),
                        muscle = group.muscle,
                        source = ExerciseSource.BUILT_IN
                    )
                }
            }
        }

        // 2. Live community catalog (checks canonical name + all 5 localized translations)
        val communitySnapshot = synchronized(lock) { communityList }
        for (ex in communitySnapshot) {
            val allAliases = buildList {
                add(ex.name)
                addAll(ex.names.values)
            }
            if (allAliases.any { lookupKeysMatch(targetKey, normalizeExerciseLookupKey(it)) }) {
                return ExistingExerciseMatch(
                    canonicalName = ex.name,
                    displayName = ex.localizedName(languageCode),
                    muscle = ex.muscle,
                    source = ExerciseSource.COMMUNITY
                )
            }
        }

        // 3. User's own custom exercises
        for (ownName in customNames) {
            if (lookupKeysMatch(targetKey, normalizeExerciseLookupKey(ownName))) {
                val id = exerciseIdOf(ownName)
                return ExistingExerciseMatch(
                    canonicalName = ownName,
                    displayName = localizedBuiltinLookup(ownName),
                    muscle = synchronized(lock) { customMetaById[id]?.muscle },
                    source = ExerciseSource.CUSTOM
                )
            }
        }
        return null
    }

    fun catalogNameForId(id: String): String? = synchronized(lock) {
        // Not for a former id: sets logged under the old name must keep that name (and id)
        communityById[id]?.takeIf { it.id == id }?.name ?: customMetaById[id]?.name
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
        languageCode: String = "en",
        onUpdate: (List<ExerciseSubmissionSummary>) -> Unit
    ): ListenerRegistration? {
        if (runCatching { FirebaseApp.getApps(context).isEmpty() }.getOrDefault(true)) return null
        val lang = languageCode.substringBefore('-').lowercase()
        return runCatching {
            Firebase.firestore.collection("exerciseSubmissions")
                .whereEqualTo("uid", uid)
                .addSnapshotListener { snap, e ->
                    if (e != null || snap == null) return@addSnapshotListener
                    val items = snap.documents.mapNotNull { doc ->
                        val rawName = doc.getString("name")?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val approvedName = doc.getString("approvedName")?.trim()?.takeIf { it.isNotBlank() }
                        val localizedFromMap = (doc.get("names") as? Map<*, *>)?.get(lang)?.toString()?.trim()?.takeIf { it.isNotBlank() }
                        val displayName = localizedFromMap ?: approvedName ?: rawName
                        val muscle = doc.getString("muscle")?.trim().orEmpty()
                        val loadMode = ExerciseLoadMode.fromStored(doc.getString("loadMode"))
                        val status = doc.getString("status")?.trim()?.lowercase().orEmpty().ifBlank { "pending" }
                        val created = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                        val published = status == "approved" && approvedName != null
                        ExerciseSubmissionSummary(
                            id = doc.id,
                            name = displayName,
                            muscle = muscle,
                            loadMode = loadMode,
                            status = status,
                            createdAtMillis = created,
                            note = doc.getString("adminNote")?.trim().orEmpty().take(MAX_NOTE_LENGTH),
                            noteAtMillis = doc.getTimestamp("adminNoteAt")?.toDate()?.time ?: 0L,
                            reviewedAtMillis = listOf("reviewedAt", "rewardedAt").maxOf { doc.getTimestamp(it)?.toDate()?.time ?: 0L },
                            renamedFrom = rawName.takeIf {
                                published && normalizeExerciseLookupKey(it) != normalizeExerciseLookupKey(approvedName.orEmpty()) &&
                                    normalizeExerciseLookupKey(it) != normalizeExerciseLookupKey(displayName)
                            }
                        )
                    }.sortedByDescending { it.createdAtMillis }
                    onUpdate(items)
                }
        }.getOrNull()
    }

    /**
     * Loads cached community exercises immediately (offline-first) and refreshes from Firestore
     * `catalog/community_exercises` at most once every 24 hours (or immediately if cache is empty
     * or [force] is true).
     */
    fun syncCommunityCatalog(context: Context, force: Boolean = false) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        var cachedCount = 0
        prefs.getString(KEY_JSON, null)?.let { cached ->
            val parsed = parseCommunityCatalogJson(cached)
            cachedCount = parsed.size
            if (parsed.isNotEmpty()) setCommunityExercises(parsed)
        }
        val lastFetched = prefs.getLong(KEY_FETCHED_AT, 0L)
        if (!force && cachedCount > 0 && System.currentTimeMillis() - lastFetched < CACHE_TTL_MS) return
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
        localeTag: String,
        contributorName: String? = null
    ): Result<Unit> = runCatching {
        val cleanName = sanitizeExerciseName(name)
            ?: error("Exercise name must be between 2 and 80 characters.")
        require(muscle in validMuscles) { "Invalid muscle group: $muscle" }
        val existingSnap = Firebase.firestore.collection("exerciseSubmissions")
            .whereEqualTo("uid", uid)
            .get()
            .await()
        val pendingCount = existingSnap.documents.count {
            it.getString("status").orEmpty().ifBlank { "pending" }.equals("pending", ignoreCase = true)
        }
        if (pendingCount >= MAX_PENDING_SUBMISSIONS) {
            throw PendingLimitExceededException()
        }
        val cleanContributor = sanitizeContributorName(contributorName)
        val payload = hashMapOf<String, Any>(
            "uid" to uid,
            "name" to cleanName,
            "normalizedId" to exerciseIdOf(cleanName),
            "muscle" to muscle,
            "loadMode" to loadMode.key,
            "locale" to localeTag.take(12),
            "status" to "pending",
            "createdAt" to Timestamp.now()
        )
        if (cleanContributor.isNotBlank()) {
            payload["contributorName"] = cleanContributor
        }
        Firebase.firestore.collection("exerciseSubmissions").add(payload).await()
    }
}

internal fun sanitizeExerciseName(raw: String): String? {
    val cleaned = raw.trim().replace(Regex("\\s+"), " ")
    return cleaned.takeIf { it.length in 2..80 && it.any(Char::isLetterOrDigit) }
}

internal fun sanitizeContributorName(raw: String?): String {
    var clean = raw?.trim()?.replace(Regex("\\s+"), " ").orEmpty()
    if (clean.isBlank()) return ""
    if ('@' in clean) clean = clean.substringBefore('@').trim()
    return clean.take(40)
}

private val lookupMarks = Regex("\\p{Mn}+|\u0640")
private val lookupSeparators = Regex("[^\\p{L}\\p{N}]+")

internal fun normalizeExerciseLookupKey(raw: String): String {
    // Split into letters and marks, then drop the marks: hamza, tashkeel, umlauts and accents
    val plain = java.text.Normalizer.normalize(raw.trim().lowercase(), java.text.Normalizer.Form.NFD)
        .replace(lookupMarks, "")
        .replace('ة', 'ه')
        .replace('ى', 'ي')
    return plain
        .split(lookupSeparators)
        .filter { it.isNotEmpty() }
        // "The" in Arabic is part of the word: ضغط الصدر and ضغط صدر are the same exercise
        .joinToString(" ") { if (it.startsWith("ال") && it.length > 4) it.drop(2) else it }
}

private fun lookupKeysMatch(a: String, b: String): Boolean {
    if (a.isBlank() || b.isBlank()) return false
    if (a == b) return true
    val aSingular = a.removeSuffix("s")
    val bSingular = b.removeSuffix("s")
    return aSingular.length >= 4 && aSingular == bSingular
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
        val addedBy = sanitizeContributorName(map["addedBy"] as? String)
        val formerIds = (map["formerIds"] as? List<*>)?.filterIsInstance<String>().orEmpty()
        CommunityExercise(id = id, name = name, muscle = muscle, loadMode = loadMode, names = namesMap, addedBy = addedBy, formerIds = formerIds)
    }

internal fun serializeCommunityCatalogJson(entries: List<CommunityExercise>): String =
    JSONArray(entries.map { e ->
        JSONObject()
            .put("id", e.id)
            .put("name", e.name)
            .put("muscle", e.muscle)
            .put("loadMode", e.loadMode.key)
            .put("names", JSONObject(e.names))
            .put("addedBy", e.addedBy)
            .put("formerIds", JSONArray(e.formerIds))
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
        val addedBy = sanitizeContributorName(obj.optString("addedBy"))
        val formerIds = obj.optJSONArray("formerIds")?.let { ids -> (0 until ids.length()).map(ids::optString) }.orEmpty()
        CommunityExercise(id = id, name = name, muscle = muscle, loadMode = loadMode, names = names, addedBy = addedBy, formerIds = formerIds)
    }
}.getOrDefault(emptyList())
