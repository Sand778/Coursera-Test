// Optimizador Six Sigma por niveles (White → Yellow → Green → Black Belt).
// Cada nivel es acumulativo: Green incluye lo hecho en White y Yellow, etc.
// Solo reorganiza lo que existe en la planta (lo que se ve). Los objetos marcados como
// "fijos" (por ejemplo, una fuente de agua que el usuario ubicó en un lugar concreto)
// se respetan y el resto se acomoda alrededor. Cada paso explica qué se hizo, por qué
// genera beneficio y cuánto mejoran las métricas.

import { STAGES, getType, zoneOf, stageById, zoneById } from '../core/catalog.js';
import { deepClone } from '../core/state.js';
import { footprint, rectsIntersect, snap, snapAngle, clampInside, resolveOverlaps, countOverlaps, manhattan, centroid } from './geometry.js';
import { computeMetrics, diffMoves, describeMove, defaultDocks, stageGroups } from './metrics.js';
import { staffingModel } from './staffing.js';
import { applicablePCC } from './haccp.js';
import { boxCapability, sigmaFromDPMO } from '../prod/production.js';

const LEVELS = ['white', 'yellow', 'green', 'black'];
const isClutter = (o) => !!getType(o.type).clutter;
const isWallItem = (o) => o.type === 'extintor';
const isVehicle = (o) => !!getType(o.type).vehicle || o.type === 'estibador';
const norm360 = (a) => ((Math.round(a) % 360) + 360) % 360;
const pct = (a, b) => (a > 0 ? Math.round(((b - a) / a) * 100) : 0);
const f1 = (n) => Number(n).toLocaleString('es-CO', { maximumFractionDigits: 1 });

// ---------- Marco canónico: el flujo va siempre por +x desde x=0 ----------
function toCanonical(layout) {
  const site = layout.site;
  const docks = defaultDocks(site);
  const vertical = site.depth > site.width;
  const objs = deepClone(layout.objects);
  const dIn = { ...docks.dockIn };
  const dOut = { ...docks.dockOut };
  let W = site.width;
  let D = site.depth;
  const swap = (o) => {
    const t = o.x;
    o.x = o.z;
    o.z = t;
    if ('rotY' in o) o.rotY = norm360(90 - o.rotY);
  };
  if (vertical) {
    objs.forEach(swap);
    swap(dIn);
    swap(dOut);
    [W, D] = [D, W];
  }
  const mirror = dOut.x < dIn.x - 0.01;
  const mir = (o) => {
    o.x = W - o.x;
    if ('rotY' in o) o.rotY = norm360(-o.rotY);
  };
  if (mirror) {
    objs.forEach(mir);
    dIn.x = W - dIn.x;
    dOut.x = W - dOut.x;
  }
  const back = (o) => {
    if (mirror) mir(o);
    if (vertical) swap(o);
    return o;
  };
  const backRect = (r) => {
    let { x0, x1, z0, z1 } = r;
    if (mirror) [x0, x1] = [W - x1, W - x0];
    if (vertical) [x0, x1, z0, z1] = [z0, z1, x0, x1];
    return { ...r, x0, x1, z0, z1 };
  };
  return { objs, site: { width: W, depth: D, height: site.height, dockIn: dIn, dockOut: dOut }, back, backRect };
}

// Etapa efectiva (bandas transportadoras y equipos genéricos toman la etapa del vecino más cercano).
function effectiveStage(o, all) {
  const z = zoneOf(o);
  if (stageById[z]) return z;
  if (o.type === 'banda' || o.type === 'generico' || z === 'general') {
    let best = null;
    let bd = Infinity;
    for (const p of all) {
      if (p === o || !stageById[zoneOf(p)]) continue;
      const d = manhattan(o, p);
      if (d < bd) {
        bd = d;
        best = zoneOf(p);
      }
    }
    return best;
  }
  return null;
}

// Objetivo (posición x preferida) de cada elemento de apoyo según la matriz de relaciones (SLP).
function supportTarget(o, stageX, site) {
  const W = site.width;
  const at = (...ids) => {
    const xs = ids.map((i) => stageX[i]).filter((v) => v != null);
    return xs.length ? xs.reduce((a, b) => a + b, 0) / xs.length : null;
  };
  const mid = at(...Object.keys(stageX)) ?? W / 2;
  switch (o.type) {
    case 'oficina':
    case 'almacen_epp':
    case 'vestier':
    case 'bano':
    case 'botiquin':
      return 0;
    case 'lavamanos':
      return at('recepcion', 'despulpado') ?? 1;
    case 'laboratorio':
      return at('recepcion', 'clasificacion') ?? mid;
    case 'almacen_reactivos':
    case 'ducha_emergencia':
      return at('recepcion', 'clasificacion') ?? mid;
    case 'cuarto_frio':
      return at('almacen_pt', 'empaque') ?? W;
    case 'caneca':
      return at('despulpado', 'trilla') ?? mid;
    case 'fuente_agua':
      return mid;
    case 'almacen_herramientas':
    case 'compresor':
      return at('secado', 'trilla', 'despulpado') ?? mid;
    case 'montacargas':
      return W;
    case 'estibador':
      return at('recepcion') ?? 0;
    default:
      return isClutter(o) ? W : mid;
  }
}

// Peso de cercanía (A=4, E=3, I=2, O=1) para el costo de relaciones del nivel Black Belt.
const CLOSENESS = { lavamanos: 4, laboratorio: 4, cuarto_frio: 4, almacen_herramientas: 3, almacen_epp: 3, almacen_reactivos: 3, ducha_emergencia: 3, oficina: 2, fuente_agua: 2, bano: 1, vestier: 1, caneca: 2, compresor: 2, botiquin: 2 };

