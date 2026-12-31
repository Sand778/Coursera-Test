// Núcleo de la simulación. Sin DOM: se puede ejecutar en Node para probar y equilibrar.
import { rng } from './rng.js';
import {
  PLAYER, FREE, BANDIT, RANKS, UNITS, UKEYS, COUNTER, TACTICS, TKEYS, GOODS, GKEYS, KINDS, BIZ, BKEYS,
  CARTS, ACTS, TAXES, MOODS, WORLDS, SEASONS, SEASON_LEN,
} from './data.js';
import { makeWorld, garrisonFor, hops } from './worldgen.js';
import { EVENTS, pickEvent } from './events.js';

const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
export const units = (u) => u.m + u.l + u.a + u.c;
export const zero = () => ({ m: 0, l: 0, a: 0, c: 0 });
const addU = (a, b, k = 1) => { for (const q of UKEYS) a[q] += b[q] * k; return a; };
export const strength = (u) => {
  let a = 0, h = 0;
  for (const k of UKEYS) { a += u[k] * UNITS[k].atk; h += u[k] * UNITS[k].hp; }
  return Math.sqrt(a * h);
};
const key = (a, b) => (a < b ? a + '-' + b : b + '-' + a);

export const STEPS = [
  { t: 'Compra una granja', d: 'Toca tu aldea y abre Negocios.', go: 'home', done: (g) => g.bizCount() >= 1, gold: 12, fame: 1 },
  { t: 'Abre una ruta de comercio', d: 'En Comercio elige dos lugares: tu mula hará el resto.', go: 'comercio', done: (g) => g.s.routes.length >= 1, gold: 15, fame: 1 },
  { t: 'Recluta 3 milicianos', d: 'En Ejército. Pocos puntos, pero tuyos.', go: 'ejercito', done: (g) => units(g.troops()) >= 3, gold: 10, fame: 1 },
  { t: 'Caza a los bandidos', d: 'Toca el lugar con puntos negros y pulsa Cazar.', go: 'bandidos', done: (g) => g.s.stats.hunts >= 1, gold: 30, fame: 3 },
  { t: 'Sube a Labrador', d: 'En Tú, reclama el título cuando cumplas los requisitos.', go: 'tu', done: (g) => g.s.p.rank >= 1, gold: 25, fame: 1 },
  { t: 'Sube a Hacendado', d: 'Por el oro o por la espada: tú eliges.', go: 'tu', done: (g) => g.s.p.rank >= 2, gold: 60, fame: 2 },
  { t: 'Consigue tu primera tierra', d: 'Conquista un pueblo libre o convéncelo de unirse a ti.', go: 'tu', done: (g) => g.lands().length >= 1, gold: 120, fame: 5 },
];

export class Game {
  static create(worldId, seed) {
    const world = WORLDS.find((w) => w.id === worldId) || WORLDS[0];
    const m = makeWorld(world, seed);
    const s = {
      v: 1, world: world.id, seed, rs: seed ^ -1640531527, day: 0, dayN: 0, T: m.T, K: m.K, home: m.home,
      p: { gold: 60, renown: 0, rank: 0, sword: false, honor: 0, act: 'cosecha', actK: m.liege, liege: m.liege, tax: 1, train: 0, muster: m.home, tradeMult: 1, hiredCut: 0 },
      armies: [], routes: [], battles: [], queue: [], nextId: 1, war: {}, truce: {}, log: [], flags: {}, sched: [],
      nextEvent: 22, pend: [], step: 0, lastEv: {}, hist: [],
      stats: { won: 0, lost: 0, hunts: 0, trips: 0, traded: 0, conquered: 0, decisions: 0 }, end: null, ended: false,
    };
    const g = new Game(s, m.geo);
    g.note('Naces como un punto más en ' + g.T(m.home).name + ', tierra del rey de ' + g.K(m.liege).short + '.', 'vida');
    return g;
  }

  static load(s) {
    const world = WORLDS.find((w) => w.id === s.world);
    return new Game(s, makeWorld(world, s.seed).geo);
  }

  constructor(s, geo) {
    this.s = s; this.geo = geo; this.world = WORLDS.find((w) => w.id === s.world);
    this.r = rng(s.rs); this.fx = []; this.pathCache = new Map();
    this.homeHops = hops(geo, s.home);
  }

  serialize() { this.s.rs = this.r.state(); return JSON.stringify(this.s, (k, v) => (typeof v === 'number' && !Number.isInteger(v) ? Math.round(v * 1e4) / 1e4 : v)); }

  // ---------- Consultas ----------
  T(i) { return this.s.T[i]; }
  K(i) { return this.s.K[i]; }
  army(id) { return this.s.armies.find((a) => a.id === id); }
  lands(o = PLAYER) { return this.s.T.filter((t) => t.owner === o); }
  aliveKings() { return this.s.K.filter((k) => k && k.alive); }
  myArmies() { return this.s.armies.filter((a) => a.o === PLAYER); }
  atWar(a, b) { return !!this.s.war[key(a, b)]; }
  truceLeft(a, b) { return Math.max(0, (this.s.truce[key(a, b)] || 0) - this.s.day); }
  season() { return Math.floor(this.s.day / SEASON_LEN) % 4; }
  dateText() { return SEASONS[this.season()] + ', año ' + (1 + Math.floor(this.s.day / (SEASON_LEN * 4))); }
  rankName(r = this.s.p.rank) { const q = RANKS[r]; return r === 3 && this.s.p.sword ? q.alt : q.n; }
  ownerName(o) { return o === PLAYER ? 'Tú' : o === FREE ? 'Los libres' : o === BANDIT ? 'Los bandidos' : this.K(o).short; }
  troops() { const u = zero(); for (const a of this.myArmies()) addU(u, a.u); return u; }
  queued() { return this.s.queue.reduce((n, q) => n + q.n, 0); }
  cap() { return RANKS[this.s.p.rank].cap + Math.round(this.lands().reduce((n, t) => n + KINDS[t.kind].size * 4, 0)); }
  trainMult() { return 1 + 0.35 * (this.s.p.train / 100); }
  force() { return Math.round(strength(this.troops()) * this.trainMult()); }
  bizCount(id) { let n = 0; for (const t of this.s.T) for (const b of BKEYS) if (!id || b === id) n += t.biz[b] || 0; return n; }
  bizIn(t) { return BKEYS.reduce((n, b) => n + (t.biz[b] || 0), 0); }
  camp(t) { return this.s.armies.find((a) => a.o === BANDIT && a.t === t && a.st !== 'dead'); }
  battleAt(t) { return this.s.battles.find((b) => b.t === t); }
  hostile(t) { const o = this.T(t).owner; return o > 0 && this.atWar(PLAYER, o); }

  // Porcentaje del mundo que te obedece
  power() {
    let mine = 0, all = 0;
    for (const t of this.s.T) {
      const v = KINDS[t.kind].size; all += v;
      if (t.owner === PLAYER) mine += v;
      else if (t.owner > 0) { const k = this.K(t.owner); mine += k.puppet ? v : (v * k.inf) / 220; }
    }
    return (mine / all) * 100;
  }

  // Todo se mide "por día"
  economy() {
    const p = this.s.p, o = { biz: 0, lands: 0, tribute: 0, act: 0, upkeep: 0, tithe: 0, routes: 0 };
    for (const t of this.s.T) {
      let b = 0;
      for (const id of BKEYS) if (t.biz[id]) b += t.biz[id] * BIZ[id].y;
      if (b) {
        if (t.owner > 0 && this.atWar(PLAYER, t.owner)) b = 0;
        else if (t.sack > this.s.day) b *= 0.4;
        else if (t.owner === PLAYER) b *= 1.25;
        o.biz += b;
      }
      if (t.owner === PLAYER) o.lands += this.taxOf(t);
      else if (t.owner > 0 && this.K(t.owner).puppet) o.tribute += KINDS[t.kind].tax * 0.45;
    }
    if (p.act === 'supervisar') o.biz *= 1.2;
    if (p.act === 'cosecha') o.act = 1.1 + p.rank * 0.5;
    if (p.act === 'torneo') o.act = -(2 + p.rank * 1.5);
    if (p.act === 'cortejar') o.act = -(1.5 + p.rank * 1.2);
    const tr = this.troops();
    for (const k of UKEYS) o.upkeep += tr[k] * UNITS[k].up;
    if (this.world.winter && this.season() === 3) o.upkeep *= 2;
    if (p.liege) o.tithe = (o.biz + o.lands) * 0.1;
    o.routes = this.routeIncome();
    o.net = o.biz + o.lands + o.tribute + o.act - o.upkeep - o.tithe;
    o.total = o.net + o.routes;
    return o;
  }
  taxOf(t) {
    const p = this.s.p;
    return KINDS[t.kind].tax * TAXES[p.tax].mult * (1 - t.unrest / 140) * (p.act === 'gobernar' ? 1.2 : 1) * (t.sack > this.s.day ? 0.4 : 1);
  }
  routeIncome() {
    let n = 0;
    for (const r of this.s.routes) if (!r.blocked && r.rate) n += r.rate;
    return n;
  }
  wealth() {
    let w = this.s.p.gold;
    for (const t of this.s.T) for (const b of BKEYS) w += (t.biz[b] || 0) * BIZ[b].cost;
    for (const r of this.s.routes) w += CARTS[r.lvl].cost;
    return w;
  }

