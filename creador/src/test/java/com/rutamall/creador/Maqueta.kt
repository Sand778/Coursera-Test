package com.rutamall.creador

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.rutamall.creador.datos.TallerBD
import com.rutamall.nucleo.datos.BaseDatos
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.servidor.Servidor
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Un taller sin servidor, con todo en memoria y sin salir a internet. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "es-rPA-w400dp-h860dp-xhdpi")
abstract class Maqueta {
    protected val c: Application = ApplicationProvider.getApplicationContext()
    protected val bd = TallerBD.memoria(c)
    protected val dbPruebas = BaseDatos.memoria(c)
    protected val reloj = Clock.fixed(Instant.parse("2026-10-15T15:00:00Z"), ZONA_PANAMA)

    /** Lo que «hay» en internet. Vacío es no tener conexión. */
    protected val red = HashMap<String, String>()
    protected val t =
        Taller(c, bd, dbPruebas, Servidor(c, "", ""), reloj) { u ->
            red.entries.firstOrNull { u.endsWith(it.key) }?.value?.toByteArray() ?: throw IOException("sin internet")
        }

    /** Espera atendiendo el hilo principal: ahí trabaja lo que se mantiene al día solo. */
    protected fun espera(f: () -> Boolean) {
        val limite = System.nanoTime() + 10_000_000_000
        while (!f() && System.nanoTime() < limite) {
            ShadowLooper.idleMainLooper(20, TimeUnit.MILLISECONDS) // también corre lo que espera un momento
            Thread.sleep(5)
        }
        assertTrue("no llegó a pasar", f())
    }

    /** Primero terminan las consultas de las pantallas; después se cierran las bases. */
    @After
    fun cierra() {
        val trabajos = listOf(t.trabajo, t.lab.piezas.trabajo)
        trabajos.forEach { it.cancel() }
        espera { trabajos.all { it.isCompleted } }
        bd.close()
        dbPruebas.close()
    }
}
