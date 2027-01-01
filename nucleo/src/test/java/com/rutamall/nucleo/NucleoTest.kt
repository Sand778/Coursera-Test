package com.rutamall.nucleo

import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.puntos.LectorFactura
import com.rutamall.nucleo.puntos.Puntos
import com.rutamall.nucleo.puntos.ReglaPuntos
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.rutas.*
import java.io.File
import java.time.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

val json = Json { ignoreUnknownKeys = true }

fun mall(id: String): Mall = json.decodeFromString(File("../data/v1/$id.json").readText())

val TODOS = listOf("albrook", "metromall", "multiplaza", "altaplaza", "soho")

/** La regla con la que nació la app: 1 centavo = 1 punto. */
val REGLA_ACTUAL: ReglaPuntos =
    Configuracion.json
        .decodeFromString<Configuracion>(File("../data/v1/config.json").readText())
        .puntos
        .copy(puntosPorDolar = 100, autoAprobar = true)

class PuntosTest : ConTextos() {
    private val r = REGLA_ACTUAL

    @Test
    fun `un centavo es un punto y mil puntos un dolar`() {
        assertEquals(2550L, Puntos.porCompra(2550, r))
        assertEquals(100L, Puntos.descuentoCentavos(1000, r))
        assertEquals(1000L, Puntos.descuentoCentavos(10_000, r))
        assertEquals(9000L, Puntos.canjeables(9_999, r))
        assertEquals(0L, Puntos.descuentoCentavos(999, r))
        assertEquals("$1,234.05", dolares(123405))
    }

    @Test
    fun `sobrante se vuelve cupones`() {
        assertEquals(listOf(10), Puntos.cupones(10_000, r).map { it.porcentaje })
        assertEquals(listOf(50), Puntos.cupones(50_000, r).map { it.porcentaje })
        assertEquals(listOf(50, 30), Puntos.cupones(80_500, r).map { it.porcentaje })
        assertEquals(emptyList<Int>(), Puntos.cupones(999, r).map { it.porcentaje })
        assertEquals(LocalDate.of(2027, 4, 30), Puntos.vencimiento(2026))
    }

    @Test
    fun `el cierre reinicia el 1 de enero y recupera anios sin abrir`() {
        val m =
            listOf(
                Puntos.Movimiento(30_000, LocalDateTime.of(2024, 5, 1, 10, 0)),
                Puntos.Movimiento(-5_000, LocalDateTime.of(2024, 12, 31, 23, 59)),
                Puntos.Movimiento(12_000, LocalDateTime.of(2026, 1, 1, 0, 0)),
            )
        assertEquals(12_000L, Puntos.saldo(m, 2026))
        assertTrue(Puntos.cierresPendientes(m, emptySet(), LocalDate.of(2024, 12, 31), r).isEmpty())
        val c = Puntos.cierresPendientes(m, emptySet(), LocalDate.of(2027, 1, 1), r)
        assertEquals(listOf(2024, 2026), c.map { it.anio })
        assertEquals(listOf(25), c[0].cupones.map { it.porcentaje })
        assertEquals(LocalDate.of(2025, 4, 30), c[0].vence)
        assertEquals(listOf(12), c[1].cupones.map { it.porcentaje })
        assertEquals(
            listOf(2026),
            Puntos.cierresPendientes(m, setOf(2024), LocalDate.of(2027, 1, 1), r).map { it.anio },
        )
    }
}

/** Las dos reglas que los dueños pueden escoger, sobre una compra de $100. */
class ReglasTest : ConTextos() {
    private val sostenible =
        Configuracion.json.decodeFromString<Configuracion>(File("../data/v1/config.json").readText()).puntos

    @Test
    fun `cien dolares con la regla actual y con la sostenible`() {
        assertEquals(10_000L, Puntos.porCompra(100_00, REGLA_ACTUAL))
        assertEquals(10_00L, Puntos.descuentoCentavos(10_000, REGLA_ACTUAL))
        assertEquals(10.0, REGLA_ACTUAL.devuelvePct, 0.0)
        assertEquals("la regla inicial es la sostenible", 1_000L, Puntos.porCompra(100_00, sostenible))
        assertEquals(1_00L, Puntos.descuentoCentavos(1_000, sostenible))
        assertEquals(1.0, sostenible.devuelvePct, 0.0)
    }

    @Test
    fun `el cupon nunca descuenta mas de lo que valian los puntos`() {
        val c = Puntos.cupones(5_000, sostenible).single()
        assertEquals(5, c.porcentaje)
        assertEquals(5_00L, c.topeCentavos)
        assertEquals("5 % de $60", 3_00L, Puntos.aplicarCupon(60_00, c.porcentaje, c.topeCentavos))
        assertEquals("5 % de $900 serían $45", 5_00L, Puntos.aplicarCupon(900_00, c.porcentaje, c.topeCentavos))
        assertNull(Puntos.cupones(5_000, sostenible.copy(cuponTopePorValor = false)).single().topeCentavos)
    }

    @Test
    fun `aporte y comision redondean al centavo`() {
        assertEquals(26L, sostenible.aporte(25_50))
        assertEquals(13L, sostenible.comision(25_50))
    }
}

