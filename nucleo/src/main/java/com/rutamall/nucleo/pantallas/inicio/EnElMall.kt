package com.rutamall.nucleo.pantallas.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.Ejemplo
import com.rutamall.nucleo.ui.comun.EtiquetaAnuncio
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.FotoGuardada
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.VioAnuncio
import com.rutamall.nucleo.ui.comun.alTocarAnuncio
import com.rutamall.nucleo.ui.tema.Tono
import com.rutamall.nucleo.vitrina.Vitrina

/** Evento, cierre u horario especial que puso el mall. */
@Composable
fun AvisosMall(l: List<Publicacion>) =
    Column(
        Modifier.padding(horizontal = 20.dp).padding(top = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        l.forEach { a ->
            Surface(
                Modifier.fillMaxWidth(),
                MaterialTheme.shapes.medium,
                MaterialTheme.colorScheme.secondaryContainer,
                MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Campaign, null)
                    Column(Modifier.weight(1f)) {
                        Text(a.titulo, style = MaterialTheme.typography.titleMedium)
                        if (a.detalle.isNotEmpty()) Text(a.detalle, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (a.desde == a.hasta) fechaLarga(a.hasta)
                            else txt(R.string.inicio_hasta_el, fechaLarga(a.hasta)),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (a.demo) Ejemplo()
                    }
                }
            }
        }
    }

/** El anuncio de la semana. */
@Composable
internal fun AnuncioInicio(z: Piezas, e: Espacio, nav: NavHostController) {
    VioAnuncio(z, e)
    TarjetaAnuncio(e, alTocarAnuncio(z, e, nav)) { FotoGuardada(z, Imagenes.deAnuncio(e.id), null, it) }
}

/** Cómo se ve. El Creador la usa para la vista previa. */
@Composable
fun TarjetaAnuncio(e: Espacio, tocar: (() -> Unit)?, foto: @Composable (Modifier) -> Unit) {
    val forma = MaterialTheme.shapes.large
    Column(
        Modifier.padding(horizontal = 20.dp)
            .padding(top = 18.dp)
            .fillMaxWidth()
            .clip(forma)
            .background(MaterialTheme.colorScheme.surface)
            .then(if (tocar == null) Modifier else Modifier.clickable(role = Role.Button, onClick = tocar))
            .testTag("anuncio")
    ) {
        if (e.imagen) foto(Modifier.fillMaxWidth().aspectRatio(2.2f).clip(forma))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EtiquetaAnuncio()
                if (e.demo) Ejemplo()
            }
            Text(e.titulo, style = MaterialTheme.typography.titleLarge)
            if (e.texto.isNotEmpty()) Text(e.texto, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Empleos, locales disponibles y campañas. Cada fila aparece solo si hay algo que ver. */
@Composable
internal fun MasEnElMall(v: Vitrina, mall: Mall, nav: NavHostController) {
    if (v.campanas.isEmpty() && v.empleos.isEmpty() && v.disponibles.isEmpty()) return
    Column {
        Seccion(txt(R.string.inicio_mas_en, mall.short))
        v.campanas.forEach { c ->
            FilaMenu(Icons.Rounded.ConfirmationNumber, Tono.Coral, c.nombre, txt(R.string.mall_campanas)) {
                nav.navigate("campana/${c.id}")
            }
        }
        if (v.empleos.isNotEmpty()) {
            val n = v.empleos.size
            FilaMenu(
                Icons.Rounded.WorkOutline,
                Tono.Cobalto,
                txt(R.string.mall_empleos),
                if (n == 1) txt(R.string.mall_empleos_1) else txt(R.string.mall_empleos_cuantos, n),
            ) {
                nav.navigate("empleos")
            }
        }
        if (v.disponibles.isNotEmpty()) {
            val n = v.disponibles.size
            FilaMenu(
                Icons.Rounded.Key,
                Tono.TurquesaOscuro,
                txt(R.string.mall_disponibles),
                if (n == 1) txt(R.string.mall_disponibles_1) else txt(R.string.mall_disponibles_cuantos, n),
            ) {
                nav.navigate("disponibles")
            }
        }
    }
}

/** Se pregunta una sola vez y las dos respuestas pesan igual. Se puede cambiar en Ajustes. */
@Composable
internal fun PreguntaMedicion(z: Piezas) =
    Surface(
        Modifier.padding(horizontal = 20.dp).padding(top = 18.dp).fillMaxWidth(),
        MaterialTheme.shapes.large,
        MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(txt(R.string.inicio_medir_titulo), style = MaterialTheme.typography.titleLarge)
            Text(txt(R.string.inicio_medir_texto), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonBorde(txt(R.string.comun_no_gracias), modifier = Modifier.weight(1f)) { z.medicion.acepta(false) }
                BotonBorde(txt(R.string.comun_permitir), modifier = Modifier.weight(1f)) { z.medicion.acepta(true) }
            }
        }
    }
