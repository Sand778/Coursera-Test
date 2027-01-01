package com.rutamall.nucleo.datos

import android.content.Context
import com.rutamall.nucleo.BuildConfig
import com.rutamall.nucleo.R
import com.rutamall.nucleo.textos.txt
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Mapas de los malls. Vienen dentro del APK (funciona sin internet) y se renuevan gratis desde el repositorio público,
 * que a su vez se regenera cada semana con los directorios de los malls y OpenStreetMap.
 */
class Mapas(
    private val c: Context,
    private val base: String = BuildConfig.DATOS_URL,
    private val pedir: (String) -> ByteArray = ::descargar,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val carpeta = File(c.filesDir, "datos")
    private val cache = HashMap<String, Mall>()
    private val candado = Mutex()
    private val _m = MutableStateFlow(manifiestoLocal())
    val manifiesto: StateFlow<Manifiesto> = _m

    private fun delApk(n: String) = c.assets.open("datos/$n").use { it.readBytes() }

    private fun manifiestoLocal(): Manifiesto {
        val apk: Manifiesto = json.decodeFromString(delApk("manifest.json").decodeToString())
        val bajado = runCatching {
            json.decodeFromString<Manifiesto>(File(carpeta, "manifest.json").readText())
        }
            .getOrNull()
        // si el APK trae datos más nuevos que los descargados, mandan los del APK
        return if (
            bajado != null &&
                bajado.schema == apk.schema &&
                bajado.generated >= apk.generated &&
                bajado.malls.all {
                    File(carpeta, it.file).exists() || apk.malls.any { a -> a.id == it.id && a.sha256 == it.sha256 }
                }
        )
            bajado
        else apk
    }

    suspend fun mall(id: String): Mall = candado.withLock {
        cache[id]
            ?: withContext(Dispatchers.IO) {
                    val r = _m.value.malls.first { it.id == id }
                    val f = File(carpeta, r.file)
                    val bajado = if (f.exists()) f.readBytes().takeIf { sha(it) == r.sha256 } else null
                    json.decodeFromString<Mall>((bajado ?: delApk(r.file)).decodeToString())
                }
                .also { cache[id] = it }
    }

    sealed interface Resultado {
        data class Nuevos(val malls: List<String>) : Resultado

        data object AlDia : Resultado

        data class Fallo(val motivo: String) : Resultado
    }

    suspend fun actualizar(): Resultado =
        withContext(Dispatchers.IO) {
            try {
                val crudo = pedir(base + "manifest.json")
                val nuevo: Manifiesto = json.decodeFromString(crudo.decodeToString())
                val actual = _m.value
                if (nuevo.schema != actual.schema)
                    return@withContext Resultado.Fallo(txt(R.string.mapas_hay_mapas_nuevos_que_necesitan))
                val cambian = nuevo.malls.filter { n -> actual.malls.none { it.id == n.id && it.sha256 == n.sha256 } }
                if (cambian.isEmpty() || nuevo.generated < actual.generated) return@withContext Resultado.AlDia
                carpeta.mkdirs()
                val listos = cambian.map { m ->
                    val b = pedir(base + m.file)
                    if (sha(b) != m.sha256) throw MapaDanado(txt(R.string.mapas_el_mapa_de_llego_incompleto, m.name))
                    val d = json.decodeFromString<Mall>(b.decodeToString())
                    if (d.locales.isEmpty() || d.id != m.id)
                        throw MapaDanado(txt(R.string.mapas_el_mapa_de_no_es, m.name))
                    m to b
                }
                candado.withLock {
                    listos.forEach { (m, b) ->
                        File(carpeta, m.file).escribeEntero(b)
                        cache.remove(m.id)
                    }
                    File(carpeta, "manifest.json").escribeEntero(crudo)
                    _m.value = nuevo
                }
                Resultado.Nuevos(cambian.map { it.name })
            } catch (e: java.io.FileNotFoundException) {
                Resultado.Fallo(txt(R.string.mapas_todavia_no_hay_mapas_publicados))
            } catch (e: MapaDanado) {
                Resultado.Fallo(e.message.orEmpty())
            } catch (e: IOException) {
                Resultado.Fallo(txt(R.string.mapas_no_hay_conexion_sigues_con))
            } catch (e: kotlinx.serialization.SerializationException) {
                Resultado.Fallo(txt(R.string.mapas_los_datos_publicados_tienen_un))
            }
        }

    private fun sha(b: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
}

/** Escribe aparte y luego cambia el nombre: si el teléfono se apaga a mitad, queda el archivo anterior completo. */
fun File.escribeEntero(b: ByteArray) {
    parentFile?.mkdirs()
    val t = File("$path.tmp")
    t.writeBytes(b)
    if (!t.renameTo(this)) {
        delete()
        t.renameTo(this)
    }
}

fun descargar(url: String): ByteArray {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 12_000
    c.readTimeout = 20_000
    c.setRequestProperty("User-Agent", "app-android")
    try {
        if (c.responseCode == 404) throw java.io.FileNotFoundException(url)
        if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
        return c.inputStream.use { it.readBytes() }
    } finally {
        c.disconnect()
    }
}

/** Aplica las posiciones que la gente corrigió en sitio. */
fun Mall.conCorrecciones(l: List<Correccion>): Mall {
    if (l.isEmpty()) return this
    val m = l.associateBy { it.localId }
    return copy(
        locales =
            locales.map { s ->
                val k = m[s.id]?.takeIf { co -> pisos.any { it.id == co.piso } } ?: return@map s
                val nodo =
                    nodos.indices
                        .filter { nodos[it][0].toInt() == k.piso }
                        .minBy { hypot(nodos[it][1] - k.x, nodos[it][2] - k.y) }
                val dx = (k.x - s.x).toFloat()
                val dy = (k.y - s.y).toFloat()
                val poly = if (k.piso == s.piso && hypot(dx, dy) < 3) s.poly else cuadro(k.x, k.y)
                val (la, lo) = aGps(Punto(k.x, k.y))
                s.copy(
                    piso = k.piso,
                    x = k.x,
                    y = k.y,
                    lat = la,
                    lon = lo,
                    nodo = nodo,
                    poly = poly,
                    conf = 4,
                    alt = emptyList(),
                )
            }
    )
}

private fun cuadro(x: Double, y: Double, r: Double = 3.0) =
    listOf(x - r, y - r, x + r, y - r, x + r, y + r, x - r, y + r).map { it.toFloat() }

private class MapaDanado(m: String) : IOException(m)
