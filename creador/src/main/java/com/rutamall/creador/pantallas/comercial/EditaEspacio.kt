package com.rutamall.creador.pantallas.comercial

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.oficina.EnVenta
import com.rutamall.creador.oficina.pideLocal
import com.rutamall.creador.oficina.problema
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.EligeLocal
import com.rutamall.creador.pantallas.Foto
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.mallDe
import com.rutamall.creador.pantallas.malls.estado
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.datos.TipoEspacio
import com.rutamall.nucleo.datos.nuevoId
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.pantallas.inicio.TarjetaAnuncio
import com.rutamall.nucleo.pantallas.ruta.TarjetaParada
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.FilaLocal
import com.rutamall.nucleo.ui.comun.PresentadoPor
import com.rutamall.nucleo.ui.comun.Vacio
import com.rutamall.nucleo.ui.mapa.Camara
import com.rutamall.nucleo.ui.mapa.Plano
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

/** Lo que ya viene escogido al tocar una semana libre o un espacio. */
class DelCalendario(val id: String?, val tipo: TipoEspacio?, val clave: String?, val desde: LocalDate?)

@Composable
fun PantallaEspacio(t: Taller, nav: NavHostController, mallId: String, con: DelCalendario) {
    val m = modeloDe { EspaciosModelo(t) }
    LaunchedEffect(Unit) { m.carga() }
    val mall = m.mallDe(mallId)
    val todo = m.todo
    Hoja(if (con.id == null) "Apartar un espacio" else "Editar el espacio", { nav.popBackStack() }) {
        m.error?.let { e ->
            item { Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") { m.carga() } }
        }
        if (mall != null && todo != null)
            item {
                val inicial = remember { todo.espacios.firstOrNull { it.id == con.id } ?: nuevoEspacio(m, mallId, con) }
                Edita(m, inicial, mall, todo) { nav.popBackStack() }
            }
    }
}

private fun nuevoEspacio(m: EscaparateModelo, mallId: String, con: DelCalendario): Espacio {
    val desde = con.desde ?: m.hoy().lunes()
    val tipo = con.tipo ?: TipoEspacio.INICIO
    return Espacio(
        nuevoId(),
        mallId,
        tipo,
        con.clave.orEmpty(),
        if (tipo.pideLocal && tipo != TipoEspacio.CATEGORIA) con.clave else null,
        "",
        desde = desde.toString(),
        hasta = desde.plusDays(6).toString(),
    )
}

@Composable
private fun Edita(m: EspaciosModelo, inicial: Espacio, mall: Mall, todo: EnVenta, listo: () -> Unit) {
    var e by rememberSaveable(stateSaver = guardado(Espacio.serializer())) { mutableStateOf(inicial) }
    var foto by remember { mutableStateOf<ByteArray?>(null) }
    val nuevo = todo.espacios.none { it.id == e.id }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (nuevo) EligeTipo(e.tipo) { e = Espacio(e.id, e.mallId, it, titulo = "", desde = e.desde, hasta = e.hasta) }
        Text(
            e.tipo.paraQue,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Donde(e, mall) { e = it }
        if (e.tipo == TipoEspacio.INICIO) {
            Semanas(e) { e = it }
            DeInicio(m, e, foto, { e = it }) { foto = it }
        } else {
            Fecha("Desde", e.desde) { e = e.copy(desde = it) }
            Fecha("Hasta", e.hasta) { e = e.copy(hasta = it) }
        }
    }
    val cruce = todo.cruce(e)
    val problema =
        e.problema() ?: cruce?.let { "Ese espacio ya es de ${it.titulo}, ${fechas(it.desde, it.hasta).lowercase()}." }
    if (e.titulo.isNotBlank()) Muestra(m, e, mall, foto)
    Guardar(e.estado, problema, m.guardando, { m.guarda(e.copy(titulo = e.titulo.trim(), estado = it), foto, listo) })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EligeTipo(actual: TipoEspacio, elige: (TipoEspacio) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TipoEspacio.entries
            .sortedBy { it != TipoEspacio.INICIO }
            .forEach { FilterChip(actual == it, { elige(it) }, { Text(it.titulo) }) }
    }

/** El local o la categoría, según lo que se venda. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Donde(e: Espacio, mall: Mall, cambia: (Espacio) -> Unit) {
    if (e.tipo.pideLocal)
        EligeLocal("Local", mall, mall.porId[e.localId]) { l ->
            val clave = if (e.tipo == TipoEspacio.CATEGORIA) l.categoria.name else l.id
            cambia(e.copy(localId = l.id, clave = clave, titulo = l.name.take(60)))
        }
    if (e.tipo == TipoEspacio.CATEGORIA && e.localId != null)
        Text("Sale de primero en «${Categoria.valueOf(e.clave).titulo}».", style = MaterialTheme.typography.titleSmall)
    val opciones =
        when (e.tipo) {
            TipoEspacio.PATROCINIO -> Categoria.entries.associate { it.name to it.titulo }
            TipoEspacio.SERVICIO -> SERVICIOS
            else -> emptyMap()
        }
    if (opciones.isEmpty()) return
    Campo("¿Quién lo presenta?", e.titulo, ayuda = "Saldrá «Presentado por…»") { cambia(e.copy(titulo = it.take(60))) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        opciones.forEach { (k, n) -> FilterChip(e.clave == k, { cambia(e.copy(clave = k)) }, { Text(n) }) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Semanas(e: Espacio, cambia: (Espacio) -> Unit) {
    val desde = LocalDate.parse(e.desde)
    val cuantas = ((ChronoUnit.DAYS.between(desde, LocalDate.parse(e.hasta)) + 1) / 7).coerceAtLeast(1)
    fun pon(d: LocalDate, n: Long) =
        cambia(e.copy(desde = d.toString(), hasta = d.plusWeeks(n).minusDays(1).toString()))
    Fecha("Empieza", e.desde) { pon(LocalDate.parse(it).lunes(), cuantas) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1L..4L).forEach { n ->
            FilterChip(cuantas == n, { pon(desde, n) }, { Text(if (n == 1L) "1 semana" else "$n semanas") })
        }
    }
    Text("De lunes a domingo, hasta el ${fechaLarga(e.hasta)}.", style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun DeInicio(
    m: EspaciosModelo,
    e: Espacio,
    foto: ByteArray?,
    cambia: (Espacio) -> Unit,
    pon: (ByteArray) -> Unit,
) {
    val mall = m.mallDe(e.mallId)
    Campo("Título", e.titulo) { cambia(e.copy(titulo = it.take(60))) }
    Campo("Texto", e.texto, ayuda = "${e.texto.length} de 140", lineas = 2) { cambia(e.copy(texto = it.take(140))) }
    val ctx = LocalContext.current
    val elegir =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
            if (u != null)
                m.leeFoto(ctx, u) {
                    pon(it)
                    cambia(e.copy(imagen = true))
                }
        }
    // los teléfonos ya guardaron la foto de un anuncio publicado: cambiarla no les llegaría
    if (e.estado == Publica.BORRADOR)
        BotonBorde(
            if (foto == null && !e.imagen) "Agregar una imagen" else "Cambiar la imagen",
            Icons.Rounded.AddPhotoAlternate,
            Modifier.fillMaxWidth(),
        ) {
            elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    Text("Al tocarlo", style = MaterialTheme.typography.titleSmall)
    if (mall != null)
        EligeLocal("Ficha de un local", mall, mall.porId[e.localId]) {
            cambia(e.copy(localId = it.id, destino = ""))
        }
    Campo("O abre esta página", e.destino, ayuda = "Empieza con https://", teclado = KeyboardType.Uri) {
        cambia(e.copy(destino = it.trim().take(300)))
    }
}

/** Las mismas tarjetas de la app pública. */
@Composable
private fun Muestra(m: EspaciosModelo, e: Espacio, mall: Mall, foto: ByteArray?) = VistaPrevia {
    val l = mall.porId[e.localId]
    val fondo = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(16.dp))
    when (e.tipo) {
        TipoEspacio.INICIO ->
            TarjetaAnuncio(e, null) { mod ->
                if (foto == null) m.Foto(Imagenes.deAnuncio(e.id), null, mod)
                else {
                    val img = remember(foto) { BitmapFactory.decodeByteArray(foto, 0, foto.size).asImageBitmap() }
                    Image(img, null, mod, contentScale = ContentScale.Crop)
                }
            }
        TipoEspacio.PATROCINIO,
        TipoEspacio.SERVICIO -> PresentadoPor(e)
        TipoEspacio.PARADA -> Box(fondo) { TarjetaParada(e.titulo, 12, false, {}) {} }
        TipoEspacio.PIN -> if (l != null) ConPin(mall, l, fondo)
        TipoEspacio.CATEGORIA,
        TipoEspacio.NUEVO ->
            if (l != null)
                Surface(fondo) {
                    FilaLocal(
                        l,
                        mall,
                        nuevo = e.tipo == TipoEspacio.NUEVO,
                        anuncio = e.tipo == TipoEspacio.CATEGORIA,
                        alTocar = {},
                    )
                }
    }
}

@Composable
private fun ConPin(mall: Mall, l: Local, modifier: Modifier) {
    val cam = remember(l.id) { Camara() }
    LaunchedEffect(l.id, cam.tam) {
        if (cam.tam == Size.Zero) return@LaunchedEffect
        val (x, y) = l.x.toFloat() to l.y.toFloat()
        cam.encuadra(listOf(Offset(x - 28f, y - 28f), Offset(x + 28f, y + 28f)))
    }
    Plano(mall, l.piso, cam, modifier.fillMaxWidth().height(200.dp), pines = setOf(l.id)) {}
}
