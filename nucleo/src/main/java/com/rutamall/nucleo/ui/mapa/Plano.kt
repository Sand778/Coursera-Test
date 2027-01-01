package com.rutamall.nucleo.ui.mapa

import android.graphics.Paint
import androidx.compose.animation.core.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.datos.Categoria
import com.rutamall.nucleo.datos.Local
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.Servicio
import com.rutamall.nucleo.pantallas.ruta.icono
import com.rutamall.nucleo.rutas.Ruta
import com.rutamall.nucleo.textos.txt
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.comun.animal
import com.rutamall.nucleo.ui.comun.colorHex
import com.rutamall.nucleo.ui.comun.colorServicio
import com.rutamall.nucleo.ui.comun.encima
import com.rutamall.nucleo.ui.comun.iconoServicio
import com.rutamall.nucleo.ui.comun.sinMovimiento
import com.rutamall.nucleo.ui.comun.tinte
import com.rutamall.nucleo.ui.tema.LocalColoresMapa
import com.rutamall.nucleo.ui.tema.Tono
import kotlin.math.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot

data class Yo(val piso: Int, val x: Double, val y: Double, val rumbo: Double?, val error: Float = 0f)

/** `tipo`: «destino», «auto», «corregir» o «disponible». */
data class Marca(val piso: Int, val x: Double, val y: Double, val tipo: String, val id: String = "")

