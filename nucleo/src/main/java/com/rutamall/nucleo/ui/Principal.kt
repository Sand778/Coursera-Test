package com.rutamall.nucleo.ui

import android.net.Uri
import android.util.Log
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Preferencias
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.pantallas.comercio.PantallaComercio
import com.rutamall.nucleo.pantallas.comercio.PantallaComercios
import com.rutamall.nucleo.pantallas.comercio.PantallaParteComercio
import com.rutamall.nucleo.pantallas.comercio.ParteComercio
import com.rutamall.nucleo.pantallas.comercio.activo
import com.rutamall.nucleo.pantallas.cuenta.PantallaAcceso
import com.rutamall.nucleo.pantallas.cuenta.PantallaAjustes
import com.rutamall.nucleo.pantallas.cuenta.PantallaCodigo
import com.rutamall.nucleo.pantallas.cuenta.PantallaCuenta
import com.rutamall.nucleo.pantallas.cuenta.PantallaFactura
import com.rutamall.nucleo.pantallas.cuenta.PantallaFacturas
import com.rutamall.nucleo.pantallas.cuenta.PantallaFavoritos
import com.rutamall.nucleo.pantallas.cuenta.PantallaPuntos
import com.rutamall.nucleo.pantallas.inicio.PantallaBienvenida
import com.rutamall.nucleo.pantallas.inicio.PantallaBuscar
import com.rutamall.nucleo.pantallas.inicio.PantallaInicio
import com.rutamall.nucleo.pantallas.local.PantallaLocal
import com.rutamall.nucleo.pantallas.mall.PantallaCampana
import com.rutamall.nucleo.pantallas.mall.PantallaPublicaciones
import com.rutamall.nucleo.pantallas.mapa.PantallaAuto
import com.rutamall.nucleo.pantallas.mapa.PantallaCorregir
import com.rutamall.nucleo.pantallas.mapa.PantallaMapa
import com.rutamall.nucleo.pantallas.ofertas.PantallaOfertas
import com.rutamall.nucleo.pantallas.ruta.PantallaRuta
import com.rutamall.nucleo.pantallas.ruta.icono
import com.rutamall.nucleo.servidor.ErrorServidor
import com.rutamall.nucleo.textos.Textos
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.LocalPie
import com.rutamall.nucleo.ui.comun.LocalReloj
import com.rutamall.nucleo.ui.comun.altoDelPie
import com.rutamall.nucleo.ui.comun.icono
import com.rutamall.nucleo.ui.tema.Tono

private data class Pestana(val ruta: String, val titulo: String, val icono: ImageVector)

/** Cambia de pestaña sin apilar pantallas y recordando cómo estaba cada una. */
fun NavHostController.pestana(r: String) =
    navigate(r) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

/** La app pública completa. El Creador la reutiliza para ver lo mismo que ve el público. */
@Composable
fun Principal(
    z: Piezas,
    enlace: Uri? = null,
    nav: NavHostController = rememberNavController(),
    alUsarEnlace: () -> Unit = {},
) {
    val prefs by z.ajustes.valor.collectAsStateWithLifecycle()
    val config by z.config.valor.collectAsStateWithLifecycle()
    val funciones by z.funciones.collectAsStateWithLifecycle()
    val vitrina by z.vitrina.collectAsStateWithLifecycle()
    val barra = remember { SnackbarHostState() }
    SideEffect { Textos.cambios = config.textos }
    LaunchedEffect(z) { z.puente.avisos.collect { barra.showSnackbar(it, duration = SnackbarDuration.Short) } }
    PonerAlDia(z, prefs)
    LaunchedEffect(enlace) {
        if (enlace == null) return@LaunchedEffect
        abrirEnlace(z, nav, enlace)
        alUsarEnlace()
    }
    val pestanas = buildList {
        add(Pestana("inicio", txt(R.string.comun_inicio), Icons.Rounded.Home))
        add(Pestana("mapa", txt(R.string.comun_mapa), Icons.Rounded.Map))
        if (Funcion.PROMOS in funciones || vitrina.beneficios.isNotEmpty())
            add(Pestana("ofertas", txt(R.string.comun_ofertas), Icons.Rounded.LocalOffer))
        add(Pestana("cuenta", txt(R.string.comun_mi_cuenta), Icons.Rounded.Person))
    }
    val actual = nav.currentBackStackEntryAsState().value?.destination?.route
    val conBarra = prefs.mallId != null && pestanas.any { it.ruta == actual }
    CompositionLocalProvider(LocalReloj provides z.reloj, LocalPie provides altoDelPie(conBarra)) {
        Scaffold(
            // sin barra de pestañas, el aviso quedaría debajo de los botones del teléfono
            snackbarHost = { SnackbarHost(barra, if (conBarra) Modifier else Modifier.navigationBarsPadding()) },
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (conBarra) BarraPestanas(pestanas, actual) { nav.pestana(it) }
            },
        ) { m ->
            Box(Modifier.padding(m)) {
                if (prefs.mallId == null) PantallaBienvenida(z)
                else
                    NavHost(
                        nav,
                        "inicio",
                        enterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(240)) { it / 14 } },
                        exitTransition = { fadeOut(tween(120)) },
                        popEnterTransition = { fadeIn(tween(180)) },
                        popExitTransition = { fadeOut(tween(120)) + slideOutHorizontally(tween(200)) { it / 14 } },
                    ) {
                        pantallas(z, nav)
                    }
            }
        }
    }
}

