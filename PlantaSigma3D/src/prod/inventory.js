// Inventario virtual: almacenes (seguridad/EPP, herramientas, limpieza, equipos de laboratorio,
// reactivos, cuarto frío, materia prima y producto terminado) con sus ítems y sus movimientos.
// Cada ítem vive en una gaveta o estante de un lugar de la planta (ver places.js) y todo cambio
// queda anotado con su motivo: se compró, se usó, se dañó, se botó, se contó…

import { norm, uid } from '../core/catalog.js';
import { DRAWERS, drawerById, guessDrawer, placeById } from './places.js';

export const WAREHOUSES = [
  { id: 'seguridad', name: 'Almacén de seguridad (EPP)', icon: '🦺', type: 'almacen_epp', color: '#fbc02d', shape: 'box' },
  { id: 'herramientas', name: 'Almacén de herramientas', icon: '🔧', type: 'almacen_herramientas', color: '#78909c', shape: 'tool' },
  { id: 'limpieza', name: 'Productos de limpieza', icon: '🧴', type: 'estacion_limpieza', color: '#26a69a', shape: 'bottle' },
  { id: 'laboratorio', name: 'Equipos de laboratorio', icon: '🔬', type: 'laboratorio', color: '#00acc1', shape: 'device' },
  { id: 'reactivos', name: 'Reactivos e insumos químicos', icon: '🧪', type: 'almacen_reactivos', color: '#7e57c2', shape: 'bottle' },
  { id: 'cuarto_frio', name: 'Cuarto frío', icon: '❄️', type: 'cuarto_frio', color: '#4fc3f7', shape: 'box', cold: true },
  { id: 'materia_prima', name: 'Materia prima (sacos)', icon: '🎒', type: 'almacen_mp', color: '#a1887f', shape: 'sack' },
  { id: 'producto_terminado', name: 'Producto terminado (cajas 20 kg)', icon: '📦', type: 'almacen_pt', color: '#ffca28', shape: 'box' },
  { id: 'muestras', name: 'Muestras (cereza, jugo, café)', icon: '🧫', type: 'meson_lab', color: '#ab47bc', shape: 'bottle' },
  { id: 'bodega', name: 'Bodega (repuestos, lavado y canastas)', icon: '🏚️', type: 'estanteria_alambre', color: '#607d8b', shape: 'box' }
];
export const warehouseById = Object.fromEntries(WAREHOUSES.map((w) => [w.id, w]));

// Tipo de cada ítem y sus unidades: sólidos (masa), líquidos (volumen) y unidades contables
export const KINDS = [
  { id: 'solido', name: 'Sólido', units: ['g', 'kg', 'mg', 'lb'] },
  { id: 'liquido', name: 'Líquido', units: ['mL', 'L', 'gal'] },
  { id: 'unidad', name: 'Unidades', units: ['und', 'frascos', 'cajas', 'pares', 'sobres', 'paquetes', 'juegos', 'rollos', 'sacos', 'canastas'] }
];
export function inferKind(unit) {
  const u = String(unit || '').toLowerCase();
  if (['g', 'kg', 'mg', 'lb', 'gr', 'gramos', 'kilos'].includes(u)) return 'solido';
  if (['ml', 'l', 'gal', 'litros', 'cc'].includes(u)) return 'liquido';
  return 'unidad';
}

const item = (name, qty, unit, min, extra = {}) => ({ id: uid('i'), name, qty, unit, min, kind: extra.kind || inferKind(unit), lot: '', expires: '', conc: '', location: '', notes: '', ...extra });

// Versión del formato: 2 = gavetas, motivos y categoría de limpieza
export const INVENTORY_VERSION = 2;

