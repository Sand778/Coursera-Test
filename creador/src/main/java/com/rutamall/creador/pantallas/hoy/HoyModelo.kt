package com.rutamall.creador.pantallas.hoy

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rutamall.creador.Taller
import com.rutamall.creador.oficina.Pendiente
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.nucleo.datos.Mapas
import com.rutamall.nucleo.servidor.ErrorServidor
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Cuántos días lleva el mapa sin renovarse; la actualización corre cada semana. */
internal fun diasSinRenovar(generado: String, hoy: LocalDate): Long? =
    ChronoUnit.DAYS.between(LocalDate.parse(generado.take(10)), hoy).takeIf { it > SEMANA_Y_ALGO }

private const val SEMANA_Y_ALGO = 10

class HoyModelo(t: Taller) : ModeloTaller(t) {
    /** Null mientras carga. */
    var pendientes by mutableStateOf<List<Pendiente>?>(null)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    /** Lo que se está resolviendo ahora: no se puede tocar dos veces. */
    var ocupado by mutableStateOf<String?>(null)
        private set

    val manifiesto = t.mapas.manifiesto
    val sinExportar = t.salida.pendiente.mantener(false)
    var buscando by mutableStateOf(false)
        private set

    fun hoy(): LocalDate = LocalDate.now(t.reloj)

    fun carga() {
        hacer({ error = it }) {
            pendientes = t.oficina.pendientes()
            error = null
        }
    }

    fun decide(p: Pendiente, aprueba: Boolean) {
        ocupado = p.id
        hacer {
            try {
                t.oficina.decide(p, aprueba)
                pendientes = pendientes?.filter { it.id != p.id }
                t.avisa(if (aprueba) "Listo." else "Descartado.")
            } finally {
                ocupado = null
            }
        }
    }

    fun buscaMapas() {
        buscando = true
        hacer {
            t.avisa(
                when (val r = t.mapas.actualizar()) {
                    is Mapas.Resultado.Nuevos -> "Mapas al día: ${r.malls.joinToString()}."
                    Mapas.Resultado.AlDia -> "No hay mapas más nuevos. Revisa la actualización semanal en GitHub."
                    is Mapas.Resultado.Fallo -> r.motivo
                }
            )
            buscando = false
        }
    }

    suspend fun foto(p: Pendiente.Dudosa): ByteArray? =
        try {
            t.oficina.foto(p)
        } catch (e: ErrorServidor) {
            t.avisa(e.message.orEmpty())
            null
        }
}
