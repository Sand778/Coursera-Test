// Aplica los poderes del jugador sobre el mundo. Devuelve {ok, msg}.
import { W, H, B, POWER, isWater, TRAIT } from './data.js';
import { idx, inb, classify, reclassifyAround, traceRiver, DIRS } from './worldgen.js';

const clamp = (v, a, b) => v < a ? a : v > b ? b : v;
const no = msg => ({ ok: false, msg });

export function costOf(G, id) { return G.opts.mode === 'creativo' ? 0 : POWER[id].cost; }
export function canPay(G, id, mul = 1) { return G.opts.mode === 'creativo' || G.faith >= POWER[id].cost * mul; }
function pay(G, id, mul = 1) { if (G.opts.mode !== 'creativo') G.faith = Math.max(0, G.faith - POWER[id].cost * mul); const p = POWER[id]; G.good += (p.good || 0) * mul; G.evil += (p.evil || 0) * mul; if (p.good) G.count.miracles++; if (p.evil) G.count.punish++; }

export function cityAt(G, x, y, r = 2.6) { return G.nearestCity(x, y, c => Math.hypot(c.x - x, c.y - y) <= Math.max(r, 1.4 + c.lv * .3)); }
export function civAt(G, x, y) {
  const c = cityAt(G, x, y); if (c) return G.civ(c.civ);
  const X = Math.floor(x + .5), Y = Math.floor(y + .5); if (!inb(X, Y)) return null;
  const o = G.city(G.world.own[idx(X, Y)]); if (o) return G.civ(o.civ);
  const u = G.units.find(u => Math.hypot(u.x - x, u.y - y) < 1.6); return u ? G.civ(u.civ) : null;
}
export function validSite(G, x, y) {
  if (!inb(x, y)) return 'Fuera del mundo.';
  const w = G.world, i = idx(x, y), b = w.biome[i];
  if (isWater(b)) return 'Aquí solo hay agua. Busca tierra firme.';
  if (b === B.PICO || b === B.MONTANA || b === B.LAVA) return 'Nadie puede vivir aquí.';
  if (w.own[i]) return 'Esta tierra ya tiene dueño.';
  if (G.cities.some(c => Math.hypot(c.x - x, c.y - y) < 4)) return 'Demasiado cerca de otra ciudad.';
  return null;
}
const love = (v, n) => { v.devotion = clamp(v.devotion + n, 0, 100); };
const dread = (v, n, d = 0) => { v.fear = clamp(v.fear + n, 0, 100); v.devotion = clamp(v.devotion - d, 0, 100); };

