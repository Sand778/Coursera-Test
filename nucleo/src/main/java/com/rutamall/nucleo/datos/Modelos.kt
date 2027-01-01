package com.rutamall.nucleo.datos

import java.text.Normalizer
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

val ZONA_PANAMA: ZoneId = ZoneId.of("America/Panama")

@Serializable data class Manifiesto(val schema: Int, val generated: String, val malls: List<ResumenMall>)

@Serializable
data class ResumenMall(
    val id: String,
    val name: String,
    val short: String,
    val color: String,
    val file: String,
    val sha256: String,
    val updated: String,
    val stores: Int,
    val floors: Int,
    val lat: Double,
    val lon: Double,
    val address: String = "",
    val blurb: String = "",
    val hours: List<List<Int>?> = emptyList(),
    val precision: Int = 1,
)

@Serializable
data class Mall(
    val schema: Int,
    val id: String,
    val name: String,
    val short: String,
    val color: String,
    val address: String = "",
    val phone: String = "",
    val web: String = "",
    val blurb: String = "",
    val hours: List<List<Int>?> = emptyList(),
    val precision: Int = 1,
    val lat0: Double,
    val lon0: Double,
    val kx: Double,
    val ky: Double,
    @SerialName("floors") val pisos: List<Piso>,
    @SerialName("nodes") val nodos: List<List<Double>>,
    @SerialName("edges") val tramos: List<List<Int>>,
    @SerialName("stores") val locales: List<Local>,
    @SerialName("pois") val servicios: List<Servicio>,
    @SerialName("zones") val zonas: Map<String, String> = emptyMap(),
) {
    fun piso(id: Int) = pisos.first { it.id == id }

    fun nombrePiso(id: Int) = pisos.firstOrNull { it.id == id }?.name ?: "Piso $id"

    /** GPS → metros dentro del plano (x este, y norte). */
    fun aMetros(lat: Double, lon: Double) = Punto((lon - lon0) * kx, (lat - lat0) * ky)

    fun aGps(p: Punto) = (lat0 + p.y / ky) to (lon0 + p.x / kx)

    val porId: Map<String, Local> by lazy { locales.associateBy { it.id } }
}

@Serializable
data class Piso(
    val id: Int,
    val name: String,
    val outline: List<Float>,
    val walk: List<Suelo>,
    val blocks: List<List<Float>>,
    val areas: List<AreaComida> = emptyList(),
    val labels: List<Rotulo> = emptyList(),
    val lines: List<LineaPasillo> = emptyList(),
)

@Serializable data class Suelo(val ext: List<Float>, val holes: List<List<Float>> = emptyList())

@Serializable data class AreaComida(val name: String, val x: Float, val y: Float, val poly: List<Float>)

@Serializable data class Rotulo(val name: String, val x: Float, val y: Float, val color: String = "")

@Serializable data class LineaPasillo(val name: String, val zone: String = "", val pts: List<Double>)

@Serializable
data class Local(
    val id: String,
    val name: String,
    @SerialName("floor") val piso: Int,
    val unit: String = "",
    val cat: String,
    val zone: String = "",
    val kiosk: Boolean = false,
    val conf: Int = 1,
    val url: String = "",
    val phone: String = "",
    val hours: List<List<Int>?>? = null,
    val x: Double,
    val y: Double,
    val lat: Double,
    val lon: Double,
    @SerialName("node") val nodo: Int,
    val poly: List<Float>,
    val alt: List<OtroAcceso> = emptyList(),
) {
    val categoria
        get() = Categoria.de(cat)
}

/** Tiendas ancla con entrada en más de un piso. */
@Serializable
data class OtroAcceso(
    @SerialName("floor") val piso: Int,
    val x: Double,
    val y: Double,
    @SerialName("node") val nodo: Int,
    val poly: List<Float>,
)

@Serializable
data class Servicio(
    val kind: String,
    @SerialName("floor") val piso: Int,
    val name: String,
    val x: Double,
    val y: Double,
    @SerialName("node") val nodo: Int,
    val conf: Int = 1,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
)

data class Punto(val x: Double, val y: Double) {
    fun distancia(o: Punto) = kotlin.math.hypot(x - o.x, y - o.y)
}

