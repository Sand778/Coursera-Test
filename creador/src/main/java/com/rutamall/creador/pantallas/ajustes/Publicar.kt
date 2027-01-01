package com.rutamall.creador.pantallas.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.config.diferencias
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.config.Configuraciones
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Interruptor
import kotlinx.coroutines.flow.first

/** Qué se va a publicar y dónde. Con `version` se vuelve a una que ya se había usado. */
class PublicarModelo(t: Taller, private val canal: String, private val version: Long?) : ModeloTaller(t) {
    class Cambio(val antes: Configuracion, val nueva: Configuracion, val nota: String)

    var cambio by mutableStateOf<Cambio?>(null)
        private set

    var nota by mutableStateOf("")
    var seguro by mutableStateOf(false)
    var enviando by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    init {
        hacer {
            val k = t.ediciones.copias.first()
            val vieja = version?.let { id -> t.ediciones.historial.first().firstOrNull { it.id == id } }
            val nueva =
                when {
                    vieja != null -> t.ediciones.leer(vieja, k.publico)
                    canal == Configuraciones.PUBLICO -> k.pruebas
                    else -> k.borrador
                }
            if (nueva == null) error = "Esa versión es de una app anterior y ya no se puede leer."
            else {
                nota = vieja?.let { "Volver a la versión ${it.version}" }.orEmpty()
                cambio = Cambio(k.de(canal), nueva, nota)
            }
        }
    }

    fun publica(listo: () -> Unit) {
        val c = cambio ?: return
        enviando = true
        error = null
        hacer({ error = it }) {
            try {
                val v = t.ediciones.publica(canal, c.nueva, nota)
                // el borrador sigue desde lo que se acaba de publicar
                if (version != null) t.ediciones.guardaBorrador(c.nueva)
                t.avisa(
                    when {
                        canal == Configuraciones.PRUEBAS -> "La versión $v ya está en Pruebas."
                        t.modoLocal -> "Versión $v lista. Falta exportarla."
                        else -> "La versión $v ya es pública."
                    }
                )
                listo()
            } finally {
                enviando = false
            }
        }
    }
}

@Composable
fun PantallaPublicar(t: Taller, nav: NavHostController, canal: String, version: Long?) {
    val m = modeloDe { PublicarModelo(t, canal, version) }
    val publico = canal == Configuraciones.PUBLICO
    val volver: () -> Unit = { nav.popBackStack() }
    Hoja(if (publico) "Publicar" else "Pasar a Pruebas", volver) {
        m.error?.let { item { Nota(it) } }
        val c = m.cambio ?: return@Hoja
        val d = diferencias(c.antes, c.nueva)
        item {
            Nota(
                when {
                    d.isEmpty() -> "No cambia nada."
                    publico -> "Esto es lo que cambiará para todas las personas:"
                    else -> "Esto es lo que cambiará en Pruebas:"
                }
            )
        }
        items(d, { it.que }) { x ->
            Tarjeta {
                Text(x.que, style = MaterialTheme.typography.titleMedium)
                Text("Antes: ${x.antes}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Ahora: ${x.despues}", style = MaterialTheme.typography.titleSmall)
            }
        }
        if (d.isEmpty()) return@Hoja
        item {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Campo("¿Por qué haces este cambio?", m.nota, ayuda = "Queda en el historial.") {
                    m.nota = it.take(200)
                }
                Interruptor(
                    "Revisé los cambios",
                    if (publico) "Quiero que los vea el público." else "Quiero probarlos.",
                    m.seguro,
                ) {
                    m.seguro = it
                }
                BotonSol(
                    if (publico) "Publicar" else "Pasar a Pruebas",
                    Icons.Rounded.Check,
                    Modifier.fillMaxWidth(),
                    m.seguro && m.nota.trim().length >= 3 && !m.enviando,
                ) {
                    m.publica(volver)
                }
            }
        }
    }
}
