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
    val graph by lazy { Graph(filesDir, cacheDir, KeystoreVault(this)) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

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
