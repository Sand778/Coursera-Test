// Generador de rutinas. Es determinista: misma persona, fecha y «sal» dan la misma rutina,
// y cada día evita repetir los ejercicios principales del día de entrenamiento anterior.
import { EJERCICIOS, POR_ID } from './ejercicios.js';
import { OBJETIVOS, tiene, imc, sinSaltos, deISO, masDias, fechaISO } from './cuerpo.js';
import { kcalMet } from './energia.js';

export const ESTILOS = {
  auto: { n: 'Según mis objetivos', d: 'La app elige el formato de cada día' },
  intenso: { n: 'Intenso tipo CrossFit', d: 'AMRAP, EMOM, tabata y contrarreloj' },
  circuito: { n: 'Circuito', d: 'Estaciones con descansos cortos' },
  fuerza: { n: 'Series y descanso', d: 'Pocas repeticiones difíciles, más pausa' },
  suave: { n: 'Suave, sin impacto', d: 'Ritmo cómodo y sin saltos' },
};

const FOCOS = {
  empuje: { n: 'Pecho y brazos', q: { empuje: 3, abdomen: 1, tiron: 1 } },
  tiron: { n: 'Espalda y postura', q: { tiron: 3, abdomen: 1, empuje: 1 } },
  piernas: { n: 'Piernas y glúteos', q: { piernas: 4, abdomen: 1 } },
  abdomen: { n: 'Abdomen y zona media', q: { abdomen: 3, piernas: 1, tiron: 1 } },
  total: { n: 'Cuerpo completo', q: { piernas: 2, empuje: 1, tiron: 1, abdomen: 1 } },
};

// ---- azar reproducible ----
function semilla(txt) {
  let h = 1779033703 ^ txt.length;
  for (let i = 0; i < txt.length; i++) { h = Math.imul(h ^ txt.charCodeAt(i), 3432918353); h = (h << 13) | (h >>> 19); }
  return () => { h = Math.imul(h ^ (h >>> 16), 2246822507); h = Math.imul(h ^ (h >>> 13), 3266489909); h ^= h >>> 16; return (h >>> 0) / 4294967296; };
}
const tope = (x, a, b) => Math.max(a, Math.min(b, x));

// ---- reparto entre fuerza (f), cardio (c) y elasticidad (e) ----
export function reparto(objetivos) {
  const r = { f: 0, c: 0, e: 0 };
  for (const o of objetivos) for (const k of ['f', 'c', 'e']) r[k] += OBJETIVOS[o]?.[k] ?? 0;
  // Varios objetivos de la misma familia no deben aplastar al resto.
  for (const k of ['f', 'c', 'e']) r[k] = Math.sqrt(r[k]);
  const t = r.f + r.c + r.e || 1;
  if (r.f + r.c + r.e === 0) return { f: 0.6, c: 0.4, e: 0 };
  return { f: r.f / t, c: r.c / t, e: r.e / t };
}

export function secuenciaFocos(objetivos) {
  const cuenta = { empuje: 1, piernas: 1, tiron: 1, total: 1, abdomen: 0 };
  for (const o of objetivos) for (const a of OBJETIVOS[o]?.areas ?? []) cuenta[a] += a === 'abdomen' ? 1 : 0.9;
  for (const k in cuenta) cuenta[k] = Math.round(cuenta[k]);
  const sec = [];
  while (Object.values(cuenta).some((x) => x > 0)) {
    const op = Object.keys(cuenta).filter((k) => cuenta[k] > 0 && k !== sec[sec.length - 1]);
    const k = (op.length ? op : Object.keys(cuenta).filter((x) => cuenta[x] > 0)).sort((a, b) => cuenta[b] - cuenta[a])[0];
    sec.push(k); cuenta[k]--;
  }
  if (sec.length > 2 && sec[0] === sec[sec.length - 1]) { const x = sec.pop(); sec.splice(2, 0, x); }
  return sec;
}

// ---- selección ----
function apto(e, p, suave) {
  if (e.salto && (suave || sinSaltos(p))) return false;
  if (e.ev.some((l) => p.limites.includes(l))) return false;
  if (p.alerta && e.met >= 7) return false;
  return e.nv <= p.nivel;
}

