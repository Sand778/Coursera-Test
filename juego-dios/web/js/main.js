// Arranque, bucle principal, gestos y flujo de pantallas.
import { W, H, POWER, SPEEDS, TICKS_PER_SEC, ERAS } from './data.js';
import { Game, fmtYear } from './sim.js';
import { Terrain } from './terrain.js';
import { View } from './render.js';
import { generateWorld, WORLD_TYPES } from './worldgen.js';
import { clearCityCache } from './cityart.js';
import * as P from './powers.js';
import * as S from './save.js';
import * as A from './audio.js';
import { UI } from './ui.js';

const $ = id => document.getElementById(id);
export const app = { G: null, V: null, T: null, speed: 1, last: 1, tool: null, screen: 'title', paused: false, acc: 0, saveT: 0 };
const V = app.V = new View($('world'));
const ui = app.ui = new UI(app);

export function setSpeed(n) { app.speed = n; if (n) app.last = n; ui.speed(); }
app.setSpeed = setSpeed;

function enter(G) {
  app.G = G; clearCityCache(); const T = app.T = new Terrain(G.world), it = T.paintAll();
  ui.loading(G.name, 0);
  return new Promise(res => {
    const step = () => { const t0 = performance.now(); let r; do { r = it.next(); } while (!r.done && performance.now() - t0 < 30); if (!r.done) { ui.loading(G.name, r.value); requestAnimationFrame(step); return; }
      V.setGame(G, T); V.resize(); app.screen = 'game'; document.body.dataset.screen = 'game'; app.tool = null; app.saveT = 0; ui.enterGame(); ui.loading(null);
      const c = G.cities[0]; if (c) { V.cam.x = (c.x + .5) * 12; V.cam.y = (c.y + .5) * 12; V.cam.z = V.minZ; V.clampCam(); V.flyTo(c.x, c.y, 1.7); } else { V.cam.x = W * 6; V.cam.y = H * 6; V.cam.z = V.minZ; V.clampCam(); }
      A.setEra(G.era); res(); };
    requestAnimationFrame(step);
  });
}
app.newWorld = async opts => { ui.loading('…', 0); await new Promise(r => setTimeout(r, 40)); const G = new Game(opts); await enter(G); G.fx.length = 0; setSpeed(1); S.save(G); };
app.loadWorld = async id => { const d = S.load(id); if (!d) { ui.toast('No se pudo abrir ese mundo.'); return; } ui.loading('…', 0); await new Promise(r => setTimeout(r, 40)); let G; try { G = new Game(null, d); } catch (e) { ui.loading(null); ui.toast('Este mundo está dañado y no se puede abrir.'); return; } await enter(G); setSpeed(0); };
app.leave = () => { if (app.G) S.save(app.G); app.G = null; V.G = null; app.screen = 'title'; document.body.dataset.screen = 'title'; document.body.dataset.era = 'cielo'; A.setEra(3); ui.title(); };
app.save = () => app.G && S.save(app.G);

// --- Herramientas divinas ---
app.pick = id => {
  const p = POWER[id], G = app.G;
  if (!P.canPay(G, id, p.target === 'brush' ? .34 : 1)) { A.sfx('no'); ui.toast(`Te falta fe: ${p.name} cuesta ${p.cost}.`); return; }
  app.tool = { p, step: 0 }; A.sfx('tap'); ui.hint(p, p.hint); V.sel = null;
};
app.dropTool = () => { app.tool = null; V.cursor = null; ui.hint(null); };
function done(r, sticky) { if (!r.ok) { A.sfx('no'); if (r.msg) ui.toast(r.msg); return false; } A.sfx('open'); buzz(18); if (!sticky) app.dropTool(); ui.refresh(); return true; }
app.done = done;
export const buzz = ms => { try { if (S.settings.sound && navigator.vibrate) navigator.vibrate(ms); } catch (e) { /* sin vibración */ } };