  // ---------- Rangos ----------
  bestInf(n = 1) { const a = this.aliveKings().map((k) => (k.puppet ? 100 : k.inf)).sort((x, y) => y - x); return a[n - 1] || 0; }
  puppets() { return this.aliveKings().filter((k) => k.puppet).length; }
  requirements(r) {
    const L = this.lands().length, inc = this.economy().total, tr = Math.floor(units(this.troops())), st = this.s.stats;
    const q = (t, v, max) => ({ t, v: Math.min(v, max), max, ok: v >= max });
    const tbl = {
      1: { oro: [q('Negocios', this.bizCount(), 2)], espada: [q('Soldados', tr, 5)] },
      2: { oro: [q('Negocios', this.bizCount(), 6), q('Ganancia por día', Math.floor(inc), 5)], espada: [q('Soldados', tr, 12), q('Batallas ganadas', st.won, 2)] },
      3: { oro: [q('Rutas activas', this.s.routes.length, 2), q('Ganancia por día', Math.floor(inc), 14)], espada: [q('Soldados', tr, 24), q('Batallas ganadas', st.won, 4)] },
      4: { oro: [q('Influencia en un reino', Math.floor(this.bestInf()), 30), q('Ganancia por día', Math.floor(inc), 28)], espada: [q('Tierras propias', L, 1), q('Batallas ganadas', st.won, 6)] },
      5: { oro: [q('Influencia en un reino', Math.floor(this.bestInf()), 40), q('Bancos', this.bizCount('banco'), 1)], espada: [q('Tierras propias', L, 3)] },
      6: { oro: [q('Influencia en dos reinos', Math.floor(this.bestInf(2)), 35), q('Ganancia por día', Math.floor(inc), 75)], espada: [q('Tierras propias', L, 6)] },
      7: { oro: [q('Influencia en un reino', Math.floor(this.bestInf()), 65), q('Bancos', this.bizCount('banco'), 3)], espada: [q('Tierras propias', L, 9)] },
      8: { oro: [q('Influencia en dos reinos', Math.floor(this.bestInf(2)), 60), q('Ganancia por día', Math.floor(inc), 130)], espada: [q('Tierras propias', L, 12)] },
      9: { oro: [q('Reinos títere', this.puppets(), 1)], espada: [q('Capitales en tu poder', this.lands().filter((t) => t.cap0).length, 1)] },
    };
    return tbl[r] || null;
  }
  canClaim() {
    const p = this.s.p, r = p.rank + 1, R = RANKS[r];
    if (!R) return { ok: false };
    const q = this.requirements(r), oro = q.oro.every((x) => x.ok), espada = q.espada.every((x) => x.ok);
    const fame = p.renown >= R.renown, gold = p.gold >= R.fee;
    return { ok: (oro || espada) && fame && gold, oro, espada, fame, gold, q, R, r };
  }
  claim() {
    const c = this.canClaim(), p = this.s.p;
    if (!c.ok) return this.no('Aún no cumples los requisitos.');
    p.gold -= c.R.fee; p.rank = c.r;
    if (c.r === 3) p.sword = c.espada && !c.oro;
    if (c.r === 9) {
      const L = p.liege && this.K(p.liege);
      p.liege = null; this.s.flags.crown = c.espada ? 'espada' : 'oro';
      if (L && L.alive && !L.puppet) L.rel -= 15;
    }
    this.note(c.r === 9 ? 'Te coronan. El campesino de ' + this.T(this.s.home).name + ' es Rey.' : 'Ahora eres ' + this.rankName() + '.', 'titulo');
    this.fx.push({ k: 'rank', r: c.r });
    return { ok: true };
  }

  // ---------- Utilidades ----------
  no(msg) { return { ok: false, msg }; }
  note(t, c = '') { this.s.log.unshift({ d: Math.floor(this.s.day), t, c }); if (this.s.log.length > 90) this.s.log.pop(); }
  toast(t, c = '', at) { this.fx.push({ k: 'toast', t, c, at }); this.note(t, c); }
  gold(n, at) { this.s.p.gold += n; if (at !== undefined && Math.abs(n) >= 1) this.fx.push({ k: 'float', t: at, txt: (n > 0 ? '+' : '−') + Math.round(Math.abs(n)), c: n > 0 ? 'gold' : 'bad' }); }
  fame(n, at) { this.s.p.renown = Math.max(0, this.s.p.renown + n); if (at !== undefined && n >= 1) this.fx.push({ k: 'float', t: at, txt: '+' + Math.round(n) + ' renombre', c: 'fame' }); }
  honor(n) { this.s.p.honor = clamp(this.s.p.honor + n, -100, 100); }
  rel(k, n) { const q = this.K(k); if (q) q.rel = clamp(q.rel + n, -100, 100); }
  inf(k, n) { const q = this.K(k); if (q && q.alive) q.inf = clamp(q.inf + n, 0, 100); }

  edge(a, b) { return this.geo.cells[a].adj.find((e) => e.to === b); }
  // Camino más corto; `ok(id)` decide por dónde se puede pasar
  path(a, b, ok) {
    if (a === b) return [];
    const n = this.geo.cells.length, d = new Array(n).fill(Infinity), pv = new Array(n).fill(-1), done = new Array(n).fill(false);
    d[a] = 0;
    for (;;) {
      let u = -1;
      for (let i = 0; i < n; i++) if (!done[i] && d[i] < Infinity && (u < 0 || d[i] < d[u])) u = i;
      if (u < 0) return null;
      if (u === b) break;
      done[u] = true;
      if (u !== a && ok && !ok(u)) continue;
      for (const e of this.geo.cells[u].adj) { const w = d[u] + e.len; if (w < d[e.to]) { d[e.to] = w; pv[e.to] = u; } }
    }
    const o = [];
    for (let x = b; x !== a; x = pv[x]) o.unshift(x);
    return o;
  }
  pathLen(a, path) { let l = 0, u = a; for (const v of path) { l += this.edge(u, v).len; u = v; } return l; }
  marchSpeed() { return 32 * (this.world.winter && this.season() === 3 ? 0.8 : 1); }
  marchDays(a, path) { return this.pathLen(a, path) / this.marchSpeed(); }

  // Punto del mapa en el tramo a→b (t en 0..1): curva por el centro del borde común
  along(a, b, t) {
    const p = this.geo.cells[a], q = this.geo.cells[b], e = this.edge(a, b);
    if (!e) return [p.x, p.y];
    const cx = 2 * e.mx - (p.x + q.x) / 2, cy = 2 * e.my - (p.y + q.y) / 2, u = 1 - t;
    return [u * u * p.x + 2 * u * t * cx + t * t * q.x, u * u * p.y + 2 * u * t * cy + t * t * q.y];
  }
  armyPos(a) {
    if (a.path.length && a.pos > 0) return this.along(a.t, a.path[0], a.pos / this.edge(a.t, a.path[0]).len);
    const c = this.geo.cells[a.t];
    return [c.x, c.y];
  }

  // ---------- Bucle ----------
  step(dt) {
    while (dt > 1e-6 && !this.s.pend.length) { const h = Math.min(0.2, dt); this.tick(h); dt -= h; }
  }
  tick(dt) {
    const s = this.s, p = s.p;
    s.day += dt;
    p.gold += this.ecoNet * dt || 0;
    this.activity(dt);
    this.recruiting(dt);
    for (const a of s.armies) if (a.st === 'move') this.march(a, dt);
    for (const b of s.battles) this.fight(b, dt);
    if (s.battles.some((b) => b.over)) s.battles = s.battles.filter((b) => !b.over);
    if (s.armies.some((a) => a.st === 'dead')) s.armies = s.armies.filter((a) => a.st !== 'dead');
    for (const r of s.routes) this.haul(r, dt);
    for (const k of s.K) if (k && k.alive) { k.think -= dt; if (k.think <= 0) { k.think = 5 + this.r() * 3; this.think(k); } }
    if (Math.floor(s.day) > s.dayN) { s.dayN = Math.floor(s.day); this.daily(); }
  }

  activity(dt) {
    const p = this.s.p;
    if (p.act === 'patrulla') this.fame(0.2 * dt);
    else if (p.act === 'torneo') { if (p.gold > 0) this.fame((0.45 + p.rank * 0.06) * dt); }
    else if (p.act === 'cortejar') { if (p.gold > 0 && this.K(p.actK)?.alive) { this.inf(p.actK, 0.42 * dt * (1 - this.K(p.actK).inf / 130)); this.rel(p.actK, 0.12 * dt); } }
    if (p.act === 'entrenar') p.train = Math.min(100, p.train + 0.8 * dt);
    else p.train = Math.max(0, p.train - 0.08 * dt);
  }

