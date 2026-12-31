// Motor de simulación. No toca el DOM: se puede ejecutar en Node para probar el equilibrio.
import { W, H, B, BIOMES, ERAS, TECHS, TRAITS, TRAIT, WONDERS, WONDER, CIV_COLORS, EMBLEMS, isWater } from './data.js';
import { RNG } from './rng.js';
import { generateWorld, classify, idx, inb, N, DIRS, findLands } from './worldgen.js';
import { makeLang, peopleName, cityName, leader, workName } from './names.js';

const { DX, DY } = DIRS;
const CAP_ERA = [34, 150, 520, 1050, 2600, 16000, 78000, 170000, 330000, 420000];
const SCI_EXPECT = [.82, 1.15, 1.6, 2.05, 2.6, 3.15, 3.7, 4.2, 4.7];
const MAX_CITIES = 112;
const clamp = (v, a, b) => v < a ? a : v > b ? b : v;
export const fmtPop = p => p >= 1e9 ? (p / 1e9).toFixed(p >= 1e10 ? 0 : 1).replace('.', ',') + '\u00a0mil\u00a0M' : p >= 1e6 ? (p / 1e6).toFixed(p >= 1e7 ? 0 : 1).replace('.', ',') + '\u00a0M' : p >= 1e4 ? Math.round(p / 1000) + '\u00a0mil' : Math.round(p).toLocaleString('es');
export const fmtYear = y => { const a = Math.abs(Math.round(y)); const s = String(a).replace(/\B(?=(\d{3})+(?!\d))/g, '.'); return y < 0 ? s + '\u00a0a.\u00a0C.' : s + '\u00a0d.\u00a0C.'; };
export const cityLevel = p => clamp(Math.floor(Math.log10(Math.max(10, p)) * 1.55 - 2.4), 0, 8);

// --- Búsqueda de caminos (A*) ---
const gS = new Float32Array(N), stamp = new Int32Array(N), from = new Int32Array(N), closed = new Int32Array(N);
let curStamp = 0;
const heapI = new Int32Array(N * 4), heapF = new Float32Array(N * 4);
let hn = 0;
function hpush(i, f) { let c = hn++; while (c > 0) { const p = (c - 1) >> 1; if (heapF[p] <= f) break; heapF[c] = heapF[p]; heapI[c] = heapI[p]; c = p; } heapF[c] = f; heapI[c] = i; }
function hpop() { const r = heapI[0], f = heapF[--hn], i = heapI[hn]; let c = 0; for (;;) { let k = c * 2 + 1; if (k >= hn) break; if (k + 1 < hn && heapF[k + 1] < heapF[k]) k++; if (heapF[k] >= f) break; heapF[c] = heapF[k]; heapI[c] = heapI[k]; c = k; } heapF[c] = f; heapI[c] = i; return r; }

export function findPath(w, a, b, sea = 0, landOnly = false, maxCost = 400) {
  const S = ++curStamp, bx = b % W, by = (b / W) | 0;
  hn = 0; gS[a] = 0; stamp[a] = S; from[a] = -1;
  hpush(a, 0);
  let it = 0;
  while (hn > 0 && it++ < 16000) {
    const c = hpop();
    if (closed[c] === S) continue;
    closed[c] = S;
    if (c === b) { const p = []; let k = c; while (k >= 0) { p.push(k); k = from[k]; } return p.reverse(); }
    if (gS[c] > maxCost) return null;
    const x = c % W, y = (c / W) | 0, cw = w.elev[c] < 0;
    for (let d = 0; d < 8; d++) {
      const nx = x + DX[d], ny = y + DY[d];
      if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
      const n = ny * W + nx, bi = w.biome[n];
      if (closed[n] === S) continue;
      let co;
      if (isWater(bi)) {
        if (landOnly || bi === B.HIELO) continue;
        if (bi === B.COSTA ? sea < 1 : bi === B.OCEANO ? sea < 2 : sea < 4) continue;
        co = .75; if (!cw) co += 2.5;
      } else { co = w.road[n] ? .5 : BIOMES[bi].cost; if (cw) co += 1.5; }
      if (d > 3) co *= 1.414;
      const g = gS[c] + co;
      if (stamp[n] !== S || g < gS[n]) {
        gS[n] = g; stamp[n] = S; from[n] = c;
        const ax = Math.abs(nx - bx), ay = Math.abs(ny - by);
        hpush(n, g + (Math.max(ax, ay) + .4 * Math.min(ax, ay)) * .5);
      }
    }
  }
  return null;
}

const GOALS = [
  { id: 'primero', name: 'Aliento de vida', desc: 'Crea tu primer pueblo.', r: 20, f: G => G.count.civ >= 1 || G.civs.length > 0 && G.opts.tribes > 0 },
  { id: 'aldeas', name: 'Creced y multiplicaos', desc: 'Que un pueblo tenga 3 ciudades.', r: 20, f: G => G.alive().some(c => c.cities.length >= 3) },
  { id: 'plegaria', name: 'Te escuchan', desc: 'Atiende 3 plegarias.', r: 25, f: G => G.count.prayer >= 3 },
  { id: 'bronce', name: 'Adiós a las cavernas', desc: 'Lleva a un pueblo a la Edad de Bronce.', r: 25, f: G => G.era >= 1 },
  { id: 'maravilla', name: 'Piedra sobre piedra', desc: 'Que se levanten 2 maravillas.', r: 30, f: G => Object.keys(G.wonders).length >= 2 },
  { id: 'tres', name: 'Muchas voces', desc: 'Ten 4 pueblos vivos a la vez.', r: 30, f: G => G.alive().length >= 4 },
  { id: 'paz', name: 'Las espadas, arados', desc: 'Impón la paz en una guerra.', r: 30, f: G => G.count.peace >= 1 },
  { id: 'geo', name: 'Alfarero de mundos', desc: 'Moldea 60 casillas de tierra.', r: 25, f: G => G.count.terra >= 60 },
  { id: 'imperio', name: 'Un imperio', desc: 'Que un pueblo gobierne 12 ciudades.', r: 40, f: G => G.alive().some(c => c.cities.length >= 12) },
  { id: 'renacer', name: 'Renacer', desc: 'Alcanza el Renacimiento.', r: 40, f: G => G.era >= 4 },
  { id: 'devotos', name: 'Un solo cielo', desc: 'Que 3 pueblos superen 80 de devoción.', r: 40, f: G => G.alive().filter(c => c.devotion >= 80).length >= 3 },
  { id: 'millon', name: 'Multitudes', desc: 'Diez millones de almas en el mundo.', r: 40, f: G => G.worldPop >= 1e7 },
  { id: 'futuro', name: 'Más allá de mañana', desc: 'Alcanza la Era Futurista.', r: 80, f: G => G.era >= 8 },
  { id: 'estrellas', name: 'Hijos de las estrellas', desc: 'Un pueblo parte hacia otros mundos.', r: 150, f: G => G.ascended.length > 0 },
];
export { GOALS };

export class Game {
  constructor(opts, saved) {
    this.fx = []; this.dirtyTiles = []; this.newEvents = [];
    if (saved) return this.restore(saved);
    this.opts = Object.assign({ mode: 'fe', tribes: 3, seed: 'genesis', type: 'azar', sea: 'medio', climate: 'templado' }, opts);
    this.world = generateWorld(this.opts);
    this.rng = new RNG(this.world.seed ^ 0x9e3779b9);
    this.id = 'w' + Date.now().toString(36);
    this.name = this.world.name;
    this.tickN = 0; this.year = -10000; this.era = 0;
    this.faith = 100; this.faithMax = 150;
    this.good = 0; this.evil = 0;
    this.civs = []; this.cities = []; this.units = []; this.prayers = []; this.wars = []; this.rel = {};
    this.wonders = {}; this.log = []; this.nextId = 1; this.ascended = []; this.goalsDone = [];
    this.count = { civ: 0, prayer: 0, peace: 0, terra: 0, miracles: 0, punish: 0, wars: 0 };
    this.worldPop = 0; this.faithIncome = 0; this.nextDisaster = 900; this.nextPrayer = 260;
    this.cityMap = new Map(); this.civMap = new Map();
    this.addLog('sol', `${this.name} emerge de las aguas. El tiempo comienza.`, { big: 1 });
    this.placeTribes(this.opts.tribes);
  }

  // --- Utilidades ---
  alive() { return this.civs.filter(c => c.alive); }
  civ(id) { return this.civMap.get(id); }
  city(id) { return this.cityMap.get(id); }
  relOf(a, b) { const k = a < b ? a + '_' + b : b + '_' + a; return this.rel[k] || (this.rel[k] = { v: 0, st: 'paz', met: false, truce: 0 }); }
  atWar(a, b) { return a !== b && this.relOf(a, b).st === 'guerra'; }
  enemiesOf(c) { return this.wars.filter(w => w.a === c.id || w.b === c.id).map(w => this.civ(w.a === c.id ? w.b : w.a)); }
  addLog(icon, text, o = {}) {
    const e = { y: Math.round(this.year), i: icon, s: text, x: o.x, t: o.y, c: o.c, big: o.big ? 1 : 0, n: this.tickN };
    this.log.push(e); if (this.log.length > 260) this.log.splice(0, this.log.length - 260);
    this.newEvents.push(e);
    if (this.newEvents.length > 40) this.newEvents.shift();
  }
  effect(k, x, y, d = {}) { if (this.fx.length < 80) this.fx.push(Object.assign({ k, x, y }, d)); }
  touch(i) { this.dirtyTiles.push(i); }
  tileFood(i) { const w = this.world, b = w.biome[i]; let f = BIOMES[b].food; if (w.river[i]) f += .5; if (w.fert[i]) f *= 1 + w.fert[i] * .15; if (w.impr[i]) f *= 1.5; return f; }