// ---------- Empaquetado por columnas dentro de una franja ----------
function packColumns(objs, u, band, gapItem, obstacles, dir = 1, maxU = Infinity) {
  const depth = band.z1 - band.z0;
  const sorted = [...objs].sort((a, b) => footprint(b).d - footprint(a).d || footprint(b).w - footprint(a).w);
  let col = [];
  let colW = 0;
  let colD = 0;
  let cursor = u;
  const placed = [];
  const flush = () => {
    if (!col.length) return;
    let x0 = dir > 0 ? cursor : cursor - colW;
    // esquivar obstáculos fijos
    for (let guard = 0; guard < 40; guard++) {
      const rect = { x0, x1: x0 + colW, z0: band.anchor === 'z1' ? band.z1 - colD : band.z0, z1: band.anchor === 'z1' ? band.z1 : band.z0 + colD };
      const hit = obstacles.find((ob) => rectsIntersect(rect, ob, gapItem / 2));
      if (!hit) break;
      x0 = dir > 0 ? hit.x1 + gapItem : hit.x0 - gapItem - colW;
    }
    let zc = band.anchor === 'z1' ? band.z1 : band.z0;
    for (const o of col) {
      const f = footprint(o);
      o.x = x0 + colW / 2;
      if (band.anchor === 'z1') {
        o.z = zc - f.d / 2;
        zc -= f.d + gapItem;
      } else {
        o.z = zc + f.d / 2;
        zc += f.d + gapItem;
      }
      placed.push(o);
    }
    cursor = dir > 0 ? x0 + colW + gapItem : x0 - gapItem;
    col = [];
    colW = 0;
    colD = 0;
  };
  for (const o of sorted) {
    let f = footprint(o);
    if (f.d > depth && f.w <= depth && !getType(o.type).room) {
      o.rotY = norm360(o.rotY + 90);
      f = footprint(o);
    }
    const need = colD + (col.length ? gapItem : 0) + f.d;
    if (col.length && need > depth + 1e-6) flush();
    colD += (col.length ? gapItem : 0) + f.d;
    colW = Math.max(colW, f.w);
    col.push(o);
  }
  flush();
  const end = dir > 0 ? cursor - gapItem : cursor + gapItem;
  return { end, placed, overflow: dir > 0 ? end > maxU : end < maxU };
}

function rectOfObjs(objs, pad = 0.3) {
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
  return { x0: x0 - pad, x1: x1 + pad, z0: z0 - pad, z1: z1 + pad };
}

// ---------- Layout en línea (o en U) a lo largo del flujo ----------
function lineLayout(objs, site, P) {
  const W = site.width;
  const D = site.depth;
  const m = P.margin;
  const fixed = objs.filter((o) => o.fixed);
  const obstacles = fixed.map((o) => footprint(o));
  const free = objs.filter((o) => !o.fixed);
  const clutter = free.filter(isClutter);
  const walls = free.filter(isWallItem);
  const rest = free.filter((o) => !isClutter(o) && !isWallItem(o));

  const stageOf = new Map();
  for (const o of rest) stageOf.set(o, effectiveStage(o, objs));
  const vehicles = rest.filter(isVehicle);
  const groups = [];
  for (const st of STAGES) {
    const g = rest.filter((o) => !isVehicle(o) && stageOf.get(o) === st.id);
    if (g.length) groups.push({ stage: st, objs: g });
  }
  const supports = rest.filter((o) => !isVehicle(o) && !stageOf.get(o));

  // Orientación: 'flow' = lado largo a lo largo del flujo; 'across' = lado largo hacia el pasillo
  for (const o of [...rest, ...clutter]) {
    o.rotY = snapAngle(o.rotY || 0);
    o.rotX = 0;
    o.rotZ = 0;
    o.y = 0;
  }
  const snapped = new Map(rest.map((o) => [o, o.rotY]));
  const orientFor = (mode) => {
    for (const o of rest) {
      if (!stageOf.get(o) || getType(o.type).room) continue;
      if (mode === 'flow') o.rotY = o.w >= o.d ? 0 : 90;
      else if (mode === 'across') o.rotY = o.w >= o.d ? 90 : 0;
      else o.rotY = snapped.get(o);
    }
  };

  // Buffer antes del cuello de botella (Green/Black)
  let bufferBefore = null;
  if (P.buffer && P.bottleneckId) bufferBefore = P.bottleneckId;
  const bufferLen = 2.2;

  const usable = D - 2 * m - P.aisleW;
  const supMinDepth = supports.length || clutter.length || vehicles.length ? Math.max(2.4, ...[...supports, ...vehicles].map((o) => Math.min(footprint(o).w, footprint(o).d))) : 0;
  const maxProdDepth = Math.max(2, usable - supMinDepth);
  const lengthFor = (Sp) => {
    let u = m + 1.0;
    const band = { z0: m, z1: m + Sp, anchor: 'z1' };
    const clones = groups.map((g) => ({ stage: g.stage, objs: g.objs.map((o) => ({ ...o })) }));
    for (const g of clones) {
      if (bufferBefore === g.stage.id) u += bufferLen + P.gapGroup;
      const r = packColumns(g.objs, u, band, P.gapItem, obstacles);
      u = r.end + P.gapGroup;
    }
    return u - P.gapGroup;
  };
  const candidates = [];
  for (let Sp = 3; Sp <= maxProdDepth + 1e-6; Sp += 0.5) candidates.push(Sp);
  if (!candidates.length) candidates.push(maxProdDepth);
  const modes = P.orient === 'flow' ? ['flow', 'across'] : P.orient === 'across' ? ['across', 'flow'] : ['snap', 'across', 'flow'];
  let Sp = null;
  let orientUsed = modes[0];
  if (P.shape !== 'U') {
    for (const mode of modes) {
      orientFor(mode);
      const found = candidates.find((s) => lengthFor(s) <= W - m);
      if (found != null) {
        Sp = found;
        orientUsed = mode;
        break;
      }
    }
  }
  let shape = 'line';
  if (Sp == null) {
    shape = 'U';
    orientUsed = modes[0];
    orientFor(orientUsed);
    Sp = P.shape === 'U' ? Math.max(2, Math.min(usable / 2, Math.max(...candidates))) : Math.max(2, (usable - Math.min(supMinDepth, usable * 0.3)) / 2);
  } else orientFor(orientUsed);

  const zones = [];
  const prodLow = P.prodSide !== 'high';
  let aisle;
  const stageX = {};
  const placeGroupZone = (g) => {
    const r = rectOfObjs(g.objs, 0.35);
    zones.push({ ...r, kind: 'stage', label: g.stage.name, color: g.stage.color });
    stageX[g.stage.id] = (r.x0 + r.x1) / 2;
  };

  if (shape === 'line') {
    const bandP = prodLow ? { z0: m, z1: m + Sp, anchor: 'z1' } : { z0: D - m - Sp, z1: D - m, anchor: 'z0' };
    aisle = prodLow ? { x0: 0, x1: W, z0: m + Sp, z1: m + Sp + P.aisleW, axis: 'x' } : { x0: 0, x1: W, z0: D - m - Sp - P.aisleW, z1: D - m - Sp, axis: 'x' };
    let u = m + 1.0;
    for (const g of groups) {
      if (bufferBefore === g.stage.id) {
        zones.push({ x0: u, x1: u + bufferLen, z0: bandP.z0, z1: bandP.z1, kind: 'buffer', label: `Buffer WIP antes de ${g.stage.name}`, color: '#00e676' });
        u += bufferLen + P.gapGroup;
      }
      const r = packColumns(g.objs, u, bandP, P.gapItem, obstacles);
      u = r.end + P.gapGroup;
      placeGroupZone(g);
    }
  } else {
    // Celda en U: primera mitad del flujo en la franja baja (→), segunda en la alta (←)
    const total = groups.reduce((a, g) => a + g.objs.reduce((s, o) => s + footprint(o).w * footprint(o).d, 0), 0);
    let acc = 0;
    const first = [];
    const second = [];
    for (const g of groups) {
      const a = g.objs.reduce((s, o) => s + footprint(o).w * footprint(o).d, 0);
      (acc + a / 2 <= total / 2 || !first.length ? first : second).push(g);
      acc += a;
    }
    const low = { z0: m, z1: m + Sp, anchor: 'z1' };
    const high = { z0: D - m - Sp, z1: D - m, anchor: 'z0' };
    aisle = { x0: 0, x1: W, z0: m + Sp, z1: D - m - Sp, axis: 'x' };
    if (aisle.z1 - aisle.z0 > P.aisleW * 1.6) {
      const c = (aisle.z0 + aisle.z1) / 2;
      aisle.z0 = c - P.aisleW / 2;
      aisle.z1 = c + P.aisleW / 2;
    }
    let u = m + 1.0;
    for (const g of first) {
      if (bufferBefore === g.stage.id) {
        zones.push({ x0: u, x1: u + bufferLen, z0: low.z0, z1: low.z1, kind: 'buffer', label: `Buffer WIP antes de ${g.stage.name}`, color: '#00e676' });
        u += bufferLen + P.gapGroup;
      }
      u = packColumns(g.objs, u, low, P.gapItem, obstacles).end + P.gapGroup;
      placeGroupZone(g);
    }
    let v = W - m;
    for (const g of second) {
      if (bufferBefore === g.stage.id) {
        zones.push({ x0: v - bufferLen, x1: v, z0: high.z0, z1: high.z1, kind: 'buffer', label: `Buffer WIP antes de ${g.stage.name}`, color: '#00e676' });
        v -= bufferLen + P.gapGroup;
      }
      v = packColumns(g.objs, v, high, P.gapItem, obstacles, -1).end - P.gapGroup;
      placeGroupZone(g);
    }
    // En U, el despacho queda junto a la recepción
    site.dockOut = { x: 0, z: (high.z0 + high.z1) / 2 };
    P._uDock = true;
  }

  // Elementos de apoyo en la franja opuesta (o en los huecos de la U)
  const supItems = [...supports, ...vehicles, ...clutter];
  const target = new Map(supItems.map((o) => [o, supportTarget(o, stageX, site)]));
  let order;
  if (P.supportMode === 'simple') {
    const cat = (o) => (['bano', 'vestier', 'lavamanos', 'fuente_agua', 'oficina', 'almacen_epp', 'botiquin'].includes(o.type) ? 0 : isClutter(o) ? 3 : isVehicle(o) ? 2 : 1);
    order = [...supItems].sort((a, b) => cat(a) - cat(b));
  } else {
    order = [...supItems].sort((a, b) => target.get(a) - target.get(b));
    if (P.exchange) order = exchangeImprove(order, target, P);
  }
  const placedProd = groups.flatMap((g) => g.objs);
  const occupied = [...obstacles, ...placedProd.map((o) => footprint(o)), ...zones.filter((z) => z.kind === 'buffer')];
  let supBand;
  if (shape === 'line') supBand = prodLow ? { z0: aisle.z1, z1: D - m, anchor: 'z0' } : { z0: m, z1: aisle.z0, anchor: 'z1' };
  else supBand = { z0: m, z1: D - m, anchor: 'z0' };
  placeSupports(order, target, supBand, site, P, occupied, aisle);
  for (const o of clutter) o.zone = 'cuarentena';
  if (clutter.length) zones.push({ ...rectOfObjs(clutter, 0.4), kind: 'redtag', label: 'Zona de etiqueta roja (5S)', color: '#e53935' });
  const supGroups = {};
  for (const o of supports) (supGroups[zoneOf(o)] ||= []).push(o);
  for (const [z, list] of Object.entries(supGroups)) zones.push({ ...rectOfObjs(list, 0.3), kind: 'support', label: zoneById[z]?.name || z, color: zoneById[z]?.color || '#888' });

  for (const o of free) if (!isWallItem(o)) clampInside(o, site, 0.3);
  // Extintores en muros
  placeExtinguishers(walls, objs, site, P.extMode, aisle);

  return { aisle, zones, shape, Sp, orientUsed };
}

