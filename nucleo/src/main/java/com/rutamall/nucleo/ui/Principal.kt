package com.rutamall.nucleo.ui

import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import com.rutamall.nucleo.pantallas.comercio.*
import com.rutamall.nucleo.pantallas.cuenta.*
import com.rutamall.nucleo.pantallas.inicio.*
import com.rutamall.nucleo.pantallas.local.*
import com.rutamall.nucleo.pantallas.mapa.*
import com.rutamall.nucleo.pantallas.ofertas.*
import com.rutamall.nucleo.pantallas.ruta.*
import com.rutamall.nucleo.ui.tema.Tono

private data class Pestana(
    val ruta: String,
    val titulo: String,
    val icono: androidx.compose.ui.graphics.vector.ImageVector,
)

private val PESTANAS =
    listOf(
        Pestana("inicio", "Inicio", Icons.Rounded.Home),
        Pestana("mapa", "Mapa", Icons.Rounded.Map),
        Pestana("promos", "Promos", Icons.Rounded.LocalOffer),
        Pestana("puntos", "Puntos", Icons.Rounded.Stars),
        Pestana("cuenta", "Cuenta", Icons.Rounded.Person),
    )

fun NavHostController.pestana(r: String) =
    navigate(r) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

@Composable
fun Principal(
    e: Estado,
    retorno: Uri? = null,
    nav: NavHostController = rememberNavController(),
    alUsarRetorno: () -> Unit = {},
) {
    val prefs by e.prefs.collectAsStateWithLifecycle()
    val barra = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { e.avisos.collect { barra.showSnackbar(it, duration = SnackbarDuration.Short) } }
    LaunchedEffect(retorno) {
        retorno?.let { u ->
            alUsarRetorno()
            e.hacer { e.z.cuentas.completarSocial(u) }
        }
    }
    if (prefs.sesion == null) {
        Scaffold(snackbarHost = { SnackbarHost(barra) }, contentWindowInsets = WindowInsets(0)) {
            Box(Modifier.padding(it)) { PantallaAcceso(e) }
        }
        return
    }
    val actual = nav.currentBackStackEntryAsState().value?.destination?.route
    Scaffold(
        snackbarHost = { SnackbarHost(barra) },
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (actual in PESTANAS.map { it.ruta })
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    PESTANAS.forEach { p ->
                        NavigationBarItem(
                            actual == p.ruta,
                            { nav.pestana(p.ruta) },
                            { Icon(p.icono, null) },
                            label = { Text(p.titulo, maxLines = 1) },
                            colors =
                                NavigationBarItemDefaults.colors(
                                    indicatorColor = Tono.Sol,
                                    selectedIconColor = Tono.Tinta,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                ),
                        )
                    }
                }
        },
    ) { m ->
        NavHost(
            nav,
            "inicio",
            Modifier.padding(m),
            enterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(240)) { it / 14 } },
            exitTransition = { fadeOut(tween(120)) },
            popEnterTransition = { fadeIn(tween(180)) },
            popExitTransition = { fadeOut(tween(120)) + slideOutHorizontally(tween(200)) { it / 14 } },
        ) {
            composable("inicio") { PantallaInicio(e, nav) }
            composable("mapa") { PantallaMapa(e, nav) }
            composable("promos") { PantallaPromos(e, nav) }
            composable("puntos") { PantallaPuntos(e, nav) }
            composable("cuenta") { PantallaCuenta(e, nav) }
            composable("buscar") { PantallaBuscar(e, nav) }
            composable("local/{id}") { PantallaLocal(e, nav, it.arguments!!.getString("id")!!) }
            composable("corregir/{id}") { PantallaCorregir(e, nav, it.arguments!!.getString("id")!!) }
            composable("ruta/{id}") { PantallaRuta(e, nav, it.arguments!!.getString("id")!!) }
            composable("factura") { PantallaFactura(e, nav, null) }
            composable("factura/{id}") { PantallaFactura(e, nav, it.arguments!!.getString("id")) }
            composable("codigo/{id}") { PantallaCodigo(e, nav, it.arguments!!.getString("id")!!) }
            composable("comercio") { PantallaComercios(e, nav) }
            composable("comercio/{id}") { PantallaComercio(e, nav, it.arguments!!.getString("id")!!) }
        }
    }
}
