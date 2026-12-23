// Caminos por el piso y simulación de la línea: nadie atraviesa muros, no se riega cereza y el
// trabajo no se traba con ninguna cantidad de personas.
import test from 'node:test';
import assert from 'node:assert/strict';
import { FloorGrid } from '../src/core/pathfind.js';
import { LineSim, PALLET_FULL, PENDING_MAX, palletSlot, rolesFor } from '../src/sim/line.js';

test('el camino rodea un muro y no corta esquinas', () => {
  // muro en x = 5 con una puerta entre z = 8 y z = 9
  const wall = (x, z) => Math.abs(x - 5) < 0.2 && !(z > 8 && z < 9);
  const g = new FloorGrid(10, 10, wall, 0.25);
  const r = g.find({ x: 2, z: 2 }, { x: 8, z: 2 });
  assert.ok(r, 'hay paso por la puerta');
  for (let i = 1; i < r.length; i++)
    for (let k = 0; k <= 20; k++) {
      const x = r[i - 1].x + ((r[i].x - r[i - 1].x) * k) / 20;
      const z = r[i - 1].z + ((r[i].z - r[i - 1].z) * k) / 20;
      assert.ok(!wall(x, z), `el camino toca el muro en ${x.toFixed(2)}, ${z.toFixed(2)}`);
    }
  assert.ok(Math.max(...r.map((p) => p.z)) > 7.9, 'pasa por la puerta');
});

test('sin paso no inventa un camino, y un destino ocupado se cambia por el punto libre más cercano', () => {
  const closed = new FloorGrid(10, 10, (x) => Math.abs(x - 5) < 0.3, 0.25);
  assert.equal(closed.find({ x: 2, z: 5 }, { x: 8, z: 5 }), null);
  const g = new FloorGrid(10, 10, (x, z) => x > 4 && x < 6 && z > 4 && z < 6, 0.25);
  const end = g.find({ x: 1, z: 5 }, { x: 4.4, z: 5 }).at(-1);
  assert.ok(end.x < 4.05 && Math.abs(end.z - 5) < 0.6);
});

const P = (x, z, o = {}) => ({ x, z, ...o });
const points = {
  fill: P(3, 20.9), aside: P(3, 20.3), staged: P(3, 21.5), llenado: P(2.5, 20.9, { face: 1.5 }), sacks: P(5.8, 16.3), sacksAt: P(4.8, 16.4), head: P(4.8, 17.4), tank: P(5.8, 17.4),
  empties: P(2.7, 22.2), emptiesAt: P(2.1, 22), emptiesAt2: P(2.1, 22), stock: P(0.6, 21), stockAt: P(1.2, 21), pending: P(3.2, 19.5, { ry: 0 }), pendingFill: P(3, 20.3), pendingAt: P(2.3, 19.4),
  scale: P(2, 20.6), scaleAt: P(1.4, 20.6), finca: P(2.1, 18.3, { ry: 0 }), fincaAt: P(2, 19.1), fincaJack: P(4.1, 18.3), fincaFork: P(2.4, 18.3, { ry: 1.57 }), jack: P(3.1, 13.4, { ry: 3.14 }), jackAt: P(3.1, 12.4),
  coldDoor: P(0.6, 9.2), coldIn: P(0.6, 7), flotacion: P(4.8, 17.4, { face: 1.5 }), pesaje: P(2, 19.5), ayudante: P(3.9, 17), apoyo: P(3.8, 15.7)
};

test('la línea trabaja sin trabarse con 1 a 6 personas y nunca se riega cereza', () => {
  for (let n = 1; n <= 6; n++) {
    let s = 5;
    const random = () => ((s = (s * 9301 + 49297) % 233280) / 233280);
    const sim = new LineSim({ points, workers: n, perHour: Math.min(45, n * 11), random });
    let last = 0;
    let idle = 0;
    let stop = 0;
    for (let t = 0; t < 1200; t += 0.05) {
      sim.update(0.05);
      assert.ok(sim.fill <= 1 && sim.tank >= 0 && sim.tank <= 1);
      assert.ok(sim.pending >= 0 && sim.pending <= PENDING_MAX && sim.finca >= 0 && sim.finca <= PALLET_FULL);
      if (!sim.running) stop += 0.05;
      idle = sim.done === last ? idle + 0.05 : 0;
      last = sim.done;
      assert.ok(idle < 150, `con ${n} personas la línea se trabó en el segundo ${t.toFixed(0)}`);
    }
    assert.ok(sim.stored >= PALLET_FULL, `con ${n} personas llegó al menos un pallet al cuarto frío`);
    assert.equal(sim.workers.length, n);
    // con la cuadrilla completa la línea casi no espera
    if (n >= 4) assert.ok(stop / 1200 < 0.12, `con ${n} personas la línea estuvo parada ${(stop / 12).toFixed(0)} %`);
    const inHands = sim.workers.filter((w) => w.carry?.kind === 'crate' && w.carry.tied).length;
    assert.equal(sim.done, sim.stored + sim.away + sim.finca - 5, 'no aparecen ni desaparecen canastas pesadas');
    assert.ok(inHands <= 1);
  }
});

test('con 4 personas quedan los tres puestos fijos y un ayudante', () => {
  assert.deepEqual(rolesFor(4).map((r) => r.name), ['Flotación con ozono', 'Llenado de canastas', 'Pesaje y cintillo', 'Ayudante general']);
  for (let n = 1; n <= 7; n++) for (const j of ['fill', 'pour', 'weigh', 'move', 'restock']) assert.ok(rolesFor(n).some((r) => r.jobs.includes(j)), `${j} con ${n}`);
  assert.deepEqual([palletSlot(0).y, palletSlot(4).y].map((y) => Math.round(y * 100)), [15, 46]);
});

test('lugares alcanzables: un cuarto cerrado no se alcanza y uno con puerta sí', () => {
  const wall = (door) => (x, z) => x > 3.9 && x < 4.1 && !(door && z > 2 && z < 3);
  const shut = new FloorGrid(8, 5, wall(false), 0.2).reach({ x: 1, z: 1 });
  assert.equal(shut({ x: 2, z: 4 }), true);
  assert.equal(shut({ x: 6, z: 1 }), false);
  assert.equal(new FloorGrid(8, 5, wall(true), 0.2).reach({ x: 1, z: 1 })({ x: 6, z: 1 }), true);
  assert.equal(shut({ x: -1, z: 1 }), false);
});
