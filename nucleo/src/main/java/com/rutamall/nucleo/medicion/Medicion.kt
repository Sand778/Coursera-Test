package com.rutamall.nucleo.medicion

import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Ajustes
import com.rutamall.nucleo.datos.BaseDatos
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.EventoDia
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.datos.normalizado
import java.time.Clock
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

enum class Evento {
    VIO_LOCAL,
    PIDIO_RUTA,
    LLEGO,
    VIO_OFERTA,
    /** Lo cuenta quien valida el código en caja. */
    USO_CODIGO,
    /** Tocó un local después de buscar. */
    BUSCO,
    BUSCO_CATEGORIA,
    /** Buscó algo que no está en el mall. */
    BUSCO_SIN,
    VIO_ANUNCIO,
    TOCO_ANUNCIO,
    ESCANEO_QR,
    /** A qué hora se usa la app. */
    HORA,
}

/**
 * Cuenta qué se usa, sin decir quién. Suma en el teléfono y manda solo el total de cada día.
 *
 * Nada se cuenta hasta que la persona acepta. Nunca se guarda usuario, correo, recorrido, coordenadas ni un
 * identificador del teléfono.
 */
class Medicion(
    private val db: BaseDatos,
    private val ajustes: Ajustes,
    private val reloj: Clock,
    private val alcance: CoroutineScope,
    private val funciones: () -> Set<Funcion>,
) {
    private val acepto
        get() = Funcion.MEDICION in funciones() && ajustes.valor.value.medir == true

    fun anota(e: Evento, localId: String = "", clave: String = "", mallId: String? = ajustes.valor.value.mallId) {
        if (!acepto || mallId == null) return
        val ahora = LocalDateTime.ofInstant(reloj.instant(), ZONA_PANAMA)
        val dia = ahora.toLocalDate().toString()
        alcance.launch {
            db.p().suma(EventoDia(dia, mallId, e.name, localId, clave, 1))
            db.p().suma(EventoDia(dia, mallId, Evento.HORA.name, "", "%02d".format(ahora.hour), 1))
        }
    }

    /** Quien cuenta es el comercio en caja; con servidor lo hace él. */
    suspend fun usoCodigo(localId: String, mallId: String) {
        if (Funcion.MEDICION !in funciones()) return
        val dia = LocalDateTime.ofInstant(reloj.instant(), ZONA_PANAMA).toLocalDate().toString()
        db.p().suma(EventoDia(dia, mallId, Evento.USO_CODIGO.name, localId, "", 1))
    }

    fun vio(e: Espacio) = anota(Evento.VIO_ANUNCIO, clave = e.id, mallId = e.mallId)

    fun toco(e: Espacio) = anota(Evento.TOCO_ANUNCIO, clave = e.id, mallId = e.mallId)

    /** Lo que la gente busca y no encuentra. */
    fun anotaSin(texto: String) {
        val t = limpio(texto) ?: return
        anota(Evento.BUSCO_SIN, clave = t)
    }

    /** La persona cambia de opinión: lo que no se ha enviado se borra. */
    fun acepta(si: Boolean) {
        ajustes.cambia { it.copy(medir = si) }
        if (!si) alcance.launch { db.p().vaciaEventos() }
    }

    companion object {
        private val DATO_PERSONAL = Regex("[0-9]{5}|@")

        /** Nulo si es muy corto o si parece un teléfono o un correo. */
        fun limpio(texto: String): String? {
            if (DATO_PERSONAL.containsMatchIn(texto.replace(Regex("[\\s-]"), ""))) return null
            return texto.normalizado().trim().take(30).takeIf { it.length >= 3 }
        }
    }
}
