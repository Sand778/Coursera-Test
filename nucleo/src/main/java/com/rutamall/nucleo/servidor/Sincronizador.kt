package com.rutamall.nucleo.servidor

import android.util.Log
import androidx.compose.ui.semantics.getOrNull
import androidx.room.withTransaction
import com.rutamall.nucleo.cuenta.Cuentas
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.datos.Ajustes
import com.rutamall.nucleo.datos.BaseDatos
import com.rutamall.nucleo.datos.Boleto
import com.rutamall.nucleo.datos.Campana
import com.rutamall.nucleo.datos.Comentario
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Correccion
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.EventoDia
import com.rutamall.nucleo.datos.Factura
import com.rutamall.nucleo.datos.Favorito
import com.rutamall.nucleo.datos.Precio
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.Resena
import com.rutamall.nucleo.datos.ZONA_PANAMA
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put

/** Envía lo que la persona escribió sin conexión y trae lo que escribieron los demás. No hace nada sin servidor. */
class Sincronizador(
    private val db: BaseDatos,
    private val s: Servidor,
    private val cuentas: Cuentas,
    private val ajustes: Ajustes,
    private val reloj: Clock,
) {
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
            if (ajustes.valor.value.avisos)
                s.subir("favorito", Favorito.serializer(), q.favoritos(u).first().filter { it.usuarioId == u })
            true
        } catch (e: ErrorServidor) {
            anota(e)
            false
        }
    }

    /** La persona ya no quiere avisos: el servidor olvida sus favoritos. */
    suspend fun olvidarFavoritos() {
        val u = cuentas.id ?: return
        if (s.conSesion) runCatching { s.borrarDonde("favorito", "usuario_id=eq.$u") }.onFailure(::anota)
    }

    /** Manda los totales de los días que ya terminaron. No va la cuenta: se envían como visitante. */
    suspend fun enviarTotales(): Boolean {
        if (!s.activo || ajustes.valor.value.medir != true) return false
        val hoy = LocalDate.ofInstant(reloj.instant(), ZONA_PANAMA).toString()
        return try {
            while (true) {
                val l = db.p().eventosHasta(hoy).ifEmpty { break }
                s.publica(
                    "sumar_eventos",
                    buildJsonObject {
                        put("p_eventos", s.json.encodeToJsonElement(ListSerializer(EventoDia.serializer()), l))
                    },
                )
                db.p().borra(l)
            }
            true
        } catch (e: ErrorServidor) {
            anota(e)
            false
        }
    }

    /** Anuncios, avisos y campañas vigentes. Reemplaza la copia para que también se note lo que se quitó. */
    private suspend fun traerVitrina(mallId: String) {
        val hoy = LocalDate.ofInstant(reloj.instant(), ZONA_PANAMA)
        val e = s.bajar("espacio", Espacio.serializer(), "mall_id=eq.$mallId&limit=500")
        // los avisos de favoritos pueden ser de un local de otro mall
        val p = s.bajar("publicacion", Publicacion.serializer(), "or=(mall_id.eq.$mallId,tipo.eq.FAVORITOS)&limit=500")
        val c = s.bajar("campana", Campana.serializer(), "mall_id=eq.$mallId&limit=50")
        val b = cuentas.id?.takeIf { s.conSesion }?.let { s.bajar("boleto", Boleto.serializer(), "usuario_id=eq.$it") }
        db.withTransaction {
            with(db.p()) {
                sinEspacios(mallId)
                guardaEspacios(e)
                sinPublicaciones(mallId, hoy.toString())
                guardaPublicaciones(p)
                sinCampanas(mallId)
                guardaCampanas(c)
                b?.let {
                    vaciaBoletos(cuentas.personaYa)
                    guardaBoletos(it)
                }
            }
        }
    }

    private fun anota(e: Throwable) {
        Log.i("Sincronizador", "No se pudo", e)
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
            traerVitrina(mallId)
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
            anota(e)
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
        } catch (e: ErrorServidor) {
            anota(e)
        }
    }

    /** Foto de una factura: del teléfono si está, o del servidor. */
    suspend fun foto(f: Factura): ByteArray? =
        f.foto?.let { java.io.File(it) }?.takeIf { it.exists() }?.readBytes()
            ?: if (s.conSesion) runCatching { s.bajarFoto("${f.usuarioId}/${f.id}.jpg") }.getOrNull() else null

    suspend fun borrar(tabla: String, id: String) {
        if (s.conSesion) runCatching { s.borrar(tabla, id) }
    }
}
