// Interfaz: marcador, paneles, decisiones y toques sobre el mapa.
import {
  PLAYER, FREE, BANDIT, RANKS, UNITS, UKEYS, TACTICS, TKEYS, GOODS, KINDS, BIZ, BKEYS, CARTS, ACTS, AKEYS, TAXES, MOODS, COLORS, WORLDS,
} from './data.js';
import { Game, STEPS, units } from './sim.js';
import { icon, insignia } from './icons.js';
import { play as snd } from './audio.js';

const $ = (id) => document.getElementById(id);
export const fmt = (n) => { n = Math.round(n); const s = String(Math.abs(n)).replace(/\B(?=(\d{3})+(?!\d))/g, '\u202f'); return (n < 0 ? '−' : '') + s; };
const rate = (n) => (n < 0 ? '−' : '+') + (Math.abs(n) < 9.95 ? Math.abs(n).toFixed(1).replace('.', ',') : fmt(Math.abs(n)));
const bar = (v, max, c) => `<span class="dots"><i style="width:${Math.round(Math.max(0, Math.min(1, v / max)) * 100)}%${c ? ';--c:' + c : ''}"></i></span>`;
const dot = (c) => `<i class="dot" style="--c:${c}"></i>`;
const days = (n) => { n = Math.max(1, Math.round(n)); return n + (n === 1 ? ' día' : ' días'); };
const plural = (n, a, b) => `${fmt(n)} ${n === 1 ? a : b}`;

const UNLOCK = {
  1: ['Talleres en pueblos', 'Lanceros, y entrenar a tus tropas', 'Hasta 14 soldados'],
  2: ['Tabernas y herrerías', 'Arqueros', 'Dos rutas de comercio', 'Convencer a pueblos libres y prestar oro a los reyes'],
  3: ['Almacenes', 'Mover hilos en las cortes: sobornos, feudos y guerras ajenas', 'Cuatro rutas de comercio', 'Torneos'],
  4: ['Bancos', 'Caballería', 'Gobernar tus tierras en persona'],
  5: ['Hasta 125 soldados y 6 rutas', 'Las casas reales ya te miran como igual… o como amenaza'],
  6: ['Golpes de palacio: convierte a un rey en tu títere', 'Hasta 180 soldados'],
  7: ['Hasta 250 soldados y 8 rutas'],
  8: ['Hasta 340 soldados y 9 rutas', 'Falta un solo peldaño'],
  9: ['Ya no pagas diezmo a nadie', 'Domina el mundo: conquista el 60 % de las tierras, o haz títeres a todos los reyes'],
};

export class UI {
  constructor(app) {
    this.app = app; this.view = app.view;
    this.v = null; this.sel = null; this.army = null; this.king = null; this.bid = null; this.mode = null; this.rt = null; this.queue = []; this.html = {}; this.down = false; this.overOn = false;
    document.addEventListener('click', (e) => { const b = e.target.closest('[data-a]'); if (b && !b.disabled) { snd('tap'); this.act(b.dataset.a); } });
    document.addEventListener('pointerdown', () => { this.down = true; }, true);
    for (const t of ['pointerup', 'pointercancel']) document.addEventListener(t, () => { setTimeout(() => { this.down = false; }, 30); }, true);
    this.touch();
  }
  get g() { return this.app.g; }
  set(id, h) { if (this.html[id] !== h) { this.html[id] = h; $(id).innerHTML = h; } }
  color(o) { return o === PLAYER ? COLORS.player : o === FREE ? COLORS.free : o === BANDIT ? '#ff8a78' : COLORS.kings[this.g.K(o).color]; }

  reset() { this.v = null; this.sel = this.army = this.king = this.bid = this.mode = this.rt = null; this.queue = []; this.html = {}; $('sheet').classList.remove('open'); this.closeOver(); $('toasts').innerHTML = ''; }

  // ---------- Toques en el mapa ----------
  touch() {
    const cv = $('gl'), P = new Map(); let moved = 0, start = null, lastT = 0, tapT = 0;
    const two = () => { const [a, b] = [...P.values()]; return { d: Math.hypot(a.x - b.x, a.y - b.y), x: (a.x + b.x) / 2, y: (a.y + b.y) / 2 }; };
    let pinch = null;
    cv.addEventListener('pointerdown', (e) => { try { cv.setPointerCapture(e.pointerId); } catch (x) { /* puntero sintético */ } P.set(e.pointerId, { x: e.clientX, y: e.clientY }); if (P.size === 1) { moved = 0; start = { x: e.clientX, y: e.clientY }; this.view.vel.x = this.view.vel.y = 0; lastT = performance.now(); } else pinch = two(); });
    cv.addEventListener('pointermove', (e) => {
      const p = P.get(e.pointerId); if (!p) return;
      const dx = e.clientX - p.x, dy = e.clientY - p.y; p.x = e.clientX; p.y = e.clientY;
      if (P.size === 1) { moved = Math.max(moved, Math.hypot(e.clientX - start.x, e.clientY - start.y)); if (moved > 9) { this.view.pan(dx, dy); const n = performance.now(), dt = Math.max(8, n - lastT) / 1000; lastT = n; this.view.vel.x = this.view.vel.x * 0.6 + (dx / dt) * 0.4; this.view.vel.y = this.view.vel.y * 0.6 + (dy / dt) * 0.4; } } else if (P.size === 2 && pinch) { const q = two(); moved = 99; this.view.zoomAt(q.x, q.y, q.d / pinch.d); this.view.pan(q.x - pinch.x, q.y - pinch.y); pinch = q; }
    });
    const up = (e) => {
      if (!P.delete(e.pointerId)) return; pinch = null;
      if (P.size === 1) { const q = [...P.values()][0]; start = { x: q.x, y: q.y }; moved = 99; return; }
      if (performance.now() - lastT > 90) this.view.vel.x = this.view.vel.y = 0;
      if (moved <= 9 && e.type === 'pointerup') { const n = performance.now(); if (n - tapT < 280 && !this.mode) { this.view.focus(...this.view.toWorld(e.clientX, e.clientY), Math.min(3, this.view.cam.z * 1.8)); tapT = 0; return; } tapT = n; this.tap(e.clientX, e.clientY); }
    };
    cv.addEventListener('pointerup', up); cv.addEventListener('pointercancel', up);
    cv.addEventListener('wheel', (e) => { e.preventDefault(); this.view.zoomAt(e.clientX, e.clientY, Math.exp(-e.deltaY * 0.0014)); }, { passive: false });
  }
  tap(x, y) {
    if (this.app.demo || !this.g) return;
    const h = this.view.pick(x, y); snd('tap');
    if (this.mode) { if (h && h.terr !== undefined) this.modeTap(h.terr); else if (h && h.army) this.modeTap(this.g.army(h.army).t); return; }
    if (!h) { this.close(); return; }
    if (h.army) { const a = this.g.army(h.army); if (a.o === PLAYER) { this.openArmy(a.id); return; } h.terr = a.t; }
    const b = this.g.battleAt(h.terr);
    if (b && (b.A === PLAYER || b.D === PLAYER)) { this.openBattle(b.id); return; }
    this.openT(h.terr);
  }
  modeTap(id) {
    const g = this.g, m = this.mode;
    if (m.k === 'route') {
      if (m.from === null) { m.from = id; this.routeTags(); this.refresh(true); return; }
      if (id === m.from) return;
      const e = g.estimate(m.from, id); if (!e) { this.toast('No hay camino seguro hasta allí.', 'aviso'); return; }
      this.rt = { a: m.from, b: id }; this.mode = null; this.tags = null; this.open('ruta'); return;
    }
    if (m.k === 'target') {
      const o = g.T(id).owner; if (o <= 0 || o === m.king) { this.toast('Toca un territorio de otro reino.', 'aviso'); return; }
      const r = g.incite(m.king, o, m.id); if (!r.ok) this.toast(r.msg, 'aviso'); this.mode = null; this.king = m.king; this.open('king');
    }
  }
  routeTags() {
    const g = this.g, m = this.mode; this.tags = {}; if (!m || m.from === null) return;
    const l = []; for (const t of g.s.T) { const e = g.estimate(m.from, t.id); if (e && e.rate > 0.03 && !g.s.routes.some((r) => (r.a === m.from && r.b === t.id) || (r.b === m.from && r.a === t.id))) l.push([t.id, e.rate]); }
    l.sort((a, b) => b[1] - a[1]); l.forEach(([id, r], i) => { this.tags[id] = { t: rate(r), hot: i < 3 }; });
  }

