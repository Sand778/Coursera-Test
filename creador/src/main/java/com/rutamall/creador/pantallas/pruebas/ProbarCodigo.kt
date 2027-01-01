package com.rutamall.creador.pantallas.pruebas

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.EligeLocal
import com.rutamall.creador.pantallas.EligeMall
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.datos.Canje
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.pantallas.local.aCentavos
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.puntos.miles
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.codigoQr

class ProbarCodigoModelo(t: Taller) : ModeloTaller(t) {
    val malls
        get() = t.mapas.manifiesto.value.malls

    val regla
        get() = t.lab.config.actual.puntos

    private val programa
        get() = t.lab.piezas.programa

    var mallId by mutableStateOf(malls.first().id)
        private set

    var mall by mutableStateOf<Mall?>(null)
        private set

    var local by mutableStateOf<Local?>(null)
    var canje by mutableStateOf<Canje?>(null)
        private set

    var compra by mutableStateOf("")
    var respuesta by mutableStateOf<String?>(null)
        private set

    init {
        ver(mallId)
    }

    fun ver(id: String) {
        mallId = id
        local = null
        hacer { mall = t.mapas.mall(id) }
    }

    /** Como cliente: gana los puntos justos y los cambia por un código. */
    fun crea(dolares: Int) = hacer {
        val puntos = regla.puntosPorDolarDescuento.toLong() * dolares
        canje = programa.canjearPuntos(t.lab.regalaPuntos(puntos), puntos)
        respuesta = null
    }

    /** Como comercio: lo valida en caja. */
    fun valida() {
        val l = local ?: return
        val c = canje ?: return
        hacer({ respuesta = it }) {
            t.lab.comercio(l.id, l.name, mallId, "APROBADO")
            respuesta = programa.validar(c.codigo, l, mallId, aCentavos(compra) ?: 0).mensaje
        }
    }
}

@Composable
fun PantallaProbarCodigo(t: Taller, nav: NavHostController) {
    val m = modeloDe { ProbarCodigoModelo(t) }
    Hoja("Probar un código", { nav.popBackStack() }) {
        item { Seccion("1. Como cliente") }
        item { Cliente(m) }
        val c = m.canje ?: return@Hoja
        item { Seccion("2. Como comercio") }
        item { EligeMall(m.malls, m.mallId, m::ver) }
        item { Caja(m, c) }
        m.respuesta?.let { r ->
            item {
                Tarjeta {
                    Text("Lo que ve la caja", style = MaterialTheme.typography.labelLarge)
                    Text(r, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
}

@Composable
private fun Cliente(m: ProbarCodigoModelo) = Tarjeta {
    Text("El cliente de prueba cambia ${miles(m.regla.puntosPorDolarDescuento.toLong())} puntos por cada $1.")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(1, 5, 10).forEach { n -> BotonBorde("$$n", modifier = Modifier.weight(1f)) { m.crea(n) } }
    }
    val c = m.canje ?: return@Tarjeta
    val qr = remember(c.codigo) { codigoQr(c.codigo) }
    Text(c.titulo, style = MaterialTheme.typography.titleLarge)
    Image(qr, "QR del código", Modifier.size(150.dp).align(Alignment.CenterHorizontally))
    Text(c.codigo, Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.headlineMedium)
}

@Composable
private fun Caja(m: ProbarCodigoModelo, c: Canje) =
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        m.mall?.let { k -> EligeLocal("Local", k, m.local) { m.local = it } }
        Campo("Total de la compra", m.compra, teclado = KeyboardType.Decimal, antes = "$") { m.compra = it.take(10) }
        BotonSol("Validar ${c.codigo}", Icons.Rounded.Verified, Modifier.fillMaxWidth(), m.local != null, m::valida)
    }
