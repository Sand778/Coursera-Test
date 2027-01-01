package com.rutamall.nucleo.pantallas.cuenta

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.datos.Tema
import com.rutamall.nucleo.pantallas.comercio.activo
import com.rutamall.nucleo.puntos.miles
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.Elegir
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.Interruptor
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.modelo
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.min

@Composable
fun PantallaAjustes(z: Piezas, nav: NavHostController) {
    val m = modelo { CuentaModelo(z) }
    val p by z.ajustes.valor.collectAsStateWithLifecycle()
    val u by m.usuario.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Encabezado("Ajustes", { nav.popBackStack() })
        LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
            item { Seccion("Rutas") }
            item {
                Interruptor("Indicaciones por voz", "Lee cada paso en voz alta", p.voz) { v ->
                    z.ajustes.cambia { it.copy(voz = v) }
                }
            }
            item {
                Interruptor("Evitar escaleras", "Usa solo elevadores: coches de bebé y silla de ruedas", p.accesible) {
                    v ->
                    z.ajustes.cambia { it.copy(accesible = v) }
                }
            }
            item { Seccion("Colores") }
            item {
                val temas = listOf(Tema.SISTEMA to "Automático", Tema.CLARO to "Claro", Tema.OSCURO to "Oscuro")
                Elegir(temas, p.tema, Modifier.padding(horizontal = 20.dp)) { t ->
                    z.ajustes.cambia { it.copy(tema = t) }
                }
            }
            item { Seccion("Mapas") }
            item { MapasAlDia(z, m) }
            if (u != null) {
                item { Seccion("Tu cuenta") }
                item { Sesion(z, m) { nav.popBackStack() } }
            }
        }
    }
}

@Composable
private fun MapasAlDia(z: Piezas, m: CuentaModelo) {
    val man by z.mapas.manifiesto.collectAsStateWithLifecycle()
    var nota by remember { mutableStateOf<String?>(null) }
    var busca by remember { mutableStateOf(false) }
    var fuentes by rememberSaveable { mutableStateOf(false) }
    val total = man.malls.sumOf { it.stores }
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Mapas del ${fechaLarga(man.generated)}", style = MaterialTheme.typography.titleMedium)
        Text(
            nota ?: "${miles(total.toLong())} locales en ${man.malls.size} malls. Se revisan solos cada semana.",
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BotonBorde("Actualizar mapas", Icons.Rounded.Refresh, Modifier.fillMaxWidth(), !busca) {
            busca = true
            nota = "Buscando…"
            m.actualizarMapas {
                nota = it
                busca = false
            }
        }
        TextButton({ fuentes = true }, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {
            Text("De dónde salen los datos")
        }
    }
    if (fuentes) DialogoFuentes { fuentes = false }
}

@Composable
private fun DialogoFuentes(cerrar: () -> Unit) =
    AlertDialog(
        cerrar,
        title = { Text("De dónde salen los datos") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Locales y horarios: directorios públicos de cada mall.")
                Text("Forma de los edificios: © colaboradores de OpenStreetMap, licencia ODbL.")
                Text("RutaMall+ es independiente: no pertenece a los malls ni a las marcas que aparecen aquí.")
            }
        },
        confirmButton = { TextButton(cerrar) { Text("Entendido") } },
    )

@Composable
private fun Sesion(z: Piezas, m: CuentaModelo, alSalir: () -> Unit) {
    var borra by rememberSaveable { mutableStateOf(false) }
    val rojo = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
    Column(Modifier.padding(horizontal = 8.dp)) {
        Text(
            if (z.servidor.activo) "Tus datos se guardan en tu teléfono y en el servidor de RutaMall+."
            else "Tus datos se guardan solo en este teléfono. Si desinstalas la app, se pierden.",
            Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            {
                z.cuentas.salir()
                alSalir()
            },
            Modifier.heightIn(min = 48.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Cerrar sesión")
        }
        TextButton({ borra = true }, Modifier.heightIn(min = 48.dp), colors = rojo) {
            Icon(Icons.Rounded.DeleteForever, null, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Borrar mi cuenta")
        }
    }
    if (borra)
        AlertDialog(
            { borra = false },
            title = { Text("¿Borrar tu cuenta?") },
            text = { Text("Se borran tus puntos, cupones, facturas, reseñas y ofertas. No se puede deshacer.") },
            confirmButton = {
                TextButton(
                    {
                        borra = false
                        m.borrarCuenta(alSalir)
                    },
                    colors = rojo,
                ) {
                    Text("Borrar")
                }
            },
            dismissButton = { TextButton({ borra = false }) { Text("Conservar") } },
        )
}

internal fun fechaLarga(s: String): String =
    try {
        LocalDate.parse(s).format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale("es")))
    } catch (_: DateTimeParseException) {
        s
    }
