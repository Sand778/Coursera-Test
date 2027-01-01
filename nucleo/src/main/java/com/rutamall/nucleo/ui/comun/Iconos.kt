package com.rutamall.nucleo.ui.comun

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Church
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Elevator
import androidx.compose.material.icons.rounded.Escalator
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalAtm
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RoomService
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Toys
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.ui.tema.Tono

fun colorHex(s: String, o: Color = Tono.Cobalto) = runCatching {
    Color(android.graphics.Color.parseColor(s))
}
    .getOrDefault(o)

val Categoria.tinte
    get() = Color(color)

/** Blanco si se lee bien sobre este color; si no, tinta. */
fun Color.encima(minimo: Float = 4.5f) = if (contraste(this, Color.White) >= minimo) Color.White else Tono.Tinta

/** Contraste según las pautas WCAG: 4,5 para texto y 3 para íconos y títulos grandes. */
fun contraste(a: Color, b: Color): Float {
    val (x, y) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (x + .05f) / (y + .05f)
}

/** El color de la categoría, oscurecido lo justo para leer texto blanco encima. */
val Categoria.fuerte: Color
    get() = generateSequence(tinte) { lerp(it, Color.Black, .06f) }.first { contraste(it, Color.White) >= 4.5f }

val Categoria.icono: ImageVector
    get() =
        when (this) {
            Categoria.COMIDA -> Icons.Rounded.Restaurant
            Categoria.CAFE -> Icons.Rounded.LocalCafe
            Categoria.MODA -> Icons.Rounded.Checkroom
            Categoria.CALZADO -> Icons.AutoMirrored.Rounded.DirectionsWalk
            Categoria.DEPORTES -> Icons.Rounded.SportsSoccer
            Categoria.TECNOLOGIA -> Icons.Rounded.PhoneIphone
            Categoria.BELLEZA -> Icons.Rounded.Spa
            Categoria.JOYERIA -> Icons.Rounded.Diamond
            Categoria.ACCESORIOS -> Icons.Rounded.Visibility
            Categoria.DEPARTAMENTOS -> Icons.Rounded.Store
            Categoria.HOGAR -> Icons.Rounded.Handyman
            Categoria.SUPERMERCADO -> Icons.Rounded.ShoppingCart
            Categoria.NINOS -> Icons.Rounded.Toys
            Categoria.ENTRETENIMIENTO -> Icons.Rounded.TheaterComedy
            Categoria.SALUD -> Icons.Rounded.MedicalServices
            Categoria.BANCOS -> Icons.Rounded.AccountBalance
            Categoria.SERVICIOS -> Icons.Rounded.RoomService
            Categoria.REGALOS -> Icons.Rounded.CardGiftcard
            Categoria.AUTOMOTRIZ -> Icons.Rounded.DirectionsCar
            Categoria.MASCOTAS -> Icons.Rounded.Pets
        }

fun iconoServicio(k: String): ImageVector =
    when (k) {
        "wc" -> Icons.Rounded.Wc
        "atm" -> Icons.Rounded.LocalAtm
        "elevator" -> Icons.Rounded.Elevator
        "escalator" -> Icons.Rounded.Escalator
        "stairs" -> Icons.Rounded.Stairs
        "exit" -> Icons.Rounded.MeetingRoom
        "info" -> Icons.Rounded.Info
        "chapel" -> Icons.Rounded.Church
        else -> Icons.Rounded.Place
    }

fun colorServicio(k: String): Color =
    when (k) {
        "wc" -> Color(0xFF2563EB)
        "atm" -> Color(0xFF14804A)
        "elevator" -> Color(0xFF6D28D9)
        "escalator" -> Color(0xFFB4460A)
        "exit" -> Color(0xFF0F766E)
        "info" -> Color(0xFF1D4ED8)
        else -> Color(0xFF7A4B12)
    }
