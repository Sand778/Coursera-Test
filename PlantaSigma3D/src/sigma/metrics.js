// Métricas del layout: distancia de transporte de material (diagrama de espagueti),
// retrocesos, cruces de flujo, solapes, pasillos obstruidos, cobertura de extintores,
// distancia a estaciones sanitarias, desorden (5S) e índice global 0–100.

import { STAGES, getType, zoneOf, stageById } from '../core/catalog.js';
import { footprint, rectOverlap, centroid, manhattan, segmentsCross, countOverlaps, dist } from './geometry.js';

// Elementos que van contra el muro por diseño (no cuentan como «pegados al muro» en BPM).
const WALL_TYPES = new Set(['extintor', 'botiquin', 'almacen_herramientas', 'almacen_epp', 'almacen_reactivos', 'estanteria', 'fuente_agua', 'lavamanos', 'ducha_emergencia', 'caneca', 'compresor', 'perchero_epp', 'estacion_limpieza', 'casilleros', 'carrete_manguera', 'panel_alarma', 'tablero_control', 'osmosis', 'ablandador', 'aire_acondicionado', 'meson_lab', 'nicho_lab', 'pediluvio', 'control_plagas', 'tablero_visual', 'cintillos', 'lavamanos_bano', 'inodoro', 'repisa_pared', 'estanteria_alambre', 'lavavajillas', 'lavadero']);

export function defaultDocks(site) {
  // Planta con flujo propio (p. ej. Boquete: del portón al cuarto frío) o con área de trabajo:
  // el flujo de material se mide entre esos puntos, no entre las puertas del edificio.
  if (site.flowDocks?.dockIn && site.flowDocks?.dockOut) return { dockIn: { ...site.flowDocks.dockIn }, dockOut: { ...site.flowDocks.dockOut } };
  const wa = site.workArea;
  if (wa?.dockIn && wa?.dockOut) return { dockIn: { ...wa.dockIn }, dockOut: { ...wa.dockOut } };
  return {
    dockIn: site.dockIn || { x: 0, z: site.depth * 0.5 },
    dockOut: site.dockOut || { x: site.width, z: site.depth * 0.5 }
  };
}

/** Etapas del proceso presentes en la planta, en orden, con sus objetos y centroide. */
export function stageGroups(objects) {
  const groups = [];
  for (const st of STAGES) {
    if (st.inFlow === false) continue;
    const objs = objects.filter((o) => zoneOf(o) === st.id && !getType(o.type).clutter);
    if (!objs.length) continue;
    groups.push({ stage: st, objs, c: centroid(objs) });
  }
  return groups;
}

/** Ruta del material: muelle de recepción → etapas en orden → muelle de despacho. */
export function flowPath(objects, site) {
  const { dockIn, dockOut } = defaultDocks(site);
  const groups = stageGroups(objects);
  // Planta con recorrido definido (puertas, pasillos): puntos fijos + centro de cada etapa
  if (site.flowRoute?.length) {
    const byStage = Object.fromEntries(groups.map((g) => [g.stage.id, g]));
    const pts = [];
    for (const p of site.flowRoute) {
      if (p.stage) {
        const g = byStage[p.stage];
        if (g) pts.push({ x: g.c.x, z: g.c.z, label: g.stage.name, stage: g.stage.id });
      } else pts.push({ x: p.x, z: p.z, label: p.label || '', stage: null, via: true });
    }
    if (pts.length >= 2) return pts;
  }
  const pts = [{ ...dockIn, label: 'Entrada', stage: null }];
  for (const g of groups) pts.push({ x: g.c.x, z: g.c.z, label: g.stage.name, stage: g.stage.id });
  pts.push({ ...dockOut, label: 'Despacho', stage: null });
  return pts;
}

