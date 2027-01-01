package com.rutamall.nucleo.datos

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
            if (quedan <= 60) "Abierto · cierra en $quedan min" else "Abierto · cierra ${hora(hoy[1])}",
        )
    }
    if (hoy != null && min < hoy[0]) return Apertura(false, "Cerrado · abre ${hora(hoy[0])}")
    for (i in 1..7) horario[(dia + i) % 7]?.let { h ->
        val cuando = if (i == 1) "mañana" else DIAS[(dia + i) % 7].lowercase()
        return Apertura(false, "Cerrado · abre $cuando ${hora(h[0])}")
    }
    return Apertura(false, "Cerrado")
}

val DIAS = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")

fun hora(min: Int): String {
    val h = min / 60
    val m = min % 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    return if (m == 0) "$h12 ${if (h < 12) "a. m." else "p. m."}"
    else "$h12:%02d ${if (h < 12) "a. m." else "p. m."}".format(m)
}

/** Agrupa días consecutivos con el mismo horario: "Lunes a sábado 10 a. m. – 8 p. m." */
fun horarioTexto(h: List<List<Int>?>): List<Pair<String, String>> {
    if (h.size != 7) return emptyList()
    val out = mutableListOf<Pair<String, String>>()
    var i = 0
    while (i < 7) {
        var j = i
        while (j + 1 < 7 && h[j + 1] == h[i]) j++
        val dias = if (i == j) DIAS[i] else "${DIAS[i]} a ${DIAS[j].lowercase()}"
        out += dias to (h[i]?.let { "${hora(it[0])} – ${hora(it[1])}" } ?: "Cerrado")
        i = j + 1
    }
    return out
}
