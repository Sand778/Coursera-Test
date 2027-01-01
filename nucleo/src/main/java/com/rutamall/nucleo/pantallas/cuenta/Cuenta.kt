package com.rutamall.nucleo.pantallas.cuenta

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.pantallas.comercio.*
import com.rutamall.nucleo.pantallas.inicio.*
import com.rutamall.nucleo.pantallas.local.*
import com.rutamall.nucleo.pantallas.mapa.*
import com.rutamall.nucleo.pantallas.ofertas.*
import com.rutamall.nucleo.pantallas.ruta.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import java.time.*

@Composable
fun PantallaCuenta(e: Estado, nav: NavHostController) {
    val u by e.usuario.collectAsStateWithLifecycle()
    val p by e.prefs.collectAsStateWithLifecycle()
    val man by e.manifiesto.collectAsStateWithLifecycle()
    val fac by e.facturas.collectAsStateWithLifecycle()
    var borra by remember { mutableStateOf(false) }
    var nombre by remember { mutableStateOf(false) }
    var revisa by remember { mutableStateOf(false) }
    var res by remember { mutableStateOf<String?>(null) }
    var fuentes by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp))
                    .background(Tono.Tinta)
                    .mola(grosor = 7.dp)
                    .statusBarsPadding()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Avatar(u?.usuario ?: "?", 66.dp, u?.color ?: 0)
                Column(Modifier.weight(1f).padding(end = 60.dp)) {
                    Text(
                        u?.usuario.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        u?.correo.orEmpty(),
                        color = Color(0xFFD5DEFA),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Cambiar nombre",
                        Modifier.clickable { nombre = true }.padding(vertical = 6.dp),
                        color = Tono.Sol,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        item {
            Surface(
                { nav.navigate("comercio") },
                Modifier.padding(20.dp).fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = Tono.Turquesa,
                contentColor = Tono.Tinta,
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(Icons.Rounded.Storefront, null, Modifier.size(32.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Mi comercio", style = MaterialTheme.typography.titleLarge)
                        Text("Publica promociones y cobra con códigos", style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                }
            }
        }
        item { Seccion("Navegación") }
        item {
            Interruptor("Indicaciones por voz", "Lee cada paso en voz alta", p.voz) { v ->
                e.z.ajustes.cambia { it.copy(voz = v) }
            }
        }
        item {
            Interruptor("Evitar escaleras", "Usa solo elevadores: coches de bebé y silla de ruedas", p.accesible) { v ->
                e.z.ajustes.cambia { it.copy(accesible = v) }
            }
        }
        item { Seccion("Mapas") }
        item {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Datos del ${fechaLarga(man.generated)}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        res
                            ?: "${man.malls.sumOf { it.stores }} locales en ${man.malls.size} malls. " +
                                "Se revisan solos cada semana.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    {
                        revisa = true
                        res = "Buscando…"
                        e.actualizarMapas {
                            res = it
                            revisa = false
                        }
                    },
                    enabled = !revisa,
                ) {
                    Text("Actualizar")
                }
            }
        }
        item {
            TextButton({ fuentes = true }, Modifier.padding(horizontal = 8.dp)) { Text("De dónde salen los datos") }
        }
        item { Seccion("Apariencia") }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                listOf(Tema.SISTEMA to "Automática", Tema.CLARO to "Clara", Tema.OSCURO to "Oscura").forEachIndexed {
                    i,
                    (t, n) ->
                    SegmentedButton(
                        p.tema == t,
                        { e.z.ajustes.cambia { it.copy(tema = t) } },
                        SegmentedButtonDefaults.itemShape(i, 3),
                        icon = {},
                    ) {
                        Text(n, maxLines = 1)
                    }
                }
            }
        }
        item {
            Interruptor(
                "Mostrar ejemplos",
                "Reseñas, precios y promos de muestra, siempre marcados como EJEMPLO",
                p.demo,
            ) {
                e.demo(it)
            }
        }
        item { Seccion("Tu cuenta") }
        item {
            Column(Modifier.padding(horizontal = 8.dp)) {
                Text(
                    if (e.z.servidor.activo) "Tus datos se guardan en tu teléfono y en el servidor de RutaMall."
                    else "Tus datos se guardan solo en este teléfono. Si desinstalas la app, se pierden.",
                    Modifier.padding(horizontal = 12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton({ e.z.cuentas.salir() }) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Cerrar sesión")
                }
                TextButton(
                    { borra = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.Rounded.DeleteForever, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Borrar mi cuenta")
                }
            }
        }
    }
    if (borra)
        AlertDialog(
            { borra = false },
            title = { Text("¿Borrar tu cuenta?") },
            text = { Text("Se borran tus puntos, cupones, facturas, reseñas y promociones. No se puede deshacer.") },
            confirmButton = {
                TextButton(
                    {
                        borra = false
                        e.hacer {
                            fac.forEach { f -> f.foto?.let { java.io.File(it).delete() } }
                            e.z.cuentas.borrar()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Borrar")
                }
            },
            dismissButton = { TextButton({ borra = false }) { Text("Conservar") } },
        )
    if (nombre) {
        var n by remember { mutableStateOf(u?.usuario.orEmpty()) }
        var er by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            { nombre = false },
            title = { Text("Nombre de usuario") },
            text = {
                OutlinedTextField(
                    n,
                    {
                        n = it.take(20)
                        er = null
                    },
                    singleLine = true,
                    isError = er != null,
                    supportingText = { er?.let { Text(it) } },
                )
            },
            confirmButton = {
                TextButton({
                    e.hacer({ er = it }) {
                        e.z.cuentas.cambiarNombre(n)
                        nombre = false
                    }
                }) {
                    Text("Guardar")
                }
            },
            dismissButton = { TextButton({ nombre = false }) { Text("Cancelar") } },
        )
    }
    if (fuentes)
        AlertDialog(
            { fuentes = false },
            title = { Text("De dónde salen los datos") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Locales y horarios: directorios públicos de cada mall.")
                    Text("Forma de los edificios y posiciones GPS: © colaboradores de OpenStreetMap, licencia ODbL.")
                    man.malls.forEach {
                        Text(
                            "${it.short}: " +
                                if (it.precision >= 2) "ubicado por número de local, plano oficial o zona."
                                else "piso correcto; el punto exacto es aproximado."
                        )
                    }
                    Text("RutaMall es independiente: no pertenece a los malls ni a las marcas que aparecen aquí.")
                }
            },
            confirmButton = { TextButton({ fuentes = false }) { Text("Entendido") } },
        )
}

internal fun fechaLarga(s: String) = runCatching {
    LocalDate.parse(s)
        .format(java.time.format.DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", java.util.Locale("es")))
}
    .getOrDefault(s)

@Composable
private fun Interruptor(t: String, d: String, on: Boolean, f: (Boolean) -> Unit) =
    Row(
        Modifier.fillMaxWidth()
            .toggleable(on, role = Role.Switch, onValueChange = f)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(t, style = MaterialTheme.typography.titleMedium)
            Text(d, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(on, null)
    }
