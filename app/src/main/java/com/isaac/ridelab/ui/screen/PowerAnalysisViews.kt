package com.isaac.ridelab.ui.screen

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.isaac.ridelab.R
import com.isaac.ridelab.analytics.*
import com.isaac.ridelab.ui.theme.RideColors
import com.isaac.ridelab.ui.theme.RideLabCard
import com.isaac.ridelab.ui.theme.StatusPill
import kotlin.math.roundToInt

private val durationLabels = listOf(R.string.effort_5s, R.string.effort_15s, R.string.effort_30s, R.string.effort_1m, R.string.effort_5m, R.string.effort_20m, R.string.effort_60m)
private val zoneLabels = listOf(R.string.zone_1, R.string.zone_2, R.string.zone_3, R.string.zone_4, R.string.zone_5, R.string.zone_6, R.string.zone_7)
private val zoneRanges = listOf(R.string.zone_range_1, R.string.zone_range_2, R.string.zone_range_3, R.string.zone_range_4, R.string.zone_range_5, R.string.zone_range_6, R.string.zone_range_7)
private val cadenceLabels = listOf(R.string.detail_cadence_0, R.string.detail_cadence_low, R.string.detail_cadence_60, R.string.detail_cadence_80, R.string.detail_cadence_100)
private val cadenceColors = listOf(Color(0xFF8FA3B5), Color(0xFF60B6E8), Color(0xFF3CC57A), RideColors.cadence, Color(0xFFF58244))

/**
 * Combined distribution card: switches between Power Zones (7 bands) and Cadence Distribution (5 bands)
 * with stacked overview bars and muted empty buckets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailDistributionPanel(analysis: PowerAnalysis?, insights: RideInsights?) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val accent = if (tab == 0) MaterialTheme.colorScheme.primary else RideColors.cadence
    RideLabCard(Modifier.fillMaxWidth().animateContentSize()) {
        DetailCardTitle(
            text = stringResource(if (tab == 0) R.string.power_zones else R.string.detail_cadence_distribution),
            accent = accent,
            infoNote = if (tab == 1) stringResource(R.string.detail_cadence_note) else null
        )
        Spacer(Modifier.height(10.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = tab == 0,
                onClick = { tab = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                label = { Text(stringResource(R.string.power_zones), maxLines = 1) }
            )
            SegmentedButton(
                selected = tab == 1,
                onClick = { tab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                label = { Text(stringResource(R.string.detail_cadence_distribution), maxLines = 1) }
            )
        }
        Spacer(Modifier.height(12.dp))
        if (tab == 0) {
            val zones = analysis?.zones
            if (zones == null) {
                DetailNote(stringResource(R.string.zones_unavailable))
            } else {
                StackedDistributionBar(
                    zones.map { z ->
                        (z.percent / 100.0).toFloat() to RideColors.powerZones.getOrElse(z.index) { MaterialTheme.colorScheme.primary }
                    }
                )
                Spacer(Modifier.height(6.dp))
                zones.forEach { zone ->
                    val zoneColor = RideColors.powerZones.getOrElse(zone.index) { MaterialTheme.colorScheme.primary }
                    val muted = zone.percent < 0.5
                    Row(
                        Modifier.fillMaxWidth().padding(top = if (muted) 6.dp else 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(Modifier.size(10.dp).clip(CircleShape)
                            .background(if (muted) zoneColor.copy(alpha = 0.28f) else zoneColor))
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(zoneLabels[zone.index]),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (muted) FontWeight.Normal else FontWeight.SemiBold,
                                color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    else MaterialTheme.colorScheme.onSurface
                            )
                            if (!muted) {
                                Text(stringResource(zoneRanges[zone.index]), style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            val seconds = zone.millis / 1000
                            Text(
                                stringResource(R.string.ride_elapsed, seconds / 3600, seconds / 60 % 60, seconds % 60),
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                fontFamily = FontFamily.Monospace,
                                color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                stringResource(R.string.zone_percent, zone.percent),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = if (muted) FontWeight.Normal else FontWeight.SemiBold,
                                color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else zoneColor
                            )
                        }
                    }
                    if (!muted) {
                        ShareBar((zone.percent / 100.0).toFloat(), zoneColor, Modifier.padding(top = 6.dp))
                    }
                }
            }
        } else {
            val bands = insights?.cadenceBands
            if (bands == null) {
                DetailNote(stringResource(R.string.history_no_data))
            } else {
                StackedDistributionBar(
                    bands.map { (it.percent / 100.0).toFloat() to cadenceColors.getOrElse(it.index) { RideColors.cadence } }
                )
                Spacer(Modifier.height(8.dp))
                bands.forEach { band ->
                    val bandColor = cadenceColors.getOrElse(band.index) { RideColors.cadence }
                    val muted = band.percent < 0.5
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = if (muted) 3.dp else 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape)
                            .background(if (muted) bandColor.copy(alpha = 0.3f) else bandColor))
                        Text(
                            stringResource(cadenceLabels[band.index]),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            stringResource(R.string.detail_distribution_value, detailDuration(band.millis), band.percent),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontFamily = FontFamily.Monospace,
                            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else bandColor
                        )
                    }
                    if (!muted) {
                        ShareBar((band.percent / 100).toFloat(), bandColor)
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

/**
 * Combined Peak Performance card: interactive PDC curve on top linked bidirectionally
 * with the Best Efforts & PR table below. Tapping any curve node or row highlights both.
 */