export function castCity(G, id, c, mul = 1) {
  if (!c) return no('Toca más cerca de una ciudad.');
  if (!canPay(G, id, mul)) return no('Te falta fe.');
  const v = G.civ(c.civ), at = { x: c.x, y: c.y, c: v.id };
  if (id === 'natal') { c.baby = 260; love(v, 5); G.effect('hearts', c.x, c.y); G.addLog('bebe', `Las cunas de ${c.name} se llenan.`, at); }
  else if (id === 'lluvia') {
    for (const k of G.cities) if (Math.hypot(k.x - c.x, k.y - c.y) < 6) { k.drought = 0; k.rain = 320; G.updateCap(k); }
    for (const i of c.tiles) if (G.rng.chance(.25)) G.world.fert[i] = Math.min(4, G.world.fert[i] + 1);
    love(v, 7); G.effect('rain', c.x, c.y); G.addLog('lluvia', `Lluvia sagrada sobre ${c.name}.`, at);
  } else if (id === 'sanar') {
    let n = 0; for (const k of G.cities) if (Math.hypot(k.x - c.x, k.y - c.y) < 9) { if (k.plague) { n++; love(G.civ(k.civ), 8); } k.plague = 0; k.immune = 700; }
    c.pop = Math.max(c.pop, Math.min(c.cap, c.pop * 1.12)); love(v, 5); G.effect('heal', c.x, c.y); G.addLog('corazon', n ? `Curas la plaga en ${c.name}.` : `Bendices la salud de ${c.name}.`, at);
  } else if (id === 'profeta') {
    const u = { id: G.nextId++, type: 'prophet', civ: v.id, x: c.x, y: c.y, path: null, pi: 0, target: c.id, home: c.id, name: v.ruler.name.split(' ')[0] === '' ? 'El profeta' : 'Profeta ' + prophetName(G, v), life: 2600 };
    G.units.push(u); love(v, 8); v.stability = Math.min(100, v.stability + 8); G.effect('halo', c.x, c.y); G.addLog('profeta', `Nace en ${c.name} ${u.name}. Dice que tú le hablas.`, Object.assign({ big: 1 }, at));
  } else if (id === 'escudo') { c.shield = 420; love(v, 6); G.effect('shield', c.x, c.y); G.addLog('escudo', `Una luz protege ${c.name}.`, at); }
  else if (id === 'heroe') {
    if (G.units.some(u => u.hero && u.civ === v.id)) return no(`Los ${v.name} ya tienen un héroe vivo.`);
    const nm = prophetName(G, v), str = (8 + c.lv * 3.2) * G.milPower(v) * 3.2;
    G.units.push({ id: G.nextId++, type: 'army', hero: nm, civ: v.id, x: c.x, y: c.y, path: null, pi: 0, str, max: str, target: c.id, home: c.id, siege: 0, wait: 20, life: 1500 });
    love(v, 6); G.effect('halo', c.x, c.y); G.addLog('casco', `Nace ${nm}, héroe de los ${v.name}, en ${c.name}.`, Object.assign({ big: 1 }, at));
  } else if (id === 'maravilla') {
    if (c.wonders.length >= 3) return no(`${c.name} ya no tiene sitio para más maravillas.`);
    const w = G.availWonder(v, c)[0]; if (!w) return no(`Los ${v.name} aún no saben construir una maravilla nueva.`);
    G.buildWonder(v, c, w); love(v, 5);
  } else if (id === 'sequia') { if (c.shield) return no('Tu propio escudo protege la ciudad.'); G.startDrought(c); dread(v, 10, 6); G.addLog('solseco', `Secas los campos de ${c.name}.`, at); }
  else if (id === 'plaga') { if (c.shield) return no('Tu propio escudo protege la ciudad.'); c.plague = 240; c.immune = 0; dread(v, 16, 10); G.effect('plague', c.x, c.y); G.addLog('calavera', `Envías una plaga a ${c.name}.`, at); }
  else return no('');
  pay(G, id, mul); return { ok: true };
}
function prophetName(G, v) { const s = ['Ael', 'Isha', 'Noam', 'Tarek', 'Yara', 'Odu', 'Ilen', 'Sefa', 'Ruma', 'Kael', 'Amaru', 'Nahia', 'Oriel', 'Zuri', 'Ixel', 'Baru']; const used = new Set(G.units.map(u => u.hero || u.name)); return G.rng.pick(s.filter(n => !used.has(n) && !used.has('Profeta ' + n))) || 'Ael'; }