  // ---------- Panel ----------
  open(v) { this.v = v; if (v !== 'terr' && v !== 'battle' && v !== 'ruta') this.sel = null; if (v !== 'terr' && v !== 'army') this.army = null; this.mode = null; this.tags = null; $('sbody').scrollTop = 0; this.refresh(true); }
  close() { if (this.v === null && !this.mode) return false; this.v = null; this.sel = this.army = this.mode = this.rt = this.tags = null; this.refresh(true); return true; }
  openT(id, keepArmy) {
    const g = this.g, a = this.army !== null && g.army(this.army), T = g.T(id);
    if (a && (this.v === 'army' || keepArmy)) {
      const plain = (T.owner === PLAYER || id === g.s.home) && !g.camp(id);
      if (plain) { if (id !== a.t || a.pos) this.order(a.id, id, 'move'); return; }
    } else this.army = null;
    const keep = this.army; this.v = 'terr'; this.sel = id; this.army = keep; $('sbody').scrollTop = 0; this.refresh(true); this.center(id);
  }
  center(id) { requestAnimationFrame(() => { this.inset(); this.view.focusT(id); }); }
  inset() { const s = $('sheet'), land = innerWidth > innerHeight; this.view.inset.bottom = 62 + (this.v && !land ? s.offsetHeight : 0); this.view.inset.top = 130; }
  openArmy(id) { this.v = 'army'; this.army = id; this.sel = null; $('sbody').scrollTop = 0; this.refresh(true); }
  openBattle(id) { const b = this.g.s.battles.find((x) => x.id === id); if (!b) return; this.v = 'battle'; this.bid = id; this.sel = null; this.army = null; this.refresh(true); this.center(b.t); }
  order(id, t, intent) {
    const r = this.g.order(id, t, intent); if (!r.ok) { this.toast(r.msg, 'aviso'); return; }
    snd('drum'); this.toast((intent === 'attack' ? 'Tus tropas marchan contra ' : 'En marcha hacia ') + this.g.T(t).name + (r.days > 0.5 ? ': ' + days(r.days) + '.' : '.'), ''); this.close();
  }

  // Refresco: el marcador siempre; el panel solo si cambió y no hay un dedo encima
  refresh(force) {
    if (!this.g || this.app.demo) return;
    this.hud(); this.hint();
    if (this.down && !force) return;
    const s = $('sheet');
    if (!this.v) { s.classList.remove('open'); return; }
    const p = this['p_' + this.v](); if (!p) { this.v = null; s.classList.remove('open'); return; }
    this.set('shead', `${p.icon || ''}<div class="c"><h2>${p.t}</h2>${p.s ? `<p>${p.s}</p>` : ''}</div>${p.back ? `<button class="rb" data-a="${p.back}" aria-label="Volver"><svg width="20" height="20" viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><path d="M12 4 6 10l6 6"/></svg></button>` : ''}<button class="rb" data-a="close" aria-label="Cerrar">${icon('cerrar', 20)}</button>`);
    this.set('sbody', p.h); s.classList.add('open');
  }
  hud() {
    const g = this.g, p = g.s.p, e = g.economy(), nx = RANKS[p.rank + 1], ready = g.canClaim().ok;
    const prev = RANKS[p.rank].renown, pr = nx ? (p.renown - prev) / (nx.renown - prev) : 1;
    this.set('hud', `<div class="who"><button class="me ${ready ? 'ready' : ''}" data-a="tab:tu">${insignia(p.rank, 44)}<span class="c"><span class="t" style="display:block">${g.rankName()}</span>${ready ? '<b class="gold" style="font-size:15px">Título disponible</b>' : bar(Math.max(0.02, pr), 1)}</span></button>
<button class="rb ${this.app.paused ? 'on' : ''}" data-a="pause" aria-label="${this.app.paused ? 'Seguir' : 'Pausa'}">${icon(this.app.paused ? 'sigue' : 'pausa', 22)}</button><button class="rb" data-a="speed" aria-label="Velocidad"><b>${this.app.speed + 1}×</b></button></div>
<div class="stats"><button class="stat" data-a="tab:comercio"><b class="${p.gold < 0 ? 'neg' : ''}">${fmt(p.gold)}</b><span>oro ${rate(e.total)}</span></button><button class="stat" data-a="tab:tu"><b>${fmt(Math.floor(p.renown))}${nx ? `<small style="font-weight:500;font-size:14px">/${fmt(nx.renown)}</small>` : ''}</b><span>renombre</span></button><button class="stat" data-a="tab:ejercito"><b>${fmt(g.force())}</b><span>fuerza</span></button><button class="stat" data-a="tab:reinos"><b>${g.power().toFixed(g.power() < 10 ? 1 : 0).replace('.', ',')} %</b><span>poder</span></button></div>
<div class="date"><span>${g.dateText()}</span>${this.app.paused ? '<span class="p">En pausa</span>' : ''}</div>`);
    const pin = (on) => (on ? '<span class="pin"></span>' : '');
    const tab = (id, ic, n, on) => `<button data-a="tab:${id}" class="${this.v === id ? 'on' : ''}">${icon(ic, 26)}${n}${pin(on)}</button>`;
    this.set('nav', tab('tu', 'tu', 'Tú', ready) + tab('comercio', 'comercio', 'Comercio') + tab('ejercito', 'ejercito', 'Ejército', g.s.battles.some((b) => b.A === PLAYER || b.D === PLAYER)) + tab('reinos', 'corona', 'Reinos') + tab('cronica', 'cronica', 'Crónica'));
  }
  hint() {
    const g = this.g, m = this.mode; let h = '';
    if (m) {
      const t = m.k === 'route' ? (m.from === null ? ['¿Dónde empieza la ruta?', 'Toca un lugar del mapa.'] : ['Desde ' + g.T(m.from).name + ', ¿hasta dónde?', 'El número es tu ganancia por día.']) : ['¿Contra quién?', 'Toca un territorio del reino enemigo.'];
      h = `<div class="goal mode"><div class="c"><b>${t[0]}</b><span>${t[1]}</span></div>${m.k === 'route' && m.from !== null ? '<button class="btn" style="background:#24170322" data-a="rfrom">Otro origen</button>' : ''}<button class="rb" style="background:#24170322" data-a="close" aria-label="Cancelar">${icon('cerrar', 20)}</button></div>`;
    } else if (!this.v) {
      const b = g.s.battles.find((x) => x.A === PLAYER || x.D === PLAYER), q = STEPS[g.s.step];
      if (b) h = `<button class="goal" data-a="battle:${b.id}">${icon('ejercito', 30)}<div class="c"><b>Batalla en ${g.T(b.t).name}</b><span>Toca para elegir tu táctica.</span></div></button>`;
      else if (q) h = `<button class="goal" data-a="go:${q.go}">${icon('tu', 30)}<div class="c"><b>${q.t}</b><span>${q.d}</span></div></button>`;
    }
    this.set('hint', h);
  }
  tick() { // líneas y resaltados que dibuja el mapa
    const g = this.g, o = { sel: this.v === 'terr' || this.v === 'battle' ? this.sel : null, army: this.army, from: this.mode && this.mode.from !== undefined ? this.mode.from : null, tags: this.tags, lines: [], goalT: null };
    const key = [this.v, this.army, this.sel, this.rt && this.rt.a + '-' + this.rt.b, g.s.armies.length, Math.floor(g.s.day)].join();
    if (this._lk !== key) {
      this._lk = key; this._lines = [];
      const a = this.army !== null && g.army(this.army);
      if (a && a.path.length) this._lines.push({ pts: this.view.trace(a.t, a.path), c: 'white' });
      else if (this.v === 'terr' && this.sel !== null) { const b = this.pickArmy(this.sel); if (b && b.st === 'idle' && b.t !== this.sel && (this.army !== null || g.camp(this.sel) || g.hostile(this.sel))) { const p = g.path(b.t, this.sel); if (p) this._lines.push({ pts: this.view.trace(b.t, p), c: g.camp(this.sel) || g.hostile(this.sel) ? 'red' : 'white' }); } }
      if (this.v === 'ruta' && this.rt) { const p = g.tradePath(this.rt.a, this.rt.b); if (p) this._lines.push({ pts: this.view.trace(this.rt.a, p), c: 'white' }); }
    }
    o.lines = this._lines; const st = STEPS[g.s.step];
    if (!this.v && !this.mode && st) { if (st.go === 'home') o.goalT = g.s.home; if (st.go === 'bandidos') { const c = g.s.armies.find((x) => x.o === BANDIT); if (c) o.goalT = c.t; } }
    return o;
  }

