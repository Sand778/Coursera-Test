package com.rutamall.nucleo.avisos

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.size
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.AvisoVisto
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.textos.txt
import java.time.Instant
import java.time.LocalDateTime
import java.time.YearMonth
import kotlinx.coroutines.flow.first

/**
 * Cuáles avisos se muestran ahora: solo de locales favoritos, dentro del horario, sin repetir y sin pasarse de los
 * límites por local y por persona.
 */
fun elegirAvisos(
    publicados: List<Publicacion>,
    favoritos: Set<String>,
    vistos: List<AvisoVisto>,
    ahora: LocalDateTime,
    l: Configuracion.Limites,
): List<Publicacion> {
    if (ahora.hour !in l.avisosHoraDesde until l.avisosHoraHasta) return emptyList()
    fun dia(ms: Long) = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZONA_PANAMA)
    val quedan = l.avisosPersonaSemana - vistos.count { dia(it.fecha) > ahora.minusDays(7) }
    val delMes = vistos.filter { YearMonth.from(dia(it.fecha)) == YearMonth.from(ahora) }.groupingBy { it.localId }
    val cuantos = delMes.eachCount().toMutableMap()
    val ya = vistos.map { it.publicacionId }.toSet()
    return publicados
        .filter { it.id !in ya && it.localId in favoritos }
        .sortedBy { it.desde }
        .filter { p ->
            val n = cuantos.getOrDefault(p.localId.orEmpty(), 0)
            (n < l.avisosLocalMes).also { if (it) cuantos[p.localId.orEmpty()] = n + 1 }
        }
        .take(quedan.coerceAtLeast(0))
}

/** Avisos de los locales favoritos. Los muestra el propio teléfono: no pasan por ningún servicio de mensajes. */
object Avisos {
    private const val CANAL = "favoritos"

    fun permitido(c: Context) =
        NotificationManagerCompat.from(c).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED)

    /** Busca y muestra los que tocan. Devuelve cuántos. */
    suspend fun revisar(c: Context, z: Piezas): Int {
        if (!z.tiene(Funcion.AVISOS_FAVORITOS) || !z.ajustes.valor.value.avisos || !permitido(c)) return 0
        val ahora = LocalDateTime.ofInstant(z.reloj.instant(), ZONA_PANAMA)
        val favoritos = z.favoritos.lista.first().map { it.localId }.toSet()
        val p = z.db.p()
        val l =
            elegirAvisos(
                p.avisos(ahora.toLocalDate().toString()),
                favoritos,
                p.avisosVistos(),
                ahora,
                z.config.actual.limites,
            )
        l.forEach {
            mostrar(c, it)
            p.guarda(AvisoVisto(it.id, it.localId.orEmpty(), z.reloj.millis()))
        }
        return l.size
    }

    fun mostrar(c: Context, p: Publicacion) {
        if (!permitido(c)) return
        val m = NotificationManagerCompat.from(c)
        m.createNotificationChannel(
            NotificationChannel(CANAL, txt(R.string.avisos_canal), NotificationManager.IMPORTANCE_DEFAULT)
        )
        val abrir =
            c.packageManager.getLaunchIntentForPackage(c.packageName)?.apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                data =
                    Uri.Builder()
                        .scheme("rutamall")
                        .authority("local")
                        .appendPath(p.localId)
                        .appendQueryParameter("m", p.mallId)
                        .build()
            }
        val n =
            NotificationCompat.Builder(c, CANAL)
                .setSmallIcon(R.drawable.ic_aviso)
                .setContentTitle(p.titulo)
                .setContentText(p.detalle)
                .setStyle(NotificationCompat.BigTextStyle().bigText(p.detalle))
                .setSubText(txt(R.string.comun_anuncio))
                .setAutoCancel(true)
                .apply {
                    if (abrir != null)
                        setContentIntent(
                            PendingIntent.getActivity(
                                c,
                                p.id.hashCode(),
                                abrir,
                                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                            )
                        )
                }
                .build()
        try {
            m.notify(p.id.hashCode(), n)
        } catch (e: SecurityException) {
            // quitaron el permiso justo ahora
            android.util.Log.i("Avisos", "Sin permiso", e)
        }
    }
}
