package com.rutamall.nucleo.ui.comun

import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.puntos.dolares
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Los pasillos de Albrook se llaman como animales; el dibujo ayuda a reconocer el rótulo real. */
fun animal(zona: String) =
    when (zona) {
        "Dino" -> "🦕"
        "Cebra" -> "🦓"
        "León" -> "🦁"
        "Hipopótamo" -> "🦛"
        "Rinoceronte" -> "🦏"
        "Elefante" -> "🐘"
        "Tigre" -> "🐯"
        "Oso Panda" -> "🐼"
        "Canguro" -> "🦘"
        "Pingüino" -> "🐧"
        "Delfín" -> "🐬"
        "Koala" -> "🐨"
        "Orca" -> "🐋"
        else -> ""
    }

/** Dónde queda, en una línea: "Segundo Nivel · Local B-134". */
fun Local.donde(m: Mall?) =
    listOfNotNull(
            m?.nombrePiso(piso),
            zone.takeIf { it.isNotEmpty() }?.let { z -> if (animal(z).isEmpty()) z else "Pasillo $z ${animal(z)}" },
            unit.takeIf { it.isNotEmpty() }?.let { if (it.startsWith("Kiosco")) it else "Local $it" },
        )
        .joinToString(" · ")

fun hace(ms: Long, ahora: Long = System.currentTimeMillis()): String {
    val d =
        ChronoUnit.DAYS.between(
            Instant.ofEpochMilli(ms).atZone(ZONA_PANAMA).toLocalDate(),
            Instant.ofEpochMilli(ahora).atZone(ZONA_PANAMA).toLocalDate(),
        )
    return when {
        d <= 0L -> "hoy"
        d == 1L -> "ayer"
        d < 30 -> "hace $d días"
        d < 60 -> "hace un mes"
        d < 365 -> "hace ${d / 30} meses"
        else -> "hace más de un año"
    }
}

fun Promo.resumen() =
    when (tipo) {
        "PORCENTAJE" -> "$valor %"
        "MONTO" -> "−${dolares(valor).removeSuffix(".00")}"
        "DOS_POR_UNO" -> "2x1"
        else -> "Gratis"
    }
