// Planta de beneficio de café «Boquete», reconstruida a partir de 27 fotos y 2 videos.
//
// Sistema de coordenadas (metros): x = 0 en la pared oeste (pared de las canastas) y crece
// hacia el este (pared de las ventanas); z = 0 en la fachada norte (portón de entrada) y crece
// hacia el sur (pared del fondo, detrás de la zona de fermentación).
//
// Las medidas son ESTIMADAS a partir de referencias visibles en las fotos (losetas de cielo
// raso de 61 cm, cerámica de piso de ~40 cm, puertas de 2,1 m, estibas de 1,2 × 1,0 m,
// canastas de 60 × 40 × 31 cm). Use «Calibrar con medidas reales» en la app para ajustarlas
// con una cinta métrica. Para actualizar la planta edite este archivo (o agregue fotos desde
// la app: pestaña «Planta») y vuelva a compilar.

export const BOQUETE_VERSION = 1;

const W = 9.5; // ancho de la sala de proceso
const L = 23.5; // largo total del edificio (entrada + franja del cuarto frío + sala de proceso)

export const boqueteSite = {
  width: W,
  depth: L,
  height: 3.2,
  floor: 'tile',
  dockIn: { x: 5.1, z: 0 },
  dockOut: { x: 5.1, z: 0 },
  dockInLabel: 'ENTRADA · PORTÓN',
  // La optimización Six Sigma reordena solo la sala de proceso; lo demás (entrada, cuarto frío,
  // pasillo, baño) es estructura fija.
  // El flujo del café se mide desde la salida del pasillo hasta el fondo del tanque de fermentación.
  workArea: { x0: 0, z0: 8.5, x1: W, z1: L, dockIn: { x: 4.1, z: 8.5 }, dockOut: { x: 4.9, z: 23.2 } },
  // Zona de etiqueta roja (5S) en el exterior, junto al portón: lo innecesario sale de la planta.
  redTagArea: { x0: 6.8, z0: 0.6, x1: 9.2, z1: 3.2, label: 'Etiqueta roja (exterior)' },
  keepOut: [
    { x0: 3.3, x1: 4.9, z0: 8.5, z1: 10.2, label: 'Salida del pasillo' },
    { x0: 0.3, x1: 1.9, z0: 8.5, z1: 9.9, label: 'Puerta del cuarto frío' },
    { x0: 1.8, x1: 2.9, z0: 8.92, z1: 9.9, label: 'Espacio de trabajo frente al tablero' },
    { x0: 4.7, x1: W, z0: 8.5, z1: 10.6, label: 'Laboratorio' },
    { x0: 2.8, x1: 7.0, z0: 20.0, z1: 20.65, label: 'Acceso a fermentación' }
  ],
  walls: [
    // Fachada norte de la entrada: ventana con reja, puerta de vidrio con cortina y portón enrollable
    { a: [0, 0], b: [6.5, 0], kind: 'exterior', openings: [
      { at: 1.0, w: 1.1, sill: 0.9, h: 1.3, kind: 'window', bars: true },
      { at: 2.6, w: 0.95, h: 2.1, kind: 'glassdoor', curtain: true, curtainSide: 1 },
      { at: 4.1, w: 2.0, h: 2.7, kind: 'roller' }
    ] },
    { a: [6.5, 0], b: [6.5, 8.5], kind: 'exterior' },
    { a: [6.5, 8.5], b: [W, 8.5], kind: 'exterior', openings: [{ at: 0.5, w: 0.6, sill: 1.75, h: 0.45, kind: 'window' }] },
    // Pared este de la sala de proceso (ventanas con reja)
    { a: [W, 8.5], b: [W, L], kind: 'exterior', openings: [
      { at: 2.6, w: 1.6, sill: 0.95, h: 1.35, kind: 'window', bars: true },
      { at: 5.9, w: 1.6, sill: 0.95, h: 1.35, kind: 'window', bars: true }
    ] },
    { a: [W, L], b: [0, L], kind: 'exterior' },
    { a: [0, L], b: [0, 0], kind: 'exterior' },
    // Interiores
    { a: [4.7, 4.0], b: [4.7, 8.5], kind: 'interior' }, // pared este del pasillo
    { a: [4.7, 4.0], b: [6.5, 4.0], kind: 'interior', openings: [{ at: 0.6, w: 0.8, h: 2.05, kind: 'door' }] }, // baño
    { a: [4.7, 7.8], b: [6.5, 7.8], kind: 'interior' }, // fondo del nicho / baño
    { a: [6.15, 7.8], b: [6.15, 8.5], kind: 'interior' }
  ],
  rooms: [
    { name: 'Recepción / entrada', x0: 0, z0: 0, x1: 6.5, z1: 4.0, ceiling: 3.0, lx: 3.4, lz: 1.0 },
    { name: 'Pasillo', x0: 3.5, z0: 4.0, x1: 4.7, z1: 8.5, ceiling: 2.7, lx: 4.1, lz: 7.4 },
    { name: 'Baño (sin fotos)', x0: 4.7, z0: 4.0, x1: 6.5, z1: 7.8, lx: 5.6, lz: 5.6 },
    { name: 'Cuarto frío', x0: 0, z0: 4.05, x1: 3.5, z1: 8.45, lx: 1.6, lz: 5.4 },
    { name: 'Laboratorio de calidad', x0: 4.7, z0: 8.5, x1: W, z1: 10.6, lx: 7.7, lz: 10.25 },
    { name: 'Sala de proceso', x0: 0, z0: 8.5, x1: W, z1: L, ceiling: 3.0, lx: 3.4, lz: 13.6 },
    { name: 'Zona de fermentación (cortina PVC)', x0: 2.8, z0: 20.65, x1: 7.0, z1: 23.45, lx: 4.9, lz: 21.0 },
    { name: 'Exterior', x0: 6.5, z0: 0, x1: W, z1: 8.5, lx: 8.0, lz: 7.0 }
  ],
  voids: [{ x0: 6.5, z0: 0, x1: W, z1: 8.5 }],
  drains: [{ x0: 4.25, x1: 4.55, z0: 9.8, z1: 20.4 }],
  patches: [
    { x0: 3.5, x1: 4.7, z0: 8.5, z1: 9.15, color: '#8a8d8c' },
    { x0: 5.4, x1: 8.4, z0: 9.25, z1: 9.42, color: '#7f8282' },
    { x0: 8.25, x1: 8.42, z0: 8.5, z1: 9.42, color: '#7f8282' },
    { x0: 3.4, x1: 5.3, z0: 9.85, z1: 10.55, color: '#8a8d8c' },
    { x0: 1.5, x1: 2.6, z0: 11.6, z1: 12.15, color: '#9c8a55' },
    { x0: 0.9, x1: 3.4, z0: 2.6, z1: 4.0, color: '#9a9d9c' }
  ],
  decor: [
    { kind: 'tiles', a: [W - 0.12, 21.6], b: [W - 0.12, L - 0.1], y0: 0.9, y1: 1.55, color: '#1e63b5' },
    { kind: 'sign', text: '➜ RUTA DE EVACUACIÓN', x: W - 0.2, y: 2.25, z: 14.1 },
    { kind: 'sign', text: 'SALIDA', x: 5.1, y: 2.9, z: 0.3 },
    { kind: 'sign', text: '🧯 EXTINTOR', x: 4.95, y: 1.9, z: 3.85 }
  ],
  stageOrder: ['recepcion', 'lavado', 'despulpado', 'fermentacion']
};