  daily() {
    const s = this.s, p = s.p, day = s.dayN, r = this.r;
    // Precios
    for (const t of s.T) {
      const war = t.owner >= 0 && this.inAnyWar(t.owner);
      for (const g of GKEYS) {
        let tg = t.prod.includes(g) ? 0.6 : t.want.includes(g) ? 1.6 : 1;
        if (war) tg *= GOODS[g].war;
        if (s.flags.drought > day && g === 'trigo') tg *= 1.7;
        t.px[g] += (tg - t.px[g]) * 0.05 + (r() - 0.5) * 0.02;
      }
      this.landDaily(t);
    }
    // Reinos: ingresos, deudas, influencia
    for (const k of s.K) {
      if (!k || !k.alive) continue;
      const L = this.lands(k.id);
      if (!L.length) { this.fall(k, null); continue; }
      k.gold += 2 + L.reduce((n, t) => n + KINDS[t.kind].tax * (t.sack > day ? 0.4 : 1), 0) * (k.puppet ? 0.7 : 1);
      if (k.debt > 0 && k.gold > 20) {
        const pay = Math.min(k.debt, k.debtRate || 5, k.gold - 10);
        k.gold -= pay; k.debt -= pay; p.gold += pay;
        if (k.debt < 0.5) { k.debt = 0; this.toast(k.short + ' terminó de pagar tu préstamo.', 'oro'); }
      }
      const fl = this.ecoFloor(k);
      if (k.inf < fl) k.inf = Math.min(fl, k.inf + 0.25);
      else k.inf = Math.max(fl, k.inf - (k.puppet ? 0.06 : 0.035));
      k.rel += k.rel > 0 ? -0.03 : 0.05;
      if (k.inf > 40) k.rel = Math.min(100, k.rel + 0.1);
      if (k.puppet && k.inf < 35 && r.chance(0.02)) {
        k.puppet = false; k.rel = -50; this.toast(k.short + ' cortó tus hilos y ya no te obedece.', 'mal', k.cap);
      }
      this.warWear(k);
    }
    this.ecoNet = this.economy().net;
    // Quiebra: los soldados se marchan
    if (p.gold < 0) {
      if (p.gold < -40) { let any = false; for (const a of this.myArmies()) { for (const u of UKEYS) if (a.u[u] > 0) { a.u[u] = Math.floor(a.u[u] * 0.94); any = true; } if (units(a.u) < 1 && a.st !== 'battle') a.st = 'dead'; } if (any && day % 5 === 0) this.toast('Sin paga, tus soldados desertan.', 'mal'); }
      p.gold = Math.max(p.gold, -120);
    }
    this.bandits(day);
    this.tutorial();
    for (const a of s.armies) if (a.st === 'wait' && !this.battleAt(a.t)) this.arrive(a);
    // Consecuencias pendientes de decisiones pasadas
    for (const q of s.sched.filter((q) => q.d <= day)) { s.sched.splice(s.sched.indexOf(q), 1); this.ask(q.id, q.ctx); }
    if (day >= s.nextEvent) {
      const e = pickEvent(this);
      s.nextEvent = day + (e ? r.int(24, 40) : 6);
      if (e) { s.lastEv[e.id] = day; this.ask(e.id, e.ctx); }
    }
    if (day % 5 === 0) { s.hist.push(Math.round(this.power() * 10) / 10); if (s.hist.length > 240) s.hist.shift(); }
    this.checkEnd();
  }
  get ecoNet() { return this._eco ?? (this._eco = this.economy().net); }
  set ecoNet(v) { this._eco = v; }

  landDaily(t) {
    const s = this.s, p = s.p, day = s.dayN, r = this.r;
    if (!this.battleAt(t.id)) {
      const f = t.owner === PLAYER ? 0.75 + p.rank * 0.06 : t.owner === FREE ? 1 + Math.min(0.5, day / 1800) : 1 + Math.min(0.9, day / 1300);
      const tg = garrisonFor(t.kind, f);
      if (t.unrest < 60) for (const k of UKEYS) if (t.gar[k] < tg[k]) t.gar[k] = Math.min(tg[k], t.gar[k] + Math.max(0.1, tg[k] * (t.owner === PLAYER ? 0.035 : 0.02)));
    }
    if (t.owner === PLAYER) {
      const held = this.s.armies.some((a) => a.o === PLAYER && a.t === t.id && a.st === 'idle');
      t.unrest = clamp(t.unrest - 0.25 + TAXES[p.tax].unrest - (p.act === 'gobernar' ? 0.7 : 0) - (held ? 0.4 : 0) - p.honor / 260 + (p.gold < 0 ? 0.6 : 0), 0, 100);
      if (t.unrest > 72 && r.chance(0.03)) this.revolt(t);
    } else t.unrest = Math.max(0, t.unrest - 0.3);
  }
  revolt(t) {
    if (this.battleAt(t.id)) return;
    t.owner = FREE; t.unrest = 0; t.gar = garrisonFor(t.kind, 0.8);
    for (const a of this.myArmies()) if (a.t === t.id && a.st === 'idle') this.retreat(a);
    if (this.s.p.muster === t.id) this.s.p.muster = this.s.home;
    this.fx.push({ k: 'own', t: t.id });
    this.toast(t.name + ' se rebeló y ya no es tuyo.', 'mal', t.id);
  }

  ecoFloor(k) {
    let pts = 0, w = 0;
    for (const t of this.s.T) {
      if (t.owner !== k.id) continue;
      w += KINDS[t.kind].size;
      for (const b of BKEYS) if (t.biz[b]) pts += t.biz[b] * BIZ[b].pts;
    }
    for (const r of this.s.routes) for (const e of [r.a, r.b]) if (this.T(e).owner === k.id) pts += 0.6 + r.lvl * 0.7;
    return w ? Math.min(75, (pts / (w * 1.5)) * 100) : 0;
  }

  bandits(day) {
    const s = this.s, r = this.r, rank = s.p.rank;
    const camps = s.armies.filter((a) => a.o === BANDIT);
    const spawn = (t, n) => {
      s.armies.push({ id: s.nextId++, o: BANDIT, t, path: [], pos: 0, u: { m: Math.ceil(n * 0.75), l: Math.floor(n * 0.1), a: Math.floor(n * 0.15), c: 0 }, tac: 'flanco', st: 'idle' });
      this.toast('Bandidos en ' + this.T(t).name + '.', 'aviso', t);
    };
    if (day === 10) {
      const nb = this.geo.cells[s.home].adj.map((e) => e.to).filter((i) => !this.camp(i));
      if (nb.length) spawn(r.pick(nb), 2);
    } else if (day > 30 && camps.length < 2 + Math.min(3, rank / 2) && r.chance(s.p.act === 'patrulla' ? 0.025 : 0.05)) {
      const pool = s.T.filter((t) => this.homeHops[t.id] >= 1 && this.homeHops[t.id] <= 2 + rank / 2 && !this.camp(t.id) && !this.battleAt(t.id));
      if (pool.length) spawn(r.pick(pool).id, 2 + r.int(0, 2) + Math.round(rank * rank * 0.9 + rank * 2));
    }
    for (const c of camps) if (r.chance(0.006)) { c.st = c.st === 'idle' ? 'dead' : c.st; }
  }

  tutorial() {
    const s = this.s, q = STEPS[s.step];
    if (!q || !q.done(this)) return;
    s.step++; this.gold(q.gold); this.fame(q.fame);
    this.fx.push({ k: 'goal', t: q.t, gold: q.gold, fame: q.fame });
  }

  checkEnd() {
    const s = this.s;
    if (s.ended || s.p.rank < 9) return;
    const L = this.lands().length, ks = this.aliveKings();
    if (ks.every((k) => k.puppet) && ks.length) s.end = 'oro';
    else if (L >= Math.ceil(s.T.length * 0.6) || !ks.length) s.end = 'espada';
    if (s.end) { s.ended = true; this.note(s.end === 'oro' ? 'Todas las coronas cuelgan de tus hilos.' : 'El mundo entero lleva tu color.', 'titulo'); this.fx.push({ k: 'end', w: s.end }); }
  }

  ask(id, ctx = {}) { const e = EVENTS[id]; if (e && (!e.valid || e.valid(this, ctx))) this.s.pend.push({ id, ctx }); }
  // Decisión en pantalla, lista para mostrar
  question() {
    while (this.s.pend.length) {
      const q = this.s.pend[0], e = EVENTS[q.id];
      if (e.valid && !e.valid(this, q.ctx)) { this.s.pend.shift(); continue; }
      return {
        id: q.id, icon: e.icon, title: e.dyn ? e.dyn(this, q.ctx) : e.title, text: e.text(this, q.ctx),
        opts: e.opts(this, q.ctx).map((o) => ({ t: o.t, h: o.h || '', cost: o.cost || 0, ok: !o.cost || this.s.p.gold >= o.cost })),
      };
    }
    return null;
  }
  // Resuelve la decisión en pantalla y devuelve el texto de lo que pasó
  choose(i) {
    const q = this.s.pend[0]; if (!q) return '';
    const e = EVENTS[q.id], o = e.opts(this, q.ctx)[i];
    if (!o || (o.cost && this.s.p.gold < o.cost)) return '';
    this.s.stats.decisions++;
    if (o.cost) this.gold(-o.cost);
    const out = o.do() || '';
    this.s.pend.shift(); this.ecoNet = this.economy().net;
    if (out && !e.silent) this.note(out, 'vida');
    return out;
  }

  // ---------- Tu punto ----------
  setAct(id, k) {
    if (this.s.p.rank < ACTS[id].rank) return this.no('Necesitas ser ' + RANKS[ACTS[id].rank].n + '.');
    this.s.p.act = id; if (k) this.s.p.actK = k; this.ecoNet = this.economy().net;
    return { ok: true };
  }
  setTax(i) { this.s.p.tax = i; this.ecoNet = this.economy().net; return { ok: true }; }
  sponsorCost() { return Math.round((40 + this.s.p.rank * 45) * (1 + (this.s.flags.sponsor || 0) * 0.18)); }
  sponsor() {
    const c = this.sponsorCost(); if (this.s.p.gold < c) return this.no('Te faltan ' + Math.ceil(c - this.s.p.gold) + ' de oro.');
    this.gold(-c, this.s.home); this.s.flags.sponsor = (this.s.flags.sponsor || 0) + 1;
    const n = 3 + this.s.p.rank * 2.5; this.fame(n, this.s.home); this.honor(3);
    return { ok: true };
  }

