package com.dhara.rnd

import android.content.Context

/**
 * R&D Task 3 — "Offline tower database."
 * Brief: bundle/download a tower snapshot for one state so Task 2 works with
 * no internet; measure file size and the accuracy drop versus online.
 *
 * STATUS: loader is ready and works. The bundled `sample_tower_db.csv` is
 * THREE MADE-UP ROWS for wiring/testing only — it is NOT a real tower
 * database and will NOT place a real phone correctly. The brief itself
 * leaves "which tower database" as an open decision (OpenCellID licence,
 * snapshot size per state) — someone needs to download the real snapshot
 * from opencellid.org (requires their free account) and replace this file,
 * or point `loadFromFile` at it.
 *
 * Fixed 2 Jan 2027 after a code review found the parser assumed a 6-column
 * (mcc,mnc,lac,cellid,lat,lng) layout that does NOT match OpenCellID's real
 * downloadable export. OpenCellID's actual cell_towers.csv has 14 columns,
 * NO header row, and longitude BEFORE latitude:
 *   radio,mcc,net,area,cell,unit,lon,lat,range,samples,changeable,created,updated,averageSignal
 * (mcc=index1, net/mnc=2, area/lac=3, cell/cellid=4, lon=6, lat=7.)
 * This parser now reads that real layout. The bundled sample file was
 * rewritten to match it (with a header, since it's our own demo file, not
 * a real OpenCellID download) — loadFromFile() defaults to NO header, since
 * that's how OpenCellID's real file actually ships.
 *
 * "Done when" (cannot be met by this code alone): cell placing works in
 * aeroplane mode with a REAL snapshot, and its real file size is known.
 * Swap in the real CSV and that becomes true automatically — no code change.
 */
class OfflineTowerDb {

    private data class Key(val mcc: String, val mnc: String, val lac: Int, val cellId: Long)
    private val table = HashMap<Key, Pair<Double, Double>>()
    var loadedRowCount = 0
        private set
    var skippedRowCount = 0
        private set
    var sourceFileSizeBytes = 0L
        private set

    /** Loads the bundled sample from assets/ (our own demo file, has a header row). */
    fun loadSampleFromAssets(context: Context) {
        context.assets.open("sample_tower_db.csv").bufferedReader().use { reader ->
            parse(reader.readLines(), hasHeader = true)
        }
        sourceFileSizeBytes = context.assets.openFd("sample_tower_db.csv").length
    }

    /**
     * Loads a real downloaded snapshot (OpenCellID's own cell_towers.csv export)
     * from device storage. [hasHeader] defaults to false because OpenCellID's real
     * file has no header row — set it true only for a file you know has one.
     */
    fun loadFromFile(path: String, hasHeader: Boolean = false) {
        val file = java.io.File(path)
        sourceFileSizeBytes = file.length()
        parse(file.readLines(), hasHeader)
    }

    /** Column layout: radio,mcc,net,area,cell,unit,lon,lat,range,samples,changeable,created,updated,averageSignal */
    private fun parse(lines: List<String>, hasHeader: Boolean) {
        table.clear()
        loadedRowCount = 0
        skippedRowCount = 0
        val dataLines = if (hasHeader) lines.drop(1) else lines
        dataLines.forEach { line ->
            if (line.isBlank()) return@forEach
            val cols = line.split(",")
            if (cols.size < 8) {
                skippedRowCount++
                return@forEach
            }
            val lac = cols[3].trim().toIntOrNull()
            val cellId = cols[4].trim().toLongOrNull()
            val lon = cols[6].trim().toDoubleOrNull()
            val lat = cols[7].trim().toDoubleOrNull()
            if (lac == null || cellId == null || lon == null || lat == null) {
                skippedRowCount++
                return@forEach
            }
            val key = Key(mcc = cols[1].trim(), mnc = cols[2].trim(), lac = lac, cellId = cellId)
            table[key] = lat to lon
            loadedRowCount++
        }
    }

    /** Pure offline lookup — no network call, works in aeroplane mode. */
    fun place(mcc: String, mnc: String, lac: Int, cellId: Long): Pair<Double, Double>? =
        table[Key(mcc, mnc, lac, cellId)]

    fun sourceFileSizeHuman(): String {
        val kb = sourceFileSizeBytes / 1024.0
        return if (kb < 1024) "%.1f KB".format(kb) else "%.1f MB".format(kb / 1024.0)
    }
}
