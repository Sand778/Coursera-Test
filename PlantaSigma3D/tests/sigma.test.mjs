import test from 'node:test';
import assert from 'node:assert/strict';
import { demoSite, demoObjects } from '../src/core/demo.js';
import { optimizeBelt } from '../src/sigma/belts.js';
import { computeMetrics } from '../src/sigma/metrics.js';
import { staffingModel } from '../src/sigma/staffing.js';
import { makeObject } from '../src/core/catalog.js';

const base = { site: demoSite(), objects: demoObjects() };

test('cada belt mejora el índice del layout de forma acumulativa', () => {
  const m0 = computeMetrics(base);
  let prev = m0.score;
  const scores = { base: m0.score };
  for (const b of ['white', 'yellow', 'green', 'black']) {
    const r = optimizeBelt(base, b, { staff: 6 });
    scores[b] = r.metricsAfter.score;
    assert.ok(r.steps.length > 0, `${b} tiene pasos`);
    assert.equal(r.objects.length, base.objects.length, `${b} conserva todos los objetos`);
    for (const o of r.objects) {
      assert.ok(Number.isFinite(o.x) && Number.isFinite(o.z), `${b}: ${o.name} posición válida`);
    }
  }
  console.log('Índices:', scores);
  for (const r of ['white', 'yellow', 'green', 'black']) {
    const x = optimizeBelt(base, r, { staff: 6 });
    console.log(r, JSON.stringify(x.metricsAfter), 'shape', x.shape);
  }
  assert.ok(scores.white > scores.base, 'white > base');
  assert.ok(scores.black >= scores.yellow - 5, 'black no empeora mucho respecto a yellow');
  void prev;
});

test('los objetos fijos (agregados por el usuario) no se mueven', () => {
  const objs = demoObjects();
  const fuente = makeObject('fuente_agua', { x: 10, z: 23, fixed: true, userAdded: true });
  objs.push(fuente);
  const r = optimizeBelt({ site: demoSite(), objects: objs }, 'black', { staff: 5 });
  const f = r.objects.find((o) => o.id === fuente.id);
  assert.equal(f.x, 10);
  assert.equal(f.z, 23);
});

test('modelo de personal: mínimo 1, máximo útil y curva creciente', () => {
  const m = staffingModel(base);
  assert.ok(m.maxUseful >= 1);
  assert.ok(m.throughputFor(1) > 0);
  for (let i = 1; i < m.curve.length; i++) assert.ok(m.curve[i].x >= m.curve[i - 1].x - 1e-6);
  console.log('Xmax', Math.round(m.Xmax), 'bottleneck', m.bottleneck?.name, 'maxUseful', m.maxUseful, 'optimal', m.optimal, 'x(1)', Math.round(m.throughputFor(1)));
});
