package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.pie
import com.rutamall.nucleo.ui.comun.resumen
import com.rutamall.nucleo.ui.ofertas
import com.rutamall.nucleo.ui.tema.Tono
import java.time.Instant
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

class MisOfertasModelo(z: Piezas, id: String) : DelComercio(z, id) {
    val ofertas =
        deEste.flatMapLatest { q.promosDe(it.localId) }.map { l -> l.filter { !it.demo } }.mantener(emptyList())
    /** La que se está escribiendo; `cambia` dice si ya existía. */
    var borrador by mutableStateOf<Borrador?>(null)

    data class Borrador(val base: Promo?, val cambia: Boolean)

    init {
        refrescar()
    }

    fun publicar(p: Promo) = hacer {
        val cambia = borrador?.cambia == true
        z.miLocal.publicar(p)
        borrador = null
        avisa(txt(if (cambia) R.string.comercio_cambios_guardados else R.string.comercio_oferta_publicada))
    }

    fun terminar(p: Promo) = hacer { z.miLocal.publicar(p.copy(activa = false, sinc = false)) }
}

@Composable
internal fun MisOfertas(m: MisOfertasModelo) {
    val comercio by m.comercio.collectAsStateWithLifecycle()
    val local by m.local.collectAsStateWithLifecycle()
    val ofertas by m.ofertas.collectAsStateWithLifecycle()
    val c = comercio ?: return
    LazyColumn(contentPadding = PaddingValues(top = 16.dp, bottom = pie(16.dp))) {
        val b = m.borrador
        item {
            if (b == null)
                BotonSol(
                    txt(R.string.comercio_crear_oferta),
                    Icons.Rounded.Add,
                    Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("crear-oferta"),
                ) {
                    m.borrador = MisOfertasModelo.Borrador(null, false)
                }
            else local?.let { l -> key(b) { FormularioPromo(c, l, b, { m.borrador = null }, m::publicar) } }
        }
        if (ofertas.isEmpty() && b == null)
            item {
                Text(
                    txt(R.string.comercio_todavia_no_publicas_ofertas),
                    Modifier.padding(20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        items(ofertas, key = { it.id }) { p ->
            FilaOferta(
                p,
                m.z.reloj.millis(),
                { m.borrador = MisOfertasModelo.Borrador(p, true) },
                { m.borrador = MisOfertasModelo.Borrador(p, false) },
            ) {
                m.terminar(p)
            }
        }
    }
}

@Composable
private fun FilaOferta(
    p: Promo,
    ahora: Long,
    editar: () -> Unit,
    duplicar: () -> Unit,
    terminar: () -> Unit,
) {
    val viva = p.activa && p.hasta > ahora
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Insignia(p.resumen(), if (viva) Tono.Coral else MaterialTheme.colorScheme.surfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(p.titulo, style = MaterialTheme.typography.titleMedium)
                val hasta = Instant.ofEpochMilli(p.hasta).atZone(ZONA_PANAMA).toLocalDate().toString()
                Text(
                    if (viva) txt(R.string.comercio_hasta_el, fechaLarga(hasta)) else txt(R.string.comercio_terminada),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row {
            if (viva) TextButton(editar) { Text(txt(R.string.comercio_editar)) }
            TextButton(duplicar) { Text(txt(R.string.comercio_duplicar)) }
            if (viva) TextButton(terminar) { Text(txt(R.string.comun_terminar)) }
        }
    }
}
