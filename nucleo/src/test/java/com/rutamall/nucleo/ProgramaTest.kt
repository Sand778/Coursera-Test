package com.rutamall.nucleo

import androidx.test.core.app.ApplicationProvider
import com.rutamall.nucleo.cuenta.*
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.servidor.Servidor
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Reloj que se puede adelantar: así se prueba el 1 de enero sin esperar. */
class RelojFalso(var t: LocalDateTime) : Clock() {
    override fun getZone(): ZoneId = ZONA_PANAMA

    override fun withZone(z: ZoneId) = this

    override fun instant(): Instant = t.atZone(ZONA_PANAMA).toInstant()
}

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class ProgramaTest {
    private val c = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val db = BaseDatos.memoria(c)
    private val q = db.q()
    private val reloj = RelojFalso(LocalDateTime.of(2026, 11, 10, 12, 0))
    private val p = Programa(db, Servidor(c, "", ""), reloj) { REGLA_ACTUAL }
    private val metro = mall("metromall")
    private val tienda = metro.locales.first { it.name.contains("Tacontento", true) }
    private val otra = metro.locales.first { it.id != tienda.id }

    /** Solo suman las tiendas aliadas. */
    @Before
    fun aliada() = runBlocking {
        q.guarda(Comercio("t", "due", tienda.id, "metromall", tienda.name, "6000-0000", "APROBADO", 1))
    }

    @After fun cierra() = db.close()

    private fun leido(cent: Long) =
        LectorFactura.Datos(cent, listOf(cent), LocalDate.of(2026, 11, 10), "F-1", null, "TACONTENTO")

    private suspend fun compra(cent: Long, n: String = "F-1", fecha: LocalDate = reloj.t.toLocalDate()) =
        p.registrarFactura("u", tienda, "metromall", cent, fecha, n, leido(cent).copy(fecha = fecha), null)

    private suspend fun saldo() = q.saldo("u", reloj.t.year.toString())

    private fun falla(texto: String, b: suspend () -> Unit) {
        try {
            runBlocking { b() }
            fail("debía fallar: $texto")
        } catch (e: ErrorPuntos) {
            assertTrue(e.message, e.message!!.contains(texto))
        }
    }

    @Test
    fun `la misma factura con el numero mal leido espera revision`() = runBlocking {
        compra(2550, "0000048213")
        val f = compra(2550, "00000482")
        assertEquals("REVISION", f.estado)
        assertEquals(2550, saldo())
        assertEquals("APROBADA", compra(2551, "00000482").estado)
    }

    @Test
    fun `la compra suma un punto por centavo y no se repite`() {
        runBlocking {
            val f = compra(2550)
            assertEquals("APROBADA", f.estado)
            assertEquals(2550, saldo())
        }
        falla("ya fue registrada") { compra(2550) }
    }

    @Test
    fun `una factura que no coincide espera al comercio`() = runBlocking {
        val f = p.registrarFactura("u", tienda, "metromall", 90_00, reloj.t.toLocalDate(), "X9", leido(20_00), null)
        assertEquals("REVISION", f.estado)
        assertEquals(0, saldo())
        p.revisar(f, true)
        assertEquals(9000, saldo())
        p.revisar(f, true)
        assertEquals("aprobar dos veces no duplica", 9000, saldo())
    }

    @Test
    fun `canje descuenta se valida una vez y en caja sale el cobro`() {
        runBlocking {
            compra(12_345)
            val k = p.canjearPuntos("u", 10_000)
            assertEquals(1000L, k.valor)
            assertEquals(2345, saldo())
            assertTrue(p.validar(k.codigo.lowercase(), tienda, "metromall", 25_00).mensaje.contains("Cobra $15.00"))
            falla("ya se usó") { p.validar(k.codigo, tienda, "metromall", 0) }
        }
        falla("suficientes") { p.canjearPuntos("u", 3000) }
        falla("1,000") { p.canjearPuntos("u", 1500) }
    }

    @Test
    fun `codigo sin usar devuelve los puntos`() = runBlocking {
        compra(5000)
        p.canjearPuntos("u", 5000)
        assertEquals(0, saldo())
        reloj.t = reloj.t.plusHours(25)
        p.ponerAlDia("u")
        assertEquals(5000, saldo())
        p.ponerAlDia("u")
        assertEquals(5000, saldo())
    }

    @Test
    fun `el 1 de enero reinicia y crea cupones hasta el 30 de abril`() {
        runBlocking {
            reloj.t = LocalDateTime.of(2026, 12, 31, 23, 50)
            for (i in 1..5) q.guarda(Movimiento("m$i", "u", 10_000, "2026-0$i-02T10:00:00", "COMPRA", "x"))
            p.canjearPuntos("u", 10_000) // vence al filo del año
            reloj.t = LocalDateTime.of(2027, 1, 1, 0, 1)
            p.ponerAlDia("u")
            assertEquals(0, saldo())
            val cu = q.cupones("u").first()
            assertEquals(listOf(50), cu.map { it.porcentaje })
            assertEquals("2027-04-30", cu[0].vence)
            p.ponerAlDia("u")
            assertEquals("no se duplica", 1, q.cupones("u").first().size)
            assertEquals(50_000L, q.cierresNuevos("u", 1000).first().single().sobrante)
            reloj.t = LocalDateTime.of(2027, 4, 30, 20, 0)
            val k = p.usarCupon("u", cu[0].id)
            assertEquals("mismo código si se pide otra vez", k.id, p.usarCupon("u", cu[0].id).id)
            assertTrue(p.validar(k.codigo, otra, "metromall", 40_00).mensaje.contains("Cobra $20.00"))
            assertNotNull(q.cupon(cu[0].id)!!.usado)
        }
        falla("ya se usó") { p.usarCupon("u", q.cupones("u").first()[0].id) }
    }

    @Test
    fun `cupon vencido en mayo`() {
        runBlocking { q.guarda(Cupon("c", "u", 10, 2026, "2027-04-30")) }
        reloj.t = LocalDateTime.of(2027, 5, 1, 0, 0)
        falla("30 de abril") { p.usarCupon("u", "c") }
    }

    @Test
    fun `promo solo sirve en su tienda y con minimo`() {
        val pr = Promo("p", tienda.id, "metromall", "2x1", "", "DOS_POR_UNO", 0, 1000, 0, Long.MAX_VALUE, true, "due")
        runBlocking { q.guarda(pr) }
        val k = runBlocking { p.usarPromo("u", pr) }
        falla("otra tienda") { p.validar(k.codigo, otra, "metromall", 5000) }
        falla("mínima") { p.validar(k.codigo, tienda, "metromall", 500) }
        runBlocking { assertTrue(p.validar(k.codigo, tienda, "metromall", 5000).mensaje.contains("2x1")) }
        falla("ejemplo") { p.usarPromo("u", pr.copy(id = "z", demo = true)) }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class CuentasTest {
    private val c = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val db = BaseDatos.memoria(c)
    private val aj = Ajustes(c)
    private val z = Cuentas(db, aj, Servidor(c, "", ""))

    @After fun cierra() = db.close()

    private fun falla(b: suspend () -> Unit) {
        try {
            runBlocking { b() }
            fail()
        } catch (_: ErrorCuenta) {}
    }

    @Test
    fun `registro entrada y borrado`() {
        runBlocking {
            z.registrar("Ana_1", "Ana@Correo.com", "clave1234")
            val u = z.actual.first()!!
            assertEquals("ana@correo.com", u.correo)
            assertFalse(u.hash.contains("clave"))
            z.salir()
            assertNull(z.actual.first())
        }
        falla { z.entrar("ana@correo.com", "otra12345") }
        falla { z.registrar("otro", "ana@correo.com", "clave1234") }
        falla { z.registrar("ANA_1", "b@correo.com", "clave1234") }
        falla { z.registrar("bo", "b@correo.com", "clave1234") }
        falla { z.registrar("bob", "b@correo", "clave1234") }
        falla { z.registrar("bob", "b@correo.com", "corta1") }
        falla { z.registrar("bob", "b@correo.com", "sinnumeros") }
        runBlocking {
            z.entrar("ana_1", "clave1234")
            assertEquals("Ana_1", z.actual.first()!!.usuario)
            z.cambiarNombre("Anita")
            assertEquals("Anita", z.actual.first()!!.usuario)
            z.borrar()
            assertNull(z.actual.first())
            assertNull(db.q().usuarioPor("ana@correo.com"))
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class ActualizarTest {
    private val c = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val red = HashMap<String, ByteArray>()

    private fun mapas() = Mapas(c, "x/") { red[it.removePrefix("x/")] ?: throw java.io.FileNotFoundException(it) }

    private fun sha(b: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    private fun publica(bueno: Boolean = true) {
        val v = File("../data/v1/soho.json").readText().replace("Cinépolis", "Cine Nuevo").toByteArray()
        val man = File("../data/v1/manifest.json").readText()
        val viejo = json.decodeFromString<Manifiesto>(man)
        val h = viejo.malls.first { it.id == "soho" }.sha256
        red["soho.json"] = v
        red["manifest.json"] =
            man.replace(h, if (bueno) sha(v) else "0".repeat(64))
                .replace("\"${viejo.generated}\"", "\"2030-01-01\"")
                .toByteArray()
    }

    @Test
    fun `baja solo lo que cambio y sobrevive a reinicios`() = runBlocking {
        publica()
        val m = mapas()
        assertEquals(
            Mapas.Resultado.Nuevos(listOf(m.manifiesto.value.malls.first { it.id == "soho" }.name)),
            m.actualizar(),
        )
        assertEquals(Mapas.Resultado.AlDia, m.actualizar())
        assertEquals("2030-01-01", mapas().manifiesto.value.generated)
        assertTrue(mapas().mall("soho").locales.isNotEmpty())
        assertTrue(mapas().mall("albrook").locales.size > 400)
    }

    @Test
    fun `un archivo incompleto o la falta de red no rompen nada`() = runBlocking {
        publica(false)
        val m = mapas()
        val antes = m.manifiesto.value
        assertTrue(m.actualizar() is Mapas.Resultado.Fallo)
        assertEquals(antes, m.manifiesto.value)
        red.clear()
        assertTrue(m.actualizar() is Mapas.Resultado.Fallo)
        red["manifest.json"] = "basura".toByteArray()
        assertTrue(m.actualizar() is Mapas.Resultado.Fallo)
        val r = Mapas(c, "x/") { throw IOException("sin red") }.actualizar()
        assertTrue((r as Mapas.Resultado.Fallo).motivo.contains("conexión"))
    }
}
