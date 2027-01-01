package com.rutamall.nucleo.puntos

import androidx.room.withTransaction
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.servidor.Servidor
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Lo que responde `mi_estado`: todo lo de una cuenta. */
@Serializable
private data class Estado(
    val movimientos: List<MovR> = emptyList(),
    val cupones: List<CupR> = emptyList(),
    val canjes: List<CanR> = emptyList(),
    val cierres: List<CieR> = emptyList(),
    val facturas: List<FacR> = emptyList(),
)

@Serializable
private data class MovR(
    val id: String,
    val puntos: Long,
    val fecha: String,
    val tipo: String,
    val detalle: String = "",
    val ref: String? = null,
)

@Serializable
private data class CupR(
    val id: String,
    val porcentaje: Int,
    val anio: Int,
    val vence: String,
    val usado: Long? = null,
    val donde: String = "",
    val topeCentavos: Long? = null,
)

@Serializable
private data class CanR(
    val id: String,
    val codigo: String,
    val tipo: String,
    val valor: Long,
    val puntos: Long = 0,
    val ref: String? = null,
    val titulo: String,
    val localId: String? = null,
    val creado: Long,
    val vence: Long,
    val estado: String,
    val usadoEn: String = "",
    val topeCentavos: Long? = null,
)

@Serializable private data class CieR(val anio: Int, val sobrante: Long)

@Serializable
private data class FacR(
    val id: String,
    val localId: String,
    val mallId: String,
    val comercio: String,
    val centavos: Long,
    val fecha: String,
    val numero: String? = null,
    val huella: String,
    val estado: String,
    val motivo: String = "",
    val creado: Long,
    val puntos: Long = 0,
)

/** Trae del servidor el estado de cuenta y reemplaza la copia del teléfono. */
internal suspend fun BaseDatos.traerEstado(servidor: Servidor, u: String) {
    val q = q()
    val e =
        servidor.json.decodeFromJsonElement(
            Estado.serializer(),
            servidor.llamar("mi_estado", JsonObject(emptyMap())),
        )
    withTransaction {
        val vistos = q.cierresYa(u).filter { it.visto }.map { it.anio }.toSet()
        q.vaciaMovimientos(u)
        q.vaciaCupones(u)
        q.vaciaCanjes(u)
        q.vaciaCierres(u)
        e.movimientos.forEach {
            q.guarda(Movimiento(it.id, u, it.puntos, it.fecha.take(19), it.tipo, it.detalle, it.ref))
        }
        e.cupones.forEach {
            q.guarda(Cupon(it.id, u, it.porcentaje, it.anio, it.vence, it.usado, it.donde, it.topeCentavos))
        }
        e.canjes.forEach {
            q.guarda(
                Canje(
                    it.id,
                    it.codigo,
                    u,
                    it.tipo,
                    it.valor,
                    it.puntos,
                    it.ref,
                    it.titulo,
                    it.localId,
                    it.creado,
                    it.vence,
                    it.estado,
                    it.usadoEn,
                    it.topeCentavos,
                )
            )
        }
        e.cierres.forEach { q.guarda(CierreAnual(u, it.anio, it.sobrante, it.anio in vistos)) }
        e.facturas.forEach { f ->
            val foto = q.factura(f.id)?.foto
            q.guarda(
                Factura(
                    f.id,
                    u,
                    f.localId,
                    f.mallId,
                    f.comercio,
                    f.centavos,
                    f.fecha,
                    f.numero,
                    f.huella,
                    foto,
                    f.estado,
                    f.motivo,
                    f.creado,
                    true,
                    f.puntos,
                )
            )
        }
    }
}
