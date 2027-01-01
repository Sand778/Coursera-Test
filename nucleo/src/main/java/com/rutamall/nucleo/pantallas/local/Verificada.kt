package com.rutamall.nucleo.pantallas.local

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OutlinedFlag
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.FotoLocal
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.Ejemplo
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.FotoGuardada
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.abrir
import com.rutamall.nucleo.ui.tema.Tono

/** Lo que el local cuenta de sí mismo, ya aprobado por el equipo. Si no hay nada, no aparece. */
@Composable
internal fun Verificada(z: Piezas, m: LocalModelo, l: Local) {
    val ficha by m.ficha.collectAsStateWithLifecycle()
    val fotos by m.fotos.collectAsStateWithLifecycle()
    val f = ficha
    val galeria = fotos.filter { !it.logo }
    if (f == null && fotos.isEmpty()) return
    val ctx = LocalContext.current
    fun abrir(uri: String) {
        if (!ctx.abrir(Intent(Intent.ACTION_VIEW, uri.toUri())))
            z.puente.avisa(txt(R.string.local_no_hay_app_para_abrir))
    }
    Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            fotos
                .firstOrNull { it.logo }
                ?.let {
                    FotoGuardada(
                        z,
                        Imagenes.deFoto(it),
                        txt(R.string.local_logo_de, l.name),
                        Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(Color.White),
                        ContentScale.Fit,
                    )
                }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!f?.descripcion.isNullOrEmpty()) Text(f.descripcion, style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Insignia(txt(R.string.local_verificado), Tono.Turquesa)
                    if (f?.demo == true || fotos.any { it.demo }) Ejemplo()
                }
            }
        }
        if (galeria.isNotEmpty()) Galeria(z, m, l, galeria)
        if (!f?.whatsapp.isNullOrEmpty())
            FilaMenu(
                Icons.AutoMirrored.Rounded.Chat,
                Tono.TurquesaOscuro,
                txt(R.string.local_whatsapp),
                "+${f.whatsapp}",
            ) {
                abrir("https://wa.me/${f.whatsapp}")
            }
        if (!f?.instagram.isNullOrEmpty())
            FilaMenu(
                Icons.Rounded.PhotoCamera,
                Tono.Coral,
                txt(R.string.local_instagram),
                "@${f.instagram}",
            ) {
                abrir("https://www.instagram.com/${f.instagram}")
            }
    }
}

@Composable
private fun Galeria(z: Piezas, m: LocalModelo, l: Local, fotos: List<FotoLocal>) {
    var grande by rememberSaveable { mutableStateOf<String?>(null) }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(fotos, key = { _, f -> f.id }) { i, f ->
            FotoGuardada(
                z,
                Imagenes.deFoto(f),
                txt(R.string.local_fotos_de, i + 1, l.name),
                Modifier.size(width = 220.dp, height = 150.dp)
                    .clip(MaterialTheme.shapes.large)
                    .clickable { grande = f.id }
                    .testTag("foto-$i"),
            )
        }
    }
    fotos
        .firstOrNull { it.id == grande }
        ?.let { f ->
            Dialog({ grande = null }, DialogProperties(usePlatformDefaultWidth = false)) {
                Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
                    FotoGuardada(
                        z,
                        Imagenes.deFoto(f),
                        txt(R.string.local_fotos_de, fotos.indexOf(f) + 1, l.name),
                        Modifier.fillMaxSize(),
                        ContentScale.Fit,
                    )
                    Row(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                        val blanco = IconButtonDefaults.iconButtonColors(contentColor = Color.White)
                        IconButton(
                            {
                                grande = null
                                m.reporta("FOTO", f.id)
                            },
                            colors = blanco,
                        ) {
                            Icon(Icons.Rounded.OutlinedFlag, txt(R.string.local_reportar))
                        }
                        IconButton({ grande = null }, colors = blanco) {
                            Icon(Icons.Rounded.Close, txt(R.string.local_cerrar_foto))
                        }
                    }
                }
            }
        }
}
