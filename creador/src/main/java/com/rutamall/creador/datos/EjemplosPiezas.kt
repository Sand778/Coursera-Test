package com.rutamall.creador.datos

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.core.graphics.createBitmap
import com.rutamall.creador.pantallas.comercial.titulo
import com.rutamall.creador.pantallas.malls.estado
import com.rutamall.creador.pantallas.pruebas.color
import com.rutamall.nucleo.datos.Campana
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.ConsultasPiezas
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.EventoDia
import com.rutamall.nucleo.datos.FichaLocal
import com.rutamall.nucleo.datos.FotoLocal
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Publica
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.Revision
import com.rutamall.nucleo.datos.TipoEspacio
import com.rutamall.nucleo.datos.TipoPublicacion
import com.rutamall.nucleo.datos.ZONA_PANAMA
import com.rutamall.nucleo.medicion.Evento
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import kotlin.random.Random

/** Una muestra de cada pieza que se vende o se publica. Todo sale con la etiqueta EJEMPLO y vence solo. */
object EjemplosPiezas {
    suspend fun cargar(p: ConsultasPiezas, imagenes: Imagenes, mall: Mall, hoy: LocalDate) {
        val r = Random(mall.id.hashCode())
        val l = mall.locales.filter { !it.kiosk && it.conf > 1 }.ifEmpty { mall.locales }.shuffled(r)
        val fechas = Fechas(hoy.minusDays(2).toString(), hoy.plusDays(25).toString())
        p.guardaEspacios(espacios(mall, l, fechas))
        imagenes.guardar(
            Imagenes.deAnuncio("demo-e-inicio-${mall.id}"),
            dibujo("Foto de ejemplo", 0xFFF25F5C, 1200, 545),
        )
        p.guardaPublicaciones(publicaciones(mall, l, fechas))
        p.guardaCampanas(listOf(campana(mall, fechas)))
        fichas(p, imagenes, mall, l.take(6), hoy)
        p.guardaEventos(eventos(mall, l, hoy, r))
    }

    private class Fechas(val desde: String, val hasta: String)

    private fun espacios(mall: Mall, l: List<Local>, f: Fechas): List<Espacio> {
        fun e(tipo: TipoEspacio, clave: String, local: Local?, titulo: String, texto: String = "") =
            Espacio(
                "demo-e-${tipo.name.lowercase()}-${mall.id}${if (tipo == TipoEspacio.INICIO) "" else "-$clave"}",
                mall.id,
                tipo,
                clave,
                local?.id,
                titulo.take(60),
                texto,
                imagen = tipo == TipoEspacio.INICIO,
                desde = f.desde,
                hasta = f.hasta,
                estado = Publica.PUBLICADO,
                demo = true,
            )
        fun de(tipo: TipoEspacio, x: Local) = e(tipo, x.id, x, x.name)
        val primeros = listOf(Categoria.COMIDA, Categoria.MODA).mapNotNull { c -> l.firstOrNull { it.categoria == c } }
        return listOf(
            e(
                TipoEspacio.INICIO,
                "",
                l.first(),
                "Así se verá el anuncio de la semana",
                "Un título corto, una línea y una imagen.",
            ),
            e(TipoEspacio.PATROCINIO, Categoria.COMIDA.name, null, "Marca de ejemplo"),
            e(TipoEspacio.SERVICIO, "atm", null, "Banco de ejemplo"),
            e(TipoEspacio.SERVICIO, "auto", null, "Seguro de ejemplo"),
        ) +
            primeros.map { e(TipoEspacio.CATEGORIA, it.categoria.name, it, it.name) } +
            l.take(3).map { de(TipoEspacio.PIN, it) } +
            l.drop(3).take(2).map { de(TipoEspacio.NUEVO, it) } +
            // varias, para que alguna quede de paso en casi cualquier ruta
            l.drop(5).take(mall.locales.size / 8).map { de(TipoEspacio.PARADA, it) }
    }

    private fun publicaciones(mall: Mall, l: List<Local>, f: Fechas): List<Publicacion> {
        fun p(n: String, tipo: TipoPublicacion, titulo: String, detalle: String, local: Local? = null) =
            Publicacion(
                "demo-u-$n-${mall.id}",
                mall.id,
                tipo,
                local?.id,
                titulo,
                detalle,
                desde = f.desde,
                hasta = f.hasta,
                estado = Publica.PUBLICADO,
                demo = true,
            )
        fun libre(n: String, metros: Int, cerca: Local) =
            p(n, TipoPublicacion.DISPONIBLE, "Local de muestra $n", "Espacio inventado para ver cómo queda.")
                .copy(metros = metros, piso = cerca.piso, x = cerca.x, y = cerca.y, contacto = "Contacto de ejemplo")
        return listOf(
            p("aviso", TipoPublicacion.AVISO, "Horario especial de muestra", "Así se verá un aviso del mall."),
            p("empleo1", TipoPublicacion.EMPLEO, "Cajero a medio tiempo", "Requisitos de muestra.", l[0])
                .copy(contacto = "Contacto de ejemplo"),
            p("empleo2", TipoPublicacion.EMPLEO, "Vendedor", "Requisitos de muestra.", l[1])
                .copy(contacto = "Contacto de ejemplo"),
            libre("A", 45, l[l.size / 2]),
            libre("B", 120, l[l.size / 3]),
            p(
                    "banco",
                    TipoPublicacion.BENEFICIO,
                    "10 % los martes",
                    "Con una tarjeta de ejemplo. Condiciones de muestra.",
                )
                .copy(locales = l.take(4).joinToString(",") { it.id }, pagado = true),
            p("fav", TipoPublicacion.FAVORITOS, "Llegó la temporada", "Así se leerá un aviso de ${l[0].name}.", l[0])
                .copy(pagado = true),
        )
    }

