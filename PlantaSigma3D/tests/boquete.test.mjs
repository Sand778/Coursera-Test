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
  assert.ok(!types(white).includes('lavamanos'));
  assert.ok(types(green).includes('lavamanos'));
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
  const labels = m.path.map((p) => p.label);
  assert.deepEqual(labels.slice(1, -1), ['Recepción de sacos', 'Flotación con ozono', 'Secado por aire', 'Llenado y pesaje (20 kg)', 'Pallets por finca']);
  assert.ok(!objects.some((o) => ['hidrolavadora', 'manguera'].includes(o.type)), 'sin hidrolavadora ni mangueras en producción');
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