function tapTool(x, y) {
  const { p } = app.tool, G = app.G, X = Math.round(x), Y = Math.round(y);
  if (p.id === 'civ') { const e = P.validSite(G, X, Y); if (e) { A.sfx('no'); ui.toast(e); return; } ui.newCiv(X, Y); return; }
  if (p.target === 'city') { done(P.castCity(G, p.id, P.cityAt(G, x, y)), p.cost <= 8); return; }
  if (p.target === 'civ') { const v = P.civAt(G, x, y); if (!v) { A.sfx('no'); ui.toast('Toca las tierras de un pueblo.'); return; } if (p.id === 'valores') { ui.traits(v); return; } done(P.castCiv(G, p.id, v)); return; }
  if (p.target === 'tile') { done(P.castTile(G, p.id, X, Y), p.cost <= 10); return; }
  if (p.target === 'exodo') {
    if (!app.tool.city) { const c = P.cityAt(G, x, y); if (!c) { ui.toast('Toca más cerca de una ciudad.'); return; } app.tool.city = c.id; V.sel = { city: c.id }; A.sfx('tap'); ui.hint(p, `Ahora toca la tierra libre donde fundarán. Salen de ${c.name}.`); }
    else { const c = G.city(app.tool.city); if (!c) { app.dropTool(); return; } if (done(P.exodus(G, c, X, Y))) V.sel = null; }
    return;
  }
  if (p.target === 'civ2') {
    const v = P.civAt(G, x, y); if (!v) { ui.toast('Toca las tierras de un pueblo.'); return; }
    if (!app.tool.a) { app.tool.a = v; A.sfx('tap'); ui.hint(p, `Los ${v.name} y… toca el segundo pueblo.`); } else done(P.castPair(G, p.id, app.tool.a, v));
  }
}
function tap(sx, sy) {
  const G = app.G; if (!G) return;
  if (!app.tool) for (const b of V.bubbles || []) if (Math.abs(b.x - sx) < 26 && Math.abs(b.y - sy) < 28) { ui.prayer(b.id); return; }
  const w = V.toWorld(sx, sy);
  if (app.tool) { if (app.tool.p.target !== 'brush') tapTool(w.x, w.y); return; }
  const c = P.cityAt(G, w.x, w.y, Math.max(1.5, 16 / V.cam.z / 12));
  if (c) { V.sel = { city: c.id }; A.sfx('open'); ui.citySheet(c.id); return; }
  V.sel = null; ui.tileInfo(w.x, w.y);
}
let lastB = null, edited = false;
function paint(sx, sy) {
  const G = app.G, w = V.toWorld(sx, sy), X = Math.round(w.x), Y = Math.round(w.y); V.cursor = { x: X, y: Y };
  if (lastB && lastB.x === X && lastB.y === Y) return;
  const a = lastB || { x: X, y: Y }, n = Math.max(Math.abs(X - a.x), Math.abs(Y - a.y), 1); let ok = 0;
  for (let i = lastB ? 1 : 0; i <= n; i++) { const r = P.brush(G, app.tool.p.id, Math.round(a.x + (X - a.x) * i / n), Math.round(a.y + (Y - a.y) * i / n)); if (r < 0) { if (!ok) { A.sfx('no'); ui.toast('Te falta fe.'); } break; } ok += r; }
  if (ok) { A.sfx('dig'); edited = true; ui.refresh(); } lastB = { x: X, y: Y };
}

