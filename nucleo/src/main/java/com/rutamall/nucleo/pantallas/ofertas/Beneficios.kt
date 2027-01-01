package com.rutamall.nucleo.pantallas.ofertas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.pantallas.cuenta.fechaLarga
import com.rutamall.nucleo.pantallas.cuenta.inicioCorto
import com.rutamall.nucleo.pantallas.mall.nombres
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.Dato
import com.rutamall.nucleo.ui.comun.Ejemplo
import com.rutamall.nucleo.ui.comun.EtiquetaAnuncio

/** Beneficio de un banco: condiciones, hasta cuándo y dónde aplica. La app no pide datos de tarjetas. */
@Composable
fun TarjetaBeneficio(p: Publicacion, mall: Mall) =
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.large, MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (p.pagado) EtiquetaAnuncio()
                if (p.demo) Ejemplo()
            }
            Text(p.titulo, style = MaterialTheme.typography.titleLarge)
            if (p.detalle.isNotEmpty()) Text(p.detalle, style = MaterialTheme.typography.bodyMedium)
            Dato(
                if (p.locales.isEmpty()) txt(R.string.ofertas_aplica_en_todo, mall.name)
                else txt(R.string.ofertas_aplica_en, mall.nombres(p.locales)),
                Icons.Rounded.Storefront,
            )
            Dato(
                txt(R.string.mall_desde_hasta, inicioCorto(p.desde, p.hasta), fechaLarga(p.hasta)),
                Icons.Rounded.Schedule,
            )
        }
    }
