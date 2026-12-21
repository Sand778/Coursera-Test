// Planta de beneficio de café «Boquete», reconstruida a partir de 27 fotos y 2 videos y de la
// descripción del proceso hecha por el usuario.
//
// Sistema de coordenadas (metros): x = 0 en la pared oeste (pared de las canastas) y crece
// hacia el este (pared de las ventanas); z = 0 en la fachada norte (portón de entrada) y crece
// hacia el sur (pared del fondo de la sala de proceso).
//
// Las medidas son ESTIMADAS con referencias de las fotos (puertas de ~1 m y 2,1 m, losetas,
// estibas de 1,2 × 1,0 m, canastas de 60 × 40 × 31 cm, tablero de control) y con la proporción
// entre el frente del cuarto frío y el ancho de la sala. Use «📐 Calibrar medidas» en la app con
// una cinta métrica. Para actualizar la planta edite este archivo, suba BOQUETE_VERSION y
// recompile: la app actualiza el modelo y conserva lo que el usuario agregó.
//
// Versión 2: la oficina es un rincón pequeño (el muro del pasillo entra en la sala y la oficina
// queda en la esquina con la pared de las ventanas); la sala de proceso es más angosta; se
// quitaron la hidrolavadora y las mangueras (solo están durante el lavado); el flujo es el real:
// sacos en pallets → flotación con ozono → secador por aire pegado y perpendicular → llenado de
// canastas → pesaje a 20 kg con cintillo por finca → pallet por finca → cuarto frío.
//
// Versión 3: plan de canastas por belt (los equipos no se mueven, las canastas sí), lavamanos y
// fuentes de agua fijos en pared con su espacio reservado, y mejoras propias (bebedero, control
// de plagas, tablero visual de producción).
//
// Versión 4: no hay zona de fermentación (ni cortina PVC, tanque o chiller): la planta solo hace
// flote y secado de la cereza para guardarla en el cuarto frío en canastas de 20 kg.
//
// Versión 5: el muro del pasillo no entra en la sala: termina en el quiebre, donde está la
// oficina (mesón y silla mirando a la pared, sin más fondo). Las canastas quedan junto al secado
// y al pesaje, con paso para caminar; el flujo pasa por el pasillo y vuelve al portón (despacho).
//
// Versión 6 (25 fotos nuevas): la flotación y el secador están al fondo de la sala, casi pegados
// a la pared (junto al filtro de azulejo azul y a la puerta de la bodega). Detrás de la sala hay
// una bodega (cortina de PVC, rampa, salida de emergencia) donde se guardan canastas, el tanque
// inox con su chiller, la hidrolavadora, repuestos y herramientas. El baño tiene vestíbulo
// (puerta de madera), lavamanos, inodoro, ducha y ventanita; el cuarto frío está vacío, con piso
// de aluminio, y su puerta gris queda al centro.
//
// Versión 7: datos de placa de la flotación (Tengsheng TS-X200E, 2,6 kW) y del secador
// (Tengsheng TS-ZD15, 2,5 kW) con sus motores (soplador de burbujas PXG-0.75 de 0,75 kW y dos
// vibradores PT-MVE 200/1-40). Capacidad de referencia del fabricante: 1000 kg/h.

export const BOQUETE_VERSION = 7;

const W = 9.5; // ancho total del terreno modelado (incluye el exterior al este)
const WP = 7.2; // ancho de la sala de proceso (de la pared de las canastas a la de las ventanas)
const HALL = 6.5; // ancho de la entrada (fachada con ventana, puerta de vidrio y portón)
const L = 23.5; // largo total del edificio (entrada + cuarto frío + sala de proceso)
const CX = 3.2; // ancho del cuarto frío / borde oeste del pasillo
const PX = 4.4; // borde este del pasillo
const NW = 8.45; // línea del quiebre: frente del cuarto frío, fin del pasillo y pared de la oficina
const BOD = 29.0; // fondo de la bodega (detrás de la sala de proceso)
const SD = 29.8; // largo del terreno modelado (incluye el patio detrás de la salida de emergencia)
const BATH = 5.1; // pared entre el vestíbulo (puerta de madera) y el baño

