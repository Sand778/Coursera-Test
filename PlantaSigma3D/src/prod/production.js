// Módulo de producción: conversiones de unidades de café (saco, lata, kg, caja, arroba,
// carga), distribución en cajas de 20 kg, registro de recepciones/envíos/producción y
// estadísticas (kg/hora, pendientes, tiempo estimado).

import { norm } from '../core/catalog.js';

export const DEFAULT_UNITS = {
  kgPerLata: 13.6, // 1 lata ≈ 13,6 kg
  latasPerSaco: 2, // 1 saco de café Geisha ≈ 2 latas
  kgPerCaja: 20, // cada caja debe pesar 20 kg
  kgPerArroba: 12.5, // arroba colombiana
  kgPerCarga: 125, // carga de café pergamino seco
  boxTolerance: 0.2, // ± kg aceptados por caja (control estadístico)
  // Rendimiento de cereza aprovechable tras el flote: 100 latas ≈ 65–68 canastas de 20 kg (por rectificar)
  canastasPor100LatasMin: 65,
  canastasPor100LatasMax: 68,
  kwhPrice: 0 // precio de la energía (USD por kWh); 0 = no calcular el costo
};

export const UNIT_ALIASES = [
  { unit: 'saco', re: /\b(sacos?|bultos?|costal(?:es)?)\b/ },
  { unit: 'lata', re: /\b(latas?)\b/ },
  { unit: 'caja', re: /\b(cajas?)\b/ },
  { unit: 'arroba', re: /\b(arrobas?|@)\b/ },
  { unit: 'carga', re: /\b(cargas?)\b/ },
  { unit: 'ton', re: /\b(toneladas?|ton|t)\b/ },
  { unit: 'kg', re: /\b(kg|kgs|kilos?|kilogramos?)\b/ },
  { unit: 'g', re: /\b(gramos?|g|gr)\b/ },
  { unit: 'lb', re: /\b(libras?|lb|lbs)\b/ }
];

export const UNIT_LABEL = {
  saco: ['saco', 'sacos'],
  lata: ['lata', 'latas'],
  caja: ['caja', 'cajas'],
  arroba: ['arroba', 'arrobas'],
  carga: ['carga', 'cargas'],
  ton: ['tonelada', 'toneladas'],
  kg: ['kg', 'kg'],
  g: ['g', 'g'],
  lb: ['libra', 'libras']
};

export function unitLabel(unit, n) {
  const l = UNIT_LABEL[unit] || [unit, unit];
  return Math.abs(n - 1) < 1e-9 ? l[0] : l[1];
}

/** kg que equivalen a una unidad. */
export function kgPerUnit(unit, u = DEFAULT_UNITS) {
  switch (unit) {
    case 'saco':
      return u.kgPerLata * u.latasPerSaco;
    case 'lata':
      return u.kgPerLata;
    case 'caja':
      return u.kgPerCaja;
    case 'arroba':
      return u.kgPerArroba;
    case 'carga':
      return u.kgPerCarga;
    case 'ton':
      return 1000;
    case 'g':
      return 0.001;
    case 'lb':
      return 0.45359237;
    default:
      return 1;
  }
}

const WORD_NUMBERS = {
  un: 1, uno: 1, una: 1, dos: 2, tres: 3, cuatro: 4, cinco: 5, seis: 6, siete: 7, ocho: 8, nueve: 9, diez: 10,
  once: 11, doce: 12, trece: 13, catorce: 14, quince: 15, dieciseis: 16, diecisiete: 17, dieciocho: 18, diecinueve: 19,
  veinte: 20, veintiuno: 21, veintidos: 22, veintitres: 23, veinticuatro: 24, veinticinco: 25, treinta: 30,
  cuarenta: 40, cincuenta: 50, sesenta: 60, setenta: 70, ochenta: 80, noventa: 90, cien: 100, ciento: 100,
  doscientos: 200, trescientos: 300, cuatrocientos: 400, quinientos: 500, seiscientos: 600, setecientos: 700,
  ochocientos: 800, novecientos: 900, mil: 1000, media: 0.5, medio: 0.5
};

