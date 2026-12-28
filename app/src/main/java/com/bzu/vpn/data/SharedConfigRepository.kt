package com.bzu.vpn.data

import android.content.Context
import android.util.Base64
import com.bzu.vpn.model.ServerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI

/**
 * "Servers for everyone" — the config file the developer publishes so that a
 * freshly installed app has something to connect to without importing anything.
 *
 * Reading is a plain `GET` on a public https URL (see [DEFAULT_URL]). Writing is
 * done by the admin panel through the GitHub contents API with a personal access
 * token that only the developer's device holds.
 */
object SharedConfigRepository {

    const val OWNER = "TaqiJafri-398"
    const val REPO = "BZU-VPN-"
    const val PATH = "servers/shared.conf"
    const val BRANCH = "main"

    /** Public URL every install reads. Change it in the admin panel if you fork. */
    const val DEFAULT_URL =
        "https://raw.githubusercontent.com/$OWNER/$REPO/$BRANCH/$PATH"

    /** Auto-sync at most this often when the app is opened. */
    private const val AUTO_SYNC_INTERVAL_MS = 30L * 60L * 1000L

    private const val TIMEOUT_MS = 20_000

    private var prefs: AppPrefs? = null

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _lastSyncAt = MutableStateFlow(0L)
    val lastSyncAt: StateFlow<Long> = _lastSyncAt.asStateFlow()

    private val _sharedCount = MutableStateFlow(0)
    val sharedCount: StateFlow<Int> = _sharedCount.asStateFlow()

    private class HttpFailure(val code: Int, message: String) : Exception(message)

    fun init(context: Context) {
        if (prefs != null) return
        val storage = AppPrefs(context)
        prefs = storage
        _lastSyncAt.value = storage.sharedLastSyncAt
        _sharedCount.value = ServerRepository.servers.value.count { it.isShared }
    }

    var url: String
        get() = prefs?.sharedConfigUrl?.takeIf { it.isNotBlank() } ?: DEFAULT_URL
        set(value) {
            prefs?.sharedConfigUrl = value.trim().ifBlank { DEFAULT_URL }
        }

    var autoSync: Boolean
        get() = prefs?.sharedAutoSync ?: true
        set(value) {
            prefs?.sharedAutoSync = value
        }

    /** GitHub token used only for publishing; lives on the developer's device. */
    var publishToken: String
        get() = prefs?.publishToken.orEmpty()
        set(value) {
            prefs?.publishToken = value.trim()
        }

    fun shouldAutoSync(): Boolean {
        if (!autoSync) return false
        return System.currentTimeMillis() - _lastSyncAt.value > AUTO_SYNC_INTERVAL_MS
    }

    /**
     * Downloads the shared config file and replaces the previously synced servers.
     * Never throws: the message it returns is safe to show in a snackbar.
     */
    suspend fun sync(force: Boolean = false): String = withContext(Dispatchers.IO) {
        val target = url
        _syncing.value = true
        try {
            val body = fetchText(withCacheBuster(target))
            val names = namesIn(body)
            val outcome = ServerImporter.import(
                body,
                nameHint = "BZU Free",
                source = ServerProfile.SOURCE_SHARED,
            )
            val profiles = outcome.profiles
            if (profiles.isEmpty()) {
                "No shared config published yet"
            } else {
                val named = profiles.mapIndexed { index, profile ->
                    val custom = names.getOrNull(index)?.takeIf { it.isNotBlank() }
                    if (custom != null) profile.copy(name = custom) else profile
                }
                ServerRepository.replaceShared(named)
                _sharedCount.value = named.size
                val now = System.currentTimeMillis()
                _lastSyncAt.value = now
                prefs?.sharedLastSyncAt = now
                if (force) "Synced ${named.size} shared server(s)" else "${named.size} shared server(s) ready"
            }
        } catch (t: Throwable) {
            "Could not check for shared servers: ${t.message ?: t.javaClass.simpleName}"
        } finally {
            _syncing.value = false
        }
    }

    /**
     * Pushes [configText] to GitHub so that every install picks it up.
     * Returns a human readable result; throws nothing.
     */
    suspend fun publish(configText: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val token = publishToken
            check(token.isNotBlank()) {
                "Add your GitHub publish token first — it can only be stored on this device."
            }
            val trimmed = configText.trim()
            check(trimmed.isNotEmpty()) { "Paste a config or load a .conf file first." }

            ServerImporter.import(trimmed, nameHint = "BZU Free", source = ServerProfile.SOURCE_SHARED)
                .let { outcome ->
                    check(outcome.profiles.isNotEmpty()) {
                        outcome.error ?: "That config could not be parsed."
                    }
                }

            val sha = remoteSha(token)
            val payload = JSONObject().apply {
                put("message", "Update shared WireGuard config (BZU VPN admin)")
                put("content", Base64.encodeToString(trimmed.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
                put("branch", BRANCH)
                if (!sha.isNullOrBlank()) put("sha", sha)
            }
            request("PUT", contentsUrl(), token, payload.toString())
            "Published! Users receive it on their next check."
        }
    }

    private fun contentsUrl(): String =
        "https://api.github.com/repos/$OWNER/$REPO/contents/$PATH?ref=$BRANCH"

    private fun remoteSha(token: String): String? = try {
        val json = JSONObject(request("GET", contentsUrl(), token, null))
        json.optString("sha").takeIf { it.isNotBlank() }
    } catch (failure: HttpFailure) {
        if (failure.code == 404) null else throw failure
    }

    private fun withCacheBuster(target: String): String {
        val separator = if (target.contains('?')) "&" else "?"
        return "$target${separator}t=${System.currentTimeMillis()}"
    }

    private fun namesIn(body: String): List<String> =
        Regex("(?im)^\\s*#\\s*name\\s*:\\s*(.+)$")
            .findAll(body)
            .map { it.groupValues[1].trim() }
            .toList()

    private fun fetchText(target: String): String {
        val uri = URI(target)
        require(uri.scheme.equals("https", ignoreCase = true)) {
            "Only https:// links are supported"
        }
        val connection = (uri.toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "BZU-VPN (Android)")
            setRequestProperty("Accept", "text/plain, */*")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw HttpFailure(code, "HTTP $code")
            if (text.isBlank()) throw IllegalStateException("The server returned an empty file")
            return text
        } finally {
            connection.disconnect()
        }
    }

    private fun request(method: String, target: String, token: String?, body: String?): String {
        val connection = (URI(target).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "BZU-VPN-Admin")
            if (!token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw HttpFailure(code, describe(code, text))
            return text
        } finally {
            connection.disconnect()
        }
    }

    private fun describe(code: Int, body: String): String {
        val apiMessage = runCatching { JSONObject(body).optString("message") }.getOrNull()
        val detail = apiMessage?.takeIf { it.isNotBlank() } ?: "HTTP $code"
        return when (code) {
            401 -> "GitHub rejected the token ($detail)"
            403 -> "The token is not allowed to write here ($detail)"
            404 -> "Repository or file not found ($detail)"
            409, 422 -> "GitHub refused the update ($detail)"
            else -> "GitHub error $code: $detail"
        }
    }
}
