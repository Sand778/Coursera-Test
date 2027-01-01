package com.rutamall.creador.oficina

import androidx.compose.foundation.layout.size
import com.rutamall.creador.datos.Anotacion
import com.rutamall.creador.datos.Cobro
import com.rutamall.creador.datos.Repaso
import com.rutamall.creador.datos.TallerBD
import com.rutamall.creador.pantallas.ajustes.accion
import com.rutamall.creador.pantallas.malls.estado
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.datos.FotoLocal
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.Revision
import com.rutamall.nucleo.datos.Suscripcion
import com.rutamall.nucleo.puntos.dolares
import java.io.File
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Sin servidor: atiende lo que se hizo probando en este mismo teléfono. */
class OficinaLocal(
    private val pruebas: Piezas,
    private val bd: TallerBD,
    private val repaso: Repaso,
    private val reloj: Clock,
) : Oficina {
    private val q
        get() = pruebas.db.q()

    override suspend fun pendientes(): List<Pendiente> =
        q.todosLosComercios().filter { it.estado == "PENDIENTE" }.map { Pendiente.Solicitud(it) } +
            q.todasLasDudosas().map { f ->
                Pendiente.Dudosa(
                    f.id,
                    f.usuarioId,
                    q.usuarioYa(f.usuarioId)?.usuario.orEmpty(),
                    f.localId,
                    f.mallId,
                    f.comercio,
                    f.centavos,
                    f.fecha,
                    f.numero,
                    f.motivo,
                    f.foto,
                )
            } +
            p.fichasPorRevisar().map { Pendiente.Ficha(it) } +
            p.fotosPorRevisar().map { Pendiente.Foto(it) } +
            reportados() +
            q.envioCorrecciones().map { Pendiente.Posicion(it.localId, it.mallId, it.piso, it.x, it.y) } +
            vencidos(cobros(), LocalDate.now(reloj))

    private val p
        get() = pruebas.db.p()

    private suspend fun reportados() =
        p.reportes()
            .groupBy { it.tipo to it.ref }
            .map { (k, l) ->
                val (texto, autor) = contenido(k.first, k.second)
                val r = l.first()
                Pendiente.Reportado(r.tipo, r.ref, r.localId, r.mallId, l.size, r.motivo, texto, autor)
            }

    /** Lo que se reportó y quién lo escribió. */
    private suspend fun contenido(tipo: String, ref: String): Pair<String, String> =
        when (tipo) {
            "RESENA" -> p.resena(ref)?.let { it.texto to it.nombre }
            "COMENTARIO" -> p.comentario(ref)?.let { it.texto to it.nombre }
            "PRECIO" -> p.precio(ref)?.let { "${it.producto} · ${dolares(it.centavos)}" to it.nombre }
            else -> null
        } ?: ("" to "")

    private suspend fun quita(r: Pendiente.Reportado) {
        when (r.tipo) {
            "RESENA" -> q.borraResena(r.ref)
            "COMENTARIO" -> q.borraComentario(r.ref)
            "PRECIO" -> q.borraPrecio(r.ref)
            "FOTO" -> p.foto(r.ref)?.let { borraFoto(it) }
        }
    }

    private suspend fun borraFoto(f: FotoLocal) {
        p.borraFoto(f.id)
        pruebas.fichas.imagenes.borrar(Imagenes.deFoto(f))
    }

    override suspend fun decide(p: Pendiente, aprueba: Boolean) {
        val estado = if (aprueba) Revision.APROBADA else Revision.RECHAZADA
        when (p) {
            is Pendiente.Ficha -> {
                this.p.borraFicha(p.id, Revision.REVISION)
                this.p.guarda(p.ficha.copy(estado = estado))
            }
            is Pendiente.Foto -> {
                // el logo nuevo reemplaza al anterior
                if (aprueba && p.foto.logo)
                    this.p
                        .fotos(p.foto.localId)
                        .first()
                        .filter { it.logo && it.estado == estado }
                        .forEach {
                            borraFoto(it)
                        }
                this.p.guarda(p.foto.copy(estado = estado))
            }
            is Pendiente.Reportado -> {
                if (!aprueba) quita(p)
                this.p.cierraReporte(p.tipo, p.ref)
            }
            is Pendiente.Solicitud -> q.guarda(p.comercio.copy(estado = if (aprueba) "APROBADO" else "RECHAZADO"))
            is Pendiente.Dudosa -> q.factura(p.id)?.let { pruebas.programa.revisar(it, aprueba) }
            is Pendiente.Posicion -> {
                if (aprueba) repaso.mueve(p.localId, p.mallId, p.piso, Punto(p.x, p.y))
                q.borraCorreccion(p.localId)
            }
            is Pendiente.Vencido -> if (aprueba) guarda(p.cobro.copy(cobrado = LocalDate.now(reloj).toString()))
        }
        anota(p.accion(aprueba), p.detalle())
    }

    override suspend fun foto(p: Pendiente.Dudosa): ByteArray? =
        withContext(Dispatchers.IO) { p.foto?.let(::File)?.takeIf { it.exists() }?.readBytes() }

    override suspend fun aliados(): List<Aliado> {
        val planes = q.suscripciones().associateBy { it.localId }
        return q.todosLosComercios().map { Aliado(it, planes[it.localId]) }
    }

    override suspend fun guarda(s: Suscripcion) {
        q.guarda(s)
        anota("Cambió un plan", "${s.localId} · ${s.plan} hasta ${s.hasta}")
    }

    override suspend fun cobros() = bd.q().cobros().first()

    override suspend fun guarda(c: Cobro) {
        bd.q().guarda(c)
        anota("Registró un cobro", "${c.cliente} · ${dolares(c.centavos)}")
    }

    override suspend fun borraCobro(id: String) {
        bd.q().borraCobro(id)
        anota("Borró un cobro", id)
    }

    override suspend fun equipo(): List<Miembro>? = null

    override suspend fun pon(correo: String, rol: Rol) = error("No hay equipo sin servidor")

    override suspend fun quita(m: Miembro) = error("No hay equipo sin servidor")

    override suspend fun bitacora() = bd.q().bitacora().first()

    internal suspend fun anota(accion: String, detalle: String) =
        bd.q().anota(Anotacion(fecha = reloj.millis(), quien = "Este teléfono", accion = accion, detalle = detalle))
}

