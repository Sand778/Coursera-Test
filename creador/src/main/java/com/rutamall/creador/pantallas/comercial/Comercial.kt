package com.rutamall.creador.pantallas.comercial

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.comun.Seccion
import com.rutamall.nucleo.ui.tema.Tono

/** Cada fila hace una sola cosa. Lo que mueve dinero queda junto al final. */
@Composable
fun PantallaComercial(nav: NavHostController) =
    Hoja("Comercial") {
        fun fila(icono: ImageVector, color: Color, titulo: String, detalle: String, ruta: String) =
            item(ruta) { FilaMenu(icono, color, titulo, detalle) { nav.navigate(ruta) } }
        fila(
            Icons.Rounded.Storefront,
            Tono.Turquesa,
            "Locales aliados",
            "Solicitudes, planes y contactos.",
            "aliados",
        )
        item { Seccion("Vender") }
        fila(
            Icons.Rounded.CalendarMonth,
            Tono.Sol,
            "Destacados y anuncios",
            "Calendario por mall. No deja vender dos veces el mismo espacio.",
            "espacios",
        )
        fila(
            Icons.Rounded.Celebration,
            Tono.Coral,
            "Paquete de apertura",
            "Para un local que abre: destacado, insignia y aviso.",
            "apertura",
        )
        item { Seccion("Publicar") }
        TipoPublicacion.entries.forEach { p -> fila(p.icono, p.color, p.titulo, p.paraQue, "publicaciones/${p.name}") }
        fila(
            Icons.Rounded.ConfirmationNumber,
            Tono.Coral,
            "Campañas",
            "Boletos por compras. La app los cuenta; no sortea.",
            "campanas",
        )
        item { Seccion("Reportes") }
        fila(
            Icons.Rounded.BarChart,
            Tono.Cobalto,
            "Reporte del mall",
            "Qué busca la gente, a dónde va y a qué hora.",
            "reporte",
        )
        fila(
            Icons.Rounded.TableChart,
            Tono.Turquesa,
            "Estudio de mercado",
            "Totales por categoría y mes, listos para exportar.",
            "estudio",
        )
        item { Seccion("Dinero") }
        fila(
            Icons.Rounded.Payments,
            Tono.Sol,
            "Cobros",
            "Lo cobrado y lo pendiente. La app no mueve dinero: solo lleva la cuenta.",
            "cobros",
        )
        fila(
            Icons.Rounded.Receipt,
            Tono.Turquesa,
            "Estado de cuenta por mall",
            "Total, parte del mall y archivo para enviar.",
            "estado",
        )
    }
