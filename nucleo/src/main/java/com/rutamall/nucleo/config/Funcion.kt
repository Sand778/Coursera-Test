package com.rutamall.nucleo.config

/**
 * Cada función de la app que se puede encender o apagar desde la configuración.
 *
 * Casi todas comparten datos entre personas, así que sin servidor no tienen sentido para el público: lo que escribe
 * alguien se quedaría en su teléfono. Solo las que tienen `sinServidor` aparecen igual.
 */
enum class Funcion(val clave: String, val sinServidor: Boolean = false) {
    RESENAS("resenas"),
    PRECIOS("precios"),
    QR_UBICACION("qr_ubicacion", sinServidor = true),
    PROMOS("promos"),
    PUNTOS("puntos"),
    MEDICION("medicion"),
    FICHAS_FOTOS("fichas_fotos"),
    DESTACADOS("destacados"),
    ANUNCIOS("anuncios"),
    PARADA_SUGERIDA("parada_sugerida"),
    AVISOS_FAVORITOS("avisos_favoritos"),
    AVISOS_MALL("avisos_mall"),
    CAMPANAS("campanas"),
    EMPLEOS("empleos"),
    LOCALES_DISPONIBLES("locales_disponibles"),
    BENEFICIOS_BANCO("beneficios_banco");

    companion object {
        /** Las que se ven: encendidas y con dónde compartir sus datos. */
        fun visibles(c: Configuracion, compartido: Boolean): Set<Funcion> =
            entries.filter { c.funciones[it.clave] == true && (compartido || it.sinServidor) }.toSet()
    }
}
