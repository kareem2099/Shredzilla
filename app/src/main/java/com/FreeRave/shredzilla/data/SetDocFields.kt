package com.FreeRave.shredzilla.data

import com.FreeRave.shredzilla.models.DropStep
import com.FreeRave.shredzilla.models.RestPauseStep
import com.FreeRave.shredzilla.models.SetEntry
import com.FreeRave.shredzilla.models.SetType
import com.FreeRave.shredzilla.models.Tempo
import com.google.firebase.firestore.DocumentSnapshot

/** Optional set fields; absent on sets logged before they existed, which read as the defaults. */
internal object SetDocFields {
    const val TYPE = "type"
    const val ECCENTRIC = "eccentric"
    const val PAUSE = "pause"
    const val PER_SIDE = "perSide"
    /** Kilograms on top of a maxed-out stack. */
    const val STACK_ADDED = "stackAdded"
    /** A drop set's lighter rounds: [{load, reps}], load in kg or plates like the set itself. */
    const val DROPS = "drops"
    /** Rest-pause mini-sets: [{pauseSeconds, reps}], kept separate from main reps. */
    const val REST_PAUSES = "restPauses"
    const val PEAK = "peak"
    const val DELOAD = "deload"

    fun setTypeOf(doc: DocumentSnapshot): SetType = SetType.fromStored(doc.getString(TYPE))

    fun tempoOf(doc: DocumentSnapshot): Tempo =
        Tempo(doc.getLong(ECCENTRIC)?.toInt(), doc.getLong(PAUSE)?.toInt())

    fun perSideOf(doc: DocumentSnapshot): Boolean = doc.getBoolean(PER_SIDE) ?: false

    fun stackAddedOf(doc: DocumentSnapshot): Double = doc.getDouble(STACK_ADDED) ?: 0.0

    fun dropsOf(doc: DocumentSnapshot): List<DropStep> = dropsOf(doc.get(DROPS))

    fun restPausesOf(doc: DocumentSnapshot): List<RestPauseStep> = restPausesOf(doc.get(REST_PAUSES))

    fun peakOf(doc: DocumentSnapshot): Boolean = doc.getBoolean(PEAK) ?: false

    fun deloadOf(doc: DocumentSnapshot): Boolean = doc.getBoolean(DELOAD) ?: false

    /** Skips anything that isn't a {load, reps} map, so one bad entry can't hide the set. */
    fun dropsOf(value: Any?): List<DropStep> = (value as? List<*>).orEmpty().mapNotNull { item ->
        val map = item as? Map<*, *> ?: return@mapNotNull null
        val load = (map["load"] as? Number)?.toDouble() ?: return@mapNotNull null
        val reps = (map["reps"] as? Number)?.toInt()?.takeIf { it > 0 } ?: return@mapNotNull null
        DropStep(load, reps)
    }

    /** Skips anything that isn't a valid {pauseSeconds, reps} map. */
    fun restPausesOf(value: Any?): List<RestPauseStep> = (value as? List<*>).orEmpty().mapNotNull { item ->
        val map = item as? Map<*, *> ?: return@mapNotNull null
        val pauseSeconds = (map["pauseSeconds"] as? Number)?.toInt()?.takeIf { it > 0 } ?: return@mapNotNull null
        val reps = (map["reps"] as? Number)?.toInt()?.takeIf { it > 0 } ?: return@mapNotNull null
        RestPauseStep(pauseSeconds, reps)
    }

    /**
     * Only what differs from the defaults is written. [toKg] converts a weight in the user's unit;
     * plate counts are stored as they are.
     */
    fun extrasOf(entry: SetEntry, toKg: (Double) -> Double = { it }): Map<String, Any> = buildMap {
        if (entry.setType != SetType.NORMAL) put(TYPE, entry.setType.storedValue)
        entry.tempo.eccentricSeconds?.let { put(ECCENTRIC, it.toLong()) }
        entry.tempo.pauseSeconds?.let { put(PAUSE, it.toLong()) }
        if (entry.perSide) put(PER_SIDE, true)
        if (entry.plates != null && entry.stackAdded > 0) put(STACK_ADDED, toKg(entry.stackAdded))
        if (entry.setType == SetType.DROP && entry.drops.isNotEmpty()) {
            put(DROPS, entry.drops.map { drop ->
                mapOf("load" to if (entry.plates != null) drop.load else toKg(drop.load), "reps" to drop.reps.toLong())
            })
        }
        if (entry.setType == SetType.REST_PAUSE && entry.restPauses.isNotEmpty()) {
            put(REST_PAUSES, entry.restPauses.map { step ->
                mapOf("pauseSeconds" to step.pauseSeconds.toLong(), "reps" to step.reps.toLong())
            })
        }
        if (entry.peak) put(PEAK, true)
        if (entry.deload) put(DELOAD, true)
    }

    /** Fields an edit may have turned off, so they're removed when absent. */
    val CLEARABLE = listOf(TYPE, ECCENTRIC, PAUSE, PER_SIDE, STACK_ADDED, DROPS, REST_PAUSES, PEAK)
}
