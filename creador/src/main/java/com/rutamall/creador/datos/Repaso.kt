package com.rutamall.creador.datos

import androidx.room.withTransaction
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Mapas
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.Retoque
import com.rutamall.nucleo.datos.Servicio
import com.rutamall.nucleo.datos.normalizado
import com.rutamall.nucleo.datos.nuevoId
import com.rutamall.nucleo.ui.mapa.dentro
import java.time.Clock
import java.time.LocalDate
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/** Un mall con lo que los dueños cambiaron en este teléfono. */
class Repasado(val base: Mall, val mall: Mall, val cambios: Map<String, CambioLocal>, val servicios: Int) {
    val avance = Avance.de(mall)

    /** Ya se pasó por aquí: está verificado o se marcó como cerrado. */
    fun visto(id: String) = cambios[id]?.cerrado == true || mall.porId[id]?.conf == 4
}

data class Avance(val total: Int, val verificados: Int, val aproximados: Int, val sinCategoria: Int) {
    companion object {
        private val claves = Categoria.entries.map { it.clave }.toSet()

        fun de(m: Mall) =
            Avance(
                m.locales.size,
                m.locales.count { it.conf == 4 },
                m.locales.count { it.conf == 1 },
                m.locales.count { it.cat !in claves },
            )
    }
}

/** Lo que los dueños corrigen del mapa. Se guarda en el teléfono: funciona sin internet. */
class Repaso(private val bd: TallerBD, private val mapas: Mapas, private val reloj: Clock) {
    private val q
        get() = bd.q()

    fun retoques(mallId: String): Flow<Retoque> =
        combine(q.cambios(mallId), q.cambiosServicio(mallId)) { l, s -> { m: Mall -> m.conCambios(l, s) } }

    fun mall(id: String): Flow<Repasado> =
        combine(mapas.manifiesto, q.cambios(id), q.cambiosServicio(id)) { _, l, s ->
                val base = mapas.mall(id)
                Repasado(base, base.conCambios(l, s), l.associateBy { it.id }, s.size)
            }
            .flowOn(Dispatchers.Default)

    private fun hoy() = LocalDate.now(reloj).toString()

    private suspend fun cambia(id: String, mallId: String, f: (CambioLocal) -> CambioLocal) = bd.withTransaction {
        q.guarda(f(q.cambio(id) ?: CambioLocal(id, mallId)).copy(fecha = reloj.millis(), sinc = false))
    }

    suspend fun estaBien(l: Local, mallId: String) = mueve(l.id, mallId, l.piso, Punto(l.x, l.y))

    suspend fun mueve(id: String, mallId: String, piso: Int, p: Punto) =
        cambia(id, mallId) {
            it.copy(piso = piso, x = decimo(p.x), y = decimo(p.y), verificado = hoy(), cerrado = false)
        }

    suspend fun yaNoExiste(id: String, mallId: String) =
        cambia(id, mallId) { it.copy(cerrado = true, verificado = hoy()) }

    /** Vuelve a lo que dice el mapa publicado. */
    suspend fun deshace(id: String) = q.borraCambio(id)

    /** Cambia los datos del local. Se guarda solo lo que es distinto al mapa publicado. */
    suspend fun ficha(base: Local?, id: String, mallId: String, n: Ficha) =
        cambia(id, mallId) {
            it.copy(
                nombre = n.nombre.takeIf { v -> v != base?.name },
                cat = n.cat.takeIf { v -> v != base?.cat },
                unidad = n.unidad.takeIf { v -> v != base?.unit.orEmpty() },
                telefono = n.telefono.takeIf { v -> v != base?.phone.orEmpty() },
                web = n.web.takeIf { v -> v != base?.url.orEmpty() },
                horario = n.horario.takeIf { v -> v != base?.hours },
            )
        }

    /** Un local que no estaba en el mapa. Devuelve su identificador. */
    suspend fun abrio(m: Mall, nombre: String, cat: String, piso: Int, p: Punto): String {
        val lema = nombre.normalizado().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        val id = "${m.id}-n-$lema".let { if (q.cambio(it) == null) it else "$it-${nuevoId().take(4)}" }
        cambia(id, m.id) {
            it.copy(
                nombre = nombre.trim(),
                cat = cat,
                piso = piso,
                x = decimo(p.x),
                y = decimo(p.y),
                verificado = hoy(),
                nuevo = true,
            )
        }
        return id
    }

    private fun de(s: Servicio, mallId: String) =
        CambioServicio(s.id, mallId, s.kind, s.name, s.piso, s.x, s.y, hoy(), fecha = reloj.millis())

    suspend fun mueve(s: Servicio, mallId: String, piso: Int, p: Punto) {
        val antes = q.cambioServicio(s.id) ?: de(s, mallId)
        q.guarda(antes.copy(piso = piso, x = decimo(p.x), y = decimo(p.y), verificado = hoy(), fecha = reloj.millis()))
    }

    /** Un elevador o una escalera se agrega en cada piso donde para; los demás, en uno solo. */
    suspend fun agrega(mallId: String, tipo: String, nombre: String, pisos: List<Int>, p: Punto) {
        val g = nuevoId().take(6)
        bd.withTransaction {
            pisos.forEach { f ->
                q.guarda(
                    CambioServicio(
                        "$tipo-$f-n$g",
                        mallId,
                        tipo,
                        nombre.trim(),
                        f,
                        decimo(p.x),
                        decimo(p.y),
                        hoy(),
                        nuevo = true,
                        grupo = g.takeIf { pisos.size > 1 },
                        fecha = reloj.millis(),
                    )
                )
            }
        }
    }

    suspend fun quita(s: Servicio, mallId: String) {
        val antes = q.cambioServicio(s.id)
        if (antes?.nuevo == true) q.borraServicio(s.id)
        else q.guarda((antes ?: de(s, mallId)).copy(quitado = true, verificado = hoy(), fecha = reloj.millis()))
    }

    suspend fun exportables() = Correcciones.de(q.cambiosYa(), q.todosLosServicios())

    private fun decimo(v: Double) = Math.round(v * 10) / 10.0
}

data class Ficha(
    val nombre: String,
    val cat: String,
    val unidad: String,
    val telefono: String,
    val web: String,
    val horario: List<List<Int>?>?,
) {
    companion object {
        fun de(l: Local) = Ficha(l.name, l.cat, l.unit, l.phone, l.url, l.hours)
    }
}

/** ¿Cae dentro del edificio, o a menos de seis metros de la pared? Fuera de ahí fue un error del dedo. */
fun Mall.enEdificio(piso: Int, p: Punto): Boolean {
    val c = piso(piso).outline
    if (dentro(c, p.x, p.y)) return true
    val n = c.size / 2
    return (0 until n).any { i ->
        val j = (i + 1) % n
        alTramo(p, c[2 * i].toDouble(), c[2 * i + 1].toDouble(), c[2 * j].toDouble(), c[2 * j + 1].toDouble()) <= ORILLA
    }
}

internal fun alTramo(p: Punto, ax: Double, ay: Double, bx: Double, by: Double): Double {
    val dx = bx - ax
    val dy = by - ay
    val l2 = dx * dx + dy * dy
    val k = if (l2 == 0.0) 0.0 else (((p.x - ax) * dx + (p.y - ay) * dy) / l2).coerceIn(0.0, 1.0)
    return hypot(ax + k * dx - p.x, ay + k * dy - p.y)
}

private const val ORILLA = 6.0