function exchangeImprove(order, target, P) {
  // Intercambio por pares (estilo CRAFT) sobre el orden de las áreas de apoyo para minimizar
  // Σ cercanía × |posición − objetivo|.
  const cost = (ord) => {
    let x = 0;
    let c = 0;
    for (const o of ord) {
      const w = footprint(o).w;
      const cx = x + w / 2;
      c += (CLOSENESS[o.type] || 1) * Math.abs(cx - target.get(o));
      x += w + P.gapItem;
    }
    return c;
  };
  let best = [...order];
  let bc = cost(best);
  let improved = true;
  let guard = 0;
  while (improved && guard++ < 50) {
    improved = false;
    for (let i = 0; i < best.length; i++) {
      for (let j = i + 1; j < best.length; j++) {
        const cand = [...best];
        [cand[i], cand[j]] = [cand[j], cand[i]];
        const c = cost(cand);
        if (c < bc - 1e-6) {
          best = cand;
          bc = c;
          improved = true;
        }
      }
    }
  }
  return best;
}

function placeSupports(order, target, band, site, P, occupied, aisle) {
  const W = site.width;
  const m = P.margin;
  const rows = [];
  let rowZ = band.anchor === 'z0' ? band.z0 : band.z1;
  let cursor = m;
  let rowD = 0;
  const newRow = () => {
    rowZ = band.anchor === 'z0' ? rowZ + rowD + P.gapItem : rowZ - rowD - P.gapItem;
    cursor = m;
    rowD = 0;
    rows.push(rowZ);
  };
  for (const o of order) {
    o.rotY = snapAngle(o.rotY || 0);
    let f = footprint(o);
    const depth = band.z1 - band.z0;
    if (f.d > depth && f.w <= depth) {
      o.rotY = norm360(o.rotY + 90);
      f = footprint(o);
    }
    let x0 = Math.max(cursor, (target.get(o) ?? cursor) - f.w / 2);
    if (x0 + f.w > W - m) x0 = Math.max(cursor, W - m - f.w);
    if (x0 + f.w > W - m + 1e-6) {
      newRow();
      x0 = Math.max(cursor, Math.min(W - m - f.w, (target.get(o) ?? cursor) - f.w / 2));
    }
    let z0 = band.anchor === 'z0' ? rowZ : rowZ - f.d;
    // esquivar ocupación existente
    for (let guard = 0; guard < 60; guard++) {
      const rect = { x0, x1: x0 + f.w, z0, z1: z0 + f.d };
      const hit = occupied.find((r) => rectsIntersect(rect, r, P.gapItem / 2)) || (aisle && rectsIntersect(rect, aisle, 0) ? aisle : null);
      if (!hit) break;
      if (hit === aisle) {
        z0 = band.anchor === 'z0' ? aisle.z1 + 0.05 : aisle.z0 - f.d - 0.05;
        continue;
      }
      x0 = hit.x1 + P.gapItem;
      if (x0 + f.w > W - m) {
        newRow();
        x0 = cursor;
        z0 = band.anchor === 'z0' ? rowZ : rowZ - f.d;
      }
    }
    o.x = x0 + f.w / 2;
    o.z = z0 + f.d / 2;
    occupied.push(footprint(o));
    cursor = x0 + f.w + P.gapItem;
    rowD = Math.max(rowD, f.d);
  }
}

