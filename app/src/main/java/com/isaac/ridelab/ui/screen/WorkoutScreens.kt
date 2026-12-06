package com.isaac.ridelab.ui.screen

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.isaac.ridelab.R
import com.isaac.ridelab.ble.control.TrainerControlState
import com.isaac.ridelab.ble.fec.TrainerErgProfile
import com.isaac.ridelab.ui.theme.RideColors
import com.isaac.ridelab.ui.theme.RideLabCard
import com.isaac.ridelab.ui.theme.StatusPill
import com.isaac.ridelab.workout.*

internal fun workoutName(id: WorkoutId) = when (id) {
    WorkoutId.RECOVERY_30 -> R.string.workout_recovery
    WorkoutId.ENDURANCE_45 -> R.string.workout_endurance
    WorkoutId.SWEET_SPOT -> R.string.workout_sweet_spot
    WorkoutId.FTP_RAMP -> R.string.workout_ftp_ramp
    WorkoutId.INITIAL_FTP_RAMP -> R.string.workout_initial_ftp
}

private fun workoutPurpose(id: WorkoutId) = when (id) {
    WorkoutId.RECOVERY_30 -> R.string.workout_recovery_desc
    WorkoutId.ENDURANCE_45 -> R.string.workout_endurance_desc
    WorkoutId.SWEET_SPOT -> R.string.workout_sweet_desc
    WorkoutId.FTP_RAMP -> R.string.workout_ramp_desc
    WorkoutId.INITIAL_FTP_RAMP -> R.string.workout_initial_ftp_desc
}

@Composable
internal fun workoutDisplayName(definition: WorkoutDefinition): String =
    definition.customName ?: definition.id?.let { stringResource(workoutName(it)) } ?: stringResource(R.string.workout_library)

@Composable
internal fun workoutDisplayPurpose(definition: WorkoutDefinition): String? =
    definition.customDescription ?: definition.id?.let { stringResource(workoutPurpose(it)) }

internal fun stepName(type: WorkoutStepType) = when (type) {
    WorkoutStepType.WARMUP -> R.string.workout_warmup
    WorkoutStepType.WORK -> R.string.workout_work
    WorkoutStepType.RECOVERY -> R.string.workout_recovery_step
    WorkoutStepType.COOLDOWN -> R.string.workout_cooldown
    WorkoutStepType.RAMP -> R.string.workout_ramp_step
    WorkoutStepType.FREE_RIDE -> R.string.workout_free_ride
}

@Composable
internal fun workoutTime(ms: Long): String {
    val s = ms.coerceAtLeast(0) / 1000
    return stringResource(R.string.ride_elapsed, s / 3600, s / 60 % 60, s % 60)
}

@Composable
internal fun workoutStepTargetPercent(step: WorkoutStep): String? = when (val t = step.target) {
    is WorkoutTarget.FtpPercent -> stringResource(R.string.workout_percent, t.fraction * 100)
    is WorkoutTarget.Ramp -> stringResource(R.string.workout_ramp_percent_range, t.startFraction * 100, t.endFraction * 100)
    else -> null
}

@Composable
internal fun workoutStepPowerSummary(
    step: WorkoutStep,
    requiresFtp: Boolean,
    ftp: Int?,
    profile: TrainerErgProfile?
): String {
    val noData = stringResource(R.string.history_no_data)
    if (step.target is WorkoutTarget.FreeRide) return stringResource(R.string.workout_free_ride)
    if (profile == null || (requiresFtp && ftp == null)) return noData
    return when (val t = step.target) {
        is WorkoutTarget.Ramp -> {
            val startW = workoutWatts(t, ftp, profile, 0.0)
            val endW = workoutWatts(t, ftp, profile, 1.0)
            if (startW != null && endW != null) stringResource(R.string.workout_ramp_range, startW, endW) else noData
        }
        else -> workoutWatts(t, ftp, profile)?.let { stringResource(R.string.power_value, it) } ?: noData
    }
}

