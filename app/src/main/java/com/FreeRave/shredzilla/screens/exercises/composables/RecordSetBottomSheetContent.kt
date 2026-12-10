package com.FreeRave.shredzilla.screens.exercises.composables

import com.FreeRave.shredzilla.localization.catalogText

import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.R

import com.FreeRave.shredzilla.pro.LocalProAccess
import com.FreeRave.shredzilla.pro.ProLockedCard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.FreeRave.shredzilla.auth.composables.TextFormField
import com.FreeRave.shredzilla.models.DropStep
import com.FreeRave.shredzilla.models.RestPauseStep
import com.FreeRave.shredzilla.models.SetEntry
import com.FreeRave.shredzilla.models.SetType
import com.FreeRave.shredzilla.models.Side
import com.FreeRave.shredzilla.models.Tempo
import com.FreeRave.shredzilla.screens.settings.UnitSystem
import com.FreeRave.shredzilla.ui.glass.GlassBottomSheet
import com.FreeRave.shredzilla.ui.glass.GlassCard
import com.FreeRave.shredzilla.ui.glass.GlassChip
import com.FreeRave.shredzilla.ui.glass.GlassFilterChip
import com.FreeRave.shredzilla.ui.glass.GlassIconButton
import com.FreeRave.shredzilla.ui.glass.GlassPrimaryButton
import com.FreeRave.shredzilla.ui.theme.glass
import com.FreeRave.shredzilla.utils.formatWeight
import com.FreeRave.shredzilla.utils.formatWeightNumber
import com.FreeRave.shredzilla.utils.DeloadAllowedSetTypes
import com.FreeRave.shredzilla.utils.DeloadStyle
import com.FreeRave.shredzilla.utils.DeloadTechniqueTempoOptions
import com.FreeRave.shredzilla.utils.LocalDeloadState
import com.FreeRave.shredzilla.utils.SetSuggestion
import com.FreeRave.shredzilla.utils.sanitizeForDeload
import com.FreeRave.shredzilla.utils.shouldApplyDeloadGuard
import com.FreeRave.shredzilla.utils.formatEntry
import com.FreeRave.shredzilla.utils.platesLabel
import com.FreeRave.shredzilla.utils.bodyweightLabel
import com.FreeRave.shredzilla.utils.WarmUpStep
import com.FreeRave.shredzilla.utils.generateWarmUps
import com.FreeRave.shredzilla.utils.weightUnit
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MIN_REPS = 1

/** How a set's load is counted: weight in the user's unit, plates on a stack, or bodyweight (plus any added weight). */
private enum class LoadMode { WEIGHT, PLATES, BODYWEIGHT }

private val SetEntry.loadMode: LoadMode
    get() = when {
        bodyweight -> LoadMode.BODYWEIGHT
        plates != null -> LoadMode.PLATES
        else -> LoadMode.WEIGHT
    }
private const val MIN_PLATES = 1
private const val MIN_SAFE_REST_PAUSE_REPS = 6
private val RestPauseDurationOptions = listOf(10, 15, 20, 30)
private val WeightQuickSteps = listOf(-5.0, -2.5, 2.5, 5.0)
private val EccentricOptions = listOf(null, 3, 5, 8)
private val PauseOptions = listOf(null, 1, 2, 3, 5)