export const boqueteSite = {
  width: W,
  depth: SD,
  height: 3.2,
  floor: 'tile',
  dockIn: { x: 5.1, z: 0 },
  dockOut: { x: 5.1, z: 0 },
  dockInLabel: 'ENTRADA Y DESPACHO · PORTÓN',
  // Flujo real del café: entra por el portón (sacos en pallets) y termina en el cuarto frío
  flowDocks: { dockIn: { x: 5.6, z: 0.35 }, dockOut: { x: 4.4, z: 0.35 } },
  minTravel: 52, // recorrido mínimo del ciclo completo con la línea al fondo (portón → pasillo → línea → cuarto frío → portón)
  // Recorrido real del café (para la flecha del flujo y la distancia): entra por el portón, pasa
  // por el pasillo, hace el circuito de la sala, entra al cuarto frío y sale por la puerta gris
  // hacia el portón, donde se carga el camión a Panamá. {stage} = centro de esa etapa.
  flowRoute: [
    { x: 5.6, z: 0.35, label: 'Entrada (portón)' },
    { stage: 'recepcion' },
    { x: 3.8, z: 3.6, label: 'Pasillo' },
    { x: 3.8, z: 9.2 },
    { stage: 'lavado' },
    { stage: 'secado' },
    { stage: 'empaque' },
    { stage: 'almacen_pt' },
    { x: 2.4, z: 11.0, label: 'Paso de pallets' },
    { x: 0.65, z: 9.4, label: 'Puerta del cuarto frío' },
    { x: 0.9, z: 7.2, label: 'Cuarto frío' },
    { x: 1.75, z: 5.2 },
    { x: 1.75, z: 3.4, label: 'Puerta gris' },
    { x: 2.9, z: 1.2 },
    { x: 4.4, z: 0.35, label: 'Despacho: camión a Panamá' }
  ],
  // Etapas del flujo de esta planta (la despulpadora no es parte de la línea de cereza)
  stageOrder: ['recepcion', 'lavado', 'secado', 'empaque', 'almacen_pt'],
  stageOnly: true,
  stageNames: {
    recepcion: 'Recepción de sacos',
    lavado: 'Flotación con ozono',
    secado: 'Secado por aire',
    empaque: 'Llenado y pesaje (20 kg)',
    almacen_pt: 'Pallets por finca'
  },
  // Cuadrilla: 3 puestos fijos + 1 ayudante general
  crew: {
    min: 3,
    recommended: 4,
    supportLoad: 0.6,
    roles: [
      { name: 'Flotación con ozono', stage: 'lavado', text: 'abre los sacos, vierte la cereza en el agua con ozono y vigila la flotación' },
      { name: 'Llenado de canastas', stage: 'secado', text: 'recibe la cereza al final del secador, llena la canasta, la empuja y pone otra vacía' },
      { name: 'Pesaje y cintillo', stage: 'empaque', text: 'pesa cada canasta a 20 kg, le pone el cintillo de color de la finca y arma el pallet' },
      { name: 'Ayudante general', stage: null, text: 'mueve los pallets con el gato (portón → flotación, pallets → cuarto frío), repone canastas vacías y cubre relevos' }
    ]
  },
  // La optimización Six Sigma reordena solo la sala de proceso; lo demás es estructura fija.
  workArea: { x0: 0, z0: 8.45, x1: WP, z1: L, dockIn: { x: 3.8, z: 8.45 }, dockOut: { x: 0.65, z: 8.45 } },
  // Zona de etiqueta roja (5S) en el exterior, junto al portón: lo innecesario sale de la planta.
  redTagArea: { x0: 6.8, z0: 0.6, x1: 9.2, z1: 3.2, label: 'Etiqueta roja (exterior)' },
  // Pasillo principal: el paso de los pallets con el gato hidráulico, frente al cuarto frío y al
  // pasillo, que une la llegada de sacos, la flotación, los pallets por finca y el cuarto frío.
  mainAisle: { x0: 0.3, x1: 5.1, z0: 9.8, z1: 11.4 },
  aisleMin: 1.6, // gato hidráulico manual (no hay montacargas)
  boxName: 'Canastas', // unidad de 20 kg de esta planta
  // Un lugar para cada cosa (5S Seiton): equipos que no son de la línea y dónde conviene dejarlos
  homes: [
    { type: 'despulpadora_dph3', x: 5.6, z: 12.9, rotY: 0, reason: 'en el lado de las ventanas, lejos de la línea y del paso de los pallets al cuarto frío: no se usa en la línea de cereza' }
  ],
  // Canastas: los equipos no se mueven, las canastas sí. Reserva en carriles contra la pared oeste
  // (máximo 6 de alto) y supermercado de canastas vacías junto a quien llena (salida del secador).
  // Puestos fijos de la línea (para medir la distancia al lavamanos más cercano)
  workstations: [
    { x: 4.7, z: 17.4, label: 'Flotación' },
    { x: 3.2, z: 20.95, label: 'Llenado de canastas' },
    { x: 2.05, z: 19.55, label: 'Pesaje' }
  ],
  crateFlow: {
    perHour: 45, // canastas de 20 kg por hora con la línea a 900 kg/h (el pesaje es el puesto más lento)
    fillPoint: { x: 3.2, z: 20.95 },
    maxLevels: 6,
    supermarket: { x0: 1.85, x1: 3.05, z0: 21.6, z1: 22.9 },
    lanes: [
      { x0: 0.45, x1: 0.85, z0: 16.0, z1: 23.2, rows: 1, axis: 'z', label: 'Pared oeste (pesaje y secado)' },
      { x0: 0.45, x1: 1.25, z0: 12.0, z1: 15.6, rows: 2, axis: 'z', label: 'Pared oeste (junto a los pallets por finca)' }
    ]
  },
  keepOut: [
    { x0: 3.0, x1: 4.6, z0: 8.45, z1: 10.0, label: 'Salida del pasillo' },
    { x0: 0.0, x1: 1.6, z0: 8.45, z1: 9.9, label: 'Puerta del cuarto frío' },
    { x0: 1.8, x1: 2.9, z0: 8.92, z1: 9.9, label: 'Frente del tablero de control' },
    { x0: PX, x1: WP, z0: NW, z1: 9.75, label: 'Oficina' },
    { x0: 0.85, x1: 1.5, z0: 16.0, z1: 23.3, label: 'Paso para caminar entre las canastas' },
    { x0: 4.3, x1: 5.15, z0: 16.7, z1: 18.4, label: 'Puesto de flotación' },
    { x0: 2.6, x1: 3.65, z0: 20.15, z1: 21.55, label: 'Puesto de llenado de canastas' },
    { x0: 1.5, x1: 2.55, z0: 18.95, z1: 20.15, label: 'Puesto de pesaje' },
    { x0: 3.0, x1: 4.25, z0: 21.6, z1: L, label: 'Paso a la bodega' }
  ],
  walls: [
    // Fachada norte de la entrada: ventana con reja, puerta de vidrio con cortina y portón enrollable
    { a: [0, 0], b: [HALL, 0], kind: 'exterior', openings: [
      { at: 1.0, w: 1.1, sill: 0.9, h: 1.3, kind: 'window', bars: true },
      { at: 2.6, w: 0.95, h: 2.1, kind: 'glassdoor', curtain: true, curtainSide: 1 },
      { at: 4.1, w: 2.0, h: 2.7, kind: 'roller' }
    ] },
    // Pared este de la entrada y del baño (ventanita de celosía del baño, sobre el inodoro)
    { a: [HALL, 0], b: [HALL, NW], kind: 'exterior', openings: [{ at: 6.05, w: 0.5, sill: 1.75, h: 0.4, kind: 'window' }] },
    // Pared del quiebre, detrás de la oficina (ventanita alta sobre el mesón)
    { a: [HALL, NW], b: [WP, NW], kind: 'exterior', openings: [{ at: 0.08, w: 0.55, sill: 1.6, h: 0.5, kind: 'window' }] },
    // Pared este de la sala de proceso (ventanas con reja)
    { a: [WP, NW], b: [WP, L], kind: 'exterior', openings: [
      { at: 2.65, w: 1.6, sill: 0.95, h: 1.35, kind: 'window', bars: true },
      { at: 5.95, w: 1.6, sill: 0.95, h: 1.35, kind: 'window', bars: true }
    ] },
    // Pared del fondo de la sala: cortina de PVC (tanque guardado detrás) y paso con marco negro a la bodega
    { a: [0, L], b: [WP, L], kind: 'interior', t: 0.2, openings: [
      { at: 1.5, w: 1.6, h: 2.6, kind: 'pvc' },
      { at: 3.1, w: 1.0, h: 2.2, kind: 'frame' }
    ] },
    // Bodega (detrás de la sala de proceso) con salida de emergencia al patio
    { a: [WP, L], b: [WP, BOD], kind: 'exterior' },
    { a: [WP, BOD], b: [0, BOD], kind: 'exterior', openings: [{ at: WP - 5.7, w: 0.9, h: 2.1, kind: 'door' }] },
    { a: [0, BOD], b: [0, 0], kind: 'exterior' },
    // Interiores
    { a: [PX, 4.0], b: [PX, NW], kind: 'interior' }, // muro este del pasillo: termina en el quiebre
    { a: [PX, 4.0], b: [HALL, 4.0], kind: 'interior', openings: [{ at: 0.95, w: 0.8, h: 2.05, kind: 'door' }] }, // puerta de madera al vestíbulo
    { a: [PX, BATH], b: [HALL, BATH], kind: 'interior', openings: [{ at: 1.15, w: 0.75, h: 2.0, kind: 'door' }] }, // puerta blanca del baño
    { a: [PX, NW], b: [HALL, NW], kind: 'interior', openings: [{ at: 0.05, w: 1.3, h: 2.2, kind: 'opening' }] }, // pared de la oficina con el nicho
    { a: [4.45, 7.75], b: [5.75, 7.75], kind: 'interior' }, // fondo del nicho (poco profundo)
    { a: [5.75, 7.75], b: [5.75, NW], kind: 'interior' }
  ],
  rooms: [
    { name: 'Recepción / entrada', x0: 0, z0: 0, x1: HALL, z1: 4.0, ceiling: 3.0, lx: 2.6, lz: 0.9 },
    { name: 'Pasillo', x0: CX, z0: 4.0, x1: PX, z1: 8.45, ceiling: 2.7, lx: 3.8, lz: 7.4 },
    { name: 'Vestíbulo', x0: PX, z0: 4.0, x1: HALL, z1: BATH, lx: 4.9, lz: 4.75 },
    { name: 'Baño', x0: PX, z0: BATH, x1: HALL, z1: 7.75, lx: 4.95, lz: 6.4 },
    { name: 'Cuarto frío', x0: 0, z0: 4.05, x1: CX, z1: 8.45, lx: 1.6, lz: 5.0 },
    { name: 'Oficina', x0: PX, z0: NW, x1: WP, z1: 9.75, lx: 5.6, lz: 9.55 },
    { name: 'Sala de proceso', x0: 0, z0: 8.45, x1: WP, z1: L, ceiling: 3.0, lx: 3.6, lz: 14.6 },
    { name: 'Bodega (atrás)', x0: 0, z0: L, x1: WP, z1: BOD, ceiling: 3.0, lx: 3.6, lz: 27.2 },
    { name: 'Exterior', x0: HALL, z0: 0, x1: W, z1: NW, label: false },
    { name: 'Exterior', x0: WP, z0: NW, x1: W, z1: SD, label: false },
    { name: 'Patio', x0: 0, z0: BOD, x1: WP, z1: SD, label: false }
  ],
  voids: [
    { x0: HALL, z0: 0, x1: W, z1: NW },
    { x0: WP, z0: NW, x1: W, z1: SD },
    { x0: 0, z0: BOD, x1: WP, z1: SD }
  ],
  drains: [{ x0: 3.65, x1: 3.95, z0: 9.4, z1: 20.4 }],
  patches: [
    { x0: CX, x1: PX, z0: 8.45, z1: 9.1, color: '#8a8d8c' },
    { x0: PX, x1: WP - 0.1, z0: 9.6, z1: 9.75, color: '#7f8282' }, // bordillo de cemento de la oficina
    { x0: PX, x1: PX + 0.15, z0: NW, z1: 9.75, color: '#7f8282' },
    { x0: 1.2, x1: 2.3, z0: 10.4, z1: 11.0, color: '#9c8a55' },
    { x0: 0.9, x1: 3.4, z0: 2.6, z1: 4.0, color: '#9a9d9c' },
    // bodega: piso de concreto pintado, rampa de concreto desde la sala y base de baldosa
    { x0: 0, x1: WP, z0: L, z1: BOD, color: '#7d8a7b' },
    { x0: 2.95, x1: 4.25, z0: L, z1: L + 1.5, color: '#a5a8a6', y: 0.009 },
    // vestíbulo y baño: baldosa beige
    { x0: PX, x1: HALL, z0: 4.0, z1: 7.75, color: '#d9cdb5' }
  ],
  decor: [
    { kind: 'tiles', a: [WP - 0.12, 21.6], b: [WP - 0.12, L - 0.1], y0: 0.9, y1: 1.55, color: '#1e63b5' },
    { kind: 'sign', text: '➜ RUTA DE EVACUACIÓN', x: WP - 0.2, y: 2.25, z: 13.0 },
    { kind: 'sign', text: 'SALIDA · CAMIÓN A PANAMÁ', x: 4.6, y: 2.9, z: 0.3 },
    { kind: 'sign', text: '🧯 EXTINTOR', x: 4.6, y: 1.9, z: 3.85 },
    { kind: 'sign', text: 'SALIDA (emergencia)', x: 5.25, y: 2.35, z: BOD - 0.2 },
    // cortina de tiras de PVC que encierra el tanque inox y el ablandador guardados en la bodega
    { kind: 'pvc', a: [3.05, L + 0.1], b: [3.05, L + 2.45], h: 2.7 },
    { kind: 'pvc', a: [0.1, L + 2.45], b: [3.05, L + 2.45], h: 2.7 },
    // azulejo del baño hasta media altura con cenefa
    { kind: 'tiles', a: [HALL - 0.11, BATH + 0.05], b: [HALL - 0.11, 7.7], y0: 0.05, y1: 1.25, color: '#e6d8bb' },
    { kind: 'tiles', a: [HALL - 0.115, BATH + 0.05], b: [HALL - 0.115, 7.7], y0: 1.25, y1: 1.33, color: '#5b8fd1' }
  ],
  // Puntos de control adaptados a este proceso (cereza fresca a cuarto frío)
  pcc: [
    {
      id: 'pcc_recepcion', title: 'Recepción de cereza en sacos (lote por finca)',
      hazard: 'Cereza sobremadura, fermentada o con materias extrañas; mezcla de fincas en un mismo lote.',
      limit: 'Cereza madura ≥ 90 %, sin olor a fermento ni moho; cada pallet identificado con su finca.',
      monitoring: 'Revisión visual y de olor de los sacos; registro de finca, fecha y número de sacos.',
      frequency: 'Cada entrega', responsible: 'Recepción / ayudante general',
      corrective: 'Separar los sacos dudosos y procesarlos aparte o rechazarlos; registrar la causa.',
      verification: 'Revisión semanal de los registros de recepción.',
      record: 'Formato de recepción por finca (sacos, latas, kg estimados)', S: 7, O: 4, D: 4
    },
    {
      id: 'pcc_lavado', kind: 'PCC', title: 'Flotación con agua ozonizada',
      hazard: 'Contaminación microbiológica de la cereza si el agua no está desinfectada o se reutiliza demasiado.',
      limit: 'Ozono disuelto dentro del rango del fabricante del generador; agua cambiada en cada cambio de finca; flotes retirados.',
      monitoring: 'Indicador del generador de ozono (o kit de ozono disuelto) y aspecto del agua.',
      frequency: 'Al iniciar cada lote y cada hora', responsible: 'Operario de flotación',
      corrective: 'Detener la alimentación de cereza hasta restablecer el ozono; cambiar el agua; volver a lavar lo afectado.',
      verification: 'Mantenimiento del generador según el fabricante y análisis de agua periódico.',
      record: 'Registro de ozono y cambios de agua por lote', S: 7, O: 4, D: 5
    },
    {
      id: 'pcc_secado', kind: 'PC', title: 'Secado por aire (escurrido)',
      hazard: 'Cereza con agua libre en la canasta: fermentación y pérdida de calidad en el cuarto frío.',
      limit: 'Sin agua libre visible al llenar la canasta; sopladores funcionando.',
      monitoring: 'Revisión visual de cada canasta al llenarla.',
      frequency: 'Cada canasta', responsible: 'Operario de llenado',
      corrective: 'Reducir la alimentación o repasar la cereza por el secador.',
      verification: 'Revisión diaria del secador y sus sopladores.',
      record: 'Lista de chequeo diaria del secador', S: 5, O: 4, D: 3
    },
    {
      id: 'pcc_empaque', kind: 'PCC', title: 'Pesaje a 20 kg y cintillo por finca',
      hazard: 'Canastas fuera de peso y pérdida de trazabilidad (cintillo equivocado o faltante).',
      limit: '20 kg ± 0,2 kg por canasta; cintillo del color de la finca en todas las canastas del lote.',
      monitoring: 'Pesaje de cada canasta en la pesa verificada; revisión del cintillo antes de apilar.',
      frequency: 'Cada canasta', responsible: 'Operario de pesaje',
      corrective: 'Ajustar el peso de la canasta; reetiquetar y separar si hay mezcla de fincas.',
      verification: 'Verificación diaria de la pesa con una pesa patrón; Cp/Cpk semanal de los pesos registrados.',
      record: 'Planilla de pesaje por finca (canastas, kg, color de cintillo)', S: 6, O: 4, D: 3
    },
    {
      id: 'pc_cuartofrio', kind: 'PC', title: 'Cuarto frío (canastas por finca)',
      hazard: 'Calentamiento o fermentación de la cereza si la temperatura sube o la puerta queda abierta; mezcla de fincas.',
      limit: 'Temperatura dentro del rango definido para la cereza (el controlador marcaba 6,4 °C en la foto); puerta cerrada; canastas sobre pallets y separadas por finca.',
      monitoring: 'Lectura del controlador de temperatura y revisión del orden por finca.',
      frequency: 'Al cargar cada pallet y cada 4 horas', responsible: 'Ayudante general',
      corrective: 'Cerrar la puerta y revisar el equipo; si la temperatura estuvo fuera de rango, evaluar el lote antes de despacharlo.',
      verification: 'Revisión semanal del registro y verificación del termómetro.',
      record: 'Registro de temperatura del cuarto frío', S: 6, O: 3, D: 3
    }
  ],
  // Pasos propios de esta planta en cada belt (además de los generales)
  beltNotes: {
    white: [
      { tool: '5S para producir', title: 'Lo del lavado no se queda durante la producción', what: 'La hidrolavadora y las mangueras solo se usan al lavar la planta: al terminar, las mangueras se enrollan en el carrete y la hidrolavadora se guarda junto a él. Durante la producción el piso queda libre.', why: 'Mangueras sobre un piso mojado = tropiezos y caídas cargando canastas de 20 kg. Cada cosa en su lugar también acorta la preparación del lavado.' }
    ],
    yellow: [
      {
        tool: 'Mapa del flujo de la cereza (VSM)', title: 'Flujo en U: de los sacos al cuarto frío',
        what: 'Recepción de sacos en pallets (portón) → pasillo → flotación con ozono (se abren los sacos y la cereza cae al agua) → banda → secador por aire, pegado y perpendicular a la flotación → llenado de canastas al final del secador → pallet a la izquierda → pesaje a 20 kg y cintillo de la finca → pallet por finca → cuarto frío.',
        why: 'La cereza avanza siempre hacia adelante y termina junto al cuarto frío, al lado de donde entró: sin cruces ni retrocesos y con viajes cortos del gato hidráulico.',
        list: ['Recepción de sacos (pallets)', 'Flotación con ozono', 'Secado por aire', 'Llenado de canastas', 'Pesaje 20 kg + cintillo', 'Pallet por finca', 'Cuarto frío']
      }
    ],
    green: [
      { tool: 'Trabajo estandarizado por lote', title: 'Un lote = una finca', what: 'Cada finca se procesa por separado: un color de cintillo por finca, registro del lote (finca, fecha, sacos, canastas y kg) y, al cambiar de finca, se vacía la flotación, se cambia el agua y se termina el pallet antes de empezar el siguiente.', why: 'Sin mezcla de fincas se puede pagar y vender cada café por su calidad y rastrear cualquier reclamo hasta la finca y el día.' },
      { tool: 'Mantenimiento autónomo (TPM) con los datos de placa', title: 'Revisar los equipos contra su placa', what: 'Lista diaria y semanal: corriente del soplador de burbujas (placa 6,0 A) y de los vibradores (0,83 A), pernos de los vibradores apretados, toma de aire del soplador limpia y seca, tubo de ozono sin humedad, banda elevadora centrada y horas de trabajo de cada equipo.', why: 'Un motor que consume más corriente que su placa avisa antes de quemarse: se detecta la falla a tiempo y la línea no se detiene en plena cosecha.', list: ['Soplador PXG-0.75: ≤ 6,0 A, 220 V', 'Vibradores PT-MVE: ≤ 0,83 A (Δ 220 V), pernos apretados', 'Flotación 2,6 kW + secador 2,5 kW = 5,1 kW', 'Registrar horas de operación por equipo'] },
      { tool: 'Balanceo de puestos', title: '3 puestos fijos + 1 ayudante general', what: '1) Flotación: abre los sacos y vigila el agua con ozono. 2) Llenado: recibe la cereza al final del secador y cambia la canasta llena. 3) Pesaje: pesa a 20 kg, pone el cintillo y arma el pallet. 4) Ayudante: mueve pallets (portón → flotación, pallets → cuarto frío), repone canastas vacías y cubre relevos.', why: 'Con menos de 3 personas los puestos se turnan y la línea se detiene a ratos; el ayudante evita que los puestos fijos dejen la línea para mover pallets o ir al baño.' }
    ],
    black: [
      { tool: 'SMED (cambio rápido)', title: 'Cambio de finca en minutos', what: 'Lista de pasos para el cambio de lote: cerrar el pallet de la finca anterior, vaciar flotes, cambiar el agua y verificar el ozono, limpiar la salida del secador, cambiar el color de cintillo y abrir la planilla del nuevo lote. Lo que se puede preparar antes (canastas, cintillos, pallet vacío) se prepara mientras la línea corre.', why: 'Cada minuto de cambio es un minuto sin producir; estandarizarlo reduce la parada y el riesgo de mezclar fincas.' },
      { tool: 'OEE de la línea', title: 'Eficiencia contra la capacidad de placa', what: 'OEE = disponibilidad × rendimiento × calidad. Disponibilidad: horas que la línea corre ÷ horas del turno. Rendimiento: kg/h reales (Producción) ÷ capacidad de referencia (1000 kg/h). Calidad: canastas dentro de 20 ± 0,2 kg ÷ canastas pesadas.', why: 'Separa las pérdidas: paradas (cambios de finca, fallas), velocidad (alimentación irregular) y calidad (canastas fuera de peso). Así se ataca la que más pesa.' },
      { tool: 'Ergonomía (NIOSH)', title: 'Canastas de 20 kg', what: 'Rotar los puestos de llenado y pesaje cada 2 horas, apilar las canastas entre la rodilla y el hombro, usar el gato para mover los pallets y la faja lumbar solo como recordatorio de postura.', why: 'Con la línea a su capacidad se levantan unas 45 canastas por hora: es una carga alta para la espalda. Rotar y no apilar por encima del hombro previene lesiones y ausencias.' }
    ]
  },
  // Orden de la bodega por belt (5S): la optimización de la sala no la toca; cada nivel la ordena un
  // poco más. Los objetos se identifican por su rol (role) en la lista de objetos.
  areaPlans: [
    {
      id: 'bodega',
      name: 'Bodega (atrás)',
      area: { x0: 0, x1: WP, z0: L, z1: BOD },
      levels: {
        white: {
          tool: '5S en la bodega (Seiri, Seiton y seguridad)',
          title: 'Bodega: canastas a una altura segura y la salida de emergencia libre',
          what: 'Bajar las canastas de ~10 a máximo 7 de alto en columnas estables; sacar los bidones del camino a la salida y dejarlos tras la cortina, con el tanque y el ablandador guardados; llevar la escalera de la sala a la bodega; marcar el camino libre de la puerta de la sala a la salida de emergencia.',
          why: 'Columnas de canastas hasta el techo se caen al sacar una, y una salida de emergencia con cosas en el camino no sirve. Es lo primero, antes de ordenar.',
          moves: [
            { role: 'bod_canastas', x: 5.45, z: 24.35, w: 2.3, d: 1.6, h: 2.17, label: 'Canastas de la bodega: de ~10 a 7 de alto (2,3 × 1,6 m de base)' },
            { role: 'bod_bidones', x: 0.85, z: 25.2, rotY: 90, label: 'Bidones: fuera del camino a la salida, tras la cortina de PVC' },
            { role: 'bod_pinturas', x: 0.72, z: 26.2, label: 'Pinturas: separadas de la pared y en su zona (luego, a un gabinete de químicos)' },
            { role: 'escalera', x: 5.95, z: 25.75, rotY: 90, label: 'Escalera de la sala: guardada en la bodega, junto al equipo de lavado' }
          ],
          zones: [
            { x0: 3.0, x1: 4.25, z0: L, z1: L + 1.5, label: 'Rampa', color: '#ffd54f' },
            { x0: 4.1, x1: 4.85, z0: L + 1.5, z1: BOD, label: 'Paso libre · salida de emergencia', color: '#ffd54f' }
          ]
        },
        yellow: {
          tool: '5S – Seiton en la bodega (zonas marcadas)',
          title: 'Bodega por zonas: cada cosa con su lugar y su letrero',
          what: 'Zonas pintadas y rotuladas: canastas limpias junto a la puerta de la sala; repuestos y accesorios inox en la estantería; equipo de lavado (hidrolavadora, mangueras en carrete, estación de limpieza); agua caliente y lavado de utensilios (calentador, barriles, lavavajillas, lavadero); taller y herramientas en la mesa; químicos y pinturas aparte; equipos guardados (tanque y chillers) con etiqueta roja.',
          why: 'Con zonas marcadas cualquiera encuentra y devuelve las cosas sin preguntar, y se ve de inmediato lo que sobra o lo que falta (desperdicio de búsqueda y de movimiento).',
          zones: [
            { x0: 4.3, x1: 6.5, z0: L + 0.05, z1: L + 1.7, label: 'Canastas limpias', color: '#26a69a' },
            { x0: 6.55, x1: 7.1, z0: L + 1.4, z1: L + 2.65, label: 'Repuestos e inox', color: '#78909c' },
            { x0: 5.65, x1: 7.1, z0: L + 2.65, z1: L + 3.72, label: 'Equipo de lavado', color: '#42a5f5' },
            { x0: 4.85, x1: 5.65, z0: L + 2.7, z1: L + 3.5, label: 'Calentador y gas', color: '#ff7043' },
            { x0: 4.85, x1: 7.1, z0: L + 3.75, z1: BOD - 0.05, label: 'Utensilios', color: '#ef6c00' },
            { x0: 0.1, x1: 4.1, z0: L + 3.0, z1: BOD - 0.05, label: 'Taller', color: '#8d6e63' },
            { x0: 0.1, x1: 0.95, z0: L + 2.4, z1: L + 3.05, label: 'Químicos', color: '#ab47bc' },
            { x0: 0.1, x1: 3.05, z0: L + 0.05, z1: L + 2.4, label: 'Equipos guardados', color: '#e53935' }
          ]
        },
        green: {
          tool: 'Inventario de la bodega con mínimos (FIFO)',
          title: 'Lo que hay en la bodega, contado en la app',
          what: 'Las canastas limpias, los repuestos (membranas, cartuchos, accesorios inox, mangueras), las pinturas y los equipos guardados quedan en el almacén «Bodega» del inventario, con mínimos de reposición. Las canastas limpias salen en orden de llegada (FIFO) y las que vuelven sucias se lavan antes de guardarlas.',
          why: 'Sin inventario, los repuestos se compran cuando ya hacen falta (paradas) y las canastas sucias se mezclan con las limpias (riesgo de contaminación).'
        },
        black: {
          tool: 'Kanban de canastas desde la bodega',
          title: 'La bodega abastece al supermercado de quien llena',
          what: 'El paso a la bodega queda a ~2,5 m de quien llena y las canastas limpias a ~5 m: el ayudante trae una columna de canastas limpias cada vez que el supermercado baja a la señal (tarjeta o marca en el piso). Las canastas vacías nunca se acumulan en la sala más allá del supermercado y los carriles definidos.',
          why: 'Reposición por señal (pull) en lugar de "por si acaso": la sala queda despejada y quien llena nunca se queda sin canastas.'
        }
      }
    }
  ]
};

