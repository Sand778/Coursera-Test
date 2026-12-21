// Latas solicitadas (lo que se espera recibir de cada finca): cuántas canastas de 20 kg se
// usarían, cuántas preparar, la jornada de línea de cada día y la comparación esperado contra
// recibido. Cada pedido, al llegar, se convierte en un lote (ver batches.js).

import { convert, DEFAULT_UNITS, wordsToNumbers, parseNumber } from './production.js';
import { expectedCrates } from './batches.js';
import { norm } from '../core/catalog.js';
import { crateCount } from '../sigma/crates.js';

export const VARIETIES = ['Geisha', 'Caturra', 'Catuaí', 'Typica', 'Bourbon', 'Pacamara', 'Catimor', 'SL28', 'Mundo Novo', 'Castillo'];

export const CINTILLO_COLORS = ['#fdd835', '#e53935', '#1e88e5', '#43a047', '#8e24aa', '#fb8c00', '#ffffff', '#212121'];

const pad = (n) => String(n).padStart(2, '0');

/** Fecha local en formato AAAA-MM-DD. */
export function dayKey(d = new Date()) {
  const x = d instanceof Date ? d : new Date(d);
  return `${x.getFullYear()}-${pad(x.getMonth() + 1)}-${pad(x.getDate())}`;
}

/** AAAA-MM-DD → Date local a medianoche. */
export function fromKey(key) {
  const [y, m, d] = String(key).split('-').map(Number);
  return new Date(y, m - 1, d);
}

export function addDays(key, n) {
  const d = fromKey(key);
  d.setDate(d.getDate() + n);
  return dayKey(d);
}

/** Lunes y domingo de la semana de una fecha. */
export function weekRange(key) {
  const d = fromKey(key);
  const dow = (d.getDay() + 6) % 7; // lunes = 0
  const mon = addDays(key, -dow);
  return { from: mon, to: addDays(mon, 6) };
}

const DOW = ['dom', 'lun', 'mar', 'mié', 'jue', 'vie', 'sáb'];
const MON = ['ene', 'feb', 'mar', 'abr', 'may', 'jun', 'jul', 'ago', 'sep', 'oct', 'nov', 'dic'];

/** «mié 23 dic» */
export function shortDay(key) {
  const d = fromKey(key);
  return `${DOW[d.getDay()]} ${d.getDate()} ${MON[d.getMonth()]}`;
}

/** «15:30» → «3:30 p. m.» */
export function niceTime(t) {
  if (!t) return '';
  const [H, M] = String(t).split(':').map(Number);
  if (!Number.isFinite(H)) return String(t);
  const h12 = H % 12 || 12;
  return `${h12}:${pad(M || 0)} ${H < 12 ? 'a. m.' : 'p. m.'}`;
}

/** Canastas de 20 kg que saldrían de unas latas, y cuántas preparar (cada finca llena las suyas). */
export function cratesFor(latas, u = DEFAULT_UNITS) {
  const e = expectedCrates(latas, u);
  // una «parcial» de 19,5 kg o más es, en la práctica, una canasta llena
  if (e.partialKg >= e.per - 0.5) {
    e.full += 1;
    e.partialKg = 0;
  }
  return { ...e, prep: latas > 0 ? Math.ceil(e.max - 1e-9) : 0 };
}

/** Color de cintillo para una finca: el que ya usó antes, o uno libre ese día. */
export function suggestColor(finca, date, orders = [], batches = []) {
  const k = norm(finca);
  if (k) {
    const prev = [...orders].reverse().find((o) => norm(o.finca) === k && o.color) || [...batches].reverse().find((b) => norm(b.finca) === k && b.color);
    if (prev) return prev.color;
  }
  const used = new Set(orders.filter((o) => o.date === date).map((o) => o.color));
  return CINTILLO_COLORS.find((c) => !used.has(c)) || CINTILLO_COLORS[0];
}

/** Crea un pedido (latas solicitadas). */
export function makeOrder({ finca, variety = '', qty, unit = 'lata', date, time = '', color, note = '' }, u = DEFAULT_UNITS) {
  const c = convert(qty, unit, u);
  return {
    id: `o_${Date.now().toString(36)}${Math.random().toString(36).slice(2, 6)}`,
    ts: Date.now(),
    finca: String(finca || '').trim() || 'Finca sin nombre',
    variety: String(variety || '').trim(),
    qty,
    unit,
    latas: c.latas,
    kg: c.kg,
    date: date || dayKey(),
    time: time || '',
    color: color || CINTILLO_COLORS[0],
    note,
    received: null
  };
}

/**
 * Agrega un pedido; si la misma finca ya tiene uno pendiente ese día, lo reemplaza (no duplica).
 * Devuelve { order, updated }.
 */