  // ---------- Negocios ----------
  bizCost(id) { return Math.round(BIZ[id].cost * Math.pow(1.13, this.bizCount(id))); }
  canBiz(t, id) {
    const p = this.s.p, b = BIZ[id], ks = KINDS[t.kind], reach = [1, 2, 3][p.rank] ?? 99;
    if (p.rank < b.rank) return this.no('Desde ' + (b.rank === 3 ? this.rankNameFor(3) : RANKS[b.rank].n));
    if (b.min && ks.size < b.min) return this.no('Solo en villas y ciudades');
    if (this.hostile(t.id)) return this.no('En guerra contigo');
    if (this.homeHops[t.id] > reach) return this.no('Muy lejos para tu rango');
    if (this.bizIn(t) >= ks.slots) return this.no('No queda sitio');
    const c = this.bizCost(id);
    if (p.gold < c) return this.no('Te faltan ' + Math.ceil(c - p.gold));
    return { ok: true };
  }
  rankNameFor(r) { return RANKS[r].n; }
  buyBiz(ti, id) {
    const t = this.T(ti), c = this.canBiz(t, id); if (!c.ok) return c;
    this.gold(-this.bizCost(id), ti); t.biz[id] = (t.biz[id] || 0) + 1; this.fame(0.6 + BIZ[id].rank * 0.7);
    this.ecoNet = this.economy().net; this.fx.push({ k: 'snd', s: 'coin' });
    return { ok: true };
  }

  // ---------- Rutas ----------
  tradeMult(a, b) {
    let m = this.world.trade * this.s.p.tradeMult;
    if (this.s.p.act === 'regatear') m *= 1.2;
    if (this.T(a).biz.almacen || this.T(b).biz.almacen) m *= 1.25;
    return m;
  }
  impact(t, q) { return (q * 0.012) / KINDS[t.kind].size; }
  bestGood(a, b, q) {
    const A = this.T(a), B = this.T(b); let best = null;
    const tf = B.owner > 0 && !this.K(B.owner).puppet ? this.K(B.owner).tariff : 0;
    for (const g of GKEYS) {
      const buy = A.px[g] + this.impact(A, q) / 2, sell = Math.max(0.2, B.px[g] - this.impact(B, q) / 2);
      const pr = q * GOODS[g].base * (sell * (1 - tf) - buy) * this.tradeMult(a, b);
      if (pr > 0 && (!best || pr > best.pr)) best = { g, pr, buy, sell };
    }
    return best;
  }
  tradePath(a, b) { return this.path(a, b, (i) => !this.hostile(i)); }
  estimate(a, b, lvl = 0) {
    if (a === b || this.hostile(a) || this.hostile(b)) return null;
    const path = this.tradePath(a, b); if (!path) return null;
    const q = CARTS[lvl].cap, go = this.bestGood(a, b, q), back = this.bestGood(b, a, q);
    const days = (this.pathLen(a, path) * 2) / CARTS[lvl].speed + 2;
    return { path, go, back, days, rate: ((go ? go.pr : 0) + (back ? back.pr : 0)) / days };
  }
  routeCost() { return Math.round(CARTS[0].cost * Math.pow(1.45, this.s.routes.length)); }
  routeCap() { return RANKS[this.s.p.rank].routes; }
  openRoute(a, b) {
    const p = this.s.p, c = this.routeCost();
    if (this.s.routes.length >= this.routeCap()) return this.no('Tu rango permite ' + this.routeCap() + (this.routeCap() === 1 ? ' ruta.' : ' rutas.'));
    if (this.s.routes.some((r) => (r.a === a && r.b === b) || (r.a === b && r.b === a))) return this.no('Ya tienes esa ruta.');
    if (p.gold < c) return this.no('Te faltan ' + Math.ceil(c - p.gold) + ' de oro.');
    const e = this.estimate(a, b); if (!e) return this.no('No hay camino seguro entre esos lugares.');
    this.gold(-c, a);
    const r = { id: this.s.nextId++, a, b, lvl: 0, at: a, to: b, path: e.path, pos: 0, good: null, qty: 0, buy: 0, rate: e.rate, last: 0, total: 0, trips: 0, guard: false, blocked: false };
    this.s.routes.push(r); this.load(r); this.fx.push({ k: 'snd', s: 'coin' });
    return { ok: true, r };
  }
  upgradeCost(r) { return r.lvl < 3 ? CARTS[r.lvl + 1].cost : null; }
  upgradeRoute(id) {
    const r = this.s.routes.find((x) => x.id === id), c = r && this.upgradeCost(r);
    if (!c) return this.no('Ya es un convoy.');
    if (r.lvl + 1 > this.s.p.rank) return this.no('Necesitas subir de rango.');
    if (this.s.p.gold < c) return this.no('Te faltan ' + Math.ceil(c - this.s.p.gold) + ' de oro.');
    this.gold(-c, r.at); r.lvl++; const e = this.estimate(r.a, r.b, r.lvl); if (e) r.rate = e.rate; this.fx.push({ k: 'snd', s: 'coin' });
    return { ok: true };
  }
  closeRoute(id) { this.s.routes = this.s.routes.filter((r) => r.id !== id); return { ok: true }; }
  toggleGuard(id) { const r = this.s.routes.find((x) => x.id === id); if (r) r.guard = !r.guard; return { ok: true }; }
  load(r) {
    const b = this.bestGood(r.at, r.to, CARTS[r.lvl].cap), A = this.T(r.at);
    r.good = b ? b.g : null; r.qty = b ? CARTS[r.lvl].cap : 0; r.buy = b ? b.buy : 0;
    if (b) A.px[b.g] += this.impact(A, r.qty);
  }
  haul(r, dt) {
    if (r.blocked) {
      if (this.r() < dt * 0.2) { const p = this.tradePath(r.at, r.to); if (p && !this.hostile(r.to) && !this.hostile(r.at)) { r.blocked = false; r.path = p; r.pos = 0; } }
      return;
    }
    const nx = r.path[0]; if (nx === undefined) { r.blocked = true; return; }
    const e = this.edge(r.at0 ?? r.at, nx);
    if (!e) { r.at0 = undefined; r.path = this.tradePath(r.at, r.to) || []; r.pos = 0; return; }
    r.pos += CARTS[r.lvl].speed * dt;
    // Asaltos
    if (r.qty) {
      const w = this.camp(nx) ? 0.13 : this.T(nx).owner === FREE ? 0.004 : 0.0015;
      const pr = w * (r.guard ? 0.12 : 1) * (this.s.p.act === 'patrulla' ? 0.5 : 1);
      if (this.r() < pr * dt) {
        const loss = r.qty * GOODS[r.good].base * r.buy;
        this.gold(-loss, nx); r.qty = 0; r.last = -loss; r.total -= loss;
        this.toast('Asaltaron tu ' + CARTS[r.lvl].n.toLowerCase() + ' cerca de ' + this.T(nx).name + '. Pierdes ' + Math.round(loss) + ' de oro.', 'mal', nx);
      }
    }
    if (r.pos < e.len) return;
    r.pos = 0; r.at0 = nx; r.path.shift();
    if (r.path.length) { if (this.hostile(r.path[0])) { r.at0 = undefined; r.blocked = true; r.pos = 0; } return; }
    this.deliver(r);
  }
  deliver(r) {
    const B = this.T(r.to), g = r.good, s = this.s;
    if (r.qty && g) {
      const sell = Math.max(0.2, B.px[g] - this.impact(B, r.qty) / 2), k = B.owner > 0 ? this.K(B.owner) : null, tf = k && !k.puppet ? k.tariff : 0;
      let pr = r.qty * GOODS[g].base * (sell * (1 - tf) - r.buy);
      if (pr > 0) pr *= this.tradeMult(r.at, r.to) * (r.guard ? 0.88 : 1);
      B.px[g] = Math.max(0.3, B.px[g] - this.impact(B, r.qty));
      this.gold(pr, r.to); r.last = pr; r.total += pr; s.stats.traded += Math.max(0, pr); s.stats.trips++;
      if (pr > 0) this.fame(Math.min(2.5, 0.12 + pr / 110));
      if (k) { k.gold += r.qty * GOODS[g].base * sell * tf; k.rel = Math.min(100, k.rel + 0.15); }
      this.fx.push({ k: 'snd', s: 'coin', q: 0.4 });
    }
    r.trips++; [r.at, r.to] = [r.to, r.at]; r.at0 = undefined;
    const e = this.estimate(r.a, r.b, r.lvl);
    if (!e) { r.blocked = true; r.path = []; r.rate = 0; this.toast('La guerra corta tu ruta ' + this.T(r.a).name + ' – ' + this.T(r.b).name + '.', 'aviso', r.at); return; }
    r.rate = e.rate; r.path = this.tradePath(r.at, r.to); this.load(r);
  }
  routePos(r) {
    const u = r.at0 ?? r.at, nx = r.path[0];
    if (nx === undefined || !this.edge(u, nx)) { const c = this.geo.cells[u]; return [c.x, c.y]; }
    return this.along(u, nx, Math.min(1, r.pos / this.edge(u, nx).len));
  }

