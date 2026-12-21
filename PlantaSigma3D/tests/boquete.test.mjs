// Planta real «Boquete»: el modelo desde fotos, los belts dentro de la sala de proceso,
// las recomendaciones por nivel y la calibración con medidas reales.
import test from 'node:test';
import assert from 'node:assert/strict';
import { buildPlant, builtinById } from '../src/plants/index.js';
import { applyStageOrder } from '../src/core/catalog.js';
import { applyPlantConfig } from '../src/plants/config.js';
import { staffingModel } from '../src/sigma/staffing.js';
import { applicablePCC } from '../src/sigma/haccp.js';
import { optimizeBelt, computeMetrics } from '../src/sigma/belts.js';
import { footprint } from '../src/sigma/geometry.js';
import { scaleLayout } from '../src/plants/plantTools.js';

const def = builtinById.boquete;

function plant() {
  applyPlantConfig(def.site);
  return buildPlant(def);
}
const reset = () => applyPlantConfig(null);

test('el modelo base no tiene solapes ni objetos fuera de la planta', () => {
  const { site, objects } = plant();
  const m = computeMetrics({ site, objects });
  assert.equal(m.overlaps, 0);
  assert.equal(m.outside.length, 0);
  assert.ok(objects.length >= 35);
  reset();
});

test('los belts solo mueven la sala de proceso y respetan zonas libres y equipos fijos', () => {
  const { site, objects } = plant();
  const byId = Object.fromEntries(objects.map((o) => [o.id, o]));
  const wa = site.workArea;
  let prev = computeMetrics({ site, objects }).score;
  for (const b of ['white', 'yellow', 'green', 'black']) {
    const r = optimizeBelt({ site, objects }, b, { staff: 4, recommendations: def.recommendations });
    assert.equal(r.fullMetrics.overlaps, 0, `${b}: solapes`);
    assert.ok(r.metricsAfter.score >= prev - 3, `${b}: el índice no debe empeorar (${prev} → ${r.metricsAfter.score})`);
    prev = r.metricsAfter.score;
    for (const o of r.objects) {
      const base = byId[o.id];
      if (!base) continue; // elemento nuevo recomendado
      if (base.fixed) assert.ok(Math.abs(o.x - base.x) < 1e-6 && Math.abs(o.z - base.z) < 1e-6, `${b}: ${o.name} es fijo`);
      const inside = base.x >= wa.x0 && base.x <= wa.x1 && base.z >= wa.z0 && base.z <= wa.z1;
      if (inside && !base.fixed) {
        const f = footprint(o);
        for (const k of site.keepOut) {
          const ox = Math.min(f.x1, k.x1) - Math.max(f.x0, k.x0);
          const oz = Math.min(f.z1, k.z1) - Math.max(f.z0, k.z0);
          assert.ok(!(ox > 0.15 && oz > 0.15), `${b}: ${o.name} invade «${k.label}»`);
        }
      }
    }
    if (b === 'black') {
      assert.equal(r.metricsAfter.levelId, 'black');
      assert.equal(r.metricsAfter.backtracks, 0);
    }
  }
  reset();
});

test('cada belt agrega los elementos recomendados de su nivel (lavamanos, EPP, extintores…)', () => {
  const { site, objects } = plant();
  const white = optimizeBelt({ site, objects }, 'white', { staff: 4, recommendations: def.recommendations });
  const green = optimizeBelt({ site, objects }, 'green', { staff: 4, recommendations: def.recommendations });
  const types = (r) => r.objects.filter((o) => o.proposed).map((o) => o.type);
  assert.ok(types(white).includes('extintor'));
  assert.ok(white.objects.some((o) => o.recId === 'lavamanos-entrada'));
  assert.ok(!white.objects.some((o) => o.recId === 'lavamanos-linea'));
  assert.ok(green.objects.some((o) => o.recId === 'lavamanos-linea'));
  assert.ok(types(green).includes('perchero_epp'));
  assert.ok(green.steps.some((s) => s.tool === 'Elementos nuevos para su planta' && s.belt === 'green'));
  // si ya está en la planta, no se duplica
  const withSink = [...objects, { ...objects[0], id: 'x1', type: 'lavamanos', recId: 'lavamanos-entrada', x: 2.7, z: 3.8, w: 0.6, d: 0.45, h: 1, fixed: false }];
  const g2 = optimizeBelt({ site, objects: withSink }, 'green', { staff: 4, recommendations: def.recommendations });
  assert.equal(g2.objects.filter((o) => o.recId === 'lavamanos-entrada').length, 1);
  reset();
});

