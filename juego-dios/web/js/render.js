// Dibuja el mundo vivo: cámara, fronteras, ciudades, unidades, efectos y rótulos.
import { W, H, B, CIV_COLORS, isWater } from './data.js';
import { TS } from './terrain.js';
import { hash2, hashF } from './rng.js';
import { citySprite, unitSprite, budget, CITY, shade } from './cityart.js';
import { iconCanvas, emblemCanvas, lum } from './icons.js';

const PW = W * TS, PH = H * TS, OT = 6;
const mk = (w, h) => { const c = document.createElement('canvas'); c.width = w; c.height = h; return c; };
const rgb = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
const R = (a, b) => a + (b - a) * Math.random();
const ease = t => t < 0 ? 0 : t > 1 ? 1 : t * t * (3 - 2 * t);

export class View {
  constructor(canvas) {
    this.cv = canvas; this.g = canvas.getContext('2d', { alpha: false });
    this.cam = { x: PW / 2, y: PH / 2, z: 1, vx: 0, vy: 0 };
    this.showPol = true; this.t = 0; this.parts = []; this.fx = []; this.shake = 0; this.flash = null; this.sel = null; this.cursor = null;
    this.over = mk(W * OT, H * OT); this.overT = 0; this.sounds = [];
    this.clouds = []; for (let i = 0; i < 16; i++) this.clouds.push({ x: Math.random() * PW, y: Math.random() * PH, s: makeCloud(i), v: R(2, 5) });
    this.birds = [];
    this.resize();
  }
  setGame(G, T) { this.G = G; this.T = T; this.parts = []; this.fx = []; this.sel = null; this.cursor = null; this.fly = null; this.paintBorders(); }
  resize() {
    this.dpr = Math.min(2, window.devicePixelRatio || 1);
    this.vw = window.innerWidth; this.vh = window.innerHeight;
    this.cv.width = Math.round(this.vw * this.dpr); this.cv.height = Math.round(this.vh * this.dpr);
    this.minZ = Math.max(this.vw / PW, (this.vh) / PH) * .82; this.maxZ = 7; this.clampCam();
  }
  clampCam() {
    const c = this.cam; c.z = Math.max(this.minZ, Math.min(this.maxZ, c.z));
    const hw = this.vw / 2 / c.z, hh = this.vh / 2 / c.z, m = 60 / c.z;
    c.x = hw * 2 > PW + m * 2 ? PW / 2 : Math.max(hw - m, Math.min(PW - hw + m, c.x));
    c.y = hh * 2 > PH + m * 2 ? PH / 2 : Math.max(hh - m * 2, Math.min(PH - hh + m * 2.6, c.y));
  }
  toWorld(sx, sy) { const c = this.cam; return { x: ((sx - this.vw / 2) / c.z + c.x) / TS - .5, y: ((sy - this.vh / 2) / c.z + c.y) / TS - .5 }; }
  toScreen(tx, ty) { const c = this.cam; return { x: ((tx + .5) * TS - c.x) * c.z + this.vw / 2, y: ((ty + .5) * TS - c.y) * c.z + this.vh / 2 }; }
  zoomAt(sx, sy, f) { const a = this.toWorld(sx, sy); this.cam.z = Math.max(this.minZ, Math.min(this.maxZ, this.cam.z * f)); const b = this.toWorld(sx, sy); this.cam.x += (a.x - b.x) * TS; this.cam.y += (a.y - b.y) * TS; this.clampCam(); }
  flyTo(tx, ty, z) { this.fly = { x0: this.cam.x, y0: this.cam.y, z0: this.cam.z, x1: (tx + .5) * TS, y1: (ty + .5) * TS, z1: z || Math.max(this.cam.z, 2.2), t: 0 }; this.cam.vx = this.cam.vy = 0; }

