package com.rutamall.creador.pantallas.ajustes

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.oficina.Miembro
import com.rutamall.creador.oficina.Rol
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Selva
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Elegir
import com.rutamall.nucleo.ui.comun.Formulario
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.tema.Tono

class EquipoModelo(t: Taller) : ModeloTaller(t) {
    var miembros by mutableStateOf<List<Miembro>?>(null)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    init {
        carga()
    }

    fun carga() {
        hacer({ error = it }) {
            miembros = t.oficina.equipo()
            error = null
        }
    }

    fun pon(correo: String, rol: Rol, listo: () -> Unit) = hacer {
        t.oficina.pon(correo, rol)
        miembros = t.oficina.equipo()
        listo()
    }

    fun quita(x: Miembro) = hacer {
        t.oficina.quita(x)
        miembros = t.oficina.equipo()
    }
}

@Composable
fun PantallaEquipo(t: Taller, nav: NavHostController) {
    val m = modeloDe { EquipoModelo(t) }
    var agrega by rememberSaveable { mutableStateOf(false) }
    var quita by rememberSaveable { mutableStateOf<String?>(null) }
    Hoja(
        "Dueños y revisores",
        { nav.popBackStack() },
        { TextButton({ agrega = true }) { Text("Agregar", color = Color.White) } },
    ) {
        m.error?.let { e ->
            item { Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") { m.carga() } }
        }
        item { Nota("Un revisor aprueba y verifica. Solo un dueño publica, ve los cobros y cambia el equipo.") }
        if (agrega) item { Agrega(m) { agrega = false } }
        items(m.miembros.orEmpty(), { it.id }) { x ->
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(x.usuario, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    Insignia(x.rol.nombre, if (x.rol == Rol.DUENO) Selva else Tono.Sol)
                }
                Text(x.correo)
                if (quita == x.id)
                    BotonSol("Sí, quitarle el acceso", modifier = Modifier.fillMaxWidth()) {
                        quita = null
                        m.quita(x)
                    }
                else TextButton({ quita = x.id }) { Text("Quitar") }
            }
        }
    }
}

@Composable
private fun Agrega(m: EquipoModelo, cierra: () -> Unit) {
    var correo by rememberSaveable { mutableStateOf("") }
    var rol by rememberSaveable { mutableStateOf(Rol.REVISOR) }
    Formulario(
        "Agregar a alguien",
        "Agregar",
        "@" in correo,
        cierra,
        { m.pon(correo, rol, cierra) },
        Modifier.padding(16.dp),
    ) {
        Campo("Correo", correo, ayuda = "Primero tiene que crear su cuenta en la app.", teclado = KeyboardType.Email) {
            correo = it
        }
        Elegir(Rol.entries.map { it to it.nombre }, rol) { rol = it }
    }
}
