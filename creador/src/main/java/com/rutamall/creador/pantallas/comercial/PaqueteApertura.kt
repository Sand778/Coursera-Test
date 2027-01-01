package com.rutamall.creador.pantallas.comercial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.oficina.PaqueteApertura
import com.rutamall.creador.oficina.paqueteApertura
import com.rutamall.creador.oficina.problema
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.EligeLocal
import com.rutamall.creador.pantallas.EligeMall
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.mallDe
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.datos.nuevoId
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.FilaLocal
import com.rutamall.nucleo.ui.comun.Vacio
import java.time.LocalDate

class AperturaModelo(t: Taller) : EscaparateModelo(t) {
    fun crea(a: PaqueteApertura, listo: () -> Unit) =
        cambia("Listo: el paquete quedó programado.", listo) {
            // el aviso va primero: es el que tiene límite por mes
            it.guarda(a.aviso)
            it.guarda(a.destacado)
            it.guarda(a.insignia)
        }
}

/** Para un local que abre: primer lugar en su categoría, insignia «Nuevo» y un aviso, con las mismas fechas. */
@Composable
fun PantallaApertura(t: Taller, nav: NavHostController) {
    val m = modeloDe { AperturaModelo(t) }
    LaunchedEffect(Unit) { m.carga() }
    var mallId by rememberSaveable { mutableStateOf(m.malls.first().id) }
    var localId by rememberSaveable { mutableStateOf<String?>(null) }
    var desde by rememberSaveable { mutableStateOf(m.hoy().toString()) }
    var titulo by rememberSaveable { mutableStateOf("") }
    var detalle by rememberSaveable { mutableStateOf("") }
    val ids = rememberSaveable { List(3) { nuevoId() } }
    val dias = m.limites.aperturaDias
    val mall = m.mallDe(mallId)
    val todo = m.todo
    Hoja("Paquete de apertura", { nav.popBackStack() }) {
        item { Nota("$dias días de primer lugar en su categoría, la insignia «Nuevo» y un aviso a quien lo guardó.") }
        item {
            EligeMall(m.malls, mallId) {
                mallId = it
                localId = null
            }
        }
        m.error?.let { e ->
            item { Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") { m.carga() } }
        }
        if (mall == null || todo == null) return@Hoja
        val l = mall.porId[localId]
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EligeLocal("Local", mall, l) {
                    localId = it.id
                    if (titulo.isBlank()) titulo = "${it.name} ya abrió".take(80)
                }
                Fecha("Empieza", desde) { desde = it }
                Campo("Título del aviso", titulo) { titulo = it.take(80) }
                Campo("Texto del aviso", detalle, ayuda = "${detalle.length} de 160", lineas = 2) {
                    detalle = it.take(160)
                }
            }
        }
        if (l == null) return@Hoja
        val a = paqueteApertura(ids, mallId, l, LocalDate.parse(desde), dias, titulo, detalle)
        item {
            VistaPrevia {
                Tarjeta {
                    FilaLocal(l, mall, nuevo = true, anuncio = true, alTocar = {})
                    Text(
                        "De primero en «${l.categoria.titulo}», " +
                            "${fechas(a.destacado.desde, a.destacado.hasta).lowercase()}"
                    )
                }
                Notificacion(m, a.aviso, mall)
            }
        }
        item {
            val cruce = listOf(a.destacado, a.insignia).firstNotNullOfOrNull { todo.cruce(it) }
            val falta =
                a.aviso.problema()
                    ?: cruce?.let {
                        "${it.lugar(mall)} ya es de ${it.titulo}, ${fechas(it.desde, it.hasta).lowercase()}."
                    }
                    ?: "Ese local ya mandó su aviso de este mes."
                        .takeIf {
                            todo.avisosDelMes(a.aviso) >= m.limites.avisosLocalMes
                        }
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (falta != null) Text(falta, color = MaterialTheme.colorScheme.error)
                BotonSol(
                    "Crear el paquete",
                    Icons.Rounded.Celebration,
                    Modifier.fillMaxWidth(),
                    falta == null && !m.guardando,
                ) {
                    m.crea(a) { nav.navigate("espacios") { popUpTo("comercial") } }
                }
            }
        }
    }
}
