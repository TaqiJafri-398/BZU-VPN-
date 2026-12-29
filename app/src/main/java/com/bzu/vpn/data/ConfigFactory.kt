package com.bzu.vpn.data

import com.bzu.vpn.model.ServerProfile
import com.wireguard.crypto.KeyPair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Creates WireGuard configurations inside the app, so the user never has to touch
 * a `.conf` file.
 *
 * Two sources:
 *  * [cloudflareWarp] — registers a free, anonymous WARP device with Cloudflare's
 *    public API and builds the matching WireGuard profile. This is the same
 *    registration the browser tools (wgcf, lanrat/wireguard-warp-generator) do,
 *    just performed by the phone.
 *  * [fromRemote] — takes one of the configs the developer lists in
 *    `config/app.json` (see [RemoteConfig.freeServers]).
 *
 * Every generated profile carries a trial expiry so the app can show a countdown
 * and stop using it once it runs out.
 */
object ConfigFactory {

    private const val WARP_REGISTER_URL = "https://api.cloudflareclient.com/v0a737/reg"

    private const val DEFAULT_ENDPOINT = "engage.cloudflareclient.com:2408"

    private const val TIMEOUT_MS = 25_000

    /** Cloudflare accepts several device types; the first working one wins. */
    private val DEVICE_TYPES = listOf("Android", "Linux")

    suspend fun cloudflareWarp(trialMs: Long): Result<ServerProfile> =
        withContext(Dispatchers.IO) { runCatching { registerWarp(trialMs) } }

    /** Builds a profile from one entry of the developer's free-server list. */
    fun fromRemote(server: RemoteServer, trialMs: Long): Result<ServerProfile> = runCatching {
        val outcome = ServerImporter.import(
            raw = server.config,
            nameHint = server.name,
            source = ServerProfile.SOURCE_GENERATED,
        )
        val profile = outcome.profiles.firstOrNull()
            ?: throw IllegalStateException(outcome.error ?: "That server config is not usable.")
        profile.copy(expiresAt = expiryFor(trialMs))
    }

    private fun registerWarp(trialMs: Long): ServerProfile {
        var lastFailure: Throwable? = null
        DEVICE_TYPES.forEach { deviceType ->
            try {
                return registerWarpOnce(trialMs, deviceType)
            } catch (t: Throwable) {
                lastFailure = t
            }
        }
        throw lastFailure ?: IllegalStateException("Cloudflare did not answer")
    }

    private fun registerWarpOnce(trialMs: Long, deviceType: String): ServerProfile {
        val keyPair = KeyPair()
        val privateKey = keyPair.privateKey.toBase64()
        val publicKey = keyPair.publicKey.toBase64()

        val payload = JSONObject().apply {
            put("key", publicKey)
            put("install_id", "")
            put("warp_enabled", true)
            put("tos", isoTimestamp())
            put("type", deviceType)
            put("locale", "en_US")
        }

        val body = postJson(WARP_REGISTER_URL, payload.toString())
        val root = JSONObject(body)
        if (root.optBoolean("success", true).not()) {
            throw IllegalStateException(errorMessage(root) ?: "Cloudflare refused the registration")
        }

        val warpConfig = root.optJSONObject("config")
            ?: throw IllegalStateException("Cloudflare did not return a tunnel configuration")
        val peers: JSONArray = warpConfig.optJSONArray("peers")
            ?: throw IllegalStateException("Cloudflare did not return any peer")
        val peer = peers.optJSONObject(0)
            ?: throw IllegalStateException("Cloudflare did not return any peer")

        val peerKey = peer.optString("public_key").trim()
        if (peerKey.isBlank()) throw IllegalStateException("Cloudflare did not return a peer key")

        val endpoint = peer.optJSONObject("endpoint")
            ?.optString("host")
            ?.trim()
            ?.takeIf { it.isNotBlank() && it.contains(':') }
            ?: DEFAULT_ENDPOINT

        val addresses = warpConfig.optJSONObject("interface")?.optJSONObject("addresses")
        val v4 = addresses?.optString("v4")?.trim().orEmpty()
        val v6 = addresses?.optString("v6")?.trim().orEmpty()
        val addressLine = listOfNotNull(
            v4.takeIf { it.isNotBlank() }?.let { "$it/32" },
            v6.takeIf { it.isNotBlank() }?.let { "$it/128" },
        ).joinToString(", ")
        if (addressLine.isBlank()) {
            throw IllegalStateException("Cloudflare did not assign a tunnel address")
        }

        val configText = buildString {
            appendLine("[Interface]")
            appendLine("PrivateKey = $privateKey")
            appendLine("Address = $addressLine")
            appendLine("DNS = 1.1.1.1, 1.0.0.1")
            appendLine("MTU = 1280")
            appendLine()
            appendLine("[Peer]")
            appendLine("PublicKey = $peerKey")
            appendLine("AllowedIPs = 0.0.0.0/0, ::/0")
            appendLine("Endpoint = $endpoint")
            appendLine("PersistentKeepalive = 25")
        }

        val outcome = ServerImporter.import(
            raw = configText,
            nameHint = "Cloudflare WARP",
            source = ServerProfile.SOURCE_GENERATED,
        )
        val profile = outcome.profiles.firstOrNull()
            ?: throw IllegalStateException(outcome.error ?: "The generated config was rejected")
        return profile.copy(expiresAt = expiryFor(trialMs))
    }

    private fun expiryFor(trialMs: Long): Long =
        if (trialMs <= 0L) 0L else System.currentTimeMillis() + trialMs

    private fun isoTimestamp(): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date())
    }

    private fun errorMessage(root: JSONObject): String? {
        root.optJSONArray("errors")?.optJSONObject(0)?.let { first ->
            val message = first.optString("message")
            if (message.isNotBlank()) return message
        }
        return root.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
    }

    private fun postJson(target: String, body: String): String {
        val uri = URI(target)
        val connection = (uri.toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "okhttp/3.12.1")
            setRequestProperty("CF-Client-Version", "a-6.10-2158")
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = runCatching {
                    val root = JSONObject(text)
                    errorMessage(root)
                }.getOrNull()
                throw IllegalStateException(
                    when (code) {
                        403, 429 -> "Cloudflare is rate-limiting this network — try again in a minute"
                        else -> detail ?: "Cloudflare returned HTTP $code"
                    },
                )
            }
            if (text.isBlank()) throw IllegalStateException("Cloudflare returned an empty response")
            return text
        } finally {
            connection.disconnect()
        }
    }
}