function elige(ctx, grupos, cuantos, { evita = new Set(), musculos = [], filtro, fuerte } = {}) {
  const { p, azar, previos, hoy, suave } = ctx;
  const lista = EJERCICIOS.filter((e) => grupos.includes(e.g) && !evita.has(e.id) && apto(e, p, suave) && (!filtro || filtro(e)))
    .map((e) => ({ e, s: azar() + (e.nv === p.nivel ? 0.35 : e.nv === p.nivel - 1 ? 0.15 : 0) + (e.m.slice(0, 2).some((m) => ctx.queridos.has(m)) ? 0.4 : 0)
      + (musculos.length ? e.m.filter((m) => musculos.includes(m)).length * 0.6 : 0) + (fuerte ? (e.met - 4) * 0.09 * p.nivel : 0) - (previos.has(e.id) ? 1.6 : 0) - (hoy.has(e.id) ? 2.5 : 0) }))
    .sort((a, b) => b.s - a.s).slice(0, cuantos).map((x) => x.e);
  return lista;
}

// Toma ejercicios siguiendo las cuotas del foco; rellena con otros grupos si faltan.
function porCuotas(ctx, cuotas, k, opc = {}) {
  const total = Object.values(cuotas).reduce((a, b) => a + b, 0), sal = [], evita = new Set(opc.evita);
  const orden = Object.entries(cuotas).sort((a, b) => b[1] - a[1]);
  const pide = orden.map(([g, q]) => [g, Math.max(1, Math.round((q / total) * k))]);
  for (const [g, q] of pide) for (const e of elige(ctx, [g], Math.min(q, k - sal.length), { ...opc, evita })) { sal.push(e); evita.add(e.id); }
  if (sal.length < k) for (const e of elige(ctx, ['piernas', 'abdomen', 'tiron', 'empuje'], k - sal.length, { ...opc, evita })) { sal.push(e); evita.add(e.id); }
  return intercala(sal);
}
// Evita dos ejercicios seguidos del mismo grupo cuando se puede.
function intercala(l) {
  const q = [...l], r = [];
  while (q.length) { const u = r[r.length - 1]; const i = q.findIndex((e) => !u || e.g !== u.g); r.push(q.splice(i < 0 ? 0 : i, 1)[0]); }
  return r;
}

// ---- repeticiones ----
export function reps(e, p, seg, intensidad = 1) {
  const n = { 1: 0.7, 2: 1, 3: 1.35 }[p.nivel] * (e.nv < p.nivel ? 1.2 : 1);
  const carga = e.carga && imc(p) >= 30 ? 0.8 : 1;
  let r = e.r * n * carga * (p.ajuste ?? 1) * intensidad;
  const caben = (seg * 0.95) / (e.spr * (e.lado ? 2 : 1));
  if (e.u === 'reps') r = Math.min(r, caben);
  return Math.max(3, Math.round(r));
}

const trabajo = (e, p, seg, x = {}) => ({ t: 'trabajo', id: e.id, seg: Math.max(5, r5(seg)), reps: e.u === 'reps' ? reps(e, p, seg, x.int) : 0, ...x });
// Los tiempos se redondean a 5 segundos: nadie quiere sostener algo 41 s.
const r5 = (x) => Math.round(x / 5) * 5;
const pausa = (seg) => ({ t: 'descanso', seg: Math.max(5, r5(seg)) });
const suma = (l) => l.reduce((s, x) => s + x.seg, 0);