  later(t, f) { (this.queue = this.queue || []).push({ t: this.tickN + t, rt: t / 5, f }); }
  // Los efectos con retardo corren en tiempo real, también en pausa.
  runLater(dt) { if (!this.queue || !this.queue.length) return; const go = []; this.queue = this.queue.filter(q => { q.rt -= dt; if (q.rt <= 0) { go.push(q); return false; } return true; }); for (const q of go) q.f(); }

  // --- Civilizaciones ---
  siteScore(x, y, minCity = 5) {
    const w = this.world, i = idx(x, y), b = w.biome[i];
    if (isWater(b) || b === B.PICO || b === B.MONTANA || b === B.LAVA || b === B.NIEVE) return -1;
    if (w.own[i]) return -1;
    for (const c of this.cities) if (Math.abs(c.x - x) < minCity && Math.abs(c.y - y) < minCity && Math.hypot(c.x - x, c.y - y) < minCity) return -1;
    let s = 0, water = 0;
    for (let ay = -3; ay <= 3; ay++) for (let ax = -3; ax <= 3; ax++) {
      const X = x + ax, Y = y + ay; if (!inb(X, Y)) continue;
      const j = idx(X, Y); if (w.own[j]) continue;
      s += this.tileFood(j) / (1 + Math.hypot(ax, ay) * .25);
      if (w.river[j] || w.biome[j] === B.COSTA) water++;
    }
    if (w.river[i]) s += 4;
    return s + Math.min(4, water * .7);
  }
  placeTribes(n) {
    const spots = [];
    for (let t = 0; t < n; t++) {
      let best = null, bs = -1;
      for (let k = 0; k < 260; k++) {
        const x = this.rng.int(4, W - 5), y = this.rng.int(6, H - 7), s0 = this.siteScore(x, y);
        if (s0 < 9) continue;
        const land = this.world.lands[this.world.landId[idx(x, y)]];
        if (!land || land.size < 60) continue;
        const d = spots.length ? Math.min(...spots.map(p => Math.hypot(p.x - x, p.y - y))) : 40;
        if (d < 14) continue;
        const s = s0 + Math.min(d, 45) * .55 + this.rng.next() * 6;
        if (s > bs) { bs = s; best = { x, y }; }
      }
      if (best) { spots.push(best); this.createCiv(best.x, best.y, { silent: true }); }
    }
  }
  createCiv(x, y, o = {}) {
    const rng = this.rng, L = o.lang || makeLang(rng);
    const used = new Set(this.civs.map(c => c.name));
    let name = o.name; let g = 0;
    while (!name || (used.has(name) && !o.name)) { name = peopleName(rng, L); if (g++ > 20) break; }
    const usedCol = new Set(this.alive().map(c => c.color)), free = CIV_COLORS.map((_, i) => i).filter(i => !usedCol.has(i));
    const usedE = new Set(this.alive().map(c => c.emblem)), freeE = EMBLEMS.filter(e => !usedE.has(e));
    const c = {
      id: this.nextId++, name, lang: L, color: o.color != null ? o.color : (free.length ? rng.pick(free) : rng.int(0, CIV_COLORS.length - 1)),
      emblem: o.emblem || rng.pick(freeE.length ? freeE : EMBLEMS), traits: o.traits || [rng.pick(TRAITS).id],
      tn: o.tn || 0, order: null, prog: 0, culture: o.culture || 0, works: [], devotion: o.devotion != null ? o.devotion : 45, fear: o.fear || 0,
      stability: 70, golden: 0, dark: 0, bless: 0, alive: true, born: Math.round(this.year), peak: 0, capital: 0, wonderP: 0, nextRuler: this.tickN + rng.int(200, 420), aiT: rng.int(0, 39),
    };
    c.order = this.makeOrder(rng); c.cities = [];
    c.ruler = leader(rng, L, Math.min(8, Math.floor(c.tn / 6)));
    this.civs.push(c); this.civMap.set(c.id, c);
    this.refreshMods(c);
    if (x != null) {
      const city = this.foundCity(c, x, y, 130, true);
      city.name = o.cityName || city.name;
      if (!o.silent) this.addLog('cuna', `Nacen los ${c.name}. Encienden su primer fuego en ${city.name}.`, { x, y, c: c.id, big: 1 });
      else this.addLog('cuna', `Una tribu, los ${c.name}, se asienta en ${city.name}.`, { x, y, c: c.id });
    }
    return c;
  }
  makeOrder(rng) { const o = []; for (let e = 0; e < 9; e++) { const a = [0, 1, 2, 3, 4, 5].map(k => e * 6 + k); if (e === 8) { const l = a.pop(); rng.shuffle(a); a.push(l); } else if (e === 0) { const l = a.pop(); rng.shuffle(a); a.splice(4, 0, l); } else rng.shuffle(a); o.push(...a); } return o; }
  eraOf(c) { return Math.min(8, Math.floor(c.tn / 6)); }
  has(c, id) { const k = TECHS.findIndex(t => t.id === id), p = c.order.indexOf(k); return p < c.tn; }
  nextTech(c) { return c.tn < TECHS.length ? TECHS[c.order[c.tn]] : null; }
  refreshMods(c) {
    const m = { food: 1, prod: 1, sci: 1, mil: 1, def: 1, cult: 1, trade: 0, health: 0, stab: 0, faith: 0, sea: 0, air: 0, nuke: 0, orbit: 0, stars: 0, speed: 1, aggr: 0, expand: 0, devo: 0, wonder: 0 };
    const add = fx => { for (const k in fx) m[k] += fx[k]; };
    for (let i = 0; i < c.tn; i++) add(TECHS[c.order[i]].fx);
    for (const t of c.traits) add(TRAIT[t].fx);
    for (const id in this.wonders) { const ct = this.city(this.wonders[id]); if (ct && ct.civ === c.id) add(WONDER[id].fx); }
    c.m = m; c.era = this.eraOf(c);
    c.farms = this.has(c, 'agricultura'); c.roads = this.has(c, 'rueda');
  }

  // --- Ciudades ---
  foundCity(c, x, y, pop, capital = false) {
    const names = new Set(this.cities.map(k => k.name));
    let nm, g = 0; do { nm = cityName(this.rng, c.lang); } while (names.has(nm) && g++ < 20);
    const w = this.world, i = idx(x, y);
    const city = { id: this.nextId++, civ: c.id, x, y, name: nm, pop, cap: 400, food: 0, born: Math.round(this.year), hp: 1, shield: 0, rain: 0, baby: 0, plague: 0, immune: 0, drought: 0, wonders: [], seed: this.rng.int(1, 1e9), linked: 0, founder: c.id, burn: 0, flags: 0 };
    city.tiles = []; city.lv = cityLevel(pop);
    this.cities.push(city); this.cityMap.set(city.id, city); c.cities.push(city.id);
    if (capital || !c.capital) c.capital = city.id;
    // Despeja el solar.
    for (let ay = -1; ay <= 1; ay++) for (let ax = -1; ax <= 1; ax++) if (inb(x + ax, y + ay)) { const j = idx(x + ax, y + ay); if (w.impr[j]) { w.impr[j] = 0; } this.touch(j); }
    w.own[i] = city.id;
    this.claim(city); this.updateCap(city);
    city.hp = this.cityDef(city);
    return city;
  }
  radius(city) { const c = this.civ(city.civ); return 1.9 + city.lv * .42 + Math.min(1.4, c.culture / 1500) + (city.id === c.capital ? .5 : 0); }
  claim(city) {
    const w = this.world, r = this.radius(city), R = Math.ceil(r); let ch = false;
    for (let ay = -R; ay <= R; ay++) for (let ax = -R; ax <= R; ax++) {
      const d = Math.hypot(ax, ay); if (d > r + .3) continue;
      const X = city.x + ax, Y = city.y + ay; if (!inb(X, Y)) continue;
      const i = idx(X, Y), b = w.biome[i];
      if (b === B.HONDO || b === B.OCEANO || b === B.HIELO) continue;
      const o = w.own[i];
      if (o === city.id) continue;
      if (o) { const oc = this.city(o); if (oc) { const od = Math.hypot(oc.x - X, oc.y - Y); if (oc.civ === city.civ ? od <= d : od <= d + 1.5 || this.civ(oc.civ).culture > this.civ(city.civ).culture * .6) continue; oc.tilesDirty = true; } }
      w.own[i] = city.id; ch = true;
    }
    if (ch || city.tilesDirty || !city.tiles.length) this.collectTiles(city);
    if (ch) this.bordersDirty = true;
  }
  collectTiles(city) {
    const w = this.world, R = 8, t = [];
    for (let ay = -R; ay <= R; ay++) for (let ax = -R; ax <= R; ax++) { const X = city.x + ax, Y = city.y + ay; if (inb(X, Y)) { const i = idx(X, Y); if (w.own[i] === city.id) t.push(i); } }
    t.sort((a, b) => Math.hypot(a % W - city.x, (a / W | 0) - city.y) - Math.hypot(b % W - city.x, (b / W | 0) - city.y));
    city.tiles = t; city.tilesDirty = false;
  }
  updateCap(city) {
    const c = this.civ(city.civ); let f = 0;
    for (const i of city.tiles) f += this.tileFood(i);
    city.food = f;
    const e = c.tn / 6, a = Math.min(8, Math.floor(e)), k = CAP_ERA[a] * Math.pow(CAP_ERA[a + 1] / CAP_ERA[a], Math.min(1, e - a) * .85);
    let cap = Math.max(4, f) * k * (.55 + c.m.food * .45);
    if (city.rain) cap *= 1.35; if (city.drought) cap *= .5; if (c.golden) cap *= 1.25; if (c.dark) cap *= .7;
    if (city.id === c.capital) cap *= 1.3;
    city.cap = cap;
  }
  milPower(c) { return c.m.mil * (1 + c.tn * .075) * (c.bless ? 1.6 : 1) * (c.golden ? 1.1 : 1) * (c.dark ? .75 : 1); }
  cityDef(city) { const c = this.civ(city.civ); return (7 + city.lv * 3.2) * (1 + c.tn * .075) * Math.sqrt(c.m.mil) * c.m.def * (city.id === c.capital ? 1.5 : 1); }

