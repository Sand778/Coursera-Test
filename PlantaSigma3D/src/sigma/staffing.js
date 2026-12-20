// Modelo de personal y capacidad: cuánto produce la planta (kg/h) con N personas,
// cuál es el cuello de botella, el mínimo (1 persona) y el máximo útil según equipos,
// espacio disponible y la distancia de transporte de material del layout.

import { getType } from '../core/catalog.js';
import { stageGroups, computeMetrics } from './metrics.js';

const WALK_SPEED = 0.8; // m/s caminando con carga
const AREA_PER_PERSON = 6; // m² mínimos por persona en zonas de proceso

function stageModel(group) {
  const machines = group.objs.filter((o) => (o.rate ?? getType(o.type).rate) > 0);
  if (!machines.length) return null; // etapa de almacenamiento: no limita la capacidad
  let C = 0;
  let crewMin = 0;
  let crewMax = 0;
  for (const m of machines) {
    const r = m.rate ?? getType(m.type).rate;
    C += r;
    crewMin += m.crewMin ?? getType(m.type).crew[0];
    crewMax += m.crewMax ?? getType(m.type).crew[1];
  }
  return { id: group.stage.id, name: group.stage.name, C, crewMin, crewMax: Math.max(crewMax, crewMin), machines: machines.length, c: group.c };
}

/** Personas necesarias en una etapa para producir X kg/h (fraccionario = rotación/polivalencia). */
function labor(st, X) {
  if (X <= 0 || st.crewMin === 0) return 0;
  const base = 0.75 * st.C;
  if (X <= base) return (st.crewMin * X) / base;
  if (X > st.C + 1e-9) return Infinity;
  if (st.crewMax === st.crewMin) return st.crewMin;
  return st.crewMin + ((st.crewMax - st.crewMin) * (X - base)) / (0.25 * st.C);
}

export function staffingModel(layout, { demandKgH = null } = {}) {
  const groups = stageGroups(layout.objects);
  const stages = groups.map(stageModel).filter(Boolean);
  const metrics = layout.metrics || computeMetrics(layout);

  // Manejo de materiales: horas-persona por kg según la distancia recorrida en el layout.
  const hasForklift = layout.objects.some((o) => o.type === 'montacargas');
  const hasJack = layout.objects.some((o) => o.type === 'estibador');
  const belts = layout.objects.filter((o) => o.type === 'banda').length;
  const load = hasForklift ? 500 : hasJack ? 300 : 27; // kg por viaje
  const conveyorFactor = Math.max(0.4, 1 - 0.15 * belts);
  const transportPerKg = ((2 * metrics.travel) / (WALK_SPEED * 3600) / load) * conveyorFactor;

  const Xmax = stages.length ? Math.min(...stages.map((s) => s.C)) : 0;
  const bottleneck = stages.length ? stages.reduce((a, b) => (b.C < a.C ? b : a)) : null;
  // Cuadrilla definida por la planta (p. ej. 3 puestos fijos + 1 ayudante general): el ayudante
  // cubre pallets, reposición de canastas, viajes al cuarto frío y relevos (carga «support»).
  const crew = layout.site?.crew || null;
  const supportPerKg = crew?.supportLoad && Xmax > 0 ? crew.supportLoad / Xmax : 0;
  const totalLabor = (X) => stages.reduce((a, s) => a + labor(s, X), 0) + X * (transportPerKg + supportPerKg);

  const throughputFor = (n) => {
    if (!stages.length || n <= 0) return 0;
    let lo = 0;
    let hi = Xmax;
    for (let i = 0; i < 50; i++) {
      const mid = (lo + hi) / 2;
      if (totalLabor(mid) <= n) lo = mid;
      else hi = mid;
    }
    return lo;
  };

  const prodArea = layout.objects.filter((o) => groups.some((g) => g.objs.includes(o))).reduce((a, o) => a + o.w * o.d, 0);
  const areaCap = Math.max(2, Math.floor((prodArea * 2.2) / AREA_PER_PERSON));
  const laborAtMax = Number.isFinite(totalLabor(Xmax)) ? Math.ceil(totalLabor(Xmax) - 1e-6) : 1;
  const maxUseful = Math.max(1, Math.min(areaCap, laborAtMax), crew?.recommended || 0);

  const curve = [];
  for (let n = 1; n <= Math.max(maxUseful, 1); n++) curve.push({ n, x: throughputFor(n) });
  const top = curve.length ? curve[curve.length - 1].x : 0;
  const optimal = (curve.find((p) => p.x >= 0.95 * top) || curve[curve.length - 1] || { n: 1 }).n;
  const takt = demandKgH ? curve.find((p) => p.x >= demandKgH)?.n ?? null : null;

  function allocation(n) {
    const X = throughputFor(n);
    const rows = stages.map((s) => ({ ...s, people: labor(s, X), util: s.C > 0 ? X / s.C : 0 }));
    const transport = X * (transportPerKg + supportPerKg);
    return { X, rows, transport, bottleneck: X >= Xmax * 0.999 ? bottleneck : { id: 'mano_obra', name: 'Mano de obra (personal insuficiente)' } };
  }

  return { stages, Xmax, bottleneck, transportPerKg, maxUseful, areaCap, optimal, minForDemand: takt, curve, throughputFor, allocation, load, crew };
}

/**
 * Asigna personas concretas a puestos para la animación: cada persona recibe una etapa
 * (o rol de transporte) según la asignación fraccionaria del modelo.
 */
export function assignWorkers(model, n) {
  const alloc = model.allocation(n);
  const slots = [];
  const items = alloc.rows.filter((r) => r.people > 0).map((r) => ({ id: r.id, want: r.people, got: 0, c: r.c }));
  if (alloc.transport > 0.05) items.push({ id: 'transporte', want: alloc.transport, got: 0, c: null });
  for (let i = 0; i < n; i++) {
    if (!items.length) {
      slots.push({ role: 'apoyo', stage: null });
      continue;
    }
    items.sort((a, b) => b.want - b.got - (a.want - a.got));
    const it = items[0];
    it.got += 1;
    slots.push({ role: it.id === 'transporte' ? 'transporte' : 'operario', stage: it.id === 'transporte' ? null : it.id });
  }
  return { slots, alloc };
}