export function upsertOrder(orders, data, u = DEFAULT_UNITS) {
  const o = makeOrder(data, u);
  const i = orders.findIndex((x) => !x.received && x.date === o.date && norm(x.finca) === norm(o.finca));
  if (i >= 0) {
    o.id = orders[i].id;
    o.color = data.color || orders[i].color;
    orders[i] = o;
    return { order: o, updated: true };
  }
  orders.push(o);
  return { order: o, updated: false };
}

/** Pedido pendiente de una finca (el de fecha más cercana a hoy). */
export function findPendingOrder(orders = [], finca, today = dayKey()) {
  const k = norm(finca);
  if (!k) return null;
  const same = (o) => {
    const n = norm(o.finca);
    return n === k || (k.length >= 4 && (n.includes(k) || k.includes(n)));
  };
  const t = fromKey(today).getTime();
  const list = orders.filter((o) => !o.received && same(o));
  list.sort((a, b) => Math.abs(fromKey(a.date) - t) - Math.abs(fromKey(b.date) - t));
  return list[0] || null;
}

/** Marca un pedido como recibido con el lote que se registró. */
export function receiveOrder(order, batch) {
  order.received = { ts: batch.ts, latas: batch.latas, kg: batch.kg, batchId: batch.id };
  batch.orderId = order.id;
  return order;
}

/** Resumen de un día: latas, kg, canastas (rango), canastas a preparar y horas de línea. */
export function daySummary(orders, u = DEFAULT_UNITS, kgH = 0) {
  const latas = orders.reduce((a, o) => a + o.latas, 0);
  const kg = latas * u.kgPerLata;
  const per = orders.map((o) => cratesFor(o.latas, u));
  return {
    n: orders.length,
    pending: orders.filter((o) => !o.received).length,
    latas,
    kg,
    mean: per.reduce((a, c) => a + c.mean, 0),
    min: per.reduce((a, c) => a + c.min, 0),
    max: per.reduce((a, c) => a + c.max, 0),
    prep: per.reduce((a, c) => a + c.prep, 0),
    hours: kgH > 0 ? kg / kgH : null
  };
}

/**
 * Agrupa los pedidos como la lista de recepción: atrasados (no llegaron), hoy, resto de la
 * semana (hasta el domingo) y más adelante, cada grupo por día.
 */
export function groupOrders(orders = [], today = dayKey()) {
  const { to: sunday } = weekRange(today);
  const byDay = (list) => {
    const m = new Map();
    for (const o of [...list].sort((a, b) => (a.date + (a.time || '99')).localeCompare(b.date + (b.time || '99')))) {
      if (!m.has(o.date)) m.set(o.date, []);
      m.get(o.date).push(o);
    }
    return [...m.entries()].map(([date, list]) => ({ date, orders: list }));
  };
  return {
    overdue: byDay(orders.filter((o) => o.date < today && !o.received)),
    today: byDay(orders.filter((o) => o.date === today)),
    week: byDay(orders.filter((o) => o.date > today && o.date <= sunday)),
    later: byDay(orders.filter((o) => o.date > sunday))
  };
}

/**
 * Esperado contra recibido en un rango de fechas: una fila por pedido (con lo que llegó) y una
 * por cada lote que llegó sin estar en la lista.
 */
export function expectedVsReceived(orders = [], batches = [], from, to, u = DEFAULT_UNITS, today = dayKey()) {
  const inRange = (k) => k >= from && k <= to;
  const rows = [];
  for (const o of orders.filter((x) => inRange(x.date))) {
    const b = o.received ? batches.find((x) => x.id === o.received.batchId) : null;
    const got = o.received ? o.received.latas : null;
    rows.push({
      kind: 'pedido',
      date: o.date,
      finca: o.finca,
      variety: o.variety,
      color: o.color,
      expected: o.latas,
      received: got,
      diff: got != null ? got - o.latas : null,
      cratesExpected: cratesFor(o.latas, u).mean,
      cratesReal: b?.results?.crates ?? null
    });
  }
  for (const b of batches.filter((x) => !x.orderId && inRange(dayKey(new Date(x.ts))))) {
    rows.push({ kind: 'sin pedido', date: dayKey(new Date(b.ts)), finca: b.finca, variety: '', color: b.color, expected: 0, received: b.latas, diff: b.latas, cratesExpected: null, cratesReal: b.results?.crates ?? null });
  }
  rows.sort((a, b) => a.date.localeCompare(b.date));
  const planned = rows.filter((r) => r.kind === 'pedido');
  // se compara solo lo que ya debía llegar (hasta hoy) o lo que ya llegó; lo demás va aparte
  const due = planned.filter((r) => r.date <= today || r.received != null);
  const later = planned.filter((r) => r.date > today && r.received == null);
  const extra = rows.filter((r) => r.kind === 'sin pedido');
  const sum = (list, k) => list.reduce((a, r) => a + (r[k] ?? 0), 0);
  const expected = sum(due, 'expected');
  const received = sum(due, 'received');
  return {
    rows,
    expected,
    received,
    diff: received - expected,
    pct: expected > 0 ? received / expected : null,
    overdue: due.filter((r) => r.received == null).length,
    laterLatas: sum(later, 'expected'),
    laterOrders: later.length,
    unplanned: extra.length,
    unplannedLatas: sum(extra, 'received'),
    totalReceived: received + sum(extra, 'received')
  };
}

