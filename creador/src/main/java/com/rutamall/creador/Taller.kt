package com.rutamall.creador

import android.content.Context
import com.rutamall.creador.acceso.Cerrojo
import com.rutamall.creador.acceso.Sesion
import com.rutamall.creador.config.Ediciones
import com.rutamall.creador.datos.Repaso
import com.rutamall.creador.datos.Salida
import com.rutamall.creador.datos.TallerBD
import com.rutamall.creador.laboratorio.Laboratorio
import com.rutamall.creador.oficina.Envio
import com.rutamall.creador.oficina.Escaparate
import com.rutamall.creador.oficina.EscaparateLocal
import com.rutamall.creador.oficina.EscaparateServidor
import com.rutamall.creador.oficina.Oficina
import com.rutamall.creador.oficina.OficinaLocal
import com.rutamall.creador.oficina.OficinaServidor
import com.rutamall.nucleo.config.Configuraciones
import com.rutamall.nucleo.datos.BaseDatos
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.datos.Mapas
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.datos.descargar
import com.rutamall.nucleo.servidor.Servidor
import com.rutamall.nucleo.ui.comun.abrir
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

/** Piezas compartidas del Creador, creadas una sola vez. */
class Taller(
    c: Context,
    val bd: TallerBD = TallerBD.abrir(c),
    pruebas: BaseDatos = BaseDatos.abrir(c, "pruebas.db"),
    val servidor: Servidor = Servidor(c),
    val reloj: Clock = Clock.system(ZONA_PANAMA),
    pedir: (String) -> ByteArray = ::descargar,
) {
    val trabajo = SupervisorJob()
    val alcance = CoroutineScope(trabajo + Dispatchers.Main.immediate)

    /** Sin servidor, nada de lo que se hace aquí llega al público. */
    val modoLocal = !servidor.activo
    val cerrojo = Cerrojo()
    val sesion = Sesion(c, servidor)
    val mapas = Mapas(c, pedir = pedir)
    val publicada = Configuraciones(c, servidor, pedir = pedir)
    val repaso = Repaso(bd, mapas, reloj)
    val ediciones = Ediciones(bd, servidor, reloj, publicada) { sesion.correo.ifEmpty { "Este teléfono" } }
    val salida = Salida(c, bd, repaso, ediciones, reloj, pedir)
    val lab = Laboratorio(c, pruebas, reloj, ediciones, publicada.actual, repaso, alcance)
    private val local = OficinaLocal(lab.piezas, bd, repaso, reloj)
    val oficina: Oficina = if (modoLocal) local else OficinaServidor(servidor, repaso, reloj) { sesion.rol }

    /** Fotos de locales y anuncios: las de las pruebas, o las del servidor. */
    val imagenes = if (modoLocal) lab.piezas.fichas.imagenes else Imagenes(c, servidor)
    val escaparate: Escaparate =
        if (modoLocal) EscaparateLocal(lab.piezas, local::anota) else EscaparateServidor(servidor, imagenes)

    val envio = Envio(bd, servidor)

    private val _avisos = Channel<String>(Channel.BUFFERED)
    val avisos = _avisos.receiveAsFlow()

    fun avisa(t: String) {
        _avisos.trySend(t)
    }
}
