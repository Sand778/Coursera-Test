package com.rutamall.creador.pantallas.hoy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.oficina.Pendiente
import com.rutamall.creador.pantallas.Selva
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.pantallas.ruta.icono
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.Cabecera
import com.rutamall.nucleo.ui.comun.Redondel
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.tema.Tono

/** Lo primero que se ve: qué hay que atender. Cada tarjeta se resuelve con un toque. */
@Composable
fun PantallaHoy(t: Taller, nav: NavHostController, dueno: Boolean) {
    val m = modeloDe { HoyModelo(t) }
    LaunchedEffect(Unit) { m.carga() }
    val manifiesto by m.manifiesto.collectAsStateWithLifecycle()
    val sinExportar by m.sinExportar.collectAsStateWithLifecycle()
    val viejo = diasSinRenovar(manifiesto.generated, m.hoy())
    val l = m.pendientes
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Saludo(l?.size, viejo != null || sinExportar) }
        m.error?.let { e ->
            item { Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") { m.carga() } }
        }
        if (viejo != null)
            item {
                Aviso(
                    Icons.Rounded.Map,
                    "El mapa tiene $viejo días sin renovarse",
                    "La actualización corre cada semana. Si sigue igual, puede haber fallado.",
                    if (m.buscando) "Buscando…" else "Buscar ahora",
                    !m.buscando,
                ) {
                    m.buscaMapas()
                }
            }
        if (sinExportar)
            item {
                Aviso(
                    Icons.Rounded.Upload,
                    "Hay cambios del mapa sin publicar",
                    "Están guardados solo en este teléfono.",
                    "Exportar",
                ) {
                    nav.navigate("exportar")
                }
            }
        items(l.orEmpty(), { it::class.simpleName + it.id }) { p ->
            when (p) {
                is Pendiente.Solicitud -> TarjetaSolicitud(m, p, nav)
                is Pendiente.Ficha -> TarjetaFicha(m, p, nav)
                is Pendiente.Foto -> TarjetaFoto(m, p)
                is Pendiente.Reportado -> TarjetaReportado(m, p)
                is Pendiente.Dudosa -> TarjetaFactura(m, p)
                is Pendiente.Posicion -> TarjetaPosicion(m, p, nav)
                is Pendiente.Vencido -> if (dueno) TarjetaCobro(m, p, nav)
            }
        }
    }
}

@Composable
private fun Saludo(cuantos: Int?, hayAvisos: Boolean) =
    Cabecera(Selva) {
        Column(Modifier.padding(start = 20.dp, end = 96.dp, top = 20.dp, bottom = 26.dp)) {
            Text(
                when {
                    cuantos == null -> "Revisando…"
                    cuantos == 1 -> "Hay 1 cosa por atender"
                    cuantos > 1 -> "Hay $cuantos cosas por atender"
                    hayAvisos -> "Nadie espera respuesta"
                    else -> "Todo al día"
                },
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineLarge,
            )
        }
    }

@Composable
private fun Aviso(
    icono: ImageVector,
    titulo: String,
    detalle: String,
    boton: String,
    activo: Boolean = true,
    alTocar: () -> Unit,
) = Tarjeta {
    Encima(icono, Tono.Sol, titulo, detalle)
    BotonBorde(boton, modifier = Modifier.fillMaxWidth(), activo = activo, alTocar = alTocar)
}

/** Ícono, título y detalle: el comienzo de todas las tarjetas. */
@Composable
internal fun Encima(icono: ImageVector, color: Color, titulo: String, detalle: String) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Redondel(icono, color)
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            Text(
                detalle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
