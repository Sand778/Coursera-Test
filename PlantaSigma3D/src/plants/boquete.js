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

export const BOQUETE_VERSION = 5;

const W = 9.5; // ancho total del terreno modelado (incluye el exterior al este)
const WP = 7.2; // ancho de la sala de proceso (de la pared de las canastas a la de las ventanas)
const HALL = 6.5; // ancho de la entrada (fachada con ventana, puerta de vidrio y portón)
const L = 23.5; // largo total del edificio (entrada + cuarto frío + sala de proceso)
const CX = 3.2; // ancho del cuarto frío / borde oeste del pasillo
const PX = 4.4; // borde este del pasillo
const NW = 8.45; // línea del quiebre: frente del cuarto frío, fin del pasillo y pared de la oficina

export const boqueteSite = {
  width: W,
  depth: L,
  height: 3.2,
  floor: 'tile',
  dockIn: { x: 5.1, z: 0 },
  dockOut: { x: 5.1, z: 0 },
  dockInLabel: 'ENTRADA Y DESPACHO · PORTÓN',
  // Flujo real del café: entra por el portón (sacos en pallets) y termina en el cuarto frío
  flowDocks: { dockIn: { x: 5.6, z: 0.35 }, dockOut: { x: 4.4, z: 0.35 } },
  minTravel: 42, // recorrido mínimo del ciclo completo (portón → pasillo → línea → cuarto frío → portón)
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
    { x: 0.65, z: 9.4, label: 'Puerta del cuarto frío' },
    { x: 0.9, z: 7.2, label: 'Cuarto frío' },
    { x: 2.0, z: 5.2 },
    { x: 2.0, z: 3.4, label: 'Puerta gris' },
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
    { type: 'escalera', x: 5.6, z: 22.6, rotY: 90, reason: 'guardada al fondo, junto a la despulpadora, fuera de la flotación y del paso de los pallets' },
    { type: 'despulpadora_dph3', x: 4.6, z: 22.6, rotY: 0, reason: 'al fondo de la sala, donde no estorba: no se usa en la línea de cereza y libera el paso de los pallets al cuarto frío' }
  ],
  // Canastas: los equipos no se mueven, las canastas sí. Reserva en carriles contra la pared oeste
  // (máximo 6 de alto) y supermercado de canastas vacías junto a quien llena (salida del secador).
  // Puestos fijos de la línea (para medir la distancia al lavamanos más cercano)
  workstations: [
    { x: 4.7, z: 12.3, label: 'Flotación' },
    { x: 3.15, z: 16.45, label: 'Llenado de canastas' },
    { x: 1.9, z: 15.6, label: 'Pesaje' }
  ],
  crateFlow: {
    perHour: 30, // canastas de 20 kg por hora a plena capacidad (600 kg/h)
    fillPoint: { x: 3.15, z: 16.45 },
    maxLevels: 6,
    supermarket: { x0: 2.4, x1: 3.6, z0: 17.25, z1: 18.5 },
    lanes: [
      { x0: 0.45, x1: 1.25, z0: 14.0, z1: 22.6, rows: 2, axis: 'z', label: 'Pared oeste' },
      { x0: 1.25, x1: 1.65, z0: 16.0, z1: 22.6, rows: 1, axis: 'z', label: 'Segunda fila' }
    ]
  },
  keepOut: [
    { x0: 3.0, x1: 4.6, z0: 8.45, z1: 10.0, label: 'Salida del pasillo' },
    { x0: 0.0, x1: 1.6, z0: 8.45, z1: 9.9, label: 'Puerta del cuarto frío' },
    { x0: 1.8, x1: 2.9, z0: 8.92, z1: 9.9, label: 'Frente del tablero de control' },
    { x0: PX, x1: WP, z0: NW, z1: 9.75, label: 'Oficina' },
    { x0: 1.65, x1: 2.4, z0: 16.0, z1: 21.6, label: 'Paso para caminar entre las canastas' },
    { x0: 4.3, x1: 5.1, z0: 11.3, z1: 13.3, label: 'Puesto de flotación' },
    { x0: 2.4, x1: 3.6, z0: 15.6, z1: 17.15, label: 'Puesto de llenado de canastas' },
    { x0: 1.3, x1: 2.45, z0: 15.3, z1: 15.95, label: 'Puesto de pesaje' }
  ],
  walls: [
    // Fachada norte de la entrada: ventana con reja, puerta de vidrio con cortina y portón enrollable
    { a: [0, 0], b: [HALL, 0], kind: 'exterior', openings: [
      { at: 1.0, w: 1.1, sill: 0.9, h: 1.3, kind: 'window', bars: true },
      { at: 2.6, w: 0.95, h: 2.1, kind: 'glassdoor', curtain: true, curtainSide: 1 },
      { at: 4.1, w: 2.0, h: 2.7, kind: 'roller' }
    ] },
    { a: [HALL, 0], b: [HALL, NW], kind: 'exterior' },
    // Pared del quiebre, detrás de la oficina (ventanita alta sobre el mesón)
    { a: [HALL, NW], b: [WP, NW], kind: 'exterior', openings: [{ at: 0.08, w: 0.55, sill: 1.6, h: 0.5, kind: 'window' }] },
    // Pared este de la sala de proceso (ventanas con reja)
    { a: [WP, NW], b: [WP, L], kind: 'exterior', openings: [
      { at: 2.65, w: 1.6, sill: 0.95, h: 1.35, kind: 'window', bars: true },
      { at: 5.95, w: 1.6, sill: 0.95, h: 1.35, kind: 'window', bars: true }
    ] },
    { a: [WP, L], b: [0, L], kind: 'exterior' },
    { a: [0, L], b: [0, 0], kind: 'exterior' },
    // Interiores
    { a: [PX, 4.0], b: [PX, NW], kind: 'interior' }, // muro este del pasillo: termina en el quiebre
    { a: [PX, 4.0], b: [HALL, 4.0], kind: 'interior', openings: [{ at: 1.25, w: 0.8, h: 2.05, kind: 'door' }] }, // baño
    { a: [PX, NW], b: [HALL, NW], kind: 'interior', openings: [{ at: 0.05, w: 1.3, h: 2.2, kind: 'opening' }] }, // pared de la oficina con el nicho
    { a: [4.45, 7.75], b: [5.75, 7.75], kind: 'interior' }, // fondo del nicho (poco profundo)
    { a: [5.75, 7.75], b: [5.75, NW], kind: 'interior' }
  ],
  rooms: [
    { name: 'Recepción / entrada', x0: 0, z0: 0, x1: HALL, z1: 4.0, ceiling: 3.0, lx: 2.6, lz: 0.9 },
    { name: 'Pasillo', x0: CX, z0: 4.0, x1: PX, z1: 8.45, ceiling: 2.7, lx: 3.8, lz: 7.4 },
    { name: 'Baño (sin fotos)', x0: PX, z0: 4.0, x1: HALL, z1: 7.75, lx: 5.5, lz: 6.0 },
    { name: 'Cuarto frío', x0: 0, z0: 4.05, x1: CX, z1: 8.45, lx: 1.6, lz: 5.0 },
    { name: 'Oficina', x0: PX, z0: NW, x1: WP, z1: 9.75, lx: 5.6, lz: 9.55 },
    { name: 'Sala de proceso', x0: 0, z0: 8.45, x1: WP, z1: L, ceiling: 3.0, lx: 3.6, lz: 20.6 },
    { name: 'Exterior', x0: HALL, z0: 0, x1: W, z1: NW, label: false },
    { name: 'Exterior', x0: WP, z0: NW, x1: W, z1: L, label: false }
  ],
  voids: [
    { x0: HALL, z0: 0, x1: W, z1: NW },
    { x0: WP, z0: NW, x1: W, z1: L }
  ],
  drains: [{ x0: 3.65, x1: 3.95, z0: 9.4, z1: 20.4 }],
  patches: [
    { x0: CX, x1: PX, z0: 8.45, z1: 9.1, color: '#8a8d8c' },
    { x0: PX, x1: WP - 0.1, z0: 9.6, z1: 9.75, color: '#7f8282' }, // bordillo de cemento de la oficina
    { x0: PX, x1: PX + 0.15, z0: NW, z1: 9.75, color: '#7f8282' },
    { x0: 1.2, x1: 2.3, z0: 10.4, z1: 11.0, color: '#9c8a55' },
    { x0: 0.9, x1: 3.4, z0: 2.6, z1: 4.0, color: '#9a9d9c' }
  ],
  decor: [
    { kind: 'tiles', a: [WP - 0.12, 21.6], b: [WP - 0.12, L - 0.1], y0: 0.9, y1: 1.55, color: '#1e63b5' },
    { kind: 'sign', text: '➜ RUTA DE EVACUACIÓN', x: WP - 0.2, y: 2.25, z: 13.0 },
    { kind: 'sign', text: 'SALIDA · CAMIÓN A PANAMÁ', x: 4.6, y: 2.9, z: 0.3 },
    { kind: 'sign', text: '🧯 EXTINTOR', x: 4.6, y: 1.9, z: 3.85 }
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
      { tool: 'Balanceo de puestos', title: '3 puestos fijos + 1 ayudante general', what: '1) Flotación: abre los sacos y vigila el agua con ozono. 2) Llenado: recibe la cereza al final del secador y cambia la canasta llena. 3) Pesaje: pesa a 20 kg, pone el cintillo y arma el pallet. 4) Ayudante: mueve pallets (portón → flotación, pallets → cuarto frío), repone canastas vacías y cubre relevos.', why: 'Con menos de 3 personas los puestos se turnan y la línea se detiene a ratos; el ayudante evita que los puestos fijos dejen la línea para mover pallets o ir al baño.' }
    ],
    black: [
      { tool: 'SMED (cambio rápido)', title: 'Cambio de finca en minutos', what: 'Lista de pasos para el cambio de lote: cerrar el pallet de la finca anterior, vaciar flotes, cambiar el agua y verificar el ozono, limpiar la salida del secador, cambiar el color de cintillo y abrir la planilla del nuevo lote. Lo que se puede preparar antes (canastas, cintillos, pallet vacío) se prepara mientras la línea corre.', why: 'Cada minuto de cambio es un minuto sin producir; estandarizarlo reduce la parada y el riesgo de mezclar fincas.' },
      { tool: 'Ergonomía (NIOSH)', title: 'Canastas de 20 kg', what: 'Rotar los puestos de llenado y pesaje cada 2 horas, apilar las canastas entre la rodilla y el hombro, usar el gato para mover los pallets y la faja lumbar solo como recordatorio de postura.', why: 'Levantar unas 30 canastas por hora es una carga alta para la espalda: rotar y no apilar por encima del hombro previene lesiones y ausencias.' }
    ]
  }
};