  killPop(city, frac, cause) {
    if (city.shield) { this.effect('shieldhit', city.x, city.y); return 0; }
    const d = city.pop * frac; city.pop -= d; city.burn = 160;
    if (city.pop < 22) this.destroyCity(city, cause);
    return d;
  }
  destroyCity(city, cause) {
    const c = this.civ(city.civ), w = this.world;
    this.cities.splice(this.cities.indexOf(city), 1); this.cityMap.delete(city.id);
    c.cities = c.cities.filter(i => i !== city.id);
    for (const i of city.tiles) if (w.own[i] === city.id) { w.own[i] = 0; if (w.impr[i]) { w.impr[i] = 0; this.touch(i); } }
    for (const id of city.wonders) delete this.wonders[id];
    this.touch(idx(city.x, city.y)); this.bordersDirty = true;
    this.prayers = this.prayers.filter(p => p.city !== city.id);
    if (cause) this.addLog('calavera', `${city.name} desaparece${cause === true ? '' : ' ' + cause}.`, { x: city.x, y: city.y, c: c.id });
    this.effect('ruin', city.x, city.y);
    if (city.wonders.length) this.refreshMods(c);
    this.afterLoss(c, city.id);
  }
  afterLoss(c, cid) {
    if (!c.cities.length) {
      c.alive = false; c.died = Math.round(this.year);
      this.wars = this.wars.filter(w => w.a !== c.id && w.b !== c.id);
      // Marcadas además de quitadas: resolveUnits puede estar recorriendo la lista anterior.
      for (const u of this.units) if (u.civ === c.id) u.dead = true;
      this.units = this.units.filter(u => !u.dead);
      this.prayers = this.prayers.filter(p => p.civ !== c.id);
      this.addLog('calavera', `Los ${c.name} desaparecen de la historia. Sus canciones quedan en el viento.`, { big: 1, c: c.id });
      return;
    }
    if (c.capital === cid) {
      const nc = c.cities.map(i => this.city(i)).sort((a, b) => b.pop - a.pop)[0];
      c.capital = nc.id; c.stability -= 22;
      this.addLog('columna', `Los ${c.name} trasladan su capital a ${nc.name}.`, { x: nc.x, y: nc.y, c: c.id });
    }
  }
  transferCity(city, to, how) {
    const old = this.civ(city.civ);
    old.cities = old.cities.filter(i => i !== city.id);
    city.civ = to.id; to.cities.push(city.id);
    city.linked = 0; city.hp = this.cityDef(city) * .5;
    if (city.wonders.length) { this.refreshMods(old); this.refreshMods(to); }
    this.bordersDirty = true; this.updateCap(city);
    this.prayers = this.prayers.filter(p => p.city !== city.id);
    if (how) this.afterLoss(old, city.id);
  }

  // --- Relaciones y guerras ---
  declareWar(a, b, cause) {
    const r = this.relOf(a.id, b.id);
    if (r.st === 'guerra' || !a.alive || !b.alive) return false;
    r.st = 'guerra'; r.met = true; r.v = Math.min(r.v, -60);
    this.wars.push({ a: a.id, b: b.id, start: this.tickN, exA: 0, exB: 0, takA: 0, takB: 0 });
    this.count.wars++;
    const ca = this.city(a.capital);
    this.addLog('espada', `Guerra: los ${a.name} atacan a los ${b.name}${!cause ? '' : cause[0] === ',' ? cause : ' ' + cause}.`, { x: ca && ca.x, y: ca && ca.y, c: a.id, big: 1 });
    for (const x of [a, b]) { const cc = this.city(x.capital); if (cc) this.effect('war', cc.x, cc.y); }
    // Los aliados del defensor pueden sumarse.
    for (const o of this.alive()) if (o !== a && o !== b && this.relOf(o.id, b.id).st === 'alianza' && this.relOf(o.id, a.id).st === 'paz' && this.rng.chance(.55)) {
      const r2 = this.relOf(o.id, a.id); r2.st = 'guerra'; r2.v = Math.min(r2.v, -40);
      this.wars.push({ a: o.id, b: a.id, start: this.tickN, exA: 0, exB: 0, takA: 0, takB: 0 });
      this.addLog('manos', `Los ${o.name} honran su alianza y entran en la guerra contra los ${a.name}.`, { c: o.id });
    }
    return true;
  }
  makePeace(w, divine) {
    const a = this.civ(w.a), b = this.civ(w.b), r = this.relOf(w.a, w.b);
    r.st = 'paz'; r.v = divine ? 15 : -18; r.truce = this.tickN + (divine ? 1100 : 650);
    this.wars.splice(this.wars.indexOf(w), 1);
    const won = w.takA - w.takB;
    let tail = '.';
    if (won > 0) tail = `: los ${a.name} salen vencedores.`; else if (won < 0) tail = `: los ${b.name} salen vencedores.`;
    const y0 = w.start;
    this.addLog('paloma', divine ? `Tu voz detiene la guerra entre los ${a.name} y los ${b.name}.` : `Paz entre los ${a.name} y los ${b.name}${tail}`, { big: divine ? 1 : 0, c: a.id });
    for (const u of this.units) if (u.type === 'army' && (u.civ === a.id || u.civ === b.id)) { const c = this.civ(u.civ); if (!this.enemiesOf(c).length) this.sendHome(u); }
    return y0;
  }
  ally(a, b) {
    const w = this.wars.find(w => (w.a === a.id && w.b === b.id) || (w.a === b.id && w.b === a.id));
    if (w) this.makePeace(w, true);
    const r = this.relOf(a.id, b.id); r.st = 'alianza'; r.v = Math.max(r.v, 70); r.met = true;
    this.addLog('manos', `Los ${a.name} y los ${b.name} sellan una alianza.`, { c: a.id });
  }
  sendHome(u) { const c = this.civ(u.civ), h = this.city(u.home) || this.city(c.capital); u.siege = 0; if (!h) { u.dead = true; return; } u.target = h.id; u.back = true; this.route(u, idx(h.x, h.y)); if (!u.path) u.dead = true; }
  route(u, to) { const c = this.civ(u.civ); u.path = findPath(this.world, idx(clamp(Math.round(u.x), 0, W - 1), clamp(Math.round(u.y), 0, H - 1)), to, c ? c.m.sea : 0); u.pi = 0; return u.path; }

