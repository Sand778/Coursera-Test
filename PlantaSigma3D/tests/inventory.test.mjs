// Inventario por gavetas: lugares, movimientos con motivo, deshacer, migración y conexiones.
import test from 'node:test';
import assert from 'node:assert/strict';
import { defaultInventory, ensureInventory, moveItem, undoMove, itemsIn, itemById, addNewItem, moveToDrawer, removeItem, levelOf, stockState, lowStock, shoppingList, daysLeft, summarize, withoutLots, inventoryCSV, movementsCSV, updateItem, adjustItem } from '../src/prod/inventory.js';
import { PLACES, DRAWERS, guessDrawer, storageOf, placeAnchor } from '../src/prod/places.js';
import { cratesIn, cratesOut, coldStock, storeBatch, cherrySacks, reagentsFor, useReagents, convertUnit } from '../src/prod/stockLinks.js';
import { parseStockText, stockQuantity } from '../src/prod/stockText.js';
import { parseCommand } from '../src/ai/commands.js';
import { ACTION_SCHEMA, decodeAction } from '../src/ai/claude.js';
import { boqueteObjects } from '../src/plants/boquete.js';

const by = (inv, rx) => Object.values(inv.warehouses).flat().find((i) => rx.test(i.name));

test('cada ítem tiene gaveta y está en el almacén de esa gaveta', () => {
  const inv = defaultInventory('p');
  const drawers = new Set(DRAWERS.map((d) => d.id));
  assert.equal(drawers.size, DRAWERS.length, 'ids de gaveta repetidos');
  for (const [wid, items] of Object.entries(inv.warehouses))
    for (const it of items) {
      assert.ok(drawers.has(it.drawer), `${it.name} sin gaveta`);
      assert.equal(DRAWERS.find((d) => d.id === it.drawer).wid, wid, it.name);
    }
  assert.equal(by(inv, /pH 7,01/).drawer, 'of_reactivos');
  assert.equal(by(inv, /Hipoclorito/).drawer, 'bo_limpieza');
  assert.equal(by(inv, /limpieza del electrodo/).drawer, 'of_reactivos');
  assert.equal(guessDrawer('Botas de caucho', 'seguridad'), 'ep_pies');
  const total = PLACES.flatMap((p) => p.drawers).reduce((a, d) => a + itemsIn(inv, d.id).length, 0);
  assert.equal(total, Object.values(inv.warehouses).flat().length, 'todo se ve en alguna gaveta');
});

test('compré, usé, se dañó, se botó y conté: cantidades, motivo y deshacer', () => {
  const inv = defaultInventory('p');
  const b7 = by(inv, /pH 7,01/);
  const buy = moveItem(inv, b7.id, 'compra', 500);
  assert.equal(b7.qty, 1000);
  assert.equal(levelOf(b7).pct, 1);
  moveItem(inv, b7.id, 'uso', 40, { note: 'calibración' });
  assert.equal(b7.qty, 960);
  assert.equal(inv.log[0].reason, 'uso');
  assert.equal(inv.log[0].delta, -40);
  undoMove(inv, inv.log[0].id);
  assert.equal(b7.qty, 1000);
  assert.equal(undoMove(inv, inv.log[0].id), null, 'no se deshace dos veces');
  undoMove(inv, buy.mov.id);
  assert.equal(b7.qty, 500);
  // no se puede sacar más de lo que hay, y se avisa
  const r = moveItem(inv, b7.id, 'descarte', 700);
  assert.equal(b7.qty, 0);
  assert.equal(r.missing, 200);
  assert.equal(stockState(b7), 'no');
  moveItem(inv, b7.id, 'conteo', 300);
  assert.equal(b7.qty, 300);
  assert.ok(b7.countedAt);
});

test('un equipo dañado se repara o se bota; un consumible dañado se descuenta', () => {
  const inv = defaultInventory('p');
  const ref = by(inv, /Refract/);
  const m = moveItem(inv, ref.id, 'dano', 1);
  assert.deepEqual([ref.qty, ref.damaged], [0, 1]);
  undoMove(inv, m.mov.id);
  assert.deepEqual([ref.qty, ref.damaged], [1, 0]);
  moveItem(inv, ref.id, 'dano', 1);
  moveItem(inv, ref.id, 'reparado', 1);
  assert.deepEqual([ref.qty, ref.damaged], [1, 0]);
  moveItem(inv, ref.id, 'dano', 1);
  const d = moveItem(inv, ref.id, 'descarte', 1, { from: 'danados' });
  assert.deepEqual([ref.qty, ref.damaged], [0, 0]);
  undoMove(inv, d.mov.id);
  assert.equal(ref.damaged, 1);
  const g = by(inv, /Guantes de nitrilo/);
  moveItem(inv, g.id, 'dano', 5);
  assert.deepEqual([g.qty, g.damaged || 0], [75, 0]);
});

