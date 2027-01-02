package com.dhara.rnd

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * R&D Task 2 — "Place a cell with a tower database."
 * Brief: use an online service (OpenCellID) to turn a cell id into a lat/long,
 * and measure how far off it is from the real spot at 10 places.
 *
 * STATUS: code ready, first real calls made. Fixed 2 Jan 2027 after a code
 * review pointed out a real gap: every response lacking lat/lon was being
 * silently treated as "no record", with no way to tell that apart from an
 * invalid key, bad parameters, or a rate limit — which would look identical
 * on screen. This version surfaces OpenCellID's own HTTP status and message
 * text instead of guessing, and adds [verifyWithKnownReference] so the key
 * and network path can be checked against a cell independent of wherever
 * you're standing.
 */
class OpenCellIdClient(private val apiKey: String) {

    enum class PlaceStatus {
        FOUND,        // lat/lon returned
        NO_RECORD,    // OpenCellID responded normally but has nothing for this cell
        API_ERROR,    // bad key/params/rate limit/server error - not a coverage gap
        NETWORK_ERROR // couldn't even reach OpenCellID (no internet, timeout, DNS, etc.)
    }

    /** Result of placing one cell. [rawMessage] carries OpenCellID's own wording, or the network error text, for diagnosis. */
    data class PlacedCell(
        val lat: Double?,
        val lng: Double?,
        val range: Int?,
        val status: PlaceStatus,
        val rawMessage: String? = null
    )

    /**
     * Blocking network call — call this from a background thread/coroutine, never
     * the main thread. mnc/mcc/lac/cellId come straight from a CellSnapshot (Task 1).
     */
    fun placeCell(mcc: String, mnc: String, lac: Int, cellId: Long): PlacedCell {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(
                "https://opencellid.org/cell/get" +
                    "?key=$apiKey&mcc=$mcc&mnc=$mnc&lac=$lac&cellid=$cellId&format=json"
            )
            conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                val friendly = when (code) {
                    400 -> "Bad request — check mcc/mnc/lac/cellid values"
                    401 -> "Invalid API key"
                    403 -> "Key needs whitelisting, or access denied"
                    429 -> "Daily request limit exceeded"
                    500 -> "OpenCellID server error"
                    503 -> "Too many requests right now — try again later"
                    else -> "HTTP $code"
                }
                return PlacedCell(
                    null, null, null, PlaceStatus.API_ERROR,
                    if (errBody.isNotBlank()) "$friendly: ${errBody.take(200)}" else friendly
                )
            }

            val body = conn.inputStream.bufferedReader().readText()
            val json = JSONObject(body)
            if (json.has("lat") && json.has("lon")) {
                PlacedCell(
                    lat = json.getDouble("lat"),
                    lng = json.getDouble("lon"),
                    range = json.optInt("range", -1).takeIf { it >= 0 },
                    status = PlaceStatus.FOUND
                )
            } else {
                // A 200 OK with no lat/lon can mean "not in the database" OR a soft
                // error OpenCellID sent back inside a 200 response. Surface whatever
                // text it actually gave instead of assuming which one this is.
                val rawMsg = listOf("error", "err", "message", "msg")
                    .firstNotNullOfOrNull { key -> json.optString(key, "").takeIf { it.isNotBlank() } }
                    ?: body.take(200)
                PlacedCell(null, null, null, PlaceStatus.NO_RECORD, rawMsg)
            }
        } catch (e: Exception) {
            PlacedCell(null, null, null, PlaceStatus.NETWORK_ERROR, e.message)
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Calls a long-standing, publicly documented OpenCellID example cell
     * (mcc=250, mnc=99, lac=0, cellid=29513 — used in OpenCellID's own
     * published API examples for years) that is independent of wherever
     * you're physically standing. If THIS comes back FOUND, your key and
     * network path are fine and a "no record" on your own cell is a real
     * coverage gap. If THIS fails too, the problem is the key/setup, not
     * your location.
     */
    fun verifyWithKnownReference(): PlacedCell =
        placeCell(mcc = "250", mnc = "99", lac = 0, cellId = 29513)

    /** Haversine distance in metres — the "error in metres" column the brief asks for. */
    fun distanceMeters(realLat: Double, realLng: Double, estLat: Double, estLng: Double): Double {
        val r = 6371000.0 // Earth radius, metres
        val dLat = Math.toRadians(estLat - realLat)
        val dLng = Math.toRadians(estLng - realLng)
        val a = Math.sin(dLat / 2).let { it * it } +
            Math.cos(Math.toRadians(realLat)) * Math.cos(Math.toRadians(estLat)) *
            Math.sin(dLng / 2).let { it * it }
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return r * c
    }

    /**
     * Appends one row to task2_accuracy_log.csv in app-private storage.
     * Call this once per real-world test spot (brief wants 10 rows minimum).
     * NOTE: the column layout changed on 2 Jan 2027 to add status/message —
     * rows written before that date (if any) had fewer columns.
     */
    fun logResult(
        context: Context,
        placeName: String,
        realLat: Double,
        realLng: Double,
        placed: PlacedCell
    ) {
        val file = File(context.filesDir, "task2_accuracy_log.csv")
        if (!file.exists()) {
            file.writeText("place,real_lat,real_lng,est_lat,est_lng,error_metres,status,opencellid_message\n")
        }
        val errorM = if (placed.lat != null && placed.lng != null) {
            "%.1f".format(distanceMeters(realLat, realLng, placed.lat, placed.lng))
        } else "NA"
        val safeMsg = (placed.rawMessage ?: "").replace(",", ";").replace("\n", " ")
        file.appendText(
            "$placeName,$realLat,$realLng,${placed.lat ?: ""},${placed.lng ?: ""},$errorM,${placed.status},$safeMsg\n"
        )
    }
}
