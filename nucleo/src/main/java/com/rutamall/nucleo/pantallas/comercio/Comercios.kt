package com.rutamall.nucleo.pantallas.comercio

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
import com.rutamall.nucleo.pantallas.cuenta.*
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaComercios(e: Estado, nav: NavHostController) {
    val l by e.comercios.collectAsStateWithLifecycle()
    val ab by e.abierto.collectAsStateWithLifecycle()
    val man by e.manifiesto.collectAsStateWithLifecycle()
    val a = ab ?: return
    var elige by remember { mutableStateOf(false) }
    var nuevo by remember { mutableStateOf<Local?>(null) }
    var contacto by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Encabezado("Mi comercio", { nav.popBackStack() })
        LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
            if (l.isEmpty())
                item {
                    Vacio(
                        Icons.Rounded.Storefront,
                        "Suma tu local a RutaMall",
                        "Publica promociones, muestra tus precios y valida los descuentos de tus clientes en caja.",
                    )
                }
            items(l, key = { it.id }) { c ->
                Surface(
                    { nav.navigate("comercio/${c.id}") },
                    Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.nombre, style = MaterialTheme.typography.titleMedium)
                            Text(
                                man.malls.firstOrNull { it.id == c.mallId }?.name.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        EstadoComercio(c.estado)
                    }
                }
            }
            item {
                BotonSol(
                    "Agregar un local de ${a.mall.short}",
                    Icons.Rounded.Add,
                    Modifier.padding(20.dp).fillMaxWidth().testTag("agregar-comercio"),
                ) {
                    elige = true
                }
            }
            item {
                Text(
                    if (e.z.servidor.activo) "Revisamos cada solicitud antes de activarla."
                    else
                        "Sin servidor conectado, este modo es de prueba: lo que publiques se ve solo en este teléfono.",
                    Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (elige)
        ModalBottomSheet({ elige = false }, sheetState = rememberModalBottomSheetState(true)) {
            ElegirLocal(a) {
                nuevo = it
                elige = false
            }
        }
    nuevo?.let { n ->
        AlertDialog(
            { nuevo = null },
            title = { Text("Administrar ${n.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Deja un teléfono o correo del local para comprobar que lo representas.")
                    OutlinedTextField(
                        contacto,
                        { contacto = it.take(80) },
                        label = { Text("Contacto del local") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    {
                        e.solicitarComercio(n, contacto)
                        nuevo = null
                    },
                    enabled = contacto.trim().length >= 5,
                ) {
                    Text("Solicitar")
                }
            },
            dismissButton = { TextButton({ nuevo = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
internal fun EstadoComercio(s: String) =
    when (s) {
        "APROBADO" -> Insignia("ACTIVO", Tono.Turquesa)
        "PENDIENTE" -> Insignia("EN REVISIÓN", Tono.Sol)
        "PRUEBA" -> Insignia("PRUEBA", Tono.Sol)
        else -> Insignia("NO APROBADO", Tono.Coral)
    }
