package com.bzu.vpn.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI

/**
 * Downloads `config/app.json` from the project repository.
 *
 * This is the "live updates" channel: editing that file on github.com changes the
 * announcement, the trial length, the free server list, or forces an update —
 * for every installed copy — without publishing a new APK.
 *
 * The last good copy is cached on the device, so the app still behaves correctly
 * when it starts without a connection.
 */
object RemoteConfigRepository {

    const val OWNER = "TaqiJafri-398"
    const val REPO = "BZU-VPN-"
    const val PATH = "config/app.json"
    const val BRANCH = "main"

    const val DEFAULT_URL = "https://raw.githubusercontent.com/$OWNER/$REPO/$BRANCH/$PATH"

    private const val TIMEOUT_MS = 20_000
    private const val AUTO_SYNC_INTERVAL_MS = 15L * 60L * 1000L

    private var prefs: AppPrefs? = null

    private val _config = MutableStateFlow(RemoteConfig.FALLBACK)
    val config: StateFlow<RemoteConfig> = _config.asStateFlow()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _lastSyncAt = MutableStateFlow(0L)
    val lastSyncAt: StateFlow<Long> = _lastSyncAt.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val storage = AppPrefs(context.applicationContext)
        prefs = storage
        _lastSyncAt.value = storage.remoteLastSyncAt
        val cached = storage.remoteConfigCache
        if (cached.isNotBlank()) {
            runCatching { RemoteConfig.fromJson(cached) }.getOrNull()?.let { parsed ->
                _config.value = parsed
                ServerRepository.applyTrialPolicy(parsed.trialMs)
            }
        }
    }

    var url: String
        get() = prefs?.remoteConfigUrl?.takeIf { it.isNotBlank() } ?: DEFAULT_URL
        set(value) {
            prefs?.remoteConfigUrl = value.trim().ifBlank { DEFAULT_URL }
        }

    fun shouldAutoSync(): Boolean =
        System.currentTimeMillis() - _lastSyncAt.value > AUTO_SYNC_INTERVAL_MS

    /** Returns a message that is safe to show in a snackbar. Never throws. */
    suspend fun sync(force: Boolean = false): String = withContext(Dispatchers.IO) {
        val target = url
        _syncing.value = true
        try {
            val body = fetchText(withCacheBuster(target))
            val parsed = RemoteConfig.fromJson(body)
            _config.value = parsed
            ServerRepository.applyTrialPolicy(parsed.trialMs)
            _lastError.value = null
            val now = System.currentTimeMillis()
            _lastSyncAt.value = now
            prefs?.let { storage ->
                storage.remoteConfigCache = body
                storage.remoteLastSyncAt = now
            }
            when {
                parsed.freeServers.isNotEmpty() ->
                    "Live config updated · ${parsed.freeServers.size} free server(s) available"
                else -> "Live config updated"
            }
        } catch (t: Throwable) {
            val reason = t.message ?: t.javaClass.simpleName
            _lastError.value = reason
            if (force) "Could not reach the update server: $reason" else "Offline — using the last saved settings"
        } finally {
            _syncing.value = false
        }
    }

    private fun withCacheBuster(target: String): String {
        val separator = if (target.contains('?')) "&" else "?"
        return "$target${separator}t=${System.currentTimeMillis()}"
    }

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
            setRequestProperty("Accept", "application/json, text/plain, */*")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            if (text.isBlank()) throw IllegalStateException("The server returned an empty file")
            return text
        } finally {
            connection.disconnect()
        }
    }
}