test('agregar, cambiar de gaveta, quitar de la lista y deshacer', () => {
  const inv = defaultInventory('p');
  const it = addNewItem(inv, 'limpieza', 'Desengrasante', 4, 'L', 1, { drawer: 'bo_limpieza' });
  assert.ok(itemsIn(inv, 'bo_limpieza').includes(it));
  moveToDrawer(inv, it.id, 'of_reactivos');
  assert.equal(itemById(inv, it.id).warehouseId, 'reactivos');
  undoMove(inv, inv.log[0].id);
  assert.equal(itemById(inv, it.id).warehouseId, 'limpieza');
  const rm = removeItem(inv, it.id);
  assert.equal(itemById(inv, it.id), null);
  undoMove(inv, rm.id);
  assert.equal(itemById(inv, it.id).item.qty, 4);
  updateItem(inv, 'limpieza', it.id, { qty: 6, min: 2, drawer: 'bo_pinturas' });
  assert.deepEqual([it.qty, it.min, itemById(inv, it.id).warehouseId], [6, 2, 'bodega']);
});

test('lo guardado en versiones anteriores se conserva y pasa a sus gavetas', () => {
  const old = {
    warehouses: {
      herramientas: [{ id: 'a', name: 'Escobas industriales', qty: 3, unit: 'und', min: 4 }, { id: 'b', name: 'Taladro', qty: 1, unit: 'und', min: 1 }],
      reactivos: [{ id: 'c', name: 'Hipoclorito de sodio', qty: 12.5, unit: 'L', min: 10 }, { id: 'd', name: 'Solución buffer pH 7,01', qty: 410, unit: 'mL', min: 100 }]
    },
    coldRoom: { setpointC: 15, humidity: 55, currentC: 15.4 },
    log: [{ ts: 5, warehouseId: 'reactivos', itemId: 'd', name: 'x', delta: -90, qty: 410, note: 'manual' }]
  };
  ensureInventory(old);
  assert.deepEqual(old.warehouses.limpieza.map((i) => [i.id, i.qty]), [['a', 3], ['c', 12.5]]);
  const d = itemById(old, 'd').item;
  assert.deepEqual([d.qty, d.countedAt, d.pack.size], [410, 5, 500]);
  assert.equal(itemById(old, 'b').item.countedAt, undefined);
  assert.equal(old.log[0].reason, 'uso');
  assert.equal(old.coldRoom.setpointC, 6);
  const snap = JSON.stringify(old);
  ensureInventory(old);
  assert.equal(JSON.stringify(old), snap, 'abrir otra vez no cambia nada');
});

test('por reponer, lista de compras, días que alcanza y resumen', () => {
  const inv = defaultInventory('p');
  const b4 = by(inv, /pH 4,01/);
  const now = Date.now();
  moveItem(inv, b4.id, 'uso', 200);
  inv.log[0].ts = now - 10 * 86400000;
  moveItem(inv, b4.id, 'uso', 220);
  assert.equal(stockState(b4), 'bajo');
  assert.equal(daysLeft(inv, b4, now), 1);
  const buy = shoppingList(inv).find((x) => x.item === b4);
  assert.deepEqual([buy.packs, buy.buy], [1, 500]);
  assert.ok(lowStock(inv).some((x) => x.item === b4));
  const s = summarize([b4], now);
  assert.deepEqual([s.n, s.bajo, s.sinContar], [1, 1, 1]);
  assert.match(inventoryCSV(inv), /Oficina/);
  assert.match(movementsCSV(inv), /Se usó/);
});

