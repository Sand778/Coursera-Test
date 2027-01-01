package com.rutamall.nucleo.config

import com.rutamall.nucleo.puntos.ReglaPuntos
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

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
    val urlBase: String = "",
    val inicio: List<String>,
    val textos: Map<String, String> = emptyMap(),
) {
    @Serializable data class Plan(val id: String, val nombre: String, val centavosMes: Long)

    companion object {
        @OptIn(ExperimentalSerializationApi::class)
        val json = Json {
            ignoreUnknownKeys = true
            namingStrategy = JsonNamingStrategy.SnakeCase
            prettyPrint = true
        }
    }
}
