// Arranque, bucle principal, guardado y ajustes.
import { Game } from './sim.js';
import { View } from './render.js';
import { UI } from './ui.js';
import { WORLDS, RANKS, PLAYER, SEASON_LEN } from './data.js';
import * as audio from './audio.js';

const SPEEDS = [0.8, 1.9, 4.2]; // días por segundo
const store = {
  get(k) { try { return JSON.parse(localStorage.getItem('pyc.' + k)); } catch (e) { return null; } },
  set(k, v) { try { localStorage.setItem('pyc.' + k, typeof v === 'string' ? v : JSON.stringify(v)); } catch (e) { /* sin espacio */ } },
  del(k) { try { localStorage.removeItem('pyc.' + k); } catch (e) { /* nada */ } },
};
const mixHex = (a, b, t) => '#' + [1, 3, 5].map((i) => Math.round(parseInt(a.slice(i, i + 2), 16) * (1 - t) + parseInt(b.slice(i, i + 2), 16) * t).toString(16).padStart(2, '0')).join('');

class App {
  constructor() {
    this.cfg = Object.assign({ sound: true, vib: true, eco: false }, store.get('cfg')); this.legacy = store.get('legacy') || {};
    this.paused = false; this.speed = 0; this.demo = true; this.busy = false; audio.setSound(this.cfg.sound);
    this.view = new View(document.getElementById('gl'), document.getElementById('tx')); this.view.resize();
    this.ui = new UI(this);
    addEventListener('resize', () => this.view.resize());
    addEventListener('pointerdown', () => audio.unlock(), { capture: true });
    document.addEventListener('visibilitychange', () => { if (document.hidden) { this.save(); audio.quiet(true); } else { audio.quiet(false); this.last = 0; } });
    addEventListener('pagehide', () => this.save());
    window.__save = () => this.save(); window.__back = () => this.ui.back();
    this.toMenu(); this.last = 0; this.acc = 0; this.uiT = 0; this.saveT = 0;
    requestAnimationFrame((t) => this.loop(t));
  }
  setCfg(k, v) { this.cfg[k] = v; store.set('cfg', this.cfg); audio.setSound(this.cfg.sound); if (k === 'vib' && v) this.buzz(40); }
  buzz(p) { if (this.cfg.vib && navigator.vibrate) try { navigator.vibrate(p); } catch (e) { /* sin vibración */ } }
  theme(w) { const s = document.documentElement.style, p = w.pal; s.setProperty('--sea', p.sea); s.setProperty('--deep', p.deep); s.setProperty('--foam', p.foam); s.setProperty('--raise', mixHex(p.deep, p.land, 0.72)); s.setProperty('--soft', mixHex(p.foam, '#ffffff', 0.62)); document.querySelector('meta[name=theme-color]').content = p.deep; }
  use(g) { this.g = g; this.theme(g.world); this.ui.reset(); this.view.setGame(g); this.view.resize(); }

  // Cada mundo guarda su propia partida; `last` recuerda cuál fue la última
  peek(id = store.get('last')) {
    const s = id && store.get('save.' + id); if (!s || !s.p) return null;
    return { id, rank: s.p.rank === 3 && s.p.sword ? 'Capitán' : RANKS[s.p.rank].n, world: WORLDS.find((q) => q.id === id).n, year: 1 + Math.floor(s.day / (SEASON_LEN * 4)) };
  }
  toMenu() {
    if (!this.demo) this.save();
    this.demo = true; document.body.classList.add('menu'); document.body.classList.remove('intro-on');
    const s = this.peek(), w = s ? s.id : WORLDS[Math.floor(Math.random() * WORLDS.length)].id;
    this.use(Game.create(w, Math.floor(Math.random() * 1e9))); this.g.s.day = 60; this.g.s.dayN = 60; this.g.s.nextEvent = 1e9;
    const v = this.view; v.cam = { x: 640, y: 900, z: Math.max(0.5, v.minZ * 1.7) }; v.goal = null; this.ui.menu();
  }
  start(id) {
    this.demo = false; document.body.classList.remove('menu'); this.use(Game.create(id, Math.floor(Math.random() * 2 ** 31)));
    this.paused = false; this.speed = 0; this.busy = true; this.ui.intro();
  }
  introDone() { this.busy = false; this.save(); }
  resume(id = store.get('last')) {
    const s = store.get('save.' + id); if (!s) return; let g; try { g = Game.load(s); } catch (e) { store.del('save.' + id); this.ui.menu(); return; }
    this.demo = false; document.body.classList.remove('menu'); this.use(g); this.paused = true; this.busy = false; this.save(); this.ui.inset(); this.view.focusT(g.s.home, 0.8); Object.assign(this.view.cam, { x: this.view.goal.x, y: this.view.goal.y, z: 0.8 }); this.ui.refresh(true);
  }
  save() { if (this.demo || !this.g || this.busy) return; store.set('save.' + this.g.world.id, this.g.serialize()); store.set('last', JSON.stringify(this.g.world.id)); }

