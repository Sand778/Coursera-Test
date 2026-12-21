// Catálogo de etapas del proceso y tipos de equipo de una planta de beneficio / trilla /
// empaque de café. Cada tipo define dimensiones por defecto (metros), capacidad estimada
// (kg/h), personal mínimo/máximo, palabras clave en español para el intérprete de comandos
// y el modelo 3D procedimental que lo representa.

export const STAGES = [
  { id: 'recepcion', name: 'Recepción', order: 1, color: '#4f8cff' },
  { id: 'despulpado', name: 'Despulpado', order: 2, color: '#e0564a' },
  { id: 'fermentacion', name: 'Fermentación', order: 3, color: '#9b59b6' },
  { id: 'lavado', name: 'Lavado', order: 4, color: '#1abc9c' },
  { id: 'secado', name: 'Secado', order: 5, color: '#e67e22' },
  { id: 'almacen_mp', name: 'Almacén de pergamino / materia prima', order: 6, color: '#b08968' },
  { id: 'trilla', name: 'Trilla', order: 7, color: '#95a5a6' },
  { id: 'clasificacion', name: 'Clasificación y selección', order: 8, color: '#2ecc71' },
  { id: 'tostion', name: 'Tostión y molienda', order: 9, color: '#8d6e63' },
  { id: 'empaque', name: 'Empaque', order: 10, color: '#3498db' },
  { id: 'almacen_pt', name: 'Producto terminado', order: 11, color: '#f1c40f' },
  { id: 'despacho', name: 'Despacho', order: 12, color: '#5d6d7e' }
];

// Áreas de apoyo (no forman parte de la secuencia del flujo de material).
export const AREAS = [
  { id: 'laboratorio', name: 'Laboratorio / catación', color: '#00bcd4' },
  { id: 'cuarto_frio', name: 'Cuarto frío', color: '#81d4fa' },
  { id: 'almacenes', name: 'Almacenes (EPP, herramientas, reactivos)', color: '#ffb74d' },
  { id: 'servicios', name: 'Servicios (baños, agua, vestier)', color: '#aed581' },
  { id: 'oficina', name: 'Oficina', color: '#ce93d8' },
  { id: 'seguridad', name: 'Seguridad', color: '#ef5350' },
  { id: 'mantenimiento', name: 'Mantenimiento', color: '#90a4ae' },
  { id: 'transporte', name: 'Transporte interno', color: '#ffd54f' },
  { id: 'cuarentena', name: 'Zona de etiqueta roja (5S)', color: '#e53935' },
  { id: 'envases', name: 'Canastas, estibas y envases', color: '#26a69a' },
  { id: 'general', name: 'General', color: '#78909c' }
];

export const ALL_ZONES = [...STAGES, ...AREAS];

const DEFAULT_STAGE_ORDER = STAGES.map((s) => s.id);
const DEFAULT_STAGE_NAMES = Object.fromEntries(STAGES.map((s) => [s.id, s.name]));

/**
 * Configura las etapas del flujo para la planta abierta (cada planta tiene su propia secuencia).
 * order: ids en el orden del proceso (null = orden estándar) · names: nombres propios de la planta
 * · only: true = solo las etapas de `order` forman el flujo de material (el resto de equipos,
 * p. ej. una despulpadora que no se usa en esa línea, quedan fuera del recorrido).
 */
export function applyStageOrder(order, { names = null, only = false } = {}) {
  const ids = order && order.length ? [...order, ...DEFAULT_STAGE_ORDER.filter((id) => !order.includes(id))] : DEFAULT_STAGE_ORDER;
  STAGES.sort((a, b) => ids.indexOf(a.id) - ids.indexOf(b.id));
  STAGES.forEach((s, i) => {
    s.order = i + 1;
    s.name = names?.[s.id] || DEFAULT_STAGE_NAMES[s.id];
    s.inFlow = !(only && order?.length) || order.includes(s.id);
  });
}

/** Etapas del flujo de material de la planta abierta. */
export const inFlow = (stageId) => !!stageById[stageId] && stageById[stageId].inFlow !== false;
export const stageById = Object.fromEntries(STAGES.map((s) => [s.id, s]));
export const zoneById = Object.fromEntries(ALL_ZONES.map((z) => [z.id, z]));