// ---- bloques ----
function bloqueFuerza(ctx, seg, foco, intensidad) {
  const { p } = ctx, pura = tiene(p, 'fuerza') || ctx.estilo === 'fuerza';
  const tr = 40, de = pura ? (p.nivel === 1 ? 40 : 35) : 25, slot = tr + de;
  const n = Math.max(4, Math.floor(seg / slot));
  const k = tope(Math.round(n / (pura ? 3.4 : 3)), 2, 8), lista = porCuotas(ctx, FOCOS[foco].q, k, { filtro: (e) => e.u === 'reps' || e.g === 'abdomen' });
  const pasos = [], porEj = Math.floor(n / lista.length); let extra = n - porEj * lista.length;
  for (let i = 0, m; i < lista.length; i += m) {
    m = lista.length - i === 3 ? 3 : 2; // parejas; si sobra uno, el último grupo es un trío
    const par = lista.slice(i, i + m), series = par.map(() => porEj + (extra-- > 0 ? 1 : 0));
    for (let s = 0; s < Math.max(...series); s++) par.forEach((e, j) => { if (s < series[j]) pasos.push(trabajo(e, p, tr, { int: intensidad * (pura ? 0.8 : 1), serie: `${s + 1} de ${series[j]}` }), pausa(de)); });
  }
  pasos.pop(); ajusta(pasos, seg);
  return { n: pura ? 'Fuerza por series' : 'Series de tonificación', d: pura ? 'Baja en 3 segundos y sube con potencia. Si terminas antes, descansa.' : 'Los ejercicios se alternan: mientras un músculo trabaja, el otro descansa.', pasos };
}

function bloqueCircuito(ctx, seg, foco, intensidad) {
  const { p } = ctx, [tr, de] = { 1: [30, 30], 2: [40, 20], 3: [45, 15] }[p.nivel];
  const min = Math.max(3, Math.floor(seg / 60)), k = tope(Math.round(min / 3), 3, 7);
  const cardio = elige(ctx, ['cardio'], Math.ceil(k / 2), { fuerte: !ctx.suave }), evita = new Set(cardio.map((e) => e.id));
  const cuerpo = porCuotas(ctx, FOCOS[foco].q, k - cardio.length, { evita });
  const lista = []; for (let i = 0; i < k; i++) { if (i % 2 === 0) lista.push(cardio.shift() ?? cuerpo.shift()); else lista.push(cuerpo.shift() ?? cardio.shift()); }
  const l = lista.filter(Boolean), pasos = [], vueltas = Math.ceil(min / l.length);
  for (let i = 0; i < min; i++) pasos.push(trabajo(l[i % l.length], p, tr, { int: intensidad, serie: `vuelta ${Math.floor(i / l.length) + 1} de ${vueltas}` }), pausa(de));
  pasos.pop(); ajusta(pasos, seg);
  return { n: `Circuito ${tr}/${de}`, d: `${tr} segundos de trabajo y ${de} de descanso. Mantén un ritmo en el que apenas puedas hablar.`, pasos };
}

function movimientosWod(ctx, foco, k) {
  const cardio = elige(ctx, ['cardio'], Math.max(1, Math.round(k * 0.4)), { fuerte: !ctx.suave });
  const ev = new Set(cardio.map((e) => e.id));
  const cuerpo = porCuotas(ctx, FOCOS[foco].q, k - cardio.length, { evita: ev, filtro: (e) => e.u === 'reps' && e.id !== 'talones' });
  return intercala([...cuerpo, ...cardio]);
}