test('canastas: del lote al cuarto frío, corrección, despacho de las más viejas primero', () => {
  const inv = defaultInventory('p');
  cherrySacks(inv, 10);
  const lote = { id: 'b1', finca: 'Finca Uno', color: '#1e88e5', sacksIn: 10 };
  storeBatch(inv, lote, 13);
  assert.equal(by(inv, /por procesar/).qty, 0);
  let c = coldStock(inv);
  assert.deepEqual([c.crates, c.kg, c.lots[0].tie], [13, 260, '#1e88e5']);
  storeBatch(inv, lote, 14);
  assert.equal(coldStock(inv).crates, 14);
  assert.equal(by(inv, /por procesar/).qty, 0, 'los sacos solo se descuentan una vez');
  storeBatch(inv, lote, 12);
  assert.equal(coldStock(inv).crates, 12);
  cratesIn(inv, { finca: 'Finca Dos', crates: 5, since: Date.now() - 3 * 86400000 });
  c = coldStock(inv);
  assert.equal(c.oldest.finca, 'Finca Dos');
  assert.ok(c.oldest.hours > 71);
  const out = cratesOut(inv, 7);
  assert.deepEqual(out.taken.map((t) => [t.finca, t.crates]), [['Finca Dos', 5], ['Finca Uno', 2]]);
  assert.equal(coldStock(inv).crates, 10);
  undoMove(inv, out.taken[0].movId);
  assert.equal(coldStock(inv).crates, 15);
  assert.equal(cratesOut(inv, 99).missing, 84);
  assert.equal(coldStock(inv).lots.length, 0);
  assert.ok(!lowStock(inv).some((l) => /Finca/.test(l.item.name)), 'un lote despachado no se repone');
});

test('la medición de °Brix y pH descuenta reactivos de la gaveta', () => {
  const inv = defaultInventory('p');
  const list = reagentsFor(inv);
  assert.ok(list.length >= 4);
  useReagents(inv, list.map((r) => ({ itemId: r.item.id, qty: r.qty, unit: r.unit })), 'lote');
  assert.equal(by(inv, /pH 7,01/).qty, 480);
  assert.equal(by(inv, /Agua destilada/).qty, 19.9);
  assert.equal(convertUnit(1, 'L', 'mL'), 1000);
  assert.equal(convertUnit(1, 'L', 'kg'), null);
});

test('texto y voz con motivo', () => {
  const inv = defaultInventory('p');
  cratesIn(inv, { finca: 'Las Botas', crates: 4 });
  const p = (t) => {
    const a = parseStockText(t, inv);
    return a && [a.reason || a.action, a.qty, a.item ? itemById(inv, a.item).item.name : a.finca ?? null];
  };
  assert.deepEqual(p('compramos 2 frascos de buffer pH 7'), ['compra', 1000, 'Solución buffer pH 7,01']);
  assert.deepEqual(p('usamos 50 ml de buffer 4'), ['uso', 50, 'Solución buffer pH 4,01']);
  assert.deepEqual(p('se dañó el refractómetro'), ['dano', 1, 'Refractómetro (°Brix)']);
  assert.deepEqual(p('botamos 100 ml de KCl'), ['descarte', 100, 'Solución de almacenamiento del electrodo (KCl)']);
  assert.deepEqual(p('botamos el KCl'), ['descarte', null, 'Solución de almacenamiento del electrodo (KCl)']);
  assert.deepEqual(p('quedan 3 escobas'), ['conteo', 3, 'Escobas industriales']);
  assert.deepEqual(p('se acabó el detergente'), ['conteo', 0, 'Detergente industrial']);
  assert.deepEqual(p('compramos 20 tubos falcon de 50 ml'), ['compra', 20, 'Tubos Falcon 50 mL']);
  assert.deepEqual(p('compré 5 kg de detergente'), ['compra', 5, 'Detergente industrial']);
  assert.deepEqual(p('metimos 14 canastas de La Esperanza al cuarto frío'), ['crates_in', 14, 'La Esperanza']);
  assert.deepEqual(p('sacamos 5 canastas de Las Botas del cuarto frío'), ['crates_out', 5, 'Las Botas']);
  assert.deepEqual(p('¿cuántas canastas hay en el cuarto frío?'), ['crates_query', undefined, null]);
  // el café no es inventario de gavetas
  assert.equal(p('llegaron 20 latas de Las Botas'), null);
  assert.equal(p('entraron 5 sacos de café'), null);
  assert.equal(p('¿cuántos guantes hay?'), null);
  assert.deepEqual(stockQuantity('usé 1,5 L de alcohol al 70 %'), { qty: 1.5, unit: 'L' });
});