export function castCiv(G, id, v, mul = 1) {
  if (!v || !v.alive) return no('Toca las tierras de un pueblo.');
  if (!canPay(G, id, mul)) return no('Te falta fe.');
  const cap = G.city(v.capital), at = { x: cap.x, y: cap.y, c: v.id };
  if (id === 'inspirar') { const t = G.learn(v, true); if (!t) return no(`Los ${v.name} ya lo saben todo.`); love(v, 5); G.effect('idea', cap.x, cap.y); }
  else if (id === 'revelar') {
    if (v.tn >= 54) return no(`Los ${v.name} ya lo saben todo.`);
    const goal = Math.min(54, (Math.floor(v.tn / 6) + 1) * 6); while (v.tn < goal) G.learn(v, true);
    love(v, 14); v.stability -= 6; G.effect('beam', cap.x, cap.y);
  } else if (id === 'olvido') { if (!v.tn) return no(`Los ${v.name} no tienen nada que olvidar.`); const l = G.forget(v, 2); dread(v, 6, 5); G.effect('forget', cap.x, cap.y); G.addLog('olvido', `Los ${v.name} olvidan ${l.join(' y ')}.`, at); }
  else if (id === 'oscura') {
    if (!v.tn) return no(`Los ${v.name} no tienen nada que olvidar.`);
    G.forget(v, Math.min(v.tn, 6)); v.dark = 480; v.golden = 0; v.stability -= 25; dread(v, 22, 14); G.effect('eclipse', cap.x, cap.y); G.addLog('eclipse', `Apagas la luz de los ${v.name}. Empieza su edad oscura.`, Object.assign({ big: 1 }, at));
  } else if (id === 'dorada') { v.golden = 520; v.dark = 0; v.stability = Math.min(100, v.stability + 20); love(v, 14); for (const c of v.cities) { const k = G.city(c); G.effect('gold', k.x, k.y); } G.addLog('corona', `Bendices a los ${v.name} con una edad de oro.`, Object.assign({ big: 1 }, at)); }
  else if (id === 'musa') { v.culture += 60 + v.culture * .12; v.wonderP += 40; love(v, 6); G.makeWork(v); }
  else if (id === 'bendecir') { v.bless = 520; love(v, 6); G.effect('bless', cap.x, cap.y); for (const u of G.units) if (u.type === 'army' && u.civ === v.id) { u.str *= 1.45; u.max *= 1.45; G.effect('bless', u.x, u.y); } G.addLog('espada', `Bendices los ejércitos de los ${v.name}.`, at); }
  else return no('');
  pay(G, id, mul); return { ok: true };
}
export function setTraits(G, v, traits) {
  if (!canPay(G, 'valores')) return no('Te falta fe.');
  v.traits = traits.filter(t => TRAIT[t]).slice(0, 3); G.refreshMods(v); love(v, 3);
  const cap = G.city(v.capital); G.effect('note', cap.x, cap.y);
  G.addLog('balanza', `Los ${v.name} cambian: ahora son una cultura ${v.traits.map(t => TRAIT[t].name.toLowerCase()).join(', ').replace(/, ([^,]*)$/, ' y $1')}.`, { x: cap.x, y: cap.y, c: v.id });
  pay(G, 'valores'); return { ok: true };
}
export function castPair(G, id, a, b) {
  if (!a || !b || a === b) return no('Elige dos pueblos distintos.');
  if (!canPay(G, id)) return no('Te falta fe.');
  const r = G.relOf(a.id, b.id), w = G.wars.find(w => (w.a === a.id && w.b === b.id) || (w.a === b.id && w.b === a.id));
  if (id === 'discordia') { if (r.st === 'guerra') return no('Ya están en guerra.'); r.st = 'paz'; r.v = -80; G.declareWar(a, b, ', empujados por un susurro del cielo'); }
  else if (id === 'paz') { if (!w) return no('Estos pueblos no están en guerra.'); G.makePeace(w, true); G.count.peace++; love(a, 6); love(b, 6); }
  else if (id === 'alianza') { if (r.st === 'alianza') return no('Ya son aliados.'); if (w) G.count.peace++; G.ally(a, b); love(a, 5); love(b, 5); }
  for (const v of [a, b]) { const c = G.city(v.capital); G.effect(id === 'discordia' ? 'war' : 'peace', c.x, c.y); }
  pay(G, id); return { ok: true };
}
export function castGlobal(G, id) {
  if (!canPay(G, id)) return no('Te falta fe.');
  if (id === 'aurora') { for (const v of G.alive()) love(v, 16); G.effect('aurora', W / 2, H / 2); G.addLog('halo', 'El cielo se enciende. Todos los pueblos levantan la vista.', { big: 1 }); }
  pay(G, id); return { ok: true };
}
export function exodus(G, city, x, y) {
  const e = validSite(G, x, y); if (e) return no(e);
  if (!canPay(G, 'exodo')) return no('Te falta fe.');
  const v = G.civ(city.civ);
  if (!G.sendSettlers(v, city, idx(x, y))) return no('No hay camino hasta allí.');
  love(v, 4); G.effect('path', x, y); G.addLog('huellas', `Guías a un grupo de ${city.name} hacia una tierra nueva.`, { x, y, c: v.id });
  pay(G, 'exodo'); return { ok: true };
}
function witness(G, x, y, r, f, d) { const s = new Set(); for (const c of G.cities) if (Math.hypot(c.x - x, c.y - y) < r) s.add(c.civ); for (const i of s) dread(G.civ(i), f, d); }

