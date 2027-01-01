package com.rutamall.creador.acceso

import android.content.Context
import androidx.core.content.edit
import com.rutamall.creador.oficina.Rol
import com.rutamall.nucleo.servidor.ErrorServidor
import com.rutamall.nucleo.servidor.Servidor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

sealed interface Acceso {
    data object Comprobando : Acceso

    data object SinCuenta : Acceso

    /** Hay cuenta, pero no es del equipo. */
    data object Negado : Acceso

    data class Permitido(val rol: Rol) : Acceso
}

/**
 * Quién usa el Creador. El permiso lo da el servidor en cada función; aquí solo se decide qué pantalla mostrar. Sin
 * servidor, quien tiene el teléfono hace todo, porque nada sale de él.
 */
class Sesion(c: Context, private val servidor: Servidor) {
    private val p = c.getSharedPreferences("creador", Context.MODE_PRIVATE)
    private val _v =
        MutableStateFlow(if (servidor.activo) Acceso.Comprobando else Acceso.Permitido(Rol.DUENO) as Acceso)
    val valor: StateFlow<Acceso> = _v

    val rol
        get() = (_v.value as? Acceso.Permitido)?.rol

    val correo
        get() = p.getString("correo", null).orEmpty()

    suspend fun comprueba() {
        if (!servidor.activo) return
        if (!servidor.conSesion) {
            _v.value = Acceso.SinCuenta
            return
        }
        _v.value =
            try {
                val r = servidor.llamar("mi_rol", JsonObject(emptyMap())).jsonPrimitive.contentOrNull
                p.edit { putString("rol", r) }
                Rol.entries.firstOrNull { it.name == r }?.let { Acceso.Permitido(it) } ?: Acceso.Negado
            } catch (e: ErrorServidor) {
                // sin conexión se puede seguir recorriendo el mall con el último permiso que dio el servidor
                val ultimo = Rol.entries.firstOrNull { it.name == p.getString("rol", null) }
                if (e.codigo == 401 || ultimo == null) Acceso.SinCuenta else Acceso.Permitido(ultimo)
            }
    }

    suspend fun entra(correo: String, clave: String) {
        val s = servidor.entrar(correo.trim().lowercase(), clave)
        p.edit { putString("correo", s.correo) }
        comprueba()
    }

    fun sale() {
        servidor.salir()
        p.edit { clear() }
        _v.value = if (servidor.activo) Acceso.SinCuenta else Acceso.Permitido(Rol.DUENO)
    }
}