@Composable
fun Plano(
    mall: Mall,
    piso: Int,
    camara: Camara,
    modifier: Modifier = Modifier,
    elegido: String? = null,
    filtro: Categoria? = null,
    servicio: String? = null,
    promos: Set<String> = emptySet(),
    pines: Set<String> = emptySet(),
    ruta: Ruta? = null,
    avance: Double = 0.0,
    yo: Yo? = null,
    marcas: List<Marca> = emptyList(),
    alMover: () -> Unit = {},
    alTocarServicio: (Servicio) -> Unit = {},
    alTocarMarca: (Marca) -> Unit = {},
    alTocarPunto: ((Punto) -> Unit)? = null,
    alTocar: (Local?) -> Unit,
) {
    val p = remember(mall, piso) { mall.piso(piso) }
    val d = remember(mall, piso) { preparar(mall, p) }
    val col = LocalColoresMapa.current
    val ctx = LocalContext.current
    val den = LocalDensity.current
    val quieto = sinMovimiento()
    val fase by
        if (ruta != null && !quieto)
            rememberInfiniteTransition(label = "ruta")
                .animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "fase")
        else remember { mutableFloatStateOf(0f) }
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
    val auto = rememberVectorPainter(Categoria.AUTOMOTRIZ.icono)
    val llave = rememberVectorPainter(Icons.Rounded.Key)
    val poi = remember(mall, piso) { mall.servicios.filter { it.piso == piso } }
    val tocar by rememberUpdatedState(alTocar)
    val mover by rememberUpdatedState(alMover)
    val punto by rememberUpdatedState(alTocarPunto)
    val tocarS by rememberUpdatedState(alTocarServicio)
    val tocarM by rememberUpdatedState(alTocarMarca)
    val lasMarcas by rememberUpdatedState(marcas)

    Canvas(
        modifier
            .fillMaxSize()
            .clipToBounds() // al acercar, el edificio es más grande que su espacio
            .semantics {
                contentDescription = txt(R.string.comun_plano_de_usa_la_busqueda, mall.name, p.name)
            }
            .onSizeChanged { camara.tam = Size(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(mall, piso) {
                detectTransformGestures { c, pan, z, r ->
                    camara.mueve(c, pan, z, if (abs(z - 1f) > .002f || abs(r) > 1.2f) r else 0f)
                    mover()
                }
            }
            .pointerInput(mall, piso) {
                detectTapGestures(
                    onDoubleTap = {
                        camara.mueve(it, Offset.Zero, 1.8f, 0f)
                        mover()
                    }
                ) { o ->
                    val q = camara.aMetros(o)
                    punto?.let {
                        it(q)
                        return@detectTapGestures
                    }
                    val r = 20.dp.toPx()
                    lasMarcas
                        .firstOrNull {
                            it.piso == piso &&
                                it.id.isNotEmpty() &&
                                (camara.aPantalla(it.x, it.y) - o).getDistance() < r
                        }
                        ?.let {
                            tocarM(it)
                            return@detectTapGestures
                        }
                    val s =
                        poi.filter { camara.zoom > 1.5 || it.kind == servicio }
                            .minByOrNull { (camara.aPantalla(it.x, it.y) - o).getDistance() }
                            ?.takeIf { (camara.aPantalla(it.x, it.y) - o).getDistance() < r }
                    val dir = d.formas.lastOrNull { dentro(it.poly, q.x, q.y) }
                    if (s != null && (dir == null || dir.area > 60)) tocarS(s)
                    else
                        tocar(
                            dir?.local
                                ?: d.formas
                                    .minByOrNull { hypot(it.cx - q.x, it.cy - q.y) }
                                    ?.takeIf { hypot(it.cx - q.x, it.cy - q.y) * camara.zoom < r }
                                    ?.local
                        )
                }
            }
    ) {
        if (camara.tam == Size.Zero) return@Canvas
        drawRect(col.fondo)
        val z = camara.zoom.toFloat()
        val o = camara.aPantalla(0.0, 0.0)
        withTransform({
            translate(o.x, o.y)
            rotateRad(camara.giro.toFloat(), Offset.Zero)
            scale(z, -z, Offset.Zero)
        }) {
            translate(1.6f, -1.6f) { drawPath(d.contorno, Color.Black.copy(alpha = .08f)) }
            drawPath(d.contorno, col.edificio)
            drawPath(d.contorno, col.borde, style = Stroke(1.6.dp.toPx() / z))
            drawPath(d.vacios, col.vacio)
            d.suelos.forEach { drawPath(it, col.suelo) }
            d.comidas.forEach { drawPath(it, Categoria.COMIDA.tinte.copy(alpha = .13f)) }
            for (f in d.formas) {
                val base = f.local.categoria.tinte
                val activo = filtro == null || f.local.categoria == filtro
                val c =
                    lerp(
                        base,
                        col.edificio,
                        if (elegido == f.local.id || activo && f.local.id in pines) 0f
                        else if (!activo) .84f else .22f + col.mezcla * .5f,
                    )
                drawPath(f.camino, c)
                drawPath(f.camino, col.suelo, style = Stroke((if (f.local.kiosk) .8.dp else 1.2.dp).toPx() / z))
                if (f.local.id in pines) drawPath(f.camino, Tono.SolOscuro, style = Stroke(2.6.dp.toPx() / z))
                if (elegido == f.local.id)
                    drawPath(
                        f.camino,
                        if (col === com.rutamall.nucleo.ui.tema.MapaOscuro) Color.White else Tono.Tinta,
                        style = Stroke(3.dp.toPx() / z),
                    )
            }
        }
        // rótulos: primero lo grande; se omite lo que chocaría
        val ocupado = ArrayList<Rect>()
        val sp = with(den) { 11.5.dp.toPx() }
        val lienzo = drawContext.canvas.nativeCanvas
        val visible = Rect(Offset.Zero, size).inflate(40f)
        if (ruta != null) dibujaRuta(ruta, piso, camara, avance, fase, col.halo)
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
        fun chapa(s: Offset, icono: androidx.compose.ui.graphics.painter.Painter, c: Color, r: Float) {
            drawCircle(col.halo, r + 1.8.dp.toPx(), s)
            drawCircle(c, r, s)
            val t = r * 1.24f
            translate(s.x - t / 2, s.y - t / 2) {
                with(icono) { draw(Size(t, t), colorFilter = ColorFilter.tint(c.encima())) }
            }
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
        poi.sortedBy { if (it.kind == "exit") 0 else 1 }
            .forEach { q ->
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
        marcas
            .filter { it.piso == piso }
            .forEach { m ->
                val s = camara.aPantalla(m.x, m.y)
                if (m.tipo == "auto") chapa(s, auto, Tono.Tinta, 14.dp.toPx())
                else if (m.tipo == "disponible") chapa(s, llave, Tono.TurquesaOscuro, 12.dp.toPx())
                else {
                    val t = 44.dp.toPx()
                    val sube = if (quieto) 0f else abs(sin(fase * PI)).toFloat() * 5.dp.toPx()
                    drawOval(
                        Color.Black.copy(alpha = .22f),
                        s - Offset(9.dp.toPx(), 3.dp.toPx()),
                        Size(18.dp.toPx(), 6.dp.toPx()),
                    )
                    translate(s.x - t / 2, s.y - t * .92f - sube) {
                        with(pin) { draw(Size(t, t), colorFilter = ColorFilter.tint(Tono.CoralOscuro)) }
                    }
                }
            }
        yo?.takeIf { it.piso == piso }
            ?.let { y ->
                val s = camara.aPantalla(y.x, y.y)
                if (y.error > 3) drawCircle(Tono.Cobalto.copy(alpha = .13f), y.error * z, s)
                y.rumbo?.let { r ->
                    rotateRad((-r + camara.giro).toFloat(), s) {
                        val c =
                            Path().apply {
                                moveTo(s.x, s.y)
                                arcTo(Rect(s, 38.dp.toPx()), -32f, 64f, false)
                                close()
                            }
                        drawPath(
                            c,
                            Brush.radialGradient(
                                listOf(Tono.Cobalto.copy(alpha = .5f), Color.Transparent),
                                s,
                                38.dp.toPx(),
                            ),
                        )
                    }
                }
                drawCircle(Color.Black.copy(alpha = .18f), 13.dp.toPx(), s + Offset(0f, 2f))
                drawCircle(Color.White, 12.dp.toPx(), s)
                drawCircle(Tono.Cobalto, 8.5.dp.toPx(), s)
            }
    }
}
