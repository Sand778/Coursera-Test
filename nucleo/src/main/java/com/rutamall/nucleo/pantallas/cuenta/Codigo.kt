package com.rutamall.nucleo.pantallas.cuenta

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.codigoQr
import com.rutamall.nucleo.ui.tema.Tono
import kotlinx.coroutines.delay

@Composable
fun PantallaCodigo(z: Piezas, nav: NavHostController, id: String) {
    val c by remember(id) { z.db.q().canje(id) }.collectAsStateWithLifecycle(null)
    var t by remember { mutableLongStateOf(z.reloj.millis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            t = z.reloj.millis()
        }
    }
    val k = c
    Column(Modifier.fillMaxSize().background(Tono.Tinta).navigationBarsPadding()) {
        // sin los anillos de las demás cabeceras: el lector de la caja los confunde con las esquinas del código
        Box(Modifier.fillMaxWidth().statusBarsPadding().height(72.dp)) {
            IconButton({ nav.popBackStack() }) {
                Icon(Icons.Rounded.Close, txt(R.string.comun_cerrar), tint = Color.White)
            }
        }
        if (k != null)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val queda = (k.vence - t) / 1000
                val vale = k.estado == "ACTIVO" && queda > 0
                Text(
                    k.titulo,
                    color = Color.White,
                    style = MaterialTheme.typography.displaySmall,
                    textAlign = TextAlign.Center,
                )
                Surface(shape = RoundedCornerShape(28.dp), color = Color.White) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                remember(k.codigo) { codigoQr(k.codigo) },
                                txt(R.string.cuenta_codigo_qr, k.codigo),
                                Modifier.size(230.dp).alpha(if (vale) 1f else .12f),
                            )
                            if (!vale)
                                Text(
                                    if (k.estado == "USADO") txt(R.string.cuenta_usado)
                                    else txt(R.string.cuenta_vencido),
                                    color = Tono.CoralOscuro,
                                    style = MaterialTheme.typography.displaySmall,
                                )
                        }
                        Text(
                            k.codigo,
                            color = Tono.Tinta,
                            style = MaterialTheme.typography.headlineLarge,
                            modifier = Modifier.testTag("codigo"),
                        )
                    }
                }
                val resta =
                    if (queda >= 3600) txt(R.string.cuenta_h_min, queda / 3600, queda % 3600 / 60)
                    else "%d:%02d".format(queda / 60, queda % 60)
                Text(
                    when {
                        vale -> txt(R.string.cuenta_muestralo_en_caja_antes_de, resta)
                        k.usadoEn.isNotEmpty() -> txt(R.string.cuenta_se_uso_en, k.usadoEn)
                        k.tipo == "PUNTOS" -> txt(R.string.cuenta_los_puntos_sin_usar_vuelven)
                        else -> txt(R.string.cuenta_puedes_crear_otro_mientras_siga)
                    },
                    color = Color(0xFFD5DEFA),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
    }
}
