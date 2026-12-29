package com.bzu.vpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.bzu.vpn.data.ConfigFactory
import com.bzu.vpn.data.RemoteServer
import com.bzu.vpn.model.ServerProfile
import com.bzu.vpn.ui.theme.BzuColors
import kotlinx.coroutines.launch

private const val MODE_WARP = 0
private const val MODE_LIST = 1

/**
 * "Create new config" — the only way a user gets a working tunnel without
 * importing a file themselves.
 *
 * Shown when they tap connect without a config, and from the home screen card.
 */
@Composable
fun GenerateConfigDialog(
    trialHours: Int,
    allowWarp: Boolean,
    freeServers: List<RemoteServer>,
    onDismiss: () -> Unit,
    onImportOwn: () -> Unit,
    onCreated: (ServerProfile) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val listAvailable = freeServers.isNotEmpty()

    var mode by remember {
        mutableStateOf(if (allowWarp) MODE_WARP else MODE_LIST)
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var created by remember { mutableStateOf<ServerProfile?>(null) }

    val canCreate = when (mode) {
        MODE_WARP -> allowWarp
        else -> listAvailable
    }

    fun create() {
        if (busy) return
        error = null
        scope.launch {
            busy = true
            val trialMs = trialHours.toLong() * 3_600_000L
            val result = when (mode) {
                MODE_WARP -> ConfigFactory.cloudflareWarp(trialMs)
                else -> {
                    val server = freeServers.randomOrNull()
                    if (server == null) {
                        Result.failure(IllegalStateException("No free server is published right now"))
                    } else {
                        ConfigFactory.fromRemote(server, trialMs)
                    }
                }
            }
            busy = false
            result.fold(
                onSuccess = { profile -> created = profile },
                onFailure = { failure ->
                    error = failure.message ?: "Could not create a config. Try again."
                },
            )
        }
    }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = BzuColors.Card,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
            ) {
                Text(
                    text = if (created == null) "Create new config" else "Config ready",
                    style = MaterialTheme.typography.titleLarge,
                    color = BzuColors.TextHi,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (created == null) {
                        "Pick a type, tap create, and the app builds a WireGuard profile for you."
                    } else {
                        "Your trial has started."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = BzuColors.TextLo,
                )

                Spacer(Modifier.height(12.dp))
                InfoStrip {
                    Text(
                        text = if (trialHours > 0) {
                            "⏱  Trial length: $trialHours hour(s) — you can create a new config any time"
                        } else {
                            "⏱  This config does not expire"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = BzuColors.Cyan,
                    )
                }

                val ready = created
                if (ready == null) {
                    Spacer(Modifier.height(16.dp))
                    OptionCard(
                        title = "Cloudflare WARP",
                        subtitle = if (allowWarp) {
                            "One tap · free · unlimited data · no sign-up"
                        } else {
                            "Temporarily disabled by the developer"
                        },
                        selected = mode == MODE_WARP,
                        enabled = allowWarp,
                        onClick = { mode = MODE_WARP },
                    )
                    Spacer(Modifier.height(10.dp))
                    OptionCard(
                        title = "WireGuard server",
                        subtitle = when {
                            !listAvailable -> "No free server published right now"
                            !allowWarp -> "${freeServers.size} server(s) from the developer"
                            else -> "${freeServers.size} server(s) from the developer"
                        },
                        selected = mode == MODE_LIST,
                        enabled = listAvailable,
                        onClick = { mode = MODE_LIST },
                    )

                    Spacer(Modifier.height(14.dp))
                    TextButton(onClick = onImportOwn, enabled = !busy) {
                        Text(
                            text = "I have my own .conf file →",
                            color = BzuColors.TextMid,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }

                    val problem = error
                    if (problem != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = problem,
                            style = MaterialTheme.typography.bodySmall,
                            color = BzuColors.Rose,
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { create() },
                        enabled = canCreate && !busy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BzuColors.Violet),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                            Text(text = "  Creating…")
                        } else {
                            Text(text = "Create config")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "WireGuard keys are generated on this device; the private key never " +
                            "leaves it. Pressing create again gives you a fresh config.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BzuColors.TextLo,
                    )
                } else {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = ready.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = BzuColors.TextHi,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = ready.endpoint.ifBlank { "WireGuard peer" },
                        style = MaterialTheme.typography.bodySmall,
                        color = BzuColors.TextLo,
                    )
                    if (ready.hasTrial) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Valid for $trialHours hour(s) from now",
                            style = MaterialTheme.typography.bodySmall,
                            color = BzuColors.Mint,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { onCreated(ready) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BzuColors.Mint),
                    ) {
                        Text(text = "Connect now")
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = onDismiss) {
                        Text(text = "Later", color = BzuColors.TextMid)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoStrip(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BzuColors.Cyan.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        content()
    }
}

@Composable
private fun OptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = when {
        selected -> BzuColors.Violet.copy(alpha = 0.65f)
        else -> Color.White.copy(alpha = 0.08f)
    }
    val background = if (selected) BzuColors.Violet.copy(alpha = 0.14f) else BzuColors.CardHi
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background, RoundedCornerShape(16.dp))
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (selected) "◉" else "○",
            fontSize = 16.sp,
            color = if (enabled) BzuColors.Cyan else BzuColors.TextLo,
        )
        Column(modifier = Modifier.padding(start = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) BzuColors.TextHi else BzuColors.TextLo,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = BzuColors.TextLo,
            )
        }
    }
}
