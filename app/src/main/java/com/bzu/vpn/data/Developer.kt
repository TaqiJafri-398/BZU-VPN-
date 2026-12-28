package com.bzu.vpn.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Everything the app shows about the person who built it.
 *
 * Kept in one place so the home screen, the settings screen and the admin panel
 * can never drift apart.
 */
object Developer {

    /** Full name, as it appears in Settings. */
    const val NAME = "Muhammad Taqi"

    /** Short credit line used on the home screen. */
    const val BRAND = "Taqi Jafri"

    const val ROLE = "Developer of BZU VPN"

    const val REG_NO = "DVM-E-23-27"

    const val INSTITUTE = "Student at FVS BZU Multan"

    /** Displayed with a space so it is easy to read. */
    const val CONTACT = "0307 7982214"

    /** Same number, diallable / WhatsApp-able. */
    const val CONTACT_RAW = "03077982214"

    /** Country-coded form (wa.me requires it, without a leading +). */
    const val WHATSAPP_NUMBER = "923077982214"

    const val EMAIL = "taqijafri398@gmail.com"

    private const val DEFAULT_MESSAGE = "Assalam-o-Alaikum! I am using BZU VPN."

    fun whatsappUrl(message: String = DEFAULT_MESSAGE): String =
        "https://wa.me/$WHATSAPP_NUMBER?text=" + Uri.encode(message)

    /**
     * Opens the WhatsApp chat with the developer.
     *
     * Falls back to the dialler when no app can handle the `wa.me` link (for
     * example a phone without WhatsApp installed). Returns `false` only if
     * neither worked.
     */
    fun openWhatsApp(context: Context, message: String = DEFAULT_MESSAGE): Boolean {
        val chat = Intent(Intent.ACTION_VIEW, Uri.parse(whatsappUrl(message)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(chat)
            return true
        } catch (_: ActivityNotFoundException) {
            // fall through to the dialler
        } catch (_: SecurityException) {
            // fall through to the dialler
        }
        val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$CONTACT_RAW"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(dial)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
