import test from 'node:test';
import assert from 'node:assert/strict';
import { parseQuantity, convert, distributeBoxes, describeConversion, DEFAULT_UNITS } from '../src/prod/production.js';

test('5 sacos = 10 latas = 136 kg = 6 cajas + 16 kg', () => {
  const q = parseQuantity('entraron 5 sacos');
  assert.deepEqual(q, { qty: 5, unit: 'saco' });
  const c = convert(q.qty, q.unit);
  assert.equal(c.latas, 10);
  assert.ok(Math.abs(c.kg - 136) < 1e-9);
  assert.equal(c.cajasCompletas, 6);
  assert.ok(Math.abs(c.restoKg - 16) < 1e-9);
  assert.equal(c.totalCajas, 7);
  console.log(describeConversion(c).join(' | '));
});

test('100 latas y 400 kg', () => {
  const a = convert(...Object.values(parseQuantity('recibí 100 latas de café')));
  assert.ok(Math.abs(a.kg - 1360) < 1e-9);
  assert.equal(a.sacos, 50);
  assert.equal(a.cajasCompletas, 68);
  const b = parseQuantity('llegaron 400 kilogramos');
  assert.deepEqual(b, { qty: 400, unit: 'kg' });
  const c = convert(b.qty, b.unit);
  assert.equal(c.cajasCompletas, 20);
  assert.equal(c.restoKg, 0);
  assert.ok(Math.abs(c.latas - 400 / 13.6) < 1e-9);
});

test('números en palabras y decimales con coma', () => {
  assert.deepEqual(parseQuantity('entraron cinco sacos'), { qty: 5, unit: 'saco' });
  assert.deepEqual(parseQuantity('entraron veinticinco latas'), { qty: 25, unit: 'lata' });
  assert.deepEqual(parseQuantity('recibimos 13,6 kg'), { qty: 13.6, unit: 'kg' });
  assert.deepEqual(parseQuantity('un saco'), { qty: 1, unit: 'saco' });
  assert.equal(distributeBoxes(20, DEFAULT_UNITS).totalCajas, 1);
});