/** Retained legacy signature for direct UI tests (`WorkoutUiTest`); live app routes via `WorkoutLibraryRoute`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkoutLibraryScreen(ftp: FtpState, trainerReady: Boolean, close: () -> Unit,
    settings: () -> Unit, start: (WorkoutId) -> Unit, modifier: Modifier = Modifier,
    control: TrainerControlState = TrainerControlState()) {
    val profile = control.capabilities.powerRange
    var selected by rememberSaveable { mutableStateOf<WorkoutId?>(null) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current
    BackHandler { if (selected != null) selected = null else close() }
    val definition = selected?.let(BuiltInWorkouts::find)
    val allowed = trainerReady && control.capabilities.automaticErg && ftp.loaded && definition != null && (!definition.requiresFtp || ftp.ftp != null)
    if (confirm && definition != null) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.workout_start)) },
        text = { Text(stringResource(R.string.workout_auto_warning)) },
        confirmButton = { TextButton(enabled = allowed, onClick = {
            confirm = false; view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); definition.id?.let(start)
        }) { Text(stringResource(R.string.workout_start)) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.erg_cancel)) } })
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(definition?.id?.let(::workoutName) ?: R.string.workout_library),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { if (selected != null) selected = null else close() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (definition == null) {
                item {
                    Text(
                        stringResource(R.string.workout_library_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                BuiltInWorkouts.all.forEach { workout ->
                    val wid = workout.id ?: return@forEach
                    item {
                        RideLabCard(Modifier.fillMaxWidth(), onClick = { selected = wid }) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(stringResource(workoutName(wid)),
                                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(stringResource(workoutPurpose(wid)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Rounded.Schedule, contentDescription = null,
                                            modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            if (workout.rampTest) stringResource(R.string.workout_ramp_duration)
                                            else stringResource(R.string.workout_duration, workout.steps.sumOf { it.durationSeconds } / 60),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                            }
                            Spacer(Modifier.height(10.dp))
                            WorkoutProfileBar(workout, Modifier.fillMaxWidth().height(28.dp))
                        }
                    }
                }
            } else {
                item {
                    RideLabCard(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            WorkoutProfileBar(definition, Modifier.fillMaxWidth().height(42.dp))
                            workoutDisplayPurpose(definition)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null,
                                    modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    if (definition.rampTest) stringResource(R.string.workout_ramp_duration)
                                    else stringResource(R.string.workout_duration, definition.steps.sumOf { it.durationSeconds } / 60),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (definition.requiresFtp) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                DetailMetricRow(stringResource(R.string.workout_reference_ftp), ftp.ftp?.let {
                                    stringResource(R.string.power_value, it)
                                } ?: stringResource(R.string.history_no_data))
                                Text(stringResource(R.string.workout_snapshot_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (profile != null && control.capabilities.automaticErg) {
                                Text(stringResource(R.string.workout_clamp_note, profile.minErgWatts, profile.maxErgWatts),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!control.capabilities.automaticErg) TrainerControlSummary(control)
                            if (definition.rampTest) {
                                Text(stringResource(if (definition.fixedRamp != null)
                                    R.string.workout_initial_ftp_protocol else R.string.workout_ramp_protocol),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (definition.requiresFtp && ftp.ftp == null) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.workout_ftp_required),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f))
                                TextButton(onClick = settings) { Text(stringResource(R.string.ftp_settings)) }
                            }
                        }
                        if (!trainerReady) {
                            Text(stringResource(R.string.workout_trainer_required),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            enabled = allowed,
                            onClick = { confirm = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.workout_start), fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                definition.steps.forEachIndexed { index, step ->
                    item {
                        RideLabCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(stringResource(R.string.workout_preview_step, index + 1, stringResource(stepName(step.type))),
                                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    workoutStepTargetPercent(step)?.let {
                                        Text(it, style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                DetailMetricRow(workoutTime(step.durationSeconds * 1000L),
                                    workoutStepPowerSummary(step, definition.requiresFtp, ftp.ftp, profile))
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ProfileBlock(val weight: Float, val startIntensity: Float, val endIntensity: Float)

/**
 * Intensity profile silhouette bar for both built-in and imported `.zwo` workouts.
 * Supports trapezoid slopes for Ramp/Warmup/Cooldown steps and optional live progress cursor.
 */
