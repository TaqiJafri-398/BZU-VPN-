package com.bzu.vpn.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bzu.vpn.data.AdminAuth
import com.bzu.vpn.data.AppPrefs
import com.bzu.vpn.data.Developer
import com.bzu.vpn.data.ServerImporter
import com.bzu.vpn.data.ServerRepository
import com.bzu.vpn.data.SharedConfigRepository
import com.bzu.vpn.model.ServerProfile
import com.bzu.vpn.ui.components.Panel
import com.bzu.vpn.ui.components.SectionLabel
import com.bzu.vpn.ui.theme.BzuColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Developer-only panel.
 *
 * Two jobs:
 *  1. publish a WireGuard config so that every install of the app can simply tap
 *     connect — no import needed,
 *  2. keep the publish token and the config URL on this device only.
 */
@Composable
fun AdminPanelDialog(
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { AppPrefs(context.applicationContext) }

    var unlocked by remember { mutableStateOf(prefs.adminSessionUnlocked) }
    var email by remember { mutableStateOf(AdminAuth.ADMIN_EMAIL) }
    var password by remember { mutableStateOf("") }
    var loginError by remember { mutableStateOf<String?>(null) }
    var attempts by remember { mutableStateOf(0) }
    var lockedUntil by remember { mutableStateOf(0L) }

    var configText by remember { mutableStateOf("") }
    var token by remember { mutableStateOf(SharedConfigRepository.publishToken) }
    var remoteUrl by remember { mutableStateOf(SharedConfigRepository.url) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    val sharedCount by SharedConfigRepository.sharedCount.collectAsStateWithLifecycle()
    val lastSyncAt by SharedConfigRepository.lastSyncAt.collectAsStateWithLifecycle()

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                }.getOrNull()
            }
            busy = false
            if (text.isNullOrBlank()) {
                statusIsError = true
                status = "Could not read that file."
            } else {
                configText = text
                statusIsError = false
                status = "Loaded ${text.length} characters from the file."
            }
        }
    }

    fun attemptUnlock() {
        val now = System.currentTimeMillis()
        if (now < lockedUntil) {
            val seconds = ((lockedUntil - now) / 1000L) + 1L
            loginError = "Too many attempts. Try again in ${seconds}s."
            return
        }
        if (AdminAuth.verify(email, password)) {
            prefs.adminSessionUnlocked = true
            unlocked = true
            loginError = null
            attempts = 0
            password = ""
            status = null
            return
        }
        attempts += 1
        password = ""
        if (attempts >= AdminAuth.MAX_ATTEMPTS) {
            attempts = 0
            lockedUntil = now + AdminAuth.COOLDOWN_MS
            loginError = "Too many attempts. Locked for 30 seconds."
        } else {
            loginError = "Wrong email or password (${AdminAuth.MAX_ATTEMPTS - attempts} tries left)."
        }
    }

    fun validate() {
        val outcome = ServerImporter.import(
            configText,
            nameHint = "BZU Free",
            source = ServerProfile.SOURCE_SHARED,
        )
        if (outcome.profiles.isEmpty()) {
            statusIsError = true
            status = outcome.error ?: "That config could not be parsed."
        } else {
            statusIsError = false
            status = "Valid — ${outcome.profiles.size} server(s) found."
        }
    }

    fun publish() {
        if (busy) return
        scope.launch {
            busy = true
            statusIsError = false
            status = "Publishing to GitHub…"
            val result = SharedConfigRepository.publish(configText)
            result.fold(
                onSuccess = { message ->
                    val synced = SharedConfigRepository.sync(force = true)
                    statusIsError = false
                    status = "$message\n$synced"
                },
                onFailure = { failure ->
                    statusIsError = true
                    status = failure.message ?: "Publishing failed."
                },
            )
            busy = false
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.92f),
            shape = RoundedCornerShape(26.dp),
            color = BzuColors.Ink,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(BzuColors.CardHi, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = if (unlocked) "🛠" else "🔒", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.size(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (unlocked) "Admin panel" else "Developer sign-in",
                            style = MaterialTheme.typography.titleLarge,
                            color = BzuColors.TextHi,
                        )
                        Text(
                            text = if (unlocked) {
                                "Publish servers for every BZU VPN user"
                            } else {
                                "Reserved for ${Developer.NAME}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = BzuColors.TextLo,
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text(text = "Close", color = BzuColors.TextMid)
                    }
                }

                Spacer(Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (!unlocked) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                loginError = null
                            },
                            label = { Text("Gmail") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                loginError = null
                            },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val problem = loginError
                        if (problem != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = problem,
                                style = MaterialTheme.typography.bodySmall,
                                color = BzuColors.Rose,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { attemptUnlock() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BzuColors.Violet),
                        ) {
                            Text(text = "Unlock admin panel")
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "The password is checked against a SHA-256 hash inside the app. " +
                                "There is no server round-trip, and your token never leaves this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BzuColors.TextLo,
                        )
                    } else {
                        SectionLabel("Servers for everyone")
                        Spacer(Modifier.height(8.dp))
                        Panel(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (sharedCount > 0) {
                                    "$sharedCount shared server(s) live right now"
                                } else {
                                    "Nothing published yet"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = BzuColors.TextHi,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Last checked ${agoLabel(lastSyncAt)} · every install downloads " +
                                    "this file automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BzuColors.TextLo,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        if (!busy) {
                                            scope.launch {
                                                busy = true
                                                val result = SharedConfigRepository.sync(force = true)
                                                busy = false
                                                statusIsError = false
                                                status = result
                                                onMessage(result)
                                            }
                                        }
                                    },
                                    enabled = !busy,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BzuColors.Cyan),
                                ) {
                                    Text(text = if (busy) "Working…" else "Check now")
                                }
                                TextButton(onClick = {
                                    val removed = ServerRepository.removeShared()
                                    statusIsError = false
                                    status = "Removed $removed shared server(s) from this device"
                                }) {
                                    Text(text = "Remove from device", color = BzuColors.TextMid)
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))
                        SectionLabel("Publish a config")
                        Spacer(Modifier.height(8.dp))
                        Panel(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Paste a WireGuard .conf or load one from storage. Users get it on " +
                                    "their next check and can just tap connect.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BzuColors.TextLo,
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = configText,
                                onValueChange = { configText = it },
                                placeholder = { Text("[Interface]\nPrivateKey = …") },
                                minLines = 5,
                                maxLines = 10,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { filePicker.launch(arrayOf("*/*")) },
                                    enabled = !busy,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BzuColors.Violet),
                                ) {
                                    Text(text = "Load .conf file")
                                }
                                TextButton(onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val pasted = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
                                        ?.getItemAt(0)?.coerceToText(context)?.toString()
                                    if (pasted.isNullOrBlank()) {
                                        statusIsError = true
                                        status = "The clipboard is empty."
                                    } else {
                                        configText = pasted
                                        statusIsError = false
                                        status = "Pasted ${pasted.length} characters."
                                    }
                                }) {
                                    Text(text = "Paste", color = BzuColors.Cyan)
                                }
                                TextButton(onClick = { validate() }) {
                                    Text(text = "Validate", color = BzuColors.TextMid)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = { publish() },
                                enabled = !busy && configText.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BzuColors.Mint),
                            ) {
                                Text(text = if (busy) "Publishing…" else "Publish to all users")
                            }
                        }

                        Spacer(Modifier.height(18.dp))
                        SectionLabel("GitHub publish token")
                        Spacer(Modifier.height(8.dp))
                        Panel(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Fine-grained token for ${SharedConfigRepository.OWNER}/" +
                                    "${SharedConfigRepository.REPO} with “Contents: Read and write”. " +
                                    "Stored only on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BzuColors.TextLo,
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = token,
                                onValueChange = { token = it },
                                label = { Text("github_pat_…") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        SharedConfigRepository.publishToken = token
                                        statusIsError = false
                                        status = if (token.isBlank()) {
                                            "Token cleared"
                                        } else {
                                            "Token saved on this device"
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BzuColors.Violet),
                                ) {
                                    Text(text = "Save token")
                                }
                                TextButton(onClick = {
                                    token = ""
                                    SharedConfigRepository.publishToken = ""
                                    status = "Token cleared"
                                    statusIsError = false
                                }) {
                                    Text(text = "Clear", color = BzuColors.TextMid)
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))
                        SectionLabel("Config URL (advanced)")
                        Spacer(Modifier.height(8.dp))
                        Panel(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = remoteUrl,
                                onValueChange = { remoteUrl = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        SharedConfigRepository.url = remoteUrl
                                        remoteUrl = SharedConfigRepository.url
                                        statusIsError = false
                                        status = "Saved. Users will read ${SharedConfigRepository.url}"
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BzuColors.Violet),
                                ) {
                                    Text(text = "Save URL")
                                }
                                TextButton(onClick = {
                                    remoteUrl = SharedConfigRepository.DEFAULT_URL
                                }) {
                                    Text(text = "Default", color = BzuColors.TextMid)
                                }
                            }
                        }

                        val currentStatus = status
                        if (currentStatus != null) {
                            Spacer(Modifier.height(14.dp))
                            Panel(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = currentStatus,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (statusIsError) BzuColors.Rose else BzuColors.Mint,
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    prefs.adminSessionUnlocked = false
                                    unlocked = false
                                    password = ""
                                    loginError = null
                                    status = null
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BzuColors.CardHi),
                            ) {
                                Text(text = "Lock panel")
                            }
                            TextButton(onClick = onDismiss) {
                                Text(text = "Done", color = BzuColors.TextMid)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Signed in as ${AdminAuth.ADMIN_EMAIL} · ${Developer.NAME} · " +
                                Developer.REG_NO,
                            style = MaterialTheme.typography.bodySmall,
                            color = BzuColors.TextLo,
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

private fun agoLabel(timestamp: Long): String {
    if (timestamp <= 0L) return "never"
    val minutes = (System.currentTimeMillis() - timestamp) / 60_000L
    return when {
        minutes < 1L -> "just now"
        minutes < 60L -> "$minutes min ago"
        minutes < 1_440L -> "${minutes / 60L} h ago"
        else -> "${minutes / 1_440L} d ago"
    }
}
