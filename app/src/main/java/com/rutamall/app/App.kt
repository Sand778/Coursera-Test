package com.rutamall.app

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rutamall.nucleo.BuildConfig
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.avisos.Avisos
import com.rutamall.nucleo.datos.Mapas
import java.util.concurrent.TimeUnit

class App : Application() {
    val piezas by lazy { Piezas(this) }

    override fun onCreate() {
        super.onCreate()
        // en las pruebas no hay WorkManager; en un teléfono siempre
        runCatching {
            TareaDatos.programar(this, conServidor = BuildConfig.SERVIDOR_URL.isNotBlank())
            TareaAvisos.programar(this)
        }
            .onFailure { Log.w("App", "Sin tareas en segundo plano", it) }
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
            z.sincronizador.enviarTotales()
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

/** Cada tres horas mira si un local favorito tiene un aviso. No hace nada si la persona no los encendió. */
class TareaAvisos(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val n = Avisos.revisar(applicationContext, (applicationContext as App).piezas)
        if (n > 0) Log.i("Avisos", "Mostrados: $n")
        return Result.success()
    }

    companion object {
        fun programar(c: Context) =
            WorkManager.getInstance(c)
                .enqueueUniquePeriodicWork(
                    "avisos",
                    ExistingPeriodicWorkPolicy.KEEP,
                    PeriodicWorkRequestBuilder<TareaAvisos>(3, TimeUnit.HOURS).build(),
                )
    }
}
