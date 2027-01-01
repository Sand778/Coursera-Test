package com.rutamall.creador.pantallas.comercial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.datos.Cobro
import com.rutamall.creador.oficina.vencidos
import com.rutamall.creador.pantallas.Campo
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.creador.pantallas.ModeloTaller
import com.rutamall.creador.pantallas.Nota
import com.rutamall.creador.pantallas.Par
import com.rutamall.creador.pantallas.Tarjeta
import com.rutamall.creador.pantallas.modeloDe
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.datos.CodigosMes
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.pantallas.local.aCentavos
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.ui.comun.BotonBorde
import com.rutamall.nucleo.ui.comun.BotonSol
import com.rutamall.nucleo.ui.comun.Formulario
import com.rutamall.nucleo.ui.comun.Interruptor
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.comun.Vacio
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlinx.coroutines.flow.first

class CobrosModelo(t: Taller) : ModeloTaller(t) {
    var cobros by mutableStateOf<List<Cobro>?>(null)
        private set

    /** Códigos validados en caja que todavía no se han pasado a un cobro. */
    var codigos by mutableStateOf<List<PorCobrar>>(emptyList())
        private set

    var error by mutableStateOf<String?>(null)
        private set

    val malls
        get() = t.mapas.manifiesto.value.malls

    val config
        get() = t.publicada.actual

    fun hoy(): LocalDate = LocalDate.now(t.reloj)

    fun carga() {
        hacer({ error = it }) {
            cobros = t.oficina.cobros()
            codigos = porCobrar(t.escaparate.codigos(), cobros.orEmpty())
            error = null
        }
    }

    fun guarda(c: Cobro, listo: () -> Unit = {}) = hacer {
        t.oficina.guarda(c)
        cobros = t.oficina.cobros()
        listo()
    }

    private suspend fun porCobrar(l: List<CodigosMes>, ya: List<Cobro>): List<PorCobrar> {
        val hechos = ya.map { it.id }.toSet()
        return l.filter { it.centavos > 0 && idDeCodigos(it) !in hechos }
            .map { PorCobrar(it, t.repaso.mall(it.mallId).first().mall.porId[it.localId]?.name ?: it.localId) }
    }

    /** Pasa los códigos de un mes ya terminado a un cobro. Repetirlo no lo duplica. */
    fun cobra(p: PorCobrar) = hacer {
        val k = p.codigos
        val mes = YearMonth.parse(k.mes)
        t.oficina.guarda(
            Cobro(
                idDeCodigos(k),
                k.mallId,
                k.localId,
                p.nombre.take(80),
                "${k.cuantos} ${if (k.cuantos == 1) "código usado" else "códigos usados"} en " +
                    "${nombreMes(mes).lowercase()}",
                k.centavos,
                hoy().plusDays(15).toString(),
            )
        )
        cobros = t.oficina.cobros()
        codigos = codigos - p
    }

    fun borra(c: Cobro, listo: () -> Unit) = hacer {
        t.oficina.borraCobro(c.id)
        cobros = t.oficina.cobros()
        listo()
    }
}

/** Lo que debe un local por los códigos que usó en un mes. */
data class PorCobrar(val codigos: CodigosMes, val nombre: String)

/** Siempre el mismo para el mismo local y mes: así no se cobra dos veces. */
internal fun idDeCodigos(k: CodigosMes) =
    UUID.nameUUIDFromBytes("codigos ${k.localId} ${k.mes}".toByteArray()).toString()

@Composable
fun PantallaCobros(t: Taller, nav: NavHostController) {
    val m = modeloDe { CobrosModelo(t) }
    LaunchedEffect(Unit) { m.carga() }
    var edita by rememberSaveable { mutableStateOf<String?>(null) }
    val l = m.cobros
    val hoy = m.hoy().toString()
    Hoja(
        "Cobros",
        { nav.popBackStack() },
        { TextButton({ edita = NUEVO }) { Text("Anotar uno", color = Color.White) } },
    ) {
        if (edita == NUEVO) item { Edita(m, null) { edita = null } }
        m.error?.let { e ->
            item { Vacio(Icons.Rounded.CloudOff, "No se pudo cargar", e, boton = "Intentar otra vez") { m.carga() } }
        }
        if (l != null && l.isEmpty() && edita == null)
            item { Nota("No hay cobros anotados. Toca «Anotar uno» para empezar.") }
        if (m.codigos.isNotEmpty()) item { Seccion("Códigos usados por cobrar") }
        items(m.codigos, { idDeCodigos(it.codigos) }) { p -> TarjetaCodigos(m, p, hoy) }
        val (deudas, pagados) = l.orEmpty().partition { it.cobrado == null }
        val (vencidos, porCobrar) = deudas.partition { it.vence < hoy }
        listOf("Vencidos" to vencidos, "Por cobrar" to porCobrar, "Cobrados" to pagados.asReversed()).forEach { (n, g)
            ->
            if (g.isNotEmpty()) item(n) { Seccion(n) }
            items(g, { it.id }) { c ->
                if (edita == c.id) Edita(m, c) { edita = null }
                else
                    TarjetaCobro(c, m.malls.firstOrNull { it.id == c.mallId }?.name.orEmpty(), { edita = c.id }) {
                        m.guarda(c.copy(cobrado = hoy))
                    }
            }
        }
    }
}

