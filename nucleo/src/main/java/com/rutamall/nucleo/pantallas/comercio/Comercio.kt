package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Factura
import com.rutamall.nucleo.datos.Precio
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.pantallas.local.FormularioPrecio
import com.rutamall.nucleo.pantallas.local.opiniones
import com.rutamall.nucleo.pantallas.local.precios
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.LecturaQr
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.comun.mola
import com.rutamall.nucleo.ui.comun.rememberLectorQr
import com.rutamall.nucleo.ui.comun.resumen
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.ofertas
import com.rutamall.nucleo.ui.tema.Tono
import java.time.Instant
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.flow.take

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
        if (c.activo) Panel(z, m, c) { m.dejar(c, salir) }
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

@Composable
private fun Panel(z: Piezas, m: ComercioModelo, c: Comercio, dejar: () -> Unit) {
    val local by m.local.collectAsStateWithLifecycle()
    val ofertas by m.ofertas.collectAsStateWithLifecycle()
    val porRevisar by m.porRevisar.collectAsStateWithLifecycle()
    val precios by m.precios.collectAsStateWithLifecycle()
    val funciones by m.funciones.collectAsStateWithLifecycle()
    var nueva by rememberSaveable { mutableStateOf(false) }
    var precio by rememberSaveable { mutableStateOf(false) }
    var ver by remember { mutableStateOf<Factura?>(null) }
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        if (Funcion.PROMOS in funciones || Funcion.PUNTOS in funciones)
            item { ValidarCodigo(m, local != null) { local?.let { m.validar(it, c.mallId) } } }
        if (porRevisar.isNotEmpty()) {
            item { Seccion(txt(R.string.comercio_facturas_por_revisar)) }
            items(porRevisar, key = { it.id }) { f -> FacturaDudosa(f, { ver = f }) { m.revisar(f, it) } }
        }
        if (Funcion.PROMOS in funciones) {
            item {
                Seccion(txt(R.string.comun_ofertas), accion = if (nueva) null else txt(R.string.comercio_crear)) {
                    nueva = true
                }
            }
            if (nueva)
                item {
                    FormularioPromo(c, c.usuarioId, { nueva = false }) {
                        m.publicar(it)
                        nueva = false
                    }
                }
            else if (ofertas.isEmpty())
                item {
                    Text(
                        txt(R.string.comercio_todavia_no_publicas_ofertas),
                        Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            items(ofertas, key = { it.id }) { p -> FilaOferta(p, z.reloj.millis()) { m.terminar(p) } }
        }
        if (Funcion.PRECIOS in funciones) {
            item {
                Seccion(
                    txt(R.string.comercio_lista_de_precios),
                    accion = if (precio) null else txt(R.string.comun_agregar),
                ) {
                    precio = true
                }
            }
            if (precio)
                item {
                    FormularioPrecio({ precio = false }, Modifier.padding(horizontal = 20.dp)) { p, k ->
                        m.precio(c, p, k)
                        precio = false
                    }
                }
            items(precios, key = { it.id }) { p -> FilaPrecio(p) { m.hacer { z.opiniones.borrar(p) } } }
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

/** Lo primero que ve el comercio: escribir o escanear el código del cliente. */
@Composable
private fun ValidarCodigo(m: ComercioModelo, listo: Boolean, validar: () -> Unit) {
    val leer = rememberLectorQr { r ->
        when (r) {
            is LecturaQr.Leido -> m.escribe(r.texto)
            LecturaQr.SinCodigo -> m.error = txt(R.string.comercio_no_vimos_un_codigo_en)
            LecturaQr.SinCamara -> m.error = txt(R.string.comercio_no_encontramos_la_camara_escribe)
        }
    }
    val colores = coloresSobreTinta()
    Surface(
        Modifier.padding(20.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = Tono.Tinta,
        contentColor = Color.White,
    ) {
        Column(Modifier.mola(grosor = 5.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                txt(R.string.comercio_validar_codigo),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            OutlinedTextField(
                m.codigo,
                m::escribe,
                Modifier.fillMaxWidth().testTag("campo-codigo"),
                placeholder = { Text("RM-XXXX-XXXX") },
                singleLine = true,
                colors = colores,
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    IconButton(leer) { Icon(Icons.Rounded.QrCodeScanner, txt(R.string.comercio_leer_codigo_qr)) }
                },
            )
            OutlinedTextField(
                m.compra,
                { m.compra = it.take(9) },
                Modifier.fillMaxWidth(),
                placeholder = { Text(txt(R.string.comercio_total_de_la_compra_opcional)) },
                prefix = { Text("$") },
                singleLine = true,
                colors = colores,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            BotonSol(
                txt(R.string.comercio_aplicar_descuento),
                Icons.Rounded.Check,
                Modifier.fillMaxWidth().testTag("validar"),
                m.codigo.length >= 8 && listo,
                validar,
            )
            m.resultado?.let {
                Text(
                    it,
                    Modifier.testTag("resultado").semantics { liveRegion = LiveRegionMode.Assertive },
                    color = Tono.Turquesa,
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            m.error?.let {
                Text(
                    it,
                    Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                    color = Color(0xFFFFB3AC),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun coloresSobreTinta() =
    OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color.White,
        focusedTextColor = Tono.Tinta,
        unfocusedTextColor = Tono.Tinta,
        focusedBorderColor = Tono.Sol,
        unfocusedBorderColor = Color.White,
        focusedPlaceholderColor = Color(0xFF4A5878),
        unfocusedPlaceholderColor = Color(0xFF4A5878),
        focusedTrailingIconColor = Tono.Tinta,
        unfocusedTrailingIconColor = Tono.Tinta,
        focusedPrefixColor = Tono.Tinta,
        unfocusedPrefixColor = Tono.Tinta,
    )

@Composable
private fun FilaOferta(p: Promo, ahora: Long, terminar: () -> Unit) {
    val viva = p.activa && p.hasta > ahora
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Insignia(p.resumen(), if (viva) Tono.Coral else MaterialTheme.colorScheme.surfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(p.titulo, style = MaterialTheme.typography.titleSmall)
            val hasta = Instant.ofEpochMilli(p.hasta).atZone(ZONA_PANAMA).toLocalDate().toString()
            Text(
                if (viva) txt(R.string.comercio_hasta_el, fechaLarga(hasta)) else txt(R.string.comercio_terminada),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (viva) TextButton(terminar) { Text(txt(R.string.comun_terminar)) }
    }
}

@Composable
private fun FilaPrecio(p: Precio, borrar: () -> Unit) =
    Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(p.producto, Modifier.weight(1f))
        Text(dolares(p.centavos), style = MaterialTheme.typography.titleSmall)
        IconButton(borrar) { Icon(Icons.Rounded.DeleteOutline, txt(R.string.comun_borrar_algo, p.producto)) }
    }

@Composable
private fun FacturaDudosa(f: Factura, ver: () -> Unit, decidir: (Boolean) -> Unit) =
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(
            listOfNotNull(dolares(f.centavos), f.fecha, f.numero?.let { "Nº $it" }).joinToString(" · "),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            f.motivo,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row {
            TextButton(ver) { Text(txt(R.string.comercio_ver_foto)) }
            TextButton({ decidir(true) }) { Text(txt(R.string.comercio_aprobar)) }
            TextButton(
                { decidir(false) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text(txt(R.string.comercio_rechazar))
            }
        }
    }

@Composable
private fun DialogoFactura(m: ComercioModelo, f: Factura, cerrar: () -> Unit) {
    val img by produceState<ImageBitmap?>(null, f.id) { value = m.foto(f) }
    AlertDialog(
        cerrar,
        { TextButton(cerrar) { Text(txt(R.string.comun_cerrar)) } },
        title = { Text(dolares(f.centavos)) },
        text = {
            val i = img
            if (i != null)
                Image(i, txt(R.string.comercio_foto_de_la_factura), Modifier.fillMaxWidth().heightIn(max = 480.dp))
            else Text(txt(R.string.comercio_cargando_la_foto))
        },
    )
}
