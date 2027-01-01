package com.rutamall.creador.pantallas.comercial

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.pantallas.EligeMall
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.malls.estado
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Vacio

class PublicacionesModelo(t: Taller) : EscaparateModelo(t) {
    fun guarda(p: Publicacion, listo: () -> Unit) =
        cambia(if (p.estado == Publica.BORRADOR) "Borrador guardado." else "Publicado.", listo) { it.guarda(p) }

    fun termina(p: Publicacion) = cambia("Terminó.") { it.guarda(p.copy(estado = Publica.TERMINADO)) }

    fun borra(p: Publicacion) = cambia("Borrador borrado.") { it.borra(p) }
}

/** Todo lo de un mismo tipo: avisos, empleos, locales disponibles, beneficios o avisos a favoritos. */
@Composable
fun PantallaPublicaciones(t: Taller, nav: NavHostController, tipo: TipoPublicacion) {
    val m = modeloDe { PublicacionesModelo(t) }
    LaunchedEffect(Unit) { m.carga() }
    var mallId by rememberSaveable { mutableStateOf(m.malls.first().id) }
    val l = m.todo?.publicaciones?.filter { it.tipo == tipo && it.mallId == mallId }
    Hoja(tipo.titulo, { nav.popBackStack() }) {
        item { EligeMall(m.malls, mallId) { mallId = it } }
        m.error?.let { e ->
            item { Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") { m.carga() } }
        }
        item {
            BotonSol("Agregar", Icons.Rounded.Add, Modifier.fillMaxWidth().padding(16.dp)) {
                nav.navigate("publicacion/$mallId/${tipo.name}")
            }
        }
        if (l != null && l.isEmpty()) item { Nota(tipo.paraQue) }
        items(l.orEmpty().sortedBy { it.estado }, { it.id }) { p ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.titulo, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Estado(p.estado, p.desde, p.hasta, m.hoy().toString())
                }
                Text(fechas(p.desde, p.hasta), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Acciones(
                    p.estado,
                    { nav.navigate("publicacion/$mallId/${tipo.name}?id=${p.id}") },
                    { m.termina(p) },
                ) {
                    m.borra(p)
                }
            }
        }
    }
}