internal fun vencidos(l: List<Cobro>, hoy: LocalDate) =
    l.filter { it.cobrado == null && it.vence < hoy.toString() }.map { Pendiente.Vencido(it) }

private fun Pendiente.accion(aprueba: Boolean) =
    when (this) {
        is Pendiente.Ficha -> if (aprueba) "Aprobó una ficha" else "Rechazó una ficha"
        is Pendiente.Foto -> if (aprueba) "Aprobó una foto" else "Rechazó una foto"
        is Pendiente.Reportado -> if (aprueba) "Dejó algo reportado" else "Quitó algo reportado"
        is Pendiente.Solicitud -> if (aprueba) "Aprobó un comercio" else "Rechazó un comercio"
        is Pendiente.Dudosa -> if (aprueba) "Aprobó una factura" else "Rechazó una factura"
        is Pendiente.Posicion -> if (aprueba) "Aceptó una posición" else "Descartó una posición"
        is Pendiente.Vencido -> "Marcó un cobro como pagado"
    }

private fun Pendiente.detalle() =
    when (this) {
        is Pendiente.Ficha -> ficha.localId
        is Pendiente.Foto -> foto.localId
        is Pendiente.Reportado -> localId
        is Pendiente.Solicitud -> comercio.nombre
        is Pendiente.Dudosa -> "$comercio · ${dolares(centavos)}"
        is Pendiente.Posicion -> localId
        is Pendiente.Vencido -> "${cobro.cliente} · ${dolares(cobro.centavos)}"
    }
