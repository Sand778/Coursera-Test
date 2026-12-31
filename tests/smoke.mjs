import { Game, units } from '../web/js/sim.js';
import { WORLDS } from '../web/js/data.js';
for (const w of WORLDS) {
  for (let seed = 1; seed <= 3; seed++) {
    const t0 = performance.now();
    const g = Game.create(w.id, seed * 7919);
    const t1 = performance.now();
    const kinds = {}; for (const t of g.s.T) kinds[t.kind] = (kinds[t.kind] || 0) + 1;
    const own = {}; for (const t of g.s.T) own[t.owner] = (own[t.owner] || 0) + 1;
    let n = 0;
    while (g.s.day < 900) { g.step(1); while (g.s.pend.length) { const q = g.question(); if (!q) break; const i = q.opts.findIndex((o) => o.ok); g.choose(i); n++; } }
    const t2 = performance.now();
    const own2 = {}; for (const t of g.s.T) own2[t.owner] = (own2[t.owner] || 0) + 1;
    console.log(w.id, seed, 'T', g.s.T.length, 'home', g.T(g.s.home).name, JSON.stringify(own), '->', JSON.stringify(own2), JSON.stringify(kinds), 'gold', g.s.p.gold.toFixed(0), 'fame', g.s.p.renown.toFixed(0), 'ev', n, 'gen', (t1 - t0).toFixed(0) + 'ms', 'sim', (t2 - t1).toFixed(0) + 'ms', 'army', g.aliveKings().map((k) => k.short + ':' + g.kingStrength(k.id).toFixed(0)).join(' '), 'wars', Object.keys(g.s.war).length);
  }
}