@Composable
internal fun PowerPeakPanel(analysis: PowerAnalysis, weight: Double?) {
    val noData = stringResource(R.string.history_no_data)
    val values = analysis.efforts.map { it.watts }
    val high = maxOf(1.0, values.filterNotNull().maxOrNull() ?: 1.0)
    val color = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = .08f)
    val surface = MaterialTheme.colorScheme.surfaceContainerLowest
    var selectedIdx by remember(analysis) { mutableStateOf<Int?>(null) }

    val peakInfo = buildString {
        append(stringResource(R.string.pdc_fixed_points))
        append("\n\n")
        append(stringResource(R.string.effort_coverage))
    }

    RideLabCard(Modifier.fillMaxWidth()) {
        DetailCardTitle(stringResource(R.string.best_efforts), color, infoNote = peakInfo)
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(R.string.ride_weight, weight?.let { stringResource(R.string.weight_value, it) } ?: noData),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        if (values.all { it == null }) {
            DetailNote(noData)
        } else {
            // Top PDC curve with tap-to-highlight node selection
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.power_duration),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.history_watts, high),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontFamily = FontFamily.Monospace,
                    color = color
                )
            }
            Spacer(Modifier.height(4.dp))
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .pointerInput(analysis) {
                        detectTapGestures { offset ->
                            val margin = 8.dp.toPx()
                            val usableW = (size.width - margin * 2).coerceAtLeast(1f)
                            val idx = (((offset.x - margin) / usableW) * 6f).roundToInt().coerceIn(0, 6)
                            if (values.getOrNull(idx) != null) {
                                selectedIdx = if (selectedIdx == idx) null else idx
                            }
                        }
                    }
            ) {
                val margin = 8.dp.toPx()
                val usableW = (size.width - margin * 2).coerceAtLeast(1f)
                val usableH = (size.height - margin * 2).coerceAtLeast(1f)
                fun point(index: Int, watts: Double) = Offset(
                    margin + index * usableW / 6f,
                    margin + ((1 - watts / high) * usableH).toFloat()
                )
                for (fraction in listOf(0f, .5f, 1f)) {
                    val y = margin + fraction * usableH
                    drawLine(grid, Offset(margin, y), Offset(size.width - margin, y), 1.dp.toPx())
                }
                val fillBrush = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = .28f), color.copy(alpha = 0f)),
                    startY = margin, endY = size.height - margin
                )
                var run = mutableListOf<Offset>()
                fun flush() {
                    if (run.size > 1) {
                        val fill = Path().apply {
                            moveTo(run.first().x, size.height - margin)
                            run.forEach { lineTo(it.x, it.y) }
                            lineTo(run.last().x, size.height - margin)
                            close()
                        }
                        drawPath(fill, fillBrush)
                    }
                    run = mutableListOf()
                }
                values.forEachIndexed { i, watts -> if (watts != null) run.add(point(i, watts)) else flush() }
                flush()
                values.forEachIndexed { i, watts ->
                    if (watts != null && i > 0) values[i - 1]?.let {
                        drawLine(color, point(i - 1, it), point(i, watts), 2.5.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                values.forEachIndexed { i, watts ->
                    if (watts != null) {
                        val p = point(i, watts)
                        val isSelected = selectedIdx == i
                        if (isSelected) {
                            drawLine(color.copy(alpha = 0.55f), Offset(p.x, margin), Offset(p.x, size.height - margin),
                                strokeWidth = 1.4.dp.toPx(), pathEffect = dashEffect)
                            drawCircle(color.copy(alpha = 0.3f), 11.dp.toPx(), p)
                            drawCircle(color, 5.5.dp.toPx(), p)
                            drawCircle(surface, 2.2.dp.toPx(), p)
                        } else {
                            drawCircle(color.copy(alpha = 0.22f), 7.5.dp.toPx(), p)
                            drawCircle(color, 4.dp.toPx(), p)
                            drawCircle(surface, 1.8.dp.toPx(), p)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                durationLabels.forEachIndexed { i, res ->
                    val isSelected = selectedIdx == i
                    Text(
                        stringResource(res),
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) color else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            DetailDivider(Modifier.padding(vertical = 10.dp))

            // Linked Best Efforts & PR table
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                analysis.efforts.forEachIndexed { index, effort ->
                    val pr = analysis.prs.getOrNull(index)?.takeIf { it.status != PrStatus.UNAVAILABLE }
                    val badge = pr?.let { stringResource(when (it.status) {
                        PrStatus.FIRST -> R.string.pr_first
                        PrStatus.NEW -> R.string.pr_new
                        PrStatus.MATCH -> R.string.pr_match
                        else -> R.string.pr_below
                    }) }
                    val isPrHighlight = pr != null && pr.status in setOf(PrStatus.NEW, PrStatus.FIRST, PrStatus.MATCH)
                    val isSelected = selectedIdx == index
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) color.copy(alpha = 0.1f) else Color.Transparent,
                        border = if (isSelected) BorderStroke(1.dp, color.copy(alpha = 0.35f)) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = effort.watts != null) {
                                selectedIdx = if (isSelected) null else index
                            }
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    stringResource(durationLabels[index]),
                                    Modifier.widthIn(min = 42.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) color else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    effort.watts?.let { stringResource(R.string.history_watts, it) } ?: noData,
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    effort.wattsPerKg?.let { stringResource(R.string.watts_per_kg, it) } ?: noData,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End
                                )
                                if (isPrHighlight && badge != null) StatusPill(badge, true)
                            }
                            effort.watts?.let { w ->
                                ShareBar((w / high).toFloat(), if (isPrHighlight || isSelected) color else color.copy(alpha = 0.5f))
                            }
                            if (pr != null && badge != null) {
                                if (pr.previousWatts != null) Text(
                                    stringResource(R.string.pr_comparison, badge, pr.previousWatts),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ) else if (!isPrHighlight) Text(
                                    badge,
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
