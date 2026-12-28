package com.bzu.vpn.util

import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.StringReader

/**
 * Helpers that turn arbitrary `wg-quick` text into something the official WireGuard
 * Android tunnel library can parse.
 *
 * The library is deliberately strict: any key it does not understand (for example
 * `Table = off`, `PostUp = ...`, `Jc = 4` from AmneziaWG, or `Reserved = 1,2,3`)
 * makes the whole configuration invalid. Most free config files on the internet
 * contain a few of those, so they are stripped here and reported back to the user.
 */
object ConfigTools {

    private val INTERFACE_KEYS = setOf(
        "privatekey", "address", "dns", "mtu", "listenport",
        "excludedapplications", "includedapplications",
    )

    private val PEER_KEYS = setOf(
        "publickey", "presharedkey", "allowedips", "endpoint", "persistentkeepalive",
    )

    private val CANONICAL_NAMES = mapOf(
        "privatekey" to "PrivateKey",
        "address" to "Address",
        "dns" to "DNS",
        "mtu" to "MTU",
        "listenport" to "ListenPort",
        "excludedapplications" to "ExcludedApplications",
        "includedapplications" to "IncludedApplications",
        "publickey" to "PublicKey",
        "presharedkey" to "PresharedKey",
        "allowedips" to "AllowedIPs",
        "endpoint" to "Endpoint",
        "persistentkeepalive" to "PersistentKeepalive",
    )

    private const val SECTION_INTERFACE = "interface"
    private const val SECTION_PEER = "peer"

    data class Cleaned(val text: String, val droppedKeys: List<String>)

    /** Strips comments, unknown sections and unsupported keys from a wg-quick config. */
    fun clean(raw: String): Cleaned {
        val dropped = LinkedHashSet<String>()
        val out = StringBuilder()
        var section: String? = null

        raw.replace("\r\n", "\n").replace('\r', '\n').lineSequence().forEach { original ->
            var line = original
            val commentIndex = line.indexOf('#')
            if (commentIndex >= 0) line = line.substring(0, commentIndex)
            line = line.trim()
            if (line.isEmpty()) return@forEach

            if (line.startsWith("[")) {
                when (line.lowercase()) {
                    "[interface]" -> {
                        section = SECTION_INTERFACE
                        out.append("[Interface]\n")
                    }
                    "[peer]" -> {
                        section = SECTION_PEER
                        out.append("\n[Peer]\n")
                    }
                    else -> dropped.add(line)
                }
                return@forEach
            }

            val separator = line.indexOf('=')
            if (separator < 0) {
                dropped.add(line.take(32))
                return@forEach
            }

            val key = line.substring(0, separator).trim().lowercase()
            val value = line.substring(separator + 1).trim()
            val allowed = when (section) {
                SECTION_INTERFACE -> INTERFACE_KEYS
                SECTION_PEER -> PEER_KEYS
                else -> emptySet()
            }

            if (key in allowed && value.isNotEmpty()) {
                out.append(CANONICAL_NAMES[key] ?: key).append(" = ").append(value).append('\n')
            } else {
                dropped.add(key)
            }
        }

        val text = out.toString().trim()
        return Cleaned(if (text.isEmpty()) "" else "$text\n", dropped.toList())
    }

    /** Parses the text exactly like the tunnel backend will; returns an error message or null. */
    fun validate(configText: String): String? {
        val text = configText.trim()
        if (text.isEmpty()) return "The configuration is empty."
        if (!text.contains("[Interface]", ignoreCase = true)) return "Missing the [Interface] section."
        if (!text.contains("PrivateKey", ignoreCase = true)) return "Missing the PrivateKey line."
        if (!text.contains("[Peer]", ignoreCase = true)) return "Missing the [Peer] section."
        if (!text.contains("Endpoint", ignoreCase = true)) return "Missing the Endpoint line."
        return try {
            Config.parse(BufferedReader(StringReader(text)))
            null
        } catch (e: Exception) {
            val message = e.message?.trim().orEmpty()
            if (message.isEmpty()) {
                "This does not look like a valid WireGuard configuration."
            } else {
                "Invalid configuration: $message"
            }
        }
    }

    /**
     * Adds `ExcludedApplications` to the [Interface] section so the tunnel library
     * passes them to `VpnService.Builder.addDisallowedApplication`.
     */
    fun withExcludedApplications(configText: String, packages: Set<String>): String {
        if (packages.isEmpty()) return configText
        val lines = configText.lines().toMutableList()
        val index = lines.indexOfFirst { it.trim().equals("[Interface]", ignoreCase = true) }
        if (index < 0) return configText
        lines.add(index + 1, "ExcludedApplications = " + packages.sorted().joinToString(", "))
        return lines.joinToString("\n")
    }
}
