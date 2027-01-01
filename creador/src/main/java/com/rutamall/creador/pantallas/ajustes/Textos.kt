package com.rutamall.creador.pantallas.ajustes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rutamall.creador.config.TextoApp
import com.rutamall.creador.config.TextoApp.Companion.busca
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.ui.comun.Formulario

private const val MUESTRA = 8

/** Cambiar cualquier texto de la app: se busca por lo que dice hoy. */
@Composable
internal fun TextosPropios(c: Configuracion, cambia: ((Configuracion) -> Configuracion) -> Unit) {
    val ctx = LocalContext.current
    val todos = remember { TextoApp.todos(ctx) }
    var busca by rememberSaveable { mutableStateOf("") }
    var clave by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        c.textos.forEach { (k, v) -> Cambiado(todos.firstOrNull { it.clave == k }, k, v, cambia) }
        val t = todos.firstOrNull { it.clave == clave }
        if (t != null)
            Cambio(t, { clave = null }) { v ->
                cambia { it.copy(textos = it.textos + (t.clave to v)) }
                clave = null
                busca = ""
            }
        else {
            Campo("Busca un texto de la app", busca, ayuda = "Escribe parte de lo que dice hoy.") { busca = it }
            val l = remember(busca) { todos.busca(busca) }
            if (busca.isNotBlank() && l.isEmpty()) Text("Ningún texto de la app dice eso.")
            l.take(MUESTRA).forEach { x ->
                Text(
                    x.texto,
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { clave = x.clave }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                )
            }
        }
        Campo("Dirección de la versión web", c.urlBase, ayuda = "Vacía mientras no haya dominio.") { v ->
            cambia { it.copy(urlBase = v.trim()) }
        }
    }
}

@Composable
private fun Cambiado(
    original: TextoApp?,
    clave: String,
    texto: String,
    cambia: ((Configuracion) -> Configuracion) -> Unit,
) = Tarjeta {
    Text("Decía: ${original?.texto ?: clave}", color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("Dice: $texto", style = MaterialTheme.typography.titleMedium)
    TextButton({ cambia { it.copy(textos = it.textos - clave) } }) { Text("Dejar el original") }
}

@Composable
private fun Cambio(t: TextoApp, cancela: () -> Unit, guarda: (String) -> Unit) {
    var texto by rememberSaveable(t.clave) { mutableStateOf(t.texto) }
    val problema = t.problema(texto)
    Formulario("Cambiar un texto", "Cambiar", problema == null && texto != t.texto, cancela, { guarda(texto.trim()) }) {
        Text("Hoy dice: ${t.texto}")
        Campo("Nuevo texto", texto) { texto = it.take(200) }
        if (problema != null) Text(problema, color = MaterialTheme.colorScheme.error)
    }
}
