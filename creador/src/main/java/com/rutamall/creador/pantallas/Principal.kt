package com.rutamall.creador.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiOff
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rutamall.creador.Taller
import com.rutamall.creador.laboratorio.Papel
import com.rutamall.creador.oficina.Rol
import com.rutamall.creador.pantallas.ajustes.PantallaAjustes
import com.rutamall.creador.pantallas.ajustes.PantallaBitacora
import com.rutamall.creador.pantallas.ajustes.PantallaCalculadora
import com.rutamall.creador.pantallas.ajustes.PantallaConfiguracion
import com.rutamall.creador.pantallas.ajustes.PantallaEquipo
import com.rutamall.creador.pantallas.ajustes.PantallaExportar
import com.rutamall.creador.pantallas.ajustes.PantallaHistorial
import com.rutamall.creador.pantallas.ajustes.PantallaPublicar
import com.rutamall.creador.pantallas.comercial.DelCalendario
import com.rutamall.creador.pantallas.comercial.PantallaAliados
import com.rutamall.creador.pantallas.comercial.PantallaApertura
import com.rutamall.creador.pantallas.comercial.PantallaCampana
import com.rutamall.creador.pantallas.comercial.PantallaCampanas
import com.rutamall.creador.pantallas.comercial.PantallaCobros
import com.rutamall.creador.pantallas.comercial.PantallaComercial
import com.rutamall.creador.pantallas.comercial.PantallaEspacio
import com.rutamall.creador.pantallas.comercial.PantallaEspacios
import com.rutamall.creador.pantallas.comercial.PantallaEstadoCuenta
import com.rutamall.creador.pantallas.comercial.PantallaEstudio
import com.rutamall.creador.pantallas.comercial.PantallaPublicacion
import com.rutamall.creador.pantallas.comercial.PantallaPublicaciones
import com.rutamall.creador.pantallas.comercial.PantallaReporteMall
import com.rutamall.creador.pantallas.comercial.titulo
import com.rutamall.creador.pantallas.hoy.PantallaHoy
import com.rutamall.creador.pantallas.malls.AlAbrir
import com.rutamall.creador.pantallas.malls.PantallaEditor
import com.rutamall.creador.pantallas.malls.PantallaFicha
import com.rutamall.creador.pantallas.malls.PantallaLetreros
import com.rutamall.creador.pantallas.malls.PantallaLocales
import com.rutamall.creador.pantallas.malls.PantallaMall
import com.rutamall.creador.pantallas.malls.PantallaMalls
import com.rutamall.creador.pantallas.malls.PantallaRecorrido
import com.rutamall.creador.pantallas.pruebas.PantallaProbarCodigo
import com.rutamall.creador.pantallas.pruebas.PantallaProbarFactura
import com.rutamall.creador.pantallas.pruebas.PantallaProbarRutas
import com.rutamall.creador.pantallas.pruebas.PantallaPruebas
import com.rutamall.creador.pantallas.pruebas.PantallaSimular
import com.rutamall.creador.pantallas.pruebas.PantallaVerComo
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.datos.TipoEspacio
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.pantallas.ruta.icono
import com.rutamall.nucleo.ui.comun.LocalPie
import com.rutamall.nucleo.ui.comun.LocalReloj
import com.rutamall.nucleo.ui.comun.altoDelPie
import com.rutamall.nucleo.ui.pestana
import com.rutamall.nucleo.ui.tema.Tono
import java.time.LocalDate

private enum class Seccion(val titulo: String, val icono: ImageVector) {
    HOY("Hoy", Icons.Rounded.Today),
    MALLS("Malls", Icons.Rounded.Map),
    COMERCIAL("Comercial", Icons.Rounded.Handshake),
    PRUEBAS("Pruebas", Icons.Rounded.Science),
    AJUSTES("Ajustes", Icons.Rounded.Tune);

    val ruta
        get() = name.lowercase()
}

@Composable
fun Creador(t: Taller, rol: Rol, nav: NavHostController = rememberNavController()) {
    val barra = remember { SnackbarHostState() }
    LaunchedEffect(t) { t.avisos.collect { barra.showSnackbar(it, duration = SnackbarDuration.Short) } }
    LaunchedEffect(t) {
        t.publicada.actualizar()
        t.ediciones.traer()
    }
    if (!t.modoLocal) LaunchedEffect(t) { t.bd.q().ultimoCambio().collect { t.envio.envia() } }
    val actual = nav.currentBackStackEntryAsState().value?.destination?.route
    val conBarra = Seccion.entries.any { it.ruta == actual }
    CompositionLocalProvider(LocalReloj provides t.reloj, LocalPie provides altoDelPie(conBarra)) {
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (conBarra)
                    Column {
                        if (t.modoLocal) AvisoLocal()
                        Barra(actual) { nav.pestana(it) }
                    }
            },
        ) { m ->
            Box(Modifier.padding(m)) {
                NavHost(nav, Seccion.HOY.ruta) { pantallas(t, rol, nav) }
                // arriba: abajo taparía los botones con los que se responde
                SnackbarHost(barra, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp))
            }
        }
    }
}

/** Siempre a la vista mientras no haya servidor. */
@Composable
private fun AvisoLocal() =
    Row(
        Modifier.fillMaxWidth().background(Tono.Sol).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.WifiOff, null, Modifier.size(18.dp), tint = Tono.Tinta)
        Text(
            "Modo local: nada de esto llega al público",
            Modifier.padding(start = 8.dp),
            color = Tono.Tinta,
            style = MaterialTheme.typography.labelLarge,
        )
    }

