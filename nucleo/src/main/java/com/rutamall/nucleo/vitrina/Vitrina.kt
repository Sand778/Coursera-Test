package com.rutamall.nucleo.vitrina

import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.BaseDatos
import com.rutamall.nucleo.datos.Campana
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.TipoEspacio
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.datos.cadaMinuto
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Lo que los dueños tienen publicado hoy en un mall. Lo que está apagado no llega aquí. */
data class Vitrina(
    val espacios: List<Espacio> = emptyList(),
    val publicaciones: List<Publicacion> = emptyList(),
    val campanas: List<Campana> = emptyList(),
) {
    private fun hay(t: TipoEspacio, clave: String = "") = espacios.firstOrNull { it.tipo == t && it.clave == clave }

    private fun de(t: TipoPublicacion) = publicaciones.filter { it.tipo == t }

    private fun locales(t: TipoEspacio) = espacios.filter { it.tipo == t }.mapNotNull { it.localId }.toSet()

    val pines = locales(TipoEspacio.PIN)
    val nuevos = locales(TipoEspacio.NUEVO)
    val paradas = espacios.filter { it.tipo == TipoEspacio.PARADA && it.localId != null }
    val anuncio = hay(TipoEspacio.INICIO)
    val avisos = de(TipoPublicacion.AVISO)
    val empleos = de(TipoPublicacion.EMPLEO)
    val disponibles = de(TipoPublicacion.DISPONIBLE)
    val beneficios = de(TipoPublicacion.BENEFICIO)

    /** El local que va de primero al mirar una categoría. */
    fun primero(categoria: String) = hay(TipoEspacio.CATEGORIA, categoria)

    /** Quién presenta una categoría. */
    fun presenta(categoria: String) = hay(TipoEspacio.PATROCINIO, categoria)

    /** Quién presenta «Cajeros» o «Mi auto». */
    fun presentaServicio(servicio: String) = hay(TipoEspacio.SERVICIO, servicio)

    fun sinApagados(f: Set<Funcion>) =
        Vitrina(
            espacios.filter { it.tipo.funcion in f },
            publicaciones.filter { it.tipo.funcion in f },
            if (Funcion.CAMPANAS in f) campanas else emptyList(),
        )
}

/** Cambia sola a medianoche, cuando empieza o termina algo. */
@OptIn(ExperimentalCoroutinesApi::class)
fun vitrinaDe(db: BaseDatos, mall: Flow<String>, funciones: Flow<Set<Funcion>>, reloj: Clock): Flow<Vitrina> {
    val hoy =
        cadaMinuto(reloj)
            .map { LocalDate.ofInstant(Instant.ofEpochMilli(it), ZONA_PANAMA).toString() }
            .distinctUntilChanged()
    val todo =
        combine(mall, hoy) { m, d -> m to d }
            .flatMapLatest { (m, d) ->
                combine(
                    db.p().espacios(m, d),
                    db.p().publicaciones(m, d),
                    // la factura se puede registrar después: la campaña se ve unos días más
                    db.p().campanas(m, d, LocalDate.parse(d).minusDays(DIAS_PARA_REGISTRAR).toString()),
                    ::Vitrina,
                )
            }
    return combine(todo, funciones) { v, f -> v.sinApagados(f) }.distinctUntilChanged()
}

private const val DIAS_PARA_REGISTRAR = 30L
