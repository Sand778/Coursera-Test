package com.rutamall.nucleo.ui.comun

import androidx.compose.runtime.staticCompositionLocalOf
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.textos.txt
import java.time.Clock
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
            zone
                .takeIf { it.isNotEmpty() }
                ?.let { z -> if (animal(z).isEmpty()) z else txt(R.string.comun_pasillo, z, animal(z)) },
            unit
                .takeIf { it.isNotEmpty() }
                ?.let { if (it.startsWith("Kiosco")) it else txt(R.string.comun_numero_de_local, it) },
        )
        .joinToString(" · ")

/** La hora que usan las pantallas. El Creador la cambia para probar fin de año u ofertas por vencer. */
val LocalReloj = staticCompositionLocalOf<Clock> { Clock.system(ZONA_PANAMA) }

fun hace(ms: Long, ahora: Long): String {
    val d =
        ChronoUnit.DAYS.between(
            Instant.ofEpochMilli(ms).atZone(ZONA_PANAMA).toLocalDate(),
            Instant.ofEpochMilli(ahora).atZone(ZONA_PANAMA).toLocalDate(),
        )
    return when {
        d <= 0L -> txt(R.string.comun_hoy)
        d == 1L -> txt(R.string.comun_ayer)
        d < 30 -> txt(R.string.comun_hace_dias, d)
        d < 60 -> txt(R.string.comun_hace_un_mes)
        d < 365 -> txt(R.string.comun_hace_meses, d / 30)
        else -> txt(R.string.comun_hace_mas_de_un_ano)
    }
}

fun Promo.resumen() =
    when (tipo) {
        "PORCENTAJE" -> "$valor %"
        "MONTO" -> "−${dolares(valor).removeSuffix(".00")}"
        "DOS_POR_UNO" -> "2x1"
        else -> txt(R.string.comun_gratis)
    }
