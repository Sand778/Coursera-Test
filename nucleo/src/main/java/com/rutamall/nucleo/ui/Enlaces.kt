package com.rutamall.nucleo.ui

import android.net.Uri
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.servidor.ErrorServidor
import kotlinx.coroutines.flow.first

/** Abre lo que pide un enlace. Cualquiera puede escribir uno: lo que no existe se ignora. */
internal suspend fun abrirEnlace(z: Piezas, nav: NavHostController, u: Uri) {
    when (u.host) {
        "entrar" ->
            try {
                z.cuentas.completarSocial(u)
            } catch (e: ErrorServidor) {
                z.puente.avisa(e.message.orEmpty())
            }
        // llega al tocar un aviso de un local favorito
        "local" -> {
            val mall = u.getQueryParameter("m") ?: return
            val local = u.lastPathSegment ?: return
            if (abreMall(z, nav, mall, local)) nav.navigate("local/$local")
        }
    }
}

/** Espera a que ese mall esté abierto y dice si tiene el local. */
private suspend fun abreMall(z: Piezas, nav: NavHostController, mall: String, local: String): Boolean {
    if (z.mapas.manifiesto.value.malls.none { it.id == mall }) return false
    z.malls.abrir(mall)
    val a = z.malls.abierto.first { it?.mall?.id == mall }
    nav.currentBackStackEntryFlow.first()
    return a != null && local in a.mall.porId
}
