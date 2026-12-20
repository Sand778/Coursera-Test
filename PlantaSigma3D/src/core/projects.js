// Proyectos y memoria histórica (versiones) de cada planta.

import { store } from './store.js';
import { uid } from './catalog.js';
import { applyPlantConfig } from '../plants/config.js';
import { deepClone } from './state.js';
import { defaultInventory, ensureInventory } from '../prod/inventory.js';
import { emptyProduction } from '../prod/production.js';
import { computeMetrics } from '../sigma/metrics.js';
import { summarize } from '../sigma/belts.js';

export async function listProjects() {
  return (await store.all('projects')).sort((a, b) => b.updated - a.updated);
}

export async function createProject({ name, site, objects, analysis = null, kind = 'analysis', label = 'Planta inicial', extra = {} }) {
  const id = uid('p');
  const now = Date.now();
  const project = {
    id,
    name: name || 'Planta sin nombre',
    created: now,
    updated: now,
    site: deepClone(site),
    base: { objects: deepClone(objects), aisle: null, zones: null },
    analysis,
    staff: 4,
    checklist: {},
    ...extra
  };
  applyPlantConfig(project.site);
  await store.put('projects', project);
  await store.put('inventory', defaultInventory(id));
  await store.put('production', emptyProduction(id));
  await addVersion(project, { kind, label, belt: 'base', objects: project.base.objects, site: project.site });
  await store.setSetting('lastProject', id);
  return project;
}

export async function saveProject(project) {
  project.updated = Date.now();
  await store.put('projects', project);
}

export async function loadProject(id) {
  const p = await store.get('projects', id);
  if (p) await store.setSetting('lastProject', id);
  return p;
}

export async function deleteProject(id) {
  await store.wipeProject(id);
}

/** Guarda una versión (instantánea) en la memoria histórica del proyecto. */
export async function addVersion(project, { kind, label, belt = 'base', objects, site = null, aisle = null, zones = null, steps = null, note = '' }) {
  const s = site || project.site;
  let metrics = null;
  try {
    metrics = summarize(computeMetrics({ site: s, objects, aisle }));
  } catch {
    metrics = null;
  }
  const v = {
    id: uid('v'),
    projectId: project.id,
    ts: Date.now(),
    kind,
    label,
    belt,
    site: deepClone(s),
    objects: deepClone(objects),
    aisle: aisle ? deepClone(aisle) : null,
    zones: zones ? deepClone(zones) : null,
    steps: steps ? deepClone(steps.map((st) => ({ belt: st.belt, phase: st.phase, tool: st.tool, title: st.title, what: st.what, why: st.why, impact: st.impact, detail: st.detail || null }))) : null,
    metrics,
    note
  };
  await store.put('versions', v);
  return v;
}

export async function getVersions(projectId) {
  return store.versionsOf(projectId);
}

export async function deleteVersion(id) {
  return store.del('versions', id);
}

export async function loadInventory(projectId) {
  return ensureInventory((await store.get('inventory', projectId)) || defaultInventory(projectId));
}
export async function saveInventory(inv) {
  return store.put('inventory', inv);
}
export async function loadProduction(projectId) {
  const p = (await store.get('production', projectId)) || emptyProduction(projectId);
  p.units = { ...emptyProduction(projectId).units, ...(p.units || {}) };
  p.batches ||= [];
  return p;
}
export async function saveProduction(prod) {
  return store.put('production', prod);
}

/** Exporta todo el proyecto (planta, historial, inventario, producción) como JSON. */
export async function exportProject(project) {
  return {
    format: 'plantasigma3d',
    version: 1,
    exported: new Date().toISOString(),
    project,
    versions: await getVersions(project.id),
    inventory: await loadInventory(project.id),
    production: await loadProduction(project.id)
  };
}

export async function importProject(data) {
  if (!data || data.format !== 'plantasigma3d' || !data.project) throw new Error('Archivo no válido de PlantaSigma 3D.');
  const newId = uid('p');
  const p = { ...data.project, id: newId, name: `${data.project.name} (importado)`, updated: Date.now() };
  await store.put('projects', p);
  for (const v of data.versions || []) await store.put('versions', { ...v, id: uid('v'), projectId: newId });
  if (data.inventory) await store.put('inventory', { ...data.inventory, id: newId });
  if (data.production) await store.put('production', { ...data.production, id: newId });
  return p;
}