export function defaultInventory(projectId) {
  return placeAll({
    id: projectId,
    v: INVENTORY_VERSION,
    coldRoom: { setpointC: 6, maxC: 8, humidity: 85, readings: [] },
    warehouses: {
      seguridad: [
        item('Cascos de seguridad', 12, 'und', 6),
        item('Guantes de nitrilo', 80, 'pares', 40),
        item('Gafas de seguridad', 15, 'und', 8),
        item('Tapabocas', 6, 'cajas', 4),
        item('Botas punta de acero', 8, 'pares', 6),
        item('Protectores auditivos', 20, 'und', 10),
        item('Chalecos reflectivos', 10, 'und', 6),
        item('Cofias / gorros', 3, 'paquetes', 4),
        item('Delantales impermeables', 6, 'und', 6),
        item('Arnés de seguridad', 2, 'und', 2)
      ],
      herramientas: [
        item('Juego de llaves combinadas', 2, 'juegos', 1),
        item('Juego de destornilladores', 3, 'juegos', 1),
        item('Taladro', 1, 'und', 1),
        item('Martillo', 3, 'und', 2),
        item('Palas', 6, 'und', 4),
        item('Rastrillos de secado', 8, 'und', 6),
        item('Carretillas', 3, 'und', 2),
        item('Multímetro', 1, 'und', 1),
        item('Engrasadora', 2, 'und', 1)
      ],
      laboratorio: [
        item('Medidor de humedad de grano', 2, 'und', 1),
        item('Balanza de precisión', 1, 'und', 1),
        item('Tostador de muestras', 1, 'und', 1),
        item('Molino de catación', 1, 'und', 1),
        item('Tazas de catación', 24, 'und', 18),
        item('Cucharas de catación', 12, 'und', 8),
        item('Termómetro digital', 3, 'und', 2),
        item('pHmetro', 1, 'und', 1),
        item('Refractómetro (°Brix)', 1, 'und', 1),
        item('Prensa manual para muestras', 1, 'und', 1),
        item('Balanza de 0,1 g (muestras)', 1, 'und', 1),
        item('Tubos Falcon 50 mL', 50, 'und', 20),
        item('Vasos de precipitado 50 mL', 6, 'und', 4),
        item('Zaranda de muestras', 1, 'und', 1)
      ],
      reactivos: [
        item('Solución buffer pH 4,01', 500, 'mL', 100, { conc: 'pH 4,01 a 25 °C', location: 'Nicho de la oficina', pack: { name: 'frasco', size: 500 } }),
        item('Solución buffer pH 7,01', 500, 'mL', 100, { conc: 'pH 7,01 a 25 °C', location: 'Nicho de la oficina', pack: { name: 'frasco', size: 500 } }),
        item('Solución buffer pH 10,01', 500, 'mL', 100, { conc: 'pH 10,01 a 25 °C', location: 'Nicho de la oficina', pack: { name: 'frasco', size: 500 } }),
        item('Solución de almacenamiento del electrodo (KCl)', 230, 'mL', 50, { conc: 'KCl 3,5 M', location: 'Nicho de la oficina', pack: { name: 'frasco', size: 230 } }),
        item('Solución de limpieza del electrodo', 230, 'mL', 50, { location: 'Nicho de la oficina', pack: { name: 'frasco', size: 230 } }),
        item('Agua destilada', 20, 'L', 5, { location: 'Oficina' }),
        item('Alcohol al 70 %', 10, 'L', 3, { conc: '70 % v/v' })
      ],
      limpieza: [
        item('Hipoclorito de sodio', 20, 'L', 10, { conc: '5 %' }),
        item('Amonio cuaternario', 8, 'L', 6),
        item('Detergente industrial', 15, 'kg', 8),
        item('Escobas industriales', 6, 'und', 4)
      ],
      cuarto_frio: [
        item('Muestras de café verde', 30, 'kg', 10),
        item('Microlotes Geisha (cajas 20 kg)', 10, 'cajas', 4),
        item('Café tostado empacado', 50, 'kg', 20),
        item('Levaduras para fermentación controlada', 12, 'sobres', 6)
      ],
      materia_prima: [
        item('Sacos de café pergamino seco', 40, 'sacos', 20),
        item('Sacos de fique vacíos', 100, 'und', 50),
        item('Bolsas herméticas (GrainPro)', 50, 'und', 30)
      ],
      producto_terminado: [
        item('Cajas café verde Geisha 20 kg', 25, 'cajas', 10),
        item('Cajas café tostado', 10, 'cajas', 5),
        item('Cajas vacías de cartón', 120, 'und', 60)
      ],
      muestras: [],
      bodega: bodegaItems()
    },
    log: []
  });
}

