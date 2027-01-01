package com.rutamall.nucleo.pantallas.cuenta

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.pantallas.comercio.*
import com.rutamall.nucleo.pantallas.inicio.*
import com.rutamall.nucleo.pantallas.local.*
import com.rutamall.nucleo.pantallas.mapa.*
import com.rutamall.nucleo.pantallas.ofertas.*
import com.rutamall.nucleo.pantallas.ruta.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import java.io.File
import java.time.*
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlinx.coroutines.*

class Foto(val bmp: Bitmap, val archivo: File)

suspend fun leerFoto(ctx: android.content.Context, u: Uri): Foto =
    withContext(Dispatchers.IO) {
        val bytes =
            ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } ?: throw java.io.IOException("imagen")
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        if (o.outWidth <= 0) throw java.io.IOException("imagen")
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / s > 2600) s *= 2
        var b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s })
        val g = runCatching { ExifInterface(bytes.inputStream()).rotationDegrees }.getOrDefault(0)
        if (g != 0)
            b =
                Bitmap.createBitmap(
                    b,
                    0,
                    0,
                    b.width,
                    b.height,
                    android.graphics.Matrix().apply { postRotate(g.toFloat()) },
                    true,
                )
        val f = File(ctx.filesDir, "facturas").apply { mkdirs() }.resolve("${nuevoId()}.jpg")
        f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 78, it) }
        Foto(b, f)
    }

suspend fun ocr(b: Bitmap): String = suspendCancellableCoroutine { c ->
    val r = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    r.process(InputImage.fromBitmap(b, 0))
        .addOnSuccessListener { t -> // junta por renglones: el lector separa las columnas del recibo
            val lineas =
                t.textBlocks
                    .flatMap { it.lines }
                    .mapNotNull { l -> l.boundingBox?.let { caja -> caja to l.text } }
                    .sortedBy { (caja, _) -> caja.centerY() }
            val filas = ArrayList<MutableList<Pair<Rect, String>>>()
            lineas.forEach { x ->
                val (caja, _) = x
                val f = filas.lastOrNull()
                if (f != null && abs(f.last().first.centerY() - caja.centerY()) < caja.height() * .6) f.add(x)
                else filas.add(mutableListOf(x))
            }
            c.resume(
                filas.joinToString("\n") { f ->
                    f.sortedBy { (caja, _) -> caja.left }.joinToString("  ") { (_, texto) -> texto }
                }
            )
        }
        .addOnFailureListener { c.resume("") }
    c.invokeOnCancellation { r.close() }
}

/** Tomar una foto con la cámara o elegirla de la galería. */
@Composable
fun rememberFoto(sinCamara: () -> Unit, alTener: (Uri) -> Unit): Pair<() -> Unit, () -> Unit> {
    val ctx = LocalContext.current
    val camara =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            if (ok) alTener(destinoFoto(ctx))
        }
    val galeria =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) alTener(it) }
    val tomar = {
        try {
            camara.launch(destinoFoto(ctx))
        } catch (e: ActivityNotFoundException) {
            Log.i("Foto", "Sin cámara", e)
            sinCamara()
        }
    }
    return tomar to
        {
            galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
}

private fun destinoFoto(ctx: Context): Uri {
    val f = File(ctx.cacheDir, "fotos").apply { mkdirs() }.resolve("recibo.jpg")
    return FileProvider.getUriForFile(ctx, "${ctx.packageName}.fotos", f)
}
