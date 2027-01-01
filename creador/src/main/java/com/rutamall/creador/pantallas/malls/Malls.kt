package com.rutamall.creador.pantallas.malls

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.datos.Avance
import com.rutamall.creador.datos.Repasado
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.tema.Tono
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

class MallsModelo(t: Taller) : ModeloTaller(t) {
    val malls: StateFlow<List<Repasado>> =
        combine(t.mapas.manifiesto.value.malls.map { t.repaso.mall(it.id) }) { it.toList() }.mantener(emptyList())
}

@Composable
fun PantallaMalls(t: Taller, nav: NavHostController) {
    val m = modeloDe { MallsModelo(t) }
    val l by m.malls.collectAsStateWithLifecycle()
    Hoja("Malls") {
        items(l, { it.mall.id }) { r ->
            Tarjeta(Modifier.clickable(role = Role.Button) { nav.navigate("mall/${r.mall.id}") }) {
                Text(r.mall.name, style = MaterialTheme.typography.headlineSmall)
                Progreso(r.avance)
            }
        }
    }
}

/** Cuánto del mall ya comprobó alguien caminando. */
@Composable
internal fun Progreso(a: Avance) {
    LinearProgressIndicator(
        { if (a.total == 0) 0f else a.verificados.toFloat() / a.total },
        Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
        color = Tono.Turquesa,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
    Text("${a.verificados} de ${a.total} locales verificados en sitio", style = MaterialTheme.typography.titleSmall)
    Text(
        listOfNotNull(
                if (a.aproximados == 1) "1 aproximado" else "${a.aproximados} aproximados",
                if (a.sinCategoria > 0) "${a.sinCategoria} sin categoría" else null,
            )
            .joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

class MallModelo(t: Taller, id: String) : ModeloTaller(t) {
    val repasado = t.repaso.mall(id).mantener(null)
}

@Composable
fun PantallaMall(t: Taller, nav: NavHostController, id: String) {
    val m = modeloDe { MallModelo(t, id) }
    val r = m.repasado.collectAsStateWithLifecycle().value ?: return
    Hoja(r.mall.name, { nav.popBackStack() }) {
        item { Tarjeta { Progreso(r.avance) } }
        item {
            FilaMenu(
                Icons.AutoMirrored.Rounded.DirectionsWalk,
                Tono.Sol,
                "Recorrer el mall",
                "Pasa por cada local y di si está bien. Funciona sin internet.",
            ) {
                nav.navigate("recorrido/$id")
            }
        }
        item {
            FilaMenu(
                Icons.Rounded.Map,
                Tono.Cobalto,
                "Editor de mapa",
                "Mueve locales, baños, cajeros, escaleras y entradas.",
            ) {
                nav.navigate("editor/$id")
            }
        }
        item {
            FilaMenu(
                Icons.Rounded.Storefront,
                Tono.Coral,
                "Locales",
                "Nombre, categoría, horario y contacto. También abrió o cerró.",
            ) {
                nav.navigate("locales/$id")
            }
        }
        item {
            FilaMenu(
                Icons.Rounded.QrCode2,
                Tono.TurquesaOscuro,
                "Letreros «Usted está aquí»",
                "Un código para cada entrada, elevador y escalera, listo para imprimir.",
            ) {
                nav.navigate("letreros/$id")
            }
        }
    }
}