class LectorFacturaTest : ConTextos() {
    @Test
    fun `numero partido por la camara`() {
        val n = { t: String -> LectorFactura.leer(t).numero }
        assertEquals("0000048213", n("FACTURA NO. 00000482 13"))
        assertEquals("48213", n("Factura 48213 31/12/2026"))
        assertEquals("48213", n("Factura 48213 12:42"))
    }

    private val fiscal =
        """
        TACONTENTO METROMALL
        RUC 155612345-2-2015 DV 60
        FACTURA No. 00012345
        FECHA: 14/11/2026  HORA: 13:22
        2 TACO AL PASTOR      B/. 7.50
        1 SODA                B/. 1.75
        SUBTOTAL              B/. 9.25
        ITBMS 7%              B/. 0.65
        TOTAL                 B/. 9.90
        EFECTIVO              B/. 20.00
        CAMBIO                B/. 10.10
        """
            .trimIndent()

    @Test
    fun `lee el numero aunque la palabra factura este en otro renglon`() {
        val n = { t: String -> LectorFactura.leer(t).numero }
        assertEquals("0000012345", n("FACTURA ELECTRONICA\nNumerO: 0000012345\nFecha: 28/12/2026"))
        assertEquals("000123", n("No. 000123\nTOTAL 5.00"))
        assertNull(n("Numero de cliente 44512\nNota 2026\nNoviembre 12345"))
    }

    @Test
    fun `lee total fecha y numero sin confundir efectivo ni cambio`() {
        val d = LectorFactura.leer(fiscal)
        assertEquals(990L, d.totalCentavos)
        assertEquals(LocalDate.of(2026, 11, 14), d.fecha)
        assertEquals("00012345", d.numero)
        assertEquals("155612345-2-2015", d.ruc)
        assertEquals("TACONTENTO METROMALL", d.comercio)
    }

    @Test
    fun `total en la linea siguiente y miles con coma`() {
        assertEquals(
            123456L,
            LectorFactura.leer("SUPER X\nTotal a pagar\nUSD 1,234.56\nTarjeta 1,234.56").totalCentavos,
        )
        assertEquals(4500L, LectorFactura.leer("TIENDA\nT0TAL: 45,00").totalCentavos)
        assertNull(LectorFactura.leer("sin numeros").totalCentavos)
    }

    @Test
    fun `huella detecta duplicados y revision protege los puntos`() {
        val h = LocalDate.of(2026, 11, 15)
        val f = LocalDate.of(2026, 11, 14)
        val d = LectorFactura.leer(fiscal)
        assertEquals(LectorFactura.huella("a", 990, f, "00012345"), LectorFactura.huella("a", 990, f, "00012345"))
        assertNotEquals(LectorFactura.huella("a", 990, f, "1"), LectorFactura.huella("a", 990, f, "2"))
        assertEquals(LectorFactura.Revision.Aprobada, LectorFactura.revisar(990, f, d, h, 0, REGLA_ACTUAL))
        assertTrue(LectorFactura.revisar(99000, f, d, h, 0, REGLA_ACTUAL) is LectorFactura.Revision.EnRevision)
        assertTrue(LectorFactura.revisar(990, f, null, h, 0, REGLA_ACTUAL) is LectorFactura.Revision.EnRevision)
        assertTrue(
            LectorFactura.revisar(990, f.minusDays(60), d, h, 0, REGLA_ACTUAL) is LectorFactura.Revision.Rechazada
        )
        assertTrue(
            LectorFactura.revisar(990, LocalDate.of(2026, 12, 30), d, LocalDate.of(2027, 1, 2), 0, REGLA_ACTUAL)
                is LectorFactura.Revision.Rechazada
        )
    }
}

class MapasTest : ConTextos() {
    @Test
    fun `contento encuentra Tacontento y perdona acentos y errores`() {
        val b = Buscador(mall("metromall").locales)
        assertEquals("Tacontento", b.buscar("Contento").first().name)
        assertEquals("Tacontento", b.buscar("tacontneto").first().name)
        assertEquals("Cinépolis", b.buscar("cinepolis").first().name)
        assertTrue(Buscador(mall("albrook").locales).buscar("ferretería").any { it.name == "Do It Center" })
        assertTrue(b.buscar("zzzzqqq").isEmpty())
    }

    @Test
    fun `hay ruta desde cada entrada hasta cada local tambien con elevador`() {
        for (id in TODOS) {
            val m = mall(id)
            val r = Rutas(m)
            val e = m.servicios.first { it.kind == "exit" }
            val o = Lugar(e.name, listOf(e.nodo), Punto(e.x, e.y), e.piso)
            for (l in m.locales) {
                val a = r.calcular(o, Lugar.de(l))
                assertNotNull("$id ${l.name}", a)
                assertEquals(Giro.LLEGADA, a!!.pasos.last().giro)
                assertTrue("$id ${l.name} ${a.metros}", a.metros in 0..2200)
                assertEquals(a.largo, a.pasos.last().hasta, 1.0)
                val acc = r.calcular(o, Lugar.de(l), true)
                assertNotNull("$id accesible ${l.name}", acc)
                assertTrue(acc!!.pasos.none { it.giro == Giro.ESCALERA_SUBE || it.giro == Giro.ESCALERA_BAJA })
            }
        }
    }

