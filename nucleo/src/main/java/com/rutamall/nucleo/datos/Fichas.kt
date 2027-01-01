package com.rutamall.nucleo.datos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Log
import android.util.LruCache
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.exifinterface.media.ExifInterface
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.cuenta.Cuentas
import com.rutamall.nucleo.cuenta.ErrorCuenta
import com.rutamall.nucleo.servidor.ErrorServidor
import com.rutamall.nucleo.servidor.Servidor
import com.rutamall.nucleo.textos.txt
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Deja la foto lista para compartir: derecha, de 1600 px como mucho y sin los datos ocultos de la cámara. Al volver a
 * comprimirla se pierden la ubicación, la fecha y el modelo del teléfono.
 */
fun fotoLigera(bytes: ByteArray, lado: Int = 1600): ByteArray {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
    if (o.outWidth <= 0) throw IOException("imagen")
    o.inJustDecodeBounds = false
    o.inSampleSize = 1
    while (maxOf(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= lado) o.inSampleSize *= 2
    val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o) ?: throw IOException("imagen")
    val giro = ExifInterface(bytes.inputStream()).rotationDegrees
    val escala = minOf(1f, lado.toFloat() / maxOf(b.width, b.height))
    val m = Matrix()
    m.postScale(escala, escala)
    m.postRotate(giro.toFloat())
    val lista = if (giro == 0 && escala == 1f) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    return ByteArrayOutputStream().also { lista.compress(Bitmap.CompressFormat.JPEG, 82, it) }.toByteArray()
}

/** Fotos de locales y anuncios. Las baja una vez y las guarda en el teléfono. */
class Imagenes(c: Context, private val servidor: Servidor) {
    private val carpeta = File(c.filesDir, "locales")
    private val cache = LruCache<String, ImageBitmap>(24)

    fun archivo(ruta: String) = File(carpeta, ruta)

    suspend fun leer(ruta: String): ImageBitmap? {
        cache[ruta]?.let {
            return it
        }
        return withContext(Dispatchers.IO) {
            val f = archivo(ruta)
            if (!f.exists() && servidor.activo)
                try {
                    f.escribeEntero(servidor.bajarFoto(ruta, Servidor.LOCALES_FOTOS))
                } catch (e: ErrorServidor) {
                    Log.i("Imagenes", "Sin la foto $ruta", e)
                }
            if (!f.exists()) return@withContext null
            BitmapFactory.decodeFile(f.path)?.asImageBitmap()?.also { cache.put(ruta, it) }
        }
    }

    suspend fun guardar(ruta: String, jpg: ByteArray) =
        withContext(Dispatchers.IO) {
            archivo(ruta).escribeEntero(jpg)
            cache.remove(ruta)
        }

    suspend fun borrar(ruta: String) =
        withContext(Dispatchers.IO) {
            archivo(ruta).delete()
            cache.remove(ruta)
        }

    companion object {
        fun deFoto(f: FotoLocal) = "${f.localId}/${f.id}.jpg"

        fun deAnuncio(id: String) = "anuncios/$id.jpg"
    }
}

