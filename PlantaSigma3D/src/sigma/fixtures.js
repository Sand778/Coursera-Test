// Ubicación de elementos con tubería (lavamanos, fuentes de agua) en las paredes: cada
// recomendación puede traer varias ubicaciones posibles en pared (slots) y los puestos de
// trabajo a los que sirve; a partir de cierto belt se elige la que deja el agua más cerca de
// quienes la usan, sin chocar con equipos.

import { footprint, rectOverlap, manhattan } from './geometry.js';

/** Metros que caminan en total los puestos servidos hasta un punto de agua. */
export function serveDistance(pos, serves = []) {
  return serves.reduce((a, s) => a + manhattan(pos, s), 0);
}

/**
 * Elige la mejor ubicación en pared de una recomendación. Devuelve { x, z, rotY, label, dist, base, tried }.
 * fixed: objetos que no se mueven (equipos), para descartar ubicaciones que chocan.
 */
export function bestSlot(rec, fixed = []) {
  const first = { x: rec.x, z: rec.z, rotY: rec.rotY || 0, label: rec.slotLabel || 'ubicación inicial' };
  const slots = [first, ...(rec.slots || [])];
  const ok = (s) => {
    const f = footprint({ x: s.x, z: s.z, w: rec.w ?? 0.6, d: rec.d ?? 0.45, rotY: s.rotY || 0 });
    return !fixed.some((o) => (o.y || 0) < 0.6 && rectOverlap(f, footprint(o)));
  };
  const scored = slots.filter(ok).map((s) => ({ ...s, dist: serveDistance(s, rec.serves) }));
  if (!scored.length) return { ...first, dist: serveDistance(first, rec.serves), base: serveDistance(first, rec.serves), tried: slots.length };
  scored.sort((a, b) => a.dist - b.dist);
  return { ...scored[0], base: serveDistance(first, rec.serves), tried: slots.length };
}
