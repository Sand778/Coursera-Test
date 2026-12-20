// Detección de equipos faltantes y de puntos de mejora (problemas del layout).
// Las sugerencias NO se agregan solas a la planta: el usuario decide con un botón.

import { getType, zoneOf, stageById } from '../core/catalog.js';
import { footprint } from './geometry.js';
import { stageGroups } from './metrics.js';

function has(objects, type) {
  return objects.some((o) => o.type === type);
}
function count(objects, type) {
  return objects.filter((o) => o.type === type).length;
}

/** Equipos/elementos que faltan según BPM, seguridad industrial y Lean. */
export function missingEquipment(objects, site) {
  const out = [];
  const zones = new Set(objects.map(zoneOf));
  const area = site.width * site.depth;
  const add = (type, why, priority, norm, zone = null) => out.push({ type, name: getType(type).name, why, priority, norm, zone });

  if ((zones.has('recepcion') || has(objects, 'tolva')) && !objects.some((o) => o.type === 'bascula' && zoneOf(o) === 'recepcion'))
    add('bascula', 'Sin báscula en recepción no se puede medir lo que entra (sacos, latas, kg): no hay base para calcular rendimiento ni detectar pérdidas.', 'alta', 'Six Sigma – Medir', 'recepcion');
  if ((zones.has('empaque') || zones.has('almacen_pt')) && !objects.some((o) => o.type === 'bascula' && ['empaque', 'almacen_pt'].includes(zoneOf(o))))
    add('bascula', 'Hace falta una báscula de verificación en empaque para garantizar cajas de 20 kg ± 0,2 kg (control de peso y carta X̄-R).', 'alta', 'PCC empaque / metrología', 'empaque');
  if (!has(objects, 'lavamanos'))
    add('lavamanos', 'Estación de lavado de manos a la entrada del área de proceso (buenas prácticas de manufactura).', 'alta', 'BPM – Res. 2674/2013');
  if (!has(objects, 'bano')) add('bano', 'Servicio sanitario para el personal, separado del área de proceso.', 'alta', 'BPM / SST');
  if (!has(objects, 'vestier')) add('vestier', 'Vestier con casilleros para cambio de ropa y dotación antes de entrar al proceso.', 'media', 'BPM');
  if (!has(objects, 'fuente_agua')) add('fuente_agua', 'Punto de hidratación para el personal: reduce fatiga y desplazamientos fuera de la planta.', 'media', 'SST – bienestar');
  const extNeeded = Math.max(2, Math.ceil(area / 200));
  const ext = count(objects, 'extintor');
  if (ext < extNeeded)
    out.push({ type: 'extintor', name: getType('extintor').name, count: extNeeded - ext, why: `Se recomiendan al menos ${extNeeded} extintores para ${Math.round(area)} m² (uno cada ~200 m² y a ≤ 15 m de recorrido); hay ${ext}.`, priority: 'alta', norm: 'NFPA 10 / NTC 2885' });
  if (!has(objects, 'botiquin')) add('botiquin', 'Botiquín / estación de primeros auxilios visible y señalizada.', 'alta', 'SST – Res. 0312/2019');
  if ((has(objects, 'almacen_reactivos') || has(objects, 'laboratorio')) && !has(objects, 'ducha_emergencia'))
    add('ducha_emergencia', 'Ducha y lavaojos de emergencia cerca de donde se manipulan reactivos.', 'media', 'SST – sustancias químicas');
  if (!has(objects, 'almacen_epp')) add('almacen_epp', 'Almacén de EPP en el punto de entrada para que nadie ingrese sin dotación.', 'media', 'SST');
  if (!has(objects, 'almacen_herramientas')) add('almacen_herramientas', 'Panel de herramientas con siluetas (5S – Seiton) cerca de los equipos.', 'media', '5S');
  if (!has(objects, 'laboratorio') && (zones.has('recepcion') || zones.has('clasificacion')))
    add('laboratorio', 'Punto de control de calidad para humedad, análisis físico y catación de cada lote.', 'media', 'Six Sigma – Medir/Controlar');
  if (!has(objects, 'caneca')) add('caneca', 'Punto ecológico para separar residuos (pulpa, cisco, empaques).', 'baja', 'Gestión ambiental');
  if (!has(objects, 'estibador') && !has(objects, 'montacargas') && objects.some((o) => ['pallet_cajas', 'pallet_sacos'].includes(o.type)))
    add('estibador', 'Estibador manual para mover estibas: reduce el transporte manual de sacos de 27 kg (riesgo ergonómico).', 'media', 'Lean – transporte / SST');
  if (zones.has('trilla') && zones.has('clasificacion') && !has(objects, 'banda'))
    add('banda', 'Banda o elevador entre trilla y clasificación para eliminar el acarreo manual.', 'baja', 'Lean – transporte');
  if (!has(objects, 'cuarto_frio') && objects.length > 6)
    add('cuarto_frio', 'Opcional: cuarto frío para conservar microlotes (p. ej. Geisha) y muestras con temperatura y humedad controladas.', 'baja', 'Calidad');
  return out;
}

