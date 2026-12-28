package com.bzu.vpn.data

import android.content.Context
import com.bzu.vpn.model.ServerProfile
import org.json.JSONArray

/** Thin SharedPreferences wrapper. All VPN state (including configs) stays on the device. */
class AppPrefs(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    var servers: List<ServerProfile>
        get() {
            val raw = prefs.getString(KEY_SERVERS, null) ?: return emptyList()
            return try {
                val array = JSONArray(raw)
                buildList {
                    for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: continue
                        add(ServerProfile.fromJson(item))
                    }
                }
            } catch (t: Throwable) {
                emptyList()
            }
        }
        set(value) {
            val array = JSONArray()
            value.forEach { array.put(it.toJson()) }
            prefs.edit().putString(KEY_SERVERS, array.toString()).apply()
        }

    var selectedServerId: String?
        get() = prefs.getString(KEY_SELECTED, null)
        set(value) {
            prefs.edit().putString(KEY_SELECTED, value).apply()
        }

    var autoConnect: Boolean
        get() = prefs.getBoolean(KEY_AUTO_CONNECT, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_CONNECT, value).apply()
        }

    var splitTunnel: Boolean
        get() = prefs.getBoolean(KEY_SPLIT_TUNNEL, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SPLIT_TUNNEL, value).apply()
        }

    var excludedPackages: Set<String>
        get() = prefs.getStringSet(KEY_EXCLUDED, emptySet())?.toSet() ?: emptySet()
        set(value) {
            prefs.edit().putStringSet(KEY_EXCLUDED, value).apply()
        }

    // ---------------------------------------------------------------- shared configs

    /** https URL of the config file the developer publishes for everyone. */
    var sharedConfigUrl: String
        get() = prefs.getString(KEY_SHARED_URL, null).orEmpty()
        set(value) {
            prefs.edit().putString(KEY_SHARED_URL, value).apply()
        }

    var sharedAutoSync: Boolean
        get() = prefs.getBoolean(KEY_SHARED_AUTO, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHARED_AUTO, value).apply()
        }

    var sharedLastSyncAt: Long
        get() = prefs.getLong(KEY_SHARED_SYNCED_AT, 0L)
        set(value) {
            prefs.edit().putLong(KEY_SHARED_SYNCED_AT, value).apply()
        }

    // ---------------------------------------------------------------- admin panel

    /** True when the developer unlocked the admin panel on this device. */
    var adminSessionUnlocked: Boolean
        get() = prefs.getBoolean(KEY_ADMIN_UNLOCKED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ADMIN_UNLOCKED, value).apply()
        }

    /** GitHub token used to publish the shared config. Developer device only. */
    var publishToken: String
        get() = prefs.getString(KEY_PUBLISH_TOKEN, null).orEmpty()
        set(value) {
            prefs.edit().putString(KEY_PUBLISH_TOKEN, value).apply()
        }

    private companion object {
        const val FILE_NAME = "bzu_vpn_prefs"
        const val KEY_SERVERS = "servers"
        const val KEY_SELECTED = "selected_server"
        const val KEY_AUTO_CONNECT = "auto_connect"
        const val KEY_SPLIT_TUNNEL = "split_tunnel"
        const val KEY_EXCLUDED = "excluded_packages"
        const val KEY_SHARED_URL = "shared_config_url"
        const val KEY_SHARED_AUTO = "shared_auto_sync"
        const val KEY_SHARED_SYNCED_AT = "shared_synced_at"
        const val KEY_ADMIN_UNLOCKED = "admin_unlocked"
        const val KEY_PUBLISH_TOKEN = "publish_token"
    }
}