/**
 * Body of the "record a set" sheet, shared by the library, list detail and exercise detail.
 * Reps and load use steppers so logging mid-workout needs no keyboard. The load is either a
 * weight in the user's unit or, for weight-stack machines, a plate count.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordSetSheetContent(
    exerciseName: String,
    onRecordSet: (SetEntry) -> Unit,
    onCancel: () -> Unit,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier,
    initial: SetEntry = SetEntry(),
    suggestion: SetSuggestion? = null,
    isEditing: Boolean = false,
    /** True when editing a set logged in a deload so the sheet keeps deload guardrails active. */
    isDeloadSet: Boolean = initial.deload,
    /** Shown as "Delete set" while editing. */
    onDelete: (() -> Unit)? = null,
    /** Logs a single auto-generated warm-up set without closing the sheet or starting a rest timer. */
    onLogWarmUp: ((SetEntry) -> Unit)? = null
) {
    val deload = LocalDeloadState.current
    val deloadGuard = shouldApplyDeloadGuard(
        isDeloadWeek = deload.isDeloadWeek,
        isEditing = isEditing,
        isDeloadSet = isDeloadSet
    )
    val safeInitial = remember(initial, deloadGuard, deload.style) {
        if (deloadGuard) sanitizeForDeload(initial, deload.style) else initial
    }
    var reps by remember(safeInitial) { mutableIntStateOf(safeInitial.reps.coerceAtLeast(MIN_REPS)) }
    // Bar weight and added bodyweight load are kept apart, so switching modes never turns 60 kg into "BW + 60"
    var weight by remember(safeInitial) { mutableDoubleStateOf(if (safeInitial.bodyweight) 0.0 else safeInitial.weight) }
    var addedWeight by remember(safeInitial) { mutableDoubleStateOf(if (safeInitial.bodyweight) safeInitial.weight else 0.0) }
    var plates by remember(safeInitial) { mutableIntStateOf(safeInitial.plates ?: MIN_PLATES) }
    var mode by remember(safeInitial) { mutableStateOf(safeInitial.loadMode) }
    var notes by remember(safeInitial) { mutableStateOf(safeInitial.notes) }
    var side by remember(safeInitial) { mutableStateOf(safeInitial.side) }
    var setType by remember(safeInitial) { mutableStateOf(safeInitial.setType) }
    var eccentric by remember(safeInitial) { mutableStateOf(safeInitial.tempo.eccentricSeconds) }
    var pause by remember(safeInitial) { mutableStateOf(safeInitial.tempo.pauseSeconds) }
    // Plate-loaded on both sides: [weight] stays the total, the user steps and reads one side
    var perSide by remember(safeInitial) { mutableStateOf(safeInitial.perSide) }
    // Weight on top of a maxed-out stack, in the user's unit
    var stackAdded by remember(safeInitial) { mutableDoubleStateOf(safeInitial.stackAdded) }
    var showStackAdded by remember(safeInitial) { mutableStateOf(safeInitial.stackAdded > 0) }
    var drops by remember(safeInitial) { mutableStateOf(safeInitial.drops) }
    var restPauses by remember(safeInitial) { mutableStateOf(safeInitial.restPauses) }
    var peak by remember(safeInitial) { mutableStateOf(safeInitial.peak) }
    val stackStep = if (unitSystem == UnitSystem.METRIC) 2.5 else 5.0
    val sideFactor = if (perSide) 2 else 1
    val palette = MaterialTheme.glass

    // Scrolls once the plate calculator is open on a short screen
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                if (isEditing) AppText.text(R.string.text_edit_set) else AppText.text(R.string.text_log_a_set),
                style = MaterialTheme.typography.labelLarge,
                color = palette.contentMuted
            )
            Text(catalogText(exerciseName), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = palette.content)
        }

        val isPro = LocalProAccess.current.isPro
        if (suggestion != null && !isEditing && !isPro) {
            ProLockedCard(title = AppText.text(R.string.text_next_set_coach), description = AppText.text(R.string.text_see_the_weight_and_reps_to_aim_for_based_on_your_last_session))
        }
        if (suggestion != null && !isEditing && isPro) {
            val next = suggestion.next
            SuggestionCard(
                suggestion = suggestion,
                unitSystem = unitSystem,
                applied = reps == next.reps && mode == next.loadMode && when (mode) {
                    LoadMode.WEIGHT -> weight == next.weight && perSide == next.perSide
                    LoadMode.PLATES -> plates == next.plates && stackAdded == next.stackAdded
                    LoadMode.BODYWEIGHT -> addedWeight == next.weight
                },
                onUse = {
                    reps = next.reps
                    mode = next.loadMode
                    when (mode) {
                        LoadMode.WEIGHT -> {
                            weight = next.weight
                            perSide = next.perSide
                        }
                        LoadMode.PLATES -> {
                            plates = next.plates ?: MIN_PLATES
                            stackAdded = next.stackAdded
                            showStackAdded = next.stackAdded > 0
                        }
                        LoadMode.BODYWEIGHT -> addedWeight = next.weight
                    }
                }
            )
        }

        StepperCard(
            label = AppText.text(R.string.text_reps),
            valueText = reps.toString(),
            onMinus = { reps = (reps - 1).coerceAtLeast(MIN_REPS) },
            onPlus = { reps++ },
            // One leg / arm at a time: the next set starts on the other side by itself
            headerTrailing = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassFilterChip(text = AppText.text(R.string.text_both), selected = side == null, onClick = { side = null })
                    Side.entries.forEach { option ->
                        GlassFilterChip(text = option.label, selected = side == option, onClick = { side = option })
                    }
                }
            }
        )
        StepperCard(
            label = AppText.text(R.string.text_load),
            valueText = when (mode) {
                LoadMode.WEIGHT -> if (perSide) AppText.text(R.string.text_value_side, formatWeight(weight / 2, unitSystem)) else formatWeight(weight, unitSystem)
                LoadMode.PLATES -> platesLabel(plates)
                LoadMode.BODYWEIGHT -> bodyweightLabel(addedWeight, unitSystem, stored = false)
            },
            onMinus = {
                when (mode) {
                    LoadMode.WEIGHT -> weight = (weight - sideFactor).coerceAtLeast(0.0)
                    LoadMode.PLATES -> plates = (plates - 1).coerceAtLeast(MIN_PLATES)
                    LoadMode.BODYWEIGHT -> addedWeight = (addedWeight - 1).coerceAtLeast(0.0)
                }
            },
            onPlus = {
                when (mode) {
                    LoadMode.WEIGHT -> weight += sideFactor
                    LoadMode.PLATES -> plates++
                    LoadMode.BODYWEIGHT -> addedWeight += 1
                }
            },
            headerTrailing = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassFilterChip(text = unitSystem.weightUnit(), selected = mode == LoadMode.WEIGHT, onClick = { mode = LoadMode.WEIGHT })
                    GlassFilterChip(text = AppText.text(R.string.text_plates), selected = mode == LoadMode.PLATES, onClick = { mode = LoadMode.PLATES })
                    GlassFilterChip(text = AppText.text(R.string.text_bodyweight), selected = mode == LoadMode.BODYWEIGHT, onClick = { mode = LoadMode.BODYWEIGHT })
                }
            }
        ) {
            if (mode == LoadMode.BODYWEIGHT) {
                Text(
                    AppText.text(R.string.text_adds_weight_on_top_e_g_a_plate_held_during_back_extensions),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.contentMuted
                )
            }
            if (mode == LoadMode.PLATES) {
                // Stack maxed out: a plate or dumbbell on top of the pin
                if (!showStackAdded) {
                    GlassFilterChip(text = AppText.text(R.string.stack_add_weight), selected = false, onClick = {
                        showStackAdded = true
                        if (stackAdded <= 0) stackAdded = stackStep
                    })
                } else {
                    MiniStepper(
                        label = AppText.text(R.string.stack_on_top),
                        valueText = formatWeight(stackAdded, unitSystem),
                        onMinus = {
                            stackAdded = (stackAdded - stackStep).coerceAtLeast(0.0)
                            if (stackAdded <= 0) showStackAdded = false
                        },
                        onPlus = { stackAdded += stackStep }
                    )
                }
            }
            if (mode != LoadMode.PLATES) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    WeightQuickSteps.forEach { step ->
                        GlassFilterChip(
                            text = "${if (step > 0) "+" else "−"}${formatWeightNumber(abs(step))}",
                            selected = false,
                            onClick = {
                                if (mode == LoadMode.BODYWEIGHT) addedWeight = (addedWeight + step).coerceAtLeast(0.0)
                                else weight = (weight + step * sideFactor).coerceAtLeast(0.0)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (mode == LoadMode.WEIGHT) {
                    GlassFilterChip(
                        text = if (perSide) AppText.text(R.string.text_per_side_total_value, formatWeight(weight, unitSystem)) else AppText.text(R.string.text_loaded_per_side),
                        selected = perSide,
                        // Keeps the number on screen: 30 becomes 30 per side, not 15
                        onClick = {
                            weight = if (perSide) weight / 2 else weight * 2
                            perSide = !perSide
                        }
                    )
                    if (!perSide) PlateCalculator(weight = weight, unitSystem = unitSystem)
                }
            }
        }

        if (!isEditing && mode == LoadMode.WEIGHT && onLogWarmUp != null) {
            val warmUps = remember(weight, unitSystem, perSide) { generateWarmUps(weight, unitSystem, perSide) }
            if (warmUps.isNotEmpty()) {
                if (!isPro) {
                    ProLockedCard(
                        title = AppText.text(R.string.warmup_plan_title),
                        description = AppText.text(R.string.warmup_plan_desc)
                    )
                } else {
                    WarmUpPlanCard(
                        steps = warmUps,
                        unitSystem = unitSystem,
                        perSide = perSide,
                        onLogStep = { step ->
                            onLogWarmUp(
                                SetEntry(
                                    reps = step.reps,
                                    weight = step.weight,
                                    side = side,
                                    perSide = perSide,
                                    setType = SetType.WARMUP
                                )
                            )
                        }
                    )
                }
            }
        }

        SetDetailsCard(
            setType = setType,
            onSetType = {
                setType = it
                // A drop set starts with one drop a bit lighter than the first round
                if (it == SetType.DROP && drops.isEmpty()) {
                    drops = listOf(nextDrop(if (mode == LoadMode.PLATES) plates.toDouble() else weight, reps, mode == LoadMode.PLATES, stackStep))
                }
                if (it == SetType.REST_PAUSE && restPauses.isEmpty()) {
                    restPauses = listOf(RestPauseStep(pauseSeconds = 10, reps = 3))
                }
            },
            peak = peak,
            onPeak = { peak = it },
            eccentric = eccentric,
            onEccentric = { eccentric = it },
            pause = pause,
            onPause = { pause = it },
            deloadGuard = deloadGuard,
            deloadStyle = deload.style
        )

        if (setType == SetType.REST_PAUSE) {
            val canLowerLoad = when (mode) {
                LoadMode.WEIGHT -> weight > 0
                LoadMode.PLATES -> plates > MIN_PLATES
                LoadMode.BODYWEIGHT -> addedWeight > 0
            }
            RestPauseCard(
                mainReps = reps,
                rounds = restPauses,
                canLowerLoad = canLowerLoad,
                onLowerLoad = {
                    val step = stackStep * sideFactor
                    when (mode) {
                        LoadMode.WEIGHT -> {
                            val reduction = (Math.round(weight * 0.1 / step) * step).coerceAtLeast(step)
                            weight = (weight - reduction).coerceAtLeast(0.0)
                        }
                        LoadMode.PLATES -> plates = (plates - 1).coerceAtLeast(MIN_PLATES)
                        LoadMode.BODYWEIGHT -> addedWeight = (addedWeight - stackStep).coerceAtLeast(0.0)
                    }
                },
                onChange = { restPauses = it },
                onAdd = {
                    val last = restPauses.lastOrNull()
                    val nextPause = if (last == null) 10 else 15
                    val nextReps = ((last?.reps ?: 3) - 1).coerceAtLeast(MIN_REPS)
                    restPauses = restPauses + RestPauseStep(pauseSeconds = nextPause, reps = nextReps)
                }
            )
        }

        if (setType == SetType.DROP) {
            DropsCard(
                drops = drops,
                isPlates = mode == LoadMode.PLATES,
                unitSystem = unitSystem,
                onChange = { drops = it },
                onAdd = {
                    val last = drops.lastOrNull()
                    drops = drops + nextDrop(last?.load ?: if (mode == LoadMode.PLATES) plates.toDouble() else weight, last?.reps ?: reps, mode == LoadMode.PLATES, stackStep)
                }
            )
        }

        TextFormField(
            value = notes,
            onValueChange = { notes = it },
            label = AppText.text(R.string.text_notes_optional),
            imeAction = ImeAction.Done,
            singleLine = false,
            maxLines = 4,
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = null) }
        )

        GlassPrimaryButton(
            text = if (isEditing) AppText.text(R.string.text_update_set) else AppText.text(R.string.text_record_set),
            onClick = {
                onRecordSet(
                    SetEntry(
                        reps = reps,
                        weight = when (mode) {
                            LoadMode.WEIGHT -> weight
                            LoadMode.PLATES -> 0.0
                            LoadMode.BODYWEIGHT -> addedWeight
                        },
                        plates = plates.takeIf { mode == LoadMode.PLATES },
                        notes = notes,
                        side = side,
                        bodyweight = mode == LoadMode.BODYWEIGHT,
                        setType = setType,
                        tempo = Tempo(eccentric, pause),
                        perSide = perSide && mode == LoadMode.WEIGHT,
                        stackAdded = stackAdded.takeIf { mode == LoadMode.PLATES && showStackAdded } ?: 0.0,
                        drops = drops.takeIf { setType == SetType.DROP }.orEmpty(),
                        restPauses = restPauses.takeIf { setType == SetType.REST_PAUSE }.orEmpty(),
                        peak = peak,
                        deload = if (isEditing) (safeInitial.deload || isDeloadSet) else false
                    )
                )
            }
        )
        Row(modifier = Modifier.align(Alignment.CenterHorizontally)) {
            if (isEditing && onDelete != null) {
                TextButton(onClick = onDelete) {
                    Text(AppText.text(R.string.text_delete_set), color = palette.contentMuted)
                }
            }
            TextButton(onClick = onCancel) {
                Text(AppText.text(R.string.text_cancel), color = palette.contentMuted)
            }
        }
    }
}

