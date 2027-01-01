package app.inversia.ui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.inversia.core.AssetClass
import app.inversia.core.Catalog
import app.inversia.core.Estimator
import app.inversia.core.HistoryRange
import app.inversia.core.Mode
import app.inversia.core.Proposal
import app.inversia.core.Side
import app.inversia.core.ThemeId
import app.inversia.ai.AiAsset
import app.inversia.ai.AiIdea
import app.inversia.data.DemoBroker
import app.inversia.data.DemoState
import app.inversia.data.JsonStore
import app.inversia.data.PriceHistory
import app.inversia.data.ProposalBook
import app.inversia.data.Reviewer
import app.inversia.data.Settings
import app.inversia.data.Trader
import app.inversia.ui.components.ModeStrip
import app.inversia.ui.screens.ActivityScreen
import app.inversia.ui.screens.AssetScreen
import app.inversia.ui.screens.BatchSheet
import app.inversia.ui.screens.ConnectAlpacaScreen
import app.inversia.ui.screens.ConnectClaudeScreen
import app.inversia.ui.screens.DepositScreen
import app.inversia.ui.screens.ExploreScreen
import app.inversia.ui.screens.HomeScreen
import app.inversia.ui.screens.IdeasScreen
import app.inversia.ui.screens.OnboardingScreen
import app.inversia.ui.screens.OrderSheet
import app.inversia.ui.screens.SettingsScreen
import app.inversia.ui.screens.ThemeScreen
import app.inversia.ui.theme.InversiaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

