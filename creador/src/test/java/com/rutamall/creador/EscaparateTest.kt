package com.rutamall.creador

import androidx.compose.foundation.layout.size
import com.rutamall.creador.oficina.BoletoVisto
import com.rutamall.creador.oficina.EnVenta
import com.rutamall.creador.oficina.Estudio
import com.rutamall.creador.oficina.Pendiente
import com.rutamall.creador.oficina.ReporteMall
import com.rutamall.creador.oficina.paqueteApertura
import com.rutamall.creador.pantallas.comercial.csvBoletos
import com.rutamall.creador.pantallas.comercial.titulo
import com.rutamall.creador.pantallas.malls.estado
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.cuenta.ErrorCuenta
import com.rutamall.nucleo.datos.Boleto
import com.rutamall.nucleo.datos.Campana
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.EventoDia
import com.rutamall.nucleo.datos.Factura
import com.rutamall.nucleo.datos.FichaLocal
import com.rutamall.nucleo.datos.FotoLocal
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.Reporte
import com.rutamall.nucleo.datos.Resena
import com.rutamall.nucleo.datos.Revision
import com.rutamall.nucleo.datos.TipoEspacio
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.datos.Usuario
import com.rutamall.nucleo.medicion.Evento
import com.rutamall.nucleo.vitrina.vitrinaDe
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Las reglas de lo que se vende y se publica, sin servidor. Las mismas con servidor se prueban en prueba.sql. */
class EscaparateTest : Maqueta() {
    private val e
        get() = t.escaparate

    private val p
        get() = t.lab.piezas.db.p()

    private fun espacio(id: String, desde: String, hasta: String, tipo: TipoEspacio = TipoEspacio.INICIO) =
        Espacio(id, "soho", tipo, titulo = "Anunciante $id", desde = desde, hasta = hasta)

    private fun niega(b: suspend () -> Unit) = assertThrows(ErrorCuenta::class.java) { runBlocking { b() } }.message

    @Test
    fun el_mismo_espacio_no_se_vende_dos_veces() = runBlocking {
        val a = espacio("a", "2026-10-12", "2026-10-18")
        e.guarda(a)
        // un borrador ya aparta su lugar, aunque solo se toquen un día
        assertEquals(
            "Ese espacio ya está ocupado en esas fechas.",
            niega { e.guarda(espacio("b", "2026-10-18", "2026-10-25")) },
        )
        e.guarda(espacio("b", "2026-10-19", "2026-10-25"))
        e.guarda(espacio("c", "2026-10-12", "2026-10-18").copy(mallId = "metromall"))
        // al terminar queda libre
        e.guarda(a.copy(estado = Publica.TERMINADO))
        e.guarda(espacio("d", "2026-10-12", "2026-10-18"))
        // lo de ejemplo no ocupa lugar ni sale en la lista de los dueños
        p.guarda(espacio("x", "2026-11-02", "2026-11-08").copy(demo = true, estado = Publica.PUBLICADO))
        e.guarda(espacio("y", "2026-11-02", "2026-11-08"))
        assertEquals(setOf("a", "b", "c", "d", "y"), e.todo().espacios.map { it.id }.toSet())
        assertEquals("d", e.todo().cruce(espacio("z", "2026-10-13", "2026-10-13"))?.id)
    }

    @Test
    fun solo_se_borran_los_borradores() = runBlocking {
        val a = espacio("a", "2026-10-12", "2026-10-18").copy(imagen = true)
        e.guarda(a, byteArrayOf(1, 2, 3))
        val f = t.imagenes.archivo("anuncios/a.jpg")
        assertTrue(f.exists())
        e.borra(a)
        assertFalse(f.exists())
        val b = espacio("b", "2026-10-12", "2026-10-18").copy(estado = Publica.PUBLICADO)
        e.guarda(b)
        e.borra(b)
        assertEquals(listOf("b"), e.todo().espacios.map { it.id })
    }