  // ---------- Paneles ----------
  p_tu() {
    const g = this.g, p = g.s.p, c = g.canClaim(), nx = RANKS[p.rank + 1]; let h = '';
    if (nx) {
      const col = (n, list, ok) => `<div class="path ${ok ? 'ok' : ''}"><b class="h">${n}</b>${list.map((q) => `<div class="rq ${q.ok ? 'ok' : ''}"><span>${q.t}</span><span>${fmt(q.v)}/${fmt(q.max)}</span></div>`).join('')}</div>`;
      const nm = p.rank === 2 ? 'Mercader o Capitán' : nx.n;
      h += `<div class="sec"><h3>Siguiente título: ${nm}</h3><div class="rq ${c.fame ? 'ok' : ''}"><span>Renombre</span><span>${fmt(Math.floor(p.renown))}/${fmt(nx.renown)}</span></div><div class="rq ${c.gold ? 'ok' : ''}"><span>Pago por el título</span><span>${fmt(nx.fee)} de oro</span></div><p class="note" style="margin:8px 0">Además, cumple una de las dos rutas:</p><div class="two">${col('Por el oro', c.q.oro, c.oro)}${col('Por la espada', c.q.espada, c.espada)}</div><button class="btn wide ${c.ok ? 'main' : ''}" style="margin-top:12px" data-a="claim" ${c.ok ? '' : 'disabled'}>${c.ok ? 'Reclamar el título' : 'Aún no cumples los requisitos'}</button></div>`;
    } else {
      const L = g.lands().length, nd = Math.ceil(g.s.T.length * 0.6), ks = g.aliveKings();
      h += `<div class="sec"><h3>Domina el mundo</h3><div class="kv"><span>Emperador: tierras propias</span><span>${L}/${nd}</span></div>${bar(L, nd)}<div class="kv" style="margin-top:8px"><span>Titiritero: reyes bajo tus hilos</span><span>${g.puppets()}/${ks.length}</span></div>${bar(g.puppets(), Math.max(1, ks.length))}</div>`;
    }
    h += `<div class="sec"><h3>¿Qué hace tu punto?</h3>${AKEYS.filter((a) => a !== 'cosecha' || p.rank < 6).map((a) => { const q = ACTS[a], off = p.rank < q.rank; return `<button class="item pickable ${p.act === a ? 'on' : ''} ${off ? 'off' : ''}" ${off ? 'disabled' : ''} data-a="act:${a}"><i class="rd"></i><span class="c"><b>${q.n}${a === 'cortejar' && p.act === a ? ': ' + g.K(p.actK).short : ''}</b><span>${off ? 'Desde ' + RANKS[q.rank].n : q.d}</span></span></button>`; }).join('')}</div>`;
    const sc = g.sponsorCost();
    h += `<div class="sec"><h3>Tu fama</h3><div class="kv"><span>${p.honor < -25 ? 'Te temen' : p.honor > 25 ? 'Te quieren' : 'Aún no saben qué pensar de ti'}</span><span>honor ${p.honor > 0 ? '+' : ''}${fmt(p.honor)}</span></div><p class="note">${p.honor < -10 ? 'Tus tierras se rebelan más.' : p.honor > 10 ? 'Tus tierras están más tranquilas y es más fácil convencer a otras.' : 'Tus decisiones lo cambiarán.'}</p><button class="btn wide" style="margin-top:10px" data-a="sponsor" ${p.gold < sc ? 'disabled' : ''}>Pagar una fiesta en tu aldea<small>${fmt(sc)} de oro, +${Math.round(3 + p.rank * 2.5)} renombre</small></button></div>`;
    if (g.lands().length) h += `<div class="sec"><h3>Impuestos en tus tierras</h3><div class="seg">${TAXES.map((t, i) => `<button class="${p.tax === i ? 'on' : ''}" data-a="tax:${i}">${t.n}</button>`).join('')}</div><p class="note" style="margin-top:7px">${['Menos oro, gente contenta.', 'Ni te aman ni se rebelan.', 'Más oro, pero crece el descontento.'][p.tax]}</p></div>`;
    h += `<div class="sec"><h3>La escalera</h3><div class="ladder">${RANKS.map((r, i) => insignia(i, 29, i <= p.rank ? 'got' : '')).join('')}</div><p class="note" style="margin-top:6px">${RANKS.map((r, i) => (i === p.rank ? `<b class="gold">${g.rankName(i)}</b>` : r.n)).join(', ')}.</p></div>`;
    return { t: g.rankName(), s: RANKS[p.rank][p.sword && p.rank === 3 ? 'altSub' : 'sub'], icon: insignia(p.rank, 54), h };
  }
  p_comercio() {
    const g = this.g, e = g.economy(), row = (n, v) => (Math.abs(v) < 0.05 ? '' : `<div class="kv"><span>${n}</span><span class="${v < 0 ? 'neg' : ''}">${rate(v)}</span></div>`);
    const rc = g.routeCost(), full = g.s.routes.length >= g.routeCap();
    let h = `<div class="sec"><div style="display:flex;justify-content:space-between;align-items:baseline"><h3>Rutas</h3><span class="note">${g.s.routes.length} de ${g.routeCap()}</span></div>`;
    for (const r of g.s.routes) {
      const up = g.upgradeCost(r), A = g.T(r.a).name, B = g.T(r.b).name, low = r.lvl + 1 > g.s.p.rank;
      h += `<div class="item" style="flex-wrap:wrap"><button class="c" data-a="see:${r.id}"><b>${A} – ${B}</b><span>${CARTS[r.lvl].n}${r.good ? ' con ' + GOODS[r.good].n.toLowerCase() : ' vacía'}. ${r.blocked ? '<b class="neg" style="display:inline">Cortada por la guerra</b>' : `<b class="gold" style="display:inline">${rate(r.rate)}</b> al día`}</span></button><span class="btns" style="width:100%">${up ? `<button class="btn" data-a="up:${r.id}" ${g.s.p.gold < up || low ? 'disabled' : ''}><span>${CARTS[r.lvl + 1].n}<small>${low ? 'Desde ' + RANKS[r.lvl + 1].n : fmt(up) + ' de oro'}</small></span></button>` : ''}<button class="btn" data-a="guard:${r.id}"><span>${r.guard ? 'Quitar escolta' : 'Poner escolta'}<small>${r.guard ? 'Rinde 12 % menos' : 'Evita asaltos'}</small></span></button><button class="btn" data-a="closer:${r.id}">Cerrar</button></span></div>`;
    }
    if (!g.s.routes.length) h += '<p class="note">Una ruta lleva lo que sobra en un lugar a donde falta. Tu mula va y viene sola.</p>';
    h += `<button class="btn wide ${full || g.s.p.gold < rc ? '' : 'main'}" style="margin-top:10px" data-a="newroute" ${full || g.s.p.gold < rc ? 'disabled' : ''}>${full ? 'Sube de rango para abrir más rutas' : 'Abrir ruta<small>' + (g.s.p.gold < rc ? 'Te faltan ' + fmt(Math.ceil(rc - g.s.p.gold)) + ' de oro' : fmt(rc) + ' de oro') + '</small>'}</button></div>`;
    h += `<div class="sec"><h3>Cuentas de cada día</h3>${row('Negocios', e.biz)}${row('Rutas (promedio)', e.routes)}${row('Impuestos de tus tierras', e.lands)}${row('Tributo de reinos títere', e.tribute)}${row(ACTS[g.s.p.act].n, e.act)}${row('Paga de soldados', -e.upkeep)}${row(g.s.p.liege ? 'Diezmo a ' + g.K(g.s.p.liege).name : '', -e.tithe)}<div class="kv sum"><span>Total</span><span class="${e.total < 0 ? 'neg' : 'gold'}">${rate(e.total)}</span></div></div>`;
    const towns = g.s.T.filter((t) => g.bizIn(t)).sort((a, b) => g.bizIn(b) - g.bizIn(a));
    h += `<div class="sec"><h3>Negocios</h3>${towns.length ? towns.map((t) => `<button class="item" data-a="terr:${t.id}">${dot(this.color(t.owner))}<span class="c"><b>${t.name}</b><span>${BKEYS.filter((b) => t.biz[b]).map((b) => plural(t.biz[b], BIZ[b].n.toLowerCase(), b === 'taller' ? 'talleres' : b === 'almacen' ? 'almacenes' : BIZ[b].n.toLowerCase() + 's')).join(', ')}</span></span></button>`).join('') : ''}<p class="note" style="margin-top:6px">Toca un lugar del mapa para comprar negocios allí. En cada pueblo verás tus negocios como puntos dorados.</p></div>`;
    return { t: 'Comercio', s: 'Quien mueve el oro mueve a los reyes', h };
  }
  p_ruta() {
    const g = this.g, r = this.rt; if (!r) return null; const e = g.estimate(r.a, r.b); if (!e) return null;
    const A = g.T(r.a), B = g.T(r.b), c = g.routeCost(), k = B.owner > 0 ? g.K(B.owner) : null, line = (x, y, q) => `<div class="kv"><span>${x} a ${y}</span><span>${q ? GOODS[q.g].n + ' ' + rate(q.pr) : 'vuelve vacía'}</span></div>`;
    return { t: A.name + ' – ' + B.name, s: 'Viaje de ida y vuelta: ' + days(e.days), h: `${line(A.name, B.name, e.go)}${line(B.name, A.name, e.back)}${k && k.tariff > 0.005 ? `<div class="kv"><span>Arancel de ${k.short}</span><span>${Math.round(k.tariff * 100)} %</span></div>` : ''}<div class="kv sum"><span>Ganancia por día</span><span class="gold">${rate(e.rate)}</span></div><button class="btn main wide" style="margin-top:12px" data-a="openroute" ${g.s.p.gold < c ? 'disabled' : ''}>Enviar la mula<small>${g.s.p.gold < c ? 'Te faltan ' + fmt(Math.ceil(c - g.s.p.gold)) + ' de oro' : fmt(c) + ' de oro'}</small></button><button class="btn wide" style="margin-top:8px" data-a="newroute">Elegir otro destino</button>` };
  }
  comp(u) { const l = UKEYS.filter((k) => Math.round(u[k]) > 0).map((k) => fmt(Math.round(u[k])) + ' ' + (Math.round(u[k]) === 1 ? { m: 'miliciano', l: 'lancero', a: 'arquero', c: 'jinete' }[k] : UNITS[k].pl)); return l.length ? l.join(', ') : 'nadie'; }
  p_ejercito() {
    const g = this.g, p = g.s.p, tot = Math.floor(units(g.troops())), q = g.queued(), cap = g.cap(), room = cap - tot - q;
    let h = '';
    for (const b of g.s.battles) if (b.A === PLAYER || b.D === PLAYER) h += `<button class="btn war wide" style="margin-bottom:8px" data-a="battle:${b.id}">Batalla en ${g.T(b.t).name}</button>`;
    h += `<div class="sec"><div style="display:flex;justify-content:space-between;align-items:baseline"><h3>Reclutar en ${g.T(p.muster).name}</h3><span class="note">${tot + q} de ${cap}</span></div>${bar(tot + q, cap)}`;
    for (const k of UKEYS) {
      const U = UNITS[k], lock = p.rank < U.rank, c = g.unitCost(k), b = (n) => `<button class="btn" style="min-width:0;flex:1 1 0;padding:6px 4px" data-a="rec:${k}:${n}" ${p.gold < c * Math.min(n, room) || room < 1 || p.gold < c ? 'disabled' : ''}>+${n}</button>`;
      h += `<div class="item" style="flex-wrap:wrap"><span class="c"><b>${U.n} ${lock ? '' : `<span class="gold" style="display:inline;font-size:16px">${c} de oro</span>`}</b><span>${lock ? 'Desde ' + RANKS[U.rank].n : U.d}</span></span>${lock ? '' : `<span style="display:flex;gap:6px;width:156px">${b(1)}${b(5)}${b(10)}</span>`}</div>`;
    }
    if (q) h += `<p class="note">En camino: ${g.s.queue.map((x) => fmt(x.n) + ' ' + UNITS[x.k].pl).join(', ')}.</p>`;
    if (room < 1) h += '<p class="note">Sube de rango o toma tierras para mandar a más soldados.</p>';
    h += '</div><div class="sec"><h3>Tus ejércitos</h3>';
    const A = g.myArmies().filter((a) => units(a.u) >= 1);
    h += A.length ? A.map((a) => `<button class="item" data-a="army:${a.id}">${dot(COLORS.player)}<span class="c"><b>${plural(Math.ceil(units(a.u)), 'soldado', 'soldados')} ${a.st === 'move' ? 'hacia ' + g.T(a.path[a.path.length - 1]).name : a.st === 'battle' ? 'luchando en ' + g.T(a.t).name : 'en ' + g.T(a.t).name}</b><span>${this.comp(a.u)}</span></span></button>`).join('') : '<p class="note">Aún no tienes soldados.</p>';
    h += `</div><div class="sec"><h3>Entrenamiento</h3>${bar(p.train, 100)}<p class="note" style="margin-top:6px">Tus tropas golpean ${Math.round((g.trainMult() - 1) * 100)} % más fuerte. ${p.act === 'entrenar' ? 'Las estás entrenando.' : 'Baja poco a poco si no las entrenas (en Tú).'}</p></div><div class="sec"><h3>Quién vence a quién</h3><p class="note">Los lanceros frenan a la caballería, la caballería arrolla a los arqueros y los arqueros castigan a los lanceros.</p></div>`;
    return { t: 'Ejército', s: 'Fuerza ' + fmt(g.force()), h };
  }
  p_army() {
    const g = this.g, a = g.army(this.army); if (!a || units(a.u) < 0.5) return null;
    if (a.st === 'battle') { const b = g.s.battles.find((x) => x.a.includes(a.id) || x.d.includes(a.id)); if (b) { this.v = 'battle'; this.bid = b.id; return this.p_battle(); } }
    const mv = a.st === 'move', more = g.myArmies().some((x) => x !== a && x.t === a.t && x.st === 'idle') && !mv;
    return { t: plural(Math.ceil(units(a.u)), 'soldado', 'soldados'), s: mv ? 'Marchando hacia ' + g.T(a.path[a.path.length - 1]).name : 'En ' + g.T(a.t).name, icon: `<span style="color:var(--gold)">${icon('ejercito', 34)}</span>`,
      h: `<p>${this.comp(a.u)}.</p><p class="gold" style="font-weight:700;margin:8px 0 12px">Toca un lugar del mapa para enviarlos.</p>${mv ? '' : `<div class="btns"><button class="btn" data-a="split:${a.id}" ${units(a.u) < 2 ? 'disabled' : ''}>Dividir</button>${more ? `<button class="btn" data-a="merge:${a.id}">Unir</button>` : ''}<button class="btn" data-a="disband:${a.id}">Licenciar</button></div>`}` };
  }
  pickArmy(t) {
    const g = this.g; if (this.army !== null) { const a = g.army(this.army); if (a && units(a.u) >= 1) return a; }
    const l = g.myArmies().filter((a) => a.st === 'idle' && units(a.u) >= 1); if (!l.length) return null;
    return l.sort((x, y) => units(y.u) / (300 + g.dist(y.t, t)) - units(x.u) / (300 + g.dist(x.t, t)))[0];
  }
  p_terr() {
    const g = this.g, T = g.T(this.sel), p = g.s.p, S = KINDS[T.kind], id = T.id, K = T.owner > 0 ? g.K(T.owner) : null, camp = g.camp(id), mine = T.owner === PLAYER, home = id === g.s.home;
    const war = K && g.atWar(PLAYER, K.id), a = this.pickArmy(id), here = a && a.t === id && !a.pos; let h = '<div class="sec">';
    const dd = a && !here ? g.path(a.t, id) : null, eta = dd ? ', a ' + days(g.marchDays(a.t, dd)) : '';
    if (camp) { const n = Math.ceil(units(camp.u)), f = a && g.forecast(a.u, id, true); h += `<div class="item"><span class="c"><b class="neg">${plural(n, 'bandido', 'bandidos')} en la zona</b><span>${f ? f.label + (f.win ? `, perderías ${f.loss} de ${Math.ceil(units(a.u))}${eta}` : `, vas con ${Math.ceil(units(a.u))}${eta}`) : 'Recluta soldados en Ejército para cazarlos.'}</span></span><button class="btn war" data-a="hunt:${id}" ${a ? '' : 'disabled'}>Cazar</button></div>`; }
    if (!mine) {
      const f = a && g.forecast(a.u, id);
      if (!(home && !war)) {
        const atk = K && !war ? `<button class="btn" data-a="king:${K.id}">En paz</button>` : `<button class="btn war" data-a="attack:${id}" ${a ? '' : 'disabled'}>Atacar</button>`;
        if (!(K && K.puppet)) h += `<div class="item"><span class="c"><b>${plural(Math.ceil(units(T.gar)), 'defensor', 'defensores')}${T.wall ? ', muralla ' + T.wall : ''}</b><span>${K && !war ? 'Para atacar, declara la guerra a ' + K.short + '.' : f ? f.label + (f.win ? `, perderías ${f.loss} de ${Math.ceil(units(a.u))}${eta}` : `, vas con ${Math.ceil(units(a.u))}${eta}`) : 'No tienes tropas listas.'}</span></span>${atk}</div>`;
      }
      if (T.owner === FREE) { const q = g.persuadeInfo(T); h += `<div class="item"><span class="c"><b>Convencer de unirse a ti</b><span>${q.why || 'Sin batalla: pagas y juran lealtad.'}</span></span><button class="btn" data-a="persuade:${id}" ${q.why ? 'disabled' : ''}>${fmt(q.gold)}</button></div>`; }
    } else {
      h += `<div class="kv"><span>Impuestos</span><span class="gold">${rate(g.taxOf(T))} al día</span></div><div class="kv"><span>Defensa</span><span>${plural(Math.ceil(units(T.gar)), 'soldado', 'soldados')}, ${T.wall ? 'muralla ' + T.wall : 'sin muralla'}</span></div><div class="kv"><span>Descontento</span><span class="${T.unrest > 55 ? 'neg' : ''}">${T.unrest > 70 ? 'A punto de rebelarse' : T.unrest > 45 ? 'Alto' : T.unrest > 18 ? 'Medio' : 'Bajo'}</span></div>${bar(T.unrest, 100, T.unrest > 55 ? 'var(--bad)' : 'var(--gold)')}`;
      const wc = g.wallCost(T), so = g.sootheCost(T);
      h += `<div class="btns" style="margin-top:11px"><button class="btn" data-a="fort:${id}" ${T.wall >= 4 || p.gold < wc ? 'disabled' : ''}><span>Reforzar muralla<small>${T.wall >= 4 ? 'Completa' : fmt(wc) + ' de oro'}</small></span></button><button class="btn" data-a="soothe:${id}" ${T.unrest < 5 || p.gold < so ? 'disabled' : ''}><span>Calmar al pueblo<small>${fmt(so)} de oro</small></span></button></div>`;
    }
    const canGo = a && !here && (!K || !war), cu = (mine || home) && p.muster !== id;
    if (canGo || cu) h += `<div class="btns" style="margin-top:9px">${canGo ? `<button class="btn" data-a="move:${id}"><span>Enviar ${Math.ceil(units(a.u))} aquí<small>${days(g.marchDays(a.t, dd || []))}</small></span></button>` : ''}${cu ? `<button class="btn" data-a="muster:${id}"><span>Reclutar aquí<small>Nuevo cuartel</small></span></button>` : ''}</div>`;
    h += '</div>';
    const used = g.bizIn(T);
    h += `<div class="sec"><div style="display:flex;justify-content:space-between;align-items:baseline"><h3>Negocios</h3><span class="note">${used} de ${S.slots}</span></div>${war ? '<p class="note">Este reino está en guerra contigo: tus negocios aquí no rinden.</p>' : ''}${used >= S.slots ? '<p class="note">No queda sitio para más.</p>' : ''}${BKEYS.map((b) => { const B = BIZ[b], c = g.canBiz(T, b), n = T.biz[b] || 0, cost = g.bizCost(b); if ((p.rank + 1 < B.rank || used >= S.slots) && !n) return ''; if (used >= S.slots) return `<div class="kv"><span>${B.n} ×${n}</span><span>${rate(B.y * n * (mine ? 1.25 : 1))} al día</span></div>`; return `<div class="item"><span class="c"><b>${B.n}${n ? ` <span class="gold" style="display:inline">×${n}</span>` : ''}</b><span>${rate(B.y * (mine ? 1.25 : 1))} al día. ${B.d}</span></span><button class="btn" data-a="buy:${id}:${b}" ${c.ok ? '' : 'disabled'}>${c.ok || /^Te faltan/.test(c.msg) ? fmt(cost) : `<small>${c.msg}</small>`}</button></div>`; }).join('')}</div>`;
    h += `<div class="sec"><h3>Mercado</h3><div class="kv"><span>Le sobra</span><span>${T.prod.map((x) => GOODS[x].n).join(', ')}</span></div><div class="kv"><span>Le falta</span><span>${T.want.map((x) => GOODS[x].n).join(', ')}</span></div>${war ? '' : `<button class="btn wide" style="margin-top:9px" data-a="routefrom:${id}" ${g.s.routes.length >= g.routeCap() ? 'disabled' : ''}>${g.s.routes.length >= g.routeCap() ? 'No puedes abrir más rutas aún' : 'Abrir ruta desde aquí'}</button>`}</div>`;
    return { t: T.name, s: `${dot(this.color(T.owner))}${S.n}${home ? ' donde naciste' : ''}, ${T.owner === PLAYER ? 'tuya' : T.owner === FREE ? 'libre' : K.name}${K && K.puppet ? ' (títere)' : ''}`, h };
  }
  p_battle() {
    const g = this.g, b = g.s.battles.find((x) => x.id === this.bid); if (!b) return null; this.sel = b.t;
    const att = b.A === PLAYER, me = g.side(b, att ? 'a' : 'd'), foe = g.side(b, att ? 'd' : 'a'), fo = att ? b.D : b.A, my = att ? b.tA : b.tD, his = att ? b.tD : b.tA, n = Math.ceil(units(me)), m = Math.ceil(units(foe)), ed = Game.edgeOf(my, his), fc = this.color(fo);
    return { t: 'Batalla en ' + g.T(b.t).name, s: b.kind === 'hunt' ? 'Contra bandidos' : att ? 'Atacas' + (b.wallN ? ' una muralla de nivel ' + b.wallN : '') : 'Defiendes' + (b.wallN ? ' tras la muralla' : ''), h: `<div class="vs"><div><div class="n gold">${n}</div><p>${this.comp(me)}</p></div><span class="note">contra</span><div><div class="n" style="color:${fc}">${m}</div><p>${this.comp(foe)}</p></div></div><div class="split"><i style="width:${(n / Math.max(1, n + m)) * 100}%;background:var(--gold)"></i><i style="flex:1;background:${fc}"></i></div>
<p style="margin-bottom:10px">El enemigo elige <b>${TACTICS[his].n}</b>. <b class="${ed > 1 ? 'pos' : ed < 1 ? 'neg' : ''}">${ed > 1 ? 'Tu táctica le gana.' : ed < 1 ? 'Su táctica te gana.' : 'Nadie tiene ventaja.'}</b></p><div class="tac">${TKEYS.map((k) => `<button class="btn ${my === k ? 'main' : ''}" data-a="tactic:${k}">${icon(k, 28)}<span>${TACTICS[k].n}<small>${TACTICS[k].d}</small></span></button>`).join('')}</div><button class="btn wide" style="margin-top:9px" data-a="withdraw">Retirada</button>` };
  }
  p_reinos() {
    const g = this.g; let h = '<div class="sec">';
    for (const k of g.aliveKings()) { const st = k.puppet ? 'Tu títere' : g.atWar(PLAYER, k.id) ? 'En guerra contigo' : g.s.p.liege === k.id ? 'Tu señor' : k.rel > 40 ? 'Te aprecia' : k.rel < -40 ? 'Te odia' : 'En paz'; h += `<button class="item" data-a="king:${k.id}"><i class="dot" style="--c:${this.color(k.id)};width:20px;height:20px;margin:0 2px 0 0"></i><span class="c"><b>${k.name}</b><span>${st}, ${plural(g.lands(k.id).length, 'tierra', 'tierras')}, fuerza ${fmt(g.kingStrength(k.id))}</span>${bar(k.puppet ? 100 : k.inf, 100, this.color(k.id))}</span><b>${k.puppet ? 100 : Math.floor(k.inf)}</b></button>`; }
    for (const k of g.s.K) if (k && !k.alive) h += `<p class="note">${k.name} ya no existe.</p>`;
    h += `</div><p class="note" style="margin-top:12px">El número es tu influencia: crece con negocios, rutas, regalos y préstamos. Con 80 puedes dar un golpe de palacio.</p>`;
    const L = g.lands(); if (L.length) h += `<div class="sec"><h3>Tus tierras</h3>${L.map((t) => `<button class="item" data-a="terr:${t.id}">${dot(COLORS.player)}<span class="c"><b>${t.name}</b><span>${KINDS[t.kind].n}, ${rate(g.taxOf(t))} al día${t.unrest > 45 ? ', <b class="neg" style="display:inline">descontento</b>' : ''}</span></span></button>`).join('')}</div>`;
    return { t: 'Reinos', s: 'Controlas el ' + g.power().toFixed(1).replace('.', ',') + ' % del mundo', h };
  }
  p_king() {
    const g = this.g, k = g.K(this.king); if (!k || !k.alive) return null; const war = g.atWar(PLAYER, k.id), c = this.color(k.id), foes = g.aliveKings().filter((q) => g.atWar(k.id, q.id)).map((q) => q.short), L = g.strings(k.id);
    let h = `<div class="sec"><div class="kv"><span>Tu influencia</span><span>${k.puppet ? 100 : Math.floor(k.inf)}</span></div>${bar(k.puppet ? 100 : k.inf, 100, c)}<div class="kv" style="margin-top:6px"><span>Relación contigo</span><span class="${k.rel < -20 ? 'neg' : k.rel > 20 ? 'pos' : ''}">${k.rel > 60 ? 'Muy buena' : k.rel > 20 ? 'Buena' : k.rel > -20 ? 'Normal' : k.rel > -60 ? 'Mala' : 'Pésima'}</span></div><div class="kv"><span>Tierras y fuerza</span><span>${g.lands(k.id).length} y ${fmt(g.kingStrength(k.id))}</span></div>${foes.length ? `<div class="kv"><span>En guerra con</span><span>${foes.join(', ')}</span></div>` : ''}${k.debt > 0 ? `<div class="kv"><span>Te debe</span><span class="gold">${fmt(k.debt)}</span></div>` : ''}<p class="note" style="margin-top:5px">${MOODS[k.mood].n}. ${MOODS[k.mood].d}</p></div>`;
    const it = (q) => `<div class="item"><span class="c"><b>${q.n}</b><span>${q.why || q.d}</span></span><button class="btn" data-a="string:${q.id}" ${q.why ? 'disabled' : ''}>${q.gold ? fmt(q.gold) : ''}${q.gold && q.inf ? '<br>' : ''}${q.inf ? `<small>${q.inf} infl.</small>` : ''}${!q.gold && !q.inf ? 'Hacer' : ''}</button></div>`;
    h += `<div class="sec"><h3>Con oro</h3>${L.filter((q) => q.group === 'oro').map(it).join('')}</div>`;
    const s = L.filter((q) => q.group === 'hilo'); if (s.length) h += `<div class="sec"><h3>Con influencia</h3>${s.map(it).join('')}</div>`;
    if (!k.puppet) {
      h += '<div class="sec"><h3>Con la espada</h3>';
      if (war) { const pc = g.peaceCost(k.id); h += `<div class="btns"><button class="btn" data-a="sue:${k.id}"><span>Pedir la paz<small>${pc ? fmt(pc) + ' de oro' : 'La aceptarían ya'}</small></span></button><button class="btn" data-a="vassal:${k.id}"><span>Exigir vasallaje<small>Si está casi vencido</small></span></button></div>`; }
      else { const tr = g.truceLeft(PLAYER, k.id); h += `<button class="btn war wide" data-a="declare:${k.id}">Declarar la guerra${g.s.p.liege === k.id ? '<small>Es tu señor: serás un rebelde</small>' : tr ? `<small>Romperías una tregua de ${days(tr)}</small>` : ''}</button>`; }
      h += '</div>';
    }
    return { t: k.name, s: k.puppet ? 'Tu títere' : war ? 'En guerra contigo' : g.s.p.liege === k.id ? 'Tu señor' : 'En paz contigo', icon: `<i class="dot" style="--c:${c};width:34px;height:34px;margin:0"></i>`, back: 'tab:reinos', h };
  }
  p_cronica() {
    const g = this.g, H = g.s.hist.slice(-48), mx = Math.max(5, ...H), st = g.s.stats, cf = this.app.cfg, tg = (id, n) => `<button class="toggle ${cf[id] ? 'on' : ''}" data-a="cfg:${id}" role="switch" aria-checked="${!!cf[id]}">${n}<i></i></button>`;
    let h = ''; if (H.length > 2) h += `<div class="sec"><h3>Tu poder en el mundo</h3><div class="hist">${H.map((v) => `<i style="height:${Math.max(6, (v / mx) * 100)}%"></i>`).join('')}</div><p class="note">Hoy ${H[H.length - 1].toFixed(1).replace('.', ',')} %. Batallas ganadas: ${st.won}. Viajes de comercio: ${st.trips}. Decisiones: ${st.decisions}.</p></div>`;
    h += `<div class="sec">${g.s.log.slice(0, 45).map((l) => `<div class="logl ${l.c}"><span>día ${l.d}</span><p>${l.t}</p></div>`).join('')}</div><div class="sec"><h3>Ajustes</h3>${tg('sound', 'Sonido')}${tg('vib', 'Vibración')}${tg('eco', 'Ahorrar batería')}<button class="btn wide" style="margin-top:8px" data-a="menu">Guardar y salir al menú</button></div>`;
    return { t: 'Crónica', s: 'Lo que se contará de ti', h };
  }