// [tipo, nombre, x, z, rotY, extra]
const O = (type, name, x, z, rotY = 0, extra = {}) => ({ type, name, x, z, rotY, ...extra });

// Datos de placa (fotos 53–60). La capacidad en kg/h no está en las placas: la de referencia es
// la que publica el fabricante para el modelo TS-X200 (verduras); hay que confirmarla con cereza.
const FLOTACION = {
  name: 'Bubble washer (lavadora de burbujas con ozono)',
  maker: 'Zhaoqing Tengsheng Machinery Co., Ltd (China)',
  model: 'TS-X200E',
  serial: 'TS2730',
  date: '2026-05-26',
  powerKw: 2.6,
  voltage: 220,
  hz: 60,
  phases: 1,
  capacityKgH: 1000,
  size: '≈ 2,25 × 0,94 × 1,28 m (TS-X200 de catálogo; la versión E trae banda elevadora)',
  capacityNote: 'La placa no indica la capacidad. El fabricante publica 1000 kg/h para el TS-X200 con verduras; con cereza de café hay que confirmarla cronometrando un lote (kg ÷ horas de línea).',
  components: [
    { name: 'Soplador de anillo «bomba gris» (hace las burbujas)', model: 'POPULA PXG-0.75 · motor YY801-2', powerKw: 0.75, voltage: 220, hz: 60, phases: 1, amps: '6,0', rpm: 3360, extra: 'Caudal 40–70 m³/h · presión 11,9–7,4 kPa · vacío 8 kPa · IP44 · aislamiento B · eficiencia IE2 75 % · servicio continuo S1 · fabricado 2026-04' },
    { name: 'Bomba de agua «bomba azul» (recircula y rocía el agua)', model: 'sin placa en las fotos' },
    { name: 'Generador de ozono (tubo y fuente de alto voltaje)', model: 'sin placa en las fotos' },
    { name: 'Motor de la banda elevadora', model: 'sin placa en las fotos' }
  ],
  photos: [54, 55, 56, 57, 58]
};
const SECADOR = {
  name: 'Vibrator air dryer (secador vibratorio por aire)',
  maker: 'Zhaoqing Tengsheng Machinery Co., Ltd (China)',
  model: 'TS-ZD15',
  serial: 'TS2729',
  date: '2026-05-26',
  powerKw: 2.5,
  voltage: 220,
  hz: 60,
  phases: 1,
  capacityKgH: null,
  size: '≈ 2,5 × 1,05 × 1,45 m (TS-ZD15 de catálogo, versión de 380 V)',
  capacityNote: 'El fabricante no publica la capacidad del TS-ZD15. Se compró junto con la flotación (series consecutivas TS2729 y TS2730, misma fecha), así que se toma la misma capacidad de la línea: 1000 kg/h. Confirmar con un lote cronometrado.',
  components: [
    { name: 'Vibradores (motores naranja: sacuden la malla)', count: 2, model: 'PUTIAN PT-MVE 200/1-40', powerKw: 0.05, powerLabel: 'potencia de vibración', voltage: 'Δ 220 / Y 380', hz: 50, phases: 3, amps: '0,83 (Δ) / 0,48 (Y)', rpm: 960, extra: 'Fuerza de vibración 1,8 kN · 6 polos · IP66 · aislamiento H · S1 · 19,5 kg cada uno · fabricados 2026-04. Son trifásicos de 50 Hz: confirmar cómo los alimenta el tablero del secador (variador).' },
    { name: 'Sopladores (ventiladores negros con motor gris: soplan aire sobre la cereza)', count: 4, model: 'sin placa en las fotos', extra: 'Se llevan casi toda la potencia del secador (≈ 0,5 kW cada uno, estimado).' }
  ],
  photos: [53, 59, 60]
};