    @Test
    fun un_aviso_a_favoritos_por_local_y_mes() = runBlocking {
        fun aviso(id: String, desde: String) =
            Publicacion(
                id,
                "soho",
                TipoPublicacion.FAVORITOS,
                "l",
                "Hola",
                desde = desde,
                hasta = desde,
                estado = Publica.PUBLICADO,
            )
        e.guarda(aviso("a", "2026-10-01"))
        assertEquals("Ese local ya mandó su aviso de este mes.", niega { e.guarda(aviso("b", "2026-10-31")) })
        e.guarda(aviso("a", "2026-10-02")) // corregir el mismo no cuenta
        e.guarda(aviso("b", "2026-10-31").copy(estado = Publica.BORRADOR))
        e.guarda(aviso("b", "2026-11-01"))
    }

    private val campana =
        Campana("k", "soho", "Gana", desde = "2026-10-01", hasta = "2026-10-31", centavosBoleto = 2_000)

    @Test
    fun una_campana_no_se_publica_sin_autorizacion() = runBlocking {
        e.guarda(campana)
        val lista = campana.copy(estado = Publica.PUBLICADO)
        assertTrue("Junta" in niega { e.guarda(lista.copy(permiso = "JCJ-1")) }!!)
        assertTrue("número" in niega { e.guarda(lista.copy(autorizada = true)) }!!)
        e.guarda(lista.copy(autorizada = true, permiso = "JCJ-1"))
        assertEquals(Publica.PUBLICADO, e.todo().campanas.single().estado)
    }

    @Test
    fun los_boletos_se_exportan_y_las_reglas_no_cambian_despues() = runBlocking {
        val k = campana.copy(estado = Publica.PUBLICADO, autorizada = true, permiso = "JCJ-1")
        e.guarda(k)
        val q = t.lab.piezas.db.q()
        q.guarda(Usuario("u", "ana", "ana@example.com", creado = 0))
        q.guarda(Factura("f", "u", "l", "soho", "=Café", 4_550, "2026-10-14", null, "h", null, "APROBADA", creado = 1))
        p.anota(Boleto("k", "f", "u", k.boletos(4_550), 1))
        val l = e.boletos(k)
        assertEquals(listOf(BoletoVisto("ana", "ana@example.com", "=Café", "2026-10-14", 4_550, 2)), l)
        val texto = csvBoletos(l)
        assertTrue(texto, "\"ana\",\"ana@example.com\",\"'=Café\",\"2026-10-14\",\"45.50\",\"2\"\r\n" in texto)
        assertTrue("reglas" in niega { e.guarda(k.copy(centavosBoleto = 1_000)) }!!)
        e.guarda(k.copy(nombre = "Gana más"))
    }

    @Test
    fun el_paquete_de_apertura_dura_lo_configurado() = runBlocking {
        val l = t.mapas.mall("soho").locales.first()
        val a = paqueteApertura(listOf("1", "2", "3"), "soho", l, LocalDate.parse("2026-10-20"), 14, "Abrimos", "")
        listOf(a.destacado, a.insignia).forEach { e.guarda(it) }
        e.guarda(a.aviso)
        assertEquals(setOf("2026-11-02"), e.todo().espacios.map { it.hasta }.toSet())
        assertEquals(l.categoria.name, a.destacado.clave)
        assertEquals(l.id, a.insignia.localId)
    }

    @Test
    fun lo_que_manda_el_local_se_ve_solo_si_se_aprueba() = runBlocking {
        val fotos = t.lab.piezas.fichas.imagenes
        fun f(id: String, logo: Boolean, estado: Revision) = FotoLocal(id, "l", "soho", logo, 0, estado, 1)
        p.guarda(FichaLocal("l", "soho", "Vieja", estado = Revision.APROBADA, fecha = 1))
        p.guarda(FichaLocal("l", "soho", "Nueva", estado = Revision.REVISION, fecha = 2))
        p.guardaFotos(listOf(f("viejo", true, Revision.APROBADA), f("nuevo", true, Revision.REVISION)))
        fotos.guardar("l/viejo.jpg", byteArrayOf(1))
        p.anota(Reporte("RESENA", "r", "l", "soho", "Ofende", "u1", 1))
        p.anota(Reporte("RESENA", "r", "l", "soho", "", "u2", 2))
        t.lab.piezas.db.q().guardaResenas(listOf(Resena("r", "l", "soho", "u3", "ana", 1, "Muy malo", 1)))

        val l = t.oficina.pendientes()
        assertEquals(3, l.size)
        val r = l.filterIsInstance<Pendiente.Reportado>().single()
        assertEquals(listOf(2, "Muy malo", "ana"), listOf(r.personas, r.texto, r.autor))
        l.forEach { t.oficina.decide(it, it !is Pendiente.Reportado) }
        assertEquals(0, t.oficina.pendientes().size)
        assertEquals("Nueva", p.fichas("l").first().single().descripcion)
        assertEquals(listOf("nuevo"), p.fotos("l").first().map { it.id })
        assertFalse(fotos.archivo("l/viejo.jpg").exists())
        assertNull("se quitó la reseña", p.resena("r"))
    }