function wod(ctx, tipo, seg, foco, intensidad) {
  const { p } = ctx, usados = (l) => l.forEach((e) => ctx.hoy.add(e.id));
  const rp = (e, f = 1) => Math.max(4, Math.round(reps(e, p, 60, intensidad) * f));
  if (tipo === 'amrap') {
    const l = movimientosWod(ctx, foco, seg >= 600 ? 4 : 3); usados(l);
    return { n: `AMRAP ${Math.round(seg / 60)} min`, d: 'Repite la lista completa tantas veces como puedas. Anota cada ronda.', pasos: [{ t: 'amrap', seg, lista: l.map((e) => ({ id: e.id, reps: rp(e, 0.75) })) }] };
  }
  if (tipo === 'tiempo') {
    const l = movimientosWod(ctx, foco, 3); usados(l);
    const esc = { 1: [12, 9, 6], 2: [15, 12, 9], 3: [21, 15, 9] }[p.nivel].map((x) => Math.max(4, Math.round(x * intensidad)));
    return { n: `Contrarreloj ${esc.join('-')}`, d: `Haz ${esc.join(', ')} repeticiones de cada ejercicio lo más rápido que puedas con buena técnica. Límite: ${Math.round(seg / 60)} min.`, pasos: [{ t: 'tiempo', seg, rondas: esc, lista: l.map((e) => ({ id: e.id, reps: 0 })) }] };
  }
  if (tipo === 'emom') {
    const min = Math.max(4, Math.round(seg / 60)), l = movimientosWod(ctx, foco, min >= 9 ? 4 : 3); usados(l);
    const pasos = Array.from({ length: min }, (_, i) => { const e = l[i % l.length]; return { t: 'trabajo', id: e.id, seg: 60, emom: true, reps: Math.min(rp(e), Math.max(4, Math.round(40 / (e.spr * (e.lado ? 2 : 1))))), serie: `minuto ${i + 1} de ${min}` }; });
    ajusta(pasos, seg);
    return { n: `EMOM ${min} min`, d: 'Al empezar cada minuto haz las repeticiones. Lo que te sobre del minuto es tu descanso.', pasos };
  }
  // tabata: 8 × 20/10 por pareja de ejercicios
  const nT = Math.max(1, Math.floor((seg + 60) / 300)), agil = (e) => e.u === 'reps' && e.spr * (e.lado ? 2 : 1) <= 3.6, l = [...elige(ctx, ['cardio'], nT, { fuerte: true, filtro: agil }), ...porCuotas(ctx, FOCOS[foco].q, nT, { filtro: agil })]; usados(l);
  const pasos = [];
  for (let i = 0; i < nT; i++) {
    const a = l[i], b = l[nT + i] ?? a;
    for (let j = 0; j < 8; j++) pasos.push(trabajo(j % 2 ? b : a, p, 20, { max: true, serie: `asalto ${j + 1} de 8` }), pausa(10));
    pasos[pasos.length - 1].seg = 60;
  }
  pasos.pop();
  // El tabata dura lo que dura: el tiempo que sobra se usa para practicar la técnica despacio.
  const sobra = Math.round(seg) - suma(pasos);
  if (sobra >= 60) {
    const m = Math.max(1, Math.round(sobra / 50)), pr = [];
    for (let i = 0; i < m; i++) { const x = trabajo(l[i % l.length], p, sobra / m - 10, { serie: 'práctica lenta' }); x.reps = 0; pr.push(x, pausa(10)); }
    ajusta(pr, sobra); pasos.unshift(...pr);
  }
  return { n: nT > 1 ? `Tabata × ${nT}` : 'Tabata', d: '20 segundos a tope y 10 de pausa, ocho veces. Todas las repeticiones que puedas.', pasos };
}

function bloquesIntensos(ctx, seg, foco, intensidad, idx) {
  const orden = [['emom', 'amrap', 'tabata'], ['amrap', 'tabata', 'tiempo'], ['tiempo', 'emom', 'tabata'], ['tabata', 'amrap', 'emom']][idx % 4];
  const r = [];
  const partes = seg <= 780 ? 1 : seg <= 1500 ? 2 : seg <= 2400 ? 3 : 4, min = Math.floor((seg - 60 * (partes - 1)) / partes / 60), cada = min * 60;
  const hueco = partes > 1 ? Math.min(140, Math.floor((seg - cada * partes) / (partes - 1))) : 0; // lo que sobre va a la vuelta a la calma
  for (let i = 0; i < partes; i++) {
    const b = i === 3 ? bloqueFuerza(ctx, cada, foco, intensidad) : wod(ctx, orden[i % 3], cada, foco, intensidad);
    if (i < partes - 1) b.pasos.push(pausa(hueco));
    r.push(b);
  }
  return r;
}

