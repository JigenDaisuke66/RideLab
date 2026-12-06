package com.isaac.ridelab.ui.workout

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.isaac.ridelab.R
import com.isaac.ridelab.ble.control.TrainerControlState
import com.isaac.ridelab.ui.screen.DetailMetricRow
import com.isaac.ridelab.ui.screen.FtpState
import com.isaac.ridelab.ui.screen.TrainerControlSummary
import com.isaac.ridelab.ui.screen.WorkoutProfileBar
import com.isaac.ridelab.ui.screen.stepName
import com.isaac.ridelab.ui.screen.workoutDisplayName
import com.isaac.ridelab.ui.screen.workoutDisplayPurpose
import com.isaac.ridelab.ui.screen.workoutStepPowerSummary
import com.isaac.ridelab.ui.screen.workoutStepTargetPercent
import com.isaac.ridelab.ui.screen.workoutTime
import com.isaac.ridelab.ui.theme.RideColors
import com.isaac.ridelab.ui.theme.RideLabCard
import com.isaac.ridelab.workout.*

private enum class WorkoutFilter { ALL, BUILT_IN, IMPORTED }

@Composable
internal fun WorkoutLibraryRoute(
    model: WorkoutLibraryViewModel,
    ftp: FtpState,
    trainerReady: Boolean,
    control: TrainerControlState,
    close: () -> Unit,
    settings: () -> Unit,
    startByKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val workouts by model.workouts.collectAsState()
    val busy by model.busy.collectAsState()
    val notice by model.notice.collectAsState()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.importZwo(uri)
    }

    WorkoutCatalogScreen(
        workouts = workouts,
        ftp = ftp,
        trainerReady = trainerReady,
        control = control,
        busy = busy,
        notice = notice,
        onDismissNotice = model::dismissNotice,
        onImportZwo = {
            try {
                picker.launch(arrayOf("*/*"))
            } catch (_: Exception) {
                // Handled gracefully if no file picker exists on device
            }
        },
        onDeleteImported = model::deleteImported,
        close = close,
        settings = settings,
        startByKey = startByKey,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkoutCatalogScreen(
    workouts: List<WorkoutDefinition>,
    ftp: FtpState,
    trainerReady: Boolean,
    control: TrainerControlState,
    busy: Boolean,
    notice: WorkoutLibraryNotice?,
    onDismissNotice: () -> Unit,
    onImportZwo: () -> Unit,
    onDeleteImported: (String, (Boolean) -> Unit) -> Unit,
    close: () -> Unit,
    settings: () -> Unit,
    startByKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = control.capabilities.powerRange
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableStateOf(WorkoutFilter.ALL) }
    var confirmStart by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current

    val definition = remember(workouts, selectedKey) { workouts.firstOrNull { it.key == selectedKey } }
    LaunchedEffect(workouts, selectedKey) {
        if (selectedKey != null && definition == null) selectedKey = null
    }

    BackHandler { if (selectedKey != null) selectedKey = null else close() }

    val allowed = trainerReady && control.capabilities.automaticErg && ftp.loaded &&
        definition != null && (!definition.requiresFtp || ftp.ftp != null)

    if (confirmStart && definition != null) {
        AlertDialog(
            onDismissRequest = { confirmStart = false },
            title = { Text(stringResource(R.string.workout_start)) },
            text = { Text(stringResource(R.string.workout_auto_warning)) },
            confirmButton = {
                TextButton(enabled = allowed, onClick = {
                    confirmStart = false
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    startByKey(definition.key)
                }) { Text(stringResource(R.string.workout_start)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmStart = false }) { Text(stringResource(R.string.erg_cancel)) }
            }
        )
    }

    if (confirmDelete && definition != null && definition.source == WorkoutSource.IMPORTED_ZWO) {
        val title = workoutDisplayName(definition)
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.workout_delete)) },
            text = { Text(stringResource(R.string.workout_delete_confirm, title)) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    confirmDelete = false
                    onDeleteImported(definition.key) { deleted ->
                        if (deleted) selectedKey = null
                    }
                }) { Text(stringResource(R.string.workout_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.erg_cancel)) }
            }
        )
    }

    notice?.let { activeNotice ->
        AlertDialog(
            onDismissRequest = onDismissNotice,
            title = { Text(stringResource(R.string.workout_import_zwo), fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    when (activeNotice) {
                        is WorkoutLibraryNotice.Imported -> stringResource(R.string.workout_import_success, activeNotice.name)
                        is WorkoutLibraryNotice.Failed -> stringResource(
                            when (activeNotice.error) {
                                ZwoParseError.INVALID_XML -> R.string.workout_import_failed_xml
                                ZwoParseError.UNSUPPORTED_SPORT -> R.string.workout_import_failed_sport
                                ZwoParseError.NO_VALID_STEPS -> R.string.workout_import_failed_empty
                                ZwoParseError.FILE_TOO_LARGE,
                                ZwoParseError.TOO_MANY_STEPS,
                                ZwoParseError.DURATION_OUT_OF_RANGE -> R.string.workout_import_failed_limits
                                ZwoParseError.INVALID_POWER -> R.string.workout_import_failed_power
                                null -> R.string.workout_import_failed_io
                            }
                        )
                    }
                )
            },
            confirmButton = { TextButton(onClick = onDismissNotice) { Text(stringResource(R.string.erg_confirm)) } }
        )
    }

    val filtered = remember(workouts, filter) {
        when (filter) {
            WorkoutFilter.ALL -> workouts
            WorkoutFilter.BUILT_IN -> workouts.filter { it.source == WorkoutSource.BUILT_IN }
            WorkoutFilter.IMPORTED -> workouts.filter { it.source == WorkoutSource.IMPORTED_ZWO }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        definition?.let { workoutDisplayName(it) } ?: stringResource(R.string.workout_library),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { if (selectedKey != null) selectedKey = null else close() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (definition == null) {
                        FilledTonalButton(
                            onClick = onImportZwo,
                            enabled = !busy,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.padding(end = 8.dp).heightIn(min = 36.dp)
                        ) {
                            if (busy) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.workout_import_zwo), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    } else if (definition.source == WorkoutSource.IMPORTED_ZWO) {
                        IconButton(enabled = !busy, onClick = { confirmDelete = true }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.workout_delete),
                                tint = MaterialTheme.colorScheme.error)
                        }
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
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            WorkoutFilter.ALL to R.string.workout_filter_all,
                            WorkoutFilter.BUILT_IN to R.string.workout_filter_builtin,
                            WorkoutFilter.IMPORTED to R.string.workout_filter_imported
                        ).forEach { (option, labelRes) ->
                            FilterChip(
                                selected = filter == option,
                                onClick = { filter = option },
                                label = { Text(stringResource(labelRes), style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
                item {
                    Text(
                        stringResource(R.string.workout_library_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (filtered.isEmpty()) {
                    item {
                        RideLabCard(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    stringResource(R.string.workout_imported_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FilledTonalButton(onClick = onImportZwo, enabled = !busy) {
                                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.workout_import_zwo))
                                }
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.key }) { workout ->
                        WorkoutCatalogCard(workout, ftp.ftp) { selectedKey = workout.key }
                    }
                }
            } else {
                item {
                    RideLabCard(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            WorkoutProfileBar(definition, Modifier.fillMaxWidth().height(48.dp))
                            workoutDisplayPurpose(definition)?.let { desc ->
                                Text(desc, style = MaterialTheme.typography.bodyMedium)
                            }
                            definition.author?.let { author ->
                                Text(
                                    stringResource(R.string.workout_author, author),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null,
                                        modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        if (definition.rampTest) stringResource(R.string.workout_ramp_duration)
                                        else stringResource(R.string.workout_duration, (definition.totalDurationSeconds + 59) / 60),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                definition.estimatedTss(ftp.ftp)?.let { tss ->
                                    Text(
                                        stringResource(R.string.workout_estimated_tss, tss),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val cueCount = definition.steps.sumOf { it.cues.size }
                                if (cueCount > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null,
                                            modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            stringResource(R.string.workout_cues_count, cueCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (definition.requiresFtp) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                DetailMetricRow(
                                    stringResource(R.string.workout_reference_ftp),
                                    ftp.ftp?.let { stringResource(R.string.power_value, it) } ?: stringResource(R.string.history_no_data)
                                )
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
                            onClick = { confirmStart = true },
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
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        stringResource(R.string.workout_preview_step, index + 1, stringResource(stepName(step.type))),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    workoutStepTargetPercent(step)?.let { pct ->
                                        Text(
                                            pct,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                DetailMetricRow(
                                    workoutTime(step.durationSeconds * 1000L),
                                    workoutStepPowerSummary(step, definition.requiresFtp, ftp.ftp, profile)
                                )
                                if (step.targetCadence != null || step.cues.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        step.targetCadence?.let { rpm ->
                                            Surface(
                                                shape = CircleShape,
                                                color = RideColors.cadence.copy(alpha = 0.14f),
                                                border = BorderStroke(1.dp, RideColors.cadence.copy(alpha = 0.28f))
                                            ) {
                                                Row(
                                                    Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Speed, contentDescription = null,
                                                        modifier = Modifier.size(13.dp), tint = RideColors.cadence)
                                                    Text(
                                                        stringResource(R.string.cadence_value, rpm),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = RideColors.cadence
                                                    )
                                                }
                                            }
                                        }
                                        if (step.cues.isNotEmpty()) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null,
                                                    modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(
                                                    stringResource(R.string.workout_cues_count, step.cues.size),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutCatalogCard(workout: WorkoutDefinition, ftp: Int?, onClick: () -> Unit) {
    RideLabCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        workoutDisplayName(workout),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (workout.source == WorkoutSource.IMPORTED_ZWO) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                        ) {
                            Text(
                                stringResource(R.string.workout_source_zwo),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                workoutDisplayPurpose(workout)?.let { desc ->
                    Text(
                        desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null,
                            modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            if (workout.rampTest) stringResource(R.string.workout_ramp_duration)
                            else stringResource(R.string.workout_duration, (workout.totalDurationSeconds + 59) / 60),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    workout.estimatedTss(ftp)?.let { tss ->
                        Text(
                            stringResource(R.string.workout_estimated_tss, tss),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
        Spacer(Modifier.height(10.dp))
        WorkoutProfileBar(workout, Modifier.fillMaxWidth().height(30.dp))
    }
}
