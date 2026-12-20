// Plantas reales incluidas en la aplicación (modeladas a partir de fotos). Cada definición vive en
// su propio archivo (p. ej. boquete.js) y se carga como proyecto al abrir la app por primera vez.
// Para actualizar una planta: edite su archivo, suba BOQUETE_VERSION y vuelva a compilar; la app
// ofrecerá «Actualizar al modelo nuevo» sin borrar el historial.

import { makeObject } from '../core/catalog.js';
import { deepClone } from '../core/state.js';
import { boquetePlant } from './boquete.js';

export const BUILTIN_PLANTS = [boquetePlant];
export const builtinById = Object.fromEntries(BUILTIN_PLANTS.map((p) => [p.id, p]));

/** Convierte la definición de una planta en { site, objects } listos para un proyecto. */
export function buildPlant(def) {
  const objects = def.objects.map((o, i) =>
    makeObject(o.type, {
      ...o,
      id: `${def.id}_${String(i + 1).padStart(2, '0')}`,
      source: 'fotos'
    })
  );
  return { site: deepClone(def.site), objects };
}

/** Datos auxiliares de la planta (fotos, recomendaciones, observaciones) para un proyecto. */
export function plantExtras(project) {
  const def = project?.builtin ? builtinById[project.builtin] : null;
  return def || null;
}
