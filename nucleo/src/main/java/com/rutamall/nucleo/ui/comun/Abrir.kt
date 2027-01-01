package com.rutamall.nucleo.ui.comun

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log

/** Devuelve falso si el teléfono no tiene una app que sirva. */
fun Context.abrir(i: Intent): Boolean =
    try {
        startActivity(i)
        true
    } catch (e: ActivityNotFoundException) {
        Log.i("Abrir", "Sin app para ${i.action}", e)
        false
    }