/** Dibuja cada pantalla con datos del ejemplo. `recordRoborazziDebug` guarda las imágenes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w393dp-h1700dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val dir = File(System.getProperty("java.io.tmpdir"), "inversia-${System.nanoTime()}")
    private val today = LocalDate.of(2027, 1, 4)
    private val demo = DemoBroker(JsonStore(File(dir, "demo.json"), DemoState.serializer(), DemoState())) { today }
    private val settings = Settings(onboarded = true)
    private val now = today.toEpochDay() * 86_400_000L

    private fun state(): UiState = runBlocking {
        UiState(
            portfolio = Load.Ready(Portfolio(demo.account(), demo.positions())),
            chart = Load.Ready(demo.history(HistoryRange.ANIO)),
            orders = Load.Ready(demo.orders()),
            quotes = demo.quotes(Catalog.symbols),
        )
    }

    private fun makeIdeas(fromAi: Boolean = false): Pair<List<Proposal>, String> = runBlocking {
        val store = JsonStore(File(dir, "p.json"), ProposalBook.serializer(), ProposalBook())
        val history = PriceHistory(JsonStore(File(dir, "h.json"), kotlinx.serialization.serializer(), emptyMap()))
        val r = Reviewer(store, history, { now }).review(demo, settings.copy(budgetUsd = 200), null)
        r.proposals.map { it.copy(fromAi = fromAi) } to r.note
    }

    private fun shot(name: String, dark: Boolean = false, mode: Mode? = Mode.EJEMPLO, content: @Composable () -> Unit) {
        compose.setContent {
            InversiaTheme(dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column {
                        mode?.let { ModeStrip(it) }
                        Box(Modifier.weight(1f)) { content() }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/capturas/$name.png")
    }

    @Composable
    private fun Home(ui: UiState, pending: Int = 3) = HomeScreen(ui, settings, pending, {}, {}, {}, {}, {}, {}, {})

    @Composable
    private fun Ideas(ui: UiState, items: List<Proposal>, note: String?, ai: Boolean = false) =
        IdeasScreen(ui, items, note, ai, {}, {}, {}, {}, {}, {}, now = now)

    @Test fun inicio() { val s = state(); shot("inicio") { Home(s) } }
    @Test fun inicioOscuro() { val s = state(); shot("inicio-oscuro", dark = true) { Home(s) } }

    @Test
    @Config(qualifiers = "w320dp-h1700dp-xhdpi", fontScale = 1.4f)
    fun inicioLetraGrande() { val s = state(); shot("inicio-letra-grande") { Home(s) } }

    @Test
    fun inicioSinClaves() = shot("inicio-sin-claves", mode = Mode.PRACTICA) {
        Home(UiState(portfolio = Load.Failed("Falta conectar tu cuenta de Alpaca. Puedes hacerlo en Ajustes.", needsKeys = true)), 0)
    }

    @Test @Config(qualifiers = "w393dp-h3600dp-xhdpi")
    fun ideas() { val (p, n) = makeIdeas(); val s = state(); shot("ideas") { Ideas(s, p, n) } }

    @Test @Config(qualifiers = "w393dp-h2400dp-xhdpi")
    fun ideasOscuro() { val (p, n) = makeIdeas(true); val s = state(); shot("ideas-oscuro", dark = true) { Ideas(s, p.take(1), n, ai = true) } }

    @Test
    @Config(qualifiers = "w320dp-h2400dp-xhdpi", fontScale = 1.4f)
    fun ideasLetraGrande() { val (p, n) = makeIdeas(); val s = state(); shot("ideas-letra-grande") { Ideas(s, p.take(1), n) } }

    @Test fun ideasVacio() { val s = state(); shot("ideas-vacio") { Ideas(s, emptyList(), null) } }

    @Test fun explorar() = shot("explorar") { ExploreScreen(ExploreUi(), false, {}, {}, {}, {}, {}) }

    @Test fun explorarIa() {
        val found = runBlocking { demo.search("robot") }
        shot("explorar-ia") {
            ExploreScreen(
                ExploreUi(
                    "robots", found, ideaTopic = "robots",
                    idea = AiIdea("Texto de ejemplo de la explicación que escribe la IA.", "Texto de ejemplo del riesgo.", listOf(AiAsset("BOTZ", true, "Empresas de robots"), AiAsset("ISRG", false, "Robots para cirugía"))),
                ),
                true, {}, {}, {}, {}, {},
            )
        }
    }

    @Test fun tema() { val s = state(); shot("tema") { ThemeScreen(Catalog.theme(ThemeId.MAGNETS), s.quotes, {}, {}) } }

    @Test @Config(qualifiers = "w393dp-h2000dp-xhdpi")
    fun activo() {
        val s = state()
        val series = runBlocking { demo.weeklyCloses(listOf("SMH")) }.getValue("SMH")
        val closes = series.map { it.value }
        val d = DetailUi(
            "SMH", "VanEck Semiconductor", "Las mayores empresas de chips del mundo", s.quotes["SMH"], Load.Ready(series),
            Estimator.estimates(closes, AssetClass.of("SMH"))!!, Estimator.pastFacts(closes),
        )
        shot("activo") { AssetScreen(d, s.portfolio.valueOrNull!!.positions.first { it.symbol == "SMH" }, true, {}, {}, {}) }
    }

    @Test fun actividad() { val s = state(); shot("actividad") { ActivityScreen(s, {}, {}) } }

    private fun order(amount: String = "60.00") = OrderUi("VOO", "Vanguard S&P 500", Side.COMPRAR, "x", amount, BigDecimal("620.00"))

    @Test @Config(qualifiers = "w393dp-h700dp-xhdpi")
    fun ordenMonto() = shot("orden-monto", mode = null) { OrderSheet(order(""), Mode.EJEMPLO, {}, {}, {}, {}, {}) }

    @Test @Config(qualifiers = "w393dp-h800dp-xhdpi")
    fun ordenReal() {
        val p = runBlocking { Trader.prepare(demo, "VOO", Side.COMPRAR, BigDecimal("60"), "x") }.copy(mode = Mode.REAL, marketOpen = false)
        shot("orden-real", mode = null) { OrderSheet(order().copy(prepared = p), Mode.REAL, {}, {}, {}, {}, {}) }
    }

    @Test @Config(qualifiers = "w393dp-h700dp-xhdpi")
    fun ordenLista() {
        val done = runBlocking { demo.orders().first() }
        shot("orden-lista", mode = null) { OrderSheet(order().copy(done = done), Mode.EJEMPLO, {}, {}, {}, {}, {}) }
    }

    @Test @Config(qualifiers = "w393dp-h800dp-xhdpi")
    fun lote() {
        val lines = makeIdeas().first.map { p -> BatchLine(p, runBlocking { Trader.prepare(demo, p.symbol, p.side, p.amount, p.id) }) }
        shot("lote", mode = null) { BatchSheet(BatchUi(lines, busy = false), Mode.EJEMPLO, {}, {}) }
    }

    @Test fun depositoReal() = shot("deposito-real", mode = Mode.REAL) { DepositScreen(Mode.REAL, {}, {}, {}, {}) }
    @Test fun depositoEjemplo() = shot("deposito-ejemplo") { DepositScreen(Mode.EJEMPLO, {}, {}, {}, {}) }

    @Test @Config(qualifiers = "w393dp-h2500dp-xhdpi")
    fun ajustes() = shot("ajustes") {
        SettingsScreen(settings, setOf(Mode.EJEMPLO, Mode.PRACTICA), false, true, "1.0.0", {}, {}, {}, {}, {}, {}, {}, {})
    }

    @Test fun conectarReal() = shot("conectar-real") { ConnectAlpacaScreen(Mode.REAL, ConnectUi(), true, {}, {}, { _, _ -> }) }
    @Test fun conectarIa() = shot("conectar-ia") { ConnectClaudeScreen(ConnectUi(error = "Claude no reconoce esa clave."), {}, {}, {}) }

    @Test @Config(qualifiers = "w393dp-h852dp-xhdpi")
    fun bienvenida() = shot("bienvenida-1", mode = null) { OnboardingScreen(settings, {}, {}, 0) }

    @Test @Config(qualifiers = "w393dp-h852dp-xhdpi")
    fun bienvenidaPerfil() = shot("bienvenida-2", mode = null) { OnboardingScreen(settings, {}, {}, 1) }

    @Test @Config(qualifiers = "w393dp-h852dp-xhdpi")
    fun bienvenidaTemas() = shot("bienvenida-3", mode = null) { OnboardingScreen(settings, {}, {}, 2) }
}