  spawnArmy(c, enemy) {
    const mine = c.cities.map(i => this.city(i)), theirs = enemy.cities.map(i => this.city(i));
    let best = null, bd = 1e9;
    for (const m of mine) { if (m.pop < m.cap * .22 && mine.length > 1) continue; for (const t of theirs) { if (t.shield) continue; const d = Math.hypot(m.x - t.x, m.y - t.y) - m.lv * 1.5 + this.rng.next() * 3; if (d < bd) { bd = d; best = [m, t]; } } }
    if (!best) return null;
    const [m, t] = best, p = findPath(this.world, idx(m.x, m.y), idx(t.x, t.y), c.m.sea);
    if (!p) return null;
    const str = (8 + m.lv * 3.2) * this.milPower(c) * this.rng.range(.85, 1.15);
    m.pop *= .965;
    const u = { id: this.nextId++, type: 'army', civ: c.id, x: m.x, y: m.y, path: p, pi: 0, str, max: str, target: t.id, home: m.id, siege: 0, foe: enemy.id };
    this.units.push(u); return u;
  }
  resolveUnits() {
    const w = this.world, us = this.units;
    const armies = us.filter(u => u.type === 'army' && !u.dead);
    // Batallas entre ejércitos
    for (let i = 0; i < armies.length; i++) for (let j = i + 1; j < armies.length; j++) {
      const a = armies[i], b = armies[j];
      if (a.dead || b.dead || !this.atWar(a.civ, b.civ)) continue;
      if (Math.abs(a.x - b.x) > 1.3 || Math.abs(a.y - b.y) > 1.3) continue;
      a.fight = b.fight = this.tickN;
      const da = b.str * .035 * this.rng.range(.5, 1.5), db = a.str * .035 * this.rng.range(.5, 1.5);
      a.str -= da; b.str -= db;
      if (this.tickN % 3 === 0) this.effect('clash', (a.x + b.x) / 2, (a.y + b.y) / 2);
      for (const [l, v] of [[a, b], [b, a]]) if (l.str < l.max * .18 && !l.dead) {
        l.dead = true; this.addExhaust(l.civ, v.civ, 16);
        if (this.rng.chance(.5)) { const near = this.nearestCity(l.x, l.y); this.addLog('espada', `Los ${this.civ(v.civ).name} vencen a los ${this.civ(l.civ).name}${near ? ' cerca de ' + near.name : ''}.`, { x: l.x, y: l.y, c: v.civ }); }
        if (l.hero) this.addLog('casco', `Cae ${l.hero}, héroe de los ${this.civ(l.civ).name}.`, { x: l.x, y: l.y, c: l.civ, big: 1 });
      }
    }
    for (const u of us) {
      if (u.dead) continue;
      const c = this.civ(u.civ);
      if (u.life != null && --u.life <= 0) { u.dead = true; if (u.hero) this.addLog('casco', `${u.hero} muere de viejo, rodeado de los suyos.`, { x: u.x, y: u.y, c: u.civ }); continue; }
      if (u.fight === this.tickN) continue;
      if (u.siege) { this.siege(u, c); continue; }
      if (u.wait > 0) { u.wait--; continue; }
      if (!u.path) { this.arrive(u, c); continue; }
      // Movimiento
      let v = (u.type === 'army' ? .11 : u.type === 'prophet' ? .12 : .1) * (.8 + c.m.speed * .55);
      while (v > 0 && u.pi < u.path.length - 1) {
        const n = u.path[u.pi + 1], nx = n % W, ny = (n / W) | 0;
        const cost = isWater(w.biome[n]) ? .55 : w.road[n] ? .5 : Math.min(3, BIOMES[w.biome[n]].cost);
        const dx = nx - u.x, dy = ny - u.y, d = Math.hypot(dx, dy), st = v / cost;
        if (st >= d) { u.x = nx; u.y = ny; u.pi++; v -= d * cost; } else { u.x += dx / d * st; u.y += dy / d * st; u.dx = dx; v = 0; }
      }
      if (u.pi >= u.path.length - 1) this.arrive(u, c);
    }
    if (us.some(u => u.dead)) this.units = this.units.filter(u => !u.dead);
  }
  arrive(u, c) {
    u.path = null;
    if (u.type === 'settler') {
      u.dead = true;
      const x = Math.round(u.x), y = Math.round(u.y), i = idx(x, y), w = this.world;
      const near = this.cities.some(k => Math.hypot(k.x - x, k.y - y) < 4);
      if (near || w.elev[i] < 0 || (w.own[i] && this.civ(this.city(w.own[i])?.civ)?.id !== c.id)) { const h = this.nearestCity(x, y, k => k.civ === c.id); if (h) h.pop += u.pop * .5; return; }
      const nc = this.foundCity(c, x, y, u.pop);
      const land = w.lands[w.landId[i]], cap = this.city(c.capital), over = cap && w.landId[idx(cap.x, cap.y)] !== w.landId[i];
      this.addLog('huellas', over && land && land.name ? `Los ${c.name} cruzan el mar y fundan ${nc.name} en ${land.name}.` : `Los ${c.name} fundan ${nc.name}.`, { x, y, c: c.id });
      this.effect('found', x, y, { c: c.color });
    } else if (u.type === 'army') {
      if (u.back) { u.dead = true; if (u.hero) { u.dead = false; u.back = false; u.wait = 60; } return; }
      const t = this.city(u.target);
      if (!t || !this.atWar(u.civ, t.civ)) { this.retarget(u, c); return; }
      if (Math.hypot(t.x - u.x, t.y - u.y) < 1.6) u.siege = 1; else if (!this.route(u, idx(t.x, t.y))) u.dead = !u.hero;
    } else if (u.type === 'trader') {
      u.dead = true;
      const t = this.city(u.target), h = this.city(u.home);
      if (t && h) {
        const k = 1 + c.m.trade; c.culture += .8 * k; c.wonderP += .9 * k; h.pop *= 1.004; t.pop *= 1.004;
        if (t.civ !== u.civ) { const r = this.relOf(u.civ, t.civ); r.v = Math.min(100, r.v + (r.v > 30 ? .5 : 1.1) * k); r.met = true; this.civ(t.civ).culture += .8 * k; }
        this.effect('coin', t.x, t.y);
      }
    } else if (u.type === 'prophet') {
      const t = this.city(u.target);
      if (t) { const k = this.civ(t.civ); k.devotion = Math.min(100, k.devotion + 9); k.stability = Math.min(100, k.stability + 3); this.effect('halo', t.x, t.y); }
      u.seen = (u.seen || []).concat(u.target);
      if (u.seen.length > 5) { u.dead = true; this.addLog('profeta', `${u.name} se despide del mundo. Sus palabras se quedan.`, { x: u.x, y: u.y, c: u.civ }); return; }
      const next = this.cities.filter(k => !u.seen.includes(k.id)).sort((a, b) => Math.hypot(a.x - u.x, a.y - u.y) - Math.hypot(b.x - u.x, b.y - u.y)).slice(0, 4);
      for (const n of next) if (this.route(u, idx(n.x, n.y))) { u.target = n.id; u.wait = 25; return; }
      u.dead = true;
    }
  }
  retarget(u, c) {
    const en = this.enemiesOf(c); u.siege = 0;
    if (!en.length) { if (u.hero) { u.wait = 40; u.path = null; if (Math.hypot(u.x - (this.city(c.capital)?.x || u.x), u.y - (this.city(c.capital)?.y || u.y)) > 2) this.sendHome(u); } else this.sendHome(u); return; }
    const ts = en.flatMap(e => e.cities.map(i => this.city(i))).filter(t => !t.shield).sort((a, b) => Math.hypot(a.x - u.x, a.y - u.y) - Math.hypot(b.x - u.x, b.y - u.y)).slice(0, 3);
    for (const t of ts) if (this.route(u, idx(t.x, t.y))) { u.target = t.id; u.back = false; return; }
    if (u.hero) u.wait = 60; else this.sendHome(u);
  }
  siege(u, c) {
    const t = this.city(u.target);
    if (!t || !this.atWar(u.civ, t.civ)) { u.siege = 0; this.retarget(u, c); return; }
    if (t.shield) { u.str *= .97; if (this.tickN % 6 === 0) this.effect('shieldhit', t.x, t.y); if (u.str < u.max * .3) u.dead = true; return; }
    const d = this.civ(t.civ);
    t.siegeT = this.tickN;
    t.hp -= u.str * .03 * this.rng.range(.5, 1.5);
    u.str -= this.cityDef(t) * .024 * this.rng.range(.5, 1.5);
    if (this.tickN % 4 === 0) this.effect('clash', t.x + this.rng.range(-.8, .8), t.y + this.rng.range(-.8, .8));
    if (u.str < u.max * .15) { u.dead = true; this.addExhaust(u.civ, t.civ, 18); if (u.hero) this.addLog('casco', `Cae ${u.hero}, héroe de los ${c.name}, ante los muros de ${t.name}.`, { x: t.x, y: t.y, c: c.id, big: 1 }); else if (this.rng.chance(.5)) this.addLog('escudo', `${t.name} resiste el asedio de los ${c.name}.`, { x: t.x, y: t.y, c: d.id }); return; }
    if (t.hp <= 0) {
      const w = this.wars.find(w => (w.a === c.id && w.b === d.id) || (w.b === c.id && w.a === d.id));
      if (w) { if (w.a === c.id) w.takA++; else w.takB++; }
      this.addExhaust(d.id, c.id, 26);
      u.siege = 0;
      if (t.pop < 260 && c.era < 2) { t.pop = 0; this.destroyCity(t, `, arrasada por los ${c.name}`); }
      else { t.pop *= .72; t.burn = 220; const wasCap = d.capital === t.id; this.transferCity(t, c, 'war'); this.addLog('espada', `Los ${c.name} conquistan ${t.name}${wasCap ? ', capital de los ' + d.name : ''}.`, { x: t.x, y: t.y, c: c.id, big: wasCap ? 1 : 0 }); d.stability -= 8; this.effect('capture', t.x, t.y, { c: c.color }); }
      u.str *= .85; if (d.alive) this.retarget(u, c); else this.sendHome(u);
    }
  }
  addExhaust(loser, winner, n) { for (const w of this.wars) { if (w.a === loser && w.b === winner) { w.exA += n; w.exB += n * .35; } else if (w.b === loser && w.a === winner) { w.exB += n; w.exA += n * .35; } } }
  nearestCity(x, y, f) { let b = null, bd = 1e9; for (const c of this.cities) { if (f && !f(c)) continue; const d = Math.hypot(c.x - x, c.y - y); if (d < bd) { bd = d; b = c; } } return b; }