  // Fronteras políticas: relleno suave y línea del color del pueblo.
  paintBorders() {
    const G = this.G, w = G.world, img = new ImageData(W * OT, H * OT), D = new Uint32Array(img.data.buffer), civOf = new Int16Array(W * H), cols = {};
    const cm = new Map(G.cities.map(c => [c.id, c.civ]));
    for (let i = 0; i < W * H; i++) civOf[i] = w.own[i] ? cm.get(w.own[i]) || 0 : 0;
    for (const c of G.civs) { const [r, g, b] = rgb(CIV_COLORS[c.color]); cols[c.id] = [(36 << 24 | b << 16 | g << 8 | r) >>> 0, (235 << 24 | b << 16 | g << 8 | r) >>> 0, (96 << 24 | b << 16 | g << 8 | r) >>> 0]; }
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      const i = y * W + x, c = civOf[i]; if (!c) continue;
      const [f, l, m] = cols[c], u = y > 0 && civOf[i - W] !== c, d = y < H - 1 && civOf[i + W] !== c, L = x > 0 && civOf[i - 1] !== c, Rr = x < W - 1 && civOf[i + 1] !== c, wt = w.elev[i] < 0;
      for (let b = 0; b < OT; b++) for (let a = 0; a < OT; a++) {
        const e0 = (u && b === 0) || (d && b === OT - 1) || (L && a === 0) || (Rr && a === OT - 1), e1 = (u && b === 1) || (d && b === OT - 2) || (L && a === 1) || (Rr && a === OT - 2);
        D[(y * OT + b) * W * OT + x * OT + a] = e0 ? (wt && (x * OT + a + y * OT + b) % 4 > 1 ? 0 : l) : wt ? 0 : e1 ? m : f;
      }
    }
    this.over.getContext('2d').putImageData(img, 0, 0);
    // Rótulos de los pueblos: centro de su territorio ponderado por ciudades.
    for (const c of G.civs) if (c.alive) { let sx = 0, sy = 0, n = 0; const cap = G.city(c.capital); for (const id of c.cities) { const k = G.city(id); if (Math.hypot(k.x - cap.x, k.y - cap.y) < 34) { sx += k.x; sy += k.y; n++; } } c._lx = sx / n; c._ly = sy / n; }
  }

  burst(x, y, n, o) { for (let i = 0; i < n && this.parts.length < 1100; i++) { const a = o.a != null ? o.a + R(-(o.sp || .5), o.sp || .5) : R(0, 6.283), v = R(o.v0 || 2, o.v || 14); this.parts.push({ x: x + R(-(o.r || 0), o.r || 0), y: y + R(-(o.ry != null ? o.ry : o.r || 0), o.ry != null ? o.ry : o.r || 0), vx: Math.cos(a) * v, vy: Math.sin(a) * v * (o.flat || 1), l: 0, m: R((o.l || 1) * .6, o.l || 1), c: o.c[(Math.random() * o.c.length) | 0], s: o.s || 1, g: o.g || 0, d: o.d || 0 }); } }

  // Convierte eventos de la simulación en efectos visibles.
  ingest() {
    const G = this.G;
    for (const e of G.fx.splice(0)) {
      const x = (e.x + .5) * TS, y = (e.y + .5) * TS, col = e.c != null ? CIV_COLORS[e.c] : '#fff';
      const add = (dur, draw, o = {}) => this.fx.push(Object.assign({ x, y, t: 0, dur, draw }, o));
      const vis = Math.abs(x - this.cam.x) * this.cam.z < this.vw * .8 && Math.abs(y - this.cam.y) * this.cam.z < this.vh * .8;
      const snd = (n, far) => { if (vis || far) this.sounds.push(n); };
      switch (e.k) {
        case 'clash': if (vis) { this.burst(x, y, 5, { c: ['#fff', '#ffd95e', '#c8463c'], v: 22, l: .4, r: 3 }); if (Math.random() < .25) snd('clash'); } break;
        case 'coin': if (vis) this.burst(x, y - 4, 4, { c: ['#ffd95e', '#fff2b0'], v: 14, a: -1.57, l: .7, g: 30 }); break;
        case 'found': add(1, ring(col, 16)); this.burst(x, y, 14, { c: [col, '#fff'], v: 24, l: .7, flat: .6 }); snd('found'); break;
        case 'capture': add(1.1, ring(col, 20)); this.burst(x, y, 24, { c: [col, '#fff', '#e8853a'], v: 30, l: .9, flat: .7 }); snd('drum'); break;
        case 'war': add(1.6, swords); snd('drum', false); break;
        case 'peace': add(1.8, floatIcon('paloma')); snd('chime'); break;
        case 'idea': add(1.6, floatIcon('bombilla')); if (vis) snd('chime'); break;
        case 'note': add(1.6, floatIcon('mascara')); break;
        case 'hearts': for (let k = 0; k < 6; k++) add(1.6 + k * .1, floatIcon('corazon', R(-14, 14), k * .12, .6)); snd('chime'); break;
        case 'heal': add(1.4, beam('#b9ffd0', 9)); this.burst(x, y, 34, { c: ['#8dffb0', '#fff', '#5fd987'], v: 10, a: -1.57, sp: .6, l: 1.6, r: 16, ry: 9 }); snd('choir'); break;
        case 'halo': add(1.8, beam('#fff3b8', 7)); this.burst(x, y, 24, { c: ['#fff3b8', '#ffd95e'], v: 14, a: -1.57, sp: .6, l: 1.4, r: 12, ry: 6 }); snd('choir'); break;
        case 'beam': case 'era': add(2, beam(e.k === 'era' ? shade(col, 1.25) : '#d7f3ff', 14)); this.burst(x, y, 40, { c: ['#fff', '#ffe99a', '#bfe9ff'], v: 26, a: -1.57, sp: .8, l: 1.7, r: 18, ry: 9 }); snd('choir', e.k === 'beam'); break;
        case 'gold': add(1.6, ring('#ffd95e', 22)); this.burst(x, y, 26, { c: ['#ffd95e', '#fff2b0', '#f2a93b'], v: 16, a: -1.57, sp: .5, l: 1.7, r: 18, ry: 10 }); snd('choir'); break;
        case 'bless': add(1.4, beam('#ffd27a', 6)); this.burst(x, y, 16, { c: ['#ffd27a', '#fff'], v: 20, l: .9, flat: .6 }); snd('horn'); break;
        case 'shield': add(1.2, ring('#9fdcff', 24)); snd('choir'); break;
        case 'shieldhit': if (vis) { add(.5, ring('#bfe9ff', 22)); this.burst(x, y - 10, 8, { c: ['#bfe9ff', '#fff'], v: 26, l: .5 }); } break;
        case 'wonder': add(2.4, beam('#ffe99a', 12)); add(2, ring('#ffd95e', 30)); this.burst(x, y, 50, { c: ['#ffe99a', '#fff', '#f2c14e'], v: 32, a: -1.57, sp: 1, l: 2, g: 12 }); snd('choir', false); break;
        case 'path': add(1.4, ring('#fff', 12)); snd('found'); break;
        case 'rain': add(6, rain); snd('rain'); break;
        case 'dry': add(4, heat); snd('wind'); break;
        case 'plague': add(3, miasma); snd('low'); break;
        case 'forget': add(2.4, letters); snd('wind'); break;
        case 'eclipse': this.flash = { c: '#07050d', a: .78, t: 0, d: 2.6, soft: 1 }; add(2.6, floatIcon('eclipse', 0, 0, 2)); snd('low', true); break;
        case 'aurora': this.aur = 9; snd('choir', true); break;
        case 'bolt': add(.45, bolt); this.flash = vis ? { c: '#e9f0ff', a: .55, t: 0, d: .3 } : this.flash; this.burst(x, y, 18, { c: ['#fff', '#ffe99a', '#8fb8ff'], v: 46, l: .5, flat: .6 }); snd('thunder'); if (vis) this.shake = Math.max(this.shake, 3); break;
        case 'quake': add(1.8, cracks); if (vis) this.shake = 13; this.burst(x, y, 50, { c: ['#8d7a62', '#b5a081', '#5d4e41'], v: 26, a: -1.57, sp: 1, l: 1.2, r: 50, ry: 34, g: 40 }); snd('quake'); break;
        case 'volcano': add(9, volcano); if (vis) this.shake = 9; snd('quake'); break;
        case 'meteor': add(2.4, meteor, { snd: 0 }); snd('whoosh', true); break;
        case 'nuke': add(4.6, nuke, { sx: (e.sx + .5) * TS, sy: (e.sy + .5) * TS }); snd('whoosh'); break;
        case 'flood': add(3.4, flood); snd('wave'); if (vis) this.shake = 4; break;
        case 'spring': add(1.4, ring('#7fdbe0', 14)); this.burst(x, y, 24, { c: ['#7fdbe0', '#fff', '#4a90d9'], v: 26, a: -1.57, sp: .6, l: .9, g: 50 }); snd('rain'); break;
        case 'ruin': this.burst(x, y, 36, { c: ['#5a4d45', '#8c7a6a', '#3c322d'], v: 18, l: 1.5, r: 12, ry: 7, a: -1.57, sp: 1.2 }); break;
        case 'dust': this.burst(x, y, 3, { c: e.p === 'elevar' || e.p === 'montana' ? ['#c9b48b', '#8d7a62'] : e.p === 'hundir' ? ['#7fdbe0', '#4a90d9'] : ['#8fd06a', '#fff3b8'], v: 12, a: -1.57, sp: .9, l: .7, r: 5 }); break;
        case 'starship': add(8, starship); snd('launch', true); this.shake = 6; break;
      }
    }
  }

  frame(dt, brushR) {
    const { g, cam, G } = this; if (!G) return;
    this.t += dt; const t = this.t;
    if (this.fly) { const f = this.fly; f.t += dt / .75; const k = ease(f.t); cam.x = f.x0 + (f.x1 - f.x0) * k; cam.y = f.y0 + (f.y1 - f.y0) * k; cam.z = f.z0 + (f.z1 - f.z0) * k; if (f.t >= 1) this.fly = null; this.clampCam(); }
    else if (cam.vx || cam.vy) { cam.x += cam.vx * dt; cam.y += cam.vy * dt; const q = Math.pow(.02, dt); cam.vx *= q; cam.vy *= q; if (Math.abs(cam.vx) + Math.abs(cam.vy) < 4) cam.vx = cam.vy = 0; this.clampCam(); }
    // Terreno modificado
    for (const i of G.dirtyTiles.splice(0)) this.T.mark(i);
    if (this.T.dirty.size) this.T.flush(this.T.dirty.size > 200 ? 90 : 26);
    this.overT -= dt; if (G.bordersDirty && this.overT <= 0) { G.bordersDirty = false; this.overT = .9; this.paintBorders(); }
    this.ingest();

    const s = cam.z * this.dpr, cw = this.cv.width, ch = this.cv.height;
    g.setTransform(1, 0, 0, 1, 0, 0); g.fillStyle = '#0c1a33'; g.fillRect(0, 0, cw, ch);
    let ox = cw / 2 - cam.x * s, oy = ch / 2 - cam.y * s;
    if (this.shake > .1) { ox += R(-1, 1) * this.shake * this.dpr; oy += R(-1, 1) * this.shake * this.dpr; this.shake *= Math.pow(.05, dt); }
    ox = Math.round(ox); oy = Math.round(oy);
    g.setTransform(s, 0, 0, s, ox, oy);
    g.imageSmoothingEnabled = s < 1;
    const x0 = Math.max(0, Math.floor(-ox / s)), y0 = Math.max(0, Math.floor(-oy / s)), x1 = Math.min(PW, Math.ceil((cw - ox) / s)), y1 = Math.min(PH, Math.ceil((ch - oy) / s));
    if (x1 > x0 && y1 > y0) {
      g.drawImage(this.T.cv, x0, y0, x1 - x0, y1 - y0, x0, y0, x1 - x0, y1 - y0);
      this.water(x0, y0, x1, y1, t);
      if (this.showPol) { const q = OT / TS; g.imageSmoothingEnabled = false; g.drawImage(this.over, x0 * q, y0 * q, (x1 - x0) * q, (y1 - y0) * q, x0, y0, x1 - x0, y1 - y0); }
    }
    g.imageSmoothingEnabled = s < 1;
    if (this.sel) this.drawSel(g, t);

    // Ciudades y unidades ordenadas por profundidad
    const pad = 80, items = [];
    for (const c of G.cities) { const x = c.x * TS + 6, y = c.y * TS + 6; if (x > x0 - pad && x < x1 + pad && y > y0 - pad && y < y1 + 100) items.push([y, 0, c, x]); }
    for (const u of G.units) { const x = u.x * TS + 6, y = u.y * TS + 6; if (x > x0 - 20 && x < x1 + 20 && y > y0 - 20 && y < y1 + 20) items.push([y + 1, 1, u, x]); }
    items.sort((a, b) => a[0] - b[0]); budget.n = 4;
    for (const [y, k, o, x] of items) k ? this.unit(g, o, x, y - 1, t) : this.city(g, o, x, y, t, dt);

    for (const f of this.fx) { f.t += dt; if (f.t < f.dur) { g.globalAlpha = 1; f.draw(g, f, this, dt); } }
    g.globalAlpha = 1; this.fx = this.fx.filter(f => f.t < f.dur);
    for (const p of this.parts) { p.l += dt; p.x += p.vx * dt; p.y += p.vy * dt; p.vy += p.g * dt; const k = p.l / p.m; if (k >= 1) continue; g.globalAlpha = k > .6 ? (1 - k) * 2.5 : 1; g.fillStyle = p.c; g.fillRect(Math.round(p.x), Math.round(p.y), p.s, p.s); }
    g.globalAlpha = 1; this.parts = this.parts.filter(p => p.l < p.m);

    // Nubes y sombras
    if (cam.z < 3.4) { const a = Math.min(.8, (3.4 - cam.z) * .5); for (const c of this.clouds) { c.x += c.v * dt; if (c.x > PW + 60) { c.x = -80; c.y = Math.random() * PH; } if (c.x > x1 + 10 || c.x + c.s.width < x0 - 10 || c.y > y1 + 30 || c.y + c.s.height < y0) continue; g.globalAlpha = a * .22; g.drawImage(c.s.sh, Math.round(c.x) + 10, Math.round(c.y) + 26); g.globalAlpha = a * .8; g.drawImage(c.s, Math.round(c.x), Math.round(c.y)); } g.globalAlpha = 1; }
    if (this.cursor && brushR) { g.strokeStyle = '#fff'; g.lineWidth = 1.5 / cam.z; g.setLineDash([4 / cam.z, 3 / cam.z]); g.beginPath(); g.arc((this.cursor.x + .5) * TS, (this.cursor.y + .5) * TS, (brushR + .5) * TS, 0, 6.283); g.stroke(); g.setLineDash([]); }

    // Capa en píxeles de pantalla
    g.setTransform(this.dpr, 0, 0, this.dpr, 0, 0);
    if (this.aur > 0) { this.aur -= dt; this.aurora(g, t); }
    this.labels(g, t);
    if (this.flash) { const f = this.flash; f.t += dt; const k = f.t / f.d; if (k >= 1) this.flash = null; else { g.globalAlpha = f.a * (f.soft ? Math.sin(Math.min(1, k) * Math.PI) : 1 - k); g.fillStyle = f.c; g.fillRect(0, 0, this.vw, this.vh); g.globalAlpha = 1; } }
  }

  water(x0, y0, x1, y1, t) {
    if (this.cam.z < .7) return;
    const g = this.g, w = this.G.world, a = (x0 / TS) | 0, b = Math.min(W - 1, (x1 / TS) | 0), c = (y0 / TS) | 0, d = Math.min(H - 1, (y1 / TS) | 0), ph = t * .55;
    for (let y = c; y <= d; y++) for (let x = a; x <= b; x++) {
      const bi = w.biome[y * W + x]; if (bi > 2) continue;
      const h = hash2(x, y, 21); if (h % 5) continue;
      const k = (ph + (h % 997) / 997) % 1; if (k > .5) continue;
      g.fillStyle = bi === 2 ? 'rgba(210,240,240,.55)' : 'rgba(120,170,205,.38)';
      const L = k < .12 || k > .38 ? 2 : 4; g.fillRect(x * TS + (h >>> 8) % 8, y * TS + (h >>> 12) % 10, L, 1);
    }
  }
  city(g, c, x, y, t, dt) {
    const G = this.G, v = G.civ(c.civ); if (!v) return;
    const S = citySprite(c, v, this.T); if (!S) return; const near = this.cam.z > 1.1;
    g.drawImage(S.cv, x - CITY.CX, y - CITY.CY);
    // Estandarte
    const fy = y - S.top - 1, wv = Math.sin(t * 5 + c.id) > 0 ? 1 : 0;
    g.fillStyle = '#3a2c26'; g.fillRect(x, fy - 7, 1, 7); g.fillStyle = CIV_COLORS[v.color]; g.fillRect(x + 1, fy - 7, 5, 3); g.fillRect(x + 1 + wv, fy - 4, 3, 1);
    if (near) {
      for (const [ex, ey, k] of S.em) {
        const X = x + ex, Y = y + ey;
        if (k === 'smoke') { if (Math.random() < dt * 2.2) this.parts.push({ x: X, y: Y, vx: R(1, 4), vy: R(-9, -5), l: 0, m: R(1.2, 2.4), c: Math.random() < .5 ? '#8d8a8c' : '#b5b0ad', s: 2, g: 0 }); }
        else if (k === 'fire') { const f = (t * 8 + c.id) % 3 | 0; g.fillStyle = '#e8853a'; g.fillRect(X - 1, Y - 1, 3, 2); g.fillStyle = '#ffd95e'; g.fillRect(X + (f === 1 ? -1 : 0), Y - 2 - (f > 1 ? 1 : 0), 1, 2); if (Math.random() < dt) this.parts.push({ x: X, y: Y - 3, vx: R(-1, 2), vy: -7, l: 0, m: 1.4, c: '#9a948e', s: 1, g: 0 }); }
        else if (k === 'glow') { g.globalAlpha = .35 + .25 * Math.sin(t * 3); g.fillStyle = '#ffe99a'; g.fillRect(X - 3, Y - 3, 7, 7); g.globalAlpha = 1; }
        else if (k === 'ring') { const a = t * 4; g.fillStyle = '#fff'; g.fillRect(X + Math.round(Math.cos(a) * 12), Y + Math.round(Math.sin(a) * 7), 2, 2); g.fillRect(X - Math.round(Math.cos(a) * 12), Y - Math.round(Math.sin(a) * 7), 2, 2); }
        else if (k === 'lift') { const q = (t * .12) % 1; g.fillStyle = '#fff'; g.fillRect(X - 1, Y - Math.round(q * 62), 3, 3); }
      }
      this.folk(g, c, v, x, y, t, S.rad);
    }
    if (c.plague) { if (Math.random() < dt * 7) this.parts.push({ x: x + R(-S.rad, S.rad), y: y + R(-S.rad * .6, S.rad * .5), vx: R(-3, 3), vy: R(-7, -2), l: 0, m: 1.5, c: Math.random() < .5 ? '#8fbf3f' : '#54702b', s: 2, g: 0 }); }
    if (c.burn > 60 && Math.random() < dt * 9) { this.parts.push({ x: x + R(-S.rad * .7, S.rad * .7), y: y + R(-S.rad * .5, S.rad * .4), vx: R(-2, 2), vy: R(-14, -6), l: 0, m: .9, c: ['#e8853a', '#ffd95e', '#4a4242'][(Math.random() * 3) | 0], s: 2, g: 0 }); }
    if (c.drought && Math.random() < dt * 3) this.parts.push({ x: x + R(-26, 26), y: y + R(-16, 18), vx: R(4, 9), vy: -1, l: 0, m: 1.2, c: '#e6c380', s: 1, g: 0 });
    if (c.rain > 60) { const a = (t * 30) % 12; g.fillStyle = 'rgba(150,200,240,.6)'; for (let k = 0; k < 9; k++) { const h = hash2(k, c.id, 4); g.fillRect(x - 26 + h % 52, y - 24 + ((h >>> 6) % 34 + a * 3) % 40, 1, 3); } }
    if (v.golden && Math.random() < dt * 2.2) this.parts.push({ x: x + R(-S.rad, S.rad), y: y + R(-S.rad * .5, S.rad * .4), vx: 0, vy: R(-9, -4), l: 0, m: 1.4, c: '#ffe99a', s: 1, g: 0 });
    if (c.shield) { const rr = S.rad + 7, a = .5 + .2 * Math.sin(t * 3); g.globalAlpha = c.shield < 50 ? a * (Math.sin(t * 14) > 0 ? 1 : .3) : a; g.strokeStyle = '#bfe9ff'; g.lineWidth = 1; g.beginPath(); g.ellipse(x, y + 1, rr, rr * .92, 0, Math.PI, 0); g.ellipse(x, y + 1, rr, rr * .4, 0, 0, Math.PI); g.closePath(); g.stroke(); g.globalAlpha *= .22; g.fillStyle = '#9fdcff'; g.fill(); g.globalAlpha = 1; }
  }
  // Gente (o coches, o drones) paseando por la ciudad.
  folk(g, c, v, x, y, t, rad) {
    if (this.cam.z < 1.7) return;
    const n = Math.min(9, 3 + c.lv), col = CIV_COLORS[v.color];
    for (let k = 0; k < n; k++) {
      const h = hash2(k, c.id, 9), a0 = (h % 628) / 100, w = (.05 + (h >>> 7) % 10 / 90) * (h & 1 ? 1 : -1), r = rad * (.45 + (h >>> 11) % 70 / 100), a = a0 + t * w * (v.era >= 6 ? 2.6 : 1);
      const px = Math.round(x + Math.cos(a) * r), py = Math.round(y + Math.sin(a) * r * .68);
      if (this.T.elevAt(px, py) < .004) continue;
      if (v.era >= 8) { g.fillStyle = '#e9f2ff'; g.fillRect(px - 1, py - 5, 3, 1); g.fillStyle = '#5ff0ee'; g.fillRect(px, py - 4, 1, 1); }
      else if (v.era >= 6) { g.fillStyle = ['#d1433f', '#4a90d9', '#f2c14e', '#e8e8ec'][h & 3]; g.fillRect(px - 1, py - 1, 3, 1); g.fillStyle = '#23222c'; g.fillRect(px - 1, py, 1, 1); g.fillRect(px + 1, py, 1, 1); }
      else { g.fillStyle = '#e0ac7c'; g.fillRect(px, py - 2, 1, 1); g.fillStyle = k % 3 ? ['#8d5f3c', '#d9cdb4', '#5b6f8f'][h % 3] : col; g.fillRect(px, py - 1, 1, 2); }
    }
  }
  unit(g, u, x, y, t) {
    const G = this.G, v = G.civ(u.civ); if (!v || !v.alive) return;
    const i = Math.max(0, Math.min(H - 1, Math.round(u.y))) * W + Math.max(0, Math.min(W - 1, Math.round(u.x))), wat = isWater(G.world.biome[i]);
    const s = unitSprite(u, v, wat), bob = u.path && !u.siege ? (Math.sin(t * 9 + u.id) > 0 ? 1 : 0) : 0;
    if (!wat) { g.fillStyle = 'rgba(20,20,30,.25)'; g.fillRect(Math.round(x - s.width / 2) + 1, Math.round(y) + 2, s.width - 2, 1); }
    const X = Math.round(x - s.width / 2), Y = Math.round(y - s.height + 2 - bob);
    if (u.hero || u.type === 'prophet') { g.globalAlpha = .28 + .12 * Math.sin(t * 4); g.fillStyle = '#ffe99a'; g.fillRect(X - 2, Y - 1, s.width + 4, s.height + 2); g.globalAlpha = 1; }
    g.drawImage(s, X, Y);
    if (u.type === 'army' && !u.hero) { g.fillStyle = '#2a2230'; g.fillRect(X - 1, Y - 6, 1, 9); g.fillStyle = CIV_COLORS[v.color]; g.fillRect(X, Y - 6, 5, 4); g.fillStyle = 'rgba(255,255,255,.55)'; g.fillRect(X + 1, Y - 5, 2, 1); }
    if (u.type === 'army') { const k = Math.max(0, u.str / u.max); g.fillStyle = '#1b1a26'; g.fillRect(X, y + 4, 12, 2); g.fillStyle = k > .5 ? '#7ed957' : k > .25 ? '#f2c14e' : '#e0483e'; g.fillRect(X, y + 4, Math.max(1, Math.round(12 * Math.min(1, k))), 2); }
    if (wat) { g.fillStyle = 'rgba(220,240,245,.6)'; g.fillRect(X - 2, Math.round(y) + 1, 3, 1); g.fillRect(X + s.width - 1, Math.round(y) + 1, 2, 1); }
  }
  drawSel(g, t) {
    const s = this.sel, G = this.G, c = s.city ? G.city(s.city) : null; if (!c) return;
    const r = 15 + c.lv * 3.4 + Math.sin(t * 4) * 1.2, x = c.x * TS + 6, y = c.y * TS + 6; g.strokeStyle = '#fff'; g.lineWidth = 1.2; g.beginPath(); g.ellipse(x, y + 1, r, r * .7, 0, 0, 6.283); g.stroke();
  }
  labels(g, t) {
    const G = this.G, z = this.cam.z; g.textAlign = 'center'; g.textBaseline = 'middle'; g.lineJoin = 'round';
    const boxes = [], hit = (x, y, w, h) => { for (const b of boxes) if (x < b[0] + b[2] && x + w > b[0] && y < b[1] + b[3] && y + h > b[1]) return true; boxes.push([x, y, w, h]); return false; };
    const text = (s, x, y, size, col, out, sp) => { g.font = size + 'px Jersey, sans-serif'; if ('letterSpacing' in g) g.letterSpacing = (sp || 0) + 'px'; g.lineWidth = Math.max(3, size * .22); g.strokeStyle = out; g.strokeText(s, x, y); g.fillStyle = col; g.fillText(s, x, y); };
    // Pueblos (de lejos)
    if (z < 1.75) {
      for (const c of G.alive().slice().sort((a, b) => b.cities.length - a.cities.length)) {
        if (c._lx == null || (c.cities.length < 2 && z >= 1.15)) continue; const p = this.toScreen(c._lx, c._ly - 1.6); if (p.x < -80 || p.x > this.vw + 80 || p.y < 40 || p.y > this.vh - 60) continue;
        const size = Math.round(Math.min(30, 15 + Math.sqrt(c.cities.length) * 3.2)), w = c.name.length * size * .52 + 14; if (hit(p.x - w / 2, p.y - size / 2, w, size)) continue;
        text(c.name, p.x, p.y, size, '#fffdf2', shade(CIV_COLORS[c.color], .5), 1.5);
        if (this.atWarSet && this.atWarSet.has(c.id)) { g.imageSmoothingEnabled = false; g.drawImage(iconCanvas('espada'), p.x + w / 2 - 4, p.y - 9, 18, 18); }
      }
    }
    if (z < 1.05) for (const L of G.world.lands) { if (!L || !L.name || !L.big) continue; const p = this.toScreen(L.cx, L.cy + 5); if (hit(p.x - 60, p.y - 8, 120, 16)) continue; g.globalAlpha = .75; text(L.name.toUpperCase(), p.x, p.y, 13, '#f3ecd2', 'rgba(20,28,40,.55)', 4); g.globalAlpha = 1; }
    // Ciudades
    if (z >= 1.15) for (const c of G.cities.slice().sort((a, b) => b.lv - a.lv)) {
      const v = G.civ(c.civ), p = this.toScreen(c.x, c.y); if (p.x < -60 || p.x > this.vw + 60 || p.y < 0 || p.y > this.vh + 40) continue;
      const cap = c.id === v.capital, size = cap ? 18 : 16, y = p.y + (12 + c.lv * 2.6) * z * .62 + 12, w = c.name.length * 7.6 + 24; if (z < 2 && !cap && hit(p.x - w / 2, y - 8, w, 16)) continue;
      const e = emblemCanvas(v.emblem, lum(CIV_COLORS[v.color]) > .62 ? '#1d1a26' : '#fffdf2', CIV_COLORS[v.color]); g.imageSmoothingEnabled = false;
      g.font = size + 'px Jersey, sans-serif'; if ('letterSpacing' in g) g.letterSpacing = '0px'; const tw = g.measureText(c.name).width; g.drawImage(e, Math.round(p.x - tw / 2 - 16), Math.round(y - 7), 13, 13);
      text(c.name, p.x + 3, y, size, cap ? '#ffe99a' : '#fffdf2', 'rgba(22,20,32,.85)');
      if (c.siegeT > G.tickN - 10) { const D = G.cityDef(c), k = Math.max(0, c.hp / D); g.fillStyle = '#1b1a26'; g.fillRect(p.x - 21, y + 10, 42, 6); g.fillStyle = '#e0483e'; g.fillRect(p.x - 20, y + 11, 40 * k, 4); }
    }
    // Plegarias
    this.bubbles = [];
    for (const q of G.prayers) {
      const c = G.city(q.city); if (!c) continue; const p = this.toScreen(c.x, c.y), y = p.y - (14 + c.lv * 3.6) * z * .7 - 26 + Math.sin(t * 3) * 3, x = p.x; if (x < -30 || x > this.vw + 30) continue;
      g.fillStyle = '#1d1a26'; g.fillRect(x - 17, y - 15, 34, 32); g.fillRect(x - 15, y - 17, 30, 36); g.fillStyle = '#fffaf0'; g.fillRect(x - 15, y - 15, 30, 32); g.fillStyle = '#1d1a26'; g.fillRect(x - 4, y + 18, 8, 3); g.fillRect(x - 2, y + 21, 4, 3); g.imageSmoothingEnabled = false;
      g.drawImage(iconCanvas(PRAY[q.type]), Math.round(x - 12), Math.round(y - 13), 24, 24); const k = Math.max(0, (q.until - G.tickN) / 420); g.fillStyle = '#d9cfba'; g.fillRect(x - 12, y + 12, 24, 3); g.fillStyle = k > .35 ? '#5fae4b' : '#d1433f'; g.fillRect(x - 12, y + 12, 24 * k, 3);
      this.bubbles.push({ x, y, id: q.id });
    }
  }
  aurora(g, t) { const k = Math.min(1, this.aur / 2, (9 - this.aur) / 1.5); g.globalCompositeOperation = 'lighter'; const n = Math.ceil(this.vw / 7); for (let b = 0; b < 3; b++) for (let i = 0; i < n; i++) { const h = 90 + 60 * Math.sin(i * .09 + t * .9 + b * 2) + 34 * Math.sin(i * .23 - t * 1.4), y = 70 + b * 80 + 40 * Math.sin(i * .05 + t * .5 + b); const gr = g.createLinearGradient(0, y, 0, y + h); const c = ['90,255,190', '110,190,255', '210,130,255'][b]; gr.addColorStop(0, `rgba(${c},0)`); gr.addColorStop(.35, `rgba(${c},${.3 * k})`); gr.addColorStop(1, `rgba(${c},0)`); g.fillStyle = gr; g.fillRect(i * 7, y, 7, h); } g.globalCompositeOperation = 'source-over'; }
}
export const PRAY = { sanar: 'corazon', lluvia: 'lluvia', escudo: 'escudo', bendecir: 'espada', inspirar: 'bombilla', profeta: 'profeta', musa: 'mascara', natal: 'bebe' };

