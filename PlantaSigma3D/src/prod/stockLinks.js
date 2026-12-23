// Conexiones del inventario con la producción: los sacos que llegan de una finca, las canastas de
// 20 kg que salen de la línea y entran al cuarto frío con su cintillo, los despachos, las canastas
// vacías que quedan libres y los reactivos que gasta cada medición de °Brix y pH.

import { norm } from '../core/catalog.js';
import { addNewItem, adjustItem, itemById, itemsIn, moveItem } from './inventory.js';

export const CRATE_KG = 20;
const SACKS = 'Sacos de cereza por procesar';
const r2 = (v) => Math.round(v * 100) / 100;

const findSacks = (inv) => (inv.warehouses.materia_prima || []).find((i) => /cereza por procesar/i.test(i.name));

/** Llegaron sacos de cereza (o se procesaron, con número negativo). */
export function cherrySacks(inv, sacos, note = '') {
  if (!sacos) return null;
  const it = findSacks(inv);
  if (it) return adjustItem(inv, 'materia_prima', it.id, r2(sacos), note, 'produccion');
  if (sacos < 0) return null;
  return addNewItem(inv, 'materia_prima', SACKS, r2(sacos), 'sacos', 0, { drawer: 'em_cafe', notes: 'Se suman al registrar la llegada y se restan al guardar las canastas del lote.' });
}

// ---------------------------------------------------------------- Canastas en el cuarto frío
export const crateLots = (inv) => itemsIn(inv, 'cf_canastas').filter((i) => i.unit === 'canastas');
const ts = (it) => it.since || it.countedAt || 0;

/** Lo que hay en el cuarto frío: canastas, kg y lotes (del más viejo al más nuevo). */
export function coldStock(inv, kgPer = CRATE_KG, now = Date.now()) {
  const lots = crateLots(inv)
    .map((it) => ({ item: it, finca: it.name, crates: it.qty, kg: it.qty * kgPer, tie: it.tie || '#fdd835', hours: ts(it) ? (now - ts(it)) / 3600000 : null }))
    .sort((a, b) => ts(a.item) - ts(b.item));
  const crates = r2(lots.reduce((a, l) => a + l.crates, 0));
  return { lots, crates, kg: crates * kgPer, oldest: lots[0] || null };
}

/** «Finca La Loma», «la loma» y «LA LOMA» son la misma finca. */
export const fincaKey = (s) => norm(s || '').replace(/^(la )?finca /, '').trim();

/** Entran canastas de una finca al cuarto frío (se suman si el lote ya está). */
export function cratesIn(inv, { finca, crates, tie = '#fdd835', batchId = null, since = Date.now(), note = '' }) {
  const name = (finca || '').trim() || 'Sin finca';
  const same = (i) => (batchId ? i.batchId === batchId : !i.batchId && fincaKey(i.name) === fincaKey(name));
  const it = (inv.warehouses.cuarto_frio || []).find((i) => i.drawer === 'cf_canastas' && i.unit === 'canastas' && i.qty > 0 && same(i)) || (batchId ? (inv.warehouses.cuarto_frio || []).find((i) => i.batchId === batchId) : null);
  if (it) {
    if (!(it.qty > 0)) it.since = since;
    return moveItem(inv, it.id, 'entrada', crates, { note }).item;
  }
  return addNewItem(inv, 'cuarto_frio', name, r2(crates), 'canastas', 0, { drawer: 'cf_canastas', tie, batchId, since, full: r2(crates), logNote: note || 'entraron al cuarto frío' });
}

/**
 * Guarda las canastas que salieron de un lote: entran al cuarto frío con su cintillo y los sacos
 * de ese lote dejan de estar por procesar. Si se corrige el número, solo se mueve la diferencia.
 */
export function storeBatch(inv, batch, crates) {
  const before = batch.stored || 0;
  const delta = r2((crates || 0) - before);
  if (!batch.stored && !batch.sacksOut && crates > 0) {
    if (batch.sacksIn) cherrySacks(inv, -batch.sacksIn, `procesado: ${batch.finca}`);
    batch.sacksOut = true;
  }
  if (!delta) return { delta: 0, item: null };
  let item = null;
  if (delta > 0) item = cratesIn(inv, { finca: batch.finca, crates: delta, tie: batch.color, batchId: batch.id, note: `lote ${batch.finca}` });
  else {
    const lot = (inv.warehouses.cuarto_frio || []).find((i) => i.batchId === batch.id);
    if (lot) item = moveItem(inv, lot.id, 'conteo', Math.max(0, lot.qty + delta), { note: 'corrección del lote' }).item;
  }
  batch.stored = r2(crates || 0);
  return { delta, item };
}

/** Salen canastas del cuarto frío: primero las más viejas (PEPS), o solo las de una finca. */
export function cratesOut(inv, crates, { finca = null, reason = 'despacho', note = '' } = {}) {
  let left = r2(crates);
  const taken = [];
  for (const l of coldStock(inv).lots) {
    if (left <= 0) break;
    if (finca && !fincaKey(l.finca).includes(fincaKey(finca))) continue;
    const n = Math.min(left, l.crates);
    const r = moveItem(inv, l.item.id, reason, n, { note });
    left = r2(left - n);
    taken.push({ finca: l.finca, crates: n, movId: r.mov.id });
  }
  return { taken, out: r2(crates - left), missing: left };
}

// ---------------------------------------------------------------- Reactivos de la medición
// Lo que se gasta por jornada de medición (editable en la app)
export const REAGENT_USE = [
  { key: 'ph4', label: 'Buffer pH 4,01', rx: /buffer.*4[.,]0/i, qty: 20, unit: 'mL' },
  { key: 'ph7', label: 'Buffer pH 7,01', rx: /buffer.*7[.,]0/i, qty: 20, unit: 'mL' },
  { key: 'kcl', label: 'Solución de almacenamiento (KCl)', rx: /almacenamiento.*electrodo|kcl/i, qty: 5, unit: 'mL' },
  { key: 'agua', label: 'Agua destilada', rx: /agua destilada/i, qty: 100, unit: 'mL' },
  { key: 'tubos', label: 'Tubos Falcon', rx: /falcon/i, qty: 2, unit: 'und' }
];
const VOL = { mL: 1, L: 1000, gal: 3785.4 };
const MASS = { mg: 0.001, g: 1, lb: 453.59237, kg: 1000 };

/** Convierte entre unidades del mismo tipo (mL↔L, g↔kg). null si no se puede. */
export function convertUnit(qty, from, to) {
  if (from === to) return qty;
  for (const T of [VOL, MASS]) if (T[from] && T[to]) return Math.round(((qty * T[from]) / T[to]) * 1e6) / 1e6;
  return null;
}

/** Reactivos de la oficina que toca una medición de °Brix y pH, con lo que queda de cada uno. */
export function reagentsFor(inv, use = {}) {
  const pool = [...(inv.warehouses.reactivos || []), ...(inv.warehouses.laboratorio || [])];
  return REAGENT_USE.map((r) => {
    const item = pool.find((i) => r.rx.test(i.name));
    return item ? { ...r, qty: use[r.key] ?? r.qty, item } : null;
  }).filter(Boolean);
}

/** Descuenta los reactivos usados. list = [{ itemId, qty, unit }] */
export function useReagents(inv, list, note = '') {
  const out = [];
  for (const u of list) {
    const hit = itemById(inv, u.itemId);
    if (!hit || !(u.qty > 0)) continue;
    const q = convertUnit(u.qty, u.unit, hit.item.unit);
    if (q == null) continue;
    out.push(moveItem(inv, u.itemId, 'uso', q, { note }));
  }
  return out;
}
