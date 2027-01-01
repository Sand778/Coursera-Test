package com.rutamall.nucleo.pantallas.cuenta

import android.content.ActivityNotFoundException
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.pantallas.comercio.activo
import com.rutamall.nucleo.pantallas.local.abrir
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.Modelo
import com.rutamall.nucleo.ui.Motivo
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Cabecera
import com.rutamall.nucleo.ui.comun.Elegir
import com.rutamall.nucleo.ui.modelo
import kotlin.math.max
import kotlinx.coroutines.flow.take

class AccesoModelo(z: Piezas) : Modelo(z) {
    val sesion = z.cuentas.sesion.mantener(z.cuentas.id)
    var ocupado by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)

    fun enviar(nueva: Boolean, usuario: String, correo: String, clave: String) {
        if (ocupado) return
        error = null
        ocupado = true
        hacer({ error = it }) {
            try {
                if (nueva) z.cuentas.registrar(usuario, correo, clave) else z.cuentas.entrar(correo, clave)
            } finally {
                ocupado = false
            }
        }
    }

    fun recuperar(correo: String) =
        hacer({ error = it }) {
            z.cuentas.recuperar(correo)
            avisa(txt(R.string.cuenta_te_enviamos_un_correo_para))
        }
}

/** Pide la cuenta solo cuando hace falta, dice para qué y devuelve a la persona a lo que estaba haciendo. */
@Composable
fun PantallaAcceso(z: Piezas, nav: NavHostController, motivo: Motivo) {
    val m = modelo { AccesoModelo(z) }
    val sesion by m.sesion.collectAsStateWithLifecycle()
    LaunchedEffect(sesion) {
        if (sesion == null) return@LaunchedEffect
        val luego = z.puente.alEntrar
        z.puente.alEntrar = null
        nav.popBackStack()
        luego?.invoke(nav)
    }
    val volver: () -> Unit = {
        z.puente.alEntrar = null
        nav.popBackStack()
    }
    BackHandler(onBack = volver)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()) {
        Cabecera {
            IconButton(volver, Modifier.padding(start = 4.dp, top = 6.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, txt(R.string.comun_volver))
            }
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 30.dp, bottom = 24.dp)) {
                Text(
                    txt(R.string.cuenta_tu_cuenta),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.displaySmall,
                )
                Text(
                    paraQue(motivo),
                    Modifier.padding(top = 8.dp).widthIn(max = 420.dp),
                    color = Color(0xFFD5DEFA),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        Formulario(z, m)
    }
}

private fun paraQue(m: Motivo) =
    when (m) {
        Motivo.OPINAR -> txt(R.string.cuenta_crea_tu_cuenta_para_opinar)
        Motivo.CODIGO -> txt(R.string.cuenta_crea_tu_cuenta_para_usar)
        Motivo.FACTURA -> txt(R.string.cuenta_crea_tu_cuenta_para_registrar)
        Motivo.LOCAL -> txt(R.string.cuenta_crea_tu_cuenta_para_administrar)
        Motivo.ENTRAR -> txt(R.string.cuenta_sirve_para_opinar_usar_ofertas)
    }

@Composable
private fun Formulario(z: Piezas, m: AccesoModelo) {
    var nueva by rememberSaveable { mutableStateOf(true) }
    var usuario by rememberSaveable { mutableStateOf("") }
    var correo by rememberSaveable { mutableStateOf("") }
    // la contraseña no se guarda: si el sistema cierra la app, se escribe otra vez
    var clave by remember { mutableStateOf("") }
    val foco = LocalFocusManager.current
    val enviar = {
        foco.clearFocus()
        m.enviar(nueva, usuario, correo, clave)
    }
    Column(
        Modifier.padding(24.dp).navigationBarsPadding().widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Elegir(listOf(true to txt(R.string.cuenta_crear_cuenta), false to txt(R.string.cuenta_ya_tengo)), nueva) {
            nueva = it
            m.error = null
        }
        if (nueva)
            OutlinedTextField(
                usuario,
                { usuario = it.take(20) },
                Modifier.fillMaxWidth().testTag("usuario"),
                label = { Text(txt(R.string.cuenta_nombre_de_usuario)) },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Person, null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
        OutlinedTextField(
            correo,
            { correo = it },
            Modifier.fillMaxWidth().testTag("correo").semantics { contentType = ContentType.EmailAddress },
            label = { Text(if (nueva) txt(R.string.cuenta_correo) else txt(R.string.cuenta_correo_o_usuario)) },
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Mail, null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )
        CampoClave(clave, { clave = it }, nueva, enviar)
        m.error?.let {
            Text(
                it,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        BotonSol(
            if (m.ocupado) txt(R.string.cuenta_un_momento)
            else if (nueva) txt(R.string.cuenta_crear_mi_cuenta) else txt(R.string.cuenta_entrar),
            modifier = Modifier.fillMaxWidth().testTag("enviar"),
            activo = !m.ocupado,
            alTocar = enviar,
        )
        if (!nueva && z.servidor.activo)
            TextButton({ m.recuperar(correo) }, Modifier.align(Alignment.CenterHorizontally)) {
                Text(txt(R.string.cuenta_olvide_mi_contrasena))
            }
        if (z.cuentas.socialDisponible) Social(z, m)
        else
            Text(
                txt(R.string.cuenta_tu_cuenta_se_guarda_solo),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
    }
}

@Composable
private fun CampoClave(clave: String, alEscribir: (String) -> Unit, nueva: Boolean, enviar: () -> Unit) {
    var ver by remember { mutableStateOf(false) }
    OutlinedTextField(
        clave,
        alEscribir,
        Modifier.fillMaxWidth().testTag("clave").semantics {
            contentType = if (nueva) ContentType.NewPassword else ContentType.Password
        },
        label = { Text(txt(R.string.cuenta_contrasena)) },
        supportingText = if (nueva) ({ Text(txt(R.string.cuenta_8_caracteres_o_mas_con)) }) else null,
        singleLine = true,
        leadingIcon = { Icon(Icons.Rounded.Lock, null) },
        trailingIcon = {
            IconButton({ ver = !ver }) {
                Icon(
                    if (ver) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    if (ver) txt(R.string.cuenta_ocultar_contrasena) else txt(R.string.cuenta_ver_contrasena),
                )
            }
        },
        visualTransformation = if (ver) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { enviar() }),
    )
}

@Composable
private fun Social(z: Piezas, m: AccesoModelo) {
    val ctx = LocalContext.current
    fun abrir(p: String, nombre: String) {
        try {
            CustomTabsIntent.Builder().build().launchUrl(ctx, z.cuentas.paginaSocial(p))
        } catch (e: ActivityNotFoundException) {
            Log.i("Acceso", "Sin navegador", e)
            m.error = txt(R.string.cuenta_no_encontramos_un_navegador_para, nombre)
        }
    }
    Text(
        txt(R.string.cuenta_o_entra_con),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BotonBorde("Google", modifier = Modifier.weight(1f)) { abrir("google", "Google") }
        BotonBorde("Facebook", modifier = Modifier.weight(1f)) { abrir("facebook", "Facebook") }
    }
}