/** Asigna gaveta a cada ítem que no la tiene y lo deja en el almacén de esa gaveta. */
function placeAll(inv) {
  const moves = [];
  for (const [wid, items] of Object.entries(inv.warehouses))
    for (const it of items) {
      if (!drawerById[it.drawer]) it.drawer = guessDrawer(it.name, wid);
      const to = drawerById[it.drawer].wid;
      if (to !== wid) moves.push([wid, to, it]);
    }
  for (const [from, to, it] of moves) {
    inv.warehouses[from] = inv.warehouses[from].filter((x) => x !== it);
    (inv.warehouses[to] ||= []).push(it);
  }
  return inv;
}

/** Lo que se ve guardado en la bodega de atrás (cantidades estimadas de las fotos: ajústelas). */
function bodegaItems() {
  const loc = (location) => ({ location });
  return [
    item('Canastas cosecheras vacías (limpias)', 120, 'canastas', 60, { ...loc('Rincón junto a la puerta de la sala'), notes: 'Reponen el supermercado de quien llena.' }),
    item('Bidones plásticos grises', 10, 'und', 0, loc('Junto a las canastas')),
    item('Barriles plásticos de 200 L', 2, 'und', 0, loc('Junto al calentador')),
    item('Mangueras de grado alimenticio (rollos)', 3, 'rollos', 1, loc('Estantería de alambre')),
    item('Accesorios inox (válvulas, codos, abrazaderas clamp)', 20, 'und', 5, loc('Estantería de alambre')),
    item('Membranas / cartuchos de ósmosis (SURO)', 2, 'und', 1, loc('Estantería de alambre')),
    item('Cartuchos de sedimento', 4, 'und', 2, loc('Estantería de alambre')),
    item('Hidrolavadora INGCO', 1, 'und', 1, loc('Junto a la estantería')),
    item('Escaleras (fibra de vidrio y aluminio)', 2, 'und', 1, loc('Pared este')),
    item('Pintura y selladores', 6, 'gal', 0, { ...loc('Repisa de químicos'), notes: 'Guardar aparte de lo que toca la cereza.' }),
    item('Tanque inox (guardado)', 1, 'und', 0, loc('Tras la cortina de PVC')),
    item('Chillers (guardados)', 2, 'und', 0, loc('Tras la cortina de PVC'))
  ];
}

/**
 * Completa un inventario guardado con lo que agregaron versiones nuevas (almacenes, gavetas,
 * campos) sin tocar las cantidades que ya tenía.
 */
export function ensureInventory(inv) {
  inv.warehouses ||= {};
  for (const w of WAREHOUSES) inv.warehouses[w.id] ||= w.id === 'bodega' ? bodegaItems() : [];
  inv.log ||= [];
  const all = Object.values(inv.warehouses).flat();
  for (const it of all) if (!it.kind) it.kind = inferKind(it.unit);
  inv.coldRoom ||= {};
  if ((inv.v || 1) < 2) {
    // lo que usted ya ajustó o editó cuenta como revisado; lo demás sigue siendo una estimación
    for (const l of [...inv.log].reverse()) {
      const it = all.find((x) => x.id === l.itemId);
      if (it && /edici|manual|comando|nuevo/.test(l.note || '')) it.countedAt = l.ts;
      l.reason ||= legacyReason(l);
      l.id ||= uid('m');
    }
    for (const it of all) if (!it.pack && /buffer|electrodo/i.test(it.name) && it.unit === 'mL') it.pack = { name: 'frasco', size: /buffer/i.test(it.name) ? 500 : 230 };
    // la cámara se controla a ≤ 8 °C (PCC-2); 15 °C era un valor de fábrica de versiones anteriores
    if (inv.coldRoom.setpointC == null || inv.coldRoom.setpointC === 15) Object.assign(inv.coldRoom, { setpointC: 6, humidity: 85 });
    delete inv.coldRoom.currentC;
    inv.v = INVENTORY_VERSION;
  }
  inv.coldRoom.maxC ??= 8;
  inv.coldRoom.readings ||= [];
  return placeAll(inv);
}
const legacyReason = (l) => (/nuevo/.test(l.note || '') ? 'nuevo' : /edici/.test(l.note || '') ? 'conteo' : /producci/.test(l.note || '') ? 'produccion' : l.delta >= 0 ? 'compra' : 'uso');