  // --- Paso de tiempo ---
  tick() {
    this.tickN++;
    const T = this.tickN;
    this.year += ERAS[this.era].yearsPerTick; if (this.year > -1 && this.year < 1) this.year = 1;
    for (const c of this.cities.slice()) if (this.cityMap.has(c.id)) this.tickCity(c, T);
    for (const c of this.civs) if (c.alive) this.tickCiv(c, T);
    this.resolveUnits();
    if (T % 10 === 0) this.tickRelations();
    if (T % 20 === 0) this.tickWorld();
    if (T >= this.nextDisaster) this.naturalDisaster();
    if (T >= this.nextPrayer) this.newPrayer();
    if (T % 5 === 0) this.tickPrayers();
    this.faith = Math.min(this.faithMax, this.faith + this.faithIncome);
    if (this.opts.mode === 'creativo') this.faith = this.faithMax;
  }
  tickCity(c, T) {
    const v = this.civ(c.civ), k = (T + c.id) % 20;
    if (k === 0) { if (c.tilesDirty) this.collectTiles(c); const lv = cityLevel(c.pop); if (lv !== c.lv) { c.lv = lv; } this.claim(c); }
    if (k === 0 || k === 10) this.updateCap(c);
    if (c.rain) c.rain--; if (c.baby) c.baby--; if (c.shield) c.shield--; if (c.immune) c.immune--; if (c.burn) c.burn--;
    if (c.drought) { c.drought--; if (!c.drought) this.addLog('lluvia', `Vuelve la lluvia a ${c.name}.`, { x: c.x, y: c.y, c: v.id }); }
    const r = (v.era === 0 ? .0105 : .0058) * (c.baby ? 3.2 : 1) * (c.rain ? 1.3 : 1), q = c.pop / c.cap;
    c.pop += q < 1 ? c.pop * r * (1 - q) : -c.pop * Math.min(.004, (q - 1) * .006);
    if (c.plague) {
      c.plague--; c.pop *= 1 - .0052 * Math.max(.12, 1 - v.m.health);
      if (T % 12 === 0 && this.rng.chance(.1 * Math.max(.1, 1 - v.m.health))) { const n = this.nearestCity(c.x, c.y, o => o !== c && !o.plague && !o.immune && !o.shield && Math.hypot(o.x - c.x, o.y - c.y) < 13); if (n) { n.plague = 150; this.effect('plague', n.x, n.y); } }
      if (!c.plague) c.immune = 900;
    }
    const D = this.cityDef(c);
    if (c.hp < D && !(c.siegeT > T - 8)) c.hp = Math.min(D, c.hp + D * .008);
    if (c.pop < 22) { this.destroyCity(c, 'en el olvido'); return; }
    if ((T + c.id) % 26 === 0) this.improve(c, v);
  }
  improve(c, v) {
    const w = this.world;
    if (v.farms) {
      const want = Math.min(c.tiles.length * .42, 1 + c.lv * 2.6); let have = 0, cand = -1, cs = 0; const st = v.era + 1;
      for (const i of c.tiles) {
        if (w.impr[i]) { have++; const o = w.impr[i]; if ((o < 6 && st >= 6) || (o < 9 && st >= 9) || (o >= 9 && st < 9) || (o >= 6 && st < 6)) { w.impr[i] = st; this.touch(i); } continue; }
        const d = Math.hypot(i % W - c.x, (i / W | 0) - c.y); if (d < 1.5 || w.river[i] || w.road[i]) continue;
        const b = w.biome[i], s = (b === B.PRADERA ? 5 : b === B.SABANA ? 4 : b === B.BOSQUE ? 2.6 : b === B.COLINA ? 1.8 : b === B.SELVA ? 1.6 : b === B.PANTANO ? 1.2 : b === B.DESIERTO && v.era > 5 ? 1.5 : 0) - d * .35 + (this.nearRiver(i) ? 1.5 : 0);
        if (s > cs) { cs = s; cand = i; }
      }
      if (have < want && cand >= 0) { w.impr[cand] = st; this.touch(cand); }
    }
    if (v.roads && c.linked < 2 && this.rng.chance(.5)) {
      const o = v.cities.map(i => this.city(i)).filter(k => k !== c && !(c.links || []).includes(k.id)).sort((a, b) => Math.hypot(a.x - c.x, a.y - c.y) - Math.hypot(b.x - c.x, b.y - c.y))[0];
      c.linked++;
      if (o && Math.hypot(o.x - c.x, o.y - c.y) < 22) {
        const p = findPath(w, idx(c.x, c.y), idx(o.x, o.y), 0, true, 60);
        if (p) { const lv = this.roadLevel(v); for (const i of p) if (w.road[i] < lv) { w.road[i] = lv; if (w.impr[i]) w.impr[i] = 0; this.touch(i); } c.links = (c.links || []).concat(o.id); o.links = (o.links || []).concat(c.id); }
      }
    }
  }
  roadLevel(v) { return v.era >= 8 ? 5 : v.era >= 6 ? 4 : this.has(v, 'ferrocarril') ? 3 : v.era >= 2 ? 2 : 1; }
  nearRiver(i) { const w = this.world, x = i % W, y = (i / W) | 0; for (let d = 0; d < 4; d++) if (inb(x + DX[d], y + DY[d]) && w.river[idx(x + DX[d], y + DY[d])]) return true; return false; }

