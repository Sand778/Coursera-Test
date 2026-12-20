// Plan de canastas por belt: los equipos no se mueven, las canastas sí. Se ordenan para que el
// flujo sea continuo: reserva en carriles contra la pared (máximo 6 de alto), supermercado de
// canastas vacías al alcance de quien llena, reposición por señal (kanban) y tamaño del
// supermercado calculado con la producción.

import { getType, isPlumbing } from '../core/catalog.js';
import { footprint, rectOverlap, resolveOverlaps, manhattan } from './geometry.js';
import { computeMetrics, diffMoves } from './metrics.js';
import { staffingModel } from './staffing.js';

const CW = 0.6; // canasta: largo
const CD = 0.4; // ancho
const CH = 0.31; // alto
const KG = 20; // kg por canasta
const LEVELS = ['white', 'yellow', 'green', 'black'];
const f1 = (n) => Number(n).toLocaleString('es-CO', { maximumFractionDigits: 1 });

/** Número de canastas de un bloque (columnas × filas × niveles). */
export function crateCount(o) {
  const cols = Math.max(1, Math.round(o.w / CW));
  const rows = Math.max(1, Math.round(o.d / CD));
  let lv = Math.max(1, Math.round(o.h / CH));
  if (o.params?.ragged) lv = Math.max(1, lv - 1);
  return cols * rows * lv;
}
const levelsOf = (o) => Math.max(1, Math.round(o.h / CH));

/** Tramos libres de un carril (entre obstáculos), con su número de posiciones de canasta. */
function laneRuns(lane, obstacles) {
  const axisZ = (lane.axis || 'z') === 'z';
  const a0 = axisZ ? lane.z0 : lane.x0;
  const a1 = axisZ ? lane.z1 : lane.x1;
  const blocked = [];
  for (const r of obstacles) {
    const ov = rectOverlap(lane, r, -0.02);
    if (!ov) continue;
    blocked.push(axisZ ? [Math.max(a0, r.z0), Math.min(a1, r.z1)] : [Math.max(a0, r.x0), Math.min(a1, r.x1)]);
  }
  blocked.sort((p, q) => p[0] - q[0]);
  const runs = [];
  let cur = a0;
  for (const [b0, b1] of blocked) {
    if (b0 - cur >= CW) runs.push([cur, b0]);
    cur = Math.max(cur, b1);
  }
  if (a1 - cur >= CW) runs.push([cur, a1]);
  return runs.map(([s0, s1]) => ({ lane, axisZ, s0, s1, cells: Math.floor((s1 - s0 + 0.01) / CW) }));
}

/**
 * Aplica el plan de canastas a una propuesta de belt (modifica res). helpers: { summarize, mkStep }.
 */
