// Utilidades geométricas 2D (planta vista desde arriba). Coordenadas en metros:
// x = ancho (oeste→este), z = profundidad (norte→sur). Cada objeto tiene centro (x, z),
// dimensiones (w a lo largo de x, d a lo largo de z) y rotación rotY en grados.

import { getType } from '../core/catalog.js';

// Recintos (cortina PVC, cuarto frío) que pueden contener otros equipos sin que cuente como solape.
const isContainer = (o) => !!getType(o.type).container;
function contains(outer, inner, tol = 0.05) {
  return inner.x0 >= outer.x0 - tol && inner.x1 <= outer.x1 + tol && inner.z0 >= outer.z0 - tol && inner.z1 <= outer.z1 + tol;
}
// Elementos a ras de piso (mangueras, pediluvio) se pueden pisar: no cuentan como solape.
const isFlat = (o) => (o.h ?? 1) <= 0.1;
/** true si a y b se pueden superponer: uno es un recinto que contiene al otro o uno es plano. */
export function nested(a, b, fa = footprint(a), fb = footprint(b)) {
  return isFlat(a) || isFlat(b) || (isContainer(a) && contains(fa, fb)) || (isContainer(b) && contains(fb, fa));
}

export function footprint(o) {
  const a = ((((o.rotY || 0) % 360) + 360) % 360) * (Math.PI / 180);
  const c = Math.abs(Math.cos(a));
  const s = Math.abs(Math.sin(a));
  const fw = o.w * c + o.d * s;
  const fd = o.w * s + o.d * c;
  return { x0: o.x - fw / 2, x1: o.x + fw / 2, z0: o.z - fd / 2, z1: o.z + fd / 2, w: fw, d: fd };
}

export function rectOverlap(a, b, pad = 0) {
  const ox = Math.min(a.x1 + pad, b.x1 + pad) - Math.max(a.x0 - pad, b.x0 - pad);
  const oz = Math.min(a.z1 + pad, b.z1 + pad) - Math.max(a.z0 - pad, b.z0 - pad);
  return ox > 0 && oz > 0 ? { ox, oz, area: ox * oz } : null;
}

export function rectsIntersect(a, b, pad = 0) {
  return a.x0 - pad < b.x1 && a.x1 + pad > b.x0 && a.z0 - pad < b.z1 && a.z1 + pad > b.z0;
}

export function dist(a, b) {
  return Math.hypot(a.x - b.x, a.z - b.z);
}

export function manhattan(a, b) {
  return Math.abs(a.x - b.x) + Math.abs(a.z - b.z);
}

export function centroid(objs) {
  if (!objs.length) return null;
  let sx = 0;
  let sz = 0;
  let sa = 0;
  for (const o of objs) {
    const a = Math.max(0.1, o.w * o.d);
    sx += o.x * a;
    sz += o.z * a;
    sa += a;
  }
  return { x: sx / sa, z: sz / sa };
}

export function boundsOf(objs) {
  let x0 = Infinity;
  let x1 = -Infinity;
  let z0 = Infinity;
  let z1 = -Infinity;
  for (const o of objs) {
    const f = footprint(o);
    x0 = Math.min(x0, f.x0);
    x1 = Math.max(x1, f.x1);
    z0 = Math.min(z0, f.z0);
    z1 = Math.max(z1, f.z1);
  }
  return { x0, x1, z0, z1, w: x1 - x0, d: z1 - z0, cx: (x0 + x1) / 2, cz: (z0 + z1) / 2 };
}

function ccw(a, b, c) {
  return (c.z - a.z) * (b.x - a.x) > (b.z - a.z) * (c.x - a.x);
}
export function segmentsCross(p1, p2, p3, p4) {
  return ccw(p1, p3, p4) !== ccw(p2, p3, p4) && ccw(p1, p2, p3) !== ccw(p1, p2, p4);
}

export const snap = (v, step = 0.25) => Math.round(v / step) * step;
export const snapAngle = (deg, step = 90) => ((Math.round(deg / step) * step) % 360 + 360) % 360;
export const clamp = (v, a, b) => Math.max(a, Math.min(b, v));

/** Mantiene el objeto dentro del terreno con un margen. */
export function clampInside(o, site, margin = 0.3) {
  const f = footprint(o);
  const hw = f.w / 2;
  const hd = f.d / 2;
  o.x = clamp(o.x, margin + hw, Math.max(margin + hw, site.width - margin - hw));
  o.z = clamp(o.z, margin + hd, Math.max(margin + hd, site.depth - margin - hd));
}

