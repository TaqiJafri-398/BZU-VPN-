package com.bzu.vpn.data

import android.content.Context
import com.bzu.vpn.model.ServerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** In-memory + on-disk list of imported WireGuard servers, exposed as state flows. */
object ServerRepository {

    private var prefs: AppPrefs? = null

    private val _servers = MutableStateFlow<List<ServerProfile>>(emptyList())
    val servers: StateFlow<List<ServerProfile>> = _servers.asStateFlow()

    private val _selectedId = MutableStateFlow<String?>(null)
    val selectedId: StateFlow<String?> = _selectedId.asStateFlow()

    data class RefreshOutcome(val updated: Int, val message: String?)

    fun init(context: Context) {
        if (prefs != null) return
        val storage = AppPrefs(context)
        prefs = storage
        val stored = storage.servers
        _servers.value = stored
        _selectedId.value = storage.selectedServerId
            ?.takeIf { id -> stored.any { it.id == id } }
            ?: stored.firstOrNull()?.id
    }

    fun selected(): ServerProfile? {
        val list = _servers.value
        if (list.isEmpty()) return null
        return list.firstOrNull { it.id == _selectedId.value } ?: list.first()
    }

    /** Adds profiles, skipping exact duplicates. Returns how many were actually added. */
    fun add(profiles: List<ServerProfile>): Int {
        if (profiles.isEmpty()) return 0
        val current = _servers.value.toMutableList()
        var added = 0
        profiles.forEach { candidate ->
            val duplicate = current.any { it.config == candidate.config }
            if (!duplicate) {
                current.add(candidate)
                added++
            }
        }
        if (added > 0) {
            commit(current)
            if (_selectedId.value == null || _servers.value.none { it.id == _selectedId.value }) {
                select(current.first().id)
            }
        }
        return added
    }

    fun remove(id: String) {
        val current = _servers.value.filterNot { it.id == id }
        commit(current)
        if (_selectedId.value == id) {
            val next = current.firstOrNull()?.id
            _selectedId.value = next
            prefs?.selectedServerId = next
        }
    }

    fun rename(id: String, name: String) {
        val current = _servers.value.map { if (it.id == id) it.copy(name = name) else it }
        commit(current)
    }

    fun select(id: String) {
        _selectedId.value = id
        prefs?.selectedServerId = id
    }

    /** Re-downloads every saved subscription link and replaces its servers. */
    suspend fun refreshSubscriptions(): RefreshOutcome = withContext(Dispatchers.IO) {
        val urls = _servers.value.mapNotNull { it.subscriptionUrl }.distinct()
        if (urls.isEmpty()) return@withContext RefreshOutcome(0, "No subscription links to refresh")

        var updated = 0
        val problems = mutableListOf<String>()
        var merged = _servers.value.toMutableList()

        urls.forEach { url ->
            val result = SubscriptionFetcher.fetch(url)
            val body = result.getOrNull()
            if (body == null) {
                val reason = result.exceptionOrNull()?.message ?: "download failed"
                problems.add("$url: $reason")
                return@forEach
            }
            val source = ServerProfile.SOURCE_URL_PREFIX + url
            val hint = url.substringAfterLast('/').substringBefore('?').ifBlank { "Subscription" }
            val outcome = ServerImporter.import(body, nameHint = hint, source = source)
            if (outcome.profiles.isEmpty()) {
                problems.add("$url: ${outcome.error ?: "no servers found"}")
                return@forEach
            }
            merged = merged.filterNot { it.source == source }.toMutableList()
            merged.addAll(outcome.profiles)
            updated += outcome.profiles.size
        }

        if (updated > 0) {
            commit(merged)
            if (merged.none { it.id == _selectedId.value }) {
                select(merged.first().id)
            }
        }

        val message = when {
            updated > 0 && problems.isEmpty() -> "Updated $updated server(s)"
            updated > 0 -> "Updated $updated server(s); ${problems.size} link(s) failed"
            else -> problems.firstOrNull() ?: "Nothing to update"
        }
        RefreshOutcome(updated, message)
    }

    /**
     * Re-applies the current trial length to configs already on the device, so
     * that changing `trialHours` in `config/app.json` immediately extends (or
     * removes the limit from) everyone's generated configs.
     *
     * Only ever extends: shortening the trial remotely does not cut short a config
     * that is already in use.
     */
    fun applyTrialPolicy(trialMs: Long): Int {
        val current = _servers.value
        if (current.isEmpty()) return 0
        var changed = 0
        val updated = current.map { profile ->
            if (profile.source != com.bzu.vpn.model.ServerProfile.SOURCE_GENERATED) return@map profile
            val target = if (trialMs <= 0L) 0L else profile.addedAt + trialMs
            val next = if (target <= 0L) 0L else maxOf(target, profile.expiresAt)
            if (next == profile.expiresAt) {
                profile
            } else {
                changed++
                profile.copy(expiresAt = next)
            }
        }
        if (changed > 0) commit(updated)
        return changed
    }

    /** Drops configs whose trial has run out. Returns how many were removed. */
    fun pruneExpired(now: Long = System.currentTimeMillis()): Int {
        val current = _servers.value
        val kept = current.filterNot { it.isExpired(now) }
        val removed = current.size - kept.size
        if (removed > 0) {
            commit(kept)
            if (kept.none { it.id == _selectedId.value }) {
                val next = kept.firstOrNull()?.id
                _selectedId.value = next
                prefs?.selectedServerId = next
            }
        }
        return removed
    }

    private fun commit(list: List<ServerProfile>) {
        _servers.value = list
        prefs?.servers = list
    }
}
