// Latas solicitadas: canastas por pedido y por día, esperado contra recibido y órdenes por texto.
import test from 'node:test';
import assert from 'node:assert/strict';
import { parseOrderText, cratesFor, daySummary, makeOrder, upsertOrder, groupOrders, weekRange, expectedVsReceived, receiveOrder, findPendingOrder, cratesInModel, suggestColor, parseTimeText, dayKey } from '../src/prod/orders.js';
import { makeBatch } from '../src/prod/batches.js';
import { DEFAULT_UNITS } from '../src/prod/production.js';
import { parseCommand } from '../src/ai/commands.js';
import { buildPlant, builtinById } from '../src/plants/index.js';
import { applyPlantConfig } from '../src/plants/config.js';

const TODAY = '2026-12-21'; // lunes

test('canastas por pedido: 100 latas ≈ 66,5 y se preparan las del máximo', () => {
  const c20 = cratesFor(20);
  assert.equal(Math.round(c20.mean * 10) / 10, 13.3);
  assert.equal(c20.full, 13);
  assert.equal(c20.prep, 14);
  assert.equal(cratesFor(5).prep, 4);
  assert.equal(cratesFor(80).prep, 55);
  assert.equal(cratesFor(100).mean, 66.5);
  assert.equal(cratesFor(0).prep, 0);
  // 12 latas ≈ 7,98 canastas: se muestran 8 llenas, no «7 + 1 de 20 kg»
  assert.deepEqual([cratesFor(12).full, cratesFor(12).partialKg], [8, 0]);
});

test('resumen del día: cada finca llena sus canastas (se suman por finca)', () => {
  const orders = [20, 5, 80].map((q, i) => makeOrder({ finca: `F${i}`, qty: q, date: '2026-12-23' }));
  const d = daySummary(orders, DEFAULT_UNITS, 900);
  assert.equal(d.latas, 105);
  assert.equal(d.kg, 105 * 13.6);
  assert.equal(d.prep, 14 + 4 + 55);
  assert.ok(Math.abs(d.hours - 1428 / 900) < 1e-9);
});

test('la misma finca el mismo día se actualiza, no se duplica', () => {
  const list = [];
  upsertOrder(list, { finca: 'La Esperanza', qty: 20, date: '2026-12-23' });
  const r = upsertOrder(list, { finca: 'la esperanza', qty: 25, date: '2026-12-23' });
  assert.equal(r.updated, true);
  assert.equal(list.length, 1);
  assert.equal(list[0].latas, 25);
  upsertOrder(list, { finca: 'La Esperanza', qty: 10, date: '2026-12-24' });
  assert.equal(list.length, 2);
});

test('sacos y kg se convierten a latas', () => {
  assert.equal(makeOrder({ finca: 'X', qty: 5, unit: 'saco' }).latas, 10);
  assert.equal(makeOrder({ finca: 'X', qty: 136, unit: 'kg' }).latas, 10);
});

test('agrupa como la lista de recepción: atrasados, hoy, resto de la semana, más adelante', () => {
  const o = (finca, date) => makeOrder({ finca, qty: 1, date });
  const g = groupOrders([o('A', '2026-12-20'), o('B', TODAY), o('C', '2026-12-23'), o('D', '2026-12-27'), o('E', '2026-12-28')], TODAY);
  assert.deepEqual(g.overdue.map((x) => x.date), ['2026-12-20']);
  assert.deepEqual(g.today.map((x) => x.date), [TODAY]);
  assert.deepEqual(g.week.map((x) => x.date), ['2026-12-23', '2026-12-27']);
  assert.deepEqual(g.later.map((x) => x.date), ['2026-12-28']);
  assert.deepEqual(weekRange('2026-12-23'), { from: '2026-12-21', to: '2026-12-27' });
});

test('esperado contra recibido, con lotes que llegaron sin pedido', () => {
  const today = dayKey();
  const orders = [makeOrder({ finca: 'A', qty: 20, date: today }), makeOrder({ finca: 'B', qty: 5, date: today })];
  const b = makeBatch({ finca: 'A', qty: 18, unit: 'lata' });
  b.results.crates = 12;
  receiveOrder(orders[0], b);
  const extra = makeBatch({ finca: 'Z', qty: 3, unit: 'lata' });
  const wk = weekRange(today);
  orders.push(makeOrder({ finca: 'C', qty: 40, date: '2999-01-01' }));
  const r = expectedVsReceived(orders, [b, extra], wk.from, '2999-12-31', DEFAULT_UNITS, today);
  assert.equal(r.expected, 25); // lo que debía llegar hasta hoy (A + B), sin el pedido futuro
  assert.equal(r.received, 18);
  assert.equal(r.diff, -7);
  assert.equal(r.overdue, 1); // B no llegó
  assert.equal(r.laterLatas, 40);
  assert.equal(r.unplanned, 1);
  assert.equal(r.totalReceived, 21);
  const rowA = r.rows.find((x) => x.finca === 'A');
  assert.equal(rowA.diff, -2);
  assert.equal(rowA.cratesReal, 12);
});