// [tipo, nombre, x, z, rotY, extra]
const O = (type, name, x, z, rotY = 0, extra = {}) => ({ type, name, x, z, rotY, ...extra });

export const boqueteObjects = [
  // ---------- Estructura y equipos fijos ----------
  O('cuarto_frio', 'Cuarto frío', 1.6, 6.25, 0, { w: CX, d: 4.4, h: 2.75, fixed: true, params: { doorX: -0.95, rearDoorX: 0.4, panelColor: '#eef1f3' }, notes: 'Panel aislado. Puerta principal hacia la sala de proceso (con controlador de temperatura) y puerta gris hacia la entrada. Aquí terminan las canastas pesadas, por finca.' }),
  O('tablero_control', 'Tablero de control inox', 2.35, 8.72, 0, { fixed: true, notes: 'Unos 15 controladores digitales y 3 displays; parada de emergencia.' }),
  O('nicho_lab', 'Nicho de la oficina (prensa)', 5.1, 8.1, 0, { fixed: true }),
  O('meson_lab', 'Mesón de la oficina (pHmetro, refractómetro)', 6.45, 8.73, 0, { w: 1.3, fixed: true, notes: 'Contra la pared del quiebre. pHmetro HANNA edge, refractómetro digital HANNA, buffers pH 7/10, agua destilada, tubos Falcon.' }),
  O('taburete', 'Silla de la oficina (mirando a la pared)', 6.0, 9.3, 180, { fixed: true }),
  O('osmosis', 'Equipo de ósmosis inversa (agua)', 6.76, 13.3, 90, { fixed: true }),
  O('aire_acondicionado', 'Aire acondicionado 1', WP - 0.14, 10.3, 90, { y: 2.35, fixed: true }),
  O('aire_acondicionado', 'Aire acondicionado 2', WP - 0.14, 17.9, 90, { y: 2.35, fixed: true }),
  O('ablandador', 'Filtro / ablandador (azulejo azul)', 6.75, 22.6, 90, { fixed: true }),
  O('panel_alarma', 'Panel de alarma Edwards FireShield', 6.36, 2.2, 90, { y: 1.15, fixed: true }),
  // ---------- Línea de cereza (fija: así trabaja la planta) ----------
  O('pallet_sacos', 'Pallet con sacos recibidos (finca en proceso)', 5.0, 1.75, 0, { h: 1.0, zone: 'recepcion', fixed: true, notes: 'Los sacos llegan por el portón y se bajan en pallets. 1 saco = 2 latas ≈ 27,2 kg.' }),
  O('pallet_sacos', 'Pallet con sacos en espera', 5.0, 2.95, 0, { h: 0.75, zone: 'recepcion', fixed: true }),
  O('pallet_sacos', 'Pallet de sacos en la flotación (se abren aquí)', 5.75, 11.95, 0, { h: 0.75, zone: 'lavado', fixed: true, notes: 'El ayudante trae el pallet con el gato; en la flotación se abren los sacos y la cereza se vierte al agua.' }),
  O('lavadora_burbujas', 'Flotación (lavadora de burbujas con ozono)', 5.75, 14.25, 90, { fixed: true, rate: 600, crewMin: 1, crewMax: 1, notes: 'Se vierte la cereza en agua con ozono para desinfectarla; los flotes se retiran; la banda sube la cereza al secador.' }),
  O('ozonizador', 'Generador de ozono', WP - 0.22, 14.1, 90, { y: 1.3, fixed: true }),
  O('secador_aire', 'Secador por aire (pegado a la flotación)', 5.0, 16.45, 180, { zone: 'secado', fixed: true, rate: 600, crewMin: 1, crewMax: 1, notes: 'Perpendicular a la flotación y pegado a ella. La cereza avanza hacia el oeste y al final una persona la recibe en canastas.' }),
  O('canastas', 'Canastas vacías para el llenado', 2.95, 17.6, 0, { w: 0.6, d: 0.8, h: 1.25, zone: 'envases', role: 'supermercado' }),
  O('pallet_canastas', 'Pallet de canastas llenas (por pesar)', 3.0, 15.05, 0, { h: 0.8, zone: 'empaque', fixed: true, notes: 'A la izquierda de quien llena: aquí se ponen las canastas llenas para pesarlas.' }),
  O('bascula_columna', 'Pesa de canastas (20 kg)', 1.9, 14.9, 0, { zone: 'empaque', fixed: true, rate: 900, crewMin: 1, crewMax: 1, notes: 'Cada canasta se pesa a 20 kg y se le pone el cintillo del color de la finca.' }),
  O('pallet_canastas', 'Pallet por finca (canastas de 20 kg)', 1.6, 13.4, 0, { h: 1.4, zone: 'almacen_pt', fixed: true, params: { tie: '#fdd835' }, notes: 'Canastas pesadas con cintillo de la finca. Lleno, va al cuarto frío.' }),
  O('pallet_canastas', 'Pallet por finca (siguiente)', 1.6, 12.05, 0, { h: 0.5, zone: 'almacen_pt', fixed: true, params: { tie: '#fdd835' } }),
  // ---------- Sala de proceso (se puede reorganizar) ----------
  O('estibador', 'Gato hidráulico 2500 kg', 3.15, 13.4, 90, { color: '#d32f2f' }),
  O('despulpadora_dph3', 'Despulpadora Bendig DPH-3 (fuera de la línea de cereza)', 0.6, 10.9, 270, { notes: 'No forma parte del flujo de cereza a cuarto frío.' }),
  // canastas vacías solo junto al pesaje y al secado, con paso para caminar (x 1,65–2,4)
  O('canastas', 'Canastas vacías – junto al pesaje', 0.85, 14.6, 90, { w: 1.2, d: 0.8, h: 2.48 }),
  O('canastas', 'Canastas vacías – secado (pared)', 0.85, 17.2, 90, { w: 2.4, d: 0.8, h: 2.48 }),
  O('canastas', 'Canastas vacías – secado (pared, sur)', 0.85, 19.6, 90, { w: 2.4, d: 0.8, h: 2.48 }),
  O('canastas', 'Canastas vacías – secado (segunda fila)', 1.45, 17.8, 90, { w: 3.6, d: 0.4, h: 2.48 }),
  O('estibas_plasticas', 'Estibas plásticas vacías', 2.6, 22.4, 90, { h: 1.0, params: { count: 6, topCrates: 2 } }),
  O('escalera', 'Escalera de tijera', 6.75, 11.6, 90),
  // ---------- Recepción / entrada ----------
  O('canastas', 'Canastas rojas (entrada)', 0.45, 1.3, 90, { w: 1.8, d: 0.8, h: 2.2, params: { palette: ['#c62828', '#d32f2f', '#b71c1c'] } }),
  O('canastas', 'Canastas verdes (entrada)', 0.45, 2.95, 90, { w: 1.2, d: 0.8, h: 2.5, params: { palette: ['#1f6b3a', '#2e7d32', '#1b5e20'] } }),
  O('pallet_vacio', 'Estiba y cajón de madera', 2.2, 1.2, 20),
  O('molino_rodillos', 'Molino de rodillos (muestras)', 1.6, 3.0, 0),
  O('sacos_pila', 'Sacos vacíos (amarillos y blancos)', 1.1, 3.75, 0, { w: 0.6, d: 0.55, zone: 'envases' }),
  O('taburete', 'Sillas de madera (entrada)', 2.45, 2.4, 180),
  O('carro_inox', 'Carro inox con canasta', 2.6, 3.15, 0),
  O('estacion_limpieza', 'Trapeadores colgados (sin estación definida)', 2.85, 3.88, 180, { w: 0.5 }),
  O('extintor', 'Extintor ABC (entrada)', 4.6, 3.82, 180)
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
  { n: 16, title: 'Botonera y canastas', area: 'Sala de proceso', x: 1.9, z: 18.0, yaw: 270 },
  { n: 17, title: 'Secador por aire (salida de la cereza)', area: 'Sala de proceso', x: 5.0, z: 18.6, yaw: 190 },
  { n: 18, title: 'Flotación con banda', area: 'Sala de proceso', x: 4.3, z: 14.2, yaw: 90 },
  { n: 19, title: 'Vista hacia el cuarto frío y la oficina', area: 'Sala de proceso', x: 2.2, z: 16.2, yaw: 15 },
  { n: 20, title: 'Canastas al fondo de la sala', area: 'Sala de proceso', x: 2.0, z: 20.3, yaw: 230 },
  { n: 21, title: 'Sopladores del secador y filtro de agua', area: 'Sala de proceso', x: 5.4, z: 18.4, yaw: 120 },
  { n: 22, title: 'Desde el fondo hacia el cuarto frío', area: 'Sala de proceso', x: 5.6, z: 20.2, yaw: 345 },
  { n: 23, title: 'Oficina: pared y mesón', area: 'Oficina', x: 5.9, z: 9.9, yaw: 30 },
  { n: 24, title: 'Nicho de la oficina con prensa', area: 'Oficina', x: 5.1, z: 9.4, yaw: 0 },
  { n: 25, title: 'Vista completa de la sala de proceso', area: 'Sala de proceso', x: 5.9, z: 10.0, yaw: 185 },
  { n: 26, title: 'pHmetro en calibración (buffer pH 10)', area: 'Oficina', x: 6.4, z: 9.3, yaw: 0 },
  { n: 27, title: 'pHmetro y refractómetro', area: 'Oficina', x: 6.5, z: 9.35, yaw: 5 }
].map((p) => ({ ...p, src: `plantas/boquete/${String(p.n).padStart(2, '0')}.jpg` }));

