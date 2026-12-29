package com.bzu.vpn.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bzu.vpn.data.Developer
import com.bzu.vpn.model.ServerProfile
import com.bzu.vpn.ui.components.MetricTile
import com.bzu.vpn.ui.components.Panel
import com.bzu.vpn.ui.components.PowerButton
import com.bzu.vpn.ui.components.StatusPill
import com.bzu.vpn.ui.theme.BzuColors
import com.bzu.vpn.util.Format
import com.bzu.vpn.vpn.VpnManager
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    state: VpnManager.VpnState,
    selected: ServerProfile?,
    serverCount: Int,
    onToggle: () -> Unit,
    onOpenServers: () -> Unit,
    onAddServer: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit,
    onContactDeveloper: () -> Unit = {},
    onCreateConfig: () -> Unit = {},
    announcement: String = "",
    trialHours: Int = 24,
) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(selected?.id) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val trialActive = selected?.hasTrial == true
    val trialLeftMs = selected?.remainingMs(now) ?: 0L
    val beyondTrial = selected?.isExpired(now) == true
    val noConfigYet = serverCount == 0 || selected == null

    val session = if (state.connectedAt > 0L) Format.duration(now - state.connectedAt) else "00:00:00"
    val error = state.error

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        HeaderRow(onOpenSettings = onOpenSettings)

        if (announcement.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            AnnouncementCard(text = announcement)
        }

        Spacer(Modifier.height(18.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            StatusPill(status = state.status)
        }

        Spacer(Modifier.height(10.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            PowerButton(status = state.status, onClick = onToggle)
        }

        Spacer(Modifier.height(4.dp))
        Text(
            text = when {
                state.isConnected && selected != null -> "Protected by ${selected.name}"
                state.status == VpnManager.Status.CONNECTING -> "Negotiating WireGuard handshake…"
                state.status == VpnManager.Status.ERROR -> "Tap the button to try again"
                else -> "Your traffic is not protected"
            },
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodySmall,
            color = BzuColors.TextMid,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )

        if (trialActive) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (beyondTrial) {
                    "Trial expired — create a new config"
                } else {
                    "Trial · ${Format.trialLeft(trialLeftMs)}"
                },
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelMedium,
                color = if (beyondTrial) BzuColors.Rose else BzuColors.Mint,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }

        Spacer(Modifier.height(18.dp))
        ServerCard(selected = selected, onClick = onOpenServers)

        if (error != null) {
            Spacer(Modifier.height(12.dp))
            ErrorCard(message = error, onDismiss = onDismissError)
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetricTile(
                title = "Download",
                value = Format.speed(state.rxSpeed),
                accent = BzuColors.Cyan,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                title = "Upload",
                value = Format.speed(state.txSpeed),
                accent = BzuColors.Mint,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetricTile(
                title = "Session",
                value = session,
                accent = BzuColors.Violet,
                modifier = Modifier.weight(1f),
            )
            MetricTile(
                title = "Data used",
                value = Format.bytes(state.rxTotal + state.txTotal),
                accent = BzuColors.Amber,
                modifier = Modifier.weight(1f),
            )
        }

        if (noConfigYet || beyondTrial) {
            Spacer(Modifier.height(16.dp))
            FirstRunCard(
                trialHours = trialHours,
                onCreateConfig = onCreateConfig,
                onAddServer = onAddServer,
            )
        } else {
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = onCreateConfig) {
                    Text(
                        text = "Create new config",
                        style = MaterialTheme.typography.labelMedium,
                        color = BzuColors.Cyan,
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        FeatureChips()

        Spacer(Modifier.height(20.dp))
        Text(
            text = "Developed by ${Developer.BRAND}",
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onContactDeveloper),
            style = MaterialTheme.typography.bodySmall,
            color = BzuColors.TextLo,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = Developer.INSTITUTE,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall,
            color = BzuColors.TextLo.copy(alpha = 0.7f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HeaderRow(onOpenSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(
                    Brush.linearGradient(listOf(BzuColors.VioletDeep, BzuColors.Cyan)),
                    RoundedCornerShape(14.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            ShieldGlyph(color = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "BZU VPN",
                style = MaterialTheme.typography.titleLarge,
                color = BzuColors.TextHi,
            )
            Text(
                text = "WireGuard · UDP tunnel",
                style = MaterialTheme.typography.bodySmall,
                color = BzuColors.TextLo,
            )
        }
        IconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "Settings",
                tint = BzuColors.TextMid,
            )
        }
    }
}

@Composable
private fun ShieldGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val path = Path().apply {
            moveTo(size.width * 0.5f, 0f)
            lineTo(size.width, size.height * 0.2f)
            lineTo(size.width, size.height * 0.52f)
            cubicTo(
                size.width,
                size.height * 0.84f,
                size.width * 0.78f,
                size.height,
                size.width * 0.5f,
                size.height,
            )
            cubicTo(
                size.width * 0.22f,
                size.height,
                0f,
                size.height * 0.84f,
                0f,
                size.height * 0.52f,
            )
            lineTo(0f, size.height * 0.2f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
private fun ServerCard(selected: ServerProfile?, onClick: () -> Unit) {
    Panel(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(BzuColors.CardHi, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = selected?.flag ?: "\uD83C\uDF10", fontSize = 20.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = selected?.name ?: "No server selected",
                    style = MaterialTheme.typography.titleMedium,
                    color = BzuColors.TextHi,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = selected?.endpoint?.takeIf { it.isNotBlank() }
                        ?: "Tap to choose or import a server",
                    style = MaterialTheme.typography.bodySmall,
                    color = BzuColors.TextLo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(text = "›", fontSize = 24.sp, color = BzuColors.TextMid)
        }
    }
}

@Composable
private fun ErrorCard(message: String, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BzuColors.Rose.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
            .border(1.dp, BzuColors.Rose.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = BzuColors.Rose,
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Connection problem",
                style = MaterialTheme.typography.titleMedium,
                color = BzuColors.TextHi,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = BzuColors.TextMid,
            )
        }
        TextButton(onClick = onDismiss) {
            Text(text = "Dismiss", color = BzuColors.TextMid, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun FirstRunCard(
    trialHours: Int,
    onCreateConfig: () -> Unit,
    onAddServer: () -> Unit,
) {
    Panel(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BzuColors.Violet.copy(alpha = 0.35f), RoundedCornerShape(22.dp)),
    ) {
        Text(
            text = "Create your free config",
            style = MaterialTheme.typography.titleMedium,
            color = BzuColors.TextHi,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "The app builds the WireGuard config for you — one tap, nothing to download. " +
                if (trialHours > 0) {
                    "Each config is valid for $trialHours hour(s); create a new one whenever it runs out."
                } else {
                    "Configs stay valid until you delete them."
                },
            style = MaterialTheme.typography.bodySmall,
            color = BzuColors.TextMid,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onCreateConfig,
            colors = ButtonDefaults.buttonColors(containerColor = BzuColors.Violet),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(text = "Create config")
        }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onAddServer) {
            Text(
                text = "Or import your own .conf file",
                style = MaterialTheme.typography.labelMedium,
                color = BzuColors.TextMid,
            )
        }
    }
}

@Composable
private fun AnnouncementCard(text: String) {
    Panel(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BzuColors.Cyan.copy(alpha = 0.30f), RoundedCornerShape(18.dp)),
    ) {
        Text(
            text = "📢  From the developer",
            style = MaterialTheme.typography.labelSmall,
            color = BzuColors.Cyan,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = BzuColors.TextMid,
        )
    }
}

@Composable
private fun FeatureChips() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Chip("Free for life")
        Chip("Unlimited data")
        Chip("WireGuard UDP")
    }
}

@Composable
private fun Chip(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(50))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelSmall,
        color = BzuColors.TextLo,
    )
}
