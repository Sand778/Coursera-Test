package com.rutamall.nucleo.pantallas.comercio

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.FichaLocal
import com.rutamall.nucleo.datos.FotoLocal
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.datos.Revision
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.FotoGuardada
import com.rutamall.nucleo.ui.comun.Insignia
import com.rutamall.nucleo.ui.comun.pie
import com.rutamall.nucleo.ui.tema.Tono
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MiFichaModelo(z: Piezas, id: String) : DelComercio(z, id) {
    /** Lo último que mandó el local: lo que espera revisión, o lo que ya se ve. */
    val ficha: StateFlow<Pair<Boolean, FichaLocal?>> =
        deEste
            .flatMapLatest { z.db.p().fichas(it.localId) }
            .map { l -> true to l.filter { !it.demo }.maxByOrNull { it.fecha } }
            .mantener(false to null)
    val fotos =
        deEste.flatMapLatest { z.db.p().fotos(it.localId) }.map { l -> l.filter { !it.demo } }.mantener(emptyList())
    val tope
        get() = z.config.actual.limites.fotosPorLocal

    var subiendo by mutableStateOf(false)
        private set

    init {
        hacer { z.fichas.refrescar(deEste.first().localId) }
    }

    fun enviar(c: Comercio, descripcion: String, whatsapp: String, instagram: String) = hacer {
        z.fichas.enviar(c, descripcion, whatsapp, instagram)
        avisa(txt(R.string.ficha_enviada))
    }

    fun foto(ctx: Context, c: Comercio, u: Uri, logo: Boolean) = hacer {
        subiendo = true
        try {
            val b = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } }
            z.fichas.foto(c, b ?: throw IOException("vacía"), logo)
            avisa(txt(R.string.ficha_enviada))
        } catch (e: IOException) {
            Log.i("Ficha", "No se pudo abrir la foto", e)
            avisa(txt(R.string.ficha_foto_danada))
        } finally {
            subiendo = false
        }
    }

    fun borrar(f: FotoLocal) = hacer { z.fichas.borrar(f) }
}

@Composable
internal fun MiFicha(m: MiFichaModelo) {
    val comercio by m.comercio.collectAsStateWithLifecycle()
    val estado by m.ficha.collectAsStateWithLifecycle()
    val (cargada, ficha) = estado
    val c = comercio ?: return
    if (!cargada) return
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(20.dp).padding(bottom = pie()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ficha?.let { EstadoRevision(it.estado) }
        key(ficha?.fecha) { Datos(m, c, ficha) }
        Fotos(m, c)
    }
}

@Composable
private fun Datos(m: MiFichaModelo, c: Comercio, ficha: FichaLocal?) {
    var des by rememberSaveable { mutableStateOf(ficha?.descripcion.orEmpty()) }
    var wa by rememberSaveable { mutableStateOf(ficha?.whatsapp.orEmpty()) }
    var ig by rememberSaveable { mutableStateOf(ficha?.instagram.orEmpty()) }
    val ancho = Modifier.fillMaxWidth()
    OutlinedTextField(
        des,
        { des = it.take(400) },
        ancho.testTag("ficha-descripcion"),
        label = { Text(txt(R.string.ficha_descripcion)) },
        minLines = 3,
    )
    OutlinedTextField(
        wa,
        { wa = it.take(20) },
        ancho.testTag("ficha-whatsapp"),
        label = { Text(txt(R.string.ficha_whatsapp)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
    )
    OutlinedTextField(
        ig,
        { ig = it.take(60) },
        ancho.testTag("ficha-instagram"),
        label = { Text(txt(R.string.ficha_instagram)) },
        prefix = { Text("@") },
        singleLine = true,
    )
    BotonSol(
        txt(R.string.ficha_enviar),
        modifier = ancho.testTag("ficha-enviar"),
        activo = (des + wa + ig).isNotBlank(),
    ) {
        m.enviar(c, des, wa, ig)
    }
}

@Composable
private fun Fotos(m: MiFichaModelo, c: Comercio) {
    val fotos by m.fotos.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var esLogo by rememberSaveable { mutableStateOf(false) }
    val elegir =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
            if (u != null) m.foto(ctx, c, u, esLogo)
        }
    fun pedir(logo: Boolean) {
        esLogo = logo
        elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    val logos = fotos.filter { it.logo }
    val otras = fotos.filter { !it.logo }
    val usadas = otras.count { it.estado != Revision.RECHAZADA }
    Titulo(txt(R.string.ficha_logo))
    logos.forEach { Foto(m, it, 1) }
    BotonBorde(
        if (m.subiendo) txt(R.string.ficha_subiendo)
        else txt(if (logos.isEmpty()) R.string.ficha_agregar_logo else R.string.ficha_cambiar_logo),
        Icons.Rounded.AddPhotoAlternate,
        Modifier.fillMaxWidth(),
        !m.subiendo,
    ) {
        pedir(true)
    }
    Titulo(txt(R.string.ficha_fotos, usadas, m.tope))
    otras.forEachIndexed { i, f -> Foto(m, f, i + 1) }
    if (usadas < m.tope)
        BotonBorde(
            txt(if (m.subiendo) R.string.ficha_subiendo else R.string.ficha_agregar_foto),
            Icons.Rounded.AddPhotoAlternate,
            Modifier.fillMaxWidth(),
            !m.subiendo,
        ) {
            pedir(false)
        }
    Text(
        txt(R.string.ficha_explica),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Titulo(t: String) =
    Text(t, Modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)

@Composable
private fun Foto(m: MiFichaModelo, f: FotoLocal, n: Int) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FotoGuardada(
            m.z,
            Imagenes.deFoto(f),
            null,
            Modifier.size(84.dp).clip(MaterialTheme.shapes.medium),
            if (f.logo) ContentScale.Fit else ContentScale.Crop,
        )
        EstadoRevision(f.estado, Modifier.weight(1f))
        IconButton({ m.borrar(f) }) { Icon(Icons.Rounded.DeleteOutline, txt(R.string.ficha_borrar_foto, n)) }
    }

@Composable
private fun EstadoRevision(e: Revision, modifier: Modifier = Modifier) =
    Row(modifier) {
        when (e) {
            Revision.REVISION -> Insignia(txt(R.string.ficha_en_revision), Tono.Sol)
            Revision.APROBADA -> Insignia(txt(R.string.ficha_aprobada), Tono.Turquesa)
            Revision.RECHAZADA -> Insignia(txt(R.string.ficha_rechazada), Tono.Coral, frente = Tono.Tinta)
        }
    }
