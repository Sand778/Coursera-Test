package com.rutamall.nucleo.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.cuenta.ErrorCuenta
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.puntos.ErrorPuntos
import com.rutamall.nucleo.puntos.Puntos
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.servidor.ErrorServidor
import java.time.Clock
import java.time.LocalDateTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** Lo que la interfaz necesita saber del mall abierto. */
class MallAbierto(val mall: Mall) {
    val buscador = Buscador(mall.locales)
    val rutas = Rutas(mall)
}

/** Estado compartido por todas las pantallas. */
@OptIn(ExperimentalCoroutinesApi::class)
class Estado(app: Application, val z: Piezas) : AndroidViewModel(app) {
    private fun <T> Flow<T>.mantener(i: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), i)

    private val q
        get() = z.db.q()

    val prefs = z.ajustes.valor
    val manifiesto = z.mapas.manifiesto
    val usuario: StateFlow<Usuario?> = z.cuentas.actual.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val mallId = prefs.map { it.mallId ?: "albrook" }.distinctUntilChanged()
    val abierto: StateFlow<MallAbierto?> =
        combine(mallId, manifiesto) { id, _ -> id }
            .flatMapLatest { id -> q.correcciones(id).map { MallAbierto(z.mapas.mall(id).conCorrecciones(it)) } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val resumenes =
        mallId.flatMapLatest { q.resumenes(it) }.map { l -> l.associateBy { it.localId } }.mantener(emptyMap())
    val precios =
        mallId.flatMapLatest { q.resumenPrecios(it) }.map { l -> l.associateBy { it.localId } }.mantener(emptyMap())
    val promos: StateFlow<List<Promo>> =
        cadaMinuto(z.reloj).flatMapLatest { q.promos(it) }.distinctUntilChanged().mantener(emptyList())
    val regla
        get() = z.config.actual.puntos

    private val conUsuario = z.ajustes.valor.map { it.sesion }.distinctUntilChanged()
    val movimientos =
        conUsuario.flatMapLatest { u -> if (u == null) flowOf(emptyList()) else q.movimientos(u) }.mantener(emptyList())
    val puntos =
        movimientos
            .map { m ->
                Puntos.saldo(
                    m.map { Puntos.Movimiento(it.puntos, LocalDateTime.parse(it.fecha)) },
                    z.programa.hoy().year,
                )
            }
            .mantener(0L)
    val cupones =
        conUsuario.flatMapLatest { u -> if (u == null) flowOf(emptyList()) else q.cupones(u) }.mantener(emptyList())
    val canjes =
        conUsuario.flatMapLatest { u -> if (u == null) flowOf(emptyList()) else q.canjes(u) }.mantener(emptyList())
    val facturas =
        conUsuario.flatMapLatest { u -> if (u == null) flowOf(emptyList()) else q.facturas(u) }.mantener(emptyList())
    val cierres =
        conUsuario
            .flatMapLatest { u ->
                if (u == null) flowOf(emptyList()) else q.cierresNuevos(u, regla.puntosPorDolarDescuento)
            }
            .mantener(emptyList())
    val favoritos =
        conUsuario.flatMapLatest { u -> if (u == null) flowOf(emptyList()) else q.favoritos(u) }.mantener(emptyList())
    val comercios =
        conUsuario.flatMapLatest { u -> if (u == null) flowOf(emptyList()) else q.comercios(u) }.mantener(emptyList())

    private val _avisos = Channel<String>(Channel.BUFFERED)
    val avisos = _avisos.receiveAsFlow()

    fun avisa(t: String) {
        _avisos.trySend(t)
    }

    /** Punto de partida elegido (se recuerda mientras la app está abierta). */
    var origen by mutableStateOf<Lugar?>(null)
    /** Filtros que otra pantalla deja preparados para el mapa. */
    var servicioPedido by mutableStateOf<String?>(null)
    var categoriaPedida by mutableStateOf<Categoria?>(null)
    var localPedido by mutableStateOf<String?>(null)

    init {
        // es un archivo pequeño: se busca cada vez que se abre la app, para que lo publicado llegue el mismo día
        viewModelScope.launch { z.config.actualizar() }
        viewModelScope.launch {
            z.ajustes.valor
                .map { it.sesion }
                .distinctUntilChanged()
                .collect { it?.let { u -> runCatching { z.programa.ponerAlDia(u) } } }
        }
        viewModelScope.launch {
            mallId.collect {
                origen = null
                if (z.servidor.activo) {
                    z.sincronizador.enviar()
                    z.sincronizador.traer(it)
                }
                if (prefs.value.demo) Ejemplos.cargar(q, z.mapas.mall(it))
            }
        }
    }

    /** Ejecuta una acción y convierte los errores esperados en un aviso legible. */
    fun hacer(alError: (String) -> Unit = ::avisa, b: suspend () -> Unit) = viewModelScope.launch {
        try {
            b()
        } catch (e: ErrorCuenta) {
            alError(e.message!!)
        } catch (e: ErrorPuntos) {
            alError(e.message!!)
        } catch (e: ErrorServidor) {
            alError(e.message!!)
        }
    }

    private fun yo() = usuario.value ?: throw ErrorCuenta("Entra a tu cuenta para continuar.")

    private fun sincroniza() {
        if (z.servidor.activo) viewModelScope.launch { z.sincronizador.enviar() }
    }

    fun abrirMall(id: String) = z.ajustes.cambia { it.copy(mallId = id) }

    fun favorito(l: Local) = hacer {
        val u = yo().id
        val f = Favorito(u, l.id, abierto.value!!.mall.id, System.currentTimeMillis())
        if (favoritos.value.any { it.localId == l.id }) q.borra(f) else q.guarda(f)
    }

    fun opinar(l: Local, estrellas: Int, texto: String, listo: () -> Unit) = hacer {
        val u = yo()
        val previa = q.miResena(l.id, u.id)
        q.guarda(
            Resena(
                previa?.id ?: nuevoId(),
                l.id,
                abierto.value!!.mall.id,
                u.id,
                u.usuario,
                estrellas,
                texto.trim(),
                System.currentTimeMillis(),
            )
        )
        listo()
        avisa(if (previa == null) "Gracias por tu reseña." else "Actualizamos tu reseña.")
        sincroniza()
    }

    fun borrarOpinion(r: Resena) = hacer {
        q.borraResena(r.id)
        z.sincronizador.borrar("resena", r.id)
    }

    fun comentar(l: Local, texto: String, a: String? = null) = hacer {
        val u = yo()
        q.guarda(
            Comentario(
                nuevoId(),
                l.id,
                abierto.value!!.mall.id,
                a,
                u.id,
                u.usuario,
                texto.trim(),
                System.currentTimeMillis(),
            )
        )
        sincroniza()
    }

    fun borrarComentario(c: Comentario) = hacer {
        q.borraComentario(c.id)
        z.sincronizador.borrar("comentario", c.id)
    }

    fun agregarPrecio(l: Local, producto: String, centavos: Long, oficial: Boolean = false) = hacer {
        val u = yo()
        q.guarda(
            Precio(
                nuevoId(),
                l.id,
                abierto.value!!.mall.id,
                producto.trim(),
                centavos,
                u.id,
                u.usuario,
                System.currentTimeMillis(),
                oficial,
            )
        )
        avisa("Precio agregado.")
        sincroniza()
    }

    fun borrarPrecio(p: Precio) = hacer {
        q.borraPrecio(p.id)
        z.sincronizador.borrar("precio", p.id)
    }

    fun corregir(l: Local, piso: Int, p: Punto, listo: () -> Unit) = hacer {
        yo()
        q.guarda(Correccion(l.id, abierto.value!!.mall.id, piso, p.x, p.y, System.currentTimeMillis()))
        listo()
        avisa("Listo: movimos ${l.name} en tu mapa.")
        sincroniza()
    }

    fun demo(on: Boolean) {
        z.ajustes.cambia { it.copy(demo = on) }
        hacer {
            Ejemplos.borrar(q)
            if (on) Ejemplos.cargar(q, z.mapas.mall(prefs.value.mallId ?: "albrook"))
        }
    }

    fun actualizarMapas(listo: (String) -> Unit) = viewModelScope.launch {
        z.ajustes.cambia { it.copy(ultimaRevision = System.currentTimeMillis()) }
        listo(
            when (val r = z.mapas.actualizar()) {
                is Mapas.Resultado.Nuevos -> "Actualizamos ${r.malls.joinToString()}."
                Mapas.Resultado.AlDia -> "Ya tienes los mapas más recientes."
                is Mapas.Resultado.Fallo -> r.motivo
            }
        )
    }

    fun estacionar(p: Punto, piso: Int, nota: String) {
        val m = abierto.value ?: return
        z.ajustes.cambia {
            it.copy(estacionado = Estacionado(m.mall.id, piso, p.x, p.y, nota, System.currentTimeMillis()))
        }
        avisa("Guardamos dónde dejaste el auto.")
    }

    fun olvidarAuto() = z.ajustes.cambia { it.copy(estacionado = null) }

    fun lugarAuto(): Lugar? {
        val a = prefs.value.estacionado ?: return null
        val m = abierto.value ?: return null
        if (a.mallId != m.mall.id || m.mall.pisos.none { it.id == a.piso }) return null
        val p = Punto(a.x, a.y)
        return Lugar("Mi auto", listOf(m.rutas.nodoCercano(p, a.piso)), p, a.piso)
    }

    fun solicitarComercio(l: Local, contacto: String) = hacer {
        val u = yo()
        if (comercios.value.any { it.localId == l.id }) throw ErrorCuenta("Ya administras ${l.name}.")
        q.guarda(
            Comercio(
                nuevoId(),
                u.id,
                l.id,
                abierto.value!!.mall.id,
                l.name,
                contacto.trim(),
                if (z.servidor.activo) "PENDIENTE" else "PRUEBA",
                System.currentTimeMillis(),
            )
        )
        sincroniza()
    }

    fun dejarComercio(c: Comercio) = hacer {
        q.borraComercio(c.id)
        z.sincronizador.borrar("comercio", c.id)
    }

    fun publicar(p: Promo) = hacer {
        q.guarda(p)
        avisa("Promoción publicada.")
        sincroniza()
    }

    fun terminar(p: Promo) = hacer {
        q.guarda(p.copy(activa = false, sinc = false))
        sincroniza()
    }

    fun cierreVisto(c: CierreAnual) = hacer { q.guarda(c.copy(visto = true)) }
}

/** La hora, al empezar a mirar y luego cada minuto. Al volver a la app se empieza a mirar otra vez. */
fun cadaMinuto(reloj: Clock, cada: Long = 60_000): Flow<Long> = flow {
    while (true) {
        emit(reloj.millis())
        delay(cada)
    }
}

fun Servicio.lugar() = Lugar(name, listOf(nodo), Punto(x, y), piso)
