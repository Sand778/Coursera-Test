package com.rutamall.creador.oficina

import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.cuenta.ErrorCuenta
import com.rutamall.nucleo.datos.Campana
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.medicion.Reportes
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/**
 * Sin servidor: lo que se publica aquí se ve en «Ver como», en este mismo teléfono. Aplica las mismas reglas que el
 * servidor.
 */
class EscaparateLocal(private val pruebas: Piezas, private val anota: suspend (String, String) -> Unit) : Escaparate {
    private val p
        get() = pruebas.db.p()

    override suspend fun todo() =
        EnVenta(
            p.todosLosEspacios().first().filter { !it.demo },
            p.todasLasPublicaciones().first().filter { !it.demo },
            p.todasLasCampanas().first().filter { !it.demo },
        )

    override suspend fun guarda(e: Espacio, foto: ByteArray?) {
        e.problema()?.let { throw ErrorCuenta(it) }
        if (e.estado != Publica.TERMINADO && p.cruza(e.mallId, e.tipo, e.clave, e.desde, e.hasta, e.id) != null)
            throw ErrorCuenta("Ese espacio ya está ocupado en esas fechas.")
        if (foto != null) pruebas.fichas.imagenes.guardar(Imagenes.deAnuncio(e.id), foto)
        p.guarda(e)
        anota("${e.estado.verbo} un espacio", "${e.titulo}, del ${e.desde} al ${e.hasta}")
    }

    override suspend fun guarda(p: Publicacion) {
        p.problema()?.let { throw ErrorCuenta(it) }
        val tope = pruebas.config.actual.limites.avisosLocalMes
        if (
            p.tipo == TipoPublicacion.FAVORITOS &&
                p.estado == Publica.PUBLICADO &&
                this.p.avisosDelMes(p.localId.orEmpty(), p.desde.take(7), p.id) >= tope
        )
            throw ErrorCuenta("Ese local ya mandó su aviso de este mes.")
        this.p.guarda(p)
        anota("${p.estado.verbo} una publicación", p.titulo)
    }

    override suspend fun guarda(c: Campana) {
        c.problema(c.estado != Publica.BORRADOR)?.let { throw ErrorCuenta(it) }
        val antes = p.todasLasCampanas().first().firstOrNull { it.id == c.id }
        fun reglas(x: Campana) = listOf(x.centavosBoleto, x.locales, x.desde)
        if (antes != null && reglas(antes) != reglas(c) && p.boletosDe(c.id).isNotEmpty())
            throw ErrorCuenta("Ya hay boletos de esta campaña: no se pueden cambiar las reglas.")
        p.guarda(c)
        anota("${c.estado.verbo} una campaña", "${c.nombre} · ${c.permiso}")
    }

    override suspend fun borra(e: Espacio) {
        p.borraEspacio(e.id)
        pruebas.fichas.imagenes.borrar(Imagenes.deAnuncio(e.id))
    }

    override suspend fun borra(p: Publicacion) = this.p.borraPublicacion(p.id)

    override suspend fun borra(c: Campana) = p.borraCampana(c.id)

    override suspend fun boletos(c: Campana): List<BoletoVisto> {
        anota("Exportó los boletos", c.nombre)
        val q = pruebas.db.q()
        return p.boletosDe(c.id).map { b ->
            val u = q.usuarioYa(b.usuarioId)
            val f = q.factura(b.facturaId)
            BoletoVisto(
                u?.usuario.orEmpty(),
                u?.correo.orEmpty(),
                f?.comercio.orEmpty(),
                f?.fecha.orEmpty(),
                f?.centavos ?: 0,
                b.cuantos,
            )
        }
    }

    override suspend fun codigos() = p.codigosPorMes()

    override suspend fun eventos(desde: LocalDate, hasta: LocalDate) =
        Reportes.sinRaros(
            p.sumaEventos(desde.toString(), hasta.toString()),
            pruebas.config.actual.limites.minimoReporte,
        )

    private val Publica.verbo
        get() =
            when (this) {
                Publica.BORRADOR -> "Preparó"
                Publica.PUBLICADO -> "Publicó"
                Publica.TERMINADO -> "Terminó"
            }
}