  // Efectos que la simulación pide mostrar
  drain() {
    const g = this.g, ui = this.ui, v = this.view;
    for (const f of g.fx.splice(0)) {
      if (this.demo) continue;
      if (f.k === 'toast') { ui.toast(f.t, f.c, f.at); if (f.c === 'mal') { audio.play('bad'); this.buzz(30); } else if (f.c === 'bien') audio.play('good'); }
      else if (f.k === 'float') v.float(f.t, f.txt, f.c);
      else if (f.k === 'snd') audio.play(f.s, f.q);
      else if (f.k === 'rank') { ui.rankUp(f.r); if (f.r === 9) this.honorWorld('rey'); this.save(); }
      else if (f.k === 'goal') { ui.toast('Hecho: ' + f.t + '. +' + f.gold + ' de oro, +' + f.fame + ' de renombre.', 'bien'); audio.play('good'); }
      else if (f.k === 'battle') { audio.play('war'); this.buzz(40); if (!ui.v && !ui.mode && !ui.overOn) ui.openBattle(f.id); }
      else if (f.k === 'war' && (f.a === PLAYER || f.b === PLAYER)) audio.play('war');
      else if (f.k === 'own' && g.T(f.t).owner === PLAYER) this.buzz(60);
      else if (f.k === 'merged' && ui.army === f.from) ui.army = f.to;
      else if (f.k === 'end') { ui.finale(f.w); this.honorWorld(f.w); this.save(); }
    }
  }
  honorWorld(k) { const id = this.g.world.id; (this.legacy[id] = this.legacy[id] || {})[k] = 1; store.set('legacy', this.legacy); }

  loop(now) {
    requestAnimationFrame((t) => this.loop(t));
    if (document.hidden) return;
    if (this.cfg.eco && !this.demo && this.last && now - this.last < 30) return;
    const dt = Math.min(0.1, this.last ? (now - this.last) / 1000 : 0.016); this.last = now;
    const g = this.g, ui = this.ui, live = this.demo || (!this.paused && !this.busy && !ui.overOn);
    if (live) {
      g.step(dt * (this.demo ? 5 : SPEEDS[this.speed])); if (this.demo && g.s.pend.length) g.s.pend.length = 0;
      if (!this.demo && g.s.battles.some((b) => b.A === PLAYER || b.D === PLAYER)) audio.play('hit');
    }
    this.drain(); if (!this.busy) ui.pump();
    if (this.demo) { const c = this.view.cam, t = now / 1000; c.x = 750 + Math.sin(t * 0.04) * 330; c.y = 1130 + Math.cos(t * 0.031) * 420; }
    this.view.frame(dt, this.demo ? { quiet: true, sel: null } : ui.tick());
    this.uiT += dt; if (this.uiT > 0.25) { this.uiT = 0; ui.refresh(); }
    this.saveT += dt; if (this.saveT > 12) { this.saveT = 0; this.save(); }
  }
}
window.juego = true; document.getElementById('old').hidden = true; // el motor entiende el código: fuera el aviso
const go = () => { window.app = new App(); };
// Las letras del mapa se dibujan en un lienzo: hay que esperar a las fuentes
Promise.race([Promise.all(['600 20px "Grenze Gotisch"', '700 16px "Alegreya Sans"', '400 16px "Alegreya Sans"', '500 16px "Alegreya Sans"'].map((f) => document.fonts.load(f, 'Aáñ1'))), new Promise((r) => setTimeout(r, 2500))]).then(go, go);
