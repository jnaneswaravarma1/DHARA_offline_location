package com.dhara.rnd

/**
 * Plain data shared across tasks 1-4: one reading of "which cell is the phone on".
 * Produced by Task 1's reader, consumed by Tasks 2-4.
 */
data class CellSnapshot(
    val networkType: String,   // "GSM" | "LTE" | "5G NR"
    val mcc: String?,
    val mnc: String?,
    val areaCode: Int?,        // LAC (GSM/WCDMA) or TAC (LTE/NR)
    val cellId: Long?,         // CID (GSM/LTE) or NCI (5G) — Long because NCI can exceed Int range
    val isServing: Boolean
)

/** Where a location result came from, and how rough it is. Used by Task 4. */
enum class LocationSource { LIVE_GPS, CELL_TOWER, LAST_KNOWN }

data class LocationResult(
    val source: LocationSource,
    val lat: Double,
    val lng: Double,
    val roughAccuracyMeters: Int,
    val timestampMillis: Long,
    /**
     * True when [roughAccuracyMeters] is our own guess (e.g. the brief's rough
     * city-to-town placeholder), not a value actually measured or reported by
     * the location source itself. Added 2 Jan 2027 after a code review flagged
     * that a hardcoded guess was being shown to the user as if it were a real
     * measurement — this must never happen for a safety feature.
     */
    val accuracyIsAssumed: Boolean = false
) {
    /** Exactly the kind of label the brief asks for: "within about 1 km, from cell towers". */
    fun describeForTrustedCircle(): String {
        val assumedNote = if (accuracyIsAssumed) " (assumed, not yet measured)" else ""
        return when (source) {
            LocationSource.LIVE_GPS -> "Exact location (GPS), accurate to ~${roughAccuracyMeters} m"
            LocationSource.CELL_TOWER -> "Approximate location, within ~${roughAccuracyMeters} m$assumedNote, from cell towers"
            LocationSource.LAST_KNOWN -> "Last known location (not live), was accurate to ~${roughAccuracyMeters} m$assumedNote"
        }
    }
}