  // ---------- Tropas ----------
  unitCost(k) { return Math.max(1, Math.round(UNITS[k].cost * (1 - Math.min(0.36, this.bizCount('herreria') * 0.06) - this.s.p.hiredCut) * (this.hostile(this.s.p.muster) ? 1.5 : 1))); }
  recruit(k, n) {
    const p = this.s.p, room = this.cap() - Math.ceil(units(this.troops())) - this.queued();
    if (p.rank < UNITS[k].rank) return this.no('Necesitas ser ' + RANKS[UNITS[k].rank].n + '.');
    if (room <= 0) return this.no('No puedes mandar a más soldados. Sube de rango o toma tierras.');
    n = Math.min(n, room, Math.floor(p.gold / this.unitCost(k)));
    if (n <= 0) return this.no('No te alcanza el oro.');
    p.gold -= n * this.unitCost(k);
    const q = this.s.queue.find((x) => x.k === k); if (q) q.n += n; else this.s.queue.push({ k, n, left: UNITS[k].time });
    this.fx.push({ k: 'snd', s: 'drum' });
    return { ok: true, n };
  }
  recruiting(dt) {
    const q = this.s.queue[0]; if (!q) return;
    q.left -= dt * (1 + this.s.p.rank * 0.3);
    while (q.left <= 0 && q.n > 0) { q.n--; q.left += UNITS[q.k].time; this.musterArmy().u[q.k]++; }
    if (q.n <= 0) this.s.queue.shift();
  }
  musterArmy() {
    const t = this.s.p.muster, a = this.myArmies().find((x) => x.t === t && x.st === 'idle');
    return a || this.spawn(PLAYER, t, zero());
  }
  spawn(o, t, u) {
    const a = { id: this.s.nextId++, o, t, path: [], pos: 0, u: { ...u }, tac: this.r.pick(TKEYS), st: 'idle', intent: 'move' };
    this.s.armies.push(a); return a;
  }
  setMuster(t) { if (t !== this.s.home && this.T(t).owner !== PLAYER) return this.no('Solo en tu aldea natal o en tierras tuyas.'); this.s.p.muster = t; return { ok: true }; }
  split(id) {
    const a = this.army(id); if (!a || a.st !== 'idle' || units(a.u) < 2) return this.no('No se puede dividir ahora.');
    const u = zero(); for (const k of UKEYS) { u[k] = Math.floor(a.u[k] / 2); a.u[k] -= u[k]; }
    if (units(u) < 1) { const k = UKEYS.find((q) => a.u[q] >= 1); u[k]++; a.u[k]--; }
    return { ok: true, a: this.spawn(PLAYER, a.t, u) };
  }
  merge(id) {
    const a = this.army(id); if (!a || a.st !== 'idle') return this.no('Ahora no.');
    for (const b of this.myArmies()) if (b !== a && b.t === a.t && b.st === 'idle') { addU(a.u, b.u); b.st = 'dead'; }
    this.s.armies = this.s.armies.filter((x) => x.st !== 'dead');
    return { ok: true };
  }
  disband(id) { const a = this.army(id); if (!a || a.st !== 'idle') return this.no('Ahora no.'); a.st = 'dead'; this.s.armies = this.s.armies.filter((x) => x !== a); return { ok: true }; }

  // Destino e intención: move | attack | hunt
  order(id, dest, intent = 'move') {
    const a = this.army(id); if (!a) return this.no('Ese ejército ya no existe.');
    if (a.st === 'battle') return this.no('Está luchando. Ordena la retirada primero.');
    if (units(a.u) < 1) return this.no('Ese ejército está vacío.');
    const T = this.T(dest);
    if (intent === 'attack' && a.o === PLAYER && T.owner > 0 && !this.atWar(PLAYER, T.owner)) return this.no('Primero debes declarar la guerra a ' + this.K(T.owner).short + '.');
    if (intent === 'move' && this.atWar(a.o, T.owner)) intent = 'attack';
    a.intent = intent;
    if (dest === a.t && !a.pos) { a.path = []; this.arrive(a); return { ok: true, days: 0 }; }
    // Si ya va por un tramo, termina ese tramo o vuelve
    let from = a.t, pre = [];
    if (a.pos > 0 && a.path.length) {
      const nx = a.path[0], L = this.edge(a.t, nx).len;
      if (dest === a.t) { a.t = nx; a.path = [dest]; a.pos = L - a.pos; a.st = 'move'; return { ok: true, days: (L - a.pos) / this.marchSpeed() }; }
      from = nx; pre = [nx];
    }
    const ok = (i) => { const o = this.T(i).owner; return o === a.o || o < 0 || !this.atWar(a.o, o); };
    const path = from === dest ? [] : this.path(from, dest, ok) || this.path(from, dest);
    if (!path) return this.no('No hay camino.');
    a.path = [...pre, ...path]; a.st = 'move';
    return { ok: true, days: (this.pathLen(a.t, a.path) - a.pos) / this.marchSpeed() };
  }
  march(a, dt) {
    if (!a.path.length) { a.st = 'idle'; return; }
    a.pos += this.marchSpeed() * dt * (this.edge(a.t, a.path[0]).sea ? 1.15 : 1);
    if (a.pos < this.edge(a.t, a.path[0]).len) return;
    a.t = a.path.shift(); a.pos = 0;
    const o = this.T(a.t).owner;
    if (!a.path.length || (o >= 0 && o !== a.o && this.atWar(a.o, o)) || (this.battleAt(a.t) && this.battleAt(a.t).D === a.o)) this.arrive(a);
  }
  arrive(a) {
    const T = this.T(a.t), b = this.battleAt(a.t);
    a.pos = 0;
    if (b) {
      if (b.A === a.o) { b.a.push(a.id); a.st = 'battle'; b.a0 += units(a.u); a.path = []; return; }
      if (b.D === a.o) { b.d.push(a.id); a.st = 'battle'; b.d0 += units(a.u); a.path = []; return; }
      if (a.intent === 'attack' || this.atWar(a.o, T.owner)) { a.st = 'wait'; return; }
      a.st = a.path.length ? 'move' : 'idle'; return;
    }
    if (a.intent === 'hunt') {
      const c = this.camp(a.t); a.intent = 'move';
      if (c) { this.startBattle('hunt', a, BANDIT, [c]); return; }
      if (a.o === PLAYER) this.toast('Los bandidos ya se habían ido de ' + T.name + '.', '', a.t);
    }
    const foe = T.owner !== a.o && ((T.owner >= 0 && this.atWar(a.o, T.owner)) || (T.owner === FREE && a.intent === 'attack'));
    if (foe) { a.path = []; this.startBattle('siege', a, T.owner, this.s.armies.filter((x) => x.o === T.owner && x.t === a.t && (x.st === 'idle' || (x.st === 'move' && !x.pos)))); return; }
    if (a.path.length) { a.st = 'move'; return; }
    a.st = 'idle'; a.intent = 'move';
    if (a.o === PLAYER) {
      const o = this.myArmies().find((x) => x !== a && x.t === a.t && x.st === 'idle');
      if (o) { addU(o.u, a.u); a.st = 'dead'; this.fx.push({ k: 'merged', from: a.id, to: o.id }); }
    }
  }
  retreat(a) {
    let best = null;
    const ok = (i) => { const o = this.T(i).owner; return o < 0 || o === a.o || !this.atWar(a.o, o); };
    const goals = a.o === PLAYER ? [...this.lands().map((t) => t.id), this.s.home] : this.lands(a.o).map((t) => t.id);
    for (const t of goals) { if (t === a.t || this.battleAt(t)) continue; const p = this.path(a.t, t, ok); if (p && (!best || p.length < best.length)) best = p; }
    if (!best) { const n = this.geo.cells[a.t].adj.map((e) => e.to).filter(ok); if (n.length) best = [this.r.pick(n)]; }
    if (!best) { a.st = a.o === PLAYER ? 'idle' : 'dead'; return; }
    a.path = best; a.pos = 0; a.st = 'move'; a.intent = 'move';
  }