/** Set type (warm-up, rest-pause…) and tempo; the next set starts from the same tempo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetDetailsCard(
    setType: SetType,
    onSetType: (SetType) -> Unit,
    eccentric: Int?,
    onEccentric: (Int?) -> Unit,
    pause: Int?,
    onPause: (Int?) -> Unit,
    peak: Boolean,
    onPeak: (Boolean) -> Unit,
    deloadGuard: Boolean = false,
    deloadStyle: DeloadStyle = DeloadStyle.CLASSIC
) {
    val palette = MaterialTheme.glass
    @Composable
    fun Caption(text: String) =
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = palette.contentMuted)

    @Composable
    fun SecondsRow(label: String, options: List<Int?>, selected: Int?, onSelect: (Int?) -> Unit) {
        // Label above the chips, so five options fit on a phone
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = palette.content)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { option ->
                    GlassFilterChip(text = option?.let { AppText.text(R.string.seconds_short, it) } ?: AppText.text(R.string.text_off), selected = selected == option, onClick = { onSelect(option) })
                }
            }
        }
    }

    val visibleTypes = if (deloadGuard) DeloadAllowedSetTypes else SetType.entries
    val showTempo = !deloadGuard || deloadStyle == DeloadStyle.TECHNIQUE
    val downOptions = if (deloadGuard) DeloadTechniqueTempoOptions else EccentricOptions
    val holdOptions = if (deloadGuard) DeloadTechniqueTempoOptions else PauseOptions

    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Caption(AppText.text(R.string.text_set_type))
        // Wraps instead of scrolling sideways, so every type is visible
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            visibleTypes.forEach { type -> GlassFilterChip(text = type.label, selected = type == setType, onClick = { onSetType(type) }) }
        }
        if (setType == SetType.WARMUP) {
            Text(AppText.text(R.string.text_warm_ups_don_t_count_towards_sets_volume_or_records), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
        }
        if (setType == SetType.ONE_AND_HALF) {
            Text(AppText.text(R.string.set_type_one_and_half_hint), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
        }
        if (deloadGuard) {
            Text(
                if (deloadStyle == DeloadStyle.TECHNIQUE) {
                    AppText.text(R.string.deload_guard_technique_note)
                } else {
                    AppText.text(R.string.deload_guard_note)
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentMuted
            )
        } else {
            GlassFilterChip(text = "🔥 " + AppText.text(R.string.peak_set), selected = peak, onClick = { onPeak(!peak) })
            if (peak) {
                Text(AppText.text(R.string.peak_set_hint), style = MaterialTheme.typography.bodySmall, color = palette.contentMuted)
            }
        }
        if (showTempo) {
            Caption(AppText.text(R.string.text_tempo))
            SecondsRow(AppText.text(R.string.text_down), downOptions, eccentric, onEccentric)
            SecondsRow(AppText.text(R.string.text_hold), holdOptions, pause, onPause)
        }
    }
}

/** A drop that's a step lighter than [load]: two plates less, or about a fifth of the weight. */
private fun nextDrop(load: Double, reps: Int, isPlates: Boolean, weightStep: Double): DropStep =
    if (isPlates) DropStep((load - 2).coerceAtLeast(1.0), reps)
    else DropStep((Math.round(load * 0.8 / weightStep) * weightStep).coerceAtLeast(0.0), reps)