function placeExtinguishers(exts, objs, site, mode, aisle) {
  if (!exts.length) return;
  const W = site.width;
  const D = site.depth;
  const proc = objs.filter((o) => stageById[zoneOf(o)] && !isClutter(o));
  const cands = [];
  for (let x = 1; x < W - 0.5; x += 2) {
    cands.push({ x, z: 0.3 });
    cands.push({ x, z: D - 0.3 });
  }
  for (let z = 1; z < D - 0.5; z += 2) {
    cands.push({ x: 0.3, z });
    cands.push({ x: W - 0.3, z });
  }
  if (aisle) for (let x = 1; x < W - 0.5; x += 3) cands.push({ x, z: aisle.z0 + 0.25 });
  const blocked = (p) => objs.some((o) => !isWallItem(o) && rectsIntersect({ x0: p.x - 0.3, x1: p.x + 0.3, z0: p.z - 0.3, z1: p.z + 0.3 }, footprint(o), 0));
  const free = cands.filter((p) => !blocked(p));
  if (mode === 'cover' && proc.length) {
    // Cobertura voraz (set cover): cada extintor cubre equipos a ≤ 15 m de recorrido
    let uncovered = [...proc];
    for (const e of exts) {
      let best = null;
      let bc = -1;
      for (const p of free) {
        const c = uncovered.filter((o) => manhattan(o, p) <= 15).length;
        if (c > bc) {
          bc = c;
          best = p;
        }
      }
      if (!best) break;
      e.x = best.x;
      e.z = best.z;
      e.rotY = 0;
      uncovered = uncovered.filter((o) => manhattan(o, best) > 15);
      free.splice(free.indexOf(best), 1);
    }
  } else {
    // Distribución uniforme en los muros largos
    exts.forEach((e, i) => {
      const x = (W * (i + 0.5)) / exts.length;
      const z = i % 2 ? D - 0.3 : 0.3;
      const p = free.reduce((a, b) => (Math.hypot(b.x - x, b.z - z) < Math.hypot(a.x - x, a.z - z) ? b : a), free[0] || { x, z });
      e.x = p.x;
      e.z = p.z;
      e.rotY = 0;
      const k = free.indexOf(p);
      if (k >= 0) free.splice(k, 1);
    });
  }
}

// ---------- White Belt: mejoras locales (5S, alineación, pasillo, seguridad) ----------
function whiteLayout(objs, site) {
  const W = site.width;
  const D = site.depth;
  const steps = {};
  const free = objs.filter((o) => !o.fixed);

  // Seiri: elementos innecesarios a la zona de etiqueta roja (esquina del despacho)
  const clutter = free.filter(isClutter);
  const zones = [];
  if (clutter.length) {
    let x = W - 0.6;
    let z = D - 0.6;
    let rowD = 0;
    for (const o of clutter) {
      o.rotY = 0;
      const f = footprint(o);
      if (x - f.w < W * 0.7) {
        x = W - 0.6;
        z -= rowD + 0.3;
        rowD = 0;
      }
      o.x = x - f.w / 2;
      o.z = z - f.d / 2;
      o.zone = 'cuarentena';
      x -= f.w + 0.3;
      rowD = Math.max(rowD, f.d);
    }
    zones.push({ ...rectOfObjs(clutter, 0.4), kind: 'redtag', label: 'Zona de etiqueta roja (5S)', color: '#e53935' });
  }
  steps.seiri = clutter.length;

  // Seiton: retícula, ángulos rectos, dentro de la planta
  let realigned = 0;
  for (const o of free) {
    const r = snapAngle(o.rotY || 0);
    if (Math.abs(r - norm360(o.rotY || 0)) > 0.5) realigned++;
    o.rotY = r;
    if (Math.abs(o.rotX || 0) > 0.5 || Math.abs(o.rotZ || 0) > 0.5) {
      o.rotX = 0;
      o.rotZ = 0;
      realigned++;
    }
    o.x = snap(o.x, 0.25);
    o.z = snap(o.z, 0.25);
    clampInside(o, site, 0.3);
  }
  steps.realigned = realigned;

  // Pasillo principal: franja de 1,2 m con menor ocupación
  const aisleW = 1.2;
  let bestZ = D / 2 - aisleW / 2;
  let bestCost = Infinity;
  for (let z = 0.6; z <= D - 0.6 - aisleW; z += 0.25) {
    const band = { x0: 0, x1: W, z0: z, z1: z + aisleW };
    let c = 0;
    for (const o of objs) {
      const f = footprint(o);
      if (rectsIntersect(f, band)) c += (o.fixed ? 50 : 1) * (Math.min(f.x1, band.x1) - Math.max(f.x0, band.x0)) * (Math.min(f.z1, band.z1) - Math.max(f.z0, band.z0));
    }
    c += Math.abs(z + aisleW / 2 - D / 2) * 0.2; // preferir el centro
    if (c < bestCost) {
      bestCost = c;
      bestZ = z;
    }
  }
  const aisle = { x0: 0, x1: W, z0: bestZ, z1: bestZ + aisleW, axis: 'x' };
  const blockersBefore = objs.filter((o) => !o.fixed && rectsIntersect(footprint(o), aisle)).length;
  steps.aisleCleared = blockersBefore;

  const remaining = resolveOverlaps(objs, site, { gap: 0.4, keepOut: [aisle], margin: 0.3 });
  steps.remainingOverlaps = remaining;

  // Extintores a muros accesibles
  const exts = free.filter(isWallItem);
  placeExtinguishers(exts, objs, site, 'uniform', aisle);

  // Demarcación de zonas por color
  for (const g of stageGroups(objs)) zones.push({ ...rectOfObjs(g.objs, 0.35), kind: 'stage', label: g.stage.name, color: g.stage.color });
  return { aisle, zones, steps };
}

