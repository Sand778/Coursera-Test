package app.inversia.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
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
import app.inversia.core.Catalog
import app.inversia.core.Mode
import app.inversia.core.ProposalStatus
import app.inversia.core.Side
import app.inversia.core.ThemeId
import app.inversia.data.ReviewEvery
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

/** Lo que solo el teléfono puede hacer; la actividad lo implementa. */
interface Device {
    val hasLock: Boolean
    val notificationsAllowed: Boolean
    fun openLink(url: String)
    fun askNotifications()

    /** Pide huella, cara o PIN y solo entonces ejecuta [onSuccess]. */
    fun confirmIdentity(reason: String, onSuccess: () -> Unit)

    /** Bloquea capturas de pantalla mientras hay claves a la vista. */
    fun hideFromScreenshots(hide: Boolean)
}

private object Routes {
    const val HOME = "inicio"
    const val EXPLORE = "explorar"
    const val IDEAS = "ideas"
    const val ACTIVITY = "actividad"
    const val DEPOSIT = "depositar"
    const val SETTINGS = "ajustes"
    const val CLAUDE = "ia"
    fun theme(id: ThemeId) = "tema/${id.name}"
    fun asset(symbol: String) = "activo/$symbol"
    fun alpaca(mode: Mode) = "alpaca/${mode.name}"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Inicio", Icons.Outlined.Home),
    Tab(Routes.EXPLORE, "Explorar", Icons.Outlined.Search),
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
        vm.refresh()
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
    val hiding = route == "alpaca/{mode}" || route == Routes.CLAUDE
    LaunchedEffect(hiding) { device.hideFromScreenshots(hiding) }

    fun openMode(mode: Mode) {
        val canUse = mode in ui.connected && (mode != Mode.REAL || device.hasLock)
        if (canUse) vm.change { it.copy(mode = mode) } else nav.navigate(Routes.alpaca(mode))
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
                    onDeposit = { nav.navigate(Routes.DEPOSIT) },
                    onIdeas = { nav.openTab(Routes.IDEAS) },
                    onExplore = { nav.openTab(Routes.EXPLORE) },
                    onAsset = openAsset,
                    onSettings = { nav.navigate(Routes.SETTINGS) },
                )
            }
            composable(Routes.EXPLORE) {
                ExploreScreen(
                    ui.explore, usesAi, vm::search, vm::askConcept,
                    onConnectAi = { nav.navigate(if (ui.hasClaudeKey) Routes.SETTINGS else Routes.CLAUDE) },
                    onTheme = { nav.navigate(Routes.theme(it)) },
                    onAsset = openAsset,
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
            composable("activo/{symbol}") { e ->
                val symbol = e.arguments!!.getString("symbol")!!
                LaunchedEffect(symbol, settings.mode) { vm.openDetail(symbol) }
                val detail = ui.detail?.takeIf { it.symbol == symbol } ?: DetailUi(symbol, Catalog.instrument(symbol)?.name ?: symbol)
                AssetScreen(
                    detail, ui.portfolio.valueOrNull?.positions?.firstOrNull { it.symbol == symbol }, settings.mode == Mode.EJEMPLO,
                    onBack = { nav.popBackStack() },
                    onBuy = { vm.openOrder(symbol, detail.name, Side.COMPRAR) },
                    onSell = { vm.openOrder(symbol, detail.name, Side.VENDER) },
                )
            }
            composable(Routes.DEPOSIT) {
                DepositScreen(
                    settings.mode, { nav.popBackStack() },
                    onDemoDeposit = { vm.demoDeposit(it); nav.popBackStack() },
                    onOpenLink = device::openLink,
                    onConnectReal = { nav.navigate(Routes.SETTINGS) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    settings, ui.connected, ui.hasClaudeKey, device.notificationsAllowed, BuildConfig.VERSION_NAME,
                    onBack = { nav.popBackStack() },
                    onMode = ::openMode,
                    onDisconnect = vm::disconnectAlpaca,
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
                LeaveWhenSaved(ui.connect, vm::resetConnect) { nav.openTab(Routes.HOME) }
                ConnectAlpacaScreen(mode, ui.connect, device.hasLock, { nav.popBackStack() }, device::openLink) { id, secret ->
                    vm.connectAlpaca(mode, id, secret)
                }
            }
            composable(Routes.CLAUDE) {
                LeaveWhenSaved(ui.connect, vm::resetConnect) { nav.popBackStack() }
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
                    guarded("$verb ${order.prepared?.approxAmount?.let(Format::usd).orEmpty()} de ${order.symbol}", vm::sendOrder)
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
    ModalBottomSheet(onClose, sheetState = state, containerColor = MaterialTheme.colorScheme.surface) { content() }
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
