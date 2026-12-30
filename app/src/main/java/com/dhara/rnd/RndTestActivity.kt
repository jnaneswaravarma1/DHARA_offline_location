package com.dhara.rnd

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.dhara.celltowertest.BuildConfig
import com.dhara.celltowertest.R
import kotlin.concurrent.thread

/**
 * One screen to exercise Tasks 2-6. Separate from Task 1's MainActivity
 * (which is left exactly as already pushed/tested) so nothing there changes.
 *
 * Launch this from adb while developing:
 *   adb shell am start -n com.dhara.celltowertest/com.dhara.rnd.RndTestActivity
 * (It is not wired to a launcher icon on purpose, to keep Task 1's screen as
 * the app's default entry point — add a button in MainActivity to open this
 * once you're ready to test it on a device.)
 */
class RndTestActivity : AppCompatActivity() {

    // Read from local.properties (OPENCELLID_API_KEY=...), NEVER hardcoded here.
    // This repo is public, so the key must never be committed - see app/build.gradle.kts
    // and .gitignore. Sign up free at https://opencellid.org to get a key.
    private val openCellIdApiKey = BuildConfig.OPENCELLID_API_KEY

    private val towerDb = OfflineTowerDb()
    private val batteryLogger by lazy { BatteryTimingLogger(this) }
    private lateinit var txtResult: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rnd_test)
        txtResult = findViewById(R.id.txtRndResult)

        findViewById<Button>(R.id.btnTask3Load).setOnClickListener { task3Load() }
        findViewById<Button>(R.id.btnTask4Best).setOnClickListener { task4Best() }
        findViewById<Button>(R.id.btnTask2Online).setOnClickListener { task2Online() }
        findViewById<Button>(R.id.btnTask5Preview).setOnClickListener { task5Preview() }
        findViewById<Button>(R.id.btnTask6Fix).setOnClickListener { batteryLogger.markFixRequested(); show("Task 6: fix timer started.") }
        findViewById<Button>(R.id.btnTask6Done).setOnClickListener { task6Done() }

        if (!hasLocationPermission()) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.SEND_SMS), 2001
            )
        }
    }

    private fun hasLocationPermission() = ContextCompat.checkSelfPermission(
        this, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    private fun task3Load() {
        towerDb.loadSampleFromAssets(this)
        show(
            "Task 3 — sample DB loaded.\n" +
                "Rows: ${towerDb.loadedRowCount}\n" +
                "File size: ${towerDb.sourceFileSizeHuman()}\n" +
                "NOTE: this is 3 FAKE rows for wiring only, not a real snapshot.\n" +
                "Replace assets/sample_tower_db.csv with a real OpenCellID export\n" +
                "for an actual state before measuring real accuracy drop."
        )
    }

    private fun task4Best() {
        val cell = CellReader.readServingCell(this)
        val service = BestSourceLocationService(this, towerDb, onlineClient = null)
        val result = service.getBestLocation(cell, allowOnline = false)
        show(
            if (result != null) {
                "Task 4 — best-source result:\n${result.describeForTrustedCircle()}\n" +
                    "lat=${result.lat} lng=${result.lng}"
            } else {
                "Task 4 — no location available yet.\n" +
                    "Cell read: ${cell ?: "none (check permission, or load Task 3 DB first, or this exact cell id isn't in the sample DB)"}"
            }
        )
    }

    private fun task2Online() {
        if (openCellIdApiKey.isBlank()) {
            show(
                "Task 2 — no API key found.\n" +
                    "Add this line to local.properties (project root), then re-sync Gradle:\n\n" +
                    "OPENCELLID_API_KEY=your_key_here"
            )
            return
        }
        val cell = CellReader.readServingCell(this) ?: run {
            show("Task 2 — couldn't read current cell (permission or no signal)."); return
        }
        show("Task 2 — calling OpenCellID...")
        thread {
            val client = OpenCellIdClient(openCellIdApiKey)
            try {
                val placed = client.placeCell(cell.mcc ?: "", cell.mnc ?: "", cell.areaCode ?: 0, cell.cellId ?: 0)
                runOnUiThread {
                    show(
                        if (placed.lat != null) {
                            "Task 2 — OpenCellID result:\nlat=${placed.lat} lng=${placed.lng} range=${placed.range}m\n\n" +
                                "Now log this against the REAL lat/lng you're standing at with client.logResult(...) " +
                                "to build the brief's 10-place accuracy table."
                        } else {
                            "Task 2 — OpenCellID has no record for this cell. Try a different spot/cell."
                        }
                    )
                }
            } catch (e: Exception) {
                runOnUiThread { show("Task 2 — network/API error: ${e.message}") }
            }
        }
    }

    private fun task5Preview() {
        val cell = CellReader.readServingCell(this)
        val service = BestSourceLocationService(this, towerDb, onlineClient = null)
        val location = service.getBestLocation(cell, allowOnline = false)
        val sender = SmsFallbackSender(this)
        val message = sender.buildMessage(location, cell)
        show(
            "Task 5 — message that WOULD be sent (preview only, nothing sent):\n\"$message\"\n\n" +
                "SEND_SMS permission granted: ${sender.hasSmsPermission()}\n" +
                "Reminder from the brief: check Google Play's SMS-permission rules " +
                "before this is wired to an actual send button."
        )
    }

    private fun task6Done() {
        val seconds = batteryLogger.markFixReceivedAndGetSeconds()
        if (seconds == null) {
            show("Task 6 — tap 'Mark GPS fix requested' first.")
            return
        }
        batteryLogger.logRow("${Build.MANUFACTURER} ${Build.MODEL}", seconds, null)
        show("Task 6 — first-fix time: %.1f s (logged to task6_battery_timing_log.csv)".format(seconds))
    }

    private fun show(text: String) {
        txtResult.text = text
    }
}
