package com.rutamall.nucleo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import com.rutamall.nucleo.avisos.elegirAvisos
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.cuenta.ErrorCuenta
import com.rutamall.nucleo.datos.Ajustes
import com.rutamall.nucleo.datos.AvisoVisto
import com.rutamall.nucleo.datos.BaseDatos
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.EventoDia
import com.rutamall.nucleo.datos.MiLocal
import com.rutamall.nucleo.datos.Precio
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.SumaEvento
import com.rutamall.nucleo.datos.Suscripcion
import com.rutamall.nucleo.datos.TipoEspacio
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.datos.dias
import com.rutamall.nucleo.datos.fotoLigera
import com.rutamall.nucleo.datos.hora
import com.rutamall.nucleo.datos.porSeccion
import com.rutamall.nucleo.medicion.Evento
import com.rutamall.nucleo.medicion.Medicion
import com.rutamall.nucleo.medicion.Reportes
import com.rutamall.nucleo.pantallas.inicio.BuscarModelo
import com.rutamall.nucleo.rutas.Lugar
import com.rutamall.nucleo.rutas.Rutas
import com.rutamall.nucleo.rutas.paradaSugerida
import com.rutamall.nucleo.servidor.Servidor
import com.rutamall.nucleo.ui.comun.hace
import com.rutamall.nucleo.vitrina.Vitrina
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBitmapFactory

/** Reglas de las piezas que se venden y de la medición. */
@Config(application = android.app.Application::class)
class PiezasTest : ConTextos() {
    private val c = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val config: Configuracion = File("../data/v1/config.json").readText().let { Configuracion.leer(it, it) }
    private val limites = config.limites
    private val hoy = LocalDate.of(2026, 10, 15)

    private fun aviso(id: String, local: String, desde: String = "2026-10-10") =
        Publicacion(id, "m", TipoPublicacion.FAVORITOS, local, "t $id", desde = desde, hasta = "2026-10-20")

    private fun visto(id: String, local: String, dia: Int) =
        AvisoVisto(id, local, LocalDateTime.of(2026, 10, dia, 12, 0).atZone(ZONA_PANAMA).toInstant().toEpochMilli())

    private fun elige(l: List<Publicacion>, vistos: List<AvisoVisto> = emptyList(), hora: Int = 10) =
        elegirAvisos(l, setOf("a", "b", "c"), vistos, hoy.atTime(hora, 0), limites).map { it.id }

    @Test
    fun `los avisos respetan horario y limites`() {
        val l = listOf(aviso("1", "a"), aviso("2", "b", "2026-10-11"), aviso("3", "c", "2026-10-12"))
        assertEquals("dos por semana", listOf("1", "2"), elige(l))
        assertEquals("muy temprano", emptyList<String>(), elige(l, hora = 8))
        assertEquals("a las 8 p. m. ya no", emptyList<String>(), elige(l, hora = 20))
        assertEquals("a las 9 a. m. sí", listOf("1", "2"), elige(l, hora = 9))
        assertEquals("sin repetir", listOf("2"), elige(l, listOf(visto("1", "a", 14))))
        assertEquals("solo favoritos", emptyList<String>(), elige(listOf(aviso("4", "otro"))))
        assertEquals(
            "uno al mes por local",
            emptyList<String>(),
            elige(listOf(aviso("5", "a")), listOf(visto("1", "a", 2))),
        )
        assertEquals("dos del mismo local", listOf("1"), elige(listOf(aviso("1", "a"), aviso("6", "a"))))
    }

    @Test
    fun `la parada sugerida casi no desvia y nunca es el destino`() {
        val m = mall("albrook")
        val r = Rutas(m)
        val piso = m.locales.filter { it.piso == m.locales[0].piso }
        val de = Lugar.de(piso.first())
        val a = Lugar.de(piso.last())
        val todas =
            m.locales.map {
                Espacio(it.id, m.id, TipoEspacio.PARADA, localId = it.id, titulo = it.name, desde = "", hasta = "")
            }
        val p = paradaSugerida(m, r, de, a, todas, 30, false)!!
        assertTrue(p.desvioMetros in 0..30)
        assertTrue(p.espacio.localId != a.localId && p.espacio.localId != de.localId)
        val solo = { id: String? -> paradaSugerida(m, r, de, a, todas.filter { it.localId == id }, 30, false) }
        assertNull("el destino no se sugiere", solo(a.localId))
        val lejos = m.locales.first { l -> l.piso != de.piso }
        assertNull("en otro piso no está de camino", solo(lejos.id))
    }

