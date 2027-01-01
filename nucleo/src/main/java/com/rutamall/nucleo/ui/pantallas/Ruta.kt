package com.rutamall.nucleo.ui.pantallas

import android.Manifest
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.rutas.*
import com.rutamall.nucleo.ui.*
import com.rutamall.nucleo.ui.comun.*
import com.rutamall.nucleo.ui.mapa.*
import com.rutamall.nucleo.ui.tema.*
import java.util.Locale
import kotlin.math.hypot
import kotlinx.coroutines.launch

fun Giro.icono(): ImageVector =
    when (this) {
        Giro.SALIDA -> Icons.Rounded.Navigation
        Giro.RECTO -> Icons.Rounded.ArrowUpward
        Giro.IZQUIERDA -> Icons.Rounded.TurnLeft
        Giro.DERECHA -> Icons.Rounded.TurnRight
        Giro.LEVE_IZQUIERDA -> Icons.Rounded.TurnSlightLeft
        Giro.LEVE_DERECHA -> Icons.Rounded.TurnSlightRight
        Giro.VUELTA -> Icons.Rounded.UTurnLeft
        Giro.ESCALERA_SUBE,
        Giro.ESCALERA_BAJA -> Icons.Rounded.Escalator
        Giro.ELEVADOR -> Icons.Rounded.Elevator
        Giro.LLEGADA -> Icons.Rounded.Flag
    }

private val Giro.cambiaPiso
    get() = this == Giro.ESCALERA_SUBE || this == Giro.ESCALERA_BAJA || this == Giro.ELEVADOR
private const val PASO_M = .72