/**
 * Recomendaciones de ubicación. Se pueden ver en 3D y agregar con un botón (pestaña «Planta»); además,
 * cada belt las incluye en su propuesta a partir del nivel indicado en `belt` (White: 5S y seguridad
 * básica, Yellow: desperdicios, Green: puntos de uso BPM/SST y trazabilidad, Black: estación
 * sanitaria en la línea).
 */
export const boqueteRecommendations = [
  { id: 'lavamanos-entrada', belt: 'white', type: 'lavamanos', name: 'Lavamanos de pedal (antes del pasillo)', x: 6.15, z: 2.95, rotY: 90, w: 0.6, d: 0.45, priority: 'alta', category: 'BPM', reason: 'Todo el personal pasa por la entrada antes de tomar el pasillo: lavado de manos obligatorio antes de tocar la cereza (hoy no hay lavamanos visible). Junto a la puerta del baño, donde ya llega el agua.' },
  { id: 'pediluvio', belt: 'green', type: 'pediluvio', name: 'Pediluvio a la entrada del pasillo', x: 3.8, z: 4.6, rotY: 0, priority: 'alta', category: 'BPM', reason: 'Desinfecta las botas al pasar de la entrada (zona sucia) a la sala de proceso (zona limpia). Cabe en el pasillo y se puede pasar con el gato hidráulico.' },
  { id: 'perchero-epp', belt: 'green', type: 'perchero_epp', name: 'Perchero de EPP: fajas lumbares, arneses, delantales y botas', x: 5.18, z: 3.8, rotY: 180, w: 0.85, priority: 'alta', category: 'SST', reason: 'Se toma el EPP al entrar, antes del lavamanos y del pasillo. Las fajas lumbares quedan a mano para quienes llenan y pesan canastas de 20 kg y para mover sacos (~27 kg); el arnés, para usar la escalera en trabajos en altura.' },
  { id: 'cintillos', belt: 'green', type: 'cintillos', name: 'Mesa de cintillos por finca y planilla de lotes', x: 2.55, z: 14.25, rotY: 0, priority: 'alta', category: 'Trazabilidad', reason: 'Al lado de la pesa: cintillos de cada color (uno por finca) y la planilla del lote a la mano de quien pesa. Así ninguna canasta sale sin su finca.' },
  { id: 'lavamanos-oficina', belt: 'green', type: 'lavamanos', name: 'Lavamanos de la oficina', x: 6.88, z: 9.55, rotY: 90, w: 0.6, d: 0.45, priority: 'media', category: 'BPM / Calidad', reason: 'En la pared de las ventanas, junto al mesón de la oficina: para lavarse antes de tomar muestras y enjuagar electrodos y material (hoy solo hay agua destilada en el mesón).' },
  { id: 'herramientas', belt: 'green', type: 'almacen_herramientas', name: 'Panel de herramientas con siluetas', x: 6.68, z: 19.3, rotY: 90, priority: 'media', category: '5S – Seiton', reason: 'En la pared de las ventanas, junto al secador y al filtro de agua, que son los equipos con más ajustes. Cada herramienta con su silueta: se ve de inmediato si falta.' },
  { id: 'lavamanos-linea', belt: 'green', optimizeFrom: 'black', type: 'lavamanos', name: 'Lavamanos de la línea', x: 6.88, z: 17.6, rotY: 90, w: 0.6, d: 0.45, slotLabel: 'pared de las ventanas, junto al secador', slots: [{ x: 0.35, z: 15.7, rotY: 270, label: 'pared oeste, junto a la pesa y al llenado' }], serves: [{ x: 4.7, z: 12.3, label: 'flotación' }, { x: 3.15, z: 16.45, label: 'llenado' }, { x: 1.9, z: 15.6, label: 'pesaje' }], priority: 'alta', category: 'BPM', reason: 'Lavamanos para los 3 puestos de la línea, en una pared (tubería) y con su espacio reservado: las canastas y lo que se mueva nunca lo tapan.' },
  { id: 'fuente-agua', belt: 'green', type: 'fuente_agua', name: 'Fuente de agua (bebedero) junto a la oficina', x: 6.85, z: 10.25, rotY: 90, priority: 'media', category: 'SST / BPM', reason: 'Agua potable (de la ósmosis) para el personal en una sala húmeda y caliente, en la pared de las ventanas junto a la oficina: se hidratan sin salir de la planta y lejos del producto.' },
  { id: 'plagas-oeste', belt: 'green', type: 'control_plagas', name: 'Control de plagas – pared oeste', x: 0.17, z: 12.6, rotY: 270, priority: 'media', category: 'BPM', reason: 'Estaciones de cebo en el perímetro, contra la pared y numeradas en un plano: requisito de BPM para una planta de alimentos.' },
  { id: 'plagas-fondo', belt: 'green', type: 'control_plagas', name: 'Control de plagas – esquina del fondo', x: 0.17, z: 23.25, rotY: 270, priority: 'media', category: 'BPM', reason: 'Esquina detrás de las canastas, donde suelen anidar roedores.' },
  { id: 'plagas-este', belt: 'green', type: 'control_plagas', name: 'Control de plagas – pared de las ventanas', x: 7.03, z: 21.95, rotY: 90, priority: 'media', category: 'BPM', reason: 'Al fondo de la pared de las ventanas, junto al filtro de agua (zona húmeda).' },
  { id: 'plagas-entrada', belt: 'green', type: 'control_plagas', name: 'Control de plagas – entrada', x: 3.85, z: 0.17, rotY: 0, priority: 'media', category: 'BPM', reason: 'Entre la puerta de vidrio y el portón, por donde entran los sacos.' },
  { id: 'tablero-visual', belt: 'black', type: 'tablero_visual', name: 'Tablero de producción por finca', x: 7.06, z: 16.5, y: 1.1, rotY: 90, priority: 'media', category: 'Gestión visual', reason: 'Frente a la línea: kg por hora contra la meta, canastas pesadas por finca, cambios de lote y Cp/Cpk del peso. Todos ven cómo va el turno sin preguntar.' },
  { id: 'carrete', belt: 'white', type: 'carrete_manguera', name: 'Carrete de mangueras (guardado del lavado)', x: 6.95, z: 12.3, rotY: 90, priority: 'alta', category: 'SST / 5S', reason: 'Las mangueras y la hidrolavadora solo se usan al lavar la planta: al terminar, las mangueras se enrollan aquí, junto al agua de la ósmosis, y la hidrolavadora se guarda al lado. Durante la producción el piso queda libre.' },
  { id: 'casilleros', belt: 'white', type: 'casilleros', name: 'Casilleros para objetos personales', x: 6.15, z: 1.35, rotY: 90, priority: 'media', category: '5S / BPM', reason: 'En la oficina hay zapatos y cajas bajo el mesón: los objetos personales deben quedar fuera del área de proceso, en la entrada.' },
  { id: 'limpieza', belt: 'white', type: 'estacion_limpieza', name: 'Estación de limpieza con código de colores', x: 1.7, z: 23.23, rotY: 180, priority: 'media', category: '5S / BPM', reason: 'Jaladores, trapeadores y escobas colgados junto al área húmeda (no en el piso ni en la entrada), separados por color: producto / pisos / baños.' },
  { id: 'extintor-tablero', belt: 'white', type: 'extintor', name: 'Extintor ABC junto al tablero y el cuarto frío', x: 0.32, z: 10.1, rotY: 270, priority: 'alta', category: 'SST', reason: 'No hay extintor visible dentro de la sala de proceso; el tablero de control y el cuarto frío son puntos de riesgo eléctrico.' },
  { id: 'extintor-co2', belt: 'white', type: 'extintor', name: 'Extintor CO₂ al fondo de la sala', x: 6.88, z: 21.1, rotY: 90, priority: 'media', category: 'SST', reason: 'Cubre el fondo de la sala, el secador y los motores de los sopladores. El CO₂ no deja residuos sobre equipos eléctricos ni sobre la cereza.' },
  { id: 'botiquin', belt: 'white', type: 'botiquin', name: 'Botiquín de primeros auxilios', x: 7.0, z: 10.95, y: 1.2, h: 0.5, d: 0.2, rotY: 90, priority: 'media', category: 'SST', reason: 'Junto a la oficina, visible desde toda la sala y a la salida del pasillo.' },
  { id: 'residuos', belt: 'yellow', type: 'caneca', name: 'Punto ecológico (flotes, sacos, empaques)', x: 8.0, z: 5.0, rotY: 90, priority: 'baja', category: 'Lean / Ambiental', reason: 'Los flotes de la flotación, los sacos vacíos y los empaques salen de la planta y se juntan afuera, junto al portón, para retirarlos sin cruzar el área de proceso.' }
];