/** Puntos de mejora: problemas detectados en el layout con su ubicación para el marcador 3D. */
export function improvementPoints(layout, metrics, staffModel = null) {
  const pts = [];
  const { objects, site } = layout;
  const at = (o) => ({ x: o.x, z: o.z, y: (o.h || 1) + 0.6 });

  for (const [a, b] of metrics.overlapPairs.slice(0, 12))
    pts.push({ kind: 'solape', severity: 'alta', title: `${a.name} se superpone con ${b.name}`, detail: 'Dos equipos ocupan el mismo espacio: es imposible operar o limpiar. Sepárelos o use un belt para reordenar.', pos: { x: (a.x + b.x) / 2, z: (a.z + b.z) / 2, y: Math.max(a.h, b.h) + 0.6 }, ids: [a.id, b.id] });
  for (const o of metrics.outside) pts.push({ kind: 'fuera', severity: 'alta', title: `${o.name} está fuera de la planta`, detail: 'El objeto sobresale de los límites del terreno definidos.', pos: at(o), ids: [o.id] });
  for (const o of metrics.aisleBlockers.slice(0, 10)) pts.push({ kind: 'pasillo', severity: 'media', title: `${o.name} obstruye el pasillo principal`, detail: 'El pasillo debe estar libre para la circulación segura de personas y estibas.', pos: at(o), ids: [o.id] });
  for (const o of metrics.clutter) pts.push({ kind: '5s', severity: 'media', title: `${o.name}: elemento innecesario`, detail: '5S – Seiri: clasificar y retirar lo que no agrega valor; llevar a la zona de etiqueta roja.', pos: at(o), ids: [o.id] });
  for (const [p0, p1] of metrics.backSegs) pts.push({ kind: 'retroceso', severity: 'media', title: `Retroceso de flujo: ${p0.label} → ${p1.label}`, detail: 'El material se devuelve hacia la entrada: más transporte y cruces con otros flujos (desperdicio de transporte).', pos: { x: p1.x, z: p1.z, y: 2.6 } });
  for (const c of metrics.crossPts) pts.push({ kind: 'cruce', severity: 'media', title: 'Cruce de flujos de material', detail: 'Los flujos se cruzan: riesgo de contaminación cruzada y de accidentes.', pos: { x: c.x, z: c.z, y: 2.2 } });
  for (const o of metrics.uncovered.slice(0, 6)) pts.push({ kind: 'extintor', severity: 'alta', title: `${o.name} sin extintor a ≤ 15 m`, detail: 'Ubique un extintor a una distancia de recorrido no mayor a 15 m.', pos: at(o), ids: [o.id] });
  for (const o of metrics.nearWall.slice(0, 6)) pts.push({ kind: 'bpm', severity: 'baja', title: `${o.name} pegado al muro`, detail: 'Deje al menos 0,5 m para limpieza, inspección y control de plagas (BPM).', pos: at(o), ids: [o.id] });
  if (staffModel?.bottleneck) {
    const g = stageGroups(objects).find((x) => x.stage.id === staffModel.bottleneck.id);
    if (g) pts.push({ kind: 'cuello', severity: 'alta', title: `Cuello de botella: ${g.stage.name}`, detail: `Capacidad ${Math.round(staffModel.bottleneck.C)} kg/h: limita toda la planta. Balancee la línea o agregue capacidad en esta etapa.`, pos: { x: g.c.x, z: g.c.z, y: 3.2 } });
  }
  if (metrics.sinkDist != null && metrics.sinkDist > 25) pts.push({ kind: 'bpm', severity: 'media', title: 'Lavamanos lejos del proceso', detail: `El lavamanos está a ${Math.round(metrics.sinkDist)} m del área de proceso más cercana.`, pos: { x: site.width / 2, z: site.depth / 2, y: 2 } });
  return pts;
}

/** Ubicación sugerida para agregar un equipo faltante. */
export function suggestPosition(type, objects, site) {
  const t = getType(type);
  const zone = t.zone;
  const sameZone = objects.filter((o) => zoneOf(o) === zone);
  let target;
  if (sameZone.length) target = { x: sameZone[0].x + 1.5, z: sameZone[0].z + 1.5 };
  else if (stageById[zone]) {
    const groups = stageGroups(objects);
    const g = groups.find((x) => x.stage.order > stageById[zone].order) || groups[groups.length - 1];
    target = g ? { x: g.c.x, z: g.c.z + 2 } : { x: site.width / 2, z: site.depth / 2 };
  } else if (type === 'extintor') target = { x: site.width * Math.random(), z: 0.4 };
  else target = { x: 2 + Math.random() * 3, z: site.depth - 2 - Math.random() * 2 };
  // buscar un hueco libre en espiral
  const probe = { w: t.w, d: t.d, rotY: 0 };
  for (let r = 0; r < 30; r += 0.75) {
    for (let a = 0; a < 16; a++) {
      const x = target.x + Math.cos((a / 16) * Math.PI * 2) * r;
      const z = target.z + Math.sin((a / 16) * Math.PI * 2) * r;
      const f = footprint({ ...probe, x, z });
      if (f.x0 < 0.3 || f.z0 < 0.3 || f.x1 > site.width - 0.3 || f.z1 > site.depth - 0.3) continue;
      const free = objects.every((o) => {
        const g = footprint(o);
        return !(f.x0 < g.x1 + 0.4 && f.x1 > g.x0 - 0.4 && f.z0 < g.z1 + 0.4 && f.z1 > g.z0 - 0.4);
      });
      if (free) return { x, z };
    }
  }
  return target;
}