export const boqueteObjects = [
  // ---------- Estructura y equipos fijos ----------
  O('cuarto_frio', 'Cuarto frío', 1.6, 6.25, 0, { w: CX, d: 4.4, h: 2.75, fixed: true, params: { doorX: -0.95, rearDoorX: 0.15, panelColor: '#eef1f3', empty: true, floor: 'diamond', lights: true }, notes: 'Panel aislado, vacío y limpio, con piso de aluminio antideslizante. Puerta principal hacia la sala (controlador de temperatura: marcaba 6,4 °C) y puerta gris al centro del fondo, hacia la entrada. Aquí terminan las canastas pesadas, por finca.' }),
  O('tablero_control', 'Tablero de control inox', 2.35, 8.72, 0, { fixed: true, notes: 'Unos 15 controladores digitales, selectores, parada de emergencia y 3 pantallas.' }),
  O('nicho_lab', 'Nicho de la oficina (prensa)', 5.1, 8.1, 0, { fixed: true, notes: 'Marco metálico negro con repisa superior, azulejo beige, prensa manual roja; abajo cajas y botas.' }),
  O('meson_lab', 'Escritorio de la oficina contra la pared (pHmetro, refractómetro)', 6.45, 8.73, 0, { w: 1.3, fixed: true, notes: 'Mesón galvanizado sobre ménsulas, contra la pared del quiebre y bajo la ventanita. pHmetro HANNA edge, refractómetro digital, buffers, agua destilada, toallas de papel.' }),
  O('taburete', 'Silla alta de la oficina (mirando a la pared)', 6.0, 9.3, 180, { h: 1.15, fixed: true }),
  O('osmosis', 'Gabinete de tratamiento de agua (junto a la flotación)', WP - 0.35, 16.55, 90, { fixed: true }),
  O('aire_acondicionado', 'Aire acondicionado 1', WP - 0.14, 10.3, 90, { y: 2.35, fixed: true }),
  O('aire_acondicionado', 'Aire acondicionado 2', WP - 0.14, 17.9, 90, { y: 2.35, fixed: true }),
  O('osmosis', 'Filtro y ósmosis de agua (pared de azulejo azul)', WP - 0.4, 22.55, 90, { fixed: true, notes: 'En la esquina del fondo, detrás del extremo del secador.' }),
  O('panel_alarma', 'Panel de alarma Edwards FireShield', 6.36, 2.2, 90, { y: 1.15, fixed: true }),
  // ---------- Línea de cereza (fija: así trabaja la planta, al fondo de la sala y casi pegada a la pared) ----------
  O('pallet_sacos', 'Pallet con sacos recibidos (finca en proceso)', 5.0, 1.75, 0, { h: 1.0, zone: 'recepcion', fixed: true, notes: 'Los sacos llegan por el portón y se bajan en pallets. 1 saco = 2 latas ≈ 27,2 kg.' }),
  O('pallet_sacos', 'Pallet con sacos en espera', 5.0, 2.95, 0, { h: 0.75, zone: 'recepcion', fixed: true }),
  O('pallet_sacos', 'Pallet de sacos en la flotación (se abren aquí)', 5.8, 16.3, 0, { h: 0.75, zone: 'lavado', fixed: true, notes: 'El ayudante trae el pallet con el gato; en la cabecera de la flotación se abren los sacos y la cereza se vierte al agua.' }),
  O('lavadora_burbujas', 'Flotación (lavadora de burbujas con ozono)', 5.8, 18.75, 90, { fixed: true, rate: 1000, crewMin: 1, crewMax: 1, notes: 'Tengsheng TS-X200E · 2,6 kW · 220 V 60 Hz monofásico. Al fondo de la sala, a lo largo de la pared de las ventanas (con el gabinete de agua entre ella y la pared). El soplador gris hace las burbujas, la bomba azul recircula el agua y la banda sube la cereza al secador.', specs: FLOTACION }),
  O('ozonizador', 'Generador de ozono (integrado en la flotación)', 5.1, 19.7, 270, { y: 0.35, fixed: true, notes: 'Tubo de ozono y fuente de alto voltaje montados en el costado de la flotación, sobre la bomba azul.' }),
  O('secador_aire', 'Secador por aire (pegado a la flotación)', 5.05, 20.95, 180, { zone: 'secado', fixed: true, rate: 1000, crewMin: 1, crewMax: 1, notes: 'Tengsheng TS-ZD15 · 2,5 kW · 220 V 60 Hz monofásico. Perpendicular a la flotación y pegado a ella, a unos 2 m de la pared del fondo. Cuatro sopladores negros soplan aire sobre la malla y dos vibradores naranja la sacuden; la cereza avanza hacia el oeste y al final una persona la recibe en canastas.', specs: SECADOR }),
  O('canastas', 'Canastas vacías para el llenado', 2.7, 22.25, 0, { w: 0.6, d: 0.8, h: 1.25, zone: 'envases', role: 'supermercado' }),
  O('pallet_canastas', 'Pallet de canastas llenas (por pesar)', 3.2, 19.55, 0, { h: 0.8, zone: 'empaque', fixed: true, notes: 'A la izquierda de quien llena: aquí se ponen las canastas llenas para pesarlas.' }),
  O('bascula_columna', 'Pesa de canastas (20 kg)', 2.0, 20.6, 0, { zone: 'empaque', fixed: true, rate: 900, crewMin: 1, crewMax: 1, notes: 'Cada canasta se pesa a 20 kg y se le pone el cintillo del color de la finca.' }),
  O('pallet_canastas', 'Pallet por finca (canastas de 20 kg)', 2.1, 18.3, 0, { h: 1.4, zone: 'almacen_pt', fixed: true, params: { tie: '#fdd835' }, notes: 'Canastas pesadas con cintillo de la finca. Lleno, va al cuarto frío con el gato.' }),
  O('pallet_canastas', 'Pallet por finca (siguiente)', 2.1, 17.0, 0, { h: 0.5, zone: 'almacen_pt', fixed: true, params: { tie: '#fdd835' } }),
  // ---------- Sala de proceso (se puede reorganizar) ----------
  O('estibador', 'Gato hidráulico 2500 kg', 3.15, 13.4, 90, { color: '#d32f2f' }),
  O('despulpadora_dph3', 'Despulpadora Bendig DPH-3 (fuera de la línea de cereza)', 0.6, 10.9, 270, { notes: 'No forma parte del flujo de cereza a cuarto frío.' }),
  O('estibas_plasticas', 'Estibas plásticas vacías', 1.9, 12.3, 0, { h: 1.0, params: { count: 6, topCrates: 2 } }),
  // canastas vacías solo junto al pesaje y al secado, con paso para caminar (x 0,8–1,5)
  O('canastas', 'Canastas vacías – pared oeste (junto al pesaje)', 0.65, 18.1, 90, { w: 2.4, d: 0.4, h: 2.79 }),
  O('canastas', 'Canastas vacías – pared oeste (junto al secado)', 0.65, 21.25, 90, { w: 3.0, d: 0.4, h: 2.79 }),
  O('escalera', 'Escalera de tijera', 6.75, 11.6, 90, { role: 'escalera' }),
  // ---------- Recepción / entrada ----------
  O('canastas', 'Canastas rojas (entrada)', 0.45, 1.3, 90, { w: 1.8, d: 0.8, h: 2.2, params: { palette: ['#c62828', '#d32f2f', '#b71c1c'] } }),
  O('canastas', 'Canastas verdes (entrada)', 0.45, 2.95, 90, { w: 1.2, d: 0.8, h: 2.5, params: { palette: ['#1f6b3a', '#2e7d32', '#1b5e20'] } }),
  O('pallet_vacio', 'Estiba y cajón de madera', 2.2, 1.2, 20),
  O('molino_rodillos', 'Molino de rodillos (muestras)', 1.6, 3.0, 0),
  O('sacos_pila', 'Sacos vacíos (amarillos y blancos)', 1.1, 3.75, 0, { w: 0.6, d: 0.55, zone: 'envases' }),
  O('taburete', 'Sillas de madera (entrada)', 2.45, 2.4, 180),
  O('carro_inox', 'Carro inox con canasta', 2.6, 3.15, 0),
  O('estacion_limpieza', 'Trapeadores colgados (sin estación definida)', 2.85, 3.88, 180, { w: 0.5 }),
  O('extintor', 'Extintor ABC (entrada)', 4.6, 3.82, 180),
  // ---------- Vestíbulo y baño ----------
  O('balde_trapeador', 'Balde, trapeador y manguera (vestíbulo del baño)', 4.85, 4.55, 0, { fixed: true }),
  O('lavamanos_bano', 'Lavamanos de pedestal con espejo (grifo manual)', HALL - 0.33, 5.55, 90, { fixed: true }),
  O('inodoro', 'Inodoro', HALL - 0.45, 6.35, 90, { fixed: true }),
  O('ducha_bano', 'Ducha con puertas de vidrio verde', 5.85, 7.22, 180, { fixed: true }),
  // ---------- Bodega (atrás de la sala de proceso) ----------
  O('ablandador', 'Ablandador (tanque de salmuera y columna) – tras la cortina de PVC', 0.75, 24.05, 0, { zone: 'almacenes', fixed: true, role: 'bod_ablandador' }),
  O('fermentador_inox', 'Tanque inox guardado (no se usa en la línea)', 2.0, 24.25, 0, { zone: 'almacenes', fixed: true, role: 'bod_tanque', notes: 'Equipo guardado detrás de la cortina de PVC. No es parte del proceso de flote y secado.' }),
  O('chiller', 'Chiller industrial guardado (VEVOR)', 2.15, 25.35, 0, { zone: 'almacenes', fixed: true, role: 'bod_chiller' }),
  O('repisa_pared', 'Repisa con pinturas y selladores', 0.25, 26.2, 270, { w: 1.2, y: 1.45, zone: 'almacenes', role: 'bod_repisa_pinturas' }),
  O('pinturas', 'Galones de pintura en el piso', 0.5, 26.2, 270, { zone: 'almacenes', role: 'bod_pinturas' }),
  O('mesa', 'Mesa de trabajo galvanizada (taller, frente)', 2.4, 28.55, 180, { w: 3.4, d: 0.65, h: 0.9, color: '#9aa4ab', zone: 'mantenimiento', fixed: true, role: 'bod_mesa1', notes: 'Herramientas, cajas, bolsas y objetos personales encima; canastas con materiales debajo.' }),
  O('mesa', 'Mesa de trabajo galvanizada (taller, lado)', 0.43, 27.35, 270, { w: 1.6, d: 0.65, h: 0.9, color: '#9aa4ab', zone: 'mantenimiento', fixed: true, role: 'bod_mesa2' }),
  O('repisa_pared', 'Repisas altas con canastas (sobre la mesa)', 2.4, 28.75, 180, { w: 3.4, y: 1.9, zone: 'almacenes', role: 'bod_repisa1' }),
  O('repisa_pared', 'Repisa alta con canastas (lado)', 0.25, 27.35, 270, { w: 1.6, y: 1.9, zone: 'almacenes', role: 'bod_repisa2' }),
  O('chiller', 'Enfriador pequeño guardado', 1.4, 27.6, 0, { w: 0.55, d: 0.5, h: 0.75, zone: 'almacenes', role: 'bod_chiller2' }),
  O('canastas', 'Canastas guardadas en la bodega (≈ 10 de alto, hasta el techo)', 5.5, 24.15, 0, { w: 2.4, d: 1.2, h: 3.0, zone: 'envases', role: 'bod_canastas' }),
  O('bidones', 'Bidones plásticos grises (~10)', 4.8, 25.3, 0, { zone: 'almacenes', role: 'bod_bidones' }),
  O('estanteria_alambre', 'Estantería de repuestos: accesorios inox, mangueras de grado alimenticio, membranas', WP - 0.35, 25.55, 90, { zone: 'almacenes', role: 'bod_estanteria' }),
  O('hidrolavadora', 'Hidrolavadora INGCO (guardada con su caja)', 6.1, 26.35, 0, { zone: 'mantenimiento', role: 'bod_hidrolavadora' }),
  O('calentador', 'Calentador de agua con quemador y cilindro de gas', 5.25, 26.6, 0, { zone: 'mantenimiento', role: 'bod_calentador' }),
  O('barril', 'Barriles azules de 200 L', 5.7, 27.65, 0, { zone: 'almacenes', role: 'bod_barriles' }),
  O('lavavajillas', 'Lavavajillas industrial con tanque dosificador', WP - 0.42, 27.55, 90, { zone: 'mantenimiento', role: 'bod_lavavajillas' }),
  O('escalera', 'Escaleras de fibra de vidrio y aluminio (apoyadas)', WP - 0.35, 28.45, 90, { zone: 'mantenimiento', role: 'bod_escaleras' }),
  O('lavadero', 'Lavadero (barril con pileta inox)', 6.15, 28.55, 180, { zone: 'mantenimiento', role: 'bod_lavadero' })
];