test('pedido pendiente por finca y color de cintillo que se repite', () => {
  const orders = [makeOrder({ finca: 'Finca La Esperanza', qty: 20, date: '2026-12-23', color: '#1e88e5' }), makeOrder({ finca: 'Alto Quiel', qty: 5, date: '2026-12-23', color: '#e53935' })];
  assert.equal(findPendingOrder(orders, 'la esperanza', TODAY).finca, 'Finca La Esperanza');
  assert.equal(findPendingOrder(orders, 'Otra', TODAY), null);
  assert.equal(suggestColor('La Esperanza', '2026-12-24', [{ ...orders[0], finca: 'La Esperanza' }]), '#1e88e5');
  assert.notEqual(suggestColor('Nueva', '2026-12-23', orders), '#1e88e5');
});

test('texto y voz: finca, cantidad, día y hora', () => {
  const a = parseOrderText('Esperamos 20 latas de Las Nubes Geisha el miércoles a las 3:30 pm', TODAY);
  assert.deepEqual(a, { finca: 'Las Nubes Geisha', variety: 'Geisha', qty: 20, unit: 'lata', date: '2026-12-23', time: '15:30' });
  const b = parseOrderText('Se solicitaron 80 latas de geisha de Doña Rosa para el 23', TODAY);
  assert.equal(b.finca, 'Doña Rosa');
  assert.equal(b.date, '2026-12-23');
  const c = parseOrderText('el 23 llegarán 80 latas de café de La Esperanza', TODAY);
  assert.equal(c.qty, 80);
  assert.equal(c.finca, 'La Esperanza');
  const d = parseOrderText('van a llegar cinco sacos de Santa Clara el viernes a las 8 de la mañana', TODAY);
  assert.deepEqual([d.qty, d.unit, d.date, d.time], [5, 'saco', '2026-12-25', '08:00']);
  assert.equal(parseOrderText('pedido de 5 latas de El Mirador mañana', TODAY).date, '2026-12-22');
  assert.equal(parseOrderText('esperamos 400 kg de la finca Alto Quiel pasado mañana', TODAY).finca, 'Alto Quiel');
  assert.equal(parseOrderText('vienen veinte latas de Buenos Aires el 24/12', TODAY).date, '2026-12-24');
  assert.equal(parseOrderText('entraron 5 sacos', TODAY), null);
  assert.equal(parseTimeText('Recogida 3:30 p. m.'), '15:30');
});

test('órdenes: pedido, llegada por finca y consultas de canastas', () => {
  const ctx = { objects: [] };
  const o = parseCommand('Esperamos 20 latas de La Esperanza el miércoles', ctx);
  assert.equal(o.actions[0].action, 'production_order');
  assert.equal(o.actions[0].finca, 'La Esperanza');
  const r = parseCommand('Entraron 18 latas de La Esperanza', ctx);
  assert.equal(r.actions[0].action, 'production_register');
  assert.equal(r.actions[0].finca, 'La Esperanza');
  const solo = parseCommand('Entraron 5 sacos de café', ctx);
  assert.equal(solo.actions[0].action, 'production_register');
  assert.equal(solo.actions[0].finca, undefined);
  const q = parseCommand('¿Cuántas canastas son 80 latas?', ctx);
  assert.deepEqual(q.actions[0], { action: 'crates_for', qty: 80, unit: 'lata' });
  assert.equal(parseCommand('¿Cuántas canastas necesito mañana?', ctx).actions[0].action, 'orders_query');
  assert.equal(parseCommand('Llegaron las 20 latas solicitadas de La Esperanza', ctx).actions[0].action, 'production_register');
});

test('canastas de la planta Boquete en el modelo 3D', () => {
  const def = builtinById.boquete;
  applyPlantConfig(def.site);
  const c = cratesInModel(buildPlant(def).objects);
  assert.ok(c.empty > 200 && c.full > 0);
  applyPlantConfig(null);
});
