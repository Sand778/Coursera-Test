package com.rutamall.nucleo.pantallas.ruta

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.getOrNull
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.MallAbierto
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.lugar
import com.rutamall.nucleo.medicion.Evento
import com.rutamall.nucleo.rutas.Giro
import com.rutamall.nucleo.rutas.Gps
import com.rutamall.nucleo.rutas.Indicaciones
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.Parada
import com.rutamall.nucleo.rutas.Ruta
import com.rutamall.nucleo.rutas.paradaSugerida
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Modelo
import com.rutamall.nucleo.ui.ofertas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/** A dónde se va y por dónde. La ruta se vuelve a calcular si cambia el origen o si se evitan escaleras. */
class RutaModelo(z: Piezas, private val id: String) : Modelo(z) {
    sealed interface Estado

    data object Cargando : Estado

    /** El destino ya no existe en el mapa. */
    data object SinDestino : Estado

    data class Lista(
        val abierto: MallAbierto,
        val origen: Lugar?,
        val destino: Lugar,
        /** Nula si falta el origen o si no hay camino. */
        val ruta: Ruta?,
        val textos: Indicaciones?,
    ) : Estado {
        val mall
            get() = abierto.mall
    }

    private var estadoYa: Estado = Cargando

    val estado: StateFlow<Estado> =
        combine(
                z.malls.abiertoYOrigen,
                z.ajustes.valor.map { it.accesible }.distinctUntilChanged(),
            ) { (a, origen), sinEscaleras ->
                if (a == null) return@combine Cargando
                val destino = destinoEn(a) ?: return@combine SinDestino
                val r = origen?.let { a.rutas.calcular(it, destino, sinEscaleras) }
                Lista(a, origen, destino, r, r?.let { Indicaciones(a.mall, it) })
            }
            .flowOn(Dispatchers.Default)
            .onEach { if ((it as? Lista)?.ruta !== (estadoYa as? Lista)?.ruta) volverAlInicio() }
            .onEach {
                estadoYa = it
                if ((it as? Lista)?.ruta != null) mide(Evento.PIDIO_RUTA)
            }
            .mantener(Cargando)
    /** Una sola parada pagada, si queda de camino y la persona no la ocultó. */
    val parada: StateFlow<Parada?> =
        combine(estado, z.vitrina, z.ajustes.valor) { e, v, p ->
                val libres = v.paradas.filter { it.id !in p.ocultas }
                if (e !is Lista || e.origen == null || e.ruta == null || libres.isEmpty()) return@combine null
                val limite = z.config.actual.limites.paradaDesvioMetros
                paradaSugerida(e.mall, e.abierto.rutas, e.origen, e.destino, libres, limite, p.accesible)
            }
            .flowOn(Dispatchers.Default)
            .mantener(null)

    /** La oferta que se muestra al llegar. */
    val oferta: StateFlow<Promo?> =
        combine(z.ofertas(), z.funciones) { l, f ->
                if (Funcion.PROMOS in f) l.firstOrNull { it.localId == id } else null
            }
            .mantener(null)

    /** Metros recorridos y paso actual. */
    var avance by mutableDoubleStateOf(0.0)
        private set

    var paso by mutableIntStateOf(0)
        private set

    private val ruta
        get() = (estadoYa as? Lista)?.ruta

    val actual
        get() = ruta?.pasos?.getOrNull(paso)

    private fun destinoEn(a: MallAbierto): Lugar? =
        when {
            id == AUTO -> z.malls.auto(txt(R.string.ruta_tu_auto))
            id.startsWith(SERVICIO) -> a.mall.servicios.getOrNull(id.drop(SERVICIO.length).toIntOrNull() ?: -1)?.lugar()
            else -> a.mall.porId[id]?.let { Lugar.de(it) }
        }

    private fun volverAlInicio() {
        avance = 0.0
        paso = 0
    }

    fun irA(n: Int) {
        val r = ruta ?: return
        val k = n.coerceIn(0, r.pasos.lastIndex)
        paso = k
        if (k == r.pasos.lastIndex) mide(Evento.LLEGO)
        avance = if (k == r.pasos.lastIndex) r.largo else r.pasos[k].desde
    }

    private val medidos = mutableSetOf<Evento>()

    /** Cuenta una vez por ruta, y solo si se va a un local. */
    private fun mide(e: Evento) {
        val local = (estadoYa as? Lista)?.destino?.localId ?: return
        if (medidos.add(e)) z.medicion.anota(e, local)
    }

    fun ocultar(p: Parada) = z.ajustes.cambia { it.copy(ocultas = it.ocultas + p.espacio.id) }

    /** Camina unos metros dentro del paso actual. En escaleras y elevadores se espera a que la persona confirme. */
    fun caminar(metros: Double) {
        val p = actual ?: return
        if (p.cambiaPiso || p.giro == Giro.LLEGADA) return
        avance = (avance + metros).coerceAtMost(p.hasta)
        if (avance >= p.hasta - .4) irA(paso + 1)
    }

    /** Solo se confía en el GPS cuando dice ser preciso, y nunca devuelve a la persona hacia atrás. */
    fun corregirCon(g: Gps) {
        val m = (estadoYa as? Lista)?.mall ?: return
        val r = ruta ?: return
        val p = actual ?: return
        if (g.error > 12 || p.cambiaPiso) return
        val q = m.aMetros(g.lat, g.lon)
        val cerca =
            generateSequence(p.desde) { it + 1 }
                .takeWhile { it <= p.hasta }
                .map { s -> s to r.en(s).second.distancia(q) }
                .filter { it.second < 14 }
                .minByOrNull { it.second } ?: return
        if (cerca.first > avance) avance = avance * .5 + cerca.first * .5
    }

    /** Al terminar, la próxima ruta parte de aquí. */
    fun terminar() {
        (estadoYa as? Lista)?.let { z.malls.origen = it.destino }
    }

    companion object {
        const val AUTO = "auto"
        const val SERVICIO = "poi-"
        const val PASO_M = .72
    }
}