  // ---------- Combate ----------
  startBattle(kind, a, D, defs) {
    const T = this.T(a.t), b = { id: this.s.nextId++, t: a.t, kind, A: a.o, D, a: [a.id], d: defs.map((x) => x.id), tA: a.tac, tD: this.r.pick(TKEYS), a0: units(a.u), d0: 0, next: 6 + this.r() * 3, cd: 0, dur: 0, wallN: kind === 'siege' ? T.wall : 0 };
    a.st = 'battle'; for (const x of defs) { x.st = 'battle'; x.path = []; }
    b.d0 = units(this.side(b, 'd')); this.s.battles.push(b);
    if (b.A === PLAYER || b.D === PLAYER) {
      this.fx.push({ k: 'battle', t: b.t, id: b.id, def: b.D === PLAYER });
      if (b.D === PLAYER) this.toast(this.ownerName(b.A) + ' ataca ' + T.name + '.', 'mal', b.t);
    }
  }
  side(b, w) {
    const u = zero();
    for (const id of b[w]) { const a = this.army(id); if (a) addU(u, a.u); }
    if (w === 'd' && b.kind === 'siege') addU(u, this.T(b.t).gar);
    return u;
  }
  static dmg(u, v, tac, train, wall, attacker) {
    const n = units(v) || 1; let p = 0;
    for (const k of UKEYS) {
      let e = u[k] * UNITS[k].atk;
      if (COUNTER[k]) e *= 1 + 0.6 * (v[COUNTER[k]] / n);
      if (k === 'c' && attacker) e *= 1 - 0.16 * wall;
      p += e;
    }
    return (p * tac * train * (attacker ? 1 / (1 + 0.24 * wall) : 1 + 0.07 * wall));
  }
  trainOf(o) { return o === PLAYER ? this.trainMult() : o > 0 ? 1 + Math.min(0.28, this.s.day / 3200) + (this.K(o).mood === 'belicoso' ? 0.06 : 0) : 1; }
  static edgeOf(x, y) { return TACTICS[x].beats === y ? 1.35 : TACTICS[y].beats === x ? 0.78 : 1; }
  hurt(b, w, dmg) {
    const u = this.side(b, w); let hp = 0;
    for (const k of UKEYS) hp += u[k] * UNITS[k].hp;
    if (hp <= 0) return;
    const f = Math.min(1, dmg / hp), cut = (q) => { for (const k of UKEYS) q[k] *= 1 - f; };
    for (const id of b[w]) { const a = this.army(id); if (a) cut(a.u); }
    if (w === 'd' && b.kind === 'siege') cut(this.T(b.t).gar);
  }
  fight(b, dt) {
    const ua = this.side(b, 'a'), ud = this.side(b, 'd'), na = units(ua), nd = units(ud);
    b.dur += dt; b.cd = Math.max(0, b.cd - dt); b.next -= dt;
    if (b.next <= 0) {
      b.next = 6 + this.r() * 4;
      const pick = (foe) => (this.r() < 0.4 ? TKEYS.find((k) => TACTICS[k].beats === foe) : this.r.pick(TKEYS));
      if (b.D !== PLAYER) b.tD = pick(b.tA);
      if (b.A !== PLAYER) b.tA = pick(b.tD);
    }
    // Los combates del jugador van más lentos: hay que tener tiempo de leerlos y cambiar de táctica
    const pace = b.A === PLAYER || b.D === PLAYER ? 0.05 : 0.15;
    const da = Game.dmg(ua, ud, Game.edgeOf(b.tA, b.tD), this.trainOf(b.A), b.wallN, true) * pace * dt;
    const dd = Game.dmg(ud, ua, Game.edgeOf(b.tD, b.tA), this.trainOf(b.D), b.wallN, false) * pace * dt;
    this.hurt(b, 'd', da); this.hurt(b, 'a', dd);
    if (nd < Math.max(0.6, b.d0 * 0.1)) this.endBattle(b, true);
    else if (na < Math.max(0.6, b.a0 * 0.1)) this.endBattle(b, false);
    else if (b.A > 0 && na < b.a0 * 0.5 && dd / Math.max(0.01, na) > (da / Math.max(0.01, nd)) * 1.5) this.endBattle(b, false);
  }
  roundArmy(a) { for (const k of UKEYS) a.u[k] = Math.round(a.u[k]); if (units(a.u) < 1) a.st = 'dead'; }
  endBattle(b, attWins) {
    const T = this.T(b.t), s = this.s, me = b.A === PLAYER ? 'a' : b.D === PLAYER ? 'd' : null;
    b.over = true;
    const killed = attWins ? b.d0 : Math.max(0, b.a0 - units(this.side(b, 'a')));
    const A = b.a.map((i) => this.army(i)).filter(Boolean), D = b.d.map((i) => this.army(i)).filter(Boolean);
    for (const a of [...A, ...D]) { a.st = 'idle'; a.path = []; this.roundArmy(a); }
    for (const k of UKEYS) T.gar[k] = b.kind === 'siege' ? Math.round(T.gar[k]) : T.gar[k];
    const won = me && (me === 'a') === attWins;
    if (me) { if (won) { s.stats.won++; this.fame(1 + Math.sqrt(killed) * 0.8, b.t); } else { s.stats.lost++; this.s.p.renown = Math.max(0, this.s.p.renown - 1); } this.fx.push({ k: 'done', t: b.t, won }); }
    for (const o of [b.A, b.D]) if (o > 0) this.K(o).exhaust += (o === b.A) === attWins ? 3 : 9;
    if (attWins) {
      for (const d of D) if (d.st !== 'dead') { if (b.kind === 'hunt') d.st = 'dead'; else this.retreat(d); }
      if (b.kind === 'hunt') {
        for (const d of b.d) { const x = this.army(d); if (x) x.st = 'dead'; }
        if (b.A === PLAYER) { const g = Math.round(b.d0 * (4 + this.r() * 3) + 6); this.gold(g, b.t); s.stats.hunts++; this.honor(1); const o = T.owner; if (o > 0) this.rel(o, 4); this.toast('Venciste a los bandidos de ' + T.name + ' y recuperas ' + g + ' de oro.', 'bien', b.t); }
      } else this.capture(T, b.A);
    } else {
      if (b.A > 0) for (const a of A) if (a.st !== 'dead') this.retreat(a);
      if (b.A === PLAYER) { for (const a of A) if (a.st !== 'dead') this.retreat(a); this.toast('Perdiste la batalla de ' + T.name + '.', 'mal', b.t); }
      if (b.D === PLAYER) this.toast('Defendiste ' + T.name + '.', 'bien', b.t);
    }
  }
  setTactic(bid, tac) {
    const b = this.s.battles.find((x) => x.id === bid); if (!b) return this.no('La batalla terminó.');
    const w = b.A === PLAYER ? 'tA' : 'tD';
    if (b[w] === tac) return { ok: true };
    if (b.cd > 0) return this.no('Tus tropas aún se están reordenando.');
    b[w] = tac; b.cd = 2; for (const id of b.A === PLAYER ? b.a : b.d) { const a = this.army(id); if (a) a.tac = tac; }
    this.fx.push({ k: 'snd', s: 'drum' });
    return { ok: true };
  }
  withdraw(bid) {
    const b = this.s.battles.find((x) => x.id === bid); if (!b) return this.no('La batalla terminó.');
    const mine = (b.A === PLAYER ? b.a : b.d).map((i) => this.army(i)).filter(Boolean);
    for (const a of mine) { for (const k of UKEYS) a.u[k] = Math.round(a.u[k] * 0.92); a.st = 'idle'; if (units(a.u) < 1) a.st = 'dead'; else this.retreat(a); }
    if (b.A === PLAYER) { b.over = true; for (const i of b.d) { const x = this.army(i); if (x) x.st = 'idle'; } this.s.stats.lost++; }
    else b.d = [];
    this.note('Ordenas la retirada en ' + this.T(b.t).name + '.', '');
    return { ok: true };
  }
  // Simula el choque con tácticas neutras: gana o no, y qué queda en pie
  forecast(u, ti, hunt, train = this.trainMult(), o = PLAYER) {
    const T = this.T(ti), a = { ...u }; let d = zero();
    if (hunt) { const c = this.camp(ti); if (c) d = { ...c.u }; }
    else { addU(d, T.gar); for (const x of this.s.armies) if (x.o === T.owner && x.t === ti && x.o !== FREE && x.st === 'idle' && x.o !== o) addU(d, x.u); }
    const w = hunt ? 0 : T.wall, a0 = units(a), d0 = units(d), td = hunt ? 1 : this.trainOf(T.owner);
    const hit = (v, x) => { let hp = 0; for (const k of UKEYS) hp += v[k] * UNITS[k].hp; const f = hp > 0 ? Math.min(1, x / hp) : 1; for (const k of UKEYS) v[k] *= 1 - f; };
    for (let i = 0; i < 400 && units(a) > a0 * 0.1 && units(d) > Math.max(0.6, d0 * 0.1); i++) {
      const x = Game.dmg(a, d, 1, train, w, true) * 0.06, y = Game.dmg(d, a, 1, td, w, false) * 0.06;
      hit(d, x); hit(a, y);
    }
    const win = units(d) <= Math.max(0.6, d0 * 0.1), left = win ? units(a) / Math.max(1, a0) : -units(d) / Math.max(1, d0);
    const label = left > 0.72 ? 'Victoria fácil' : left > 0.42 ? 'Ventaja tuya' : left > 0 ? 'Muy pareja' : left > -0.35 ? 'Desventaja' : 'Derrota segura';
    return { win, left, label, foes: Math.ceil(d0), loss: win ? Math.round(a0 - units(a)) : Math.round(a0) };
  }

  capture(T, o) {
    const old = T.owner, s = this.s;
    if (T.kind === 'capital') T.cap0 = true;
    T.owner = o; T.gar = garrisonFor(T.kind, 0.3); T.gar.m += 2; T.unrest = 35; T.sack = s.day + 12;
    this.fx.push({ k: 'own', t: T.id });
    if (o === PLAYER) {
      s.stats.conquered++; this.fame(KINDS[T.kind].fame, T.id);
      if (old > 0) { this.rel(old, -22); for (const k of this.aliveKings()) if (k.id !== old && !k.puppet) this.rel(k.id, this.lands().length > 6 ? -5 : -1); }
      this.note('Conquistas ' + T.name + '.', 'bien');
      this.ask('conquista', { t: T.id });
    } else if (old === PLAYER) { this.toast(this.ownerName(o) + ' tomó ' + T.name + '.', 'mal', T.id); if (s.p.muster === T.id) s.p.muster = s.home; }
    else if (T.kind === 'capital' || this.lands(old).length < 1) this.note(this.ownerName(o) + ' tomó ' + T.name + '.', 'mundo');
    if (old > 0) {
      const K = this.K(old), L = this.lands(old);
      if (!L.length) this.fall(K, o);
      else if (K.cap === T.id) { K.cap = L.sort((a, b) => KINDS[b.kind].size - KINDS[a.kind].size)[0].id; K.exhaust += 25; K.gold *= 0.4; if (o === PLAYER) this.gold(150 + K.gold * 0.5, T.id); }
    }
    this.ecoNet = this.economy().net;
  }
  fall(k, by) {
    if (!k.alive) return;
    k.alive = false; k.puppet = false;
    for (const a of this.s.armies) if (a.o === k.id) a.st = a.st === 'battle' ? a.st : 'dead';
    for (const q of Object.keys(this.s.war)) if (q.split('-').map(Number).includes(k.id)) delete this.s.war[q];
    if (this.s.p.liege === k.id) { this.s.p.liege = null; this.toast(k.short + ' ha caído. Ya no le debes diezmo a nadie.', 'aviso'); }
    else this.toast(k.short + ' ha dejado de existir.', by === PLAYER ? 'bien' : 'mundo');
    if (by === PLAYER) this.fame(50);
  }

