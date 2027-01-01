package com.rutamall.creador.pantallas.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.config.CuentaPuntos
import com.rutamall.creador.config.Ediciones
import com.rutamall.creador.config.pct
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Par
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.puntos.miles

class CalculadoraModelo(t: Taller) : ModeloTaller(t) {
    val copias = t.ediciones.copias.mantener(null)
}

@Composable
fun PantallaCalculadora(t: Taller, nav: NavHostController) {
    val m = modeloDe { CalculadoraModelo(t) }
    val k = m.copias.collectAsStateWithLifecycle().value ?: return
    val ctx = LocalContext.current
    val reglas = remember { Ediciones.reglas(ctx) }
    var regla by remember { mutableStateOf(k.borrador.puntos) }
    var ventas by rememberSaveable { mutableLongStateOf(VENTAS) }
    val c = CuentaPuntos.de(ventas, regla)
    Hoja("Calculadora de puntos", { nav.popBackStack() }) {
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Dinero("Compras registradas en un mes", ventas) { ventas = it }
            }
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(regla == k.borrador.puntos, { regla = k.borrador.puntos }, { Text("La del borrador") })
                }
                items(reglas) { r ->
                    val n =
                        k.borrador.puntos.copy(
                            puntosPorDolar = r.puntosPorDolar,
                            puntosPorDolarDescuento = r.puntosPorDolarDescuento,
                        )
                    FilterChip(regla == n, { regla = n }, { Text(r.nombre) })
                }
            }
        }
        item { Cuenta(c, regla.devuelvePct) }
        item { Quien(c) }
    }
}

private const val VENTAS = 1_000_000L

@Composable
private fun Cuenta(c: CuentaPuntos, pct: Double) = Tarjeta {
    Text("Los clientes reciben", style = MaterialTheme.typography.labelLarge)
    Par("${miles(c.puntos)} puntos", dolares(c.devuelto), true)
    Text("Es el ${pct(redondo(pct))} de lo que compraron.")
}

@Composable
private fun Quien(c: CuentaPuntos) = Tarjeta {
    Text("Quién lo paga", style = MaterialTheme.typography.titleLarge)
    Par("Las tiendas, con su aporte", dolares(c.aporte))
    Par("La app, si cubre lo que falta", dolares(c.falta.coerceAtLeast(0)))
    HorizontalDivider()
    Par("Comisión que gana la app", dolares(c.comision))
    Par("Le queda a la app", conSigno(c.quedaApp), true)
    Text(
        when {
            c.falta > 0 && c.quedaApp < 0 ->
                "Así no se sostiene: el aporte no alcanza y la comisión tampoco. Sube el aporte o baja los puntos."
            c.falta > 0 -> "El aporte no alcanza, pero la comisión cubre la diferencia."
            else -> "Las tiendas cubren todo lo que se devuelve."
        },
        style = MaterialTheme.typography.bodyLarge,
    )
    Text(
        "Es lo máximo: cuenta como si todos los puntos se usaran.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

private fun conSigno(c: Long) = if (c < 0) "−${dolares(-c)}" else dolares(c)
