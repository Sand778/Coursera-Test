package com.rutamall.creador.pantallas

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Abre el menú de compartir del teléfono con un archivo recién hecho. */
fun comparte(ctx: Context, nombre: String, tipo: String, datos: ByteArray) {
    val dir = File(ctx.cacheDir, "salida").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() } // solo hace falta el último
    val f = dir.resolve(nombre).apply { writeBytes(datos) }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fotos", f)
    val i =
        Intent(Intent.ACTION_SEND)
            .setType(tipo)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    i.clipData = ClipData.newRawUri(nombre, uri)
    ctx.startActivity(Intent.createChooser(i, nombre))
}
