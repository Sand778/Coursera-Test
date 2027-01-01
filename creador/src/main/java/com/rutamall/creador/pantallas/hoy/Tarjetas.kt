package com.rutamall.creador.pantallas.hoy

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.oficina.Pendiente
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.tema.Tono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sí o no, y a veces algo que mirar antes de decidir. */
@Composable
private fun Decision(
    m: HoyModelo,
    p: Pendiente,
    si: String = "Aprobar",
    no: String = "Rechazar",
    ver: Pair<String, () -> Unit>? = null,
) {
    val libre = m.ocupado != p.id
    if (ver != null) BotonBorde(ver.first, Icons.Rounded.Visibility, Modifier.fillMaxWidth(), alTocar = ver.second)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BotonBorde(no, modifier = Modifier.weight(1f), activo = libre) { m.decide(p, false) }
        BotonSol(si, modifier = Modifier.weight(1f), activo = libre) { m.decide(p, true) }
    }
}

@Composable
private fun HoyModelo.mallDe(id: String): Mall? = produceState<Mall?>(null, id) { value = t.mapas.mall(id) }.value

@Composable
internal fun TarjetaSolicitud(m: HoyModelo, p: Pendiente.Solicitud, nav: NavHostController) {
    val mall = m.mallDe(p.comercio.mallId)
    Tarjeta {
        Encima(
            Icons.Rounded.Storefront,
            Tono.Turquesa,
            "${p.comercio.nombre} quiere ser aliado",
            listOfNotNull(mall?.name, "Contacto: ${p.comercio.contacto}").joinToString("\n"),
        )
        val l = mall?.porId?.get(p.comercio.localId)
        Decision(
            m,
            p,
            ver = if (l == null) null else "Ver el local" to { nav.navigate("ficha/${mall.id}/${l.id}") },
        )
    }
}

@Composable
internal fun TarjetaFactura(m: HoyModelo, p: Pendiente.Dudosa) {
    var abierta by rememberSaveable(p.id) { mutableStateOf(false) }
    Tarjeta {
        Encima(
            Icons.AutoMirrored.Rounded.ReceiptLong,
            Tono.Coral,
            "Factura de ${dolares(p.centavos)} en ${p.comercio}",
            listOfNotNull(
                    p.motivo.ifEmpty { null },
                    "${p.quien.ifEmpty { "Una persona" }} · ${p.fecha}" + p.numero?.let { " · N.º $it" }.orEmpty(),
                )
                .joinToString("\n"),
        )
        if (abierta) FotoFactura(m, p)
        Decision(m, p, ver = (if (abierta) "Ocultar la foto" else "Ver la foto") to { abierta = !abierta })
    }
}

@Composable
private fun FotoFactura(m: HoyModelo, p: Pendiente.Dudosa) {
    var buscando by remember(p.id) { mutableStateOf(true) }
    val foto by
        produceState<ImageBitmap?>(null, p.id) {
            val b = m.foto(p)
            value =
                b?.let { withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(it, 0, it.size) } }
                    ?.asImageBitmap()
            buscando = false
        }
    foto?.let {
        Image(
            it,
            "Foto de la factura",
            Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Fit,
        )
    }
        ?: if (buscando) LinearProgressIndicator(Modifier.fillMaxWidth())
        else Text("Esta factura no tiene foto.", style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun TarjetaPosicion(m: HoyModelo, p: Pendiente.Posicion, nav: NavHostController) {
    val mall = m.mallDe(p.mallId)
    val l = mall?.porId?.get(p.localId)
    Tarjeta {
        Encima(
            Icons.Rounded.EditLocationAlt,
            Tono.Cobalto,
            "${l?.name ?: "Un local"} está en otro lugar",
            listOfNotNull(
                    mall?.let { "${it.name}, ${it.nombrePiso(p.piso)}" },
                    if (p.personas > 1) "${p.personas} personas marcaron el mismo lugar" else "Lo marcó una persona",
                )
                .joinToString("\n"),
        )
        Decision(
            m,
            p,
            "Mover ahí",
            "Dejar igual",
            "Ver en el mapa" to
                {
                    nav.navigate("editor/${p.mallId}?local=${p.localId}&piso=${p.piso}&x=${p.x}&y=${p.y}")
                },
        )
    }
}

@Composable
internal fun TarjetaCobro(m: HoyModelo, p: Pendiente.Vencido, nav: NavHostController) = Tarjeta {
    Encima(
        Icons.Rounded.Payments,
        Tono.Sol,
        "${p.cobro.cliente} debe ${dolares(p.cobro.centavos)}",
        "${p.cobro.concepto}\nVenció el ${fechaLarga(p.cobro.vence)}",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BotonBorde("Ver cobros", modifier = Modifier.weight(1f)) { nav.navigate("cobros") }
        BotonSol("Ya pagó", modifier = Modifier.weight(1f), activo = m.ocupado != p.id) { m.decide(p, true) }
    }
}
