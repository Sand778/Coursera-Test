package com.rutamall.creador.pantallas.pruebas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.laboratorio.Laboratorio
import com.rutamall.creador.pantallas.EligeMall
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.malls.Reloj
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.hora
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.Calendario
import com.rutamall.nucleo.ui.comun.Interruptor
import com.rutamall.nucleo.ui.comun.letraGrande
import com.rutamall.nucleo.ui.mapa.Camara
import com.rutamall.nucleo.ui.mapa.Marca
import com.rutamall.nucleo.ui.mapa.Plano
import com.rutamall.nucleo.ui.mapa.SelectorPiso
import com.rutamall.nucleo.ui.mapa.esquinas
import java.time.LocalDate

class SimularModelo(t: Taller) : ModeloTaller(t) {
    val lab: Laboratorio = t.lab
    val malls
        get() = t.mapas.manifiesto.value.malls

    val desfase = lab.reloj.desfase
    val punto = lab.ubicacion.punto
    val sinInternet = lab.sinInternet
    val letraGrande = lab.letraGrande

    var mallId by mutableStateOf(lab.piezas.ajustes.valor.value.mallId ?: malls.first().id)
        private set

    var mall by mutableStateOf<Mall?>(null)
        private set

    init {
        ver(mallId)
    }

    fun ver(id: String) {
        mallId = id
        hacer { mall = t.mapas.mall(id) }
    }

    fun pon(p: Punto?) {
        punto.value = p?.let { mall?.aGps(it) }
    }

    fun pon(fecha: LocalDate, minutos: Int) = lab.reloj.poner(fecha.atTime(minutos / 60, minutos % 60))
}

@Composable
fun PantallaSimular(t: Taller, nav: NavHostController) {
    val m = modeloDe { SimularModelo(t) }
    val sinRed by m.sinInternet.collectAsStateWithLifecycle()
    val grande by m.letraGrande.collectAsStateWithLifecycle()
    Hoja("Simular", { nav.popBackStack() }) {
        item { Nota("Se aplica en «Ver como» y en las pruebas de factura y de código.") }
        item { FechaYHora(m) }
        item {
            Interruptor("Sin internet", "Los mapas guardados deben seguir funcionando.", sinRed) {
                m.sinInternet.value = it
            }
        }
        item {
            Interruptor("Letra grande", "Como quien usa la letra al 200 %.", grande) { m.letraGrande.value = it }
        }
        item { DondeEstoy(m) }
    }
}

@Composable
private fun FechaYHora(m: SimularModelo) {
    val desfase by m.desfase.collectAsStateWithLifecycle()
    var elige by rememberSaveable { mutableStateOf<String?>(null) }
    val ahora = remember(desfase) { m.lab.ahora() }
    val minutos = ahora.hour * 60 + ahora.minute
    Column {
        Interruptor(
            "Otra fecha y hora",
            if (desfase.isZero) "Ahora se usa la del teléfono." else "Las pruebas creen que es otro momento.",
            !desfase.isZero,
        ) {
            if (it) elige = "fecha" else m.lab.reloj.poner(null)
        }
        if (!desfase.isZero)
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonBorde(fechaLarga(ahora.toLocalDate().toString()), modifier = Modifier.weight(1.4f)) {
                    elige = "fecha"
                }
                BotonBorde(hora(minutos), modifier = Modifier.weight(1f)) { elige = "hora" }
            }
        TextButton({ m.pon(LocalDate.of(ahora.year, 12, 31), FIN_DE_DIA) }, Modifier.padding(horizontal = 12.dp)) {
            Text("Ir a fin de año, cinco minutos antes")
        }
    }
    if (elige == "fecha") Calendario(ahora.toLocalDate(), { elige = null }) { m.pon(it, minutos) }
    if (elige == "hora") Reloj(minutos, { elige = null }) { m.pon(ahora.toLocalDate(), it) }
}

private const val FIN_DE_DIA = 23 * 60 + 55

@Composable
private fun DondeEstoy(m: SimularModelo) {
    val punto by m.punto.collectAsStateWithLifecycle()
    Column {
        Interruptor(
            "Estar en otro lugar",
            if (punto == null) "Toca el plano para decir dónde estás." else "El GPS de las pruebas marca este punto.",
            punto != null,
        ) {
            if (!it) m.pon(null) else m.mall?.let { k -> m.pon(Punto(k.locales.first().x, k.locales.first().y)) }
        }
        EligeMall(m.malls, m.mallId, m::ver)
        val mall = m.mall ?: return@Column
        PlanoTocable(mall, punto?.let { mall.aMetros(it.first, it.second) }) { _, p -> m.pon(p) }
    }
}

/** Un plano para escoger un punto, con su selector de piso. */
@Composable
internal fun PlanoTocable(mall: Mall, marca: Punto?, pisoMarca: Int? = null, toca: (Int, Punto) -> Unit) {
    val cam = remember(mall.id) { Camara() }
    var piso by rememberSaveable(mall.id) { mutableIntStateOf(pisoMarca ?: mall.pisos.first().id) }
    LaunchedEffect(mall.id, cam.tam) { if (!cam.lista) cam.encuadra(esquinas(mall.piso(piso))) }
    Box(Modifier.fillMaxWidth().height(340.dp).padding(16.dp).clip(RoundedCornerShape(20.dp))) {
        Plano(
            mall,
            piso,
            cam,
            marcas = listOfNotNull(marca?.let { Marca(pisoMarca ?: piso, it.x, it.y, "corregir") }),
            alTocarPunto = { toca(piso, it) },
        ) {}
        SelectorPiso(mall, piso, Modifier.align(Alignment.CenterEnd).padding(8.dp)) { piso = it }
    }
}