/** A drop set's rounds after the first: each one's load and reps. */
@Composable
private fun DropsCard(
    drops: List<DropStep>,
    isPlates: Boolean,
    unitSystem: UnitSystem,
    onChange: (List<DropStep>) -> Unit,
    onAdd: () -> Unit
) {
    val palette = MaterialTheme.glass
    val loadStep = if (isPlates) 1.0 else if (unitSystem == UnitSystem.METRIC) 2.5 else 5.0
    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(AppText.text(R.string.drops_title).uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = palette.contentMuted)
        drops.forEachIndexed { index, drop ->
            fun update(changed: DropStep) = onChange(drops.toMutableList().also { it[index] = changed })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(AppText.text(R.string.drop_number, index + 1), style = MaterialTheme.typography.labelLarge, color = palette.content, modifier = Modifier.weight(1f))
                TextButton(onClick = { onChange(drops.toMutableList().also { it.removeAt(index) }) }) {
                    Text(AppText.text(R.string.drop_remove), color = palette.contentMuted)
                }
            }
            MiniStepper(
                label = AppText.text(R.string.text_load),
                valueText = if (isPlates) platesLabel(drop.load.toInt()) else formatWeight(drop.load, unitSystem),
                onMinus = { update(drop.copy(load = (drop.load - loadStep).coerceAtLeast(if (isPlates) 1.0 else 0.0))) },
                onPlus = { update(drop.copy(load = drop.load + loadStep)) }
            )
            MiniStepper(
                label = AppText.text(R.string.text_reps),
                valueText = drop.reps.toString(),
                onMinus = { update(drop.copy(reps = (drop.reps - 1).coerceAtLeast(MIN_REPS))) },
                onPlus = { update(drop.copy(reps = drop.reps + 1)) }
            )
        }
        GlassFilterChip(text = AppText.text(R.string.drop_add), selected = false, onClick = onAdd)
    }
}

