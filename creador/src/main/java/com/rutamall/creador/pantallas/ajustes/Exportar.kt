package com.rutamall.creador.pantallas.ajustes

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.config.diferencias
import com.rutamall.creador.datos.Correcciones
import com.rutamall.creador.datos.Resumen
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.comercial.uno
import com.rutamall.creador.pantallas.comparte
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.comun.resumen
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ExportarModelo(t: Taller) : ModeloTaller(t) {
    var resumen by mutableStateOf<Resumen?>(null)
        private set

    init {
        hacer { resumen = t.salida.resumen() }
    }

    val nombre
        get() = "rutamall-cambios-${LocalDate.now(t.reloj)}.zip"

    fun archivo(usa: suspend (ByteArray) -> Unit) {
        val r = resumen ?: return
        hacer {
            usa(t.salida.archivo(r))
            t.salida.yaSalio()
        }
    }

    fun guarda(ctx: Context, u: Uri) = archivo { b ->
        try {
            withContext(Dispatchers.IO) {
                (ctx.contentResolver.openOutputStream(u) ?: throw IOException("sin destino")).use { it.write(b) }
            }
            t.avisa("Archivo guardado.")
        } catch (e: IOException) {
            Log.w("Exportar", "No se pudo guardar", e)
            t.avisa("No se pudo guardar el archivo.")
        }
    }
}

@Composable
fun PantallaExportar(t: Taller, nav: NavHostController) {
    val m = modeloDe { ExportarModelo(t) }
    val ctx = LocalContext.current
    val guarda =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ZIP)) { u ->
            if (u != null) m.guarda(ctx, u)
        }
    Hoja("Exportar cambios", { nav.popBackStack() }) {
        val r = m.resumen
        if (r == null) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            return@Hoja
        }
        if (r.config == null && r.mias.vacio) {
            item {
                Vacio(
                    Icons.Rounded.Check,
                    "No hay nada que exportar",
                    "Aquí saldrán los locales que corrijas y la configuración que publiques.",
                )
            }
            return@Hoja
        }
        item { DelMapa(r.mias, t) }
        if (r.config != null)
            item {
                Tarjeta {
                    Text("Configuración, versión ${r.config.version}", style = MaterialTheme.typography.titleLarge)
                    r.diferencias.forEach { Text("${it.que}: ${it.antes} → ${it.despues}") }
                }
            }
        if (!r.alDia)
            item {
                Nota(
                    "Sin internet no se puede ver qué hay publicado hoy. Si otra persona publicó correcciones, " +
                        "exporta otra vez con internet para no perderlas."
                )
            }
        item {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonSol("Compartir el archivo", Icons.Rounded.Share, Modifier.fillMaxWidth()) {
                    m.archivo { comparte(ctx, m.nombre, ZIP, it) }
                }
                BotonBorde("Guardar en el teléfono", Icons.Rounded.Save, Modifier.fillMaxWidth()) {
                    guarda.launch(m.nombre)
                }
            }
        }
        item {
            Nota(
                "Descomprime el archivo sobre la carpeta del proyecto y súbelo. El paso a paso está en " +
                    "docs/GUIA_CREADOR.md."
            )
        }
    }
}

private const val ZIP = "application/zip"

@Composable
private fun DelMapa(c: Correcciones, t: Taller) {
    val manifiesto by t.mapas.manifiesto.collectAsStateWithLifecycle()
    val malls = manifiesto.malls.associate { it.id to it.name }
    val ids = (c.locales.keys + c.servicios.keys).sorted()
    if (ids.isEmpty()) return
    Tarjeta {
        Text("Mapas", style = MaterialTheme.typography.titleLarge)
        ids.forEach { id ->
            val l = c.locales[id].orEmpty()
            val cerrados = l.count { it.cerrado }
            val nuevos = l.count { it.nuevo && !it.cerrado }
            val s = c.servicios[id].orEmpty().size
            val partes =
                listOf(
                        cuantos(l.size - cerrados - nuevos, "verificado o corregido", "verificados o corregidos"),
                        cuantos(nuevos, "local nuevo", "locales nuevos"),
                        cuantos(cerrados, "local cerrado", "locales cerrados"),
                        cuantos(s, "cambio en baños, escaleras u otros", "cambios en baños, escaleras y otros"),
                    )
                    .filterNotNull()
            Text(malls[id] ?: id, style = MaterialTheme.typography.titleMedium)
            Text(partes.joinToString("\n"))
        }
    }
}

private fun cuantos(n: Int, uno: String, varios: String) = if (n == 0) null else "$n ${if (n == 1) uno else varios}"
