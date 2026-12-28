package com.bzu.vpn.ui

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bzu.vpn.data.ServerImporter
import com.bzu.vpn.data.SubscriptionFetcher
import com.bzu.vpn.model.ServerProfile
import com.bzu.vpn.ui.theme.BzuColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MODE_PASTE = 0
private const val MODE_LINK = 1

@Composable
fun AddServerDialog(
    onDismiss: () -> Unit,
    onImported: (ServerImporter.Outcome) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(MODE_PASTE) }
    var configText by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val accept: (ServerImporter.Outcome) -> Unit = { outcome ->
        busy = false
        if (outcome.profiles.isEmpty()) {
            error = outcome.error ?: "That configuration could not be imported."
        } else {
            onImported(outcome)
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            error = null
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (raw.isNullOrBlank()) {
                busy = false
                error = "That file could not be read."
                return@launch
            }
            accept(
                ServerImporter.import(
                    raw = raw,
                    nameHint = displayName(context, uri),
                    source = ServerProfile.SOURCE_FILE,
                ),
            )
        }
    }

    fun importFromLink() {
        val trimmed = link.trim()
        if (trimmed.isEmpty()) {
            error = "Paste an https link first."
            return
        }
        scope.launch {
            busy = true
            error = null
            val result = SubscriptionFetcher.fetch(trimmed)
            val body = result.getOrNull()
            if (body == null) {
                busy = false
                error = result.exceptionOrNull()?.message ?: "The link could not be downloaded."
                return@launch
            }
            val hint = trimmed.substringAfterLast('/').substringBefore('?').ifBlank { "Subscription" }
            accept(
                ServerImporter.import(
                    raw = body,
                    nameHint = hint,
                    source = ServerProfile.SOURCE_URL_PREFIX + trimmed,
                ),
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Add server") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeChip("Paste config", selected = mode == MODE_PASTE) { mode = MODE_PASTE }
                    ModeChip("https link", selected = mode == MODE_LINK) { mode = MODE_LINK }
                }
                Spacer(Modifier.height(12.dp))

                if (mode == MODE_PASTE) {
                    OutlinedTextField(
                        value = configText,
                        onValueChange = { configText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 150.dp, max = 240.dp),
                        placeholder = {
                            Text(
                                text = "[Interface]\nPrivateKey = …\nAddress = 10.0.0.2/32\nDNS = 1.1.1.1\n\n" +
                                    "[Peer]\nPublicKey = …\nEndpoint = server:51820\nAllowedIPs = 0.0.0.0/0, ::/0",
                                style = MaterialTheme.typography.bodySmall,
                                color = BzuColors.TextLo,
                            )
                        },
                        label = { Text("WireGuard configuration") },
                        shape = RoundedCornerShape(14.dp),
                    )
                    Row {
                        TextButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val pasted = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
                                ?.getItemAt(0)?.coerceToText(context)?.toString()
                            if (pasted.isNullOrBlank()) error = "The clipboard is empty." else {
                                configText = pasted
                                error = null
                            }
                        }) {
                            Text(text = "Paste", color = BzuColors.Cyan)
                        }
                        TextButton(onClick = { filePicker.launch(arrayOf("*/*")) }) {
                            Text(text = "Choose .conf file", color = BzuColors.Cyan)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = link,
                        onValueChange = { link = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(text = "https://example.com/wg.conf") },
                        label = { Text("Subscription or config link") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "The link must return plain text with one or more WireGuard configurations. " +
                            "It is saved so you can refresh it later.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BzuColors.TextLo,
                    )
                }

                val currentError = error
                if (currentError != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = currentError,
                        style = MaterialTheme.typography.bodySmall,
                        color = BzuColors.Rose,
                    )
                }
                if (busy) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (mode == MODE_PASTE) {
                        accept(ServerImporter.import(configText))
                    } else {
                        importFromLink()
                    }
                },
                enabled = !busy,
            ) {
                Text(text = "Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel", color = BzuColors.TextMid)
            }
        },
    )
}

@Composable
private fun ModeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        modifier = Modifier
            .background(
                color = if (selected) BzuColors.Violet.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.05f),
                shape = RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) BzuColors.TextHi else BzuColors.TextLo,
    )
}

private fun displayName(context: Context, uri: Uri): String? {
    val fromResolver = runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex("_display_name")
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()
    val name = fromResolver ?: uri.lastPathSegment?.substringAfterLast('/')
    return name?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
}
