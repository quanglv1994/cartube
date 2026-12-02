package com.cartube.app

import android.content.Context
import android.os.BatteryManager
import android.os.PowerManager
import android.util.Log
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Notes how the phone copes while the car screen is in use, so that heat and stutter on a
 * real car can be looked at afterwards. Nothing personal is written and nothing is sent. The
 * file is Android/data/com.cartube.app/files/diagnostics.log.
 */
class Diagnostics(private val context: Context) {

    private val time = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)

    fun write(line: String) {
        val folder = context.getExternalFilesDir(null) ?: return
        val file = File(folder, FILE)
        try {
            // Keep one older file, so the log never grows without end.
            if (file.length() > MAX_BYTES) file.renameTo(File(folder, "$FILE.old"))
            file.appendText("${time.format(Date())} $line\n")
        } catch (e: IOException) {
            Log.w(TAG, "Could not write the diagnostics file", e)
        }
    }

    /** The phone's own view of how hot it is. */
    fun phoneState(): String {
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        // 0 is normal; 1 to 6 mean Android is slowing things down more and more.
        return "thermal=${power.currentThermalStatus} " +
            "battery=${battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}% " +
            "charging=${battery.isCharging}"
    }

    private companion object {
        const val TAG = "CartubeDiagnostics"
        const val FILE = "diagnostics.log"
        const val MAX_BYTES = 256 * 1024L
    }
}