/** Convierte números escritos con palabras simples ("cinco sacos", "cuarenta y dos") a dígitos. */
export function wordsToNumbers(text) {
  let t = norm(text);
  // "cuarenta y dos" -> 42
  t = t.replace(/\b(veinte|treinta|cuarenta|cincuenta|sesenta|setenta|ochenta|noventa) y (uno|una|dos|tres|cuatro|cinco|seis|siete|ocho|nueve)\b/g, (_, a, b) => String(WORD_NUMBERS[a] + WORD_NUMBERS[b]));
  t = t.replace(/\b(doscientos|trescientos|cuatrocientos|quinientos|seiscientos|setecientos|ochocientos|novecientos|ciento|cien) (\d+|[a-z]+)\b/g, (m, a, b) => {
    const nb = /^\d+$/.test(b) ? Number(b) : WORD_NUMBERS[b];
    return nb != null && nb < 100 ? String(WORD_NUMBERS[a] + nb) : m;
  });
  t = t.replace(/\b([a-z]+)\b/g, (w) => (WORD_NUMBERS[w] != null && !['un', 'una', 'media', 'medio'].includes(w) ? String(WORD_NUMBERS[w]) : w));
  t = t.replace(/\b(un|una) (saco|lata|caja|arroba|carga|kilo|tonelada|libra)/g, '1 $2');
  t = t.replace(/\b(media|medio) (saco|lata|caja|arroba|carga|tonelada|kilo)/g, '0.5 $2');
  return t;
}

/** Interpreta un número en formato es-CO ("1.234,5", "13,6", "400") o en/us ("13.6"). */
export function parseNumber(str) {
  let s = String(str).trim();
  if (/^\d{1,3}(\.\d{3})+(,\d+)?$/.test(s)) s = s.replace(/\./g, '').replace(',', '.');
  else s = s.replace(',', '.');
  const n = parseFloat(s);
  return Number.isFinite(n) ? n : null;
}

/**
 * Busca la primera cantidad con unidad en un texto: "entraron 5 sacos", "recibí 400 kg",
 * "100 latas de café". Devuelve { qty, unit } o null.
 */
export function parseQuantity(text) {
  const t = wordsToNumbers(text);
  const m = t.match(/(\d+(?:[.,]\d+)*)\s*([a-z@]+)?/g);
  if (!m) return null;
  for (const chunk of m) {
    const mm = chunk.match(/(\d+(?:[.,]\d+)*)\s*([a-z@]+)?/);
    const qty = parseNumber(mm[1]);
    if (qty == null) continue;
    // unidad: lo que sigue inmediatamente al número, o la primera unidad del texto
    const after = t.slice(t.indexOf(chunk) + mm[1].length).trim();
    for (const ua of UNIT_ALIASES) {
      const first = after.split(/\s+/).slice(0, 2).join(' ');
      if (ua.re.test(first)) return { qty, unit: ua.unit };
    }
    for (const ua of UNIT_ALIASES) if (ua.re.test(t)) return { qty, unit: ua.unit };
    return { qty, unit: 'kg' };
  }
  return null;
}

/** Conversión completa de una cantidad a todas las unidades + distribución en cajas. */
export function convert(qty, unit, u = DEFAULT_UNITS) {
  const kg = qty * kgPerUnit(unit, u);
  const latas = kg / u.kgPerLata;
  const sacos = latas / u.latasPerSaco;
  const cajasExactas = kg / u.kgPerCaja;
  const box = distributeBoxes(kg, u);
  return {
    qty,
    unit,
    kg,
    latas,
    sacos,
    arrobas: kg / u.kgPerArroba,
    cargas: kg / u.kgPerCarga,
    cajasExactas,
    ...box
  };
}

/** Distribuye kg en cajas de kgPerCaja: cajas completas + caja parcial. */
export function distributeBoxes(kg, u = DEFAULT_UNITS) {
  const per = u.kgPerCaja;
  const eps = 1e-9;
  const full = Math.floor(kg / per + eps);
  let remainder = kg - full * per;
  if (remainder < 1e-6) remainder = 0;
  return {
    cajasCompletas: full,
    restoKg: remainder,
    totalCajas: full + (remainder > 0 ? 1 : 0),
    kgParaCompletarUltima: remainder > 0 ? per - remainder : 0
  };
}