    private fun campana(mall: Mall, f: Fechas) =
        Campana(
            "demo-k-${mall.id}",
            mall.id,
            "Campaña de muestra",
            "Aquí van los premios y las reglas que entregue el mall.",
            f.desde,
            f.hasta,
            centavosBoleto = 2_000,
            permiso = "EJEMPLO, sin validez",
            autorizada = true,
            estado = Publica.PUBLICADO,
            demo = true,
        )

    private suspend fun fichas(p: ConsultasPiezas, imagenes: Imagenes, mall: Mall, l: List<Local>, hoy: LocalDate) {
        val t = hoy.atStartOfDay(ZONA_PANAMA).toInstant().toEpochMilli()
        p.guardaFichas(
            l.map {
                FichaLocal(
                    it.id,
                    mall.id,
                    "Descripción de muestra. Aquí ${it.name} cuenta qué vende y qué lo hace distinto.",
                    estado = Revision.APROBADA,
                    fecha = t,
                    demo = true,
                )
            }
        )
        val fotos = l.flatMap { x ->
            (0..2).map { n ->
                FotoLocal("demo-f-${x.id}-$n", x.id, mall.id, n == 0, n, Revision.APROBADA, t, true)
            }
        }
        fotos.forEach { f ->
            val color = mall.porId.getValue(f.localId).categoria.color
            val jpg = if (f.logo) dibujo("Logo", color, 256, 256) else dibujo("Foto de ejemplo", color, 960, 640)
            imagenes.guardar(Imagenes.deFoto(f), jpg)
        }
        p.guardaFotos(fotos)
    }

    /** Visitas inventadas de los últimos dos meses, para ver los reportes con algo. */
    private fun eventos(mall: Mall, l: List<Local>, hoy: LocalDate, r: Random): List<EventoDia> {
        val sin = listOf("veterinaria", "libros usados", "cambio de moneda", "pinturas")
        val horas = listOf(10 to 3, 11 to 5, 12 to 9, 13 to 10, 14 to 7, 15 to 6, 16 to 7, 17 to 9, 18 to 11, 19 to 8)
        return (0..60 step 4).flatMap { atras ->
            val dia = hoy.minusDays(atras.toLong()).toString()
            fun e(t: Evento, n: Int, local: String = "", clave: String = "") =
                EventoDia(dia, mall.id, t.name, local, clave, n.coerceAtLeast(1))
            l.take(14).flatMapIndexed { i, x ->
                val n = (28 - i * 2) + r.nextInt(6)
                listOf(
                    e(Evento.VIO_LOCAL, n, x.id),
                    e(Evento.BUSCO, n / 2, x.id),
                    e(Evento.PIDIO_RUTA, n / 3, x.id),
                    e(Evento.LLEGO, n / 5, x.id),
                )
            } +
                Categoria.entries.take(8).mapIndexed { i, c -> e(Evento.BUSCO_CATEGORIA, 18 - i * 2, clave = c.name) } +
                sin.mapIndexed { i, s -> e(Evento.BUSCO_SIN, 4 - i, clave = s) } +
                horas.map { (h, n) -> e(Evento.HORA, n * 3 + r.nextInt(5), clave = "%02d".format(h)) }
        }
    }

    /** Un fondo de color que dice lo que es: nunca una foto que parezca de verdad. */
    private fun dibujo(texto: String, color: Long, ancho: Int, alto: Int): ByteArray {
        val b = createBitmap(ancho, alto)
        val k = Canvas(b)
        k.drawColor(color.toInt())
        val tinta = Paint(Paint.ANTI_ALIAS_FLAG)
        tinta.color = 0x33FFFFFF
        k.drawCircle(ancho * .82f, alto * .2f, alto * .45f, tinta)
        k.drawCircle(ancho * .1f, alto * .95f, alto * .3f, tinta)
        tinta.color = 0xFF1B1B1F.toInt()
        tinta.textAlign = Paint.Align.CENTER
        tinta.textSize = alto / 9f
        k.drawText(texto, ancho / 2f, alto / 2f + tinta.textSize / 3, tinta)
        return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
    }
}
