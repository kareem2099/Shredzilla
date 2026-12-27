package com.FreeRave.shredzilla.supplements

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.FreeRave.shredzilla.services.HealthData
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import java.math.BigDecimal
import java.time.*
import org.json.*

private fun JSONArray.objects() = (0 until length()).map(::getJSONObject)
private fun JSONObject.amount(key: String) = optString(key).toBigDecimalOrNull()
private fun array(items: List<JSONObject>) = JSONArray(items)

internal class SupplementStore(private val context: Context, private val uid: String) {
    val prefs = context.getSharedPreferences("supplements_$uid", Context.MODE_PRIVATE)

    fun read(): Planner {
        val raw = prefs.getString("planner", null) ?: return Planner()
        return parsePlanner(raw) ?: Planner()
    }

    fun update(pushCloud: Boolean = true, change: (Planner) -> Planner) = synchronized(lock) {
        val old = read()
        val changed = change(old)
        if (old == changed) return@synchronized
        val today = LocalDate.now()
        val cutoff = today.minusDays(400) // finishes too: streaks need to know which days had a workout
        val tombstoneCutoff = System.currentTimeMillis() - 400L * 86_400_000L
        val plan = changed.copy(
            entries = changed.entries.filter { !it.dose.day.isBefore(cutoff) },
            finishes = changed.finishes.filterKeys { !it.isBefore(cutoff) },
            deletedDoses = changed.deletedDoses.filterValues { it >= tombstoneCutoff },
            deletedItems = changed.deletedItems.filterValues { it >= tombstoneCutoff }
        )
        val serialized = serializePlanner(plan)
        val existingUpdated = prefs.getLong("updatedAt", 0L)
        val editor = prefs.edit().putString("planner", serialized)
        if (pushCloud) {
            val now = System.currentTimeMillis()
            editor.putLong("updatedAt", now).apply()
            pushToCloud(serialized, now)
        } else {
            // Preserve updatedAt (e.g. 0L on a fresh device) so local workout-finish sync
            // never outranks newer cloud data during startup.
            if (existingUpdated > 0L) {
                editor.putLong("updatedAt", existingUpdated)
            }
            editor.apply()
        }
    }

    /**
     * Pulls newer supplement data from Firestore (`users/{uid}/supplements/planner`) on app startup
     * or pushes local data up when the cloud copy doesn't exist yet. Unions workout finishes across
     * devices so a local workout finish never wipes cloud items or gets lost on merge.
     */
    fun syncWithCloud(onRemoteApplied: () -> Unit = {}) {
        if (!canUseCloud()) return
        runCatching {
            cloudDoc().get().addOnSuccessListener { doc ->
                val remoteJson = doc.getString("planner")
                val remoteUpdated = doc.getLong("updatedAt") ?: 0L
                val remotePlan = remoteJson?.takeIf { it.isNotBlank() }?.let(::parsePlanner)
                var appliedRemote = false
                var toPush: Pair<String, Long>? = null
                synchronized(lock) {
                    val localUpdated = prefs.getLong("updatedAt", 0L)
                    val localJson = prefs.getString("planner", null)
                    val localPlan = localJson?.let(::parsePlanner) ?: Planner()
                    if (remotePlan != null) {
                        val merged = mergePlanners(localPlan, localUpdated, remotePlan, remoteUpdated)
                        val mergedJson = serializePlanner(merged.planner)
                        if (merged.appliedRemote) {
                            prefs.edit()
                                .putString("planner", mergedJson)
                                .putLong("updatedAt", merged.updatedAt)
                                .apply()
                            appliedRemote = true
                            // If local device contributed doses, items, tombstones, or finishes, push the merged copy up too.
                            if (merged.shouldPushLocal || merged.planner != remotePlan) {
                                toPush = mergedJson to merged.updatedAt
                            }
                        } else if (merged.shouldPushLocal) {
                            toPush = mergedJson to merged.updatedAt
                        }
                    } else if (localUpdated > 0L && (localPlan.items.isNotEmpty() || localPlan.entries.isNotEmpty())) {
                        val serialized = serializePlanner(localPlan)
                        toPush = serialized to localUpdated
                    }
                }
                if (appliedRemote) onRemoteApplied()
                toPush?.let { (json, ts) -> pushToCloud(json, ts) }
            }.addOnFailureListener { e -> Log.w("Supplements", "Cloud sync read failed", e) }
        }
    }

    /** Forgets the planner, dose log and reminder marks on this phone; the cloud copy is separate. */
    fun clearLocal() = synchronized(lock) { prefs.edit().clear().apply() }

    fun deleteCloudCopy() {
        if (!canUseCloud()) return
        runCatching { cloudDoc().delete() }
    }

    /**
     * After a no to body data, removes a copy this phone may have uploaded again before it heard
     * about it. Asks the server first: a cached no could be older than a new yes.
     */
    fun dropRefusedCloudCopy() {
        if (!canUseCloud()) return
        runCatching {
            Firebase.firestore.collection("users").document(uid).get(Source.SERVER).addOnSuccessListener { profile ->
                if (profile.getBoolean(HealthData.FIELD_CONSENT) == false) cloudDoc().delete()
            }.addOnFailureListener { e -> Log.w("Supplements", "Refused copy check failed", e) }
        }
    }

