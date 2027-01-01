package app.inversia.data

import app.inversia.MemoryVault
import app.inversia.PhoneStatus
import app.inversia.core.Mode
import app.inversia.core.Order
import app.inversia.core.OrderRequest
import app.inversia.core.OrderState
import app.inversia.core.Side
import app.inversia.testStore
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import javax.xml.parsers.DocumentBuilderFactory

/** Cortafuegos, archivos cifrados, tope diario y estado del teléfono. */
class ProtectionTest {
    @get:Rule val tmp = TemporaryFolder()
    private val vault = MemoryVault()
    private val sealer = VaultSealer(vault)
    private val file by lazy { tmp.root.resolve("s.json") }
    private fun settings(sealer: Sealer = this.sealer, file: File = this.file) = testStore(file, Settings.serializer(), Settings(), sealer)

    // --- Cortafuegos ---

    private fun blocked(url: String) = try {
        Web.client.newCall(Request.Builder().url(url).build()).execute().close()
        false
    } catch (_: Firewall.Blocked) {
        true
    }

    @Test fun `el cortafuegos corta todo lo que no esta en la lista`() {
        listOf(
            "https://example.com/", "http://api.kraken.com/", "https://api.kraken.com:8443/", "https://api.kraken.com.malo.example/",
            "https://malo-api.kraken.com/", "https://api.alpaca.markets@example.com/", "https://127.0.0.1/",
        ).forEach { assertTrue(it, blocked(it)) }
        assertFalse(Web.client.followRedirects)
        assertFalse(Web.client.followSslRedirects)
    }

    @Test fun `Android aplica la misma lista que la app`() {
        val xml = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/xml/network_security_config.xml"))
        val domains = xml.getElementsByTagName("domain").let { n -> (0 until n.length).map { n.item(it).textContent } }
        assertEquals(Firewall.hosts.keys, domains.toSet())
        val base = xml.getElementsByTagName("base-config").item(0) as org.w3c.dom.Element
        assertEquals("Fuera de la lista no se confía en nadie", 0, base.getElementsByTagName("certificates").length)
    }

    // --- Archivos ---

    @Test fun `lo guardado no se puede leer en el archivo`() {
        settings().update { it.copy(budgetUsd = 7777) }
        assertFalse("7777" in String(file.readBytes(), Charsets.ISO_8859_1))
        assertEquals(7777, settings(VaultSealer(vault)).value.budgetUsd)
        assertEquals("Sin la llave del teléfono no se abre", Settings(), settings(VaultSealer(MemoryVault())).value)
    }

    @Test fun `los datos sin cifrar de la version anterior se conservan y se cifran`() {
        file.writeText("""{"onboarded":true,"mode":"PRACTICA","profile":"ATREVIDO","budgetUsd":250}""")
        val s = settings().value
        assertTrue(s.onboarded && s.budgetUsd == 250 && s.mode == Mode.PRACTICA && s.appLock && s.dailyLimitUsd == 500)
        assertNotEquals('{'.code.toByte(), file.readBytes().first())
        assertTrue("No queda copia legible", tmp.root.listFiles()!!.none { "ATREVIDO" in String(it.readBytes(), Charsets.ISO_8859_1) })
        assertEquals(250, settings().value.budgetUsd)
    }

    @Test fun `un archivo danado o alterado se recupera de la copia anterior`() {
        settings().apply { update { it.copy(budgetUsd = 1) }; update { it.copy(budgetUsd = 2) } }
        file.writeBytes(file.readBytes().also { it[it.size - 1] = (it.last() + 1).toByte() })
        assertEquals(1, settings().value.budgetUsd)
        file.writeBytes(ByteArray(0))
        assertEquals(1, settings().value.budgetUsd)
        file.delete()
        assertEquals(1, settings().value.budgetUsd)
    }

    @Test fun `un archivo no sirve en el lugar de otro`() {
        settings().update { it.copy(budgetUsd = 5) }
        val other = tmp.root.resolve("otro.json")
        file.copyTo(other)
        assertEquals(Settings(), settings(file = other).value)
    }

    // --- Tope diario ---

    private var today = LocalDate.of(2027, 1, 4)
    private var danger: String? = null
    private val guard by lazy { Guard(testStore(tmp.root.resolve("g.json"), Spending.serializer(), Spending()), { 100 }, { danger }, { today }) }

    private fun order(id: String, usd: String, side: Side = Side.COMPRAR, mode: Mode = Mode.REAL) =
        PreparedOrder(mode, "x", OrderRequest("VOO", side, id, notional = BigDecimal(usd)), BigDecimal(usd), BigDecimal.ONE, BigDecimal.ONE, false, true)

    private fun refusal(o: PreparedOrder): String? = try {
        guard.reserve(o)
        null
    } catch (e: BrokerException) {
        e.userMessage
    }

    @Test fun `el tope suma las compras reales del dia`() {
        assertNull(refusal(order("a", "60")))
        assertNull("Reintentar la misma no cuenta doble", refusal(order("a", "60")))
        assertEquals("Con esta compra pasarías tu tope de \$100 por día. Hoy te quedan \$40.00. Puedes cambiarlo en Ajustes, en Seguridad.", refusal(order("b", "40.01")))
        assertNull(refusal(order("c", "40")))
        assertNull("Vender no gasta", refusal(order("d", "900", Side.VENDER)))
        assertNull("Practicar no gasta", refusal(order("e", "900", mode = Mode.PRACTICA)))
        assertEquals(0, guard.spentToday.compareTo(BigDecimal(100)))
        today = today.plusDays(1)
        assertEquals(0, guard.spentToday.signum())
        assertNull(refusal(order("f", "100")))
    }

    @Test fun `lo que no se compro devuelve su parte del tope`() {
        val o = order("a", "100")
        guard.reserve(o)
        fun result(state: OrderState, filled: String) =
            Order("1", "a", "VOO", Side.COMPRAR, state, null, null, BigDecimal(filled), null, "")
        guard.settle(o, result(OrderState.EN_ESPERA, "0"))
        assertNotNull(refusal(order("b", "10")))
        guard.settle(o, result(OrderState.CANCELADA, "0"))
        assertNull(refusal(order("b", "10")))
    }

    @Test fun `en un telefono inseguro no sale ninguna orden real`() {
        danger = "Este teléfono está modificado"
        assertNotNull(refusal(order("a", "1")))
        assertNotNull(refusal(order("a", "1", Side.VENDER)))
        assertNull(refusal(order("a", "1", mode = Mode.EJEMPLO)))
    }

    @Test fun `cada senal de peligro bloquea y las advertencias no`() {
        val ok = PhoneStatus(true, true, false, false, true, LocalDate.of(2025, 1, 1), false)
        assertNull("USB, parches viejos o llave en software solo avisan", ok.danger)
        assertTrue(ok.isPatchOld(LocalDate.of(2027, 1, 4)))
        listOf(ok.copy(hasLock = false), ok.copy(genuine = false), ok.copy(rooted = true), ok.copy(beingInspected = true)).forEach { assertNotNull(it.danger) }
    }
}
