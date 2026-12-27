package com.FreeRave.shredzilla.supplements

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.notifications.rememberNotificationPermission
import com.FreeRave.shredzilla.pro.*
import com.FreeRave.shredzilla.ui.glass.*
import com.FreeRave.shredzilla.ui.theme.glass
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.*
import java.time.format.*

internal fun clockLabel(t: LocalTime): String = t.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(AppText.locale))
internal fun portion(n: BigDecimal, u: PortionUnit): String =
    NumberFormat.getNumberInstance(AppText.locale).format(n) + " " + AppText.text(u.label)
private fun timeOf(o: Occurrence) = clockLabel(o.time.atZone(ZoneId.systemDefault()).toLocalTime())

@Composable private fun PackIcon(unit: PortionUnit) {
    val color = MaterialTheme.glass.accent
    Box(Modifier.size(46.dp).background(color.copy(alpha = .12f), CircleShape), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(30.dp).rotate(-28f)) {
            val w = size.width
            val h = size.height
            val outline = Stroke(1.8.dp.toPx())
            when (unit) {
                PortionUnit.SCOOP, PortionUnit.G, PortionUnit.MG -> {
                    val bowl = Path().apply {
                        moveTo(w * .06f, h * .4f); lineTo(w * .66f, h * .4f)
                        quadraticTo(w * .64f, h * .88f, w * .35f, h * .84f)
                        quadraticTo(w * .07f, h * .82f, w * .06f, h * .4f); close()
                    }
                    drawPath(bowl, color.copy(alpha = .35f)); drawPath(bowl, color, style = outline)
                    drawLine(color, Offset(w * .64f, h * .43f), Offset(w * .96f, h * .38f), outline.width)
                }
                PortionUnit.CAPSULE -> {
                    drawRoundRect(color.copy(alpha = .35f), Offset(w * .06f, h * .27f), Size(w * .88f, h * .46f), CornerRadius(h * .23f))
                    drawRoundRect(color, Offset(w * .06f, h * .27f), Size(w * .88f, h * .46f), CornerRadius(h * .23f), style = outline)
                    drawLine(color, Offset(w * .5f, h * .27f), Offset(w * .5f, h * .73f), outline.width)
                }
                PortionUnit.TABLET -> {
                    drawCircle(color, w * .34f, style = outline)
                    drawLine(color, Offset(w * .16f, h * .5f), Offset(w * .84f, h * .5f), outline.width)
                }
                PortionUnit.ML -> {
                    drawRoundRect(color, Offset(w * .25f, h * .26f), Size(w * .5f, h * .62f), CornerRadius(w * .08f), style = outline)
                    drawRect(color, Offset(w * .32f, h * .12f), Size(w * .36f, h * .12f))
                }
            }
        }
    }
}

/**
 * Daily supplements card shown on the Today tab: displays today's progress (e.g. 2/3), next due dose,
 * and a 1-tap quick-take checkmark so you can log a dose right from Today without opening another screen.
 */
