package com.rutamall.app.servidor

import com.rutamall.app.cuenta.Cuentas
import com.rutamall.app.datos.*
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/** Envía lo que la persona escribió sin conexión y trae lo que escribieron los demás. No hace nada sin servidor. */
class Sincronizador(private val db: BaseDatos, private val s: Servidor, private val cuentas: Cuentas) {
    private val q get() = db.q()

    suspend fun enviar(): Boolean {
        if (!s.conSesion) return false
        val u = cuentas.id ?: return false
        return try {
            q.envioComercios(u).let { l -> s.subir("comercio", Comercio.serializer(), l); l.forEach { q.guarda(it.copy(sinc = true)) } }
            q.envioResenas(u).let { l -> s.subir("resena", Resena.serializer(), l); l.forEach { q.guarda(it.copy(sinc = true)) } }
            q.envioComentarios(u).let { l -> s.subir("comentario", Comentario.serializer(), l); l.forEach { q.guarda(it.copy(sinc = true)) } }
            q.envioPrecios(u).let { l -> s.subir("precio", Precio.serializer(), l); l.forEach { q.guarda(it.copy(sinc = true)) } }
            q.envioPromos(u).let { l -> s.subir("promo", Promo.serializer(), l); l.forEach { q.guarda(it.copy(sinc = true)) } }
            q.envioCorrecciones().forEach { c -> s.llamar("proponer_posicion", buildJsonObject { put("p_local", js(c.localId)); put("p_mall", js(c.mallId)); put("p_piso", js(c.piso)); put("p_x", js(c.x)); put("p_y", js(c.y)) }); q.guarda(c.copy(sinc = true)) }
            true
        } catch (e: ErrorServidor) { false }
    }
    private fun js(v: Any) = when (v) { is Number -> JsonPrimitive(v); else -> JsonPrimitive(v.toString()) }

    suspend fun traer(mallId: String): Boolean {
        if (!s.activo) return false
        return try {
            val f = "mall_id=eq.$mallId&order=fecha.desc&limit=1000"
            q.guardaResenas(s.bajar("resena", Resena.serializer(), f).map { it.copy(sinc = true) }); q.guardaComentarios(s.bajar("comentario", Comentario.serializer(), f).map { it.copy(sinc = true) })
            q.guardaPrecios(s.bajar("precio", Precio.serializer(), f).map { it.copy(sinc = true) }); q.guardaPromos(s.bajar("promo", Promo.serializer(), "mall_id=eq.$mallId&hasta=gte.${System.currentTimeMillis()}&limit=500").map { it.copy(sinc = true) })
            cuentas.id?.takeIf { s.conSesion }?.let { u -> s.bajar("comercio", Comercio.serializer(), "usuario_id=eq.$u").forEach { q.guarda(it.copy(sinc = true)) } }
            true
        } catch (e: ErrorServidor) { false }
    }
    suspend fun borrar(tabla: String, id: String) { if (s.conSesion) runCatching { s.borrar(tabla, id) } }
}
