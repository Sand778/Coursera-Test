package com.rutamall.nucleo.datos

import androidx.room.withTransaction
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.cuenta.ErrorCuenta
import com.rutamall.nucleo.medicion.Comparado
import com.rutamall.nucleo.medicion.Reportes
import com.rutamall.nucleo.servidor.Servidor
import com.rutamall.nucleo.textos.txt
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put

@Serializable
data class CobroVisto(
    val concepto: String,
    val centavos: Long,
    val vence: String,
    val cobrado: String? = null,
)

/** Lo que ve quien administra un local: su plan, sus cuentas y su reporte. */
class MiLocal(
    private val db: BaseDatos,
    private val servidor: Servidor,
    private val reloj: Clock,
    private val config: () -> Configuracion,
) {
    private val p
        get() = db.p()

    private fun hoy() = LocalDate.ofInstant(reloj.instant(), ZONA_PANAMA)

    fun suscripcion(localId: String): Flow<Suscripcion?> =
        p.suscripcion(localId).map { s -> s?.takeIf { hoy().toString() in it.desde..it.hasta } }

    /** El plan que tiene pagado o, si no tiene, el primero de la lista. */
    fun plan(s: Suscripcion?): Configuracion.Plan =
        config().planes.let { l -> l.firstOrNull { it.id == s?.plan } ?: l.first() }

    /** Trae plan y movimientos. Devuelve los cobros, que no se guardan en el teléfono. */
    suspend fun refrescar(localId: String): List<CobroVisto> {
        if (!servidor.conSesion) return emptyList()
        val r =
            servidor.json.decodeFromJsonElement(
                Respuesta.serializer(),
                servidor.llamar("mi_local", buildJsonObject { put("p_local", localId) }),
            )
        db.withTransaction {
            p.borraSuscripcion(localId)
            r.plan?.let { db.q().guarda(it) }
            p.vaciaFondo(localId)
            r.fondo.forEach { db.q().anota(it) }
        }
        return r.cobros
    }

    @Serializable
    private data class Respuesta(
        val plan: Suscripcion? = null,
        val cobros: List<CobroVisto> = emptyList(),
        val fondo: List<FondoMovimiento> = emptyList(),
    )

    /** Guarda una oferta nueva o cambiada. El plan dice cuántas nuevas se pueden publicar cada mes. */
    suspend fun publicar(o: Promo) {
        if (servidor.conSesion) {
            servidor.subir("promo", Promo.serializer(), listOf(o))
            db.q().guarda(o.copy(sinc = true))
            return
        }
        val nueva = db.q().promo(o.id) == null
        val tope = plan(suscripcion(o.localId).first()).promosMes
        val inicio = hoy().withDayOfMonth(1).atStartOfDay(ZONA_PANAMA).toInstant().toEpochMilli()
        if (nueva && tope != null && p.promosDesde(o.localId, inicio, o.id) >= tope)
            throw ErrorCuenta(
                if (tope == 1) txt(R.string.comercio_tu_plan_permite_1)
                else txt(R.string.comercio_tu_plan_permite, tope)
            )
        db.q().guarda(o)
    }

    suspend fun reporte(localId: String): List<Comparado> {
        if (servidor.conSesion)
            return servidor.json.decodeFromJsonElement(
                ListSerializer(Comparado.serializer()),
                servidor.llamar("reporte_local", buildJsonObject { put("p_local", localId) }),
            )
        val eventos = p.eventosDe(localId, hoy().minusDays(60).toString())
        return Reportes.delLocal(eventos, hoy(), config().limites.minimoReporte)
    }
}

/** La lista de la tienda con cada sección junta, en el orden en que aparecieron. Lo que no tiene sección va primero. */
fun List<Precio>.porSeccion(): List<Precio> {
    val grupos = sortedBy { it.orden }.groupBy { it.seccion }
    return grupos[""].orEmpty() + (grupos - "").values.flatten()
}
