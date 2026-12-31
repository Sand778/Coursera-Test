// Jugadores automáticos: comprueban que las dos rutas llegan a Rey y cuánto tardan.
import { Game, units } from '../web/js/sim.js';
import { WORLDS, RANKS, BIZ, BKEYS, KINDS, PLAYER, FREE, UNITS } from '../web/js/data.js';

export function bot(g, style) {
  const p = g.s.p, S = g.s;
  if (g.canClaim().ok) g.claim();
  const c = g.canClaim(), next = RANKS[p.rank + 1];
  const saving = next && p.renown >= next.renown * 0.95 && (c.oro || c.espada) ? next.fee : 0;
  const spare = () => p.gold - saving - Math.min(60, p.rank * 15);
  // Actividad
  const needFame = next && p.renown < next.renown;
  if (style === 'oro') {
    if (p.rank < 2) g.setAct(needFame && S.day > 40 && p.rank >= 0 && g.bizCount() >= 3 ? 'patrulla' : 'cosecha');
    else if (p.rank === 2) g.setAct(needFame ? 'patrulla' : 'supervisar');
    else { const k = g.aliveKings().filter((k) => !k.puppet && !g.atWar(0, k.id)).sort((a, b) => b.inf - a.inf); if (k.length) g.setAct('cortejar', (p.rank >= 5 && k[0].inf > 72 && k[1] ? k[1] : k[0]).id); else g.setAct('supervisar'); }
  } else {
    if (p.rank === 0) g.setAct(S.day < 40 ? 'cosecha' : 'patrulla');
    else if (p.rank < 4) g.setAct(p.train < 60 ? 'entrenar' : 'patrulla');
    else g.setAct(g.lands().some((t) => t.unrest > 45) ? 'gobernar' : p.train < 70 ? 'entrenar' : 'gobernar');
  }
  // Rutas
  if (S.routes.length < g.routeCap() && spare() > g.routeCost() && (style === 'oro' || S.routes.length < Math.min(4, 1 + p.rank))) {
    let best = null; const near = S.T.filter((t) => g.homeHops[t.id] <= 3 + p.rank);
    for (const a of near) for (const b of near) if (a.id < b.id && !S.routes.some((r) => r.a === a.id && r.b === b.id)) { const e = g.estimate(a.id, b.id, 0); if (e && (!best || e.rate > best.rate)) best = { a: a.id, b: b.id, rate: e.rate }; }
    if (best) g.openRoute(best.a, best.b);
  }
  for (const r of S.routes) { const u = g.upgradeCost(r); if (u && spare() > u * 1.1) { g.upgradeRoute(r.id); break; } }
  for (const r of S.routes) if (r.lvl > 0 && !r.guard) r.guard = true;
  // Negocios
  const lim = style === 'oro' ? 200 : 6 + p.rank * 4;
  for (let n = 0; n < 3 && g.bizCount() < lim; n++) {
    let best = null;
    for (const id of BKEYS) { if (p.rank < BIZ[id].rank) continue; const cost = g.bizCost(id); if (cost > spare()) continue; const v = (BIZ[id].y + (style === 'oro' ? BIZ[id].pts * 0.25 * p.rank : 0)) / cost; for (const t of S.T) if (g.canBiz(t, id).ok) { const kv = v * (style === 'oro' && t.owner > 0 && g.K(t.owner).inf === Math.max(...g.aliveKings().map((k) => k.inf)) ? 1.15 : 1); if (!best || kv > best.v) best = { t: t.id, id, v: kv }; } }
    if (!best) break; g.buyBiz(best.t, best.id);
  }
  // Tropas
  const tr = units(g.troops()) + g.queued(), want = style === 'espada' ? g.cap() : Math.min(g.cap(), [5, 6, 10, 16, 25, 30, 40, 50, 60, 80][p.rank]);
  if (tr < want && spare() > 20) { const k = p.rank >= 4 && Math.random() < 0.3 ? 'c' : p.rank >= 2 ? (Math.random() < 0.45 ? 'a' : 'l') : p.rank >= 1 ? 'l' : 'm'; const n = Math.min(want - tr, Math.floor((spare() * (style === 'espada' ? 0.7 : 0.25)) / g.unitCost(k))); if (n > 0) g.recruit(k, n); }
  const idle = g.myArmies().filter((a) => a.st === 'idle' && units(a.u) >= 2);
  for (const a of idle) {
    let best = null;
    for (const t of S.T) {
      if (g.battleAt(t.id)) continue;
      const d = g.dist(a.t, t.id);
      if (g.camp(t.id)) { const f = g.forecast(a.u, t.id, true); if (f.win && f.left > 0.4) { const sc = 3 * f.left / (100 + d); if (!best || sc > best.sc) best = { t: t.id, i: 'hunt', sc }; } }
      if (style === 'espada' && p.rank >= 2 && (t.owner === FREE || g.hostile(t.id))) { if (![...g.geo.cells[t.id].adj].some((e) => g.T(e.to).owner === PLAYER || e.to === S.home || e.to === a.t) && g.lands().length) continue; const f = g.forecast(a.u, t.id); if (f.win && f.left > 0.45) { const sc = (4 + KINDS[t.kind].size * 3) * f.left / (100 + d); if (!best || sc > best.sc) best = { t: t.id, i: 'attack', sc }; } }
    }
    if (best) g.order(a.id, best.t, best.i);
    else if (a.t !== p.muster && !g.lands().some((t) => t.id === a.t)) g.order(a.id, p.muster);
    else if (idle.length > 1 && a.t !== p.muster) g.order(a.id, p.muster);
  }
  for (const b of S.battles) { const me = b.A === 0 ? 'tA' : b.D === 0 ? 'tD' : null; if (me && Math.random() < 0.5) { const foe = me === 'tA' ? b.tD : b.tA; g.setTactic(b.id, { carga: 'muro', flanco: 'carga', muro: 'flanco' }[foe]); } }
  if (style === 'espada') {
    const L = g.lands(); if (L.length && p.muster === S.home && g.hostile(S.home)) g.setMuster(L[0].id);
    const freeNear = S.T.some((t) => t.owner === FREE && g.geo.cells[t.id].adj.some((e) => g.T(e.to).owner === PLAYER));
    const wars = g.aliveKings().filter((k) => g.atWar(0, k.id));
    if (!wars.length && p.rank >= 4 && (p.rank >= 6 || !freeNear) && units(g.troops()) > g.cap() * 0.7) {
      const c = g.aliveKings().filter((k) => !k.puppet && g.lands(k.id).some((t) => g.geo.cells[t.id].adj.some((e) => g.T(e.to).owner === PLAYER))).sort((a, b) => g.kingStrength(a.id) - g.kingStrength(b.id))[0];
      if (c && g.kingStrength(c.id) < g.force() * 1.3) g.declareWar(c.id);
    }
    for (const k of wars) if (wars.length > 1 || g.kingStrength(k.id) > g.force() * 2.2) { const pc = g.peaceCost(k.id); if (pc < p.gold * 0.5) g.sue(k.id); }
  } else {
    for (const k of g.aliveKings()) {
      if (g.atWar(0, k.id)) { if (g.peaceCost(k.id) < p.gold) g.sue(k.id); continue; }
      if (p.rank < 2) continue;
      for (const q of g.strings(k.id)) {
        if (q.why || q.target) continue;
        if (['golpe', 'mimar'].includes(q.id) && spare() > q.gold) q.run();
        if (['prestamo', 'soborno', 'regalo'].includes(q.id) && spare() > q.gold * 2) q.run();
        if (q.id === 'feudo' && p.rank === 3 && k.inf > 60) q.run();
      }
    }
    if (needFame && spare() > g.sponsorCost() * 2.5) g.sponsor();
  }
  if (style === 'espada' && needFame && spare() > g.sponsorCost() * 4) g.sponsor();
}

