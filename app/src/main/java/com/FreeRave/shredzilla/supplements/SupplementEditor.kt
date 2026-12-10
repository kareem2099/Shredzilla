package com.FreeRave.shredzilla.supplements

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.FreeRave.shredzilla.R
import com.FreeRave.shredzilla.auth.composables.TextFormField
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.pro.LocalProAccess
import com.FreeRave.shredzilla.ui.glass.*
import com.FreeRave.shredzilla.ui.theme.glass
import java.math.BigDecimal
import java.time.*
import java.time.format.TextStyle
import java.util.UUID

internal fun decimal(raw: String): BigDecimal? {
    val normalized = raw.trim().map { c ->
        when {
            c.isDigit() -> c.digitToInt().digitToChar()
            c == ',' || c == '٫' -> '.'
            else -> c
        }
    }.joinToString("")
    return normalized.takeIf { it.matches(Regex("[0-9]{1,9}([.][0-9]{1,3})?")) }?.toBigDecimalOrNull()
}

internal fun wholeNumber(raw: String): Int? {
    val normalized = raw.trim().map { c -> if (c.isDigit()) c.digitToInt().digitToChar() else c }.joinToString("")
    return normalized.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }?.toIntOrNull()
}

private data class SlotDraft(
    val id: String = UUID.randomUUID().toString(),
    val qty: String = "",
    val timing: Timing = Timing.CLOCK,
    val time: LocalTime = LocalTime.of(9, 0),
    val offset: String = "0",
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val rule: DayRule = DayRule.CUSTOM
) {
    fun build(): Slot? {
        val amount = decimal(qty)?.takeIf { it.signum() > 0 } ?: return null
        val minutes = if (timing == Timing.CLOCK) 0 else wholeNumber(offset)?.takeIf { it in 0..720 } ?: return null
        if (rule == DayRule.CUSTOM && days.isEmpty()) return null
        return Slot(id, amount, timing, time, minutes, days, rule)
    }
}

// Primitive listSaver avoids java.io.Serializable reflection under R8 full mode.
private val SlotDraftsSaver = listSaver<ArrayList<SlotDraft>, String>(
    save = { list ->
        list.map { d ->
            listOf(
                d.id,
                d.qty,
                d.timing.name,
                d.time.toString(),
                d.offset,
                d.days.joinToString(",") { it.value.toString() },
                d.rule.name
            ).joinToString("\u001F")
        }
    },
    restore = { saved ->
        ArrayList(saved.mapNotNull { row ->
            val p = row.split("\u001F")
            if (p.size < 7) return@mapNotNull null
            runCatching {
                SlotDraft(
                    id = p[0],
                    qty = p[1],
                    timing = Timing.valueOf(p[2]),
                    time = LocalTime.parse(p[3]),
                    offset = p[4],
                    days = p[5].split(",").mapNotNull { it.toIntOrNull()?.let(DayOfWeek::of) }.toSet(),
                    rule = DayRule.valueOf(p[6])
                )
            }.getOrNull()
        })
    }
)

private data class SupplementPreset(val labelRes: Int, val unit: PortionUnit, val defaultQty: String)

private val Presets = listOf(
    SupplementPreset(R.string.sup_protein, PortionUnit.SCOOP, "1"),
    SupplementPreset(R.string.sup_creatine, PortionUnit.G, "5"),
    SupplementPreset(R.string.sup_vitamins, PortionUnit.CAPSULE, "1"),
    SupplementPreset(R.string.sup_omega3, PortionUnit.CAPSULE, "1"),
    SupplementPreset(R.string.sup_vitd, PortionUnit.CAPSULE, "1"),
    SupplementPreset(R.string.sup_magnesium, PortionUnit.CAPSULE, "1"),
    SupplementPreset(R.string.sup_preworkout, PortionUnit.SCOOP, "1"),
    SupplementPreset(R.string.sup_ash, PortionUnit.CAPSULE, "1"),
    SupplementPreset(R.string.sup_cit, PortionUnit.SCOOP, "1")
)
private val PresetDefaultQtys = Presets.map { it.defaultQty }.toSet()

private val QuickQuantities = listOf("0.5", "1", "2", "5")

