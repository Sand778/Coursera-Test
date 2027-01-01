package com.rutamall.creador.pantallas.ajustes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.config.Copias
import com.rutamall.creador.config.Ediciones
import com.rutamall.creador.config.SECCIONES_INICIO
import com.rutamall.creador.config.nombre
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.config.Configuraciones
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Interruptor
import com.rutamall.nucleo.ui.comun.Seccion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** Edita el borrador. Nada cambia en Pruebas ni en el público hasta pasarlo desde «Revisar y publicar». */
class ConfigModelo(t: Taller) : ModeloTaller(t) {
    val copias = t.ediciones.copias.mantener(null)
    var borrador by mutableStateOf<Configuracion?>(null)
        private set

    private var guardando: Job? = null

    init {
        hacer { borrador = t.ediciones.copias.first().borrador }
    }

    fun cambia(f: (Configuracion) -> Configuracion) {
        val n = f(borrador ?: return)
        borrador = n
        guardando?.cancel()
        // se guarda al dejar de escribir, no con cada letra
        guardando = hacer {
            delay(300)
            t.ediciones.guardaBorrador(n)
        }
    }

    /** Lo que falte por guardar se guarda antes de salir. */
    suspend fun termina() {
        guardando?.cancel()
        borrador?.let { t.ediciones.guardaBorrador(it) }
    }

    fun sale(listo: () -> Unit) = hacer {
        termina()
        listo()
    }
}

@Composable
fun PantallaConfiguracion(t: Taller, nav: NavHostController) {
    val m = modeloDe { ConfigModelo(t) }
    val c = m.borrador ?: return
    val k = m.copias.collectAsStateWithLifecycle().value ?: return
    val ctx = LocalContext.current
    val reglas = remember { Ediciones.reglas(ctx) }
    val problema = c.problema()
    BackHandler { m.sale { nav.popBackStack() } }
    Hoja("Configuración", { m.sale { nav.popBackStack() } }) {
        item { Pasos(k, c, problema) { canal -> m.sale { nav.navigate("publicar/$canal") } } }
        item { Seccion("Funciones") }
        items(Funcion.entries, { it.clave }) { f ->
            val (titulo, detalle) = f.nombre
            Interruptor(titulo, detalle, c.funciones[f.clave] == true) { v ->
                m.cambia { it.copy(funciones = it.funciones + (f.clave to v)) }
            }
        }
        item { Seccion("Regla de puntos") }
        item { Reglas(c.puntos, reglas) { p -> m.cambia { it.copy(puntos = p) } } }
        item { Seccion("Cobros") }
        item { Precios(c, m::cambia) }
        item { Seccion("Límites") }
        item { Limites(c.limites) { l -> m.cambia { it.copy(limites = l) } } }
        item { Seccion("Orden del inicio") }
        item { OrdenInicio(c.inicio) { l -> m.cambia { it.copy(inicio = l) } } }
        item { Seccion("Textos y dirección web") }
        item { TextosPropios(c, m::cambia) }
    }
}

/** Borrador → Pruebas → Público. */
@Composable
private fun Pasos(k: Copias, c: Configuracion, problema: String?, pasa: (String) -> Unit) = Tarjeta {
    val igualPruebas = c.copy(version = 0) == k.de(Configuraciones.PRUEBAS).copy(version = 0)
    val igualPublico = k.pruebas.copy(version = 0) == k.publico.copy(version = 0)
    Text("Estás editando el borrador", style = MaterialTheme.typography.titleLarge)
    Text(
        problema
            ?: when {
                !igualPruebas -> "Tiene cambios que todavía no están en Pruebas."
                !igualPublico && k.probada -> "Pruebas tiene cambios que el público todavía no ve."
                else -> "Haz tus cambios abajo. Nadie los ve hasta que los pases."
            },
        color = if (problema != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    BotonSol(
        "1. Pasar a Pruebas",
        modifier = Modifier.fillMaxWidth(),
        activo = problema == null && !igualPruebas,
    ) {
        pasa(Configuraciones.PRUEBAS)
    }
    BotonBorde(
        "2. Publicar lo que está en Pruebas",
        modifier = Modifier.fillMaxWidth(),
        activo = k.probada && !igualPublico,
    ) {
        pasa(Configuraciones.PUBLICO)
    }
}

@Composable
private fun OrdenInicio(l: List<String>, cambia: (List<String>) -> Unit) =
    Column(Modifier.padding(horizontal = 20.dp)) {
        val fuera = SECCIONES_INICIO.keys - l.toSet()
        (l + fuera).forEachIndexed { i, s ->
            val dentro = s in l
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    dentro,
                    { cambia(if (it) l + s else l - s) },
                    Modifier.semantics { contentDescription = SECCIONES_INICIO[s] ?: s },
                )
                Text(SECCIONES_INICIO[s] ?: s, Modifier.weight(1f))
                if (dentro) {
                    IconButton({ cambia(l.sube(i)) }, enabled = i > 0) { Icon(Icons.Rounded.ArrowUpward, "Subir") }
                    IconButton({ cambia(l.sube(i + 1)) }, enabled = i < l.lastIndex) {
                        Icon(Icons.Rounded.ArrowDownward, "Bajar")
                    }
                }
            }
        }
    }

private fun List<String>.sube(i: Int) = toMutableList().also { it.add(i - 1, it.removeAt(i)) }