  tickCiv(c, T) {
    if (c.golden && !--c.golden) this.addLog('corona', `Termina la edad de oro de los ${c.name}.`, { c: c.id });
    if (c.dark && !--c.dark) this.addLog('sol', `Los ${c.name} salen de su edad oscura.`, { c: c.id });
    if (c.bless) c.bless--;
    const n = c.cities.length;
    // Ciencia
    let diff = 0; if (T % 10 === c.id % 10) { for (const o of this.civs) if (o.alive && o !== c && o.tn > c.tn && this.relOf(c.id, o.id).met) diff = Math.max(diff, o.tn - c.tn); c.diff = diff; }
    let sci = (.5 + Math.min(n, 14) * .06) * c.m.sci * (1 + Math.min(20, c.diff || 0) * .13) * (c.golden ? 1.6 : 1) * (c.dark ? .4 : 1) * (c.stability < 25 ? .7 : 1);
    c.sciRate = sci;
    if (c.tn < TECHS.length) { c.prog += sci / this.techCost(c); if (c.prog >= 1) this.learn(c); } else c.culture += sci * .1;
    // Cultura
    let cu = (.04 + n * .012) * c.m.cult * (1 + c.era * .28) * (c.golden ? 1.7 : 1) * (c.dark ? .5 : 1);
    c.culture += cu; c.cultRate = cu;
    c.wonderP += (.05 + n * .014) * c.m.prod * (1 + c.m.wonder) * (1 + c.era * .32) * (c.golden ? 1.5 : 1);
    if (T >= c.nextRuler) {
      c.ruler = leader(this.rng, c.lang, c.era); c.nextRuler = T + this.rng.int(260, 560);
      if (this.rng.chance(.35)) this.addLog('corona', `${c.ruler.title} ${c.ruler.name} guía ahora a los ${c.name}.`, { c: c.id });
    }
    // Estabilidad, devoción y temor
    if ((T + c.id) % 10 === 0) {
      const war = this.enemiesOf(c).length, over = Math.max(0, n - 5 - c.era * 1.5), tgt = clamp(66 + c.m.stab + (c.golden ? 22 : 0) - (c.dark ? 26 : 0) - war * 9 - over * 2.6 + (c.devotion - 50) * .16, 2, 100);
      c.stability += (tgt - c.stability) * .03;
      const base = clamp(32 + c.m.devo + c.m.faith * 22 - (c.era >= 5 ? (c.era - 4) * 3.5 : 0), 5, 80);
      c.devotion += (base - c.devotion) * (c.devotion > base ? .0045 : .01) * (1 / (1 + c.m.faith));
      c.fear *= .994;
    }
    if ((T + c.aiT) % 40 === 0) this.civAI(c, T);
    // Obras y maravillas
    const lvl = Math.floor(Math.pow(c.culture / 14, .62)); if (lvl > (c.clv || 0)) { c.clv = lvl; if (lvl % 3 === 0) this.makeWork(c); }
    if (T % 30 === c.id % 30) this.tryWonder(c);
    let pop = 0; for (const i of c.cities) pop += this.city(i).pop; c.pop = pop; if (pop > c.peak) c.peak = pop;
  }
  techCost(c) { const e = Math.min(8, Math.floor(c.tn / 6)); return 185 * SCI_EXPECT[e] * (e === 0 ? .72 : e === 8 ? 1.25 : 1); }
  learn(c, divine) {
    const t = this.nextTech(c); if (!t) return null;
    const e0 = c.era; c.tn++; c.prog = 0; this.refreshMods(c);
    const cap = this.city(c.capital), first = !this.civs.some(o => o !== c && o.tn && o.order && o.order.indexOf(t.idx) < o.tn);
    const pos = { x: cap.x, y: cap.y, c: c.id };
    if (first || divine) this.addLog('bombilla', divine ? `Inspirados por ti, los ${c.name} descubren: ${t.name}.` : `Los ${c.name} descubren: ${t.name}.`, pos);
    if (first && !divine) this.effect('idea', cap.x, cap.y);
    if (c.era > e0) {
      const w1 = c.era > this.era;
      this.addLog('sol', `Los ${c.name} entran en ${this.eraArt(c.era)}.`, Object.assign({ big: w1 ? 2 : 0 }, pos));
      if (w1) { this.era = c.era; this.eraJust = c.era; }
      this.effect('era', cap.x, cap.y, { c: c.color });
      this.upgradeRoads(c);
    } else if (t.id === 'ferrocarril') this.upgradeRoads(c);
    if (t.id === 'interestelar') this.ascend(c);
    return t;
  }
  eraArt(e) { return (['Renacimiento'].includes(ERAS[e].name) ? 'el ' : 'la ') + ERAS[e].name; }
  forget(c, n) {
    const e0 = c.era, lost = [];
    for (let i = 0; i < n && c.tn > 0; i++) { c.tn--; lost.push(TECHS[c.order[c.tn]].name); }
    c.prog = 0; this.refreshMods(c);
    if (c.era < e0) { this.addLog('eclipse', `Los ${c.name} retroceden a ${this.eraArt(c.era)}.`, { c: c.id }); this.recalcEra(); }
    return lost;
  }
  recalcEra() { const a = this.alive(); this.era = a.length ? Math.max(...a.map(c => c.era)) : 0; }
  upgradeRoads(c) { const lv = this.roadLevel(c), w = this.world; for (const id of c.cities) for (const i of this.city(id).tiles) if (w.road[i] && w.road[i] !== lv) { w.road[i] = lv; this.touch(i); } }
  makeWork(c) {
    const city = this.city(this.rng.pick(c.cities)), nm = workName(this.rng, c.lang, c.era, city.name);
    c.works.push({ y: Math.round(this.year), n: nm }); if (c.works.length > 14) c.works.shift();
    this.addLog('mascara', `Los ${c.name} crean ${nm}.`, { x: city.x, y: city.y, c: c.id });
    this.effect('note', city.x, city.y); return nm;
  }
  availWonder(c, city) { return WONDERS.filter(w => !this.wonders[w.id] && w.era <= c.era && w.era >= c.era - 1 && (!w.coast || this.isCoastal(city))).sort((a, b) => b.era - a.era || a.cost - b.cost); }
  isCoastal(city) { const w = this.world; for (let ay = -2; ay <= 2; ay++) for (let ax = -2; ax <= 2; ax++) if (inb(city.x + ax, city.y + ay) && w.elev[idx(city.x + ax, city.y + ay)] < 0) return true; return false; }
  tryWonder(c) {
    if (c.dark) return;
    const cs = c.cities.map(i => this.city(i)).filter(k => k.wonders.length < 2 && k.lv >= 1).sort((a, b) => b.pop - a.pop).slice(0, 3);
    for (const k of cs) { const w = this.availWonder(c, k).find(w => c.wonderP >= w.cost); if (w) { c.wonderP -= w.cost; this.buildWonder(c, k, w); return; } }
  }
  buildWonder(c, city, w) {
    this.wonders[w.id] = city.id; city.wonders.push(w.id); c.culture += w.cost * .12; c.stability = Math.min(100, c.stability + 8);
    this.refreshMods(c);
    this.addLog('columna', `${city.name} termina su maravilla: ${w.name}.`, { x: city.x, y: city.y, c: c.id, big: 1 });
    this.effect('wonder', city.x, city.y);
  }
  ascend(c) {
    if (this.ascended.includes(c.id)) return;
    this.ascended.push(c.id); const k = this.city(c.capital);
    this.addLog('estrella', `Los ${c.name} lanzan la primera nave hacia otra estrella. Llevan tu nombre grabado en el casco.`, { x: k.x, y: k.y, c: c.id, big: 1 });
    this.effect('starship', k.x, k.y); this.justAscended = c.id;
  }
  civAI(c, T) {
    const rng = this.rng, w = this.world, mine = c.cities.map(i => this.city(i));
    // Expansión
    const lim = 5 + c.era * 2.4 + c.m.expand * 5;
    if (this.cities.length < MAX_CITIES && !c.dark && rng.chance((.55 + c.m.expand * .4) / (1 + Math.max(0, mine.length - 2) * .16) * (mine.length > lim ? .25 : 1)) && this.units.filter(u => u.type === 'settler' && u.civ === c.id).length < 1 + mine.length / 8) {
      const src = mine.filter(m => m.pop > m.cap * .42 && m.pop > 220);
      if (src.length) { const s = rng.pick(src); this.sendSettlers(c, s); }
    }
    // Guerra en curso
    const en = this.enemiesOf(c);
    if (en.length) {
      const arm = this.units.filter(u => u.type === 'army' && u.civ === c.id && !u.back), max = Math.min(5, 1 + Math.floor(mine.length / 3));
      if (arm.length < max) this.spawnArmy(c, rng.pick(en));
      for (const u of this.units) if (u.hero && u.civ === c.id && !u.path && !u.siege) this.retarget(u, c);
      if (c.m.nuke && c.era >= 6 && rng.chance(.022)) this.nuke(c, rng.pick(en));
    }
    // Comercio
    if ((c.roads || c.m.trade > 0) && mine.length && this.units.filter(u => u.type === 'trader').length < 18 && rng.chance(.35 + c.m.trade * .3)) {
      const s = rng.pick(mine), ts = this.cities.filter(k => k !== s && !this.atWar(k.civ, c.id) && Math.hypot(k.x - s.x, k.y - s.y) < 16 + c.era * 7);
      if (ts.length) { const t = rng.weighted(ts, k => (k.civ !== c.id ? 2.2 : 1) * (1 + k.lv) / (4 + Math.hypot(k.x - s.x, k.y - s.y))); const p = findPath(w, idx(s.x, s.y), idx(t.x, t.y), c.m.sea, false, 130); if (p) this.units.push({ id: this.nextId++, type: 'trader', civ: c.id, x: s.x, y: s.y, path: p, pi: 0, target: t.id, home: s.id }); }
    }
    // Revueltas y colapsos
    if (mine.length >= 4 && c.stability < 42 && rng.chance((44 - c.stability) * .005)) this.revolt(c);
    if (c.stability < 14 && !c.dark && c.tn > 3 && rng.chance(.1)) { c.dark = 420; const l = this.forget(c, rng.int(1, 2)); this.addLog('eclipse', `Caos entre los ${c.name}: olvidan ${l.join(' y ')}.`, { c: c.id, big: 1 }); c.stability = 40; }
    if (c.stability > 88 && !c.golden && !en.length && rng.chance(.02)) { c.golden = 380; this.addLog('corona', `Los ${c.name} viven una edad de oro.`, { c: c.id }); }
  }
  sendSettlers(c, s, dest) {
    const w = this.world, rng = this.rng; let path = null;
    if (dest != null) path = findPath(w, idx(s.x, s.y), dest, Math.max(c.m.sea, 4), false, 900);
    else {
      const R = 11 + c.era * 2 + c.m.sea * 5, cand = [];
      for (let k = 0; k < 46; k++) { const a = rng.next() * 6.283, d = rng.range(5, R), x = Math.round(s.x + Math.cos(a) * d), y = Math.round(s.y + Math.sin(a) * d); if (!inb(x, y) || x < 2 || y < 2 || x > W - 3 || y > H - 3) continue; if (w.landId[idx(x, y)] !== w.landId[idx(s.x, s.y)] && c.m.sea < 1) continue; const sc = this.siteScore(x, y, 5.5); if (sc > 7.5) cand.push([sc - d * .35, idx(x, y)]); }
      cand.sort((a, b) => b[0] - a[0]);
      for (const [, i] of cand.slice(0, 2)) { path = findPath(w, idx(s.x, s.y), i, c.m.sea, false, 90); if (path) break; }
    }
    if (!path) return false;
    const pop = Math.max(70, Math.min(s.pop * .14, 60000)); s.pop -= Math.min(s.pop * .3, pop);
    this.units.push({ id: this.nextId++, type: 'settler', civ: c.id, x: s.x, y: s.y, path, pi: 0, pop, home: s.id, guided: dest != null });
    return true;
  }
  revolt(c) {
    const cap = this.city(c.capital), far = c.cities.map(i => this.city(i)).filter(k => k !== cap).sort((a, b) => Math.hypot(b.x - cap.x, b.y - cap.y) - Math.hypot(a.x - cap.x, a.y - cap.y));
    const seed = far[0]; if (!seed) return;
    const grp = [seed].concat(far.slice(1).filter(k => Math.hypot(k.x - seed.x, k.y - seed.y) < Math.hypot(k.x - cap.x, k.y - cap.y) * .8).slice(0, Math.floor(c.cities.length / 3)));
    const lang = Object.assign({}, c.lang, { ps: this.rng.pick(['i', 'os', 'es', 'ar', 'in', 'ari']), v: this.rng.int(0, 8) });
    const tr = this.rng.shuffle(TRAITS.map(t => t.id).filter(t => !c.traits.includes(t)))[0];
    const n = this.createCiv(null, null, { lang, tn: c.tn, traits: [tr], devotion: c.devotion * .9, fear: c.fear, culture: c.culture * .35 });
    n.order = c.order.slice(); n.tn = c.tn; n.prog = 0; this.refreshMods(n);
    n.capital = seed.id;
    for (const k of grp) { this.transferCity(k, n, null); k.hp = this.cityDef(k); }
    n.clv = Math.floor(Math.pow(n.culture / 14, .62));
    c.stability = Math.min(80, c.stability + 34);
    this.addLog('discordia', `${seed.name} se rebela contra los ${c.name}. Nace un pueblo nuevo: los ${n.name}.`, { x: seed.x, y: seed.y, c: n.id, big: 1 });
    const r = this.relOf(c.id, n.id); r.met = true; r.v = -45;
    for (const o of this.civs) if (o.alive && o !== n && o !== c && this.relOf(o.id, c.id).met) this.relOf(o.id, n.id).met = true;
    if (this.rng.chance(.5)) this.declareWar(c, n, 'para recuperar lo perdido');
    this.effect('war', seed.x, seed.y);
  }
  nuke(c, e) {
    const ts = e.cities.map(i => this.city(i)).filter(t => !t.shield); if (!ts.length) return;
    const t = this.rng.pick(ts), s = this.city(c.capital);
    this.effect('nuke', t.x, t.y, { sx: s.x, sy: s.y });
    this.addLog('calavera', `Los ${c.name} lanzan fuego atómico sobre ${t.name}.`, { x: t.x, y: t.y, c: c.id, big: 1 });
    this.scar(t.x, t.y, 2.2, 1, .8); this.killPop(t, .8, ', borrada por el átomo');
    e.stability -= 20; c.stability -= 14; this.addExhaust(e.id, c.id, 45);
    for (const o of this.alive()) if (o !== c) { const r = this.relOf(o.id, c.id); r.v -= 25; }
    if (e.alive && e.m.nuke && this.rng.chance(.6)) { const e2 = e; this.pending = (this.pending || []).concat({ t: this.tickN + 25, a: e2.id, b: c.id }); }
  }
  scar(x, y, r, kind, dens = 1) {
    const w = this.world, R = Math.ceil(r);
    for (let ay = -R; ay <= R; ay++) for (let ax = -R; ax <= R; ax++) { const X = x + ax, Y = y + ay; if (!inb(X, Y) || Math.hypot(ax, ay) > r || (dens < 1 && !this.rng.chance(dens))) continue; const i = idx(X, Y); if (w.elev[i] < 0) continue; w.scar[i] = kind; w.impr[i] = 0; if (kind === 2) w.river[i] = 0; w.biome[i] = classify(w, i); this.touch(i); }
  }
  tickRelations() {
    const a = this.alive(), rng = this.rng, T = this.tickN;
    if (this.pending) { this.pending = this.pending.filter(p => { if (T < p.t) return true; const x = this.civ(p.a), y = this.civ(p.b); if (x.alive && y.alive && this.atWar(p.a, p.b)) this.nuke(x, y); return false; }); if (!this.pending.length) this.pending = null; }
    for (let i = 0; i < a.length; i++) for (let j = i + 1; j < a.length; j++) {
      const A = a[i], Bc = a[j]; if ((i * 7 + j + T / 10) % 4 >= 1) continue;
      const r = this.relOf(A.id, Bc.id);
      let d = 1e9; for (const x of A.cities) { const cx = this.city(x); for (const y of Bc.cities) { const cy = this.city(y), q = Math.hypot(cx.x - cy.x, cx.y - cy.y); if (q < d) d = q; } }
      r.d = d;
      const reach = 13 + Math.max(A.m.sea, Bc.m.sea) * 9 + (Math.max(A.era, Bc.era) >= 5 ? 200 : 0);
      if (!r.met) { if (d < reach) { r.met = true; const share = A.traits.some(t => Bc.traits.includes(t)); r.v = rng.range(-28, 28) + (share ? 18 : 0); this.addLog('manos', `Los ${A.name} y los ${Bc.name} se encuentran por primera vez.`, { x: this.city(A.capital).x, y: this.city(A.capital).y, c: A.id }); } continue; }
      if (r.st === 'guerra') continue;
      const close = d < 15, ag = A.m.aggr + Bc.m.aggr;
      let drift = rng.range(-5.2, 5) - (d < 9 ? 2 : close ? 1.3 : -.1) - ag * 1.6 + (A.devotion > 70 && Bc.devotion > 70 ? .6 : 0);
      if (r.st === 'alianza') drift += .5;
      r.v = clamp(r.v + drift, -100, 100);
      if (r.st === 'alianza' && r.v < 8) { r.st = 'paz'; this.addLog('discordia', `Se rompe la alianza entre los ${A.name} y los ${Bc.name}.`, { c: A.id }); }
      else if (r.st === 'paz' && r.v > 64 && rng.chance(.12)) this.ally(A, Bc);
      else if (r.v < -46 && T > r.truce && d < reach * .8 + 6 && rng.chance(.09 + Math.max(0, ag) * .1)) {
        const pa = this.milPower(A) * (2 + A.cities.length), pb = this.milPower(Bc) * (2 + Bc.cities.length);
        const [x, y] = pa * (1 + A.m.aggr) > pb * (1 + Bc.m.aggr) ? [A, Bc] : [Bc, A];
        this.declareWar(x, y, rng.pick(['por la tierra fértil', 'por una vieja ofensa', 'por el control de los ríos', 'por orgullo', 'en nombre de sus muertos', 'por las rutas de comercio']));
      }
      // Atracción cultural: una ciudad fronteriza cambia de manos sin sangre.
      if (r.st !== 'guerra' && close && rng.chance(.006)) {
        const [hi, lo] = A.culture > Bc.culture ? [A, Bc] : [Bc, A];
        if (hi.culture > lo.culture * 2.4 && lo.stability < 55 && lo.cities.length > 1) {
          const t = lo.cities.map(k => this.city(k)).filter(k => k.id !== lo.capital).map(k => [k, Math.min(...hi.cities.map(h => { const q = this.city(h); return Math.hypot(q.x - k.x, q.y - k.y); }))]).sort((p, q) => p[1] - q[1])[0];
          if (t && t[1] < 11) { this.transferCity(t[0], hi, null); this.addLog('mascara', `${t[0].name} se une a los ${hi.name}, seducida por su cultura.`, { x: t[0].x, y: t[0].y, c: hi.id }); this.effect('capture', t[0].x, t[0].y, { c: hi.color }); }
        }
      }
    }
    for (const w of this.wars.slice()) {
      w.exA += .62; w.exB += .62;
      const t = T - w.start;
      if (t > 160 && (Math.max(w.exA, w.exB) > 100 || t > 1000) && rng.chance(.2)) this.makePeace(w);
    }
  }
  tickWorld() {
    let pop = 0, inc = 0;
    for (const c of this.alive()) { pop += c.pop || 0; inc += (Math.sqrt(c.cities.length) * .0125 + .009) * Math.max(c.devotion, c.fear * .8) / 50 * (1 + c.m.faith * .5); }
    this.worldPop = pop; this.faithIncome = this.alive().length ? .012 + inc : .35;
    this.faithMax = 150 + Math.min(350, this.cities.length * 5 + Object.keys(this.wonders).length * 10);
    // Tribus que surgen solas en tierras vacías durante las primeras eras.
    if (this.opts.tribes > 0 && this.era <= 3 && this.tickN > 300 && this.alive().length < 4 + this.opts.tribes && this.cities.length < 60 && this.rng.chance(.022)) {
      for (let k = 0; k < 40; k++) {
        const x = this.rng.int(4, W - 5), y = this.rng.int(6, H - 7);
        if (this.siteScore(x, y, 13) < 9) continue;
        const c = this.createCiv(x, y, { silent: true }); c.tn = Math.max(0, this.era * 6 - this.rng.int(3, 9)); this.refreshMods(c); break;
      }
    }
    for (const g of GOALS) if (!this.goalsDone.includes(g.id) && g.f(this)) { this.goalsDone.push(g.id); this.faith = Math.min(this.faithMax, this.faith + g.r); this.goalJust = (this.goalJust || []).concat(g); }
  }

