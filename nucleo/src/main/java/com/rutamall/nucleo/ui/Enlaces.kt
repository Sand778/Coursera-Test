package com.rutamall.nucleo.ui

import android.net.Uri
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.rutamall.nucleo.Piezas
import com.rutamall.nucleo.R
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.lugar
import com.rutamall.nucleo.medicion.Evento
import com.rutamall.nucleo.rutas.Aqui
import com.rutamall.nucleo.servidor.ErrorServidor
import com.rutamall.nucleo.textos.txt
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
            if (abreMall(z, nav, mall)?.let { local in it.porId } == true) nav.navigate("local/$local")
        }
        // un letrero «Usted está aquí» leído con la cámara del teléfono
        "aqui" ->
            Aqui.de(u.toString())?.let { abrirAqui(z, nav, it) }
                ?: z.puente.avisa(txt(R.string.ruta_ese_codigo_no_es_de))
    }
}

/** Fija el punto de partida de un letrero y vuelve al inicio, que pregunta a dónde ir. */
internal suspend fun abrirAqui(z: Piezas, nav: NavHostController, aqui: Aqui) {
    if (Funcion.QR_UBICACION !in z.funciones.value) return
    val antes = z.ajustes.valor.value.mallId
    val mall = abreMall(z, nav, aqui.mall) ?: return z.puente.avisa(txt(R.string.inicio_no_conocemos_ese_mall))
    val punto = aqui.en(mall) ?: return z.puente.avisa(txt(R.string.ruta_no_conocemos_ese_punto_escribe))
    z.malls.origen = punto.lugar()
    z.medicion.anota(Evento.ESCANEO_QR, clave = punto.id)
    if (antes != null && antes != mall.id) z.puente.avisa(txt(R.string.inicio_ahora_estas_en, mall.name))
    nav.popBackStack(nav.graph.findStartDestination().id, inclusive = false)
    aqui.destino?.takeIf { it in mall.porId }?.let { nav.navigate("ruta/$it") }
}

/** Abre ese mall y espera a que esté listo. Nulo si no existe. */
private suspend fun abreMall(z: Piezas, nav: NavHostController, id: String): Mall? {
    if (z.mapas.manifiesto.value.malls.none { it.id == id }) return null
    z.malls.abrir(id)
    val a = z.malls.abierto.first { it?.mall?.id == id }
    nav.currentBackStackEntryFlow.first()
    return a?.mall
}
