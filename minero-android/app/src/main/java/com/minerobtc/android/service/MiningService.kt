package com.minerobtc.android.service

import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.minerobtc.android.core.MinerLog
import com.minerobtc.android.core.MinerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Servicio en primer plano que mantiene la minería funcionando con la pantalla
 * apagada. Muestra un aviso permanente (obligatorio en Android) con botones para
 * pausar o detener, y mantiene la CPU despierta solo cuando hace falta.
 */
class MiningService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loop: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var receiverRegistered = false

    /** Eventos del sistema que pueden cambiar la decisión de pausar: se revisa al instante. */
    private val systemEvents = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            MinerController.checkProtection()
            updateWakeLock()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        MinerController.init(this)
        val power = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MineroBTC:mineria").apply {
            setReferenceCounted(false)
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(Intent.ACTION_BATTERY_OKAY)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        ContextCompat.registerReceiver(this, systemEvents, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Android exige mostrar el aviso enseguida al iniciar un servicio en primer plano.
        goForeground()
        when (intent?.action) {
            ACTION_STOP -> {
                MinerLog.i(TAG, "Detenido desde la notificación")
                MinerController.stopMining(this)
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> MinerController.setManualPause(true)
            ACTION_RESUME -> MinerController.setManualPause(false)
            else -> {
                // ACTION_START, o Android reinició el servicio tras cerrarlo (intent nulo).
                if (intent == null && !MinerController.settingsStore.current.miningEnabled) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (!MinerController.engine.running) {
                    MinerController.startEngine(onFailure = { scope.launch { stopSelf() } })
                }
            }
        }
        if (loop == null) loop = scope.launch { statusLoop() }
        return START_STICKY
    }

    private fun goForeground() {
        val notification = Notifications.build(this, MinerController.engine.snapshot())
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, Notifications.NOTIFICATION_ID, notification, type)
        } catch (e: Exception) {
            // Android puede negarse (por ejemplo, si la app quedó restringida): se informa y se para.
            MinerLog.e(TAG, "Android no permitió iniciar el servicio de minería", e)
            stopSelf()
        }
    }

    private suspend fun statusLoop() {
        val manager = getSystemService(NotificationManager::class.java)
        while (true) {
            updateWakeLock()
            try {
                manager.notify(Notifications.NOTIFICATION_ID, Notifications.build(this, MinerController.engine.snapshot()))
            } catch (e: Exception) {
                MinerLog.w(TAG, "No se pudo actualizar la notificación", e)
            }
            delay(5_000)
        }
    }

    /**
     * La CPU se mantiene despierta mientras se mina o mientras el teléfono carga (para
     * reanudar en cuanto la batería se enfríe). Si está en pausa y sin cargador, se
     * suelta para no gastar batería: enchufar el cargador despierta al servicio.
     */
    private fun updateWakeLock() {
        val lock = wakeLock ?: return
        val engine = MinerController.engine
        val charging = MinerController.state.value.device.charging == true
        val needed = engine.running && (!engine.paused || charging) && engine.snapshot().state != MinerState.ERROR
        if (needed) {
            lock.acquire(WAKELOCK_TIMEOUT_MS) // también renueva el plazo de seguridad
        } else if (lock.isHeld) {
            lock.release()
        }
    }

    override fun onDestroy() {
        loop?.cancel()
        scope.cancel()
        if (receiverRegistered) unregisterReceiver(systemEvents)
        wakeLock?.let { if (it.isHeld) it.release() }
        if (MinerController.engine.running) MinerController.stopEngine("Servicio de minería cerrado")
        super.onDestroy()
    }

    companion object {
        private const val TAG = "Servicio"
        const val ACTION_START = "com.minerobtc.android.START"
        const val ACTION_PAUSE = "com.minerobtc.android.PAUSE"
        const val ACTION_RESUME = "com.minerobtc.android.RESUME"
        const val ACTION_STOP = "com.minerobtc.android.STOP"

        /** Plazo máximo de cada adquisición: se renueva cada 5 s mientras haga falta. */
        private const val WAKELOCK_TIMEOUT_MS = 10 * 60_000L

        fun intent(context: Context, action: String): Intent =
            Intent(context, MiningService::class.java).setAction(action)
    }
}
