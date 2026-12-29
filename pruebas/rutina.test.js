import test from 'node:test';
import assert from 'node:assert/strict';
import { semana, genera, secuenciaFocos, sesionExtra, sustituye, racha } from '../js/rutina.js';
import { POR_ID } from '../js/ejercicios.js';
import { OBJETIVOS } from '../js/cuerpo.js';

const base = { edad: 30, sexo: 'mujer', alturaCm: 165, pesoKg: 65, cinturaCm: 0, nivel: 2, objetivos: ['fuerza', 'elasticidad'], limites: [], dias: [1, 2, 3, 5, 6], turno: 'manana', minManana: 30, minTarde: 30, estilo: 'auto', alerta: false, ajuste: 1 };
const ids = (s) => s.bloques.flatMap((b) => b.pasos.flatMap((x) => (x.lista ? x.lista.map((y) => y.id) : x.id ? [x.id] : [])));
const dura = (s) => s.bloques.reduce((t, b) => t + b.pasos.reduce((a, x) => a + x.seg, 0), 0);

const combos = [['fuerza'], ['elasticidad'], ['resistencia'], ['grasa'], ['pecho'], ['fuerza', 'elasticidad'], ['elasticidad', 'resistencia'], ['pecho', 'grasa', 'elasticidad'], Object.keys(OBJETIVOS)];

test('cada rutina dura exactamente lo pedido y no tiene pasos absurdos', () => {
  for (const objetivos of combos) for (const estilo of ['auto', 'intenso', 'circuito', 'fuerza', 'suave']) for (const nivel of [1, 2, 3]) for (const m of [10, 15, 20, 30, 45, 60]) for (const turno of ['manana', 'ambos']) {
    const p = { ...base, objetivos, estilo, nivel, minManana: m, minTarde: m, turno, dias: [0, 1, 2, 3, 4, 5, 6] };
    for (const d of semana(p, '2026-01-05')) for (const s of d.sesiones) {
      const et = `${objetivos} ${estilo} n${nivel} ${m}min ${d.fecha}`;
      assert.equal(dura(s), m * 60, et);
      for (const b of s.bloques) {
        assert.ok(b.pasos.length, et);
        for (const x of b.pasos) {
          assert.ok(x.seg % 5 === 0 && x.seg >= 5, `${et} ${b.n} ${JSON.stringify(x)}`);
          if (x.t === 'trabajo') { assert.ok(x.seg <= 200, `${et} ${b.n} ${JSON.stringify(x)}`); assert.ok(POR_ID[x.id].nv <= nivel); }
          if (x.t === 'descanso') assert.ok(x.seg <= 150, `${et} ${b.n} descanso ${x.seg}`);
        }
      }
    }
  }
});

test('dos entrenamientos seguidos no son iguales y varían los ejercicios principales', () => {
  for (const objetivos of combos) {
    const p = { ...base, objetivos, dias: [0, 1, 2, 3, 4, 5, 6] };
    const s = [...semana(p, '2026-01-05'), ...semana(p, '2026-01-12')].map((d) => d.sesiones[0].principales);
    for (let i = 1; i < s.length; i++) {
      const rep = s[i].filter((x) => s[i - 1].includes(x)).length;
      assert.ok(rep / s[i].length <= 0.5, `${objetivos} día ${i}: ${rep}/${s[i].length}`);
    }
  }
});

test('el domingo y el lunes siguiente encajan entre semanas', () => {
  const p = { ...base, dias: [0, 1, 2, 3, 4, 5, 6] };
  const a = semana(p, '2026-01-05')[6].sesiones[0], b = semana(p, '2026-01-12')[0].sesiones[0];
  assert.ok(a.principales.filter((x) => b.principales.includes(x)).length <= b.principales.length / 2);
});

