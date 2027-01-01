package com.rutamall.creador

import androidx.activity.compose.setContent
import com.rutamall.creador.acceso.PantallaBloqueo
import com.rutamall.creador.acceso.PantallaSinAcceso
import com.rutamall.nucleo.ui.tema.TemaRutaMall
import java.time.Duration
import org.junit.Assert.assertFalse
import org.junit.Test
import org.robolectric.shadows.ShadowSystemClock

class PuertaTest : Pantallas() {
    @Test
    fun se_cierra_sola_y_lo_de_atras_no_se_lee() {
        r.setContent { TemaRutaMall(false) { Puerta(t) { PantallaBloqueo(true, null, t.cerrojo::abre) } } }
        veo("no tiene PIN ni huella")
        assertFalse(hay("Todo al día"))
        foto("bloqueo")
        toca("Seguir sin bloqueo")
        veo("Todo al día")
        ShadowSystemClock.advanceBy(Duration.ofMinutes(6)) // nadie tocó el teléfono
        r.runOnUiThread { t.cerrojo.revisa() }
        r.waitForIdle()
        veo("no tiene PIN ni huella")
        assertFalse("detrás del bloqueo no se lee nada", hay("Todo al día"))
    }

    @Test
    fun sin_permiso_solo_dice_que_no_hay_acceso() {
        r.setContent { TemaRutaMall(false) { PantallaSinAcceso {} } }
        veo("Esta cuenta no tiene acceso")
        foto("sin-acceso")
        listOf("Hoy", "Malls", "Comercial", "RutaMall", "Creador").forEach { assertFalse(it, hay(it)) }
    }
}
