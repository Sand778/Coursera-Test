import test from 'node:test';
import assert from 'node:assert/strict';
import { parseCommand } from '../src/ai/commands.js';
import { demoObjects } from '../src/core/demo.js';
import { defaultInventory } from '../src/prod/inventory.js';

const objects = demoObjects();
const inventory = defaultInventory('p');
const ctx = { objects, inventory, selectedId: null };
const p = (s) => parseCommand(s, ctx);

test('agregar con medidas y zona', () => {
  const r = p('Coloca una fuente de agua de 1x1 m en recepción');
  assert.equal(r.understood, true);
  const a = r.actions[0];
  assert.equal(a.action, 'add');
  assert.equal(a.type, 'fuente_agua');
  assert.equal(a.w, 1);
  assert.equal(a.d, 1);
  assert.equal(a.zone, 'recepcion');
  assert.equal(a.fixed, true);
});

test('en esta zona me gustaría colocar un baño de 3 x 2,5', () => {
  const a = p('En esta zona me gustaría colocar un baño de 3 x 2,5 metros').actions[0];
  assert.equal(a.action, 'add');
  assert.equal(a.type, 'bano');
  assert.equal(a.w, 3);
  assert.equal(a.d, 2.5);
  assert.equal(a.here, true);
});

test('mover y rotar', () => {
  const m = p('Mueve la secadora 1 3 metros al este').actions[0];
  assert.equal(m.action, 'move');
  assert.equal(objects.find((o) => o.id === m.target).name, 'Secadora 1');
  assert.equal(m.dx, 3);
  const r = p('Rota la despulpadora 2 45 grados').actions[0];
  assert.equal(r.action, 'rotate');
  assert.equal(objects.find((o) => o.id === r.target).name, 'Despulpadora 2');
  assert.equal(r.angle, 45);
});

test('producción y conversión', () => {
  assert.deepEqual(p('Entraron 5 sacos de café').actions[0], { action: 'production_register', kind: 'recepcion', qty: 5, unit: 'saco' });
  assert.equal(p('entraron 5 sacos').actions[0].kind, 'recepcion');
  assert.equal(p('Envié 12 cajas a producción').actions[0].kind, 'envio');
  assert.equal(p('¿Cuántas latas son 400 kg?').actions[0].action, 'convert');
  assert.equal(p('recibí 100 latas').actions[0].qty, 100);
});

test('inventario', () => {
  const a = p('Saca 2 cascos del almacén de seguridad').actions[0];
  assert.equal(a.action, 'inventory_adjust');
  assert.equal(a.qty, -2);
  assert.equal(a.warehouse, 'seguridad');
  const q = p('¿Cuántos guantes hay?').actions[0];
  assert.equal(q.action, 'inventory_query');
  const add = p('agrega 10 tazas de catación').actions[0];
  assert.equal(add.action, 'inventory_adjust');
  assert.equal(add.qty, 10);
});

test('belts, personal y navegación', () => {
  assert.equal(p('Muéstrame la planta Green Belt').actions[0].belt, 'green');
  assert.equal(p('aplica el cinturón negro').actions[0].belt, 'black');
  assert.equal(p('Simula con 6 personas').actions[0].staff, 6);
  assert.equal(p('Quiero caminar por la planta').actions[0].mode, 'walk');
  assert.equal(p('Abre el cuarto frío').actions[0].action, 'open_warehouse');
});
