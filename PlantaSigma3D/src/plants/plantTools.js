// Herramientas para las plantas reales modeladas desde fotos: carga inicial, calibración con
// medidas reales, fotos (incluidas y agregadas por el usuario), recomendaciones y actualización.

import { store } from '../core/store.js';
import * as P from '../core/projects.js';
import { getType, uid } from '../core/catalog.js';
import { applyPlantConfig } from './config.js';
import { bestSlot } from '../sigma/fixtures.js';
import { deepClone } from '../core/state.js';
import { BUILTIN_PLANTS, builtinById, buildPlant } from './index.js';

/** Crea (una sola vez) los proyectos de las plantas incluidas. Devuelve el último creado o null. */
export async function seedBuiltinPlants() {
  const seeded = (await store.getSetting('builtinSeeded', null)) || {};
  let created = null;
  for (const def of BUILTIN_PLANTS) {
    if (seeded[def.id]) continue;
    applyPlantConfig(def.site);
    const { site, objects } = buildPlant(def);
    created = await P.createProject({
      name: def.name,
      site,
      objects,
      kind: 'fotos',
      label: `Modelo desde ${def.photos.length} fotos (v${def.version})`,
      extra: { builtin: def.id, builtinVersion: def.version, description: def.description, calib: { sx: 1, sz: 1 } }
    });
    seeded[def.id] = def.version;
  }
  await store.setSetting('builtinSeeded', seeded);
  return created;
}

/** Crea una copia nueva del modelo original (por si el usuario borró o modificó mucho la suya). */
export async function createBuiltinCopy(id) {
  const def = builtinById[id];
  applyPlantConfig(def.site);
  const { site, objects } = buildPlant(def);
  return P.createProject({
    name: `${def.name} – copia original`,
    site,
    objects,
    kind: 'fotos',
    label: `Modelo desde ${def.photos.length} fotos (v${def.version})`,
    extra: { builtin: def.id, builtinVersion: def.version, description: def.description, calib: { sx: 1, sz: 1 } }
  });
}

export const plantDef = (project) => (project?.builtin ? builtinById[project.builtin] || null : null);
export const hasUpdate = (project) => {
  const def = plantDef(project);
  return !!def && (project.builtinVersion || 0) < def.version;
};

const cal = (project) => project?.calib || { sx: 1, sz: 1 };
const sp = (p, c) => ({ ...p, x: p.x * c.sx, z: p.z * c.sz });

/** Recomendaciones de la planta, ajustadas a la calibración, con indicación de si ya se agregaron. */
export function plantRecommendations(project) {
  const def = plantDef(project);
  if (!def) return [];
  const c = cal(project);
  const have = new Set(project.base.objects.map((o) => o.recId).filter(Boolean));
  const fixed = project.base.objects.filter((o) => o.fixed);
  return def.recommendations.map((r) => {
    const rr = sp(r, c);
    // elementos en pared con varias ubicaciones posibles: se ofrece la mejor (la que eligió Black Belt)
    if (r.slots?.length) {
      const scaled = { ...rr, slots: r.slots.map((sl) => sp(sl, c)), serves: (r.serves || []).map((sv) => sp(sv, c)) };
      const b = bestSlot(scaled, fixed);
      Object.assign(rr, { x: b.x, z: b.z, rotY: b.rotY, bestLabel: b.label });
    }
    return { ...rr, added: have.has(r.id) };
  });
}

export function plantObservations(project) {
  const def = plantDef(project);
  return [...(def?.observations || []), ...(project.observations || [])];
}

/** Fotos de referencia incluidas + fotos agregadas por el usuario (IndexedDB). */
export async function plantPhotos(project) {
  const def = plantDef(project);
  const c = cal(project);
  const builtin = (def?.photos || []).map((p) => ({ ...sp(p, c), id: `b${p.n}`, builtin: true, thumb: p.src.replace(/\.jpg$/, '-t.jpg') }));
  const mine = (await store.photosOf(project.id)).map((p) => ({ ...p, src: p.dataUrl, thumb: p.thumbUrl, builtin: false }));
  return [...builtin, ...mine];
}

export async function savePhoto(project, { dataUrl, thumbUrl, title = '', area = '', x = null, z = null, yaw = null, note = '' }) {
  const rec = { id: uid('ph'), projectId: project.id, ts: Date.now(), dataUrl, thumbUrl, title, area, x, z, yaw, note };
  await store.put('photos', rec);
  return rec;
}
export async function updatePhoto(rec) {
  return store.put('photos', rec);
}
export async function deletePhoto(id) {
  return store.del('photos', id);
}

// ---------- Calibración con medidas reales ----------
function scaleRect(r, sx, sz) {
  return { ...r, x0: r.x0 * sx, x1: r.x1 * sx, z0: r.z0 * sz, z1: r.z1 * sz, ...(r.lx != null ? { lx: r.lx * sx } : {}), ...(r.lz != null ? { lz: r.lz * sz } : {}) };
}

/** Escala el sitio (muros, recintos, zonas) y la posición de los objetos a las medidas reales. */
export function scaleLayout(site, objects, sx, sz) {
  const s = deepClone(site);
  s.width = Math.round(s.width * sx * 100) / 100;
  s.depth = Math.round(s.depth * sz * 100) / 100;
  const pt = (p) => (p ? { ...p, x: p.x * sx, z: p.z * sz } : p);
  s.dockIn = pt(s.dockIn);
  s.dockOut = pt(s.dockOut);
  if (s.walls)
    s.walls = s.walls.map((w) => {
      const horiz = Math.abs(w.b[0] - w.a[0]) >= Math.abs(w.b[1] - w.a[1]);
      const k = horiz ? sx : sz;
      return { ...w, a: [w.a[0] * sx, w.a[1] * sz], b: [w.b[0] * sx, w.b[1] * sz], openings: (w.openings || []).map((o) => ({ ...o, at: o.at * k })) };
    });
  for (const key of ['rooms', 'voids', 'drains', 'patches', 'keepOut']) if (s[key]) s[key] = s[key].map((r) => scaleRect(r, sx, sz));
  if (s.redTagArea) s.redTagArea = scaleRect(s.redTagArea, sx, sz);
  if (s.workArea) s.workArea = { ...scaleRect(s.workArea, sx, sz), dockIn: pt(s.workArea.dockIn), dockOut: pt(s.workArea.dockOut) };
  if (s.decor) s.decor = s.decor.map((d) => (d.a ? { ...d, a: [d.a[0] * sx, d.a[1] * sz], b: [d.b[0] * sx, d.b[1] * sz] } : pt(d)));
  const objs = objects.map((o) => {
    const n = { ...o, x: Math.round(o.x * sx * 100) / 100, z: Math.round(o.z * sz * 100) / 100 };
    // los recintos (cuarto frío, cortina PVC) forman parte de la arquitectura: se escalan también
    if (getType(o.type).room) {
      const rot = ((Math.round(o.rotY || 0) % 180) + 180) % 180 === 90;
      n.w = Math.round(o.w * (rot ? sz : sx) * 100) / 100;
      n.d = Math.round(o.d * (rot ? sx : sz) * 100) / 100;
    }
    return n;
  });
  return { site: s, objects: objs };
}

/** Restablece la planta base al modelo original de las fotos (conserva historial). */
export function originalLayout(project) {
  const def = plantDef(project);
  applyPlantConfig(def.site);
  const { site, objects } = buildPlant(def);
  const c = cal(project);
  return c.sx !== 1 || c.sz !== 1 ? scaleLayout(site, objects, c.sx, c.sz) : { site, objects };
}