@Composable
fun rememberVoz(activa: Boolean): (String) -> Unit {
    val ctx = LocalContext.current
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var t: TextToSpeech? = null
        t =
            runCatching {
                TextToSpeech(ctx.applicationContext) { s ->
                    if (s == TextToSpeech.SUCCESS) {
                        val idioma =
                            listOf(Locale("es", "PA"), Locale("es", "MX"), Locale("es", "US"), Locale("es"))
                                .firstOrNull { l -> (t?.isLanguageAvailable(l) ?: -1) >= 0 }
                        if (idioma != null) {
                            t?.language = idioma
                            tts = t
                        }
                    }
                }
            }
                .getOrNull()
        onDispose {
            t?.stop()
            t?.shutdown()
        }
    }
    LaunchedEffect(activa) { if (!activa) tts?.stop() }
    val on by rememberUpdatedState(activa)
    return { s ->
        if (on)
            tts?.speak(
                s.replace(" m por", " metros por").replace(Regex("(\\d+) m\\b"), "$1 metros"),
                TextToSpeech.QUEUE_FLUSH,
                null,
                "paso",
            )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaRuta(e: Estado, nav: NavHostController, id: String) {
    val ab by e.abierto.collectAsStateWithLifecycle()
    val a = ab ?: return
    val m = a.mall
    val prefs by e.prefs.collectAsStateWithLifecycle()
    val alcance = rememberCoroutineScope()
    val den = LocalDensity.current
    val destino =
        remember(a, id) {
            when {
                id == "auto" -> e.lugarAuto()
                id.startsWith("poi-") -> m.servicios.getOrNull(id.drop(4).toIntOrNull() ?: -1)?.lugar()
                else -> m.porId[id]?.let { Lugar.de(it) }
            }
        }
    if (destino == null) {
        LaunchedEffect(Unit) { nav.popBackStack() }
        return
    }
    val origen = e.origen ?: remember(a) { m.servicios.first { it.kind == "exit" && it.piso >= 1 }.lugar() }
    val ruta = remember(a, origen, destino, prefs.accesible) { a.rutas.calcular(origen, destino, prefs.accesible) }
    var enCurso by rememberSaveable { mutableStateOf(false) }
    var avance by rememberSaveable(ruta?.metros, enCurso) { mutableDoubleStateOf(0.0) }
    var paso by rememberSaveable(ruta?.metros, enCurso) { mutableIntStateOf(0) }
    var piso by remember(ruta) { mutableIntStateOf(origen.piso) }
    var simula by remember { mutableStateOf(false) }
    var elige by remember { mutableStateOf(false) }
    var libre by remember { mutableStateOf(false) }
    var verPasos by rememberSaveable { mutableStateOf(false) }
    var rumbo by remember { mutableStateOf<Double?>(null) }
    var gps by remember { mutableStateOf<Gps?>(null) }
    val voz = rememberVoz(prefs.voz)
    val vibra = LocalHapticFeedback.current
    val cam = remember {
        Camara()
    }
        .apply {
            margenArriba = with(den) { (if (enCurso) 170.dp else 190.dp).toPx() }
            margenAbajo = with(den) { (if (enCurso) 150.dp else 210.dp).toPx() }
            margenDerecha = if (enCurso) 0f else with(den) { 62.dp.toPx() }
        }
    val permisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    val pasos = ruta?.pasos.orEmpty()
    val act = pasos.getOrNull(paso)
    fun irA(n: Int) {
        val k = n.coerceIn(0, pasos.lastIndex)
        paso = k
        avance = if (k == pasos.lastIndex) ruta!!.largo else pasos[k].desde
        libre = false
    }

    if (enCurso) {
        val vista = LocalView.current
        DisposableEffect(Unit) {
            vista.keepScreenOn = true
            onDispose { vista.keepScreenOn = false }
        }
        LaunchedEffect(Unit) {
            launch { e.z.ubicacion.rumbo().collect { rumbo = it } }
            launch { e.z.ubicacion.gps().collect { gps = it } }
        }
        // los pasos hacen avanzar el punto azul; se detiene en escaleras y elevadores hasta que la persona confirme
        LaunchedEffect(ruta, paso) {
            val p = act ?: return@LaunchedEffect
            if (!p.giro.cambiaPiso && p.giro != Giro.LLEGADA)
                e.z.ubicacion.pasos().collect {
                    avance = (avance + PASO_M).coerceAtMost(p.hasta)
                    if (avance >= p.hasta - .4) irA(paso + 1)
                }
        }
        LaunchedEffect(gps) {
            val g = gps ?: return@LaunchedEffect
            val r = ruta ?: return@LaunchedEffect
            val p = act ?: return@LaunchedEffect
            if (g.error > 12 || p.giro.cambiaPiso) return@LaunchedEffect
            val q = m.aMetros(g.lat, g.lon) // solo se confía en el GPS cuando dice ser preciso
            var mejor = -1.0
            var dm = 14.0
            var s = p.desde
            while (s <= p.hasta) {
                val (_, w, _) = r.en(s)
                val d = hypot(w.x - q.x, w.y - q.y)
                if (d < dm) {
                    dm = d
                    mejor = s
                }
                s += 1.0
            }
            if (mejor > avance) avance = avance * .5 + mejor * .5
        }
        LaunchedEffect(paso, ruta) {
            act?.let {
                voz(it.texto)
                vibra.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
            }
        }
        LaunchedEffect(simula, paso, ruta) {
            if (simula && act != null) {
                if (act.giro == Giro.LLEGADA) {
                    simula = false
                    return@LaunchedEffect
                }
                if (act.giro.cambiaPiso) {
                    kotlinx.coroutines.delay(1500)
                    irA(paso + 1)
                } else {
                    var t = withFrameMillis { it }
                    while (avance < act.hasta - .05) {
                        val n = withFrameMillis { it }
                        avance = (avance + (n - t) * .013).coerceAtMost(act.hasta)
                        t = n
                    }
                    irA(paso + 1)
                }
            }
        }
    }
    val (pr, pt, rr) = ruta?.en(avance) ?: Triple(origen.piso, origen.punto ?: Punto(0.0, 0.0), 0.0)
    val pisoYo = act?.piso ?: pr
    LaunchedEffect(pisoYo, enCurso) { if (enCurso) piso = pisoYo }
    LaunchedEffect(ruta, piso, enCurso, cam.tam) {
        if (cam.tam == Size.Zero || ruta == null || enCurso) return@LaunchedEffect
        val pts =
            ruta.puntos
                .filter { it.piso == piso }
                .map { Offset(it.x.toFloat(), it.y.toFloat()) }
                .ifEmpty { esquinas(m.piso(piso)) }
        if (cam.lista) cam.vuelaA(pts, 70f, 12.0) else cam.encuadra(pts, 70f, 12.0)
    }
    LaunchedEffect(enCurso, (avance / 3).toInt(), paso, libre, piso) {
        if (enCurso && !libre && cam.tam != Size.Zero && ruta != null)
            cam.vuelaA(pt.x, pt.y, 8.5, rr - Math.PI / 2, 480)
    }
    BackHandler(enCurso) {
        enCurso = false
        simula = false
    }

    Box(Modifier.fillMaxSize()) {
        Plano(
            m,
            piso,
            cam,
            elegido = destino.localId,
            ruta = ruta,
            avance = if (enCurso) avance else 0.0,
            yo = if (enCurso) Yo(pisoYo, pt.x, pt.y, rumbo ?: rr) else null,
            marcas =
                listOfNotNull(
                    ruta?.destino?.punto?.let {
                        Marca(ruta.destino.piso, it.x, it.y, if (id == "auto") "auto" else "destino")
                    }
                ),
            alMover = { libre = true },
        ) {}
        SelectorPiso(
            m,
            piso,
            Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
            ruta?.puntos?.map { it.piso }?.toSet().orEmpty(),
        ) {
            piso = it
            libre = true
        }
        if (!enCurso)
            Surface(
                Modifier.fillMaxWidth(),
                color = Tono.Tinta,
                contentColor = Color.White,
                shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp),
            ) {
                Row(
                    Modifier.mola(grosor = 5.dp, alfa = .75f)
                        .statusBarsPadding()
                        .padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 16.dp)
                ) {
                    IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") }
                    Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            { elige = true },
                            Modifier.fillMaxWidth().testTag("origen"),
                            shape = RoundedCornerShape(14.dp),
                            color = Tono.Tinta2,
                            contentColor = Color.White,
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(Tono.Turquesa))
                                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                                    Text(
                                        "Estás en",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFBCC8EC),
                                    )
                                    Text(
                                        origen.nombre,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text("Cambiar", color = Tono.Sol, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = Tono.Tinta2,
                            contentColor = Color.White,
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Place, null, Modifier.size(18.dp), tint = Tono.Coral)
                                Column(Modifier.padding(start = 9.dp)) {
                                    Text(
                                        "Vas a",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFBCC8EC),
                                    )
                                    Text(
                                        destino.nombre,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        else
            act?.let { p ->
                Surface(
                    Modifier.fillMaxWidth(),
                    color = if (p.giro == Giro.LLEGADA) Tono.Turquesa else Tono.Tinta,
                    contentColor = if (p.giro == Giro.LLEGADA) Tono.Tinta else Color.White,
                    shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp),
                    shadowElevation = 8.dp,
                ) {
                    Row(
                        Modifier.statusBarsPadding().padding(18.dp).semantics(true) {
                            liveRegion = LiveRegionMode.Assertive
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Redondel(p.giro.icono(), if (p.giro == Giro.LLEGADA) Tono.Tinta else Tono.Sol, 62.dp)
                        Column(Modifier.weight(1f)) {
                            val falta = (p.hasta - avance).toInt()
                            if (falta > 0)
                                Text("$falta m", style = MaterialTheme.typography.headlineLarge, color = Tono.Sol)
                            Text(
                                p.texto.replace(Regex(" y camina \\d+ m"), ""),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            if (p.detalle.isNotEmpty())
                                Text(
                                    p.detalle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.alpha(.85f),
                                )
                        }
                    }
                }
            }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            if (enCurso && libre)
                BotonMapa(Icons.Rounded.MyLocation, "Volver a mi posición", Modifier.padding(12.dp)) {
                    libre = false
                    piso = pisoYo
                }
            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 14.dp,
            ) {
                Column(
                    Modifier.navigationBarsPadding().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (ruta == null) {
                        Text(
                            "No encontramos una ruta${if (prefs.accesible) " solo con elevadores" else ""}.",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (prefs.accesible)
                            Button({ e.z.ajustes.cambia { it.copy(accesible = false) } }) { Text("Permitir escaleras") }
                    } else if (!enCurso) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${ruta.minutos} min", style = MaterialTheme.typography.headlineLarge)
                                Text(
                                    "${ruta.metros} m a pie" +
                                        ruta.pasos
                                            .count { it.giro.cambiaPiso }
                                            .let {
                                                if (it == 0) ""
                                                else if (it == 1) " · 1 cambio de piso" else " · $it cambios de piso"
                                            },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilterChip(
                                prefs.accesible,
                                { e.z.ajustes.cambia { it.copy(accesible = !it.accesible) } },
                                { Text("Sin escaleras") },
                                leadingIcon = { Icon(Icons.Rounded.Accessible, null, Modifier.size(18.dp)) },
                            )
                        }
                        m.porId[id]
                            ?.takeIf { it.conf == 1 }
                            ?.let {
                                Dato(
                                    "La posición de este local es aproximada. Busca el rótulo al llegar.",
                                    Icons.Rounded.Info,
                                )
                            }
                        if (verPasos)
                            LazyColumn(Modifier.heightIn(max = 260.dp)) {
                                items(pasos) { p ->
                                    Row(
                                        Modifier.padding(vertical = 7.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(p.giro.icono(), null, tint = MaterialTheme.colorScheme.primary)
                                        Column {
                                            Text(p.texto, style = MaterialTheme.typography.titleSmall)
                                            if (p.detalle.isNotEmpty())
                                                Text(
                                                    p.detalle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                        }
                                    }
                                }
                            }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                { verPasos = !verPasos },
                                Modifier.weight(1f).heightIn(min = 52.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text(if (verPasos) "Ver mapa" else "Ver pasos")
                            }
                            BotonSol("Iniciar", Icons.Rounded.Navigation, Modifier.weight(1.3f).testTag("iniciar")) {
                                val pide = buildList {
                                    if (!e.z.ubicacion.permisoPasos() && android.os.Build.VERSION.SDK_INT >= 29)
                                        add(Manifest.permission.ACTIVITY_RECOGNITION)
                                    if (!e.z.ubicacion.permisoGps()) {
                                        add(Manifest.permission.ACCESS_FINE_LOCATION)
                                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    }
                                }
                                if (pide.isNotEmpty()) permisos.launch(pide.toTypedArray())
                                libre = false
                                enCurso = true
                            }
                        }
                    } else {
                        val quedan = (ruta.largo - avance).toInt()
                        LinearProgressIndicator(
                            { if (ruta.largo <= 0) 1f else (avance / ruta.largo).toFloat() },
                            Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                            color = Tono.Turquesa,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            drawStopIndicator = {},
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (act?.giro == Giro.LLEGADA) "Llegaste"
                                    else
                                        kotlin.math
                                            .ceil(ruta.minutos * quedan / ruta.largo.coerceAtLeast(1.0))
                                            .toInt()
                                            .coerceAtLeast(1)
                                            .toString() + " min",
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                Text(
                                    if (act?.giro == Giro.LLEGADA) destino.nombre
                                    else "Faltan $quedan m · paso ${paso + 1} de ${pasos.size}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton({ e.z.ajustes.cambia { it.copy(voz = !it.voz) } }) {
                                Icon(
                                    if (prefs.voz) Icons.AutoMirrored.Rounded.VolumeUp
                                    else Icons.AutoMirrored.Rounded.VolumeOff,
                                    if (prefs.voz) "Silenciar voz" else "Activar voz",
                                )
                            }
                            IconButton({
                                simula = !simula
                                libre = false
                            }) {
                                Icon(
                                    if (simula) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    if (simula) "Detener recorrido de muestra" else "Ver recorrido de muestra",
                                )
                            }
                            IconButton({
                                enCurso = false
                                simula = false
                            }) {
                                Icon(Icons.Rounded.Close, "Terminar navegación")
                            }
                        }
                        if (act?.giro == Giro.LLEGADA)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    {
                                        e.origen = ruta.destino
                                        nav.popBackStack()
                                    },
                                    Modifier.weight(1f).heightIn(min = 52.dp),
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Text("Terminar")
                                }
                                if (destino.localId != null)
                                    BotonSol("Registrar compra", Icons.Rounded.PhotoCamera, Modifier.weight(1.3f)) {
                                        e.origen = ruta.destino
                                        nav.navigate("factura/${destino.localId}") {
                                            popUpTo("ruta/{id}") { inclusive = true }
                                        }
                                    }
                            }
                        else
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (paso > 0)
                                    OutlinedButton(
                                        {
                                            simula = false
                                            irA(paso - 1)
                                        },
                                        Modifier.weight(1f).heightIn(min = 52.dp),
                                        shape = RoundedCornerShape(16.dp),
                                    ) {
                                        Text("Anterior")
                                    }
                                BotonSol(
                                    if (act?.giro?.cambiaPiso == true) "Ya estoy en el piso" else "Siguiente",
                                    modifier = Modifier.weight(1.4f).testTag("siguiente"),
                                ) {
                                    simula = false
                                    irA(paso + 1)
                                }
                            }
                        if (!e.z.ubicacion.cuentaPasos)
                            Text(
                                "Este teléfono no cuenta pasos: toca “Siguiente” al completar cada tramo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                    }
                }
            }
        }
    }
    if (elige)
        ModalBottomSheet({ elige = false }, sheetState = rememberModalBottomSheetState(true)) {
            ElegirOrigen(e, a) {
                e.origen = it
                elige = false
            }
        }
}