function bloqueElasticidad(ctx, seg, foco, n = 'Elasticidad') {
  const { p } = ctx, mus = { empuje: ['pecho', 'hombros', 'espalda'], tiron: ['espalda', 'lumbar'], piernas: ['isquios', 'cuadriceps', 'gluteos', 'flexcadera', 'aductores'], abdomen: ['flexcadera', 'abdomen'], total: ['isquios', 'pecho', 'flexcadera', 'espalda'] }[foco];
  const cambio = 5, k = tope(Math.floor(seg / 80), 2, 8);
  const l = elige(ctx, n === 'Elasticidad' ? ['estira', 'movilidad'] : ['estira'], k, { musculos: mus }); l.forEach((e) => ctx.hoy.add(e.id));
  const w = l.map((e) => (e.lado ? 1.7 : 1)), tw = w.reduce((a, b) => a + b, 0), util = seg - cambio * (l.length - 1);
  // Varias vueltas antes que pasar mucho más de un minuto en la misma posición.
  const v = Math.max(1, Math.ceil(util / tw / 80)), pasos = [];
  for (let i = 0; i < v; i++) l.forEach((e, j) => pasos.push(trabajo(e, p, (util / tw) * w[j] / v, v > 1 ? { serie: `vuelta ${i + 1} de ${v}` } : {}), pausa(cambio)));
  pasos.pop(); ajusta(pasos, seg);
  return { n, d: 'Llega a una tensión que puedas sostener respirando lento. Nunca dolor.', pasos };
}

function calentamiento(ctx, seg, foco) {
  const k = tope(Math.round(seg / 42), 3, 8), c = 5;
  const pulso = elige(ctx, ['cardio'], 1, { filtro: (e) => ['marcha', 'pasoLateral', 'boxeo'].includes(e.id) });
  const mus = foco === 'piernas' ? ['aductores', 'gluteos', 'flexcadera'] : ['hombros', 'espalda'];
  const l = [...pulso, ...elige(ctx, ['movilidad'], k - 2, { musculos: mus })];
  const fin = elige(ctx, ['piernas'], 1, { filtro: (e) => ['sentadilla', 'puenteGluteo', 'sumo'].includes(e.id) }); l.push(...fin);
  const pasos = []; l.forEach((e) => { const s = trabajo(e, ctx.p, (seg - c * (l.length - 1)) / l.length, { int: 0.7 }); s.reps = 0; pasos.push(s, pausa(c)); }); pasos.pop();
  ajusta(pasos, seg);
  return { n: 'Calentamiento', d: 'Empieza suave. Al terminar deberías respirar un poco más rápido.', pasos };
}

// Reparte la diferencia para que el bloque dure exactamente `seg`.
function ajusta(pasos, seg) {
  const cand = pasos.filter((x) => x.t === 'descanso' && x.seg >= 15), l = cand.length ? cand : pasos.filter((x) => x.t === 'trabajo');
  if (l.length) reparteDif(l, r5(seg) - suma(pasos));
}
function reparteDif(l, dif) {
  const s = Math.sign(dif) * 5; let faltan = Math.round(Math.abs(dif) / 5), n = 0;
  while (faltan > 0 && n < 5000) { const x = l[n++ % l.length]; if (x.seg + s >= 5) { x.seg += s; faltan--; } }
}