/** Puntos de vista de las fotos de referencia (yaw: 0° = norte, 90° = este, 180° = sur, 270° = oeste). */
export const boquetePhotos = [
  { n: 1, title: 'Entrada: puerta, ventana y portón', area: 'Recepción / entrada', x: 2.6, z: 3.0, yaw: 10 },
  { n: 2, title: 'Pared de canastas (oeste)', area: 'Sala de proceso', x: 3.4, z: 18.0, yaw: 270 },
  { n: 3, title: 'Panel de alarma contra incendio', area: 'Recepción / entrada', x: 5.0, z: 2.2, yaw: 90 },
  { n: 4, title: 'Extintor y pasillo hacia el proceso', area: 'Recepción / entrada', x: 4.2, z: 1.4, yaw: 180 },
  { n: 5, title: 'Puerta gris del cuarto frío, molino y canastas', area: 'Recepción / entrada', x: 3.4, z: 1.6, yaw: 215 },
  { n: 6, title: 'Pasillo hacia la entrada y nicho de la oficina', area: 'Pasillo', x: 3.8, z: 9.6, yaw: 0 },
  { n: 7, title: 'Oficina: nicho y mesón', area: 'Oficina', x: 5.2, z: 10.2, yaw: 20 },
  { n: 8, title: 'Oficina: esquina con la pared de las ventanas', area: 'Oficina', x: 5.8, z: 9.9, yaw: 45 },
  { n: 9, title: 'Ventana con ruta de evacuación', area: 'Sala de proceso', x: 4.6, z: 11.8, yaw: 85 },
  { n: 10, title: 'Vista general desde la oficina', area: 'Sala de proceso', x: 6.6, z: 10.2, yaw: 190 },
  { n: 11, title: 'Vista general con la flotación', area: 'Sala de proceso', x: 5.8, z: 10.2, yaw: 205 },
  { n: 12, title: 'Despulpadora, báscula y tablero', area: 'Sala de proceso', x: 2.8, z: 12.6, yaw: 300 },
  { n: 13, title: 'Pasillo y oficina desde el proceso', area: 'Sala de proceso', x: 3.9, z: 11.4, yaw: 5 },
  { n: 14, title: 'Despulpadora Bendig', area: 'Sala de proceso', x: 2.4, z: 12.0, yaw: 285 },
  { n: 15, title: 'Cuarto frío, tablero, pasillo y oficina', area: 'Sala de proceso', x: 2.6, z: 12.6, yaw: 10 },
  { n: 16, title: 'Botonera y canastas', area: 'Sala de proceso', x: 1.2, z: 17.6, yaw: 270 },
  { n: 17, title: 'Secador por aire (salida de la cereza) y puerta de la bodega', area: 'Sala de proceso', x: 4.1, z: 19.9, yaw: 190 },
  { n: 18, title: 'Flotación con banda', area: 'Sala de proceso', x: 4.2, z: 18.6, yaw: 90 },
  { n: 19, title: 'Vista hacia el cuarto frío y la oficina', area: 'Sala de proceso', x: 2.2, z: 16.2, yaw: 15 },
  { n: 20, title: 'Canastas al fondo de la sala', area: 'Sala de proceso', x: 1.15, z: 20.3, yaw: 230 },
  { n: 21, title: 'Sopladores del secador y filtro de agua', area: 'Sala de proceso', x: 3.3, z: 19.6, yaw: 112 },
  { n: 22, title: 'Desde el fondo hacia el cuarto frío', area: 'Sala de proceso', x: 4.0, z: 22.4, yaw: 350 },
  { n: 23, title: 'Oficina: pared y mesón', area: 'Oficina', x: 5.9, z: 9.9, yaw: 30 },
  { n: 24, title: 'Nicho de la oficina con prensa', area: 'Oficina', x: 5.1, z: 9.4, yaw: 0 },
  { n: 25, title: 'Vista completa de la sala de proceso', area: 'Sala de proceso', x: 5.9, z: 10.0, yaw: 185 },
  { n: 26, title: 'pHmetro en calibración (buffer pH 10)', area: 'Oficina', x: 6.4, z: 9.3, yaw: 0 },
  { n: 27, title: 'pHmetro y refractómetro', area: 'Oficina', x: 6.5, z: 9.35, yaw: 5 },
  // Fotos nuevas (versión 6)
  { n: 28, title: 'Cuarto frío por dentro: vacío, piso de aluminio y puerta gris al centro', area: 'Cuarto frío', x: 0.7, z: 8.1, yaw: 5 },
  { n: 29, title: 'Puerta del cuarto frío, controlador (6,4 °C) y tablero', area: 'Sala de proceso', x: 1.7, z: 10.9, yaw: 5 },
  { n: 30, title: 'Baño: lavamanos e inodoro', area: 'Baño', x: 5.85, z: 5.3, yaw: 150 },
  { n: 31, title: 'Baño: inodoro y ducha', area: 'Baño', x: 5.6, z: 5.35, yaw: 170 },
  { n: 32, title: 'Baño: espejo y ventanita de celosía', area: 'Baño', x: 5.0, z: 6.0, yaw: 95 },
  { n: 33, title: 'Vestíbulo del baño: trapeador, balde y manguera', area: 'Vestíbulo', x: 5.75, z: 4.15, yaw: 185 },
  { n: 34, title: 'Oficina y pasillo vistos desde la sala', area: 'Oficina', x: 5.0, z: 11.2, yaw: 345 },
  { n: 35, title: 'Oficina: el escritorio mira a la pared', area: 'Oficina', x: 5.4, z: 10.8, yaw: 10 },
  { n: 36, title: 'Sala hacia el cuarto frío, el pasillo y la oficina', area: 'Sala de proceso', x: 4.0, z: 15.5, yaw: 350 },
  { n: 37, title: 'Paso a la bodega: tanque y ablandador tras la cortina de PVC', area: 'Bodega', x: 3.6, z: 23.3, yaw: 185 },
  { n: 38, title: 'Bodega: barriles, estantería y lavavajillas', area: 'Bodega', x: 4.4, z: 26.2, yaw: 80 },
  { n: 39, title: 'Secador casi pegado a la pared, junto al filtro de agua', area: 'Sala de proceso', x: 3.2, z: 19.75, yaw: 106 },
  { n: 40, title: 'Bodega: canastas, calentador y estantería', area: 'Bodega', x: 4.0, z: 27.6, yaw: 30 },
  { n: 41, title: 'Bodega: canastas, calentador e hidrolavadora', area: 'Bodega', x: 4.3, z: 27.0, yaw: 35 },
  { n: 42, title: 'Bodega: hidrolavadora guardada con su caja', area: 'Bodega', x: 5.7, z: 25.9, yaw: 60 },
  { n: 43, title: 'Bodega: canastas apiladas hasta el techo', area: 'Bodega', x: 4.9, z: 25.9, yaw: 10 },
  { n: 44, title: 'Bodega: estantería de repuestos y mangueras', area: 'Bodega', x: 5.6, z: 25.9, yaw: 80 },
  { n: 45, title: 'Bodega: rincón de canastas y bidones', area: 'Bodega', x: 4.0, z: 26.6, yaw: 30 },
  { n: 46, title: 'Desde la bodega hacia la sala de proceso', area: 'Bodega', x: 3.6, z: 25.2, yaw: 355 },
  { n: 47, title: 'Bodega: tanque inox y chiller guardados', area: 'Bodega', x: 3.4, z: 26.0, yaw: 300 },
  { n: 48, title: 'Bodega: mesa de trabajo en L', area: 'Bodega', x: 2.6, z: 26.6, yaw: 225 },
  { n: 49, title: 'Bodega: repisas altas con canastas', area: 'Bodega', x: 2.2, z: 26.9, yaw: 240 },
  { n: 50, title: 'Bodega: vista general', area: 'Bodega', x: 3.2, z: 28.0, yaw: 40 },
  { n: 51, title: 'Bodega: canastas, estantería y calentador', area: 'Bodega', x: 4.0, z: 27.2, yaw: 50 },
  { n: 52, title: 'Bodega: barriles, lavavajillas y escaleras', area: 'Bodega', x: 4.6, z: 27.0, yaw: 90 },
  // Placas de los equipos (versión 7)
  { n: 53, title: 'Placa del secador: Tengsheng TS-ZD15, 2,5 kW, 220 V 60 Hz monofásico', area: 'Equipos (placas)', x: 4.4, z: 19.9, yaw: 160 },
  { n: 54, title: 'Placa de la flotación: Tengsheng TS-X200E, 2,6 kW, 220 V 60 Hz monofásico', area: 'Equipos (placas)', x: 4.6, z: 18.2, yaw: 95 },
  { n: 55, title: 'Soplador de burbujas («bomba gris») bajo la flotación', area: 'Equipos (placas)', x: 4.6, z: 19.4, yaw: 100 },
  { n: 56, title: 'Placa del motor del soplador: 750 W, 220 V, 6,0 A, 3360 rpm, IP44', area: 'Equipos (placas)', x: 4.6, z: 19.4, yaw: 100 },
  { n: 57, title: 'Etiqueta del soplador PXG-0.75: 40–70 m³/h, 11,9–7,4 kPa', area: 'Equipos (placas)', x: 4.6, z: 19.4, yaw: 100 },
  { n: 58, title: 'Bomba azul y generador de ozono en el costado de la flotación', area: 'Equipos (placas)', x: 4.5, z: 19.6, yaw: 90 },
  { n: 59, title: 'Placa de un vibrador del secador: PT-MVE 200/1-40, 1,8 kN, Δ 220 V 0,83 A, 50 Hz', area: 'Equipos (placas)', x: 4.4, z: 19.9, yaw: 150 },
  { n: 60, title: 'Secador: sopladores negros y vibrador naranja', area: 'Equipos (placas)', x: 3.4, z: 19.8, yaw: 95 }
].map((p) => ({ ...p, src: `plantas/boquete/${String(p.n).padStart(2, '0')}.jpg` }));

