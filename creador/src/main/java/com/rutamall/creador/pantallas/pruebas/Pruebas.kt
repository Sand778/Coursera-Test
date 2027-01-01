package com.rutamall.creador.pantallas.pruebas

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.config.nombre
import com.rutamall.creador.laboratorio.Papel
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.comercial.titulo
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.Interruptor
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.tema.Tono

class PruebasModelo(t: Taller) : ModeloTaller(t) {
    val config = t.lab.config.valor
    val forzadas = t.lab.config.forzadas
    val ejemplos = t.lab.piezas.ajustes.valor
    var trabajando by mutableStateOf(false)
        private set

    fun enciende(f: Funcion, v: Boolean) = t.lab.config.fuerza(f.clave, v)

    fun ejemplos(v: Boolean) =
        trabaja(if (v) "Ejemplos cargados." else "Ejemplos borrados.") {
            if (v) t.lab.cargaEjemplos(t.mapas.manifiesto.value.malls.map { it.id }) else t.lab.borraEjemplos()
        }

    fun limpia() = trabaja("Las pruebas quedaron como nuevas.") { t.lab.limpia() }

    private fun trabaja(aviso: String, b: suspend () -> Unit) {
        if (trabajando) return
        trabajando = true
        hacer {
            try {
                b()
                t.avisa(aviso)
            } finally {
                trabajando = false
            }
        }
    }
}

@Composable
fun PantallaPruebas(t: Taller, nav: NavHostController) {
    val m = modeloDe { PruebasModelo(t) }
    val config by m.config.collectAsStateWithLifecycle()
    val forzadas by m.forzadas.collectAsStateWithLifecycle()
    val prefs by m.ejemplos.collectAsStateWithLifecycle()
    var confirma by rememberSaveable { mutableStateOf(false) }
    if (confirma)
        AlertDialog(
            { confirma = false },
            {
                TextButton({
                    confirma = false
                    m.limpia()
                }) {
                    Text("Borrar")
                }
            },
            dismissButton = { TextButton({ confirma = false }) { Text("Cancelar") } },
            title = { Text("¿Borrar todo lo que probaste?") },
            text = {
                Text(
                    if (t.modoLocal)
                        "También se borran los planes, anuncios, avisos y campañas que preparaste en Comercial. " +
                            "Los cobros y los cambios del mapa se quedan."
                    else "Solo se borra lo de este teléfono."
                )
            },
        )
    Hoja("Pruebas") {
        item { Nota("Nada de lo que hagas aquí llega al público.") }
        item { Seccion("Ver como") }
        items(Papel.entries) { p ->
            FilaMenu(p.icono, p.color, p.nombre, p.detalle) { nav.navigate("vercomo/${p.name}") }
        }
        item { Seccion("Simular y probar") }
        item {
            FilaMenu(
                Icons.Rounded.Tune,
                Tono.Sol,
                "Simular",
                "Ubicación, fecha y hora, sin internet y letra grande.",
            ) {
                nav.navigate("simular")
            }
        }
        item {
            FilaMenu(
                Icons.Rounded.Route,
                Tono.Cobalto,
                "Rutas",
                "Entre dos puntos, o revisar todos los locales de una vez.",
            ) {
                nav.navigate("rutas")
            }
        }
        item {
            FilaMenu(
                Icons.AutoMirrored.Rounded.ReceiptLong,
                Tono.Coral,
                "Factura",
                "Qué lee de la foto y qué decide.",
            ) {
                nav.navigate("factura")
            }
        }
        item {
            FilaMenu(
                Icons.Rounded.QrCode2,
                Tono.Turquesa,
                "Código de descuento",
                "Crearlo como cliente y validarlo como comercio.",
            ) {
                nav.navigate("codigo")
            }
        }
        item { Seccion("Datos de ejemplo") }
        item {
            Interruptor(
                "Una muestra de todo",
                if (m.trabajando) "Trabajando…"
                else "Reseñas, ofertas, anuncios, empleos y visitas. Salen marcados EJEMPLO, solo aquí.",
                prefs.demo,
                m::ejemplos,
            )
        }
        item { Seccion("Funciones en este teléfono") }
        items(Funcion.entries, { it.clave }) { f ->
            val (titulo, detalle) = f.nombre
            val aparte = if (f.clave in forzadas) "\nDistinta a la configuración de Pruebas." else ""
            Interruptor(titulo, detalle + aparte, config.funciones[f.clave] == true) { m.enciende(f, it) }
        }
        item {
            TextButton({ confirma = true }, Modifier.fillMaxWidth().padding(16.dp)) { Text("Borrar todo lo que probé") }
        }
    }
}

internal val Papel.icono: ImageVector
    get() =
        when (this) {
            Papel.INVITADO -> Icons.Rounded.Person
            Papel.CLIENTE -> Icons.Rounded.Face
            Papel.ALIADO -> Icons.Rounded.Storefront
            Papel.PENDIENTE -> Icons.Rounded.HourglassTop
        }

internal val Papel.color: Color
    get() =
        when (this) {
            Papel.INVITADO -> Tono.Cobalto
            Papel.CLIENTE -> Tono.Coral
            Papel.ALIADO -> Tono.Turquesa
            Papel.PENDIENTE -> Tono.Sol
        }
