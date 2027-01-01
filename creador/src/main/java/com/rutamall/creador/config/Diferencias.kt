package com.rutamall.creador.config

import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.config.Funcion
import com.rutamall.nucleo.puntos.dolares
import com.rutamall.nucleo.puntos.miles

/** Cómo se llama cada función en palabras, y qué hace encenderla. */
val Funcion.nombre: Pair<String, String>
    get() =
        when (this) {
            Funcion.RESENAS -> "Reseñas y comentarios" to "Las personas opinan de cada local."
            Funcion.PRECIOS -> "Precios" to "Lista de precios y gasto promedio por local."
            Funcion.QR_UBICACION -> "QR «Usted está aquí»" to "Escanear un letrero fija el punto de partida."
            Funcion.PROMOS -> "Ofertas" to "Pestaña de ofertas y códigos que se validan en caja."
            Funcion.PUNTOS -> "Puntos" to "Registrar facturas, ganar puntos y canjearlos."
            Funcion.MEDICION -> "Medición anónima" to "Cuenta visitas y rutas, solo de quien acepte."
            Funcion.FICHAS_FOTOS -> "Ficha con fotos" to "Descripción, WhatsApp, logo y fotos que sube el local."
            Funcion.DESTACADOS -> "Destacados" to "Primer lugar en la categoría y pin más visible."
            Funcion.ANUNCIOS -> "Anuncios" to "Anuncio de inicio y patrocinios, marcados como Anuncio."
            Funcion.PARADA_SUGERIDA -> "Parada sugerida" to "Propone un local aliado que queda de paso."
            Funcion.AVISOS_FAVORITOS -> "Avisos de favoritos" to "Notifica ofertas de los locales guardados."
            Funcion.AVISOS_MALL -> "Avisos del mall" to "Eventos, cierres y horarios especiales."
            Funcion.CAMPANAS -> "Campañas" to "Registrar facturas para participar en una promoción."
            Funcion.EMPLEOS -> "Empleos" to "Vacantes que publican los locales."
            Funcion.LOCALES_DISPONIBLES -> "Locales disponibles" to "Espacios en alquiler dentro del mall."
            Funcion.BENEFICIOS_BANCO -> "Beneficios de bancos" to "Descuentos por pagar con cierta tarjeta."
        }

/** Las secciones del inicio, en palabras. */
val SECCIONES_INICIO =
    mapOf(
        "buscador" to "Buscador",
        "atajos" to "Atajos: baños, cajeros, elevadores y auto",
        "avisos" to "Avisos del mall",
        "anuncio" to "Anuncio de la semana",
        "ofertas" to "Ofertas",
        "categorias" to "Categorías",
        "favoritos" to "Favoritos",
        "recientes" to "Vistos hace poco",
        "mall" to "Más en el mall: empleos, campañas y locales disponibles",
    )

data class Diferencia(val que: String, val antes: String, val despues: String)

/** Qué cambia entre dos configuraciones, dicho para los dueños. */
fun diferencias(a: Configuracion, b: Configuracion): List<Diferencia> = buildList {
    fun mira(que: String, x: Any?, y: Any?) {
        if (x != y) add(Diferencia(que, x.toString(), y.toString()))
    }
    fun enciende(v: Boolean?) = if (v == true) "Encendida" else "Apagada"
    for (k in a.funciones.keys + b.funciones.keys) {
        val n = Funcion.entries.firstOrNull { it.clave == k }?.nombre?.first ?: k
        mira(n, enciende(a.funciones[k]), enciende(b.funciones[k]))
    }
    fun si(v: Boolean) = if (v) "Sí" else "No"
    val p = a.puntos
    val n = b.puntos
    mira("Puntos por cada dólar", miles(p.puntosPorDolar.toLong()), miles(n.puntosPorDolar.toLong()))
    mira(
        "Puntos para $1 de descuento",
        miles(p.puntosPorDolarDescuento.toLong()),
        miles(n.puntosPorDolarDescuento.toLong()),
    )
    mira("Solo suman las tiendas aliadas", si(p.soloAliados), si(n.soloAliados))
    mira("Tope de cada cupón", pct(p.cuponTopePorcentaje), pct(n.cuponTopePorcentaje))
    mira("El cupón no descuenta más que sus puntos", si(p.cuponTopePorValor), si(n.cuponTopePorValor))
    mira("Aprobar facturas sin revisión", si(p.autoAprobar), si(n.autoAprobar))
    mira("Revisar a mano desde", dolares(p.revisarDesdeCentavos), dolares(n.revisarDesdeCentavos))
    mira("Facturas por día", p.facturasPorDia, n.facturasPorDia)
    mira("Aporte de la tienda al fondo", pct(p.aporteFondoPct), pct(n.aporteFondoPct))
    mira("Comisión de la app", pct(p.comisionPct), pct(n.comisionPct))
    mira("Cobro por código usado", dolares(a.codigoUsadoCentavos), dolares(b.codigoUsadoCentavos))
    mira("Parte del mall", pct(a.parteMallPct), pct(b.parteMallPct))
    for (id in (a.planes + b.planes).map { it.id }.distinct()) {
        fun di(c: Configuracion) =
            c.planes
                .firstOrNull { it.id == id }
                ?.let {
                    "${it.nombre}, ${dolares(it.centavosMes)} al mes, ${ofertas(it.promosMes)}"
                } ?: "No existe"
        mira("Plan ${(b.planes + a.planes).first { it.id == id }.nombre}", di(a), di(b))
    }
    LIMITES.forEach { (n, lee) -> mira(n, lee(a.limites), lee(b.limites)) }
    mira("Dirección web", a.urlBase.ifEmpty { "Sin dominio" }, b.urlBase.ifEmpty { "Sin dominio" })
    fun orden(c: Configuracion) = c.inicio.joinToString(", ") { SECCIONES_INICIO[it]?.substringBefore(":") ?: it }
    mira("Orden del inicio", orden(a), orden(b))
    for (k in (a.textos.keys + b.textos.keys).sorted()) mira(
        "Texto «$k»",
        a.textos[k] ?: "El de la app",
        b.textos[k] ?: "El de la app",
    )
    mira("Versión mínima de la app", a.versionMinimaApp, b.versionMinimaApp)
}

private fun ofertas(n: Int?) =
    when (n) {
        null -> "ofertas sin límite"
        1 -> "1 oferta al mes"
        else -> "$n ofertas al mes"
    }

private val LIMITES =
    listOf<Pair<String, (Configuracion.Limites) -> Int>>(
        "Avisos por local al mes" to { it.avisosLocalMes },
        "Avisos por persona a la semana" to { it.avisosPersonaSemana },
        "Avisos desde las" to { it.avisosHoraDesde },
        "Avisos hasta las" to { it.avisosHoraHasta },
        "Desvío de la parada sugerida, en metros" to { it.paradaDesvioMetros },
        "Días del paquete de apertura" to { it.aperturaDias },
        "Días de un empleo" to { it.empleoDias },
        "Mínimo para mostrar una cifra" to { it.minimoReporte },
        "Fotos por local" to { it.fotosPorLocal },
    )

fun pct(v: Number) = "%s %%".format(v.toString().removeSuffix(".0").replace('.', ','))
