package com.FreeRave.shredzilla.community

import com.FreeRave.shredzilla.models.exerciseIdOf
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

/** One exercise inside a shared split. Canonical [id] lets any of the 5 languages display it natively. */
data class SharedSplitExercise(
    val id: String,
    val name: String,
    val muscle: String? = null
)

/** Privacy-safe public split snapshot stored in Firestore `sharedSplits/{code}` (never weights/notes). */
data class SharedSplit(
    val code: String,
    val title: String,
    val exercises: List<SharedSplitExercise>,
    val targetSetsMin: Int? = null,
    val targetSetsMax: Int? = null,
    val creatorName: String? = null,
    val creatorUid: String? = null,
    val importCount: Int = 0,
    /** The creator's own list this came from, so sharing it again reuses the same link. */
    val listId: String? = null
) {
    /** Links made before 2.0.2 don't name their list; those are matched by title. */
    fun isShareOf(listId: String, listTitle: String): Boolean =
        if (this.listId != null) this.listId == listId else title == listTitle.trim().take(80)

    val formattedCode: String get() = formatShareCode(code)
    val shareUrl: String get() = shareUrlForCode(code)
    val targetSetsRange: IntRange?
        get() = if (targetSetsMin != null && targetSetsMax != null && targetSetsMin in 1..10 && targetSetsMax in targetSetsMin..10) {
            targetSetsMin..targetSetsMax
        } else null
}

private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
private const val CODE_LENGTH = 6
private const val MAX_SPLIT_EXERCISES = 40
private val RANDOM = SecureRandom()

fun generateShareCode(): String = buildString(CODE_LENGTH) {
    repeat(CODE_LENGTH) { append(CODE_ALPHABET[RANDOM.nextInt(CODE_ALPHABET.length)]) }
}

/** Formats `"A7K9M2"` as `"A7K-9M2"` for easy reading across a gym floor. */
fun formatShareCode(code: String): String {
    val clean = code.uppercase().filter { it in CODE_ALPHABET }
    return if (clean.length == CODE_LENGTH) "${clean.substring(0, 3)}-${clean.substring(3)}" else clean
}

fun shareUrlForCode(code: String): String = "https://dotsuite.dev/split/${code.uppercase()}"

/**
 * Extracts a normalized 6-character share code from any user input:
 * - raw code (`"A7K9M2"` or `"a7k-9m2"`)
 * - web link (`"https://dotsuite.dev/split/A7K9M2?ref=wa"`)
 * - custom deep link (`"dotshredzilla://split/A7K-9M2"`)
 */
fun extractSplitCode(raw: String?): String? {
    val input = raw?.trim().orEmpty()
    if (input.isBlank()) return null
    val pathSegment = Regex("(?:https?://(?:www\\.)?dotsuite\\.dev/split/|dotshredzilla://split/)([A-Za-z0-9-]+)", RegexOption.IGNORE_CASE)
        .find(input)?.groupValues?.getOrNull(1)
        ?: input
    val normalized = pathSegment.uppercase().replace("-", "").replace(" ", "")
    return normalized.takeIf { it.length == CODE_LENGTH && it.all { ch -> ch in CODE_ALPHABET } }
}

internal fun parseSharedSplitMap(code: String, data: Map<String, Any?>): SharedSplit? {
    val title = (data["title"] as? String)?.trim()?.takeIf { it.length in 1..80 } ?: return null
    val rawExercises = data["exercises"] as? List<*> ?: return null
    val exercises = rawExercises.mapNotNull { entry ->
        val m = entry as? Map<*, *> ?: return@mapNotNull null
        val name = (m["name"] as? String)?.trim()?.takeIf { it.length in 1..80 } ?: return@mapNotNull null
        val muscle = (m["muscle"] as? String)?.trim()?.takeIf { it in ExerciseCatalogRegistry.validMuscles }
        // Someone else wrote this: the id always comes from the name, never from what they sent
        SharedSplitExercise(id = exerciseIdOf(name), name = name, muscle = muscle)
    }.distinctBy { it.id }.take(MAX_SPLIT_EXERCISES)
    if (exercises.isEmpty()) return null
    return SharedSplit(
        code = code,
        title = title,
        exercises = exercises,
        targetSetsMin = (data["targetSetsMin"] as? Number)?.toInt(),
        targetSetsMax = (data["targetSetsMax"] as? Number)?.toInt(),
        creatorName = (data["creatorName"] as? String)?.trim()?.take(40)?.takeIf { it.isNotBlank() },
        creatorUid = (data["creatorUid"] as? String)?.trim()?.takeIf { it.isNotBlank() },
        importCount = (data["importCount"] as? Number)?.toInt() ?: 0,
        listId = (data["listId"] as? String)?.trim()?.takeIf { it.isNotBlank() }
    )
}

object SplitSharingRepository {

    private fun splits() = Firebase.firestore.collection("sharedSplits")

    private fun shareableExercises(exercises: List<SharedSplitExercise>) =
        exercises.filter { it.name.isNotBlank() }.map { it.copy(name = it.name.trim().take(80)) }
            .distinctBy { it.id }.take(MAX_SPLIT_EXERCISES)

    private fun exerciseMaps(exercises: List<SharedSplitExercise>) = exercises.map { ex ->
        buildMap<String, Any> {
            put("id", ex.id)
            put("name", ex.name)
            ex.muscle?.let { put("muscle", it) }
        }
    }