enum class Categoria(val clave: String, val titulo: String, val color: Long, val sinonimos: String) {
    COMIDA("comida", "Restaurantes", 0xFFF25F5C, "comida restaurante almuerzo cena hamburguesa pizza pollo sushi food"),
    CAFE("cafe", "Café y postres", 0xFFB9783F, "cafe postre helado dulce panaderia chocolate donas"),
    MODA("moda", "Ropa", 0xFFE84A8A, "ropa moda camisa vestido pantalon jeans boutique"),
    CALZADO("calzado", "Zapatos", 0xFFEF7F2D, "zapatos calzado zapatillas tenis botas maletas"),
    DEPORTES("deportes", "Deportes", 0xFF2FAE66, "deporte gimnasio gym ejercicio futbol"),
    TECNOLOGIA("tecnologia", "Tecnología", 0xFF3B82F6, "celular telefono computadora tecnologia electronica audifonos"),
    BELLEZA("belleza", "Belleza", 0xFFB65CE0, "belleza perfume maquillaje salon unas spa cosmeticos"),
    JOYERIA("joyeria", "Joyería", 0xFFD9A400, "joyeria reloj anillo oro plata"),
    ACCESORIOS("accesorios", "Accesorios y ópticas", 0xFFE2A21B, "accesorios lentes optica bolsos carteras"),
    DEPARTAMENTOS("departamentos", "Tiendas por departamento", 0xFF6366E8, "departamentos almacen variedades"),
    HOGAR(
        "hogar",
        "Hogar y ferretería",
        0xFF7FB800,
        "hogar ferreteria herramientas muebles decoracion cocina construccion",
    ),
    SUPERMERCADO("supermercado", "Supermercado", 0xFF10A37F, "supermercado mercado viveres abarrotes"),
    NINOS("ninos", "Niños y juguetes", 0xFFFF6B6B, "ninos juguetes bebe infantil"),
    ENTRETENIMIENTO(
        "entretenimiento",
        "Diversión y cine",
        0xFF8B5CF6,
        "cine diversion juegos boliche entretenimiento peliculas",
    ),
    SALUD("salud", "Salud", 0xFF14B8A6, "salud farmacia clinica dentista medico vitaminas"),
    BANCOS("bancos", "Bancos y dinero", 0xFF64748B, "banco cajero dinero atm remesas"),
    SERVICIOS("servicios", "Servicios", 0xFF7A8CA5, "servicios viajes hotel tintoreria"),
    REGALOS("regalos", "Regalos y libros", 0xFFF472A0, "regalos libros libreria flores fiesta tarjetas"),
    AUTOMOTRIZ("automotriz", "Autos", 0xFF6B7280, "auto carro motos lavado"),
    MASCOTAS("mascotas", "Mascotas", 0xFF65B741, "mascotas perro gato veterinaria");

    companion object {
        private val m = entries.associateBy { it.clave }

        fun de(c: String) = m[c] ?: SERVICIOS
    }
}

/** Minúsculas, sin acentos ni signos: "Leños & Carbón" → "lenos carbon". */
fun String.normalizado(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()
        .replace(Regex("['’`´.]"), "")
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()

/** Estado de apertura según la hora de Panamá. */
data class Apertura(val abierto: Boolean, val texto: String)

fun apertura(horario: List<List<Int>?>, ahora: ZonedDateTime = ZonedDateTime.now(ZONA_PANAMA)): Apertura? {
    if (horario.size != 7) return null
    val dia = ahora.dayOfWeek.value - 1
    val min = ahora.hour * 60 + ahora.minute
    val hoy = horario[dia]
    if (hoy != null && min in hoy[0] until hoy[1]) {
        val quedan = hoy[1] - min
        return Apertura(
            true,
            if (quedan <= 60) "Abierto · cierra en $quedan min" else "Abierto · cierra ${hora(hoy[1])}",
        )
    }
    if (hoy != null && min < hoy[0]) return Apertura(false, "Cerrado · abre ${hora(hoy[0])}")
    for (i in 1..7) horario[(dia + i) % 7]?.let { h ->
        val cuando = if (i == 1) "mañana" else DIAS[(dia + i) % 7].lowercase()
        return Apertura(false, "Cerrado · abre $cuando ${hora(h[0])}")
    }
    return Apertura(false, "Cerrado")
}

val DIAS = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")

fun hora(min: Int): String {
    val h = min / 60
    val m = min % 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    return if (m == 0) "$h12 ${if (h < 12) "a. m." else "p. m."}"
    else "$h12:%02d ${if (h < 12) "a. m." else "p. m."}".format(m)
}

/** Agrupa días consecutivos con el mismo horario: "Lunes a sábado 10 a. m. – 8 p. m." */
fun horarioTexto(h: List<List<Int>?>): List<Pair<String, String>> {
    if (h.size != 7) return emptyList()
    val out = mutableListOf<Pair<String, String>>()
    var i = 0
    while (i < 7) {
        var j = i
        while (j + 1 < 7 && h[j + 1] == h[i]) j++
        val dias = if (i == j) DIAS[i] else "${DIAS[i]} a ${DIAS[j].lowercase()}"
        out += dias to (h[i]?.let { "${hora(it[0])} – ${hora(it[1])}" } ?: "Cerrado")
        i = j + 1
    }
    return out
}