  // ---------- Diplomacia ----------
  inAnyWar(o) { return this.s.K.some((k) => k && k.alive && this.atWar(o, k.id)) || (o !== PLAYER && this.atWar(o, PLAYER)); }
  startWar(a, b, quiet) {
    if (a === b || this.atWar(a, b)) return;
    this.s.war[key(a, b)] = this.s.day; delete this.s.truce[key(a, b)];
    if (!quiet) this.toast(a === PLAYER ? 'Declaras la guerra a ' + this.K(b).short + '.' : b === PLAYER ? this.K(a).short + ' te declara la guerra.' : this.K(a).short + ' va a la guerra contra ' + this.K(b).short + '.', a && b ? 'mundo' : 'mal');
    this.fx.push({ k: 'war', a, b });
  }
  endWar(a, b, days = 120) {
    delete this.s.war[key(a, b)]; this.s.truce[key(a, b)] = this.s.day + days;
    for (const o of [a, b]) if (o > 0) this.K(o).exhaust *= 0.3;
    for (const x of this.s.battles.slice()) if ((x.A === a && x.D === b) || (x.A === b && x.D === a)) { x.over = true; for (const i of [...x.a, ...x.d]) { const y = this.army(i); if (y) { y.st = 'idle'; this.roundArmy(y); if (x.a.includes(i) && y.st !== 'dead') this.retreat(y); } } }
    this.toast('Paz entre ' + (a === PLAYER ? 'tú' : this.K(a).short) + ' y ' + (b === PLAYER ? 'tú' : this.K(b).short) + '.', 'mundo');
  }
  declareWar(k) {
    const K = this.K(k), p = this.s.p; if (!K || !K.alive || this.atWar(PLAYER, k)) return this.no('No puedes.');
    if (K.puppet) return this.no('Es tu títere.');
    if (this.truceLeft(PLAYER, k) > 0) { this.honor(-12); this.fame(-4); }
    if (p.liege === k) { p.liege = null; this.toast('Rompes tu juramento con ' + K.short + '. Te llaman rebelde.', 'mal'); this.honor(-6); }
    this.rel(k, -40); K.inf *= 0.4;
    this.startWar(PLAYER, k);
    for (const q of this.aliveKings()) if (q.puppet && q.id !== k) this.startWar(q.id, k, true);
    return { ok: true };
  }
  peaceCost(k) {
    const K = this.K(k), mine = this.force() + this.lands().length * 12, his = this.kingStrength(k) + this.lands(k).length * 14;
    const score = his / Math.max(20, mine) - K.exhaust / 70 - K.inf / 60;
    return score < 0.25 ? 0 : Math.round((60 + this.s.p.rank * 60) * score * 1.4);
  }
  sue(k) {
    const c = this.peaceCost(k); if (!this.atWar(PLAYER, k)) return this.no('No están en guerra.');
    if (this.s.day - this.s.war[key(PLAYER, k)] < 12) return this.no('La guerra acaba de empezar: aún no te escuchan.');
    if (this.s.p.gold < c) return this.no('Piden ' + c + ' de oro.');
    this.gold(-c, this.K(k).cap); this.K(k).gold += c; this.endWar(PLAYER, k); this.rel(k, 15); return { ok: true };
  }
  kingStrength(k) { const u = zero(); for (const a of this.s.armies) if (a.o === k) addU(u, a.u); return strength(u); }
  warWear(k) {
    const s = this.s;
    for (const q of Object.keys(s.war)) {
      const [a, b] = q.split('-').map(Number);
      if (a !== k.id && b !== k.id) continue;
      k.exhaust += 0.35;
      const o = a === k.id ? b : a, age = s.day - s.war[q];
      if (o > 0 && k.id < o) { if (age > 50 && (k.exhaust + this.K(o).exhaust > 90 || age > 170) && this.r.chance(0.05)) this.endWar(a, b, 100 + this.r.int(0, 80)); }
      else if (o === PLAYER && age > 45 && k.exhaust > 45 && !k.puppet && this.r.chance(0.03) && !s.pend.length) this.ask('paz', { k: k.id });
    }
    if (!Object.keys(s.war).some((q) => q.split('-').map(Number).includes(k.id))) k.exhaust = Math.max(0, k.exhaust - 0.5);
  }

  cdLeft(k, id) { return Math.max(0, Math.ceil((this.K(k).cd[id] || 0) - this.s.day)); }
  // Lista de hilos que puedes mover en un reino
  strings(k) {
    const K = this.K(k), p = this.s.p, war = this.atWar(PLAYER, k), g = this, o = [];
    const add = (id, n, d, c, run) => {
      const cd = this.cdLeft(k, id); let why = c.why || '';
      if (!why && c.rank && p.rank < c.rank) why = 'Desde ' + RANKS[c.rank].n;
      if (!why && cd) why = 'Espera ' + cd + ' días';
      if (!why && c.inf && K.inf < c.inf) why = 'Requiere ' + c.inf + ' de influencia';
      if (!why && c.gold && p.gold < c.gold) why = 'Te faltan ' + Math.ceil(c.gold - p.gold);
      o.push({ id, n, d, gold: c.gold || 0, inf: c.spend ? c.inf : 0, need: c.inf || 0, why, group: c.g, target: !!c.target, run: () => {
        if (why) return g.no(why);
        if (c.gold) g.gold(-c.gold, K.cap);
        if (c.spend) K.inf = Math.max(0, K.inf - c.inf);
        if (c.cd) K.cd[id] = g.s.day + c.cd;
        const m = run() || ''; g.ecoNet = g.economy().net; if (m) g.toast(m, 'corte', K.cap); return { ok: true, msg: m };
      } });
    };
    if (K.puppet) {
      add('ordenar', 'Enviarlo a la guerra', 'Tu títere ataca al reino que elijas.', { g: 'oro', cd: 60, target: true }, () => '');
      add('mimar', 'Mantener contento al títere', '+15 de influencia.', { g: 'oro', gold: 120 + p.rank * 40, cd: 25 }, () => { g.inf(k, 15); return K.short + ' recuerda quién paga sus fiestas.'; });
      return o;
    }
    const br = MOODS[K.mood].bribe;
    add('regalo', 'Enviar un regalo', 'Mejora la relación y abre puertas.', { g: 'oro', gold: 30 + p.rank * 30, cd: 18 }, () => { g.rel(k, 10); g.inf(k, 3 * br); if (K.tariff > 0.05) K.tariff -= 0.01; return ''; });
    add('soborno', 'Sobornar consejeros', '+10 de influencia. A veces hay escándalo.', { g: 'oro', rank: 3, gold: Math.round((110 + p.rank * 40) * (1 + K.inf / 60)), cd: 14, why: war ? 'En guerra contigo' : '' }, () => {
      if (g.r.chance(0.18)) { g.inf(k, -4); g.rel(k, -14); g.honor(-3); return 'Escándalo en ' + K.short + ': descubren tu soborno.'; }
      g.inf(k, 10 * br); return '';
    });
    add('prestamo', 'Prestar oro al trono', 'Te devuelven 130 % en 50 días. +8 de influencia.', { g: 'oro', rank: 2, gold: 100 + p.rank * 110, why: K.debt > 0 ? 'Aún te debe ' + Math.round(K.debt) : war ? 'En guerra contigo' : '' }, () => { const c = 100 + p.rank * 110; K.gold += c; K.debt = c * 1.3; K.debtRate = K.debt / 50; g.inf(k, 8); g.rel(k, 8); return ''; });
    if (K.debt > 0) add('perdonar', 'Perdonar la deuda', 'Renuncias a ' + Math.round(K.debt) + ' de oro. +14 de influencia.', { g: 'oro' }, () => { K.debt = 0; g.inf(k, 14); g.rel(k, 15); return K.short + ' te debe algo más que oro.'; });
    add('arancel', 'Bajar tus aranceles', 'Pagas ' + Math.round(K.tariff * 100) + ' %. Baja 4 puntos.', { g: 'hilo', inf: 14, spend: true, cd: 20, why: K.tariff <= 0.005 ? 'Ya no pagas nada' : '' }, () => { K.tariff = Math.max(0, K.tariff - 0.04); return ''; });
    add('tropas', 'Pedir soldados', 'Te ceden lanceros y arqueros.', { g: 'hilo', rank: 3, inf: 24, spend: true, cd: 50, why: war ? 'En guerra contigo' : '' }, () => { const n = 6 + p.rank * 2, a = g.musterArmy(); a.u.l += n; a.u.a += Math.round(n / 2); return K.short + ' te envía ' + (n + Math.round(n / 2)) + ' soldados.'; });
    add('feudo', 'Pedir un feudo', 'El reino te entrega una de sus aldeas.', { g: 'hilo', rank: 3, inf: 42, spend: true, cd: 130, why: war ? 'En guerra contigo' : g.fief(k) ? '' : 'No tiene aldeas que dar' }, () => {
      const t = g.fief(k); t.owner = PLAYER; t.unrest = 10; g.fx.push({ k: 'own', t: t.id }); g.fame(KINDS[t.kind].fame + 4, t.id); g.rel(k, -4); return K.short + ' te concede ' + t.name + '.';
    });
    add('incitar', 'Incitar una guerra', 'Este reino ataca al que tú elijas.', { g: 'hilo', rank: 3, inf: 30, spend: true, cd: 70, target: true, why: war ? 'En guerra contigo' : '' }, () => '');
    add('golpe', 'Golpe de palacio', 'El rey seguirá en el trono, pero mandarás tú.', { g: 'hilo', rank: 6, inf: 80, gold: g.coupCost(), why: war ? 'En guerra contigo' : '' }, () => {
      for (const q of g.aliveKings()) if (q.id !== k && !q.puppet) { q.inf = Math.max(0, q.inf - 35); g.rel(q.id, -18); }
      K.puppet = true; K.inf = 85; K.rel = 60; g.fame(70); if (g.s.p.liege === k) g.s.p.liege = null; g.fx.push({ k: 'puppet', id: k }); return K.short + ' es ahora tu títere.';
    });
    return o;
  }
  coupCost() { return Math.round((2200 * Math.pow(1.8, this.puppets())) / 100) * 100; }
  fief(k) {
    const c = this.lands(k).filter((t) => t.kind !== 'capital' && t.kind !== 'ciudad' && !this.battleAt(t.id));
    return this.lands(k).length > 2 && c.length ? c.sort((a, b) => KINDS[a.kind].size - KINDS[b.kind].size || this.homeHops[a.id] - this.homeHops[b.id])[0] : null;
  }
  incite(k, target, id = 'incitar') {
    if (target === PLAYER || target === k) return this.no('No.');
    const q = this.strings(k).find((x) => x.id === id); if (!q) return this.no('No.');
    if (this.atWar(k, target)) return this.no('Ya están en guerra.');
    const r = q.run(); if (!r.ok) return r;
    delete this.s.truce[key(k, target)]; this.startWar(k, target); this.K(k).gold += 60;
    if (id === 'incitar' && this.r.chance(0.2)) { this.rel(target, -20); this.toast(this.K(target).short + ' sospecha que tú encendiste esta guerra.', 'aviso'); }
    return { ok: true };
  }
  vassalOffer(k) {
    const K = this.K(k); if (!this.atWar(PLAYER, k)) return this.no('Solo en guerra.');
    if (this.lands(k).length > 3 || this.force() < this.kingStrength(k) * 1.5) return this.no('Aún se cree capaz de resistir. Déjalo con 3 tierras o menos y supera su ejército.');
    this.endWar(PLAYER, k); K.puppet = true; K.inf = 70; K.rel = -10; this.fame(45); this.fx.push({ k: 'puppet', id: k });
    this.toast(K.short + ' se arrodilla: ahora es tu títere.', 'bien', K.cap); return { ok: true };
  }