/**
 * Rest-pause mini-sets: each round tracks its own short pause (e.g. 10s, 15s) and extra reps,
 * kept completely separate from the main set's straight reps so progression and PRs never inflate.
 * Warns the user to lower the weight whenever main reps drop below 6 (too heavy for rest-pause).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestPauseCard(
    mainReps: Int,
    rounds: List<RestPauseStep>,
    canLowerLoad: Boolean,
    onLowerLoad: () -> Unit,
    onChange: (List<RestPauseStep>) -> Unit,
    onAdd: () -> Unit
) {
    val palette = MaterialTheme.glass
    val haptics = LocalHapticFeedback.current
    var activeTimerIndex by remember { mutableStateOf<Int?>(null) }
    var remainingSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeTimerIndex, remainingSeconds) {
        if (activeTimerIndex != null && remainingSeconds > 0) {
            delay(1000)
            remainingSeconds -= 1
            if (remainingSeconds == 0) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                activeTimerIndex = null
            }
        }
    }

    val bonusReps = rounds.sumOf { it.reps }

    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                AppText.text(R.string.rest_pause_title).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.contentMuted,
                modifier = Modifier.weight(1f)
            )
            if (bonusReps > 0) {
                GlassChip(text = "+${AppText.quantity(R.plurals.count_reps, bonusReps)}", highlighted = true)
            }
        }

        if (mainReps < MIN_SAFE_REST_PAUSE_REPS) {
            val warningShape = RoundedCornerShape(16.dp)
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(warningShape)
                    .background(palette.error.copy(alpha = 0.14f))
                    .border(1.dp, palette.error.copy(alpha = 0.45f), warningShape)
                    .padding(14.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Filled.HealthAndSafety,
                        contentDescription = null,
                        tint = palette.error,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = AppText.text(R.string.rest_pause_heavy_warning),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.content
                    )
                }
                if (canLowerLoad) {
                    GlassFilterChip(
                        text = AppText.text(R.string.rest_pause_lower_weight),
                        selected = true,
                        onClick = onLowerLoad
                    )
                }
            }
        }

        Text(
            AppText.text(R.string.rest_pause_hint),
            style = MaterialTheme.typography.bodySmall,
            color = palette.contentMuted
        )

        rounds.forEachIndexed { index, step ->
            fun update(changed: RestPauseStep) = onChange(rounds.toMutableList().also { it[index] = changed })
            val isTimingThis = activeTimerIndex == index && remainingSeconds > 0
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    AppText.text(R.string.rest_pause_round_number, index + 1),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.content,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    if (activeTimerIndex == index) activeTimerIndex = null
                    onChange(rounds.toMutableList().also { it.removeAt(index) })
                }) {
                    Text(AppText.text(R.string.drop_remove), color = palette.contentMuted)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GlassFilterChip(
                    text = if (isTimingThis) "⏱ ${AppText.text(R.string.seconds_short, remainingSeconds)}"
                    else "▶ ${AppText.text(R.string.rest_pause_start_timer, step.pauseSeconds)}",
                    selected = isTimingThis,
                    onClick = {
                        if (isTimingThis) {
                            activeTimerIndex = null
                            remainingSeconds = 0
                        } else {
                            activeTimerIndex = index
                            remainingSeconds = step.pauseSeconds
                        }
                    }
                )
                RestPauseDurationOptions.forEach { seconds ->
                    GlassFilterChip(
                        text = AppText.text(R.string.seconds_short, seconds),
                        selected = step.pauseSeconds == seconds,
                        onClick = { update(step.copy(pauseSeconds = seconds)) }
                    )
                }
            }
            MiniStepper(
                label = AppText.text(R.string.text_reps),
                valueText = step.reps.toString(),
                onMinus = { update(step.copy(reps = (step.reps - 1).coerceAtLeast(MIN_REPS))) },
                onPlus = { update(step.copy(reps = step.reps + 1)) }
            )
        }

        GlassFilterChip(text = AppText.text(R.string.rest_pause_add), selected = false, onClick = onAdd)
    }
}

/** A small − value + row inside a card, for secondary numbers. */
@Composable
private fun MiniStepper(label: String, valueText: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val palette = MaterialTheme.glass
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = palette.contentMuted, modifier = Modifier.weight(1f))
        GlassIconButton(Icons.Filled.Remove, contentDescription = AppText.text(R.string.text_less_value, label), onClick = onMinus)
        Text(valueText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.content, modifier = Modifier.padding(horizontal = 12.dp))
        GlassIconButton(Icons.Filled.Add, contentDescription = AppText.text(R.string.text_more_value, label), onClick = onPlus)
    }
}

