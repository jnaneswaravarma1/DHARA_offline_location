package com.dhara.celltowertest

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoWcdma
import android.telephony.CellInfoCdma
import android.telephony.CellInfoNr
import android.telephony.CellIdentityNr
import android.telephony.CellSignalStrengthNr
import android.telephony.TelephonyManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.dhara.rnd.BatteryTimingLogger
import com.dhara.rnd.BestSourceLocationService
import com.dhara.rnd.CellReader
import com.dhara.rnd.OfflineTowerDb
import com.dhara.rnd.OpenCellIdClient
import com.dhara.rnd.SmsFallbackSender
import kotlin.concurrent.thread

/**
 * DHARA R&D — Task 1: read serving + neighbour cell towers offline.
 *
 * No internet and no GPS are used here. This only reads what the SIM/modem
 * already knows: operator (MCC/MNC), area code (LAC/TAC), cell id (CID) and
 * signal strength, for GSM, LTE and 5G — the three network types named in
 * the brief. WCDMA and CDMA are also read, as a harmless extra, but they are
 * not required by the brief.
 *
 * iPhone equivalent: not possible. iOS does not expose raw cell id to apps.
 */
class MainActivity : AppCompatActivity() {

    private val requiredPermissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.READ_PHONE_STATE
    )
    private val permissionRequestCode = 1001

    private lateinit var txtStatus: TextView
    private lateinit var txtResult: TextView

    // Read from local.properties (OPENCELLID_API_KEY=...), NEVER hardcoded here.
    // This repo is public, so the key must never be committed - see app/build.gradle.kts and .gitignore.
    private val openCellIdApiKey = BuildConfig.OPENCELLID_API_KEY
    private val towerDb = OfflineTowerDb()
    private val batteryLogger by lazy { BatteryTimingLogger(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        txtStatus = findViewById(R.id.txtStatus)
        txtResult = findViewById(R.id.txtResult)
        val btnRead: Button = findViewById(R.id.btnRead)

        btnRead.setOnClickListener {
            if (hasAllPermissions()) {
                readCellInfo()
            } else {
                ActivityCompat.requestPermissions(this, requiredPermissions, permissionRequestCode)
            }
        }

        findViewById<Button>(R.id.btnTask2Online).setOnClickListener { task2Online() }
        findViewById<Button>(R.id.btnTask2Verify).setOnClickListener { task2VerifyKey() }
        findViewById<Button>(R.id.btnTask3Load).setOnClickListener { task3Load() }
        findViewById<Button>(R.id.btnTask4Best).setOnClickListener { task4Best() }
        findViewById<Button>(R.id.btnTask5Preview).setOnClickListener { task5Preview() }
        findViewById<Button>(R.id.btnTask6Fix).setOnClickListener {
            batteryLogger.markFixRequested()
            txtResult.text = "Task 6: fix timer started. Tap 'Fix received now' once Task 4/GPS gets a fix."
        }
        findViewById<Button>(R.id.btnTask6Done).setOnClickListener { task6Done() }
        findViewById<Button>(R.id.btnTask6BatteryStart).setOnClickListener { task6StartBattery() }
        findViewById<Button>(R.id.btnTask6BatteryEnd).setOnClickListener { task6EndBattery() }
    }

    private fun hasAllPermissions(): Boolean =
        requiredPermissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == permissionRequestCode) {
            if (hasAllPermissions()) {
                readCellInfo()
            } else {
                Toast.makeText(
                    this,
                    "Location + Phone permission are required to read cell towers.",
                    Toast.LENGTH_LONG
                ).show()
                txtStatus.text = "Status: permission denied"
            }
        }
    }

    @Suppress("DEPRECATION") // some fields differ by API level; kept simple for an R&D test screen
    private fun readCellInfo() {
        val tm = getSystemService(TELEPHONY_SERVICE) as TelephonyManager

        if (!hasAllPermissions()) {
            txtStatus.text = "Status: missing permission"
            return
        }

        val cellInfoList: List<CellInfo>? = try {
            tm.allCellInfo
        } catch (se: SecurityException) {
            txtStatus.text = "Status: SecurityException reading cell info"
            null
        }

        if (cellInfoList.isNullOrEmpty()) {
            txtStatus.text = "Status: read OK, but list is EMPTY " +
                "(note phone model + Android version — some OEMs restrict this)"
            txtResult.text = "No cell info returned.\n\nDevice: ${Build.MANUFACTURER} ${Build.MODEL}\n" +
                "Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
            return
        }

        val sb = StringBuilder()
        sb.append("Device: ${Build.MANUFACTURER} ${Build.MODEL}\n")
        sb.append("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n")
        sb.append("Cells found: ${cellInfoList.size}\n")
        sb.append("------------------------------------\n")

        cellInfoList.forEachIndexed { index, cell ->
            sb.append("Cell #${index + 1}  [${if (cell.isRegistered) "SERVING" else "neighbour"}]\n")
            sb.append(describeCell(cell))
            sb.append("------------------------------------\n")
        }

        txtResult.text = sb.toString()
        txtStatus.text = "Status: OK — ${cellInfoList.size} cell(s) read, data/GPS not required for this step"
    }

    // Brief requires GSM, LTE and 5G explicitly — those three are handled below.
    // WCDMA and CDMA are NOT in the brief; kept only as a harmless extra for older
    // SIMs, clearly labelled "(extra, not in brief)" so nothing is mistaken for a
    // doc requirement.
    @Suppress("DEPRECATION", "NewApi")
    private fun describeCell(cell: CellInfo): String {
        return when (cell) {
            is CellInfoGsm -> {
                val id = cell.cellIdentity
                val ss = cell.cellSignalStrength
                "Type: GSM\n" +
                    "MCC/MNC: ${id.mccString ?: "?"}/${id.mncString ?: "?"}\n" +
                    "LAC: ${safe(id.lac)}  CID: ${safe(id.cid)}\n" +
                    "Signal: ${ss.dbm} dBm (ASU ${ss.asuLevel})\n"
            }
            is CellInfoLte -> {
                val id = cell.cellIdentity
                val ss = cell.cellSignalStrength
                "Type: LTE\n" +
                    "MCC/MNC: ${id.mccString ?: "?"}/${id.mncString ?: "?"}\n" +
                    "TAC: ${safe(id.tac)}  CID: ${safe(id.ci)}\n" +
                    "Signal: ${ss.dbm} dBm (ASU ${ss.asuLevel})\n"
            }
            is CellInfoNr -> {
                // 5G. Requires Android 10 (API 29)+; on older phones this branch
                // is simply never reached since the OS won't return a CellInfoNr.
                val id = cell.cellIdentity as CellIdentityNr
                val ss = cell.cellSignalStrength as CellSignalStrengthNr
                "Type: 5G NR\n" +
                    "MCC/MNC: ${id.mccString ?: "?"}/${id.mncString ?: "?"}\n" +
                    "TAC: ${safe(id.tac)}  NCI (cell id): ${id.nci}\n" +
                    "Signal: ${ss.dbm} dBm\n"
            }
            is CellInfoWcdma -> {
                val id = cell.cellIdentity
                val ss = cell.cellSignalStrength
                "Type: WCDMA (extra, not in brief)\n" +
                    "MCC/MNC: ${id.mccString ?: "?"}/${id.mncString ?: "?"}\n" +
                    "LAC: ${safe(id.lac)}  CID: ${safe(id.cid)}\n" +
                    "Signal: ${ss.dbm} dBm (ASU ${ss.asuLevel})\n"
            }
            is CellInfoCdma -> {
                val id = cell.cellIdentity
                val ss = cell.cellSignalStrength
                "Type: CDMA (extra, not in brief)\n" +
                    "BaseStation/Network/System id: ${id.basestationId}/${id.networkId}/${id.systemId}\n" +
                    "Signal: ${ss.dbm} dBm\n"
            }
            else -> {
                "Type: ${cell.javaClass.simpleName} (unhandled type)\n" +
                    "Raw: $cell\n"
            }
        }
    }

    private fun safe(value: Int): String =
        if (value == Int.MAX_VALUE || value == -1) "unknown" else value.toString()

    // ---------------------------------------------------------------------
    // Tasks 2-6, on the same screen as Task 1 (previously only reachable via
    // adb on a separate RndTestActivity; that activity still exists and
    // still works, but is no longer needed for day-to-day testing).
    // ---------------------------------------------------------------------

    /**
     * Task 2 — gets the phone's own GPS lat/lon first (this is "your location"),
     * then asks OpenCellID what it thinks the current cell tower's location is,
     * and saves BOTH to task2_accuracy_log.csv automatically. No typing needed.
     */
    private fun task2Online() {
        if (openCellIdApiKey.isBlank()) {
            txtResult.text = "Task 2 — no API key found.\n" +
                "Add this line to local.properties (project root), then re-sync Gradle:\n\n" +
                "OPENCELLID_API_KEY=your_key_here"
            return
        }
        if (!hasAllPermissions()) {
            ActivityCompat.requestPermissions(this, requiredPermissions, permissionRequestCode)
            txtResult.text = "Task 2 — requesting location/phone permission. Tap the button again once granted."
            return
        }
        val cell = CellReader.readServingCell(this)
        if (cell == null) {
            txtResult.text = "Task 2 — couldn't read current cell (permission or no signal)."
            return
        }
        txtResult.text = "Task 2 — getting your GPS location (can take up to 20s, works best outdoors)..."
        getOneShotGpsLocation(20_000) { location ->
            if (location == null) {
                txtResult.text = "Task 2 — couldn't get a GPS fix (try again outdoors, with Location turned on in phone settings)."
                return@getOneShotGpsLocation
            }
            val realLat = location.latitude
            val realLng = location.longitude
            txtResult.text = "Task 2 — got your location (lat=$realLat, lng=$realLng). Calling OpenCellID..."
            thread {
                val client = OpenCellIdClient(openCellIdApiKey)
                try {
                    val placed = client.placeCell(cell.mcc ?: "", cell.mnc ?: "", cell.areaCode ?: 0, cell.cellId ?: 0)
                    client.logResult(this, "auto-logged", realLat, realLng, placed)
                    runOnUiThread {
                        val placedLat = placed.lat
                        val placedLng = placed.lng
                        txtResult.text = when {
                            placedLat != null && placedLng != null -> {
                                val errorM = client.distanceMeters(realLat, realLng, placedLat, placedLng)
                                "Task 2 — SAVED to task2_accuracy_log.csv\n" +
                                    "Your GPS location: lat=$realLat lng=$realLng\n" +
                                    "OpenCellID estimate: lat=${placed.lat} lng=${placed.lng} range=${placed.range}m\n" +
                                    "Error: %.1f m".format(errorM)
                            }
                            placed.status == OpenCellIdClient.PlaceStatus.API_ERROR -> {
                                "Task 2 — SAVED (your GPS location only; OpenCellID returned an ERROR, not a coverage gap)\n" +
                                    "Your GPS location: lat=$realLat lng=$realLng\n" +
                                    "OpenCellID said: ${placed.rawMessage}\n" +
                                    "This is NOT the same as 'no record' — fix this first (check key/params) before visiting more spots. " +
                                    "Try 'Verify OpenCellID key' below to confirm."
                            }
                            placed.status == OpenCellIdClient.PlaceStatus.NETWORK_ERROR -> {
                                "Task 2 — SAVED (your GPS location only; couldn't reach OpenCellID)\n" +
                                    "Your GPS location: lat=$realLat lng=$realLng\n" +
                                    "Network error: ${placed.rawMessage}\n" +
                                    "Check your internet connection and try again."
                            }
                            else -> {
                                "Task 2 — SAVED (your GPS location only, as NO_RECORD for this cell)\n" +
                                    "Your GPS location: lat=$realLat lng=$realLng\n" +
                                    "OpenCellID response: ${placed.rawMessage ?: "no record for this cell"}\n" +
                                    "Try again at a different spot, or tap 'Verify OpenCellID key' to confirm your setup is fine."
                            }
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread { txtResult.text = "Task 2 — network/API error: ${e.message}" }
                }
            }
        }
    }

    /**
     * Checks the API key and network path against a known, publicly-documented
     * OpenCellID example cell — independent of wherever you're standing. If this
     * comes back FOUND, your key/setup is fine and any "no record" on your own
     * cell is a genuine coverage gap, not a broken request.
     */
    private fun task2VerifyKey() {
        if (openCellIdApiKey.isBlank()) {
            txtResult.text = "Task 2 verify — no API key found. Add OPENCELLID_API_KEY to local.properties first."
            return
        }
        txtResult.text = "Task 2 verify — calling OpenCellID's own known-good reference cell..."
        thread {
            val client = OpenCellIdClient(openCellIdApiKey)
            val placed = client.verifyWithKnownReference()
            runOnUiThread {
                txtResult.text = when (placed.status) {
                    OpenCellIdClient.PlaceStatus.FOUND ->
                        "Task 2 verify — SUCCESS. lat=${placed.lat} lng=${placed.lng}\n" +
                            "Your key and network path both work. A 'no record' on your own cell is a real coverage gap, not a setup problem."
                    OpenCellIdClient.PlaceStatus.API_ERROR ->
                        "Task 2 verify — API ERROR on a cell OpenCellID itself documents as working: ${placed.rawMessage}\n" +
                            "This points to a problem with the key or request, not your location. Check the key in local.properties."
                    OpenCellIdClient.PlaceStatus.NETWORK_ERROR ->
                        "Task 2 verify — couldn't reach OpenCellID at all: ${placed.rawMessage}\n" +
                            "Check your internet connection."
                    OpenCellIdClient.PlaceStatus.NO_RECORD ->
                        "Task 2 verify — unexpected: OpenCellID's own documented example cell returned no record (${placed.rawMessage}).\n" +
                            "Their example data may have changed; treat this result as inconclusive, not proof of a problem."
                }
            }
        }
    }

    /** One-shot raw GPS read (no Google Play Services needed, stays offline-first). */
    private fun getOneShotGpsLocation(timeoutMs: Long, callback: (Location?) -> Unit) {
        if (!hasAllPermissions()) {
            callback(null)
            return
        }
        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        var delivered = false
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (!delivered) {
                    delivered = true
                    lm.removeUpdates(this)
                    callback(location)
                }
            }
            @Deprecated("Deprecated in Java", ReplaceWith(""))
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, listener, Looper.getMainLooper())
        } catch (e: Exception) {
            callback(null)
            return
        }
        Handler(Looper.getMainLooper()).postDelayed({
            if (!delivered) {
                delivered = true
                lm.removeUpdates(listener)
                val last = try {
                    lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                } catch (se: SecurityException) {
                    null
                }
                callback(last)
            }
        }, timeoutMs)
    }

    private fun task3Load() {
        towerDb.loadSampleFromAssets(this)
        txtResult.text = "Task 3 — sample DB loaded.\n" +
            "Rows loaded: ${towerDb.loadedRowCount}, skipped (bad/short rows): ${towerDb.skippedRowCount}\n" +
            "File size: ${towerDb.sourceFileSizeHuman()}\n" +
            "NOTE: this is 3 FAKE rows for wiring only, not a real snapshot — now in OpenCellID's real " +
            "14-column format (radio,mcc,net,area,cell,unit,lon,lat,range,samples,changeable,created,updated,averageSignal).\n" +
            "Replace assets/sample_tower_db.csv with a real OpenCellID export (via loadFromFile) for an actual state."
    }

    private fun task4Best() {
        val cell = CellReader.readServingCell(this)
        val service = BestSourceLocationService(this, towerDb, onlineClient = null)
        val result = service.getBestLocation(cell, allowOnline = false)
        txtResult.text = if (result != null) {
            "Task 4 — best-source result:\n${result.describeForTrustedCircle()}\n" +
                "lat=${result.lat} lng=${result.lng}"
        } else {
            "Task 4 — no location available yet.\n" +
                "Cell read: ${cell ?: "none (check permission, or load Task 3 DB first, or this exact cell id isn't in the sample DB)"}"
        }
    }

    private fun task5Preview() {
        val cell = CellReader.readServingCell(this)
        val service = BestSourceLocationService(this, towerDb, onlineClient = null)
        val location = service.getBestLocation(cell, allowOnline = false)
        val sender = SmsFallbackSender(this)
        val message = sender.buildMessage(location, cell)
        txtResult.text = "Task 5 — message that WOULD be sent (preview only, nothing sent):\n\"$message\"\n\n" +
            "SEND_SMS permission granted: ${sender.hasSmsPermission()}\n" +
            "Reminder from the brief: check Google Play's SMS-permission rules before this is wired to an actual send button."
    }

    private fun task6Done() {
        val seconds = batteryLogger.markFixReceivedAndGetSeconds()
        if (seconds == null) {
            txtResult.text = "Task 6 — tap 'Mark GPS fix requested' first."
            return
        }
        batteryLogger.logRow("${Build.MANUFACTURER} ${Build.MODEL}", seconds, null)
        txtResult.text = "Task 6 — first-fix time: %.1f s (logged to task6_battery_timing_log.csv)".format(seconds)
    }

    private fun task6StartBattery() {
        batteryLogger.startBatterySession()
        txtResult.text = "Task 6 — battery session started.\n" +
            "Leave the app checking location as usual, then tap 'End battery session' after at least " +
            "15-30 minutes (longer is more accurate) to get a real %/hour number."
    }

    private fun task6EndBattery() {
        val pctPerHour = batteryLogger.endBatterySessionAndGetPercentPerHour()
        if (pctPerHour == null) {
            txtResult.text = "Task 6 — tap 'Start battery test session' first."
            return
        }
        batteryLogger.logRow("${Build.MANUFACTURER} ${Build.MODEL}", null, pctPerHour)
        txtResult.text = "Task 6 — battery use: %.2f %% per hour (logged to task6_battery_timing_log.csv)".format(pctPerHour)
    }
}
