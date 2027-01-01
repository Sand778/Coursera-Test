package com.rutamall.nucleo.ui.comun

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.textos.txt

/** Va en todo lo pagado. */
@Composable
fun EtiquetaAnuncio(modifier: Modifier = Modifier) =
    Insignia(
        txt(R.string.comun_anuncio),
        MaterialTheme.colorScheme.inverseSurface,
        modifier,
        MaterialTheme.colorScheme.inverseOnSurface,
    )

/** Cuenta que se vio, una vez por cada vez que aparece. */
@Composable fun VioAnuncio(z: Piezas, e: Espacio) = LaunchedEffect(e.id) { z.medicion.vio(e) }

/** «Presentado por…», en una categoría o un servicio. */
@Composable
fun Presentado(z: Piezas, e: Espacio?, modifier: Modifier = Modifier) {
    if (e == null) return
    VioAnuncio(z, e)
    PresentadoPor(e, modifier)
}

@Composable
fun PresentadoPor(e: Espacio, modifier: Modifier = Modifier) =
    Row(
        modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        EtiquetaAnuncio()
        Text(txt(R.string.comun_presentado_por, e.titulo), style = MaterialTheme.typography.labelLarge)
        if (e.demo) Ejemplo()
    }

/** Lleva a donde dice el anuncio: una página o el local. */
@Composable
fun alTocarAnuncio(z: Piezas, e: Espacio, nav: NavHostController): (() -> Unit)? {
    val ctx = LocalContext.current
    val local = e.localId
    if (e.destino.isEmpty() && local == null) return null
    return {
        z.medicion.toco(e)
        if (e.destino.isEmpty()) nav.navigate("local/$local")
        else if (!ctx.abrir(Intent(Intent.ACTION_VIEW, e.destino.toUri())))
            z.puente.avisa(txt(R.string.puente_sin_navegador))
    }
}

/** Foto guardada por un local o un anuncio. No ocupa lugar mientras no esté. */
@Composable
fun FotoGuardada(
    z: Piezas,
    ruta: String,
    descripcion: String?,
    modifier: Modifier = Modifier,
    escala: ContentScale = ContentScale.Crop,
) {
    val img by produceState<ImageBitmap?>(null, ruta) { value = z.fichas.imagenes.leer(ruta) }
    img?.let { Image(it, descripcion, modifier, contentScale = escala) }
}