/** Busca un ítem por nombre aproximado en todos los almacenes (o en uno). */
export function findItem(inv, text, warehouseId = null) {
  const t = norm(text);
  const words = t.split(' ').filter((w) => w.length > 2);
  // «buffer 7», «pH 4»: el número distingue una solución de otra
  const ph = t.match(/\b(?:ph|buffers?|bufers?)\s+(?:de\s+)?(?:ph\s+)?(\d+)/);
  let best = null;
  let bestScore = 0;
  for (const [wid, items] of Object.entries(inv.warehouses)) {
    if (warehouseId && wid !== warehouseId) continue;
    for (const it of items) {
      const n = norm(it.name);
      const nw = new Set(n.split(' '));
      let score = 0;
      if (t.includes(n)) score += 10;
      if (ph && /buffer/.test(n)) score += new RegExp(`ph ${ph[1]}\\b`).test(n) ? 8 : -4;
      for (const w of words) {
        const stem = w.replace(/(es|s)$/, '');
        if (stem.length > 2 && n.includes(stem)) score += stem.length + (nw.has(w) ? 1 : 0);
      }
      if (score > bestScore) {
        bestScore = score;
        best = { warehouseId: wid, item: it };
      }
    }
  }
  return bestScore >= 4 ? best : null;
}

export function findWarehouseInText(text) {
  const t = norm(text);
  const map = [
    ['limpieza', ['productos de limpieza', 'producto de limpieza', 'productos de aseo', 'almacen de limpieza']],
    ['seguridad', ['seguridad', 'epp', 'proteccion', 'dotacion']],
    ['herramientas', ['herramienta', 'taller']],
    ['laboratorio', ['laboratorio', 'lab ', 'equipos de laboratorio']],
    ['reactivos', ['reactivo', 'quimico', 'insumo']],
    ['cuarto_frio', ['cuarto frio', 'frio', 'camara fria']],
    ['materia_prima', ['materia prima', 'pergamino', 'bodega de materia']],
    ['producto_terminado', ['producto terminado', 'terminado']],
    ['muestras', ['muestra', 'muestras']],
    ['bodega', ['bodega', 'repuesto', 'repuestos']]
  ];
  for (const [id, words] of map) if (words.some((w) => t.includes(w))) return id;
  return null;
}

// ---------------------------------------------------------------- Estado y nivel
/** Lote de canastas o muestra: cuando se termina no hay que reponerlo. */
export const isLot = (it) => !!(it.batchId || it.tie || it.drawer === 'of_muestras' || /cereza por procesar/i.test(it.name));

/** 'no' (no hay) · 'bajo' (por acabarse) · 'ok' */
export function stockState(it) {
  if (!(it.qty > 0)) return 'no';
  // un equipo no «se acaba»: con tener el mínimo está bien; lo que se gasta avisa al llegar al mínimo
  return it.min > 0 && (isDurable(it) ? it.qty < it.min : it.qty <= it.min) ? 'bajo' : 'ok';
}
export const STATE_LABEL = { no: 'No hay', bajo: 'Por acabarse', ok: 'Hay' };