// ---- rutina de una sesión ----
export function genera({ p, fecha, turno = 'manana', mins, estilo, idx = 0, previos = new Set(), hoy = new Set(), sal = 0, ligero = false }) {
  const est = estilo ?? p.estilo, T = mins * 60;
  const azar = semilla([fecha, turno, sal, est, mins, p.nivel, [...p.objetivos].sort().join()].join('|'));
  const queridos = new Set(p.objetivos.flatMap((o) => OBJETIVOS[o]?.m ?? []));
  const ctx = { p, azar, previos, hoy: new Set(hoy), queridos, estilo: est, suave: est === 'suave' };
  const sec = secuenciaFocos(p.objetivos), foco = sec[((idx % sec.length) + sec.length) % sec.length];
  const intensidad = ligero ? 0.75 : 1;
  let r = reparto(p.objetivos);
  // Con dos sesiones al día: la mañana activa y moviliza, la tarde va a la fuerza y a estirar.
  if (p.turno === 'ambos') {
    const k = turno === 'manana' ? { f: 0.55, c: 1.6, e: 1 } : { f: 1.6, c: 0.55, e: 1 };
    const s = r.f * k.f + r.c * k.c + r.e * k.e; r = { f: r.f * k.f / s, c: r.c * k.c / s, e: r.e * k.e / s };
  }
  if (est === 'intenso') { const x = r.f + r.c || 0.7; r = { f: 0, c: 0, e: Math.min(r.e, 0.3), w: x }; const s = r.e + r.w; r.w /= s; r.e /= s; }
  if (est === 'fuerza') { r.f += r.c * 0.8 || (r.f ? 0 : 0.6); r.c *= 0.2; }
  if (est === 'circuito') { r.c += r.f * 0.8 || (r.c ? 0 : 0.6); r.f *= 0.2; }
  if (est === 'suave') { r.e += 0.35; }

  const soloE = !r.w && r.f + r.c < 0.12;
  const cal = r5(tope(T * 0.15, 120, 420)), enf = soloE ? 0 : r5(tope(T * (r.e > 0.2 ? 0.08 : 0.12), 100, 420));
  let libre = T - cal - enf;
  const partes = Object.entries(r).filter(([, v]) => v > 0), tot = partes.reduce((s, [, v]) => s + v, 0);
  let q = Object.fromEntries(partes.map(([k, v]) => [k, (v / tot) * libre]));
  // Un bloque de menos de 4 minutos no aporta: su tiempo pasa al más grande.
  for (;;) {
    const ks = Object.keys(q); if (ks.length < 2) break;
    const min = ks.reduce((a, b) => (q[a] <= q[b] ? a : b)); if (q[min] >= 230) break;
    const max = ks.reduce((a, b) => (q[a] >= q[b] ? a : b)); q[max] += q[min]; delete q[min];
  }
  const bloques = [calentamiento(ctx, cal, foco)];
  const quedan = Object.keys(q).length - 1, hueco = 45;
  const seg = (k) => r5(q[k] - (quedan * hueco) / Object.keys(q).length);
  const cuerpo = [];
  if (q.w) cuerpo.push(...bloquesIntensos(ctx, seg('w'), foco, intensidad, idx + sal));
  if (q.f) { const b = bloqueFuerza(ctx, seg('f'), foco, intensidad); b.pasos.forEach((x) => x.id && ctx.hoy.add(x.id)); cuerpo.push(b); }
  if (q.c) cuerpo.push(bloqueCircuito(ctx, seg('c'), foco, intensidad));
  if (q.e) cuerpo.push(bloqueElasticidad(ctx, seg('e'), foco));
  cuerpo.slice(0, -1).forEach((b) => { if (b.pasos[b.pasos.length - 1].t !== 'descanso') b.pasos.push(pausa(hueco)); });
  bloques.push(...cuerpo);
  if (enf) bloques.push(bloqueElasticidad(ctx, enf, foco, 'Vuelta a la calma'));
  // cuadre final al minuto pedido
  const dif = T - bloques.reduce((s, b) => s + suma(b.pasos), 0);
  if (dif) reparteDif(bloques[bloques.length - 1].pasos.filter((x) => x.t === 'trabajo'), dif);

  const principales = [...new Set(cuerpo.flatMap((b) => b.pasos.flatMap((x) => (x.lista ? x.lista.map((y) => y.id) : x.id ? [x.id] : []))))];
  const plan = {
    fecha, turno, mins, estilo: est, foco, ligero, bloques, principales,
    titulo: soloE ? 'Elasticidad y movilidad' : FOCOS[foco].n,
    musculos: musculosDe(principales),
  };
  plan.kcal = Math.round(kcalPlan(plan, p.pesoKg));
  return plan;
}

function musculosDe(ids) {
  const c = {}; for (const id of ids) POR_ID[id].m.slice(0, 3).forEach((m, i) => { c[m] = (c[m] ?? 0) + 3 - i; });
  return Object.entries(c).sort((a, b) => b[1] - a[1]).slice(0, 5).map(([m]) => m);
}

export const kcalPaso = (x, kg) => {
  if (x.t === 'descanso') return kcalMet(1.8, kg, x.seg);
  if (x.lista) return kcalMet(x.lista.reduce((s, y) => s + POR_ID[y.id].met, 0) / x.lista.length * 0.95, kg, x.seg);
  return kcalMet(x.emom ? POR_ID[x.id].met * 0.8 : POR_ID[x.id].met, kg, x.seg);
};
const kcalPlan = (pl, kg) => pl.bloques.reduce((s, b) => s + b.pasos.reduce((a, x) => a + kcalPaso(x, kg), 0), 0);

