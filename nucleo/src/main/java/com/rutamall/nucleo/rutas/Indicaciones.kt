package com.rutamall.nucleo.rutas

import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.textos.txt

/** Las frases de una ruta. */
class Indicaciones(private val mall: Mall, private val ruta: Ruta) {
    /** Solo la maniobra, para leerla de un vistazo: la distancia va aparte. */
    fun corta(p: Paso): String =
        when (p.giro) {
            Giro.SALIDA ->
                if (p.metros < 2) txt(R.string.ruta_ya_estas_muy_cerca)
                else if (ruta.origen.nombre.startsWith("Entrada")) txt(R.string.ruta_entra)
                else txt(R.string.ruta_sigue_recto)
            Giro.RECTO -> txt(R.string.ruta_sigue_recto)
            Giro.DERECHA ->
                if (p.deEspaldas) txt(R.string.ruta_de_espaldas_derecha, ruta.origen.nombre)
                else txt(R.string.ruta_gira_a_la_derecha)
            Giro.IZQUIERDA ->
                if (p.deEspaldas) txt(R.string.ruta_de_espaldas_izquierda, ruta.origen.nombre)
                else txt(R.string.ruta_gira_a_la_izquierda)
            Giro.LEVE_DERECHA -> txt(R.string.ruta_mantente_a_la_derecha)
            Giro.LEVE_IZQUIERDA -> txt(R.string.ruta_mantente_a_la_izquierda)
            Giro.VUELTA -> txt(R.string.ruta_da_la_vuelta)
            Giro.ELEVADOR -> txt(R.string.ruta_toma_el_elevador_hasta, nuevo(p))
            Giro.ESCALERA_SUBE ->
                if (p.medio == Medio.ESCALERA_FIJA) txt(R.string.ruta_sube_las_escaleras_a, nuevo(p))
                else txt(R.string.ruta_sube_las_escaleras_electricas_a, nuevo(p))
            Giro.ESCALERA_BAJA ->
                if (p.medio == Medio.ESCALERA_FIJA) txt(R.string.ruta_baja_las_escaleras_a, nuevo(p))
                else txt(R.string.ruta_baja_las_escaleras_electricas_a, nuevo(p))
            Giro.LLEGADA ->
                when (ruta.lado) {
                    Giro.IZQUIERDA -> txt(R.string.ruta_llegaste_a_a_tu_izquierda, ruta.destino.nombre)
                    Giro.DERECHA -> txt(R.string.ruta_llegaste_a_a_tu_derecha, ruta.destino.nombre)
                    else -> txt(R.string.ruta_llegaste_a, ruta.destino.nombre)
                }
        }

    /** La indicación completa, para la lista de pasos y la voz. */
    fun completa(p: Paso): String {
        if (p.cambiaPiso || p.giro == Giro.LLEGADA || p.metros < 2) return corta(p)
        val camina = Rutas.redondea(p.metros)
        val por = p.pasillo?.let { conArticulo(it) }
        return if (por == null) txt(R.string.ruta_y_camina, corta(p), camina)
        else txt(R.string.ruta_y_camina_por, corta(p), camina, por)
    }

    fun detalle(p: Paso): String =
        when {
            p.cambiaPiso -> txt(R.string.ruta_confirma_cuando_estes_en, nuevo(p))
            p.giro == Giro.LLEGADA -> mall.nombrePiso(p.piso)
            p.referencia != null -> txt(R.string.ruta_pasaras_por, p.referencia)
            else -> ""
        }

    private fun nuevo(p: Paso) = mall.nombrePiso(p.pisoNuevo ?: p.piso)

    private fun conArticulo(n: String) =
        when {
            n.startsWith("Terrazas") -> txt(R.string.ruta_las_terrazas)
            listOf("Plaza", "Entrada", "Salida").any { n.startsWith(it) } -> txt(R.string.ruta_articulo_la, n)
            else -> txt(R.string.ruta_articulo_el, n)
        }
}
