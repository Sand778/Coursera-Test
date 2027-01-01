package com.rutamall.nucleo.pantallas.local

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.horarioTexto
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.PedidoMapa
import com.rutamall.nucleo.ui.comun.Dato
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.abrir
import com.rutamall.nucleo.ui.pestana
import com.rutamall.nucleo.ui.tema.Tono

/** Horario, teléfono, página web y dónde queda en el mapa. */
@Composable
internal fun Informacion(z: Piezas, m: LocalModelo, l: Local, mall: Mall, nav: NavHostController) {
    val ctx = LocalContext.current
    fun abrir(accion: String, uri: String) {
        if (!ctx.abrir(Intent(accion, uri.toUri()))) z.puente.avisa(txt(R.string.local_no_hay_app_para_abrir))
    }
    Column(Modifier.padding(top = 14.dp)) {
        Verificada(z, m, l)
        Horario(l, mall)
        FilaMenu(Icons.Rounded.Map, Tono.Cobalto, txt(R.string.local_ver_en_el_mapa), mall.nombrePiso(l.piso)) {
            z.puente.mapa = PedidoMapa(localId = l.id)
            nav.pestana("mapa")
        }
        if (l.phone.isNotEmpty())
            FilaMenu(Icons.Rounded.Call, Tono.TurquesaOscuro, txt(R.string.local_llamar), l.phone) {
                abrir(Intent.ACTION_DIAL, "tel:${l.phone.filter { it.isDigit() || it == '+' }}")
            }
        if (l.url.isNotEmpty())
            FilaMenu(Icons.Rounded.Language, Tono.Coral, txt(R.string.local_pagina_web), l.url.toUri().host) {
                abrir(Intent.ACTION_VIEW, l.url)
            }
    }
}

@Composable
private fun Horario(l: Local, mall: Mall) {
    val h = l.hours ?: mall.hours
    Surface(
        Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Dato(
                if (l.hours == null) txt(R.string.local_horario_general_del_mall) else txt(R.string.local_horario),
                Icons.Rounded.Schedule,
            )
            horarioTexto(h).forEach { (d, t) ->
                Row(Modifier.padding(start = 26.dp)) {
                    Text(d, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(t, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
