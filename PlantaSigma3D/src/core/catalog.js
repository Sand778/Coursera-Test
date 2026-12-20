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
  { id: 'general', name: 'General', color: '#78909c' }
];

export const ALL_ZONES = [...STAGES, ...AREAS];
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
  { id: 'pallet_cajas', name: 'Estiba con cajas (20 kg)', zone: 'almacen_pt', w: 1.2, d: 1, h: 1.3, color: '#c8a165', rate: 0, crew: [0, 0], model: 'palletBoxes', icon: '📦', kw: ['estiba con cajas', 'pallet con cajas', 'cajas', 'estiba de cajas'] },
  { id: 'pallet_sacos', name: 'Estiba con sacos', zone: 'almacen_mp', w: 1.2, d: 1, h: 1.2, color: '#d7ccc8', rate: 0, crew: [0, 0], model: 'palletSacks', icon: '🎒', kw: ['estiba con sacos', 'sacos', 'pallet con sacos', 'bultos', 'costales'] },
  { id: 'pallet_vacio', name: 'Estiba vacía', zone: 'transporte', w: 1.2, d: 1, h: 0.15, color: '#a1887f', rate: 0, crew: [0, 0], model: 'pallet', icon: '🟫', clutter: true, kw: ['estiba vacia', 'pallet vacio', 'estiba', 'pallet'] },
  { id: 'desuso', name: 'Material en desuso', zone: 'general', w: 1.5, d: 1, h: 0.8, color: '#6d6d6d', rate: 0, crew: [0, 0], model: 'junk', icon: '🗑️', clutter: true, kw: ['desuso', 'chatarra', 'basura', 'repuestos viejos', 'material viejo'] },
  // Áreas de apoyo / almacenes interactivos
  { id: 'cuarto_frio', name: 'Cuarto frío', zone: 'cuarto_frio', w: 4, d: 3, h: 3, color: '#e3f2fd', rate: 0, crew: [0, 0], model: 'coldRoom', icon: '❄️', warehouse: 'cuarto_frio', room: true, kw: ['cuarto frio', 'camara fria', 'refrigeracion', 'nevera'] },
  { id: 'laboratorio', name: 'Laboratorio de calidad / catación', zone: 'laboratorio', w: 4, d: 3.5, h: 3, color: '#e0f7fa', rate: 0, crew: [1, 2], model: 'lab', icon: '🔬', warehouse: 'laboratorio', room: true, kw: ['laboratorio', 'catacion', 'calidad', 'lab'] },
  { id: 'almacen_epp', name: 'Almacén de seguridad (EPP)', zone: 'almacenes', w: 2.2, d: 0.8, h: 2.1, color: '#fbc02d', rate: 0, crew: [0, 0], model: 'cabinet', icon: '🦺', warehouse: 'seguridad', kw: ['almacen de seguridad', 'epp', 'seguridad', 'elementos de proteccion', 'dotacion'] },
  { id: 'almacen_herramientas', name: 'Almacén de herramientas', zone: 'almacenes', w: 2.2, d: 0.8, h: 2.1, color: '#546e7a', rate: 0, crew: [0, 0], model: 'toolboard', icon: '🔧', warehouse: 'herramientas', kw: ['herramientas', 'almacen de herramientas', 'panel de herramientas', 'taller'] },
  { id: 'almacen_reactivos', name: 'Gabinete de reactivos', zone: 'almacenes', w: 1.6, d: 0.7, h: 2, color: '#7e57c2', rate: 0, crew: [0, 0], model: 'cabinet', icon: '🧪', warehouse: 'reactivos', kw: ['reactivos', 'quimicos', 'gabinete de reactivos', 'insumos quimicos'] },
  { id: 'almacen_mp', name: 'Bodega de materia prima', zone: 'almacen_mp', w: 5, d: 4, h: 3, color: '#bcaaa4', rate: 0, crew: [0, 1], model: 'storeRoom', icon: '🏚️', warehouse: 'materia_prima', room: true, kw: ['bodega de materia prima', 'bodega de pergamino', 'almacen de materia prima', 'bodega'] },
  { id: 'almacen_pt', name: 'Bodega de producto terminado', zone: 'almacen_pt', w: 5, d: 4, h: 3, color: '#ffe082', rate: 0, crew: [0, 1], model: 'storeRoom', icon: '🏬', warehouse: 'producto_terminado', room: true, kw: ['producto terminado', 'bodega de producto', 'almacen de producto terminado'] },
  { id: 'oficina', name: 'Oficina', zone: 'oficina', w: 4, d: 3, h: 2.8, color: '#f3e5f5', rate: 0, crew: [0, 0], model: 'office', icon: '🗂️', room: true, kw: ['oficina', 'administracion'] },
  { id: 'bano', name: 'Baño', zone: 'servicios', w: 2.5, d: 2, h: 2.6, color: '#e8f5e9', rate: 0, crew: [0, 0], model: 'bathroom', icon: '🚻', room: true, kw: ['bano', 'sanitario', 'inodoro', 'servicio sanitario'] },
  { id: 'vestier', name: 'Vestier / lockers', zone: 'servicios', w: 3, d: 2, h: 2.6, color: '#dcedc8', rate: 0, crew: [0, 0], model: 'lockers', icon: '🚪', room: true, kw: ['vestier', 'vestidor', 'lockers', 'casilleros'] },
  { id: 'fuente_agua', name: 'Fuente de agua (bebedero)', zone: 'servicios', w: 0.6, d: 0.6, h: 1.1, color: '#4fc3f7', rate: 0, crew: [0, 0], model: 'fountain', icon: '🚰', kw: ['fuente de agua', 'fuente', 'bebedero', 'dispensador de agua', 'agua potable'] },
  { id: 'lavamanos', name: 'Lavamanos / estación sanitaria', zone: 'servicios', w: 1.2, d: 0.6, h: 1, color: '#b3e5fc', rate: 0, crew: [0, 0], model: 'sink', icon: '🧼', kw: ['lavamanos', 'lavado de manos', 'estacion sanitaria', 'pediluvio'] },
  { id: 'extintor', name: 'Extintor', zone: 'seguridad', w: 0.4, d: 0.4, h: 1, color: '#e53935', rate: 0, crew: [0, 0], model: 'extinguisher', icon: '🧯', kw: ['extintor', 'extinguidor'] },
  { id: 'botiquin', name: 'Botiquín / estación de primeros auxilios', zone: 'seguridad', w: 0.8, d: 0.4, h: 1.6, color: '#ffffff', rate: 0, crew: [0, 0], model: 'firstAid', icon: '⛑️', kw: ['botiquin', 'primeros auxilios', 'camilla de emergencia'] },
  { id: 'ducha_emergencia', name: 'Ducha y lavaojos de emergencia', zone: 'seguridad', w: 1, d: 1, h: 2.3, color: '#ffeb3b', rate: 0, crew: [0, 0], model: 'shower', icon: '🚿', kw: ['ducha de emergencia', 'lavaojos', 'ducha'] },
  { id: 'compresor', name: 'Compresor / tablero eléctrico', zone: 'mantenimiento', w: 1.2, d: 0.8, h: 1.4, color: '#607d8b', rate: 0, crew: [0, 0], model: 'compressor', icon: '🔌', kw: ['compresor', 'tablero', 'generador', 'planta electrica'] },
  { id: 'montacargas', name: 'Montacargas', zone: 'transporte', w: 2.4, d: 1.2, h: 2.2, color: '#ffb300', rate: 0, crew: [0, 1], model: 'forklift', icon: '🚜', vehicle: true, kw: ['montacargas', 'montacarga', 'elevador de carga'] },
  { id: 'estibador', name: 'Estibador manual (gato)', zone: 'transporte', w: 1.5, d: 0.7, h: 1.2, color: '#f57c00', rate: 0, crew: [0, 0], model: 'palletJack', icon: '🛒', kw: ['estibador', 'gato hidraulico', 'carretilla', 'transpaleta'] },
  { id: 'caneca', name: 'Punto ecológico / canecas', zone: 'servicios', w: 1.5, d: 0.5, h: 1, color: '#43a047', rate: 0, crew: [0, 0], model: 'bins', icon: '♻️', kw: ['caneca', 'punto ecologico', 'reciclaje', 'residuos'] },
  { id: 'generico', name: 'Equipo genérico', zone: 'general', w: 2, d: 1.5, h: 1.8, color: '#90a4ae', rate: 300, crew: [1, 1], model: 'generic', icon: '🔳', kw: ['equipo', 'maquina'] }
];

export const typeById = Object.fromEntries(TYPES.map((t) => [t.id, t]));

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
    confidence: props.confidence ?? null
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
