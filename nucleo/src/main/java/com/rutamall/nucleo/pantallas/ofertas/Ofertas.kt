package com.rutamall.nucleo.pantallas.ofertas

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.pantallas.comercio.*
import com.rutamall.nucleo.pantallas.cuenta.*
import com.rutamall.nucleo.pantallas.inicio.*
import com.rutamall.nucleo.pantallas.local.*
import com.rutamall.nucleo.pantallas.mapa.*
import com.rutamall.nucleo.pantallas.ruta.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import java.time.temporal.ChronoUnit

@Composable
fun TarjetaPromo(p: Promo, l: Local, donde: String?, modifier: Modifier = Modifier, alTocar: () -> Unit) {
    val fondo = listOf(Tono.Coral, Tono.Turquesa, Tono.Sol, Color(0xFF8FA6FF))[(p.id.hashCode() and 0x7fffffff) % 4]
    Surface(alTocar, modifier, shape = MaterialTheme.shapes.large, color = fondo, contentColor = Tono.Tinta) {
        Column(
            Modifier.mola(listOf(Color.White), 5.dp, .34f).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (p.soloApp) Insignia("SOLO EN LA APP", Tono.Tinta)
                if (p.demo) Insignia("EJEMPLO", Color.White, frente = Tono.Tinta)
            }
            Text(p.resumen(), style = MaterialTheme.typography.displaySmall)
            Text(
                p.titulo,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(l.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (donde != null)
                Text(donde, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val dias =
                ChronoUnit.DAYS.between(
                    java.time.LocalDate.now(ZONA_PANAMA),
                    java.time.Instant.ofEpochMilli(p.hasta).atZone(ZONA_PANAMA).toLocalDate(),
                )
            Text(
                when {
                    dias <= 0L -> "Termina hoy"
                    dias == 1L -> "Termina mañana"
                    else -> "Quedan $dias días"
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun PantallaPromos(e: Estado, nav: NavHostController) {
    val ab by e.abierto.collectAsStateWithLifecycle()
    val todas by e.promos.collectAsStateWithLifecycle()
    val mall = ab?.mall
    val l = todas.filter { it.mallId == mall?.id && it.hasta > System.currentTimeMillis() }
    Column(Modifier.fillMaxSize()) {
        Encabezado(if (mall != null) "Promos en ${mall.short}" else "Promos")
        if (mall != null && l.isEmpty())
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Vacio(
                    Icons.Rounded.LocalOffer,
                    "Todavía no hay promociones aquí",
                    "Aparecerán cuando los locales de ${mall.short} publiquen las suyas.",
                    boton = "Ver con ejemplos",
                ) {
                    e.demo(true)
                }
                Surface(
                    { nav.navigate("comercio") },
                    Modifier.padding(20.dp).fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Redondel(Icons.Rounded.Storefront, Tono.Turquesa)
                        Column {
                            Text("¿Tienes un local?", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Publica descuentos para quienes usan la app.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        else
            LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (mall != null)
                    items(l, key = { it.id }) { p ->
                        mall.porId[p.localId]?.let { s ->
                            TarjetaPromo(p, s, s.donde(mall), Modifier.fillMaxWidth()) { nav.navigate("local/${s.id}") }
                        }
                    }
            }
    }
}
