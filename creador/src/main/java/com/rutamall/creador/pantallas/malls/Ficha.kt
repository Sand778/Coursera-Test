package com.rutamall.creador.pantallas.malls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.datos.Ficha
import com.rutamall.creador.datos.Repasado
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.nombre
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.icono

class FichaModelo(t: Taller, private val mallId: String, private val id: String) : ModeloTaller(t) {
    val repasado = t.repaso.mall(mallId).mantener(null)

    /** Lo que se está escribiendo. Null hasta que cargue el local. */
    var ficha by mutableStateOf<Ficha?>(null)

    fun carga(l: Local) {
        if (ficha == null) ficha = Ficha.de(l)
    }

    fun guarda(r: Repasado, listo: () -> Unit) {
        val f = ficha ?: return
        hacer {
            t.repaso.ficha(r.base.porId[id], id, mallId, f.copy(nombre = f.nombre.trim()))
            t.avisa("Guardado en este teléfono.")
            listo()
        }
    }

    fun cerro(nombre: String, listo: () -> Unit) = hacer {
        t.repaso.yaNoExiste(id, mallId)
        t.avisa("$nombre ya no saldrá en el mapa.")
        listo()
    }

    fun deshace(listo: () -> Unit) = hacer {
        t.repaso.deshace(id)
        t.avisa("Quedó como en el mapa publicado.")
        listo()
    }
}

@Composable
fun PantallaFicha(t: Taller, nav: NavHostController, mallId: String, id: String) {
    val m = modeloDe { FichaModelo(t, mallId, id) }
    val r = m.repasado.collectAsStateWithLifecycle().value ?: return
    val l = r.mall.porId[id] ?: r.base.porId[id] ?: return
    LaunchedEffect(l) { m.carga(l) }
    val f = m.ficha ?: return
    val volver: () -> Unit = { nav.popBackStack() }
    val cerrado = r.cambios[id]?.cerrado == true
    Hoja(l.name, volver) {
        item { Ubicacion(r, l, cerrado) { nav.navigate("editor/$mallId?local=$id") } }
        if (!cerrado) {
            item { Datos(f) { m.ficha = it } }
            item { Seccion("Horario") }
            item { Horario(f.horario, r.mall.hours) { m.ficha = f.copy(horario = it) } }
            item {
                BotonSol(
                    "Guardar",
                    Icons.Rounded.Check,
                    Modifier.fillMaxWidth().padding(16.dp),
                    f.nombre.isNotBlank() && f != Ficha.de(l),
                ) {
                    m.guarda(r, volver)
                }
            }
            item {
                BotonBorde(
                    "Este local cerró",
                    Icons.Rounded.Close,
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    m.cerro(l.name, volver)
                }
            }
        }
        if (id in r.cambios)
            item {
                TextButton({ m.deshace(volver) }, Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        when {
                            r.cambios[id]?.nuevo == true -> "Borrar este local nuevo"
                            cerrado -> "Sí existe: volver a ponerlo"
                            else -> "Deshacer mis cambios"
                        }
                    )
                }
            }
    }
}

@Composable
private fun Ubicacion(r: Repasado, l: Local, cerrado: Boolean, mover: () -> Unit) = Tarjeta {
    Text(
        if (cerrado) "Marcado como cerrado" else r.mall.nombrePiso(l.piso),
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        when {
            cerrado -> "Dejará de salir en el mapa cuando exportes los cambios."
            l.conf == 4 -> "La posición está verificada en sitio."
            l.conf == 1 -> "La posición es aproximada: falta comprobarla en el mall."
            else -> "La posición sale del plano o del número de local. Falta comprobarla."
        },
        style = MaterialTheme.typography.bodyMedium,
    )
    if (!cerrado)
        BotonBorde("Mover en el mapa", Icons.Rounded.EditLocationAlt, Modifier.fillMaxWidth(), alTocar = mover)
}

@Composable
private fun Datos(f: Ficha, cambia: (Ficha) -> Unit) =
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Campo("Nombre", f.nombre, error = f.nombre.isBlank()) { cambia(f.copy(nombre = it.take(60))) }
        EligeCategoria(f.cat) { cambia(f.copy(cat = it)) }
        Campo("Número de local", f.unidad) { cambia(f.copy(unidad = it.take(20))) }
        Campo("Teléfono", f.telefono, teclado = KeyboardType.Phone) { cambia(f.copy(telefono = it.take(20))) }
        Campo("Página web", f.web, teclado = KeyboardType.Uri) { cambia(f.copy(web = it.trim().take(200))) }
    }

/** Las categorías en una fila que se desliza. */
@Composable
internal fun EligeCategoria(actual: String, elige: (String) -> Unit) {
    val todas = Categoria.entries
    val estado = rememberLazyListState(todas.indexOfFirst { it.clave == actual }.coerceAtLeast(0))
    Column(Modifier.padding(vertical = 4.dp)) {
        Text("Categoría", style = MaterialTheme.typography.labelLarge)
        LazyRow(state = estado, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(todas, { it.clave }) { c ->
                FilterChip(
                    c.clave == actual,
                    { elige(c.clave) },
                    { Text(c.nombre) },
                    Modifier.heightIn(min = 48.dp),
                    leadingIcon = { Icon(c.icono, null, Modifier.size(18.dp)) },
                )
            }
        }
    }
}
