package com.rutamall.creador.pantallas.pruebas

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Par
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.pantallas.cuenta.leerFoto
import com.rutamall.nucleo.pantallas.cuenta.ocr
import com.rutamall.nucleo.pantallas.cuenta.rememberFoto
import com.rutamall.nucleo.puntos.LectorFactura
import com.rutamall.nucleo.puntos.Puntos
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.puntos.miles
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import java.io.IOException
import java.time.LocalDate

class ProbarFacturaModelo(t: Taller) : ModeloTaller(t) {
    var texto by mutableStateOf<String?>(null)
        private set

    var datos by mutableStateOf<LectorFactura.Datos?>(null)
        private set

    var leyendo by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)

    val regla
        get() = t.lab.config.actual.puntos

    fun lee(ctx: Context, u: Uri) {
        leyendo = true
        error = null
        hacer {
            try {
                val f = leerFoto(ctx, u)
                f.archivo.delete() // aquí solo interesa lo que dice
                analiza(ocr(f.bmp))
            } catch (e: IOException) {
                Log.w("ProbarFactura", "No se pudo abrir la foto", e)
                error = "No se pudo abrir esa foto."
            } finally {
                leyendo = false
            }
        }
    }

    internal fun analiza(t: String) {
        texto = t
        datos = LectorFactura.leer(t, hoy())
    }

    private fun hoy() = LocalDate.now(t.lab.reloj)

    /** Lo que pasaría si la persona acepta lo que se leyó. */
    fun decision(): LectorFactura.Revision? {
        val d = datos ?: return null
        return LectorFactura.revisar(d.totalCentavos ?: 0, d.fecha ?: hoy(), d, hoy(), 0, regla)
    }
}

@Composable
fun PantallaProbarFactura(t: Taller, nav: NavHostController) {
    val m = modeloDe { ProbarFacturaModelo(t) }
    val ctx = LocalContext.current
    val (tomar, elegir) =
        rememberFoto({ m.error = "Este teléfono no tiene cámara. Elige una foto." }) { m.lee(ctx, it) }
    Hoja("Probar una factura", { nav.popBackStack() }) {
        item { Nota("La foto se lee en el teléfono y no se guarda.") }
        item {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonSol("Tomar foto", Icons.Rounded.PhotoCamera, Modifier.weight(1f), !m.leyendo, tomar)
                BotonBorde("Elegir", Icons.Rounded.PhotoLibrary, Modifier.weight(1f), !m.leyendo, elegir)
            }
        }
        if (m.leyendo) item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(20.dp)) }
        m.error?.let { item { Nota(it) } }
        val d = m.datos ?: return@Hoja
        item { Decision(m, d) }
        item { Leido(d) }
        item {
            Tarjeta {
                Text("Texto de la foto", style = MaterialTheme.typography.titleMedium)
                Text(
                    m.texto.orEmpty().ifBlank { "No se pudo leer nada." },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun Decision(m: ProbarFacturaModelo, d: LectorFactura.Datos) {
    val (titulo, motivo) =
        when (val r = m.decision() ?: return) {
            LectorFactura.Revision.Aprobada ->
                "Se aprueba sola" to
                    "Da ${miles(Puntos.porCompra(d.totalCentavos ?: 0, m.regla))} puntos en ese momento."
            is LectorFactura.Revision.EnRevision -> "Pasa a revisión" to r.motivo
            is LectorFactura.Revision.Rechazada -> "Se rechaza" to r.motivo
        }
    Tarjeta {
        Text(titulo, style = MaterialTheme.typography.headlineSmall)
        Text(motivo)
        if (m.regla.soloAliados)
            Text(
                "Además, la tienda tiene que ser aliada.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
    }
}

@Composable
private fun Leido(d: LectorFactura.Datos) = Tarjeta {
    val no = "No se leyó"
    Text("Lo que entendió", style = MaterialTheme.typography.titleMedium)
    Par("Total", d.totalCentavos?.let(::dolares) ?: no)
    Par("Fecha", d.fecha?.let { fechaLarga(it.toString()) } ?: no)
    Par("Número", d.numero ?: no)
    Par("RUC", d.ruc ?: no)
    Par("Tienda", d.comercio ?: no)
    Par(
        "Otros montos",
        d.candidatos.filter { it != d.totalCentavos }.joinToString { dolares(it) }.ifEmpty { "Ninguno" },
    )
}
