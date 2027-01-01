package app.inversia.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.inversia.InversiaApp
import app.inversia.data.BrokerException
import app.inversia.data.ReviewEvery
import java.util.concurrent.TimeUnit

/**
 * Revisión automática: analiza la cartera, deja propuestas y avisa. Nunca envía órdenes;
 * comprar o vender solo ocurre cuando la persona aprueba en pantalla.
 */
class ReviewWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = (applicationContext as InversiaApp).graph
        val settings = graph.settings.value
        if (settings.scheduledReview == ReviewEvery.NUNCA) return Result.success()
        return try {
            val result = graph.reviewer.review(graph.broker(settings.mode), settings, graph.ai())
            if (result.proposals.isNotEmpty()) Notifications.newIdeas(applicationContext, result.proposals.size)
            Result.success()
        } catch (e: BrokerException) {
            val temporary = e.kind == BrokerException.Kind.SIN_CONEXION ||
                e.kind == BrokerException.Kind.SERVIDOR || e.kind == BrokerException.Kind.LIMITE
            if (temporary && runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val NAME = "revision"

        fun schedule(context: Context, every: ReviewEvery, keepExisting: Boolean) {
            val manager = WorkManager.getInstance(context)
            if (every == ReviewEvery.NUNCA) {
                manager.cancelUniqueWork(NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<ReviewWorker>(every.days, TimeUnit.DAYS)
                .setInitialDelay(every.days, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            val policy = if (keepExisting) ExistingPeriodicWorkPolicy.KEEP else ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
            manager.enqueueUniquePeriodicWork(NAME, policy, request)
        }
    }
}