/**
 * Separa objetos superpuestos moviéndolos lo mínimo necesario (vector de traslación mínima).
 * Los objetos con fixed=true no se mueven. Devuelve el número de solapes restantes.
 */
export function resolveOverlaps(objs, site, { gap = 0.4, iterations = 300, margin = 0.3, keepOut = [] } = {}) {
  const movable = (o) => !o.fixed && !o._lock;
  for (let it = 0; it < iterations; it++) {
    let moved = false;
    for (let i = 0; i < objs.length; i++) {
      for (let j = i + 1; j < objs.length; j++) {
        const a = objs[i];
        const b = objs[j];
        if (a.y > 0.05 || b.y > 0.05) continue; // objetos apilados/colgados
        const fa = footprint(a);
        const fb = footprint(b);
        const ov = rectOverlap(fa, fb, gap / 2);
        if (!ov || nested(a, b, fa, fb)) continue;
        const ma = movable(a);
        const mb = movable(b);
        if (!ma && !mb) continue;
        const pushX = ov.ox < ov.oz;
        const amount = (pushX ? ov.ox : ov.oz) + 0.01;
        const dirA = pushX ? Math.sign(a.x - b.x || (i % 2 ? 1 : -1)) : Math.sign(a.z - b.z || (j % 2 ? 1 : -1));
        const share = ma && mb ? 0.5 : 1;
        if (ma) {
          if (pushX) a.x += dirA * amount * share;
          else a.z += dirA * amount * share;
          clampInside(a, site, margin);
        }
        if (mb) {
          if (pushX) b.x -= dirA * amount * share;
          else b.z -= dirA * amount * share;
          clampInside(b, site, margin);
        }
        moved = true;
      }
    }
    // zonas prohibidas (pasillos)
    for (const zoneRect of keepOut) {
      for (const o of objs) {
        if (!movable(o) || o.y > 0.05) continue;
        const f = footprint(o);
        const ov = rectOverlap(f, zoneRect);
        if (!ov) continue;
        if (zoneRect.axis === 'x') {
          const up = o.z < (zoneRect.z0 + zoneRect.z1) / 2;
          o.z += up ? -(f.z1 - zoneRect.z0 + 0.05) : zoneRect.z1 - f.z0 + 0.05;
        } else if (zoneRect.axis === 'z') {
          const left = o.x < (zoneRect.x0 + zoneRect.x1) / 2;
          o.x += left ? -(f.x1 - zoneRect.x0 + 0.05) : zoneRect.x1 - f.x0 + 0.05;
        } else {
          // obstáculo genérico: salir por el lado más cercano que quede dentro de la planta
          const W = site.width;
          const D = site.depth;
          const opts = [
            { ax: 'x', d: -(f.x1 - zoneRect.x0 + 0.05) },
            { ax: 'x', d: zoneRect.x1 - f.x0 + 0.05 },
            { ax: 'z', d: -(f.z1 - zoneRect.z0 + 0.05) },
            { ax: 'z', d: zoneRect.z1 - f.z0 + 0.05 }
          ].filter((m) => (m.ax === 'x' ? f.x0 + m.d >= margin - 0.01 && f.x1 + m.d <= W - margin + 0.01 : f.z0 + m.d >= margin - 0.01 && f.z1 + m.d <= D - margin + 0.01));
          const best = (opts.length ? opts : [{ ax: 'x', d: o.x < (zoneRect.x0 + zoneRect.x1) / 2 ? -(f.x1 - zoneRect.x0 + 0.05) : zoneRect.x1 - f.x0 + 0.05 }]).sort((a, b) => Math.abs(a.d) - Math.abs(b.d))[0];
          if (best.ax === 'x') o.x += best.d;
          else o.z += best.d;
        }
        clampInside(o, site, margin);
        moved = true;
      }
    }
    if (!moved) break;
  }
  return countOverlaps(objs, 0);
}

export function countOverlaps(objs, pad = 0) {
  let n = 0;
  const pairs = [];
  for (let i = 0; i < objs.length; i++) {
    if (objs[i].y > 0.05) continue;
    const fa = footprint(objs[i]);
    for (let j = i + 1; j < objs.length; j++) {
      if (objs[j].y > 0.05) continue;
      const fb = footprint(objs[j]);
      const ov = rectOverlap(fa, fb, pad);
      if (ov && ov.area > 0.04 && !nested(objs[i], objs[j], fa, fb)) {
        n++;
        pairs.push([objs[i], objs[j]]);
      }
    }
  }
  countOverlaps.lastPairs = pairs;
  return n;
}

