package com.rutamall.nucleo.ui.mapa

import android.graphics.Paint
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.rutas.Ruta
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.tema.LocalColoresMapa
import com.rutamall.nucleo.ui.tema.Tono
import kotlin.math.*

/** Cámara del plano: centro en metros, escala en píxeles por metro y giro en radianes. */
@Stable
class Camara {
    var cx by mutableDoubleStateOf(0.0)
    var cy by mutableDoubleStateOf(0.0)
    var zoom by mutableDoubleStateOf(3.0)
    var giro by mutableDoubleStateOf(0.0)
    var tam by mutableStateOf(Size.Zero)
    var margenArriba = 0f
    var margenAbajo = 0f
    var margenDerecha = 0f
    var lista by mutableStateOf(false)
    private val medioX
        get() = (tam.width - margenDerecha) / 2

    private val medioY
        get() = (tam.height + margenArriba - margenAbajo) / 2

    fun aPantalla(x: Double, y: Double): Offset {
        val dx = (x - cx) * zoom
        val dy = -(y - cy) * zoom
        val c = cos(giro)
        val s = sin(giro)
        return Offset((dx * c - dy * s + medioX).toFloat(), (dx * s + dy * c + medioY).toFloat())
    }

    fun aMetros(o: Offset): Punto {
        val px = o.x - medioX
        val py = o.y - medioY
        val c = cos(-giro)
        val s = sin(-giro)
        return Punto(cx + (px * c - py * s) / zoom, cy - (px * s + py * c) / zoom)
    }

    fun mueve(foco: Offset, pan: Offset, factor: Float, rot: Float) {
        val antes = aMetros(foco)
        zoom = (zoom * factor).coerceIn(.25, 60.0)
        giro += Math.toRadians(rot.toDouble())
        val d = aMetros(foco + pan)
        cx += antes.x - d.x
        cy += antes.y - d.y
    }

    private data class Vista(val x: Double, val y: Double, val z: Double, val g: Double)

    private fun encuadre(pts: List<Offset>, relleno: Float, max: Double, g: Double): Vista {
        val c = cos(g)
        val s = sin(g)
        val r = pts.map {
            Offset((it.x * c + it.y * s).toFloat(), (-it.x * s + it.y * c).toFloat())
        } // ejes de pantalla (y hacia arriba)
        val x0 = r.minOf { it.x }
        val x1 = r.maxOf { it.x }
        val y0 = r.minOf { it.y }
        val y1 = r.maxOf { it.y }
        val w = tam.width - margenDerecha - 2 * relleno
        val h = tam.height - margenArriba - margenAbajo - 2 * relleno
        val z = min(w / max(1f, x1 - x0), h / max(1f, y1 - y0)).toDouble().coerceIn(.25, max)
        val mx = (x0 + x1) / 2
        val my = (y0 + y1) / 2
        return Vista((mx * c - my * s), (mx * s + my * c), z, g)
    }

    fun encuadra(pts: List<Offset>, relleno: Float = 40f, max: Double = 24.0, g: Double = 0.0) {
        if (tam == Size.Zero || pts.isEmpty()) return
        val v = encuadre(pts, relleno, max, g)
        cx = v.x
        cy = v.y
        zoom = v.z
        giro = v.g
        lista = true
    }

    suspend fun vuelaA(pts: List<Offset>, relleno: Float = 60f, max: Double = 24.0, g: Double = 0.0) {
        if (tam == Size.Zero || pts.isEmpty()) return
        vuela(encuadre(pts, relleno, max, g))
    }

    suspend fun vuelaA(x: Double, y: Double, z: Double = zoom, g: Double = giro, ms: Int = 550) =
        vuela(Vista(x, y, z, g), ms)

    private suspend fun vuela(f: Vista, ms: Int = 650) {
        val i = Vista(cx, cy, zoom, giro)
        val dg = com.rutamall.nucleo.rutas.Rutas.normal(f.g - i.g)
        lista = true
        animate(0f, 1f, animationSpec = tween(ms, easing = FastOutSlowInEasing)) { t, _ ->
            cx = i.x + (f.x - i.x) * t
            cy = i.y + (f.y - i.y) * t
            zoom = exp(ln(i.z) + (ln(f.z) - ln(i.z)) * t)
            giro = i.g + dg * t
        }
    }
}

private fun camino(l: List<Float>, p: Path = Path()): Path {
    p.moveTo(l[0], l[1])
    var i = 2
    while (i < l.size) {
        p.lineTo(l[i], l[i + 1])
        i += 2
    }
    p.close()
    return p
}

fun esquinas(p: Piso) = (0 until p.outline.size / 2).map { Offset(p.outline[2 * it], p.outline[2 * it + 1]) }

private class Forma(
    val local: Local,
    val poly: List<Float>,
    val camino: Path,
    val cx: Double,
    val cy: Double,
    val ancho: Float,
    val area: Float,
    val alterna: Boolean,
)

private class Dibujo(
    val contorno: Path,
    val suelos: List<Path>,
    val vacios: Path,
    val comidas: List<Path>,
    val formas: List<Forma>,
)

