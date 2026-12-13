package com.minerobtc.android.core

/** Lo que el teléfono informa sobre su batería y temperatura. Null = desconocido. */
data class DeviceStatus(
    val charging: Boolean? = null,
    val batteryLevel: Int? = null,
    val batteryTempC: Double? = null,
    val powerSave: Boolean = false,
    /** Estado térmico de Android (0 = normal … 6 = apagado inminente), -1 si no se sabe. */
    val thermalStatus: Int = -1,
)

/**
 * Decide si hay que pausar la minería para proteger el teléfono.
 *
 * Usa histéresis: tras pausar por calor o batería baja, no se reanuda hasta que la
 * temperatura baja 3 °C o la batería sube 5 puntos, para no encender y apagar
 * los hilos cada pocos segundos.
 */
class Protection {
    private var hotLatched = false
    private var lowBatteryLatched = false

    fun evaluate(settings: Settings, status: DeviceStatus): String? {
        val charging = status.charging

        // Calor: la batería caliente es lo que más daño causa en un teléfono.
        val temp = status.batteryTempC
        if (temp != null) {
            val limit = settings.maxBatteryTemp.toDouble()
            hotLatched = if (hotLatched) temp > limit - HOT_HYSTERESIS else temp >= limit
        } else {
            hotLatched = false
        }

        val level = status.batteryLevel
        if (level != null && charging != true) {
            val minimum = settings.minBatteryLevel
            lowBatteryLatched = if (lowBatteryLatched) level < minimum + BATTERY_HYSTERESIS else level < minimum
        } else {
            lowBatteryLatched = false
        }

        return when {
            status.thermalStatus >= THERMAL_SEVERE ->
                "El teléfono está muy caliente (aviso del sistema: ${thermalName(status.thermalStatus)})"
            hotLatched -> "Batería caliente (${formatTemp(temp)}; límite ${settings.maxBatteryTemp}\u00A0°C)"
            settings.pauseOnThermal && status.thermalStatus >= THERMAL_MODERATE ->
                "El teléfono se está calentando (aviso del sistema: ${thermalName(status.thermalStatus)})"
            settings.onlyWhileCharging && charging == false -> "Esperando a que conectes el cargador"
            lowBatteryLatched -> "Batería baja (${level}\u00A0%; mínimo ${settings.minBatteryLevel}\u00A0%)"
            settings.pauseOnPowerSave && status.powerSave -> "El ahorro de batería está activado"
            else -> null
        }
    }

    companion object {
        const val HOT_HYSTERESIS = 3.0
        const val BATTERY_HYSTERESIS = 5
        const val THERMAL_MODERATE = 2
        const val THERMAL_SEVERE = 3

        fun thermalName(status: Int): String = when (status) {
            0 -> "normal"
            1 -> "leve"
            2 -> "moderado"
            3 -> "grave"
            4 -> "crítico"
            5 -> "emergencia"
            6 -> "apagado"
            else -> "desconocido"
        }

        fun formatTemp(temp: Double?): String =
            if (temp == null) "—" else String.format(Format.LOCALE, "%.1f\u00A0°C", temp)
    }
}