    @Test
    fun `el reporte del local compara y calla las cifras chicas`() {
        fun e(hace: Long, n: Int) = EventoDia(hoy.minusDays(hace).toString(), "m", "VIO_LOCAL", "a", "", n)
        val l = Reportes.delLocal(listOf(e(0, 8), e(6, 7), e(7, 20), e(20, 3), e(40, 9)), hoy, 10)
        val semana = l.single { it.tipo == "VIO_LOCAL" && it.dias == 7 }
        assertEquals(15L to 20L, semana.ahora to semana.antes)
        val mes = l.single { it.tipo == "VIO_LOCAL" && it.dias == 30 }
        assertEquals(38L, mes.ahora)
        assertNull("9 es menos de 10", mes.antes)
        assertNull(l.first { it.tipo == "LLEGO" }.ahora)
    }

    @Test
    fun `lo buscado pocas veces no se muestra`() {
        fun s(t: String, clave: String, n: Long) = SumaEvento("2026-10", "m", t, "", clave, n)
        val l =
            Reportes.sinRaros(
                listOf(s("BUSCO_SIN", "sushi", 12), s("BUSCO_SIN", "maria perez", 1), s("BUSCO_SIN", "x y", 2)),
                10,
            )
        assertEquals(setOf("sushi" to 12L, "" to 3L), l.map { it.clave to it.cuantos }.toSet())
    }

    @Test
    fun `lo que se busca no guarda telefonos ni correos`() {
        assertEquals("farmacia", Medicion.limpio(" Farmacia "))
        assertNull(Medicion.limpio("6123-4567"))
        assertNull(Medicion.limpio("yo@correo"))
        assertNull(Medicion.limpio("ab"))
        assertEquals(30, Medicion.limpio("a".repeat(80))!!.length)
    }

    @Test
    fun `no se cuenta nada sin permiso y al quitarlo se borra`() = runBlocking {
        val db = BaseDatos.memoria(c)
        val aj = Ajustes(c)
        aj.cambia { it.copy(mallId = "metromall", medir = null) }
        val alcance = CoroutineScope(Dispatchers.Unconfined)
        var encendida = setOf(Funcion.MEDICION)
        val m = Medicion(db, aj, RelojFalso(hoy.atTime(15, 0)), alcance) { encendida }
        m.anota(Evento.VIO_LOCAL, "a")
        assertTrue(db.p().eventos().isEmpty())
        m.acepta(true)
        repeat(3) { m.anota(Evento.VIO_LOCAL, "a") }
        espera { db.p().eventos().sumOf { it.cuantos } == 6 }
        val l = db.p().eventos()
        assertEquals(3, l.single { it.tipo == "VIO_LOCAL" }.cuantos)
        assertEquals("15", l.single { it.tipo == "HORA" }.clave)
        encendida = emptySet()
        m.anota(Evento.VIO_LOCAL, "a")
        assertEquals(6, db.p().eventos().sumOf { it.cuantos })
        m.acepta(false)
        espera { db.p().eventos().isEmpty() }
        db.close()
    }

    private suspend fun espera(si: suspend () -> Boolean) = withTimeout(5_000) { while (!si()) delay(20) }

