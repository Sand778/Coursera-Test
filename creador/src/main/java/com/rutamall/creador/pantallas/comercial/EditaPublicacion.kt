package com.rutamall.creador.pantallas.comercial

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.oficina.EnVenta
import com.rutamall.creador.oficina.problema
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.EligeLocal
import com.rutamall.creador.pantallas.EligeVarios
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.mallDe
import com.rutamall.creador.pantallas.malls.estado
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.PlanoTocable
import com.rutamall.nucleo.avisos.Avisos
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.datos.nuevoId
import com.rutamall.nucleo.pantallas.inicio.AvisosMall
import com.rutamall.nucleo.pantallas.mall.DatosPublicacion
import com.rutamall.nucleo.pantallas.ofertas.TarjetaBeneficio
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.Interruptor
import com.rutamall.nucleo.ui.comun.Vacio
import kotlinx.coroutines.launch

@Composable
fun PantallaPublicacion(t: Taller, nav: NavHostController, mallId: String, tipo: TipoPublicacion, id: String?) {
    val m = modeloDe { PublicacionesModelo(t) }
    LaunchedEffect(Unit) { m.carga() }
    val mall = m.mallDe(mallId)
    val todo = m.todo
    Hoja(tipo.uno, { nav.popBackStack() }) {
        m.error?.let { e ->
            item { Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") { m.carga() } }
        }
        if (mall != null && todo != null)
            item {
                val inicial = remember {
                    todo.publicaciones.firstOrNull { it.id == id } ?: nueva(m, mallId, tipo)
                }
                Edita(m, inicial, mall, todo) { nav.popBackStack() }
            }
    }
}

private fun nueva(m: EscaparateModelo, mallId: String, tipo: TipoPublicacion): Publicacion {
    val dias =
        when (tipo) {
            TipoPublicacion.EMPLEO -> m.limites.empleoDias
            TipoPublicacion.AVISO,
            TipoPublicacion.FAVORITOS -> 7
            else -> 30
        }
    return Publicacion(
        nuevoId(),
        mallId,
        tipo,
        titulo = "",
        desde = m.hoy().toString(),
        hasta = m.hoy().plusDays(dias - 1L).toString(),
        pagado = tipo == TipoPublicacion.BENEFICIO || tipo == TipoPublicacion.FAVORITOS,
    )
}

/** Qué se pregunta en cada tipo: título, su ejemplo y el detalle. */
private val TipoPublicacion.preguntas: Triple<String, String, String>
    get() =
        when (this) {
            TipoPublicacion.AVISO -> Triple("¿Qué pasa?", "Como «Abrimos hasta las 10 p. m.»", "Detalle")
            TipoPublicacion.EMPLEO -> Triple("Puesto", "Como «Cajero a medio tiempo»", "Requisitos")
            TipoPublicacion.DISPONIBLE -> Triple("Nombre del espacio", "Como «Local 24»", "Detalle")
            TipoPublicacion.BENEFICIO -> Triple("Beneficio", "Como «10 % los martes»", "Condiciones")
            TipoPublicacion.FAVORITOS -> Triple("Título del aviso", "Corto: es lo que más se lee", "Texto")
        }

@Composable
private fun Edita(m: PublicacionesModelo, inicial: Publicacion, mall: Mall, todo: EnVenta, listo: () -> Unit) {
    var p by rememberSaveable(stateSaver = guardado(Publicacion.serializer())) { mutableStateOf(inicial) }
    val (titulo, ejemplo, detalle) = p.tipo.preguntas
    val corto = p.tipo == TipoPublicacion.FAVORITOS
    val largo = if (corto) 160 else 600
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (p.tipo == TipoPublicacion.FAVORITOS || p.tipo == TipoPublicacion.EMPLEO)
            EligeLocal("Local", mall, mall.porId[p.localId]) { p = p.copy(localId = it.id) }
        Campo(titulo, p.titulo, ayuda = ejemplo) { p = p.copy(titulo = it.take(80)) }
        Campo(detalle, p.detalle, ayuda = "${p.detalle.length} de $largo", lineas = 3) {
            p = p.copy(detalle = it.take(largo))
        }
        if (p.tipo == TipoPublicacion.DISPONIBLE) {
            Campo("Metros cuadrados", p.metros?.toString().orEmpty(), teclado = KeyboardType.Number) {
                p = p.copy(metros = it.take(6).toIntOrNull()?.takeIf { n -> n > 0 })
            }
            Text("Toca en el plano dónde está", style = MaterialTheme.typography.titleSmall)
        }
    }
    if (p.tipo == TipoPublicacion.DISPONIBLE) {
        val x = p.x
        val y = p.y
        PlanoTocable(mall, if (x != null && y != null) Punto(x, y) else null, p.piso) { piso, o ->
            p = p.copy(piso = piso, x = o.x, y = o.y)
        }
    }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (p.tipo == TipoPublicacion.EMPLEO || p.tipo == TipoPublicacion.DISPONIBLE)
            Campo("Contacto", p.contacto, ayuda = "Teléfono o correo. Lo verá todo el mundo.") {
                p = p.copy(contacto = it.take(80))
            }
        if (p.tipo == TipoPublicacion.BENEFICIO)
            EligeVarios("¿Dónde aplica?", mall, p.locales) { p = p.copy(locales = it) }
        Fecha("Desde", p.desde) { p = p.copy(desde = it) }
        Fecha("Hasta", p.hasta) { p = p.copy(hasta = it) }
    }
    if (!corto) Interruptor("Es pagado", "Lleva la palabra «Anuncio».", p.pagado) { p = p.copy(pagado = it) }
    if (p.titulo.isNotBlank()) Muestra(m, p, mall)
    val tope = m.limites.avisosLocalMes
    val lleno = "Ese local ya mandó su aviso de este mes.".takeIf { corto && todo.avisosDelMes(p) >= tope }
    Guardar(
        p.estado,
        p.problema(),
        m.guardando,
        {
            m.guarda(
                p.copy(titulo = p.titulo.trim(), detalle = p.detalle.trim(), contacto = p.contacto.trim(), estado = it),
                listo,
            )
        },
        lleno,
    )
}

