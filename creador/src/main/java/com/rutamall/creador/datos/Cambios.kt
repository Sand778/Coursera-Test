package com.rutamall.creador.datos

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rutamall.nucleo.datos.Injerto
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.Servicio
import com.rutamall.nucleo.datos.movido
import com.rutamall.nucleo.datos.normalizado
import com.rutamall.nucleo.rutas.Medio
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable

/** Lo que un dueño cambió de un local. Solo se guarda lo que cambió: null es «como está en el mapa». */
@Serializable
@Entity(indices = [Index("mallId")])
data class CambioLocal(
    @PrimaryKey val id: String,
    val mallId: String = "",
    /** La posición solo se exporta cuando alguien la comprobó en el mall. */
    val piso: Int? = null,
    val x: Double? = null,
    val y: Double? = null,
    val verificado: String? = null,
    val nombre: String? = null,
    val cat: String? = null,
    val unidad: String? = null,
    val telefono: String? = null,
    val web: String? = null,
    val horario: List<List<Int>?>? = null,
    val cerrado: Boolean = false,
    val nuevo: Boolean = false,
    val fecha: Long = 0,
    /** Ya lo tiene el servidor. */
    val sinc: Boolean = false,
) {
    val lugar
        get() = if (piso != null && x != null && y != null) piso to Punto(x, y) else null
}

/** Baños, cajeros, escaleras, elevadores y entradas que un dueño movió, agregó o quitó. */
@Serializable
@Entity(indices = [Index("mallId")])
data class CambioServicio(
    @PrimaryKey val id: String,
    val mallId: String = "",
    val tipo: String,
    val nombre: String,
    val piso: Int,
    val x: Double,
    val y: Double,
    val verificado: String? = null,
    val quitado: Boolean = false,
    val nuevo: Boolean = false,
    /** Un elevador o una escalera nuevos se guardan una vez por piso; el grupo dice cuáles se conectan. */
    val grupo: String? = null,
    val fecha: Long = 0,
)

fun dia(ms: Long, zona: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zona).toLocalDate()

private fun tipos(kind: String) =
    when (kind) {
        "elevator" -> setOf(tipo(Medio.ELEVADOR))
        "escalator" -> setOf(tipo(Medio.ESCALERA_ELECTRICA), tipo(Medio.ESCALERA_FIJA))
        else -> emptySet()
    }

private fun tipo(m: Medio) =
    when (m) {
        Medio.ESCALERA_ELECTRICA -> 1
        Medio.ELEVADOR -> 2
        Medio.ESCALERA_FIJA -> 3
    }

/** El mall como quedará al publicar. El mismo cálculo está en `tools/correcciones.py`. */
fun Mall.conCambios(l: List<CambioLocal>, s: List<CambioServicio>): Mall {
    if (l.isEmpty() && s.isEmpty()) return this
    val inj = Injerto(this)
    val locales = cambiaLocales(inj, l)
    val (servicios, tramos) = cambiaServicios(inj, s)
    return copy(locales = locales, servicios = servicios, nodos = inj.nodos, tramos = tramos)
}

private fun Mall.cambiaLocales(inj: Injerto, l: List<CambioLocal>): List<Local> {
    val cambios = l.associateBy { it.id }
    val quedan = locales.filter { cambios[it.id]?.cerrado != true }
    val editados = quedan.map { s -> cambios[s.id]?.let { aplica(inj, s, it) } ?: s }
    val conocidos = locales.map { it.id }.toSet()
    val nuevos =
        l.filter { c ->
                c.nuevo &&
                    !c.cerrado &&
                    c.id !in conocidos &&
                    c.lugar != null &&
                    quedan.none { it.name.normalizado() == c.nombre.orEmpty().normalizado() && it.piso == c.piso }
            }
            .map { c ->
                val vacio =
                    Local(
                        c.id,
                        c.nombre.orEmpty(),
                        -99,
                        cat = c.cat.orEmpty(),
                        x = 0.0,
                        y = 0.0,
                        lat = 0.0,
                        lon = 0.0,
                        nodo = 0,
                        poly = emptyList(),
                    )
                aplica(inj, vacio, c)
            }
    return (editados + nuevos).sortedBy { it.name.normalizado() }
}

private fun Mall.aplica(inj: Injerto, s: Local, c: CambioLocal): Local {
    val t =
        s.copy(
            name = c.nombre ?: s.name,
            cat = c.cat ?: s.cat,
            unit = c.unidad ?: s.unit,
            phone = c.telefono ?: s.phone,
            url = c.web ?: s.url,
            hours = c.horario ?: s.hours,
        )
    val (piso, p) = c.lugar ?: return t
    return if (pisos.none { it.id == piso }) t else t.movido(this, inj, piso, p)
}

private fun Mall.cambiaServicios(
    inj: Injerto,
    l: List<CambioServicio>,
): Pair<List<Servicio>, List<List<Int>>> {
    val todos = servicios.associateByTo(LinkedHashMap()) { it.id }
    var quitados = emptyList<Pair<Int, Set<Int>>>()
    for (c in l) {
        val p = todos[c.id]
        if (c.quitado) {
            todos.remove(c.id)
            if (p != null) quitados = quitados + (p.nodo to tipos(c.tipo))
            continue
        }
        if (p == null && !c.nuevo) continue
        val n = inj.une(Punto(c.x, c.y), c.piso) ?: continue
        if (p != null) inj.muda(p.nodo, n, tipos(c.tipo))
        val (la, lo) = aGps(Punto(c.x, c.y))
        todos[c.id] = Servicio(c.tipo, c.piso, c.nombre, c.x, c.y, n, 4, la, lo, c.id)
    }
    val conexiones =
        l.filter { it.nuevo && !it.quitado && it.grupo != null && it.id in todos }
            .groupBy { it.tipo to it.grupo }
            .flatMap { (k, g) ->
                val medio = if (k.first == "elevator") Medio.ELEVADOR else Medio.ESCALERA_ELECTRICA
                g.sortedBy { it.piso }
                    .zipWithNext { a, b ->
                        listOf(todos.getValue(a.id).nodo, todos.getValue(b.id).nodo, tipo(medio))
                    }
            }
    val tramos =
        inj.tramos.filter { (a, b, t) -> quitados.none { (n, tt) -> t in tt && (a == n || b == n) } } + conexiones
    return todos.values.toList() to tramos
}
