package com.bzu.vpn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bzu.vpn.BuildConfig
import com.bzu.vpn.data.Developer
import com.bzu.vpn.ui.components.ActionRow
import com.bzu.vpn.ui.components.Panel
import com.bzu.vpn.ui.components.SectionLabel
import com.bzu.vpn.ui.components.SwitchRow
import com.bzu.vpn.ui.theme.BzuColors

@Composable
fun SettingsScreen(
    autoConnect: Boolean,
    splitTunnel: Boolean,
    excludedCount: Int,
    onAutoConnectChange: (Boolean) -> Unit,
    onSplitTunnelChange: (Boolean) -> Unit,
    onOpenAppPicker: () -> Unit,
    onShowLogs: () -> Unit,
    onShowHelp: () -> Unit,
    trialHours: Int = 24,
    freeServerCount: Int = 0,
    updatesSyncing: Boolean = false,
    updatesLastSyncAt: Long = 0L,
    onCheckUpdates: () -> Unit = {},
    onContactDeveloper: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = BzuColors.TextHi,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "WireGuard tunnel · ${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.bodySmall,
            color = BzuColors.TextLo,
        )

        Spacer(Modifier.height(18.dp))
        SectionLabel("Connection")
        Spacer(Modifier.height(8.dp))
        Panel(modifier = Modifier.fillMaxWidth()) {
            SwitchRow(
                title = "Auto-connect on boot",
                subtitle = "Reconnect the last server after a restart",
                checked = autoConnect,
                onCheckedChange = onAutoConnectChange,
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            SwitchRow(
                title = "Split tunnelling",
                subtitle = "Let selected apps bypass the tunnel",
                checked = splitTunnel,
                onCheckedChange = onSplitTunnelChange,
            )
            if (splitTunnel) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                ActionRow(
                    title = if (excludedCount == 0) "Choose apps to exclude" else "$excludedCount app(s) excluded",
                    subtitle = "Tap to manage the excluded apps",
                    onClick = onOpenAppPicker,
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel("Security")
        Spacer(Modifier.height(8.dp))
        Panel(modifier = Modifier.fillMaxWidth()) {
            InfoRow(
                title = "Kill switch",
                body = "While the tunnel is up, Android blocks traffic that is not going through " +
                    "WireGuard. If the tunnel is not running, traffic uses your normal connection.",
            )
            Spacer(Modifier.height(12.dp))
            InfoRow(
                title = "Always-on VPN",
                body = "Turn on Android's always-on VPN for BZU VPN in system settings to keep the " +
                    "tunnel (and its kill switch) active permanently.",
            )
            Spacer(Modifier.height(12.dp))
            InfoRow(
                title = "Your configs stay local",
                body = "Configurations and keys are stored only on this device. There is no account, " +
                    "no analytics and no server of ours in between.",
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel("Tools")
        Spacer(Modifier.height(8.dp))
        Panel(modifier = Modifier.fillMaxWidth()) {
            ActionRow(
                title = "How to get a free config",
                subtitle = "Servers, subscriptions and self-hosting",
                onClick = onShowHelp,
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            ActionRow(
                title = "Connection log",
                subtitle = "What the tunnel did on this device",
                onClick = onShowLogs,
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel("Live updates")
        Spacer(Modifier.height(8.dp))
        Panel(modifier = Modifier.fillMaxWidth()) {
            ActionRow(
                title = if (updatesSyncing) "Checking for updates…" else "Check for updates",
                subtitle = "Live settings from the developer · last checked " +
                    checkedLabel(updatesLastSyncAt),
                onClick = onCheckUpdates,
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            Spacer(Modifier.height(10.dp))
            DetailLine(
                label = "Trial length",
                value = if (trialHours > 0) "$trialHours hour(s)" else "no limit",
            )
            Spacer(Modifier.height(6.dp))
            DetailLine(
                label = "Free servers",
                value = if (freeServerCount > 0) "$freeServerCount available" else "none published",
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel("Developer")
        Spacer(Modifier.height(8.dp))
        Panel(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(BzuColors.CardHi, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "MT",
                        style = MaterialTheme.typography.titleMedium,
                        color = BzuColors.TextHi,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = Developer.NAME,
                        style = MaterialTheme.typography.titleMedium,
                        color = BzuColors.TextHi,
                    )
                    Text(
                        text = Developer.ROLE,
                        style = MaterialTheme.typography.bodySmall,
                        color = BzuColors.TextLo,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
            Spacer(Modifier.height(12.dp))
            DetailLine(label = "Reg No", value = Developer.REG_NO)
            Spacer(Modifier.height(6.dp))
            DetailLine(label = "Institute", value = Developer.INSTITUTE)
            Spacer(Modifier.height(6.dp))
            DetailLine(label = "Email", value = Developer.EMAIL)
            Spacer(Modifier.height(10.dp))
            ActionRow(
                title = "Contact ${Developer.CONTACT}",
                subtitle = "Tap to open the WhatsApp chat",
                onClick = onContactDeveloper,
            )
        }

        Spacer(Modifier.height(18.dp))
        AboutCard()

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = BzuColors.TextLo,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = BzuColors.TextHi,
        )
    }
}

private fun checkedLabel(timestamp: Long): String {
    if (timestamp <= 0L) return "never"
    val minutes = (System.currentTimeMillis() - timestamp) / 60_000L
    return when {
        minutes < 1L -> "just now"
        minutes < 60L -> "$minutes min ago"
        minutes < 1_440L -> "${minutes / 60L} h ago"
        else -> "${minutes / 1_440L} d ago"
    }
}

@Composable
private fun InfoRow(title: String, body: String) {
    Column {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = BzuColors.TextHi)
        Spacer(Modifier.height(3.dp))
        Text(text = body, style = MaterialTheme.typography.bodySmall, color = BzuColors.TextLo)
    }
}

@Composable
private fun AboutCard() {
    Panel(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(BzuColors.CardHi, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "🛡", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.size(10.dp))
            Column {
                Text(
                    text = "BZU VPN",
                    style = MaterialTheme.typography.titleMedium,
                    color = BzuColors.TextHi,
                )
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} · Free, unlimited, no sign-up",
                    style = MaterialTheme.typography.bodySmall,
                    color = BzuColors.TextLo,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Powered by the official WireGuard® for Android tunnel library " +
                "(userspace wireguard-go over UDP). WireGuard is a registered trademark of " +
                "Jason A. Donenfeld.",
            style = MaterialTheme.typography.bodySmall,
            color = BzuColors.TextLo,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Designed and developed by ${Developer.NAME} (${Developer.BRAND}) · " +
                Developer.INSTITUTE,
            style = MaterialTheme.typography.bodySmall,
            color = BzuColors.TextMid,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Tag("WireGuard")
            Tag("UDP")
            Tag("No ads")
        }
    }
}

@Composable
private fun Tag(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(50))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        style = MaterialTheme.typography.labelSmall,
        color = BzuColors.TextLo,
    )
}
