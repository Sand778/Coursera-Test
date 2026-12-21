import test from 'node:test';
import assert from 'node:assert/strict';
import { sampleFor, expectedCrates, makeBatch, batchSummary, observedYield, SAMPLING_DEFAULTS } from '../src/prod/batches.js';
import { DEFAULT_UNITS, describeConversion, convert } from '../src/prod/production.js';
import { defaultInventory, addNewItem, updateItem, expiringSoon, inferKind, inventoryCSV, ensureInventory } from '../src/prod/inventory.js';

test('100 latas ≈ 65–68 canastas de 20 kg (promedio 66,5)', () => {
  const e = expectedCrates(100, DEFAULT_UNITS);
  assert.equal(e.min, 65);
  assert.equal(e.max, 68);
  assert.ok(Math.abs(e.mean - 66.5) < 1e-9);
  assert.equal(e.full, 66);
  assert.ok(Math.abs(e.partialKg - 10) < 1e-6);
  assert.ok(Math.abs(e.kgIn - 1360) < 1e-9);
  assert.ok(Math.abs(e.discardKg - 30) < 1e-6);
});

test('el rendimiento por 100 latas es editable', () => {
  const e = expectedCrates(100, { ...DEFAULT_UNITS, canastasPor100LatasMin: 60, canastasPor100LatasMax: 60 });
  assert.equal(e.mean, 60);
  assert.equal(e.full, 60);
});

test('muestreo de 5 sacos: 150 g en 5 porciones de 30 g, ~35 cerezas', () => {
  const s = sampleFor({ units: 5 });
  assert.equal(s.nCherries, 35);
  assert.equal(s.total, 150);
  assert.equal(s.increments, 5);
  assert.equal(s.perIncrement, 30);
  assert.ok(s.juiceMl >= SAMPLING_DEFAULTS.juiceNeedMl);
  assert.match(s.text, /150 g/);
});

test('lotes grandes toman más porciones (√N) y nunca menos de 20 g cada una', () => {
  const s = sampleFor({ units: 100 });
  assert.equal(s.increments, 10);
  assert.ok(s.perIncrement >= SAMPLING_DEFAULTS.minPerIncrementG);
  const one = sampleFor({ units: 1 });
  assert.equal(one.increments, 1);
});

test('lote por finca: 5 sacos → 10 latas, 136 kg, ≈6,65 canastas; resultados y rendimiento real', () => {
  const b = makeBatch({ finca: 'Finca A', qty: 5, unit: 'saco' });
  assert.equal(b.latas, 10);
  assert.ok(Math.abs(b.kg - 136) < 1e-9);
  assert.ok(Math.abs(b.expected.mean - 6.65) < 1e-9);
  b.results.brix = [21.5, 22.1];
  b.results.ph = [4.9, 5.0];
  b.results.crates = 7;
  const sm = batchSummary(b);
  assert.ok(Math.abs(sm.brix - 21.8) < 1e-9);
  assert.ok(Math.abs(sm.ph - 4.95) < 1e-9);
  assert.equal(sm.yieldPer100, 70);
  const o = observedYield([b, makeBatch({ finca: 'B', qty: 2, unit: 'saco' })]);
  assert.equal(o.n, 1);
  assert.equal(o.per100, 70);
});

test('la conversión de producción incluye las canastas de cereza aprovechable', () => {
  const lines = describeConversion(convert(100, 'lata'), DEFAULT_UNITS).join('\n');
  assert.match(lines, /canastas de 20 kg de cereza aprovechable/);
});

test('inventario detallado: sólidos, líquidos, lote y vencimiento', () => {
  const inv = defaultInventory();
  ensureInventory(inv);
  assert.ok(Array.isArray(inv.warehouses.muestras));
  assert.ok(inv.warehouses.reactivos.some((i) => i.kind === 'liquido' && i.unit === 'mL'));
  assert.equal(inferKind('kg'), 'solido');
  assert.equal(inferKind('L'), 'liquido');
  const soon = new Date(Date.now() + 5 * 86400000).toISOString().slice(0, 10);
  const it = addNewItem(inv, 'muestras', 'Jugo finca A', 40, 'mL', 0, { kind: 'liquido', lot: 'A-01', expires: soon });
  assert.equal(it.kind, 'liquido');
  updateItem(inv, 'muestras', it.id, { qty: 25 });
  assert.equal(inv.warehouses.muestras[0].qty, 25);
  assert.ok(expiringSoon(inv, 30).some((e) => e.item.id === it.id));
  assert.match(inventoryCSV(inv), /Jugo finca A/);
});

test('inventario: almacén de la bodega con lo que se ve en las fotos (también en inventarios viejos)', () => {
  const inv = defaultInventory();
  assert.ok(inv.warehouses.bodega.some((i) => /Canastas/.test(i.name)));
  const old = { warehouses: { seguridad: [] }, log: [] };
  ensureInventory(old);
  assert.ok(old.warehouses.bodega.length > 5);
});
