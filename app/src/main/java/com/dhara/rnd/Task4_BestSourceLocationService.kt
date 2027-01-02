package com.dhara.rnd

import android.content.Context
import android.location.LocationManager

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
        getGpsFix()?.let { return it.also(::cacheAsLastKnown) }

        currentCell?.let { cell ->
            getCellEstimate(cell, allowOnline)?.let { return it.also(::cacheAsLastKnown) }
        }

        return lastKnown
    }

    /**
     * Reads ONLY the GPS provider (never NETWORK_PROVIDER), so a result labelled
     * LIVE_GPS is genuinely from satellite GPS, never a cell/Wi-Fi-derived fix.
     *
     * Fixed 2 Jan 2027 after a code review found this method could: (a) return a
     * cached NETWORK_PROVIDER fix and still label it LIVE_GPS, and (b) stamp any
     * accepted fix with the current time, overstating freshness for a fix that
     * could be up to 2 minutes old. Both were real safety-labelling bugs for a
     * feature whose whole point is telling the Trusted Circle how the location
     * was found and how rough it is.
     */
    private fun getGpsFix(): LocationResult? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val loc = try {
            lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
        } catch (_: SecurityException) {
            null // permission not granted — caller's job to request it first
        } ?: return null

        val ageMs = System.currentTimeMillis() - loc.time
        // A fix within the last 2 minutes counts as "live"; anything older is
        // honestly labelled LAST_KNOWN instead of being passed off as current.
        val source = if (ageMs < 120_000) LocationSource.LIVE_GPS else LocationSource.LAST_KNOWN
        return LocationResult(
            source = source,
            lat = loc.latitude,
            lng = loc.longitude,
            roughAccuracyMeters = loc.accuracy.toInt().coerceAtLeast(5),
            timestampMillis = loc.time, // the fix's OWN time, never "now"
            accuracyIsAssumed = false // GPS accuracy comes from the system, it's measured
        )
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
                // 1500 m is the brief's own rough city-to-town midpoint, NOT a measurement -
                // flagged as accuracyIsAssumed so it is never shown to the user as a real number.
                // Replace once Task 3 measures a real accuracy drop against a real snapshot.
                roughAccuracyMeters = 1500,
                timestampMillis = System.currentTimeMillis(),
                accuracyIsAssumed = true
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
                    timestampMillis = System.currentTimeMillis(),
                    // If OpenCellID itself gave a range, that's a real reported value, not a guess.
                    // Only fall back to "assumed" when it gave none and we used the 1500 m default.
                    accuracyIsAssumed = placed.range == null
                )
            }
        }
        return null
    }
}
