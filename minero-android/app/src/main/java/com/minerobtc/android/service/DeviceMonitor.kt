package com.minerobtc.android.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.minerobtc.android.core.DeviceStatus

/** Lee el estado de la batería y la temperatura del teléfono. */
object DeviceMonitor {
    fun read(context: Context): DeviceStatus {
        val battery: Intent? = try {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {
            null
        }
        var charging: Boolean? = null
        var level: Int? = null
        var temp: Double? = null
        if (battery != null) {
            val status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val plugged = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            charging = plugged != 0 || status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val raw = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (raw >= 0 && scale > 0) level = raw * 100 / scale
            val tenths = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            // Algunos teléfonos informan 0 cuando no tienen sensor: se ignora.
            if (tenths != Int.MIN_VALUE && tenths > 0) temp = tenths / 10.0
        }
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return DeviceStatus(
            charging = charging,
            batteryLevel = level,
            batteryTempC = temp,
            powerSave = power.isPowerSaveMode,
            thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) power.currentThermalStatus else -1,
        )
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return power.isIgnoringBatteryOptimizations(context.packageName)
    }
}
