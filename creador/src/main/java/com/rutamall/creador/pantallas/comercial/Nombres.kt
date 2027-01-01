package com.rutamall.creador.pantallas.comercial

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.TipoEspacio
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.ui.tema.Tono

// Cómo se llama cada pieza en el Creador

internal val TipoEspacio.titulo: String
    get() =
        when (this) {
            TipoEspacio.INICIO -> "Anuncio de inicio"
            TipoEspacio.CATEGORIA -> "Primer lugar"
            TipoEspacio.PIN -> "Pin destacado"
            TipoEspacio.PARADA -> "Parada sugerida"
            TipoEspacio.PATROCINIO -> "Patrocinio de categoría"
            TipoEspacio.SERVICIO -> "Patrocinio de servicio"
            TipoEspacio.NUEVO -> "Insignia «Nuevo»"
        }

internal val TipoEspacio.paraQue: String
    get() =
        when (this) {
            TipoEspacio.INICIO -> "Una tarjeta en el inicio. Se vende por semana."
            TipoEspacio.CATEGORIA ->
                "Sale primero al mirar su categoría. Si buscan otro local por su nombre, no se pone encima."
            TipoEspacio.PIN -> "Su punto en el mapa es más grande. Al tocarlo dice «Anuncio»."
            TipoEspacio.PARADA -> "Se propone cuando la ruta ya pasa por ahí."
            TipoEspacio.PATROCINIO -> "«Presentado por…» arriba de una categoría."
            TipoEspacio.SERVICIO -> "«Presentado por…» en Cajeros o en Mi auto."
            TipoEspacio.NUEVO -> "Una insignia junto al nombre de un local que abrió."
        }

internal val SERVICIOS = mapOf("atm" to "Cajeros", "auto" to "Mi auto")

/** Qué lugar ocupa: la línea del calendario. */
internal fun Espacio.lugar(mall: Mall?): String {
    val donde =
        when (tipo) {
            TipoEspacio.INICIO -> ""
            TipoEspacio.CATEGORIA,
            TipoEspacio.PATROCINIO -> Categoria.entries.firstOrNull { it.name == clave }?.titulo ?: clave
            TipoEspacio.SERVICIO -> SERVICIOS[clave] ?: clave
            else -> mall?.porId?.get(clave)?.name ?: titulo
        }
    return if (donde.isEmpty()) tipo.titulo else "${tipo.titulo}: $donde"
}

internal val TipoPublicacion.titulo: String
    get() =
        when (this) {
            TipoPublicacion.AVISO -> "Avisos del mall"
            TipoPublicacion.EMPLEO -> "Empleos"
            TipoPublicacion.DISPONIBLE -> "Locales disponibles"
            TipoPublicacion.BENEFICIO -> "Beneficios de bancos"
            TipoPublicacion.FAVORITOS -> "Avisos a favoritos"
        }

/** Cómo se llama una sola. */
internal val TipoPublicacion.uno: String
    get() =
        when (this) {
            TipoPublicacion.AVISO -> "Aviso del mall"
            TipoPublicacion.EMPLEO -> "Empleo"
            TipoPublicacion.DISPONIBLE -> "Local disponible"
            TipoPublicacion.BENEFICIO -> "Beneficio de banco"
            TipoPublicacion.FAVORITOS -> "Aviso a favoritos"
        }

internal val TipoPublicacion.paraQue: String
    get() =
        when (this) {
            TipoPublicacion.AVISO -> "Eventos, cierres y horarios especiales."
            TipoPublicacion.EMPLEO -> "Vacantes de los locales."
            TipoPublicacion.DISPONIBLE -> "Espacios en alquiler, visibles en el mapa."
            TipoPublicacion.BENEFICIO -> "Condiciones, fechas y dónde aplica."
            TipoPublicacion.FAVORITOS -> "Una notificación para quien guardó el local."
        }

internal val TipoPublicacion.icono: ImageVector
    get() =
        when (this) {
            TipoPublicacion.AVISO -> Icons.Rounded.Campaign
            TipoPublicacion.EMPLEO -> Icons.Rounded.WorkOutline
            TipoPublicacion.DISPONIBLE -> Icons.Rounded.Key
            TipoPublicacion.BENEFICIO -> Icons.Rounded.CreditCard
            TipoPublicacion.FAVORITOS -> Icons.Rounded.NotificationsActive
        }

internal val TipoPublicacion.color: Color
    get() =
        when (this) {
            TipoPublicacion.AVISO -> Tono.Turquesa
            TipoPublicacion.EMPLEO -> Tono.Cobalto
            TipoPublicacion.DISPONIBLE -> Tono.Sol
            TipoPublicacion.BENEFICIO -> Tono.Turquesa
            TipoPublicacion.FAVORITOS -> Tono.Coral
        }