    private fun canUseCloud(): Boolean = runCatching {
        FirebaseApp.getApps(context).isNotEmpty() && FirebaseAuth.getInstance().currentUser?.uid == uid
    }.getOrDefault(false)

    private fun cloudDoc() = Firebase.firestore
        .collection("users").document(uid)
        .collection("supplements").document("planner")

    private fun pushToCloud(json: String, updatedAt: Long) {
        if (!canUseCloud()) return
        runCatching {
            cloudDoc().set(
                mapOf("planner" to json, "updatedAt" to updatedAt),
                SetOptions.merge()
            ).addOnFailureListener { e -> Log.w("Supplements", "Cloud sync write failed", e) }
        }
    }

    companion object {
        private val lock = Any()

        internal data class MergeResult(
            val planner: Planner,
            val updatedAt: Long,
            val appliedRemote: Boolean,
            val shouldPushLocal: Boolean
        )

        /**
         * Merges local and remote planners per dose (item/slot/day) and per supplement item using
         * undo/delete tombstones, so two phones on the same account never lose logged doses or
         * resurrect undone/deleted entries.
         */
        internal fun mergePlanners(
            local: Planner,
            localUpdated: Long,
            remote: Planner,
            remoteUpdated: Long
        ): MergeResult {
            val mergedFinishes = buildMap {
                putAll(remote.finishes)
                local.finishes.forEach { (day, instant) ->
                    val existing = this[day]
                    if (existing == null || instant.isBefore(existing)) put(day, instant)
                }
            }
            val mergedDeletedDoses = buildMap {
                putAll(remote.deletedDoses)
                local.deletedDoses.forEach { (k, ts) ->
                    val existing = this[k]
                    if (existing == null || ts > existing) put(k, ts)
                }
            }
            val mergedDeletedItems = buildMap {
                putAll(remote.deletedItems)
                local.deletedItems.forEach { (k, ts) ->
                    val existing = this[k]
                    if (existing == null || ts > existing) put(k, ts)
                }
            }
            val localUninitialized = localUpdated <= 0L && local.items.isEmpty() && local.entries.isEmpty()
            val remoteWinsHeader = localUninitialized || remoteUpdated > localUpdated
            val primary = if (remoteWinsHeader) remote else local
            val secondary = if (remoteWinsHeader) local else remote
            val secondaryUpdated = if (remoteWinsHeader) localUpdated else remoteUpdated

            // Per-dose entry merge: keep the newest entry per dose unless a newer undo tombstone exists.
            val entriesByDose = LinkedHashMap<String, Entry>()
            (primary.entries + secondary.entries).forEach { entry ->
                val key = entry.dose.key
                val deletedAt = mergedDeletedDoses[key]
                if (deletedAt != null && deletedAt >= entry.at) return@forEach
                val existing = entriesByDose[key]
                if (existing == null || entry.at > existing.at) {
                    entriesByDose[key] = entry
                }
            }
            val mergedEntries = entriesByDose.values.toList()

            // Merge supplement schedules: every new supplement has a fresh UUID, so any id in
            // mergedDeletedItems was deliberately deleted on one of the user's devices.
            val primaryIds = primary.items.mapTo(hashSetOf()) { it.id }
            val mergedItems = buildList {
                primary.items.forEach { item ->
                    if (item.id !in mergedDeletedItems) add(item)
                }
                secondary.items.forEach { item ->
                    if (item.id !in primaryIds && item.id !in mergedDeletedItems) add(item)
                }
            }

            val mergedPlanner = Planner(
                items = mergedItems,
                entries = mergedEntries,
                finishes = mergedFinishes,
                trainingDays = primary.trainingDays,
                deletedDoses = mergedDeletedDoses,
                deletedItems = mergedDeletedItems
            )
            val mergedUpdatedAt = maxOf(localUpdated, remoteUpdated)
            val appliedRemote = localUninitialized || mergedPlanner != local || mergedUpdatedAt > localUpdated
            val shouldPushLocal = !localUninitialized && (mergedPlanner != remote || localUpdated > remoteUpdated)
            return MergeResult(
                planner = mergedPlanner,
                updatedAt = mergedUpdatedAt,
                appliedRemote = appliedRemote,
                shouldPushLocal = shouldPushLocal
            )
        }

        internal fun serializePlanner(plan: Planner): String {
            val items = plan.items.map { i ->
                JSONObject()
                    .put("id", i.id)
                    .put("name", i.name)
                    .put("unit", i.unit.name)
                    .put("paused", i.paused)
                    .put("routine", i.routine)
                    .put("note", i.note)
                    .put("stock", i.balance?.toPlainString())
                    .put("capacity", i.capacity?.toPlainString())
                    .put("slots", array(i.slots.map { s ->
                        JSONObject()
                            .put("id", s.id)
                            .put("qty", s.quantity.toPlainString())
                            .put("timing", s.timing.name)
                            .put("time", s.time.toString())
                            .put("offset", s.offset)
                            .put("rule", s.rule.name)
                            .put("days", s.days.joinToString(",") { it.value.toString() })
                    }))
            }
            val entries = plan.entries.map { e ->
                JSONObject()
                    .put("item", e.dose.item)
                    .put("slot", e.dose.slot)
                    .put("day", e.dose.day.toString())
                    .put("qty", e.quantity.toPlainString())
                    .put("debit", e.debited.toPlainString())
                    .put("name", e.name)
                    .put("unit", e.unit.name)
                    .put("taken", e.taken)
                    .put("at", e.at)
            }
            val finishes = JSONObject()
            plan.finishes.forEach { (d, t) -> finishes.put(d.toString(), t.toEpochMilli()) }
            val deletedDoses = JSONObject()
            plan.deletedDoses.forEach { (k, ts) -> deletedDoses.put(k, ts) }
            val deletedItems = JSONObject()
            plan.deletedItems.forEach { (k, ts) -> deletedItems.put(k, ts) }
            return JSONObject()
                .put("items", array(items))
                .put("entries", array(entries))
                .put("finishes", finishes)
                .put("deletedDoses", deletedDoses)
                .put("deletedItems", deletedItems)
                .put("trainingDays", plan.trainingDays.joinToString(",") { it.value.toString() })
                .toString()
        }

        internal fun parsePlanner(raw: String): Planner? = runCatching {
            val root = JSONObject(raw)
            val items = root.optJSONArray("items")?.objects().orEmpty().mapNotNull { obj ->
                runCatching {
                    val slots = obj.optJSONArray("slots")?.objects().orEmpty().mapNotNull { s ->
                        runCatching {
                            val ruleName = s.optString("rule", "CUSTOM").ifBlank { "CUSTOM" }
                            Slot(
                                id = s.getString("id"),
                                quantity = s.getString("qty").toBigDecimal(),
                                timing = Timing.valueOf(s.getString("timing")),
                                time = LocalTime.parse(s.getString("time")),
                                offset = s.optInt("offset", 0),
                                days = s.optString("days").split(",").mapNotNull { it.toIntOrNull()?.let(DayOfWeek::of) }.toSet(),
                                rule = runCatching { DayRule.valueOf(ruleName) }.getOrDefault(DayRule.CUSTOM)
                            )
                        }.getOrNull()
                    }
                    if (slots.isEmpty()) return@mapNotNull null
                    Supplement(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        unit = PortionUnit.valueOf(obj.getString("unit")),
                        slots = slots,
                        balance = obj.amount("stock"),
                        capacity = obj.amount("capacity"),
                        paused = obj.optBoolean("paused", false),
                        routine = obj.optString("routine"),
                        note = obj.optString("note")
                    )
                }.getOrNull()
            }
            val entries = root.optJSONArray("entries")?.objects().orEmpty().mapNotNull { e ->
                runCatching {
                    Entry(
                        dose = Dose(e.getString("item"), e.getString("slot"), LocalDate.parse(e.getString("day"))),
                        taken = e.getBoolean("taken"),
                        quantity = e.getString("qty").toBigDecimal(),
                        debited = e.getString("debit").toBigDecimal(),
                        name = e.getString("name"),
                        unit = PortionUnit.valueOf(e.getString("unit")),
                        at = e.getLong("at")
                    )
                }.getOrNull()
            }
            val finishesObj = root.optJSONObject("finishes")
            val finishes = buildMap {
                finishesObj?.keys()?.forEach { k ->
                    runCatching { put(LocalDate.parse(k), Instant.ofEpochMilli(finishesObj.getLong(k))) }
                }
            }
            val deletedDosesObj = root.optJSONObject("deletedDoses")
            val deletedDoses = buildMap {
                deletedDosesObj?.keys()?.forEach { k ->
                    runCatching { put(k, deletedDosesObj.getLong(k)) }
                }
            }
            val deletedItemsObj = root.optJSONObject("deletedItems")
            val deletedItems = buildMap {
                deletedItemsObj?.keys()?.forEach { k ->
                    runCatching { put(k, deletedItemsObj.getLong(k)) }
                }
            }
            Planner(
                items = items,
                entries = entries,
                finishes = finishes,
                trainingDays = root.optString("trainingDays").split(",").mapNotNull { it.toIntOrNull()?.let(DayOfWeek::of) }.toSet(),
                deletedDoses = deletedDoses,
                deletedItems = deletedItems
            )
        }.getOrNull()
    }
}

@Composable internal fun rememberPlanner(uid: String): Pair<SupplementStore, Planner> {
    val context = LocalContext.current
    val store = remember(context, uid) { SupplementStore(context, uid) }
    var plan by remember(store) { mutableStateOf(store.read()) }
    DisposableEffect(store) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> if (key == "planner") plan = store.read() }
        store.prefs.registerOnSharedPreferenceChangeListener(listener)
        plan = store.read()
        onDispose { store.prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return store to plan
}
