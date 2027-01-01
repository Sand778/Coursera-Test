package com.rutamall.creador.pantallas.comercial

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rutamall.creador.Taller
import com.rutamall.creador.oficina.EnVenta
import com.rutamall.creador.oficina.Escaparate
import com.rutamall.creador.oficina.problema
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.malls.estado
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.datos.fotoLigera
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.pantallas.cuenta.inicioCorto
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Calendario
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.tema.Tono
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer

/** Lo que comparten las pantallas que preparan y publican algo. */
abstract class EscaparateModelo(t: Taller) : ModeloTaller(t) {
    /** Nulo mientras carga. */
    var todo by mutableStateOf<EnVenta?>(null)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    /** Se está guardando: no se puede tocar dos veces. */
    var guardando by mutableStateOf(false)
        private set

    val malls
        get() = t.mapas.manifiesto.value.malls

    val limites
        get() = t.publicada.actual.limites

    fun hoy(): LocalDate = LocalDate.now(t.reloj)

    fun carga() {
        hacer({ error = it }) {
            todo = t.escaparate.todo()
            error = null
        }
    }

    /** Lee la foto escogida, la reduce y le quita los datos ocultos. */
    fun leeFoto(c: Context, u: Uri, lista: (ByteArray) -> Unit) = hacer {
        try {
            val jpg =
                withContext(Dispatchers.IO) {
                    val b = c.contentResolver.openInputStream(u)?.use { it.readBytes() } ?: throw IOException("vacía")
                    fotoLigera(b)
                }
            lista(jpg)
        } catch (e: IOException) {
            Log.i("Escaparate", "No se pudo abrir la foto", e)
            t.avisa("No se pudo abrir esa foto. Escoge otra.")
        }
    }

    /** Guarda y vuelve a leer: así se ve lo que de verdad quedó. */
    protected fun cambia(aviso: String?, listo: () -> Unit = {}, b: suspend (Escaparate) -> Unit) {
        if (guardando) return
        guardando = true
        hacer {
            try {
                b(t.escaparate)
                todo = t.escaparate.todo()
                aviso?.let(t::avisa)
                listo()
            } finally {
                guardando = false
            }
        }
    }
}

/** Una fecha que se escoge en el calendario. */
@Composable
internal fun Fecha(titulo: String, valor: String, cambia: (String) -> Unit) {
    var abre by remember { mutableStateOf(false) }
    BotonBorde("$titulo: ${fechaLarga(valor)}", Icons.Rounded.CalendarMonth, Modifier.fillMaxWidth()) { abre = true }
    if (abre) Calendario(LocalDate.parse(valor), { abre = false }) { cambia(it.toString()) }
}

/** Conserva lo que se está escribiendo aunque el teléfono gire o cierre la app. */
internal fun <T : Any> guardado(s: KSerializer<T>): Saver<T, String> =
    Saver({ Configuracion.json.encodeToString(s, it) }, { Configuracion.json.decodeFromString(s, it) })

/** Borrador, publicado, programado o terminado, con las fechas a la vista. */
@Composable
internal fun Estado(e: Publica, desde: String, hasta: String, hoy: String) =
    when {
        e == Publica.BORRADOR -> Insignia("Borrador", Tono.Sol)
        e == Publica.TERMINADO || hasta < hoy -> Insignia("Terminó", MaterialTheme.colorScheme.outline)
        desde > hoy -> Insignia("Programado", Tono.Cobalto)
        else -> Insignia("Publicado", Color(0xFF14804A))
    }

internal fun fechas(desde: String, hasta: String) =
    if (desde == hasta) fechaLarga(desde) else "Del ${inicioCorto(desde, hasta)} al ${fechaLarga(hasta)}"

/** Así lo verá el público: usa las mismas piezas de la app. */
@Composable
internal fun VistaPrevia(contenido: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(
            "Así se verá",
            Modifier.padding(start = 20.dp).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
        )
        contenido()
    }

/** Los dos caminos de todo lo que se publica. Lo que ya está publicado solo se guarda. */
@Composable
internal fun Guardar(
    estado: Publica,
    problema: String?,
    ocupado: Boolean,
    guarda: (Publica) -> Unit,
    /** Lo que falta para publicar aunque el borrador esté bien. */
    faltaPublicar: String? = null,
) =
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        (problema ?: faltaPublicar)?.let {
            Text(it, Modifier.testTag("falta"), color = MaterialTheme.colorScheme.error)
        }
        val ancho = Modifier.fillMaxWidth()
        if (estado == Publica.BORRADOR) {
            BotonSol("Publicar", modifier = ancho, activo = problema == null && faltaPublicar == null && !ocupado) {
                guarda(Publica.PUBLICADO)
            }
            BotonBorde("Guardar borrador", modifier = ancho, activo = problema == null && !ocupado) {
                guarda(Publica.BORRADOR)
            }
        } else
            BotonSol("Guardar", modifier = ancho, activo = problema == null && faltaPublicar == null && !ocupado) {
                guarda(estado)
            }
    }

/** Editar, terminar o borrar, según en qué estado esté. */
@Composable
internal fun Acciones(
    estado: Publica,
    edita: () -> Unit,
    termina: () -> Unit,
    borra: () -> Unit,
) =
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (estado == Publica.TERMINADO) return@Row
        BotonBorde("Editar", modifier = Modifier.weight(1f), alTocar = edita)
        if (estado == Publica.BORRADOR) BotonBorde("Borrar", modifier = Modifier.weight(1f), alTocar = borra)
        else BotonBorde("Terminar", modifier = Modifier.weight(1f), alTocar = termina)
    }
