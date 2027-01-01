package com.rutamall.nucleo.ui.comun

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface LecturaQr {
    data object SinCamara : LecturaQr

    data object SinCodigo : LecturaQr

    data class Leido(val texto: String) : LecturaQr
}

/** Lee un QR con la cámara del teléfono: una foto basta y no hace falta pedir permiso de cámara. */
@Composable
fun rememberLectorQr(alLeer: (LecturaQr) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    val listo by rememberUpdatedState(alLeer)
    val archivo = remember { File(ctx.cacheDir, "fotos").resolve("qr.jpg") }
    val camara =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            if (ok)
                alcance.launch {
                    val t = withContext(Dispatchers.IO) { leerQr(archivo).also { archivo.delete() } }
                    listo(if (t == null) LecturaQr.SinCodigo else LecturaQr.Leido(t))
                }
        }
    return {
        archivo.parentFile?.mkdirs()
        try {
            camara.launch(FileProvider.getUriForFile(ctx, "${ctx.packageName}.fotos", archivo))
        } catch (e: ActivityNotFoundException) {
            Log.i("LectorQr", "Sin cámara", e)
            listo(LecturaQr.SinCamara)
        }
    }
}

/** Busca un QR en la foto, primero reducida y, si no aparece, con más detalle. */
internal fun leerQr(f: File): String? {
    val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.path, medidas)
    val lado = maxOf(medidas.outWidth, medidas.outHeight)
    if (lado <= 0) return null
    return listOf(1000, 2200).firstNotNullOfOrNull { max ->
        var s = 1
        while (lado / s > max) s *= 2
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })?.let { leerQr(it) }
    }
}

/** A veces algo que rodea al código engaña al lector: se intenta entera, solo el centro y un poco girada. */
internal fun leerQr(b: Bitmap): String? {
    val w = b.width
    val h = b.height
    val gira = Matrix().apply { postRotate(GIRO) }
    return leeUna(b)
        ?: leeUna(Bitmap.createBitmap(b, w / 8, h / 8, w - w / 4, h - h / 4))
        ?: leeUna(Bitmap.createBitmap(b, 0, 0, w, h, gira, true))
        ?: leeUna(Bitmap.createBitmap(b, w / 5, h / 5, w - 2 * (w / 5), h - 2 * (h / 5), gira, true))
}

private const val GIRO = 9f

private fun leeUna(b: Bitmap): String? {
    val px = IntArray(b.width * b.height)
    b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
    val foto = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(b.width, b.height, px)))
    val pistas =
        mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))
    return try {
        MultiFormatReader().decode(foto, pistas).text
    } catch (_: NotFoundException) {
        null
    }
}

// con corrección media se lee aunque el letrero se ensucie un poco
private val pistasQr = mapOf(EncodeHintType.MARGIN to 1, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)

fun codigoQr(texto: String, lado: Int = 640): ImageBitmap {
    val m = QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, lado, lado, pistasQr)
    val px = IntArray(lado * lado) { if (m[it % lado, it / lado]) 0xFF101B3B.toInt() else -1 }
    return android.graphics.Bitmap.createBitmap(px, lado, lado, android.graphics.Bitmap.Config.ARGB_8888)
        .asImageBitmap()
}