@Composable
private fun SuggestionCard(suggestion: SetSuggestion, unitSystem: UnitSystem, applied: Boolean, onUse: () -> Unit) {
    val palette = MaterialTheme.glass
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                if (suggestion.isDeload) Icons.Filled.SelfImprovement else Icons.Filled.TipsAndUpdates,
                contentDescription = null,
                tint = palette.accent
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    when {
                        suggestion.isDeload -> AppText.text(R.string.deload_coach_try, formatEntry(suggestion.next, unitSystem))
                        suggestion.isReturnFromDeload -> AppText.text(R.string.deload_return_coach_try, formatEntry(suggestion.next, unitSystem))
                        else -> AppText.text(R.string.text_try_value, formatEntry(suggestion.next, unitSystem))
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.content
                )
                Text(
                    when {
                        suggestion.isDeload -> AppText.text(
                            R.string.deload_coach_based_on,
                            suggestion.deloadLoadPercent ?: (suggestion.deloadStyle ?: DeloadStyle.CLASSIC).loadPercent,
                            formatEntry(suggestion.basedOn, unitSystem)
                        )
                        suggestion.isReturnFromDeload && suggestion.returnMode == com.FreeRave.shredzilla.utils.DeloadReturnMode.RAMP_BACK ->
                            AppText.text(R.string.deload_return_ramp_coach_sub, formatEntry(suggestion.basedOn, unitSystem))
                        suggestion.isReturnFromDeload ->
                            AppText.text(R.string.deload_return_match_coach_sub, formatEntry(suggestion.basedOn, unitSystem))
                        else -> AppText.text(R.string.text_last_session_value, formatEntry(suggestion.basedOn, unitSystem))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.contentMuted
                )
            }
            GlassFilterChip(text = if (applied) AppText.text(R.string.text_set) else AppText.text(R.string.text_use), selected = applied, onClick = onUse)
        }
    }
}

