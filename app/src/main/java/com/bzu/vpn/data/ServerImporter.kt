package com.bzu.vpn.data

import com.bzu.vpn.model.ServerProfile
import com.bzu.vpn.util.ConfigTools

/** Turns pasted / downloaded text into one or more [ServerProfile]s. */
object ServerImporter {

    data class Outcome(
        val profiles: List<ServerProfile>,
        val error: String? = null,
        val warning: String? = null,
    )

    fun import(
        raw: String,
        nameHint: String? = null,
        source: String = ServerProfile.SOURCE_MANUAL,
    ): Outcome {
        val chunks = splitConfigs(raw)
        if (chunks.isEmpty()) {
            return Outcome(
                profiles = emptyList(),
                error = "No [Interface] section found. Paste a WireGuard .conf file.",
            )
        }

        val profiles = mutableListOf<ServerProfile>()
        val dropped = LinkedHashSet<String>()
        var firstProblem: String? = null

        chunks.forEachIndexed { index, chunk ->
            val cleaned = ConfigTools.clean(chunk)
            dropped += cleaned.droppedKeys
            if (cleaned.text.isBlank()) return@forEachIndexed

            val invalid = ConfigTools.validate(cleaned.text)
            if (invalid != null) {
                if (firstProblem == null) firstProblem = invalid
                return@forEachIndexed
            }

            val endpoint = endpointOf(cleaned.text)
            val baseName = nameHint?.takeIf { it.isNotBlank() }
                ?: endpoint.substringBefore(':').ifBlank { "WireGuard" }
            val name = if (chunks.size > 1) "$baseName #${index + 1}" else baseName

            profiles.add(ServerProfile.create(name = name, config = cleaned.text, source = source))
        }

        val warning = if (dropped.isEmpty()) {
            null
        } else {
            "Ignored unsupported options: " + dropped.joinToString(", ")
        }

        val error = if (profiles.isEmpty()) {
            firstProblem ?: "That configuration could not be used."
        } else {
            null
        }

        return Outcome(profiles = profiles, error = error, warning = warning)
    }

    private fun endpointOf(configText: String): String =
        Regex("(?im)^\\s*Endpoint\\s*=\\s*(\\S+)\\s*$")
            .find(configText)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()

    private fun splitConfigs(raw: String): List<String> {
        val text = raw.replace("\r\n", "\n").replace('\r', '\n')
        val starts = Regex("(?im)^\\s*\\[interface\\]\\s*$")
            .findAll(text)
            .map { it.range.first }
            .toList()
        if (starts.isEmpty()) return emptyList()
        if (starts.size == 1) return listOf(text)
        return starts.mapIndexed { index, start ->
            val end = if (index + 1 < starts.size) starts[index + 1] else text.length
            text.substring(start, end)
        }
    }
}
