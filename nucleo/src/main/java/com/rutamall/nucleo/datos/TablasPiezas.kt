package com.rutamall.nucleo.datos

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rutamall.nucleo.config.Funcion
import kotlinx.serialization.Serializable

/** Lo que mandan los locales: el público solo ve lo APROBADA. */
enum class Revision {
    REVISION,
    APROBADA,
    RECHAZADA,
}

/** Un borrador solo lo ven los dueños; lo terminado queda en el historial. */
enum class Publica {
    BORRADOR,
    PUBLICADO,
    TERMINADO,
}

/** Espacios que se venden por fechas. Todos salen con la palabra «Anuncio», menos [NUEVO], que es una insignia. */
enum class TipoEspacio(val funcion: Funcion) {
    /** Primer lugar al mirar una categoría. */
    CATEGORIA(Funcion.DESTACADOS),
    PIN(Funcion.DESTACADOS),
    NUEVO(Funcion.DESTACADOS),
    PARADA(Funcion.PARADA_SUGERIDA),
    /** Tarjeta en el inicio. */
    INICIO(Funcion.ANUNCIOS),
    /** «Presentado por…» en una categoría. */
    PATROCINIO(Funcion.ANUNCIOS),
    /** Igual, en Cajeros o Mi auto. */
    SERVICIO(Funcion.ANUNCIOS),
}

enum class TipoPublicacion(val funcion: Funcion) {
    /** Evento, cierre u horario especial del mall. */
    AVISO(Funcion.AVISOS_MALL),
    EMPLEO(Funcion.EMPLEOS),
    DISPONIBLE(Funcion.LOCALES_DISPONIBLES),
    BENEFICIO(Funcion.BENEFICIOS_BANCO),
    /** Aviso para quienes tienen el local en favoritos. */
    FAVORITOS(Funcion.AVISOS_FAVORITOS),
}

/** Lo que el local cuenta de sí mismo. Puede haber una aprobada y otra esperando revisión. */
@Serializable
@Entity(primaryKeys = ["localId", "estado"], indices = [Index("mallId")])
data class FichaLocal(
    val localId: String,
    val mallId: String,
    val descripcion: String = "",
    /** Solo números, con el código del país. */
    val whatsapp: String = "",
    val instagram: String = "",
    val estado: Revision,
    val fecha: Long,
    val demo: Boolean = false,
)

@Serializable
@Entity(indices = [Index("mallId"), Index("localId")])
data class FotoLocal(
    @PrimaryKey val id: String,
    val localId: String,
    val mallId: String,
    val logo: Boolean = false,
    val orden: Int = 0,
    val estado: Revision,
    val fecha: Long,
    val demo: Boolean = false,
)

/** `clave` es lo que se ocupa: la categoría, el local o el servicio. Dos espacios iguales no se cruzan en fechas. */
@Serializable
@Entity(indices = [Index("mallId")])
data class Espacio(
    @PrimaryKey val id: String,
    val mallId: String,
    val tipo: TipoEspacio,
    val clave: String = "",
    val localId: String? = null,
    val titulo: String,
    val texto: String = "",
    /** Página a la que lleva. Si está vacía y hay local, lleva al local. */
    val destino: String = "",
    val imagen: Boolean = false,
    val desde: String,
    val hasta: String,
    val estado: Publica = Publica.BORRADOR,
    val demo: Boolean = false,
)

@Serializable
@Entity(indices = [Index("mallId")])
data class Publicacion(
    @PrimaryKey val id: String,
    val mallId: String,
    val tipo: TipoPublicacion,
    val localId: String? = null,
    val titulo: String,
    val detalle: String = "",
    val contacto: String = "",
    val desde: String,
    val hasta: String,
    val piso: Int? = null,
    val x: Double? = null,
    val y: Double? = null,
    val metros: Int? = null,
    /** Dónde aplica, separados por comas. Vacío: en todo el mall. */
    val locales: String = "",
    /** Si pagaron por ella, lleva la palabra «Anuncio». */
    val pagado: Boolean = false,
    val estado: Publica = Publica.BORRADOR,
    val demo: Boolean = false,
)

/** Promoción con boletos por compra. La app cuenta los boletos; no sortea. */
@Serializable
@Entity(indices = [Index("mallId")])
data class Campana(
    @PrimaryKey val id: String,
    val mallId: String,
    val nombre: String,
    val detalle: String = "",
    val desde: String,
    val hasta: String,
    val centavosBoleto: Long,
    val locales: String = "",
    /** Número de la autorización de la Junta de Control de Juegos. */
    val permiso: String = "",
    val autorizada: Boolean = false,
    val estado: Publica = Publica.BORRADOR,
    val demo: Boolean = false,
) {
    fun participa(localId: String) = locales.isEmpty() || localId in locales.split(',')

    fun boletos(centavos: Long): Int = (centavos / centavosBoleto).coerceAtMost(100_000).toInt()
}

@Serializable
@Entity(
    primaryKeys = ["campanaId", "facturaId"],
    indices = [Index("usuarioId")],
)
data class Boleto(
    val campanaId: String,
    val facturaId: String,
    val usuarioId: String,
    val cuantos: Int,
    val fecha: Long,
)

/** Cuántas veces pasó algo en un día, en este teléfono. Aquí no hay persona, recorrido ni coordenadas. */
@Serializable
@Entity(primaryKeys = ["dia", "mallId", "tipo", "localId", "clave"])
data class EventoDia(
    val dia: String,
    val mallId: String,
    val tipo: String,
    val localId: String = "",
    val clave: String = "",
    val cuantos: Int,
)

/** Avisos de favoritos que ya se mostraron, para no pasarse del límite. */
@Entity data class AvisoVisto(@PrimaryKey val publicacionId: String, val localId: String, val fecha: Long)

/** Alguien dijo que una reseña, comentario, precio o foto no debería estar. Decide el equipo. */
@Serializable
@Entity(primaryKeys = ["tipo", "ref", "usuarioId"])
data class Reporte(
    val tipo: String,
    val ref: String,
    val localId: String,
    val mallId: String,
    val motivo: String,
    val usuarioId: String,
    val creado: Long,
)

@Serializable
data class CodigosMes(val localId: String, val mallId: String, val mes: String, val cuantos: Int, val centavos: Long)

@Serializable
data class SumaEvento(
    val mes: String,
    val mallId: String,
    val tipo: String,
    val localId: String,
    val clave: String,
    val cuantos: Long,
)
