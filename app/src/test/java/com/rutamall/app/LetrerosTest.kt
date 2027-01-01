package com.rutamall.app

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.net.toUri
import com.rutamall.nucleo.datos.Servicio
import com.rutamall.nucleo.datos.lugar
import com.rutamall.nucleo.rutas.Aqui
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Los letreros «Usted está aquí», leídos con la cámara del teléfono. */
class LetrerosTest : Pantallas() {
    private fun lee(a: Aqui) = lee(a.enlace(""))

    private fun lee(texto: String) {
        r.runOnIdle { enlace.value = texto.toUri() }
        espera { enlace.value == null }
        r.waitForIdle()
    }

    private fun punto(tipo: String): Servicio = z.malls.abierto.value!!.mall.servicios.first { it.kind == tipo }

    @Test
    fun `un letrero fija el punto de partida y pregunta a donde ir`() {
        abre("metromall")
        ir("ajustes")
        val p = punto("elevator")
        lee(Aqui("metromall", p.id))
        espera { hay("quieres ir") && hay("Estás en ${p.name} · Primer Nivel") }
        foto("36_letrero")
        assertEquals(p.lugar(), z.malls.origen)
        ir("ruta/${local("Tacontento").id}")
        espera { hay("Siguiente") }
        assertEquals(false, hay("¿Dónde estás?"))
    }

    @Test
    fun `un letrero de otro mall cambia de mall y lo dice`() {
        abre("metromall")
        lee(Aqui("soho", "exit-1-1"))
        espera { z.malls.abierto.value?.mall?.id == "soho" && hay("Cambiamos a Soho Mall") }
        espera { hay("Estás en Entrada principal") }
    }

    @Test
    fun `un letrero sirve aunque sea la primera vez que se abre la app`() {
        abre(mall = null, sesion = false)
        lee(Aqui("soho", "exit-1-1"))
        espera { hay("Estás en Entrada principal") }
    }

    @Test
    fun `un letrero desconocido se explica y no cierra la app`() {
        abre("metromall")
        lee(Aqui("nolohay", "exit-1-1"))
        espera { hay("No conocemos el mall de ese código") }
        assertEquals("metromall", z.malls.abierto.value?.mall?.id)
        lee(Aqui("metromall", "exit-99-9"))
        espera { hay("No conocemos ese punto") }
        lee("rutamall://aqui")
        espera { hay("Ese código no es de RutaMall+") }
        lee("rutamall://aqui?m=%00&p=<script>".replace("<", "%3C").replace(">", "%3E"))
        espera { hay("No conocemos el mall de ese código") }
        assertNull(z.malls.origen)
    }

    @Test
    fun `el codigo de una pantalla del mall trae la ruta armada`() {
        abre("metromall")
        lee(Aqui("metromall", punto("exit").id, local("Tacontento").id))
        espera { hay("Siguiente") && hay("A Tacontento") }
    }

    @Test
    fun `desde el inicio tambien se puede escanear`() {
        abre("metromall")
        r.onNodeWithContentDescription("Escanear un código QR").assertExists()
        r.onNodeWithTag("estas-en").assertDoesNotExist()
    }
}

/** Tal como sale al público, sin servidor ni cuenta. */
class LetrerosInvitadoTest : Pantallas(conTodo = false) {
    @Test
    fun `los letreros funcionan sin servidor`() {
        abre("metromall")
        r.onNodeWithContentDescription("Escanear un código QR").assertExists()
        r.runOnIdle { enlace.value = Aqui("soho", "exit-1-1").enlace("").toUri() }
        espera { hay("Estás en Entrada principal") }
        foto("36b_letrero_invitado")
    }
}
