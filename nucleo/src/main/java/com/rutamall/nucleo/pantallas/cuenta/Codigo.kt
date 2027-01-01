package com.rutamall.nucleo.pantallas.cuenta

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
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
import com.rutamall.nucleo.pantallas.inicio.*
import com.rutamall.nucleo.pantallas.local.*
import com.rutamall.nucleo.pantallas.mapa.*
import com.rutamall.nucleo.pantallas.ofertas.*
import com.rutamall.nucleo.pantallas.ruta.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import java.time.*
import kotlinx.coroutines.*

@Composable
fun PantallaCodigo(e: Estado, nav: NavHostController, id: String) {
    val c by remember(id) { e.z.db.q().canje(id) }.collectAsStateWithLifecycle(null)
    var t by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            t = System.currentTimeMillis()
        }
    }
    val k = c
    Column(Modifier.fillMaxSize().background(Tono.Tinta).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(170.dp).mola().statusBarsPadding()) {
            IconButton({ nav.popBackStack() }) { Icon(Icons.Rounded.Close, "Cerrar", tint = Color.White) }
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
                                "Código QR ${k.codigo}",
                                Modifier.size(230.dp).alpha(if (vale) 1f else .12f),
                            )
                            if (!vale)
                                Text(
                                    if (k.estado == "USADO") "Usado" else "Vencido",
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
                Text(
                    if (!vale)
                        (if (k.usadoEn.isNotEmpty()) "Se usó en ${k.usadoEn}."
                        else "Los puntos sin usar vuelven a tu saldo.")
                    else
                        "Muéstralo en caja antes de pagar. Vence en " +
                            (if (queda >= 3600) "${queda / 3600} h ${queda % 3600 / 60} min"
                            else "%d:%02d".format(queda / 60, queda % 60)) +
                            ".",
                    color = Color(0xFFD5DEFA),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
    }
}