@Composable fun SupplementSummaryCard(uid: String, open: () -> Unit) {
    val palette = MaterialTheme.glass
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val (_, plan) = rememberPlanner(uid)
    val now = Instant.ofEpochMilli(rememberTickingNow(60_000))
    val day = now.atZone(ZoneId.systemDefault()).toLocalDate()
    val today = SupplementAlerts.onCalendarDay(plan, day)
    val takenCount = today.count { o -> plan.entries.any { it.dose == o.dose && it.taken } }
    val next = today.firstOrNull { o -> plan.entries.none { it.dose == o.dose } }
    val waitingSlots = plan.items.flatMap { item ->
        if (item.paused) emptyList()
        else item.slots.mapNotNull { s ->
            if (s.isWaitingPostWorkout(day, plan.finishes[day], plan.trainingDays) &&
                plan.entries.none { e -> e.dose == Dose(item.id, s.id, day) }
            ) item else null
        }
    }
    val waitingPostWorkout = waitingSlots.firstOrNull()
    val totalToday = today.size + waitingSlots.size
    val allTaken = totalToday > 0 && next == null && takenCount > 0 && waitingPostWorkout == null
    val allResolved = totalToday > 0 && next == null && waitingPostWorkout == null

    GlassCard(Modifier.fillMaxWidth().clip(GlassDefaults.CardShape).clickable(onClick = open)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PackIcon(next?.item?.unit ?: today.firstOrNull()?.item?.unit ?: waitingPostWorkout?.unit ?: PortionUnit.CAPSULE)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        AppText.text(R.string.sup_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (totalToday > 0) {
                        GlassChip(text = "$takenCount/$totalToday", highlighted = allTaken)
                    }
                }
                Text(
                    when {
                        next != null -> "${timeOf(next)} · ${next.item.name} · ${portion(next.slot.quantity, next.item.unit)}"
                        waitingPostWorkout != null -> "${waitingPostWorkout.name} · ${AppText.text(R.string.sup_waiting)}"
                        allTaken -> "✓ " + AppText.text(R.string.sup_all_done_today)
                        allResolved -> AppText.text(R.string.sup_done, takenCount, totalToday)
                        plan.items.isEmpty() -> AppText.text(R.string.sup_empty)
                        else -> AppText.text(R.string.sup_none)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (allTaken) palette.accent else palette.contentMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (next != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(palette.accentGradient))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            SupplementAlerts.record(context, uid, next.dose, true)
                            SupplementAlerts.sync(context, uid)
                        }
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = AppText.text(R.string.sup_take),
                        tint = palette.onAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Unified single-scroll supplements screen:
 * - Consistency card (7-day adherence dots & streak)
 * - Today's doses (Take All, individual Take/Skip/Undo cards, and waiting post-workout doses)
 * - Configured stack (auto-repeating schedules, smart "days left" stock bars, pause/edit/refill/delete)
 * Badges live in Progress -> Badges; CSV export is unified into Stats -> Export CSV.
 */
@Composable fun SupplementScreen(uid: String, initialItem: String? = null, back: () -> Unit) {
    val palette = MaterialTheme.glass
    val (store, plan) = rememberPlanner(uid)
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val pro = LocalProAccess.current
    val permission = rememberNotificationPermission()
    val now = rememberTickingNow(60_000)
    val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    var focus by rememberSaveable(initialItem) { mutableStateOf(initialItem) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var stockId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    var pastDay by rememberSaveable { mutableStateOf<String?>(null) }
    var batteryTipDismissed by remember(store) {
        mutableStateOf(store.prefs.getBoolean("battery_tip_dismissed", false))
    }
    val batteryRestricted = remember(context, now) {
        runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm != null && !pm.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(false)
    }

    fun update(change: (Planner) -> Planner) {
        store.update(change = change)
        SupplementAlerts.sync(context, uid)
    }

    editing?.let { id ->
        BackHandler { editing = null }
        val existingItem = plan.items.find { it.id == id }
        key(id) {
            SupplementEditor(
                existing = existingItem,
                trainingDays = plan.trainingDays,
                close = { editing = null },
                onDelete = existingItem?.let { target ->
                    {
                        update { it.deleteItem(target.id) }
                        editing = null
                        if (focus == target.id) focus = null
                    }
                },
                save = { changed, training ->
                    SupplementAlerts.clearItemScheduleState(context, uid, changed.id)
                    update { current ->
                        val old = current.items.find { it.id == changed.id }
                        val item = if (old == null) changed else changed.copy(balance = old.balance, capacity = old.capacity)
                        current.copy(
                            trainingDays = training,
                            items = if (old == null) current.items + item else current.items.map { if (it.id == item.id) item else it }
                        )
                    }
                    editing = null
                }
            )
        }
        return
    }

    GlassSubpageScaffold(AppText.text(R.string.sup_title), back) {
        if (!permission.granted) {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                    Text(
                        AppText.text(R.string.sup_enable),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.content,
                        modifier = Modifier.weight(1f)
                    )
                    GlassFilterChip(AppText.text(R.string.text_turn_on), selected = true, onClick = permission::request)
                }
            }
        } else if (plan.items.isNotEmpty() && batteryRestricted && !batteryTipDismissed) {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        AppText.text(R.string.sup_battery_tip_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.content
                    )
                    Text(
                        AppText.text(R.string.sup_battery_tip_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.contentMuted
                    )
                    Chips {
                        GlassFilterChip(
                            text = AppText.text(R.string.sup_battery_tip_open),
                            selected = true,
                            onClick = { openBatterySettings(context) }
                        )
                        GlassFilterChip(
                            text = AppText.text(R.string.text_not_now),
                            selected = false,
                            onClick = {
                                batteryTipDismissed = true
                                store.prefs.edit().putBoolean("battery_tip_dismissed", true).apply()
                            }
                        )
                    }
                }
            }
        }

        if (plan.items.isEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    AppText.text(R.string.sup_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.contentMuted
                )
            }
        } else {
            val activeFocus = focus?.takeIf { id -> plan.items.any { it.id == id } }
            plan.items.find { it.id == activeFocus }?.let { focused ->
                GlassCard(Modifier.fillMaxWidth()) {
                    ItemLine(
                        focused,
                        focused.balance?.let { AppText.text(R.string.sup_left, portion(it, focused.unit)) } ?: AppText.text(R.string.sup_schedule),
                        note = focused.note
                    )
                    Chips {
                        GlassFilterChip(AppText.text(R.string.sup_edit), selected = false, onClick = { editing = focused.id })
                        GlassFilterChip(AppText.text(R.string.sup_all), selected = false, onClick = { focus = null })
                    }
                }
            }

            if (activeFocus == null) {
                val streak = remember(plan.entries, today) { plan.streakDays(today) }
                val adherence = remember(plan, today) { plan.sevenDayAdherence(today) }
                ConsistencyCard(streak = streak, adherence = adherence, today = today, onDay = { pastDay = it.toString() })
            }

            // Section 1: Today's doses
            val due = SupplementAlerts.onCalendarDay(plan, today).filter { activeFocus == null || it.item.id == activeFocus }
            val pending = due.filter { o -> plan.entries.none { it.dose == o.dose } }
            val waiting = plan.items.flatMap { item ->
                if ((activeFocus != null && item.id != activeFocus) || item.paused) emptyList()
                else item.slots.mapNotNull { s ->
                    val dose = Dose(item.id, s.id, today)
                    if (s.isWaitingPostWorkout(today, plan.finishes[today], plan.trainingDays) &&
                        plan.entries.none { e -> e.dose == dose }
                    ) (item to s) else null
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        AppText.text(R.string.sup_today),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.content
                    )
                    val totalToday = due.size + waiting.size
                    if (totalToday > 0) {
                        val takenCount = due.count { o -> plan.entries.any { it.dose == o.dose && it.taken } }
                        Text(
                            AppText.text(R.string.sup_done, takenCount, totalToday),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.contentMuted
                        )
                    }
                }
                if (pending.size >= 2) {
                    GlassFilterChip(
                        text = "✓ " + AppText.text(R.string.sup_take_all, pending.size),
                        selected = true,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            SupplementAlerts.recordAll(context, uid, pending.map { it.dose }, true)
                            SupplementAlerts.sync(context, uid)
                        }
                    )
                }
            }

            if (due.isEmpty() && waiting.isEmpty()) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(
                        AppText.text(R.string.sup_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.contentMuted
                    )
                }
            }

            due.forEach { o ->
                val entry = plan.entries.find { it.dose == o.dose }
                GlassCard(Modifier.fillMaxWidth()) {
                    ItemLine(
                        item = o.item,
                        detail = timeOf(o) + " · " + portion(o.slot.quantity, o.item.unit),
                        note = o.item.note
                    )
                    if (entry == null) {
                        Chips {
                            GlassFilterChip(
                                text = AppText.text(R.string.sup_take),
                                selected = true,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    SupplementAlerts.record(context, uid, o.dose, true)
                                    SupplementAlerts.sync(context, uid)
                                }
                            )
                            GlassFilterChip(
                                text = AppText.text(R.string.sup_skip),
                                selected = false,
                                onClick = {
                                    SupplementAlerts.record(context, uid, o.dose, false)
                                    SupplementAlerts.sync(context, uid)
                                }
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassChip(
                                text = (if (entry.taken) "✓ " else "– ") + AppText.text(if (entry.taken) R.string.sup_take else R.string.sup_skipped),
                                highlighted = entry.taken
                            )
                            TextButton(onClick = {
                                SupplementAlerts.clearDoseMarkers(context, uid, o.dose)
                                update { it.undo(o.dose) }
                            }) {
                                Text(
                                    AppText.text(R.string.sup_undo),
                                    color = palette.contentMuted
                                )
                            }
                        }
                    }
                }
            }

            waiting.forEach { (item, slot) ->
                val dose = Dose(item.id, slot.id, today)
                GlassCard(Modifier.fillMaxWidth()) {
                    ItemLine(
                        item = item,
                        detail = "${AppText.text(R.string.sup_waiting)} · ${portion(slot.quantity, item.unit)}",
                        note = item.note
                    )
                    Chips {
                        GlassFilterChip(
                            text = AppText.text(R.string.sup_take),
                            selected = true,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                SupplementAlerts.record(context, uid, dose, true)
                                SupplementAlerts.sync(context, uid)
                            }
                        )
                        GlassFilterChip(
                            text = AppText.text(R.string.sup_skip),
                            selected = false,
                            onClick = {
                                SupplementAlerts.record(context, uid, dose, false)
                                SupplementAlerts.sync(context, uid)
                            }
                        )
                    }
                }
            }

            // Section 2: All configured supplements (set once, repeats automatically)
            val visibleItems = plan.items.filter { activeFocus == null || it.id == activeFocus }
            Text(
                AppText.text(R.string.sup_all),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.content,
                modifier = Modifier.padding(top = 8.dp)
            )
            visibleItems.sortedBy { it.routine }.groupBy { it.routine }.forEach { (group, items) ->
                if (group.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(group, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.contentMuted, modifier = Modifier.weight(1f))
                        val anchor = items.flatMap { it.slots }.firstOrNull { it.timing != Timing.AFTER }?.time
                        if (anchor != null) {
                            TextButton(onClick = {
                                if (!pro.isPro) pro.openPro() else android.app.TimePickerDialog(context, { _, hour, minute ->
                                    val shift = java.time.Duration.between(anchor, LocalTime.of(hour, minute)).toMinutes()
                                    items.forEach { SupplementAlerts.clearItemScheduleState(context, uid, it.id) }
                                    update { p ->
                                        p.copy(items = p.items.map { i ->
                                            if (i.routine != group) i else i.copy(slots = i.slots.map { s ->
                                                if (s.timing == Timing.AFTER) s else s.copy(time = s.time.plusMinutes(shift))
                                            })
                                        })
                                    }
                                }, anchor.hour, anchor.minute, android.text.format.DateFormat.is24HourFormat(context)).show()
                            }) {
                                Text(AppText.text(R.string.sup_move) + " · " + clockLabel(anchor), color = palette.accent)
                            }
                        }
                    }
                }
                items.forEach { item ->
                    val daysLeft = remember(plan, item) { plan.estimatedDaysLeft(item) }
                    GlassCard(Modifier.fillMaxWidth()) {
                        ItemLine(
                            item = item,
                            detail = if (item.paused) AppText.text(R.string.sup_paused) else item.slots.joinToString("\n") { s ->
                                val label = AppText.text(s.timing.label)
                                val anchor = if (s.timing == Timing.AFTER) "" else " · " + clockLabel(s.time)
                                val offset = if (s.offset == 0) "" else (if (s.timing in setOf(Timing.BED, Timing.BEFORE)) " − " else " + ") + AppText.text(R.string.sup_offset, s.offset)
                                "${portion(s.quantity, item.unit)} · $label$anchor$offset"
                            },
                            note = item.note
                        )
                        Text(
                            plan.lastTaken(item)?.let { AppText.text(R.string.sup_last_taken, dayAndAge(it, today)) }
                                ?: AppText.text(R.string.sup_never_logged),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.content
                        )
                        item.balance?.let { balance ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    AppText.text(R.string.sup_left, portion(balance, item.unit)),
                                    fontWeight = FontWeight.Bold,
                                    color = palette.content
                                )
                                if (daysLeft != null && daysLeft > 0) {
                                    val runOutDate = today.plusDays(daysLeft.toLong())
                                        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(AppText.locale))
                                    Text(
                                        AppText.text(R.string.sup_days_left, daysLeft, runOutDate),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.contentMuted
                                    )
                                }
                                val max = item.capacity?.toFloat() ?: 0f
                                val fraction = if (max > 0) (balance.toFloat() / max).coerceIn(0f, 1f) else 0f
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                                    color = palette.accent,
                                    trackColor = palette.border.copy(alpha = 0.3f),
                                    strokeCap = StrokeCap.Round
                                )
                                if (fraction <= .2f) {
                                    Text(AppText.text(R.string.sup_low), style = MaterialTheme.typography.labelMedium, color = palette.accent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        Chips {
                            GlassFilterChip(AppText.text(R.string.sup_edit), selected = false, onClick = { editing = item.id })
                            GlassFilterChip(
                                AppText.text(if (item.paused) R.string.sup_resume else R.string.sup_pause),
                                selected = item.paused,
                                onClick = { update { p -> p.copy(items = p.items.map { if (it.id == item.id) it.copy(paused = !it.paused) else it }) } }
                            )
                            GlassFilterChip(
                                AppText.text(if (item.balance == null) R.string.sup_track else R.string.sup_refill) + if (!pro.isPro) " · Pro" else "",
                                selected = false,
                                onClick = { if (pro.isPro) stockId = item.id else pro.openPro() }
                            )
                            GlassFilterChip(
                                AppText.text(R.string.sup_delete),
                                selected = false,
                                onClick = { deletingId = item.id }
                            )
                        }
                    }
                }
            }
        }

        val stopped = remember(plan) { plan.stopped() }
        if (stopped.isNotEmpty() && focus == null) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(AppText.text(R.string.sup_stopped), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.content)
                stopped.forEach { (name, day) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = palette.content)
                        Text(
                            AppText.text(R.string.sup_last_taken, dayAndAge(day, today)),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.contentMuted
                        )
                    }
                }
            }
        }

        GlassPrimaryButton(AppText.text(R.string.sup_add), { editing = "new" })
    }

    pastDay?.let(LocalDate::parse)?.let { day ->
        PastDayDialog(
            day = day,
            today = today,
            plan = plan,
            onDay = { pastDay = it.toString() },
            onRecord = { dose, taken -> update { it.recordPast(dose, taken, ZoneId.systemDefault()) } },
            onUndo = { dose ->
                SupplementAlerts.clearDoseMarkers(context, uid, dose)
                update { it.undo(dose) }
            },
            onDismiss = { pastDay = null }
        )
    }

    // Glass stock refill dialog
    plan.items.find { it.id == stockId }?.let { item ->
        var raw by rememberSaveable(stockId) { mutableStateOf(item.balance?.toPlainString().orEmpty()) }
        val stock = decimal(raw)
        val stockValid = stock != null && (item.balance != null || stock.signum() > 0)
        Dialog(onDismissRequest = { stockId = null }) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(GlassDefaults.CardShape)
                    .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom))),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(item.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = palette.content)
                Text(AppText.text(item.unit.label), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
                FormText(R.string.sup_stock, raw, { raw = it }, numeric = true)
                if (item.balance == null && raw.isNotBlank() && !stockValid) {
                    Text(
                        AppText.text(R.string.sup_save_hint_stock),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.contentMuted
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.balance != null) {
                        TextButton(onClick = {
                            update { p ->
                                p.copy(items = p.items.map { i ->
                                    if (i.id == item.id) i.copy(balance = null, capacity = null) else i
                                })
                            }
                            stockId = null
                        }) {
                            Text(AppText.text(R.string.sup_stop_tracking), color = palette.contentMuted)
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { stockId = null }) {
                            Text(AppText.text(R.string.sup_cancel), color = palette.contentMuted)
                        }
                        Spacer(Modifier.width(8.dp))
                        GlassFilterChip(
                            text = AppText.text(R.string.sup_save),
                            selected = stockValid,
                            onClick = {
                                val validStock = stock?.takeIf { stockValid } ?: return@GlassFilterChip
                                if (pro.isPro) {
                                    update { p ->
                                        p.copy(items = p.items.map { i ->
                                            if (i.id == item.id) {
                                                val nextCapacity = if (i.balance == null || validStock > i.balance || i.balance == i.capacity) validStock
                                                    else maxOf(i.capacity ?: validStock, validStock)
                                                i.copy(balance = validStock, capacity = nextCapacity)
                                            } else i
                                        })
                                    }
                                } else {
                                    pro.openPro()
                                }
                                stockId = null
                            }
                        )
                    }
                }
            }
        }
    }

    // Glass delete confirmation dialog
    plan.items.find { it.id == deletingId }?.let { item ->
        GlassDialog(
            title = AppText.text(R.string.sup_delete_confirm_title, item.name),
            message = AppText.text(R.string.sup_delete_confirm_body),
            confirmText = AppText.text(R.string.sup_delete),
            dismissText = AppText.text(R.string.sup_cancel),
            destructive = true,
            icon = rememberVectorPainter(Icons.Filled.DeleteOutline),
            onConfirm = {
                update { it.deleteItem(item.id) }
                if (focus == item.id) focus = null
                deletingId = null
            },
            onDismiss = { deletingId = null }
        )
    }
}

