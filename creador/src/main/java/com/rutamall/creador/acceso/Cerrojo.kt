package com.rutamall.creador.acceso

import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** Cierra la app al abrirla y cuando pasan cinco minutos sin tocarla. */
class Cerrojo(private val ahora: () -> Long = SystemClock::elapsedRealtime) {
    var abierto by mutableStateOf(false)
        private set

    private var ultimoToque = 0L

    fun abre() {
        ultimoToque = ahora()
        abierto = true
    }

    /** Un toque con la app ya vencida no la mantiene abierta. */
    fun toca() {
        revisa()
        if (abierto) ultimoToque = ahora()
    }

    fun revisa() {
        if (abierto && ahora() - ultimoToque >= ESPERA) abierto = false
    }

    private companion object {
        const val ESPERA = 5 * 60_000L
    }
}

private const val PERMITIDOS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

/** ¿El teléfono tiene huella, PIN, patrón o contraseña? */
fun FragmentActivity.tieneBloqueo() =
    BiometricManager.from(this).canAuthenticate(PERMITIDOS) == BiometricManager.BIOMETRIC_SUCCESS

fun FragmentActivity.pideHuella(listo: () -> Unit, error: (String) -> Unit) {
    val oye =
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) = listo()

            override fun onAuthenticationError(codigo: Int, texto: CharSequence) {
                val cancelo = codigo == BiometricPrompt.ERROR_USER_CANCELED || codigo == BiometricPrompt.ERROR_CANCELED
                if (!cancelo) error(texto.toString())
            }
        }
    BiometricPrompt(this, ContextCompat.getMainExecutor(this), oye)
        .authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("RutaMall+ Creador")
                .setSubtitle("Usa tu huella o el PIN del teléfono")
                .setAllowedAuthenticators(PERMITIDOS)
                .build()
        )
}