// [tipo, nombre, x, z, rotY, extra]
const O = (type, name, x, z, rotY = 0, extra = {}) => ({ type, name, x, z, rotY, ...extra });

export const boqueteObjects = [
  // ---------- Estructura y equipos fijos ----------
  O('cuarto_frio', 'Cuarto frío', 1.75, 6.25, 0, { w: 3.5, d: 4.4, h: 2.75, fixed: true, params: { doorX: -0.65, rearDoorX: 0.55, panelColor: '#eef1f3' }, notes: 'Panel aislado. Puerta principal hacia la sala de proceso (con controlador de temperatura) y puerta gris hacia la entrada.' }),
  O('tablero_control', 'Tablero de control inox (fermentación)', 2.35, 8.72, 0, { fixed: true, notes: 'Unos 15 controladores digitales y 3 displays; parada de emergencia.' }),
  O('nicho_lab', 'Nicho del laboratorio (prensa)', 5.45, 8.15, 0, { fixed: true }),
  O('meson_lab', 'Mesón del laboratorio (pHmetro, refractómetro)', 7.15, 8.8, 0, { fixed: true, notes: 'pHmetro HANNA edge, refractómetro digital HANNA, buffers pH 7/10, agua destilada, tubos Falcon.' }),
  O('osmosis', 'Equipo de ósmosis inversa', 9.1, 14.0, 90, { fixed: true }),
  O('aire_acondicionado', 'Aire acondicionado 1', 9.36, 10.3, 90, { y: 2.35, fixed: true }),
  O('aire_acondicionado', 'Aire acondicionado 2', 9.36, 17.3, 90, { y: 2.35, fixed: true }),
  O('ablandador', 'Filtro / ablandador (azulejo azul)', 9.05, 22.6, 90, { fixed: true }),
  O('recinto_pvc', 'Zona de fermentación (cortina PVC)', 4.9, 22.05, 180, { fixed: true }),
  O('fermentador_inox', 'Tanque fermentador inox', 5.7, 22.4, 0, { fixed: true }),
  O('chiller', 'Chiller (enfriador)', 3.55, 22.6, 180, { fixed: true }),
  O('ablandador', 'Ablandador de agua (fermentación)', 6.6, 21.5, 180, { fixed: true }),
  O('estanteria', 'Estante con canastas (fermentación)', 4.4, 23.25, 180, { w: 1.6, d: 0.4, h: 2.2, zone: 'envases', fixed: true }),
  O('panel_alarma', 'Panel de alarma Edwards FireShield', 6.36, 2.2, 90, { y: 1.15, fixed: true }),
  // ---------- Sala de proceso (equipos móviles) ----------
  O('bascula_columna', 'Báscula de plataforma', 0.75, 9.95, 270),
  O('despulpadora_dph3', 'Despulpadora Bendig DPH-3', 0.6, 11.05, 270),
  O('estibas_plasticas', 'Estibas plásticas con canastas rojas', 1.0, 12.6, 90, { h: 2.0, params: { count: 6, topCrates: 4 } }),
  O('estibador', 'Gato hidráulico 2500 kg', 2.35, 12.6, 90, { color: '#d32f2f' }),
  O('canastas', 'Canastas – bloque A', 0.45, 14.9, 90, { w: 1.8, d: 0.8, h: 2.5 }),
  O('canastas', 'Canastas – bloque B', 0.45, 17.1, 90, { w: 2.4, d: 0.8, h: 2.5 }),
  O('canastas', 'Canastas – bloque C', 0.45, 19.5, 90, { w: 2.4, d: 0.8, h: 2.2, params: { ragged: true } }),
  O('canastas', 'Canastas – bloque D (junto a la cortina)', 0.45, 22.0, 90, { w: 1.8, d: 0.8, h: 2.5 }),
  O('canastas', 'Canastas sueltas (lavado)', 2.6, 15.4, 90, { w: 1.2, d: 0.8, h: 1.6, params: { ragged: true } }),
  O('canastas', 'Canastas sueltas 2', 2.7, 17.4, 90, { w: 0.6, d: 0.8, h: 1.25 }),
  O('lavadora_burbujas', 'Lavadora de burbujas', 7.15, 15.5, 90),
  O('secador_aire', 'Mesa de escurrido con sopladores', 6.1, 19.0, 90),
  O('hidrolavadora', 'Hidrolavadora INGCO', 4.9, 12.6, 0),
  O('manguera', 'Mangueras en el piso (lavado)', 5.0, 13.4, 0),
  O('manguera', 'Mangueras en el piso (zona de canastas)', 3.9, 17.6, 30, { w: 2.0, d: 1.6 }),
  O('escalera', 'Escalera de tijera', 8.9, 10.95, 90),
  O('taburete', 'Taburete del laboratorio', 6.9, 9.45, 0, { fixed: true }),
  // ---------- Recepción / entrada ----------
  O('canastas', 'Canastas rojas (entrada)', 0.45, 1.3, 90, { w: 1.8, d: 0.8, h: 2.2, params: { palette: ['#c62828', '#d32f2f', '#b71c1c'] } }),
  O('canastas', 'Canastas verdes (entrada)', 0.45, 2.95, 90, { w: 1.2, d: 0.8, h: 2.5, params: { palette: ['#1f6b3a', '#2e7d32', '#1b5e20'] } }),
  O('pallet_vacio', 'Estiba y cajón de madera', 1.7, 1.5, 20),
  O('molino_rodillos', 'Molino de rodillos (muestras)', 2.0, 3.55, 0),
  O('sacos_pila', 'Sacos (amarillos y blancos)', 1.25, 3.77, 0, { w: 0.6, d: 0.55, zone: 'envases' }),
  O('taburete', 'Sillas de madera (entrada)', 1.65, 2.65, 180),
  O('carro_inox', 'Carro inox con canasta', 2.7, 2.8, 0),
  O('estacion_limpieza', 'Trapeadores colgados (sin estación definida)', 3.3, 3.88, 180, { w: 0.5 }),
  O('extintor', 'Extintor ABC (entrada)', 4.95, 3.82, 180)
];