@Composable
internal fun WorkoutProfileBar(
    definition: WorkoutDefinition,
    modifier: Modifier = Modifier,
    activeStepIndex: Int? = null,
    activeStepFraction: Float = 0f
) {
    val blocks = remember(definition) {
        val base = definition.steps.map { step ->
            val (s, e) = when (val t = step.target) {
                is WorkoutTarget.FtpPercent -> t.fraction to t.fraction
                is WorkoutTarget.Ramp -> t.startFraction to t.endFraction
                is WorkoutTarget.AbsolutePower -> {
                    val v = (t.watts / 220.0).coerceIn(0.35, 1.15)
                    v to v
                }
                WorkoutTarget.FreeRide -> 0.55 to 0.55
            }
            ProfileBlock(step.durationSeconds.toFloat(), s.toFloat(), e.toFloat())
        }.toMutableList()
        if (definition.rampTest) {
            listOf(0.75f, 0.90f, 1.05f, 1.20f, 1.35f).forEach { level ->
                base.add(ProfileBlock(90f, level, level))
            }
        }
        base
    }
    val totalWeight = remember(blocks) { blocks.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f) }
    val maxIntensity = remember(blocks) {
        maxOf(1.1f, blocks.maxOfOrNull { maxOf(it.startIntensity, it.endIntensity) } ?: 1.1f)
    }
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val cursorColor = MaterialTheme.colorScheme.onSurface
    Canvas(modifier) {
        val gap = if (blocks.size > 40) 0.5.dp.toPx() else 2.dp.toPx()
        val usableWidth = (size.width - gap * (blocks.size - 1).coerceAtLeast(0)).coerceAtLeast(1f)
        val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        var x = 0f
        var cursorX: Float? = null
        blocks.forEachIndexed { idx, block ->
            val w = (block.weight / totalWeight * usableWidth).coerceAtLeast(1.5.dp.toPx())
            val hStart = ((block.startIntensity / maxIntensity).coerceIn(0.2f, 1f) * size.height)
            val hEnd = ((block.endIntensity / maxIntensity).coerceIn(0.2f, 1f) * size.height)
            val avg = (block.startIntensity + block.endIntensity) / 2f
            val zoneIdx = when {
                avg < 0.55f -> 0
                avg < 0.75f -> 1
                avg < 0.90f -> 2
                avg < 1.05f -> 3
                avg < 1.20f -> 4
                else -> 5
            }
            val barColor = RideColors.powerZones.getOrElse(zoneIdx) { RideColors.accent }
            val alpha = when {
                activeStepIndex == null -> 0.85f
                idx < activeStepIndex -> 0.95f
                idx == activeStepIndex -> 1.0f
                else -> 0.35f
            }
            drawRoundRect(trackColor, Offset(x, 0f), Size(w, size.height), radius)
            if (kotlin.math.abs(hStart - hEnd) < 1f) {
                drawRoundRect(barColor.copy(alpha = alpha), Offset(x, size.height - hStart), Size(w, hStart), radius)
            } else {
                val path = Path().apply {
                    moveTo(x, size.height)
                    lineTo(x, size.height - hStart)
                    lineTo(x + w, size.height - hEnd)
                    lineTo(x + w, size.height)
                    close()
                }
                drawPath(path, barColor.copy(alpha = alpha))
            }
            if (activeStepIndex == idx) {
                cursorX = x + w * activeStepFraction.coerceIn(0f, 1f)
            }
            x += w + gap
        }
        cursorX?.let { cx ->
            drawLine(cursorColor, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2.dp.toPx())
        }
    }
}

