package com.rutamall.nucleo.datos

import com.rutamall.nucleo.cuenta.Cuentas
import com.rutamall.nucleo.servidor.Sincronizador
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

/** Lo que las personas escriben sobre los locales. Se guarda en el teléfono y se envía cuando hay servidor. */
class Opiniones(
    private val db: BaseDatos,
    private val cuentas: Cuentas,
    private val sincronizador: Sincronizador,
    private val reloj: Clock,
    private val alcance: CoroutineScope,
) {
    private val q
        get() = db.q()

    private fun enviar() {
        // sigue aunque se cierre la pantalla
        alcance.launch { sincronizador.enviar() }
    }

    /** Devuelve si es la primera reseña de esta persona en el local. */
    suspend fun opinar(l: Local, mallId: String, estrellas: Int, texto: String): Boolean {
        val u = cuentas.yo()
        val previa = q.miResena(l.id, u.id)
        val id = previa?.id ?: nuevoId()
        q.guarda(Resena(id, l.id, mallId, u.id, u.usuario, estrellas, texto.trim(), reloj.millis()))
        enviar()
        return previa == null
    }

    suspend fun borrar(r: Resena) {
        q.borraResena(r.id)
        sincronizador.borrar("resena", r.id)
    }

    /** `oficial` es el nombre del local cuando responde él. */
    suspend fun comentar(
        l: Local,
        mallId: String,
        texto: String,
        respuestaA: String? = null,
        oficial: String? = null,
    ) {
        val u = cuentas.yo()
        q.guarda(
            Comentario(
                nuevoId(),
                l.id,
                mallId,
                respuestaA,
                u.id,
                oficial ?: u.usuario,
                texto.trim(),
                reloj.millis(),
                oficial = oficial != null,
            )
        )
        enviar()
    }

    suspend fun borrar(c: Comentario) {
        q.borraComentario(c.id)
        sincronizador.borrar("comentario", c.id)
    }

    suspend fun precio(localId: String, mallId: String, producto: String, centavos: Long) {
        val u = cuentas.yo()
        q.guarda(Precio(nuevoId(), localId, mallId, producto.trim(), centavos, u.id, u.usuario, reloj.millis()))
        enviar()
    }

    /** Precio que publica la tienda. Con `id` cambia uno que ya estaba. */
    suspend fun precioOficial(c: Comercio, producto: String, centavos: Long, seccion: String, id: String? = null) {
        val u = cuentas.yo()
        val previo = id?.let { db.p().precio(it) }
        q.guarda(
            Precio(
                id ?: nuevoId(),
                c.localId,
                c.mallId,
                producto.trim(),
                centavos,
                u.id,
                c.nombre,
                reloj.millis(),
                oficial = true,
                seccion = seccion.trim(),
                orden = previo?.orden ?: db.p().siguienteOrden(c.localId),
            )
        )
        enviar()
    }

    /** Guarda la lista de la tienda en el orden en que se ve. */
    suspend fun ordenar(l: List<Precio>) {
        q.guardaPrecios(l.mapIndexedNotNull { i, p -> if (p.orden == i) null else p.copy(orden = i, sinc = false) })
        enviar()
    }

    suspend fun borrar(p: Precio) {
        q.borraPrecio(p.id)
        sincronizador.borrar("precio", p.id)
    }

    /** No pide cuenta: mueve el local en este teléfono. Se propone a los demás cuando la persona tiene sesión. */
    suspend fun corregir(l: Local, mallId: String, piso: Int, p: Punto) {
        q.guarda(Correccion(l.id, mallId, piso, p.x, p.y, reloj.millis()))
        enviar()
    }
}

/** Favoritos de quien usa el teléfono, tenga cuenta o no. */
class Favoritos(private val db: BaseDatos, private val cuentas: Cuentas, private val reloj: Clock) {
    @OptIn(ExperimentalCoroutinesApi::class)
    val lista: Flow<List<Favorito>> = cuentas.persona.flatMapLatest { db.q().favoritos(it) }

    suspend fun cambia(localId: String, mallId: String, guardar: Boolean) {
        val f = Favorito(cuentas.personaYa, localId, mallId, reloj.millis())
        if (guardar) db.q().guarda(f) else db.q().borra(f)
    }
}
