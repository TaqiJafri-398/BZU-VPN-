package com.bzu.vpn.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bzu.vpn.ui.theme.BzuColors
import com.bzu.vpn.vpn.VpnManager

/** Dark violet/cyan gradient used behind every screen, with a soft glow at the top. */
@Composable
fun GradientBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF0C0A1A),
                    0.42f to Color(0xFF13102A),
                    1f to BzuColors.Ink,
                ),
            ),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(460.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(BzuColors.Violet.copy(alpha = 0.28f), Color.Transparent),
                        radius = 820f,
                    ),
                ),
        )
        content()
    }
}

/** Rounded "glass" card used across the app. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = BzuColors.Card.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)),
    ) {
        Column(modifier = Modifier.padding(18.dp), content = content)
    }
}

@Composable
fun StatusPill(status: VpnManager.Status, modifier: Modifier = Modifier) {
    val label = when (status) {
        VpnManager.Status.CONNECTED -> "Connected"
        VpnManager.Status.CONNECTING -> "Connecting"
        VpnManager.Status.DISCONNECTING -> "Disconnecting"
        VpnManager.Status.ERROR -> "Error"
        VpnManager.Status.DISCONNECTED -> "Not connected"
    }
    val accent = when (status) {
        VpnManager.Status.CONNECTED -> BzuColors.Mint
        VpnManager.Status.CONNECTING -> BzuColors.Amber
        VpnManager.Status.DISCONNECTING -> BzuColors.Amber
        VpnManager.Status.ERROR -> BzuColors.Rose
        VpnManager.Status.DISCONNECTED -> BzuColors.TextLo
    }

    Row(
        modifier = modifier
            .background(accent.copy(alpha = 0.12f), RoundedCornerShape(50))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(7.dp).background(accent, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
        )
    }
}

/** Big circular connect button with an animated ring. */
@Composable
fun PowerButton(
    status: VpnManager.Status,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val connected = status == VpnManager.Status.CONNECTED
    val busy = status == VpnManager.Status.CONNECTING || status == VpnManager.Status.DISCONNECTING
    val gradient = when {
        connected -> listOf(BzuColors.Mint, BzuColors.Cyan)
        busy -> listOf(BzuColors.Amber, BzuColors.Violet)
        else -> listOf(BzuColors.VioletDeep, BzuColors.Violet)
    }
    val label = when {
        connected -> "TAP TO DISCONNECT"
        status == VpnManager.Status.CONNECTING -> "CONNECTING…"
        status == VpnManager.Status.DISCONNECTING -> "DISCONNECTING…"
        else -> "TAP TO CONNECT"
    }

    val infinite = rememberInfiniteTransition(label = "power")
    val pulse by infinite.animateFloat(
        initialValue = 0.965f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spin",
    )

    Box(modifier = modifier.size(268.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.022f
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.minDimension / 2f - stroke,
                style = Stroke(width = stroke),
            )
            if (busy) {
                rotate(spin) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            listOf(Color.Transparent, BzuColors.Cyan, Color.Transparent),
                        ),
                        startAngle = 0f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            } else if (connected) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(BzuColors.Mint, BzuColors.Cyan, BzuColors.Mint),
                    ),
                    radius = size.minDimension / 2f - stroke,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(206.dp)
                .graphicsLayer {
                    scaleX = pulse
                    scaleY = pulse
                }
                .shadow(
                    elevation = 26.dp,
                    shape = CircleShape,
                    ambientColor = gradient.first().copy(alpha = 0.65f),
                    spotColor = gradient.last().copy(alpha = 0.85f),
                )
                .background(Brush.linearGradient(gradient), CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PowerGlyph(color = Color.White, modifier = Modifier.size(50.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun PowerGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.105f
        val radius = size.minDimension / 2f - stroke / 2f
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(
                size.width / 2f - radius,
                size.height / 2f - radius + size.height * 0.05f,
            ),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = color,
            start = Offset(size.width / 2f, size.height * 0.03f),
            end = Offset(size.width / 2f, size.height * 0.46f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun MetricTile(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(BzuColors.Card.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).background(accent, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = BzuColors.TextLo,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = BzuColors.TextHi)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        color = BzuColors.TextLo,
    )
}

@Composable
fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = BzuColors.TextHi)
            Spacer(Modifier.height(3.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = BzuColors.TextLo)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
fun ActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = BzuColors.TextHi)
        Spacer(Modifier.height(3.dp))
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = BzuColors.TextLo)
    }
}