function makeCloud(seed) {
  const w = 60 + (seed * 13) % 50, h = 22 + (seed * 7) % 12, c = mk(w, h), g = c.getContext('2d'), sh = mk(w, h), s = sh.getContext('2d'), bl = [];
  for (let i = 0; i < 6; i++) bl.push([w * (.18 + .64 * hashF(i, seed, 1)), h * (.4 + .3 * hashF(i, seed, 2)), h * (.22 + .28 * hashF(i, seed, 3))]);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { let m = 0; for (const [a, b, r] of bl) m = Math.max(m, 1 - Math.hypot((x - a) / 1.7, y - b) / r); if (m > 0) { g.fillStyle = y > h * .58 && m < .5 ? '#c4d5e6' : '#fff'; g.fillRect(x, y, 1, 1); s.fillStyle = '#0a1830'; s.fillRect(x, y, 1, 1); } }
  c.sh = sh; return c;
}
// --- Efectos ---
const P = (g, x, y, w, h, c) => { g.fillStyle = c; g.fillRect(Math.round(x), Math.round(y), w, h); };
const ring = (c, r) => (g, f) => { const k = f.t / f.dur; g.globalAlpha = 1 - k; g.strokeStyle = c; g.lineWidth = 2; g.beginPath(); g.ellipse(f.x, f.y, r * ease(k) + 2, (r * ease(k) + 2) * .7, 0, 0, 6.283); g.stroke(); };
const beam = (c, w) => (g, f) => { const k = f.t / f.dur, a = Math.sin(k * Math.PI); for (let i = 0; i < 3; i++) { g.globalAlpha = a * [.18, .3, .55][i]; const q = Math.max(1, Math.round(w * [2, 1.2, .5][i] * (.6 + .4 * a))); P(g, f.x - q / 2, f.y - 420, q, 422, c); } };
const floatIcon = (n, dx = 0, dl = 0, sc = 1) => (g, f) => { const k = (f.t - dl) / (f.dur - dl); if (k < 0) return; g.globalAlpha = k > .65 ? (1 - k) / .35 : 1; g.imageSmoothingEnabled = false; const s = 12 * sc; g.drawImage(iconCanvas(n), Math.round(f.x - s / 2 + dx), Math.round(f.y - 26 - s - ease(k) * 16), s, s); };
function swords(g, f) { const k = f.t / f.dur; g.globalAlpha = k > .7 ? (1 - k) / .3 : 1; const s = 16 + Math.max(0, 1 - f.t * 4) * 20; g.imageSmoothingEnabled = false; g.drawImage(iconCanvas('discordia'), Math.round(f.x - s / 2), Math.round(f.y - 34 - s / 2), s, s); }
function rain(g, f) {
  const k = Math.min(1, f.t * 1.5, (f.dur - f.t) * 1.5); g.globalAlpha = k * .92;
  if (!rain.cl) rain.cl = [3, 8, 12].map(q => { const c = makeCloud(q), x = c.getContext('2d'); x.globalCompositeOperation = 'source-atop'; x.fillStyle = 'rgba(70,88,116,.72)'; x.fillRect(0, 0, 200, 60); return c; });
  rain.cl.forEach((c, i) => g.drawImage(c, Math.round(f.x - c.width / 2 - 26 + i * 27 + Math.sin(f.t + i) * 3), Math.round(f.y - 80 + (i % 2) * 7)));
  g.fillStyle = '#a9dcff'; for (let i = 0; i < 60; i++) { const h = hash2(i, 9, 5), y = ((h >>> 9) % 90 + f.t * 130) % 90; g.fillRect(Math.round(f.x - 54 + h % 108), Math.round(f.y - 62 + y), 1, 4); }
}
function heat(g, f) { const k = Math.sin(f.t / f.dur * Math.PI); g.globalAlpha = k * .35; g.fillStyle = '#ff9d3a'; g.beginPath(); g.ellipse(f.x, f.y, 46, 32, 0, 0, 6.283); g.fill(); g.globalAlpha = k; g.fillStyle = '#ffd95e'; for (let i = 0; i < 12; i++) { const h = hash2(i, 3, 6); g.fillRect(Math.round(f.x - 38 + h % 76 + Math.sin(f.t * 6 + i) * 2), Math.round(f.y + 22 - ((h >>> 8) % 44 + f.t * 16) % 48), 1, 3); } }
function miasma(g, f) { const k = Math.sin(f.t / f.dur * Math.PI); for (let i = 0; i < 9; i++) { const h = hash2(i, 7, 6), a = f.t * .7 + i; g.globalAlpha = k * .3; g.fillStyle = i & 1 ? '#7da233' : '#4f6b26'; const r = 7 + h % 9; g.beginPath(); g.ellipse(Math.round(f.x + Math.cos(a) * (10 + h % 18)), Math.round(f.y + Math.sin(a * 1.2) * (6 + h % 12)), r, r * .7, 0, 0, 6.283); g.fill(); } g.globalAlpha = k; g.imageSmoothingEnabled = false; g.drawImage(iconCanvas('calavera'), Math.round(f.x - 8), Math.round(f.y - 44), 16, 16); }
function letters(g, f) { g.globalAlpha = 1 - f.t / f.dur; g.font = '9px Jersey'; g.textAlign = 'center'; const s = 'ΑΩ∑π∞AβЖ√Ʃ'; for (let i = 0; i < 12; i++) { const h = hash2(i, 2, 8); g.fillStyle = i & 1 ? '#e9e2ff' : '#a99bd6'; g.fillText(s[h % s.length], f.x - 22 + h % 44 + f.t * (4 + i), f.y - 6 - ((h >>> 6) % 20) - f.t * (8 + (h >>> 9) % 14)); } }
function bolt(g, f) { if ((f.t * 30 | 0) % 3 === 2) return; const seed = (f.t * 14) | 0; let x = f.x, y = f.y; g.globalAlpha = 1 - f.t / f.dur * .5; for (let i = 0; i < 24; i++) { const nx = x + (hashF(i, seed, 3) - .5) * 15, ny = y - 11; for (let q = 0; q < 11; q++) { P(g, x + (nx - x) * q / 11 - 1, y - q, 3, 1, '#9fc2ff'); P(g, x + (nx - x) * q / 11, y - q, 1, 1, '#fff'); } x = nx; y = ny; } }
function cracks(g, f) { const k = f.t / f.dur; g.globalAlpha = k > .6 ? (1 - k) / .4 : 1; for (let r = 0; r < 7; r++) { let x = f.x, y = f.y, a = r / 7 * 6.283; const n = Math.floor(ease(Math.min(1, k * 2.4)) * 34); for (let i = 0; i < n; i++) { a += (hashF(i, r, 12) - .5) * .8; x += Math.cos(a) * 1.8; y += Math.sin(a) * 1.3; P(g, x, y, i < 12 ? 3 : 2, 2, '#2a1f1c'); } } }
function volcano(g, f, V, dt) { const k = f.t / f.dur; if (V.parts.length < 900 && k < .8) { V.burst(f.x, f.y - 12, 3, { c: ['#ffb52e', '#e2571f', '#ffe99a'], v: 62, v0: 24, a: -1.57, sp: .6, l: 1.6, g: 58, s: 2 }); V.burst(f.x, f.y - 16, 1, { c: ['#4d474c', '#6b6267', '#37323a'], v: 22, v0: 10, a: -1.35, sp: .35, l: 3.4, s: 4, r: 4 }); } g.globalAlpha = .3 * (1 - k); g.fillStyle = '#ff7a2e'; g.beginPath(); g.ellipse(f.x, f.y, 34, 22, 0, 0, 6.283); g.fill(); }
function meteor(g, f, V) {
  const hitT = 2.35, k = Math.min(1, f.t / hitT), d = (1 - k * k) * 430, x = f.x + d * .8, y = f.y - d;
  if (k < 1) { g.globalAlpha = .25 * k; g.fillStyle = '#000'; g.beginPath(); g.ellipse(f.x, f.y, 4 + 24 * k, 3 + 16 * k, 0, 0, 6.283); g.fill(); g.globalAlpha = 1; for (let i = 14; i >= 0; i--) { const q = i * 6; P(g, x + q * .8 - 5 + (i % 3), y - q - 5, Math.max(2, 12 - i * .7), Math.max(2, 12 - i * .7), i < 3 ? '#fff2b0' : i < 7 ? '#ffb52e' : i < 11 ? '#e2571f' : '#7a3b34'); } P(g, x - 6, y - 6, 12, 12, '#5a4b4a'); P(g, x - 4, y - 7, 8, 14, '#6f5d59'); P(g, x - 5, y - 3, 4, 4, '#8a746b'); V.burst(x + 8, y - 8, 2, { c: ['#ffb52e', '#e2571f'], v: 20, l: .7, s: 2 }); }
  if (f.t > hitT - .08 && !f.hit) { f.hit = 1; V.flash = { c: '#fff4d6', a: .95, t: 0, d: .9 }; V.shake = 26; V.sounds.push('boom'); V.burst(f.x, f.y, 150, { c: ['#ffb52e', '#e2571f', '#5a4b4a', '#fff2b0'], v: 130, v0: 20, l: 2, flat: .7, s: 2, g: 30 }); V.fx.push({ x: f.x, y: f.y, t: 0, dur: 1.4, draw: ring('#ffe0a0', 130) }); V.fx.push({ x: f.x, y: f.y, t: 0, dur: 5, draw: ember }); }
}
function ember(g, f, V) { if (Math.random() < .5) V.burst(f.x, f.y, 1, { c: ['#5b5153', '#7d7072', '#e2571f'], v: 16, v0: 6, a: -1.4, sp: .5, l: 2.4, s: 3, r: 26, ry: 16 }); }
function nuke(g, f, V) {
  const T1 = 1.5; if (f.t < T1) { const k = f.t / T1, x = f.sx + (f.x - f.sx) * k, y = f.sy + (f.y - f.sy) * k - Math.sin(k * Math.PI) * 130; P(g, x - 1, y - 2, 3, 5, '#fff'); V.burst(x, y, 2, { c: ['#ddd', '#ffcf5a'], v: 6, l: 1 }); return; }
  if (!f.hit) { f.hit = 1; V.flash = { c: '#fff', a: 1, t: 0, d: 1.3 }; V.shake = 20; V.sounds.push('boom'); V.fx.push({ x: f.x, y: f.y, t: 0, dur: 1.6, draw: ring('#ffe9c0', 110) }); }
  const k = (f.t - T1) / (f.dur - T1), h = 26 + 40 * ease(k * 1.6), a = k > .6 ? (1 - k) / .4 : 1; g.globalAlpha = a; const E = (x, y, r, q, c) => { g.fillStyle = c; g.beginPath(); g.ellipse(Math.round(x), Math.round(y), r, q, 0, 0, 6.283); g.fill(); };
  E(f.x, f.y, 24 * ease(k * 3), 10 * ease(k * 3), '#8d6f63'); P(g, f.x - 6, f.y - h, 12, h, '#b5836a'); P(g, f.x - 3, f.y - h, 5, h, '#ffcf8a'); const r = 14 + 14 * ease(k * 1.6); E(f.x, f.y - h, r * 1.25, r * .8, '#9d6a58'); E(f.x - 3, f.y - h - 3, r, r * .6, '#e39a5f'); E(f.x - 4, f.y - h - 5, r * .5, r * .3, '#ffe9b0');
}
function flood(g, f, V) { const k = f.t / f.dur, a = Math.sin(k * Math.PI), r = 90 * ease(k * 1.5); g.globalAlpha = a * .5; g.fillStyle = '#3f8bb8'; g.beginPath(); g.ellipse(f.x, f.y, r, r * .72, 0, 0, 6.283); g.fill(); g.globalAlpha = a * .9; for (let i = 0; i < 64; i++) { const an = i / 64 * 6.283, q = r + Math.sin(i * 1.7 + f.t * 8) * 3; P(g, f.x + Math.cos(an) * q, f.y + Math.sin(an) * q * .72, 4, 2, i & 1 ? '#fff' : '#a9e0ec'); } if (Math.random() < .5) V.burst(f.x, f.y, 2, { c: ['#fff', '#a9e0ec'], v: 34, a: -1.57, sp: .8, l: .7, g: 60, r: r * .8, ry: r * .5 }); }
function starship(g, f, V) { const k = Math.max(0, f.t - 1.6), y = f.y - 36 - k * k * 16, x = f.x; V.burst(x, y + 14, f.t < 1.6 ? 2 : 5, { c: ['#fff', '#7fdbe0', '#ffd95e', '#e8853a'], v: 24, a: 1.57, sp: .35, l: .9, s: 2 }); if (Math.random() < .6) V.burst(f.x, f.y - 6, 1, { c: ['#dfe6f0', '#b9c3d3'], v: 24, v0: 8, l: 2.2, flat: .3, s: 4 }); P(g, x - 3, y - 10, 7, 22, '#f4f6fb'); P(g, x + 3, y - 10, 1, 22, '#a9b5d2'); P(g, x - 2, y - 14, 5, 4, '#f4f6fb'); P(g, x - 1, y - 17, 3, 3, '#e0483e'); P(g, x - 1, y - 7, 3, 3, '#4a90d9'); P(g, x - 6, y + 5, 3, 8, '#c5d0e6'); P(g, x + 4, y + 5, 3, 8, '#93a1c2'); }
