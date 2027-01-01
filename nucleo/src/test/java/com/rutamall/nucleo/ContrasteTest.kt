package com.rutamall.nucleo

import androidx.compose.ui.graphics.Color
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.ui.comun.contraste
import com.rutamall.nucleo.ui.comun.encima
import com.rutamall.nucleo.ui.comun.fuerte
import com.rutamall.nucleo.ui.comun.tinte
import com.rutamall.nucleo.ui.tema.Tono
import com.rutamall.nucleo.ui.tema.claro
import com.rutamall.nucleo.ui.tema.oscuro
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contraste AA: 4,5 para texto y 3 para íconos. */
class ContrasteTest {
    private fun texto(donde: String, a: Color, b: Color, minimo: Float = 4.5f) =
        assertTrue("$donde: ${contraste(a, b)}", contraste(a, b) >= minimo)

    @Test
    fun `los colores del tema se leen en claro y en oscuro`() {
        for ((n, e) in listOf("claro" to claro, "oscuro" to oscuro)) {
            for (fondo in listOf(e.background, e.surface, e.surfaceContainerHigh)) {
                texto("$n onSurface", e.onSurface, fondo)
                texto("$n onSurfaceVariant", e.onSurfaceVariant, fondo)
                texto("$n primary", e.primary, fondo)
                texto("$n tertiary", e.tertiary, fondo)
                texto("$n error", e.error, fondo)
            }
            texto("$n primario", e.onPrimary, e.primary)
            texto("$n elegido", e.onSecondaryContainer, e.secondaryContainer)
            texto("$n apagado", e.onSurfaceVariant, e.surfaceContainerHighest)
        }
    }

    @Test
    fun `los colores de marca llevan un texto que se lee`() {
        for (c in listOf(Tono.Sol, Tono.Turquesa, Tono.Coral, Tono.Cobalto, Tono.Tinta, Color(0xFF8FA6FF))) texto(
            "marca",
            c,
            c.encima(),
        )
        texto("celeste sobre tinta", Color(0xFFD5DEFA), Tono.Tinta)
        texto("sol sobre tinta", Tono.Sol, Tono.Tinta)
    }

    @Test
    fun `cada categoria se lee en la ficha y en su icono`() {
        for (c in Categoria.entries) {
            texto(c.titulo, Color.White, c.fuerte)
            texto("ícono de ${c.titulo}", c.tinte, c.tinte.encima(3f), 3f)
        }
    }
}
