// Análisis local (sin internet ni clave de API):
//  - Planos/croquis: detecta la nave y los recintos/equipos dibujados (regiones cerradas o
//    rellenas) y los convierte en objetos con posición y medidas en metros.
//  - Descripción en texto: "hay 2 despulpadoras, 3 tanques y una secadora" → objetos
//    ubicados de forma realista (como suele estar una planta sin optimizar).
// Las fotografías de procesos requieren el análisis con IA (Claude).

import { TYPES, getType, makeObject, norm, findTypeInText, stageById } from '../core/catalog.js';
import { wordsToNumbers } from '../prod/production.js';
import { resolveOverlaps } from '../sigma/geometry.js';

export async function analyzeFloorPlan(bitmap, site) {
  const maxW = 260;
  const scale = Math.min(1, maxW / Math.max(bitmap.width, bitmap.height));
  const W = Math.max(20, Math.round(bitmap.width * scale));
  const H = Math.max(20, Math.round(bitmap.height * scale));
  const c = document.createElement('canvas');
  c.width = W;
  c.height = H;
  const g = c.getContext('2d', { willReadFrequently: true });
  g.drawImage(bitmap, 0, 0, W, H);
  const { data } = g.getImageData(0, 0, W, H);
  const N = W * H;
  const lum = new Float32Array(N);
  const sat = new Float32Array(N);
  let sumL = 0;
  for (let i = 0; i < N; i++) {
    const r = data[i * 4] / 255;
    const gg = data[i * 4 + 1] / 255;
    const b = data[i * 4 + 2] / 255;
    const mx = Math.max(r, gg, b);
    const mn = Math.min(r, gg, b);
    lum[i] = 0.299 * r + 0.587 * gg + 0.114 * b;
    sat[i] = mx > 0 ? (mx - mn) / mx : 0;
    sumL += lum[i];
  }
  // ¿plano (fondo claro dominante) o fotografía?
  const hist = new Array(10).fill(0);
  for (let i = 0; i < N; i++) hist[Math.min(9, Math.floor(lum[i] * 10))]++;
  const brightShare = (hist[8] + hist[9]) / N;
  const meanL = sumL / N;
  let variance = 0;
  for (let i = 0; i < N; i++) variance += (lum[i] - meanL) ** 2;
  variance /= N;
  const looksLikePlan = brightShare > 0.45;
  if (!looksLikePlan) return { isPhoto: true, objects: [], site, notes: ['La imagen parece una fotografía. Para reconocer equipos en fotos use el análisis con IA (Claude) o describa la planta con texto.'] };

  // fondo = color claro más común
  const bg = 0.5 + 0.1 * (hist.indexOf(Math.max(...hist)) + 0.5) - 0.5;
  const bgL = Math.max(0.7, bg);
  const ink = new Uint8Array(N); // líneas y rellenos
  for (let i = 0; i < N; i++) ink[i] = lum[i] < bgL - 0.18 || sat[i] > 0.28 ? 1 : 0;
  // cerrar pequeños huecos de las líneas (dilatación 1 px)
  const ink2 = new Uint8Array(N);
  for (let y = 0; y < H; y++)
    for (let x = 0; x < W; x++) {
      let v = 0;
      for (let dy = -1; dy <= 1 && !v; dy++)
        for (let dx = -1; dx <= 1; dx++) {
          const xx = x + dx;
          const yy = y + dy;
          if (xx >= 0 && yy >= 0 && xx < W && yy < H && ink[yy * W + xx]) {
            v = 1;
            break;
          }
        }
      ink2[y * W + x] = v;
    }

  const label = new Int32Array(N).fill(-1);
  const comps = [];
  const flood = (start, isInk) => {
    const id = comps.length;
    const stack = [start];
    label[start] = id;
    let x0 = W;
    let x1 = 0;
    let y0 = H;
    let y1 = 0;
    let area = 0;
    let border = false;
    let sr = 0;
    let sg = 0;
    let sb = 0;
    while (stack.length) {
      const p = stack.pop();
      const x = p % W;
      const y = (p - x) / W;
      area++;
      sr += data[p * 4];
      sg += data[p * 4 + 1];
      sb += data[p * 4 + 2];
      if (x < x0) x0 = x;
      if (x > x1) x1 = x;
      if (y < y0) y0 = y;
      if (y > y1) y1 = y;
      if (x === 0 || y === 0 || x === W - 1 || y === H - 1) border = true;
      const nb = [p - 1, p + 1, p - W, p + W];
      if (x === 0) nb[0] = -1;
      if (x === W - 1) nb[1] = -1;
      for (const q of nb) if (q >= 0 && q < N && label[q] === -1 && ink2[q] === (isInk ? 1 : 0)) {
        label[q] = id;
        stack.push(q);
      }
    }
    comps.push({ id, isInk, x0, x1, y0, y1, area, border, color: [sr / area, sg / area, sb / area] });
  };
  for (let i = 0; i < N; i++) if (label[i] === -1) flood(i, ink2[i] === 1);

  const inkComps = comps.filter((k) => k.isInk);
  if (!inkComps.length) return { isPhoto: false, objects: [], site, notes: ['No se detectaron líneas ni recintos en el plano.'] };
  // nave = componente de tinta más grande (muros exteriores)
  const walls = inkComps.reduce((a, b) => ((b.x1 - b.x0) * (b.y1 - b.y0) > (a.x1 - a.x0) * (a.y1 - a.y0) ? b : a));
  const bx0 = walls.x0;
  const by0 = walls.y0;
  const bw = Math.max(1, walls.x1 - walls.x0);
  const bh = Math.max(1, walls.y1 - walls.y0);
  const S = { ...site };
  if (!S.width || !S.depth) {
    S.width = 40;
    S.depth = Math.round((40 * bh) / bw);
  }
  const mx = S.width / bw;
  const mz = S.depth / bh;
  const inside = (k) => k.x0 >= bx0 && k.x1 <= walls.x1 && k.y0 >= by0 && k.y1 <= walls.y1;
  const floorArea = bw * bh;
  const cand = [];
  // regiones cerradas (recintos/equipos dibujados con contorno)
  const holes = comps.filter((k) => !k.isInk && !k.border && inside(k));
  const mainFloor = holes.reduce((a, b) => (b.area > (a?.area || 0) ? b : a), null);
  for (const k of holes) {
    if (k === mainFloor) continue;
    const frac = k.area / floorArea;
    if (frac < 0.0015 || frac > 0.3) continue;
    cand.push({ ...k, kind: 'contorno' });
  }
  // bloques rellenos (equipos dibujados sólidos)
  for (const k of inkComps) {
    if (k === walls) continue;
    const bbA = (k.x1 - k.x0 + 1) * (k.y1 - k.y0 + 1);
    const fill = k.area / bbA;
    const frac = bbA / floorArea;
    if (fill > 0.55 && frac > 0.0015 && frac < 0.3 && inside(k)) cand.push({ ...k, kind: 'relleno' });
  }
  const objects = cand.slice(0, 80).map((k, i) => {
    const w = Math.max(0.4, (k.x1 - k.x0 + 1) * mx);
    const d = Math.max(0.4, (k.y1 - k.y0 + 1) * mz);
    const x = ((k.x0 + k.x1) / 2 - bx0) * mx;
    const z = ((k.y0 + k.y1) / 2 - by0) * mz;
    const area = w * d;
    const room = area > 9;
    const [r, gg, b] = k.color;
    const hex = k.kind === 'relleno' ? `#${[r, gg, b].map((v) => Math.round(v).toString(16).padStart(2, '0')).join('')}` : null;
    return makeObject('generico', {
      name: room ? `Recinto detectado ${i + 1}` : `Equipo detectado ${i + 1}`,
      x: Math.round(x * 4) / 4,
      z: Math.round(z * 4) / 4,
      w: Math.round(w * 4) / 4,
      d: Math.round(d * 4) / 4,
      h: room ? 2.8 : 1.6,
      color: hex,
      source: 'plano',
      confidence: 0.5,
      notes: 'Detectado automáticamente en el plano: asigne el tipo correcto en Propiedades.'
    });
  });
  return { isPhoto: false, objects, site: S, notes: [`Se detectaron ${objects.length} elementos en el plano. Revise y asigne el tipo de cada uno (panel Propiedades) para que la optimización sea precisa.`] };
}