test('órdenes: abrir gavetas, ir a un lugar y compatibilidad con lo de antes', () => {
  const inventory = defaultInventory('p');
  const a = (t) => parseCommand(t, { objects: [], inventory, selectedId: null }).actions[0];
  assert.deepEqual(a('abre las gavetas de la oficina'), { action: 'open_place', place: 'oficina', drawer: 'of_medicion' });
  assert.deepEqual(a('muéstrame los reactivos'), { action: 'open_place', place: 'oficina', drawer: 'of_reactivos' });
  assert.deepEqual(a('llévame a la bodega'), { action: 'go_to', place: 'bodega' });
  assert.equal(a('Quiero caminar por la planta').mode, 'walk');
  assert.equal(a('se dañó el taladro').reason, 'dano');
  assert.equal(a('llegaron 20 latas de Las Botas').action, 'production_register');
  assert.equal(a('llegaron 5 kg de detergente').reason, 'compra');
  assert.equal(withoutLots(inventory).warehouses.reactivos.length, inventory.warehouses.reactivos.length);
  assert.equal(adjustItem(inventory, 'seguridad', by(inventory, /Cascos/).id, -2).qty, 10);
});

test('canastas dictadas y lista de compras', () => {
  const inventory = ensureInventory(defaultInventory());
  const f = (t) => parseStockText(t, inventory);
  assert.equal(f('salieron 5 canastas').action, 'crates_out');
  assert.equal(f('salieron 5 canastas').qty, 5);
  assert.equal(f('despachamos 12 canastas de La Loma').finca, 'La Loma');
  assert.equal(f('entraron 12 canastas de Finca La Loma').action, 'crates_in');
  // las vacías son de la bodega, no del cuarto frío
  assert.equal(f('se dañaron 3 canastas vacías').action, 'inventory_adjust');
  assert.deepEqual(f('¿qué falta en la bodega?'), { action: 'low_query', place: 'bodega', drawer: null });
  assert.deepEqual(f('¿qué hay que comprar?'), { action: 'low_query', place: null, drawer: null });
  assert.equal(f('¿qué reactivos se están acabando?').drawer, 'of_reactivos');
  // «Finca La Loma» y «la loma» son el mismo lote
  cratesIn(inventory, { finca: 'Finca La Loma', crates: 10 });
  cratesIn(inventory, { finca: 'la loma', crates: 4 });
  assert.equal(coldStock(inventory).lots.length, 1);
  assert.equal(coldStock(inventory).crates, 14);
  assert.equal(cratesOut(inventory, 6, { finca: 'La Loma' }).missing, 0);
  // un equipo en su mínimo está bien; un reactivo en su mínimo ya hay que pedirlo
  const ph = by(inventory, /pHmetro/);
  const kcl = by(inventory, /KCl/);
  assert.equal(stockState({ ...ph, qty: ph.min }), 'ok');
  assert.equal(stockState({ ...kcl, qty: kcl.min }), 'bajo');
});

test('la planta de Boquete abre las gavetas desde sus muebles', () => {
  const at = (rx) => storageOf(boqueteObjects.find((o) => rx.test(o.name)));
  assert.deepEqual(at(/Escritorio de la oficina/), { place: 'oficina', drawer: 'of_medicion' });
  assert.deepEqual(at(/Nicho/), { place: 'oficina', drawer: 'of_reactivos' });
  assert.deepEqual(at(/taller, frente/), { place: 'bodega', drawer: 'bo_herramientas' });
  assert.deepEqual(at(/^Cuarto frío/), { place: 'cuarto_frio', drawer: 'cf_canastas' });
  assert.equal(at(/^Flotación/), null);
  for (const p of ['oficina', 'bodega', 'cuarto_frio']) assert.ok(placeAnchor(p, boqueteObjects), p);
});

test('IA: el esquema de órdenes respeta los límites de la API y se decodifica bien', () => {
  let unions = 0;
  JSON.stringify(ACTION_SCHEMA, (k, v) => {
    if (v && typeof v === 'object' && (v.anyOf || Array.isArray(v.type) || (Array.isArray(v.enum) && v.enum.includes(null)))) unions += 1;
    return v;
  });
  assert.ok(unions <= 16, `${unions} uniones`);
  assert.deepEqual(decodeAction({ action: 'add', fields: [{ field: 'type', value: 'bano' }, { field: 'w', value: '2,5' }, { field: 'fixed', value: 'true' }, { field: 'x', value: '' }] }), { action: 'add', type: 'bano', w: 2.5, fixed: true });
});
