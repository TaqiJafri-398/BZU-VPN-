package com.bzu.vpn.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.bzu.vpn.ui.theme.BzuColors

data class InstalledApp(val packageName: String, val label: String)

@Composable
fun AppPickerDialog(
    initial: Set<String>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit,
) {
    val context = LocalContext.current
    val apps = remember { loadLaunchableApps(context) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(initial) }

    val filtered = remember(query, apps) {
        if (query.isBlank()) {
            apps
        } else {
            apps.filter {
                it.label.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true)
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = BzuColors.Card) {
            Column(modifier = Modifier.padding(20.dp).fillMaxWidth()) {
                Text(
                    text = "Apps outside the VPN",
                    style = MaterialTheme.typography.titleLarge,
                    color = BzuColors.TextHi,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Traffic from the selected apps bypasses the tunnel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BzuColors.TextLo,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(text = "Search apps") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(10.dp))

                if (filtered.isEmpty()) {
                    Text(
                        text = "No apps found.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BzuColors.TextLo,
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                        items(items = filtered, key = { it.packageName }) { app ->
                            val checked = selected.contains(app.packageName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selected = if (checked) {
                                            selected - app.packageName
                                        } else {
                                            selected + app.packageName
                                        }
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = checked, onCheckedChange = null)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = BzuColors.TextHi,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BzuColors.TextLo,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { selected = emptySet() }) {
                        Text(text = "Clear", color = BzuColors.TextLo)
                    }
                    TextButton(onClick = onDismiss) {
                        Text(text = "Cancel", color = BzuColors.TextMid)
                    }
                    TextButton(onClick = { onSave(selected) }) {
                        Text(text = "Save")
                    }
                }
            }
        }
    }
}

@Composable
fun LogsDialog(logs: List<String>, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = BzuColors.Card) {
            Column(modifier = Modifier.padding(20.dp).fillMaxWidth()) {
                Text(
                    text = "Connection log",
                    style = MaterialTheme.typography.titleLarge,
                    color = BzuColors.TextHi,
                )
                Spacer(Modifier.height(10.dp))
                if (logs.isEmpty()) {
                    Text(
                        text = "Nothing logged yet. Connect once to see the handshake details.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BzuColors.TextLo,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    ) {
                        items(items = logs) { line ->
                            Text(
                                text = line,
                                modifier = Modifier.padding(vertical = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = BzuColors.TextMid,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(text = "Close", color = BzuColors.TextMid)
                    }
                }
            }
        }
    }
}

@Composable
fun HelpDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = BzuColors.Card) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "Free configs, one tap",
                    style = MaterialTheme.typography.titleLarge,
                    color = BzuColors.TextHi,
                )
                Spacer(Modifier.height(10.dp))
                Paragraph(
                    "You do not need a config file from anywhere. Tap CONNECT (or Create new " +
                        "config) on the home screen: the app generates a WireGuard key pair on the " +
                        "device, registers a free Cloudflare WARP device over https, and builds the " +
                        "profile for you. Each config carries a trial countdown, and you can create a " +
                        "new one whenever it runs out.",
                )
                Spacer(Modifier.height(12.dp))
                Heading("Other ways to get a config")
                Bullet("WireGuard server from the developer", "When a server is published in config/app.json, pick it in the Create new config sheet — same one-tap flow, trial countdown included.")
                Bullet("Your own server", "Install wg-quick on a €3 VPS (scripts/setup-wireguard-server.sh does it for you), or use the free tiers of Oracle Cloud. Export the client config and import it here. Fastest and truly private.")
                Bullet("Free trials and community panels", "Many providers hand out a WireGuard config for free trials, and community panels publish subscription links. Import the .conf or add the https subscription link, then use Refresh in the Servers tab when it changes.")
                Bullet("An existing VPN subscription", "If you already pay for a VPN that supports WireGuard, download its official config file and import it — BZU VPN will run it natively over UDP.")
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Only use configurations you are authorised to use.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BzuColors.TextLo,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(text = "Got it")
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = BzuColors.Cyan,
    )
}

@Composable
private fun Paragraph(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = BzuColors.TextMid,
    )
}

@Composable
private fun Bullet(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(BzuColors.CardHi.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .padding(12.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = BzuColors.TextHi)
        Spacer(Modifier.height(3.dp))
        Text(text = body, style = MaterialTheme.typography.bodySmall, color = BzuColors.TextLo)
    }
}

private fun loadLaunchableApps(context: Context): List<InstalledApp> = try {
    val manager = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    @Suppress("DEPRECATION")
    val resolved = manager.queryIntentActivities(intent, 0)
    resolved
        .map { info ->
            InstalledApp(
                packageName = info.activityInfo.packageName,
                label = info.loadLabel(manager).toString(),
            )
        }
        .distinctBy { it.packageName }
        .filter { it.packageName != context.packageName }
        .sortedBy { it.label.lowercase() }
} catch (t: Throwable) {
    emptyList()
}