@Composable
private fun Barra(actual: String?, ir: (String) -> Unit) =
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        Seccion.entries.forEach { p ->
            NavigationBarItem(
                actual == p.ruta,
                { ir(p.ruta) },
                { Icon(p.icono, null) },
                label = { Etiqueta(p.titulo) },
                colors =
                    NavigationBarItemDefaults.colors(
                        indicatorColor = Selva,
                        selectedIconColor = Color.White,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    ),
            )
        }
    }

/** Son cinco pestañas: con la letra al doble, sus nombres no caben. El resto de la pantalla sí crece. */
@Composable
private fun Etiqueta(t: String) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1.25f))) {
        Text(t, textAlign = TextAlign.Center, maxLines = 1)
    }
}

private fun NavGraphBuilder.pantallas(t: Taller, rol: Rol, nav: NavHostController) {
    val dueno = rol == Rol.DUENO
    composable("hoy") { PantallaHoy(t, nav, dueno) }
    composable("malls") { PantallaMalls(t, nav) }
    composable("mall/{mall}") { PantallaMall(t, nav, it.dato("mall")) }
    composable("locales/{mall}") { PantallaLocales(t, nav, it.dato("mall")) }
    composable("ficha/{mall}/{id}") { PantallaFicha(t, nav, it.dato("mall"), it.dato("id")) }
    composable("editor/{mall}?local={local}&piso={piso}&x={x}&y={y}&nuevo={nuevo}", EDITOR) {
        val con = AlAbrir(it.opcional("local"), it.propuesta(), it.opcional("nuevo") != null)
        PantallaEditor(t, nav, it.dato("mall"), con)
    }
    composable("letreros/{mall}") { PantallaLetreros(t, nav, it.dato("mall")) }
    composable("recorrido/{mall}") { PantallaRecorrido(t, nav, it.dato("mall")) }
    composable("comercial") { if (dueno) PantallaComercial(nav) else PantallaAliados(t, nav, false) }
    composable("pruebas") { PantallaPruebas(t, nav) }
    composable("vercomo/{papel}") { PantallaVerComo(t, nav, Papel.valueOf(it.dato("papel"))) }
    composable("simular") { PantallaSimular(t, nav) }
    composable("rutas") { PantallaProbarRutas(t, nav) }
    composable("factura") { PantallaProbarFactura(t, nav) }
    composable("codigo") { PantallaProbarCodigo(t, nav) }
    composable("ajustes") { PantallaAjustes(t, nav, dueno) }
    composable("exportar") { PantallaExportar(t, nav) }
    if (dueno) {
        composable("aliados") { PantallaAliados(t, nav, true) }
        composable("espacios") { PantallaEspacios(t, nav) }
        composable("espacio/{mall}?id={id}&tipo={tipo}&clave={clave}&desde={desde}", ESPACIO) {
            val tipo = it.opcional("tipo")?.let(TipoEspacio::valueOf)
            val desde = it.opcional("desde")?.let(LocalDate::parse)
            val con = DelCalendario(it.opcional("id"), tipo, it.opcional("clave"), desde)
            PantallaEspacio(t, nav, it.dato("mall"), con)
        }
        composable("apertura") { PantallaApertura(t, nav) }
        composable("publicaciones/{tipo}") {
            PantallaPublicaciones(t, nav, TipoPublicacion.valueOf(it.dato("tipo")))
        }
        composable("publicacion/{mall}/{tipo}?id={id}", ID) {
            PantallaPublicacion(t, nav, it.dato("mall"), TipoPublicacion.valueOf(it.dato("tipo")), it.opcional("id"))
        }
        composable("campanas") { PantallaCampanas(t, nav) }
        composable("campana/{mall}?id={id}", ID) { PantallaCampana(t, nav, it.dato("mall"), it.opcional("id")) }
        composable("reporte") { PantallaReporteMall(t, nav) }
        composable("estudio") { PantallaEstudio(t, nav) }
        composable("cobros") { PantallaCobros(t, nav) }
        composable("estado") { PantallaEstadoCuenta(t, nav) }
        composable("config") { PantallaConfiguracion(t, nav) }
        composable("publicar/{canal}?version={version}", listOf(navArgument("version") { nullable = true })) {
            PantallaPublicar(t, nav, it.dato("canal"), it.opcional("version")?.toLong())
        }
        composable("historial") { PantallaHistorial(t, nav) }
        composable("calculadora") { PantallaCalculadora(t, nav) }
        composable("equipo") { PantallaEquipo(t, nav) }
        composable("bitacora") { PantallaBitacora(t, nav) }
    }
}

private fun opcionales(vararg n: String) = n.map { navArgument(it) { nullable = true } }

private val EDITOR = opcionales("local", "piso", "x", "y", "nuevo")
private val ESPACIO = opcionales("id", "tipo", "clave", "desde")
private val ID = opcionales("id")

private fun NavBackStackEntry.opcional(n: String): String? = arguments?.getString(n)

private fun NavBackStackEntry.dato(n: String): String = checkNotNull(opcional(n)) { "Falta $n en la ruta" }

/** La posición que propuso alguien, para verla en el plano antes de decidir. */
private fun NavBackStackEntry.propuesta(): Triple<Int, Double, Double>? {
    val piso = opcional("piso")?.toIntOrNull() ?: return null
    return Triple(piso, opcional("x")?.toDoubleOrNull() ?: return null, opcional("y")?.toDoubleOrNull() ?: return null)
}
