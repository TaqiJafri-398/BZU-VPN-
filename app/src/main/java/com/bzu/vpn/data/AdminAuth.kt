package com.bzu.vpn.data

import java.security.MessageDigest

/**
 * Developer sign-in for the in-app admin panel.
 *
 * The password is not stored in the APK in plain text — only its SHA-256 digest
 * is embedded, and the comparison is constant-time. This is a deterrent against
 * casual snooping, not real security: anyone who disassembles the APK can find
 * the digest and brute-force a weak password. Treat the admin panel as "only
 * people who know the password get the convenience features", nothing more.
 */
object AdminAuth {

    const val ADMIN_EMAIL = "taqijafri398@gmail.com"

    /** SHA-256 of the developer password. */
    private const val PASSWORD_SHA256 =
        "758c582d983a4c3da10aac71171fa989c7a239f193da3212d711b4e67238a79c"

    /** Wrong passwords allowed before the form locks itself for a while. */
    const val MAX_ATTEMPTS = 5

    /** How long the form stays locked after too many failures. */
    const val COOLDOWN_MS = 30_000L

    fun verify(email: String, password: String): Boolean {
        val emailOk = email.trim().equals(ADMIN_EMAIL, ignoreCase = true)
        return emailOk && constantTimeEquals(sha256(password), PASSWORD_SHA256)
    }

    fun normalizeEmail(email: String): String = email.trim().lowercase()

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        val builder = StringBuilder(digest.size * 2)
        digest.forEach { byte ->
            val value = byte.toInt() and 0xFF
            builder.append(HEX[value ushr 4]).append(HEX[value and 0x0F])
        }
        return builder.toString()
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (index in a.indices) {
            diff = diff or (a[index].code xor b[index].code)
        }
        return diff == 0
    }

    private const val HEX = "0123456789abcdef"
}
