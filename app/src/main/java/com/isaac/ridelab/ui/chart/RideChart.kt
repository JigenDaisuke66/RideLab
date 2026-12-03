package com.isaac.ridelab.ui.chart

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.isaac.ridelab.R
import com.isaac.ridelab.ui.theme.RideColors
import kotlin.math.abs

/** Presentation descriptor for one channel inside [MultiSeriesRideChart]. */
data class ChartTrack(
    val id: String,
    val series: ChartSeries,
    val unitFormat: Int,
    val color: Color,
    val averageValue: Double? = null,
    val referenceValue: Double? = null,
    val referenceLabel: String? = null,
    val filled: Boolean = false
)

/**
 * Interactive multi-channel telemetry chart sharing one time axis and one scrubbing HUD.
 * Each active channel scales independently so power/HR/cadence trends can be compared directly.
 */
@Composable
fun MultiSeriesRideChart(
    tracks: List<ChartTrack>,
    endMillis: Long,
    startMillis: Long = 0L,
    modifier: Modifier = Modifier
) {
    val prepared = remember(tracks) {
        tracks.map { track ->
            val pts = track.series.segments.flatten()
            val low = minOf(0.0, pts.minOfOrNull { it.value } ?: 0.0)
            val dataMax = pts.maxOfOrNull { it.value } ?: 1.0
            val high = maxOf(1.0, dataMax, track.referenceValue ?: 0.0)
            PreparedTrack(track, pts, low, high)
        }
    }
    val hasAnyPoints = remember(prepared) { prepared.any { it.points.isNotEmpty() } }
    val duration = (endMillis - startMillis).coerceAtLeast(1L)
    val trackKey = remember(tracks) { tracks.joinToString(",") { it.id } }
    var scrubFraction by remember(trackKey, endMillis) { mutableStateOf<Float?>(null) }

    val scrubbedTimeMs = scrubFraction?.let { f -> startMillis + (f.coerceIn(0f, 1f) * duration).toLong() }
    val scrubbedReads = remember(prepared, scrubbedTimeMs) {
        if (scrubbedTimeMs == null) emptyList()
        else prepared.mapNotNull { pt ->
            val nearest = pt.points.minByOrNull { abs(it.elapsedMillis - scrubbedTimeMs) }
            nearest?.let { pt to it }
        }
    }

    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = .08f)
    val cursorColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    val surface = MaterialTheme.colorScheme.surfaceContainerLowest
    val refColor = RideColors.cadence
    val singleTrack = prepared.size == 1

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!hasAnyPoints) {
            Text(
                stringResource(R.string.history_no_data),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            // Top HUD bar: live multi-channel readout while scrubbing, or peak/reference legends.
            if (scrubbedTimeMs != null && scrubbedReads.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            stringResource(
                                R.string.history_time_value,
                                scrubbedTimeMs / 3600000,
                                scrubbedTimeMs / 60000 % 60,
                                scrubbedTimeMs / 1000 % 60
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            scrubbedReads.forEach { (pt, point) ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(Modifier.size(7.dp).clip(CircleShape).background(pt.track.color))
                                    Text(
                                        stringResource(pt.track.unitFormat, point.value),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = pt.track.color
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        prepared.filter { it.points.isNotEmpty() }.forEach { pt ->
                            ChartLegendDot(pt.track.color, stringResource(pt.track.unitFormat, pt.high))
                        }
                    }
                    prepared.firstOrNull { it.track.referenceValue != null && it.track.referenceLabel != null }?.let { pt ->
                        ChartLegendDot(refColor, pt.track.referenceLabel!!, dashed = true)
                    }
                }
            }

            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(184.dp)
                    .pointerInput(trackKey, endMillis) {
                        detectTapGestures(
                            onTap = { offset ->
                                val f = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                scrubFraction = if (scrubFraction != null && abs(scrubFraction!! - f) < 0.05f) null else f
                            }
                        )
                    }
                    .pointerInput(trackKey, endMillis) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                scrubFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            },
                            onHorizontalDrag = { change, _ ->
                                scrubFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            }
                        )
                    }
            ) {
                val pad = 6.dp.toPx()
                val usableW = (size.width - pad * 2).coerceAtLeast(1f)
                val usableH = (size.height - pad * 2).coerceAtLeast(1f)

                for (fraction in listOf(0f, 0.33f, 0.66f, 1f)) {
                    val y = pad + fraction * usableH
                    drawLine(grid, Offset(pad, y), Offset(size.width - pad, y), 1.dp.toPx())
                }

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

                // Draw tracks from back (overlay) to front or fill first then crisp lines.
                prepared.forEach { pt ->
                    if (pt.points.isEmpty()) return@forEach
                    val span = (pt.high - pt.low).coerceAtLeast(1e-6)
                    fun yFor(v: Double) = pad + ((pt.high - v) / span * usableH).toFloat()
                    fun pos(point: ChartPoint) = Offset(
                        pad + ((point.elapsedMillis - startMillis).toDouble() / duration * usableW).toFloat(),
                        yFor(point.value)
                    )

                    if (singleTrack && pt.track.averageValue != null && pt.track.averageValue in pt.low..pt.high) {
                        val avgY = yFor(pt.track.averageValue)
                        drawLine(
                            pt.track.color.copy(alpha = 0.45f),
                            Offset(pad, avgY), Offset(size.width - pad, avgY),
                            strokeWidth = 1.2.dp.toPx(), pathEffect = dashEffect
                        )
                    }
                    if (pt.track.referenceValue != null && pt.track.referenceValue in pt.low..pt.high) {
                        val refY = yFor(pt.track.referenceValue)
                        drawLine(
                            refColor.copy(alpha = 0.6f),
                            Offset(pad, refY), Offset(size.width - pad, refY),
                            strokeWidth = 1.3.dp.toPx(), pathEffect = dashEffect
                        )
                    }

                    val fillBrush = if (pt.track.filled) {
                        Brush.verticalGradient(
                            colors = listOf(pt.track.color.copy(alpha = .26f), pt.track.color.copy(alpha = 0f)),
                            startY = pad, endY = size.height - pad
                        )
                    } else null

                    pt.track.series.segments.forEach { segment ->
                        if (segment.size == 1) {
                            drawCircle(pt.track.color, 2.5.dp.toPx(), pos(segment.first()))
                        } else {
                            val path = Path()
                            segment.forEachIndexed { i, point ->
                                val p = pos(point)
                                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                            }
                            if (fillBrush != null) {
                                val fill = Path().apply {
                                    addPath(path)
                                    lineTo(pos(segment.last()).x, size.height - pad)
                                    lineTo(pos(segment.first()).x, size.height - pad)
                                    close()
                                }
                                drawPath(fill, fillBrush)
                            }
                            drawPath(
                                path,
                                pt.track.color,
                                style = Stroke(
                                    width = if (pt.track.filled) 2.1.dp.toPx() else 1.8.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }

                // Draw shared vertical scrub beam and intersection beacons
                if (scrubFraction != null && scrubbedReads.isNotEmpty()) {
                    val beamX = pad + scrubFraction!!.coerceIn(0f, 1f) * usableW
                    drawLine(
                        cursorColor,
                        Offset(beamX, pad), Offset(beamX, size.height - pad),
                        strokeWidth = 1.5.dp.toPx()
                    )
                    scrubbedReads.forEach { (pt, point) ->
                        val span = (pt.high - pt.low).coerceAtLeast(1e-6)
                        val p = Offset(
                            pad + ((point.elapsedMillis - startMillis).toDouble() / duration * usableW).toFloat(),
                            pad + ((pt.high - point.value) / span * usableH).toFloat()
                        )
                        drawCircle(pt.track.color.copy(alpha = 0.28f), 8.5.dp.toPx(), p)
                        drawCircle(pt.track.color, 4.2.dp.toPx(), p)
                        drawCircle(surface, 1.8.dp.toPx(), p)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(R.string.history_time_value, startMillis / 3600000, startMillis / 60000 % 60, startMillis / 1000 % 60),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(R.string.chart_elapsed),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
            Text(
                stringResource(R.string.history_time_value, endMillis / 3600000, endMillis / 60000 % 60, endMillis / 1000 % 60),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class PreparedTrack(
    val track: ChartTrack,
    val points: List<ChartPoint>,
    val low: Double,
    val high: Double
)

@Composable
fun RideChart(
    series: ChartSeries,
    title: Int,
    unitFormat: Int,
    endMillis: Long,
    showTitle: Boolean = true,
    startMillis: Long = 0,
    averageValue: Double? = null,
    referenceValue: Double? = null,
    referenceLabel: String? = null
) {
    val color = when (title) {
        R.string.chart_hr -> RideColors.heartRate
        R.string.chart_cadence -> RideColors.cadence
        else -> MaterialTheme.colorScheme.primary
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showTitle) Text(stringResource(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        MultiSeriesRideChart(
            tracks = listOf(
                ChartTrack(
                    id = title.toString(),
                    series = series,
                    unitFormat = unitFormat,
                    color = color,
                    averageValue = averageValue,
                    referenceValue = referenceValue,
                    referenceLabel = referenceLabel,
                    filled = true
                )
            ),
            endMillis = endMillis,
            startMillis = startMillis
        )
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String, dashed: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (dashed) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.size(width = 4.dp, height = 2.5.dp).clip(CircleShape).background(color))
                Box(Modifier.size(width = 4.dp, height = 2.5.dp).clip(CircleShape).background(color))
            }
        } else {
            Box(Modifier.size(width = 10.dp, height = 3.dp).clip(CircleShape).background(color))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