/** Puntos de vista de las fotos de referencia (yaw: 0° = norte, 90° = este, 180° = sur, 270° = oeste). */
export const boquetePhotos = [
  { n: 1, title: 'Entrada: puerta, ventana y portón', area: 'Recepción / entrada', x: 2.6, z: 3.0, yaw: 10 },
  { n: 2, title: 'Pared de canastas (oeste)', area: 'Sala de proceso', x: 4.5, z: 16.5, yaw: 270 },
  { n: 3, title: 'Panel de alarma contra incendio', area: 'Recepción / entrada', x: 5.0, z: 2.2, yaw: 90 },
  { n: 4, title: 'Extintor y pasillo hacia el proceso', area: 'Recepción / entrada', x: 4.6, z: 1.6, yaw: 180 },
  { n: 5, title: 'Puerta gris del cuarto frío, molino y canastas', area: 'Recepción / entrada', x: 3.4, z: 1.6, yaw: 205 },
  { n: 6, title: 'Pasillo hacia la entrada y mesón del laboratorio', area: 'Pasillo', x: 4.2, z: 9.3, yaw: 0 },
  { n: 7, title: 'Laboratorio: mesón y medidores', area: 'Laboratorio de calidad', x: 6.1, z: 10.1, yaw: 30 },
  { n: 8, title: 'Laboratorio: tomas y botonera', area: 'Laboratorio de calidad', x: 7.4, z: 9.9, yaw: 15 },
  { n: 9, title: 'Ventana con ruta de evacuación', area: 'Sala de proceso', x: 6.4, z: 12.6, yaw: 100 },
  { n: 10, title: 'Vista general hacia la fermentación', area: 'Sala de proceso', x: 8.6, z: 10.9, yaw: 185 },
  { n: 11, title: 'Vista general con despulpadora', area: 'Sala de proceso', x: 7.6, z: 10.6, yaw: 215 },
  { n: 12, title: 'Despulpadora, báscula y tablero', area: 'Sala de proceso', x: 3.6, z: 12.2, yaw: 300 },
  { n: 13, title: 'Pasillo y laboratorio desde el proceso', area: 'Sala de proceso', x: 4.6, z: 11.2, yaw: 5 },
  { n: 14, title: 'Despulpadora Bendig y báscula', area: 'Sala de proceso', x: 2.6, z: 11.6, yaw: 285 },
  { n: 15, title: 'Cuarto frío, tablero y laboratorio', area: 'Sala de proceso', x: 2.9, z: 12.2, yaw: 10 },
  { n: 16, title: 'Botonera y canastas', area: 'Sala de proceso', x: 2.2, z: 18.0, yaw: 270 },
  { n: 17, title: 'Mesa de escurrido, tanque y chiller', area: 'Sala de proceso', x: 6.7, z: 17.2, yaw: 205 },
  { n: 18, title: 'Lavadora de burbujas', area: 'Sala de proceso', x: 5.0, z: 15.6, yaw: 80 },
  { n: 19, title: 'Vista hacia el cuarto frío y el laboratorio', area: 'Sala de proceso', x: 1.9, z: 15.2, yaw: 20 },
  { n: 20, title: 'Canastas junto a la cortina PVC', area: 'Sala de proceso', x: 2.3, z: 20.0, yaw: 230 },
  { n: 21, title: 'Sopladores y filtro de agua', area: 'Sala de proceso', x: 6.4, z: 19.2, yaw: 120 },
  { n: 22, title: 'Desde el fondo hacia el cuarto frío', area: 'Sala de proceso', x: 7.2, z: 20.1, yaw: 345 },
  { n: 23, title: 'Laboratorio: pared y mesón', area: 'Laboratorio de calidad', x: 7.1, z: 10.0, yaw: 20 },
  { n: 24, title: 'Nicho del laboratorio con prensa', area: 'Laboratorio de calidad', x: 5.5, z: 9.4, yaw: 0 },
  { n: 25, title: 'Vista completa de la sala de proceso', area: 'Sala de proceso', x: 5.6, z: 9.4, yaw: 175 },
  { n: 26, title: 'pHmetro en calibración (buffer pH 10)', area: 'Laboratorio de calidad', x: 7.2, z: 9.45, yaw: 0 },
  { n: 27, title: 'pHmetro y refractómetro', area: 'Laboratorio de calidad', x: 7.3, z: 9.55, yaw: 5 }
].map((p) => ({ ...p, src: `plantas/boquete/${String(p.n).padStart(2, '0')}.jpg` }));

