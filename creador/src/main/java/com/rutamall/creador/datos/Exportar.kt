package com.rutamall.creador.datos

import com.rutamall.nucleo.config.Configuracion
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** El contenido de `tools/fuentes/correcciones.json`: por mall, lo que los dueños verificaron. */
@Serializable
data class Correcciones(
    val locales: Map<String, List<CambioLocal>> = emptyMap(),
    val servicios: Map<String, List<CambioServicio>> = emptyMap(),
) {
    val vacio
        get() = locales.values.all { it.isEmpty() } && servicios.values.all { it.isEmpty() }

    /** Junta lo ya publicado con lo de este teléfono. Si los dos tocaron lo mismo, queda lo de este teléfono. */
    fun mas(mias: Correcciones) =
        Correcciones(
            une(locales, mias.locales, { it.id }) { a, b -> b.sobre(a) },
            une(servicios, mias.servicios, { it.id }) { _, b -> b },
        )

    private fun <T> une(
        a: Map<String, List<T>>,
        b: Map<String, List<T>>,
        id: (T) -> String,
        junta: (T, T) -> T,
    ): Map<String, List<T>> =
        (a.keys + b.keys).sorted().associateWith { m ->
            val r = a[m].orEmpty().associateByTo(sortedMapOf(), id)
            b[m].orEmpty().forEach { n -> r[id(n)] = r[id(n)]?.let { junta(it, n) } ?: n }
            r.values.toList()
        }

    fun texto() = json.encodeToString(this)

    companion object {
        @OptIn(ExperimentalSerializationApi::class)
        private val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            prettyPrint = true
            prettyPrintIndent = " "
        }

        fun leer(t: String): Correcciones = json.decodeFromString(t)

        fun de(l: List<CambioLocal>, s: List<CambioServicio>) =
            Correcciones(
                l.groupBy({ it.mallId }) { it.copy(mallId = "", fecha = 0, sinc = false) },
                s.groupBy({ it.mallId }) { it.copy(mallId = "", fecha = 0) },
            )
    }
}

/** Lo que este cambio no toca se queda como estaba en el anterior. */
fun CambioLocal.sobre(a: CambioLocal) =
    copy(
        piso = piso ?: a.piso,
        x = x ?: a.x,
        y = y ?: a.y,
        verificado = verificado ?: a.verificado,
        nombre = nombre ?: a.nombre,
        cat = cat ?: a.cat,
        unidad = unidad ?: a.unidad,
        telefono = telefono ?: a.telefono,
        web = web ?: a.web,
        horario = horario ?: a.horario,
        nuevo = nuevo || a.nuevo,
    )

/** Un ZIP con las mismas carpetas del repositorio: se descomprime encima y se sube. */
fun paquete(config: Configuracion?, c: Correcciones): ByteArray {
    val s = ByteArrayOutputStream()
    ZipOutputStream(s).use { z ->
        fun pon(nombre: String, texto: String) {
            z.putNextEntry(ZipEntry(nombre))
            z.write((texto + "\n").toByteArray())
            z.closeEntry()
        }
        if (config != null) pon("data/v1/config.json", Configuracion.json.encodeToString(config))
        if (!c.vacio) pon("tools/fuentes/correcciones.json", c.texto())
    }
    return s.toByteArray()
}
