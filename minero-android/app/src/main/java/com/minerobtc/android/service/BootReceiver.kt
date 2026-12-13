package com.minerobtc.android.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.minerobtc.android.core.MinerLog

/**
 * Al encender el teléfono (o tras actualizar la app) vuelve a minar si el usuario
 * activó "Empezar al encender el teléfono", o si estaba minando antes de actualizar.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        MinerController.init(context)
        val settings = MinerController.settingsStore.current
        val shouldStart = when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> settings.startOnBoot
            Intent.ACTION_MY_PACKAGE_REPLACED -> settings.miningEnabled
            else -> false
        }
        if (!shouldStart) return
        try {
            MinerController.startMining(context)
            MinerLog.i("Arranque", "Minería iniciada automáticamente (${intent.action})")
        } catch (e: Exception) {
            MinerLog.w("Arranque", "No se pudo iniciar la minería automáticamente: ${e.message}")
        }
    }
}