@Composable
private fun StepperCard(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    headerTrailing: (@Composable () -> Unit)? = null,
    extra: (@Composable () -> Unit)? = null
) {
    val palette = MaterialTheme.glass
    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Label sits above any trailing chips so long translations (Russian, German, French) never squeeze it vertically.
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.contentMuted
            )
            headerTrailing?.invoke()
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(Icons.Filled.Remove, contentDescription = AppText.text(R.string.text_less_value, label), onClick = onMinus)
            AnimatedContent(
                targetState = valueText,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "${label}Value",
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) { shown ->
                Text(shown, fontSize = 34.sp, fontWeight = FontWeight.Black, color = palette.content)
            }
            GlassIconButton(Icons.Filled.Add, contentDescription = AppText.text(R.string.text_more_value, label), onClick = onPlus)
        }
        extra?.invoke()
    }
}

@Composable
private fun WarmUpPlanCard(
    steps: List<WarmUpStep>,
    unitSystem: UnitSystem,
    perSide: Boolean,
    onLogStep: (WarmUpStep) -> Unit
) {
    val palette = MaterialTheme.glass
    val haptics = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    var loggedIndices by remember(steps) { mutableStateOf(emptySet<Int>()) }

    GlassCard(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = !expanded }
        ) {
            Icon(Icons.Filled.Whatshot, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
            Text(
                AppText.text(R.string.warmup_plan_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.content,
                modifier = Modifier.weight(1f)
            )
            GlassChip(text = "${loggedIndices.size}/${steps.size}", highlighted = loggedIndices.size == steps.size)
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = palette.contentMuted
            )
        }
        if (expanded) {
            Text(
                AppText.text(R.string.warmup_plan_desc),
                style = MaterialTheme.typography.bodySmall,
                color = palette.contentMuted
            )
            steps.forEachIndexed { index, step ->
                val isLogged = index in loggedIndices
                val weightLabel = if (perSide) {
                    AppText.text(R.string.text_value_side, formatWeight(step.weight / 2, unitSystem))
                } else {
                    formatWeight(step.weight, unitSystem)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.content.copy(alpha = if (isLogged) 0.04f else 0.07f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    GlassChip(text = "W${index + 1}", highlighted = isLogged)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "$weightLabel × ${step.reps}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.content
                        )
                        if (step.isEmptyBar) {
                            Text(
                                AppText.text(R.string.warmup_plan_bar),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.contentMuted
                            )
                        }
                    }
                    GlassFilterChip(
                        text = if (isLogged) "✓ ${AppText.text(R.string.warmup_plan_logged)}" else AppText.text(R.string.warmup_plan_log),
                        selected = isLogged,
                        onClick = {
                            if (!isLogged) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                loggedIndices = loggedIndices + index
                                onLogStep(step)
                            }
                        }
                    )
                }
            }
        }
    }
}

