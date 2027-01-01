package com.rutamall.creador.pantallas.malls

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rutamall.creador.Taller
import com.rutamall.creador.datos.Repasado
import com.rutamall.creador.datos.enEdificio
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.Servicio
import com.rutamall.nucleo.ui.comun.donde
import com.rutamall.nucleo.ui.mapa.Camara
import kotlinx.coroutines.flow.first

/** Qué se está poniendo en el plano con el pin. */
sealed interface Colocar {
    data class MueveLocal(val id: String, val nombre: String) : Colocar

    data class MueveServicio(val s: Servicio) : Colocar

    data object NuevoLocal : Colocar

    data class NuevoServicio(val tipo: TipoServicio) : Colocar
}

enum class TipoServicio(val clave: String, val nombre: String, val variosPisos: Boolean = false) {
    BANO("wc", "Baños"),
    CAJERO("atm", "Cajero automático"),
    ELEVADOR("elevator", "Elevador", true),
    ESCALERA("escalator", "Escalera eléctrica", true),
    ENTRADA("exit", "Entrada"),
    INFORMACION("info", "Información"),
}

class EditorModelo(
    t: Taller,
    private val mallId: String,
    private val inicial: String?,
    propuesta: Triple<Int, Double, Double>?,
    nuevo: Boolean,
) : ModeloTaller(t) {
    val repasado = t.repaso.mall(mallId).mantener(null)
    val cam = Camara()
    var piso by mutableIntStateOf(0)
    var elegido by mutableStateOf(inicial)
    var servicio by mutableStateOf<Servicio?>(null)
    var colocando by mutableStateOf<Colocar?>(if (nuevo) Colocar.NuevoLocal else null)
    var pin by mutableStateOf(propuesta?.let { Punto(it.second, it.third) })

    /** El punto ya está: falta el nombre y lo demás. */
    var llenando by mutableStateOf(false)
    var agregando by mutableStateOf(false)
    var listo by mutableStateOf(false)
        private set

    init {
        hacer {
            val m = t.repaso.mall(mallId).first().mall
            val l = inicial?.let { m.porId[it] }
            piso = propuesta?.first ?: l?.piso ?: m.pisos.first().id
            // con un local pedido, se abre listo para moverlo
            if (l != null) {
                colocando = Colocar.MueveLocal(l.id, l.name)
                if (pin == null) pin = Punto(l.x, l.y)
            }
            listo = true
        }
    }

    fun toca(l: Local?) {
        elegido = l?.id
        servicio = null
        agregando = false
    }

    fun toca(s: Servicio) {
        elegido = null
        servicio = s
        agregando = false
    }

    fun empieza(c: Colocar, donde: Punto? = null) {
        colocando = c
        pin = donde
        agregando = false
        llenando = false
    }

    fun cancela() {
        colocando = null
        pin = null
        llenando = false
    }

    /** «Es aquí». Lo que se mueve se guarda de una vez; lo nuevo pide primero sus datos. */
    fun esAqui(m: Mall, listo: () -> Unit) {
        val p = pin ?: return
        if (!m.enEdificio(piso, p)) {
            t.avisa("Ese punto queda fuera del edificio en este piso.")
            return
        }
        when (val c = colocando) {
            is Colocar.MueveLocal ->
                hacer {
                    t.repaso.mueve(c.id, mallId, piso, p)
                    guardado(listo)
                }
            is Colocar.MueveServicio ->
                hacer {
                    t.repaso.mueve(c.s, mallId, piso, p)
                    guardado(listo)
                }
            else -> llenando = true
        }
    }

    private fun guardado(listo: () -> Unit) {
        t.avisa("Guardado en este teléfono.")
        elegido = null
        servicio = null
        cancela()
        // quien llegó a mover un solo local vuelve a donde estaba
        if (inicial != null) listo()
    }

    fun crea(r: Repasado, nombre: String, categoria: String, listo: () -> Unit) {
        val p = pin ?: return
        hacer {
            elegido = t.repaso.abrio(r.mall, nombre, categoria, piso, p)
            t.avisa("$nombre ya está en tu mapa.")
            cancela()
            listo()
        }
    }

    fun crea(tipo: TipoServicio, nombre: String, pisos: List<Int>) {
        val p = pin ?: return
        hacer {
            t.repaso.agrega(mallId, tipo.clave, nombre.ifBlank { tipo.nombre }, pisos, p)
            guardado {}
        }
    }

    fun quita(s: Servicio) = hacer {
        t.repaso.quita(s, mallId)
        servicio = null
        t.avisa("${s.name} ya no saldrá en el mapa.")
    }
}
