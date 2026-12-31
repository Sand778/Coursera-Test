package com.rutamall.app

import android.app.Application
import android.content.Context
import androidx.work.*
import com.rutamall.app.cuenta.Cuentas
import com.rutamall.app.datos.Ajustes
import com.rutamall.app.datos.BaseDatos
import com.rutamall.app.datos.Mapas
import com.rutamall.app.puntos.Programa
import com.rutamall.app.rutas.Ubicacion
import com.rutamall.app.servidor.Servidor
import com.rutamall.app.servidor.Sincronizador
import java.util.concurrent.TimeUnit

/** Piezas compartidas de la app, creadas una sola vez. */
class Piezas(c: Context, val db: BaseDatos = BaseDatos.abrir(c), val servidor: Servidor = Servidor(c)) {
    val ajustes = Ajustes(c); val mapas = Mapas(c); val cuentas = Cuentas(db, ajustes, servidor); val programa = Programa(db, servidor)
    val sincronizador = Sincronizador(db, servidor, cuentas); val ubicacion = Ubicacion(c)
}

class App : Application() {
    val piezas by lazy { Piezas(this) }
    override fun onCreate() { super.onCreate(); runCatching { TareaDatos.programar(this) } }
}

/** Una vez por semana busca mapas nuevos; con servidor, además sincroniza a diario. */
class TareaDatos(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val z = (applicationContext as App).piezas; val r = z.mapas.actualizar(); z.ajustes.cambia { it.copy(ultimaRevision = System.currentTimeMillis()) }
        if (z.servidor.activo) { z.sincronizador.enviar(); z.ajustes.valor.value.mallId?.let { z.sincronizador.traer(it) } }
        return if (r is Mapas.Resultado.Fallo && runAttemptCount < 2) Result.retry() else Result.success()
    }
    companion object {
        fun programar(c: Context) = WorkManager.getInstance(c).enqueueUniquePeriodicWork("datos", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<TareaDatos>(if (BuildConfig.SERVIDOR_URL.isBlank()) 7 else 1, TimeUnit.DAYS).setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED)).build())
    }
}