// Tipos de equipo. rate = kg/h de café que puede procesar una unidad (estimado, editable).
// crew = [mínimo, máximo] de personas útiles en ese equipo.
// walk = el personal debe poder rodearlo; clutter = elemento típico de desorden (5S).
export const TYPES = [
  // Recepción
  { id: 'bascula', name: 'Báscula de plataforma', zone: 'recepcion', w: 1.2, d: 1.2, h: 0.9, color: '#607d8b', rate: 3000, crew: [1, 1], model: 'scale', icon: '⚖️', kw: ['bascula', 'balanza', 'pesa', 'pesaje'] },
  { id: 'tolva', name: 'Tolva de recepción', zone: 'recepcion', w: 2, d: 2, h: 2.4, color: '#9e9e9e', rate: 1500, crew: [1, 2], model: 'hopper', icon: '🔻', kw: ['tolva', 'recibidor'] },
  // Beneficio húmedo
  { id: 'despulpadora', name: 'Despulpadora', zone: 'despulpado', w: 1.6, d: 1.2, h: 1.7, color: '#c0392b', rate: 900, crew: [1, 2], model: 'pulper', icon: '⚙️', kw: ['despulpadora', 'despulpador', 'pulpero'] },
  { id: 'tanque', name: 'Tanque de fermentación', zone: 'fermentacion', w: 2, d: 2, h: 1.8, color: '#b0bec5', rate: 500, crew: [0, 1], model: 'tank', icon: '🛢️', kw: ['tanque', 'fermentacion', 'fermentador', 'tina'] },
  { id: 'lavadora', name: 'Lavadora / canal de correteo', zone: 'lavado', w: 3.2, d: 1.1, h: 1.3, color: '#26a69a', rate: 800, crew: [1, 2], model: 'washer', icon: '💧', kw: ['lavadora', 'canal', 'correteo', 'desmucilaginador', 'lavado'] },
  // Secado
  { id: 'secadora', name: 'Secadora (silo / guardiola)', zone: 'secado', w: 2.6, d: 2.6, h: 3.2, color: '#ef6c00', rate: 350, crew: [1, 1], model: 'dryer', icon: '🔥', kw: ['secadora', 'silo', 'guardiola', 'secador'] },
  { id: 'marquesina', name: 'Marquesina / camas de secado', zone: 'secado', w: 6, d: 4, h: 2.6, color: '#ffcc80', rate: 120, crew: [1, 2], model: 'greenhouse', icon: '🏕️', kw: ['marquesina', 'patio', 'elba', 'camilla', 'camas de secado', 'cama africana'] },
  { id: 'hornilla', name: 'Hornilla / intercambiador de calor', zone: 'secado', w: 1.5, d: 1.5, h: 2, color: '#5d4037', rate: 0, crew: [0, 1], model: 'furnace', icon: '♨️', kw: ['hornilla', 'quemador', 'intercambiador', 'caldera'] },
  // Trilla y clasificación
  { id: 'trilladora', name: 'Trilladora', zone: 'trilla', w: 2, d: 1.5, h: 2.1, color: '#78909c', rate: 500, crew: [1, 2], model: 'huller', icon: '🏭', kw: ['trilladora', 'trilla', 'descascaradora', 'pulidora'] },
  { id: 'zaranda', name: 'Zaranda / clasificadora por tamaño', zone: 'clasificacion', w: 2.2, d: 1.2, h: 1.5, color: '#43a047', rate: 600, crew: [1, 1], model: 'sieve', icon: '🔲', kw: ['zaranda', 'clasificadora', 'criba', 'tamiz'] },
  { id: 'densimetrica', name: 'Mesa densimétrica', zone: 'clasificacion', w: 2.6, d: 1.6, h: 1.4, color: '#388e3c', rate: 500, crew: [1, 1], model: 'gravity', icon: '📐', kw: ['densimetrica', 'mesa densimetrica', 'gravimetrica'] },
  { id: 'seleccion', name: 'Mesa de selección (manual/electrónica)', zone: 'clasificacion', w: 3, d: 1.1, h: 0.95, color: '#66bb6a', rate: 150, crew: [2, 4], model: 'sortTable', icon: '🖐️', kw: ['seleccion', 'escogedora', 'mesa de seleccion', 'electronica', 'escogida'] },
  // Tostión
  { id: 'tostadora', name: 'Tostadora', zone: 'tostion', w: 1.8, d: 1.4, h: 2, color: '#6d4c41', rate: 60, crew: [1, 1], model: 'roaster', icon: '☕', kw: ['tostadora', 'tostador', 'tostion', 'tueste'] },
  { id: 'molino', name: 'Molino', zone: 'tostion', w: 0.8, d: 0.8, h: 1.6, color: '#8d6e63', rate: 100, crew: [0, 1], model: 'grinder', icon: '🌀', kw: ['molino', 'moledora'] },
  // Empaque
  { id: 'empacadora', name: 'Empacadora / selladora', zone: 'empaque', w: 1.6, d: 1.2, h: 1.9, color: '#1e88e5', rate: 300, crew: [1, 2], model: 'packer', icon: '📦', kw: ['empacadora', 'selladora', 'envasadora', 'empaque'] },
  { id: 'mesa', name: 'Mesa de trabajo', zone: 'empaque', w: 2, d: 1, h: 0.9, color: '#a1887f', rate: 150, crew: [1, 2], model: 'table', icon: '🪑', kw: ['mesa de trabajo', 'mesa', 'banco de trabajo'] },
  { id: 'banda', name: 'Banda transportadora', zone: 'transporte', w: 4, d: 0.8, h: 0.9, color: '#455a64', rate: 0, crew: [0, 0], model: 'conveyor', icon: '➡️', kw: ['banda', 'transportador', 'cinta', 'elevador', 'sinfin'] },
  // Almacenamiento
  { id: 'estanteria', name: 'Estantería / rack', zone: 'almacen_pt', w: 3, d: 1, h: 2.6, color: '#ff8f00', rate: 0, crew: [0, 0], model: 'rack', icon: '🗄️', kw: ['estanteria', 'rack', 'anaquel', 'repisa'] },
  { id: 'pallet_cajas', name: 'Estiba con cajas (20 kg)', zone: 'almacen_pt', w: 1.2, d: 1, h: 1.3, color: '#c8a165', rate: 0, crew: [0, 0], model: 'palletBoxes', icon: '📦', passable: true, kw: ['estiba con cajas', 'pallet con cajas', 'cajas', 'estiba de cajas'] },
  { id: 'pallet_sacos', name: 'Estiba con sacos', zone: 'almacen_mp', w: 1.2, d: 1, h: 1.2, color: '#d7ccc8', rate: 0, crew: [0, 0], model: 'palletSacks', icon: '🎒', passable: true, kw: ['estiba con sacos', 'sacos', 'pallet con sacos', 'bultos', 'costales'] },
  { id: 'pallet_vacio', name: 'Estiba vacía', zone: 'transporte', w: 1.2, d: 1, h: 0.15, color: '#a1887f', rate: 0, crew: [0, 0], model: 'pallet', icon: '🟫', clutter: true, passable: true, kw: ['estiba vacia', 'pallet vacio', 'estiba', 'pallet'] },
  { id: 'desuso', name: 'Material en desuso', zone: 'general', w: 1.5, d: 1, h: 0.8, color: '#6d6d6d', rate: 0, crew: [0, 0], model: 'junk', icon: '🗑️', clutter: true, kw: ['desuso', 'chatarra', 'basura', 'repuestos viejos', 'material viejo'] },
  // Áreas de apoyo / almacenes interactivos
  { id: 'cuarto_frio', name: 'Cuarto frío', zone: 'cuarto_frio', w: 4, d: 3, h: 3, color: '#e3f2fd', rate: 0, crew: [0, 0], model: 'coldRoom', icon: '❄️', warehouse: 'cuarto_frio', room: true, container: true, kw: ['cuarto frio', 'camara fria', 'refrigeracion', 'nevera'] },
  { id: 'laboratorio', name: 'Laboratorio de calidad / catación', zone: 'laboratorio', w: 4, d: 3.5, h: 3, color: '#e0f7fa', rate: 0, crew: [1, 2], model: 'lab', icon: '🔬', warehouse: 'laboratorio', room: true, kw: ['laboratorio', 'catacion', 'calidad', 'lab'] },
  { id: 'almacen_epp', name: 'Almacén de seguridad (EPP)', zone: 'almacenes', w: 2.2, d: 0.8, h: 2.1, color: '#fbc02d', rate: 0, crew: [0, 0], model: 'cabinet', icon: '🦺', warehouse: 'seguridad', kw: ['almacen de seguridad', 'epp', 'seguridad', 'elementos de proteccion', 'dotacion'] },
  { id: 'almacen_herramientas', name: 'Almacén de herramientas', zone: 'almacenes', w: 2.2, d: 0.8, h: 2.1, color: '#546e7a', rate: 0, crew: [0, 0], model: 'toolboard', icon: '🔧', warehouse: 'herramientas', kw: ['herramientas', 'almacen de herramientas', 'panel de herramientas', 'taller'] },
  { id: 'almacen_reactivos', name: 'Gabinete de reactivos', zone: 'almacenes', w: 1.6, d: 0.7, h: 2, color: '#7e57c2', rate: 0, crew: [0, 0], model: 'cabinet', icon: '🧪', warehouse: 'reactivos', kw: ['reactivos', 'quimicos', 'gabinete de reactivos', 'insumos quimicos'] },
  { id: 'almacen_mp', name: 'Bodega de materia prima', zone: 'almacen_mp', w: 5, d: 4, h: 3, color: '#bcaaa4', rate: 0, crew: [0, 1], model: 'storeRoom', icon: '🏚️', warehouse: 'materia_prima', room: true, kw: ['bodega de materia prima', 'bodega de pergamino', 'almacen de materia prima', 'bodega'] },
  { id: 'almacen_pt', name: 'Bodega de producto terminado', zone: 'almacen_pt', w: 5, d: 4, h: 3, color: '#ffe082', rate: 0, crew: [0, 1], model: 'storeRoom', icon: '🏬', warehouse: 'producto_terminado', room: true, kw: ['producto terminado', 'bodega de producto', 'almacen de producto terminado'] },
  { id: 'oficina', name: 'Oficina', zone: 'oficina', w: 4, d: 3, h: 2.8, color: '#f3e5f5', rate: 0, crew: [0, 0], model: 'office', icon: '🗂️', room: true, kw: ['oficina', 'administracion'] },
  { id: 'bano', name: 'Baño', zone: 'servicios', w: 2.5, d: 2, h: 2.6, color: '#e8f5e9', rate: 0, crew: [0, 0], model: 'bathroom', icon: '🚻', room: true, kw: ['bano', 'sanitario', 'inodoro', 'servicio sanitario'] },
  { id: 'vestier', name: 'Vestier / lockers', zone: 'servicios', w: 3, d: 2, h: 2.6, color: '#dcedc8', rate: 0, crew: [0, 0], model: 'lockers', icon: '🚪', room: true, kw: ['vestier', 'vestidor', 'lockers', 'casilleros'] },
  { id: 'fuente_agua', name: 'Fuente de agua (bebedero)', zone: 'servicios', w: 0.6, d: 0.6, h: 1.1, color: '#4fc3f7', rate: 0, crew: [0, 0], model: 'fountain', icon: '🚰', plumbing: true, kw: ['fuente de agua', 'fuente', 'bebedero', 'dispensador de agua', 'agua potable'] },
  { id: 'lavamanos', name: 'Lavamanos / estación sanitaria', zone: 'servicios', w: 1.2, d: 0.6, h: 1, color: '#b3e5fc', rate: 0, crew: [0, 0], model: 'sink', icon: '🧼', plumbing: true, kw: ['lavamanos', 'lavado de manos', 'estacion sanitaria', 'pediluvio'] },
  { id: 'extintor', name: 'Extintor', zone: 'seguridad', w: 0.4, d: 0.4, h: 1, color: '#e53935', rate: 0, crew: [0, 0], model: 'extinguisher', icon: '🧯', kw: ['extintor', 'extinguidor'] },
  { id: 'botiquin', name: 'Botiquín / estación de primeros auxilios', zone: 'seguridad', w: 0.8, d: 0.4, h: 1.6, color: '#ffffff', rate: 0, crew: [0, 0], model: 'firstAid', icon: '⛑️', kw: ['botiquin', 'primeros auxilios', 'camilla de emergencia'] },
  { id: 'ducha_emergencia', name: 'Ducha y lavaojos de emergencia', zone: 'seguridad', w: 1, d: 1, h: 2.3, color: '#ffeb3b', rate: 0, crew: [0, 0], model: 'shower', icon: '🚿', plumbing: true, kw: ['ducha de emergencia', 'lavaojos', 'ducha'] },
  { id: 'compresor', name: 'Compresor / tablero eléctrico', zone: 'mantenimiento', w: 1.2, d: 0.8, h: 1.4, color: '#607d8b', rate: 0, crew: [0, 0], model: 'compressor', icon: '🔌', kw: ['compresor', 'tablero', 'generador', 'planta electrica'] },
  { id: 'montacargas', name: 'Montacargas', zone: 'transporte', w: 2.4, d: 1.2, h: 2.2, color: '#ffb300', rate: 0, crew: [0, 1], model: 'forklift', icon: '🚜', vehicle: true, kw: ['montacargas', 'montacarga', 'elevador de carga'] },
  { id: 'estibador', name: 'Estibador manual (gato)', zone: 'transporte', w: 1.5, d: 0.7, h: 1.2, color: '#f57c00', rate: 0, crew: [0, 0], model: 'palletJack', icon: '🛒', kw: ['estibador', 'gato hidraulico', 'carretilla', 'transpaleta'] },
  { id: 'caneca', name: 'Punto ecológico / canecas', zone: 'servicios', w: 1.5, d: 0.5, h: 1, color: '#43a047', rate: 0, crew: [0, 0], model: 'bins', icon: '♻️', kw: ['caneca', 'punto ecologico', 'reciclaje', 'residuos'] },
  { id: 'generico', name: 'Equipo genérico', zone: 'general', w: 2, d: 1.5, h: 1.8, color: '#90a4ae', rate: 300, crew: [1, 1], model: 'generic', icon: '🔳', kw: ['equipo', 'maquina'] },
  // ---- Equipos tal como se ven en la planta de Boquete (modelos más fieles) ----
  { id: 'lavadora_burbujas', name: 'Lavadora de burbujas con banda elevadora', zone: 'lavado', w: 3.3, d: 1.3, h: 1.5, color: '#b9c6cf', rate: 1000, crew: [1, 2], model: 'bubbleWasher', icon: '🫧', kw: ['lavadora de burbujas', 'lavadora de flotacion', 'flotador', 'lavadora de cereza', 'banda azul'] },
  { id: 'secador_aire', name: 'Mesa de escurrido con sopladores (secador por aire)', zone: 'lavado', w: 2.8, d: 1.1, h: 1.55, color: '#c9d1d6', rate: 1000, crew: [0, 1], model: 'airDryer', icon: '🌬️', kw: ['secador por aire', 'sopladores', 'escurridor', 'mesa vibratoria', 'mesa de escurrido', 'cuchilla de aire'] },
  { id: 'despulpadora_dph3', name: 'Despulpadora Bendig DPH-3', zone: 'despulpado', w: 0.75, d: 0.95, h: 1.3, color: '#cfd8dc', rate: 350, crew: [1, 1], model: 'pulperSmall', icon: '⚙️', kw: ['bendig', 'dph-3', 'dph3', 'despulpadora pequena', 'despulpador bendig'] },
  { id: 'bascula_columna', name: 'Báscula de plataforma con indicador', zone: 'recepcion', w: 0.6, d: 0.8, h: 1.15, color: '#1e88e5', rate: 3000, crew: [1, 1], model: 'platformScale', icon: '⚖️', kw: ['bascula azul', 'bascula digital', 'bascula de piso', 'pesa digital'] },
  { id: 'fermentador_inox', name: 'Tanque fermentador de acero inoxidable', zone: 'fermentacion', w: 1.35, d: 1.35, h: 2.5, color: '#c7cfd4', rate: 500, crew: [0, 1], model: 'fermenterTall', icon: '🛢️', kw: ['tanque inox', 'fermentador', 'tanque de acero', 'biorreactor', 'tanque vertical'] },
  { id: 'chiller', name: 'Enfriador de agua (chiller)', zone: 'fermentacion', w: 1.2, d: 0.8, h: 1.25, color: '#ece6d6', rate: 0, crew: [0, 0], model: 'chiller', icon: '🧊', kw: ['chiller', 'enfriador', 'unidad de enfriamiento', 'condensadora'] },
  { id: 'osmosis', name: 'Equipo de ósmosis inversa', zone: 'mantenimiento', w: 0.9, d: 0.6, h: 1.8, color: '#c9d1d6', rate: 0, crew: [0, 0], model: 'roSystem', icon: '💧', kw: ['osmosis', 'osmosis inversa', 'tratamiento de agua', 'purificador de agua'] },
  { id: 'ablandador', name: 'Filtro / ablandador de agua', zone: 'mantenimiento', w: 0.9, d: 0.6, h: 1.6, color: '#e8dcc0', rate: 0, crew: [0, 0], model: 'softener', icon: '🚿', kw: ['ablandador', 'suavizador', 'filtro de agua', 'tanque de salmuera'] },
  { id: 'tablero_control', name: 'Tablero de control de acero inoxidable', zone: 'mantenimiento', w: 0.9, d: 0.4, h: 1.95, color: '#c7cfd4', rate: 0, crew: [0, 0], model: 'controlPanel', icon: '🎛️', kw: ['tablero de control', 'tablero inox', 'panel de control', 'controladores'] },
  { id: 'canastas', name: 'Columnas de canastas cosecheras', zone: 'envases', w: 1.2, d: 0.4, h: 2.4, color: '#37474f', rate: 0, crew: [0, 0], model: 'crates', icon: '🧺', passable: true, kw: ['canastas', 'canastillas', 'cajas plasticas', 'gavetas', 'canastas cosecheras', 'javas'] },
  { id: 'estibas_plasticas', name: 'Estibas plásticas apiladas', zone: 'envases', w: 1.2, d: 1.0, h: 0.9, color: '#212121', rate: 0, crew: [0, 0], model: 'plasticPallets', icon: '⬛', passable: true, kw: ['estibas plasticas', 'pallets plasticos', 'tarimas plasticas'] },
  { id: 'hidrolavadora', name: 'Hidrolavadora', zone: 'mantenimiento', w: 0.4, d: 0.4, h: 0.95, color: '#ffa000', rate: 0, crew: [0, 0], model: 'pressureWasher', icon: '🔫', kw: ['hidrolavadora', 'lavadora a presion', 'karcher', 'ingco'] },
  { id: 'manguera', name: 'Mangueras sobre el piso', zone: 'mantenimiento', w: 2.4, d: 1.4, h: 0.05, color: '#c62828', rate: 0, crew: [0, 0], model: 'hose', icon: '➰', hazard: true, kw: ['manguera', 'mangueras', 'cables en el piso'] },
  { id: 'carrete_manguera', name: 'Carrete enrollador de manguera', zone: 'mantenimiento', w: 0.6, d: 0.35, h: 0.7, color: '#ff7043', rate: 0, crew: [0, 0], model: 'hoseReel', icon: '🌀', kw: ['carrete', 'enrollador', 'carrete de manguera'] },
  { id: 'escalera', name: 'Escalera de tijera', zone: 'mantenimiento', w: 0.7, d: 0.55, h: 1.8, color: '#e65100', rate: 0, crew: [0, 0], model: 'ladder', icon: '🪜', kw: ['escalera'] },
  { id: 'molino_rodillos', name: 'Molino de rodillos con tolva (muestras)', zone: 'laboratorio', w: 0.75, d: 0.75, h: 1.9, color: '#cfd8dc', rate: 50, crew: [0, 1], model: 'rollerMill', icon: '🌀', kw: ['molino de rodillos', 'molino de muestras', 'quebrador'] },
  { id: 'carro_inox', name: 'Carro de acero inoxidable', zone: 'transporte', w: 0.8, d: 0.55, h: 0.75, color: '#cfd8dc', rate: 0, crew: [0, 0], model: 'cart', icon: '🛒', kw: ['carro', 'carrito', 'mesa con ruedas'] },
  { id: 'taburete', name: 'Taburete de madera', zone: 'laboratorio', w: 0.45, d: 0.45, h: 1.0, color: '#4e342e', rate: 0, crew: [0, 0], model: 'stool', icon: '🪑', kw: ['taburete', 'silla', 'silla de madera', 'banco'] },
  { id: 'sacos_pila', name: 'Sacos', zone: 'almacen_mp', w: 0.9, d: 0.7, h: 0.6, color: '#fbc02d', rate: 0, crew: [0, 0], model: 'sackPile', icon: '🎒', passable: true, kw: ['saco amarillo', 'sacos amarillos', 'pila de sacos'] },
  { id: 'meson_lab', name: 'Mesón de laboratorio (galvanizado)', zone: 'laboratorio', w: 2.0, d: 0.55, h: 0.9, color: '#9aa4ab', rate: 0, crew: [1, 1], model: 'labBench', icon: '🧪', warehouse: 'laboratorio', kw: ['meson', 'meson de laboratorio', 'mesa de reactivos', 'mesa del laboratorio'] },
  { id: 'nicho_lab', name: 'Nicho de laboratorio con prensa', zone: 'laboratorio', w: 1.3, d: 0.7, h: 2.2, color: '#d7c3a5', rate: 0, crew: [0, 0], model: 'labNiche', icon: '🔬', warehouse: 'reactivos', kw: ['nicho', 'prensa', 'nicho del laboratorio'] },
  { id: 'panel_alarma', name: 'Panel de alarma contra incendio', zone: 'seguridad', w: 0.45, d: 0.15, h: 0.6, color: '#d32f2f', rate: 0, crew: [0, 0], model: 'firePanel', icon: '🚨', kw: ['panel de alarma', 'alarma contra incendio', 'edwards', 'fireshield'] },
  { id: 'aire_acondicionado', name: 'Aire acondicionado (split)', zone: 'servicios', w: 0.95, d: 0.25, h: 0.32, color: '#f5f5f5', rate: 0, crew: [0, 0], model: 'acUnit', icon: '❄️', kw: ['aire acondicionado', 'split', 'minisplit'] },
  { id: 'recinto_pvc', name: 'Zona de fermentación con cortina PVC', zone: 'fermentacion', w: 4.2, d: 2.8, h: 2.8, color: '#cfe8f3', rate: 0, crew: [0, 0], model: 'pvcEnclosure', icon: '🫙', room: true, container: true, kw: ['cortina pvc', 'zona de fermentacion', 'cuarto de fermentacion', 'recinto de fermentacion'] },
  { id: 'pediluvio', name: 'Pediluvio (desinfección de botas)', zone: 'servicios', w: 1.0, d: 0.6, h: 0.08, color: '#26c6da', rate: 0, crew: [0, 0], model: 'footbath', icon: '🥾', kw: ['pediluvio', 'tapete sanitizante', 'lava botas', 'desinfeccion de botas'] },
  { id: 'perchero_epp', name: 'Perchero de EPP (fajas lumbares, arneses, delantales)', zone: 'almacenes', w: 1.2, d: 0.35, h: 1.8, color: '#fdd835', rate: 0, crew: [0, 0], model: 'eppRack', icon: '🦺', warehouse: 'seguridad', kw: ['perchero', 'fajas', 'faja lumbar', 'fajas lumbares', 'arneses', 'arnes', 'delantales', 'perchero de epp'] },
  { id: 'estacion_limpieza', name: 'Estación de limpieza (panel de aseo)', zone: 'servicios', w: 1.2, d: 0.3, h: 1.8, color: '#90caf9', rate: 0, crew: [0, 0], model: 'cleaningBoard', icon: '🧹', kw: ['estacion de limpieza', 'trapeadores', 'escobas', 'panel de aseo', 'jaladores'] },
  { id: 'ozonizador', name: 'Generador de ozono (agua de flotación)', zone: 'lavado', w: 0.4, d: 0.2, h: 0.5, color: '#e3f2fd', rate: 0, crew: [0, 0], model: 'ozoneUnit', icon: '🫧', kw: ['ozono', 'ozonizador', 'generador de ozono'] },
  { id: 'pallet_canastas', name: 'Pallet con canastas de cereza (20 kg c/u)', zone: 'almacen_pt', w: 1.2, d: 1.0, h: 1.4, color: '#2e7d32', rate: 0, crew: [0, 0], model: 'palletCrates', icon: '🧺', passable: true, kw: ['pallet de canastas', 'canastas pesadas', 'pallet por finca', 'canastas llenas', 'pallet de cereza'] },
  { id: 'cintillos', name: 'Mesa de cintillos por finca (trazabilidad)', zone: 'empaque', w: 0.6, d: 0.4, h: 0.9, color: '#8d6e63', rate: 0, crew: [0, 0], model: 'tieStation', icon: '🏷️', kw: ['cintillos', 'cintillo', 'precintos', 'amarras', 'trazabilidad', 'colores por finca'] },
  { id: 'control_plagas', name: 'Estación de control de plagas (cebadero)', zone: 'seguridad', w: 0.25, d: 0.2, h: 0.15, color: '#263238', rate: 0, crew: [0, 0], model: 'baitStation', icon: '🐀', kw: ['control de plagas', 'cebadero', 'trampa', 'roedores', 'plagas'] },
  { id: 'tablero_visual', name: 'Tablero visual de producción', zone: 'general', w: 1.0, d: 0.06, h: 0.7, color: '#ffffff', rate: 0, crew: [0, 0], model: 'whiteboard', icon: '📋', kw: ['tablero', 'tablero visual', 'pizarra', 'gestion visual', 'indicadores'] },
  { id: 'casilleros', name: 'Casilleros para objetos personales', zone: 'servicios', w: 1.2, d: 0.45, h: 1.8, color: '#1e5fa8', rate: 0, crew: [0, 0], model: 'lockerBank', icon: '🔐', kw: ['casilleros', 'locker', 'objetos personales'] },
  // Baño (aparatos sueltos dentro de un baño ya construido)
  { id: 'inodoro', name: 'Inodoro', zone: 'servicios', w: 0.42, d: 0.68, h: 0.8, color: '#fafafa', rate: 0, crew: [0, 0], model: 'toilet', icon: '🚽', kw: ['inodoro', 'sanitario', 'taza', 'excusado'] },
  { id: 'lavamanos_bano', name: 'Lavamanos de pedestal con espejo', zone: 'servicios', w: 0.55, d: 0.45, h: 1.75, color: '#fafafa', rate: 0, crew: [0, 0], model: 'pedestalSink', icon: '🪞', kw: ['lavamanos del baño', 'lavamanos de pedestal', 'espejo'] },
  { id: 'ducha_bano', name: 'Ducha con puerta de vidrio', zone: 'servicios', w: 1.1, d: 0.9, h: 2.05, color: '#4db6ac', rate: 0, crew: [0, 0], model: 'showerStall', icon: '🚿', kw: ['ducha del baño', 'regadera', 'cabina de ducha'] },
  { id: 'balde_trapeador', name: 'Balde con escurridor y trapeador', zone: 'servicios', w: 0.5, d: 0.45, h: 0.9, color: '#fdd835', rate: 0, crew: [0, 0], model: 'mopBucket', icon: '🪣', kw: ['balde', 'trapeador', 'mopa', 'escurridor'] },
  // Bodega (atrás de la sala de proceso)
  { id: 'bidones', name: 'Bidones plásticos', zone: 'almacenes', w: 1.0, d: 0.7, h: 1.1, color: '#8d969b', rate: 0, crew: [0, 0], model: 'drums', icon: '🛢️', passable: true, kw: ['bidones', 'bidon', 'pomas', 'garrafones', 'canecas plasticas'] },
  { id: 'barril', name: 'Barriles plásticos de 200 L', zone: 'almacenes', w: 1.2, d: 0.62, h: 0.95, color: '#1565c0', rate: 0, crew: [0, 0], model: 'barrels', icon: '🛢️', kw: ['barril', 'barriles', 'tambor', 'tanque azul'] },
  { id: 'calentador', name: 'Calentador de agua con quemador', zone: 'mantenimiento', w: 0.8, d: 0.8, h: 1.45, color: '#37474f', rate: 0, crew: [0, 0], model: 'boiler', icon: '🔥', kw: ['calentador', 'caldera', 'quemador', 'boiler'] },
  { id: 'lavavajillas', name: 'Lavavajillas industrial', zone: 'mantenimiento', w: 0.62, d: 0.65, h: 1.35, color: '#b0bec5', rate: 0, crew: [0, 0], model: 'dishwasher', icon: '🍽️', kw: ['lavavajillas', 'lavaplatos industrial', 'lavadora de utensilios'] },
  { id: 'repisa_pared', name: 'Repisa de pared (alta)', zone: 'almacenes', w: 1.6, d: 0.45, h: 0.45, color: '#263238', rate: 0, crew: [0, 0], model: 'wallShelf', icon: '🗃️', kw: ['repisa', 'repisa de pared', 'entrepaño', 'anaquel de pared'] },
  { id: 'estanteria_alambre', name: 'Estantería de alambre (repuestos y mangueras)', zone: 'almacenes', w: 1.2, d: 0.45, h: 1.8, color: '#b0bec5', rate: 0, crew: [0, 0], model: 'wireRack', icon: '🗄️', warehouse: 'bodega', kw: ['estanteria de alambre', 'repuestos', 'accesorios inox', 'mangueras de grado alimenticio'] },
  { id: 'pinturas', name: 'Galones de pintura y solventes', zone: 'almacenes', w: 0.7, d: 0.45, h: 0.4, color: '#1a237e', rate: 0, crew: [0, 0], model: 'paintCans', icon: '🎨', kw: ['pintura', 'pinturas', 'solventes', 'galones'] },
  { id: 'lavadero', name: 'Lavadero (pileta inox)', zone: 'mantenimiento', w: 0.8, d: 0.6, h: 0.95, color: '#1976d2', rate: 0, crew: [0, 0], model: 'utilitySink', icon: '🚰', kw: ['lavadero', 'pileta', 'fregadero', 'poceta'] }
];