export function describeConversion(c, u = DEFAULT_UNITS) {
  const f = (n, d = 2) => Number(n).toLocaleString('es-CO', { maximumFractionDigits: d });
  const lines = [];
  const eq = [];
  if (c.unit !== 'kg') eq.push(`${f(c.kg)} kg`);
  if (c.unit !== 'lata') eq.push(`${f(c.latas)} latas`);
  if (c.unit !== 'saco') eq.push(`${f(c.sacos)} sacos`);
  lines.push(`${f(c.qty)} ${unitLabel(c.unit, c.qty)} = ${eq.join(' = ')}`);
  if (c.restoKg > 0) {
    lines.push(`Se reparten en ${c.cajasCompletas} cajas completas de ${f(u.kgPerCaja)} kg + 1 caja parcial de ${f(c.restoKg)} kg (faltan ${f(c.kgParaCompletarUltima)} kg para completarla). Total: ${c.totalCajas} cajas.`);
  } else {
    lines.push(`Se reparten exactamente en ${c.cajasCompletas} cajas de ${f(u.kgPerCaja)} kg.`);
  }
  // Cereza aprovechable: 100 latas ≈ 65–68 canastas de 20 kg (lo demás se descarta en el flote)
  if (u.canastasPor100LatasMin && c.latas > 0) {
    const lo = u.canastasPor100LatasMin;
    const hi = u.canastasPor100LatasMax ?? lo;
    const mid = (lo + hi) / 2;
    const kgOut = (c.latas * mid * u.kgPerCaja) / 100;
    const full = Math.floor(kgOut / u.kgPerCaja + 1e-9);
    const rest = kgOut - full * u.kgPerCaja;
    lines.push(`Después del flote se esperan ≈ ${f((c.latas * mid) / 100, 1)} canastas de ${f(u.kgPerCaja)} kg de cereza aprovechable (entre ${f((c.latas * lo) / 100, 1)} y ${f((c.latas * hi) / 100, 1)}): ${full} llenas${rest > 0.05 ? ` + 1 de ~${f(rest, 1)} kg` : ''}; descarte estimado ${f(Math.max(0, c.kg - kgOut), 1)} kg.`);
  }
  return lines;
}

/** Estado de producción vacío para un proyecto. */
export function emptyProduction(projectId) {
  return { id: projectId, units: { ...DEFAULT_UNITS }, entries: [], batches: [], orders: [], cratesOwned: null, dailyTargetKg: 2000, shiftHours: 8, defects: { units: 0, opportunities: 1 } };
}

const TYPE_LABEL = { recepcion: 'Recepción', envio: 'Envío a producción', produccion: 'Producción terminada', despacho: 'Despacho', merma: 'Merma / rechazo' };
export function entryLabel(type) {
  return TYPE_LABEL[type] || type;
}

/** Crea una entrada de registro de producción. */
export function makeEntry(type, qty, unit, u = DEFAULT_UNITS, extra = {}) {
  const c = convert(qty, unit, u);
  return { id: `e_${Date.now().toString(36)}${Math.random().toString(36).slice(2, 6)}`, ts: extra.ts ?? Date.now(), type, qty, unit, kg: c.kg, boxes: c.totalCajas, note: extra.note || '', weights: extra.weights || null };
}

function startOfDay(ts) {
  const d = new Date(ts);
  d.setHours(0, 0, 0, 0);
  return d.getTime();
}