/** Lo que cada local cuenta de sí mismo. Nada se muestra hasta que el equipo lo aprueba. */
class Fichas(
    private val db: BaseDatos,
    private val servidor: Servidor,
    private val cuentas: Cuentas,
    val imagenes: Imagenes,
    private val reloj: Clock,
    private val alcance: CoroutineScope,
    private val limites: () -> Configuracion.Limites,
) {
    private val p
        get() = db.p()

    suspend fun enviar(c: Comercio, descripcion: String, whatsapp: String, instagram: String) {
        cuentas.yo()
        val numero = whatsapp.filter { it.isDigit() }.let { if (it.length == 8) "507$it" else it }
        val usuario = instagram.trim().substringAfterLast("instagram.com/").trim('/', '@', ' ').substringBefore('?')
        if (numero.isNotEmpty() && numero.length !in 7..15) throw ErrorCuenta(txt(R.string.ficha_whatsapp_no_valido))
        if (usuario.isNotEmpty() && !usuario.matches(Regex("[A-Za-z0-9_.]{1,30}")))
            throw ErrorCuenta(txt(R.string.ficha_instagram_no_valido))
        val f =
            FichaLocal(
                c.localId,
                c.mallId,
                descripcion.trim().take(400),
                numero,
                usuario,
                Revision.REVISION,
                reloj.millis(),
            )
        if (servidor.conSesion)
            servidor.llamar(
                "ficha_enviar",
                buildJsonObject {
                    put("p_local", f.localId)
                    put("p_mall", f.mallId)
                    put("p_descripcion", f.descripcion)
                    put("p_whatsapp", f.whatsapp)
                    put("p_instagram", f.instagram)
                },
            )
        p.borraFicha(f.localId, Revision.RECHAZADA)
        p.guarda(f)
    }

    suspend fun foto(c: Comercio, bytes: ByteArray, logo: Boolean) {
        cuentas.yo()
        val fotos = p.fotos(c.localId).first().filter { !it.demo && it.estado != Revision.RECHAZADA }
        val tope = limites().fotosPorLocal
        if (!logo && fotos.count { !it.logo } >= tope) throw ErrorCuenta(txt(R.string.ficha_ya_tienes_fotos, tope))
        val jpg = withContext(Dispatchers.Default) { fotoLigera(bytes, if (logo) 512 else 1600) }
        val f =
            FotoLocal(
                nuevoId(),
                c.localId,
                c.mallId,
                logo,
                fotos.size,
                Revision.REVISION,
                reloj.millis(),
            )
        val ruta = Imagenes.deFoto(f)
        if (servidor.conSesion) {
            servidor.llamar(
                "foto_enviar",
                buildJsonObject {
                    put("p_id", f.id)
                    put("p_local", f.localId)
                    put("p_mall", f.mallId)
                    put("p_logo", logo)
                },
            )
            servidor.subirFoto(ruta, jpg, Servidor.LOCALES_FOTOS)
        }
        imagenes.guardar(ruta, jpg)
        // un logo nuevo reemplaza al que estaba esperando revisión
        if (logo) fotos.filter { it.logo && it.estado == Revision.REVISION }.forEach { quitar(it) }
        p.guarda(f)
    }

    suspend fun borrar(f: FotoLocal) {
        if (servidor.conSesion) {
            servidor.borrarFotos(listOf(Imagenes.deFoto(f)), Servidor.LOCALES_FOTOS)
            servidor.llamar("foto_borrar", buildJsonObject { put("p_id", f.id) })
        }
        quitar(f)
    }

    private suspend fun quitar(f: FotoLocal) {
        p.borraFoto(f.id)
        imagenes.borrar(Imagenes.deFoto(f))
    }

    /** Alguien avisa que una reseña, comentario, precio o foto no debería estar. */
    suspend fun reportar(tipo: String, ref: String, localId: String, mallId: String, motivo: String) {
        val u = cuentas.yo()
        if (servidor.conSesion)
            servidor.llamar(
                "reportar",
                buildJsonObject {
                    put("p_tipo", tipo)
                    put("p_ref", ref)
                    put("p_local", localId)
                    put("p_mall", mallId)
                    put("p_motivo", motivo)
                },
            )
        else p.anota(Reporte(tipo, ref, localId, mallId, motivo, u.id, reloj.millis()))
    }

    /** Trae lo que el público ve del local y, si es suyo, también lo que espera revisión. */
    fun refrescar(localId: String) {
        if (!servidor.activo) return
        alcance.launch {
            try {
                val filtro = "local_id=eq.$localId"
                val f = servidor.bajar("ficha_local", FichaLocal.serializer(), filtro)
                val g = servidor.bajar("foto_local", FotoLocal.serializer(), filtro)
                p.cambiaFicha(localId, f, g)
            } catch (e: ErrorServidor) {
                Log.i("Fichas", "Sin la ficha de $localId", e)
            }
        }
    }
}
