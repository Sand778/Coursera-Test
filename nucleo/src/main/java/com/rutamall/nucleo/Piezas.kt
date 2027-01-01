package com.rutamall.nucleo

import android.content.Context
import com.rutamall.nucleo.config.Configuraciones
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.cuenta.Cuentas
import com.rutamall.nucleo.datos.Ajustes
import com.rutamall.nucleo.datos.BaseDatos
import com.rutamall.nucleo.datos.Mapas
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.puntos.Programa
import com.rutamall.nucleo.rutas.Ubicacion
import com.rutamall.nucleo.servidor.Servidor
import com.rutamall.nucleo.servidor.Sincronizador
import java.time.Clock

/**
 * Piezas compartidas de la app, creadas una sola vez.
 *
 * `modoLocal` lo enciende solo el Creador cuando no hay servidor: deja probar en un teléfono las funciones que en la
 * app pública necesitan compartir datos.
 */
class Piezas(
    c: Context,
    val db: BaseDatos = BaseDatos.abrir(c),
    val servidor: Servidor = Servidor(c),
    val reloj: Clock = Clock.system(ZONA_PANAMA),
    val modoLocal: Boolean = false,
    val config: Configuraciones = Configuraciones(c, servidor),
) {
    val ajustes = Ajustes(c)
    val mapas = Mapas(c)
    val cuentas = Cuentas(db, ajustes, servidor)
    val programa = Programa(db, servidor, reloj) { config.actual.puntos }
    val sincronizador = Sincronizador(db, servidor, cuentas)
    val ubicacion = Ubicacion(c)

    /** Hay dónde compartir lo que escriben las personas; sin esto, el público entra solo como invitado. */
    val compartido = servidor.activo || modoLocal

    fun tiene(f: Funcion) = f in Funcion.visibles(config.actual, compartido)
}
