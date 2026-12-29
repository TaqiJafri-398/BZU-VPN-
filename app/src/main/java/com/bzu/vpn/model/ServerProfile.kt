package com.bzu.vpn.model

import org.json.JSONObject
import java.util.UUID

/**
 * A single imported WireGuard configuration together with the metadata the UI needs.
 *
 * The raw `[Interface]` / `[Peer]` text is kept verbatim (after sanitising) so the
 * official WireGuard tunnel library can parse it directly.
 */
data class ServerProfile(
    val id: String,
    val name: String,
    val flag: String,
    val config: String,
    val addedAt: Long,
    val source: String = SOURCE_MANUAL,
    /** When this config stops working (trial). 0 = never expires. */
    val expiresAt: Long = 0L,
) {
    /** `host:port` of the peer, used for display and quick sanity checks. */
    val endpoint: String
        get() = ENDPOINT_REGEX.find(config)?.groupValues?.getOrNull(1)?.trim().orEmpty()

    val isSubscription: Boolean
        get() = source.startsWith(SOURCE_URL_PREFIX)

    /** True for servers that came from the developer's live config file. */
    val isShared: Boolean
        get() = source == SOURCE_REMOTE

    /** True when the config was generated in the app with a trial period. */
    val hasTrial: Boolean
        get() = expiresAt > 0L

    fun remainingMs(now: Long = System.currentTimeMillis()): Long =
        if (expiresAt <= 0L) Long.MAX_VALUE else (expiresAt - now).coerceAtLeast(0L)

    fun isExpired(now: Long = System.currentTimeMillis()): Boolean =
        expiresAt in 1L..now

    val subscriptionUrl: String?
        get() = if (isSubscription) source.removePrefix(SOURCE_URL_PREFIX) else null

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("flag", flag)
        put("config", config)
        put("addedAt", addedAt)
        put("source", source)
        put("expiresAt", expiresAt)
    }

    companion object {
        const val SOURCE_MANUAL = "manual"
        const val SOURCE_FILE = "file"
        /** Published by the developer in config/app.json. */
        const val SOURCE_REMOTE = "remote"

        /** Generated inside the app (Cloudflare WARP or the developer's free list). */
        const val SOURCE_GENERATED = "generated"
        const val SOURCE_URL_PREFIX = "url:"

        private val ENDPOINT_REGEX = Regex("(?im)^\\s*Endpoint\\s*=\\s*(\\S+)\\s*$")

        fun fromJson(json: JSONObject): ServerProfile = ServerProfile(
            id = json.optString("id").ifBlank { UUID.randomUUID().toString() },
            name = json.optString("name", "WireGuard"),
            flag = json.optString("flag", "\uD83C\uDF10"),
            config = json.optString("config"),
            addedAt = json.optLong("addedAt", 0L),
            source = json.optString("source", SOURCE_MANUAL),
            expiresAt = json.optLong("expiresAt", 0L),
        )

        fun create(
            name: String,
            config: String,
            source: String = SOURCE_MANUAL,
            flag: String = "\uD83C\uDF10",
            expiresAt: Long = 0L,
        ): ServerProfile = ServerProfile(
            id = UUID.randomUUID().toString(),
            name = name,
            flag = flag,
            config = config,
            addedAt = System.currentTimeMillis(),
            source = source,
            expiresAt = expiresAt,
        )
    }
}
