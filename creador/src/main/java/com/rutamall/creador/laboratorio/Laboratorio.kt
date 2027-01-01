package com.rutamall.creador.laboratorio

import android.content.Context
import com.rutamall.creador.config.Ediciones
import com.rutamall.creador.datos.Ejemplos
import com.rutamall.creador.datos.Repaso
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.datos.Ajustes
import com.rutamall.nucleo.datos.BaseDatos
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Mapas
import com.rutamall.nucleo.datos.Movimiento
import com.rutamall.nucleo.datos.Preferencias
import com.rutamall.nucleo.datos.Usuario
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.datos.descargar
import com.rutamall.nucleo.servidor.Servidor
import java.io.IOException
import java.time.Clock
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow

/** Con los ojos de quién se mira la app pública. */
enum class Papel(val nombre: String, val detalle: String) {
    INVITADO("Invitado", "Alguien que acaba de instalar la app, sin cuenta."),
    CLIENTE("Cliente", "Una persona con cuenta que opina, guarda y registra compras."),
    ALIADO("Comercio aliado", "Un local aprobado: valida códigos y publica ofertas."),
    PENDIENTE("Comercio pendiente", "Un local que pidió administrar su ficha y espera respuesta."),
}

/**
 * La app pública completa, separada de todo lo demás: otra base de datos, otras preferencias y sin servidor. Nada de lo
 * que se hace aquí llega al público.
 */
class Laboratorio(
    c: Context,
    db: BaseDatos,
    real: Clock,
    ediciones: Ediciones,
    inicial: Configuracion,
    repaso: Repaso,
    alcance: CoroutineScope,
) {
    val reloj = RelojSimulado(real)
    val ubicacion = UbicacionSimulada(c, reloj)
    val sinInternet = MutableStateFlow(false)
    val letraGrande = MutableStateFlow(false)
    val config = ConfigPruebas(c, ediciones, inicial, alcance)

    private val aparte = ContextoPruebas(c)
    val piezas =
        Piezas(
            aparte,
            db,
            Servidor(aparte, "", ""),
            reloj,
            modoLocal = true,
            config = config,
            ajustes = Ajustes(aparte),
            mapas = Mapas(c) { if (sinInternet.value) throw IOException("Sin internet, simulado") else descargar(it) },
            ubicacion = ubicacion,
            retoques = repaso::retoques,
        )

    private val q
        get() = piezas.db.q()

    /** Prepara la cuenta de prueba y deja la app pública lista para abrirse con ese papel. */
    suspend fun prepara(p: Papel, mallId: String?, localId: String?) {
        val u = if (p == Papel.INVITADO) null else usuario(if (p == Papel.CLIENTE) CLIENTE else COMERCIO)
        if (p == Papel.ALIADO || p == Papel.PENDIENTE) {
            val m = checkNotNull(mallId)
            val l = piezas.mapas.mall(m).let { it.porId[localId] ?: it.locales.first() }
            comercio(l.id, l.name, m, if (p == Papel.ALIADO) "APROBADO" else "PENDIENTE")
        }
        piezas.ajustes.cambia {
            Preferencias(mallId = if (p == Papel.INVITADO) null else mallId, sesion = u?.id, demo = it.demo)
        }
    }

    private suspend fun usuario(id: String): Usuario {
        val u = Usuario(id, if (id == CLIENTE) "cliente_prueba" else "comercio_prueba", "$id@prueba", creado = 0)
        q.guarda(u)
        return u
    }

    suspend fun comercio(localId: String, nombre: String, mallId: String, estado: String): Comercio {
        val antes = q.todosLosComercios().firstOrNull { it.usuarioId == COMERCIO && it.localId == localId }
        val c =
            antes?.copy(estado = estado)
                ?: Comercio("prueba-$localId", COMERCIO, localId, mallId, nombre, "De prueba", estado, reloj.millis())
        q.guarda(c)
        return c
    }

    /** Le da puntos a la cliente de prueba para poder canjearlos. */
    suspend fun regalaPuntos(n: Long): String {
        usuario(CLIENTE)
        val hoy = LocalDateTime.now(reloj)
        q.guarda(Movimiento("prueba-${hoy.year}-${reloj.millis()}", CLIENTE, n, hoy.toString(), "COMPRA", "Prueba"))
        return CLIENTE
    }

    suspend fun cargaEjemplos(malls: List<String>) {
        malls.forEach { Ejemplos.cargar(q, piezas.mapas.mall(it), reloj.millis()) }
        piezas.ajustes.cambia { it.copy(demo = true) }
    }

    suspend fun borraEjemplos() = piezas.quitarEjemplos()

    /** Empieza de cero: borra lo que se hizo probando. */
    suspend fun limpia() {
        with(q) {
            listOf(CLIENTE, COMERCIO).forEach { u ->
                vaciaMovimientos(u)
                vaciaCupones(u)
                vaciaCanjes(u)
                vaciaFacturas(u)
                vaciaFavoritos(u)
                vaciaComercios(u)
                vaciaResenas(u)
                vaciaComentarios(u)
                vaciaPrecios(u)
                vaciaCierres(u)
                vaciaPromos(u)
                borraUsuario(u)
            }
        }
        borraEjemplos()
        reloj.poner(null)
        ubicacion.punto.value = null
        sinInternet.value = false
        letraGrande.value = false
        piezas.ajustes.cambia { Preferencias() }
    }

    fun ahora(): LocalDateTime = LocalDateTime.ofInstant(reloj.instant(), ZONA_PANAMA)

    companion object {
        const val CLIENTE = "cliente-prueba"
        const val COMERCIO = "comercio-prueba"
    }
}
