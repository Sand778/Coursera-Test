package com.minerobtc.android.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minerobtc.android.core.Settings
import com.minerobtc.android.service.AppState

/** Acciones que la interfaz puede pedir. Las pantallas no saben nada del servicio. */
interface MinerActions {
    fun start()
    fun stop()
    fun setPaused(paused: Boolean)
    fun update(transform: (Settings) -> Settings): String?
    fun resetStatistics()
    fun requestUnrestrictedBattery()
    fun openAppSettings()
    fun loadNetwork(force: Boolean)
    fun runBenchmark(threads: Int)
}

enum class Tab(val label: String, val icon: ImageVector) {
    PANEL("Panel", Icons.Outlined.Speed),
    CALCULATOR("Calculadora", Icons.Outlined.Calculate),
    SETTINGS("Ajustes", Icons.Outlined.Tune),
    HELP("Ayuda", Icons.Outlined.HelpOutline),
}

@Composable
fun MineroRoot(
    viewModel: MainViewModel,
    onStartMining: () -> Unit,
    onRequestUnrestrictedBattery: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val calculator by viewModel.calculator.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val actions = remember(viewModel) {
        object : MinerActions {
            override fun start() = onStartMining()
            override fun stop() = viewModel.stopMining()
            override fun setPaused(paused: Boolean) = viewModel.setPaused(paused)
            override fun update(transform: (Settings) -> Settings) = viewModel.update(transform)
            override fun resetStatistics() = viewModel.resetStatistics()
            override fun requestUnrestrictedBattery() = onRequestUnrestrictedBattery()
            override fun openAppSettings() = onOpenAppSettings()
            override fun loadNetwork(force: Boolean) = viewModel.loadNetwork(force)
            override fun runBenchmark(threads: Int) = viewModel.runBenchmark(threads)
        }
    }
    MineroContent(state, calculator, message, actions, onMessageShown = viewModel::consumeMessage)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MineroContent(
    state: AppState,
    calculator: CalculatorState,
    message: String?,
    actions: MinerActions,
    initialTab: Tab = Tab.PANEL,
    onMessageShown: () -> Unit = {},
) {
    if (!state.settings.onboardingDone) {
        OnboardingScreen(state, actions)
        return
    }
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            onMessageShown()
        }
    }
    val c = Tokens.colors
    Scaffold(
        containerColor = c.page,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("MineroBTC") },
                actions = {
                    val engine = state.engine
                    StatusPill(engine.state.label, engine.state.tone(), icon = engine.state.icon(),
                        modifier = Modifier.padding(end = 12.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = c.page),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = c.surface1) {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(item.label) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = c.accent.copy(alpha = 0.22f)),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val content = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            when (tab) {
                Tab.PANEL -> PanelScreen(state, actions, content, onOpenCalculator = { tab = Tab.CALCULATOR },
                    onOpenSettings = { tab = Tab.SETTINGS })
                Tab.CALCULATOR -> CalculatorScreen(state, calculator, actions, content)
                Tab.SETTINGS -> SettingsScreen(state, actions, content)
                Tab.HELP -> HelpScreen(content)
            }
        }
    }
}
