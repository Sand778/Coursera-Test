package com.rutamall.nucleo.pantallas.mall

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Modelo
import com.rutamall.nucleo.ui.PedidoMapa
import com.rutamall.nucleo.ui.comun.Ejemplo
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.comun.EtiquetaAnuncio
import com.rutamall.nucleo.ui.comun.pie
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.pestana

class MallModelo(z: Piezas) : Modelo(z) {
    val vitrina = z.vitrina
}

/** Empleos o locales disponibles del mall abierto. */
@Composable
fun PantallaPublicaciones(z: Piezas, nav: NavHostController, tipo: TipoPublicacion) {
    val m = modelo { MallModelo(z) }
    val v by m.vitrina.collectAsStateWithLifecycle()
    val ab by m.abierto.collectAsStateWithLifecycle()
    val mall = ab?.mall ?: return
    val empleos = tipo == TipoPublicacion.EMPLEO
    val l = if (empleos) v.empleos else v.disponibles
    Column(Modifier.fillMaxSize()) {
        Encabezado(txt(if (empleos) R.string.mall_empleos else R.string.mall_disponibles), { nav.popBackStack() })
        LazyColumn(
            contentPadding = PaddingValues(20.dp, 20.dp, 20.dp, pie(20.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(l, key = { it.id }) { Tarjeta(z, it, mall, nav) }
            if (l.isEmpty())
                item { Text(txt(if (empleos) R.string.mall_sin_empleos else R.string.mall_sin_disponibles)) }
        }
    }
}

@Composable
private fun Tarjeta(z: Piezas, p: Publicacion, mall: Mall, nav: NavHostController) =
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.large, MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DatosPublicacion(z, p, mall)
            val piso = p.piso
            val x = p.x
            val y = p.y
            if (piso != null && x != null && y != null)
                TextButton(
                    {
                        z.puente.mapa = PedidoMapa(disponible = p.id)
                        nav.pestana("mapa")
                    },
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text(txt(R.string.mall_ver_en_el_mapa))
                }
        }
    }

/** Lo que se lee igual en la lista y en el mapa. */
@Composable
fun DatosPublicacion(z: Piezas, p: Publicacion, mall: Mall) {
    val ctx = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (p.pagado) EtiquetaAnuncio()
        if (p.demo) Ejemplo()
    }
    Text(p.titulo, style = MaterialTheme.typography.titleLarge)
    val donde =
        listOfNotNull(
            mall.porId[p.localId]?.name,
            p.piso?.let { mall.nombrePiso(it) },
            p.metros?.let { txt(R.string.mapa_metros_cuadrados, it) },
        )
    if (donde.isNotEmpty()) Text(donde.joinToString(" · "), style = MaterialTheme.typography.labelLarge)
    if (p.detalle.isNotEmpty()) Text(p.detalle, style = MaterialTheme.typography.bodyMedium)
    Text(
        txt(R.string.inicio_hasta_el, fechaLarga(p.hasta)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (p.contacto.isNotEmpty())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(txt(R.string.mall_contacto, p.contacto), Modifier.weight(1f))
            TextButton({
                ctx.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText(p.titulo, p.contacto))
                z.puente.avisa(txt(R.string.mall_contacto_copiado))
            }) {
                Text(txt(R.string.mall_copiar))
            }
        }
}
