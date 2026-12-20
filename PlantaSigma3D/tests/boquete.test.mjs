// Planta real «Boquete»: el modelo desde fotos, los belts dentro de la sala de proceso,
// las recomendaciones por nivel y la calibración con medidas reales.
import test from 'node:test';
import assert from 'node:assert/strict';
import { buildPlant, builtinById } from '../src/plants/index.js';
import { applyStageOrder } from '../src/core/catalog.js';
import { optimizeBelt, computeMetrics } from '../src/sigma/belts.js';
import { footprint } from '../src/sigma/geometry.js';
import { scaleLayout } from '../src/plants/plantTools.js';

const def = builtinById.boquete;

function plant() {
  applyStageOrder(def.site.stageOrder);
  return buildPlant(def);
}

test('el modelo base no tiene solapes ni objetos fuera de la planta', () => {
  const { site, objects } = plant();
  const m = computeMetrics({ site, objects });
  assert.equal(m.overlaps, 0);
  assert.equal(m.outside.length, 0);
  assert.ok(objects.length >= 35);
  applyStageOrder(null);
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
      if (base.fixed) assert.deepEqual([o.x, o.z], [base.x, base.z], `${b}: ${o.name} es fijo`);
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
  applyStageOrder(null);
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
  applyStageOrder(null);
});

test('la calibración escala muros, recintos y posiciones a las medidas reales', () => {
  const { site, objects } = plant();
  const r = scaleLayout(site, objects, 10 / site.width, 24 / site.depth);
  assert.equal(r.site.width, 10);
  assert.equal(r.site.depth, 24);
  const cold = r.objects.find((o) => o.type === 'cuarto_frio');
  assert.ok(Math.abs(cold.w - 3.5 * (10 / 9.5)) < 0.02);
  const scale = r.objects.find((o) => o.type === 'despulpadora_dph3');
  assert.equal(scale.w, 0.75); // las medidas de los equipos no cambian
  assert.ok(Math.abs(r.site.workArea.x1 - 10) < 1e-9);
  applyStageOrder(null);
});
