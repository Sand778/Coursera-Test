package com.rutamall.creador.pantallas.malls

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Print
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.oficina.Letrero
import com.rutamall.creador.oficina.Letreros
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.comparte
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.colorServicio
import com.rutamall.nucleo.ui.comun.iconoServicio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Los códigos se hacen con el mapa publicado, no con los cambios de este teléfono: un punto que el público todavía no
 * tiene daría un error al escanearlo.
 */
class LetrerosModelo(t: Taller, mallId: String) : ModeloTaller(t) {
    var letreros by mutableStateOf<Letreros?>(null)
        private set

    /** Con la función apagada, la app no hace caso a los códigos. */
    var apagada by mutableStateOf(false)
        private set

    var ocupado by mutableStateOf(false)
        private set

    init {
        hacer {
            val publico = t.ediciones.copias.first().publico
            apagada = publico.funciones[Funcion.QR_UBICACION.clave] != true
            letreros = Letreros(t.mapas.mall(mallId), publico.urlBase)
        }
    }

    fun imprime(ctx: Context, l: List<Letrero>) = hacer {
        ocupado = true
        try {
            val hojas = letreros ?: return@hacer
            val pdf = withContext(Dispatchers.Default) { hojas.pdf(l) }
            comparte(ctx, hojas.nombreArchivo(l), "application/pdf", pdf)
        } finally {
            ocupado = false
        }
    }
}

@Composable
fun PantallaLetreros(t: Taller, nav: NavHostController, mallId: String) {
    val m = modeloDe { LetrerosModelo(t, mallId) }
    val ctx = LocalContext.current
    val letreros = m.letreros ?: return
    val l = letreros.lista
    Hoja("Letreros «Usted está aquí»", { nav.popBackStack() }) {
        item {
            Nota("Cada hoja lleva un código. Al escanearlo, la app sabe dónde está la persona y pregunta a dónde va.")
        }
        if (m.apagada)
            item {
                Nota("La función está apagada para el público. Enciéndela en Ajustes antes de colgar los letreros.")
            }
        if (!letreros.conDominio)
            item {
                Nota(
                    "Aún no hay dirección web: estos códigos solo se leen con el botón de escanear de la app. Cuando " +
                        "la pongas en Ajustes, imprímelos otra vez y servirán para cualquier teléfono."
                )
            }
        if (l.any { it.punto.conf == 1 })
            item {
                Nota(
                    "Los marcados «por confirmar» tienen posición aproximada. Revísalos en el editor antes de imprimir."
                )
            }
        item {
            BotonSol(
                if (m.ocupado) "Preparando…" else "Imprimir los ${l.size}",
                Icons.Rounded.Print,
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                activo = !m.ocupado && l.isNotEmpty(),
            ) {
                m.imprime(ctx, l)
            }
        }
        item { Seccion("O uno por uno") }
        items(l, { it.punto.id }) { x ->
            val detalle =
                listOfNotNull(
                    x.piso,
                    x.junto?.let { "junto a $it" },
                    if (x.punto.conf == 1) "por confirmar" else null,
                )
            FilaMenu(
                iconoServicio(x.punto.kind),
                colorServicio(x.punto.kind),
                x.punto.name,
                detalle.joinToString(" · "),
            ) {
                if (!m.ocupado) m.imprime(ctx, listOf(x))
            }
        }
    }
}
