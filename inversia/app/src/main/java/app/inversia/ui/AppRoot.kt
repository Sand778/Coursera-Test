package app.inversia.ui

import android.os.Build
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CurrencyBitcoin
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.inversia.BuildConfig
import app.inversia.PhoneStatus
import app.inversia.core.Catalog
import app.inversia.core.Crypto
import app.inversia.core.Market
import app.inversia.core.Mode
import app.inversia.core.ProposalStatus
import app.inversia.core.Side
import app.inversia.core.ThemeId
import app.inversia.data.ReviewEvery
import app.inversia.ui.components.ModeStrip
import app.inversia.ui.screens.AccountsScreen
import app.inversia.ui.screens.ActivityScreen
import app.inversia.ui.screens.AssetScreen
import app.inversia.ui.screens.BatchSheet
import app.inversia.ui.screens.ConnectAlpacaScreen
import app.inversia.ui.screens.ConnectClaudeScreen
import app.inversia.ui.screens.ConnectKrakenScreen
import app.inversia.ui.screens.CryptoScreen
import app.inversia.ui.screens.DepositScreen
import app.inversia.ui.screens.ExploreScreen
import app.inversia.ui.screens.HomeScreen
import app.inversia.ui.screens.IdeasScreen
import app.inversia.ui.screens.OnboardingScreen
import app.inversia.ui.screens.OrderSheet
import app.inversia.ui.screens.PanamaScreen
import app.inversia.ui.screens.SecurityScreen
import app.inversia.ui.screens.SettingsScreen
import app.inversia.ui.screens.ThemeScreen

/** Lo que solo el teléfono puede hacer; la actividad lo implementa. */
interface Device {
    val hasLock: Boolean
    val notificationsAllowed: Boolean
    fun openLink(url: String)
    fun askNotifications()

    /** Pide huella, cara o PIN y solo entonces ejecuta [onSuccess]. */
    fun confirmIdentity(reason: String, onSuccess: () -> Unit)

    /** Bloquea capturas mientras hay claves a la vista, aunque la persona las permita en el resto de la app. */
    fun hideFromScreenshots(hide: Boolean)
    fun clearClipboard()
    fun security(): PhoneStatus
}

private object Routes {
    const val HOME = "inicio"
    const val EXPLORE = "explorar"
    const val IDEAS = "ideas"
    const val ACTIVITY = "actividad"
    const val CRYPTO = "cripto"
    const val ACCOUNTS = "cuentas"
    const val SECURITY = "seguridad"
    const val PANAMA = "panama"
    const val KRAKEN = "kraken"
    const val SETTINGS = "ajustes"
    const val CLAUDE = "ia"
    fun theme(id: ThemeId) = "tema/${id.name}"
    fun deposit(market: Market) = "depositar/${market.name}"

    /** «BTC/USD» no cabe en una ruta: las monedas van por su código. */
    fun asset(symbol: String) = if (Market.of(symbol) == Market.CRIPTO) "moneda/${Crypto.code(symbol)}" else "activo/$symbol"
    fun alpaca(mode: Mode) = "alpaca/${mode.name}"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Inicio", Icons.Outlined.Home),
    Tab(Routes.EXPLORE, "Explorar", Icons.Outlined.Search),
    Tab(Routes.CRYPTO, "Cripto", Icons.Outlined.CurrencyBitcoin),
    Tab(Routes.IDEAS, "Ideas", Icons.Outlined.Lightbulb),
    Tab(Routes.ACTIVITY, "Actividad", Icons.Outlined.SwapVert),
)

private fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun AppRoot(vm: MainViewModel, device: Device, openIdeas: Boolean, onIdeasOpened: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (!settings.onboarded) {
            Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                OnboardingScreen(settings, vm::change, onFinish = {
                    vm.change { it.copy(onboarded = true) }
                    if (!device.notificationsAllowed) device.askNotifications()
                })
            }
        } else {
            Main(vm, device, openIdeas, onIdeasOpened)
        }
    }
}

