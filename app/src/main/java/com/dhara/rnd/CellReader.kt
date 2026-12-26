package com.dhara.rnd

import android.content.Context
import android.content.pm.PackageManager
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellIdentityNr
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import android.Manifest

/**
 * Shared helper (used by Tasks 2, 4 and 5): reads the SERVING cell only, as a
 * CellSnapshot. This is Task 1's logic, factored out so the later tasks don't
 * duplicate it. Task 1's own test screen (MainActivity) is unchanged and
 * still shows the full cell + neighbour list in detail.
 */
@Suppress("DEPRECATION")
object CellReader {

    fun readServingCell(context: Context): CellSnapshot? {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return null

        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return null
        val cells: List<CellInfo> = try {
            tm.allCellInfo ?: return null
        } catch (se: SecurityException) {
            return null
        }

        val serving = cells.firstOrNull { it.isRegistered } ?: return null

        return when (serving) {
            is CellInfoGsm -> {
                val id = serving.cellIdentity
                CellSnapshot("GSM", id.mccString, id.mncString, id.lac, id.cid.toLong(), true)
            }
            is CellInfoLte -> {
                val id = serving.cellIdentity
                CellSnapshot("LTE", id.mccString, id.mncString, id.tac, id.ci.toLong(), true)
            }
            is CellInfoNr -> {
                val id = serving.cellIdentity as CellIdentityNr
                CellSnapshot("5G NR", id.mccString, id.mncString, id.tac, id.nci, true)
            }
            else -> null
        }
    }
}
