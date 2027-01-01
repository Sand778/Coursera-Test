package com.rutamall.nucleo.pantallas.mall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Campana
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.pantallas.cuenta.inicioCorto
import com.rutamall.nucleo.puntos.dolaresCortos
import com.rutamall.nucleo.puntos.miles
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Modelo
import com.rutamall.nucleo.ui.Motivo
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Ejemplo
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.pie
import com.rutamall.nucleo.ui.conCuenta
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.tema.Tono
import kotlinx.coroutines.flow.map

class CampanaModelo(z: Piezas, private val id: String) : Modelo(z) {
    val campana = z.vitrina.map { v -> v.campanas.firstOrNull { it.id == id } }.mantener(null)
    val boletos =
        deLaPersona(0) { u -> z.db.p().boletos(u).map { l -> l.filter { it.campanaId == id }.sumOf { it.cuantos } } }
}

/** Reglas de la campaña y los boletos que lleva la persona. La app los cuenta; no sortea. */
@Composable
fun PantallaCampana(z: Piezas, nav: NavHostController, id: String) {
    val m = modelo { CampanaModelo(z, id) }
    val campana by m.campana.collectAsStateWithLifecycle()
    val boletos by m.boletos.collectAsStateWithLifecycle()
    val ab by m.abierto.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Encabezado(txt(R.string.mall_campanas), { nav.popBackStack() })
        val c = campana ?: return
        val mall = ab?.mall ?: return
        val termino = c.hasta < z.programa.hoy().toString() || c.estado == Publica.TERMINADO
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(20.dp).padding(bottom = pie()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (c.demo) Ejemplo()
            Text(c.nombre, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            Surface(
                Modifier.fillMaxWidth().testTag("boletos"),
                MaterialTheme.shapes.large,
                Tono.Sol,
                Tono.Tinta,
            ) {
                Text(
                    when (boletos) {
                        0 -> txt(R.string.campana_sin_boletos)
                        1 -> txt(R.string.campana_tu_boleto)
                        else -> txt(R.string.campana_tus_boletos, miles(boletos.toLong()))
                    },
                    Modifier.padding(18.dp),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            Text(
                txt(R.string.campana_boleto_por, dolaresCortos(c.centavosBoleto)),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                if (termino) txt(R.string.campana_termino, fechaLarga(c.hasta))
                else txt(R.string.mall_desde_hasta, inicioCorto(c.desde, c.hasta), fechaLarga(c.hasta))
            )
            if (c.detalle.isNotEmpty()) Text(c.detalle)
            Text(participan(c, mall), style = MaterialTheme.typography.bodyMedium)
            BotonSol(
                txt(R.string.campana_registrar),
                Icons.Rounded.PhotoCamera,
                Modifier.fillMaxWidth().testTag("registrar-compra"),
            ) {
                nav.conCuenta(z, Motivo.FACTURA) { navigate("factura") }
            }
            Text(
                txt(R.string.campana_no_sortea, mall.name) + "\n" + txt(R.string.campana_permiso, c.permiso),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun participan(c: Campana, mall: Mall): String {
    if (c.locales.isEmpty()) return txt(R.string.campana_participan_todos, mall.name)
    return txt(R.string.campana_participan, mall.nombres(c.locales))
}

/** Nombres de una lista de locales guardada con comas. */
fun Mall.nombres(locales: String) = locales.split(',').mapNotNull { porId[it]?.name }.joinToString(", ")