/** Nivel para la barra: cuánto queda respecto a lo que había tras la última compra. */
export function levelOf(it) {
  const full = Math.max(it.full || 0, it.qty, (it.min || 0) * 2, it.pack?.size || 0, 1e-9);
  return { full, pct: Math.max(0, Math.min(1, it.qty / full)), minPct: Math.max(0, Math.min(1, (it.min || 0) / full)) };
}

/** El inventario sin lotes ni muestras (para que el nombre de una finca no se confunda con un producto). */
export const withoutLots = (inv) => ({ ...inv, warehouses: Object.fromEntries(Object.entries(inv.warehouses || {}).map(([k, v]) => [k, v.filter((i) => !isLot(i))])) });

/** Lo que hay que reponer: por debajo del mínimo o agotado (sin contar lotes y muestras terminados). */
export function lowStock(inv) {
  const out = [];
  for (const [wid, items] of Object.entries(inv.warehouses)) for (const it of items) if (!isLot(it) && stockState(it) !== 'ok') out.push({ warehouseId: wid, item: it });
  return out;
}

export function itemById(inv, id) {
  for (const [warehouseId, items] of Object.entries(inv.warehouses)) {
    const item = items.find((i) => i.id === id);
    if (item) return { warehouseId, item };
  }
  return null;
}

/** Ítems de una gaveta. Los lotes de canastas despachados (0) no se muestran. */
export function itemsIn(inv, drawerId) {
  const d = drawerById[drawerId];
  if (!d) return [];
  return (inv.warehouses[d.wid] || []).filter((i) => i.drawer === drawerId && !(isLot(i) && !(i.qty > 0)));
}
export const itemsInPlace = (inv, placeId) => (placeById[placeId]?.drawers || []).flatMap((d) => itemsIn(inv, d.id));

/** Resumen de una lista de ítems para los rótulos: cuántos hay y qué necesita atención. */
export function summarize(items, now = Date.now()) {
  const s = { n: items.length, no: 0, bajo: 0, vence: 0, danados: 0, sinContar: 0 };
  for (const it of items) {
    if (!isLot(it)) {
      const st = stockState(it);
      if (st !== 'ok') s[st] += 1;
    }
    const left = daysToExpire(it, now);
    if (left != null && left <= 30) s.vence += 1;
    if (it.damaged > 0) s.danados += 1;
    if (!it.countedAt && !isLot(it)) s.sinContar += 1;
  }
  s.alerts = s.no + s.bajo + s.vence + s.danados;
  return s;
}

// ---------------------------------------------------------------- Movimientos con motivo
export const REASONS = {
  compra: { label: 'Se compró / llegó', short: 'Llegó', icon: '🛒', sign: 1, color: '#43a047' },
  uso: { label: 'Se usó', short: 'Usé', icon: '✋', sign: -1, color: '#29b6f6' },
  dano: { label: 'Se dañó', short: 'Se dañó', icon: '🔨', sign: -1, color: '#ff8f00' },
  descarte: { label: 'Se botó o venció', short: 'Se botó', icon: '🗑️', sign: -1, color: '#e53935' },
  conteo: { label: 'Conteo real', short: 'Conté', icon: '🔢', sign: 0, color: '#ab47bc' },
  reparado: { label: 'Se reparó', short: 'Se reparó', icon: '🩹', sign: 1, color: '#26a69a' },
  entrada: { label: 'Entraron al cuarto frío', short: 'Entraron', icon: '📥', sign: 1, color: '#43a047' },
  despacho: { label: 'Salieron (despacho)', short: 'Salieron', icon: '🚚', sign: -1, color: '#29b6f6' },
  produccion: { label: 'Movimiento de producción', short: 'Producción', icon: '☕', sign: 1, color: '#8d6e63' },
  nuevo: { label: 'Se agregó a la lista', short: 'Nuevo', icon: '✨', sign: 1, color: '#43a047' },
  traslado: { label: 'Cambió de lugar', short: 'Traslado', icon: '↔️', sign: 0, color: '#78909c' }
};