/** Convierte un rectángulo libre de la planta en coordenadas para un objeto. */
export function placeAt(o, x0, z0) {
  const f = footprint(o);
  o.x = x0 + f.w / 2;
  o.z = z0 + f.d / 2;
}

// ---------- Elementos con tubería (lavamanos, fuentes de agua) ----------

/** Segmentos de muro de la planta (muros reales o, si no hay, el perímetro). */
function wallSegments(site) {
  if (site.walls?.length) return site.walls.map((w) => ({ a: w.a, b: w.b, t: w.t || (w.kind === 'exterior' ? 0.2 : 0.15), openings: w.openings || [] }));
  const W = site.width;
  const D = site.depth;
  return [
    { a: [0, 0], b: [W, 0], t: 0, openings: [] },
    { a: [W, 0], b: [W, D], t: 0, openings: [] },
    { a: [W, D], b: [0, D], t: 0, openings: [] },
    { a: [0, D], b: [0, 0], t: 0, openings: [] }
  ];
}

/**
 * Pega un objeto a la pared más cercana, con la espalda contra el muro y el frente hacia el
 * local (no lo pone frente a puertas). Devuelve { x, z, rotY, dist } o null si no hay muro cerca.
 */
export function snapToWall(o, site, maxDist = 3) {
  let best = null;
  for (const sg of wallSegments(site)) {
    const ax = sg.a[0];
    const az = sg.a[1];
    const dx = sg.b[0] - ax;
    const dz = sg.b[1] - az;
    const len = Math.hypot(dx, dz);
    if (len < 0.3) continue;
    const ux = dx / len;
    const uz = dz / len;
    let s = (o.x - ax) * ux + (o.z - az) * uz;
    const half = o.w / 2 + 0.02;
    if (len < 2 * half) continue;
    s = Math.min(Math.max(s, half), len - half);
    // no tapar puertas ni vanos de paso
    for (const op of sg.openings) {
      if (op.sill > 0.5) continue;
      const a0 = op.at - half;
      const a1 = op.at + op.w + half;
      if (s > a0 && s < a1) s = s - a0 < a1 - s ? a0 : a1;
    }
    if (s < half || s > len - half) continue;
    const px = ax + ux * s;
    const pz = az + uz * s;
    let nx = -uz;
    let nz = ux;
    if ((o.x - px) * nx + (o.z - pz) * nz < 0) {
      nx = -nx;
      nz = -nz;
    }
    const dist = Math.abs((o.x - px) * nx + (o.z - pz) * nz) + Math.abs((o.x - px) * ux + (o.z - pz) * uz) * 0.5;
    if (dist > maxDist) continue;
    if (!best || dist < best.dist) {
      const off = sg.t / 2 + o.d / 2 + 0.02;
      const rot = (((Math.atan2(-nx, nz) * 180) / Math.PI) % 360 + 360) % 360;
      best = { x: Math.round((px + nx * off) * 100) / 100, z: Math.round((pz + nz * off) * 100) / 100, rotY: Math.round(rot), dist };
    }
  }
  return best;
}

/** Espacio reservado de un elemento con tubería: su huella más el espacio libre para usarlo. */
export function reservedZone(o, clearance = 0.6) {
  const f = footprint(o);
  return { x0: f.x0 - clearance, x1: f.x1 + clearance, z0: f.z0 - clearance, z1: f.z1 + clearance, label: `Espacio de ${o.name}`, ownerId: o.id };
}

/** Saca un objeto de las zonas reservadas moviéndolo lo mínimo (sin salirse de bounds). */
export function pushOutOfZones(o, zones, bounds = null) {
  let moved = false;
  for (let it = 0; it < 6; it++) {
    const f = footprint(o);
    const z = zones.find((r) => r.ownerId !== o.id && rectOverlap(f, r));
    if (!z) break;
    const opts = [
      { ax: 'x', d: -(f.x1 - z.x0 + 0.05) },
      { ax: 'x', d: z.x1 - f.x0 + 0.05 },
      { ax: 'z', d: -(f.z1 - z.z0 + 0.05) },
      { ax: 'z', d: z.z1 - f.z0 + 0.05 }
    ].filter((m) => {
      if (!bounds) return true;
      return m.ax === 'x' ? f.x0 + m.d >= bounds.x0 && f.x1 + m.d <= bounds.x1 : f.z0 + m.d >= bounds.z0 && f.z1 + m.d <= bounds.z1;
    });
    if (!opts.length) break;
    const m = opts.sort((a, b) => Math.abs(a.d) - Math.abs(b.d))[0];
    if (m.ax === 'x') o.x += m.d;
    else o.z += m.d;
    moved = true;
  }
  return moved;
}
