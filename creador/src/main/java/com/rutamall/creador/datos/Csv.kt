package com.rutamall.creador.datos

/** Una hoja de cálculo sencilla. La marca del comienzo es para que Excel reconozca los acentos. */
fun hojaCsv(filas: List<List<Any?>>): String =
    filas.joinToString("", "\uFEFF") { f -> f.joinToString(",") { celda(it?.toString().orEmpty()) } + "\r\n" }

/** Una celda que empieza con = + - o @ se ejecutaría como fórmula al abrir el archivo. */
private fun celda(t: String): String {
    val seguro = if (t.firstOrNull() in "=+-@\t\r".toList()) "'$t" else t
    return "\"" + seguro.replace("\"", "\"\"") + "\""
}