export function planCrates(res, baseLayout, beltId, opts = {}, helpers = {}) {
  const site = baseLayout.site;
  const cf = site.crateFlow;
  const lvl = LEVELS.indexOf(beltId);
  if (!cf || lvl < 0) return;
  const wa = site.workArea || { x0: 0, z0: 0, x1: site.width, z1: site.depth };
  const objs = res.objects;
  const inside = (o) => o.x >= wa.x0 && o.x <= wa.x1 && o.z >= wa.z0 && o.z <= wa.z1;
  const crates = objs.filter((o) => o.type === 'canastas' && !o.fixed && inside(o));
  if (!crates.length) return;
  const before = objs.map((o) => ({ ...o }));
  const kanban = crates.find((o) => o.role === 'supermercado') || null;
  const blocks = crates.filter((o) => o !== kanban);
  const total = crates.reduce((a, o) => a + crateCount(o), 0);
  const maxBefore = Math.max(...baseLayout.objects.filter((o) => o.type === 'canastas' && inside(o)).map(levelsOf));
  const fp = cf.fillPoint;
  const distRect = (o) => {
    const f = footprint(o);
    return Math.hypot(Math.max(f.x0 - fp.x, 0, fp.x - f.x1), Math.max(f.z0 - fp.z, 0, fp.z - f.z1));
  };
  const reach = (list) => list.filter((o) => distRect(o) <= 1.2).reduce((a, o) => a + crateCount(o), 0);
  // «antes» = la planta actual (no lo que ya movieron otros pasos)
  const baseCrates = baseLayout.objects.filter((o) => o.type === 'canastas' && inside(o));
  const nearestBefore = Math.min(...baseCrates.map(distRect));
  const reachBefore = reach(baseCrates);

  // Producción con el personal de la simulación → canastas por hora
  const sm = staffingModel({ site, objects: objs });
  const staff = Math.max(1, Math.min(opts.staff || site.crew?.recommended || 4, sm.maxUseful));
  const X = sm.throughputFor(staff);
  const perHour = Math.max(1, X / KG);

  // ---- Supermercado de canastas vacías junto a quien llena
  const zone = cf.supermarket;
  const cols = Math.max(1, Math.floor((zone.x1 - zone.x0 + 0.01) / CW));
  const rows = Math.max(1, Math.floor((zone.z1 - zone.z0 + 0.01) / CD));
  const P = cols * rows;
  let S = kanban ? crateCount(kanban) : 0;
  let L = kanban ? levelsOf(kanban) : 0;
  let interval = null;
  if (kanban && lvl >= 1) {
    if (lvl === 1) {
      // Yellow: ~1 hora de producción a la mano (máximo 6 de alto)
      S = Math.round(perHour);
      L = Math.min(cf.maxLevels, Math.ceil(S / P));
    } else if (lvl === 2) {
      // Green: ~30 min, a la altura de la cintura
      S = Math.round(perHour / 2);
      L = Math.min(4, Math.ceil(S / P));
    } else {
      // Black: columnas a la altura de la cintura (4) en todas las posiciones; la reposición se calcula
      L = 4;
      S = P * L;
    }
    S = Math.min(S, total, P * L);
    interval = Math.round((S / perHour) * 60);
    Object.assign(kanban, { rotY: 0, w: cols * CW, d: Math.max(1, Math.ceil(S / (cols * L))) * CD, h: L * CH, params: { ...(kanban.params || {}), ragged: false } });
    kanban.x = zone.x0 + kanban.w / 2;
    kanban.z = zone.z0 + kanban.d / 2;
  }

  // ---- Reserva en carriles contra la pared (máximo maxLevels de alto)
  const kanbanRect = kanban ? footprint(kanban) : null;
  const obstacles = [
    ...objs.filter((o) => o !== kanban && !crates.includes(o) && (o.fixed || o.proposed || isPlumbing(o)) && (o.y || 0) < 0.6).map((o) => {
      const f = footprint(o);
      const p = isPlumbing(o) ? 0.6 : 0.05;
      return { x0: f.x0 - p, x1: f.x1 + p, z0: f.z0 - p, z1: f.z1 + p };
    }),
    ...(site.keepOut || []),
    ...(site.mainAisle ? [site.mainAisle] : []),
    ...(kanbanRect ? [kanbanRect] : [])
  ];
  const runs = cf.lanes.flatMap((ln) => laneRuns(ln, obstacles));
  // primero los tramos más cercanos a quien llena
  const near = (r) => {
    const p0 = r.axisZ ? { x: (r.lane.x0 + r.lane.x1) / 2, z: r.s0 } : { x: r.s0, z: (r.lane.z0 + r.lane.z1) / 2 };
    const p1 = r.axisZ ? { x: p0.x, z: r.s1 } : { x: r.s1, z: p0.z };
    const d0 = manhattan(p0, fp);
    const d1 = manhattan(p1, fp);
    r.fromEnd = d1 < d0;
    return Math.min(d0, d1);
  };
  runs.sort((a, b) => near(a) - near(b));
  let stock = Math.max(0, total - S);
  // 1) cuánto va en cada tramo (los más cercanos primero, a la altura máxima)
  const rowsOf = (run) => run.lane.rows || Math.max(1, Math.round((run.axisZ ? run.lane.x1 - run.lane.x0 : run.lane.z1 - run.lane.z0) / CD));
  const plan = [];
  let R = stock;
  for (const run of runs) {
    if (R <= 0) break;
    const per = rowsOf(run) * cf.maxLevels;
    const amt = Math.min(R, run.cells * per);
    if (amt <= 0) continue;
    plan.push({ run, amt, per, rows: rowsOf(run), nb: 0 });
    R -= amt;
  }
  // 2) bloques por tramo: al menos uno por tramo; los que sobran, a los tramos con más canastas
  while (plan.length > blocks.length) R += plan.pop().amt;
  let free = blocks.length - plan.length;
  for (const p of plan) p.nb = 1;
  while (free > 0 && plan.length) {
    plan.sort((a, b) => b.amt / (b.nb + 1) - a.amt / (a.nb + 1));
    plan[0].nb++;
    free--;
  }
  plan.sort((a, b) => runs.indexOf(a.run) - runs.indexOf(b.run));
  // 3) ubicar los bloques de cada tramo, uno detrás de otro desde el extremo más cercano a quien llena
  const zonesOut = [];
  let bi = 0;
  for (const p of plan) {
    const { run, rows: laneRows, per } = p;
    let left = p.amt;
    let colsLeft = Math.ceil(p.amt / per);
    let cursor = run.fromEnd ? run.s1 : run.s0;
    const dir = run.fromEnd ? -1 : 1;
    for (let k = 0; k < p.nb && bi < blocks.length; k++) {
      const c = Math.max(1, Math.ceil(colsLeft / (p.nb - k)));
      const placed = Math.min(left, c * per);
      const lvls = Math.max(1, Math.ceil(placed / (c * laneRows)));
      const b = blocks[bi++];
      const len = c * CW;
      const s0 = dir > 0 ? cursor : cursor - len;
      Object.assign(b, { w: len, d: laneRows * CD, h: lvls * CH, params: { ...(b.params || {}), ragged: false } });
      if (run.axisZ) Object.assign(b, { rotY: 90, x: run.lane.x0 + (laneRows * CD) / 2, z: s0 + len / 2 });
      else Object.assign(b, { rotY: 0, x: s0 + len / 2, z: run.lane.z0 + (laneRows * CD) / 2 });
      cursor += dir * (len + 0.02);
      left -= placed;
      colsLeft -= c;
    }
    const usedLen = Math.ceil(p.amt / per) * CW + 0.02 * (p.nb - 1);
    const a0 = run.fromEnd ? run.s1 - usedLen : run.s0;
    const a1 = run.fromEnd ? run.s1 : run.s0 + usedLen;
    zonesOut.push(run.axisZ ? { x0: run.lane.x0 - 0.05, x1: run.lane.x1 + 0.05, z0: a0 - 0.05, z1: a1 + 0.05 } : { x0: a0 - 0.05, x1: a1 + 0.05, z0: run.lane.z0 - 0.05, z1: run.lane.z1 + 0.05 });
  }
  // lo que no cupo a la altura máxima: un nivel más en los bloques (se informa)
  let overflow = R;
  for (const b of [...blocks.slice(0, bi)].reverse()) {
    if (overflow <= 0) break;
    b.h += CH;
    overflow -= Math.round(b.w / CW) * Math.round(b.d / CD);
  }
  // bloques que no se necesitaron: quedan como una sola fila baja junto al último tramo
  for (let i = bi; i < blocks.length; i++) Object.assign(blocks[i], { h: CH, params: { ...(blocks[i].params || {}), ragged: false } });

  // ---- Lo demás que se puede mover se acomoda alrededor (sin invadir canastas, puestos ni tubería)
  const ins = objs.filter(inside);
  for (const o of ins) if (o.fixed || o.proposed || crates.includes(o) || isPlumbing(o)) o._lock = true;
  const keep = [...(site.keepOut || []), ...(site.mainAisle ? [site.mainAisle] : []), { x0: wa.x0 - 5, x1: wa.x1 + 5, z0: wa.z0 - 20, z1: wa.z0 }];
  resolveOverlaps(ins, { width: wa.x1, depth: wa.z1 }, { gap: 0.15, keepOut: keep, margin: 0.45, iterations: 200 });
  for (const o of ins) delete o._lock;

  // ---- Zonas visibles, métricas y paso explicado
  const maxAfter = Math.max(...blocks.map(levelsOf));
  const nearestAfter = Math.min(...crates.map(distRect));
  const reachAfter = reach(crates);
  zonesOut.forEach((z, i) => res.zones.push({ ...z, kind: 'support', label: i === 0 ? `Canastas vacías · máx. ${cf.maxLevels} de alto` : '', color: '#26a69a' }));
  if (kanban && lvl >= 1) res.zones.push({ ...footprint(kanban), kind: 'buffer', label: `Supermercado ${S} canastas · cada ${interval} min`, color: '#00e676' });
  const m0 = res.fullMetrics;
  res.fullMetrics = computeMetrics({ site: res.site, objects: objs, aisle: res.aisle });
  if (helpers.summarize) res.metricsAfter = helpers.summarize(res.fullMetrics);
  res.moves = diffMoves(baseLayout.objects, objs);
  const hoursStock = stock / perHour;
  // valores de cada nivel (para explicar también los niveles anteriores dentro de una propuesta)
  const yS = Math.min(total, Math.round(perHour), P * cf.maxLevels);
  const gS = Math.min(total, Math.round(perHour / 2), P * 4);
  const gL = Math.min(4, Math.ceil(gS / P));
  const gInt = Math.round((gS / perHour) * 60);
  const texts = [
    {
      tool: '5S – Seiton y seguridad', title: `Canastas a máximo ${cf.maxLevels} de alto y en su carril`,
      what: `Se reacomodaron las ${total} canastas: la reserva queda contra la pared en carriles marcados, a ${maxAfter <= cf.maxLevels ? `${cf.maxLevels} de alto como máximo` : `${maxAfter} de alto (no caben todas a ${cf.maxLevels})`} (antes hasta ${maxBefore} de alto), empezando por el extremo más cercano a quien llena. Lo demás que estorbaba se corrió sin tocar los equipos, los puestos ni los lavamanos.`,
      why: 'Columnas más bajas no se caen, se toman sin subir los brazos por encima del hombro y dejan ver cuántas hay. Un solo lugar para la reserva evita buscar canastas por la sala.'
    },
    {
      tool: 'Supermercado (Lean)', title: 'Canastas vacías al alcance de quien llena',
      what: `Junto a la salida del secador queda un supermercado de ${yS} canastas vacías (≈ 1 hora de producción: ${Math.round(perHour)} canastas por hora a ${Math.round(X)} kg/h con ${staff} personas). Canastas vacías a menos de 1,2 m de quien llena: ${reachAfter} (antes ${reachBefore}). La reserva sigue en el carril de la pared y el ayudante repone el supermercado.`,
      why: 'Quien llena no deja la salida del secador para buscar canastas: la cereza no se acumula, no cae al piso y el flujo es continuo.'
    },
    {
      tool: 'Kanban de canastas', title: 'Reposición por señal y a la altura de la cintura',
      what: `El supermercado baja a ${gL} de alto (${gS} canastas ≈ ${gInt} min) para tomarlas a la altura de la cintura. Los carriles y el supermercado se marcan en el piso con su máximo; cuando en el supermercado queda una sola columna, es la señal para que el ayudante traiga más del carril (primero las que llevan más tiempo).`,
      why: 'La señal visual reemplaza el «avísame cuando se acaben»: nunca falta una canasta vacía y tampoco se acumulan donde estorban. Tomarlas a la cintura reduce el esfuerzo de espalda en cada cambio de canasta.'
    },
    {
      tool: 'Dimensionamiento del supermercado', title: 'Tamaño y frecuencia de reposición calculados',
      what: `Con ${staff} personas la línea produce ≈ ${Math.round(X)} kg/h = ${f1(perHour)} canastas por hora. Supermercado de ${P} columnas × ${L} = ${S} canastas → reposición cada ≈ ${interval} min. La reserva de ${stock} canastas alcanza para ≈ ${f1(hoursStock)} h de producción${hoursStock < 8 ? '; para un turno completo hay que traer más canastas limpias a media jornada' : ''}.`,
      why: 'El tamaño se calcula con la demanda: ni tan pequeño que se acabe entre reposiciones, ni tan grande que estorbe el paso. Así el trabajo del ayudante queda repartido de forma pareja durante el turno.'
    }
  ];
  // un paso por nivel: los niveles anteriores explican lo que ya se hizo; el último trae los movimientos
  const mAfter = helpers.summarize(res.fullMetrics);
  for (let i = 0; i <= lvl; i++) {
    const t = texts[i];
    const step = helpers.mkStep(LEVELS[i], 'Mejorar', t.tool, t.title, t.what, t.why);
    if (i === lvl) {
      step.moves = diffMoves(before, objs);
      step.metrics = { before: helpers.summarize(m0), after: mAfter };
      step.impact = `Canastas a la mano de quien llena: ${reachBefore} → ${reachAfter} · altura máx.: ${maxBefore} → ${maxAfter} canastas`;
    } else step.metrics = { before: mAfter, after: mAfter };
    let at = -1;
    res.steps.forEach((st, k) => {
      if (st.belt === LEVELS[i]) at = k;
    });
    res.steps.splice(at + 1, 0, step);
  }
  void getType;
}
