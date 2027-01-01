package com.rutamall.app

import android.graphics.Bitmap
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.rutamall.nucleo.datos.Campana
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Comentario
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.FichaLocal
import com.rutamall.nucleo.datos.FotoLocal
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.Revision
import com.rutamall.nucleo.datos.TipoEspacio
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.paradaSugerida
import com.rutamall.nucleo.ui.PedidoMapa
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lo que publican los dueños, visto por el público. */
class PiezasPantallasTest : Pantallas() {
    private val lista
        get() = r.onAllNodes(hasScrollToNodeAction())[0]

    private val dia = LocalDate.now(ZONA_PANAMA)
    private val desde = dia.minusDays(3).toString()
    private val hasta = dia.plusDays(10).toString()

    private fun espacio(t: TipoEspacio, l: Local?, clave: String = "", titulo: String = "") = runBlocking {
        val e = Espacio(t.name, "metromall", t, clave, l?.id, titulo.ifEmpty { l!!.name }, desde = desde, hasta = hasta)
        db.p().guarda(e.copy(estado = Publica.PUBLICADO))
    }

    private fun publica(t: TipoPublicacion, titulo: String, cambia: (Publicacion) -> Publicacion = { it }) =
        runBlocking {
            val p = Publicacion(titulo, "metromall", t, titulo = titulo, desde = desde, hasta = hasta)
            db.p().guarda(cambia(p.copy(estado = Publica.PUBLICADO)))
        }

    private fun campana(l: Local) = runBlocking {
        db.p()
            .guarda(
                Campana(
                    "k",
                    "metromall",
                    "Gran rifa de aniversario",
                    "Participan todas las compras con factura.",
                    desde,
                    hasta,
                    25_00,
                    l.id,
                    "JCJ-PRUEBA",
                    true,
                    Publica.PUBLICADO,
                )
            )
    }

    @Test
    fun `inicio con avisos anuncio y mas en el mall`() {
        abre("metromall")
        r.runOnUiThread { z.medicion.acepta(true) }
        val l = local("Tacontento")
        publica(TipoPublicacion.AVISO, "Abrimos hasta las 10 p. m.") { it.copy(detalle = "Por temporada de compras.") }
        publica(TipoPublicacion.EMPLEO, "Vendedor de fin de semana") {
            it.copy(localId = l.id, detalle = "Mayor de edad.", contacto = "empleos@ejemplo.com")
        }
        publica(TipoPublicacion.DISPONIBLE, "Local en esquina") {
            it.copy(piso = l.piso, x = l.x, y = l.y, metros = 85, contacto = "6000-0000")
        }
        campana(l)
        runBlocking {
            db.p()
                .guarda(
                    Espacio(
                        "i",
                        "metromall",
                        TipoEspacio.INICIO,
                        localId = l.id,
                        titulo = "Martes de tacos",
                        texto = "Todo el día.",
                        desde = desde,
                        hasta = hasta,
                        estado = Publica.PUBLICADO,
                    )
                )
        }
        espera { hay("Abrimos hasta") && hay("Martes de tacos") }
        espera { hay("Anuncio") }
        foto("30_inicio_con_piezas")
        espera { runBlocking { db.p().eventos() }.any { it.tipo == "VIO_ANUNCIO" && it.clave == "i" } }
        lista.performScrollToNode(hasText("Empleos"))
        foto("30b_mas_en_el_mall")
        r.onNodeWithText("Empleos").performClick()
        espera { hay("Vendedor de fin") }
        foto("30c_empleos")
        r.runOnUiThread { nav.popBackStack() }
        r.onNodeWithText("Gran rifa de aniversario").performClick()
        espera { hay("Aquí solo contamos tus boletos") }
        foto("30d_campana")
        r.runOnUiThread { nav.popBackStack() }
        r.onNodeWithText("Locales disponibles").performClick()
        espera { hay("85 m²") }
        foto("30e_disponibles")
        r.onNodeWithText("Ver en el mapa").performClick()
        espera { hay("Local en esquina") }
        foto("30f_disponible_en_el_mapa")
    }

    @Test
    fun `la pregunta de medicion sale una sola vez`() {
        abre("metromall")
        espera { hay("Permitir") }
        foto("31_pregunta")
        r.onNodeWithText("No, gracias").performClick()
        espera { !hay("Permitir") }
        assertEquals(false, z.ajustes.valor.value.medir)
        ir("ajustes")
        espera { hay("Privacidad") }
        foto("31b_ajustes")
    }

    @Test
    fun `antes de registrar una compra dice que datos recibira el mall`() {
        abre("metromall")
        val l = local("Tacontento")
        campana(l)
        ir("factura/${l.id}")
        espera { hay("recibirá tu usuario, tu correo") }
        foto("30g_factura_con_campana")
        r.runOnUiThread { nav.popBackStack() }
        ir("factura/${z.malls.abierto.value!!.mall.locales.first { it.id != l.id }.id}")
        espera { hay("Registrar factura") }
        assertFalse(hay("recibirá tu usuario"))
    }