test('la calibración escala muros, recintos y posiciones a las medidas reales', () => {
  const { site, objects } = plant();
  const r = scaleLayout(site, objects, 10 / site.width, 24 / site.depth);
  assert.equal(r.site.width, 10);
  assert.equal(r.site.depth, 24);
  const cold = r.objects.find((o) => o.type === 'cuarto_frio');
  assert.ok(Math.abs(cold.w - 3.2 * (10 / 9.5)) < 0.02);
  const scale = r.objects.find((o) => o.type === 'despulpadora_dph3');
  assert.equal(scale.w, 0.75); // las medidas de los equipos no cambian
  assert.ok(Math.abs(r.site.workArea.x1 - 7.2 * (10 / 9.5)) < 1e-9);
  reset();
});

test('flujo real de la cereza: recepción → flotación → secado → pesaje → pallets → cuarto frío', () => {
  const { site, objects } = plant();
  const m = computeMetrics({ site, objects });
  const stages = m.path.filter((p) => p.stage).map((p) => p.label);
  assert.deepEqual(stages, ['Recepción de sacos', 'Flotación con ozono', 'Secado por aire', 'Llenado y pesaje (20 kg)', 'Pallets por finca']);
  // la flecha pasa por el pasillo, entra al cuarto frío y termina en el portón (despacho a Panamá)
  const inCorridor = m.path.slice(1).some((b, i) => {
    const a = m.path[i];
    return [0.25, 0.5, 0.75].some((t) => {
      const x = a.x + (b.x - a.x) * t;
      const z = a.z + (b.z - a.z) * t;
      return x > 3.2 && x < 4.4 && z > 4 && z < 8.45;
    });
  });
  assert.ok(inCorridor, 'la flecha pasa por el pasillo');
  assert.ok(/Panamá/.test(m.path[m.path.length - 1].label));
  // y no pasa por encima del baño ni de la oficina
  const forbidden = [{ x0: 4.45, x1: 6.45, z0: 4.05, z1: 7.7 }, { x0: 4.45, x1: 7.15, z0: 8.5, z1: 9.7 }];
  for (let i = 1; i < m.path.length; i++) {
    const a = m.path[i - 1];
    const b = m.path[i];
    for (let t = 0; t <= 1; t += 0.05) {
      const x = a.x + (b.x - a.x) * t;
      const z = a.z + (b.z - a.z) * t;
      assert.ok(!forbidden.some((r) => x > r.x0 && x < r.x1 && z > r.z0 && z < r.z1), `tramo ${a.label} → ${b.label} pasa por (${x.toFixed(1)}, ${z.toFixed(1)})`);
    }
  }
  const inRoom = (o) => o.z > 8.45 && o.z < 23.5;
  assert.ok(!objects.some((o) => ['hidrolavadora', 'manguera'].includes(o.type) && inRoom(o)), 'sin hidrolavadora ni mangueras en la sala durante la producción');
  assert.equal(m.backtracks, 0);
  // el secador está pegado y perpendicular a la flotación
  const washer = objects.find((o) => o.type === 'lavadora_burbujas');
  const dryer = objects.find((o) => o.type === 'secador_aire');
  assert.notEqual(washer.rotY % 180, dryer.rotY % 180);
  const fw = footprint(washer);
  const fd = footprint(dryer);
  assert.ok(Math.abs(fw.z1 - fd.z0) < 0.05 && fd.x1 >= fw.x0 && fd.x0 <= fw.x1);
  reset();
});

