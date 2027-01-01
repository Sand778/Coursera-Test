package com.rutamall.nucleo.config

import android.content.Context
import android.util.Log
import com.rutamall.nucleo.BuildConfig
import com.rutamall.nucleo.datos.descargar
import com.rutamall.nucleo.datos.escribeEntero
import com.rutamall.nucleo.servidor.ErrorServidor
import com.rutamall.nucleo.servidor.Servidor
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** De dónde sale la configuración que usan las pantallas. */
interface FuenteConfig {
    val valor: StateFlow<Configuracion>
    val actual
        get() = valor.value

    /** Busca una configuración nueva. Devuelve falso si siguió la que había. */
    suspend fun actualizar(): Boolean
}

/**
 * Configuración vigente. Se busca en el servidor, si hay; luego en el archivo público; y si nada sirve queda la última
 * que funcionó, o la copia incluida en el APK.
 */
class Configuraciones(
    c: Context,
    private val servidor: Servidor,
    private val canal: String = PUBLICO,
    private val base: String = BuildConfig.DATOS_URL,
    private val pedir: (String) -> ByteArray = ::descargar,
) : FuenteConfig {
    private val delApk = c.assets.open("datos/config.json").use { it.readBytes() }.decodeToString()
    private val deServidor = File(c.filesDir, "datos/config-servidor-$canal.json")
    private val deArchivo = File(c.filesDir, "datos/config.json")
    private val _v = MutableStateFlow(guardada())
    override val valor: StateFlow<Configuracion> = _v

    private fun guardada(): Configuracion {
        val apk = Configuracion.leer(delApk, delApk)
        if (servidor.activo)
            lee(deServidor)?.let {
                return it
            }
        // un APK más nuevo trae una configuración más nueva que la que se había descargado
        return lee(deArchivo)?.takeIf { it.version >= apk.version } ?: apk
    }

    private fun lee(f: File): Configuracion? =
        if (!f.exists()) null
        else
            try {
                Configuracion.leer(f.readText(), delApk)
            } catch (e: SerializationException) {
                Log.w(ETIQUETA, "Se ignora ${f.name}: ${e.message}")
                null
            }

    override suspend fun actualizar(): Boolean =
        withContext(Dispatchers.IO) {
            if (servidor.activo) {
                val nueva =
                    intenta("servidor") {
                        val canalPedido = buildJsonObject { put("p_canal", canal) }
                        (if (canal == PUBLICO) servidor.publica("config_publica", canalPedido)
                            else servidor.llamar("config_publica", canalPedido))
                            .toString()
                    }
                if (nueva != null) return@withContext usa(nueva, deServidor)
                // con una buena del servidor no se retrocede al archivo, que puede ser más viejo
                if (deServidor.exists()) return@withContext false
            }
            if (canal != PUBLICO) return@withContext false
            intenta("archivo") { pedir(base + "config.json").decodeToString() }?.let { usa(it, deArchivo) } ?: false
        }

    private suspend fun intenta(origen: String, b: suspend () -> String): Pair<String, Configuracion>? =
        try {
            val t = b()
            t to Configuracion.leer(t, delApk)
        } catch (e: SerializationException) {
            Log.w(ETIQUETA, "La configuración del $origen no es válida: ${e.message}")
            null
        } catch (e: ErrorServidor) {
            Log.i(ETIQUETA, "Sin configuración del servidor: ${e.message}")
            null
        } catch (e: IOException) {
            Log.i(ETIQUETA, "Sin configuración del $origen: ${e.message}")
            null
        }

    private fun usa(n: Pair<String, Configuracion>, f: File): Boolean {
        val (texto, c) = n
        if (f == deArchivo && c.version < _v.value.version) return false
        f.escribeEntero(texto.toByteArray())
        val cambia = c != _v.value
        _v.value = c
        return cambia
    }

    companion object {
        const val PUBLICO = "publico"
        const val PRUEBAS = "pruebas"
        private const val ETIQUETA = "Configuracion"
    }
}
