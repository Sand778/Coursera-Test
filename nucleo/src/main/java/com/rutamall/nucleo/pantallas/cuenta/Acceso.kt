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
import com.rutamall.nucleo.pantallas.comercio.activo
import com.rutamall.nucleo.pantallas.local.abrir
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
            avisa("Te enviamos un correo para cambiar la contraseña.")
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
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver")
            }
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 30.dp, bottom = 24.dp)) {
                Text("Tu cuenta", Modifier.semantics { heading() }, style = MaterialTheme.typography.displaySmall)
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
        Motivo.OPINAR -> "Crea tu cuenta para opinar: así los demás saben quién escribe."
        Motivo.CODIGO -> "Crea tu cuenta para usar la oferta: el código queda a tu nombre."
        Motivo.FACTURA -> "Crea tu cuenta para registrar facturas: ahí se suman tus puntos."
        Motivo.LOCAL -> "Crea tu cuenta para administrar tu local."
        Motivo.ENTRAR -> "Sirve para opinar, usar ofertas y conservar tus favoritos."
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
        Elegir(listOf(true to "Crear cuenta", false to "Ya tengo"), nueva) {
            nueva = it
            m.error = null
        }
        if (nueva)
            OutlinedTextField(
                usuario,
                { usuario = it.take(20) },
                Modifier.fillMaxWidth().testTag("usuario"),
                label = { Text("Nombre de usuario") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Person, null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
        OutlinedTextField(
            correo,
            { correo = it },
            Modifier.fillMaxWidth().testTag("correo").semantics { contentType = ContentType.EmailAddress },
            label = { Text(if (nueva) "Correo" else "Correo o usuario") },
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
            if (m.ocupado) "Un momento…" else if (nueva) "Crear mi cuenta" else "Entrar",
            modifier = Modifier.fillMaxWidth().testTag("enviar"),
            activo = !m.ocupado,
            alTocar = enviar,
        )
        if (!nueva && z.servidor.activo)
            TextButton({ m.recuperar(correo) }, Modifier.align(Alignment.CenterHorizontally)) {
                Text("Olvidé mi contraseña")
            }
        if (z.cuentas.socialDisponible) Social(z, m)
        else
            Text(
                "Tu cuenta se guarda solo en este teléfono.",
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
        label = { Text("Contraseña") },
        supportingText = if (nueva) ({ Text("8 caracteres o más, con letras y números") }) else null,
        singleLine = true,
        leadingIcon = { Icon(Icons.Rounded.Lock, null) },
        trailingIcon = {
            IconButton({ ver = !ver }) {
                Icon(
                    if (ver) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    if (ver) "Ocultar contraseña" else "Ver contraseña",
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
            m.error = "No encontramos un navegador para entrar con $nombre."
        }
    }
    Text(
        "O entra con",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BotonBorde("Google", modifier = Modifier.weight(1f)) { abrir("google", "Google") }
        BotonBorde("Facebook", modifier = Modifier.weight(1f)) { abrir("facebook", "Facebook") }
    }
}