@Composable
internal fun WorkoutProgress(state: WorkoutState, settings: () -> Unit) {
    val definition = state.definition ?: return
    val isActive = state.phase == WorkoutPhase.ACTIVE
    val step = state.step
    val stepTotalMs = ((step?.durationSeconds ?: 1) * 1000L).coerceAtLeast(1L)
    val stepProgress = (1f - state.remainingMs.toFloat() / stepTotalMs).coerceIn(0f, 1f)

    RideLabCard(Modifier.fillMaxWidth(), accentGlow = if (isActive) MaterialTheme.colorScheme.primary else null) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(workoutDisplayName(definition), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                StatusPill(stringResource(when (state.phase) {
                    WorkoutPhase.IDLE -> R.string.workout_idle
                    WorkoutPhase.PREPARING -> R.string.workout_preparing
                    WorkoutPhase.ACTIVE -> R.string.workout_active
                    WorkoutPhase.PAUSED -> R.string.workout_paused
                    WorkoutPhase.COMPLETED -> R.string.workout_completed
                    WorkoutPhase.CANCELLED -> R.string.workout_cancelled
                    WorkoutPhase.ERROR -> R.string.workout_error
                }), active = isActive, pulse = isActive)
            }

            // Mini course silhouette showing overall progress cursor
            WorkoutProfileBar(
                definition = definition,
                modifier = Modifier.fillMaxWidth().height(26.dp),
                activeStepIndex = if (state.phase in setOf(WorkoutPhase.ACTIVE, WorkoutPhase.PAUSED)) state.stepIndex else null,
                activeStepFraction = stepProgress
            )

            // Timed <textevent> coach cue banner
            val activeCue = state.activeCue
            AnimatedVisibility(visible = activeCue != null, enter = fadeIn(), exit = fadeOut()) {
                activeCue?.let { cue ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null,
                                modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(
                                cue.message,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            step?.let { current ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(stepName(current.type)), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    Text(if (definition.rampTest) stringResource(R.string.workout_ramp_index, state.stepIndex + 1)
                        else stringResource(R.string.workout_index, state.stepIndex + 1, definition.steps.size),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ShareBar(stepProgress, MaterialTheme.colorScheme.primary)
                DetailMetricRow(stringResource(R.string.workout_target), state.targetWatts?.let {
                    stringResource(R.string.power_value, it)
                } ?: if (current.target is WorkoutTarget.FreeRide) stringResource(R.string.workout_free_ride)
                    else stringResource(R.string.history_no_data))
                state.targetCadence?.let { rpm ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp),
                                tint = RideColors.cadence)
                            Text(stringResource(R.string.workout_target_cadence), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            shape = CircleShape,
                            color = RideColors.cadence.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, RideColors.cadence.copy(alpha = 0.3f))
                        ) {
                            Text(
                                stringResource(R.string.cadence_value, rpm),
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = RideColors.cadence,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                DetailMetricRow(stringResource(R.string.workout_remaining), workoutTime(state.remainingMs))
                DetailMetricRow(stringResource(R.string.workout_elapsed), workoutTime(state.elapsedMs))
                state.nextStep?.let { next ->
                    Text(stringResource(R.string.workout_next, stringResource(stepName(next.type)),
                        state.nextWatts?.let { stringResource(R.string.power_value, it) } ?: stringResource(R.string.history_no_data),
                        workoutTime(next.durationSeconds * 1000L)), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            state.issue?.let { issue ->
                Text(stringResource(when (issue) {
                    WorkoutIssue.FTP_REQUIRED -> R.string.workout_ftp_required
                    WorkoutIssue.TRAINER_UNAVAILABLE -> R.string.workout_disconnected
                    WorkoutIssue.CONTROL_FAILED -> R.string.workout_control_failed
                    WorkoutIssue.RESULT_FAILED -> R.string.workout_result_failed
                    WorkoutIssue.RIDE_FAILED -> R.string.workout_ride_failed
                }), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (issue == WorkoutIssue.FTP_REQUIRED) TextButton(onClick = settings) { Text(stringResource(R.string.ftp_settings)) }
            }
            if (state.phase in setOf(WorkoutPhase.ACTIVE, WorkoutPhase.PAUSED)) {
                Text(stringResource(R.string.workout_pause_note), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Fixed Ride-screen footer: always reachable while scrolling live metrics. */
@Composable
internal fun WorkoutActions(state: WorkoutState, canSend: Boolean,
    pause: () -> Unit, resume: () -> Unit, skip: () -> Unit, end: () -> Unit) {
    var confirmEnd by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current
    val endLabel = if (state.definition?.rampTest == true) R.string.workout_end_test else R.string.workout_end
    if (confirmEnd) AlertDialog(onDismissRequest = { confirmEnd = false }, title = { Text(stringResource(endLabel)) },
        text = { Text(stringResource(R.string.workout_end_note)) },
        confirmButton = { TextButton(onClick = { confirmEnd = false; view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); end() }) {
            Text(stringResource(endLabel))
        } }, dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text(stringResource(R.string.erg_cancel)) } })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = state.phase == WorkoutPhase.ACTIVE || canSend, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        if (state.phase == WorkoutPhase.PAUSED) resume() else pause()
                    }) { Text(stringResource(if (state.phase == WorkoutPhase.PAUSED) R.string.workout_resume else R.string.workout_pause)) }
                OutlinedButton(enabled = canSend && state.phase == WorkoutPhase.ACTIVE,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp), onClick = { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); skip() }) {
                    Text(stringResource(R.string.workout_skip))
                }
            }
            OutlinedButton(onClick = { confirmEnd = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(endLabel)) }
    }
}

@Composable
internal fun RampResultPanel(result: RampTestResult, ftp: FtpState, accept: () -> Unit, keep: () -> Unit) {
    var confirm by rememberSaveable(result.sessionId) { mutableStateOf(false) }
    val view = LocalView.current
    val noData = stringResource(R.string.history_no_data)
    val editable = result.phase in setOf(RampReviewPhase.READY, RampReviewPhase.FAILED)
    if (confirm && result.estimatedFtp != null) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.workout_use_estimate, result.estimatedFtp)) },
        text = { Text(stringResource(R.string.workout_replace_ftp)) },
        confirmButton = { TextButton(enabled = editable, onClick = { confirm = false; view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); accept() }) {
            Text(stringResource(R.string.erg_confirm))
        } }, dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.erg_cancel)) } })
    RideLabCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.workout_result_title), style = MaterialTheme.typography.titleLarge)
        DetailMetricRow(stringResource(R.string.workout_best60), result.best60Watts?.let { stringResource(R.string.history_watts, it) } ?: noData)
        DetailMetricRow(stringResource(R.string.workout_estimated_ftp), result.estimatedFtp?.let { stringResource(R.string.power_value, it) } ?: noData)
        DetailMetricRow(stringResource(R.string.workout_current_ftp), ftp.ftp?.let { stringResource(R.string.power_value, it) } ?: noData)
        DetailMetricRow(stringResource(R.string.workout_difference), if (result.estimatedFtp != null && ftp.ftp != null)
            stringResource(R.string.workout_difference_value, result.estimatedFtp - ftp.ftp) else noData)
        Text(stringResource(R.string.workout_result_note), style = MaterialTheme.typography.bodySmall)
        if (result.best60Watts == null) Text(stringResource(R.string.workout_insufficient))
        else if (!result.canAccept) Text(stringResource(R.string.workout_result_bounds))
        Text(stringResource(when (result.phase) {
            RampReviewPhase.READY -> R.string.workout_result_review
            RampReviewPhase.APPLYING -> R.string.workout_result_saving
            RampReviewPhase.ACCEPTED -> R.string.workout_result_saved
            RampReviewPhase.KEPT -> R.string.workout_result_kept
            RampReviewPhase.FAILED -> R.string.ftp_error
        }))
        if (editable) {
            if (result.estimatedFtp != null) Button(enabled = result.canAccept && ftp.loaded,
                onClick = { confirm = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.workout_use_estimate, result.estimatedFtp))
            }
            OutlinedButton(onClick = { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); keep() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.workout_keep_ftp))
            }
        }
    }
}
