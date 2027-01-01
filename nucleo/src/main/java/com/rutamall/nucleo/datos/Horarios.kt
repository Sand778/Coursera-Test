package com.rutamall.nucleo.datos

import com.rutamall.nucleo.R
import com.rutamall.nucleo.textos.txt
import java.time.ZonedDateTime

/** Estado de apertura según la hora de Panamá. */
data class Apertura(val abierto: Boolean, val texto: String)

fun apertura(horario: List<List<Int>?>, ahora: ZonedDateTime = ZonedDateTime.now(ZONA_PANAMA)): Apertura? {
    if (horario.size != 7) return null
    val dia = ahora.dayOfWeek.value - 1
    val min = ahora.hour * 60 + ahora.minute
    val hoy = horario[dia]
    if (hoy != null && min in hoy[0] until hoy[1]) {
        val quedan = hoy[1] - min
        return Apertura(
            true,
            if (quedan <= 60) txt(R.string.horario_abierto_cierra_en_min, quedan)
            else txt(R.string.horario_abierto_cierra, hora(hoy[1])),
        )
    }
    if (hoy != null && min < hoy[0]) return Apertura(false, txt(R.string.horario_cerrado_abre, hora(hoy[0])))
    for (i in 1..7) horario[(dia + i) % 7]?.let { h ->
        val cuando = if (i == 1) txt(R.string.horario_manana) else enFrase(dias()[(dia + i) % 7])
        return Apertura(false, txt(R.string.horario_cerrado_abre_otro_dia, cuando, hora(h[0])))
    }
    return Apertura(false, txt(R.string.horario_cerrado))
}

/** En español los días van en minúscula dentro de una frase; en inglés no. */
private fun enFrase(dia: String) = if (txt(R.string.comun_idioma) == "es") dia.lowercase() else dia

/** De lunes a domingo. */
fun dias() =
    listOf(
        txt(R.string.horario_lunes),
        txt(R.string.horario_martes),
        txt(R.string.horario_miercoles),
        txt(R.string.horario_jueves),
        txt(R.string.horario_viernes),
        txt(R.string.horario_sabado),
        txt(R.string.horario_domingo),
    )

fun hora(min: Int): String {
    val h = min / 60
    val m = min % 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    val reloj = if (m == 0) "$h12" else "%d:%02d".format(h12, m)
    return if (h < 12) "$reloj a. m." else "$reloj p. m."
}

/** Agrupa días consecutivos con el mismo horario: "Lunes a sábado 10 a. m. – 8 p. m." */
fun horarioTexto(h: List<List<Int>?>): List<Pair<String, String>> {
    if (h.size != 7) return emptyList()
    val out = mutableListOf<Pair<String, String>>()
    var i = 0
    while (i < 7) {
        var j = i
        while (j + 1 < 7 && h[j + 1] == h[i]) j++
        val dias = if (i == j) dias()[i] else "${dias()[i]} a ${enFrase(dias()[j])}"
        out += dias to (h[i]?.let { "${hora(it[0])} – ${hora(it[1])}" } ?: txt(R.string.horario_cerrado))
        i = j + 1
    }
    return out
}