// --- Gestos ---
const cv = $('world'), ptr = new Map(); let moved = 0, pinch = 0, hist = [], multi = false;
cv.addEventListener('pointerdown', e => { A.unlock(); if (cv.setPointerCapture) try { cv.setPointerCapture(e.pointerId); } catch (x) { /* puntero ya liberado */ } ptr.set(e.pointerId, { x: e.clientX, y: e.clientY }); V.fly = null; V.cam.vx = V.cam.vy = 0; if (ptr.size === 1) { moved = 0; multi = false; hist = [{ x: e.clientX, y: e.clientY, t: e.timeStamp }]; lastB = null; } else { multi = true; const [a, b] = [...ptr.values()]; pinch = Math.hypot(a.x - b.x, a.y - b.y); lastB = null; } });
cv.addEventListener('pointermove', e => {
  const p = ptr.get(e.pointerId); if (!p || !app.G) return; const ox = p.x, oy = p.y; p.x = e.clientX; p.y = e.clientY;
  if (ptr.size >= 2) { const [a, b] = [...ptr.values()], d = Math.hypot(a.x - b.x, a.y - b.y), mx = (a.x + b.x) / 2, my = (a.y + b.y) / 2; if (pinch > 0 && d > 0) V.zoomAt(mx, my, d / pinch); pinch = d; V.cam.x -= (p.x - ox) / 2 / V.cam.z; V.cam.y -= (p.y - oy) / 2 / V.cam.z; V.clampCam(); return; }
  moved += Math.hypot(p.x - ox, p.y - oy);
  if (app.tool && app.tool.p.target === 'brush' && !multi) { if (moved > 3) paint(p.x, p.y); return; }
  if (moved > 7) { V.cam.x -= (p.x - ox) / V.cam.z; V.cam.y -= (p.y - oy) / V.cam.z; V.clampCam(); hist.push({ x: p.x, y: p.y, t: e.timeStamp }); if (hist.length > 6) hist.shift(); }
});
const up = e => {
  if (!ptr.has(e.pointerId)) return; ptr.delete(e.pointerId); if (!app.G) return;
  if (ptr.size === 0) {
    if (app.tool && app.tool.p.target === 'brush') { if (!multi && moved <= 3 && e.type === 'pointerup') paint(e.clientX, e.clientY); if (edited) { edited = false; app.G.relabelLands(); } setTimeout(() => { if (!ptr.size) V.cursor = null; }, 250); }
    else if (moved <= 7 && !multi && e.type === 'pointerup') tap(e.clientX, e.clientY);
    else if (!multi && hist.length > 2) { const a = hist[0], b = hist[hist.length - 1], dt = (b.t - a.t) / 1000; if (dt > .01 && e.timeStamp - b.t < 60) { V.cam.vx = -(b.x - a.x) / dt / V.cam.z; V.cam.vy = -(b.y - a.y) / dt / V.cam.z; } }
    lastB = null;
  } else pinch = 0;
};
cv.addEventListener('pointerup', up); cv.addEventListener('pointercancel', up);
cv.addEventListener('wheel', e => { e.preventDefault(); V.zoomAt(e.clientX, e.clientY, Math.exp(-e.deltaY * .0014)); }, { passive: false });
document.addEventListener('contextmenu', e => e.preventDefault());
document.addEventListener('pointerdown', () => A.unlock(), { capture: true });
window.addEventListener('resize', () => { V.resize(); ui.resize(); });
window.addEventListener('keydown', e => { if (e.target.tagName === 'INPUT') return; if (e.code === 'Space' && app.G) { e.preventDefault(); setSpeed(app.speed ? 0 : app.last); } if (e.key === 'Escape') window.demiBack(); if (['1', '2', '3'].includes(e.key) && app.G) setSpeed(+e.key); });

// --- Puentes con Android ---
window.demiBack = () => { if (ui.back()) return true; if (app.tool) { app.dropTool(); return true; } if (ui.cat) { ui.category(null); return true; } if (app.G) { ui.menu(); return true; } return false; };
window.demiPause = () => { app.save(); A.suspend(); app.hidden = true; };
window.demiResume = () => { A.resume(); app.hidden = false; };
window.demiInsets = (t, r, b, l) => { const s = document.documentElement.style; s.setProperty('--st', t + 'px'); s.setProperty('--sr', r + 'px'); s.setProperty('--sb', b + 'px'); s.setProperty('--sl', l + 'px'); };
document.addEventListener('visibilitychange', () => document.hidden ? window.demiPause() : window.demiResume());
window.addEventListener('pagehide', () => app.save());

// --- Bucle ---
let prev = performance.now();
function loop(now) {
  requestAnimationFrame(loop);
  const dt = Math.min(.1, (now - prev) / 1000); prev = now; if (app.hidden) return;
  const G = app.G;
  if (G && app.screen === 'game') {
    if (!ui.modal && app.speed) {
      app.acc += dt * TICKS_PER_SEC * SPEEDS[app.speed]; let n = 0; const t0 = performance.now();
      while (app.acc >= 1 && n++ < 12) { G.tick(); app.acc -= 1; if (performance.now() - t0 > 14) { app.acc = 0; break; } }
    }
    G.runLater(dt); V.frame(dt, app.tool && app.tool.p.target === 'brush' ? 1.6 : 0);
    for (const s of V.sounds.splice(0)) A.sfx(s);
    ui.tick(dt); app.saveT += dt; if (app.saveT > 40) { app.saveT = 0; S.save(G); }
  } else ui.frontTick(dt);
}
A.setOn(S.settings.sound); A.setMusic(S.settings.music); A.setEra(3);
Promise.all([document.fonts.load('20px Jersey'), document.fonts.load('500 16px Alegreya'), document.fonts.load('800 16px Alegreya')]).catch(() => 0).then(() => { ui.title(); requestAnimationFrame(loop); });
window.__app = app;
export { generateWorld, WORLD_TYPES, fmtYear, ERAS };
