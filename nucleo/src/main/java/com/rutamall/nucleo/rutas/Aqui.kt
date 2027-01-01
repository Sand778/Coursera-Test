package com.rutamall.nucleo.rutas

import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Servicio
import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Lo que dice un letrero «Usted está aquí»: `https://…?m=albrook&p=exit-1-1` o `rutamall://aqui?m=…&p=…`. El QR de una
 * pantalla del mall trae además a dónde va la persona, en `a`.
 */
data class Aqui(val mall: String, val punto: String, val destino: String? = null) {
    /** Con dominio lo abre cualquier teléfono; sin dominio, solo la app. */
    fun enlace(urlBase: String): String {
        val base = urlBase.ifEmpty { "$ESQUEMA://$ANFITRION" }
        val datos = listOfNotNull("m" to mall, "p" to punto, destino?.let { "a" to it })
        return datos.joinToString("&", base + if ("?" in base) "&" else "?") { (k, v) ->
            "$k=${URLEncoder.encode(v, "UTF-8")}"
        }
    }

    /** El punto del letrero, si este es su mall y sigue en el mapa. */
    fun en(m: Mall): Servicio? = m.servicios.firstOrNull { m.id == mall && it.id == punto }

    companion object {
        private const val ESQUEMA = "rutamall"
        private const val ANFITRION = "aqui"

        fun de(texto: String): Aqui? {
            val u =
                try {
                    URI(texto.trim())
                } catch (_: URISyntaxException) {
                    return null
                }
            if (u.scheme != "https" && !(u.scheme == ESQUEMA && u.host == ANFITRION)) return null
            val q =
                u.rawQuery
                    .orEmpty()
                    .split("&")
                    .filter { "=" in it }
                    .associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }
            return Aqui(q["m"] ?: return null, q["p"] ?: return null, q["a"])
        }
    }
}
