package com.dhara.rnd

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

/**
 * R&D Task 5 — "SMS fallback."
 * Brief: when there's no data, send the location to the Trusted Circle (and
 * server) by SMS — GPS coordinates if available, otherwise the raw cell id
 * for the server to place later.
 *
 * STATUS: code ready, NOT yet tested on a real device/SIM.
 *
 * IMPORTANT — the brief itself flags this: "Check the Google Play SMS
 * permission rules before building this." SEND_SMS is one of Google Play's
 * restricted permissions — an app using it must be a default SMS/dialer app
 * OR go through Play Console's permissions declaration form, or the app will
 * be rejected at review. This is a real blocker to raise with the mentor
 * BEFORE this ships, not something this code can resolve.
 *
 * "Done when" (needs a real SIM + real send): an SOS with data off still
 * delivers a location by SMS in a test. That test is on you; this class only
 * provides the sending logic.
 */
class SmsFallbackSender(private val context: Context) {

    fun hasSmsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Builds the message body. GPS coords if we have them (exact), otherwise
     * raw cell id so the server can place it later — exactly as the brief says.
     */
    fun buildMessage(location: LocationResult?, cell: CellSnapshot?): String {
        return when {
            location != null -> "DHARA SOS. ${location.describeForTrustedCircle()}. " +
                "Lat:${location.lat},Lng:${location.lng}"
            cell != null -> "DHARA SOS. No GPS fix. Cell: MCC=${cell.mcc} MNC=${cell.mnc} " +
                "Area=${cell.areaCode} CellId=${cell.cellId}. Server will estimate location."
            else -> "DHARA SOS. No location information available."
        }
    }

    /**
     * Sends the SMS. Caller must have already requested SEND_SMS permission
     * and must have decided this really is the no-data fallback path.
     * Returns true if SmsManager accepted the send request (not proof of delivery).
     */
    fun sendFallbackSms(toPhoneNumber: String, location: LocationResult?, cell: CellSnapshot?): Boolean {
        if (!hasSmsPermission()) return false
        val message = buildMessage(location, cell)
        return try {
            @Suppress("DEPRECATION")
            val smsManager = SmsManager.getDefault()
            val parts = smsManager.divideMessage(message)
            smsManager.sendMultipartTextMessage(toPhoneNumber, null, parts, null, null)
            true
        } catch (e: Exception) {
            false
        }
    }
}