// ---- semana ----
const EPOCA = '2024-01-01'; // lunes
const diasEntre = (a, b) => Math.round((deISO(b) - deISO(a)) / 864e5);
export const lunesDe = (f) => masDias(f, -((deISO(f).getDay() + 6) % 7));

function indice(p, fecha) {
  const d = diasEntre(EPOCA, fecha), sem = Math.floor(d / 7), dia = ((d % 7) + 7) % 7;
  const orden = p.dias.map((x) => (x + 6) % 7).sort((a, b) => a - b);
  return sem * orden.length + orden.filter((x) => x < dia).length;
}

// ajustes: { 'fecha|turno': { mins, estilo, sal } } para cambiar solo un día.
export function semana(p, lunes, ajustes = {}) {
  const turnos = p.turno === 'ambos' ? ['manana', 'tarde'] : [p.turno];
  let previos = new Set(); const dias = [];
  // Arranca una semana antes para que el lunes tampoco repita lo del último entrenamiento.
  for (let i = -7; i < 7; i++) {
    const fecha = masDias(lunes, i);
    if (!p.dias.includes(deISO(fecha).getDay())) { if (i >= 0) dias.push({ fecha, sesiones: [] }); continue; }
    const n = indice(p, fecha), hoy = new Set(), sesiones = [];
    const ligero = p.dias.length >= 6 && n % 4 === 3; // con 6-7 días, uno de cada cuatro baja la carga
    turnos.forEach((turno, j) => {
      const a = ajustes[`${fecha}|${turno}`] ?? {};
      const s = genera({ p, fecha, turno, mins: a.mins ?? (turno === 'tarde' ? p.minTarde : p.minManana), estilo: a.estilo, sal: a.sal ?? 0, idx: n * turnos.length + j, previos, hoy, ligero });
      s.principales.forEach((id) => hoy.add(id)); sesiones.push(s);
    });
    previos = hoy;
    if (i >= 0) dias.push({ fecha, sesiones });
  }
  return dias;
}

export const sesionExtra = (p, fecha, sal = 0) => genera({ p: { ...p, objetivos: ['elasticidad'], turno: 'manana' }, fecha, mins: 10, estilo: 'suave', sal, idx: diasEntre(EPOCA, fecha) });

export function progresoSemana(p, hoy = fechaISO(), historial = []) {
  const l = lunesDe(hoy), fin = masDias(l, 7);
  return historial.filter((h) => h.fecha >= l && h.fecha < fin);
}

// Cambios puntuales de la persona: { idOriginal: idNuevo }. Recalcula repeticiones y calorías.
export function sustituye(plan, sw, p) {
  if (!sw || !Object.keys(sw).length) return plan;
  const de = (id) => { let x = id, n = 0; while (sw[x] && POR_ID[sw[x]] && n++ < 6) x = sw[x]; return x; };
  for (const b of plan.bloques) for (const x of b.pasos) {
    if (x.lista) x.lista = x.lista.map((y) => { const id = de(y.id); return id === y.id ? y : { id, reps: x.rondas ? 0 : Math.max(4, Math.round(reps(POR_ID[id], p, 60) * 0.75)) }; });
    else if (x.id) { const id = de(x.id); if (id !== x.id) { x.id = id; const e = POR_ID[id]; x.reps = e.u === 'reps' && b.n !== 'Calentamiento' ? reps(e, p, x.emom ? 40 : x.seg) : 0; } }
  }
  plan.principales = plan.principales.map(de); plan.musculos = musculosDe(plan.principales); plan.kcal = Math.round(kcalPlan(plan, p.pesoKg));
  return plan;
}

// Días de plan seguidos con actividad. Los días de descanso no rompen la racha.
export function racha(historial, dias, hoy) {
  const con = new Set(historial.map((h) => h.fecha)); if (!con.size) return 0;
  const primero = [...con].sort()[0]; let n = 0;
  for (let f = hoy; f >= primero; f = masDias(f, -1)) { if (con.has(f)) n++; else if (f !== hoy && dias.includes(deISO(f).getDay())) break; }
  return n;
}
