package app.inversia

import android.app.Application
import app.inversia.data.KeystoreVault
import app.inversia.work.Notifications
import app.inversia.work.ReviewWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch

class InversiaApp : Application() {
    private val vault by lazy { KeystoreVault(this) }
    private val hardwareKeys by lazy { vault.inSecureHardware() }
    val graph by lazy { Graph(filesDir, cacheDir, vault, danger = { phone().danger }) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun phone(): PhoneStatus = Phone.status(this, hardwareKeys)

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannel(this)
        scope.launch {
            // El primer valor es el guardado: se conserva lo ya programado para no aplazarlo en cada arranque.
            graph.settings.flow.map { it.scheduledReview }.distinctUntilChanged().withIndex()
                .collect { (i, every) -> ReviewWorker.schedule(this@InversiaApp, every, keepExisting = i == 0) }
        }
    }
}
