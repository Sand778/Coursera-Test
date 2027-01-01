package com.rutamall.creador.oficina

import com.rutamall.nucleo.datos.Campana
import com.rutamall.nucleo.datos.CodigosMes
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.SumaEvento
import com.rutamall.nucleo.datos.TipoEspacio
import com.rutamall.nucleo.datos.TipoPublicacion
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** Todo lo que los dueños han preparado: borradores, publicado y terminado. */
@Serializable
data class EnVenta(
    val espacios: List<Espacio> = emptyList(),
    val publicaciones: List<Publicacion> = emptyList(),
    val campanas: List<Campana> = emptyList(),
) {
    /** Lo que ya ocupa ese lugar en esas fechas. Un borrador también lo aparta. */
    fun cruce(e: Espacio): Espacio? = espacios.firstOrNull {
        it.id != e.id &&
            it.estado != Publica.TERMINADO &&
            it.mallId == e.mallId &&
            it.tipo == e.tipo &&
            it.clave == e.clave &&
            it.desde <= e.hasta &&
            it.hasta >= e.desde
    }

    /** ¿Cuántos avisos a favoritos ya mandó ese local en el mes? */
    fun avisosDelMes(p: Publicacion) = publicaciones.count {
        it.id != p.id &&
            it.tipo == TipoPublicacion.FAVORITOS &&
            it.localId == p.localId &&
            it.estado != Publica.BORRADOR &&
            it.desde.take(7) == p.desde.take(7)
    }
}

/** Un renglón de la lista de boletos que se le entrega al mall. */
@Serializable
data class BoletoVisto(
    val usuario: String,
    val correo: String,
    val comercio: String,
    val fecha: String,
    val centavos: Long,
    val cuantos: Int,
)

/** Anuncios, avisos, empleos y campañas, y las cuentas que salen de ellos. */
interface Escaparate {
    suspend fun todo(): EnVenta

    /** La foto va aparte y ya reducida; nula deja la que estaba. */
    suspend fun guarda(e: Espacio, foto: ByteArray? = null)

    suspend fun guarda(p: Publicacion)

    suspend fun guarda(c: Campana)

    /** Solo los borradores se borran; lo que ya se publicó se termina y queda en el historial. */
    suspend fun borra(e: Espacio)

    suspend fun borra(p: Publicacion)

    suspend fun borra(c: Campana)

    suspend fun boletos(c: Campana): List<BoletoVisto>

    /** Códigos validados en caja, por local y mes, para cobrarlos. */
    suspend fun codigos(): List<CodigosMes>

    /** Totales de uso entre dos fechas. Aquí no hay personas. */
    suspend fun eventos(desde: LocalDate, hasta: LocalDate): List<SumaEvento>
}

val TipoEspacio.pideLocal
    get() = this in setOf(TipoEspacio.CATEGORIA, TipoEspacio.PIN, TipoEspacio.NUEVO, TipoEspacio.PARADA)

/** Qué falta para poder guardarlo; nulo si está completo. */
fun Espacio.problema(): String? =
    when {
        tipo.pideLocal && localId == null -> "Escoge el local."
        tipo != TipoEspacio.INICIO && clave.isBlank() -> "Escoge dónde sale."
        titulo.isBlank() -> if (tipo == TipoEspacio.INICIO) "Falta el título." else "Falta quién lo presenta."
        hasta < desde -> "La fecha final va después de la inicial."
        destino.isNotEmpty() && !destino.startsWith("https://") -> "La página debe empezar con https://"
        else -> null
    }

fun Publicacion.problema(): String? =
    when {
        titulo.isBlank() -> "Falta el título."
        hasta < desde -> "La fecha final va después de la inicial."
        tipo == TipoPublicacion.FAVORITOS && localId == null -> "Escoge el local."
        tipo == TipoPublicacion.EMPLEO && contacto.isBlank() -> "Falta el contacto."
        tipo == TipoPublicacion.DISPONIBLE && x == null -> "Toca en el plano dónde está."
        tipo == TipoPublicacion.DISPONIBLE && metros == null -> "Faltan los metros cuadrados."
        tipo == TipoPublicacion.DISPONIBLE && contacto.isBlank() -> "Falta el contacto."
        tipo == TipoPublicacion.BENEFICIO && detalle.isBlank() -> "Faltan las condiciones."
        else -> null
    }

/** `publicar`: un borrador puede esperar la autorización; el público no la ve sin ella. */
fun Campana.problema(publicar: Boolean): String? =
    when {
        nombre.isBlank() -> "Falta el nombre."
        hasta < desde -> "La fecha final va después de la inicial."
        centavosBoleto !in 100..10_000_000 -> "Cada boleto va de $1 a $100,000."
        publicar && !autorizada -> "Falta confirmar la autorización de la Junta de Control de Juegos."
        publicar && permiso.trim().length < 3 -> "Falta el número de la autorización."
        else -> null
    }

/** Un destacado, un aviso y la insignia «Nuevo», todo con las mismas fechas. */
data class PaqueteApertura(val destacado: Espacio, val insignia: Espacio, val aviso: Publicacion)

/** Arma el paquete de un local que abre. Los ids vienen de afuera para poder repetir el envío sin duplicar. */
fun paqueteApertura(
    ids: List<String>,
    mallId: String,
    local: Local,
    desde: LocalDate,
    dias: Int,
    titulo: String,
    detalle: String,
): PaqueteApertura {
    val hasta = desde.plusDays(dias - 1L).toString()
    val base =
        Espacio(
            ids[0],
            mallId,
            TipoEspacio.CATEGORIA,
            local.categoria.name,
            local.id,
            local.name.take(60),
            desde = desde.toString(),
            hasta = hasta,
            estado = Publica.PUBLICADO,
        )
    return PaqueteApertura(
        base,
        base.copy(id = ids[1], tipo = TipoEspacio.NUEVO, clave = local.id),
        Publicacion(
            ids[2],
            mallId,
            TipoPublicacion.FAVORITOS,
            local.id,
            titulo.trim(),
            detalle.trim(),
            desde = desde.toString(),
            hasta = hasta,
            pagado = true,
            estado = Publica.PUBLICADO,
        ),
    )
}
