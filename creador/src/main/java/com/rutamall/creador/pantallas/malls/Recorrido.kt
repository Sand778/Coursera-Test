package com.rutamall.creador.pantallas.malls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.datos.Pasillo
import com.rutamall.creador.datos.Repasado
import com.rutamall.creador.datos.recorrido
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Selva
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.FilaLocal
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.comun.donde
import com.rutamall.nucleo.ui.comun.letraGrande
import com.rutamall.nucleo.ui.mapa.Camara
import com.rutamall.nucleo.ui.mapa.Plano
import com.rutamall.nucleo.ui.tema.Tono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class RecorridoModelo(t: Taller, private val mallId: String) : ModeloTaller(t) {
    val repasado = t.repaso.mall(mallId).mantener(null)

    /** El orden sale del mapa publicado: lo que se mueve caminando no cambia la fila. */
    var pasillos by mutableStateOf<List<Pasillo>?>(null)
        private set

    private var orden = emptyList<Local>()
    var actual by mutableStateOf<String?>(null)
    val cam = Camara()
    val total
        get() = orden.size

    init {
        hacer {
            val r = t.repaso.mall(mallId).first()
            val p = withContext(Dispatchers.Default) { recorrido(r.base) }
            orden = p.flatMap { it.locales }
            // se sigue después del último que se revisó, no desde el principio
            val ultimo = orden.filter { r.visto(it.id) }.maxByOrNull { r.cambios[it.id]?.fecha ?: 0 }
            actual = siguiente(r, ultimo?.id) ?: orden.firstOrNull()?.id
            pasillos = p
        }
    }

    /** El que sigue sin revisar; al llegar al final, vuelve a los que se saltaron. */
    private fun siguiente(r: Repasado, id: String?): String? {
        val i = orden.indexOfFirst { it.id == id }
        return (orden.drop(i + 1) + orden.take(i + 1)).firstOrNull { it.id != id && !r.visto(it.id) }?.id
    }

    fun vistos(r: Repasado) = orden.count { r.visto(it.id) }

    fun salta(r: Repasado) {
        actual = siguiente(r, actual) ?: actual
    }

    fun estaBien(r: Repasado, l: Local) = hacer {
        t.repaso.estaBien(l, mallId)
        salta(r)
    }

    fun yaNoExiste(r: Repasado, l: Local) = hacer {
        t.repaso.yaNoExiste(l.id, mallId)
        t.avisa("${l.name} ya no saldrá en el mapa.")
        salta(r)
    }

    /** Al volver del editor, si ya quedó verificado, se pasa al que sigue. */
    fun alVolver(r: Repasado) {
        if (actual?.let(r::visto) == true) salta(r)
    }
}

@Composable
fun PantallaRecorrido(t: Taller, nav: NavHostController, mallId: String) {
    val m = modeloDe { RecorridoModelo(t, mallId) }
    val r = m.repasado.collectAsStateWithLifecycle().value
    val pasillos = m.pasillos
    Column(Modifier.fillMaxSize()) {
        Encabezado(r?.let { "Recorrer ${it.mall.short}" } ?: "Recorrer", { nav.popBackStack() }, Selva)
        if (r == null || pasillos == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Nota("Ordenando los locales por pasillo…")
            return@Column
        }
        val l = m.actual?.let { r.mall.porId[it] ?: r.base.porId[it] }
        val listo = m.vistos(r) == m.total
        if (l != null && !listo) {
            MapaChico(m, r, l)
            Pregunta(m, r, l, nav)
        } else
            Vacio(
                Icons.Rounded.Check,
                "¡Recorrido completo!",
                "Revisaste los ${m.total} locales. Ahora exporta los cambios para publicarlos.",
                boton = "Exportar",
            ) {
                nav.navigate("exportar")
            }
        Fila(m, r, pasillos, Modifier.weight(1f))
    }
}

@Composable
private fun MapaChico(m: RecorridoModelo, r: Repasado, l: Local) {
    val cam = m.cam
    LaunchedEffect(l.id, cam.tam) {
        if (cam.tam == Size.Zero) return@LaunchedEffect
        val x = l.x.toFloat()
        val y = l.y.toFloat()
        val c = listOf(Offset(x - VISTA, y - VISTA), Offset(x + VISTA, y + VISTA))
        if (cam.lista) cam.vuelaA(c) else cam.encuadra(c)
    }
    Plano(r.mall, l.piso, cam, Modifier.height(210.dp).clipToBounds(), elegido = l.id) {}
}

private const val VISTA = 28f

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pregunta(m: RecorridoModelo, r: Repasado, l: Local, nav: NavHostController) =
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "${m.vistos(r)} de ${m.total} revisados",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("¿${l.name} está aquí?", style = MaterialTheme.typography.headlineSmall)
            Text(l.donde(r.mall) + if (l.conf == 1) " · posición aproximada" else "")
            BotonSol("Está bien", Icons.Rounded.Check, Modifier.fillMaxWidth()) { m.estaBien(r, l) }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = if (letraGrande()) 1 else 3,
            ) {
                BotonBorde("Moverlo", modifier = Modifier.weight(1f)) {
                    nav.navigate("editor/${r.mall.id}?local=${l.id}")
                }
                BotonBorde("Ya no existe", modifier = Modifier.weight(1f)) { m.yaNoExiste(r, l) }
                TextButton({ m.salta(r) }, Modifier.heightIn(min = 52.dp)) { Text("Saltar") }
            }
        }
        LaunchedEffect(Unit) { m.alVolver(r) }
    }

/** Todos los locales por pasillo, con lo que ya se revisó. Tocar uno lo pone de primero. */
@Composable
private fun Fila(m: RecorridoModelo, r: Repasado, l: List<Pasillo>, modifier: Modifier) =
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 32.dp)) {
        l.forEachIndexed { i, p ->
            item("p$i") {
                val piso = r.mall.nombrePiso(p.piso)
                val falta = p.locales.count { !r.visto(it.id) }
                Seccion(if (p.nombre.isEmpty()) piso else "${p.nombre}, $piso")
                if (falta == 0) Nota("Pasillo completo")
            }
            items(p.locales, { it.id }) { s ->
                val ahora = r.mall.porId[s.id]
                FilaLocal(
                    ahora ?: s,
                    r.mall,
                    extra = estado(r, ahora ?: s),
                    alTocar = { m.actual = s.id },
                    modifier = if (s.id == m.actual) Modifier.background(Tono.Sol.copy(alpha = .22f)) else Modifier,
                ) {
                    if (r.visto(s.id)) Icon(Icons.Rounded.CheckCircle, "Revisado", tint = Tono.Turquesa)
                }
            }
        }
    }