private fun NavGraphBuilder.pantallas(z: Piezas, nav: NavHostController) {
    composable("inicio") { PantallaInicio(z, nav) }
    composable("mapa") { PantallaMapa(z, nav) }
    composable("ofertas") { PantallaOfertas(z, nav) }
    composable("cuenta") { PantallaCuenta(z, nav) }
    composable("buscar") { PantallaBuscar(z, nav) }
    composable("local/{id}") { PantallaLocal(z, nav, it.dato("id")) }
    composable("corregir/{id}") { PantallaCorregir(z, nav, it.dato("id")) }
    composable("ruta/{id}") { PantallaRuta(z, nav, it.dato("id")) }
    composable("auto") { PantallaAuto(z, nav) }
    composable("acceso/{motivo}") { PantallaAcceso(z, nav, Motivo.valueOf(it.dato("motivo"))) }
    composable("puntos") { PantallaPuntos(z, nav) }
    composable("facturas") { PantallaFacturas(z, nav) }
    composable("favoritos") { PantallaFavoritos(z, nav) }
    composable("ajustes") { PantallaAjustes(z, nav) }
    composable("factura") { PantallaFactura(z, nav, null) }
    composable("factura/{id}") { PantallaFactura(z, nav, it.dato("id")) }
    composable("codigo/{id}") { PantallaCodigo(z, nav, it.dato("id")) }
    composable("comercio") { PantallaComercios(z, nav) }
    composable("comercio/{id}") { PantallaComercio(z, nav, it.dato("id")) }
    composable("comercio/{id}/{parte}") {
        PantallaParteComercio(z, nav, it.dato("id"), ParteComercio.valueOf(it.dato("parte")))
    }
    composable("empleos") { PantallaPublicaciones(z, nav, TipoPublicacion.EMPLEO) }
    composable("disponibles") { PantallaPublicaciones(z, nav, TipoPublicacion.DISPONIBLE) }
    composable("campana/{id}") { PantallaCampana(z, nav, it.dato("id")) }
}

private fun NavBackStackEntry.dato(n: String): String = checkNotNull(arguments?.getString(n)) { "Falta $n en la ruta" }

/** Busca lo nuevo al abrir la app, al entrar con una cuenta y al cambiar de mall. */
@Composable
private fun PonerAlDia(z: Piezas, prefs: Preferencias) {
    LaunchedEffect(z) { z.config.actualizar() }
    LaunchedEffect(z, prefs.demo) { if (prefs.demo && !z.modoLocal) z.quitarEjemplos() }
    LaunchedEffect(z, prefs.sesion) {
        val u = prefs.sesion ?: return@LaunchedEffect
        try {
            z.programa.ponerAlDia(u)
        } catch (e: ErrorServidor) {
            Log.i("Principal", "Sin estado de cuenta: ${e.message}")
        }
    }
    LaunchedEffect(z, prefs.mallId, prefs.sesion) {
        val m = prefs.mallId ?: return@LaunchedEffect
        if (!z.servidor.activo) return@LaunchedEffect
        z.sincronizador.enviar()
        z.sincronizador.enviarTotales()
        z.sincronizador.traer(m)
    }
}

@Composable
private fun BarraPestanas(l: List<Pestana>, actual: String?, ir: (String) -> Unit) =
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        l.forEach { p ->
            NavigationBarItem(
                actual == p.ruta,
                { ir(p.ruta) },
                { Icon(p.icono, null) },
                label = { Text(p.titulo, textAlign = TextAlign.Center) },
                colors =
                    NavigationBarItemDefaults.colors(
                        indicatorColor = Tono.Sol,
                        selectedIconColor = Tono.Tinta,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    ),
            )
        }
    }