private fun preparar(m: Mall, p: Piso): Dibujo {
    val suelos =
        p.walk.map { s ->
            Path().apply {
                fillType = PathFillType.EvenOdd
                camino(s.ext, this)
                s.holes.forEach { camino(it, this) }
            }
        }
    fun forma(l: Local, poly: List<Float>, x: Double, y: Double, alt: Boolean): Forma {
        var a = 0f
        val n = poly.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            a += poly[2 * i] * poly[2 * j + 1] - poly[2 * j] * poly[2 * i + 1]
        }
        a = abs(a) / 2
        val xs = poly.filterIndexed { i, _ -> i % 2 == 0 }
        return Forma(l, poly, camino(poly), x, y, xs.max() - xs.min(), a, alt)
    }
    val formas =
        m.locales
            .flatMap { l ->
                (if (l.piso == p.id) listOf(forma(l, l.poly, l.x, l.y, false)) else emptyList()) +
                    l.alt.filter { it.piso == p.id }.map { forma(l, it.poly, it.x, it.y, true) }
            }
            .sortedByDescending { it.area }
    return Dibujo(
        camino(p.outline),
        suelos,
        Path().also { v -> p.blocks.forEach { camino(it, v) } },
        p.areas.map { camino(it.poly) },
        formas,
    )
}

private fun dentro(l: List<Float>, x: Double, y: Double): Boolean {
    var c = false
    val n = l.size / 2
    var j = n - 1
    for (i in 0 until n) {
        val xi = l[2 * i]
        val yi = l[2 * i + 1]
        val xj = l[2 * j]
        val yj = l[2 * j + 1]
        if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c
        j = i
    }
    return c
}

data class Yo(val piso: Int, val x: Double, val y: Double, val rumbo: Double?, val error: Float = 0f)

data class Marca(val piso: Int, val x: Double, val y: Double, val tipo: String) // "destino", "auto", "corregir"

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
    ruta: Ruta? = null,
    avance: Double = 0.0,
    yo: Yo? = null,
    marcas: List<Marca> = emptyList(),
    alMover: () -> Unit = {},
    alTocarServicio: (Servicio) -> Unit = {},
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
    val poi = remember(mall, piso) { mall.servicios.filter { it.piso == piso } }
    val tocar by rememberUpdatedState(alTocar)
    val mover by rememberUpdatedState(alMover)
    val punto by rememberUpdatedState(alTocarPunto)
    val tocarS by rememberUpdatedState(alTocarServicio)

    Canvas(
        modifier
            .fillMaxSize()
            .semantics {
                contentDescription = "Plano de ${mall.name}, ${p.name}. Usa la búsqueda para encontrar un local."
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
                        if (elegido == f.local.id) 0f else if (!activo) .84f else .22f + col.mezcla * .5f,
                    )
                drawPath(f.camino, c)
                drawPath(f.camino, col.suelo, style = Stroke((if (f.local.kiosk) .8.dp else 1.2.dp).toPx() / z))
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

private fun DrawScope.estrella(s: Offset) {
    drawCircle(Color.White, 7.dp.toPx(), s)
    drawCircle(Tono.Coral, 5.5.dp.toPx(), s)
    drawCircle(Tono.Sol, 2.2.dp.toPx(), s)
}

private fun DrawScope.dibujaRuta(r: Ruta, piso: Int, cam: Camara, avance: Double, fase: Float, halo: Color) {
    val g = 7.dp.toPx()
    var i = 0
    while (i < r.puntos.size) {
        if (r.puntos[i].piso != piso) {
            i++
            continue
        }
        var j = i
        while (j + 1 < r.puntos.size && r.puntos[j + 1].piso == piso) j++
        if (j > i) {
            val todo = Path()
            val hecho = Path()
            var hayHecho = false
            for (k in i..j) {
                val s = cam.aPantalla(r.puntos[k].x, r.puntos[k].y)
                if (k == i) todo.moveTo(s.x, s.y) else todo.lineTo(s.x, s.y)
            }
            if (avance > r.acumulado[i]) {
                hayHecho = true
                val a = cam.aPantalla(r.puntos[i].x, r.puntos[i].y)
                hecho.moveTo(a.x, a.y)
                for (k in i + 1..j) {
                    if (r.acumulado[k] <= avance) {
                        val s = cam.aPantalla(r.puntos[k].x, r.puntos[k].y)
                        hecho.lineTo(s.x, s.y)
                    } else {
                        val (_, q, _) = r.en(avance)
                        val s = cam.aPantalla(q.x, q.y)
                        hecho.lineTo(s.x, s.y)
                        break
                    }
                }
            }
            drawPath(todo, halo, style = Stroke(g * 1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(todo, Tono.Cobalto, style = Stroke(g, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(
                todo,
                Tono.Sol,
                style =
                    Stroke(
                        g * .42f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(g * .2f, g * 2.4f), -fase * g * 2.6f),
                    ),
            )
            if (hayHecho)
                drawPath(hecho, Color(0xFF9AA7C4), style = Stroke(g, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        i = j + 1
    }
    r.puntos
        .first()
        .takeIf { it.piso == piso }
        ?.let {
            val s = cam.aPantalla(it.x, it.y)
            drawCircle(Color.White, 9.dp.toPx(), s)
            drawCircle(Tono.TurquesaOscuro, 6.dp.toPx(), s)
        }
}
