package com.rutamall.creador

import androidx.compose.ui.test.onAllNodesWithText
import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.core.graphics.createBitmap
import com.rutamall.creador.config.TextoApp.Companion.busca
import com.rutamall.creador.datos.dia
import com.rutamall.creador.pantallas.malls.estado
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.FichaLocal
import com.rutamall.nucleo.datos.FondoMovimiento
import com.rutamall.nucleo.datos.FotoLocal
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.datos.Reporte
import com.rutamall.nucleo.datos.Resena
import com.rutamall.nucleo.datos.Revision
import com.rutamall.nucleo.datos.TipoEspacio
import java.io.ByteArrayOutputStream
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComercialPantallasTest : Pantallas() {
    private fun todo() = runBlocking { t.escaparate.todo() }

    private fun elige(boton: String, local: String) {
        toca(boton)
        escribe("Buscar en", local)
        r.waitUntil(6_000) { r.onAllNodes(hasText(local) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        r.onAllNodes(hasText(local) and hasClickAction() and !hasSetTextAction())[0].performClick()
        r.waitForIdle()
    }

    private val local = runBlocking { t.mapas.mall("soho").locales.first().name }

    private val primero = t.mapas.manifiesto.value.malls.first().id

    private fun enSoho() {
        r.onAllNodes(hasScrollToNodeAction())[1].performScrollToNode(hasText("Soho Mall"))
        toca("Soho Mall")
    }

    /** Publica y espera a que la pantalla se cierre sola. */
    private fun publica() {
        val aqui = nav.currentBackStackEntry?.id
        busca("Publicar")
        toca("Publicar")
        espera { nav.currentBackStackEntry?.id != aqui }
    }

    @Test
    fun menu_y_calendario() {
        runBlocking {
            val l = t.mapas.mall(primero).locales
            fun e(id: String, tipo: TipoEspacio, x: Local, desde: String, hasta: String, estado: Publica) =
                Espacio(
                    id,
                    primero,
                    tipo,
                    if (tipo == TipoEspacio.INICIO) "" else x.id,
                    x.id,
                    x.name,
                    desde = desde,
                    hasta = hasta,
                    estado = estado,
                )
            t.escaparate.guarda(e("1", TipoEspacio.INICIO, l[0], "2026-10-12", "2026-10-25", Publica.PUBLICADO))
            t.escaparate.guarda(e("2", TipoEspacio.PIN, l[1], "2026-10-26", "2026-11-08", Publica.BORRADOR))
        }
        abre("comercial")
        foto("comercial-menu")
        toca("Destacados y anuncios")
        r.waitUntil(6_000) { r.onAllNodes(hasContentDescription("libre", true)).fetchSemanticsNodes().isNotEmpty() }
        foto("calendario")
        // una semana libre lleva al formulario con esa fecha puesta
        r.onAllNodes(hasContentDescription("libre", true))[0].performClick()
        veo("Empieza: 26 de octubre")
    }

    @Test
    fun vender_un_anuncio_y_no_poder_venderlo_otra_vez() {
        abre("espacio/soho")
        veo("Anuncio de inicio")
        assertTrue(hay("Falta el título"))
        escribe("Título", "Feria de zapatos")
        escribe("Texto", "Solo esta semana.")
        busca("Así se verá")
        foto("anuncio-nuevo")
        publica()
        assertTrue(todo().espacios.size == 1)
        val e = todo().espacios.single()
        assertEquals(listOf("2026-10-12", "2026-10-18", Publica.PUBLICADO), listOf(e.desde, e.hasta, e.estado))
        ir("espacio/soho")
        escribe("Título", "Otro anunciante")
        busca("ya es de Feria de zapatos")
        r.onNode(hasText("Publicar") and hasClickAction()).assertIsNotEnabled()
        foto("anuncio-ocupado")
    }

    @Test
    fun un_pin_y_una_parada_se_ven_antes_de_publicar() {
        abre("espacio/soho?tipo=PIN")
        elige("Local: escoge uno", local)
        busca("Así se verá")
        foto("pin-vista")
        ir("espacio/soho?tipo=PARADA")
        elige("Local: escoge uno", local)
        busca("Así se verá")
        veo("Anuncio")
        ir("espacio/soho?tipo=PATROCINIO")
        escribe("¿Quién lo presenta?", "Banco Uno")
        toca("Ropa")
        busca("Presentado por Banco Uno")
    }

    @Test
    fun publicar_cada_tipo() {
        abre("publicacion/soho/EMPLEO")
        veo("Requisitos")
        escribe("Puesto", "Cajero")
        busca("Falta el contacto")
        busca("Contacto")
        escribe("Contacto", "200-0000")
        busca("Así se verá")
        foto("empleo-nuevo")
        publica()
        assertTrue(todo().publicaciones.size == 1)
        assertEquals("2026-11-13", todo().publicaciones.single().hasta)

        ir("publicacion/soho/DISPONIBLE")
        escribe("Nombre del espacio", "Local 24")
        escribe("Metros cuadrados", "45")
        busca("Toca en el plano dónde está")
        foto("disponible-nuevo")
        ir("publicacion/soho/BENEFICIO")
        escribe("Beneficio", "10 % los martes")
        busca("Faltan las condiciones")
        escribe("Condiciones", "Con tarjeta de crédito.")
        busca("Así se verá")
        foto("beneficio-nuevo")
        ir("publicacion/soho/FAVORITOS")
        elige("Local: escoge uno", local)
        escribe("Título del aviso", "Llegó lo nuevo")
        busca("Probarlo en este teléfono")
        foto("aviso-nuevo")
        ir("publicaciones/EMPLEO")
        enSoho()
        veo("Cajero")
        foto("empleos")
        toca("Terminar")
        espera { todo().publicaciones.single().estado == Publica.TERMINADO }
    }

    @Test
    fun una_campana_espera_su_autorizacion() {
        abre("campana/soho")
        escribe("Nombre", "Gana un viaje")
        busca("Falta confirmar la autorización")
        r.onNode(hasText("Publicar") and hasClickAction()).assertIsNotEnabled()
        foto("campana-nueva")
        busca("Número de la autorización")
        escribe("Número de la autorización", "JCJ-123")
        toca("Tengo la autorización")
        publica()
        assertTrue(todo().campanas.size == 1)
        // el aviso de arriba tapa los malls unos segundos
        r.waitUntil(10_000) { r.onAllNodesWithText("Publicada.").fetchSemanticsNodes().isEmpty() }
        ir("campanas")
        enSoho()
        foto("campanas")
        toca("Exportar boletos")
        veo("Todavía no hay boletos")
    }

    @Test
    fun paquete_de_apertura() {
        abre("apertura")
        enSoho()
        elige("Local: escoge uno", local)
        busca("Crear el paquete")
        foto("apertura")
        toca("Crear el paquete")
        espera { todo().espacios.size == 2 && todo().publicaciones.size == 1 }
        veo("Destacados y anuncios")
        ir("apertura")
        enSoho()
        elige("Local: escoge uno", local)
        busca("ya es de")
    }

    @Test
    fun codigos_usados_pasan_a_un_cobro_una_sola_vez() {
        val l = runBlocking { t.mapas.mall("soho").locales.first() }
        fun codigo(id: String, dia: String) =
            FondoMovimiento(
                id,
                l.id,
                "soho",
                "CODIGO",
                50,
                Instant.parse("${dia}T15:00:00Z").toEpochMilli(),
                "Código usado",
                id,
            )
        runBlocking {
            val q = t.lab.piezas.db.q()
            listOf(codigo("a", "2026-09-03"), codigo("b", "2026-09-30"), codigo("c", "2026-10-02")).forEach {
                q.anota(it)
            }
        }
        abre("cobros")
        veo("2 códigos en septiembre")
        veo("Se cobra cuando termine el mes")
        foto("codigos")
        toca("Pasarlo a un cobro")
        veo("2 códigos usados en septiembre")
        ir("cobros")
        veo("Se cobra cuando termine el mes")
        assertFalse(hay("Pasarlo a un cobro"))
    }

    @Test
    fun reportes_con_datos_de_ejemplo() {
        abre("reporte")
        veo("Todavía no hay visitas que contar")
        runBlocking { t.lab.cargaEjemplos(listOf(primero)) }
        ir("reporte")
        veo("Fichas vistas")
        assertTrue(hay("EJEMPLO"))
        foto("reporte-mall")
        busca("Lo que no encuentran")
        foto("reporte-mall-2")
        ir("estudio")
        veo("Exportar")
        foto("estudio")
    }

    @Test
    fun hoy_pide_aprobar_fichas_fotos_y_reportes() {
        val l = runBlocking { t.mapas.mall("soho").locales.first() }
        runBlocking {
            val p = t.lab.piezas.db.p()
            p.guarda(
                FichaLocal(l.id, "soho", "Ropa para toda la familia.", "50760000000", "tienda", Revision.REVISION, 1)
            )
            p.guarda(FotoLocal("f", l.id, "soho", false, 0, Revision.REVISION, 2))
            val b = Bitmap.createBitmap(800, 500, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF4477AA.toInt()) }
            val jpg = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
            t.imagenes.guardar("${l.id}/f.jpg", jpg)
            t.lab.piezas.db.q().guardaResenas(listOf(Resena("r", l.id, "soho", "u", "ana", 1, "Texto ofensivo", 1)))
            p.anota(Reporte("RESENA", "r", l.id, "soho", "Insulta", "u2", 1))
        }
        abre()
        veo("Hay 3 cosas por atender")
        veo("cambió su ficha")
        foto("hoy-ficha")
        toca("Aprobar")
        veo("Hay 2 cosas por atender")
        toca("Aprobar")
        veo("Reportaron una reseña")
        foto("hoy-reportado")
        toca("Quitarla")
        veo("Todo al día")
    }
}
