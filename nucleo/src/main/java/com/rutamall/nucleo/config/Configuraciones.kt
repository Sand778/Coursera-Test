package com.rutamall.nucleo.config

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Configuración vigente. */
class Configuraciones(c: Context) {
    private val delApk = c.assets.open("datos/config.json").use { it.readBytes() }.decodeToString()
    private val _v = MutableStateFlow(Configuracion.json.decodeFromString<Configuracion>(delApk))
    val valor: StateFlow<Configuracion> = _v
    val actual
        get() = _v.value
}
