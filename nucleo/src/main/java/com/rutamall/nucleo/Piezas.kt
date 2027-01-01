package com.rutamall.nucleo

import android.content.Context
import com.rutamall.nucleo.config.Configuraciones
import com.rutamall.nucleo.config.FuenteConfig
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.cuenta.Cuentas
import com.rutamall.nucleo.datos.Ajustes
import com.rutamall.nucleo.datos.BaseDatos
import com.rutamall.nucleo.datos.Favoritos
import com.rutamall.nucleo.datos.Fichas
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.datos.MallActual
import com.rutamall.nucleo.datos.Mapas
import com.rutamall.nucleo.datos.MiLocal
import com.rutamall.nucleo.datos.Opiniones
import com.rutamall.nucleo.datos.Retoque
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.medicion.Medicion
import com.rutamall.nucleo.puntos.Programa
import com.rutamall.nucleo.rutas.Ubicacion
import com.rutamall.nucleo.servidor.Servidor
import com.rutamall.nucleo.servidor.Sincronizador
import com.rutamall.nucleo.textos.Textos
import com.rutamall.nucleo.ui.Puente
import com.rutamall.nucleo.vitrina.Vitrina
import com.rutamall.nucleo.vitrina.vitrinaDe
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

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
    val config: FuenteConfig = Configuraciones(c, servidor),
    val ajustes: Ajustes = Ajustes(c),
    val mapas: Mapas = Mapas(c),
    val ubicacion: Ubicacion = Ubicacion(c),
    retoques: (String) -> Flow<Retoque> = { flowOf { m -> m } },
) {
    init {
        Textos.usar(c)
    }

    /** Todo lo que las pantallas dejan trabajando cuelga de aquí. */
    val trabajo = SupervisorJob()
    val alcance = CoroutineScope(trabajo + Dispatchers.Main.immediate)
    val cuentas = Cuentas(db, ajustes, servidor, reloj)
    val programa =
        Programa(db, servidor, reloj) {
            val c = config.actual
            Programa.Vigente(c.puntos, c.codigoUsadoCentavos, tiene(Funcion.PUNTOS), tiene(Funcion.CAMPANAS))
        }
    val sincronizador = Sincronizador(db, servidor, cuentas, ajustes, reloj)
    val malls = MallActual(db, mapas, ajustes, reloj, alcance, retoques)
    val opiniones = Opiniones(db, cuentas, sincronizador, reloj, alcance)
    val favoritos = Favoritos(db, cuentas, reloj)
    val puente = Puente()

    /** Hay dónde compartir lo que escriben las personas; sin esto, el público entra solo como invitado. */
    val compartido = servidor.activo || modoLocal

    val funciones: StateFlow<Set<Funcion>> =
        config.valor
            .map { Funcion.visibles(it, compartido) }
            .stateIn(alcance, SharingStarted.Eagerly, Funcion.visibles(config.actual, compartido))

    fun tiene(f: Funcion) = f in funciones.value

    val medicion = Medicion(db, ajustes, reloj, alcance) { funciones.value }

    /** Lo que los dueños tienen publicado hoy en el mall abierto. */
    val vitrina: StateFlow<Vitrina> =
        vitrinaDe(db, malls.id, funciones, reloj).stateIn(alcance, SharingStarted.WhileSubscribed(5_000), Vitrina())

    val fichas = Fichas(db, servidor, cuentas, Imagenes(c, servidor), reloj, alcance) { config.actual.limites }

    val miLocal = MiLocal(db, servidor, reloj) { config.actual }

    /** Las versiones anteriores dejaban ver datos de ejemplo en la app pública. */
    suspend fun quitarEjemplos() {
        db.q().sinEjemplos()
        db.p().sinEjemplos()
        ajustes.cambia { it.copy(demo = false) }
    }
}
