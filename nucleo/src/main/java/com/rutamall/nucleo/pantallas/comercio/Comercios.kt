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
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.pantallas.cuenta.ElegirLocal
import com.rutamall.nucleo.pantallas.local.abrir
import com.rutamall.nucleo.textos.txt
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
        Encabezado(txt(R.string.comun_tengo_un_local), { nav.popBackStack() })
        LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
            if (l.isEmpty())
                item {
                    Vacio(
                        Icons.Rounded.Storefront,
                        txt(R.string.comercio_suma_tu_local_a_rutamall),
                        txt(R.string.comercio_publica_ofertas_muestra_tus_precio),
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
                        txt(R.string.comercio_agregar_un_local_de, a.mall.short),
                        Icons.Rounded.Add,
                        Modifier.padding(20.dp).fillMaxWidth().testTag("agregar-comercio"),
                    ) {
                        elige = true
                    }
                }
            item {
                Text(
                    if (z.servidor.activo) txt(R.string.comercio_revisamos_cada_solicitud_antes_de)
                    else txt(R.string.comercio_modo_local_lo_que_publiques),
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
        txt(R.string.comercio_administrar, l.name),
        txt(R.string.comercio_solicitar),
        contacto.trim().length >= 5,
        cerrar,
        { enviar(contacto) },
        Modifier.padding(20.dp),
    ) {
        Text(txt(R.string.comercio_deja_un_telefono_o_correo))
        OutlinedTextField(
            contacto,
            { contacto = it.take(80) },
            Modifier.fillMaxWidth().testTag("contacto"),
            label = { Text(txt(R.string.comercio_contacto_del_local)) },
            singleLine = true,
        )
    }
}

@Composable
internal fun EstadoComercio(s: String) =
    when (s) {
        "APROBADO" -> Insignia(txt(R.string.comercio_activo), Tono.Turquesa)
        "PENDIENTE" -> Insignia(txt(R.string.comercio_en_revision), Tono.Sol)
        "PRUEBA" -> Insignia(txt(R.string.comercio_prueba), Tono.Sol)
        else -> Insignia(txt(R.string.comercio_no_aprobado), Tono.Coral)
    }