    @Test
    fun los_reportes_callan_las_cifras_pequenas() = runBlocking {
        val m = t.mapas.mall("soho")
        val (a, b) = m.locales
        fun ev(t: Evento, n: Int, local: String = "", clave: String = "") =
            EventoDia("2026-10-14", "soho", t.name, local, clave, n)
        p.guardaEventos(
            listOf(
                ev(Evento.VIO_LOCAL, 40, a.id),
                ev(Evento.BUSCO, 25, a.id),
                ev(Evento.BUSCO, 9, b.id),
                ev(Evento.BUSCO_SIN, 12, clave = "veterinaria"),
                ev(Evento.BUSCO_SIN, 3, clave = "algo muy raro"),
                ev(Evento.HORA, 30, clave = "12"),
                ev(Evento.HORA, 2, clave = "20"),
            )
        )
        val l = e.eventos(LocalDate.parse("2026-10-01"), LocalDate.parse("2026-10-31"))
        val r = ReporteMall(l, m, 10)
        assertEquals(listOf(a.name to 25L), r.buscados.filas)
        assertEquals(1, r.buscados.pequenas)
        assertEquals(listOf("veterinaria" to 12L), r.sinEncontrar.filas)
        assertEquals(listOf(30L, null), listOf(r.horas[12], r.horas[20]))
        assertNull(r.llegadas)
        val texto = r.csv("Octubre")
        assertFalse(texto, "raro" in texto || b.name in texto)
        val filas = Estudio.filas(l, listOf(m), 10)
        val f = filas.single { it.categoria == a.categoria.titulo }
        assertEquals("2026-10", f.mes)
        assertEquals(40L, f.cifras[0])
        assertFalse("no nombra locales", a.name in Estudio.csv(filas, 10))
    }

    @Test
    fun los_ejemplos_llenan_todas_las_piezas_y_se_borran_completos() = runBlocking {
        val z = t.lab.piezas
        t.lab.cargaEjemplos(listOf("soho"))
        Funcion.entries.forEach { t.lab.config.fuerza(it.clave, true) }
        z.ajustes.cambia { it.copy(mallId = "soho") }
        val v = vitrinaDe(z.db, flowOf("soho"), flowOf(Funcion.entries.toSet()), z.reloj).first()
        assertEquals(TipoEspacio.entries.toSet(), v.espacios.map { it.tipo }.toSet())
        assertEquals(TipoPublicacion.entries.toSet(), v.publicaciones.map { it.tipo }.toSet())
        assertEquals(1, v.campanas.size)
        assertTrue(
            (v.espacios.map { it.demo } + v.publicaciones.map { it.demo } + v.campanas.map { it.demo }).all { it }
        )
        val fotos = p.fotosDeEjemplo().map { z.fichas.imagenes.archivo(Imagenes.deFoto(it)) }
        assertTrue(fotos.size >= 15 && fotos.all { it.exists() })
        assertEquals("los dueños no los ven como suyos", EnVenta(), e.todo())
        t.lab.borraEjemplos()
        assertTrue(fotos.none { it.exists() })
        assertEquals(0, p.todosLosEspacios().first().size + p.todasLasPublicaciones().first().size)
        assertEquals(0, p.eventos().size)
    }
}
