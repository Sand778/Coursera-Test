package com.rutamall.creador.laboratorio

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.core.content.edit
import com.rutamall.creador.config.Ediciones
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.config.FuenteConfig
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.rutas.Gps
import com.rutamall.nucleo.rutas.Ubicacion
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Otra «instalación» dentro del mismo teléfono: con sus propias preferencias y archivos. */
internal class ContextoPruebas(c: Context) : ContextWrapper(c) {
    override fun getSharedPreferences(nombre: String, modo: Int): SharedPreferences =
        super.getSharedPreferences("pruebas_$nombre", modo)

    override fun getFilesDir(): File = File(super.getFilesDir(), "pruebas").apply { mkdirs() }

    override fun getApplicationContext() = this
}

/** El reloj del teléfono, o la fecha que se quiera probar. El tiempo sigue corriendo desde ahí. */
class RelojSimulado(private val real: Clock) : Clock() {
    val desfase = MutableStateFlow(Duration.ZERO)

    fun poner(t: LocalDateTime?) {
        desfase.value =
            if (t == null) Duration.ZERO else Duration.between(real.instant(), t.atZone(ZONA_PANAMA).toInstant())
    }

    override fun instant(): Instant = real.instant().plus(desfase.value)

    override fun getZone(): ZoneId = real.zone

    override fun withZone(z: ZoneId): Clock = RelojSimulado(real.withZone(z)).also { it.desfase.value = desfase.value }
}

/** El GPS real, o un punto escogido en el plano. */
class UbicacionSimulada(c: Context, private val reloj: Clock) : Ubicacion(c) {
    /** Latitud y longitud simuladas; null usa el GPS del teléfono. */
    val punto = MutableStateFlow<Pair<Double, Double>?>(null)
    private val real = super.gps()

    override fun permisoGps() = punto.value != null || super.permisoGps()

    override fun gpsEncendido() = punto.value != null || super.gpsEncendido()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun gps(): Flow<Gps> = punto.flatMapLatest { p ->
        if (p == null) real
        else
            flow {
                while (true) {
                    emit(Gps(p.first, p.second, 5f, reloj.millis()))
                    delay(1_500)
                }
            }
    }
}

/** La configuración de Pruebas, más lo que se encienda solo en este teléfono. */
class ConfigPruebas(c: Context, ediciones: Ediciones, inicial: Configuracion, alcance: CoroutineScope) : FuenteConfig {
    private val p = c.getSharedPreferences("laboratorio", Context.MODE_PRIVATE)
    private val _forzadas =
        MutableStateFlow(p.getStringSet("funciones", emptySet())!!.associate { it.drop(1) to it.startsWith("+") })

    /** Funciones que aquí están distintas a Pruebas. */
    val forzadas: StateFlow<Map<String, Boolean>> = _forzadas

    val dePruebas: StateFlow<Configuracion> =
        ediciones.copias.map { it.pruebas }.stateIn(alcance, SharingStarted.Eagerly, inicial)

    override val valor: StateFlow<Configuracion> =
        combine(dePruebas, _forzadas) { a, f -> a.copy(funciones = a.funciones + f) }
            .stateIn(alcance, SharingStarted.Eagerly, inicial.copy(funciones = inicial.funciones + _forzadas.value))

    override suspend fun actualizar() = false

    fun fuerza(clave: String, v: Boolean) {
        val igual = dePruebas.value.funciones[clave] == v
        _forzadas.value = if (igual) _forzadas.value - clave else _forzadas.value + (clave to v)
        p.edit { putStringSet("funciones", _forzadas.value.map { (k, e) -> (if (e) "+" else "-") + k }.toSet()) }
    }
}
