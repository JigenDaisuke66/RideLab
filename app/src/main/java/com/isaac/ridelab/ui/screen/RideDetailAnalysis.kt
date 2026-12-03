package com.isaac.ridelab.ui.screen

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.isaac.ridelab.R
import com.isaac.ridelab.analytics.EnergyFood
import com.isaac.ridelab.analytics.RideInsights
import com.isaac.ridelab.analytics.SensorCoverage
import com.isaac.ridelab.data.model.RideHistoryEntry
import com.isaac.ridelab.ui.chart.ChartTrack
import com.isaac.ridelab.ui.chart.MultiSeriesRideChart
import com.isaac.ridelab.ui.theme.*

internal enum class DetailSensor { POWER, CADENCE, HEART_RATE }

/** Shared card heading for ride-detail panels: accent bar + optional info icon. */
@Composable
internal fun DetailCardTitle(
    text: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    infoNote: String? = null
) {
    var showInfo by remember { mutableStateOf(false) }
    if (showInfo && infoNote != null) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
            title = { Text(text, fontWeight = FontWeight.SemiBold) },
            text = { Text(infoNote, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.erg_confirm)) } }
        )
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(width = 4.dp, height = 16.dp).clip(CircleShape).background(accent))
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (infoNote != null) {
            IconButton(onClick = { showInfo = true }, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.ui_help),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Rounded share bar used by zone/cadence distributions. */
@Composable
internal fun ShareBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = .06f))) {
        val value = fraction.coerceIn(0f, 1f)
        if (value > 0f) Box(Modifier.fillMaxWidth(value).fillMaxHeight().clip(CircleShape).background(color))
    }
}

/** Stacked multi-segment distribution bar for quick visual scanning. */
@Composable
internal fun StackedDistributionBar(segments: List<Pair<Float, Color>>, modifier: Modifier = Modifier) {
    val active = segments.filter { it.first > 0.005f }
    if (active.isEmpty()) return
    Row(
        modifier.fillMaxWidth().height(12.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        active.forEach { (weight, color) ->
            Box(Modifier.weight(weight).fillMaxHeight().background(color))
        }
    }
}

@Composable
internal fun DetailDivider(modifier: Modifier = Modifier.padding(vertical = 8.dp)) {
    HorizontalDivider(modifier, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))
}

