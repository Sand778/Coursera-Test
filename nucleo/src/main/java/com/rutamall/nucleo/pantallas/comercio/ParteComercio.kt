package com.rutamall.nucleo.pantallas.comercio

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.Encabezado
import com.rutamall.nucleo.ui.modelo
import com.rutamall.nucleo.ui.tema.Tono

/** Lo que puede hacer el local, cada cosa en su pantalla. Sin función encendida, no aparece. */
enum class ParteComercio(vararg val funciones: Funcion) {
    OFERTAS(Funcion.PROMOS),
    PRECIOS(Funcion.PRECIOS),
    FICHA(Funcion.FICHAS_FOTOS),
    REPORTE(Funcion.MEDICION),
    PLAN;

    internal val titulo
        get() =
            when (this) {
                OFERTAS -> txt(R.string.comun_ofertas)
                PRECIOS -> txt(R.string.comercio_lista_de_precios)
                FICHA -> txt(R.string.ficha_titulo)
                REPORTE -> txt(R.string.comercio_reporte)
                PLAN -> txt(R.string.comercio_mi_plan)
            }

    internal val icono
        get() =
            when (this) {
                OFERTAS -> Icons.Rounded.LocalOffer
                PRECIOS -> Icons.Rounded.Sell
                FICHA -> Icons.Rounded.PhotoLibrary
                REPORTE -> Icons.Rounded.BarChart
                PLAN -> Icons.Rounded.WorkspacePremium
            }

    internal val color
        get() =
            when (this) {
                OFERTAS -> Tono.Coral
                PRECIOS -> Tono.Turquesa
                FICHA -> Tono.Cobalto
                REPORTE -> Tono.TurquesaOscuro
                PLAN -> Tono.Sol
            }
}

@Composable
fun PantallaParteComercio(z: Piezas, nav: NavHostController, id: String, parte: ParteComercio) {
    Column(Modifier.fillMaxSize().imePadding()) {
        Encabezado(parte.titulo, { nav.popBackStack() })
        when (parte) {
            ParteComercio.OFERTAS -> MisOfertas(modelo { MisOfertasModelo(z, id) })
            ParteComercio.PRECIOS -> MisPrecios(modelo { MisPreciosModelo(z, id) })
            ParteComercio.FICHA -> MiFicha(modelo { MiFichaModelo(z, id) })
            ParteComercio.REPORTE -> MiReporte(modelo { MiReporteModelo(z, id) })
            ParteComercio.PLAN -> MiPlan(modelo { MiPlanModelo(z, id) })
        }
    }
}
