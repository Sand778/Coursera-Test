package com.rutamall.nucleo.pantallas.cuenta

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.avisos.Avisos
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Canje
import com.rutamall.nucleo.datos.Usuario
import com.rutamall.nucleo.puntos.miles
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Motivo
import com.rutamall.nucleo.ui.comun.Avatar
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Cabecera
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.FilaLocal
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.Formulario
import com.rutamall.nucleo.ui.comun.Interruptor
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.comun.colorHex
import com.rutamall.nucleo.ui.comun.pie
import com.rutamall.nucleo.ui.conCuenta
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.tema.Tono
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch

@Composable
fun PantallaCuenta(z: Piezas, nav: NavHostController) {
    val m = modelo { CuentaModelo(z) }
    val u by m.usuario.collectAsStateWithLifecycle()
    val funciones by m.funciones.collectAsStateWithLifecycle()
    val codigos by m.codigos.collectAsStateWithLifecycle()
    val puntos by m.puntos.collectAsStateWithLifecycle()
    val comercios by m.comercios.collectAsStateWithLifecycle()
    var nombre by rememberSaveable { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item { CabeceraCuenta(z, u, { nav.conCuenta(z, Motivo.ENTRAR) {} }) { nombre = true } }
        u?.let { x -> if (nombre) item { FormularioNombre(m, x.usuario) { nombre = false } } }
        if (codigos.isNotEmpty() && Funcion.PROMOS in funciones) {
            item { Seccion(txt(R.string.cuenta_codigos_listos_para_usar)) }
            items(codigos, key = { it.id }) { c -> FilaCodigo(c) { nav.navigate("codigo/${c.id}") } }
        }
        item { Spacer(Modifier.height(14.dp)) }
        if (Funcion.PUNTOS in funciones)
            item {
                FilaMenu(
                    Icons.Rounded.Stars,
                    Tono.Sol,
                    txt(R.string.cuenta_mis_puntos),
                    if (u == null) txt(R.string.cuenta_registra_tus_facturas_y_gana)
                    else txt(R.string.cuenta_tienes_puntos, miles(puntos)),
                    Modifier.testTag("mis-puntos"),
                ) {
                    nav.conCuenta(z, Motivo.FACTURA) { navigate("puntos") }
                }
            }
        if (u != null && (Funcion.PUNTOS in funciones || Funcion.CAMPANAS in funciones))
            item {
                FilaMenu(
                    Icons.Rounded.Receipt,
                    Tono.Cobalto,
                    txt(R.string.cuenta_mis_facturas),
                    txt(R.string.cuenta_las_que_ya_registraste),
                ) {
                    nav.navigate("facturas")
                }
            }
        item {
            FilaMenu(
                Icons.Rounded.Favorite,
                Tono.Coral,
                txt(R.string.cuenta_favoritos),
                txt(R.string.cuenta_las_tiendas_que_guardaste),
            ) {
                nav.navigate("favoritos")
            }
        }
        if (z.compartido)
            item {
                FilaMenu(
                    Icons.Rounded.Storefront,
                    Tono.Turquesa,
                    txt(R.string.comun_tengo_un_local),
                    if (comercios.isEmpty()) txt(R.string.cuenta_publica_ofertas_y_muestra_tus)
                    else comercios.joinToString { it.nombre },
                    Modifier.testTag("tengo-un-local"),
                ) {
                    nav.conCuenta(z, Motivo.LOCAL) { navigate("comercio") }
                }
            }
        item {
            FilaMenu(
                Icons.Rounded.Settings,
                Tono.Tinta2,
                txt(R.string.cuenta_ajustes),
                txt(R.string.cuenta_voz_escaleras_colores_y_mapas),
            ) {
                nav.navigate("ajustes")
            }
        }
    }
}

@Composable
private fun CabeceraCuenta(z: Piezas, u: Usuario?, entrar: () -> Unit, cambiarNombre: () -> Unit) {
    Cabecera {
        if (u == null)
            Column(Modifier.padding(20.dp).padding(end = 60.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    txt(R.string.comun_mi_cuenta),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.displaySmall,
                )
                if (z.compartido) {
                    Text(
                        txt(R.string.cuenta_no_la_necesitas_para_buscar),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD5DEFA),
                    )
                    BotonSol(
                        txt(R.string.cuenta_entrar_o_crear_cuenta),
                        modifier = Modifier.padding(top = 6.dp).testTag("entrar"),
                        alTocar = entrar,
                    )
                }
            }
        else
            Row(
                Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Avatar(u.usuario, 66.dp, u.color)
                Column(Modifier.weight(1f).padding(end = 60.dp)) {
                    Text(u.usuario, style = MaterialTheme.typography.headlineMedium)
                    Text(u.correo, color = Color(0xFFD5DEFA), style = MaterialTheme.typography.bodyMedium)
                    TextButton(
                        cambiarNombre,
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = Tono.Sol),
                    ) {
                        Text(txt(R.string.cuenta_cambiar_nombre))
                    }
                }
            }
    }
}

