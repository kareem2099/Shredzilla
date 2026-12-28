package com.FreeRave.shredzilla.supplements

import android.app.*
import android.content.*
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.FreeRave.shredzilla.MainActivity
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.navigation.AppRoutes
import com.FreeRave.shredzilla.notifications.AppNotifications
import com.FreeRave.shredzilla.services.HealthData
import com.google.firebase.auth.FirebaseAuth
import java.time.*


internal data class Occurrence(val dose: Dose, val item: Supplement, val slot: Slot, val time: Instant)

private fun Occurrence.signature() =
    listOf(item.name, item.unit, slot.quantity.stripTrailingZeros().toPlainString(), time).joinToString("|")

internal object SupplementAlerts {
    private const val CHANNEL = "supplements"
    /** Its own channel, so the evening question can be turned off without losing the reminders. */
    private const val CHECK_CHANNEL = "supplements_check"
    /** The time the current alarm was set for, kept until it has gone off. */
    private const val AWAITED = "awaited"
    /** A reminder that missed its time comes this soon after the app or the phone starts. */
    private const val OVERDUE_SECONDS = 60L
    private val CHECK_FROM = LocalTime.of(21, 0)
    private val CHECK_UNTIL = LocalTime.of(23, 30)

    /** When to ask about a day's unlogged doses: 9 PM, or an hour after the last one, but never past 11:30 PM. */
    fun checkTime(times: List<Instant>, day: LocalDate, zone: ZoneId): Instant? {
        val last = times.maxOrNull() ?: return null
        return minOf(
            maxOf(day.atTime(CHECK_FROM).atZone(zone).toInstant(), last.plusSeconds(3600)),
            day.atTime(CHECK_UNTIL).atZone(zone).toInstant()
        )
    }

    /**
     * Whether the reminder for [due] was still on its way: the alarm set for [awaited], or earlier, hasn't
     * gone off (alarms come late, and none while the phone is off). A dose added for a time that has
     * already passed was never promised, so it doesn't ring.
     */
    fun isOverdue(due: Instant, now: Instant, awaited: Instant?): Boolean =
        awaited != null && due <= now && due >= awaited

    fun user(): String? = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()

    fun occurrences(plan: Planner, day: LocalDate): List<Occurrence> {
        val zone = ZoneId.systemDefault()
        return plan.items.filterNot { it.paused }.flatMap { i -> i.slots.mapNotNull { s ->
            val dose = Dose(i.id, s.id, day)
            val dueTime = s.due(day, plan.finishes[day], zone, plan.trainingDays)
                ?: plan.entries.find { it.dose == dose }?.let { Instant.ofEpochMilli(it.at) }
            dueTime?.let { Occurrence(dose, i, s, it) }
        } }.sortedBy { it.time }
    }
    fun onCalendarDay(plan: Planner, day: LocalDate): List<Occurrence> {
        val zone = ZoneId.systemDefault()
        return (-1L..1L).flatMap { occurrences(plan,day.plusDays(it)) }
            .filter { it.time.atZone(zone).toLocalDate() == day }.sortedBy { it.time }
    }