const r3 = (v) => Math.round(v * 1000) / 1000;
function logMove(inv, warehouseId, it, reason, delta, note = '', extra = {}) {
  const mov = { id: uid('m'), ts: Date.now(), warehouseId, itemId: it.id, name: it.name, unit: it.unit, reason, delta: r3(delta), qty: it.qty, note, ...extra };
  inv.log.unshift(mov);
  if (inv.log.length > 1500) inv.log.length = 1500;
  return mov;
}

/** ¿Se repara en vez de reponerse? (herramientas, equipos de medición, equipos guardados) */
const MACHINE = /tostador|molino|prensa|balanza|bascula|zaranda|arnes|botiquin|extintor/;
export const isDurable = (it) => inferKind(it.unit) === 'unidad' && (!!drawerById[it.drawer]?.durable || MACHINE.test(norm(it.name)));

/**
 * Anota un movimiento con su motivo. amount siempre es positivo, salvo en «conteo», donde es la
 * cantidad que hay de verdad. from: 'danados' descarta de los que ya estaban dañados.
 * Devuelve { item, warehouseId, mov, delta, missing } (missing = lo que se pidió sacar y no había).
 */
export function moveItem(inv, itemId, reason, amount, { note = '', from = null } = {}) {
  const hit = itemById(inv, itemId);
  const R = REASONS[reason];
  if (!hit || !R) return null;
  const { item: it, warehouseId } = hit;
  const n = Math.abs(Number(amount));
  if (!Number.isFinite(n)) return null;
  const before = { qty: it.qty, damaged: it.damaged || 0, full: it.full, countedAt: it.countedAt };
  let missing = 0;
  if (reason === 'conteo') {
    it.qty = r3(n);
    it.countedAt = Date.now();
  } else if (reason === 'reparado') {
    const k = Math.min(n, it.damaged || 0);
    it.damaged = r3((it.damaged || 0) - k);
    it.qty = r3(it.qty + k);
  } else if (reason === 'descarte' && from === 'danados') {
    it.damaged = r3(Math.max(0, (it.damaged || 0) - n));
  } else if (R.sign > 0) it.qty = r3(it.qty + n);
  else {
    const k = Math.min(n, it.qty);
    missing = r3(n - k);
    it.qty = r3(it.qty - k);
    if (reason === 'dano' && isDurable(it)) it.damaged = r3((it.damaged || 0) + k);
  }
  // la barra de nivel se mide contra lo que había después de la última compra o conteo
  if (it.qty > before.qty) it.full = Math.max(it.qty, reason === 'conteo' ? it.full || 0 : 0);
  const dmg = r3((it.damaged || 0) - before.damaged);
  const mov = logMove(inv, warehouseId, it, reason, it.qty - before.qty, note, { before: { full: before.full, countedAt: before.countedAt }, ...(dmg ? { dmg } : {}) });
  return { item: it, warehouseId, mov, delta: mov.delta, missing };
}

/** Deshace un movimiento: devuelve la cantidad (o la gaveta) que cambió. */
export function undoMove(inv, movId) {
  const m = inv.log.find((l) => l.id === movId);
  if (!m || m.undone) return null;
  const hit = itemById(inv, m.itemId);
  if (m.reason === 'nuevo') {
    if (hit) inv.warehouses[hit.warehouseId] = inv.warehouses[hit.warehouseId].filter((x) => x.id !== m.itemId);
  } else if (m.removed) {
    if (!hit) (inv.warehouses[m.warehouseId] ||= []).push(m.removed);
  } else if (!hit) return null;
  else if (m.reason === 'traslado') relocate(inv, hit, m.fromDrawer);
  else {
    const it = hit.item;
    it.qty = r3(Math.max(0, it.qty - m.delta));
    if (m.before) {
      it.damaged = r3(Math.max(0, (it.damaged || 0) - (m.dmg || 0)));
      // el nivel y la fecha de conteo solo se restauran si nada cambió después
      if (inv.log.find((l) => l.itemId === m.itemId && !l.undone) === m) Object.assign(it, { full: m.before.full, countedAt: m.before.countedAt });
    }
  }
  m.undone = true;
  return m;
}

