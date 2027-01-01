package com.rutamall.creador.pantallas.hoy

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.oficina.Pendiente
import com.rutamall.creador.pantallas.Foto
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.mallDe
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.ui.tema.Tono

/** Lo que el local escribió. El público lo ve cuando se aprueba. */
@Composable
internal fun TarjetaFicha(m: HoyModelo, p: Pendiente.Ficha, nav: NavHostController) {
    val mall = m.mallDe(p.ficha.mallId)
    val l = mall?.porId?.get(p.id)
    val f = p.ficha
    Tarjeta {
        Encima(Icons.Rounded.Storefront, Tono.Cobalto, "${l?.name ?: "Un local"} cambió su ficha", mall?.name.orEmpty())
        if (f.descripcion.isNotEmpty()) Text("«${f.descripcion}»")
        val redes = listOf("WhatsApp: +${f.whatsapp}" to f.whatsapp, "Instagram: @${f.instagram}" to f.instagram)
        redes.filter { it.second.isNotEmpty() }.forEach { Text(it.first, style = MaterialTheme.typography.titleSmall) }
        Decision(
            m,
            p,
            ver = if (l == null) null else "Ver el local" to { nav.navigate("ficha/${mall.id}/${l.id}") },
        )
    }
}

@Composable
internal fun TarjetaFoto(m: HoyModelo, p: Pendiente.Foto) {
    val mall = m.mallDe(p.foto.mallId)
    val nombre = mall?.porId?.get(p.foto.localId)?.name ?: "un local"
    Tarjeta {
        Encima(
            Icons.Rounded.Image,
            Tono.Turquesa,
            if (p.foto.logo) "Logo de $nombre" else "Foto de $nombre",
            mall?.name.orEmpty(),
        )
        m.Foto(
            Imagenes.deFoto(p.foto),
            "Foto que mandó $nombre",
            Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(12.dp)),
        )
        Decision(m, p)
    }
}

/** Reportar no borra nada: aquí se decide. */
@Composable
internal fun TarjetaReportado(m: HoyModelo, p: Pendiente.Reportado) {
    val mall = m.mallDe(p.mallId)
    val nombre = mall?.porId?.get(p.localId)?.name ?: "un local"
    val (que, deQuien) =
        when (p.tipo) {
            "RESENA" -> "una reseña" to "La escribió"
            "COMENTARIO" -> "un comentario" to "Lo escribió"
            "PRECIO" -> "un precio" to "Lo anotó"
            else -> "una foto" to ""
        }
    Tarjeta {
        Encima(
            Icons.Rounded.Flag,
            Tono.Coral,
            "Reportaron $que de $nombre",
            listOfNotNull(
                    if (p.personas > 1) "${p.personas} personas" else "Una persona",
                    p.motivo.ifEmpty { null }?.let { "«$it»" },
                )
                .joinToString(": "),
        )
        if (p.tipo == "FOTO")
            m.Foto(
                "${p.localId}/${p.ref}.jpg",
                "Foto reportada",
                Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(12.dp)),
            )
        else {
            Text("«${p.texto}»")
            if (p.autor.isNotEmpty()) Text("$deQuien ${p.autor}.", style = MaterialTheme.typography.bodySmall)
        }
        Decision(m, p, "Dejarla igual", "Quitarla")
    }
}