/** Mejoras detectadas en las fotos, con el nivel (belt) en que se atienden. */
export const boqueteObservations = [
  { id: 'mangueras', title: 'Durante el lavado, mangueras e hidrolavadora quedan sobre el piso mojado', belt: 'white', category: 'SST / 5S', photos: [10, 11, 19, 22], action: 'Al terminar el lavado, enrollar las mangueras en el carrete y guardar la hidrolavadora: durante la producción no deben estar en la sala.' },
  { id: 'canastas-altas', title: 'Columnas de canastas muy altas dentro del área de proceso', belt: 'white', category: 'SST / Lean', photos: [2, 16, 20, 25], action: 'Máximo 6 de alto (~1,9 m). Separar las canastas vacías limpias de las sucias y dejar a la mano de quien llena solo las que se van a usar.' },
  { id: 'cortina-tela', title: 'Cortina de tela en la puerta de entrada', belt: 'white', category: 'BPM', photos: [1, 6], action: 'Cortina sanitaria de tiras de PVC o puerta de cierre automático, con malla contra insectos.' },
  { id: 'trapeadores', title: 'Trapeadores colgados sin una estación definida', belt: 'white', category: '5S', photos: [4, 5], action: 'Estación de limpieza con código de colores, fuera de la zona de producto.' },
  { id: 'sin-extintor', title: 'No hay extintor visible dentro de la sala de proceso', belt: 'white', category: 'SST', photos: [10, 25], action: 'Extintor ABC junto al tablero de control y CO₂ al fondo de la sala.' },
  { id: 'oficina-personal', title: 'Objetos personales y cajas bajo el mesón de la oficina', belt: 'white', category: '5S / BPM', photos: [7, 13, 24], action: 'Casilleros en la entrada; en el mesón solo equipos de medición y registros.' },
  { id: 'oficina-electrico', title: 'Multitoma y cables en el piso de la oficina; caja eléctrica abierta en el nicho', belt: 'white', category: 'SST', photos: [8, 23, 24], action: 'Canaletas, tomas a 1,2 m de altura y tapa en la caja eléctrica.' },
  { id: 'wifi', title: 'Datos de conexión WiFi anotados a la vista', belt: 'white', category: 'Seguridad de la información', photos: [26, 27], action: 'Retirar la nota y cambiar la contraseña.' },
  { id: 'escalera', title: 'Escalera guardada dentro de la sala de proceso', belt: 'white', category: '5S', photos: [25], action: 'Guardarla fuera de la sala o en un punto marcado; usarla con arnés para trabajos en altura.' },
  { id: 'entrada-mezcla', title: 'En la entrada se mezclan molino, sillas, sacos vacíos y madera', belt: 'white', category: '5S', photos: [5], action: 'Dejar libre el camino de los pallets de sacos (portón → pasillo), definir un lugar para el molino de muestras y retirar la madera que no se usa.' },
  { id: 'fuera-linea', title: 'La despulpadora no es parte de la línea de cereza', belt: 'yellow', category: 'Lean – flujo', photos: [12, 14], action: 'Dejarla al fondo de la sala, fuera del paso de los pallets y de los puestos de llenado y pesaje.' },
  { id: 'piso', title: 'Parches de cemento y charcos en el piso', belt: 'green', category: 'BPM', photos: [13, 15, 19], action: 'Reparar con cerámica o epóxico sanitario y corregir la pendiente hacia el canal de drenaje.' },
  { id: 'trazabilidad', title: 'Trazabilidad por finca con cintillos de colores', belt: 'green', category: 'Calidad', photos: [], action: 'Un color por finca, planilla de lote (finca, fecha, sacos, canastas, kg) y no empezar otra finca hasta cerrar el pallet anterior.' },
  { id: 'pesaje', title: 'Pesaje de cada canasta a 20 kg', belt: 'green', category: 'Calidad (Medir)', photos: [12], action: 'Verificar la pesa cada día con una pesa patrón y registrar los pesos en Producción para calcular Cp/Cpk.' },
  { id: 'ozono', title: 'Agua de flotación con ozono', belt: 'green', category: 'Inocuidad', photos: [18], action: 'Registrar el ozono al iniciar cada lote y cada hora; cambiar el agua al cambiar de finca.' },
  { id: 'azulejos', title: 'Azulejos con manchas de óxido o humedad bajo el mesón', belt: 'green', category: 'BPM', photos: [7, 8, 23], action: 'Revisar posibles filtraciones, sellar y reemplazar los azulejos dañados.' },
  { id: 'sin-lavamanos', title: 'No hay lavamanos visible antes de entrar al proceso', belt: 'green', category: 'BPM', photos: [4, 6], action: 'Lavamanos de pedal y pediluvio a la entrada del pasillo.' },
  { id: 'ph', title: 'El pHmetro marca «CONTAMINATED» durante la calibración', belt: 'green', category: 'Calidad (Medir)', photos: [27], action: 'Limpiar el electrodo, usar buffers frescos y llevar un registro de calibración.' },
  { id: 'epp', title: 'El personal usa faja lumbar y botas, pero no hay un perchero de EPP visible', belt: 'green', category: 'SST', photos: [10, 19], action: 'Perchero de EPP en la entrada, con fajas, arneses, delantales y guantes.' },
  { id: 'pasillo', title: 'Todos los sacos entran por un pasillo de ~1,2 m', belt: 'black', category: 'Lean / SST', photos: [6, 13], action: 'Demarcar el pasillo, definir horarios de entrada de pallets y, a futuro, evaluar una puerta de recepción directa a la sala de proceso.' },
  { id: 'ergonomia', title: 'Llenado, pesaje y apilado de canastas de 20 kg', belt: 'black', category: 'SST – ergonomía', photos: [], action: 'Rotar los puestos cada 2 horas y apilar entre la rodilla y el hombro.' }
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
  description: 'Beneficio de cereza de café a cuarto frío: los sacos llegan por el portón y se bajan en pallets; en la flotación con ozono se abren y la cereza se lava; sube por la banda al secador por aire (pegado y perpendicular); al final se recibe en canastas, se pesa cada canasta a 20 kg, se le pone el cintillo de color de la finca y los pallets por finca van al cuarto frío. Incluye la oficina (rincón con pHmetro y refractómetro) y la despulpadora Bendig, que no es parte de esta línea.'
};