@Composable
private fun Muestra(m: PublicacionesModelo, p: Publicacion, mall: Mall) = VistaPrevia {
    when (p.tipo) {
        TipoPublicacion.AVISO -> AvisosMall(listOf(p))
        TipoPublicacion.BENEFICIO -> Column(Modifier.padding(16.dp)) { TarjetaBeneficio(p, mall) }
        TipoPublicacion.EMPLEO,
        TipoPublicacion.DISPONIBLE -> Tarjeta { DatosPublicacion(m.t.lab.piezas, p, mall) }
        TipoPublicacion.FAVORITOS -> Notificacion(m, p, mall)
    }
}

/** Parecida a la del teléfono, y un botón para recibirla de verdad. */
@Composable
internal fun Notificacion(m: EscaparateModelo, p: Publicacion, mall: Mall) {
    val ctx = LocalContext.current
    fun prueba() =
        if (Avisos.permitido(ctx)) Avisos.mostrar(ctx, p) else m.t.avisa("Este teléfono no permite avisos del Creador.")
    val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { prueba() }
    Tarjeta {
        Text(
            "RutaMall+ · Anuncio · ${mall.porId[p.localId]?.name.orEmpty()}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(p.titulo, style = MaterialTheme.typography.titleMedium)
        if (p.detalle.isNotEmpty()) Text(p.detalle)
        BotonBorde("Probarlo en este teléfono", Icons.Rounded.NotificationsActive, Modifier.fillMaxWidth()) {
            if (Build.VERSION.SDK_INT >= 33 && !Avisos.permitido(ctx))
                pedir.launch(Manifest.permission.POST_NOTIFICATIONS)
            else prueba()
        }
    }
    val l = m.limites
    Nota(
        "Le llega a quien guardó el local y aceptó avisos, entre las ${l.avisosHoraDesde}:00 y las " +
            "${l.avisosHoraHasta}:00. Máximo ${l.avisosLocalMes} al mes por local y ${l.avisosPersonaSemana} por " +
            "semana por persona."
    )
}
