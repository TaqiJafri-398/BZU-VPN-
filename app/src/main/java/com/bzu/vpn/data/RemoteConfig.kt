package com.bzu.vpn.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Everything the developer can change **without shipping a new APK**.
 *
 * The file lives in the repository at `config/app.json` and is downloaded by the
 * app (see [RemoteConfigRepository]). Editing that file on github.com updates
 * every installed copy within minutes.
 */
data class RemoteConfig(
    /** Optional message shown on the home screen. Empty = no banner. */
    val announcement: String = "",
    /** How long a config created inside the app stays valid. 0 = unlimited. */
    val trialHours: Int = DEFAULT_TRIAL_HOURS,
    /** Offer the one-tap Cloudflare WARP generator. */
    val allowWarp: Boolean = true,
    /** Offer the free WireGuard servers listed below. */
    val allowFreeList: Boolean = true,
    /** Users must create/import a config before the tunnel will start. */
    val requireConfig: Boolean = true,
    /** Installs with a lower versionCode are told to update. */
    val minVersionCode: Int = 0,
    /** Where "Update" points to. */
    val updateUrl: String = DEFAULT_UPDATE_URL,
    /** Extra WireGuard configs the generator can hand out. */
    val freeServers: List<RemoteServer> = emptyList(),
    /** True once a real file has been parsed at least once. */
    val loaded: Boolean = false,
) {
    val trialMs: Long
        get() = trialHours.coerceIn(0, 24 * 365).toLong() * 3_600_000L

    companion object {
        /** 7 days — changed from 24 h; can be any value up to a year in app.json. */
        const val DEFAULT_TRIAL_HOURS = 168

        const val DEFAULT_UPDATE_URL =
            "https://github.com/TaqiJafri-398/BZU-VPN-/releases/latest"

        val FALLBACK = RemoteConfig()

        /** Never throws — malformed or partial files fall back to the defaults. */
        fun fromJson(raw: String): RemoteConfig {
            val root = JSONObject(raw)
            val servers = mutableListOf<RemoteServer>()
            val array = root.optJSONArray("freeServers") ?: JSONArray()
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val config = item.optString("config")
                if (config.isBlank()) continue
                servers.add(
                    RemoteServer(
                        name = item.optString("name").ifBlank { "Free server ${servers.size + 1}" },
                        config = config,
                    ),
                )
            }
            return RemoteConfig(
                announcement = root.optString("announcement").trim(),
                trialHours = root.optInt("trialHours", DEFAULT_TRIAL_HOURS).coerceIn(0, 24 * 365),
                allowWarp = root.optBoolean("allowWarp", true),
                allowFreeList = root.optBoolean("allowFreeList", true),
                requireConfig = root.optBoolean("requireConfig", true),
                minVersionCode = root.optInt("minVersionCode", 0).coerceAtLeast(0),
                updateUrl = root.optString("updateUrl").ifBlank { DEFAULT_UPDATE_URL },
                freeServers = servers,
                loaded = true,
            )
        }

        /** Same shape as the file, used when the app boots offline before the first fetch. */
        fun toJson(config: RemoteConfig): String = JSONObject().apply {
            put("announcement", config.announcement)
            put("trialHours", config.trialHours)
            put("allowWarp", config.allowWarp)
            put("allowFreeList", config.allowFreeList)
            put("requireConfig", config.requireConfig)
            put("minVersionCode", config.minVersionCode)
            put("updateUrl", config.updateUrl)
            put(
                "freeServers",
                JSONArray().apply {
                    config.freeServers.forEach { server ->
                        put(JSONObject().put("name", server.name).put("config", server.config))
                    }
                },
            )
        }.toString()
    }
}

data class RemoteServer(
    val name: String,
    val config: String,
)
