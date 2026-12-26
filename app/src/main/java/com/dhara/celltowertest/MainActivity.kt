package com.dhara.celltowertest

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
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
}