export function castTile(G, id, x, y) {
  if (!inb(x, y)) return no('Fuera del mundo.');
  if (!canPay(G, id)) return no('Te falta fe.');
  const w = G.world, i = idx(x, y);
  if (id === 'rayo') {
    G.effect('bolt', x, y); const n = G.killUnits(x, y, 1.7), c = cityAt(G, x, y, 1.6);
    if (c) { G.killPop(c, .06, 'consumida por el rayo'); const v = G.civ(c.civ); dread(v, 8, 3); if (c.shield === 0) G.addLog('rayo', `Un rayo cae sobre ${c.name}.`, { x, y, c: v.id }); }
    else if (n) G.addLog('rayo', 'Un rayo tuyo borra a quienes marchaban.', { x, y });
  } else if (id === 'terremoto') { G.quake(x, y, .42); witness(G, x, y, 9, 18, 10); if (!isWater(w.biome[i])) for (let k = 0; k < 9; k++) { const X = x + G.rng.int(-2, 2), Y = y + G.rng.int(-2, 2); if (inb(X, Y)) { const j = idx(X, Y); if (w.elev[j] >= 0 && !w.road[j] && !G.cities.some(c => Math.hypot(c.x - X, c.y - Y) < 2)) { w.elev[j] = clamp(w.elev[j] + .16, 0, .72); w.impr[j] = 0; refresh(G, j); } } } }
  else if (id === 'volcan') {
    if (isWater(w.biome[i])) { raise(G, x, y, 2.4, .2); }
    w.elev[i] = Math.max(w.elev[i], .7); if (!w.volcanoes.includes(i)) w.volcanoes.push(i);
    for (let ay = -1; ay <= 1; ay++) for (let ax = -1; ax <= 1; ax++) if (inb(x + ax, y + ay)) { const j = idx(x + ax, y + ay); w.elev[j] = Math.max(w.elev[j], .5); refresh(G, j); }
    G.erupt(x, y); witness(G, x, y, 9, 20, 10);
  } else if (id === 'meteoro') {
    G.effect('meteor', x, y);
    G.later(12, () => {
      const names = []; G.killUnits(x, y, 4.5);
      for (const c of G.cities.slice()) { const d = Math.hypot(c.x - x, c.y - y); if (d < 6.5) { names.push(c.name); G.killPop(c, d < 2.5 ? .93 : .6 * (1 - d / 7.5), 'bajo el fuego del cielo'); } }
      for (let ay = -5; ay <= 5; ay++) for (let ax = -5; ax <= 5; ax++) { const X = x + ax, Y = y + ay, d = Math.hypot(ax, ay); if (!inb(X, Y) || d > 4) continue; const j = idx(X, Y); if (w.elev[j] < 0) continue; if (d < 1.6) { if (!G.cities.some(c => Math.hypot(c.x - X, c.y - Y) < 1.5)) { w.elev[j] = d ? d * .085 - .115 : -.16; w.river[j] = 0; w.impr[j] = 0; w.road[j] = 0; } } else { if (d < 2.6) w.elev[j] = clamp(w.elev[j] + .2, 0, .58); if (G.rng.chance(1.2 - d * .22)) { w.scar[j] = 1; w.impr[j] = 0; } } refresh(G, j); }
      witness(G, x, y, 24, 30, 12); G.terrainEdited = true;
      G.addLog('meteoro', names.length ? `Un meteorito cae sobre ${names.slice(0, 2).join(' y ')}.` : 'Un meteorito abre un cráter en tierra de nadie.', { x, y, big: 1 });
    });
  } else if (id === 'diluvio') {
    G.effect('flood', x, y); const names = [];
    G.later(8, () => {
      for (const c of G.cities.slice()) { const d = Math.hypot(c.x - x, c.y - y), low = w.elev[idx(c.x, c.y)] < .16 || G.isCoastal(c); if (d < 7.5 && low) { names.push(c.name); G.killPop(c, .5 * (1 - d / 10), 'bajo las aguas'); } }
      G.killUnits(x, y, 6);
      for (let ay = -7; ay <= 7; ay++) for (let ax = -7; ax <= 7; ax++) { const X = x + ax, Y = y + ay; if (!inb(X, Y) || Math.hypot(ax, ay) > 7) continue; const j = idx(X, Y); if (w.elev[j] >= 0 && w.elev[j] < .16) { if (w.impr[j] && G.rng.chance(.7)) { w.impr[j] = 0; G.touch(j); } w.fert[j] = Math.min(4, w.fert[j] + 1); w.moist[j] = Math.min(1, w.moist[j] + .06); w.scar[j] = 0; refresh(G, j); } }
      witness(G, x, y, 12, 18, 10);
      G.addLog('ola', names.length ? `Las aguas cubren ${names.slice(0, 3).join(', ')}.` : 'Las aguas suben y se retiran sin testigos.', { x, y, big: names.length ? 1 : 0 });
    });
  } else if (id === 'rio') {
    if (w.elev[i] < .05) return no('El río debe nacer en una tierra más alta.');
    if (w.river[i]) return no('Por aquí ya corre un río.');
    let p = null; for (let k = 0; k < 6 && !p; k++) p = traceRiver(w, i, G.rng);
    if (!p) return no('El agua no encuentra camino al mar desde aquí.');
    for (const j of p) { refresh(G, j); if (w.impr[j]) w.impr[j] = 0; }
    G.effect('spring', x, y); const c = G.nearestCity(x, y); if (c && Math.hypot(c.x - x, c.y - y) < 12) love(G.civ(c.civ), 6);
    G.addLog('gota', 'Haces brotar un río nuevo.', { x, y });
  } else return no('');
  pay(G, id); return { ok: true };
}
function refresh(G, i) { for (const j of reclassifyAround(G.world, i, 1)) G.touch(j); }
function raise(G, x, y, r, h) { const w = G.world, R = Math.ceil(r); for (let ay = -R; ay <= R; ay++) for (let ax = -R; ax <= R; ax++) { const d = Math.hypot(ax, ay); if (!inb(x + ax, y + ay) || d > r) continue; const i = idx(x + ax, y + ay); w.elev[i] = Math.max(w.elev[i], h * (1 - d / (r + 1.5))); refresh(G, i); } G.terrainEdited = true; }