  // ---------- Acciones ----------
  act(s) {
    const [a, x, y] = s.split(':'), g = this.g, n = +x, app = this.app;
    const say = (r, ok) => { if (r && !r.ok) this.toast(r.msg, 'aviso'); else if (ok) this.toast(ok); this.refresh(true); return r && r.ok; };
    switch (a) {
      case 'close': this.close(); break;
      case 'tab': if (this.v === x && !this.mode) this.close(); else this.open(x); break;
      case 'pause': app.paused = !app.paused; this.refresh(true); break;
      case 'speed': app.speed = (app.speed + 1) % 3; app.paused = false; this.refresh(true); break;
      case 'go': if (x === 'home') this.openT(g.s.home); else if (x === 'bandidos') { const c = g.s.armies.find((q) => q.o === BANDIT); if (c) this.openT(c.t); else this.toast('Los bandidos aparecerán pronto. Recluta mientras tanto.'); } else this.open(x); break;
      case 'claim': { const r = g.claim(); if (r.ok) this.close(); else this.toast(r.msg, 'aviso'); app.drain(); break; }
      case 'act': if (x === 'cortejar') { this.askKing(); break; } say(g.setAct(x)); break;
      case 'court': this.closeOver(); say(g.setAct('cortejar', n)); break;
      case 'tax': say(g.setTax(n)); break;
      case 'sponsor': say(g.sponsor()); break;
      case 'terr': this.army = null; this.openT(n); break;
      case 'king': this.king = n; this.open('king'); { const c = g.geo.cells[g.K(n).cap]; requestAnimationFrame(() => { this.inset(); this.view.focus(c.x, c.y, 0.6); }); } break;
      case 'buy': say(g.buyBiz(n, y)); break;
      case 'newroute': this.open(null); this.mode = { k: 'route', from: this.rt ? this.rt.a : g.s.home }; this.rt = null; this.routeTags(); this.view.focusT(this.mode.from, 0.62); this.refresh(true); break;
      case 'routefrom': this.open(null); this.mode = { k: 'route', from: n }; this.routeTags(); this.view.focusT(n, 0.62); this.refresh(true); break;
      case 'rfrom': this.mode.from = null; this.tags = null; this.refresh(true); break;
      case 'openroute': { const r = g.openRoute(this.rt.a, this.rt.b); if (say(r, 'Tu mula sale hacia ' + g.T(this.rt.b).name + '.')) { this.rt = null; this.close(); } break; }
      case 'see': { const r = g.s.routes.find((q) => q.id === n); if (r) { this.close(); this.inset(); const p = g.routePos(r); this.view.focus(p[0], p[1], 0.9); } break; }
      case 'up': say(g.upgradeRoute(n)); break;
      case 'guard': say(g.toggleGuard(n)); break;
      case 'closer': this.confirm('¿Cerrar la ruta?', 'Pierdes la mula o los carros que lleva.', 'Cerrar ruta', () => { g.closeRoute(n); this.refresh(true); }); break;
      case 'rec': say(g.recruit(x, +y)); break;
      case 'army': { const q = g.army(n); if (q) { this.openArmy(n); const p = this.view.armyAt(q); requestAnimationFrame(() => { this.inset(); this.view.focus(p[0], p[1]); }); } break; }
      case 'split': { const r = g.split(n); if (say(r)) this.openArmy(r.a.id); break; }
      case 'merge': say(g.merge(n)); break;
      case 'disband': this.confirm('¿Licenciar a estos soldados?', 'Vuelven a casa y dejas de pagarles.', 'Licenciar', () => { g.disband(n); this.close(); }); break;
      case 'hunt': case 'attack': case 'move': { const q = this.pickArmy(n); if (q) this.order(q.id, n, a); break; }
      case 'persuade': say(g.persuade(n)); break;
      case 'fort': say(g.fortify(n)); break;
      case 'soothe': say(g.soothe(n)); break;
      case 'muster': say(g.setMuster(n), 'Ahora reclutas en ' + g.T(n).name + '.'); break;
      case 'battle': this.openBattle(n); break;
      case 'tactic': say(g.setTactic(this.bid, x)); break;
      case 'withdraw': say(g.withdraw(this.bid), 'Retirada.'); this.close(); break;
      case 'string': { const q = g.strings(this.king).find((z) => z.id === x); if (q.target) { const k = this.king; this.open(null); this.mode = { k: 'target', king: k, id: x }; this.inset(); this.view.overview(); this.refresh(true); } else say(q.run()); app.drain(); break; }
      case 'declare': { const k = g.K(n), lg = g.s.p.liege === n; this.confirm('¿Guerra contra ' + k.short + '?', (lg ? 'Romperás tu juramento y te llamarán rebelde. ' : '') + `Su fuerza es ${fmt(g.kingStrength(n))}; la tuya, ${fmt(g.force())}. Tus negocios allí dejarán de rendir.`, 'Declarar la guerra', () => { g.declareWar(n); this.refresh(true); }, true); break; }
      case 'sue': say(g.sue(n)); break;
      case 'vassal': say(g.vassalOffer(n)); break;
      case 'cfg': app.setCfg(x, !app.cfg[x]); this.refresh(true); break;
      case 'menu': app.toMenu(); break;
      case 'choose': this.choose(n); break;
      case 'next': this.nextOver(); break;
      case 'yes': { const f = this.yes; this.closeOver(); if (f) f(); break; }
      case 'no': this.closeOver(); break;
      case 'worlds': this.worlds(); break;
      case 'start': app.start(x); break;
      case 'load': app.resume(x); break;
      case 'world': if (app.peek(x)) this.again(x); else app.start(x); break;
      case 'continue': app.resume(); break;
      case 'home': this.menu(); break;
      case 'intro': this.introNext(); break;
    }
  }
  toast(t, c = '', at) {
    const w = $('toasts'); if ([...w.children].some((e) => e.dataset.t === t)) return;
    const d = document.createElement('div'); d.className = 'toast ' + c; d.dataset.t = t; d.innerHTML = '<i class="dot"></i><span></span>'; d.lastChild.textContent = t;
    if (at !== undefined) d.onclick = () => { this.inset(); this.view.focusT(at); };
    w.appendChild(d); while (w.children.length > 3) w.firstChild.remove();
    setTimeout(() => { d.classList.add('out'); setTimeout(() => d.remove(), 320); }, 3600);
  }

