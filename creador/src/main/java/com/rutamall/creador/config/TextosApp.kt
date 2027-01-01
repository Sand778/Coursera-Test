package com.rutamall.creador.config

import android.content.Context
import android.util.Xml
import com.rutamall.nucleo.datos.normalizado
import org.xmlpull.v1.XmlPullParser

/** Un texto de la app pública, para encontrarlo por lo que dice y no por su nombre. */
data class TextoApp(val clave: String, val texto: String) {
    private val huecos = HUECO.findAll(texto).map { it.value }.toSet()

    /** Por qué no sirve el cambio, o null. Los huecos como %1$s los llena la app con un nombre o un número. */
    fun problema(nuevo: String): String? {
        val hay = HUECO.findAll(nuevo).map { it.value }.toSet()
        val falta = huecos - hay
        val sobra = hay - huecos
        return when {
            nuevo.isBlank() -> "Escribe el texto nuevo."
            falta.isNotEmpty() -> "Falta ${falta.joinToString()}: ahí la app pone un nombre o un número."
            sobra.isNotEmpty() -> "Quita ${sobra.joinToString()}."
            huecos.isNotEmpty() && '%' in nuevo.replace(HUECO, "").replace("%%", "") -> "Escribe %% en vez de %."
            else -> null
        }
    }

    companion object {
        private val HUECO = Regex("%\\d\\$[sd]")

        fun todos(c: Context): List<TextoApp> = listOf("strings.xml", "textos_es.xml").flatMap { lee(c, it) }

        private fun lee(c: Context, archivo: String): List<TextoApp> =
            c.assets.open("textos/$archivo").use { f ->
                val p = Xml.newPullParser().apply { setInput(f, null) }
                buildList {
                    while (p.next() != XmlPullParser.END_DOCUMENT) {
                        if (p.eventType != XmlPullParser.START_TAG || p.name != "string") continue
                        val clave = p.getAttributeValue(null, "name")
                        add(TextoApp(clave, p.nextText().replace("\\n", " ").replace("\\'", "'").replace("\\\"", "\"")))
                    }
                }
            }

        fun List<TextoApp>.busca(t: String): List<TextoApp> {
            val palabras = t.normalizado().split(' ').filter { it.isNotEmpty() }
            if (palabras.isEmpty()) return emptyList()
            return filter { x -> x.texto.normalizado().let { n -> palabras.all { it in n } } }
                .sortedBy { it.texto.length }
        }
    }
}
