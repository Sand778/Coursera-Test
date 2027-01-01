package com.rutamall.creador.pantallas.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rutamall.creador.config.Ediciones
import com.rutamall.creador.config.pct
import com.rutamall.creador.pantallas.CampoNumero
import com.rutamall.creador.pantallas.decimal
import com.rutamall.creador.pantallas.entero
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.puntos.ReglaPuntos
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.ui.comun.Interruptor

/** La regla de puntos: dos ya pensadas, o cada valor a mano. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Reglas(p: ReglaPuntos, listas: List<Ediciones.ReglaLista>, cambia: (ReglaPuntos) -> Unit) =
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listas.forEach { r ->
                val puesta =
                    p.puntosPorDolar == r.puntosPorDolar && p.puntosPorDolarDescuento == r.puntosPorDolarDescuento
                FilterChip(
                    puesta,
                    {
                        cambia(
                            p.copy(
                                puntosPorDolar = r.puntosPorDolar,
                                puntosPorDolarDescuento = r.puntosPorDolarDescuento,
                            )
                        )
                    },
                    { Text("${r.nombre}: devuelve ${pct(100.0 * r.puntosPorDolar / r.puntosPorDolarDescuento)}") },
                )
            }
        }
        CampoNumero("Puntos por cada dólar", p.puntosPorDolar, ::entero) { cambia(p.copy(puntosPorDolar = it)) }
        CampoNumero(
            "Puntos para $1 de descuento",
            p.puntosPorDolarDescuento,
            ::entero,
            ayuda = "Con esta regla se devuelve el ${pct(redondo(p.devuelvePct))} de cada compra.",
        ) {
            cambia(p.copy(puntosPorDolarDescuento = it))
        }
        Interruptor("Solo suman las tiendas aliadas", "Las demás se rechazan con un mensaje claro.", p.soloAliados) {
            cambia(p.copy(soloAliados = it))
        }
        CampoNumero("Tope de cada cupón", p.cuponTopePorcentaje, ::entero, despues = "%") {
            cambia(p.copy(cuponTopePorcentaje = it))
        }
        Interruptor(
            "El cupón no descuenta más que sus puntos",
            "Con 5,000 puntos sobrantes, máximo lo que valen en dinero.",
            p.cuponTopePorValor,
        ) {
            cambia(p.copy(cuponTopePorValor = it))
        }
        Interruptor("Aprobar facturas sin revisión", "Solo si la foto y lo escrito coinciden.", p.autoAprobar) {
            cambia(p.copy(autoAprobar = it))
        }
        Dinero("Revisar a mano desde", p.revisarDesdeCentavos) { cambia(p.copy(revisarDesdeCentavos = it)) }
        CampoNumero("Facturas por persona al día", p.facturasPorDia, ::entero) { cambia(p.copy(facturasPorDia = it)) }
        CampoNumero("Aporte de la tienda al fondo", p.aporteFondoPct, ::decimal, ::corto, despues = "%") {
            cambia(p.copy(aporteFondoPct = it))
        }
        CampoNumero("Comisión de la app", p.comisionPct, ::decimal, ::corto, despues = "%") {
            cambia(p.copy(comisionPct = it))
        }
    }

internal fun redondo(v: Double) = Math.round(v * 100) / 100.0

internal fun corto(v: Double) = v.toString().removeSuffix(".0")

@Composable
internal fun Dinero(titulo: String, centavos: Long, cambia: (Long) -> Unit) =
    CampoNumero(
        titulo,
        centavos,
        { t -> decimal(t)?.let { Math.round(it * 100) } },
        { dolares(it).drop(1).replace(",", "") },
        antes = "$",
        alCambiar = cambia,
    )

@Composable
internal fun Precios(c: Configuracion, cambia: ((Configuracion) -> Configuracion) -> Unit) =
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        c.planes.forEach { p ->
            Dinero("Plan ${p.nombre}, al mes", p.centavosMes) { v ->
                cambia { k -> k.copy(planes = k.planes.map { if (it.id == p.id) it.copy(centavosMes = v) else it }) }
            }
        }
        Dinero("Por cada código usado", c.codigoUsadoCentavos) { v -> cambia { it.copy(codigoUsadoCentavos = v) } }
        CampoNumero("Parte del mall", c.parteMallPct, ::decimal, ::corto, despues = "%") { v ->
            cambia { it.copy(parteMallPct = v) }
        }
    }
