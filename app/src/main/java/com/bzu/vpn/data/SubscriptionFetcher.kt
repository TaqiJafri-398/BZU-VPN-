package com.bzu.vpn.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI

/**
 * Downloads a plain-text WireGuard configuration (or a "subscription" file that
 * contains several of them) from a user supplied https:// link.
 *
 * HTTP is rejected on purpose: the response contains a private key.
 */
object SubscriptionFetcher {

    private const val TIMEOUT_MS = 20_000

    suspend fun fetch(url: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = URI(url.trim())
            require(uri.scheme.equals("https", ignoreCase = true)) {
                "Only https:// links are supported"
            }
            val connection = (uri.toURL().openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", "BZU-VPN/1.0 (Android)")
                setRequestProperty("Accept", "text/plain, */*")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) throw IllegalStateException("Server returned HTTP $code")
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                if (body.isBlank()) throw IllegalStateException("The server returned an empty response")
                body
            } finally {
                connection.disconnect()
            }
        }
    }
}
