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