export function play(world, seed, style, max = 5000, every = 2) {
  const g = Game.create(world, seed), at = {}; let last = -1;
  while (g.s.day < max && !g.s.ended) {
    g.step(1); g.fx.length = 0;
    while (g.s.pend.length) { const q = g.question(); if (!q) break; const ok = q.opts.map((o, i) => [o, i]).filter(([o]) => o.ok); g.choose(ok[g.r.int(0, ok.length - 1)][1]); }
    if (g.s.dayN % every === 0) bot(g, style);
    if (g.s.p.rank !== last) { last = g.s.p.rank; at[last] = Math.round(g.s.day); }
    for (const v of [g.s.p.gold, g.s.p.renown, g.s.p.train]) if (!Number.isFinite(v)) throw new Error('valor roto');
  }
  return { g, at };
}

if (process.argv[1].endsWith('bots.mjs')) {
  const seeds = +process.argv[2] || 3, max = +process.argv[3] || 5000, only = process.argv[4], every = +process.argv[5] || 2;
  for (const w of WORLDS) for (const st of ['espada', 'oro']) { if (only && only !== 'all' && only !== st) continue; for (let i = 1; i <= seeds; i++) {
    const { g, at } = play(w.id, i * 7919, st, max, every), e = g.economy();
    console.log(w.id.padEnd(8), st.padEnd(7), i, 'rangos', Object.values(at).join(' '), '| fin', g.s.end, Math.round(g.s.day), '| tierras', g.lands().length + '/' + g.s.T.length, 'títeres', g.puppets(), 'oro', g.s.p.gold.toFixed(0), 'neto', e.total.toFixed(0), 'fama', g.s.p.renown.toFixed(0), 'tropa', units(g.troops()).toFixed(0) + '/' + g.cap(), 'inf', g.aliveKings().map((k) => k.inf.toFixed(0)).join(','), 'gan/per', g.s.stats.won + '/' + g.s.stats.lost);
  } }
}