test('respeta molestias, impacto y condiciones de salud', () => {
  for (const lim of ['rodillas', 'munecas', 'lumbar', 'hombros']) for (const estilo of ['auto', 'intenso', 'suave']) {
    const p = { ...base, nivel: 3, limites: [lim], estilo, objetivos: ['pecho', 'piernas', 'resistencia', 'elasticidad'], dias: [0, 1, 2, 3, 4, 5, 6] };
    for (const d of semana(p, '2026-03-02')) for (const id of ids(d.sesiones[0])) assert.ok(!POR_ID[id].ev.includes(lim), `${lim} ${id}`);
  }
  const casos = [{ limites: ['saltos'] }, { alerta: true }, { edad: 66 }, { pesoKg: 110 }, { estilo: 'suave' }];
  for (const c of casos) for (const d of semana({ ...base, nivel: 3, objetivos: ['resistencia'], estilo: 'intenso', ...c }, '2026-03-02')) for (const s of d.sesiones) for (const id of ids(s)) assert.ok(!POR_ID[id].salto, `${JSON.stringify(c)} ${id}`);
});

test('todas las molestias a la vez siguen dando una rutina', () => {
  const p = { ...base, nivel: 1, limites: ['rodillas', 'munecas', 'lumbar', 'hombros', 'saltos'], alerta: true };
  for (const estilo of ['auto', 'intenso', 'circuito', 'fuerza', 'suave']) for (const d of semana({ ...p, estilo }, '2026-01-05')) for (const s of d.sesiones) assert.equal(dura(s), 1800);
});

test('los objetivos cambian el contenido', () => {
  const b = (o) => genera({ p: { ...base, objetivos: o }, fecha: '2026-01-05', mins: 45 }).bloques.map((x) => x.n).join('|');
  assert.match(b(['fuerza']), /Fuerza/); assert.doesNotMatch(b(['fuerza']), /Elasticidad|Circuito/);
  assert.match(b(['fuerza', 'elasticidad']), /Fuerza.*Elasticidad/);
  assert.match(b(['elasticidad', 'resistencia']), /Circuito.*Elasticidad/);
  assert.ok(secuenciaFocos(['pecho']).filter((x) => x === 'empuje').length === 2);
});

test('la sal cambia la rutina y es determinista', () => {
  const g = (sal) => JSON.stringify(genera({ p: base, fecha: '2026-01-05', mins: 30, sal }));
  assert.equal(g(0), g(0)); assert.notEqual(g(0), g(1));
});

test('mañana y tarde son distintas; los descansos quedan sin sesión', () => {
  const s = semana({ ...base, turno: 'ambos', minManana: 15, minTarde: 45 }, '2026-01-05');
  assert.deepEqual(s.map((d) => d.sesiones.length), [2, 2, 2, 0, 2, 2, 0]);
  const [a, b] = s[0].sesiones; assert.equal(a.mins, 15); assert.equal(b.mins, 45);
  assert.notDeepEqual(a.principales, b.principales);
  assert.equal(dura(sesionExtra(base, '2026-01-08')), 600);
});

test('cambiar un ejercicio lo reemplaza en toda la rutina sin alterar la duración', () => {
  const p = { ...base, objetivos: ['pecho'], estilo: 'fuerza' };
  const s = semana(p, '2026-01-05')[0].sesiones[0], id = s.principales.find((x) => POR_ID[x].facil), otro = POR_ID[id].facil;
  const n = sustituye(structuredClone(s), { [id]: otro }, p);
  assert.ok(!ids(n).includes(id) && ids(n).includes(otro)); assert.equal(dura(n), 1800); assert.ok(n.principales.includes(otro));
  assert.doesNotThrow(() => sustituye(structuredClone(s), { [id]: otro, [otro]: id }, p)); // un ciclo no cuelga la app
});

test('la racha ignora los días de descanso y se corta si faltas a uno del plan', () => {
  const h = (...f) => f.map((fecha) => ({ fecha })), dias = [1, 3, 5]; // lunes, miércoles, viernes
  assert.equal(racha([], dias, '2026-01-09'), 0);
  assert.equal(racha(h('2026-01-05', '2026-01-07', '2026-01-09'), dias, '2026-01-10'), 3);
  assert.equal(racha(h('2026-01-05', '2026-01-07'), dias, '2026-01-09'), 2); // hoy todavía no cuenta en contra
  assert.equal(racha(h('2026-01-05', '2026-01-09'), dias, '2026-01-09'), 1);
});
