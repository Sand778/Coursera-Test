package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.dias
import com.rutamall.nucleo.medicion.Comparado
import com.rutamall.nucleo.medicion.Evento
import com.rutamall.nucleo.medicion.Reportes
import com.rutamall.nucleo.puntos.miles
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.pie
import kotlinx.coroutines.flow.first

class MiReporteModelo(z: Piezas, id: String) : DelComercio(z, id) {
    var reporte by mutableStateOf<List<Comparado>?>(null)
        private set

    val minimo
        get() = z.config.actual.limites.minimoReporte

    init {
        hacer { reporte = z.miLocal.reporte(deEste.first().localId) }
    }
}

/** Esta semana y este mes, cada uno junto a su periodo anterior. Las cifras chicas no se dicen. */
@Composable
internal fun MiReporte(m: MiReporteModelo) {
    val l = m.reporte ?: return
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = pie(24.dp))) {
        listOf(7 to R.string.reporte_semana, 30 to R.string.reporte_mes).forEach { (dias, t) ->
            Seccion(txt(t))
            l.filter { it.dias == dias }
                .sortedBy { c -> Reportes.DEL_LOCAL.indexOfFirst { it.name == c.tipo } }
                .forEach { c ->
                    Row(
                        Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(nombre(c.tipo), style = MaterialTheme.typography.titleMedium)
                            Text(
                                txt(R.string.reporte_antes, cifra(c.antes, m.minimo)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            cifra(c.ahora, m.minimo),
                            style =
                                if (c.ahora == null) MaterialTheme.typography.titleSmall
                                else MaterialTheme.typography.headlineMedium,
                        )
                    }
                }
        }
        Text(
            txt(R.string.reporte_explica),
            Modifier.padding(20.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun nombre(tipo: String) =
    when (Evento.valueOf(tipo)) {
        Evento.PIDIO_RUTA -> txt(R.string.reporte_rutas)
        Evento.LLEGO -> txt(R.string.reporte_llegadas)
        Evento.USO_CODIGO -> txt(R.string.reporte_codigos)
        else -> txt(R.string.reporte_vistas)
    }

private fun cifra(n: Long?, minimo: Int) = n?.let(::miles) ?: txt(R.string.reporte_menos_de, minimo)
