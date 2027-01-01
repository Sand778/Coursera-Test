package com.rutamall.creador.datos

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.rutamall.creador.config.Diferencia
import com.rutamall.creador.config.Ediciones
import com.rutamall.creador.config.diferencias
import com.rutamall.nucleo.BuildConfig
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.config.Configuraciones
import com.rutamall.nucleo.datos.escribeEntero
import java.io.File
import java.io.IOException
import java.net.URI
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

/** Lo que saldrá en el archivo para publicar. */
data class Resumen(
    val config: Configuracion?,
    val diferencias: List<Diferencia>,
    val mias: Correcciones,
    val todas: Correcciones,
    /** Falso si no se pudo mirar qué hay publicado hoy: se usó la última copia conocida. */
    val alDia: Boolean,
)

/** Prepara el archivo con los cambios, listo para subir al repositorio. */
class Salida(
    private val c: Context,
    private val bd: TallerBD,
    private val repaso: Repaso,
    private val ediciones: Ediciones,
    private val reloj: Clock,
    private val pedir: (String) -> ByteArray,
) {
    private val p = c.getSharedPreferences("creador", Context.MODE_PRIVATE)
    private val copia = File(c.filesDir, "correcciones.json")
    private val exportado = MutableStateFlow(p.getLong("exportado", 0))

    /** ¿Hay cambios de mapa que todavía no salieron de este teléfono? */
    val pendiente: Flow<Boolean> = combine(bd.q().ultimoCambio(), exportado) { u, e -> (u ?: 0) > e }

    suspend fun resumen(): Resumen {
        val mias = repaso.exportables()
        val (publicadas, alDia) = publicadas()
        val k = ediciones.copias.first()
        val nueva = bd.q().version(Configuraciones.PUBLICO).first()?.let { k.publico }
        val deLaApp = ediciones.incluida()
        return Resumen(
            nueva?.takeIf { it != deLaApp },
            if (nueva == null) emptyList() else diferencias(deLaApp, nueva),
            mias,
            publicadas.mas(mias),
            alDia,
        )
    }

    /** Las correcciones que ya están en el repositorio: así no se pierde lo que publicó otra persona. */
    private suspend fun publicadas(): Pair<Correcciones, Boolean> =
        withContext(Dispatchers.IO) {
            val dir = URI(BuildConfig.DATOS_URL).resolve("../../tools/fuentes/correcciones.json").toString()
            try {
                val t = pedir(dir).decodeToString()
                val k = Correcciones.leer(t)
                copia.escribeEntero(t.toByteArray())
                k to true
            } catch (e: IOException) {
                Log.i("Salida", "Sin las correcciones publicadas: ${e.message}")
                ultimaCopia() to false
            } catch (e: SerializationException) {
                Log.w("Salida", "Las correcciones publicadas no se entienden", e)
                ultimaCopia() to false
            }
        }

    private fun ultimaCopia() =
        Correcciones.leer(
            if (copia.exists()) copia.readText()
            else c.assets.open("correcciones.json").use { it.readBytes() }.decodeToString()
        )

    suspend fun archivo(r: Resumen): ByteArray = withContext(Dispatchers.Default) { paquete(r.config, r.todas) }

    fun yaSalio() {
        exportado.value = reloj.millis()
        p.edit { putLong("exportado", exportado.value) }
    }
}
