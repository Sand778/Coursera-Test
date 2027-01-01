package com.rutamall.nucleo.pantallas.cuenta

import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.pantallas.comercio.*
import com.rutamall.nucleo.pantallas.inicio.*
import com.rutamall.nucleo.pantallas.local.*
import com.rutamall.nucleo.pantallas.mapa.*
import com.rutamall.nucleo.pantallas.ofertas.*
import com.rutamall.nucleo.pantallas.ruta.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import kotlinx.coroutines.launch

@Composable
fun PantallaAcceso(e: Estado) {
    var nueva by rememberSaveable { mutableStateOf(true) }
    var usuario by rememberSaveable { mutableStateOf("") }
    var correo by rememberSaveable { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var ver by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    var avisoSocial by remember { mutableStateOf<String?>(null) }
    val ctx = LocalContext.current
    val foco = LocalFocusManager.current
    val alcance = rememberCoroutineScope()
    fun enviar() {
        if (ocupado) return
        foco.clearFocus()
        error = null
        ocupado = true
        alcance.launch {
            try {
                if (nueva) e.z.cuentas.registrar(usuario, correo, clave) else e.z.cuentas.entrar(correo, clave)
            } catch (x: com.rutamall.nucleo.cuenta.ErrorCuenta) {
                error = x.message
            } catch (x: com.rutamall.nucleo.servidor.ErrorServidor) {
                error = x.message
            } finally {
                ocupado = false
            }
        }
    }
    fun social(p: String, nombre: String) {
        if (e.z.cuentas.socialDisponible)
            runCatching { CustomTabsIntent.Builder().build().launchUrl(ctx, e.z.cuentas.paginaSocial(p)) }
                .onFailure { error = "No encontramos un navegador para entrar con $nombre." }
        else avisoSocial = nombre
    }
    Column(Modifier.fillMaxSize().background(Tono.Tinta).verticalScroll(rememberScrollState()).imePadding()) {
        Column(
            Modifier.fillMaxWidth()
                .mola(grosor = 8.5.dp)
                .statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 142.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "RutaMall",
                color = Color.White,
                style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "Encuentra cualquier local, llega por el camino más corto y convierte tus compras en descuentos.",
                color = Color(0xFFD5DEFA),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.widthIn(max = 420.dp),
            )
        }
        Surface(
            Modifier.fillMaxWidth().weight(1f),
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                Modifier.padding(24.dp).navigationBarsPadding().widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(true to "Crear cuenta", false to "Ya tengo cuenta").forEachIndexed { i, (v, t) ->
                        SegmentedButton(
                            nueva == v,
                            {
                                nueva = v
                                error = null
                            },
                            SegmentedButtonDefaults.itemShape(i, 2),
                            icon = {},
                        ) {
                            Text(t, maxLines = 1)
                        }
                    }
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
                    Modifier.fillMaxWidth().testTag("correo").semantics {
                        contentType = androidx.compose.ui.autofill.ContentType.EmailAddress
                    },
                    label = { Text(if (nueva) "Correo" else "Correo o usuario") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Mail, null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                )
                OutlinedTextField(
                    clave,
                    { clave = it },
                    Modifier.fillMaxWidth().testTag("clave").semantics {
                        contentType =
                            if (nueva) androidx.compose.ui.autofill.ContentType.NewPassword
                            else androidx.compose.ui.autofill.ContentType.Password
                    },
                    label = { Text("Contraseña") },
                    supportingText =
                        if (nueva) {
                            { Text("8 caracteres o más, con letras y números") }
                        } else null,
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
                error?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                BotonSol(
                    if (ocupado) "Un momento…" else if (nueva) "Crear mi cuenta" else "Entrar",
                    modifier = Modifier.fillMaxWidth().testTag("enviar"),
                    activo = !ocupado,
                ) {
                    enviar()
                }
                if (!nueva && e.z.servidor.activo)
                    TextButton(
                        {
                            e.hacer({ error = it }) {
                                e.z.cuentas.recuperar(correo)
                                e.avisa("Te enviamos un correo para cambiar la contraseña.")
                            }
                        },
                        Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text("Olvidé mi contraseña")
                    }
                Row(
                    Modifier.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HorizontalDivider(Modifier.weight(1f))
                    Text(
                        "o entra con",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        { social("google", "Google") },
                        Modifier.weight(1f).heightIn(min = 50.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            "G",
                            color = Color(0xFF2F6FED),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Google")
                    }
                    OutlinedButton(
                        { social("facebook", "Facebook") },
                        Modifier.weight(1f).heightIn(min = 50.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(
                            "f",
                            color = Color(0xFF1877F2),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Facebook")
                    }
                }
                if (!e.z.servidor.activo)
                    Text(
                        "Tu cuenta, tus puntos y tus reseñas se guardan solo en este teléfono.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
            }
        }
    }
    avisoSocial?.let { n ->
        AlertDialog(
            { avisoSocial = null },
            { TextButton({ avisoSocial = null }) { Text("Usar mi correo") } },
            title = { Text("$n todavía no está conectado") },
            text = {
                Text(
                    "Para entrar con $n la app necesita su servidor de cuentas. " +
                        "Mientras tanto, crea tu cuenta con correo y contraseña."
                )
            },
        )
    }
}
