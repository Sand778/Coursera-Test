package com.rutamall.nucleo.rutas

import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder

/** Lo que dice un QR «Usted está aquí»: `https://…?m=albrook&p=exit-1-1` o `rutamall://aqui?m=…&p=…`. */
data class Aqui(val mall: String, val punto: String) {
    companion object {
        fun de(texto: String): Aqui? {
            val u =
                try {
                    URI(texto.trim())
                } catch (_: URISyntaxException) {
                    return null
                }
            if (u.scheme != "https" && !(u.scheme == "rutamall" && u.host == "aqui")) return null
            val q =
                u.rawQuery
                    .orEmpty()
                    .split("&")
                    .filter { "=" in it }
                    .associate {
                        it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8")
                    }
            return Aqui(q["m"] ?: return null, q["p"] ?: return null)
        }
    }
}