/**
 * Recomendaciones de ubicación. Se pueden ver en 3D y agregar con un botón (pestaña «Planta»); además,
 * cada belt las incluye en su propuesta a partir del nivel indicado en `belt` (White: 5S y seguridad
 * básica, Yellow: desperdicios, Green: puntos de uso BPM/SST y trazabilidad, Black: estación
 * sanitaria en la línea).
 */
export const boqueteRecommendations = [
  { id: 'lavamanos-entrada', belt: 'white', type: 'lavamanos', name: 'Lavamanos de pedal (antes del pasillo)', x: 6.15, z: 2.75, rotY: 90, w: 0.6, d: 0.45, priority: 'alta', category: 'BPM', reason: 'Todo el personal pasa por la entrada antes de tomar el pasillo: lavado de manos obligatorio antes de tocar la cereza. Junto a la puerta de madera del baño, donde ya llega el agua (el lavamanos del baño no sirve para esto: está junto al inodoro).' },
  { id: 'pediluvio', belt: 'green', type: 'pediluvio', name: 'Pediluvio a la entrada del pasillo', x: 3.8, z: 4.6, rotY: 0, priority: 'alta', category: 'BPM', reason: 'Desinfecta las botas al pasar de la entrada (zona sucia) a la sala de proceso (zona limpia). Cabe en el pasillo y se puede pasar con el gato hidráulico.' },
  { id: 'perchero-epp', belt: 'green', type: 'perchero_epp', name: 'Perchero de EPP: fajas lumbares, arneses, delantales y botas', x: 6.32, z: 3.55, rotY: 90, w: 0.8, priority: 'alta', category: 'SST', reason: 'Se toma el EPP al entrar, junto al lavamanos y antes del pasillo. Las fajas lumbares quedan a mano para quienes llenan y pesan canastas de 20 kg y para mover sacos (~27 kg); el arnés, para usar la escalera en trabajos en altura.' },
  { id: 'cintillos', belt: 'green', type: 'cintillos', name: 'Mesa de cintillos por finca y planilla de lotes', x: 3.15, z: 18.35, rotY: 0, priority: 'alta', category: 'Trazabilidad', reason: 'Entre el pallet por finca y el pallet por pesar: cintillos de cada color (uno por finca) y la planilla del lote a la mano de quien pesa. Así ninguna canasta sale sin su finca.' },
  { id: 'lavamanos-oficina', belt: 'green', type: 'lavamanos', name: 'Lavamanos de la oficina', x: 6.88, z: 9.55, rotY: 90, w: 0.6, d: 0.45, priority: 'media', category: 'BPM / Calidad', reason: 'En la pared de las ventanas, junto al escritorio de la oficina: para lavarse antes de tomar muestras y enjuagar electrodos y material (hoy solo hay agua destilada en el escritorio).' },
  { id: 'herramientas', belt: 'green', type: 'almacen_herramientas', name: 'Panel de herramientas con siluetas (bodega, sobre la mesa de trabajo)', x: 2.4, z: 28.82, y: 1.0, w: 1.6, d: 0.08, h: 0.85, rotY: 180, priority: 'media', category: '5S – Seiton', reason: 'En la bodega las herramientas están sueltas sobre la mesa, mezcladas con bolsas y objetos personales. Cada herramienta con su silueta sobre la mesa de trabajo: se ve de inmediato si falta y no se pierde tiempo buscándola.' },
  { id: 'lavamanos-linea', belt: 'green', optimizeFrom: 'black', type: 'lavamanos', name: 'Lavamanos de la línea', x: 6.88, z: 13.55, rotY: 90, w: 0.6, d: 0.45, slotLabel: 'pared de las ventanas, entre las dos ventanas', slots: [{ x: 5.0, z: 23.17, rotY: 180, label: 'pared del fondo, junto al paso a la bodega (detrás de quien llena)' }], serves: [{ x: 4.7, z: 17.4, label: 'flotación' }, { x: 3.2, z: 20.95, label: 'llenado' }, { x: 2.05, z: 19.55, label: 'pesaje' }], priority: 'alta', category: 'BPM', reason: 'Lavamanos para los 3 puestos de la línea, en una pared (tubería) y con su espacio reservado: las canastas y lo que se mueva nunca lo tapan.' },
  { id: 'fuente-agua', belt: 'green', type: 'fuente_agua', name: 'Fuente de agua (bebedero) junto a la oficina', x: 6.85, z: 10.25, rotY: 90, priority: 'media', category: 'SST / BPM', reason: 'Agua potable (de la ósmosis) para el personal en una sala húmeda y caliente, en la pared de las ventanas junto a la oficina: se hidratan sin salir de la planta y lejos del producto.' },
  { id: 'plagas-oeste', belt: 'green', type: 'control_plagas', name: 'Control de plagas – pared oeste', x: 0.17, z: 11.75, rotY: 270, priority: 'media', category: 'BPM', reason: 'Estaciones de cebo en el perímetro, contra la pared y numeradas en un plano: requisito de BPM para una planta de alimentos.' },
  { id: 'plagas-fondo', belt: 'green', type: 'control_plagas', name: 'Control de plagas – esquina del fondo', x: 0.17, z: 23.2, rotY: 270, priority: 'media', category: 'BPM', reason: 'Esquina detrás de las canastas, donde suelen anidar roedores.' },
  { id: 'plagas-este', belt: 'green', type: 'control_plagas', name: 'Control de plagas – junto al filtro de agua', x: 7.03, z: 21.75, rotY: 90, priority: 'media', category: 'BPM', reason: 'Al fondo de la pared de las ventanas, entre el secador y el filtro de agua (zona húmeda).' },
  { id: 'plagas-entrada', belt: 'green', type: 'control_plagas', name: 'Control de plagas – entrada', x: 3.85, z: 0.17, rotY: 0, priority: 'media', category: 'BPM', reason: 'Entre la puerta de vidrio y el portón, por donde entran los sacos.' },
  { id: 'plagas-bodega', belt: 'green', type: 'control_plagas', name: 'Control de plagas – bodega', x: 0.17, z: 28.6, rotY: 270, priority: 'media', category: 'BPM', reason: 'La bodega tiene salida al patio y mucho material guardado: estación de cebo en la esquina, junto a la mesa de trabajo.' },
  { id: 'tablero-visual', belt: 'black', type: 'tablero_visual', name: 'Tablero de producción por finca', x: 5.9, z: 23.36, y: 1.1, rotY: 180, priority: 'media', category: 'Gestión visual', reason: 'En la pared del fondo, frente a la línea: kg por hora contra la meta, canastas pesadas por finca, cambios de lote y Cp/Cpk del peso. Todos ven cómo va el turno sin preguntar.' },
  { id: 'carrete', belt: 'white', type: 'carrete_manguera', name: 'Carrete de mangueras (bodega, junto a la hidrolavadora)', x: 6.25, z: 26.95, rotY: 90, priority: 'alta', category: 'SST / 5S', reason: 'Las mangueras y la hidrolavadora solo se usan al lavar la planta: al terminar, las mangueras se enrollan aquí, en la bodega, junto a la hidrolavadora. Durante la producción el piso de la sala queda libre.' },
  { id: 'casilleros', belt: 'white', type: 'casilleros', name: 'Casilleros para objetos personales', x: 6.15, z: 1.35, rotY: 90, priority: 'media', category: '5S / BPM', reason: 'En la oficina hay botas y cajas bajo el nicho y en la bodega mochilas y bolsas sobre la mesa de trabajo: los objetos personales deben quedar fuera del área de proceso, en la entrada.' },
  { id: 'limpieza', belt: 'white', type: 'estacion_limpieza', name: 'Estación de limpieza con código de colores (bodega)', x: WP - 0.2, z: 26.72, w: 1.0, rotY: 90, priority: 'media', category: '5S / BPM', reason: 'Hoy el trapeador, el balde y la manguera están en el vestíbulo del baño y otros trapeadores en la entrada. Una estación en la bodega, junto al equipo de lavado, separada por colores: producto / pisos / baño.' },
  { id: 'extintor-tablero', belt: 'white', type: 'extintor', name: 'Extintor ABC junto al tablero y el cuarto frío', x: 0.32, z: 10.1, rotY: 270, priority: 'alta', category: 'SST', reason: 'No hay extintor visible dentro de la sala de proceso; el tablero de control y el cuarto frío son puntos de riesgo eléctrico.' },
  { id: 'extintor-co2', belt: 'white', type: 'extintor', name: 'Extintor CO₂ junto al paso a la bodega', x: 4.45, z: 23.2, rotY: 180, priority: 'media', category: 'SST', reason: 'Cubre la línea (motores de los sopladores, banda y generador de ozono) y la entrada a la bodega. El CO₂ no deja residuos sobre equipos eléctricos ni sobre la cereza.' },
  { id: 'extintor-bodega', belt: 'white', type: 'extintor', name: 'Extintor ABC junto a la salida de emergencia (bodega)', x: 4.45, z: 28.75, rotY: 180, priority: 'alta', category: 'SST', reason: 'En la bodega hay un calentador con quemador y cilindro de gas, pinturas y solventes: extintor ABC a la mano, junto a la salida.' },
  { id: 'botiquin', belt: 'white', type: 'botiquin', name: 'Botiquín de primeros auxilios', x: 7.0, z: 10.95, y: 1.2, h: 0.5, d: 0.2, rotY: 90, priority: 'media', category: 'SST', reason: 'Junto a la oficina, visible desde toda la sala y a la salida del pasillo.' },
  { id: 'residuos', belt: 'yellow', type: 'caneca', name: 'Punto ecológico (flotes, sacos, empaques)', x: 8.0, z: 5.0, rotY: 90, priority: 'baja', category: 'Lean / Ambiental', reason: 'Los flotes de la flotación, los sacos vacíos y los empaques salen de la planta y se juntan afuera, junto al portón, para retirarlos sin cruzar el área de proceso.' }
];

