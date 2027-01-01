package com.rutamall.nucleo.pantallas.cuenta

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Tema
import com.rutamall.nucleo.pantallas.comercio.activo
import com.rutamall.nucleo.puntos.miles
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.Elegir
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.Interruptor
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.pie
import com.rutamall.nucleo.ui.modelo
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.min
import kotlinx.coroutines.launch

@Composable
fun PantallaAjustes(z: Piezas, nav: NavHostController) {
    val m = modelo { CuentaModelo(z) }
    val p by z.ajustes.valor.collectAsStateWithLifecycle()
    val u by m.usuario.collectAsStateWithLifecycle()
    val funciones by m.funciones.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Encabezado(txt(R.string.cuenta_ajustes), { nav.popBackStack() })
        LazyColumn(contentPadding = PaddingValues(bottom = pie(30.dp))) {
            item { Seccion(txt(R.string.cuenta_rutas)) }
            item {
                Interruptor(
                    txt(R.string.cuenta_indicaciones_por_voz),
                    txt(R.string.cuenta_lee_cada_paso_en_voz),
                    p.voz,
                ) { v ->
                    z.ajustes.cambia { it.copy(voz = v) }
                }
            }
            item {
                Interruptor(
                    txt(R.string.comun_evitar_escaleras),
                    txt(R.string.cuenta_usa_solo_elevadores_coches_de),
                    p.accesible,
                ) { v ->
                    z.ajustes.cambia { it.copy(accesible = v) }
                }
            }
            item { Seccion(txt(R.string.cuenta_colores)) }
            item {
                val temas =
                    listOf(
                        Tema.SISTEMA to txt(R.string.cuenta_automatico),
                        Tema.CLARO to txt(R.string.cuenta_claro),
                        Tema.OSCURO to txt(R.string.cuenta_oscuro),
                    )
                Elegir(temas, p.tema, Modifier.padding(horizontal = 20.dp)) { t ->
                    z.ajustes.cambia { it.copy(tema = t) }
                }
            }
            item { Seccion(txt(R.string.cuenta_mapas)) }
            item { MapasAlDia(z, m) }
            if (Funcion.MEDICION in funciones) {
                item { Seccion(txt(R.string.cuenta_privacidad)) }
                item {
                    Interruptor(
                        txt(R.string.cuenta_contar_uso),
                        txt(R.string.cuenta_contar_uso_detalle),
                        p.medir == true,
                        z.medicion::acepta,
                    )
                }
            }
            if (u != null) {
                item { Seccion(txt(R.string.cuenta_tu_cuenta)) }
                item { Sesion(z, m) { nav.popBackStack() } }
            }
        }
    }
}

@Composable
private fun MapasAlDia(z: Piezas, m: CuentaModelo) {
    val man by z.mapas.manifiesto.collectAsStateWithLifecycle()
    var nota by remember { mutableStateOf<String?>(null) }
    var busca by remember { mutableStateOf(false) }
    var fuentes by rememberSaveable { mutableStateOf(false) }
    val total = man.malls.sumOf { it.stores }
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(txt(R.string.cuenta_mapas_del, fechaLarga(man.generated)), style = MaterialTheme.typography.titleMedium)
        Text(
            nota ?: txt(R.string.cuenta_locales_en_malls_se_revisan, miles(total.toLong()), man.malls.size),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BotonBorde(txt(R.string.cuenta_actualizar_mapas), Icons.Rounded.Refresh, Modifier.fillMaxWidth(), !busca) {
            busca = true
            nota = txt(R.string.cuenta_buscando)
            m.actualizarMapas {
                nota = it
                busca = false
            }
        }
        TextButton({ fuentes = true }, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {
            Text(txt(R.string.cuenta_de_donde_salen_los_datos))
        }
    }
    if (fuentes) DialogoFuentes { fuentes = false }
}

@Composable
private fun DialogoFuentes(cerrar: () -> Unit) =
    AlertDialog(
        cerrar,
        title = { Text(txt(R.string.cuenta_de_donde_salen_los_datos)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(txt(R.string.cuenta_locales_y_horarios_directorios_pub))
                Text(txt(R.string.cuenta_forma_de_los_edificios_colaborador))
                Text(txt(R.string.cuenta_rutamall_es_independiente_no_perte))
            }
        },
        confirmButton = { TextButton(cerrar) { Text(txt(R.string.comun_entendido)) } },
    )

@Composable
private fun Sesion(z: Piezas, m: CuentaModelo, alSalir: () -> Unit) {
    var borra by rememberSaveable { mutableStateOf(false) }
    val rojo = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
    Column(Modifier.padding(horizontal = 8.dp)) {
        Text(
            if (z.servidor.activo) txt(R.string.cuenta_tus_datos_se_guardan_en)
            else txt(R.string.cuenta_tus_datos_se_guardan_solo),
            Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            {
                z.cuentas.salir()
                alSalir()
            },
            Modifier.heightIn(min = 48.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(txt(R.string.cuenta_cerrar_sesion))
        }
        DescargarDatos(m)
        TextButton({ borra = true }, Modifier.heightIn(min = 48.dp), colors = rojo) {
            Icon(Icons.Rounded.DeleteForever, null, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(txt(R.string.cuenta_borrar_mi_cuenta))
        }
    }
    if (borra)
        AlertDialog(
            { borra = false },
            title = { Text(txt(R.string.cuenta_borrar_tu_cuenta)) },
            text = { Text(txt(R.string.cuenta_se_borran_tus_puntos_cupones)) },
            confirmButton = {
                TextButton(
                    {
                        borra = false
                        m.borrarCuenta(alSalir)
                    },
                    colors = rojo,
                ) {
                    Text(txt(R.string.comun_borrar))
                }
            },
            dismissButton = { TextButton({ borra = false }) { Text(txt(R.string.cuenta_conservar)) } },
        )
}

@Composable
private fun DescargarDatos(m: CuentaModelo) {
    val ctx = LocalContext.current
    val guardar =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) m.guardarMisDatos(ctx, uri)
        }
    TextButton({ guardar.launch("mis-datos-rutamall.json") }, Modifier.heightIn(min = 48.dp).testTag("mis-datos")) {
        Icon(Icons.Rounded.Download, null, Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(txt(R.string.cuenta_descargar_mis_datos))
    }
}

/** El inicio de un periodo sin lo que ya dice el final: «12» y «25 de octubre de 2026». */
fun inicioCorto(desde: String, hasta: String): String =
    when {
        desde.take(7) == hasta.take(7) -> fechaLarga(desde).substringBefore(" de ")
        desde.take(4) == hasta.take(4) -> fechaLarga(desde).substringBeforeLast(" de ")
        else -> fechaLarga(desde)
    }

fun fechaLarga(s: String): String =
    try {
        LocalDate.parse(s).format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale("es")))
    } catch (_: DateTimeParseException) {
        s
    }