/**
 * Recomendaciones de ubicación. Se pueden ver en 3D y agregar con un botón (pestaña «Planta»); además,
 * cada belt las incluye en su propuesta a partir del nivel indicado en `belt` (White: 5S y seguridad
 * básica, Yellow: desperdicios, Green: puntos de uso BPM/SST, Black: estación sanitaria por etapa).
 */
export const boqueteRecommendations = [
  { id: 'lavamanos-entrada', belt: 'green', type: 'lavamanos', name: 'Lavamanos de pedal (entrada al proceso)', x: 2.7, z: 3.8, rotY: 180, w: 0.6, d: 0.45, priority: 'alta', category: 'BPM', reason: 'Todo el personal pasa por aquí antes de entrar al pasillo: lavado de manos obligatorio antes de tocar el café (hoy no hay lavamanos visible). Lavamanos de pedal compacto junto a la puerta del cuarto frío, a un paso del pasillo.' },
  { id: 'pediluvio', belt: 'green', type: 'pediluvio', name: 'Pediluvio a la entrada del pasillo', x: 4.1, z: 4.6, rotY: 0, priority: 'alta', category: 'BPM', reason: 'Desinfecta las botas al pasar de la entrada (zona sucia) a la sala de proceso (zona limpia). Cabe en el ancho del pasillo y se puede pisar con el gato hidráulico.' },
  { id: 'perchero-epp', belt: 'green', type: 'perchero_epp', name: 'Perchero de EPP: fajas lumbares, arneses, delantales y botas', x: 6.2, z: 3.2, rotY: 90, priority: 'alta', category: 'SST', reason: 'Se recoge el EPP al entrar, antes del lavamanos. Las fajas lumbares quedan a mano para manipular canastas (~20 kg) y sacos (~27 kg); el arnés, para usar la escalera en trabajos en altura (aires acondicionados, luminarias).' },
  { id: 'lavamanos-lab', belt: 'green', type: 'lavamanos', name: 'Lavamanos del laboratorio', x: 8.85, z: 8.85, rotY: 0, w: 0.6, d: 0.45, priority: 'media', category: 'BPM / Calidad', reason: 'Para lavarse antes de muestrear y enjuagar electrodos y material sin salir del laboratorio (hoy solo hay agua destilada en el mesón).' },
  { id: 'herramientas', belt: 'green', type: 'almacen_herramientas', name: 'Panel de herramientas con siluetas', x: 8.98, z: 20.1, rotY: 90, priority: 'media', category: '5S – Seiton', reason: 'Junto a la lavadora, la mesa de sopladores y el filtro de agua, que son los equipos que requieren ajustes y mantenimiento frecuentes. Cada herramienta con su silueta: se ve de inmediato si falta.' },
  { id: 'lavamanos-linea', belt: 'black', type: 'lavamanos', name: 'Lavamanos de la línea húmeda', x: 9.15, z: 17.6, rotY: 90, w: 0.6, d: 0.45, priority: 'media', category: 'BPM', reason: 'En la pared de las ventanas, cerca de la acometida de agua de la ósmosis: quienes operan la lavadora y la despulpadora se lavan sin cruzar la sala.' },
  { id: 'casilleros', belt: 'white', type: 'casilleros', name: 'Casilleros para objetos personales', x: 6.15, z: 1.3, rotY: 90, priority: 'media', category: '5S / BPM', reason: 'En el laboratorio hay zapatos y cajas bajo el mesón: los objetos personales deben quedar fuera del área de proceso, en la entrada.' },
  { id: 'limpieza', belt: 'white', type: 'estacion_limpieza', name: 'Estación de limpieza con código de colores', x: 1.7, z: 23.23, rotY: 180, priority: 'media', category: '5S / BPM', reason: 'Jaladores, trapeadores y escobas colgados junto al área húmeda (no en el piso ni en la entrada), separados por color: producto / pisos / baños.' },
  { id: 'extintor-tablero', belt: 'white', type: 'extintor', name: 'Extintor ABC junto al tablero y cuarto frío', x: 0.32, z: 9.0, rotY: 270, priority: 'alta', category: 'SST', reason: 'No hay extintor visible dentro de la sala de proceso; el tablero de control y el cuarto frío son puntos de riesgo eléctrico.' },
  { id: 'extintor-co2', belt: 'white', type: 'extintor', name: 'Extintor CO₂ junto a la fermentación', x: 2.5, z: 21.4, rotY: 270, priority: 'media', category: 'SST', reason: 'Cubre el fondo de la sala (chiller, tanque y tablero del tanque). El CO₂ no deja residuos sobre equipos eléctricos ni sobre el café en fermentación.' },
  { id: 'botiquin', belt: 'white', type: 'botiquin', name: 'Botiquín de primeros auxilios', x: 9.18, z: 10.0, rotY: 90, priority: 'media', category: 'SST', reason: 'Visible desde la sala y el laboratorio, a la salida del pasillo.' },
  { id: 'residuos', belt: 'yellow', type: 'caneca', name: 'Punto ecológico (pulpa, flotes, empaques)', x: 8.0, z: 5.0, rotY: 90, priority: 'baja', category: 'Lean / Ambiental', reason: 'Los residuos (pulpa, cerezas flotes, empaques) salen de la planta y se acumulan en el exterior, junto al portón, para retirarlos sin cruzar el área de proceso.' },
  { id: 'carrete', belt: null, type: 'carrete_manguera', name: 'Carrete enrollador de manguera (pared de la ósmosis)', x: 9.2, z: 13.1, rotY: 90, priority: 'alta', category: 'SST / 5S', reason: 'Saca las mangueras del piso mojado (riesgo de tropiezo) y las deja junto al punto de agua de la ósmosis y la lavadora. Los belts ya enrollan las mangueras que se ven en las fotos.' }
];

