package com.isaac.ridelab.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

object RideSpacing {
    val page = 24.dp
    val section = 24.dp
    val gap = 12.dp
}

@Composable
fun RideLabCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    accentGlow: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    val borderColor = accentGlow?.copy(alpha = 0.28f) ?: MaterialTheme.colorScheme.onSurface.copy(alpha = .08f)
    val border = BorderStroke(1.dp, borderColor)
    val innerModifier = if (accentGlow != null) {
        Modifier.fillMaxWidth().background(
            Brush.verticalGradient(
                listOf(accentGlow.copy(alpha = 0.13f), accentGlow.copy(alpha = 0.02f), Color.Transparent)
            )
        ).padding(contentPadding)
    } else {
        Modifier.padding(contentPadding)
    }
    if (onClick == null) Card(modifier, shape = RoundedCornerShape(18.dp), colors = colors,
        border = border, elevation = CardDefaults.cardElevation(0.dp)) {
        Column(innerModifier, content = content)
    } else Card(onClick, modifier, shape = RoundedCornerShape(18.dp), colors = colors,
        border = border, elevation = CardDefaults.cardElevation(0.dp)) {
        Column(innerModifier, content = content)
    }
}

@Composable
fun StatusPill(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    pulse: Boolean = false,
    activeColor: Color = MaterialTheme.colorScheme.primary
) {
    val color by animateColorAsState(
        if (active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(200), label = "StatusColor")
    Surface(modifier, shape = CircleShape, color = color.copy(alpha = if (active) .14f else .08f),
        border = BorderStroke(1.dp, color.copy(alpha = if (active) .24f else .08f))) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (active && pulse) {
                val transition = rememberInfiniteTransition(label = "StatusPulse")
                val haloScale by transition.animateFloat(
                    initialValue = 1f, targetValue = 2.1f,
                    animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Restart),
                    label = "PulseScale"
                )
                val haloAlpha by transition.animateFloat(
                    initialValue = 0.55f, targetValue = 0f,
                    animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Restart),
                    label = "PulseAlpha"
                )
                Box(Modifier.size(8.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(6.dp).scale(haloScale).background(color.copy(alpha = haloAlpha), CircleShape))
                    Box(Modifier.size(6.dp).background(color, CircleShape))
                }
            } else {
                Surface(Modifier.size(6.dp), CircleShape, color = color) {}
            }
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = color)
        }
    }
}

@Composable
fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MetricValueText(value)
        }
    }
}

@Composable
fun SettingRow(label: String, value: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
        }
    }
}