  // ---------- Ventanas ----------
  over(h, cls = '') { const o = $('over'); o.className = 'on ' + cls; o.innerHTML = h; o.scrollTop = 0; this.overOn = true; }
  closeOver() { const o = $('over'); o.className = ''; o.innerHTML = ''; this.overOn = false; this.overKind = null; }
  confirm(t, p, yes, f, war) { this.yes = f; this.overKind = 'confirm'; this.over(`<div class="card"><h2>${t}</h2><p>${p}</p><div class="ops"><button class="btn ${war ? 'war' : 'main'}" data-a="yes">${yes}</button><button class="btn" data-a="no">Cancelar</button></div></div>`); }
  askKing() { const g = this.g; this.overKind = 'confirm'; this.over(`<div class="card"><h2>¿Qué corte frecuentas?</h2><p>Ganas influencia allí cada día.</p><div class="ops">${g.aliveKings().filter((k) => !k.puppet).map((k) => `<button class="op" data-a="court:${k.id}"><i class="dot" style="--c:${this.color(k.id)};width:20px;height:20px;margin:0"></i><span class="c"><b>${k.name}</b><span>Influencia ${Math.floor(k.inf)}</span></span></button>`).join('')}<button class="btn" data-a="no">Cancelar</button></div></div>`); }
  // Cola: subidas de rango primero, luego decisiones
  pump() {
    if (this.overOn || this.app.demo) return;
    if (this.queue.length) { const f = this.queue.shift(); f(); return; }
    const q = this.g.question(); if (!q) return;
    this.overKind = 'event'; snd('ask');
    if (q.id === 'conquista') { this.inset(); this.view.focusT(this.g.s.pend[0].ctx.t); }
    this.over(`<div class="card"><div class="pic">${icon(q.icon, 62)}</div><h2>${q.title}</h2><p>${q.text}</p><div class="ops">${q.opts.map((o, i) => `<button class="op" data-a="choose:${i}" ${o.ok ? '' : 'disabled'}><span class="c"><b>${o.t}</b>${o.h ? `<span>${o.h}</span>` : ''}</span>${o.cost ? `<em>−${fmt(o.cost)}</em>` : ''}</button>`).join('')}</div></div>`);
    this.evIcon = q.icon; this.evTitle = q.title;
  }
  choose(i) {
    const r = this.g.choose(i); this.refresh(true);
    if (!r) { this.closeOver(); return; }
    this.over(`<div class="card"><div class="pic">${icon(this.evIcon, 62)}</div><p>${r}</p><div class="ops"><button class="btn main" data-a="next">Seguir</button></div></div>`);
  }
  nextOver() { this.closeOver(); this.app.drain(); this.pump(); }
  rankUp(r) {
    this.queue.push(() => {
      const g = this.g, king = r === 9; this.overKind = 'rank'; snd(king ? 'crown' : 'rank'); this.app.buzz(king ? [40, 60, 40, 60, 160] : [30, 50, 60]);
      const sub = king ? (g.s.flags.crown === 'espada' ? 'Tomaste la corona con tus propias manos. Naciste en ' : 'Nadie vio una sola batalla y aun así la corona es tuya. Naciste en ') + g.T(g.s.home).name + ', entre surcos.' : RANKS[r][r === 3 && g.s.p.sword ? 'altSub' : 'sub'] + '.';
      this.over(`<div class="card rise">${insignia(r, 128)}<h2>${g.rankName(r)}</h2><p style="margin-top:8px">${sub}</p><ul>${UNLOCK[r].map((u) => `<li><i class="dot"></i><span>${u}</span></li>`).join('')}</ul><button class="btn main wide" data-a="next">Seguir</button></div>`);
    });
  }
  finale(w) {
    this.queue.push(() => {
      const g = this.g, st = g.s.stats, oro = w === 'oro'; this.overKind = 'end'; snd('crown'); this.app.buzz([60, 60, 60, 60, 240]);
      this.over(`<div class="card rise">${insignia(9, 140)}<h2>${oro ? 'Titiritero' : 'Emperador'}</h2><p style="margin-top:8px">${oro ? 'Cada rey de ' + g.world.n + ' cree que decide. Todos los hilos terminan en tu mano.' : 'El mapa de ' + g.world.n + ' ya es de un solo color: el tuyo. Empezó con un punto en ' + g.T(g.s.home).name + '.'}</p><ul><li><i class="dot"></i><span>${g.dateText()}, ${fmt(g.s.day)} días de vida pública</span></li><li><i class="dot"></i><span>${plural(st.won, 'batalla ganada', 'batallas ganadas')} y ${plural(st.trips, 'viaje de comercio', 'viajes de comercio')}</span></li><li><i class="dot"></i><span>${plural(st.decisions, 'decisión', 'decisiones')}, honor ${fmt(g.s.p.honor)}</span></li></ul><button class="btn main wide" data-a="menu">Conquistar otro mundo</button><button class="btn wide" style="margin-top:9px" data-a="next">Seguir reinando aquí</button></div>`);
    });
  }