private const val NUEVO = "nuevo"

@Composable
private fun TarjetaCodigos(m: CobrosModelo, p: PorCobrar, hoy: String) = Tarjeta {
    val k = p.codigos
    Par(p.nombre, dolares(k.centavos), true)
    val veces = if (k.cuantos == 1) "1 código" else "${k.cuantos} códigos"
    Text("$veces en ${nombreMes(YearMonth.parse(k.mes)).lowercase()}")
    // el mes de hoy todavía puede sumar más
    if (k.mes < hoy.take(7)) BotonBorde("Pasarlo a un cobro", modifier = Modifier.fillMaxWidth()) { m.cobra(p) }
    else Text("Se cobra cuando termine el mes.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun TarjetaCobro(c: Cobro, mall: String, edita: () -> Unit, pago: () -> Unit) = Tarjeta {
    Par(c.cliente, dolares(c.centavos), true)
    Text(
        listOfNotNull(
                "${c.concepto} · $mall",
                c.cobrado?.let { "Pagado el ${fechaLarga(it)}" } ?: "Vence el ${fechaLarga(c.vence)}",
                c.nota.ifEmpty { null },
            )
            .joinToString("\n"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BotonBorde("Editar", modifier = Modifier.weight(1f), alTocar = edita)
        if (c.cobrado == null) BotonSol("Ya pagó", modifier = Modifier.weight(1f), alTocar = pago)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Edita(m: CobrosModelo, c: Cobro?, cierra: () -> Unit) {
    val id = rememberSaveable { c?.id ?: UUID.randomUUID().toString() }
    var mall by rememberSaveable { mutableStateOf(c?.mallId ?: m.malls.first().id) }
    var cliente by rememberSaveable { mutableStateOf(c?.cliente.orEmpty()) }
    var concepto by rememberSaveable { mutableStateOf(c?.concepto.orEmpty()) }
    var monto by rememberSaveable { mutableStateOf(c?.let { dolares(it.centavos).drop(1).replace(",", "") }.orEmpty()) }
    var vence by rememberSaveable { mutableStateOf(c?.vence ?: m.hoy().toString()) }
    var cobrado by rememberSaveable { mutableStateOf(c?.cobrado) }
    var nota by rememberSaveable { mutableStateOf(c?.nota.orEmpty()) }
    val centavos = aCentavos(monto)
    Formulario(
        if (c == null) "Anotar un cobro" else "Editar el cobro",
        "Guardar",
        cliente.isNotBlank() && concepto.isNotBlank() && centavos != null,
        cierra,
        {
            m.guarda(
                Cobro(id, mall, c?.localId, cliente.trim(), concepto.trim(), centavos!!, vence, cobrado, nota.trim()),
                cierra,
            )
        },
        Modifier.padding(16.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            m.malls.forEach { FilterChip(mall == it.id, { mall = it.id }, { Text(it.name) }) }
        }
        Campo("¿A quién se le cobra?", cliente) { cliente = it.take(80) }
        Campo("¿Por qué?", concepto) { concepto = it.take(120) }
        Campo("Monto", monto, teclado = KeyboardType.Decimal, antes = "$") { monto = it.take(12) }
        Fecha("Vence", vence) { vence = it }
        Interruptor("Ya pagó", "Anota la fecha del pago.", cobrado != null) {
            cobrado = if (it) m.hoy().toString() else null
        }
        cobrado?.let { f -> Fecha("Pagó", f) { cobrado = it } }
        Campo("Nota", nota) { nota = it.take(300) }
        if (c != null) TextButton({ m.borra(c, cierra) }) { Text("Borrar este cobro") }
    }
}
