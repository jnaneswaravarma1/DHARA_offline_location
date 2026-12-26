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
 * STATUS: code ready. NOT yet run — needs:
 *   1. Your own OpenCellID API key (sign up free at opencellid.org — the brief
 *      itself leaves "which tower database" as an open decision, so this uses
 *      OpenCellID as the example the brief names, not a final choice).
 *   2. 10 real-world visits with a phone to log real vs estimated location —
 *      that is physical field work only you can do.
 *
 * This class does the network call + the distance math; it does not invent
 * any accuracy numbers.
 */
class OpenCellIdClient(private val apiKey: String) {

    /** Result of placing one cell: null lat/lng if OpenCellID has no record for it. */
    data class PlacedCell(val lat: Double?, val lng: Double?, val range: Int?)

    /**
     * Blocking network call — call this from a background thread/coroutine, never
     * the main thread. mnc/mcc/lac/cellId come straight from a CellSnapshot (Task 1).
     */
    fun placeCell(mcc: String, mnc: String, lac: Int, cellId: Long): PlacedCell {
        val url = URL(
            "https://opencellid.org/cell/get" +
                "?key=$apiKey&mcc=$mcc&mnc=$mnc&lac=$lac&cellid=$cellId&format=json"
        )
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        return try {
            val body = conn.inputStream.bufferedReader().readText()
            val json = JSONObject(body)
            if (json.has("lat") && json.has("lon")) {
                PlacedCell(
                    lat = json.getDouble("lat"),
                    lng = json.getDouble("lon"),
                    range = json.optInt("range", -1).takeIf { it >= 0 }
                )
            } else {
                // OpenCellID returns {"error":"...", "errorCode": 404} when it has no record
                PlacedCell(null, null, null)
            }
        } finally {
            conn.disconnect()
        }
    }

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
            file.writeText("place,real_lat,real_lng,est_lat,est_lng,error_metres\n")
        }
        val errorM = if (placed.lat != null && placed.lng != null) {
            "%.1f".format(distanceMeters(realLat, realLng, placed.lat, placed.lng))
        } else "NO_RECORD"
        file.appendText("$placeName,$realLat,$realLng,${placed.lat ?: ""},${placed.lng ?: ""},$errorM\n")
    }
}