test('personal: 3 puestos fijos + 1 ayudante; con 4 se llega a la capacidad', () => {
  const { site, objects } = plant();
  const sm = staffingModel({ site, objects });
  assert.equal(sm.crew.min, 3);
  assert.equal(sm.optimal, 4);
  assert.ok(sm.maxUseful >= 4);
  assert.ok(sm.throughputFor(4) >= sm.Xmax * 0.99);
  assert.ok(sm.throughputFor(3) < sm.throughputFor(4));
  assert.ok(sm.throughputFor(1) > 0);
  reset();
});

test('PCC propios de la planta (ozono, pesaje 20 kg con cintillo)', () => {
  const { objects } = plant();
  const pcc = applicablePCC(objects);
  assert.ok(pcc.some((p) => /ozon/i.test(p.title)));
  assert.ok(pcc.some((p) => /20 kg/.test(p.title) && /cintillo/i.test(p.title)));
  reset();
  assert.ok(!applicablePCC(objects).some((p) => /ozon/i.test(p.title)));
});

test('lavamanos y fuentes: en pared, no los mueve ningún belt y Black elige la mejor pared', () => {
  const { site, objects } = plant();
  const green = optimizeBelt({ site, objects }, 'green', { staff: 4, recommendations: def.recommendations });
  const black = optimizeBelt({ site, objects }, 'black', { staff: 4, recommendations: def.recommendations });
  const g = green.objects.find((o) => o.recId === 'lavamanos-linea');
  const b = black.objects.find((o) => o.recId === 'lavamanos-linea');
  assert.ok(g.x > 6.5, 'Green: pared de las ventanas');
  assert.ok(b.z > 23, 'Black: pared del fondo, detrás de quien llena');
  assert.ok(black.fullMetrics.stationSinkDist < green.fullMetrics.stationSinkDist);
  // un lavamanos que ya está en la planta no se mueve en ningún belt y nada lo invade
  const sink = { ...objects[0], id: 'sink1', type: 'lavamanos', name: 'Lavamanos', x: 0.35, z: 18.5, rotY: 270, w: 0.6, d: 0.45, h: 1, fixed: false, zone: 'servicios', source: 'usuario' };
  for (const belt of ['white', 'yellow', 'green', 'black']) {
    const r = optimizeBelt({ site, objects: [...objects, sink] }, belt, { staff: 4, recommendations: def.recommendations });
    const s2 = r.objects.find((o) => o.id === 'sink1');
    assert.deepEqual([s2.x, s2.z, s2.fixed], [0.35, 18.5, false], belt);
    const zone = { x0: 0.1 - 0.0, x1: 0.58 + 0.5, z0: 18.2 - 0.5, z1: 18.8 + 0.5 };
    const intr = r.objects.filter((o) => o.id !== 'sink1' && (o.y || 0) < 0.6 && !(footprint(o).x1 <= zone.x0 || footprint(o).x0 >= zone.x1 || footprint(o).z1 <= zone.z0 || footprint(o).z0 >= zone.z1));
    assert.deepEqual(intr.map((o) => o.name), [], `${belt}: nada invade el espacio del lavamanos`);
  }
  reset();
});

test('canastas: máximo 6 de alto, supermercado junto a quien llena y los equipos no se mueven', () => {
  const { site, objects } = plant();
  const m0 = computeMetrics({ site, objects });
  let prev = m0.score;
  for (const belt of ['white', 'yellow', 'green', 'black']) {
    const r = optimizeBelt({ site, objects }, belt, { staff: 4, recommendations: def.recommendations });
    const crates = r.objects.filter((o) => o.type === 'canastas' && o.z > 8.45 && o.z < 23.5);
    assert.ok(crates.every((o) => Math.round(o.h / 0.31) <= 6), `${belt}: máximo 6 de alto`);
    if (belt !== 'white') assert.ok(r.fullMetrics.cratesAtHand >= 15, `${belt}: canastas a la mano`);
    assert.ok(r.metricsAfter.score >= prev - 0.5, `${belt}: el índice no baja`);
    prev = r.metricsAfter.score;
    for (const o of objects.filter((x) => x.fixed)) {
      const a = r.objects.find((x) => x.id === o.id);
      assert.ok(Math.abs(a.x - o.x) < 1e-6 && Math.abs(a.z - o.z) < 1e-6, `${belt}: ${o.name} no se mueve`);
    }
  }
  assert.ok(m0.cratesAtHand < 15);
  reset();
});

