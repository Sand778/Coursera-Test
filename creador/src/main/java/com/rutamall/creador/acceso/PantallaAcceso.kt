package com.rutamall.creador.acceso

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rutamall.creador.pantallas.Selva
import com.rutamall.nucleo.servidor.ErrorServidor
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.mola
import com.rutamall.nucleo.ui.tema.Tono
import kotlinx.coroutines.launch

@Composable
private fun Portada(contenido: @Composable ColumnScope.() -> Unit) =
    Surface(Modifier.fillMaxSize(), color = Selva, contentColor = Color.White) {
        Column(
            Modifier.fillMaxSize()
                .mola(grosor = 6.dp, alfa = .8f, anillos = 4)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = contenido,
        )
    }

@Composable
private fun Titulo(t: String) =
    Text(
        t,
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineLarge,
        textAlign = TextAlign.Center,
    )

/** Huella o PIN del teléfono. `pide` es null si el teléfono no tiene ningún bloqueo. */
@Composable
fun PantallaBloqueo(modoLocal: Boolean, pide: (((String) -> Unit) -> Unit)?, seguir: () -> Unit) {
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { pide?.invoke { error = it } }
    Portada {
        Titulo("RutaMall+ Creador")
        when {
            pide != null -> {
                Text("Solo para los dueños.", textAlign = TextAlign.Center)
                BotonSol("Abrir", Icons.Rounded.Fingerprint, Modifier.fillMaxWidth()) {
                    error = null
                    pide { error = it }
                }
            }
            modoLocal -> {
                Text(
                    "Este teléfono no tiene PIN ni huella. Ponle uno en los ajustes del teléfono para que nadie más " +
                        "entre aquí.",
                    textAlign = TextAlign.Center,
                )
                BotonSol("Seguir sin bloqueo", modifier = Modifier.fillMaxWidth(), alTocar = seguir)
            }
            else ->
                Text(
                    "Para usar el Creador, este teléfono necesita un PIN o una huella. Ponlo en los ajustes del " +
                        "teléfono y vuelve a abrir la app.",
                    textAlign = TextAlign.Center,
                )
        }
        error?.let { Aviso(it) }
    }
}

@Composable
private fun Aviso(t: String) =
    Text(
        t,
        Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        color = Color(0xFFFFD0CB),
        textAlign = TextAlign.Center,
    )

@Composable fun PantallaComprobando() = Portada { CircularProgressIndicator(color = Tono.Sol) }

@Composable
fun PantallaSinAcceso(salir: () -> Unit) = Portada {
    Titulo("Esta cuenta no tiene acceso")
    TextButton(salir) { Text("Usar otra cuenta", color = Color.White) }
}

@Composable
fun PantallaEntrar(s: Sesion) {
    val alcance = rememberCoroutineScope()
    var correo by rememberSaveable { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var espera by remember { mutableStateOf(false) }
    Portada {
        Titulo("Entra con tu cuenta")
        CampoBlanco("Correo", correo, KeyboardType.Email) { correo = it }
        CampoBlanco("Contraseña", clave, KeyboardType.Password) { clave = it }
        BotonSol(
            if (espera) "Entrando…" else "Entrar",
            Icons.AutoMirrored.Rounded.Login,
            Modifier.fillMaxWidth(),
            !espera && "@" in correo && clave.isNotEmpty(),
        ) {
            espera = true
            error = null
            alcance.launch {
                try {
                    s.entra(correo, clave)
                } catch (e: ErrorServidor) {
                    error = e.message
                } finally {
                    espera = false
                }
            }
        }
        error?.let { Aviso(it) }
    }
}

@Composable
private fun CampoBlanco(titulo: String, valor: String, tipo: KeyboardType, cambia: (String) -> Unit) =
    OutlinedTextField(
        valor,
        cambia,
        Modifier.fillMaxWidth(),
        placeholder = { Text(titulo) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        visualTransformation =
            if (tipo == KeyboardType.Password) PasswordVisualTransformation()
            else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = tipo),
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedTextColor = Tono.Tinta,
                unfocusedTextColor = Tono.Tinta,
                focusedPlaceholderColor = Color(0xFF4A5878),
                unfocusedPlaceholderColor = Color(0xFF4A5878),
                focusedBorderColor = Tono.Sol,
                unfocusedBorderColor = Color.White,
            ),
    )