@Composable
fun ElegirOrigen(e: Estado, a: MallAbierto, alElegir: (Lugar) -> Unit) {
    val m = a.mall
    var t by remember { mutableStateOf("") }
    var busca by remember { mutableStateOf(false) }
    var nota by remember { mutableStateOf<String?>(null) }
    val pedir =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (e.z.ubicacion.permisoGps()) busca = true
            else nota = "Sin permiso de ubicación. Elige una tienda que tengas al frente."
        }
    LaunchedEffect(busca) {
        if (!busca) return@LaunchedEffect
        nota = "Buscando señal…"
        if (!e.z.ubicacion.gpsEncendido()) {
            nota = "Enciende la ubicación del teléfono o elige una tienda que tengas al frente."
            busca = false
            return@LaunchedEffect
        }
        var mejor: Gps? = null
        kotlinx.coroutines.withTimeoutOrNull(8_000) {
            e.z.ubicacion.gps().collect { g -> if (mejor == null || g.error < mejor!!.error) mejor = g }
        }
        val g = mejor
        busca = false
        if (g == null) {
            nota = "No llega señal aquí adentro. Elige una tienda que tengas al frente."
            return@LaunchedEffect
        }
        val p = m.aMetros(g.lat, g.lon)
        val f = m.pisos.first { it.id >= 1 }.id
        val d = a.rutas.distancia(p, f)
        when {
            d > 150 ->
                nota =
                    "Estás a ${if (d > 2000) "${(d / 1000).toInt()} km" else "${d.toInt()} m"} de ${m.short}. " +
                        "Para planear, elige una entrada."
            g.error > 35 ->
                nota = "La señal es débil (±${g.error.toInt()} m). Mejor elige una tienda que tengas al frente."
            else -> alElegir(Lugar("Tu ubicación (±${g.error.toInt()} m)", listOf(a.rutas.nodoCercano(p, f)), p, f))
        }
    }
    val l = remember(t, a) { if (t.isBlank()) emptyList() else a.buscador.buscar(t, limite = 25) }
    LazyColumn(Modifier.fillMaxWidth().imePadding(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Text("¿Dónde estás?", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.headlineMedium)
            Text(
                "Mira a tu alrededor y busca la tienda que tienes al frente.",
                Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedTextField(
                t,
                { t = it },
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).testTag("frente-a"),
                placeholder = { Text("Estoy frente a…") },
                leadingIcon = { Icon(Icons.Rounded.Storefront, null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
        }
        items(l, key = { it.id }) { FilaLocal(it, m, alTocar = { alElegir(Lugar.de(it)) }) }
        if (t.isBlank()) {
            item {
                Opcion(
                    Icons.Rounded.MyLocation,
                    Tono.Cobalto,
                    if (busca) "Buscando señal…" else "Usar mi ubicación",
                    nota ?: "Funciona mejor cerca de las entradas",
                ) {
                    if (e.z.ubicacion.permisoGps()) busca = true
                    else
                        pedir.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            )
                        )
                }
            }
            e.lugarAuto()?.let { c ->
                item {
                    Opcion(
                        Icons.Rounded.DirectionsCar,
                        Tono.Tinta2,
                        "Mi auto",
                        e.prefs.value.estacionado?.nota?.ifEmpty { null } ?: m.nombrePiso(c.piso),
                    ) {
                        alElegir(c)
                    }
                }
            }
            item { Seccion("Entradas") }
            items(m.servicios.filter { it.kind == "exit" }) { s ->
                Opcion(Icons.Rounded.MeetingRoom, colorServicio("exit"), s.name, m.nombrePiso(s.piso)) {
                    alElegir(s.lugar())
                }
            }
        }
    }
}

@Composable
private fun Opcion(i: ImageVector, c: Color, t: String, d: String, f: () -> Unit) =
    Row(
        Modifier.fillMaxWidth().clickable(onClick = f).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Redondel(i, c)
        Column {
            Text(t, style = MaterialTheme.typography.titleMedium)
            Text(d, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