    @Test
    fun `la foto sale liviana derecha y sin ubicacion`() {
        val grande = Bitmap.createBitmap(3000, 1000, Bitmap.Config.ARGB_8888)
        val f = File(c.cacheDir, "f.jpg")
        f.outputStream().use { grande.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        ExifInterface(f).apply {
            setLatLong(8.98, -79.55)
            setAttribute(ExifInterface.TAG_MODEL, "Telefono")
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            saveAttributes()
        }
        val lista = fotoLigera(f.readBytes())
        val x = ExifInterface(lista.inputStream())
        assertNull(x.latLong)
        assertNull(x.getAttribute(ExifInterface.TAG_MODEL))
        val b = BitmapFactory.decodeByteArray(lista, 0, lista.size)
        assertTrue("${b.width}x${b.height}", b.height <= 1600 && b.height > b.width)
        ShadowBitmapFactory.setAllowInvalidImageData(false)
        assertThrows(IOException::class.java) { fotoLigera("no es una foto".toByteArray()) }
    }

    @Test
    fun `lo apagado no llega a la vitrina`() {
        fun e(t: TipoEspacio) = Espacio(t.name, "m", t, "", "a", "t", desde = "", hasta = "")
        fun p(t: TipoPublicacion) = Publicacion(t.name, "m", t, titulo = "t", desde = "", hasta = "")
        val todo = Vitrina(TipoEspacio.entries.map(::e), TipoPublicacion.entries.map(::p))
        assertEquals(Vitrina(), todo.sinApagados(emptySet()))
        val solo = todo.sinApagados(setOf(Funcion.DESTACADOS, Funcion.EMPLEOS))
        assertEquals(
            setOf(TipoEspacio.CATEGORIA, TipoEspacio.PIN, TipoEspacio.NUEVO),
            solo.espacios.map { it.tipo }.toSet(),
        )
        assertEquals(1, solo.empleos.size)
        assertTrue(solo.avisos.isEmpty())
    }

    @Test
    fun `el destacado va primero pero no por encima del nombre exacto`() {
        val m = mall("metromall")
        val l = m.locales.take(4).map { BuscarModelo.Hallado(it, null) }
        val e = Espacio("e", m.id, TipoEspacio.CATEGORIA, "ROPA", l[2].local.id, "t", desde = "", hasta = "")
        val con = BuscarModelo.conPrimero(l, e, "")
        assertEquals(l[2].local, con.first().local)
        assertEquals(e, con.first().anuncio)
        assertEquals(4, con.size)
        assertEquals(l, BuscarModelo.conPrimero(l, e, l[0].local.name.lowercase()))
        assertEquals("si no está en la lista no se agrega", l.take(2), BuscarModelo.conPrimero(l.take(2), e, ""))
    }

    @Test
    fun `la lista de precios junta cada seccion`() {
        fun p(n: String, s: String, o: Int) =
            Precio(n, "l", "m", n, 100, "u", "L", 0, oficial = true, seccion = s, orden = o)
        val l = listOf(p("a", "Tacos", 1), p("b", "", 2), p("c", "Bebidas", 3), p("d", "Tacos", 4)).porSeccion()
        assertEquals(listOf("b", "a", "d", "c"), l.map { it.id })
    }

    @Test
    fun `el plan limita las ofertas nuevas del mes pero deja editar`() = runBlocking {
        val db = BaseDatos.memoria(c)
        val reloj = RelojFalso(hoy.atTime(9, 0))
        val s = Servidor(c, "", "")
        val planes =
            listOf(Configuracion.Plan("basico", "Básico", 0, promosMes = 1), Configuracion.Plan("pro", "Pro", 100))
        val m = MiLocal(db, s, reloj) { config.copy(planes = planes) }
        fun o(id: String) =
            Promo(id, "a", "m", "t", "", "REGALO", 0, 0, reloj.millis(), reloj.millis() + 1000, true, "u")
        m.publicar(o("1"))
        m.publicar(o("1").copy(titulo = "otra"))
        val e = assertThrows(ErrorCuenta::class.java) { runBlocking { m.publicar(o("2")) } }
        assertTrue(e.message, e.message!!.contains("1"))
        db.q().guarda(Suscripcion("a", "m", "pro", "2026-10-01", "2026-11-01"))
        m.publicar(o("2"))
        assertEquals(2, db.q().promosDe("a").first().size)
        db.close()
    }
}