/**
 * The full "log / edit a set" sheet, shown while [exerciseName] is non-null. Handles the slide-out
 * animation itself and calls [onDismiss] once it's gone, so screens only track which exercise is open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordSetSheet(
    exerciseName: String?,
    unitSystem: UnitSystem,
    onRecordSet: (exerciseName: String, entry: SetEntry) -> Unit,
    onDismiss: () -> Unit,
    initial: SetEntry = SetEntry(),
    suggestion: SetSuggestion? = null,
    isEditing: Boolean = false,
    isDeloadSet: Boolean = initial.deload,
    onDelete: (() -> Unit)? = null,
    onLogWarmUp: ((exerciseName: String, entry: SetEntry) -> Unit)? = null
) {
    val name = exerciseName ?: return
    // Taken once per opening: history refreshing underneath must not reset what's being typed
    val startEntry = remember { initial }
    val startSuggestion = remember { suggestion }
    val startIsDeloadSet = remember { isDeloadSet }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    GlassBottomSheet(onDismiss = onDismiss, sheetState = sheetState) {
        RecordSetSheetContent(
            exerciseName = name,
            unitSystem = unitSystem,
            initial = startEntry,
            suggestion = startSuggestion,
            isEditing = isEditing,
            isDeloadSet = startIsDeloadSet,
            onDelete = onDelete?.let { delete -> { delete(); close() } },
            onLogWarmUp = onLogWarmUp?.let { logWarmUp -> { entry -> logWarmUp(name, entry) } },
            onRecordSet = { entry ->
                onRecordSet(name, entry)
                close()
            },
            onCancel = ::close
        )
    }
}