    @Test
    fun `la ruta de los dos ejemplos cambia de piso y se explica en espaniol`() {
        for ((id, q) in listOf("metromall" to "contento", "altaplaza" to "cinépolis")) {
            val m = mall(id)
            val l = Buscador(m.locales).buscar(q).first()
            val e = m.servicios.first { it.kind == "exit" && it.piso == 1 }
            val r = Rutas(m).calcular(Lugar(e.name, listOf(e.nodo), Punto(e.x, e.y), e.piso), Lugar.de(l))!!
            assertTrue(r.pasos.any { it.giro == Giro.ESCALERA_SUBE || it.giro == Giro.ELEVADOR })
            assertTrue(Indicaciones(m, r).completa(r.pasos.last()).startsWith("Llegaste a ${l.name}"))
        }
    }

    @Test
    fun `la ruta encontrada es la mas corta`() {
        val m = mall("soho")
        val r = Rutas(m)
        val n = m.nodos.size
        val inf = 1e9
        val d = Array(n) { i -> DoubleArray(n) { j -> if (i == j) 0.0 else inf } }
        for ((a, b, t) in m.tramos) {
            val c =
                if (t == 0) Punto(m.nodos[a][1], m.nodos[a][2]).distancia(Punto(m.nodos[b][1], m.nodos[b][2]))
                else if (t == 1) 22.0 else 48.0
            d[a][b] = minOf(d[a][b], c)
            d[b][a] = d[a][b]
        }
        for (k in 0 until n) for (i in 0 until n) for (j in 0 until n) if (d[i][k] + d[k][j] < d[i][j])
            d[i][j] = d[i][k] + d[k][j]
        for (l in m.locales) {
            val c = r.costos(Lugar.de(l))
            for (j in 0 until n) assertEquals(d[l.nodo][j], c[j], 0.01)
        }
    }

    @Test
    fun `gps y metros son inversos y la apertura usa la hora local`() {
        val m = mall("metromall")
        val l = m.porId.values.first { it.name == "Tacontento" }
        val p = m.aMetros(l.lat, l.lon)
        assertEquals(l.x, p.x, 0.15)
        assertEquals(l.y, p.y, 0.15)
        val h = m.hours
        fun z(d: Int, hh: Int, mm: Int = 0) =
            ZonedDateTime.of(2026, 11, d, hh, mm, 0, 0, ZONA_PANAMA) // 16-nov-2026 es lunes
        assertTrue(apertura(h, z(16, 12))!!.abierto)
        assertEquals("Abierto · cierra en 30 min", apertura(h, z(16, 19, 30))!!.texto)
        assertEquals("Cerrado · abre mañana 11 a. m.", apertura(h, z(21, 21))!!.texto)
        assertFalse(apertura(h, z(16, 9))!!.abierto)
        assertEquals("Lunes a sábado" to "10 a. m. – 8 p. m.", horarioTexto(h).first())
    }
}

class InstruccionesTest : ConTextos() {
    @Test
    fun `las indicaciones son pocas y sin tramos minusculos`() {
        for (id in TODOS) {
            val m = mall(id)
            val r = Rutas(m)
            val az = java.util.Random(7)
            val ls = m.locales.filter { !it.kiosk }
            var cortos = 0
            var total = 0
            var max = 0
            repeat(250) {
                val a = ls[az.nextInt(ls.size)]
                val b = ls[az.nextInt(ls.size)]
                if (a.id == b.id) return@repeat
                val x = r.calcular(Lugar.de(a), Lugar.de(b))!!
                assertEquals(Giro.LLEGADA, x.pasos.last().giro)
                val c = x.pasos.filter { it.metros > 0 }
                total += c.size
                cortos += c.count { it.metros < 5 }
                max = maxOf(max, x.pasos.size)
                x.pasos.zipWithNext { p, q -> assertEquals("tramos seguidos en $id", p.hasta, q.desde, 2.5) }
            }
            println("INSTR $id pasos/ruta=" + total / 250.0 + " max=$max cortos=$cortos/$total")
            assertTrue("$id tiene $cortos tramos cortos de $total", cortos < total * .12)
            assertTrue(max < 26)
        }
    }

    @Test
    fun `cada paso se explica en una frase corta`() {
        val m = mall("albrook")
        val r = Rutas(m)
        fun l(n: String) = m.locales.first { it.name.normalizado().contains(n.normalizado()) }
        for ((a, b) in listOf("Novey" to "Super 99", "Dorian" to "Panafoto", "Súper 99" to "Super Xtra")) {
            val x = r.calcular(Lugar.de(l(a)), Lugar.de(l(b)))!!
            val t = Indicaciones(m, x)
            for (p in x.pasos) {
                assertTrue("$a a $b: ${p.giro}", t.corta(p).isNotBlank() && t.completa(p).isNotBlank())
                assertTrue(t.corta(p), t.corta(p).length <= 60)
            }
        }
    }
}