test('no hay zona de fermentación: el tanque y los chillers solo están guardados en la bodega', () => {
  const { site, objects } = plant();
  assert.ok(!objects.some((o) => o.type === 'recinto_pvc' || o.zone === 'fermentacion'));
  assert.ok(objects.filter((o) => ['fermentador_inox', 'chiller'].includes(o.type)).every((o) => o.z > 23.5), 'tanque y chillers en la bodega');
  assert.ok(!site.rooms.some((r) => /ferment/i.test(r.name)));
  assert.ok(!applicablePCC(objects).some((p) => /ferment/i.test(p.title) && p.zone === 'fermentacion'));
  for (const belt of ['white', 'black']) {
    const r = optimizeBelt({ site, objects }, belt, { staff: 4, recommendations: def.recommendations });
    assert.ok(!r.objects.some((o) => o.zone === 'fermentacion'));
    assert.equal(r.fullMetrics.overlaps, 0);
  }
  reset();
});

test('pared del pasillo termina en el quiebre; oficina mirando a la pared; canastas solo junto al secado y al pesaje', () => {
  const { site, objects } = plant();
  const corridorWall = site.walls.find((w) => w.a[0] === 4.4 && w.b[0] === 4.4);
  assert.equal(Math.max(corridorWall.a[1], corridorWall.b[1]), 8.45);
  const chair = objects.find((o) => /Silla .*oficina/.test(o.name));
  assert.equal(chair.rotY, 180); // mira al norte (a la pared)
  const bench = objects.find((o) => o.type === 'meson_lab');
  assert.ok(Math.abs(footprint(bench).z0 - 8.45) < 0.02, 'mesón contra la pared del quiebre');
  for (const c of objects.filter((o) => o.type === 'canastas' && o.z > 8.45 && o.z < 23.5)) assert.ok(c.z > 16 && c.z < 23.5, `${c.name} junto al secado o al pesaje`);
  reset();
});

test('la línea está al fondo de la sala, casi pegada a la pared, junto a la bodega', () => {
  const { objects } = plant();
  const fw = footprint(objects.find((o) => o.type === 'lavadora_burbujas'));
  const fd = footprint(objects.find((o) => o.type === 'secador_aire'));
  assert.ok(fw.z0 > 16.5 && fd.z1 > 21, 'flotación y secador al fondo');
  assert.ok(7.2 - fw.x1 < 0.8, 'flotación a menos de 0,8 m de la pared de las ventanas');
  assert.ok(23.5 - fd.z1 < 2.2, 'secador a ~2 m de la pared del fondo');
  reset();
});

test('bodega detrás de la sala: cortina de PVC, paso con marco, salida de emergencia y lo guardado', () => {
  const { site, objects } = plant();
  assert.ok(site.rooms.some((r) => /Bodega/.test(r.name) && r.z0 === 23.5 && r.z1 > 27));
  const back = site.walls.find((w) => w.a[1] === 23.5 && w.b[1] === 23.5);
  assert.deepEqual(back.openings.map((o) => o.kind), ['pvc', 'frame']);
  assert.ok(site.walls.some((w) => w.a[1] === 29 && w.b[1] === 29 && w.openings?.some((o) => o.kind === 'door')), 'salida de emergencia');
  const inBod = objects.filter((o) => o.z > 23.5);
  for (const t of ['canastas', 'fermentador_inox', 'chiller', 'hidrolavadora', 'estanteria_alambre', 'calentador', 'lavavajillas', 'barril', 'bidones', 'mesa']) assert.ok(inBod.some((o) => o.type === t), t);
  const m = computeMetrics({ site, objects });
  assert.equal(m.overlaps, 0);
  assert.equal(m.outside.length, 0);
  reset();
});