/** Extrae equipos y cantidades de una descripción en texto. */
export function parsePlantDescription(text) {
  const t = wordsToNumbers(text);
  const parts = t.split(/,|;|\.\s|\sy\s|\so\s|\n/).map((s) => s.trim()).filter(Boolean);
  const out = new Map();
  for (const p of parts) {
    const type = findTypeInText(p);
    if (!type) continue;
    const m = p.match(/(\d+)\s+[a-z]/);
    const n = m ? Math.min(30, parseInt(m[1], 10)) : 1;
    out.set(type.id, (out.get(type.id) || 0) + n);
  }
  return [...out.entries()].map(([type, count]) => ({ type, count }));
}

/** Genera una planta "tal como está" (sin optimizar) a partir de cantidades de equipos. */
export function layoutFromCounts(counts, site) {
  let seed = 42;
  const rnd = () => ((seed = (seed * 16807) % 2147483647) / 2147483647);
  const objs = [];
  const W = site.width;
  const D = site.depth;
  for (const { type, count } of counts) {
    const t = getType(type);
    const order = stageById[t.zone]?.order;
    for (let i = 0; i < count; i++) {
      // las etapas quedan aproximadamente en su orden, con desorden realista
      const bx = order ? (order / 13) * W : rnd() * W;
      const x = Math.max(1, Math.min(W - 1, bx + (rnd() - 0.5) * W * 0.35));
      const z = 1 + rnd() * (D - 2);
      objs.push(makeObject(type, { x, z, rotY: rnd() < 0.2 ? Math.round(rnd() * 60) : rnd() < 0.5 ? 90 : 0, name: count > 1 ? `${t.name} ${i + 1}` : t.name, source: 'descripcion' }));
    }
  }
  resolveOverlaps(objs, site, { gap: 0.3, iterations: 200, margin: 0.4 });
  return objs;
}

export function catalogSummary() {
  return TYPES.map((t) => `${t.icon} ${t.name}`).join(', ');
}

export function normalizeText(s) {
  return norm(s);
}
