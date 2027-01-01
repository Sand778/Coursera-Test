package com.rutamall.nucleo.servidor

import androidx.room.withTransaction
import com.rutamall.nucleo.cuenta.Cuentas
import com.rutamall.nucleo.datos.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/** Envía lo que la persona escribió sin conexión y trae lo que escribieron los demás. No hace nada sin servidor. */
class Sincronizador(private val db: BaseDatos, private val s: Servidor, private val cuentas: Cuentas) {
    private val q
        get() = db.q()

    suspend fun enviar(): Boolean {
        if (!s.conSesion) return false
        val u = cuentas.id ?: return false
        return try {
            q.envioComercios(u).let { l ->
                s.subir("comercio", Comercio.serializer(), l)
                l.forEach { q.guarda(it.copy(sinc = true)) }
            }
            q.envioResenas(u).let { l ->
                s.subir("resena", Resena.serializer(), l)
                l.forEach { q.guarda(it.copy(sinc = true)) }
            }
            q.envioComentarios(u).let { l ->
                s.subir("comentario", Comentario.serializer(), l)
                l.forEach { q.guarda(it.copy(sinc = true)) }
            }
            q.envioPrecios(u).let { l ->
                s.subir("precio", Precio.serializer(), l)
                l.forEach { q.guarda(it.copy(sinc = true)) }
            }
            q.envioPromos(u).let { l ->
                s.subir("promo", Promo.serializer(), l)
                l.forEach { q.guarda(it.copy(sinc = true)) }
            }
            q.envioCorrecciones().forEach { c ->
                s.llamar(
                    "proponer_posicion",
                    buildJsonObject {
                        put("p_local", js(c.localId))
                        put("p_mall", js(c.mallId))
                        put("p_piso", js(c.piso))
                        put("p_x", js(c.x))
                        put("p_y", js(c.y))
                    },
                )
                q.guarda(c.copy(sinc = true))
            }
            true
        } catch (e: ErrorServidor) {
            false
        }
    }

    private fun js(v: Any) =
        when (v) {
            is Number -> JsonPrimitive(v)
            else -> JsonPrimitive(v.toString())
        }

    suspend fun traer(mallId: String): Boolean {
        if (!s.activo) return false
        return try {
            val f = "mall_id=eq.$mallId&order=fecha.desc&limit=1000"
            val r = s.bajar("resena", Resena.serializer(), f).map { it.copy(sinc = true) }
            val c = s.bajar("comentario", Comentario.serializer(), f).map { it.copy(sinc = true) }
            val p = s.bajar("precio", Precio.serializer(), f).map { it.copy(sinc = true) }
            val o =
                s.bajar(
                        "promo",
                        Promo.serializer(),
                        "mall_id=eq.$mallId&hasta=gte.${System.currentTimeMillis()}&limit=500",
                    )
                    .map { it.copy(sinc = true) }
            db.withTransaction {
                q.sinCopiaR(mallId)
                q.guardaResenas(r)
                q.sinCopiaC(mallId)
                q.guardaComentarios(c)
                q.sinCopiaP(mallId)
                q.guardaPrecios(p)
                q.sinCopiaO(mallId)
                q.guardaPromos(o)
            }
            val mias = q.misCorrecciones(mallId)
            s.json
                .decodeFromJsonElement(
                    ListSerializer(Posicion.serializer()),
                    s.publica("posiciones_confirmadas", buildJsonObject { put("p_mall", js(mallId)) }),
                )
                .filter { it.localId !in mias }
                .forEach {
                    q.guarda(Correccion(it.localId, mallId, it.piso, it.x, it.y, System.currentTimeMillis(), true))
                }
            cuentas.id
                ?.takeIf { s.conSesion }
                ?.let { u ->
                    val l = s.bajar("comercio", Comercio.serializer(), "usuario_id=eq.$u")
                    db.withTransaction {
                        q.sinCopiaComercios(u)
                        l.forEach { q.guarda(it.copy(sinc = true)) }
                    }
                }
            true
        } catch (e: ErrorServidor) {
            false
        }
    }

    @Serializable private data class Posicion(val localId: String, val piso: Int, val x: Double, val y: Double)

    @Serializable
    private data class Dudosa(
        val id: String,
        val usuarioId: String,
        val localId: String,
        val mallId: String,
        val comercio: String,
        val centavos: Long,
        val fecha: String,
        val numero: String? = null,
        val huella: String,
        val estado: String,
        val motivo: String = "",
        val creado: Long,
        val puntos: Long = 0,
    )

    /** Facturas de clientes que un comercio aprobado debe revisar. */
    suspend fun traerDudosas(localId: String) {
        val u = cuentas.id ?: return
        if (!s.conSesion) return
        try {
            val l =
                s.bajar(
                    "factura",
                    Dudosa.serializer(),
                    "local_id=eq.$localId&estado=eq.REVISION&usuario_id=neq.$u&order=creado&limit=100",
                )
            db.withTransaction {
                q.vaciaAjenas(localId, u)
                l.forEach {
                    q.guarda(
                        Factura(
                            it.id,
                            it.usuarioId,
                            it.localId,
                            it.mallId,
                            it.comercio,
                            it.centavos,
                            it.fecha,
                            it.numero,
                            it.huella,
                            null,
                            it.estado,
                            it.motivo,
                            it.creado,
                            true,
                            it.puntos,
                        )
                    )
                }
            }
        } catch (_: ErrorServidor) {}
    }

    /** Foto de una factura: del teléfono si está, o del servidor. */
    suspend fun foto(f: Factura): ByteArray? =
        f.foto?.let { java.io.File(it) }?.takeIf { it.exists() }?.readBytes()
            ?: if (s.conSesion) runCatching { s.bajarFoto("${f.usuarioId}/${f.id}.jpg") }.getOrNull() else null

    suspend fun borrar(tabla: String, id: String) {
        if (s.conSesion) runCatching { s.borrar(tabla, id) }
    }
}