private const val PAST_DAYS = 30L

private fun dateLabel(day: LocalDate): String =
    day.format(DateTimeFormatter.ofPattern("EEE d MMM", AppText.locale))

/** "Sat 12 Dec · 14 days ago", for working out how long a break has been. */
private fun dayAndAge(day: LocalDate, today: LocalDate): String {
    val days = java.time.temporal.ChronoUnit.DAYS.between(day, today).toInt()
    val age = when {
        days <= 0 -> AppText.text(R.string.text_today)
        days == 1 -> AppText.text(R.string.text_yesterday)
        else -> AppText.quantity(R.plurals.sup_days_ago, days)
    }
    return dateLabel(day) + " · " + age
}

/** Logs doses of an earlier day that were taken but never ticked; the arrows go back up to [PAST_DAYS] days. */
@Composable private fun PastDayDialog(
    day: LocalDate,
    today: LocalDate,
    plan: Planner,
    onDay: (LocalDate) -> Unit,
    onRecord: (Dose, Boolean) -> Unit,
    onUndo: (Dose) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = MaterialTheme.glass
    val doses = plan.scheduledOn(day)
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clip(GlassDefaults.CardShape)
                .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom))),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val canGoBack = day > today.minusDays(PAST_DAYS)
                val canGoOn = day < today.minusDays(1)
                IconButton(onClick = { onDay(day.minusDays(1)) }, enabled = canGoBack) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, AppText.text(R.string.sup_previous_day),
                        tint = palette.accent.copy(alpha = if (canGoBack) 1f else .3f))
                }
                Text(
                    dayAndAge(day, today),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.content,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onDay(day.plusDays(1)) }, enabled = canGoOn) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, AppText.text(R.string.sup_next_day),
                        tint = palette.accent.copy(alpha = if (canGoOn) 1f else .3f))
                }
            }
            Column(
                Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (doses.isEmpty()) {
                    Text(AppText.text(R.string.sup_past_none), style = MaterialTheme.typography.bodyMedium, color = palette.contentMuted)
                }
                doses.forEach { (item, slot) ->
                    val dose = Dose(item.id, slot.id, day)
                    val entry = plan.entries.find { it.dose == dose }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.content)
                        Text(
                            portion(slot.quantity, item.unit) + " · " + AppText.text(slot.timing.label),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.contentMuted
                        )
                        if (entry == null) {
                            Chips {
                                GlassFilterChip(AppText.text(R.string.sup_take), selected = true, onClick = { onRecord(dose, true) })
                                GlassFilterChip(AppText.text(R.string.sup_skip), selected = false, onClick = { onRecord(dose, false) })
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassChip(
                                    text = (if (entry.taken) "✓ " else "– ") + AppText.text(if (entry.taken) R.string.sup_take else R.string.sup_skipped),
                                    highlighted = entry.taken
                                )
                                TextButton(onClick = { onUndo(dose) }) {
                                    Text(AppText.text(R.string.sup_undo), color = palette.contentMuted)
                                }
                            }
                        }
                    }
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text(AppText.text(R.string.text_close), color = palette.accent)
            }
        }
    }
}

