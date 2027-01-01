package com.rutamall.nucleo.rutas

import com.rutamall.nucleo.datos.Mall

/** Las frases de una ruta. */
class Indicaciones(private val mall: Mall, private val ruta: Ruta) {
    /** Solo la maniobra, para leerla de un vistazo: la distancia va aparte. */
    fun corta(p: Paso): String =
        when (p.giro) {
            Giro.SALIDA ->
                if (p.metros < 2) "Ya estás muy cerca"
                else if (ruta.origen.nombre.startsWith("Entrada")) "Entra" else "Sigue recto"
            Giro.RECTO -> "Sigue recto"
            Giro.DERECHA ->
                if (p.deEspaldas) "Con ${ruta.origen.nombre} a tu espalda, ve a la derecha" else "Gira a la derecha"
            Giro.IZQUIERDA ->
                if (p.deEspaldas) "Con ${ruta.origen.nombre} a tu espalda, ve a la izquierda" else "Gira a la izquierda"
            Giro.LEVE_DERECHA -> "Mantente a la derecha"
            Giro.LEVE_IZQUIERDA -> "Mantente a la izquierda"
            Giro.VUELTA -> "Da la vuelta"
            Giro.ELEVADOR -> "Toma el elevador hasta ${nuevo(p)}"
            Giro.ESCALERA_SUBE ->
                if (p.medio == Medio.ESCALERA_FIJA) "Sube las escaleras a ${nuevo(p)}"
                else "Sube las escaleras eléctricas a ${nuevo(p)}"
            Giro.ESCALERA_BAJA ->
                if (p.medio == Medio.ESCALERA_FIJA) "Baja las escaleras a ${nuevo(p)}"
                else "Baja las escaleras eléctricas a ${nuevo(p)}"
            Giro.LLEGADA ->
                when (ruta.lado) {
                    Giro.IZQUIERDA -> "Llegaste a ${ruta.destino.nombre}, a tu izquierda"
                    Giro.DERECHA -> "Llegaste a ${ruta.destino.nombre}, a tu derecha"
                    else -> "Llegaste a ${ruta.destino.nombre}"
                }
        }

    /** La indicación completa, para la lista de pasos y la voz. */
    fun completa(p: Paso): String {
        if (p.cambiaPiso || p.giro == Giro.LLEGADA || p.metros < 2) return corta(p)
        val camina = Rutas.redondea(p.metros)
        val por = p.pasillo?.let { conArticulo(it) }
        return if (por == null) "${corta(p)} y camina $camina" else "${corta(p)} y camina $camina por $por"
    }

    fun detalle(p: Paso): String =
        when {
            p.cambiaPiso -> "Confirma cuando estés en ${nuevo(p)}"
            p.giro == Giro.LLEGADA -> mall.nombrePiso(p.piso)
            p.referencia != null -> "Pasarás por ${p.referencia}"
            else -> ""
        }

    private fun nuevo(p: Paso) = mall.nombrePiso(p.pisoNuevo ?: p.piso)

    private fun conArticulo(n: String) =
        when {
            n.startsWith("Terrazas") -> "las terrazas"
            listOf("Plaza", "Entrada", "Salida").any { n.startsWith(it) } -> "la $n"
            else -> "el $n"
        }
}