@Composable internal fun FormText(label: Int, value: String, change: (String) -> Unit, numeric: Boolean = false) {
    TextFormField(
        value = value,
        onValueChange = change,
        label = AppText.text(label),
        keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text,
        singleLine = true
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun Chips(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
}

@Composable internal fun SupplementEditor(
    existing: Supplement?,
    trainingDays: Set<DayOfWeek>,
    close: () -> Unit,
    onDelete: (() -> Unit)? = null,
    save: (Supplement, Set<DayOfWeek>) -> Unit
) {
    val palette = MaterialTheme.glass
    val pro = LocalProAccess.current
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var unit by rememberSaveable { mutableStateOf(existing?.unit ?: PortionUnit.CAPSULE) }
    var note by rememberSaveable { mutableStateOf(existing?.note.orEmpty()) }
    var routine by rememberSaveable { mutableStateOf(existing?.routine.orEmpty()) }
    var drafts by rememberSaveable(stateSaver = SlotDraftsSaver) {
        mutableStateOf(ArrayList(existing?.slots?.map {
            SlotDraft(it.id, it.quantity.toPlainString(), it.timing, it.time, it.offset.toString(), it.days, it.rule)
        } ?: listOf(SlotDraft())))
    }
    var stock by rememberSaveable { mutableStateOf("") }
    var track by rememberSaveable { mutableStateOf(false) }
    var training by rememberSaveable { mutableStateOf(ArrayList(trainingDays)) }
    var confirmDelete by remember { mutableStateOf(false) }

    val slots = drafts.mapNotNull { it.build() }
    val stockValid = !track || (decimal(stock)?.let { it.signum() > 0 } == true)
    val needsTrainingDays = slots.any { it.rule == DayRule.TRAINING } && training.isEmpty()
    val needsRestDay = slots.any { it.rule == DayRule.REST } && training.size >= DayOfWeek.entries.size
    val canSave = name.isNotBlank() && slots.size == drafts.size && stockValid && !needsTrainingDays && !needsRestDay
    val saveHintRes = when {
        canSave || name.isBlank() -> null
        slots.size != drafts.size -> R.string.sup_save_hint_qty
        needsTrainingDays -> R.string.sup_save_hint_training
        needsRestDay -> R.string.sup_save_hint_rest
        !stockValid -> R.string.sup_save_hint_stock
        else -> null
    }

    GlassSubpageScaffold(AppText.text(if (existing == null) R.string.sup_add else R.string.sup_edit), close) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(AppText.text(R.string.sup_hint), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
            FormText(R.string.sup_name, name, { name = it.take(80) })
            Chips {
                Presets.forEach { preset ->
                    val label = AppText.text(preset.labelRes)
                    GlassFilterChip(label, name == label, {
                        name = label
                        if (existing == null) {
                            unit = preset.unit
                            if (drafts.size == 1 && (drafts[0].qty.isBlank() || drafts[0].qty in PresetDefaultQtys)) {
                                drafts = ArrayList(drafts).also { it[0] = it[0].copy(qty = preset.defaultQty) }
                            }
                        }
                    })
                }
            }
            Text(AppText.text(R.string.sup_unit), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = palette.content)
            if (existing != null) {
                Text(AppText.text(unit.label), style = MaterialTheme.typography.bodyMedium, color = palette.contentMuted)
            } else {
                Chips {
                    PortionUnit.entries.forEach { u -> GlassFilterChip(AppText.text(u.label), unit == u, { unit = u }) }
                }
            }
            FormText(R.string.sup_note, note, { note = it.take(100) })
        }

        drafts.forEachIndexed { index, draft ->
            key(draft.id) {
                fun change(next: SlotDraft) { drafts = ArrayList(drafts).also { it[index] = next } }
                GlassCard(Modifier.fillMaxWidth()) {
                    FormText(R.string.sup_qty, draft.qty, { change(draft.copy(qty = it)) }, true)
                    Chips {
                        QuickQuantities.forEach { q ->
                            GlassFilterChip(q, draft.qty == q, { change(draft.copy(qty = q)) })
                        }
                    }
                    Text(AppText.text(R.string.sup_when), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = palette.content)
                    Chips {
                        Timing.entries.forEach { t ->
                            GlassFilterChip(
                                AppText.text(t.label) + if (t.premium && !pro.isPro) " · Pro" else "",
                                t == draft.timing,
                                {
                                    if (t.premium && !pro.isPro) pro.openPro() else change(draft.copy(timing = t))
                                }
                            )
                        }
                    }
                    if (draft.timing != Timing.AFTER) {
                        GlassFilterChip(
                            text = AppText.text(R.string.sup_time) + " · " + clockLabel(draft.time),
                            selected = true,
                            onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, h, m -> change(draft.copy(time = LocalTime.of(h, m))) },
                                    draft.time.hour,
                                    draft.time.minute,
                                    android.text.format.DateFormat.is24HourFormat(context)
                                ).show()
                            }
                        )
                    }
                    if (draft.timing != Timing.CLOCK) {
                        FormText(R.string.sup_minutes, draft.offset, { change(draft.copy(offset = it)) }, true)
                    }
                    Text(AppText.text(R.string.sup_days), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = palette.content)
                    Chips {
                        DayRule.entries.forEach { rule ->
                            GlassFilterChip(
                                AppText.text(rule.label) + if (!pro.isPro && rule != DayRule.CUSTOM) " · Pro" else "",
                                draft.rule == rule,
                                {
                                    if (!pro.isPro && rule != DayRule.CUSTOM) pro.openPro() else change(draft.copy(rule = rule))
                                }
                            )
                        }
                    }
                    if (draft.rule != DayRule.CUSTOM) {
                        Text(AppText.text(R.string.sup_weekplan), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
                    }
                    Chips {
                        DayOfWeek.entries.forEach { day ->
                            val selected = if (draft.rule == DayRule.CUSTOM) day in draft.days else day in training
                            GlassFilterChip(day.getDisplayName(TextStyle.SHORT, AppText.locale), selected, {
                                if (draft.rule == DayRule.CUSTOM) change(draft.copy(days = if (selected) draft.days - day else draft.days + day))
                                else if (!pro.isPro) pro.openPro()
                                else training = ArrayList(if (selected) training - day else training + day)
                            })
                        }
                    }
                    if (drafts.size > 1) {
                        TextButton(onClick = { drafts = ArrayList(drafts.filterNot { it.id == draft.id }) }) {
                            Text(AppText.text(R.string.sup_remove), color = palette.contentMuted)
                        }
                    }
                }
            }
        }

        GlassFilterChip(
            text = "+ " + AppText.text(R.string.sup_another),
            selected = false,
            onClick = { drafts = ArrayList(drafts + SlotDraft()) }
        )

        if (existing == null) {
            GlassCard(Modifier.fillMaxWidth()) {
                GlassFilterChip(
                    AppText.text(R.string.sup_track) + if (!pro.isPro) " · Pro" else "",
                    track,
                    { if (pro.isPro) track = !track else pro.openPro() }
                )
                if (track) FormText(R.string.sup_stock, stock, { stock = it }, true)
            }
        }

        if (pro.isPro) {
            GlassCard(Modifier.fillMaxWidth()) {
                FormText(R.string.sup_routine, routine, { routine = it.take(60) })
            }
        }

        saveHintRes?.let { hintRes ->
            Text(
                AppText.text(hintRes),
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentMuted
            )
        }

        GlassPrimaryButton(
            text = AppText.text(R.string.sup_save),
            onClick = {
                val newPremium = slots.any { s -> (s.timing.premium || s.rule != DayRule.CUSTOM) && existing?.slots?.find { it.id == s.id } != s }
                if (!pro.isPro && (newPremium || track || training.toSet() != trainingDays || routine != existing?.routine.orEmpty())) {
                    pro.openPro()
                } else {
                    save(
                        Supplement(
                            id = existing?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            unit = unit,
                            slots = slots,
                            balance = existing?.balance ?: decimal(stock).takeIf { track },
                            capacity = existing?.capacity ?: decimal(stock).takeIf { track },
                            paused = existing?.paused ?: false,
                            routine = routine.trim(),
                            note = note.trim()
                        ),
                        training.toSet()
                    )
                }
            },
            enabled = canSave
        )

        if (existing != null && onDelete != null) {
            TextButton(onClick = { confirmDelete = true }) {
                Text(AppText.text(R.string.sup_delete), color = palette.error)
            }
        }
    }

    if (confirmDelete && existing != null && onDelete != null) {
        GlassDialog(
            title = AppText.text(R.string.sup_delete_confirm_title, existing.name),
            message = AppText.text(R.string.sup_delete_confirm_body),
            confirmText = AppText.text(R.string.sup_delete),
            dismissText = AppText.text(R.string.sup_cancel),
            destructive = true,
            icon = rememberVectorPainter(Icons.Filled.DeleteOutline),
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}