// ---------- Construcción de pasos explicados ----------
function snapshotWorld(canon, objs) {
  return objs.map((o) => canon.back({ ...o }));
}

function mkStep(belt, phase, tool, title, what, why, extra = {}) {
  return { belt, phase, tool, title, what, why, moves: [], impact: '', ...extra };
}

/**
 * Calcula la propuesta de un belt a partir de la planta base.
 * baseLayout = { site, objects }  ·  opts = { staff, production, inventory }
 */
export function optimizeBelt(baseLayout, beltId, opts = {}) {
  const levels = LEVELS.slice(0, LEVELS.indexOf(beltId) + 1);
  const canon = toCanonical(baseLayout);
  const site = canon.site;
  let objs = canon.objs;
  const steps = [];
  const origDockOut = { ...site.dockOut };
  const baseWorld = deepClone(baseLayout.objects);
  const m0 = computeMetrics({ site: baseLayout.site, objects: baseWorld, aisle: baseLayout.aisle || null });
  let aisle = null;
  let zones = [];
  let prevWorld = baseWorld;
  let prevMetrics = m0;
  let shape = 'line';
  const staff = opts.staff || 4;

  const commit = (step, aisleNow) => {
    const world = snapshotWorld(canon, objs);
    const aisleW = aisleNow ? canon.backRect(aisleNow) : null;
    const met = computeMetrics({ site: { ...baseLayout.site, ...(site._uDockWorld ? { dockOut: site._uDockWorld } : {}) }, objects: world, aisle: aisleW });
    step.moves = diffMoves(prevWorld, world);
    step.metrics = { before: summarize(prevMetrics), after: summarize(met) };
    if (step.moves.length && !step.what.includes('Movimientos:')) {
      const list = step.moves.slice(0, 8).map(describeMove);
      step.detail = list.concat(step.moves.length > 8 ? [`… y ${step.moves.length - 8} movimientos más`] : []);
    }
    steps.push(step);
    prevWorld = world;
    prevMetrics = met;
    return met;
  };
  const note = (step) => {
    step.metrics = { before: summarize(prevMetrics), after: summarize(prevMetrics) };
    steps.push(step);
  };

  // ===== WHITE BELT =====
  if (levels.includes('white')) {
    const w = whiteLayout(objs, site);
    aisle = w.aisle;
    zones = w.zones;
    const s = w.steps;
    const met = commit(
      mkStep('white', 'Fundamentos', '5S – Seiri (clasificar)', 'Retirar lo que no agrega valor',
        s.seiri ? `Se identificaron ${s.seiri} elemento(s) innecesario(s) (estibas vacías, material en desuso) y se trasladaron a una Zona de Etiqueta Roja junto al despacho, donde se decidirá si se reubican, venden o desechan.` : 'No se encontraron elementos innecesarios visibles: se mantiene la condición y se deja la Zona de Etiqueta Roja definida para el futuro.',
        'Todo lo que no se usa ocupa espacio, obliga a rodearlo, esconde suciedad y plagas y genera tiempos de búsqueda. Liberar el área reduce el desperdicio de movimiento y los riesgos de tropiezo, y deja espacio para mejorar el flujo.'),
      aisle
    );
    commit(
      mkStep('white', 'Fundamentos', '5S – Seiton (ordenar)', 'Un lugar para cada cosa',
        `Se alinearon los equipos a una retícula de 0,25 m y a ángulos de 90° (${s.realigned} corregidos), se ubicaron dentro de los límites de la planta y se separaron los equipos que se superponían (solapes: ${prevMetrics.overlaps} → ${s.remainingOverlaps}).`,
        'Los equipos alineados forman pasillos rectos y predecibles, facilitan la señalización y permiten medir distancias reales: es la base de todas las mejoras siguientes. Separar equipos superpuestos permite operarlos, limpiarlos y darles mantenimiento.'),
      aisle
    );
    const m2 = commit(
      mkStep('white', 'Fundamentos', 'Seguridad industrial', 'Pasillo principal despejado y extintores accesibles',
        `Se definió un pasillo principal de 1,2 m de ancho (mínimo para circulación de personas) y se despejaron ${s.aisleCleared} objeto(s) que lo obstruían. Los extintores se ubicaron en muros accesibles.`,
        'Una ruta libre de obstáculos disminuye accidentes, permite evacuar en emergencias y agiliza el movimiento de sacos y cajas. Los extintores visibles y a menos de 15 m de recorrido permiten reaccionar en los primeros segundos de un conato de incendio.'),
      aisle
    );
    note(
      mkStep('white', 'Fundamentos', '5S – Seiso y Seiketsu (limpiar y estandarizar)', 'Demarcación visual de zonas',
        `Se demarcaron ${zones.length} zonas con colores estándar (proceso, almacenamiento, servicios, etiqueta roja) y líneas amarillas de pasillo. Índice del layout: ${f1(m0.score)} → ${f1(m2.score)}.`,
        'La gestión visual hace evidente cualquier anomalía: si algo está fuera de su zona se ve de inmediato. Limpiar es inspeccionar: en un área limpia y demarcada se detectan fugas, desgaste y plagas antes de que causen paradas o contaminación.')
    );
    note(
      mkStep('white', 'Fundamentos', '5S – Shitsuke (disciplina)', 'Sostener el orden',
        'Se recomienda una lista de chequeo 5S diaria de 5 minutos al final del turno y una auditoría semanal con puntaje por zona (ver pestaña PCC → lista de chequeo).',
        'Sin disciplina, el orden se pierde en pocas semanas. La rutina diaria y la auditoría convierten las 5S en hábito y crean la cultura necesaria para avanzar a Yellow Belt.')
    );
    void met;
  }

  // ===== YELLOW BELT =====
  if (levels.includes('yellow')) {
    const groupsNow = stageGroups(snapshotWorld(canon, objs));
    const seq = groupsNow.map((g) => g.stage.name);
    note(
      mkStep('yellow', 'Definir', 'SIPOC y mapa de proceso', 'Entender el proceso de punta a punta',
        `Secuencia detectada en su planta: Entrada → ${seq.join(' → ') || '(sin etapas detectadas)'} → Despacho. Proveedores: caficultores/fincas · Entradas: café en cereza o pergamino (sacos/latas) · Salidas: cajas de 20 kg · Clientes: tostadores/exportadores.`,
        'No se puede mejorar lo que no se entiende. El SIPOC define el alcance y el mapa de proceso muestra el orden real en que debe moverse el material: es la referencia para eliminar desperdicios.')
    );
    note(
      mkStep('yellow', 'Medir', 'Diagrama de espagueti', 'Medir el recorrido del material',
        `Distancia de transporte por lote (siguiendo el flujo): ${f1(prevMetrics.travel)} m. Retrocesos: ${prevMetrics.backtracks}. Cruces de flujo: ${prevMetrics.crossings}.`,
        'Cada metro que recorre un saco cuesta tiempo, energía y riesgo ergonómico sin agregar valor. Medirlo convierte la sensación de "se camina mucho" en un número que se puede reducir y verificar.')
    );
    site.dockOut = { ...origDockOut };
    const r = lineLayout(objs, site, { margin: 0.5, aisleW: 1.6, gapGroup: 1.0, gapItem: 0.5, orient: 'snap', supportMode: 'simple', prodSide: 'low' });
    resolveOverlaps(objs, site, { gap: 0.3, keepOut: [{ ...r.aisle, x0: 0.5, x1: site.width - 0.5 }], margin: 0.3 });
    aisle = r.aisle;
    zones = r.zones;
    shape = r.shape;
    if (r.shape === 'U') site._uDockWorld = canon.back({ ...site.dockOut });
    const before = prevMetrics;
    const met = commit(
      mkStep('yellow', 'Mejorar', 'Distribución por flujo de proceso', 'Ordenar las etapas en la secuencia del proceso',
        `Se ubicaron las ${seq.length} etapas en secuencia ${r.shape === 'U' ? 'en forma de U (el espacio no alcanza para una línea recta)' : 'en línea'} desde la recepción hasta el despacho, con un pasillo central de 1,6 m; servicios, almacenes y apoyo quedaron en la franja paralela.`,
        'El material avanza siempre hacia adelante: se elimina el desperdicio de transporte, se reducen esperas entre etapas y se separan las zonas húmedas (despulpado, fermentación, lavado) de las secas (trilla, empaque), lo que disminuye el riesgo de contaminación cruzada y de re-humectación del grano.'),
      aisle
    );
    steps[steps.length - 1].impact = `Recorrido ${f1(before.travel)} → ${f1(met.travel)} m (${pct(before.travel, met.travel)} %) · Retrocesos ${before.backtracks} → ${met.backtracks}`;
    const sm = staffingModel({ site: baseLayout.site, objects: prevWorld, metrics: met });
    const bott = sm.bottleneck;
    const wastes = [
      `Transporte: ${f1(met.travel)} m por lote; cada saco se carga y descarga varias veces.`,
      `Inventario: ${prevWorld.filter((o) => ['pallet_sacos', 'pallet_cajas'].includes(o.type)).length} estibas de producto en espera dentro de la planta.`,
      'Movimiento: búsqueda de herramientas y EPP lejos del puesto de trabajo.',
      `Esperas: ${bott ? `la etapa de ${bott.name} (${Math.round(bott.C)} kg/h) frena a las demás` : 'sin datos de capacidad'}.`,
      'Sobreproceso: re-secado o re-selección por no controlar humedad y defectos en la fuente.',
      'Sobreproducción: preparar más cajas de las que se despachan genera inventario y re-humectación.',
      'Defectos: granos vinagre/negros por fermentación o secado fuera de control; cajas fuera de 20 kg.',
      'Talento no utilizado: personal sin polivalencia ni participación en las mejoras.'
    ];
    note(
      mkStep('yellow', 'Analizar', 'Los 8 desperdicios (TIMWOODS)', 'Dónde se pierde valor en su planta',
        wastes.join('\n'),
        'Lean clasifica todo lo que consume recursos sin agregar valor para el cliente en 8 desperdicios. Nombrarlos en la propia planta permite priorizar: el transporte y las esperas se atacan con el layout (este nivel) y el cuello de botella con datos (Green Belt).',
        { list: wastes })
    );
  }

  // ===== GREEN BELT =====
  if (levels.includes('green')) {
    const worldNow = snapshotWorld(canon, objs);
    const sm = staffingModel({ site: baseLayout.site, objects: worldNow, metrics: prevMetrics });
    const bott = sm.bottleneck;
    const prod = opts.production;
    const demandKgH = prod ? (prod.dailyTargetKg || 0) / (prod.shiftHours || 8) : null;
    const alloc = sm.allocation(Math.max(1, staff));
    const capLines = sm.stages.map((s) => `${s.name}: ${Math.round(s.C)} kg/h (${s.machines} equipo/s)`);
    note(
      mkStep('green', 'Medir', 'Capacidad y cuello de botella (Teoría de Restricciones)', 'Encontrar la etapa que limita la planta',
        `${capLines.join(' · ') || 'Sin equipos con capacidad definida.'}\nCuello de botella: ${bott ? `${bott.name} (${Math.round(bott.C)} kg/h)` : '—'}. Con ${staff} persona(s) la planta produce ≈ ${Math.round(alloc.X)} kg/h.${demandKgH ? ` Demanda: ${Math.round(demandKgH)} kg/h (meta ${prod.dailyTargetKg} kg en ${prod.shiftHours} h) → takt ${(60 / Math.max(1, demandKgH / (prod.units?.kgPerCaja || 20))).toFixed(1)} min por caja.` : ''}`,
        'Una planta solo produce tan rápido como su etapa más lenta. Mejorar cualquier otra etapa no aumenta la producción: los recursos se concentran donde está la restricción.',
        { list: capLines })
    );
    const hasForklift = objs.some((o) => o.type === 'montacargas');
    const aisleW = hasForklift ? 3.0 : 2.4;
    site.dockOut = { ...origDockOut };
    const r = lineLayout(objs, site, { margin: 0.7, aisleW, gapGroup: 1.2, gapItem: 0.7, orient: 'flow', supportMode: 'affinity', buffer: true, bottleneckId: bott?.id, prodSide: 'low', extMode: 'cover' });
    resolveOverlaps(objs, site, { gap: 0.3, keepOut: [{ ...r.aisle, x0: 0.7, x1: site.width - 0.7 }], margin: 0.3 });
    aisle = r.aisle;
    zones = r.zones;
    shape = r.shape;
    if (r.shape === 'U') site._uDockWorld = canon.back({ ...site.dockOut });
    const before = prevMetrics;
    const met = commit(
      mkStep('green', 'Mejorar', 'Balanceo de línea, buffer y pasillos estándar', 'Proteger el cuello de botella y estandarizar la circulación',
        `Se reservó un buffer de producto en proceso (WIP) antes de ${bott ? bott.name : 'la etapa más lenta'} para que nunca se detenga por falta de material. Pasillo principal de ${aisleW} m (${hasForklift ? 'montacargas en doble sentido' : 'estibador y personas en doble sentido'}), pasillos de 1,2 m entre etapas y 0,7 m perimetrales para limpieza y control de plagas. ${r.orientUsed === 'across' ? 'Los equipos se orientaron con su frente hacia el pasillo (lado largo perpendicular al flujo) para que la línea quepa sin retrocesos.' : 'Los equipos se orientaron con su lado largo en la dirección del flujo.'}${r.shape === 'U' ? ' Como la línea recta no cabe con estos anchos, el flujo se dispuso en U (el despacho queda junto a la recepción).' : ''}`,
        'Una hora perdida en el cuello de botella es una hora perdida para toda la planta: el buffer lo protege de las variaciones de las etapas anteriores. Los anchos de pasillo estándar evitan choques y permiten mover estibas sin manipular sacos a mano; el espacio perimetral es un requisito de BPM.'),
      aisle
    );
    steps[steps.length - 1].impact = `Índice ${f1(before.score)} → ${f1(met.score)} · Recorrido ${f1(before.travel)} → ${f1(met.travel)} m`;
    const allocRows = alloc.rows.map((rw) => `${rw.name}: ${rw.people.toFixed(1)} persona(s), utilización ${Math.round(rw.util * 100)} %`);
    note(
      mkStep('green', 'Mejorar', 'Puntos de uso y balanceo de personal', 'Herramientas, EPP y personas donde se necesitan',
        `Herramientas, EPP, lavamanos y laboratorio quedaron junto a las etapas que los usan (matriz de relaciones). Personal sugerido con ${staff} persona(s): ${allocRows.join(' · ')}${alloc.transport > 0.05 ? ` · Transporte de material: ${alloc.transport.toFixed(1)} persona(s)` : ''}.`,
        'Cada viaje a buscar una herramienta o un elemento de protección es desperdicio de movimiento. Asignar personas en proporción a la carga de cada etapa evita que unas esperen mientras otras se saturan.',
        { list: allocRows })
    );
    const pccs = applicablePCC(prevWorld);
    note(
      mkStep('green', 'Controlar', 'Puntos Críticos de Control (HACCP)', 'Controlar el proceso, no solo el producto',
        `Se definieron ${pccs.length} puntos de control: ${pccs.map((p) => `${p.kind} ${p.title}`).join(' · ')}. Cada uno tiene límite crítico, frecuencia de monitoreo, responsable y acción correctiva (pestaña PCC).`,
        'Controlar humedad, pH, temperatura y peso en el momento en que ocurren evita reprocesos y lotes rechazados (ocratoxina, fermento, cajas fuera de peso). Es la fase "Controlar" de DMAIC aplicada a la inocuidad.')
    );
    const cap = prod ? boxCapability(prod.entries.flatMap((e) => e.weights || []), prod.units) : null;
    note(
      mkStep('green', 'Controlar', 'Capacidad del proceso de empaque (Cp / Cpk)', 'Cajas de 20 kg dentro de tolerancia',
        cap ? `Con ${cap.n} pesos registrados: media ${cap.mean.toFixed(2)} kg, desviación ${cap.sd.toFixed(3)} kg, Cp ${cap.cp.toFixed(2)}, Cpk ${cap.cpk.toFixed(2)} (nivel sigma ≈ ${cap.sigmaLevel.toFixed(1)}). ${cap.cpk >= 1.33 ? 'Proceso capaz.' : 'Proceso NO capaz: ajustar la báscula o el método de llenado.'}` : 'Registre al menos 25 pesos de caja en la pestaña Producción para calcular Cp y Cpk respecto a 20 kg ± 0,2 kg.',
        'El Cpk indica si el proceso de llenado produce cajas dentro de tolerancia de forma consistente. Un Cpk ≥ 1,33 evita regalar café (sobrepeso) o recibir reclamos (bajo peso).')
    );
  }

  // ===== BLACK BELT =====
  if (levels.includes('black')) {
    note(
      mkStep('black', 'Analizar', 'Planeación sistemática de la distribución (SLP)', 'Matriz de relaciones entre áreas',
        'Relaciones usadas: Laboratorio–Recepción (A, absolutamente necesaria), Cuarto frío–Producto terminado (A), Lavamanos–Entrada al proceso (A), Herramientas–Equipos (E), Reactivos–Laboratorio (E), Baños–Proceso (X: no deben abrir directamente al área de proceso), Reactivos–Producto (X: separación obligatoria).',
        'El método SLP de Muther convierte el conocimiento del proceso en una matriz de cercanía. Así la optimización matemática respeta lo que es obligatorio (inocuidad, seguridad) y no solo la distancia.')
    );
    const worldNow = snapshotWorld(canon, objs);
    const sm = staffingModel({ site: baseLayout.site, objects: worldNow, metrics: prevMetrics });
    const hasForklift = objs.some((o) => o.type === 'montacargas');
    const aisleW = hasForklift ? 3.0 : 2.4;
    const variants = [];
    const baseCanon = deepClone(objs);
    const siteCopy = () => ({ ...site, dockOut: { ...origDockOut }, _uDockWorld: undefined });
    for (const prodSide of ['low', 'high'])
      for (const shp of ['line', 'U'])
        for (const orient of shp === 'U' ? ['flow'] : ['flow', 'across'])
        for (const gap of [1.0, 1.2]) {
          const trial = deepClone(baseCanon);
          const s2 = siteCopy();
          const P = { margin: 0.7, aisleW, gapGroup: gap, gapItem: 0.6, orient, supportMode: 'affinity', exchange: true, buffer: true, bottleneckId: sm.bottleneck?.id, prodSide, shape: shp, extMode: 'cover' };
          let res;
          try {
            res = lineLayout(trial, s2, P);
          } catch {
            continue;
          }
          resolveOverlaps(trial, s2, { gap: 0.3, keepOut: res.aisle ? [{ ...res.aisle, x0: 0.7, x1: s2.width - 0.7 }] : [], margin: 0.3 });
          const world = trial.map((o) => canon.back({ ...o }));
          const uDock = res.shape === 'U' ? canon.back({ ...s2.dockOut }) : null;
          const met = computeMetrics({ site: { ...baseLayout.site, ...(uDock ? { dockOut: uDock } : {}) }, objects: world, aisle: canon.backRect(res.aisle) });
          // costo: flujo × distancia + relaciones de apoyo + penalizaciones
          const stageX = {};
          for (const g of stageGroups(trial)) stageX[g.stage.id] = g.c.x;
          let rel = 0;
          for (const o of trial) if (CLOSENESS[o.type]) rel += CLOSENESS[o.type] * Math.abs(o.x - supportTarget(o, stageX, s2));
          const cost = met.travel * 1.0 + rel * 0.15 + (100 - met.score) * 4 + met.overlaps * 50;
          variants.push({ trial, res, met, cost, label: `${res.shape === 'U' ? 'Celda en U' : 'Línea'} · producción al ${prodSide === 'low' ? 'norte' : 'sur'} · equipos ${res.orientUsed === 'across' ? 'de frente al pasillo' : 'a lo largo del flujo'} · separación ${gap} m`, s2 });
        }
    variants.sort((a, b) => a.cost - b.cost);
    const best = variants[0];
    if (best) {
      objs.splice(0, objs.length, ...best.trial);
      aisle = best.res.aisle;
      zones = best.res.zones;
      shape = best.res.shape;
      if (shape === 'U') site._uDockWorld = canon.back({ ...best.s2.dockOut });
      else delete site._uDockWorld;
    }
    const before = prevMetrics;
    const met = commit(
      mkStep('black', 'Mejorar', 'Optimización matemática del layout (CRAFT / intercambio por pares)', 'Elegir la mejor distribución posible',
        `Se evaluaron ${variants.length} alternativas (línea vs. celda en U, lado de producción, separaciones) con intercambio por pares de las áreas de apoyo y cobertura óptima de extintores. Ganadora: ${best ? best.label : '—'} (costo ${best ? Math.round(best.cost) : '—'} vs. peor ${variants.length ? Math.round(variants[variants.length - 1].cost) : '—'}).`,
        'En lugar de una sola idea, se compara de forma objetiva un conjunto de distribuciones con una función de costo (flujo × distancia + relaciones + seguridad). Es el enfoque de Black Belt: decidir con datos y modelos, no por intuición.'),
      aisle
    );
    steps[steps.length - 1].impact = `Índice ${f1(before.score)} → ${f1(met.score)} · Recorrido ${f1(before.travel)} → ${f1(met.travel)} m`;
    const pccs = applicablePCC(prevWorld).sort((a, b) => b.rpn - a.rpn);
    const fmea = pccs.slice(0, 5).map((p) => `${p.title}: S${p.S}×O${p.O}×D${p.D} = RPN ${p.rpn} → ${p.corrective}`);
    note(
      mkStep('black', 'Analizar', 'AMEF de los puntos críticos', 'Priorizar riesgos por número de prioridad (RPN)',
        fmea.join('\n') || 'Sin PCC aplicables.',
        'El Análisis de Modo y Efecto de Falla prioriza con números (Severidad × Ocurrencia × Detección). Atacar primero los RPN más altos da la mayor reducción de riesgo por cada peso invertido.',
        { list: fmea })
    );
    const sm2 = staffingModel({ site: baseLayout.site, objects: prevWorld, metrics: met });
    const prod = opts.production;
    const demandKgH = prod ? (prod.dailyTargetKg || 0) / (prod.shiftHours || 8) : null;
    const minDemand = demandKgH ? sm2.curve.find((p) => p.x >= demandKgH)?.n : null;
    note(
      mkStep('black', 'Mejorar', 'Dimensionamiento óptimo del personal (simulación)', 'Cuántas personas necesita realmente',
        `Mínimo: 1 persona (≈ ${Math.round(sm2.throughputFor(1))} kg/h rotando entre puestos). Punto óptimo: ${sm2.optimal} personas (95 % de la capacidad máxima). Máximo útil: ${sm2.maxUseful} personas (≈ ${Math.round(sm2.Xmax)} kg/h); más personal ya no aumenta la producción porque la limita ${sm2.bottleneck?.name || 'la capacidad de los equipos'}.${minDemand ? ` Para la meta diaria se requieren ${minDemand} personas.` : ''}`,
        'La simulación muestra la curva producción vs. personal: identifica cuándo agregar una persona aumenta la producción y cuándo solo aumenta el costo. Permite planear turnos con datos.')
    );
    note(
      mkStep('black', 'Mejorar', 'Diseño de experimentos (DOE) recomendado', 'Optimizar la calidad de taza con datos',
        'Fermentación: factorial 2³ con tiempo (18 h / 30 h), temperatura (18 °C / 24 °C) y tipo de fermentación (abierta / cerrada con levadura) → respuesta: puntaje de catación SCA y pH final. Secado: factorial 2² con temperatura del aire (40 °C / 50 °C) y espesor de capa (3 cm / 6 cm) → respuesta: humedad final y defectos.',
        'Un DOE cambia varios factores a la vez de forma planificada y revela interacciones (p. ej. tiempo × temperatura) que el método de "prueba y error" nunca detecta. Para un café Geisha, unos puntos de taza valen mucho dinero.')
    );
    note(
      mkStep('black', 'Controlar', 'Slotting ABC, Kanban y plan de control', 'Sostener la mejora',
        `Producto terminado y estibas de alta rotación (clase A) quedan más cerca del despacho; EPP y reactivos se reponen con Kanban usando los mínimos del inventario virtual. Cartas de control: X̄-R para peso de cajas, I-MR para humedad de secado y pH de fermentación.${prod && prod.defects?.units > 0 ? ` Nivel sigma actual con sus datos de defectos: ${sigmaFromDPMO((prod.defects.units / Math.max(1, prod.defects.opportunities)) * 1e6).toFixed(2)}σ.` : ''}`,
        'Ubicar lo que más se mueve donde menos se camina reduce el transporte diario. El Kanban evita quedarse sin EPP o reactivos sin sobre-inventariar. Las cartas de control detectan la deriva del proceso antes de que produzca defectos: es lo que hace que la mejora dure.')
    );
  }

  // Resultado final
  const finalWorld = snapshotWorld(canon, objs);
  for (const o of finalWorld) {
    o.x = Math.round(o.x * 100) / 100;
    o.z = Math.round(o.z * 100) / 100;
  }
  const outSite = { ...baseLayout.site };
  if (site._uDockWorld) outSite.dockOut = site._uDockWorld;
  const aisleWorld = aisle ? canon.backRect(aisle) : null;
  const zonesWorld = zones.map((z) => canon.backRect(z));
  const metricsAfter = computeMetrics({ site: outSite, objects: finalWorld, aisle: aisleWorld });
  const moves = diffMoves(baseWorld, finalWorld);
  return {
    belt: beltId,
    objects: finalWorld,
    site: outSite,
    aisle: aisleWorld,
    zones: zonesWorld,
    shape,
    steps,
    moves,
    metricsBefore: summarize(m0),
    metricsAfter: summarize(metricsAfter),
    fullMetrics: metricsAfter,
    ts: Date.now()
  };
}

export function summarize(m) {
  return {
    score: Math.round(m.score * 10) / 10,
    travel: Math.round(m.travel * 10) / 10,
    backtracks: m.backtracks,
    crossings: m.crossings,
    overlaps: m.overlaps,
    outside: m.outside.length,
    aisleBlocked: Math.round(m.aisleBlocked * 100),
    clutter: m.clutter.length,
    extCoverage: Math.round(m.extCoverage * 100),
    utilization: Math.round(m.utilization * 100),
    level: m.level.name,
    levelId: m.level.id,
    next: m.level.next || []
  };
}

export { computeMetrics, countOverlaps, centroid };