  // --- Naturaleza ---
  naturalDisaster() {
    const rng = this.rng; this.nextDisaster = this.tickN + rng.int(420, 900);
    if (this.cities.length < 3) return;
    const c = rng.pick(this.cities), v = this.civ(c.civ), k = rng.next();
    if (k < .36) { if (!c.drought && !c.rain && !c.shield) { this.startDrought(c); this.addLog('solseco', `Una sequía castiga los campos de ${c.name}.`, { x: c.x, y: c.y, c: v.id }); } }
    else if (k < .7) { if (!c.plague && !c.immune && !c.shield && c.lv >= 1 && !rng.chance(v.m.health)) { c.plague = 190; this.effect('plague', c.x, c.y); this.addLog('calavera', `Una plaga aparece en ${c.name}.`, { x: c.x, y: c.y, c: v.id }); } }
    else if (k < .85) this.quake(c.x + rng.int(-4, 4), c.y + rng.int(-4, 4), .16, true);
    else { const vs = this.world.volcanoes; if (vs.length) { const p = rng.pick(vs); this.erupt(p % W, (p / W) | 0, true); } }
  }
  startDrought(c) { c.drought = 300; c.rain = 0; this.updateCap(c); this.effect('dry', c.x, c.y); }
  quake(x, y, f, nat) {
    x = clamp(x, 1, W - 2); y = clamp(y, 1, H - 2);
    this.effect('quake', x, y); let hit = [];
    for (const c of this.cities.slice()) { const d = Math.hypot(c.x - x, c.y - y); if (d < 7) { const n = c.name; this.killPop(c, f * (1 - d / 9), 'bajo los escombros'); hit.push(n); c.hp *= .5; } }
    if (hit.length || !nat) this.addLog('grieta', hit.length ? `La tierra tiembla en ${hit.slice(0, 3).join(', ')}.` : 'Un terremoto sacude tierras vacías.', { x, y });
  }
  erupt(x, y, nat) {
    const w = this.world; this.effect('volcano', x, y);
    for (let ay = -5; ay <= 5; ay++) for (let ax = -5; ax <= 5; ax++) { if (!inb(x + ax, y + ay)) continue; const d = Math.hypot(ax, ay), i = idx(x + ax, y + ay); if (d <= 5 && w.elev[i] >= 0) w.fert[i] = Math.min(4, w.fert[i] + 2); }
    this.scar(x, y, 1.6, 2, .85);
    this.lava = (this.lava || []).concat([{ x, y, t: this.tickN + 260 }]);
    let hit = [];
    for (const c of this.cities.slice()) { const d = Math.hypot(c.x - x, c.y - y); if (d < 6) { hit.push(c.name); this.killPop(c, .55 * (1 - d / 7), 'bajo la ceniza'); } }
    this.killUnits(x, y, 3);
    this.addLog('volcan', hit.length ? `Un volcán entra en erupción junto a ${hit.slice(0, 2).join(' y ')}.` : 'Un volcán despierta lejos de los pueblos.', { x, y, big: hit.length ? 1 : 0 });
  }
  coolLava() {
    if (!this.lava) return;
    this.lava = this.lava.filter(l => { if (this.tickN < l.t) return true; const w = this.world; for (let ay = -2; ay <= 2; ay++) for (let ax = -2; ax <= 2; ax++) if (inb(l.x + ax, l.y + ay)) { const i = idx(l.x + ax, l.y + ay); if (w.scar[i] === 2) { w.scar[i] = 0; w.biome[i] = classify(w, i); this.touch(i); } } return false; });
    if (!this.lava.length) this.lava = null;
  }
  killUnits(x, y, r) { let n = 0; for (const u of this.units) if (Math.hypot(u.x - x, u.y - y) < r) { u.dead = true; n++; if (u.type === 'army') for (const w of this.wars) { if (w.a === u.civ) w.exA += 14; if (w.b === u.civ) w.exB += 14; } } return n; }