    private fun alarm(c: Context, uid: String) = PendingIntent.getBroadcast(c,0,
        Intent(c, SupplementReceiver::class.java).setAction("tick").setData(Uri.Builder().scheme("supplement")
            .authority("alarm").appendPath(uid).build()).putExtra("uid",uid), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Clears snooze & sent markers for a single [dose] (e.g. on Undo so reminders can fire again). */
    fun clearDoseMarkers(c: Context, uid: String, dose: Dose) {
        val prefs = SupplementStore(c, uid).prefs
        prefs.edit().remove("sent/${dose.key}").remove("later/${dose.key}").apply()
    }

    /** Clears snooze & sent markers for [itemId] so edited schedules or shifted routines fire at the new time. */
    fun clearItemScheduleState(c: Context, uid: String, itemId: String) {
        val prefs = SupplementStore(c, uid).prefs
        val toRemove = prefs.all.keys.filter { it.startsWith("later/$itemId/") || it.startsWith("sent/$itemId/") }
        if (toRemove.isNotEmpty()) {
            prefs.edit().apply { toRemove.forEach(::remove) }.apply()
        }
    }

    fun sync(c: Context, uid: String, deliver: Boolean = false) {
        if (HealthData.isOff(c, uid)) return stop(c, uid)
        val store = SupplementStore(c,uid)
        val plan = store.read()
        val today = LocalDate.now()
        val now = Instant.now()
        val manager = c.getSystemService(AlarmManager::class.java)
        val pending = alarm(c,uid)
        val completed = plan.entries.mapTo(hashSetOf()) { it.dose }
        val validDoseTags = hashSetOf<String>()
        val awaited = store.prefs.getLong(AWAITED, 0L).takeIf { it > 0L }?.let(Instant::ofEpochMilli)
        var overdue: Instant? = null
        var next: Instant? = null
        for (offset in -1L..8L) for (o in occurrences(plan,today.plusDays(offset))) {
            if (o.dose in completed) continue
            if (offset in -1L..1L) validDoseTags += "$uid/${o.dose.key}"
            val key = o.dose.key
            val snoozed = store.prefs.getLong("later/$key",0)
            val time = if (snoozed > 0) Instant.ofEpochMilli(snoozed) else o.time
            if (store.prefs.getLong("sent/$key",Long.MIN_VALUE) == time.toEpochMilli()) continue
            if (time < now.minusSeconds(3600)) continue
            if (deliver && time <= now) {
                if (notify(c, uid, o)) {
                    store.prefs.edit().putLong("sent/$key", time.toEpochMilli()).apply()
                }
            } else if (time > now) {
                if (next == null || time < next) next = time
            } else if (!deliver && isOverdue(time, now, awaited)) {
                if (overdue == null || time < overdue) overdue = time
            }
        }
        // One question in the evening when something is still unlogged: reminders are easy to swipe away
        val open = onCalendarDay(plan, today).filter { it.dose !in completed }
        for (day in listOf(today, today.plusDays(1))) {
            val key = "check/$day"
            val doses = onCalendarDay(plan, day)
            if (doses.all { it.dose in completed } || store.prefs.getBoolean(key, false)) continue
            val time = checkTime(doses.map { it.time }, day, ZoneId.systemDefault()) ?: continue
            val wake = when {
                time > now -> time
                deliver -> {
                    // Only what's already due: a bedtime dose close to midnight has its own reminder
                    if (notifyCheck(c, uid, plan, today, open.filter { it.time <= now })) store.prefs.edit().putBoolean(key, true).apply()
                    continue
                }
                else -> now.plusSeconds(600) // the app is open: leave time to log it first
            }
            if (next == null || wake < next) next = wake
        }
        // Cancel orphan notifications for deleted, paused, completed, edited, or refilled supplements
        val validStockTags = plan.items.filterNot { it.paused }.mapNotNull { item ->
            val threshold = item.capacity?.movePointLeft(1)?.times(2.toBigDecimal())
            if (threshold != null && item.balance != null && item.balance <= threshold) "$uid/stock/${item.id}" else null
        }.toSet()
        runCatching {
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.activeNotifications.filter { it.tag?.startsWith("$uid/") == true }.forEach { sbn ->
                val tag = sbn.tag ?: return@forEach
                val keep = (sbn.id == 1 && tag in validDoseTags) || (sbn.id == 2 && tag in validStockTags) ||
                    (sbn.id == CHECK_ID && open.isNotEmpty() && tag == checkTag(uid, today))
                if (!keep) nm.cancel(tag, sbn.id)
            }
        }
        // Prune stale sent/ & later/ keys older than 7 days
        val cutoff = today.minusDays(7)
        val staleKeys = store.prefs.all.keys.filter { k ->
            (k.startsWith("sent/") || k.startsWith("later/") || k.startsWith("check/")) &&
                runCatching { LocalDate.parse(k.substringAfterLast('/')).isBefore(cutoff) }.getOrDefault(false)
        }
        if (staleKeys.isNotEmpty()) {
            store.prefs.edit().apply { staleKeys.forEach(::remove) }.apply()
        }
        val wake = if (overdue != null) minOf(now.plusSeconds(OVERDUE_SECONDS), next ?: Instant.MAX) else next
        store.prefs.edit().apply {
            val waitingFor = overdue ?: next
            if (waitingFor == null) remove(AWAITED) else putLong(AWAITED, waitingFor.toEpochMilli())
        }.apply()
        if (wake == null) manager.cancel(pending)
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,maxOf(now.toEpochMilli()+1000,wake.toEpochMilli()),pending)
    }
    fun stop(c: Context, uid: String) {
        c.getSystemService(AlarmManager::class.java).cancel(alarm(c,uid))
        val manager = c.getSystemService(NotificationManager::class.java)
        manager.activeNotifications.filter { it.tag?.startsWith("$uid/") == true }.forEach { manager.cancel(it.tag,it.id) }
    }

