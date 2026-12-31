// Prueba el motor sin pantalla: `node tools/prueba.mjs`. Termina con código 1 si algo falla.
import { Game } from '../web/js/sim.js';
import * as P from '../web/js/powers.js';
import { POWERS, ERAS } from '../web/js/data.js';

let fallos = 0; const vistos = new Set();
const mal = t => { fallos++; if (!vistos.has(t)) { vistos.add(t); console.log('  FALLO', t); } };
function revisa(G, d) {
  for (const k of G.cities) {
    const c = G.civ(k.civ);
    if (!(Number.isFinite(k.pop) && k.pop > 0)) mal(`${d}: población de ${k.name} = ${k.pop}`);
    if (!c?.alive || !c.cities.includes(k.id)) mal(`${d}: ${k.name} no pertenece a ningún pueblo vivo`);
  }
  for (const c of G.alive()) {
    if (!G.city(c.capital)) mal(`${d}: los ${c.name} no tienen capital`);
    for (const i of c.cities) if (G.city(i)?.civ !== c.id) mal(`${d}: los ${c.name} cuentan una ciudad ajena`);
    if (![c.stability, c.devotion, c.culture, c.pop || 0].every(Number.isFinite)) mal(`${d}: los ${c.name} tienen valores no numéricos`);
  }
  for (const u of G.units) if (!G.civ(u.civ).alive) mal(`${d}: queda una unidad de un pueblo extinto`);
  for (const w of G.wars) if (!G.civ(w.a).alive || !G.civ(w.b).alive) mal(`${d}: guerra con un pueblo extinto`);
}
const limpia = G => { G.fx.length = 0; G.dirtyTiles.length = 0; G.newEvents.length = 0; };

// 1. Un mundo debe llegar solo de la Edad de Piedra al final.
function historia(seed, type) {
  const G = new Game({ seed, type, tribes: 5 }); let fin = 0;
  for (let i = 1; i <= 12000; i++) { G.tick(); if (i % 100 === 0) { revisa(G, seed); limpia(G); } if (!fin && G.justAscended) { fin = i; break; } }
  if (!fin) mal(`${seed}: no llegó al final (${ERAS[G.era].name})`);
  console.log(`historia ${seed} (${type}): ${fin} pasos, ${G.alive().length} pueblos, ${G.cities.length} ciudades`);
}
// 2. Todos los poderes, muchas veces, sin dejar el mundo roto.
function poderes(seed) {
  const G = new Game({ seed, tribes: 6, mode: 'creativo' }); for (let i = 0; i < 1500; i++) G.tick(); let n = 0;
  for (let r = 0; r < 25; r++) for (const p of POWERS) {
    while (G.alive().length < 3) { const x = G.rng.int(5, 168), y = G.rng.int(8, 102); if (!P.validSite(G, x, y)) G.createCiv(x, y); }
    const c = G.rng.pick(G.cities), v = G.civ(c.civ), o = G.rng.pick(G.alive().filter(q => q !== v)), cx = Math.min(170, Math.max(3, c.x + G.rng.int(-3, 3))), cy = Math.min(105, Math.max(3, c.y + G.rng.int(-3, 3)));
    if (p.id === 'civ') continue;
    if (p.target === 'city') P.castCity(G, p.id, c);
    else if (p.target === 'civ') p.id === 'valores' ? P.setTraits(G, v, ['sabia', 'devota']) : P.castCiv(G, p.id, v);
    else if (p.target === 'civ2') P.castPair(G, p.id, v, o);
    else if (p.target === 'none') P.castGlobal(G, p.id);
    else if (p.target === 'brush') P.brush(G, p.id, cx, cy);
    else if (p.id === 'exodo') P.exodus(G, c, cx, cy);
    else P.castTile(G, p.id, cx, cy);
    n++; G.runLater(10); for (let i = 0; i < 12; i++) G.tick();
    if (G.prayers[0]) r % 2 ? P.answerPrayer(G, G.prayers[0].id) : P.rejectPrayer(G, G.prayers[0].id);
    revisa(G, `${seed}/${p.id}`); limpia(G);
  }
  console.log(`poderes ${seed}: ${n} usos, ${G.civs.length} pueblos en total, ${G.alive().length} vivos`);
}
// 3. Guardar y cargar no cambia el futuro.
function guardado(seed) {
  const A = new Game({ seed, tribes: 5 }); for (let i = 0; i < 2500; i++) A.tick(); limpia(A);
  const B = new Game(null, A.serialize());
  for (let i = 0; i < 300; i++) { A.tick(); B.tick(); }
  if (A.worldPop !== B.worldPop || A.cities.length !== B.cities.length) mal(`guardado ${seed}: ${A.worldPop} != ${B.worldPop}`);
  console.log(`guardado ${seed}: ${A.cities.length} ciudades`);
}
const [k, ...a] = process.argv.slice(2), F = { historia, poderes, guardado };
if (k) F[k](...a); else { historia('alba', 'continentes'); historia('sal', 'archipielago'); poderes('rayo'); poderes('pp'); guardado('eco'); }
console.log(fallos ? `${fallos} fallos` : 'todo bien'); process.exit(fallos ? 1 : 0);
