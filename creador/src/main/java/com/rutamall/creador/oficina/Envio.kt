package com.rutamall.creador.oficina

import android.util.Log
import com.rutamall.creador.datos.CambioLocal
import com.rutamall.creador.datos.TallerBD
import com.rutamall.nucleo.servidor.ErrorServidor
import com.rutamall.nucleo.servidor.Servidor
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Con servidor, una posición verificada llega a todos sin esperar a la exportación. */
class Envio(private val bd: TallerBD, private val servidor: Servidor) {
    private val turno = Mutex()

    suspend fun envia() = turno.withLock {
        if (!servidor.conSesion) return@withLock
        try {
            for (c in bd.q().porEnviar()) {
                manda(c)
                bd.q().yaEnviado(c.id, c.fecha)
            }
        } catch (e: ErrorServidor) {
            Log.i("Envio", "Queda para después: ${e.message}") // caminando el mall es normal quedarse sin señal
        }
    }

    private suspend fun manda(c: CambioLocal) {
        val (piso, p) = c.lugar ?: return
        servidor.llamar(
            "admin_posicion",
            buildJsonObject {
                put("p_local", c.id)
                put("p_mall", c.mallId)
                put("p_piso", piso)
                put("p_x", p.x)
                put("p_y", p.y)
            },
        )
    }
}
