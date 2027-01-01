package com.rutamall.creador.pantallas.ajustes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.rutamall.creador.Taller
import com.rutamall.creador.pantallas.Hoja
import com.rutamall.nucleo.ui.comun.FilaMenu
import com.rutamall.nucleo.ui.tema.Tono

@Composable
fun PantallaAjustes(t: Taller, nav: NavHostController, dueno: Boolean) =
    Hoja("Ajustes") {
        item {
            FilaMenu(
                Icons.Rounded.Upload,
                Tono.Sol,
                "Exportar cambios",
                "Un archivo con lo que corregiste, listo para publicar.",
            ) {
                nav.navigate("exportar")
            }
        }
        if (dueno) {
            item {
                FilaMenu(
                    Icons.Rounded.Tune,
                    Tono.Cobalto,
                    "Configuración",
                    "Funciones, puntos, planes y orden del inicio.",
                ) {
                    nav.navigate("config")
                }
            }
            item {
                FilaMenu(Icons.Rounded.History, Tono.Turquesa, "Historial", "Cada versión, y cómo volver a una.") {
                    nav.navigate("historial")
                }
            }
            item {
                FilaMenu(
                    Icons.Rounded.Calculate,
                    Tono.Coral,
                    "Calculadora de puntos",
                    "Cuánto se devuelve y quién lo paga.",
                ) {
                    nav.navigate("calculadora")
                }
            }
            if (!t.modoLocal)
                item {
                    FilaMenu(Icons.Rounded.Group, Tono.Cobalto, "Dueños y revisores", "Quién puede entrar aquí.") {
                        nav.navigate("equipo")
                    }
                }
            item {
                FilaMenu(Icons.AutoMirrored.Rounded.ListAlt, Tono.Turquesa, "Bitácora", "Quién hizo qué y cuándo.") {
                    nav.navigate("bitacora")
                }
            }
        }
        if (!t.modoLocal)
            item {
                TextButton(t.sesion::sale, Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Cerrar sesión de ${t.sesion.correo}")
                }
            }
    }
