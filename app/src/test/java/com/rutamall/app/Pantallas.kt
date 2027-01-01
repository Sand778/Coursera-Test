package com.rutamall.app

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.config.Configuraciones
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.BaseDatos
import com.rutamall.nucleo.datos.Movimiento
import com.rutamall.nucleo.datos.Preferencias
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.Usuario
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.datos.normalizado
import com.rutamall.nucleo.servidor.Servidor
import com.rutamall.nucleo.ui.Principal
import com.rutamall.nucleo.ui.tema.TemaRutaMall
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Recorre la app como una persona. Con -Proborazzi.test.record=true guarda capturas en app/build/capturas. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "es-rPA-w400dp-h860dp-xhdpi")
abstract class Pantallas(private val conTodo: Boolean = true) {
    @get:Rule val r = createAndroidComposeRule<ComponentActivity>()
    protected val c: Application = ApplicationProvider.getApplicationContext()
    protected val db = BaseDatos.memoria(c)

    /** Con todas las funciones encendidas, o tal como sale al público sin servidor. */
    protected val z: Piezas = piezas()
    protected val enlace = mutableStateOf<Uri?>(null)
    protected lateinit var nav: NavHostController

    private fun piezas(): Piezas {
        calientaImagenes(c)
        val s = Servidor(c)
        val claves = Funcion.entries.joinToString { "\"${it.clave}\": true" }
        val todas = """{"esquema": 1, "version": 99, "funciones": {$claves}}"""
        val config =
            Configuraciones(c, s) { if (conTodo) todas.encodeToByteArray() else throw IOException("sin internet") }
        runBlocking { config.actualizar() }
        return Piezas(c, db, s, modoLocal = conTodo, config = config)
    }

    /**
     * Primero se detienen las consultas de las pantallas y se espera a que terminen; después se cierra la base. Se
     * espera atendiendo el hilo principal, porque algunas consultas lo necesitan para terminar de cancelarse.
     */
    @After
    fun cierra() {
        z.trabajo.cancel()
        val limite = System.nanoTime() + 10_000_000_000
        while (!z.trabajo.isCompleted && System.nanoTime() < limite) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(5)
        }
        assertTrue("las consultas no terminaron", z.trabajo.isCompleted)
        db.close()
    }

    protected fun abre(mall: String? = "albrook", oscuro: Boolean = false, sesion: Boolean = conTodo) {
        z.ajustes.cambia { Preferencias(mallId = mall, sesion = if (sesion) "u" else null) }
        if (sesion) runBlocking { db.q().guarda(Usuario("u", "Mariela", "mariela@correo.com", color = 1, creado = 0)) }
        r.setContent {
            TemaRutaMall(oscuro) {
                nav = rememberNavController()
                Principal(z, enlace.value, nav) { enlace.value = null }
            }
        }
        if (mall != null) espera { z.malls.abierto.value?.mall?.id == mall }
        r.waitForIdle()
    }

    /** Si no llega, deja la captura de lo que había en pantalla. */
    protected fun espera(f: () -> Boolean) =
        try {
            r.waitUntil(15_000) {
                ShadowLooper.idleMainLooper()
                f()
            }
        } catch (e: ComposeTimeoutException) {
            foto("falla_${javaClass.simpleName}_${System.nanoTime() % 1000}")
            throw e
        }

    protected fun ir(ruta: String) {
        r.runOnUiThread { nav.navigate(ruta) }
        r.waitForIdle()
    }

    protected fun foto(n: String) {
        r.waitForIdle()
        r.mainClock.advanceTimeBy(1200)
        r.waitForIdle()
        r.onAllNodes(isRoot())[0].captureRoboImage("build/capturas/$n.png")
    }

    protected fun hay(t: String) =
        r.onAllNodes(hasText(t, substring = true, ignoreCase = true)).fetchSemanticsNodes().isNotEmpty()

    protected fun local(n: String) =
        z.malls.abierto.value!!.mall.locales.first { it.name.normalizado().contains(n.normalizado()) }

    protected fun puntos(n: Long, id: String = "m") = runBlocking {
        val fecha = "${LocalDate.now(ZONA_PANAMA).year}-01-01T00:05:00"
        db.q().guarda(Movimiento(id, "u", n, fecha, "COMPRA", "Tacontento"))
    }

    protected fun oferta(id: String, localId: String, mallId: String, valor: Long = 15) = runBlocking {
        val ahora = System.currentTimeMillis()
        val p =
            Promo(
                id,
                localId,
                mallId,
                "$valor % en tacos",
                "De lunes a jueves.",
                "PORCENTAJE",
                valor,
                desde = ahora,
                hasta = ahora + DIA * 20,
                comercioId = "otra persona",
            )
        db.q().guarda(p)
    }

    private companion object {
        const val DIA = 86_400_000L
    }
}

/**
 * Robolectric carga su parte nativa la primera vez que se abre una imagen. Si eso ocurre en otro hilo mientras la
 * pantalla se dibuja, a veces se cae el proceso completo; aquí se hace antes y en el hilo principal.
 */
private fun calientaImagenes(c: Application) {
    val f = File(c.cacheDir, "punto.jpg")
    f.outputStream().use {
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 80, it)
    }
    assertNotNull(BitmapFactory.decodeFile(f.path))
}
