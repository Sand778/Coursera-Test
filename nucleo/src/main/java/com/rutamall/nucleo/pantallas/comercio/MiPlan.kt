package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.CobroVisto
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.Dato
import com.rutamall.nucleo.ui.comun.LocalReloj
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.hace
import com.rutamall.nucleo.ui.comun.pie
import kotlin.math.abs
import kotlinx.coroutines.flow.flatMapLatest

class MiPlanModelo(z: Piezas, id: String) : DelComercio(z, id) {
    var cobros by mutableStateOf<List<CobroVisto>>(emptyList())
        private set

    val fondo = deEste.flatMapLatest { q.fondo(it.localId) }.mantener(emptyList())

    init {
        refrescar { cobros = it }
    }
}

/** Plan, cobros y movimientos del local. Es un registro: la app no cobra ni paga. */
@Composable
internal fun MiPlan(m: MiPlanModelo) {
    val plan by m.plan.collectAsStateWithLifecycle()
    val fondo by m.fondo.collectAsStateWithLifecycle()
    val (suscripcion, p) = plan ?: return
    LazyColumn(contentPadding = PaddingValues(bottom = pie(24.dp))) {
        item {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(p.nombre, style = MaterialTheme.typography.displaySmall)
                suscripcion?.let { Dato(txt(R.string.plan_vigente, fechaLarga(it.hasta)), Icons.Rounded.Schedule) }
                Dato(
                    when (val n = p.promosMes) {
                        null -> txt(R.string.plan_sin_limite)
                        1 -> txt(R.string.plan_1_oferta_al_mes)
                        else -> txt(R.string.plan_ofertas_al_mes, n)
                    },
                    Icons.Rounded.LocalOffer,
                )
            }
        }
        if (m.cobros.isNotEmpty()) {
            item { Seccion(txt(R.string.plan_cobros)) }
            items(m.cobros) { c ->
                Renglon(
                    c.concepto,
                    if (c.cobrado != null) txt(R.string.plan_cobrado)
                    else txt(R.string.plan_vence, fechaLarga(c.vence)),
                    c.centavos,
                )
            }
        }
        if (fondo.isNotEmpty()) {
            val saldo = fondo.sumOf { it.centavos }
            item { Seccion(txt(R.string.plan_movimientos)) }
            item {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(
                        txt(if (saldo >= 0) R.string.plan_debes else R.string.plan_a_favor),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(dolares(abs(saldo)), style = MaterialTheme.typography.titleLarge)
                }
            }
            items(fondo.take(50), key = { it.id }) { f ->
                Renglon(f.detalle, hace(f.fecha, LocalReloj.current.millis()), f.centavos)
            }
        }
        if (fondo.isNotEmpty() || m.cobros.isNotEmpty())
            item {
                Text(
                    txt(R.string.plan_explica),
                    Modifier.padding(20.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
    }
}

@Composable
private fun Renglon(titulo: String, detalle: String, centavos: Long) =
    Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall)
            Text(
                detalle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text((if (centavos < 0) "−" else "") + dolares(abs(centavos)))
    }
