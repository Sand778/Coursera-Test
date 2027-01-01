package com.rutamall.creador.config

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.rutamall.creador.datos.Anotacion
import com.rutamall.creador.datos.TallerBD
import com.rutamall.creador.datos.VersionConfig
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.config.Configuraciones.Companion.PRUEBAS
import com.rutamall.nucleo.config.Configuraciones.Companion.PUBLICO
import com.rutamall.nucleo.config.FuenteConfig
import com.rutamall.nucleo.servidor.ErrorServidor
import com.rutamall.nucleo.servidor.Servidor
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class ErrorConfig(mensaje: String) : Exception(mensaje)

/** Las tres copias de la configuración: la que se edita, la que se prueba y la que ve el público. */
data class Copias(
    val borrador: Configuracion,
    val pruebas: Configuracion,
    val publico: Configuracion,
    /** Alguien pasó una configuración a Pruebas. Antes de eso, Pruebas solo trae todo encendido para mirar. */
    val probada: Boolean,
) {
    fun de(canal: String) = if (canal == PUBLICO || !probada) publico else pruebas
}

/**
 * La configuración en tres pasos: Borrador → Pruebas → Público. El borrador vive en este teléfono. Sin servidor,
 * publicar la deja lista para exportar.
 */
class Ediciones(
    private val bd: TallerBD,
    private val servidor: Servidor,
    private val reloj: Clock,
    private val publicada: FuenteConfig,
    private val quien: () -> String,
) {
    private val q
        get() = bd.q()

    val copias: Flow<Copias> =
        combine(publicada.valor, q.version(PUBLICO), q.version(PRUEBAS), q.version(BORRADOR)) { deLaApp, pu, pr, bo ->
            // lo que trae la app puede ser más nuevo que lo último que se publicó desde este teléfono
            val publico = pu?.config(deLaApp)?.takeIf { it.version >= deLaApp.version } ?: deLaApp
            val pruebas = pr?.config(publico) ?: publico.copy(funciones = publico.funciones.mapValues { true })
            Copias(bo?.config(pruebas) ?: publico, pruebas, publico, pr != null && pr.version > 1)
        }

    val historial = q.versiones()

    /** La que tiene hoy la app pública. */
    fun incluida() = publicada.actual

    private fun VersionConfig.config(base: Configuracion) = leer(this, base)

    /** Null si la guardó una versión de la app que ya no se entiende con esta. */
    fun leer(v: VersionConfig, base: Configuracion): Configuracion? =
        try {
            Configuracion.leer(v.texto, Configuracion.json.encodeToString(base))
        } catch (e: SerializationException) {
            Log.w("Ediciones", "No se puede leer la versión ${v.version}: ${e.message}")
            null
        }

    suspend fun guardaBorrador(c: Configuracion) = bd.withTransaction {
        q.sinBorrador()
        q.guarda(fila(BORRADOR, c, "").copy(id = -1)) // fuera de los números que reparte el servidor
    }

    private fun fila(canal: String, c: Configuracion, nota: String) =
        VersionConfig(
            canal = canal,
            version = c.version,
            texto = Configuracion.json.encodeToString(c),
            nota = nota,
            autor = quien(),
            fecha = reloj.millis(),
        )

    /** Pasa una configuración a Pruebas o al público. Siempre pide decir por qué. */
    suspend fun publica(canal: String, c: Configuracion, nota: String): Int {
        if (nota.trim().length < 3) throw ErrorConfig("Escribe una nota que explique el cambio.")
        c.problema()?.let { throw ErrorConfig(it) }
        if (servidor.activo) {
            val v =
                servidor.llamar(
                    "config_publicar",
                    buildJsonObject {
                        put("p_canal", canal)
                        put("p_datos", Configuracion.json.encodeToJsonElement(Configuracion.serializer(), c))
                        put("p_nota", nota.trim())
                    },
                )
            traer()
            return v.jsonPrimitive.int
        }
        val antes = historial.first()
        val publico = copias.first().publico
        val v = maxOf(antes.maxOfOrNull { it.version } ?: 0, publico.version) + 1
        bd.withTransaction {
            // la que ya traía la app también se guarda: hay que poder volver a ella
            if (canal == PUBLICO && antes.none { it.canal == PUBLICO && it.version == publico.version })
                q.guarda(fila(PUBLICO, publico, "La que traía la app").copy(autor = ""))
            q.guarda(fila(canal, c.copy(version = v), nota.trim()))
            val accion = if (canal == PUBLICO) "Publicó la configuración" else "Pasó la configuración a Pruebas"
            q.anota(
                Anotacion(fecha = reloj.millis(), quien = quien(), accion = accion, detalle = "v$v · ${nota.trim()}")
            )
        }
        return v
    }

    /** Trae lo que publicaron los demás. Devuelve falso si no se pudo. */
    suspend fun traer(): Boolean {
        if (!servidor.conSesion) return false
        return try {
            val l =
                json.decodeFromJsonElement(
                    ListSerializer(Remota.serializer()),
                    servidor.llamar("config_historial", JsonObject(emptyMap())),
                )
            bd.withTransaction {
                q.sinVersiones()
                l.sortedBy { it.id }.filter { it.canal != BORRADOR }.forEach { q.guarda(it.fila()) }
            }
            true
        } catch (_: ErrorServidor) {
            false
        }
    }

    @Serializable
    private data class Remota(
        val id: Long,
        val canal: String,
        val datos: JsonObject,
        val nota: String,
        val autor: String,
        val creado: Long,
    ) {
        fun fila() =
            VersionConfig(
                id,
                canal,
                datos["version"]?.jsonPrimitive?.int ?: 0,
                datos.toString(),
                nota,
                autor,
                creado,
            )
    }

    /** Dos reglas de puntos ya pensadas, para escoger sin hacer cuentas. */
    @Serializable
    data class ReglaLista(
        val nombre: String,
        val detalle: String,
        val puntosPorDolar: Int,
        val puntosPorDolarDescuento: Int,
    )

    companion object {
        const val BORRADOR = "borrador"

        @OptIn(ExperimentalSerializationApi::class)
        private val json = Json {
            ignoreUnknownKeys = true
            namingStrategy = JsonNamingStrategy.SnakeCase
        }

        fun reglas(c: Context): List<ReglaLista> =
            json.decodeFromString(c.assets.open("reglas.json").use { it.readBytes() }.decodeToString())
    }
}
