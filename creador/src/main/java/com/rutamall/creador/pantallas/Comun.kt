package com.rutamall.creador.pantallas

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rutamall.creador.Taller
import com.rutamall.creador.config.ErrorConfig
import com.rutamall.creador.pantallas.comercial.titulo
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.cuenta.ErrorCuenta
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.puntos.ErrorPuntos
import com.rutamall.nucleo.servidor.ErrorServidor
import com.rutamall.nucleo.ui.comun.Encabezado
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** El color del Creador: que nadie lo confunda con la app pública. */
val Selva = Color(0xFF00574F)

/** Base de los ViewModel del Creador: uno por pantalla. */
abstract class ModeloTaller(val t: Taller) :
    ViewModel(CoroutineScope(SupervisorJob(t.trabajo) + Dispatchers.Main.immediate)) {
    protected fun <T> Flow<T>.mantener(i: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), i)

    /** Ejecuta una acción y convierte los errores esperados en un aviso legible. */
    fun hacer(alError: (String) -> Unit = t::avisa, b: suspend () -> Unit): Job = viewModelScope.launch {
        try {
            b()
        } catch (e: ErrorServidor) {
            alError(e.message.orEmpty())
        } catch (e: ErrorConfig) {
            alError(e.message.orEmpty())
        } catch (e: ErrorPuntos) {
            alError(e.message.orEmpty())
        } catch (e: ErrorCuenta) {
            alError(e.message.orEmpty())
        }
    }
}

@Composable
inline fun <reified T : ModeloTaller> modeloDe(clave: String? = null, crossinline crear: () -> T): T =
    viewModel(key = clave) { crear() }

/** Pantalla con encabezado y una lista que baja. */
@Composable
fun Hoja(
    titulo: String,
    atras: (() -> Unit)? = null,
    acciones: @Composable RowScope.() -> Unit = {},
    contenido: LazyListScope.() -> Unit,
) =
    Column(Modifier.fillMaxSize().imePadding()) {
        Encabezado(titulo, atras, Selva, acciones)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
            content = contenido,
        )
    }

@Composable
fun Tarjeta(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) =
    Surface(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = contenido)
    }

@Composable
fun Nota(texto: String, modifier: Modifier = Modifier) =
    Text(
        texto,
        modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

@Composable
fun Par(que: String, valor: String, destacado: Boolean = false) =
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(que, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(
            valor,
            style = if (destacado) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
        )
    }

@Composable
fun Campo(
    titulo: String,
    valor: String,
    modifier: Modifier = Modifier,
    ayuda: String? = null,
    teclado: KeyboardType = KeyboardType.Text,
    error: Boolean = false,
    antes: String? = null,
    despues: String? = null,
    lineas: Int = 1,
    alCambiar: (String) -> Unit,
) =
    OutlinedTextField(
        valor,
        alCambiar,
        modifier.fillMaxWidth(),
        label = { Text(titulo) },
        supportingText = ayuda?.let { { Text(it) } },
        prefix = antes?.let { { Text(it) } },
        suffix = despues?.let { { Text(it) } },
        isError = error,
        singleLine = lineas == 1,
        minLines = lineas,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
    )

/** Campo de número: avisa solo cuando lo escrito se entiende, y marca en rojo lo demás. */
@Composable
fun <N : Any> CampoNumero(
    titulo: String,
    valor: N,
    lee: (String) -> N?,
    muestra: (N) -> String = { it.toString() },
    modifier: Modifier = Modifier,
    ayuda: String? = null,
    antes: String? = null,
    despues: String? = null,
    alCambiar: (N) -> Unit,
) {
    var texto by rememberSaveable(titulo) { mutableStateOf(muestra(valor)) }
    // si el valor cambió por otro lado, por ejemplo al escoger una regla lista, se muestra el nuevo
    if (lee(texto).let { it != null && it != valor }) texto = muestra(valor)
    Campo(titulo, texto, modifier, ayuda, KeyboardType.Decimal, lee(texto) == null, antes, despues) { n ->
        texto = n.take(12)
        lee(texto)?.let(alCambiar)
    }
}

fun entero(t: String) = t.trim().toIntOrNull()?.takeIf { it >= 0 }

fun decimal(t: String) = t.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 }

@Composable fun Modifier.alPie() = navigationBarsPadding().imePadding()

/** El mall con las correcciones de los dueños. Nulo mientras carga. */
@Composable
fun ModeloTaller.mallDe(id: String): Mall? =
    produceState<Mall?>(null, id) { t.repaso.mall(id).collect { value = it.mall } }.value

/** Una foto de un local o de un anuncio. No ocupa lugar mientras no esté. */
@Composable
fun ModeloTaller.Foto(ruta: String, descripcion: String?, modifier: Modifier = Modifier) {
    val img by produceState<ImageBitmap?>(null, ruta) { value = t.imagenes.leer(ruta) }
    img?.let { Image(it, descripcion, modifier, contentScale = ContentScale.Crop) }
}
