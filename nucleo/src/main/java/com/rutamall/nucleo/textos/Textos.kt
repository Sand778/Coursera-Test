package com.rutamall.nucleo.textos

import android.content.Context
import android.content.res.Resources
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.IllegalFormatException

/**
 * Textos de la app: los de `strings.xml`, salvo los que los dueños cambiaron en la configuración. No dependen de una
 * pantalla, así que también sirven para los errores y los avisos.
 */
object Textos {
    private var contexto: Context? = null
    private val res: Resources
        get() = checkNotNull(contexto) { "Falta llamar a Textos.usar" }.resources

    /** Por el nombre que el texto tiene en `strings.xml`. */
    var cambios by mutableStateOf(emptyMap<String, String>())

    fun usar(c: Context) {
        contexto = c.applicationContext ?: c
    }

    fun de(@StringRes id: Int, vararg a: Any): String {
        val propio = if (cambios.isEmpty()) null else cambios[res.getResourceEntryName(id)]
        if (propio != null)
            try {
                return if (a.isEmpty()) propio else propio.format(*a)
            } catch (e: IllegalFormatException) {
                Log.w("Textos", "El texto cambiado ${res.getResourceEntryName(id)} no es válido", e)
            }
        return if (a.isEmpty()) res.getString(id) else res.getString(id, *a)
    }
}

fun txt(@StringRes id: Int, vararg a: Any): String = Textos.de(id, *a)
