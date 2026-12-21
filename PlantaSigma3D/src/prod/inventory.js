// Inventario virtual: almacenes (seguridad/EPP, herramientas, equipos de laboratorio,
// reactivos, cuarto frío, materia prima y producto terminado) con sus ítems.

import { norm, uid } from '../core/catalog.js';

export const WAREHOUSES = [
  { id: 'seguridad', name: 'Almacén de seguridad (EPP)', icon: '🦺', type: 'almacen_epp', color: '#fbc02d', shape: 'box' },
  { id: 'herramientas', name: 'Almacén de herramientas', icon: '🔧', type: 'almacen_herramientas', color: '#78909c', shape: 'tool' },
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

export function defaultInventory(projectId) {
  return {
    id: projectId,
    coldRoom: { setpointC: 15, humidity: 55, currentC: 15.4 },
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
        item('Escobas industriales', 6, 'und', 4),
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
        item('Solución buffer pH 4,01', 500, 'mL', 100, { conc: 'pH 4,01 a 25 °C', location: 'Nicho de la oficina' }),
        item('Solución buffer pH 7,01', 500, 'mL', 100, { conc: 'pH 7,01 a 25 °C', location: 'Nicho de la oficina' }),
        item('Solución buffer pH 10,01', 500, 'mL', 100, { conc: 'pH 10,01 a 25 °C', location: 'Nicho de la oficina' }),
        item('Solución de almacenamiento del electrodo (KCl)', 230, 'mL', 50, { conc: 'KCl 3,5 M', location: 'Nicho de la oficina' }),
        item('Solución de limpieza del electrodo', 230, 'mL', 50, { location: 'Nicho de la oficina' }),
        item('Agua destilada', 20, 'L', 5, { location: 'Oficina' }),
        item('Alcohol al 70 %', 10, 'L', 3, { conc: '70 % v/v' }),
        item('Hipoclorito de sodio', 20, 'L', 10, { conc: '5 %' }),
        item('Amonio cuaternario', 8, 'L', 6),
        item('Detergente industrial', 15, 'kg', 8)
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
  };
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

/** Completa un inventario guardado con lo que agregaron versiones nuevas (almacenes, campos). */
export function ensureInventory(inv) {
  inv.warehouses ||= {};
  for (const w of WAREHOUSES) inv.warehouses[w.id] ||= w.id === 'bodega' ? bodegaItems() : [];
  for (const items of Object.values(inv.warehouses)) for (const it of items) if (!it.kind) it.kind = inferKind(it.unit);
  inv.log ||= [];
  return inv;
}

/** Busca un ítem por nombre aproximado en todos los almacenes (o en uno). */
export function findItem(inv, text, warehouseId = null) {
  const t = norm(text);
  const words = t.split(' ').filter((w) => w.length > 2);
  let best = null;
  let bestScore = 0;
  for (const [wid, items] of Object.entries(inv.warehouses)) {
    if (warehouseId && wid !== warehouseId) continue;
    for (const it of items) {
      const n = norm(it.name);
      let score = 0;
      if (t.includes(n)) score += 10;
      for (const w of words) {
        const stem = w.replace(/(es|s)$/, '');
        if (stem.length > 2 && n.includes(stem)) score += stem.length;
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

export function lowStock(inv) {
  const out = [];
  for (const [wid, items] of Object.entries(inv.warehouses)) for (const it of items) if (it.qty <= it.min) out.push({ warehouseId: wid, item: it });
  return out;
}

export function adjustItem(inv, warehouseId, itemId, delta, note = '') {
  const it = inv.warehouses[warehouseId]?.find((i) => i.id === itemId);
  if (!it) return null;
  const before = it.qty;
  it.qty = Math.max(0, Math.round((it.qty + delta) * 1000) / 1000);
  inv.log.unshift({ ts: Date.now(), warehouseId, itemId, name: it.name, delta: it.qty - before, qty: it.qty, note });
  if (inv.log.length > 500) inv.log.length = 500;
  return it;
}

export function addNewItem(inv, warehouseId, name, qty, unit = 'und', min = 0, extra = {}) {
  const it = item(name, qty, unit, min, extra);
  (inv.warehouses[warehouseId] ||= []).push(it);
  inv.log.unshift({ ts: Date.now(), warehouseId, itemId: it.id, name, delta: qty, qty, note: 'nuevo ítem' });
  return it;
}

/** Actualiza los datos de un ítem (nombre, tipo, unidad, lote, vencimiento, concentración…). */
export function updateItem(inv, warehouseId, itemId, patch) {
  const it = inv.warehouses[warehouseId]?.find((i) => i.id === itemId);
  if (!it) return null;
  if (patch.qty != null && patch.qty !== it.qty) inv.log.unshift({ ts: Date.now(), warehouseId, itemId, name: patch.name || it.name, delta: patch.qty - it.qty, qty: patch.qty, note: 'edición' });
  Object.assign(it, patch);
  return it;
}

/** Ítems que vencen pronto (días) o ya vencidos. */
export function expiringSoon(inv, days = 30, now = Date.now()) {
  const out = [];
  for (const [wid, items] of Object.entries(inv.warehouses))
    for (const it of items) {
      if (!it.expires) continue;
      const t = new Date(it.expires).getTime();
      if (!Number.isFinite(t)) continue;
      const left = Math.floor((t - now) / 86400000);
      if (left <= days) out.push({ warehouseId: wid, item: it, daysLeft: left });
    }
  return out.sort((a, b) => a.daysLeft - b.daysLeft);
}

export function inventoryCSV(inv) {
  const rows = [['Almacén', 'Ítem', 'Tipo', 'Cantidad', 'Unidad', 'Mínimo', 'Lote', 'Vence', 'Concentración', 'Ubicación', 'Notas', 'Estado']];
  const kn = Object.fromEntries(KINDS.map((k) => [k.id, k.name]));
  for (const w of WAREHOUSES) for (const it of inv.warehouses[w.id] || []) rows.push([w.name, it.name, kn[it.kind || inferKind(it.unit)], it.qty, it.unit, it.min, it.lot || '', it.expires || '', it.conc || '', it.location || '', it.notes || '', it.qty <= it.min ? 'REPONER' : 'OK']);
  return rows.map((r) => r.map((c) => `"${String(c).replace(/"/g, '""')}"`).join(';')).join('\r\n');
}
