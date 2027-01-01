package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Factura
import com.rutamall.nucleo.pantallas.ruta.icono
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.comun.pie
import com.rutamall.nucleo.ui.modelo

@Composable
fun PantallaComercio(z: Piezas, nav: NavHostController, id: String) {
    val m = modelo { ComercioModelo(z, id) }
    val comercio by m.comercio.collectAsStateWithLifecycle()
    val c = comercio ?: return Encabezado(txt(R.string.comercio_tu_local), { nav.popBackStack() })
    val salir: () -> Unit = { nav.popBackStack() }
    Column(Modifier.fillMaxSize().imePadding()) {
        Encabezado(c.nombre, salir) {
            EstadoComercio(c.estado)
            Spacer(Modifier.width(14.dp))
        }
        if (c.activo) Panel(m, c, { nav.navigate("comercio/$id/$it") }) { m.dejar(c, salir) }
        else
            Vacio(
                Icons.Rounded.HourglassTop,
                if (c.estado == "PENDIENTE") txt(R.string.comercio_estamos_revisando_tu_solicitud)
                else txt(R.string.comercio_solicitud_no_aprobada),
                if (c.estado == "PENDIENTE") txt(R.string.comercio_te_contactaremos_en, c.contacto)
                else txt(R.string.comercio_escribenos_para_revisarla_de_nuevo),
                boton = txt(R.string.comercio_retirar_solicitud),
            ) {
                m.dejar(c, salir)
            }
    }
}

/** Validar un código va de primero; cada cosa más tiene su propia pantalla. */
@Composable
private fun Panel(m: ComercioModelo, c: Comercio, abrir: (ParteComercio) -> Unit, dejar: () -> Unit) {
    val local by m.local.collectAsStateWithLifecycle()
    val porRevisar by m.porRevisar.collectAsStateWithLifecycle()
    val funciones by m.funciones.collectAsStateWithLifecycle()
    val detalles by m.detalles.collectAsStateWithLifecycle()
    var ver by remember { mutableStateOf<Factura?>(null) }
    LazyColumn(contentPadding = PaddingValues(bottom = pie(30.dp))) {
        if (Funcion.PROMOS in funciones || Funcion.PUNTOS in funciones)
            item { ValidarCodigo(m, local != null) { local?.let { m.validar(it, c.mallId) } } }
        if (porRevisar.isNotEmpty()) {
            item { Seccion(txt(R.string.comercio_facturas_por_revisar)) }
            items(porRevisar, key = { it.id }) { f -> FacturaDudosa(f, { ver = f }) { m.revisar(f, it) } }
            item { Spacer(Modifier.height(16.dp)) }
        }
        items(ParteComercio.entries.filter { p -> p.funciones.isEmpty() || p.funciones.any { it in funciones } }) { p ->
            FilaMenu(p.icono, p.color, p.titulo, detalles[p], Modifier.testTag("parte-${p.name}")) { abrir(p) }
        }
        item {
            TextButton(
                dejar,
                Modifier.padding(12.dp).heightIn(min = 48.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text(txt(R.string.comercio_dejar_de_administrar_este_local))
            }
        }
    }
    ver?.let { DialogoFactura(m, it) { ver = null } }
}