// Pincel de terreno. Devuelve cuántas casillas cambió.
export function brush(G, id, x, y, r = 1.6) {
  const w = G.world, R = Math.ceil(r); let n = 0; const p = POWER[id];
  for (let ay = -R; ay <= R; ay++) for (let ax = -R; ax <= R; ax++) {
    const X = x + ax, Y = y + ay, d = Math.hypot(ax, ay);
    if (d > r || X < 1 || Y < 1 || X > W - 2 || Y > H - 2) continue;
    if (!canPay(G, id, .34)) return n ? n : -1;
    const i = idx(X, Y), e = w.elev[i], b = w.biome[i], city = G.cities.some(c => Math.abs(c.x - X) < 2 && Math.abs(c.y - Y) < 2);
    let ch = false;
    if (id === 'elevar') { if (e < .5) { w.elev[i] = e < 0 ? Math.min(.05, Math.max(e, -.3) + .16) : Math.min(.5, e + .05); if (w.elev[i] >= 0 && e < 0) { w.moist[i] = Math.max(w.moist[i], .45); } ch = true; } }
    else if (id === 'hundir') { if (!city && e > -.4) { w.elev[i] = e >= 0 ? (e > .12 ? e - .14 : -.03) : e - .08; if (w.elev[i] < 0) { w.river[i] = 0; w.impr[i] = 0; w.road[i] = 0; w.scar[i] = 0; const o = w.own[i]; if (o && w.elev[i] < -.13) { w.own[i] = 0; const c = G.city(o); if (c) c.tilesDirty = true; G.bordersDirty = true; } } ch = true; } }
    else if (id === 'montana') { if (!city && e < .74) { w.elev[i] = Math.min(.86, Math.max(e, .3) + .22 * (1 - d / (r + 1))); w.impr[i] = 0; w.road[i] = 0; ch = true; } }
    else if (id === 'bosque') { if (e >= 0 && !city && b !== B.BOSQUE && b !== B.SELVA && b !== B.TAIGA && b !== B.PICO && b !== B.MONTANA) { w.scar[i] = 0; w.impr[i] = 0; w.moist[i] = Math.max(w.moist[i], .68); w.temp[i] = Math.max(w.temp[i], .27); if (w.elev[i] > .44) w.elev[i] = .43; if (w.elev[i] < .036) w.elev[i] = .04; ch = true; } }
    else if (id === 'pradera') { if (e >= 0 && b !== B.PRADERA && b !== B.PICO && b !== B.MONTANA) { w.scar[i] = 0; w.temp[i] = clamp(w.temp[i], .44, .68); w.moist[i] = .47; w.fert[i] = Math.max(w.fert[i], 2); if (w.elev[i] > .44) w.elev[i] = .43; if (w.elev[i] < .036) w.elev[i] = .04; ch = true; } else if (e >= 0 && w.fert[i] < 2) { w.fert[i] = 2; ch = true; } }
    if (ch) { n++; refresh(G, i); pay(G, id, .34); if (G.rng.chance(.5)) G.effect('dust', X, Y, { p: id }); }
  }
  if (n) { G.count.terra += n; G.terrainEdited = true; G.count.miracles -= p.good ? n : 0; G.good -= (p.good || 0) * .34 * n * .9; }
  return n;
}

export function answerPrayer(G, pid) {
  const p = G.prayers.find(q => q.id === pid); if (!p) return no('Esa plegaria ya pasó.');
  const c = G.city(p.city), v = G.civ(p.civ); let r;
  if (['sanar', 'lluvia', 'escudo', 'natal', 'profeta'].includes(p.type)) r = castCity(G, p.type, c, .6); else r = castCiv(G, p.type, v, .6);
  if (r.ok) { G.prayers.splice(G.prayers.indexOf(p), 1); v.devotion = clamp(v.devotion + 14, 0, 100); G.count.prayer++; }
  return r;
}
export function rejectPrayer(G, pid) {
  const p = G.prayers.find(q => q.id === pid); if (!p) return;
  const v = G.civ(p.civ), c = G.city(p.city); G.prayers.splice(G.prayers.indexOf(p), 1);
  G.effect('bolt', c.x, c.y); v.fear = clamp(v.fear + 14, 0, 100); v.devotion = clamp(v.devotion - 9, 0, 100); G.evil += 1.5;
  G.addLog('rayo', `Respondes a los ${v.name} con un trueno. Ahora te temen.`, { x: c.x, y: c.y, c: v.id });
}