    /**
     * Fails right away without a connection. A write alone would wait in the queue instead, and the
     * sheet would say something about the public page that isn't true yet.
     */
    private suspend fun requireOnline(code: String) {
        check(splits().document(code).get(Source.SERVER).await().exists()) { "This split isn't shared anymore." }
    }

    /** Every link [uid] has out for this list, newest first; 2.0.1 made a new one each time the sheet opened. */
    private suspend fun linksFor(uid: String, listId: String, title: String): List<SharedSplit> =
        splits().whereEqualTo("creatorUid", uid).get(Source.SERVER).await().documents
            .sortedByDescending { it.getTimestamp("createdAt")?.toDate()?.time ?: 0L }
            .mapNotNull { doc -> parseSharedSplitMap(doc.id, doc.data.orEmpty()) }
            .filter { it.isShareOf(listId, title) }

    /** The link this list is already shared with, or null when it isn't shared. */
    suspend fun findShared(uid: String, listId: String, title: String): Result<SharedSplit?> =
        runCatching { linksFor(uid, listId, title).firstOrNull() }

    /** Puts the list as it is now behind the link people already have. */
    suspend fun updateSplit(
        split: SharedSplit,
        title: String,
        exercises: List<SharedSplitExercise>,
        targetSets: IntRange?
    ): Result<SharedSplit> = runCatching {
        val cleanTitle = title.trim().take(80)
        val cleanExercises = shareableExercises(exercises)
        require(cleanTitle.isNotEmpty() && cleanExercises.isNotEmpty()) { "Nothing to share." }
        requireOnline(split.code)
        splits().document(split.code).update(
            mapOf(
                "title" to cleanTitle,
                "exercises" to exerciseMaps(cleanExercises),
                "targetSetsMin" to (targetSets?.first ?: FieldValue.delete()),
                "targetSetsMax" to (targetSets?.last ?: FieldValue.delete())
            )
        ).await()
        split.copy(title = cleanTitle, exercises = cleanExercises, targetSetsMin = targetSets?.first, targetSetsMax = targetSets?.last)
    }

    /** Takes the list offline: every link and code made for it stops working. */
    suspend fun stopSharing(uid: String, listId: String, split: SharedSplit): Result<Unit> = runCatching {
        val codes = (linksFor(uid, listId, split.title).map { it.code } + split.code).distinct()
        codes.forEach { splits().document(it).delete().await() }
    }

    suspend fun publishSplit(
        uid: String,
        listId: String,
        title: String,
        exercises: List<SharedSplitExercise>,
        targetSets: IntRange?,
        creatorName: String?,
        showCreatorName: Boolean
    ): Result<SharedSplit> = runCatching {
        val cleanTitle = title.trim().take(80)
        require(cleanTitle.isNotEmpty()) { "Split title is empty." }
        val cleanExercises = shareableExercises(exercises)
        require(cleanExercises.isNotEmpty()) { "Split has no exercises." }
        val displayedCreator = if (showCreatorName) creatorName?.trim()?.take(40)?.ifBlank { null } else null

        val col = splits()
        var chosenCode = generateShareCode()
        for (attempt in 0 until 5) {
            val candidate = col.document(chosenCode).get().await()
            if (!candidate.exists()) break
            chosenCode = generateShareCode()
            if (attempt == 4) error("Could not allocate a unique share code.")
        }

        val payload = hashMapOf<String, Any>(
            "code" to chosenCode,
            "title" to cleanTitle,
            "exercises" to exerciseMaps(cleanExercises),
            "listId" to listId,
            "creatorUid" to uid,
            "importCount" to 0,
            "createdAt" to Timestamp.now()
        )
        displayedCreator?.let { payload["creatorName"] = it }
        targetSets?.let {
            payload["targetSetsMin"] = it.first
            payload["targetSetsMax"] = it.last
        }

        col.document(chosenCode).set(payload).await()
        SharedSplit(
            code = chosenCode,
            title = cleanTitle,
            exercises = cleanExercises,
            targetSetsMin = targetSets?.first,
            targetSetsMax = targetSets?.last,
            creatorName = displayedCreator,
            creatorUid = uid,
            importCount = 0,
            listId = listId
        )
    }

    suspend fun updateCreatorVisibility(code: String, creatorName: String?, showCreatorName: Boolean): Result<Unit> =
        runCatching {
            requireOnline(code)
            val value: Any = if (showCreatorName) {
                creatorName?.trim()?.take(40)?.ifBlank { null } ?: FieldValue.delete()
            } else {
                FieldValue.delete()
            }
            Firebase.firestore.collection("sharedSplits").document(code)
                .update(mapOf("creatorName" to value))
                .await()
        }

    suspend fun fetchSplit(rawInput: String): Result<SharedSplit> = runCatching {
        val code = extractSplitCode(rawInput) ?: error("Invalid split code.")
        val snap = Firebase.firestore.collection("sharedSplits").document(code).get().await()
        if (!snap.exists()) error("Split not found.")
        parseSharedSplitMap(code, snap.data.orEmpty()) ?: error("Invalid split data.")
    }

    fun incrementImportCount(code: String) {
        runCatching {
            Firebase.firestore.collection("sharedSplits").document(code)
                .update("importCount", FieldValue.increment(1))
        }
    }
}