function relocate(inv, hit, drawerId) {
  const d = drawerById[drawerId];
  if (!d) return null;
  hit.item.drawer = drawerId;
  if (d.wid !== hit.warehouseId) {
    inv.warehouses[hit.warehouseId] = inv.warehouses[hit.warehouseId].filter((x) => x.id !== hit.item.id);
    (inv.warehouses[d.wid] ||= []).push(hit.item);
  }
  return d;
}

/** Cambia un ítem de gaveta o de lugar. */
export function moveToDrawer(inv, itemId, drawerId) {
  const hit = itemById(inv, itemId);
  if (!hit || !drawerById[drawerId] || hit.item.drawer === drawerId) return null;
  const fromDrawer = hit.item.drawer;
  const d = relocate(inv, hit, drawerId);
  return { item: hit.item, mov: logMove(inv, d.wid, hit.item, 'traslado', 0, `${drawerById[fromDrawer]?.name || ''} → ${d.name}`, { fromDrawer, toDrawer: drawerId }) };
}

/** Saca un ítem de la lista (se puede deshacer desde los movimientos). */
export function removeItem(inv, itemId) {
  const hit = itemById(inv, itemId);
  if (!hit) return null;
  inv.warehouses[hit.warehouseId] = inv.warehouses[hit.warehouseId].filter((x) => x.id !== itemId);
  return logMove(inv, hit.warehouseId, { ...hit.item, qty: 0 }, 'descarte', -hit.item.qty, 'se quitó de la lista', { removed: hit.item });
}

/** Suma o resta directa (compatibilidad y movimientos automáticos de producción). */
export function adjustItem(inv, warehouseId, itemId, delta, note = '', reason = null) {
  const hit = itemById(inv, itemId);
  if (!hit) return null;
  const why = reason || (/producci/.test(note) ? 'produccion' : delta >= 0 ? 'compra' : 'uso');
  if (why === 'produccion' && delta < 0) {
    const it = hit.item;
    const before = it.qty;
    it.qty = r3(Math.max(0, it.qty + delta));
    logMove(inv, hit.warehouseId, it, why, it.qty - before, note, { before: { full: it.full, countedAt: it.countedAt } });
    return it;
  }
  return moveItem(inv, itemId, why, Math.abs(delta), { note }).item;
}

export function addNewItem(inv, warehouseId, name, qty, unit = 'und', min = 0, extra = {}) {
  const drawer = drawerById[extra.drawer] ? extra.drawer : guessDrawer(name, warehouseId);
  const it = item(name, qty, unit, min, { countedAt: Date.now(), ...extra, drawer });
  const wid = drawerById[drawer].wid;
  (inv.warehouses[wid] ||= []).push(it);
  logMove(inv, wid, it, 'nuevo', qty, extra.logNote || '');
  delete it.logNote;
  return it;
}

/** Actualiza los datos de un ítem (nombre, tipo, unidad, lote, vencimiento, concentración…). */
export function updateItem(inv, warehouseId, itemId, patch) {
  const hit = itemById(inv, itemId);
  if (!hit) return null;
  const it = hit.item;
  const { qty, drawer, ...rest } = patch;
  Object.assign(it, rest);
  if (qty != null && qty !== it.qty) moveItem(inv, itemId, 'conteo', qty, { note: 'edición' });
  if (drawer && drawer !== it.drawer) moveToDrawer(inv, itemId, drawer);
  return it;
}

