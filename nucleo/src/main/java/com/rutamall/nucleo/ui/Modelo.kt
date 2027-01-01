package com.rutamall.nucleo.ui

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.cuenta.ErrorCuenta
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.Resumen
import com.rutamall.nucleo.datos.ofertasVigentes
import com.rutamall.nucleo.puntos.ErrorPuntos
import com.rutamall.nucleo.servidor.ErrorServidor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Base de los ViewModel: uno por pantalla. */
abstract class Modelo(val z: Piezas) :
    ViewModel(CoroutineScope(SupervisorJob(z.trabajo) + Dispatchers.Main.immediate)) {
    protected val q
        get() = z.db.q()

    val abierto
        get() = z.malls.abierto

    val funciones
        get() = z.funciones

    protected fun <T> Flow<T>.mantener(i: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), i)

    /** Datos de quien tiene la sesión abierta. */
    @OptIn(ExperimentalCoroutinesApi::class)
    protected fun <T> deLaPersona(vacio: T, f: (String) -> Flow<T>): StateFlow<T> =
        z.cuentas.sesion.flatMapLatest { u -> if (u == null) flowOf(vacio) else f(u) }.mantener(vacio)

    fun avisa(t: String) = z.puente.avisa(t)

    /** Ejecuta una acción y convierte los errores esperados en un aviso legible. */
    fun hacer(alError: (String) -> Unit = ::avisa, b: suspend () -> Unit): Job = viewModelScope.launch {
        try {
            b()
        } catch (e: ErrorCuenta) {
            alError(e.message.orEmpty())
        } catch (e: ErrorPuntos) {
            alError(e.message.orEmpty())
        } catch (e: ErrorServidor) {
            alError(e.message.orEmpty())
        }
    }
}

/** Estrellas de cada local del mall abierto. */
@OptIn(ExperimentalCoroutinesApi::class)
fun Piezas.resumenes(): Flow<Map<String, Resumen>> =
    malls.id.flatMapLatest { db.q().resumenes(it) }.map { l -> l.associateBy { it.localId } }

fun Piezas.ofertas(): Flow<List<Promo>> = ofertasVigentes(db.q(), reloj)

@Composable inline fun <reified T : Modelo> modelo(crossinline crear: () -> T): T = viewModel { crear() }

/** Lo que una pantalla le deja pedido al mapa. */
data class PedidoMapa(
    val servicio: String? = null,
    val categoria: Categoria? = null,
    val localId: String? = null,
    /** Id de un local disponible para alquilar. */
    val disponible: String? = null,
)

/** Recados de una pantalla a otra. */
class Puente {
    private val _avisos = Channel<String>(Channel.BUFFERED)
    val avisos = _avisos.receiveAsFlow()
    var mapa by mutableStateOf<PedidoMapa?>(null)
    var categoria: Categoria? = null
    /** Lo que la persona iba a hacer cuando se le pidió la cuenta. */
    var alEntrar: (NavHostController.() -> Unit)? = null

    fun avisa(t: String) {
        _avisos.trySend(t)
    }
}

/** Para qué se pide la cuenta. */
enum class Motivo {
    OPINAR,
    CODIGO,
    FACTURA,
    LOCAL,
    ENTRAR,
}

/** Hace algo que necesita cuenta. Si no hay, la pide explicando para qué y luego sigue donde iba. */
fun NavHostController.conCuenta(z: Piezas, m: Motivo, luego: NavHostController.() -> Unit) {
    if (z.cuentas.id != null) return luego()
    z.puente.alEntrar = luego
    navigate("acceso/${m.name}") { launchSingleTop = true }
}
