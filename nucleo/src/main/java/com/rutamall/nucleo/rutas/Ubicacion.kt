package com.rutamall.nucleo.rutas

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withTimeoutOrNull

data class Gps(val lat: Double, val lon: Double, val error: Float, val hora: Long)

/**
 * GPS, pasos y brújula del teléfono. Dentro de un mall el GPS falla por el techo: por eso los pasos y la brújula
 * ayudan.
 */
open class Ubicacion(private val c: Context) {
    private val lm = c.getSystemService(LocationManager::class.java)
    private val sm = c.getSystemService(SensorManager::class.java)

    open fun permisoGps() =
        tiene(Manifest.permission.ACCESS_FINE_LOCATION) || tiene(Manifest.permission.ACCESS_COARSE_LOCATION)

    fun permisoPasos() = Build.VERSION.SDK_INT < 29 || tiene(Manifest.permission.ACTIVITY_RECOGNITION)

    val cuentaPasos
        get() = sm?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null

    open fun gpsEncendido() =
        lm?.let {
            runCatching {
                    it.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                        it.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                }
                .getOrDefault(false)
        } ?: false

    private fun tiene(p: String) = ContextCompat.checkSelfPermission(c, p) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    open fun gps(): Flow<Gps> = callbackFlow {
        if (lm == null || !permisoGps()) {
            close()
            return@callbackFlow
        }
        var ultimo: Location? = null
        val oye = LocationListener { l -> // conserva la mejor lectura reciente entre satélite y red
            val u = ultimo
            if (u == null || l.accuracy <= u.accuracy * 1.4f || l.time - u.time > 8_000) {
                ultimo = l
                trySend(Gps(l.latitude, l.longitude, l.accuracy, l.time))
            }
        }
        lm.allProviders
            .filter { it != LocationManager.PASSIVE_PROVIDER }
            .forEach { p ->
                runCatching {
                    lm.getLastKnownLocation(p)
                        ?.takeIf { System.currentTimeMillis() - it.time < 120_000 }
                        ?.let(oye::onLocationChanged)
                    lm.requestLocationUpdates(p, 1500, 0f, oye, Looper.getMainLooper())
                }
                    .onFailure { Log.i("Ubicacion", "Sin lecturas de $p", it) }
            }
        awaitClose { lm.removeUpdates(oye) }
    }

    /** La lectura más precisa que llegue en ese tiempo; null si no hay señal. */
    suspend fun mejor(ms: Long): Gps? {
        var mejor: Gps? = null
        withTimeoutOrNull(ms) { gps().collect { g -> if (g.error < (mejor?.error ?: Float.MAX_VALUE)) mejor = g } }
        return mejor
    }

    fun pasos(): Flow<Unit> = callbackFlow {
        val s = sm?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        if (s == null || !permisoPasos()) {
            close()
            return@callbackFlow
        }
        val oye =
            object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) {
                    trySend(Unit)
                }

                override fun onAccuracyChanged(s: Sensor?, a: Int) {}
            }
        sm.registerListener(oye, s, SensorManager.SENSOR_DELAY_GAME)
        awaitClose { sm.unregisterListener(oye) }
    }

    /** Rumbo en radianes matemáticos (0 = este, antihorario), igual que el mapa. */
    fun rumbo(): Flow<Double> = callbackFlow {
        val s = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (s == null) {
            close()
            return@callbackFlow
        }
        val r = FloatArray(9)
        val o = FloatArray(3)
        var previo = Double.NaN
        val oye =
            object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) {
                    SensorManager.getRotationMatrixFromVector(r, e.values)
                    SensorManager.getOrientation(r, o)
                    val m = Rutas.normal(Math.PI / 2 - o[0])
                    if (previo.isNaN() || kotlin.math.abs(Rutas.normal(m - previo)) > .05) {
                        previo = m
                        trySend(m)
                    }
                }

                override fun onAccuracyChanged(s: Sensor?, a: Int) {}
            }
        sm.registerListener(oye, s, SensorManager.SENSOR_DELAY_UI)
        awaitClose { sm.unregisterListener(oye) }
    }
}

val PERMISOS_GPS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
