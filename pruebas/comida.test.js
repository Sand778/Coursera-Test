import test from 'node:test';
import assert from 'node:assert/strict';
import { ALIMENTOS, COMIDAS, DIETAS, ALERGIAS, menu, opciones, cantidad, estrategia } from '../js/comida.js';
import { nutricion, tmb, OBJETIVOS } from '../js/cuerpo.js';

const base = { edad: 30, sexo: 'mujer', alturaCm: 165, pesoKg: 65, nivel: 2, objetivos: ['fuerza', 'elasticidad'], limites: [], dias: [1, 2, 3, 5, 6], turno: 'manana', minManana: 30, minTarde: 30, estilo: 'auto', alerta: false, dieta: 'todo', alergias: [] };

test('los alimentos cuadran: 4/4/9 kcal cerca del valor declarado', () => {
  for (const [id, a] of Object.entries(ALIMENTOS)) {
    const k = a.p * 4 + (a.c - a.f) * 4 + a.f * 2 + a.g * 9;
    assert.ok(Math.abs(k - a.k) <= Math.max(14, a.k * 0.16), `${id}: ${a.k} vs ${k.toFixed(0)}`);
  }
  for (const c of COMIDAS) for (const [id] of c.i) assert.ok(ALIMENTOS[id], `${c.id} ${id}`);
});

test('el menú se acerca a la meta diaria en perfiles y dietas distintas', () => {
  let peor = 0;
  for (const dieta of Object.keys(DIETAS)) for (const [pesoKg, alturaCm, sexo] of [[50, 155, 'mujer'], [65, 165, 'mujer'], [80, 178, 'hombre'], [105, 180, 'hombre']]) for (const objetivos of [['grasa', 'fuerza'], ['musculo'], ['resistencia', 'elasticidad']]) {
    const p = { ...base, dieta, pesoKg, alturaCm, sexo, objetivos }, n = nutricion(p);
    for (let d = 1; d <= 28; d++) {
      const { total, comidas } = menu(p, n, `2026-02-${String(d).padStart(2, '0')}`);
      assert.equal(comidas.length, n.kcal > 2500 ? 5 : 4);
      assert.equal(new Set(comidas.map((c) => c.id)).size, comidas.length);
      const e = Math.abs(total.k - n.kcal) / n.kcal; peor = Math.max(peor, e);
      assert.ok(e < 0.15, `${dieta} ${pesoKg}kg ${objetivos} d${d}: ${total.k.toFixed(0)} de ${n.kcal} (${comidas.map((c) => c.id)})`);
      assert.ok(total.p > n.prot * (dieta === 'vegana' ? 0.6 : 0.78), `${dieta} ${pesoKg}kg ${objetivos} proteína ${total.p.toFixed(0)} de ${n.prot} (${comidas.map((c) => c.id)})`);
    }
  }
});

test('respeta dieta y alergias, y siempre queda algo que comer', () => {
  for (const dieta of Object.keys(DIETAS)) for (const al of Object.keys(ALERGIAS)) for (const t of ['desayuno', 'almuerzo', 'merienda', 'cena']) {
    const l = opciones(t, { dieta, alergias: [al] });
    assert.ok(l.length >= 2, `${dieta} sin ${al} ${t}: ${l.length}`);
    for (const c of l) for (const [id] of c.i) assert.ok(!ALIMENTOS[id].x.includes(al));
  }
  const todo = Object.keys(ALERGIAS);
  for (const t of ['desayuno', 'almuerzo', 'merienda', 'cena']) assert.ok(opciones(t, { dieta: 'vegana', alergias: todo }).length >= 1, t);
});

test('días seguidos no repiten plato', () => {
  for (const dieta of Object.keys(DIETAS)) { const p = { ...base, dieta }, n = nutricion(p); for (let d = 1; d < 28; d++) { const f = (x) => menu(p, n, `2026-02-${String(x).padStart(2, '0')}`).comidas.map((c) => c.id); f(d).forEach((id, i) => assert.notEqual(id, f(d + 1)[i])); } }
});

test('las calorías respetan límites de seguridad', () => {
  const d = nutricion({ ...base, objetivos: ['grasa'], pesoKg: 80 }); assert.ok(d.dif < 0 && d.dif >= -600 && d.kcal >= tmb({ ...base, pesoKg: 80 }) - 10);
  assert.ok(nutricion({ ...base, objetivos: ['peso'], pesoKg: 47 }).dif > 0, 'con bajo peso no hay déficit');
  assert.equal(nutricion({ ...base, objetivos: ['peso'], edad: 16 }).dif, 0);
  assert.ok(Math.abs(nutricion({ ...base, objetivos: ['peso'], alerta: true }).dif) <= 10);
  for (const o of Object.keys(OBJETIVOS)) for (const kg of [45, 60, 90, 140]) { const n = nutricion({ ...base, objetivos: [o], pesoKg: kg }); assert.ok(n.carb > 80 && n.prot > 40 && n.grasa > 30, `${o} ${kg} ${JSON.stringify(n)}`); }
  assert.ok(estrategia(base, nutricion(base)).length >= 2);
});

test('las cantidades se leen bien', () => {
  assert.equal(cantidad({ id: 'huevo', gr: 100 }), '2 huevos'); assert.equal(cantidad({ id: 'huevo', gr: 50 }), '1 huevo');
  assert.equal(cantidad({ id: 'aceite', gr: 7.5 }), '1 ½ cucharaditas (8 g)'); assert.equal(cantidad({ id: 'aceite', gr: 2.5 }), '½ cucharadita (3 g)');
  assert.equal(cantidad({ id: 'pollo', gr: 140 }), '140 g');
});
