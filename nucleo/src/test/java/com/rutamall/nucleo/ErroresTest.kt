package com.rutamall.nucleo

import androidx.test.core.app.ApplicationProvider
import com.rutamall.nucleo.cuenta.Cuentas
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.servidor.Servidor
import com.rutamall.nucleo.servidor.Sincronizador
import com.rutamall.nucleo.ui.cadaMinuto
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.mockwebserver.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Una prueba por cada error de la sección 2 del encargo que vive en la app. E9 está en `MigracionesTest`. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class ErroresTest {
    private val c = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val db = BaseDatos.memoria(c)
    private val q = db.q()
    private val reloj = RelojFalso(LocalDateTime.of(2026, 11, 10, 12, 0))
    private var regla = REGLA_ACTUAL
    private val p = Programa(db, Servidor(c, "", ""), reloj) { regla }
    private val metro = mall("metromall")
    private val aliada = metro.locales[0]
    private val otra = metro.locales[1]

    @After fun cierra() = db.close()

    private suspend fun alia(l: Local) =
        q.guarda(Comercio("c-${l.id}", "due", l.id, "metromall", l.name, "6000-0000", "APROBADO", 1))

    private suspend fun compra(l: Local, cent: Long, n: String): Factura {
        val d = LectorFactura.Datos(cent, listOf(cent), reloj.t.toLocalDate(), n, null, l.name)
        return p.registrarFactura("u", l, "metromall", cent, reloj.t.toLocalDate(), n, d, null)
    }

    private fun falla(texto: String, b: suspend () -> Unit) {
        val x = assertThrows(ErrorPuntos::class.java) { runBlocking { b() } }
        assertTrue(x.message, x.message!!.contains(texto))
    }

    @Test
    fun `E4 el cupon de fin de anio tiene un tope en dinero`() {
        runBlocking {
            q.guarda(Movimiento("m", "u", 5_000, "2026-05-02T10:00:00", "COMPRA", "x"))
            reloj.t = LocalDateTime.of(2027, 1, 2, 9, 0)
            p.ponerAlDia("u")
            val cupon = q.cupones("u").first().single()
            val k = p.usarCupon("u", cupon.id)
            assertEquals("5 % de descuento, hasta $5", k.titulo)
            val m = p.validar(k.codigo, aliada, "metromall", 900_00).mensaje
            assertTrue(m, m.contains("Descuenta $5.00, el máximo") && m.contains("Cobra $895.00"))
        }
    }

    @Test
    fun `E5 solo suman las tiendas aliadas`() {
        runBlocking { alia(aliada) }
        assertEquals("APROBADA", runBlocking { compra(aliada, 10_00, "1") }.estado)
        falla("todavía no participa") { compra(otra, 10_00, "2") }
        regla = regla.copy(soloAliados = false)
        assertEquals("APROBADA", runBlocking { compra(otra, 10_00, "2") }.estado)
    }

    @Test
    fun `E6 el monto que se revisa a mano sale de la configuracion`() = runBlocking {
        alia(aliada)
        assertEquals("$200 justos", "APROBADA", compra(aliada, 200_00, "1").estado)
        val f = compra(aliada, 200_01, "2")
        assertEquals("REVISION", f.estado)
        assertTrue(f.motivo, f.motivo.contains("$200 "))
        regla = regla.copy(revisarDesdeCentavos = 500_00)
        assertEquals("APROBADA", compra(aliada, 300_00, "3").estado)
    }

    @Test
    fun `E7 con auto aprobar apagado toda factura espera al local`() = runBlocking {
        alia(aliada)
        regla = regla.copy(autoAprobar = false)
        assertEquals("REVISION", compra(aliada, 10_00, "1").estado)
        assertEquals(0L, q.saldo("u", "2026"))
    }

    @Test
    fun `E8 una promo que empieza despues aparece sin reiniciar`() = runBlocking {
        val empieza = reloj.millis() + 30_000
        q.guarda(
            Promo("p", "l", "metromall", "x", "", "REGALO", desde = empieza, hasta = empieza * 2, comercioId = "d")
        )
        // la pantalla queda abierta (una sola recolección) mientras pasa el minuto
        var vio = 0
        val lista =
            withTimeoutOrNull(5_000) {
                cadaMinuto(reloj, 40)
                    .flatMapLatest { q.promos(it) }
                    .onEach { if (vio++ == 0) reloj.t = reloj.t.plusMinutes(1) else Unit }
                    .first { it.isNotEmpty() }
            }
        assertTrue("primero no estaba", vio > 1)
        assertEquals("p", lista?.single()?.id)
    }

    @Test
    fun `E10 un comercio que el servidor quita desaparece del telefono`() = runBlocking {
        val http =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest) =
                            MockResponse().setBody("[]").setResponseCode(200)
                    }
                start()
            }
        c.getSharedPreferences("sesion_servidor", 0)
            .edit()
            .putString("refresco", "r")
            .putString("acceso", "a")
            .putLong("vence", Long.MAX_VALUE)
            .commit()
        val s = Servidor(c, "http://127.0.0.1:${http.port}", "publica")
        val aj = Ajustes(c)
        aj.cambia { it.copy(sesion = "u") }
        q.guarda(Comercio("quitado", "u", "l", "metromall", "x", "12345", "APROBADO", 1, sinc = true))
        q.guarda(Comercio("sin-enviar", "u", "l2", "metromall", "x", "12345", "PENDIENTE", 1))
        assertTrue(Sincronizador(db, s, Cuentas(db, aj, s)).traer("metromall"))
        assertEquals(listOf("sin-enviar"), q.comercios("u").first().map { it.id })
        http.shutdown()
    }

    @Test
    fun `cambiar la regla no toca lo ya ganado ni lo que espera revision`() = runBlocking {
        alia(aliada)
        compra(aliada, 10_00, "1")
        regla = regla.copy(autoAprobar = false)
        val f = compra(aliada, 20_00, "2")
        regla = regla.copy(puntosPorDolar = 10)
        assertEquals(1_000L, q.saldo("u", "2026"))
        p.revisar(f, true)
        assertEquals("los 2,000 que se le prometieron", 3_000L, q.saldo("u", "2026"))
    }

    @Test
    fun `el fondo anota lo que debe la tienda y lo que se le reconoce`() = runBlocking {
        alia(aliada)
        compra(aliada, 100_00, "1")
        val k = p.canjearPuntos("u", 10_000)
        p.validar(k.codigo, otra, "metromall", 8_00)
        assertEquals(
            setOf("APORTE" to 1_00L, "COMISION" to 50L),
            q.fondo(aliada.id).first().map { it.tipo to it.centavos }.toSet(),
        )
        val dado = q.fondo(otra.id).first().single()
        assertEquals("solo se descontaron los $8 de la compra", "RECONOCIDO" to -8_00L, dado.tipo to dado.centavos)
    }

    @Test
    fun `un cupon pide el total de la compra`() {
        runBlocking { q.guarda(Cupon("c", "u", 10, 2025, LocalDate.of(2026, 12, 1).toString(), topeCentavos = 10_00)) }
        val k = runBlocking { p.usarCupon("u", "c") }
        falla("total de la compra") { p.validar(k.codigo, aliada, "metromall", 0) }
    }
}
