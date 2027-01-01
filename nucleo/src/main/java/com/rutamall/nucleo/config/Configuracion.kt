package com.rutamall.nucleo.config

import androidx.compose.foundation.layout.size
import com.rutamall.nucleo.puntos.ReglaPuntos
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

/** Lo que los dueños pueden cambiar sin instalar una versión nueva. Sale de `data/v1/config.json` o del servidor. */
@Serializable
data class Configuracion(
    val esquema: Int,
    val version: Int,
    val versionMinimaApp: Int,
    val funciones: Map<String, Boolean>,
    val puntos: ReglaPuntos,
    val planes: List<Plan>,
    val codigoUsadoCentavos: Long,
    val parteMallPct: Double,
    val limites: Limites,
    /** Dirección de la versión web. Vacía mientras no haya dominio. */
    val urlBase: String,
    /** Orden de las secciones del inicio. Las que no estén en la lista no salen. */
    val inicio: List<String>,
    /** Textos que reemplazan a los de la app, por el nombre que tienen en `strings.xml`. */
    val textos: Map<String, String>,
) {
    /** `promosMes`: cuántas ofertas puede publicar cada mes; nulo es sin límite. El primero es el de quien no paga. */
    @Serializable data class Plan(val id: String, val nombre: String, val centavosMes: Long, val promosMes: Int? = null)

    @Serializable
    data class Limites(
        val avisosLocalMes: Int,
        val avisosPersonaSemana: Int,
        val avisosHoraDesde: Int,
        val avisosHoraHasta: Int,
        val paradaDesvioMetros: Int,
        val aperturaDias: Int,
        val empleoDias: Int,
        /** Por debajo de esto un reporte no dice la cifra. */
        val minimoReporte: Int,
        val fotosPorLocal: Int,
    )

    /** Por qué no se puede usar, en palabras para los dueños; null si está bien. */
    fun problema(): String? =
        when {
            esquema != ESQUEMA -> "Este archivo es para otra versión de la app (esquema $esquema)."
            version < 1 -> "Falta el número de versión."
            puntos.puntosPorDolar !in 1..1_000 -> "Los puntos por dólar van de 1 a 1,000."
            puntos.puntosPorDolarDescuento !in 100..1_000_000 ->
                "Los puntos por $1 de descuento van de 100 a 1,000,000."
            puntos.devuelvePct > 50 -> "Con esa regla se devuelve más de la mitad de cada compra."
            puntos.cuponTopePorcentaje !in 1..100 -> "El tope del cupón va de 1 a 100 %."
            puntos.revisarDesdeCentavos < 0 -> "El monto que se revisa a mano no puede ser negativo."
            puntos.facturasPorDia !in 1..100 -> "Las facturas por día van de 1 a 100."
            puntos.aporteFondoPct !in 0.0..100.0 || puntos.comisionPct !in 0.0..100.0 || parteMallPct !in 0.0..100.0 ->
                "Los porcentajes van de 0 a 100."
            codigoUsadoCentavos < 0 || planes.any { it.centavosMes < 0 } -> "Los precios no pueden ser negativos."
            limites.avisosHoraDesde !in 0..23 || limites.avisosHoraHasta !in limites.avisosHoraDesde + 1..24 ->
                "El horario de los avisos no es válido."
            limites.minimoReporte < 10 -> "Un reporte no puede mostrar cifras de menos de 10."
            limites.fotosPorLocal !in 1..20 || limites.aperturaDias !in 1..90 || limites.empleoDias !in 1..90 ->
                "Hay un límite fuera de rango."
            planes.isEmpty() || planes.map { it.id }.toSet().size != planes.size ->
                "Cada plan necesita un nombre propio."
            urlBase.isNotEmpty() && !urlBase.startsWith("https://") -> "La dirección web debe empezar con https://"
            else -> null
        }

    companion object {
        const val ESQUEMA = 1

        @OptIn(ExperimentalSerializationApi::class)
        val json = Json {
            ignoreUnknownKeys = true
            namingStrategy = JsonNamingStrategy.SnakeCase
            prettyPrint = true
        }

        /**
         * Lee una configuración sobre otra completa: lo que falte se toma de la base. Lanza [SerializationException] si
         * no es válida.
         */
        fun leer(texto: String, base: String): Configuracion {
            val capa =
                json.parseToJsonElement(texto) as? JsonObject
                    ?: throw SerializationException("La configuración no es un objeto.")
            val c = json.decodeFromJsonElement<Configuracion>(mezcla(json.parseToJsonElement(base).jsonObject, capa))
            c.problema()?.let { throw SerializationException(it) }
            return c
        }

        private fun mezcla(a: JsonObject, b: JsonObject): JsonObject =
            JsonObject(
                a +
                    b.mapValues { (k, v) ->
                        (a[k] as? JsonObject)?.let { x -> (v as? JsonObject)?.let { mezcla(x, it) } } ?: v
                    }
            )
    }
}