/** Mejoras detectadas en las fotos, con el nivel (belt) en que se atienden. */
export const boqueteObservations = [
  { id: 'mangueras', title: 'Durante el lavado, mangueras e hidrolavadora quedan sobre el piso mojado', belt: 'white', category: 'SST / 5S', photos: [10, 11, 19, 22], action: 'Al terminar el lavado, enrollar las mangueras en el carrete y guardar la hidrolavadora en la bodega: durante la producción no deben estar en la sala.' },
  { id: 'canastas-altas', title: 'Columnas de canastas muy altas dentro del área de proceso', belt: 'white', category: 'SST / Lean', photos: [2, 16, 20, 25], action: 'Máximo 6 de alto (~1,9 m). Separar las canastas vacías limpias de las sucias y dejar a la mano de quien llena solo las que se van a usar.' },
  { id: 'cortina-tela', title: 'Cortina de tela en la puerta de entrada', belt: 'white', category: 'BPM', photos: [1, 6], action: 'Cortina sanitaria de tiras de PVC o puerta de cierre automático, con malla contra insectos.' },
  { id: 'trapeadores', title: 'Trapeadores colgados sin una estación definida', belt: 'white', category: '5S', photos: [4, 5], action: 'Estación de limpieza con código de colores en la bodega, fuera de la zona de producto.' },
  { id: 'sin-extintor', title: 'No hay extintor visible dentro de la sala de proceso', belt: 'white', category: 'SST', photos: [10, 25], action: 'Extintor ABC junto al tablero de control y CO₂ al fondo de la sala.' },
  { id: 'oficina-personal', title: 'Botas, cajas y mochila en la oficina', belt: 'white', category: '5S / BPM', photos: [7, 13, 24, 34, 35], action: 'Casilleros en la entrada; en el escritorio solo equipos de medición y registros, y bajo el nicho solo material de muestreo rotulado.' },
  { id: 'oficina-electrico', title: 'Multitoma y cables en el piso de la oficina; caja eléctrica abierta en el nicho', belt: 'white', category: 'SST', photos: [8, 23, 24], action: 'Canaletas, tomas a 1,2 m de altura y tapa en la caja eléctrica.' },
  { id: 'wifi', title: 'Datos de conexión WiFi anotados a la vista', belt: 'white', category: 'Seguridad de la información', photos: [26, 27], action: 'Retirar la nota y cambiar la contraseña.' },
  { id: 'escalera', title: 'Escalera guardada dentro de la sala de proceso', belt: 'white', category: '5S', photos: [25], action: 'Guardarla en la bodega, junto al equipo de lavado; usarla con arnés para trabajos en altura.' },
  { id: 'entrada-mezcla', title: 'En la entrada se mezclan molino, sillas, sacos vacíos y madera', belt: 'white', category: '5S', photos: [5], action: 'Dejar libre el camino de los pallets de sacos (portón → pasillo), definir un lugar para el molino de muestras y retirar la madera que no se usa.' },
  { id: 'fuera-linea', title: 'La despulpadora no es parte de la línea de cereza', belt: 'yellow', category: 'Lean – flujo', photos: [12, 14], action: 'Dejarla del lado de las ventanas, fuera del paso de los pallets y lejos de la línea.' },
  { id: 'piso', title: 'Parches de cemento y charcos en el piso', belt: 'green', category: 'BPM', photos: [13, 15, 19], action: 'Reparar con cerámica o epóxico sanitario y corregir la pendiente hacia el canal de drenaje.' },
  { id: 'trazabilidad', title: 'Trazabilidad por finca con cintillos de colores', belt: 'green', category: 'Calidad', photos: [], action: 'Un color por finca, planilla de lote (finca, fecha, sacos, canastas, kg) y no empezar otra finca hasta cerrar el pallet anterior.' },
  { id: 'pesaje', title: 'Pesaje de cada canasta a 20 kg', belt: 'green', category: 'Calidad (Medir)', photos: [12], action: 'Verificar la pesa cada día con una pesa patrón y registrar los pesos en Producción para calcular Cp/Cpk.' },
  { id: 'ozono', title: 'Agua de flotación con ozono', belt: 'green', category: 'Inocuidad', photos: [18], action: 'Registrar el ozono al iniciar cada lote y cada hora; cambiar el agua al cambiar de finca.' },
  { id: 'azulejos', title: 'Azulejos con manchas de óxido o humedad bajo el mesón', belt: 'green', category: 'BPM', photos: [7, 8, 23], action: 'Revisar posibles filtraciones, sellar y reemplazar los azulejos dañados.' },
  { id: 'sin-lavamanos', title: 'No hay lavamanos visible antes de entrar al proceso', belt: 'green', category: 'BPM', photos: [4, 6], action: 'Lavamanos de pedal y pediluvio a la entrada del pasillo.' },
  { id: 'ph', title: 'El pHmetro marca «CONTAMINATED» durante la calibración', belt: 'green', category: 'Calidad (Medir)', photos: [27], action: 'Limpiar el electrodo, usar buffers frescos y llevar un registro de calibración.' },
  { id: 'epp', title: 'El personal usa faja lumbar y botas, pero no hay un perchero de EPP visible', belt: 'green', category: 'SST', photos: [10, 19], action: 'Perchero de EPP en la entrada, con fajas, arneses, delantales y guantes.' },
  { id: 'pasillo', title: 'Todos los sacos entran por un pasillo de ~1,2 m', belt: 'black', category: 'Lean / SST', photos: [6, 13], action: 'Demarcar el pasillo, definir horarios de entrada de pallets y, a futuro, evaluar una puerta de recepción directa a la sala de proceso.' },
  { id: 'ergonomia', title: 'Llenado, pesaje y apilado de canastas de 20 kg', belt: 'black', category: 'SST – ergonomía', photos: [], action: 'Rotar los puestos cada 2 horas y apilar entre la rodilla y el hombro.' },
  // Fotos nuevas (versión 6): línea, cuarto frío, baño y bodega
  { id: 'linea-fondo', title: 'La flotación y el secador están al fondo de la sala, casi pegados a la pared', belt: 'yellow', category: 'Lean – flujo', photos: [36, 39, 10, 25], action: 'Quedan junto a la bodega (canastas limpias a ~5 m de quien llena) y el pallet por finca recorre ~10 m hasta el cuarto frío: mantener libre el paso de pallets por la sala y dejar unos 0,7 m detrás de la flotación para limpiar y dar mantenimiento.' },
  { id: 'cuarto-frio', title: 'Cuarto frío vacío y limpio, con piso de aluminio; el controlador marcaba 6,4 °C', belt: 'green', category: 'Calidad', photos: [28, 29], action: 'Registrar la temperatura al cargar y cada 4 horas (punto de control del cuarto frío); pallets por finca con su cintillo y ninguna canasta en el piso.' },
  { id: 'bano-limpieza', title: 'Baño: piso y juntas con suciedad negra, escobilla en el piso', belt: 'white', category: 'BPM / 5S', photos: [30, 31], action: 'Limpieza y desinfección diaria con registro en la puerta; escobilla en su soporte y papel en un dispensador.' },
  { id: 'bano-bpm', title: 'Baño sin jabón, toallas de papel ni papelera con tapa; grifo manual', belt: 'green', category: 'BPM', photos: [30, 32], action: 'Dispensador de jabón y de toallas de papel, papelera de pedal, letrero de lavado de manos y puerta que cierre sola; a futuro, grifo de pedal.' },
  { id: 'vestibulo', title: 'Trapeador, balde y manguera roja en el vestíbulo del baño', belt: 'white', category: '5S / BPM', photos: [33], action: 'Pasar los útiles de limpieza a la estación de la bodega; los del baño, de un color que nunca entra a la sala.' },
  { id: 'bodega-canastas', title: 'En la bodega las canastas llegan hasta el techo (~10 de alto)', belt: 'white', category: 'SST / 5S', photos: [40, 43, 45, 51], action: 'Máximo 7 de alto en columnas estables; separar limpias de sucias y dejar las limpias junto a la puerta de la sala para reponer el llenado.' },
  { id: 'bodega-salida', title: 'La bodega tiene salida de emergencia al patio', belt: 'white', category: 'SST', photos: [37], action: 'Camino libre desde la puerta de la sala hasta la salida (sin bidones ni cajas), con señal y luz de emergencia; incluirla en el plano de evacuación.' },
  { id: 'bodega-quimicos', title: 'Pinturas, selladores y solventes junto a mangueras y accesorios de grado alimenticio', belt: 'white', category: 'BPM / SST', photos: [47, 48], action: 'Gabinete propio para químicos y pinturas, rotulado y lejos de lo que toca la cereza (mangueras, accesorios inox, canastas).' },
  { id: 'bodega-mesa', title: 'Mesa de trabajo con herramientas, bolsas y objetos personales mezclados', belt: 'white', category: '5S', photos: [48, 49], action: 'Panel de herramientas con siluetas, cajas rotuladas en las repisas y los objetos personales en los casilleros de la entrada.' },
  { id: 'bodega-escaleras', title: 'Escaleras sueltas apoyadas contra la pared', belt: 'white', category: 'SST', photos: [50, 52], action: 'Amarrarlas o colgarlas en la pared; usarlas con arnés en trabajos en altura.' },
  { id: 'bodega-mangueras', title: 'Mangueras de grado alimenticio en el piso y accesorios inox sueltos', belt: 'yellow', category: '5S / BPM', photos: [44, 38, 51], action: 'Mangueras en carrete o colgadas, con los extremos tapados; accesorios inox en cajas rotuladas por tipo.' },
  { id: 'bodega-equipos', title: 'Tanque inox y chillers guardados sin uso tras la cortina de PVC', belt: 'yellow', category: '5S – Seiri', photos: [37, 47], action: 'Etiqueta roja: decidir si se usan, se venden o se guardan cubiertos; mientras tanto, no apoyar cosas encima.' },
  { id: 'bodega-gas', title: 'Calentador con quemador y cilindro de gas junto a canastas y bidones', belt: 'green', category: 'SST', photos: [40, 41, 50], action: 'Cilindro de gas asegurado con cadena, ventilación, nada combustible alrededor y extintor ABC cerca de la salida.' },
  { id: 'rampa', title: 'Rampa de concreto entre la sala y la bodega', belt: 'green', category: 'SST', photos: [46], action: 'Señalizar el borde y el cambio de nivel; pasar despacio con el gato cargado.' },
  // Datos de placa (versión 7)
  { id: 'soplador-ip44', title: 'El soplador gris de la flotación es IP44 y está en el piso mojado, bajo el tanque', belt: 'white', category: 'SST / Mantenimiento', photos: [55, 56], action: 'IP44 aguanta salpicaduras, no chorros: al lavar no dirigir la hidrolavadora hacia el soplador ni la bomba; cubrirlos y revisar que la toma de aire del soplador no chupe agua.' },
  { id: 'capacidad-placa', title: 'Las placas no dicen cuántos kg/h procesa la línea', belt: 'green', category: 'Calidad (Medir)', photos: [53, 54], action: 'El fabricante publica 1000 kg/h para la flotación TS-X200 (verduras). Cronometrar un lote de cereza (kg recibidos ÷ horas de línea), registrarlo en Producción y ajustar la capacidad (kg/h) de cada equipo en Propiedades.' },
  { id: 'carga-electrica', title: 'La línea consume hasta 5,1 kW a 220 V monofásico (≈ 23–29 A)', belt: 'green', category: 'SST', photos: [53, 54], action: 'Confirmar con un electricista que el circuito y el breaker soportan los dos equipos funcionando juntos, y que tienen conexión a tierra y protección diferencial (zona húmeda).' },
  { id: 'vibradores-50hz', title: 'Los vibradores del secador son trifásicos de 50 Hz y la planta es monofásica de 60 Hz', belt: 'green', category: 'Mantenimiento', photos: [59, 60], action: 'Preguntar al proveedor o al electricista cómo se alimentan (variador) y a qué frecuencia trabajan; revisar cada semana el apriete de los pernos de los vibradores, que se aflojan con la vibración.' }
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
  description: 'Beneficio de cereza de café a cuarto frío: los sacos llegan por el portón y se bajan en pallets; en la flotación con ozono se abren y la cereza se lava; sube por la banda al secador por aire (pegado y perpendicular); al final se recibe en canastas, se pesa cada canasta a 20 kg, se le pone el cintillo de color de la finca y los pallets por finca van al cuarto frío. La flotación y el secador están al fondo de la sala, casi pegados a la pared; detrás está la bodega (canastas, repuestos, equipo de lavado y equipos guardados) con salida de emergencia. Incluye la oficina (rincón con pHmetro y refractómetro, el escritorio mira a la pared), el baño con su vestíbulo y la despulpadora Bendig, que no es parte de esta línea.'
};
