// Lotes por finca (batch): de sacos → latas → kg → canastas de 20 kg esperadas de cereza
// aprovechable (lo que no se descarta en el flote), y muestreo estadísticamente significativo de
// cereza para prensar y medir °Brix y pH del jugo.

import { convert, DEFAULT_UNITS } from './production.js';

// Parámetros del muestreo (editables en la app; afinar con los datos propios de cada temporada)
export const SAMPLING_DEFAULTS = {
  sdBrix: 1.5, // desviación estándar del °Brix entre cerezas de un mismo lote
  marginBrix: 0.5, // error máximo aceptado en el promedio (°Brix)
  sdPH: 0.15, // desviación estándar del pH entre cerezas
  marginPH: 0.05, // error máximo aceptado en el pH promedio
  z: 1.96, // 95 % de confianza
  cherryG: 2.0, // peso promedio de una cereza (g)
  juiceNeedMl: 30, // jugo necesario: pH en vaso (~25 mL) + °Brix (gotas), con repetición
  juiceYield: 0.25, // mL de jugo por gramo de cereza al prensar a mano
  minIncrements: 5, // porciones mínimas (de sacos distintos)
  minPerIncrementG: 20, // gramos mínimos por porción (~10 cerezas)
  safety: 0.2 // 20 % adicional por pérdidas en la prensa y repetición
};

const f = (n, d = 1) => Number(n).toLocaleString('es-CO', { maximumFractionDigits: d });

/**
 * Muestra significativa para un lote: cerezas necesarias por estadística (n = (z·σ/E)²) para
 * °Brix y pH, gramos para obtener el jugo, porciones de sacos distintos (√N, mínimo 5).
 */
export function sampleFor({ units = 1, unitName = 'sacos' } = {}, p = SAMPLING_DEFAULTS) {
  const nBrix = Math.ceil(((p.z * p.sdBrix) / p.marginBrix) ** 2);
  const nPH = Math.ceil(((p.z * p.sdPH) / p.marginPH) ** 2);
  const nCherries = Math.max(nBrix, nPH);
  const gStats = nCherries * p.cherryG;
  const gJuice = p.juiceNeedMl / p.juiceYield;
  const n = Math.max(1, Math.round(units));
  const increments = Math.min(n, Math.max(p.minIncrements, Math.ceil(Math.sqrt(n))));
  let total = Math.ceil((Math.max(gStats, gJuice) * (1 + p.safety)) / 10) * 10;
  total = Math.max(total, increments * p.minPerIncrementG);
  const perIncrement = Math.ceil(total / increments);
  const juiceMl = total * p.juiceYield;
  return {
    nBrix,
    nPH,
    nCherries,
    gStats,
    gJuice,
    total,
    increments,
    perIncrement,
    juiceMl,
    unitName,
    text: `Tome ${f(total, 0)} g de cereza: ${increments} porciones de ~${f(perIncrement, 0)} g de ${increments} ${unitName} distintos elegidos al azar (de arriba, del medio y del fondo), mezcle, prense y con ~${f(juiceMl, 0)} mL de jugo mida °Brix y pH dos veces cada uno.`,
    why: `Con σ ≈ ${f(p.sdBrix)} °Brix y ${f(p.sdPH, 2)} de pH entre cerezas, hacen falta ${nCherries} cerezas (≈ ${f(gStats, 0)} g) para que el promedio quede a ±${f(p.marginBrix)} °Brix y ±${f(p.marginPH, 2)} de pH con 95 % de confianza; la prensa necesita ≈ ${f(gJuice, 0)} g para dar ${p.juiceNeedMl} mL de jugo. Se toma de varios ${unitName} (√N, mínimo ${p.minIncrements}) para que represente a toda la finca.`
  };
}

/** Canastas de 20 kg esperadas (cereza aprovechable) a partir de las latas, con su rango. */
export function expectedCrates(latas, u = DEFAULT_UNITS) {
  const lo = u.canastasPor100LatasMin ?? 65;
  const hi = u.canastasPor100LatasMax ?? 68;
  const mid = (lo + hi) / 2;
  const kgIn = latas * u.kgPerLata;
  const per = u.kgPerCaja;
  const kgOut = (latas * mid * per) / 100;
  const full = Math.floor(kgOut / per + 1e-9);
  const rest = kgOut - full * per;
  return {
    mean: (latas * mid) / 100,
    min: (latas * lo) / 100,
    max: (latas * hi) / 100,
    full,
    partialKg: rest > 0.05 ? rest : 0,
    kgIn,
    kgOut,
    discardKg: Math.max(0, kgIn - kgOut),
    discardPct: kgIn > 0 ? Math.max(0, 1 - kgOut / kgIn) : 0,
    theoretical: kgIn / per,
    per
  };
}

export function describeExpected(e) {
  return `Canastas de ${f(e.per ?? DEFAULT_UNITS.kgPerCaja)} kg de cereza aprovechable esperadas: ≈ ${f(e.mean)} (entre ${f(e.min)} y ${f(e.max)}): ${e.full} llenas${e.partialKg ? ` + 1 de ~${f(e.partialKg)} kg` : ''}. Descarte estimado en el flote: ${f(e.discardKg)} kg (${f(e.discardPct * 100)} %).`;
}

/** Crea un lote (batch) de una finca. */
export function makeBatch({ finca, color = '#fdd835', qty, unit = 'saco', note = '' }, u = DEFAULT_UNITS, sp = SAMPLING_DEFAULTS) {
  const c = convert(qty, unit, u);
  const sacos = unit === 'saco' ? qty : c.sacos;
  const exp = expectedCrates(c.latas, u);
  const smp = sampleFor({ units: Math.max(1, Math.round(sacos)), unitName: 'sacos' }, sp);
  return {
    id: `b_${Date.now().toString(36)}${Math.random().toString(36).slice(2, 6)}`,
    ts: Date.now(),
    finca: finca || 'Finca sin nombre',
    color,
    qty,
    unit,
    sacos: c.sacos,
    latas: c.latas,
    kg: c.kg,
    expected: exp,
    sample: { total: smp.total, increments: smp.increments, perIncrement: smp.perIncrement, juiceMl: smp.juiceMl },
    results: { brix: [], ph: [], crates: null, sampleG: null },
    note
  };
}

const avg = (a) => (a.length ? a.reduce((x, y) => x + y, 0) / a.length : null);

/** Resumen de un lote con sus resultados (si ya se registraron). */
export function batchSummary(b) {
  const brix = avg(b.results.brix || []);
  const ph = avg(b.results.ph || []);
  const realCrates = b.results.crates;
  return {
    brix,
    ph,
    realCrates,
    yieldPer100: realCrates != null && b.latas > 0 ? (realCrates / b.latas) * 100 : null,
    diff: realCrates != null ? realCrates - b.expected.mean : null
  };
}

/** Rendimiento real (canastas por 100 latas) con los lotes que ya tienen canastas registradas. */
export function observedYield(batches = []) {
  const done = batches.filter((b) => b.results?.crates != null && b.latas > 0);
  if (!done.length) return null;
  const latas = done.reduce((a, b) => a + b.latas, 0);
  const crates = done.reduce((a, b) => a + b.results.crates, 0);
  return { n: done.length, per100: (crates / latas) * 100, latas, crates };
}
