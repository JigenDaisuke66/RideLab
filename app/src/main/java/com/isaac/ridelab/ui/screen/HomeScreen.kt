package com.isaac.ridelab.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import com.isaac.ridelab.ui.theme.MetricValueText
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import com.isaac.ridelab.ui.theme.RideColors
import com.isaac.ridelab.ui.theme.StatusPill
import com.isaac.ridelab.ui.theme.RideLabCard
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.isaac.ridelab.R
import com.isaac.ridelab.data.model.*
import com.isaac.ridelab.service.*
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    trainer: GattDeviceState,
    hr: HeartRateState,
    ftp: FtpState,
    history: HistoryState,
    ride: RideState,
    ready: Boolean,
    selectTrainer: () -> Unit,
    selectHr: () -> Unit,
    disconnectTrainer: () -> Unit,
    disconnectHr: () -> Unit,
    start: () -> Unit,
    openRide: () -> Unit,
    openHistory: () -> Unit,
    modifier: Modifier = Modifier,
    openWorkouts: () -> Unit = {},
    openSettings: () -> Unit = {}
) {
    val latest = history.rides.firstOrNull {
        it.session.status == StoredRideStatus.COMPLETED
    }

    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale) }
    val view = LocalView.current

    val trainerConnected = trainer.connection.readyForRide()
    val hrConnected = hr.connection.readyForRide()

    val startEnabled =
        ready &&
                (ride.ongoing || trainerConnected) &&
                ride.phase !in setOf(
            RidePhase.STARTING,
            RidePhase.STOPPING
        )


    Scaffold(modifier = modifier.fillMaxSize(), containerColor = MaterialTheme.colorScheme.background,
        topBar = { TopAppBar(title = { Column {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.home_prepare_hint), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)) }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                RideLabCard(
                    Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    accentGlow = if (trainerConnected) MaterialTheme.colorScheme.primary else null
                ) {
                    CompactDeviceRow(
                        title = stringResource(R.string.role_trainer),
                        deviceName = trainer.device?.name,
                        connected = trainerConnected,
                        icon = Icons.AutoMirrored.Rounded.DirectionsBike,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onSelect = selectTrainer,
                        onDisconnect = disconnectTrainer
                    )
                    HorizontalDivider(
                        Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = .08f)
                    )
                    CompactDeviceRow(
                        title = stringResource(R.string.ui_heart_rate),
                        deviceName = hr.device?.name,
                        connected = hrConnected,
                        icon = Icons.Rounded.FavoriteBorder,
                        accentColor = RideColors.heartRate,
                        onSelect = selectHr,
                        onDisconnect = disconnectHr
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        if (ride.ongoing) openRide() else start()
                    }, enabled = startEnabled, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(when (ride.phase) {
                            RidePhase.ACTIVE, RidePhase.PAUSED -> R.string.ui_return_ride
                            RidePhase.STARTING -> R.string.ride_starting
                            RidePhase.STOPPING -> R.string.ride_stopping
                            else -> R.string.ride_start
                        }), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                    }
                    if (!trainerConnected) Text(stringResource(R.string.ui_trainer_needed),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp))
                    if (!ready) Text(stringResource(R.string.ride_service_waiting),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp))
                }
            }
            item {
                RideLabCard(Modifier.fillMaxWidth(), onClick = openWorkouts) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Event, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                        }
                        Text(stringResource(R.string.workout_library), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCard(
                        label = stringResource(R.string.ftp_label),
                        value = ftp.ftp?.let { stringResource(R.string.power_value, it) } ?: stringResource(R.string.history_no_data),
                        icon = Icons.Rounded.Bolt,
                        modifier = Modifier.weight(1f),
                        onClick = openSettings
                    )
                    MetricCard(
                        label = stringResource(R.string.body_weight),
                        value = ftp.weightKg?.let { stringResource(R.string.weight_value, it) } ?: stringResource(R.string.history_no_data),
                        icon = Icons.Rounded.FitnessCenter,
                        modifier = Modifier.weight(1f),
                        onClick = openSettings
                    )
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ui_recent_ride), Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = openHistory) { Text(stringResource(R.string.history_title)) }
                }
            }
            item {
                when {
                    history.loading -> Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.history_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    history.failed -> Text(stringResource(R.string.history_failed),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    latest != null -> RideLabCard(Modifier.fillMaxWidth(), onClick = openHistory) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(formatter.format(Date(latest.session.startTimeEpochMillis)),
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(stringResource(R.string.ui_recent_summary, latest.session.durationMillis / 60000,
                                    latest.averagePower?.let { stringResource(R.string.history_watts, it) }
                                        ?: stringResource(R.string.history_no_data)),
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                    else -> RideLabCard(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.ui_history_empty_hint), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactDeviceRow(
    title: String,
    deviceName: String?,
    connected: Boolean,
    icon: ImageVector,
    accentColor: Color,
    onSelect: () -> Unit,
    onDisconnect: () -> Unit
) {
    val view = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); onSelect() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (connected) accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (connected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                StatusPill(
                    stringResource(if (connected) R.string.ui_connected else R.string.ui_disconnected),
                    active = connected,
                    activeColor = accentColor
                )
            }
            Text(
                text = deviceName ?: stringResource(R.string.ui_no_device),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (connected) {
            IconButton(onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onDisconnect()
            }) {
                Icon(
                    Icons.Rounded.LinkOff,
                    contentDescription = stringResource(R.string.ui_disconnect),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        } else {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}


@Composable
private fun MetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = if (onClick == null) modifier else modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary)
                Text(label, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                if (onClick != null) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
                        modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                }
            }
            MetricValueText(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}