    fun clear(c: Context, uid: String, dose: Dose) {
        NotificationManagerCompat.from(c).cancel("$uid/${dose.key}",1)
    }
    private fun notify(c: Context, uid: String, o: Occurrence): Boolean {
        val manager = c.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL,AppText.text(R.string.sup_title),NotificationManager.IMPORTANCE_DEFAULT))
        if (!AppNotifications.enabled(c)) return false
        val base = Uri.Builder().scheme("supplement").authority("dose").appendPath(uid).appendPath(o.dose.item)
            .appendPath(o.dose.slot).appendPath(o.dose.day.toString()).build()
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java).setData(base)
            .putExtra(AppNotifications.EXTRA_OPEN_ROUTE,AppRoutes.SUPPLEMENTS+"?item="+o.item.id)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),flags)
        val builder = NotificationCompat.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_dumbbell)
            .setContentTitle(o.item.name).setContentText(portion(o.slot.quantity,o.item.unit))
            .setContentIntent(open).setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        listOf("take" to R.string.sup_take,"later" to R.string.sup_later,"skip" to R.string.sup_skip).forEach { (action,label) ->
            val intent = Intent(c,SupplementReceiver::class.java).setData(base).setAction(action)
            intent.putExtra("signature",o.signature())
            builder.addAction(0,AppText.text(label),PendingIntent.getBroadcast(c,0,intent,flags))
        }
        return try {
            manager.notify("$uid/${o.dose.key}", 1, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }
    private const val CHECK_ID = 3
    private fun checkTag(uid: String, day: LocalDate) = "$uid/check/$day"

    /** "Did you take your supplements today?", naming the unlogged ones and the streak when it's about to end. */
    private fun notifyCheck(c: Context, uid: String, plan: Planner, day: LocalDate, open: List<Occurrence>): Boolean {
        if (open.isEmpty() || !AppNotifications.enabled(c)) return false
        val manager = c.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHECK_CHANNEL,AppText.text(R.string.sup_check_channel),NotificationManager.IMPORTANCE_DEFAULT))
        val base = Uri.Builder().scheme("supplement").authority("check").appendPath(uid).appendPath(day.toString()).build()
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val openApp = PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java).setData(base)
            .putExtra(AppNotifications.EXTRA_OPEN_ROUTE,AppRoutes.SUPPLEMENTS)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),flags)
        val streak = plan.streakDays(day)
        val atRisk = streak >= 2 && plan.entries.none { it.taken && it.dose.day == day }
        val text = listOfNotNull(
            AppText.text(R.string.sup_check_open, open.map { it.item.name }.distinct().joinToString(", ")),
            if (atRisk) AppText.text(R.string.sup_check_streak, streak) else null
        ).joinToString("\n")
        val builder = NotificationCompat.Builder(c,CHECK_CHANNEL).setSmallIcon(R.drawable.ic_dumbbell)
            .setContentTitle(AppText.text(R.string.sup_check_title)).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp).setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        listOf("takeAll" to R.string.sup_take,"skipAll" to R.string.sup_skip).forEach { (action,label) ->
            val intent = Intent(c,SupplementReceiver::class.java).setData(base).setAction(action)
                .putExtra("doses",open.map { it.dose.key }.toTypedArray())
            builder.addAction(0,AppText.text(label),PendingIntent.getBroadcast(c,0,intent,flags))
        }
        return try {
            manager.notify(checkTag(uid,day),CHECK_ID,builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    /** The evening question's buttons: only the doses it named, and only those still unlogged. */
    fun answerCheck(c: Context, uid: String, day: LocalDate, keys: Set<String>, taken: Boolean) {
        val plan = SupplementStore(c,uid).read()
        val logged = plan.entries.mapTo(hashSetOf()) { it.dose }
        recordAll(c, uid, onCalendarDay(plan,day).map { it.dose }.filter { it.key in keys && it !in logged }, taken)
        NotificationManagerCompat.from(c).cancel(checkTag(uid,day),CHECK_ID)
    }
    fun record(c: Context,uid: String,dose: Dose,taken: Boolean) = recordAll(c, uid, listOf(dose), taken)

    fun recordAll(c: Context, uid: String, doses: List<Dose>, taken: Boolean) {
        if (doses.isEmpty()) return
        val store = SupplementStore(c,uid)
        val lowItems = mutableListOf<Supplement>()
        val nowMillis = System.currentTimeMillis()
        store.update { initial ->
            var acc = initial
            val beforeById = initial.items.associateBy { it.id }
            for (dose in doses) {
                acc = acc.record(dose, taken, nowMillis)
            }
            for (itemId in doses.map { it.item }.distinct()) {
                val before = beforeById[itemId]
                val after = acc.items.find { it.id == itemId }
                val threshold = after?.capacity?.movePointLeft(1)?.times(2.toBigDecimal())
                if (threshold != null && before?.balance != null && after.balance != null &&
                    before.balance > threshold && after.balance <= threshold) {
                    lowItems += after
                }
            }
            acc
        }
        doses.forEach {
            clear(c, uid, it)
            store.prefs.edit().remove("later/${it.key}").apply()
        }
        lowItems.forEach { item ->
            val manager = c.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL,AppText.text(R.string.sup_title),NotificationManager.IMPORTANCE_DEFAULT))
            if (AppNotifications.enabled(c)) {
                val open = PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java)
                    .setData(Uri.parse("supplement://stock/"+item.id)).putExtra(AppNotifications.EXTRA_OPEN_ROUTE,AppRoutes.SUPPLEMENTS+"?item="+item.id)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                val alert = NotificationCompat.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_dumbbell)
                    .setContentTitle(AppText.text(R.string.sup_low_notice)).setContentIntent(open).setAutoCancel(true)
                    .setContentText(item.name+" · "+portion(requireNotNull(item.balance),item.unit))
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).build()
                try { manager.notify("$uid/stock/"+item.id,2,alert) } catch (_: SecurityException) { }
            }
        }
    }

    fun workoutFinished(c: Context, millis: Long) {
        val uid = user() ?: return
        syncWorkoutFinish(c, uid, millis, deliver = true, pushCloud = true)
    }

    /**
     * Always stores today's workout completion timestamp (even before an AFTER-workout supplement is added
     * or when a workout syncs from another device), then refreshes reminders.
     * When [pushCloud] is false (startup sync), updates locally without bumping `updatedAt` so a
     * fresh second device can never overwrite cloud items during startup.
     */
    fun syncWorkoutFinish(c: Context, uid: String, millis: Long, deliver: Boolean = false, pushCloud: Boolean = false) {
        if (HealthData.isOff(c, uid)) return
        val instant = Instant.ofEpochMilli(millis)
        val day = instant.atZone(ZoneId.systemDefault()).toLocalDate()
        val store = SupplementStore(c, uid)
        var changed = false
        val canPush = pushCloud && store.prefs.getLong("updatedAt", 0L) > 0L
        store.update(pushCloud = canPush) {
            if (day in it.finishes) it
            else {
                changed = true
                it.copy(finishes = it.finishes + (day to instant))
            }
        }
        if (changed || deliver) sync(c, uid, deliver = deliver)
    }
}
class SupplementReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val uid = SupplementAlerts.user() ?: return
        if (intent.action == "tick" && uid != intent.getStringExtra("uid")) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        // The daily check is kept as a moment in time: after a trip or a clock change it moves back to the chosen hour
        if (intent.action == Intent.ACTION_TIMEZONE_CHANGED || intent.action == Intent.ACTION_TIME_CHANGED) {
            com.FreeRave.shredzilla.notifications.ReminderScheduler.syncDaily(appContext)
        }
        Thread {
            try {
                if (intent.action in listOf("take","later","skip")) {
                    val parts = intent.data?.pathSegments ?: return@Thread
                    if (parts.size != 4 || parts[0] != uid) return@Thread
                    val day = runCatching { LocalDate.parse(parts[3]) }.getOrNull() ?: return@Thread
                    val dose = Dose(parts[1],parts[2],day)
                    val store = SupplementStore(appContext,uid)
                    val current = SupplementAlerts.occurrences(store.read(),day).find { it.dose == dose }
                    if (current == null || current.signature() != intent.getStringExtra("signature")) {
                        SupplementAlerts.clear(appContext,uid,dose)
                        SupplementAlerts.sync(appContext,uid)
                        return@Thread
                    }
                    if (intent.action == "later") store.prefs.edit().putLong("later/${dose.key}",System.currentTimeMillis()+900000).apply()
                    else SupplementAlerts.record(appContext,uid,dose,intent.action == "take")
                    SupplementAlerts.clear(appContext,uid,dose)
                }
                if (intent.action in listOf("takeAll","skipAll")) {
                    val parts = intent.data?.pathSegments ?: return@Thread
                    if (parts.size != 2 || parts[0] != uid) return@Thread
                    val day = runCatching { LocalDate.parse(parts[1]) }.getOrNull() ?: return@Thread
                    SupplementAlerts.answerCheck(appContext,uid,day,
                        intent.getStringArrayExtra("doses").orEmpty().toSet(),intent.action == "takeAll")
                }
                SupplementAlerts.sync(appContext,uid,deliver = intent.action == "tick")
            } finally {
                pendingResult.finish()
            }
        }.start()
    }
}