/** Estadísticas de producción: hoy, por hora, pendiente, tiempo estimado. */
export function productionStats(prod, throughputKgH = 0, now = Date.now()) {
  const today = startOfDay(now);
  const todays = prod.entries.filter((e) => e.ts >= today);
  const sum = (arr, type) => arr.filter((e) => e.type === type).reduce((a, e) => a + e.kg, 0);
  const all = prod.entries;
  const recibidoHoy = sum(todays, 'recepcion');
  const enviadoHoy = sum(todays, 'envio');
  const producidoHoy = sum(todays, 'produccion');
  const despachadoHoy = sum(todays, 'despacho');
  const stockMP = sum(all, 'recepcion') - sum(all, 'envio') - sum(all, 'merma');
  const enProceso = sum(all, 'envio') - sum(all, 'produccion');
  const stockPT = sum(all, 'produccion') - sum(all, 'despacho');

  // kg/h real: producción registrada en las últimas 8 horas
  const win = 8 * 3600e3;
  const recent = all.filter((e) => e.type === 'produccion' && e.ts >= now - win);
  let kgHReal = 0;
  if (recent.length) {
    const first = Math.min(...recent.map((e) => e.ts));
    const hours = Math.max(1, (now - first) / 3600e3);
    kgHReal = recent.reduce((a, e) => a + e.kg, 0) / hours;
  }
  const kgH = kgHReal || throughputKgH;
  const pendiente = Math.max(0, stockMP) + Math.max(0, enProceso);
  const horasParaProcesar = kgH > 0 ? pendiente / kgH : null;

  // producción por hora de hoy (24 cubetas)
  const byHour = new Array(24).fill(0);
  for (const e of todays) if (e.type === 'produccion') byHour[new Date(e.ts).getHours()] += e.kg;
  // últimos 7 días
  const byDay = [];
  for (let i = 6; i >= 0; i--) {
    const d0 = today - i * 86400e3;
    const d1 = d0 + 86400e3;
    const es = all.filter((e) => e.ts >= d0 && e.ts < d1);
    byDay.push({ day: d0, recepcion: sum(es, 'recepcion'), produccion: sum(es, 'produccion'), envio: sum(es, 'envio') });
  }
  const meta = prod.dailyTargetKg || 0;
  return {
    recibidoHoy, enviadoHoy, producidoHoy, despachadoHoy, stockMP, enProceso, stockPT,
    kgHReal, kgHEstimado: throughputKgH, kgH, pendiente, horasParaProcesar, byHour, byDay,
    cumplimientoMeta: meta > 0 ? producidoHoy / meta : null,
    taktMinPorCaja: meta > 0 ? ((prod.shiftHours || 8) * 60) / (meta / (prod.units.kgPerCaja || 20)) : null
  };
}

/** Capacidad del proceso (Cp, Cpk) del peso de las cajas respecto a 20 kg ± tolerancia. */
export function boxCapability(weights, u = DEFAULT_UNITS) {
  const xs = (weights || []).filter((w) => Number.isFinite(w));
  if (xs.length < 2) return null;
  const n = xs.length;
  const mean = xs.reduce((a, b) => a + b, 0) / n;
  const sd = Math.sqrt(xs.reduce((a, b) => a + (b - mean) ** 2, 0) / (n - 1));
  const usl = u.kgPerCaja + u.boxTolerance;
  const lsl = u.kgPerCaja - u.boxTolerance;
  const cp = sd > 0 ? (usl - lsl) / (6 * sd) : Infinity;
  const cpk = sd > 0 ? Math.min(usl - mean, mean - lsl) / (3 * sd) : Infinity;
  const out = xs.filter((x) => x > usl || x < lsl).length;
  return { n, mean, sd, cp, cpk, usl, lsl, out, sigmaLevel: Number.isFinite(cpk) ? cpk * 3 + 1.5 : 6 };
}

/** Nivel sigma a partir de DPMO (aproximación con desplazamiento de 1,5σ). */
export function sigmaFromDPMO(dpmo) {
  if (dpmo <= 0) return 6;
  if (dpmo >= 1e6) return 0;
  const p = 1 - dpmo / 1e6;
  return normInv(p) + 1.5;
}

// Inversa de la normal estándar (aproximación de Acklam).
function normInv(p) {
  const a = [-39.69683028665376, 220.9460984245205, -275.9285104469687, 138.357751867269, -30.66479806614716, 2.506628277459239];
  const b = [-54.47609879822406, 161.5858368580409, -155.6989798598866, 66.80131188771972, -13.28068155288572];
  const c = [-0.007784894002430293, -0.3223964580411365, -2.400758277161838, -2.549732539343734, 4.374664141464968, 2.938163982698783];
  const d = [0.007784695709041462, 0.3224671290700398, 2.445134137142996, 3.754408661907416];
  const pl = 0.02425;
  let q, r;
  if (p < pl) {
    q = Math.sqrt(-2 * Math.log(p));
    return (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1);
  }
  if (p <= 1 - pl) {
    q = p - 0.5;
    r = q * q;
    return ((((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q) / (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1);
  }
  q = Math.sqrt(-2 * Math.log(1 - p));
  return -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1);
}
