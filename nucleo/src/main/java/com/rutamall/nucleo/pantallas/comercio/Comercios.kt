package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.pantallas.cuenta.ElegirLocal
import com.rutamall.nucleo.pantallas.local.abrir
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.Formulario
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.tema.Tono
import kotlinx.coroutines.flow.take

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaComercios(z: Piezas, nav: NavHostController) {
    val m = modelo { ComerciosModelo(z) }
    val l by m.lista.collectAsStateWithLifecycle()
    val ab by m.abierto.collectAsStateWithLifecycle()
    val man by z.mapas.manifiesto.collectAsStateWithLifecycle()
    val a = ab ?: return
    var elige by rememberSaveable { mutableStateOf(false) }
    var nuevo by remember { mutableStateOf<Local?>(null) }
    Column(Modifier.fillMaxSize()) {
        Encabezado("Tengo un local", { nav.popBackStack() })
        LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
            if (l.isEmpty())
                item {
                    Vacio(
                        Icons.Rounded.Storefront,
                        "Suma tu local a RutaMall+",
                        "Publica ofertas, muestra tus precios y valida los descuentos de tus clientes en caja.",
                    )
                }
            items(l, key = { it.id }) { c ->
                TarjetaComercio(c, man.malls.firstOrNull { it.id == c.mallId }?.name.orEmpty()) {
                    nav.navigate("comercio/${c.id}")
                }
            }
            nuevo?.let { n ->
                item(n.id) {
                    FormularioSolicitud(n, { nuevo = null }) {
                        m.solicitar(n, a.mall.id, it)
                        nuevo = null
                    }
                }
            }
            if (nuevo == null)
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
                    if (z.servidor.activo) "Revisamos cada solicitud antes de activarla."
                    else "Modo local: lo que publiques se ve solo en este teléfono.",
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
}

@Composable
private fun TarjetaComercio(c: Comercio, mall: String, abrir: () -> Unit) =
    Surface(
        abrir,
        Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(c.nombre, style = MaterialTheme.typography.titleMedium)
                Text(mall, style = MaterialTheme.typography.bodySmall)
            }
            EstadoComercio(c.estado)
        }
    }

@Composable
private fun FormularioSolicitud(l: Local, cerrar: () -> Unit, enviar: (String) -> Unit) {
    var contacto by rememberSaveable { mutableStateOf("") }
    Formulario(
        "Administrar ${l.name}",
        "Solicitar",
        contacto.trim().length >= 5,
        cerrar,
        { enviar(contacto) },
        Modifier.padding(20.dp),
    ) {
        Text("Deja un teléfono o correo del local para comprobar que lo representas.")
        OutlinedTextField(
            contacto,
            { contacto = it.take(80) },
            Modifier.fillMaxWidth().testTag("contacto"),
            label = { Text("Contacto del local") },
            singleLine = true,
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
