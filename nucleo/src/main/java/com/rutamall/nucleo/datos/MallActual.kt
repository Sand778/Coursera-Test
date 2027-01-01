package com.rutamall.nucleo.datos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.Rutas
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Un mall listo para buscar y trazar rutas. */
class MallAbierto(val mall: Mall) {
    val buscador = Buscador(mall.locales)
    val rutas = Rutas(mall)
}

/** Cambia un mapa antes de usarlo. El Creador lo usa para mostrar lo que los dueños todavía no publican. */
typealias Retoque = (Mall) -> Mall

/** El mall que la persona está mirando y desde dónde parte. Solo se carga uno a la vez. */
@OptIn(ExperimentalCoroutinesApi::class)
class MallActual(
    private val db: BaseDatos,
    mapas: Mapas,
    private val ajustes: Ajustes,
    private val reloj: Clock,
    alcance: CoroutineScope,
    retoques: (String) -> Flow<Retoque>,
) {
    val id: Flow<String> = ajustes.valor.map { it.mallId }.filterNotNull().distinctUntilChanged()
    val abierto: StateFlow<MallAbierto?> =
        combine(id, mapas.manifiesto) { id, _ -> id }
            .flatMapLatest { id ->
                combine(db.q().correcciones(id), retoques(id)) { l, retoca ->
                    MallAbierto(retoca(mapas.mall(id)).conCorrecciones(l))
                }
            }
            .flowOn(Dispatchers.Default)
            .stateIn(alcance, SharingStarted.Eagerly, null)

    private data class Partida(val lugar: Lugar, val mallId: String, val hora: Long)

    private var partida by mutableStateOf<Partida?>(null)

    /** Punto de partida elegido. Se olvida a las dos horas o al cambiar de mall: la persona ya no está ahí. */
    var origen: Lugar?
        get() =
            partida?.takeIf { it.mallId == ajustes.valor.value.mallId && reloj.millis() - it.hora < DOS_HORAS }?.lugar
        set(l) {
            val m = ajustes.valor.value.mallId
            partida = if (l == null || m == null) null else Partida(l, m, reloj.millis())
        }

    /** El origen depende del mall: se leen juntos para que al cambiar de mall no quede una partida del anterior. */
    val abiertoYOrigen: Flow<Pair<MallAbierto?, Lugar?>> =
        combine(abierto, snapshotFlow { partida }) { a, _ -> a to origen }

    fun abrir(id: String) = ajustes.cambia { it.copy(mallId = id) }

    fun estacionar(p: Punto, piso: Int, nota: String) {
        val m = abierto.value ?: return
        ajustes.cambia { it.copy(estacionado = Estacionado(m.mall.id, piso, p.x, p.y, nota.trim(), reloj.millis())) }
    }

    fun olvidarAuto() = ajustes.cambia { it.copy(estacionado = null) }

    /** El auto guardado, si está en el mall abierto. */
    fun auto(nombre: String): Lugar? {
        val a = ajustes.valor.value.estacionado ?: return null
        val m = abierto.value ?: return null
        if (a.mallId != m.mall.id || m.mall.pisos.none { it.id == a.piso }) return null
        val p = Punto(a.x, a.y)
        return Lugar(nombre, listOf(m.rutas.nodoCercano(p, a.piso)), p, a.piso)
    }

    private companion object {
        const val DOS_HORAS = 2 * 3_600_000L
    }
}

fun Servicio.lugar() = Lugar(name, listOf(nodo), Punto(x, y), piso)
