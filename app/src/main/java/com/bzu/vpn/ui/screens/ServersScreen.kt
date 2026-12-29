package com.bzu.vpn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bzu.vpn.model.ServerProfile
import com.bzu.vpn.ui.components.Panel
import com.bzu.vpn.ui.components.SectionLabel
import com.bzu.vpn.ui.theme.BzuColors
import com.bzu.vpn.util.Format

@Composable
fun ServersScreen(
    servers: List<ServerProfile>,
    selectedId: String?,
    refreshing: Boolean,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAdd: () -> Unit,
    onRefresh: () -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<ServerProfile?>(null) }
    val hasSubscription = servers.any { it.isSubscription }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Servers",
                    style = MaterialTheme.typography.headlineMedium,
                    color = BzuColors.TextHi,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (servers.isEmpty()) {
                        "WireGuard configurations on this device"
                    } else {
                        "${servers.size} saved · tap one to use it"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = BzuColors.TextLo,
                )
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = onAdd,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BzuColors.Violet),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(text = "Add", style = MaterialTheme.typography.labelMedium)
            }
        }

        if (hasSubscription) {
            TextButton(
                onClick = onRefresh,
                enabled = !refreshing,
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = BzuColors.Cyan,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (refreshing) "Refreshing…" else "Refresh subscription links",
                    style = MaterialTheme.typography.labelMedium,
                    color = BzuColors.Cyan,
                )
            }
        }

        if (servers.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(BzuColors.Card, RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "\uD83C\uDF10", fontSize = 28.sp)
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "No servers yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = BzuColors.TextHi,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Import a WireGuard .conf file, paste the config text, or add an https subscription link.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BzuColors.TextLo,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onAdd,
                    colors = ButtonDefaults.buttonColors(containerColor = BzuColors.Violet),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Import config")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items = servers, key = { it.id }) { server ->
                    ServerRow(
                        server = server,
                        selected = server.id == selectedId,
                        onClick = { onSelect(server.id) },
                        onDelete = { pendingDelete = server },
                    )
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    SectionLabel("Your configs never leave this device")
                }
            }
        }
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(text = "Delete server?") },
            text = { Text(text = "\"${toDelete.name}\" will be removed from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(toDelete.id)
                    pendingDelete = null
                }) {
                    Text(text = "Delete", color = BzuColors.Rose)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(text = "Cancel", color = BzuColors.TextMid)
                }
            },
        )
    }
}

@Composable
private fun ServerRow(
    server: ServerProfile,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Panel(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .border(
                width = 1.dp,
                color = if (selected) BzuColors.Violet.copy(alpha = 0.55f) else Color.Transparent,
                shape = RoundedCornerShape(22.dp),
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(BzuColors.CardHi, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = server.flag, fontSize = 19.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = server.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = BzuColors.TextHi,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (selected) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = BzuColors.Mint,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        server.isExpired() -> "Trial expired · create a new config"
                        server.hasTrial -> "Trial · " + Format.trialLeft(server.remainingMs()) +
                            " · " + server.endpoint.ifBlank { "WireGuard peer" }
                        else -> server.endpoint.ifBlank { "WireGuard peer" }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        server.isExpired() -> BzuColors.Rose
                        server.hasTrial -> BzuColors.Mint.copy(alpha = 0.9f)
                        else -> BzuColors.TextLo
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (server.isSubscription) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "SUBSCRIPTION",
                        style = MaterialTheme.typography.labelSmall,
                        color = BzuColors.Cyan,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete ${server.name}",
                    tint = BzuColors.TextLo,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
