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
 * "Done when" (cannot be met by this code alone): cell placing works in
 * aeroplane mode with a REAL snapshot, and its real file size is known.
 * Swap in the real CSV and that becomes true automatically — no code change.
 */
class OfflineTowerDb {

    private data class Key(val mcc: String, val mnc: String, val lac: Int, val cellId: Long)
    private val table = HashMap<Key, Pair<Double, Double>>()
    var loadedRowCount = 0
        private set
    var sourceFileSizeBytes = 0L
        private set

    /** Loads the bundled sample from assets/. Replace with loadFromFile() for a real snapshot. */
    fun loadSampleFromAssets(context: Context) {
        context.assets.open("sample_tower_db.csv").bufferedReader().use { reader ->
            parse(reader.readLines())
        }
        sourceFileSizeBytes = context.assets.openFd("sample_tower_db.csv").length
    }

    /** Loads a real downloaded snapshot (e.g. OpenCellID CSV export) from device storage. */
    fun loadFromFile(path: String) {
        val file = java.io.File(path)
        sourceFileSizeBytes = file.length()
        parse(file.readLines())
    }

    private fun parse(lines: List<String>) {
        table.clear()
        loadedRowCount = 0
        lines.drop(1).forEach { line -> // drop header row
            val cols = line.split(",")
            if (cols.size >= 6) {
                val key = Key(cols[0].trim(), cols[1].trim(), cols[2].trim().toInt(), cols[3].trim().toLong())
                table[key] = cols[4].trim().toDouble() to cols[5].trim().toDouble()
                loadedRowCount++
            }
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