export function computeMetrics(layout) {
  const { objects, site } = layout;
  const aisle = layout.aisle || null;
  const area = site.width * site.depth;
  const path = flowPath(objects, site);
  const { dockIn, dockOut } = defaultDocks(site);

  // Distancia de transporte (rectilínea) a lo largo del flujo
  let travel = 0;
  for (let i = 1; i < path.length; i++) travel += manhattan(path[i - 1], path[i]);
  // recorrido mínimo posible (si la planta lo define: p. ej. una línea fija en U)
  const lowerBound = Math.max(1, site.minTravel || manhattan(dockIn, dockOut));

  // Retrocesos: el flujo se devuelve (giro > 120° entre tramos consecutivos de más de 1 m)
  let backtracks = 0;
  const backSegs = [];
  let prevDir = null;
  for (let i = 1; i < path.length; i++) {
    const p0 = path[i - 1];
    const p1 = path[i];
    const dx = p1.x - p0.x;
    const dz = p1.z - p0.z;
    const l = Math.hypot(dx, dz);
    if (l < 1.5) continue;
    const dir = { x: dx / l, z: dz / l };
    if (prevDir && dir.x * prevDir.x + dir.z * prevDir.z < -0.7) {
      backtracks++;
      backSegs.push([p0, p1]);
    }
    prevDir = dir;
  }
  // Cruces de flujo
  let crossings = 0;
  const crossPts = [];
  for (let i = 1; i < path.length; i++) {
    for (let j = i + 2; j < path.length; j++) {
      if (segmentsCross(path[i - 1], path[i], path[j - 1], path[j])) {
        crossings++;
        crossPts.push({ x: (path[i - 1].x + path[i].x) / 2, z: (path[i - 1].z + path[i].z) / 2 });
      }
    }
  }

  const overlaps = countOverlaps(objects, 0);
  const overlapPairs = (countOverlaps.lastPairs || []).slice();

  // Fuera de la planta
  const outside = objects.filter((o) => {
    const f = footprint(o);
    return f.x0 < -0.05 || f.z0 < -0.05 || f.x1 > site.width + 0.05 || f.z1 > site.depth + 0.05;
  });

  // Pasillo principal obstruido
  let aisleBlocked = 0;
  const aisleBlockers = [];
  if (aisle) {
    const aArea = (aisle.x1 - aisle.x0) * (aisle.z1 - aisle.z0);
    let blocked = 0;
    for (const o of objects) {
      if (o.y > 0.05 || getType(o.type).vehicle) continue;
      const ov = rectOverlap(footprint(o), aisle);
      if (ov) {
        blocked += ov.area;
        aisleBlockers.push(o);
      }
    }
    aisleBlocked = aArea > 0 ? Math.min(1, blocked / aArea) : 0;
  }

  // Desorden: elementos innecesarios fuera de la zona de etiqueta roja
  const clutter = objects.filter((o) => getType(o.type).clutter && zoneOf(o) !== 'cuarentena');

  // Cobertura de extintores (distancia de recorrido ≤ 15 m a cada equipo de proceso)
  const ext = objects.filter((o) => o.type === 'extintor');
  const proc = objects.filter((o) => stageById[zoneOf(o)] && !getType(o.type).clutter);
  const uncovered = proc.filter((p) => !ext.some((e) => manhattan(e, p) <= 15));
  const extCoverage = proc.length ? 1 - uncovered.length / proc.length : 1;

  // Estación sanitaria (lavamanos) cerca de las áreas de proceso (≤ 25 m)
  const sinks = objects.filter((o) => o.type === 'lavamanos');
  const groups = stageGroups(objects);
  const sinkDist = groups.length && sinks.length ? Math.min(...groups.map((g) => Math.min(...sinks.map((s) => manhattan(s, g.c))))) : null;

  // Plantas con puestos definidos: distancia media de cada puesto al lavamanos más cercano
  let stationSinkPenalty = 0;
  let stationSinkDist = null;
  if (site.workstations?.length && sinks.length) {
    stationSinkDist = site.workstations.reduce((a, w) => a + Math.min(...sinks.map((s) => manhattan(s, w))), 0) / site.workstations.length;
    stationSinkPenalty = Math.max(0, Math.min(4, (stationSinkDist - 4) * 0.5));
  }
  // Plantas con plan de canastas: altura máxima y canastas vacías a la mano de quien llena
  let cratePenalty = 0;
  let cratesAtHand = null;
  const cf = site.crateFlow;
  if (cf) {
    const wa = site.workArea || { x0: 0, z0: 0, x1: site.width, z1: site.depth };
    const cr = objects.filter((o) => o.type === 'canastas' && o.x >= wa.x0 && o.x <= wa.x1 && o.z >= wa.z0 && o.z <= wa.z1);
    if (cr.some((o) => Math.round(o.h / 0.31) > cf.maxLevels)) cratePenalty += 3;
    const fp = cf.fillPoint;
    cratesAtHand = cr
      .filter((o) => {
        const f = footprint(o);
        return Math.hypot(Math.max(f.x0 - fp.x, 0, fp.x - f.x1), Math.max(f.z0 - fp.z, 0, fp.z - f.z1)) <= 1.2;
      })
      .reduce((a, o) => a + Math.max(1, Math.round(o.w / 0.6)) * Math.max(1, Math.round(o.d / 0.4)) * Math.max(1, Math.round(o.h / 0.31)), 0);
    const need = cf.perHour || 30;
    cratePenalty += cratesAtHand >= need / 2 ? 0 : cratesAtHand >= need / 4 ? 2 : 4;
  }

  // Equipos pegados a muros (< 0,4 m): dificultan limpieza y control de plagas (BPM)
  const nearWall = objects.filter((o) => {
    if (o.fixed || (o.y || 0) > 0.05 || WALL_TYPES.has(o.type) || getType(o.type).room) return false;
    const f = footprint(o);
    return f.x0 < 0.4 || f.z0 < 0.4 || f.x1 > site.width - 0.4 || f.z1 > site.depth - 0.4;
  });

  // Desalineación (rotaciones fuera de múltiplos de 90°)
  const misaligned = objects.filter((o) => Math.abs(((o.rotY % 90) + 90) % 90) > 1 && Math.abs((((o.rotY % 90) + 90) % 90) - 90) > 1);

  const used = objects.reduce((a, o) => a + (o.y > 0.05 ? 0 : o.w * o.d), 0);
  const travelRatio = Math.min(1, lowerBound / Math.max(travel, lowerBound));

  // Penalizaciones → índice 0..100
  const penalties = {
    solapes: Math.min(30, overlaps * 5),
    fuera: Math.min(20, outside.length * 6),
    retrocesos: Math.min(20, backtracks * 5),
    cruces: Math.min(15, crossings * 3),
    pasillo: aisle ? aisleBlocked * 30 + Math.max(0, (site.aisleMin || 2.4) - Math.min(aisle.x1 - aisle.x0, aisle.z1 - aisle.z0)) * 4 : 8,
    desorden: Math.min(12, clutter.length * 3),
    extintores: (1 - extCoverage) * 12,
    sanitario: sinks.length ? (sinkDist > 25 ? 4 : 0) + stationSinkPenalty : 6,
    canastas: cratePenalty,
    muros: Math.min(6, nearWall.length * 0.8),
    alineacion: Math.min(6, misaligned.length * 0.7)
  };
  const totalPenalty = Object.values(penalties).reduce((a, b) => a + b, 0);
  const score = Math.max(0, Math.min(100, 100 - totalPenalty - (1 - travelRatio) * 30));

  return {
    travel,
    lowerBound,
    travelRatio,
    backtracks,
    backSegs,
    crossings,
    crossPts,
    overlaps,
    overlapPairs,
    outside,
    aisleBlocked,
    aisleBlockers,
    clutter,
    extCoverage,
    uncovered,
    sinkDist,
    stationSinkDist,
    cratesAtHand,
    nearWall,
    misaligned,
    utilization: used / area,
    penalties,
    score,
    level: maturity({ overlaps, outside, clutter, aisleBlocked, misaligned, backtracks, crossings, travelRatio, extCoverage, nearWall, score, aisle, sinks: sinks.length, aisleMin: site.aisleMin || 2.4 }),
    path
  };
}

