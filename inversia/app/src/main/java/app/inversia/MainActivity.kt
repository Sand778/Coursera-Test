package app.inversia

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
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
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.inversia.ui.AppRoot
import app.inversia.ui.Device
import app.inversia.ui.MainViewModel
import app.inversia.ui.theme.InversiaTheme
import app.inversia.work.Notifications

class MainActivity : FragmentActivity(), Device {
    private val vm: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel((application as InversiaApp).graph) } }
    }
    private var openIdeas by mutableStateOf(false)
    private val askPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) readIntent(intent)
        setContent {
            InversiaTheme { AppRoot(vm, this, openIdeas) { openIdeas = false } }
        }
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
            Toast.makeText(this, "Activa un bloqueo de pantalla para operar con dinero real.", Toast.LENGTH_LONG).show()
            return
        }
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

    override fun hideFromScreenshots(hide: Boolean) {
        if (hide) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    companion object {
        const val EXTRA_OPEN = "abrir"
        const val OPEN_IDEAS = "ideas"

        /** Única combinación que Android admite desde la versión 8 hasta la actual. */
        private const val IDENTITY = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
    }
}
