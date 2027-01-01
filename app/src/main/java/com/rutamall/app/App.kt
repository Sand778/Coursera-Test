package com.rutamall.app

import android.app.Application
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rutamall.nucleo.BuildConfig
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.datos.Mapas
import java.util.concurrent.TimeUnit

class App : Application() {
    val piezas by lazy { Piezas(this) }

    override fun onCreate() {
        super.onCreate()
        runCatching { TareaDatos.programar(this, conServidor = BuildConfig.SERVIDOR_URL.isNotBlank()) }
    }
}

/** Una vez por semana busca mapas y configuración nuevos; con servidor, además sincroniza a diario. */
class TareaDatos(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val z = (applicationContext as App).piezas
        z.config.actualizar()
        val r = z.mapas.actualizar()
        z.ajustes.cambia { it.copy(ultimaRevision = System.currentTimeMillis()) }
        if (z.servidor.activo) {
            z.sincronizador.enviar()
            z.ajustes.valor.value.mallId?.let { z.sincronizador.traer(it) }
        }
        return if (r is Mapas.Resultado.Fallo && runAttemptCount < 2) Result.retry() else Result.success()
    }

    companion object {
        fun programar(c: Context, conServidor: Boolean) =
            WorkManager.getInstance(c)
                .enqueueUniquePeriodicWork(
                    "datos",
                    ExistingPeriodicWorkPolicy.KEEP,
                    PeriodicWorkRequestBuilder<TareaDatos>(if (conServidor) 1 else 7, TimeUnit.DAYS)
                        .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                        .build(),
                )
    }
}