/** Mejoras detectadas en las fotos, con el nivel (belt) en que se atienden. */
export const boqueteObservations = [
  { id: 'mangueras', title: 'Mangueras y cables sobre el piso mojado', belt: 'white', category: 'SST / 5S', photos: [10, 11, 19, 22], action: 'Enrollarlas en carretes junto al punto de agua y recogerlas después de cada limpieza.' },
  { id: 'piso', title: 'Parches de cemento y charcos en el piso', belt: 'green', category: 'BPM', photos: [13, 15, 19], action: 'Reparar con cerámica o epóxico sanitario y corregir la pendiente hacia el canal de drenaje.' },
  { id: 'canastas-altas', title: 'Columnas de canastas muy altas dentro del área de proceso', belt: 'white', category: 'SST / Lean', photos: [2, 16, 20, 25], action: 'Máximo 6 de alto (~1,9 m). Definir una zona de canastas limpias fuera de la zona húmeda y separar las sucias de las limpias.' },
  { id: 'despulpadora', title: 'La despulpadora está al inicio, junto a la báscula, pero en el proceso va después del lavado', belt: 'yellow', category: 'Lean – transporte', photos: [11, 14, 25], action: 'Ubicarla a continuación de la mesa de escurrido para que el café no se devuelva hacia la entrada.' },
  { id: 'pasillo', title: 'Todo el material entra y sale por un pasillo de ~1,2 m', belt: 'black', category: 'Lean / SST', photos: [6, 13], action: 'Evaluar una puerta de recepción directa a la sala de proceso; mientras tanto, demarcar el pasillo y definir horarios para no cruzar personas con material.' },
  { id: 'lab-personal', title: 'Objetos personales y cajas bajo el mesón del laboratorio', belt: 'white', category: '5S / BPM', photos: [7, 13, 24], action: 'Casilleros en la entrada; en el mesón solo equipos de medición y registros.' },
  { id: 'lab-electrico', title: 'Multitoma y cables en el piso del laboratorio; caja eléctrica abierta en el nicho', belt: 'white', category: 'SST', photos: [8, 23, 24], action: 'Canaletas, tomas a 1,2 m de altura y tapa en la caja eléctrica.' },
  { id: 'azulejos', title: 'Azulejos con manchas de óxido o humedad bajo el mesón', belt: 'green', category: 'BPM', photos: [7, 8, 23], action: 'Revisar posibles filtraciones, sellar y reemplazar los azulejos dañados.' },
  { id: 'cortina-tela', title: 'Cortina de tela en la puerta de entrada', belt: 'white', category: 'BPM', photos: [1, 6], action: 'Cortina sanitaria de tiras de PVC o puerta de cierre automático, con malla contra insectos.' },
  { id: 'trapeadores', title: 'Trapeadores colgados sin una estación definida', belt: 'white', category: '5S', photos: [4, 5], action: 'Estación de limpieza con código de colores, fuera de la zona de producto.' },
  { id: 'sin-lavamanos', title: 'No hay lavamanos visible antes de entrar al proceso', belt: 'green', category: 'BPM', photos: [4, 6], action: 'Lavamanos de pedal y pediluvio a la entrada del pasillo.' },
  { id: 'sin-extintor', title: 'No hay extintor visible dentro de la sala de proceso', belt: 'white', category: 'SST', photos: [10, 25], action: 'Extintor ABC junto al tablero de control y CO₂ junto al chiller.' },
  { id: 'wifi', title: 'Datos de conexión WiFi anotados a la vista', belt: 'white', category: 'Seguridad de la información', photos: [26, 27], action: 'Retirar la nota y cambiar la contraseña.' },
  { id: 'ph', title: 'El pHmetro marca «CONTAMINATED» durante la calibración', belt: 'green', category: 'Calidad (Medir)', photos: [27], action: 'Limpiar el electrodo, usar buffers frescos y llevar un registro de calibración: el pH es el límite crítico de la fermentación.' },
  { id: 'escalera', title: 'Escalera guardada dentro de la sala de proceso', belt: 'white', category: '5S', photos: [25], action: 'Guardarla en mantenimiento o en la entrada; usarla con arnés para trabajos en altura.' },
  { id: 'entrada-mezcla', title: 'En la entrada se mezclan molino, sillas, sacos y madera', belt: 'white', category: '5S', photos: [5], action: 'Definir una zona de muestras (molino) junto al laboratorio y retirar la madera que no se usa.' },
  { id: 'epp', title: 'El personal usa faja lumbar y botas, pero no hay un perchero o almacén de EPP visible', belt: 'green', category: 'SST', photos: [10, 19], action: 'Perchero de EPP en la entrada, con fajas, arneses, delantales y guantes.' }
];

export const boquetePlant = {
  id: 'boquete',
  version: BOQUETE_VERSION,
  name: 'Planta Boquete (modelo desde fotos)',
  site: boqueteSite,
  objects: boqueteObjects,
  photos: boquetePhotos,
  recommendations: boqueteRecommendations,
  observations: boqueteObservations,
  description: 'Beneficio húmedo de café: recepción y pesaje, lavadora de burbujas, mesa de escurrido con sopladores, despulpadora Bendig DPH-3, fermentación en tanque inoxidable con chiller (zona con cortina PVC), cuarto frío con tablero de control, laboratorio de calidad (pH y °Brix) y entrada con portón.'
};
