package com.rutamall.nucleo.pantallas.local

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Comentario
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Resena
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Motivo
import com.rutamall.nucleo.ui.comun.Avatar
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.Ejemplo
import com.rutamall.nucleo.ui.comun.Estrellas
import com.rutamall.nucleo.ui.comun.Formulario
import com.rutamall.nucleo.ui.comun.LocalReloj
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.hace
import com.rutamall.nucleo.ui.conCuenta
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take

private val ESTRELLA = Color(0xFFF0A400)

/** Reseñas y, debajo, preguntas. */
internal fun LazyListScope.opiniones(
    z: Piezas,
    m: LocalModelo,
    l: Local,
    mall: Mall,
    resenas: List<Resena>,
    comentarios: List<Comentario>,
    yo: String?,
    nav: NavHostController,
) {
    item {
        Column(
            Modifier.padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (resenas.isEmpty())
                Text(txt(R.string.local_se_la_primera_persona_en, l.name), style = MaterialTheme.typography.bodyLarge)
            else ResumenResenas(resenas)
            val mia = resenas.firstOrNull { it.usuarioId == yo }
            if (m.opina) FormularioResena(l, mia, { m.opina = false }) { n, t -> m.opinar(l, mall.id, n, t) }
            else
                BotonBorde(
                    if (mia != null) txt(R.string.local_editar_mi_resena) else txt(R.string.local_escribir_una_resena),
                    Icons.Rounded.StarBorder,
                    Modifier.fillMaxWidth(),
                ) {
                    nav.conCuenta(z, Motivo.OPINAR) { m.opina = true }
                }
        }
    }
    items(resenas, key = { it.id }) { r ->
        FilaResena(r, r.usuarioId == yo, { m.reporta("RESENA", r.id) }) { m.hacer { z.opiniones.borrar(r) } }
    }
    item { Seccion(txt(R.string.local_preguntas)) }
    item {
        Preguntar(m) { nav.conCuenta(z, Motivo.OPINAR) { m.comentar(l, mall.id) } }
    }
    items(comentarios.filter { it.respuestaA == null }, key = { it.id }) { k ->
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            val reportar = { c: Comentario -> m.reporta("COMENTARIO", c.id) }
            FilaComentario(k, yo, { m.respondeA = k }, reportar) { m.hacer { z.opiniones.borrar(k) } }
            comentarios
                .filter { it.respuestaA == k.id }
                .sortedBy { it.fecha }
                .forEach { r ->
                    Box(Modifier.padding(start = 42.dp, top = 8.dp)) {
                        FilaComentario(r, yo, null, reportar) { m.hacer { z.opiniones.borrar(r) } }
                    }
                }
        }
    }
}

@Composable
private fun ResumenResenas(l: List<Resena>) {
    val prom = l.map { it.estrellas }.average()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("%.1f".format(prom), style = MaterialTheme.typography.displayMedium)
            Estrellas(prom)
            Text(
                if (l.size == 1) txt(R.string.local_1_resena) else txt(R.string.local_resenas, l.size),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Column(Modifier.weight(1f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            for (n in 5 downTo 1) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$n", Modifier.width(20.dp), style = MaterialTheme.typography.labelSmall)
                LinearProgressIndicator(
                    { l.count { it.estrellas == n } / l.size.toFloat() },
                    Modifier.weight(1f).height(8.dp).clip(CircleShape),
                    color = ESTRELLA,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    drawStopIndicator = {},
                )
            }
        }
    }
}

@Composable
private fun FilaResena(r: Resena, mia: Boolean, reportar: () -> Unit, borrar: () -> Unit) =
    Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Avatar(r.nombre)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    r.nombre,
                    Modifier.weight(1f, false),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (r.demo) Ejemplo()
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Estrellas(r.estrellas.toDouble(), 14.dp)
                Text(
                    hace(r.fecha, LocalReloj.current.millis()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (r.texto.isNotEmpty())
                Text(r.texto, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
        }
        if (mia)
            IconButton(borrar) {
                Icon(Icons.Rounded.DeleteOutline, txt(R.string.local_borrar_mi_resena), Modifier.size(20.dp))
            }
        else if (!r.demo) BotonReportar(reportar)
    }

@Composable
private fun Preguntar(m: LocalModelo, enviar: () -> Unit) =
    Column(Modifier.padding(horizontal = 20.dp)) {
        val suyo by m.suyo.collectAsStateWithLifecycle()
        suyo?.let {
            Text(
                txt(R.string.local_respondes_como, it.nombre),
                Modifier.padding(bottom = 4.dp),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        m.respondeA?.let {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    txt(R.string.local_respondes_a, it.nombre),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                )
                TextButton({ m.respondeA = null }) { Text(txt(R.string.comun_cancelar)) }
            }
        }
        OutlinedTextField(
            m.pregunta,
            { m.pregunta = it.take(400) },
            Modifier.fillMaxWidth().testTag("pregunta"),
            placeholder = {
                Text(
                    if (m.respondeA == null) txt(R.string.local_pregunta_algo_sobre_este_local)
                    else txt(R.string.local_tu_respuesta)
                )
            },
            shape = RoundedCornerShape(16.dp),
            trailingIcon = {
                IconButton(enviar, enabled = m.pregunta.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Rounded.Send, txt(R.string.local_enviar))
                }
            },
        )
    }

@Composable
private fun FormularioResena(l: Local, mia: Resena?, cerrar: () -> Unit, publicar: (Int, String) -> Unit) {
    var n by rememberSaveable { mutableIntStateOf(mia?.estrellas ?: 0) }
    var t by rememberSaveable { mutableStateOf(mia?.texto.orEmpty()) }
    Formulario(
        txt(R.string.local_tu_resena_de, l.name),
        txt(R.string.comun_publicar),
        n > 0,
        cerrar,
        { publicar(n, t) },
    ) {
        Row {
            for (i in 1..5) IconButton({ n = i }, Modifier.weight(1f).height(48.dp).testTag("estrella-$i")) {
                Icon(
                    if (i <= n) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    if (i == 1) txt(R.string.local_1_estrella) else txt(R.string.local_estrellas, i),
                    Modifier.size(34.dp),
                    tint = ESTRELLA,
                )
            }
        }
        OutlinedTextField(
            t,
            { t = it.take(600) },
            Modifier.fillMaxWidth().testTag("resena-texto"),
            label = { Text(txt(R.string.local_cuenta_tu_experiencia_opcional)) },
            minLines = 3,
        )
    }
}