export const typeById = Object.fromEntries(TYPES.map((t) => [t.id, t]));
/** Lavamanos, fuentes de agua, duchas: llevan tubería, van contra una pared y su espacio se reserva. */
export const isPlumbing = (o) => !!typeById[o?.type]?.plumbing;

export function getType(id) {
  return typeById[id] || typeById.generico;
}

/** Zona (etapa o área) efectiva de un objeto. */
export function zoneOf(obj) {
  return obj.zone || getType(obj.type).zone || 'general';
}

export function stageOrder(zoneId) {
  return stageById[zoneId]?.order ?? null;
}

/** Normaliza texto en español: minúsculas, sin tildes, espacios simples. */
export function norm(s) {
  return String(s || '')
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/[^a-z0-9ñ.,x×\s-]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

/** Busca el tipo de equipo mencionado en un texto (la coincidencia de palabra clave más larga gana). */
export function findTypeInText(text) {
  const t = ' ' + norm(text) + ' ';
  let best = null;
  let bestLen = 0;
  for (const type of TYPES) {
    for (const kw of type.kw) {
      const k = norm(kw);
      const re = new RegExp(`(^|\\s)${k.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}(es|s)?(\\s|$)`);
      if (re.test(t) && k.length > bestLen) {
        best = type;
        bestLen = k.length;
      }
    }
  }
  return best;
}

/** Busca una zona mencionada en un texto ("en recepción", "zona de secado"...). */
export function findZoneInText(text) {
  const t = norm(text);
  const aliases = {
    recepcion: ['recepcion', 'entrada de cafe', 'recibo'],
    despulpado: ['despulpado', 'despulpe'],
    fermentacion: ['fermentacion'],
    lavado: ['zona de lavado', 'lavado'],
    secado: ['secado', 'zona de secado'],
    almacen_mp: ['materia prima', 'pergamino', 'bodega de materia'],
    trilla: ['trilla'],
    clasificacion: ['clasificacion', 'seleccion'],
    tostion: ['tostion', 'tueste'],
    empaque: ['empaque', 'empacado'],
    almacen_pt: ['producto terminado'],
    despacho: ['despacho', 'salida', 'cargue'],
    laboratorio: ['laboratorio', 'catacion'],
    cuarto_frio: ['cuarto frio'],
    servicios: ['servicios', 'zona social', 'descanso', 'cafeteria', 'comedor'],
    oficina: ['oficina', 'administracion'],
    almacenes: ['almacenes', 'almacen'],
    mantenimiento: ['mantenimiento', 'taller']
  };
  let best = null;
  let bestLen = 0;
  for (const [zone, words] of Object.entries(aliases)) {
    for (const w of words) {
      if (t.includes(w) && w.length > bestLen) {
        best = zone;
        bestLen = w.length;
      }
    }
  }
  return best;
}

let idCounter = 0;
export function uid(prefix = 'o') {
  idCounter = (idCounter + 1) % 1e6;
  return `${prefix}_${Date.now().toString(36)}${Math.random().toString(36).slice(2, 7)}${idCounter.toString(36)}`;
}

/** Crea un objeto de planta a partir de un tipo, con valores por defecto. */
export function makeObject(typeId, props = {}) {
  const t = getType(typeId);
  return {
    id: props.id || uid(),
    type: t.id,
    name: props.name || t.name,
    x: props.x ?? 0,
    z: props.z ?? 0,
    y: props.y ?? 0,
    rotY: props.rotY ?? 0,
    rotX: props.rotX ?? 0,
    rotZ: props.rotZ ?? 0,
    w: props.w ?? t.w,
    d: props.d ?? t.d,
    h: props.h ?? t.h,
    zone: props.zone || t.zone,
    color: props.color || null,
    rate: props.rate ?? t.rate,
    crewMin: props.crewMin ?? t.crew[0],
    crewMax: props.crewMax ?? t.crew[1],
    fixed: !!props.fixed,
    userAdded: !!props.userAdded,
    source: props.source || 'manual',
    notes: props.notes || '',
    photo: props.photo || null,
    confidence: props.confidence ?? null,
    params: props.params || null,
    role: props.role || null,
    specs: props.specs || null
  };
}

export const BELTS = [
  { id: 'base', name: 'Planta actual', short: 'Actual', color: '#90a4ae', text: '#0f1419' },
  { id: 'white', name: 'White Belt', short: 'White', color: '#f5f5f5', text: '#111' },
  { id: 'yellow', name: 'Yellow Belt', short: 'Yellow', color: '#fdd835', text: '#111' },
  { id: 'green', name: 'Green Belt', short: 'Green', color: '#43a047', text: '#fff' },
  { id: 'black', name: 'Black Belt', short: 'Black', color: '#111111', text: '#fff' }
];
export const beltById = Object.fromEntries(BELTS.map((b) => [b.id, b]));
