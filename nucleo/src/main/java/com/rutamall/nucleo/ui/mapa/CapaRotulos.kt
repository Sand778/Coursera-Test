package com.rutamall.nucleo.ui.mapa

import android.graphics.Paint
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Piso
import com.rutamall.nucleo.datos.Servicio
import com.rutamall.nucleo.pantallas.ruta.icono
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.comun.animal
import com.rutamall.nucleo.ui.comun.colorHex
import com.rutamall.nucleo.ui.comun.colorServicio
import com.rutamall.nucleo.ui.comun.encima
import com.rutamall.nucleo.ui.comun.iconoServicio
import com.rutamall.nucleo.ui.tema.LocalColoresMapa
import com.rutamall.nucleo.ui.tema.Tono
import kotlin.math.*

/** Nombres y servicios. Su tamaño no cambia al acercar y ninguno tapa a otro. */
@Composable
internal fun CapaRotulos(
    mall: Mall,
    p: Piso,
    d: Dibujo,
    poi: List<Servicio>,
    camara: Camara,
    elegido: String?,
    filtro: Categoria?,
    servicio: String?,
    promos: Set<String>,
    pines: Set<String>,
) {
    val col = LocalColoresMapa.current
    val ctx = LocalContext.current
    val negrita = remember { runCatching { ResourcesCompat.getFont(ctx, R.font.figtree_700) }.getOrNull() }
    val letra = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = negrita
        }
    }
    val borde = remember {
        Paint(letra).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
    }
    val anchos = remember(mall) { HashMap<String, Float>() }
    val iconos =
        listOf("wc", "atm", "elevator", "escalator", "stairs", "exit", "info", "chapel").associateWith {
            rememberVectorPainter(iconoServicio(it))
        }
    val categorias = Categoria.entries.associateWith { rememberVectorPainter(it.icono) }
    val pin = rememberVectorPainter(iconoServicio(""))
    val salidasPrimero = remember(poi) { poi.sortedBy { if (it.kind == "exit") 0 else 1 } }

    Canvas(Modifier.fillMaxSize().graphicsLayer {}) {
        val z = camara.zoom.toFloat()
        val visible = Rect(Offset.Zero, size).inflate(40f)
        val sp = 11.5.dp.toPx()
        // rótulos: primero lo grande; se omite lo que chocaría
        val ocupado = ArrayList<Rect>()
        val lienzo = drawContext.canvas.nativeCanvas
        fun rotulo(t: String, x: Float, y: Float, tam: Float, c: Color, h: Color): Boolean {
            letra.textSize = tam
            val w =
                anchos.getOrPut(t) {
                    letra.textSize = 100f
                    letra.measureText(t).also { letra.textSize = tam }
                } * tam / 100f
            val r = Rect(x - w / 2 - 3, y - tam * .62f, x + w / 2 + 3, y + tam * .62f)
            if (ocupado.any { it.overlaps(r) }) return false
            ocupado += r
            borde.textSize = tam
            borde.strokeWidth = tam * .28f
            borde.color = h.toArgb()
            letra.color = c.toArgb()
            lienzo.drawText(t, x, y + tam * .35f, borde)
            lienzo.drawText(t, x, y + tam * .35f, letra)
            return true
        }
        fun chapa(s: Offset, icono: Painter, c: Color, r: Float) {
            insignia(s, icono, c, r, col.halo)
            ocupado += Rect(s, r + 3)
        }
        elegido
            ?.let { e -> d.formas.firstOrNull { it.local.id == e } }
            ?.let { f ->
                val s = camara.aPantalla(f.cx, f.cy)
                rotulo(f.local.name, s.x, s.y, sp * 1.25f, col.texto, col.halo)
            }
        // el destacado es más visible pero no se sale de su propio local: no tapa a los vecinos
        for (f in d.formas) {
            if (f.local.id !in pines || f.local.id == elegido || filtro != null && f.local.categoria != filtro) continue
            val r = min(sqrt(f.area) * z * .42f, 13.dp.toPx())
            val s = camara.aPantalla(f.cx, f.cy)
            if (r > 5.dp.toPx() && visible.contains(s)) chapa(s, categorias.getValue(f.local.categoria), Tono.Sol, r)
        }
        salidasPrimero.forEach { q ->
            val s = camara.aPantalla(q.x, q.y)
            val pedido = q.kind == servicio
            if (visible.contains(s) && (pedido || z > 1.35f || q.kind == "exit" && z > .7f)) {
                val r = (if (pedido) 14.dp else if (z > 2.4f) 10.dp else 8.dp).toPx()
                if (pedido || ocupado.none { (it.center - s).getDistance() < r * 1.7f })
                    chapa(s, iconos[q.kind] ?: pin, colorServicio(q.kind), r)
            }
        }
        if (mall.zonas.isNotEmpty() && z < 3.2f)
            p.labels.forEach { l ->
                val a = l.name.removePrefix("Pasillo ").removePrefix("Plaza ").removePrefix("Salida ")
                if (l.name.startsWith("Salida") || a == l.name) return@forEach
                val s = camara.aPantalla(l.x.toDouble(), l.y.toDouble())
                if (!visible.contains(s)) return@forEach
                val c = colorHex(l.color, Tono.Tinta)
                val tam = sp * .95f
                letra.textSize = tam
                val t = "${animal(a)} $a".trim()
                val w = letra.measureText(t) / 2 + 7.dp.toPx()
                val r = Rect(s.x - w, s.y - 10.dp.toPx(), s.x + w, s.y + 10.dp.toPx())
                if (ocupado.none { it.overlaps(r) }) {
                    ocupado += r
                    drawRoundRect(c, r.topLeft, r.size, androidx.compose.ui.geometry.CornerRadius(20f, 20f))
                    letra.color = c.encima().toArgb()
                    lienzo.drawText(t, s.x, s.y + tam * .35f, letra)
                }
            }
        for (f in d.formas) {
            if (f.local.id == elegido || filtro != null && f.local.categoria != filtro) continue
            val s = camara.aPantalla(f.cx, f.cy)
            if (!visible.contains(s)) continue
            val lado = sqrt(f.area) * z
            if (lado < 13.dp.toPx() && filtro == null) continue
            val n = f.local.name
            letra.textSize = 100f
            val w = anchos.getOrPut(n) { letra.measureText(n) } * sp / 100f
            val cabe = max(f.ancho * z, lado)
            if (w <= cabe * 1.12f || filtro != null && z > 1.6f || z > 11f) {
                if (rotulo(n, s.x, s.y, if (f.area > 700) sp * 1.15f else sp, col.texto, col.halo)) {
                    if (f.local.id in promos) estrella(s + Offset(0f, -13.dp.toPx()))
                    continue
                }
            }
            if (lado > 17.dp.toPx() && !f.alterna) {
                val t = 13.dp.toPx()
                if (ocupado.none { it.contains(s) })
                    translate(s.x - t / 2, s.y - t / 2) {
                        with(categorias.getValue(f.local.categoria)) {
                            draw(
                                Size(t, t),
                                colorFilter =
                                    ColorFilter.tint(
                                        if (col === com.rutamall.nucleo.ui.tema.MapaOscuro) Color.White
                                        else Tono.Tinta.copy(alpha = .72f)
                                    ),
                            )
                        }
                    }
            }
            if (f.local.id in promos) estrella(s + Offset(0f, -13.dp.toPx()))
        }
    }
}