test('la bodega se ordena por belt: canastas a 7 de alto, salida libre, zonas y kanban', () => {
  const { site, objects } = plant();
  const levels = ['white', 'yellow', 'green', 'black'];
  levels.forEach((belt, i) => {
    const r = optimizeBelt({ site, objects }, belt, { staff: 4, recommendations: def.recommendations });
    const areaSteps = r.steps.filter((s) => s.area === 'bodega');
    assert.equal(areaSteps.length, i + 1, `${belt}: un paso de bodega por nivel`);
    const bc = r.objects.find((o) => o.role === 'bod_canastas');
    assert.ok(Math.round(bc.h / 0.31) <= 7, `${belt}: canastas de la bodega a máximo 7 de alto`);
    const lad = r.objects.find((o) => o.role === 'escalera');
    assert.ok(lad.z > 23.5, `${belt}: la escalera de la sala se guarda en la bodega`);
    assert.ok(r.zones.some((z) => /salida de emergencia/i.test(z.label || '')));
    if (i >= 1) assert.ok(r.zones.some((z) => /Canastas limpias/.test(z.label || '')));
    assert.equal(r.fullMetrics.overlaps, 0);
  });
  reset();
});

test('baño con vestíbulo, lavamanos, inodoro, ducha y ventanita; cuarto frío vacío', () => {
  const { site, objects } = plant();
  for (const t of ['lavamanos_bano', 'inodoro', 'ducha_bano']) {
    const f = footprint(objects.find((o) => o.type === t));
    assert.ok(f.x0 >= 4.4 && f.x1 <= 6.5 && f.z0 >= 5.1 && f.z1 <= 7.75, `${t} dentro del baño`);
  }
  const east = site.walls.find((w) => w.a[0] === 6.5 && w.b[0] === 6.5 && w.kind === 'exterior');
  assert.ok(east.openings.some((o) => o.kind === 'window' && o.at > 5.1 && o.at < 7.7), 'ventanita del baño');
  assert.ok(site.rooms.some((r) => r.name === 'Vestíbulo') && site.rooms.some((r) => r.name === 'Baño'));
  const cold = objects.find((o) => o.type === 'cuarto_frio');
  assert.ok(cold.params.empty && cold.params.floor === 'diamond');
  assert.equal(def.photos.length, 60);
  assert.equal(new Set(def.photos.map((p) => p.n)).size, 60);
  reset();
});

test('datos de placa: flotación TS-X200E y secador TS-ZD15, 5,1 kW, capacidad de referencia y energía por lote', async () => {
  const { linePower, batchEnergy } = await import('../src/prod/energy.js');
  const { objects } = plant();
  const washer = objects.find((o) => o.type === 'lavadora_burbujas');
  const dryer = objects.find((o) => o.type === 'secador_aire');
  assert.equal(washer.specs.model, 'TS-X200E');
  assert.equal(washer.specs.powerKw, 2.6);
  assert.equal(dryer.specs.model, 'TS-ZD15');
  assert.equal(dryer.specs.powerKw, 2.5);
  assert.ok(washer.specs.components.some((c) => /PXG-0\.75/.test(c.model) && c.amps === '6,0'));
  assert.ok(dryer.specs.components.some((c) => /PT-MVE 200\/1-40/.test(c.model) && c.count === 2));
  assert.equal(washer.rate, 1000);
  const pw = linePower(objects);
  assert.ok(Math.abs(pw.kw - 5.1) < 1e-9);
  assert.ok(Math.abs(pw.amps - 23.18) < 0.01);
  const e = batchEnergy(1360, 900, pw.kw);
  assert.ok(Math.abs(e.hours - 1360 / 900) < 1e-9);
  assert.ok(Math.abs(e.kwh - (1360 / 900) * 5.1) < 1e-9);
  // con el pesaje a 900 kg/h la línea queda en ~900 kg/h con 4 personas
  const sm = staffingModel({ site: def.site, objects }, 4);
  assert.ok(sm.throughputFor(4) >= 850 && sm.throughputFor(4) <= 1000, `línea ${sm.throughputFor(4)} kg/h`);
  reset();
});