/**
 * Nivel de madurez del layout según criterios acumulativos de cada belt:
 * White = 5S (sin desorden, sin solapes, pasillo libre, alineado); Yellow = flujo sin
 * retrocesos ni cruces; Green = pasillos estándar, BPM y extintores; Black = optimizado.
 */
export function maturity(m) {
  const aisleW = m.aisle ? Math.min(m.aisle.x1 - m.aisle.x0, m.aisle.z1 - m.aisle.z0) : 0;
  const white = m.clutter.length === 0 && m.overlaps === 0 && m.outside.length === 0 && m.aisle && m.aisleBlocked < 0.05 && m.misaligned.length === 0;
  const yellow = white && m.backtracks === 0 && m.crossings === 0 && m.travelRatio >= 0.45;
  const aisleMin = m.aisleMin || 2.4;
  const green = yellow && aisleW >= aisleMin - 0.1 && m.nearWall.length === 0 && m.extCoverage >= 0.5 && m.sinks > 0;
  const black = green && m.extCoverage >= 0.9 && m.score >= 85;
  const need = [];
  if (!white) {
    if (m.clutter.length) need.push(`retirar ${m.clutter.length} elemento(s) innecesario(s)`);
    if (m.overlaps) need.push(`corregir ${m.overlaps} solape(s)`);
    if (m.outside.length) need.push('ubicar todo dentro de la planta');
    if (!m.aisle || m.aisleBlocked >= 0.05) need.push('despejar un pasillo principal');
    if (m.misaligned.length) need.push(`alinear ${m.misaligned.length} equipo(s) a 90°`);
  } else if (!yellow) {
    if (m.backtracks) need.push(`eliminar ${m.backtracks} retroceso(s) de flujo`);
    if (m.crossings) need.push(`eliminar ${m.crossings} cruce(s) de flujo`);
    if (m.travelRatio < 0.45) need.push('reducir la distancia de transporte');
  } else if (!green) {
    if (aisleW < aisleMin - 0.1) need.push(`pasillo principal ≥ ${String(aisleMin).replace('.', ',')} m`);
    if (m.nearWall.length) need.push(`separar ${m.nearWall.length} equipo(s) de los muros`);
    if (m.extCoverage < 0.5) need.push('mejorar la cobertura de extintores');
    if (!m.sinks) need.push('agregar un lavamanos (estación sanitaria)');
  } else if (!black) {
    if (m.extCoverage < 0.9) need.push('cobertura de extintores ≥ 90 % (agregue extintores)');
    if (m.score < 85) need.push('índice del layout ≥ 85');
  }
  const r = black ? { id: 'black', name: 'Nivel Black Belt' } : green ? { id: 'green', name: 'Nivel Green Belt' } : yellow ? { id: 'yellow', name: 'Nivel Yellow Belt' } : white ? { id: 'white', name: 'Nivel White Belt' } : { id: 'none', name: 'Por debajo de White Belt' };
  r.next = need;
  return r;
}