  // --- Plegarias ---
  newPrayer() {
    const rng = this.rng; this.nextPrayer = this.tickN + rng.int(170, 330);
    if (this.prayers.length >= 3) return;
    const opts = [];
    for (const c of this.cities) {
      if (this.prayers.some(p => p.civ === c.civ)) continue;
      const v = this.civ(c.civ), en = this.enemiesOf(v);
      if (c.plague) opts.push([5, 'sanar', c]); if (c.drought) opts.push([5, 'lluvia', c]);
      if (c.siegeT > this.tickN - 60) opts.push([6, 'escudo', c]);
      if (c.id === v.capital) {
        if (en.length) opts.push([2.5, 'bendecir', c]);
        const best = Math.max(...this.alive().map(o => o.tn)); if (best - v.tn >= 5) opts.push([1.6, 'inspirar', c]);
        if (v.stability < 42) opts.push([1.6, 'profeta', c]);
        opts.push([.5, 'musa', c]);
      }
      if (c.pop < c.cap * .5) opts.push([.5, 'natal', c]);
    }
    if (!opts.length) return;
    const [, type, c] = rng.weighted(opts, o => o[0]), v = this.civ(c.civ), en = this.enemiesOf(v)[0];
    const TX = {
      sanar: `Nuestros hijos arden de fiebre en ${c.name}. Aparta la plaga de nosotros.`, lluvia: `La tierra de ${c.name} se agrieta. Danos agua, te lo rogamos.`,
      escudo: `El enemigo está ante los muros de ${c.name}. ¡Protégenos!`, bendecir: en ? `Marchamos contra los ${en.name}. Pon tu fuerza en nuestros brazos.` : '',
      inspirar: `Otros pueblos hacen prodigios que no entendemos. Ilumínanos.`, profeta: `Hermano pelea contra hermano. Envíanos a alguien que nos guíe.`,
      musa: `Queremos cantar tu nombre, pero nos faltan las palabras.`, natal: `Las cunas de ${c.name} están vacías. Llénalas de vida.`,
    };
    this.prayers.push({ id: this.nextId++, city: c.id, civ: v.id, type, text: TX[type], until: this.tickN + 420, from: v.ruler.title + ' ' + v.ruler.name });
    this.prayerJust = true;
  }
  tickPrayers() {
    this.coolLava();
    for (const p of this.prayers.slice()) if (this.tickN > p.until) {
      this.prayers.splice(this.prayers.indexOf(p), 1);
      const v = this.civ(p.civ); if (!v.alive) continue;
      v.devotion = Math.max(0, v.devotion - 7);
      this.addLog('eclipse', `Los ${v.name} rezaron y nadie respondió. Algunos empiezan a dudar.`, { x: this.city(p.city)?.x, y: this.city(p.city)?.y, c: v.id });
    }
  }
  godTitle() {
    const g = this.good, e = this.evil, t = g + e;
    if (t < 6) return 'Deidad sin nombre';
    const r = g / t;
    if (r > .85) return t > 60 ? 'Fuente de Toda Gracia' : 'Deidad Benévola';
    if (r > .6) return t > 60 ? 'Guardián de los Pueblos' : 'Deidad Protectora';
    if (r > .4) return 'La Balanza del Cielo';
    if (r > .15) return t > 60 ? 'Azote de los Pueblos' : 'Deidad Severa';
    return t > 60 ? 'El Terror Eterno' : 'Deidad Cruel';
  }

  // --- Guardado ---
  serialize() {
    const w = this.world, b64 = a => { const u = new Uint8Array(a.buffer, a.byteOffset, a.byteLength); let s = ''; for (let i = 0; i < u.length; i += 8192) s += String.fromCharCode.apply(null, u.subarray(i, i + 8192)); return btoa(s); };
    // Se redondea también el mundo en marcha: así, seguir jugando o recargar dan el mismo futuro.
    const q = new Int16Array(N); for (let i = 0; i < N; i++) { const e = w.elev[i]; q[i] = e < 0 ? Math.min(-1, Math.round(e * 32000)) : Math.round(e * 32000); w.elev[i] = q[i] / 32000; }
    const by = f => { const a = new Uint8Array(N); for (let i = 0; i < N; i++) { a[i] = Math.round(f[i] * 255); f[i] = a[i] / 255; } return a; };
    for (const c of this.cities) if (c.tilesDirty) this.collectTiles(c);
    const o = { v: 1, saved: Date.now(), world: { seed: w.seed, seedText: w.seedText, type: w.type, name: w.name, volcanoes: w.volcanoes, lands: w.lands, elev: b64(q), temp: b64(by(w.temp)), moist: b64(by(w.moist)), river: b64(w.river), biome: b64(w.biome), scar: b64(w.scar), fert: b64(w.fert), impr: b64(w.impr), road: b64(w.road), own: b64(w.own), landId: b64(w.landId) } };
    for (const k of ['id', 'name', 'opts', 'tickN', 'year', 'era', 'faith', 'faithMax', 'good', 'evil', 'prayers', 'wars', 'rel', 'wonders', 'nextId', 'ascended', 'goalsDone', 'count', 'worldPop', 'faithIncome', 'nextDisaster', 'nextPrayer', 'pending', 'lava']) o[k] = this[k];
    o.log = this.log.slice(-120); o.rng = this.rng.s;
    o.civs = this.civs.map(c => Object.assign({}, c, { m: undefined })); o.cities = this.cities.map(c => Object.assign({}, c, { tiles: undefined }));
    o.units = this.units;
    return JSON.stringify(o);
  }
  restore(txt) {
    const o = typeof txt === 'string' ? JSON.parse(txt) : txt, s = o.world;
    const un = b => { const t = atob(b), u = new Uint8Array(t.length); for (let i = 0; i < t.length; i++) u[i] = t.charCodeAt(i); return u; };
    const q = new Int16Array(un(s.elev).buffer), w = { seed: s.seed, seedText: s.seedText, type: s.type, name: s.name, volcanoes: s.volcanoes, lands: s.lands };
    w.elev = new Float32Array(N); for (let i = 0; i < N; i++) w.elev[i] = q[i] / 32000;
    for (const k of ['temp', 'moist']) { const a = un(s[k]), f = new Float32Array(N); for (let i = 0; i < N; i++) f[i] = a[i] / 255; w[k] = f; }
    for (const k of ['river', 'scar', 'fert', 'impr', 'road']) w[k] = un(s[k]);
    w.own = new Uint16Array(un(s.own).buffer); w.landId = new Int16Array(un(s.landId).buffer); w.biome = un(s.biome);
    this.world = w;
    for (const k in o) if (!['world', 'rng', 'v', 'saved'].includes(k)) this[k] = o[k];
    this.rng = new RNG(0); this.rng.s = o.rng;
    this.cityMap = new Map(this.cities.map(c => [c.id, c])); this.civMap = new Map(this.civs.map(c => [c.id, c]));
    for (const c of this.cities) this.collectTiles(c);
    for (const c of this.civs) this.refreshMods(c);
    this.bordersDirty = true;
    return this;
  }
  relabelLands() { findLands(this.world, this.rng); }
}
