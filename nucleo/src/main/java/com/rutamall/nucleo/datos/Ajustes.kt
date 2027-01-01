package com.rutamall.nucleo.datos

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class Tema {
    SISTEMA,
    CLARO,
    OSCURO,
}

data class Estacionado(
    val mallId: String,
    val piso: Int,
    val x: Double,
    val y: Double,
    val nota: String,
    val hora: Long,
)

data class Preferencias(
    val tema: Tema = Tema.SISTEMA,
    val voz: Boolean = true,
    val accesible: Boolean = false,
    val demo: Boolean = false,
    val mallId: String? = null,
    val estacionado: Estacionado? = null,
    val recientes: List<String> = emptyList(),
    val ultimaRevision: Long = 0,
    val sesion: String? = null,
)

/** Preferencias simples del teléfono, observables desde la interfaz. */
class Ajustes(c: Context) {
    private val p = c.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
    private val _v = MutableStateFlow(leer())
    val valor: StateFlow<Preferencias> = _v

    private fun leer() =
        Preferencias(
            runCatching { Tema.valueOf(p.getString("tema", "SISTEMA")!!) }.getOrDefault(Tema.SISTEMA),
            p.getBoolean("voz", true),
            p.getBoolean("accesible", false),
            p.getBoolean("demo", false),
            p.getString("mall", null),
            p.getString("auto", null)
                ?.split("|", limit = 6)
                ?.takeIf { it.size == 6 }
                ?.let { Estacionado(it[0], it[1].toInt(), it[2].toDouble(), it[3].toDouble(), it[5], it[4].toLong()) },
            p.getString("recientes", "")!!.split("|").filter { it.isNotEmpty() },
            p.getLong("revision", 0),
            p.getString("sesion", null),
        )

    fun cambia(f: (Preferencias) -> Preferencias) {
        val n = f(_v.value)
        _v.value = n
        p.edit {
            putString("tema", n.tema.name)
            putBoolean("voz", n.voz)
            putBoolean("accesible", n.accesible)
            putBoolean("demo", n.demo)
            putString("mall", n.mallId)
            putString("auto", n.estacionado?.let { "${it.mallId}|${it.piso}|${it.x}|${it.y}|${it.hora}|${it.nota}" })
            putString("recientes", n.recientes.joinToString("|"))
            putLong("revision", n.ultimaRevision)
            putString("sesion", n.sesion)
        }
    }

    fun visito(localId: String) = cambia { it.copy(recientes = (listOf(localId) + (it.recientes - localId)).take(12)) }
}
