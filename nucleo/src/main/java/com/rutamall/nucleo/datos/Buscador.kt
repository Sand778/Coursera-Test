package com.rutamall.nucleo.datos

/** Búsqueda tolerante: ignora acentos, encuentra trozos ("contento" → Tacontento) y perdona errores de tecleo. */
class Buscador(locales: List<Local>) {
    private class Ficha(
        val l: Local,
        val nombre: String,
        val junto: String,
        val palabras: List<String>,
        val extra: String,
    )

    private val fichas = locales.map { l ->
        val n = l.name.normalizado()
        Ficha(
            l,
            n,
            n.replace(" ", ""),
            n.split(" "),
            listOf(
                    l.categoria.titulo.normalizado(),
                    l.categoria.nombre.normalizado(),
                    l.categoria.sinonimos,
                    l.zone.normalizado(),
                    l.unit.normalizado(),
                    l.unit.normalizado().replace(" ", ""),
                )
                .joinToString(" "),
        )
    }

    fun buscar(texto: String, categoria: Categoria? = null, piso: Int? = null, limite: Int = 80): List<Local> {
        val q = texto.normalizado()
        val base = fichas.filter {
            (categoria == null || it.l.categoria == categoria) && (piso == null || it.l.piso == piso)
        }
        if (q.isEmpty()) return base.sortedBy { it.nombre }.map { it.l }.take(limite)
        val junto = q.replace(" ", "")
        val partes = q.split(" ")
        return base
            .mapNotNull { f -> puntaje(f, q, junto, partes)?.let { it to f } }
            .sortedWith(compareBy({ it.first }, { it.second.nombre.length }, { it.second.nombre }))
            .take(limite)
            .map { it.second.l }
    }

    private fun puntaje(f: Ficha, q: String, junto: String, partes: List<String>): Int? =
        when {
            f.nombre == q || f.junto == junto -> 0
            f.nombre.startsWith(q) || f.junto.startsWith(junto) -> 1
            f.palabras.any { it.startsWith(q) } -> 2
            f.junto.contains(junto) && junto.length >= 2 -> 3
            partes.all { p -> f.nombre.contains(p) } -> 4
            junto.length >= 4 &&
                (distancia(junto, f.junto, 2) <= tolerancia(junto) ||
                    f.palabras.any { it.length >= 4 && distancia(junto, it, 2) <= tolerancia(junto) }) -> 5
            partes.all { p -> p.length >= 3 && (f.extra.contains(p) || f.nombre.contains(p)) } -> 6
            else -> null
        }

    private fun tolerancia(s: String) = if (s.length >= 7) 2 else 1

    private fun distancia(a: String, b: String, tope: Int): Int {
        if (kotlin.math.abs(a.length - b.length) > tope) return tope + 1
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) cur[j] =
                minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }
}