  // ---------- Portada ----------
  menu() {
    const s = this.app.peek(); this.overKind = 'menu';
    this.over(`<div class="hero">${insignia(9, 104)}<h1>Punto y Corona</h1><p>De campesino a rey, un punto a la vez.</p>${s ? `<button class="btn main" data-a="continue"><span>Continuar<small>${s.rank} en ${s.world}</small></span></button>` : ''}<button class="btn ${s ? '' : 'main'}" data-a="worlds">${s ? 'Elegir mundo' : 'Jugar'}</button></div>`, 'home');
  }
  worlds() {
    const lg = this.app.legacy; this.overKind = 'worlds';
    this.over(`<div class="card" style="padding:22px 16px 16px"><h2 style="padding:0 4px 4px">Elige un mundo</h2>${WORLDS.map((w) => { const q = lg[w.id] || {}, s = this.app.peek(w.id); return `<button class="world" style="background:${w.pal.land}" data-a="world:${w.id}"><span class="c"><em>${s ? 'Tu partida: ' + s.rank + ', año ' + s.year : w.tag}</em><b>${w.n}</b><span>${w.d}</span></span>${q.rey || q.oro || q.espada ? `<span class="marks" title="Logros">${q.rey ? insignia(9, 34) : ''}${q.oro ? `<span class="gold">${icon('mano', 26)}</span>` : ''}${q.espada ? `<span class="gold">${icon('ejercito', 26)}</span>` : ''}</span>` : ''}</button>`; }).join('')}<button class="btn wide" style="margin-top:12px" data-a="home">Volver</button></div>`);
  }
  again(id) {
    const s = this.app.peek(id); this.overKind = 'again';
    this.over(`<div class="card"><h2>${s.world}</h2><p>Aquí ya eres ${s.rank}, en el año ${s.year}. Si empiezas otra vida, esa partida se borra.</p><div class="ops"><button class="btn main" data-a="load:${id}">Continuar</button><button class="btn" data-a="start:${id}">Empezar otra vida</button><button class="btn" data-a="worlds">Volver</button></div></div>`);
  }
  intro() {
    const g = this.g; this.lines = ['Este punto eres tú.', 'Trabajas la tierra en ' + g.T(g.s.home).name + ', y la tierra es del rey de ' + g.K(g.s.p.liege).short + '.', 'Los demás puntos también quieren mandar.', 'Llega al trono por la espada, o compra a quien se siente en él.'];
    this.li = -1; document.body.classList.add('intro-on'); this.introNext();
  }
  introNext() {
    const v = this.view, g = this.g; this.li++; document.querySelector('.intro')?.remove();
    if (this.li >= this.lines.length) { document.body.classList.remove('intro-on'); this.app.introDone(); this.inset(); v.focusT(g.s.home, 0.95, 1.5); this.refresh(true); return; }
    v.inset = { top: 0, bottom: innerHeight * 0.3 };
    if (this.li === 0) { v.focusT(g.s.home, 4); Object.assign(v.cam, { x: v.goal.x, y: v.goal.y, z: 3.9 }); } else if (this.li === 1) v.focusT(g.s.home, 1.5, 3); else v.overview(3);
    const d = document.createElement('div'); d.className = 'intro'; d.dataset.a = 'intro'; d.innerHTML = `<p>${this.lines[this.li]}</p><span>Toca para seguir</span>`; document.body.appendChild(d);
  }
  back() {
    if (document.querySelector('.intro')) { this.introNext(); return true; }
    if (this.overKind === 'confirm') { this.closeOver(); return true; }
    if (this.overKind === 'again') { this.worlds(); return true; }
    if (this.overKind === 'worlds') { this.menu(); return true; }
    if (this.overKind === 'menu') return false;
    if (this.overOn) return true;
    if (this.close()) return true;
    this.confirm('¿Salir al menú?', 'Tu partida queda guardada.', 'Salir', () => this.app.toMenu()); return true;
  }
}