/** Canastas que hay en el modelo 3D (vacías en columnas + llenas en pallets). */
export function cratesInModel(objects = []) {
  let empty = 0;
  let full = 0;
  for (const o of objects) {
    if (o.type === 'canastas') empty += crateCount(o);
    else if (o.type === 'pallet_canastas') full += crateCount(o);
  }
  return { empty, full, total: empty + full };
}

// ---------------------------------------------------------------- texto y voz

export const ORDER_RX = /\b(esperamos|esperan|esperando|esperad[oa]s?|solicit[a-z]*|pedid[oa]s?|pedimos|piden|encarg[a-z]*|van a (llegar|traer|mandar|entregar|enviar)|llegaran|llegara|vienen|viene|traeran|traera|programad[oa]s?|agend[a-z]*|recogida|recoger|recogemos)\b/;

const WEEKDAYS = { domingo: 0, lunes: 1, martes: 2, miercoles: 3, jueves: 4, viernes: 5, sabado: 6 };
const MONTHS = { ene: 0, enero: 0, feb: 1, febrero: 1, mar: 2, marzo: 2, abr: 3, abril: 3, may: 4, mayo: 4, jun: 5, junio: 5, jul: 6, julio: 6, ago: 7, agosto: 7, sep: 8, sept: 8, septiembre: 8, setiembre: 8, oct: 9, octubre: 9, nov: 10, noviembre: 10, dic: 11, diciembre: 11 };

/** Fecha mencionada en un texto normalizado: hoy, mañana, pasado mañana, día de la semana, «el 23», «23 de dic», «23/12». */
export function parseDateText(text, today = dayKey()) {
  const t = lite(text).replace(/\b(de|en|por) la manana\b/g, ' ');
  if (/\bpasado manana\b/.test(t)) return addDays(today, 2);
  if (/\bmanana\b/.test(t)) return addDays(today, 1);
  if (/\bhoy\b/.test(t)) return today;
  const now = fromKey(today);
  let m = t.match(/\b(\d{1,2})\s*(?:de\s+)?(ene|enero|feb|febrero|mar|marzo|abr|abril|may|mayo|jun|junio|jul|julio|ago|agosto|sep|sept|septiembre|setiembre|oct|octubre|nov|noviembre|dic|diciembre)\b/);
  if (m) return nearest(+m[1], MONTHS[m[2]], now);
  m = t.match(/\b(\d{1,2})\/(\d{1,2})(?:\/(\d{2,4}))?\b/);
  if (m) {
    const y = m[3] ? (m[3].length === 2 ? 2000 + +m[3] : +m[3]) : null;
    return y ? dayKey(new Date(y, +m[2] - 1, +m[1])) : nearest(+m[1], +m[2] - 1, now);
  }
  for (const [w, dow] of Object.entries(WEEKDAYS)) {
    if (new RegExp(`\\b${w}\\b`).test(t)) {
      const diff = (dow - now.getDay() + 7) % 7;
      const next = /\b(proximo|siguiente|que viene)\b/.test(t) && diff === 0 ? 7 : diff;
      return addDays(today, next);
    }
  }
  m = t.match(/\b(?:el|para el|dia)\s+(\d{1,2})\b(?!\s*(?:latas?|sacos?|kg|kilos?|canastas?|:))/);
  if (m && +m[1] >= 1 && +m[1] <= 31) {
    const d = new Date(now.getFullYear(), now.getMonth(), +m[1]);
    if (dayKey(d) < today) d.setMonth(d.getMonth() + 1);
    return dayKey(d);
  }
  return null;
}

function nearest(day, month, now) {
  const d = new Date(now.getFullYear(), month, day);
  // un día que ya pasó hace más de 2 meses se entiende del año siguiente
  if (now - d > 60 * 86400000) d.setFullYear(d.getFullYear() + 1);
  return dayKey(d);
}