// ---------------------------------------------------------------- Consumo, compras y resumen
/** Días que alcanza al ritmo de uso de los últimos 60 días (null si no hay datos suficientes). */
export function daysLeft(inv, it, now = Date.now()) {
  const uses = inv.log.filter((l) => l.itemId === it.id && l.reason === 'uso' && !l.undone && now - l.ts < 60 * 86400000);
  if (uses.length < 2 || !(it.qty > 0)) return null;
  const span = (now - Math.min(...uses.map((l) => l.ts))) / 86400000;
  if (span < 3) return null;
  const perDay = uses.reduce((a, l) => a - l.delta, 0) / span;
  return perDay > 0 ? Math.floor(it.qty / perDay) : null;
}

/** Lista de compras: lo que falta y cuánto pedir para volver a un nivel cómodo. */
export function shoppingList(inv) {
  return lowStock(inv).map(({ warehouseId, item: it }) => {
    const target = Math.max((it.min || 0) * 2, Math.min(it.full || 0, (it.min || 0) * 4), it.pack?.size || 0, 1);
    const need = Math.max(0, target - it.qty);
    const packs = it.pack?.size ? Math.max(1, Math.ceil(need / it.pack.size - 1e-9)) : null;
    const buy = packs ? packs * it.pack.size : it.kind === 'unidad' ? Math.ceil(need) : r3(need);
    return { warehouseId, item: it, buy: Math.max(buy, it.kind === 'unidad' ? 1 : 0), packs };
  });
}

/** Cuántos movimientos hubo por motivo en los últimos días (para ver pérdidas). */
export function movementSummary(inv, days = 30, now = Date.now()) {
  const out = {};
  for (const l of inv.log) if (!l.undone && now - l.ts < days * 86400000) out[l.reason] = (out[l.reason] || 0) + 1;
  return out;
}

export function daysToExpire(it, now = Date.now()) {
  if (!it.expires) return null;
  const t = new Date(it.expires).getTime();
  return Number.isFinite(t) ? Math.floor((t - now) / 86400000) : null;
}

/** Ítems que vencen pronto (días) o ya vencidos. */
export function expiringSoon(inv, days = 30, now = Date.now()) {
  const out = [];
  for (const [wid, items] of Object.entries(inv.warehouses))
    for (const it of items) {
      const left = daysToExpire(it, now);
      if (left != null && left <= days && it.qty > 0) out.push({ warehouseId: wid, item: it, daysLeft: left });
    }
  return out.sort((a, b) => a.daysLeft - b.daysLeft);
}

export function inventoryCSV(inv) {
  const rows = [['Lugar', 'Gaveta o estante', 'Ítem', 'Tipo', 'Cantidad', 'Unidad', 'Dañados', 'Mínimo', 'Lote', 'Vence', 'Concentración', 'Ubicación', 'Notas', 'Estado', 'Último conteo']];
  const kn = Object.fromEntries(KINDS.map((k) => [k.id, k.name]));
  for (const d of DRAWERS)
    for (const it of itemsIn(inv, d.id))
      rows.push([placeById[d.place].name, d.name, it.name, kn[it.kind || inferKind(it.unit)], it.qty, it.unit, it.damaged || '', it.min, it.lot || '', it.expires || '', it.conc || '', it.location || '', it.notes || '', isLot(it) ? 'LOTE' : { no: 'NO HAY', bajo: 'REPONER', ok: 'OK' }[stockState(it)], it.countedAt ? new Date(it.countedAt).toLocaleDateString('es-CO') : 'sin contar']);
  return csv(rows);
}

export function movementsCSV(inv) {
  const rows = [['Fecha', 'Ítem', 'Motivo', 'Cambio', 'Unidad', 'Quedaron', 'Nota']];
  for (const l of inv.log) if (!l.undone) rows.push([new Date(l.ts).toLocaleString('es-CO'), l.name, REASONS[l.reason]?.label || l.reason || '', l.delta, l.unit || '', l.qty, l.note || '']);
  return csv(rows);
}
const csv = (rows) => rows.map((r) => r.map((c) => `"${String(c).replace(/"/g, '""')}"`).join(';')).join('\r\n');
