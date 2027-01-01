package com.rutamall.nucleo.pantallas.ofertas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Modelo
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.LocalReloj
import com.rutamall.nucleo.ui.comun.donde
import com.rutamall.nucleo.ui.comun.mola
import com.rutamall.nucleo.ui.comun.resumen
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.ofertas
import com.rutamall.nucleo.ui.tema.Tono
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class OfertasModelo(z: Piezas) : Modelo(z) {
    /** Ofertas vigentes de todos los malls. */
    val ofertas = z.ofertas().mantener(null)
}

@Composable
fun PantallaOfertas(z: Piezas, nav: NavHostController) {
    val m = modelo { OfertasModelo(z) }
    val ab by m.abierto.collectAsStateWithLifecycle()
    val todas by m.ofertas.collectAsStateWithLifecycle()
    val man by z.mapas.manifiesto.collectAsStateWithLifecycle()
    val mall = ab?.mall ?: return
    val funciones by m.funciones.collectAsStateWithLifecycle()
    val vitrina by z.vitrina.collectAsStateWithLifecycle()
    val conPromos = Funcion.PROMOS in funciones
    val l = todas?.filter { conPromos && it.mallId == mall.id && it.localId in mall.porId } ?: return
    Column(Modifier.fillMaxSize()) {
        Encabezado(txt(R.string.ofertas_ofertas_en, mall.short))
        LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(l, key = { it.id }) { p ->
                val s = mall.porId.getValue(p.localId)
                TarjetaPromo(p, s, s.donde(mall), Modifier.fillMaxWidth()) { nav.navigate("local/${s.id}") }
            }
            if (vitrina.beneficios.isNotEmpty()) {
                item {
                    Text(
                        txt(R.string.ofertas_beneficios),
                        Modifier.padding(top = 10.dp).semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                items(vitrina.beneficios, key = { it.id }) { TarjetaBeneficio(it, mall) }
            }
            if (l.isEmpty() && vitrina.beneficios.isEmpty()) {
                val otros = man.malls.filter { o -> o.id != mall.id && todas.orEmpty().any { it.mallId == o.id } }
                item {
                    Text(
                        txt(R.string.ofertas_hoy_no_hay_ofertas_vigentes, mall.short),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                items(otros, key = { it.id }) { o ->
                    BotonBorde(txt(R.string.ofertas_ver_ofertas_en, o.short), modifier = Modifier.fillMaxWidth()) {
                        z.malls.abrir(o.id)
                    }
                }
            }
        }
    }
}

@Composable
fun TarjetaPromo(p: Promo, l: Local, donde: String?, modifier: Modifier = Modifier, alTocar: (() -> Unit)? = null) {
    val fondo = listOf(Tono.Coral, Tono.Turquesa, Tono.Sol, Color(0xFF8FA6FF))[(p.id.hashCode() and 0x7fffffff) % 4]
    val contenido: @Composable () -> Unit = {
        Column(
            Modifier.mola(listOf(Color.White), 5.dp, .34f).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (p.soloApp) Insignia(txt(R.string.ofertas_solo_en_la_app), Tono.Tinta)
                if (p.demo) Insignia(txt(R.string.comun_ejemplo), Color.White, frente = Tono.Tinta)
            }
            Text(p.resumen(), style = MaterialTheme.typography.displaySmall)
            Text(
                p.titulo,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(l.name, style = MaterialTheme.typography.labelLarge)
            if (donde != null) Text(donde, style = MaterialTheme.typography.bodySmall)
            Text(termina(p.hasta, LocalDate.now(LocalReloj.current)), style = MaterialTheme.typography.bodySmall)
        }
    }
    if (alTocar == null) Surface(modifier, MaterialTheme.shapes.large, fondo, Tono.Tinta, content = contenido)
    else
        Surface(alTocar, modifier, shape = MaterialTheme.shapes.large, color = fondo, contentColor = Tono.Tinta) {
            contenido()
        }
}

internal fun termina(hasta: Long, hoy: LocalDate): String {
    val dias = ChronoUnit.DAYS.between(hoy, Instant.ofEpochMilli(hasta).atZone(ZONA_PANAMA).toLocalDate())
    return when {
        dias <= 0L -> txt(R.string.ofertas_termina_hoy)
        dias == 1L -> txt(R.string.ofertas_termina_manana)
        else -> txt(R.string.ofertas_quedan_dias, dias)
    }
}
