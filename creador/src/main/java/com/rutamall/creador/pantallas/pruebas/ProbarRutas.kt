package com.rutamall.creador.pantallas.pruebas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.laboratorio.Hallazgo
import com.rutamall.creador.laboratorio.revisaRutas
import com.rutamall.creador.pantallas.EligeLocal
import com.rutamall.creador.pantallas.EligeMall
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Par
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.rutas.Indicaciones
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.Ruta
import com.rutamall.nucleo.rutas.Rutas
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.FilaLocal
import com.rutamall.nucleo.ui.comun.Interruptor
import com.rutamall.nucleo.ui.comun.Seccion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class RutasModelo(t: Taller) : ModeloTaller(t) {
    val malls
        get() = t.mapas.manifiesto.value.malls

    var mallId by mutableStateOf(malls.first().id)
        private set

    /** Con las correcciones de este teléfono. */
    var mall by mutableStateOf<Mall?>(null)
        private set

    var desde by mutableStateOf<Local?>(null)
    var hasta by mutableStateOf<Local?>(null)
    var sinEscaleras by mutableStateOf(false)
    var hallazgos by mutableStateOf<List<Hallazgo>?>(null)
        private set

    var revisando by mutableStateOf(false)
        private set

    init {
        ver(mallId)
    }

    fun ver(id: String) {
        mallId = id
        desde = null
        hasta = null
        hallazgos = null
        hacer { mall = t.repaso.mall(id).first().mall }
    }

    fun ruta(): Ruta? {
        val m = mall ?: return null
        return Rutas(m).calcular(Lugar.de(desde ?: return null), Lugar.de(hasta ?: return null), sinEscaleras)
    }

    fun revisa() {
        val m = mall ?: return
        revisando = true
        hacer {
            hallazgos = withContext(Dispatchers.Default) { revisaRutas(m) }
            revisando = false
        }
    }
}

@Composable
fun PantallaProbarRutas(t: Taller, nav: NavHostController) {
    val m = modeloDe { RutasModelo(t) }
    val mall = m.mall
    Hoja("Probar rutas", { nav.popBackStack() }) {
        item { EligeMall(m.malls, m.mallId, m::ver) }
        if (mall == null) return@Hoja
        item { Seccion("Entre dos locales") }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EligeLocal("Desde", mall, m.desde) { m.desde = it }
                EligeLocal("Hasta", mall, m.hasta) { m.hasta = it }
            }
        }
        item {
            Interruptor("Sin escaleras", "Solo elevadores.", m.sinEscaleras) { m.sinEscaleras = it }
        }
        item { Resultado(m, mall) }
        item { Seccion("Revisar todo el mall") }
        item {
            BotonSol(
                if (m.revisando) "Revisando…" else "Revisar los ${mall.locales.size} locales",
                Icons.Rounded.Route,
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                !m.revisando,
                m::revisa,
            )
        }
        val h = m.hallazgos ?: return@Hoja
        val graves = h.count { it.grave }
        item {
            Nota(
                if (h.isEmpty()) "Se llega a todos los locales y ninguna ruta se ve rara."
                else "$graves sin camino y ${h.size - graves} con una ruta rara."
            )
        }
        items(h.sortedByDescending { it.grave }, { it.local.id }) { x ->
            FilaLocal(
                x.local,
                mall,
                extra = x.problema,
                alTocar = { nav.navigate("editor/${mall.id}?local=${x.local.id}") },
            )
        }
    }
}

@Composable
private fun Resultado(m: RutasModelo, mall: Mall) {
    val desde = m.desde ?: return
    val hasta = m.hasta ?: return
    val r = remember(mall, desde, hasta, m.sinEscaleras) { m.ruta() }
    if (r == null) {
        Nota("No hay camino entre ${desde.name} y ${hasta.name}.")
        return
    }
    val frases = remember(r) { Indicaciones(mall, r) }
    Tarjeta {
        Par("${r.minutos} min caminando", "${r.metros} m", true)
        r.pasos.forEachIndexed { i, p -> Text("${i + 1}. ${frases.completa(p)}") }
    }
}