@Composable
internal fun DetailNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun CompactMetricBox(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.16f))
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            MetricValueText(value, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Compact 3-column food equivalent strip embedded directly inside the hero summary card. */
@Composable
internal fun DetailFoodStrip(insights: RideInsights?) {
    val estimate = insights?.energyEstimate ?: return
    var showInfo by remember { mutableStateOf(false) }
    if (showInfo) {
        val infoText = buildString {
            append(stringResource(R.string.energy_range, estimate.lowerKcal, estimate.upperKcal))
            append("\n\n")
            estimate.foodEquivalents.forEach { eq ->
                val foodLabel = when (eq.food) {
                    EnergyFood.BANANA -> R.string.energy_banana
                    EnergyFood.BOILED_EGG -> R.string.energy_egg
                    EnergyFood.COOKED_RICE_CUP -> R.string.energy_rice
                }
                append(stringResource(foodLabel)).append(" · ")
                append(stringResource(R.string.energy_food_reference, eq.food.kcalPerPortion)).append("\n")
            }
            append("\n").append(stringResource(R.string.energy_food_note))
            append("\n\n").append(stringResource(R.string.energy_method))
        }
        AlertDialog(
            onDismissRequest = { showInfo = false },
            icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
            title = { Text(stringResource(R.string.energy_title), fontWeight = FontWeight.SemiBold) },
            text = { Text(infoText, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.erg_confirm)) } }
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(R.string.energy_food_title),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = { showInfo = true }, modifier = Modifier.size(26.dp)) {
                Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.ui_help),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            estimate.foodEquivalents.forEach { equivalent ->
                val (label, value, emoji) = when (equivalent.food) {
                    EnergyFood.BANANA -> Triple(R.string.energy_banana, R.string.energy_banana_count, "🍌")
                    EnergyFood.BOILED_EGG -> Triple(R.string.energy_egg, R.string.energy_egg_count, "🥚")
                    EnergyFood.COOKED_RICE_CUP -> Triple(R.string.energy_rice, R.string.energy_rice_count, "🍚")
                }
                Surface(
                    Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                ) {
                    Row(
                        Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                    ) {
                        Text(emoji, style = MaterialTheme.typography.bodyLarge)
                        Column {
                            Text(
                                stringResource(value, equivalent.portions),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                stringResource(label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Multi-channel interactive telemetry workbench:
 * toggle any combination of Power / Heart Rate / Cadence on one shared time axis with
 * unified scrubbing HUD, followed by an aligned 3-column sensor matrix and expandable details.
 */
@Composable
internal fun DetailTelemetryPanel(entry: RideHistoryEntry, state: ChartState) {
    val hasHrData = state.data?.heartRate?.segments?.any { it.isNotEmpty() } == true
    var showPower by rememberSaveable(entry.session.id) { mutableStateOf(true) }
    var showHr by rememberSaveable(entry.session.id) { mutableStateOf(hasHrData) }
    var showCadence by rememberSaveable(entry.session.id) { mutableStateOf(false) }
    var showMore by rememberSaveable(entry.session.id) { mutableStateOf(false) }

    val noData = stringResource(R.string.history_no_data)
    val insights = state.insights
    val powerColor = MaterialTheme.colorScheme.primary
    val hrColor = RideColors.heartRate
    val cadenceColor = RideColors.cadence

    val activeCount = listOf(showPower, showHr, showCadence).count { it }
    fun toggle(current: Boolean, set: (Boolean) -> Unit) {
        if (!current || activeCount > 1) set(!current)
    }

    val powerNotes = buildString {
        append(stringResource(if (state.analytics?.ftp == null) R.string.analytics_ftp_needed else R.string.analytics_ftp_saved))
        append("\n\n")
        append(stringResource(R.string.detail_work_note))
    }

    val activeGlow = when {
        showPower -> powerColor
        showHr -> hrColor
        else -> cadenceColor
    }

    RideLabCard(Modifier.fillMaxWidth().animateContentSize(), accentGlow = activeGlow) {
        DetailCardTitle(
            text = stringResource(R.string.ride_live_charts),
            accent = activeGlow,
            infoNote = powerNotes
        )
        Spacer(Modifier.height(10.dp))

        // Multi-select overlay channel toggles
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OverlayChannelChip(
                label = stringResource(R.string.ui_power),
                icon = Icons.Rounded.Bolt,
                color = powerColor,
                selected = showPower,
                onClick = { toggle(showPower) { showPower = it } },
                modifier = Modifier.weight(1f)
            )
            OverlayChannelChip(
                label = stringResource(R.string.ui_heart_rate),
                icon = Icons.Rounded.Favorite,
                color = hrColor,
                selected = showHr,
                onClick = { toggle(showHr) { showHr = it } },
                modifier = Modifier.weight(1f)
            )
            OverlayChannelChip(
                label = stringResource(R.string.cadence),
                icon = Icons.Rounded.Speed,
                color = cadenceColor,
                selected = showCadence,
                onClick = { toggle(showCadence) { showCadence = it } },
                modifier = Modifier.weight(1f)
            )
        }

        state.data?.let { data ->
            Spacer(Modifier.height(10.dp))
            val ftpValue = state.analytics?.ftp?.toDouble()
            val ftpLabel = ftpValue?.let { "FTP " + stringResource(R.string.power_value, it.toInt()) }
            val tracks = buildList {
                if (showPower) add(
                    ChartTrack(
                        id = "power",
                        series = data.power,
                        unitFormat = R.string.history_watts,
                        color = powerColor,
                        averageValue = entry.averagePower,
                        referenceValue = ftpValue,
                        referenceLabel = ftpLabel,
                        filled = true
                    )
                )
                if (showHr) add(
                    ChartTrack(
                        id = "hr",
                        series = data.heartRate,
                        unitFormat = R.string.history_bpm,
                        color = hrColor,
                        averageValue = entry.averageHeartRate,
                        filled = !showPower
                    )
                )
                if (showCadence) add(
                    ChartTrack(
                        id = "cadence",
                        series = data.cadence,
                        unitFormat = R.string.history_rpm,
                        color = cadenceColor,
                        averageValue = entry.averageCadence,
                        filled = !showPower && !showHr
                    )
                )
            }
            MultiSeriesRideChart(
                tracks = tracks,
                endMillis = maxOf(entry.session.durationMillis, data.endMillis)
            )
        }

        Spacer(Modifier.height(14.dp))
        // Aligned 3-column sensor matrix (Avg / Max / Coverage) — zero duplication with hero card
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SensorMatrixColumn(
                title = stringResource(R.string.ui_power),
                icon = Icons.Rounded.Bolt,
                accent = powerColor,
                avg = entry.averagePower?.let { stringResource(R.string.history_watts, it) } ?: noData,
                max = entry.maximumPower?.let { stringResource(R.string.history_watts, it.toDouble()) } ?: noData,
                coverage = coverage(insights?.powerCoverage),
                highlighted = showPower,
                modifier = Modifier.weight(1f)
            )
            SensorMatrixColumn(
                title = stringResource(R.string.ui_heart_rate),
                icon = Icons.Rounded.Favorite,
                accent = hrColor,
                avg = entry.averageHeartRate?.let { stringResource(R.string.history_bpm, it) } ?: noData,
                max = entry.maximumHeartRate?.let { stringResource(R.string.history_bpm, it.toDouble()) } ?: noData,
                coverage = coverage(insights?.heartRateCoverage),
                highlighted = showHr,
                modifier = Modifier.weight(1f)
            )
            SensorMatrixColumn(
                title = stringResource(R.string.cadence),
                icon = Icons.Rounded.Speed,
                accent = cadenceColor,
                avg = entry.averageCadence?.let { stringResource(R.string.history_rpm, it) } ?: noData,
                max = entry.maximumCadence?.let { stringResource(R.string.history_rpm, it) } ?: noData,
                coverage = coverage(insights?.cadenceCoverage),
                highlighted = showCadence,
                modifier = Modifier.weight(1f)
            )
        }

        // Secondary power & pedaling details collapsible
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { showMore = !showMore }
                .padding(vertical = 6.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val wkgSummary = insights?.averageWattsPerKg?.let { stringResource(R.string.watts_per_kg, it) } ?: noData
            val workSummary = insights?.workKilojoules?.let { stringResource(R.string.detail_kj, it) } ?: noData
            Text(
                "$wkgSummary · $workSummary",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                if (showMore) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        if (showMore) {
            DetailDivider(Modifier.padding(vertical = 4.dp))
            DetailMetricRow(stringResource(R.string.detail_average_wkg),
                insights?.averageWattsPerKg?.let { stringResource(R.string.watts_per_kg, it) } ?: noData)
            DetailMetricRow(stringResource(R.string.detail_work),
                insights?.workKilojoules?.let { stringResource(R.string.detail_kj, it) } ?: noData)
            DetailMetricRow(stringResource(R.string.detail_best_20m),
                state.powerAnalysis?.efforts?.find { it.seconds == 1200 }?.watts?.let { stringResource(R.string.history_watts, it) } ?: noData)
            DetailMetricRow(stringResource(R.string.ftp_label),
                state.analytics?.ftp?.let { stringResource(R.string.power_value, it) } ?: noData)
            DetailMetricRow(stringResource(R.string.detail_zero_power), detailDuration(insights?.zeroPowerMillis))
            DetailMetricRow(stringResource(R.string.detail_pedaling), detailDuration(insights?.pedalingMillis))
            val anyPartial = listOf(insights?.powerCoverage, insights?.heartRateCoverage, insights?.cadenceCoverage)
                .any { it?.percent?.let { p -> p < 99 } == true }
            if (anyPartial) {
                Spacer(Modifier.height(4.dp))
                DetailNote(stringResource(R.string.detail_partial))
            }
        }
    }
}

@Composable
private fun OverlayChannelChip(
    label: String,
    icon: ImageVector,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp),
                tint = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant)
        },
        label = {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = color.copy(alpha = 0.16f),
            selectedLabelColor = color
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            selectedBorderColor = color.copy(alpha = 0.45f),
            selectedBorderWidth = 1.dp
        )
    )
}

@Composable
private fun SensorMatrixColumn(
    title: String,
    icon: ImageVector,
    accent: Color,
    avg: String,
    max: String,
    coverage: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (highlighted) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
        )
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = accent)
                Text(title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column {
                Text(stringResource(R.string.detail_average), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(avg, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column {
                Text(stringResource(R.string.detail_maximum), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(max, style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(coverage, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontFamily = FontFamily.Monospace, color = accent.copy(alpha = 0.85f), maxLines = 1)
        }
    }
}

@Composable
internal fun DetailMetricRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.End)
    }
}

@Composable
internal fun detailDuration(millis: Long?): String {
    if (millis == null) return stringResource(R.string.history_no_data)
    val seconds = millis / 1000
    return stringResource(R.string.ride_elapsed, seconds / 3600, seconds / 60 % 60, seconds % 60)
}

@Composable
private fun coverage(coverage: SensorCoverage?): String = coverage?.percent?.let {
    stringResource(R.string.detail_percent, it)
} ?: stringResource(R.string.history_no_data)

@Composable
internal fun DetailRecordingInfo(entry: RideHistoryEntry, insights: RideInsights?) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    RideLabCard(Modifier.fillMaxWidth().animateContentSize(), contentPadding = PaddingValues(16.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(width = 4.dp, height = 16.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)))
            Text(stringResource(R.string.detail_recording), Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(entry.sampleCount.toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            DetailDivider(Modifier.padding(vertical = 4.dp))
            DetailMetricRow(stringResource(R.string.history_samples), entry.sampleCount.toString())
            DetailMetricRow(stringResource(R.string.detail_first_sample), detailDuration(entry.firstElapsedMillis))
            DetailMetricRow(stringResource(R.string.detail_last_sample), detailDuration(entry.lastElapsedMillis))
            DetailMetricRow(stringResource(R.string.detail_distance), insights?.recordedDistanceKm?.let {
                stringResource(R.string.detail_km, it)
            } ?: stringResource(R.string.history_no_data))
            DetailMetricRow(stringResource(R.string.detail_speed_coverage), coverage(insights?.speedCoverage))
            Spacer(Modifier.height(4.dp))
            DetailNote(stringResource(R.string.detail_coverage_note))
        }
    }
}