/** Diferencia entre dos conjuntos de objetos: lista de movimientos/rotaciones. */
export function diffMoves(before, after) {
  const byId = Object.fromEntries(before.map((o) => [o.id, o]));
  const moves = [];
  for (const o of after) {
    const b = byId[o.id];
    if (!b) continue;
    const d = dist(b, o);
    const r = Math.abs(((o.rotY - b.rotY + 540) % 360) - 180);
    if (d > 0.05 || r > 1) moves.push({ id: o.id, name: o.name, type: o.type, from: { x: b.x, z: b.z, rotY: b.rotY }, to: { x: o.x, z: o.z, rotY: o.rotY }, distance: d, rotation: r });
  }
  return moves;
}

export function compassDir(dx, dz) {
  const ang = Math.atan2(dz, dx) * (180 / Math.PI); // 0 = este, 90 = sur
  const dirs = ['al este', 'al sureste', 'al sur', 'al suroeste', 'al oeste', 'al noroeste', 'al norte', 'al noreste'];
  const idx = Math.round(((ang + 360) % 360) / 45) % 8;
  return dirs[idx];
}

export function describeMove(m) {
  const parts = [];
  if (m.distance > 0.05) parts.push(`${m.distance.toFixed(1)} m ${compassDir(m.to.x - m.from.x, m.to.z - m.from.z)}`);
  if (m.rotation > 1) parts.push(`girado ${Math.round(m.rotation)}°`);
  return `${m.name}: ${parts.join(' y ')} → (${m.to.x.toFixed(1)}; ${m.to.z.toFixed(1)})`;
}