@Composable
private fun FormularioNombre(m: CuentaModelo, actual: String, cerrar: () -> Unit) {
    var n by rememberSaveable { mutableStateOf(actual) }
    var error by remember { mutableStateOf<String?>(null) }
    Formulario(
        txt(R.string.cuenta_nombre_de_usuario),
        txt(R.string.comun_guardar),
        n.isNotBlank(),
        cerrar,
        { m.cambiarNombre(n, { error = it }, cerrar) },
        Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp),
    ) {
        OutlinedTextField(
            n,
            {
                n = it.take(20)
                error = null
            },
            Modifier.fillMaxWidth().testTag("nombre"),
            singleLine = true,
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
        )
    }
}

/** Código que todavía se puede usar en caja. */
@Composable
internal fun FilaCodigo(c: Canje, abrir: () -> Unit) =
    Surface(
        abrir,
        Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = Tono.Turquesa,
        contentColor = Tono.Tinta,
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.QrCode2, null, Modifier.size(34.dp))
            Column(Modifier.weight(1f)) {
                Text(c.titulo, style = MaterialTheme.typography.titleMedium)
                Text(c.codigo, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
        }
    }

/** El permiso se pide solo cuando la persona enciende los avisos. */
@Composable
private fun Avisarme(z: Piezas) {
    val m = modelo { CuentaModelo(z) }
    val ctx = LocalContext.current
    val p by z.ajustes.valor.collectAsStateWithLifecycle()
    val l = z.config.actual.limites
    val pedir =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (Avisos.permitido(ctx)) m.avisos(true) else z.puente.avisa(txt(R.string.cuenta_avisos_sin_permiso))
        }
    Interruptor(
        txt(R.string.cuenta_avisarme),
        txt(R.string.cuenta_avisarme_detalle, l.avisosPersonaSemana, hora(l.avisosHoraDesde), hora(l.avisosHoraHasta)),
        p.avisos && Avisos.permitido(ctx),
    ) { si ->
        if (!si || Avisos.permitido(ctx)) m.avisos(si)
        else if (Build.VERSION.SDK_INT >= 33) pedir.launch(Manifest.permission.POST_NOTIFICATIONS)
        else z.puente.avisa(txt(R.string.cuenta_avisos_sin_permiso))
    }
}

private fun hora(h: Int) = LocalTime.of(h % 24, 0).format(DateTimeFormatter.ofPattern("h a", Locale("es")))

@Composable
fun PantallaFavoritos(z: Piezas, nav: NavHostController) {
    val lista by remember { z.favoritos.lista }.collectAsStateWithLifecycle(null)
    val ab by z.malls.abierto.collectAsStateWithLifecycle()
    val man by z.mapas.manifiesto.collectAsStateWithLifecycle()
    val mall = ab?.mall ?: return
    val todos = lista ?: return
    val aqui = todos.mapNotNull { mall.porId[it.localId] }
    Column(Modifier.fillMaxSize()) {
        Encabezado(txt(R.string.cuenta_favoritos), { nav.popBackStack() })
        LazyColumn(contentPadding = PaddingValues(top = 12.dp, bottom = pie(12.dp))) {
            if (todos.isNotEmpty() && z.tiene(Funcion.AVISOS_FAVORITOS)) item { Avisarme(z) }
            items(aqui, key = { it.id }) { FilaLocal(it, mall, alTocar = { nav.navigate("local/${it.id}") }) }
            if (todos.isEmpty())
                item {
                    Vacio(
                        Icons.Rounded.FavoriteBorder,
                        txt(R.string.cuenta_guarda_tus_tiendas),
                        txt(R.string.cuenta_toca_el_corazon_en_la),
                        boton = txt(R.string.cuenta_buscar_una_tienda),
                    ) {
                        nav.navigate("buscar")
                    }
                }
            items(man.malls.filter { o -> o.id != mall.id && todos.any { it.mallId == o.id } }, key = { it.id }) { o ->
                FilaMenu(
                    Icons.Rounded.Store,
                    colorHex(o.color),
                    txt(R.string.cuenta_ver_los_de, o.short),
                    todos
                        .count { it.mallId == o.id }
                        .let { if (it == 1) txt(R.string.cuenta_1_tienda) else txt(R.string.cuenta_tiendas, it) },
                ) {
                    z.malls.abrir(o.id)
                }
            }
        }
    }
}