  // Tierras libres: convencer en vez de conquistar
  persuadeInfo(t) {
    const p = this.s.p, S = KINDS[t.kind], L = this.lands().length;
    const gold = Math.round(S.val * (1 + L * 0.28) * (1 - clamp(p.honor, -40, 40) / 160)), fame = Math.round(28 + S.size * 14 + L * 9);
    let why = '';
    if (t.owner !== FREE) why = 'No es libre';
    else if (p.rank < 2) why = 'Desde Hacendado';
    else if (this.battleAt(t.id)) why = 'Hay una batalla';
    else if (p.renown < fame) why = 'Requiere ' + fame + ' de renombre';
    else if (p.gold < gold) why = 'Te faltan ' + Math.ceil(gold - p.gold);
    return { gold, fame, why };
  }
  persuade(ti) {
    const t = this.T(ti), q = this.persuadeInfo(t); if (q.why) return this.no(q.why);
    this.gold(-q.gold, ti); t.owner = PLAYER; t.unrest = 8; this.fame(KINDS[t.kind].fame, ti); this.honor(2); this.s.stats.conquered++;
    this.fx.push({ k: 'own', t: ti }); this.toast(t.name + ' jura lealtad a tu nombre.', 'bien', ti); this.ecoNet = this.economy().net;
    return { ok: true };
  }
  wallCost(t) { return Math.round(110 * (t.wall + 1) * KINDS[t.kind].size); }
  fortify(ti) {
    const t = this.T(ti), c = this.wallCost(t);
    if (t.owner !== PLAYER) return this.no('No es tuyo.'); if (t.wall >= 4) return this.no('No se puede reforzar más.');
    if (this.s.p.gold < c) return this.no('Te faltan ' + Math.ceil(c - this.s.p.gold) + ' de oro.');
    this.gold(-c, ti); t.wall++; return { ok: true };
  }
  soothe(ti) {
    const t = this.T(ti), c = this.sootheCost(t); if (this.s.p.gold < c) return this.no('Te faltan ' + Math.ceil(c - this.s.p.gold) + ' de oro.');
    this.gold(-c, ti); t.unrest = Math.max(0, t.unrest - 30); this.honor(2); return { ok: true };
  }
  sootheCost(t) { return Math.round(30 + KINDS[t.kind].tax * 14); }

  // ---------- Mente de los reinos ----------
  think(k) {
    const s = this.s, r = this.r, L = this.lands(k.id); if (!L.length) return;
    const mood = MOODS[k.mood], day = s.day, mine = s.armies.filter((a) => a.o === k.id && a.st !== 'dead');
    const warring = this.inAnyWar(k.id);
    const total = mine.reduce((n, a) => n + units(a.u), 0), want = (8 + L.length * 6.5 * (1 + day / 700)) * (warring ? 1.25 : 0.8) * (0.9 + mood.aggr * 0.12);
    if (total < want && k.gold > 80 && !this.battleAt(k.cap)) {
      const n = Math.min(10 + Math.floor(day / 200), Math.floor((k.gold - 40) / 20), Math.ceil(want - total));
      if (n > 0) {
        k.gold -= n * 20;
        let a = mine.find((x) => x.t === k.cap && x.st === 'idle'); if (!a) a = this.spawn(k.id, k.cap, zero());
        const mix = k.mood === 'belicoso' ? [0.2, 0.35, 0.2, 0.25] : k.mood === 'prudente' ? [0.2, 0.45, 0.3, 0.05] : [0.3, 0.35, 0.22, 0.13];
        UKEYS.forEach((q, i) => { a.u[q] += Math.round(n * mix[i]); });
      }
    }
    // Juntar ejércitos ociosos en el mismo lugar
    const idle = mine.filter((a) => a.st === 'idle' && units(a.u) >= 1);
    for (let i = 0; i < idle.length; i++) for (let j = i + 1; j < idle.length; j++) if (idle[i].t === idle[j].t && idle[j].st === 'idle' && idle.length > 2) { addU(idle[i].u, idle[j].u); idle[j].st = 'dead'; }
    // ¿Guerra nueva?
    if (!warring && total > 14 && day > 45) this.considerWar(k, mood, L, total);
    const free = idle.filter((a) => a.st === 'idle');
    if (!free.length) return;
    // Defender
    for (const b of s.battles) if (b.D === k.id && b.kind === 'siege') {
      const a = free.filter((x) => x.st === 'idle').sort((x, y) => this.dist(x.t, b.t) - this.dist(y.t, b.t))[0];
      if (a && this.dist(a.t, b.t) < 520) this.order(a.id, b.t);
    }
    // Atacar
    const foes = new Set(); for (const q of s.K) if (q && q.alive && this.atWar(k.id, q.id)) foes.add(q.id);
    if (this.atWar(k.id, PLAYER)) foes.add(PLAYER);
    const grab = !foes.size && day > 60 && r.chance(0.16 * mood.aggr * this.world.aggr) && L.length < s.T.length * 0.4;
    if (foes.size || grab) {
      const near = new Set(); for (const t of L) for (const e of this.geo.cells[t.id].adj) { const o = this.T(e.to).owner; if (foes.has(o) || (grab && o === FREE)) near.add(e.to); }
      for (const a of free) {
        if (a.st !== 'idle' || units(a.u) < 8) continue;
        let best = null;
        for (const t of near) {
          if (s.battles.some((b) => b.t === t)) continue;
          const f = this.forecast(a.u, t, false, this.trainOf(k.id), k.id); if (!f.win || f.left < (k.mood === 'prudente' ? 0.5 : 0.3)) continue;
          const sc = f.left * KINDS[this.T(t).kind].size / (120 + this.dist(a.t, t)) * (this.T(t).owner === PLAYER && k.rel < -40 ? 1.4 : 1);
          if (!best || sc > best.sc) best = { t, sc };
        }
        if (best) this.order(a.id, best.t, 'attack');
        else if (a.t !== k.cap && r.chance(0.35) && this.T(k.cap).owner === k.id) this.order(a.id, k.cap);
      }
    } else for (const a of free) if (a.st === 'idle' && a.t !== k.cap && r.chance(0.3)) this.order(a.id, k.cap);
  }
  dist(a, b) { const p = this.geo.cells[a], q = this.geo.cells[b]; return Math.hypot(p.x - q.x, p.y - q.y); }
  considerWar(k, mood, L, total) {
    const s = this.s, r = this.r, nb = new Set();
    for (const t of L) for (const e of this.geo.cells[t.id].adj) { const o = this.T(e.to).owner; if (o >= 0 && o !== k.id) nb.add(o); }
    const my = this.kingStrength(k.id), mine = this.lands();
    if (nb.has(PLAYER) && !k.puppet && !(this.truceLeft(PLAYER, k.id) > 0 && k.mood !== 'traicionero') && s.p.liege !== k.id) {
      const share = mine.length / s.T.length; let p = 0;
      if (k.rel < -20) p += 0.05 * mood.aggr; if (k.rel < -55) p += 0.08;
      if (share > 0.3 && k.rel < 35) p += 0.05; if (share > 0.45) p += 0.05;
      if (mine.length >= 2 && k.rel < 10 && my > this.force() * 1.6) p += 0.025 * mood.aggr;
      p *= (s.p.liege ? 0.5 : 1) * (1 - k.inf / 90) * this.world.aggr;
      if (p > 0 && r.chance(p)) {
        this.startWar(k.id, PLAYER); K_exhaust(k);
        const L2 = s.p.liege && this.K(s.p.liege); if (L2 && L2.rel > 15 && !this.atWar(L2.id, k.id)) { this.startWar(L2.id, k.id, true); this.toast(L2.short + ' acude en tu defensa.', 'bien'); }
        return;
      }
    }
    for (const o of nb) {
      if (o === PLAYER || !this.K(o).alive || this.truceLeft(k.id, o) > 0) continue;
      if (k.puppet && this.K(o).puppet) continue;
      const his = this.kingStrength(o), p = 0.045 * mood.aggr * this.world.aggr * (my > his * 1.15 ? 1.3 : my < his * 0.7 ? 0.15 : 0.6);
      if (r.chance(p)) {
        this.startWar(k.id, o); K_exhaust(k);
        const lg = s.p.liege; if ((lg === k.id || lg === o) && s.p.rank >= 1) s.sched.push({ d: s.dayN + 4, id: 'llamada', ctx: { k: lg === k.id ? o : k.id } });
        return;
      }
    }
  }
}
function K_exhaust(k) { k.exhaust = Math.max(0, k.exhaust * 0.5); }
