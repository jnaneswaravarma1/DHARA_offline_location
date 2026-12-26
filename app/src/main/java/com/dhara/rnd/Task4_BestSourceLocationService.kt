package com.dhara.rnd

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock

/**
 * R&D Task 4 — "Best-source location service."
 * Brief: one service returning the best fix available — live GPS, else cell
 * estimate, else last known — each labelled with its source and rough
 * accuracy in metres.
 *
 * STATUS: code ready. Uses the platform LocationManager directly (not Google
 * Play's FusedLocationProvider) on purpose, since Fused needs internet for
 * its Wi-Fi/cell parts per the brief's own table — this keeps the offline
 * path genuinely offline.
 *
 * "Done when" (needs the real app's SOS flow, not just this class): the SOS
 * flow shows a location in all three cases, each labelled. This class gives
 * you that labelled result; wiring it into an actual SOS screen is a
 * separate, later step.
 */
class BestSourceLocationService(
    private val context: Context,
    private val towerDb: OfflineTowerDb,
    private val onlineClient: OpenCellIdClient? // null = skip the online attempt (offline-first)
) {

    private var lastKnown: LocationResult? = null

    /** Call this whenever a fresh result is obtained, so it becomes tomorrow's "last known". */
    fun cacheAsLastKnown(result: LocationResult) {
        lastKnown = result
    }

    /**
     * Best-first: live GPS (if a recent fix exists) -> cell-tower estimate -> last known.
     * Never blocks on network; the OpenCellID path is attempted only if [onlineClient] is
     * supplied AND [allowOnline] is true, so this can be called in airplane mode safely.
     */
    fun getBestLocation(currentCell: CellSnapshot?, allowOnline: Boolean = false): LocationResult? {
        getLiveGps()?.let { return it.also(::cacheAsLastKnown) }

        currentCell?.let { cell ->
            getCellEstimate(cell, allowOnline)?.let { return it.also(::cacheAsLastKnown) }
        }

        return lastKnown
    }

    private fun getLiveGps(): LocationResult? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        var best: Location? = null
        for (p in providers) {
            try {
                val loc = lm.getLastKnownLocation(p) ?: continue
                // Only trust a fix from the last 2 minutes as "live" per this service's definition.
                val ageMs = SystemClock.elapsedRealtimeNanos() / 1_000_000 -
                    (loc.elapsedRealtimeNanos / 1_000_000)
                if (ageMs < 120_000 && (best == null || loc.accuracy < best!!.accuracy)) {
                    best = loc
                }
            } catch (_: SecurityException) {
                // permission not granted — caller's job to request it first
            }
        }
        return best?.let {
            LocationResult(
                source = LocationSource.LIVE_GPS,
                lat = it.latitude,
                lng = it.longitude,
                roughAccuracyMeters = it.accuracy.toInt().coerceAtLeast(5),
                timestampMillis = System.currentTimeMillis()
            )
        }
    }

    private fun getCellEstimate(cell: CellSnapshot, allowOnline: Boolean): LocationResult? {
        val mcc = cell.mcc ?: return null
        val mnc = cell.mnc ?: return null
        val lac = cell.areaCode ?: return null
        val cid = cell.cellId ?: return null

        // Offline first.
        towerDb.place(mcc, mnc, lac, cid)?.let { (lat, lng) ->
            return LocationResult(
                source = LocationSource.CELL_TOWER,
                lat = lat, lng = lng,
                roughAccuracyMeters = 1500, // brief's rough city-to-town midpoint; replace once Task 3 measures a real drop
                timestampMillis = System.currentTimeMillis()
            )
        }

        // Online fallback, only if explicitly allowed (i.e. not actually offline right now).
        if (allowOnline && onlineClient != null) {
            val placed = onlineClient.placeCell(mcc, mnc, lac, cid)
            if (placed.lat != null && placed.lng != null) {
                return LocationResult(
                    source = LocationSource.CELL_TOWER,
                    lat = placed.lat, lng = placed.lng,
                    roughAccuracyMeters = placed.range ?: 1500,
                    timestampMillis = System.currentTimeMillis()
                )
            }
        }
        return null
    }
}
