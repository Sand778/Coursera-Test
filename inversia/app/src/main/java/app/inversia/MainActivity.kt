package app.inversia

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.inversia.ui.AppRoot
import app.inversia.ui.Device
import app.inversia.ui.MainViewModel
import app.inversia.ui.screens.LockScreen
import app.inversia.ui.theme.InversiaTheme
import app.inversia.work.Notifications
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity(), Device {
    private val vm: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel((application as InversiaApp).graph) } }
    }
    private val settings get() = (application as InversiaApp).graph.settings
    private var openIdeas by mutableStateOf(false)
    private var locked by mutableStateOf(false)
    private var showingKeys = false
    private var hiddenSince: Long? = null
    private var lastOverlayWarning = 0L
    private val askPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) readIntent(intent)
        // También al girar o si Android cerró la app: volver a crear la pantalla nunca abre el candado.
        locked = shouldLock && savedInstanceState?.getBoolean(UNLOCKED) != true
        protectWindow()
        lifecycleScope.launch { settings.flow.map { it.hideScreen }.distinctUntilChanged().collect { applySecureFlag() } }
        setContent {
            InversiaTheme {
                // La pantalla bloqueada reemplaza a la app, no la tapa: no queda nada debajo que leer.
                val holder = rememberSaveableStateHolder()
                if (locked) {
                    LockScreen(::unlock)
                } else {
                    holder.SaveableStateProvider("app") { AppRoot(vm, this@MainActivity, openIdeas) { openIdeas = false } }
                }
            }
        }
    }

    private val shouldLock: Boolean get() = settings.value.let { it.onboarded && it.appLock } && hasLock

    private fun applySecureFlag() {
        val hide = settings.value.hideScreen || showingKeys
        if (hide) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun hideFromScreenshots(hide: Boolean) {
        showingKeys = hide
        applySecureFlag()
    }

    private fun protectWindow() {
        applySecureFlag()
        if (Build.VERSION.SDK_INT >= 31) window.setHideOverlayWindows(true)
        // Las apps que usan permisos de accesibilidad para espiar no reciben el contenido; los lectores de pantalla sí.
        if (Build.VERSION.SDK_INT >= 34) window.decorView.setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Solo sobrevive a un giro de pantalla, no a un cierre de la app por el sistema.
        if (isChangingConfigurations) outState.putBoolean(UNLOCKED, !locked)
    }

    override fun onStop() {
        super.onStop()
        hiddenSince = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        val away = hiddenSince?.let { SystemClock.elapsedRealtime() - it } ?: 0
        if (away > RELOCK_MILLIS && shouldLock) locked = true
    }

    private fun unlock() = authenticate("Abrir InversIA") { locked = false }

    /** Ignora los toques cuando otra app dibuja encima: así se engaña a alguien para aprobar lo que no ve. */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.flags and MotionEvent.FLAG_WINDOW_IS_OBSCURED == 0) return super.dispatchTouchEvent(event)
        val now = SystemClock.elapsedRealtime()
        if (now - lastOverlayWarning > 4_000) {
            lastOverlayWarning = now
            Toast.makeText(this, "Otra app está encima de esta pantalla. Ciérrala para continuar.", Toast.LENGTH_LONG).show()
        }
        return true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent) {
        if (intent.getStringExtra(EXTRA_OPEN) == OPEN_IDEAS) openIdeas = true
    }

    override val hasLock: Boolean
        get() = BiometricManager.from(this).canAuthenticate(IDENTITY) == BiometricManager.BIOMETRIC_SUCCESS

    override fun security(): PhoneStatus = (application as InversiaApp).phone()

    override val notificationsAllowed: Boolean get() = Notifications.allowed(this)

    override fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No hay un navegador para abrir $url", Toast.LENGTH_LONG).show()
        }
    }

    override fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33) askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun confirmIdentity(reason: String, onSuccess: () -> Unit) {
        if (!hasLock) {
            Toast.makeText(this, "Activa un bloqueo de pantalla en los ajustes del teléfono.", Toast.LENGTH_LONG).show()
            return
        }
        authenticate(reason, onSuccess)
    }

    private fun authenticate(reason: String, onSuccess: () -> Unit) {
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            },
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Confirma que eres tú")
                .setSubtitle(reason)
                .setAllowedAuthenticators(IDENTITY)
                .build(),
        )
    }

    /** Después de pegar una clave, que no quede copiada para otras apps. */
    override fun clearClipboard() {
        val clipboard = getSystemService(ClipboardManager::class.java)
        if (Build.VERSION.SDK_INT >= 28) clipboard.clearPrimaryClip() else clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
    }

    companion object {
        const val EXTRA_OPEN = "abrir"
        const val OPEN_IDEAS = "ideas"
        private const val UNLOCKED = "abierto"

        /** Un vistazo a otra app no obliga a desbloquear de nuevo. */
        private const val RELOCK_MILLIS = 30_000L

        /** Única combinación que Android admite desde la versión 8 hasta la actual. */
        private const val IDENTITY = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
    }
}
