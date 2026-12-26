package com.dhara.rnd

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import java.io.File

/**
 * R&D Task 6 — "Battery and timing."
 * Brief: measure how long the first offline GPS fix takes, and battery use
 * if location is checked often; decide how often is safe.
 *
 * STATUS: measurement harness ready. The actual numbers ("done when: first-fix
 * time and battery per hour are recorded on 3 phones") can only come from
 * running this on real devices over real time — nothing here fabricates
 * that data.
 */
class BatteryTimingLogger(private val context: Context) {

    private var fixStartElapsedMs: Long? = null
    private var sessionStartElapsedMs: Long? = null
    private var sessionStartBatteryPct: Int? = null

    /** Call the moment you ask the GPS provider for a fix. */
    fun markFixRequested() {
        fixStartElapsedMs = SystemClock.elapsedRealtime()
    }

    /** Call the moment onLocationChanged first fires. Returns elapsed seconds, or null if markFixRequested wasn't called. */
    fun markFixReceivedAndGetSeconds(): Double? {
        val start = fixStartElapsedMs ?: return null
        val seconds = (SystemClock.elapsedRealtime() - start) / 1000.0
        fixStartElapsedMs = null
        return seconds
    }

    /** Call once when a battery-drain test session begins (e.g. "check every 5 min, for 1 hour"). */
    fun startBatterySession() {
        sessionStartElapsedMs = SystemClock.elapsedRealtime()
        sessionStartBatteryPct = currentBatteryPercent()
    }

    /** Call at the end of the session. Returns % battery used per hour, extrapolated from the actual session length. */
    fun endBatterySessionAndGetPercentPerHour(): Double? {
        val startMs = sessionStartElapsedMs ?: return null
        val startPct = sessionStartBatteryPct ?: return null
        val nowPct = currentBatteryPercent() ?: return null
        val elapsedHours = (SystemClock.elapsedRealtime() - startMs) / 3_600_000.0
        if (elapsedHours <= 0.0) return null
        val used = (startPct - nowPct).coerceAtLeast(0)
        sessionStartElapsedMs = null
        sessionStartBatteryPct = null
        return used / elapsedHours
    }

    private fun currentBatteryPercent(): Int? {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        return (level * 100 / scale)
    }

    /** Appends one row to task6_battery_timing_log.csv in app-private storage. */
    fun logRow(phoneModel: String, firstFixSeconds: Double?, percentPerHour: Double?) {
        val file = File(context.filesDir, "task6_battery_timing_log.csv")
        if (!file.exists()) {
            file.writeText("phone_model,first_fix_seconds,battery_percent_per_hour\n")
        }
        file.appendText("$phoneModel,${firstFixSeconds ?: "NA"},${percentPerHour ?: "NA"}\n")
    }
}