@Composable
private fun Main(vm: MainViewModel, device: Device, openIdeas: Boolean, onIdeasOpened: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val book by vm.proposals.collectAsStateWithLifecycle()
    val proposals = book.items.filter { it.mode == settings.mode }
    val pending = proposals.count { it.status == ProposalStatus.PENDIENTE }
    val usesAi = ui.hasClaudeKey && settings.aiEnabled
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val snackbar = remember { SnackbarHostState() }

    LifecycleResumeEffect(Unit) {
        // Volver de la huella o el PIN no cambia nada: la orden ya refresca al terminar.
        if (ui.order == null && ui.batch == null) vm.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(openIdeas) {
        if (openIdeas) {
            nav.openTab(Routes.IDEAS)
            onIdeasOpened()
        }
    }
    LaunchedEffect(ui.message) {
        ui.message?.let {
            snackbar.showSnackbar(it)
            vm.messageShown()
        }
    }
    val hiding = route == "alpaca/{mode}" || route == Routes.CLAUDE || route == Routes.KRAKEN
    LaunchedEffect(hiding) { device.hideFromScreenshots(hiding) }

    val hasRealAccount = Mode.REAL in ui.connected || ui.hasKraken
    fun openMode(mode: Mode) {
        if (mode != Mode.REAL || (hasRealAccount && device.hasLock)) vm.change { it.copy(mode = mode) } else nav.navigate(Routes.ACCOUNTS)
    }

    /** Aflojar una protección exige ser el dueño del teléfono; reforzarla, no. */
    fun owner(reason: String, action: () -> Unit) = if (device.hasLock) device.confirmIdentity(reason, action) else action()

    val asset: @Composable (String) -> Unit = { symbol ->
        LaunchedEffect(symbol, settings.mode) { vm.openDetail(symbol) }
        val coin = Market.of(symbol) == Market.CRIPTO
        val detail = ui.detail?.takeIf { it.symbol == symbol } ?: DetailUi(symbol, Catalog.instrument(symbol)?.name ?: symbol)
        val held = (if (coin) ui.crypto else ui.portfolio).valueOrNull?.positions?.firstOrNull { it.symbol == symbol }
        // Ver precios no necesita cuenta; comprar sí, así que el botón lleva a conectarla.
        val connect = when {
            coin && settings.mode == Mode.REAL && !ui.hasKraken -> Routes.KRAKEN
            !coin && settings.mode !in ui.connected -> Routes.alpaca(settings.mode)
            else -> null
        }
        AssetScreen(
            detail, held, settings.mode == Mode.EJEMPLO,
            onBack = { nav.popBackStack() },
            onBuy = { if (connect != null) nav.navigate(connect) else vm.openOrder(symbol, detail.name, Side.COMPRAR) },
            onSell = { vm.openOrder(symbol, detail.name, Side.VENDER) },
        )
    }

    Scaffold(
        topBar = { ModeStrip(settings.mode, Modifier.statusBarsPadding()) },
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = t.route == route, onClick = { nav.openTab(t.route) }, label = { Text(t.label) },
                            icon = {
                                BadgedBox({ if (t.route == Routes.IDEAS && pending > 0) Badge { Text("$pending") } }) { Icon(t.icon, null) }
                            },
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        NavHost(nav, Routes.HOME, Modifier.padding(padding).consumeWindowInsets(padding)) {
            val openAsset: (String) -> Unit = { nav.navigate(Routes.asset(it)) }
            composable(Routes.HOME) {
                HomeScreen(
                    ui, settings, pending, vm::refresh, vm::selectRange,
                    onDeposit = { nav.navigate(Routes.deposit(Market.BOLSA)) },
                    onIdeas = { nav.openTab(Routes.IDEAS) },
                    onExplore = { nav.openTab(Routes.EXPLORE) },
                    onAsset = openAsset,
                    onSettings = { nav.navigate(Routes.SETTINGS) },
                    onConnect = { nav.navigate(Routes.alpaca(settings.mode)) },
                    onCrypto = { nav.openTab(Routes.CRYPTO) },
                )
            }
            composable(Routes.EXPLORE) {
                ExploreScreen(
                    ui.explore, usesAi, vm::search, vm::askConcept,
                    onConnectAi = { nav.navigate(if (ui.hasClaudeKey) Routes.SETTINGS else Routes.CLAUDE) },
                    onTheme = { if (it == ThemeId.CRYPTO) nav.openTab(Routes.CRYPTO) else nav.navigate(Routes.theme(it)) },
                    onAsset = openAsset,
                )
            }
            composable(Routes.CRYPTO) {
                CryptoScreen(
                    ui, settings.mode, vm::refresh,
                    onDeposit = { nav.navigate(Routes.deposit(Market.CRIPTO)) },
                    onConnect = { nav.navigate(Routes.KRAKEN) },
                    onCoin = openAsset,
                    onOpenLink = device::openLink,
                )
            }
            composable(Routes.IDEAS) {
                IdeasScreen(
                    ui, proposals, book.lastNote, usesAi, vm::review,
                    onApprove = { vm.openOrder(it) },
                    onApproveAll = vm::openBatch,
                    onDiscard = vm::discard,
                    onConnectAi = { nav.navigate(if (ui.hasClaudeKey) Routes.SETTINGS else Routes.CLAUDE) },
                    onAsset = openAsset,
                )
            }
            composable(Routes.ACTIVITY) { ActivityScreen(ui, vm::refresh, vm::cancelOrder) }
            composable("tema/{id}") { e ->
                val theme = Catalog.theme(ThemeId.valueOf(e.arguments!!.getString("id")!!))
                ThemeScreen(theme, ui.quotes, { nav.popBackStack() }, openAsset)
            }
            composable("activo/{symbol}") { e -> asset(e.arguments!!.getString("symbol")!!) }
            composable("moneda/{code}") { e -> asset(Crypto.symbol(e.arguments!!.getString("code")!!)) }
            composable("depositar/{market}") { e ->
                val market = Market.valueOf(e.arguments!!.getString("market")!!)
                DepositScreen(
                    settings.mode, market, { nav.popBackStack() },
                    onSimulated = { vm.simulatedDeposit(market, it); nav.popBackStack() },
                    onOpenLink = device::openLink,
                    onConnectReal = { nav.navigate(Routes.ACCOUNTS) },
                    onGuide = { nav.navigate(Routes.PANAMA) },
                )
            }
            composable(Routes.ACCOUNTS) {
                AccountsScreen(
                    ui.connected, ui.hasKraken, { nav.popBackStack() },
                    onConnectAlpaca = { nav.navigate(Routes.alpaca(it)) },
                    onForgetAlpaca = vm::disconnectAlpaca,
                    onConnectKraken = { nav.navigate(Routes.KRAKEN) },
                    onForgetKraken = vm::disconnectKraken,
                )
            }
            composable(Routes.PANAMA) { PanamaScreen({ nav.popBackStack() }, device::openLink) }
            composable(Routes.SECURITY) {
                // Al volver de los ajustes del teléfono, la lista debe reflejar lo que se corrigió.
                var phone by remember { mutableStateOf(device.security()) }
                LifecycleResumeEffect(Unit) {
                    phone = device.security()
                    onPauseOrDispose { }
                }
                SecurityScreen(
                    settings, phone, vm.spentToday, { nav.popBackStack() },
                    onAppLock = { on ->
                        if (on) vm.change { it.copy(appLock = true) }
                        else owner("Dejar de pedir huella al abrir") { vm.change { it.copy(appLock = false) } }
                    },
                    onHideScreen = { on ->
                        if (on) vm.change { it.copy(hideScreen = true) }
                        else owner("Permitir capturas de pantalla") { vm.change { it.copy(hideScreen = false) } }
                    },
                    onDailyLimit = { limit ->
                        if (limit <= settings.dailyLimitUsd) vm.change { it.copy(dailyLimitUsd = limit) }
                        else owner("Subir tu tope diario a $$limit") { vm.change { it.copy(dailyLimitUsd = limit) } }
                    },
                    onOpenLink = device::openLink,
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    settings, ui.connected, ui.hasKraken, ui.hasClaudeKey, device.notificationsAllowed, BuildConfig.VERSION_NAME,
                    onBack = { nav.popBackStack() },
                    onMode = ::openMode,
                    onAccounts = { nav.navigate(Routes.ACCOUNTS) },
                    onSecurity = { nav.navigate(Routes.SECURITY) },
                    onPanama = { nav.navigate(Routes.PANAMA) },
                    onConnectClaude = { nav.navigate(Routes.CLAUDE) },
                    onDisconnectClaude = vm::disconnectClaude,
                    onChange = vm::change,
                    onReviewEvery = { r ->
                        vm.change { it.copy(reviewEvery = r) }
                        if (r != ReviewEvery.NUNCA && !device.notificationsAllowed) device.askNotifications()
                    },
                    onWipe = vm::wipe,
                )
            }
            composable("alpaca/{mode}") { e ->
                val mode = Mode.valueOf(e.arguments!!.getString("mode")!!)
                LeaveWhenSaved(ui.connect, vm::resetConnect) { device.clearClipboard(); nav.openTab(Routes.HOME) }
                ConnectAlpacaScreen(mode, ui.connect, device.hasLock, { nav.popBackStack() }, device::openLink) { id, secret ->
                    vm.connectAlpaca(mode, id, secret)
                }
            }
            composable(Routes.KRAKEN) {
                LeaveWhenSaved(ui.connect, vm::resetConnect) { device.clearClipboard(); nav.openTab(Routes.CRYPTO) }
                ConnectKrakenScreen(ui.connect, device.hasLock, { nav.popBackStack() }, device::openLink, vm::connectKraken)
            }
            composable(Routes.CLAUDE) {
                LeaveWhenSaved(ui.connect, vm::resetConnect) { device.clearClipboard(); nav.popBackStack() }
                ConnectClaudeScreen(ui.connect, { nav.popBackStack() }, device::openLink, vm::connectClaude)
            }
        }
    }

    /** Con dinero real, ninguna orden sale sin huella o PIN. */
    fun guarded(reason: String, send: () -> Unit) {
        if (settings.mode == Mode.REAL) device.confirmIdentity(reason, send) else send()
    }

    ui.order?.let { order ->
        val sending = order.busy && order.prepared != null
        Sheet(locked = sending, onClose = vm::closeOrder) {
            OrderSheet(
                order, settings.mode, vm::setAmount, vm::prepareOrder, vm::editAmount,
                onConfirm = {
                    val verb = if (order.side == Side.COMPRAR) "Comprar" else "Vender"
                    guarded("$verb ${order.prepared?.approxAmount?.let(Format::usd).orEmpty()} de ${Format.symbol(order.symbol)}", vm::sendOrder)
                },
                onClose = vm::closeOrder,
            )
        }
    }
    ui.batch?.let { batch ->
        val sending = batch.busy && batch.lines.any { it.prepared != null }
        Sheet(locked = sending, onClose = vm::closeBatch) {
            BatchSheet(batch, settings.mode, { guarded("Enviar ${batch.lines.count { it.prepared != null }} órdenes", vm::sendBatch) }, vm::closeBatch)
        }
    }
}

/** [locked] impide cerrarla deslizando mientras una orden viaja al bróker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(locked: Boolean, onClose: () -> Unit, content: @Composable () -> Unit) {
    val isLocked by rememberUpdatedState(locked)
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { !isLocked })
    ModalBottomSheet(onClose, sheetState = state, containerColor = MaterialTheme.colorScheme.surface) {
        ProtectSheet()
        content()
    }
}

/** La hoja es una ventana aparte: las protecciones de la actividad contra apps encima no le llegan solas. */
@Composable
private fun ProtectSheet() {
    val view = LocalView.current
    LaunchedEffect(view) {
        view.rootView.filterTouchesWhenObscured = true
        if (Build.VERSION.SDK_INT >= 34) view.rootView.setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES)
    }
}

@Composable
private fun LeaveWhenSaved(connect: ConnectUi, reset: () -> Unit, leave: () -> Unit) {
    LaunchedEffect(Unit) { reset() }
    LaunchedEffect(connect.saved) {
        if (connect.saved) {
            reset()
            leave()
        }
    }
}