/** Hora: «a las 3:30 pm», «3:30 p. m.», «15:30», «a las 3 de la tarde». */
export function parseTimeText(text) {
  const t = lite(text);
  let m = t.match(/\b(\d{1,2})(?::|\.|h)(\d{2})\s*(a\.?\s*m\.?|p\.?\s*m\.?|de la manana|de la tarde|de la noche)?/);
  if (!m) m = t.match(/\ba las (\d{1,2})()\s*(a\.?\s*m\.?|p\.?\s*m\.?|de la manana|de la tarde|de la noche)?/);
  if (!m) m = t.match(/\b(\d{1,2})()\s*(a\.?\s*m\.?|p\.?\s*m\.?)(?=\s|$)/);
  if (!m) return '';
  let H = +m[1];
  const M = m[2] ? +m[2] : 0;
  const ap = (m[3] || '').replace(/[\s.]/g, '');
  if ((ap.startsWith('p') || /tarde|noche/.test(ap)) && H < 12) H += 12;
  if (ap.startsWith('a') && H === 12) H = 0;
  if (H > 23 || M > 59) return '';
  return `${pad(H)}:${pad(M)}`;
}

/** Minúsculas y sin tildes, pero conserva «:» y «/» (horas y fechas). */
const lite = (s) =>
  String(s || '')
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/\s+/g, ' ');

const titleCase = (s) => s.replace(/(^|\s)([a-zñ])/g, (_, a, b) => a + b.toUpperCase());

/** Cantidad con unidad de café pegada al número: «20 latas», «5 sacos», «400 kg». */
export function orderQuantity(text) {
  const t = wordsToNumbers(text);
  const m = t.match(/(\d+(?:[.,]\d+)?)\s*(latas?|sacos?|bultos?|costal(?:es)?|kg|kgs|kilos?|kilogramos?)\b/);
  if (!m) return null;
  const qty = parseNumber(m[1]);
  if (!(qty > 0)) return null;
  return { qty, unit: /^lata/.test(m[2]) ? 'lata' : /^(saco|bulto|costal)/.test(m[2]) ? 'saco' : 'kg' };
}

const STOP = '(?:para|el|los|las|hoy|manana|pasado|este|esta|lunes|martes|miercoles|jueves|viernes|sabado|domingo|a las|recogida|en la|que|y)';

/** Nombre de la finca en el texto original (conserva mayúsculas y tildes). */
export function parseFincaText(original) {
  const s = String(original || '').replace(/[¿?¡!]/g, ' ').replace(/\s+/g, ' ').trim();
  const ns = norm(s);
  const map = (i0, len) => s.slice(i0, i0 + len).trim();
  // «finca X» tiene prioridad
  let re = new RegExp(`\\bfinca\\s+(.+?)(?=\\s+${STOP}\\b|[,;]|$)`);
  let m = ns.match(re);
  if (!m) {
    re = new RegExp(`\\b(?:latas?|sacos?|kg|kilos?|kilogramos?)\\s+(?:de\\s+)?(?:(?:cafe|cereza)\\s+)?(?:(?:${VARIETIES.map((v) => norm(v)).join('|')})\\s+)?(?:de|del|desde)\\s+(.+?)(?=\\s+${STOP}\\b|[,;]|$)`);
    m = ns.match(re);
  }
  if (!m) return '';
  // norm conserva la longitud de las letras, así que se puede recortar el original por posición
  const start = ns.indexOf(m[1], m.index);
  const sameLength = norm(s).length === s.length;
  const out = sameLength ? map(start, m[1].length) : titleCase(m[1]);
  const name = out.replace(/[.,;:]+$/, '').trim();
  return isGenericName(name) ? '' : name;
}

/** «café», «cereza», «geisha»… no son nombres de finca. */
function isGenericName(name) {
  const words = norm(name).split(' ').filter(Boolean);
  const generic = new Set(['cafe', 'cereza', 'cerezas', 'uva', 'grano', 'pergamino', 'maduro', 'maduros', 'de', 'la', 'el', 'finca', 'gesha', ...VARIETIES.map((v) => norm(v))]);
  return !words.length || words.every((w) => generic.has(w));
}

export function parseVarietyText(t) {
  const v = VARIETIES.find((x) => new RegExp(`\\b${norm(x)}\\b`).test(t) || (x === 'Geisha' && /\bgesha\b/.test(t)));
  return v || '';
}

/**
 * Pedido desde texto o voz: «esperamos 20 latas de Finca La Esperanza el miércoles a las 3:30 pm».
 * Devuelve { finca, variety, qty, unit, date, time } o null.
 */
export function parseOrderText(text, today = dayKey()) {
  const t = norm(text);
  if (!ORDER_RX.test(t)) return null;
  const q = orderQuantity(text);
  if (!q) return null;
  return {
    finca: parseFincaText(text),
    variety: parseVarietyText(t),
    qty: q.qty,
    unit: q.unit,
    date: parseDateText(text, today) || today,
    time: parseTimeText(text)
  };
}