    @Test
    fun `primer lugar patrocinio e insignia nuevo en la busqueda`() {
        abre("metromall")
        val comida = z.malls.abierto.value!!.mall.locales.filter { it.categoria == Categoria.COMIDA }
        val l = comida.maxBy { it.name }
        espacio(TipoEspacio.CATEGORIA, l, "COMIDA")
        espacio(TipoEspacio.PATROCINIO, null, "COMIDA", "Banco de prueba")
        espacio(TipoEspacio.NUEVO, comida.first { it.id != l.id }, comida.first { it.id != l.id }.id)
        espacio(TipoEspacio.PIN, l, l.id)
        r.runOnUiThread { z.puente.categoria = Categoria.COMIDA }
        ir("buscar")
        espera { hay("Presentado por Banco de prueba") && hay(l.name) && hay("Nuevo") }
        foto("32_categoria_con_destacado")
        r.runOnUiThread { nav.popBackStack() }
        r.runOnUiThread { z.puente.mapa = PedidoMapa(localId = l.id) }
        r.onNodeWithText("Mapa").performClick()
        espera { hay("Anuncio") }
        foto("32b_pin_destacado")
    }

    @Test
    fun `parada sugerida se puede ocultar`() {
        abre("metromall")
        val m = z.malls.abierto.value!!.mall
        val fin = local("Tacontento")
        val inicio = m.locales.filter { it.piso == fin.piso }.maxBy { Punto(it.x, it.y).distancia(Punto(fin.x, fin.y)) }
        val rutas = z.malls.abierto.value!!.rutas
        val todas =
            m.locales.map {
                Espacio(it.id, m.id, TipoEspacio.PARADA, it.id, it.id, it.name, desde = desde, hasta = hasta)
            }
        val p = paradaSugerida(m, rutas, Lugar.de(inicio), Lugar.de(fin), todas, 30, false)!!
        runBlocking { db.p().guarda(p.espacio.copy(estado = Publica.PUBLICADO)) }
        r.runOnUiThread { z.malls.origen = Lugar.de(inicio) }
        ir("ruta/${fin.id}")
        espera { hay("De camino") }
        foto("33_parada")
        r.onNodeWithTag("ocultar-parada").performClick()
        espera { !hay("De camino") }
        assertEquals(setOf(p.espacio.id), z.ajustes.valor.value.ocultas)
    }

    @Test
    fun `ficha con fotos contacto y respuesta del local`() {
        abre("metromall")
        val l = local("Tacontento")
        val t = System.currentTimeMillis()
        runBlocking {
            db.p()
                .guarda(
                    FichaLocal(
                        l.id,
                        "metromall",
                        "Tacos hechos al momento.",
                        "50760000000",
                        "tacos",
                        Revision.APROBADA,
                        t,
                    )
                )
            listOf("f1" to 0xFF00786D, "f2" to 0xFFFF5A4E, "f3" to 0xFF2546E0).forEachIndexed { i, (id, color) ->
                val f = FotoLocal(id, l.id, "metromall", i == 0, i, Revision.APROBADA, t)
                val b = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(color.toInt()) }
                val jpg = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
                z.fichas.imagenes.guardar(Imagenes.deFoto(f), jpg)
                db.p().guarda(f)
            }
            db.p().guarda(FotoLocal("f4", l.id, "metromall", false, 9, Revision.REVISION, t))
            db.q().guarda(Comercio("k", "u", l.id, "metromall", l.name, "6000-0000", "APROBADO", 0))
            db.q().guarda(Comentario("c", l.id, "metromall", null, "otra", "Vecina", "¿Abren temprano?", t))
        }
        ir("local/${l.id}")
        espera { hay("Tacos hechos al momento") && r.onAllNodesWithTag("foto-1").fetchSemanticsNodes().isNotEmpty() }
        foto("34_ficha_verificada")
        assertTrue("la que espera revisión no se ve", r.onAllNodesWithTag("foto-2").fetchSemanticsNodes().isEmpty())
        r.onNodeWithTag("foto-0").performClick()
        r.waitForIdle()
        r.onNodeWithContentDescription("Cerrar la foto").performClick()
        r.onNodeWithText("Opiniones").performClick()
        espera { hay("¿Abren temprano?") }
        lista.performScrollToNode(hasText("Responder"))
        r.onNodeWithText("Responder").performClick()
        espera { hay("Respondes como") }
        foto("34b_responder_como_el_local")
        r.onNodeWithTag("pregunta").performTextInput("Sí, a las 10.")
        r.onNodeWithContentDescription("Enviar").performClick()
        espera { runBlocking { db.q().comentarios(l.id).first() }.any { it.oficial } }
        espera { hay("Del local") }
        foto("34c_del_local")
    }

    @Test
    fun `cajeros y mi auto dicen quien los presenta`() {
        abre("metromall")
        espacio(TipoEspacio.SERVICIO, null, "atm", "Banco de prueba")
        runBlocking {
            db.p()
                .guarda(
                    Espacio(
                            "s2",
                            "metromall",
                            TipoEspacio.SERVICIO,
                            "auto",
                            null,
                            "Lavado de prueba",
                            desde = desde,
                            hasta = hasta,
                        )
                        .copy(estado = Publica.PUBLICADO)
                )
        }
        publica(TipoPublicacion.BENEFICIO, "20 % con tarjeta") { it.copy(pagado = true, detalle = "Solo martes.") }
        r.runOnUiThread { z.puente.mapa = PedidoMapa(servicio = "atm") }
        r.onNodeWithText("Mapa").performClick()
        espera { hay("Presentado por Banco de prueba") }
        foto("35_cajeros")
        ir("auto")
        espera { hay("Presentado por Lavado de prueba") }
        ir("ofertas")
        espera { hay("20 % con tarjeta") }
        foto("35b_beneficios")
    }
}