@Composable private fun ConsistencyCard(streak: Int, adherence: SevenDayAdherence, today: LocalDate, onDay: (LocalDate) -> Unit) {
    val palette = MaterialTheme.glass
    GlassCard(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
            Text(
                AppText.text(R.string.sup_streak_days, streak),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.content,
                modifier = Modifier.weight(1f)
            )
            adherence.percent?.let { pct ->
                GlassChip(text = AppText.text(R.string.sup_adherence_7d, pct), highlighted = pct >= 80)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            adherence.days.forEach { d ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = d.day < today, onClickLabel = AppText.text(R.string.sup_past_open)) { onDay(d.day) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text(
                        d.day.dayOfWeek.getDisplayName(TextStyle.NARROW, AppText.locale),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (d.status == DayStatus.PENDING_TODAY) palette.accent else palette.contentMuted
                    )
                    when (d.status) {
                        DayStatus.TAKEN -> Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(22.dp).clip(CircleShape).background(palette.accent)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = palette.onAccent, modifier = Modifier.size(14.dp))
                        }
                        DayStatus.PENDING_TODAY -> Box(
                            Modifier.size(22.dp).clip(CircleShape).border(2.dp, palette.accent, CircleShape)
                        )
                        DayStatus.MISSED -> Box(
                            Modifier.size(22.dp).clip(CircleShape).background(palette.border.copy(alpha = 0.25f))
                        )
                        DayStatus.NONE -> Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(palette.border.copy(alpha = 0.35f)))
                        }
                    }
                }
            }
        }
        GlassFilterChip(AppText.text(R.string.sup_past_open), selected = false, onClick = { onDay(today.minusDays(1)) })
    }
}

@Composable private fun ItemLine(item: Supplement, detail: String, note: String = "") {
    val palette = MaterialTheme.glass
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        PackIcon(item.unit)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = palette.content)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = palette.contentMuted)
            if (note.isNotBlank()) {
                Text(note, style = MaterialTheme.typography.labelMedium, color = palette.accent)
            }
        }
    }
}

private fun openBatterySettings(context: Context) {
    val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val fallbackIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(batteryIntent) }
        .onFailure { runCatching { context.startActivity(fallbackIntent) } }
}
