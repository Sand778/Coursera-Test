// Dibuja el mundo: todo son puntos. WebGL para los puntos, un lienzo 2D encima para los textos.
import { PLAYER, FREE, BANDIT, COLORS, KINDS, RANKS, UKEYS, BKEYS, CARTS } from './data.js';
import { W, H, inPoly } from './worldgen.js';
import { rng, noise2, hash2 } from './rng.js';
import { units } from './sim.js';
import { pearlBig } from './icons.js';

const hex = (h) => [parseInt(h.slice(1, 3), 16) / 255, parseInt(h.slice(3, 5), 16) / 255, parseInt(h.slice(5, 7), 16) / 255];
const mix = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t];
const WHITE = [1, 0.98, 0.93], GOLD = hex(COLORS.player), BLACK = hex(COLORS.bandit), RED = [1, 0.42, 0.34];
const TAU = Math.PI * 2;

const VS = `attribute vec2 p;attribute float r;attribute vec4 c;attribute float s;
uniform vec2 cam;uniform vec2 res;uniform float z;uniform float t;varying vec4 vc;varying float vs;varying float px;
void main(){float q=r*z;if(s>1.5)q*=0.45+0.55*sin(t*0.9+p.x*0.013+p.y*0.021);
vec2 v=(p-cam)*z/res*2.0;gl_Position=vec4(v.x,-v.y,0.0,1.0);gl_PointSize=max(2.0*q+1.0,1.0);px=max(q,0.5);vc=c;vs=s;}`;
const FS = `precision mediump float;varying vec4 vc;varying float vs;varying float px;
void main(){float d=length(gl_PointCoord-0.5)*(2.0*px+1.0);float a=clamp(px+0.5-d,0.0,1.0);
if(vs>0.5&&vs<1.5){float w=clamp(px*0.26,1.0,6.0);a*=clamp(d-(px-w)+0.5,0.0,1.0);}
a*=vc.a;gl_FragColor=vec4(vc.rgb*a,a);}`;
const VS2 = `attribute vec2 p;uniform vec2 cam;uniform vec2 res;uniform float z;void main(){vec2 v=(p-cam)*z/res*2.0;gl_Position=vec4(v.x,-v.y,0.0,1.0);}`;
const FS2 = `precision mediump float;uniform vec4 c;void main(){gl_FragColor=c;}`;

const STRIDE = 8; // x y r | r g b a | estilo
class Dots {
  constructor(n = 4096) { this.a = new Float32Array(n * STRIDE); this.n = 0; }
  add(x, y, r, c, a = 1, s = 0) {
    if ((this.n + 1) * STRIDE > this.a.length) { const b = new Float32Array(this.a.length * 2); b.set(this.a); this.a = b; }
    const o = this.n++ * STRIDE, v = this.a;
    v[o] = x; v[o + 1] = y; v[o + 2] = r; v[o + 3] = c[0]; v[o + 4] = c[1]; v[o + 5] = c[2]; v[o + 6] = a; v[o + 7] = s;
  }
}

export const clearing = (kind) => ({ tribu: 24, aldea: 25, pueblo: 30, villa: 36, fortaleza: 31, ciudad: 44, capital: 52 })[kind];
const FOLK = { tribu: 7, aldea: 8, pueblo: 13, villa: 20, fortaleza: 9, ciudad: 32, capital: 44 };
const LORD = { ciudad: [3, 2], villa: [2, 1], fortaleza: [1, 2], capital: [7, 2] };

export class View {
  constructor(cv, tx) {
    this.cv = cv; this.tx = tx; this.c2 = tx.getContext('2d');
    this.cam = { x: W / 2, y: H / 2, z: 0.4 }; this.goal = null; this.vel = { x: 0, y: 0 };
    this.t = 0; this.anims = []; this.floats = []; this.labels = new Map(); this.inset = { top: 0, bottom: 0 };
    this.dyn = new Dots(6000);
    const o = { alpha: false, antialias: false, powerPreference: 'low-power' };
    this.gl = cv.getContext('webgl', o) || cv.getContext('experimental-webgl', o);
    if (this.gl) this.initGL(); else this.flat = cv.getContext('2d');
    cv.addEventListener('webglcontextlost', (e) => e.preventDefault());
    cv.addEventListener('webglcontextrestored', () => { this.initGL(); if (this.g) this.setGame(this.g); });
  }
  initGL() {
    const gl = this.gl, prog = (v, f) => {
      const p = gl.createProgram();
      for (const [k, src] of [[gl.VERTEX_SHADER, v], [gl.FRAGMENT_SHADER, f]]) { const s = gl.createShader(k); gl.shaderSource(s, src); gl.compileShader(s); gl.attachShader(p, s); }
      gl.linkProgram(p); return p;
    };
    this.pd = prog(VS, FS); this.pm = prog(VS2, FS2);
    const loc = (p, us, as) => { const o = {}; us.forEach((u) => { o[u] = gl.getUniformLocation(p, u); }); as.forEach((a) => { o['a_' + a] = gl.getAttribLocation(p, a); }); return o; };
    this.ld = loc(this.pd, ['cam', 'res', 'z', 't'], ['p', 'r', 'c', 's']); this.lm = loc(this.pm, ['cam', 'res', 'z', 'c'], ['p']);
    this.bStatic = gl.createBuffer(); this.bDyn = gl.createBuffer(); this.bMesh = gl.createBuffer();
    gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
  }
  resize() {
    const d = Math.min(window.devicePixelRatio || 1, 2.5), w = window.innerWidth, h = window.innerHeight;
    this.dpr = d; this.w = w; this.h = h;
    for (const c of [this.cv, this.tx]) { c.width = Math.round(w * d); c.height = Math.round(h * d); c.style.width = w + 'px'; c.style.height = h + 'px'; }
    this.minZ = Math.min(w / (W * 0.98), (h - 150) / (H * 0.98)); this.labels.clear(); this.clampCam();
  }
  ownerColor(o) { return o === PLAYER ? GOLD : o === FREE ? hex(COLORS.free) : o === BANDIT ? BLACK : hex(COLORS.kings[this.g.K(o).color]); }
  dotColor(t, n) {
    const land = this.pal.land, c = this.ownerColor(t.owner);
    return mix(land, c, t.owner === FREE ? 0.3 + n * 0.24 : 0.52 + n * 0.4);
  }

  // ---------- Capa fija ----------
  setGame(g) {
    this.g = g; const p = g.world.pal;
    this.pal = { sea: hex(p.sea), land: hex(p.land), deep: hex(p.deep), foam: hex(p.foam) };
    this.anims = []; this.floats = []; this.labels.clear();
    const D = new Dots(24000), geo = g.geo, nz = noise2(g.s.seed % 7777), cells = geo.cells;
    const tri = [];
    for (const c of cells) for (let i = 0; i < c.poly.length; i++) { const a = c.poly[i], b = c.poly[(i + 1) % c.poly.length]; tri.push(c.x, c.y, a[0], a[1], b[0], b[1]); }
    this.tri = new Float32Array(tri);
    // Mar
    for (let y = -400; y < H + 400; y += 38) for (let x = -500 + ((y / 38) % 2) * 19; x < W + 500; x += 38) {
      if (cells.some((c) => Math.abs(c.x - x) < 190 && Math.abs(c.y - y) < 190 && inPoly(c.poly, x, y))) continue;
      D.add(x + (hash2(x, y) % 9) - 4, y + (hash2(y, x) % 9) - 4, 1.9, this.pal.foam, 0.75, 2);
    }
    // Costa
    for (const c of cells) for (const e of c.edges) if (e.to < 0) {
      let acc = 0;
      for (let i = 0; i < e.pts.length - 1; i++) {
        const a = e.pts[i], b = e.pts[i + 1], l = Math.hypot(b[0] - a[0], b[1] - a[1]);
        for (let q = -acc; q < l; q += 8) if (q >= 0) D.add(a[0] + ((b[0] - a[0]) * q) / l, a[1] + ((b[1] - a[1]) * q) / l, 2.1, this.pal.foam, 1);
        acc = (acc + l) % 8;
      }
    }
    // Semitono: cada territorio es un campo de puntos de su dueño
    this.range = [];
    const S = 11.5;
    for (const c of cells) {
      const t = g.T(c.id), from = D.n, R0 = clearing(t.kind);
      let x0 = 1e9, y0 = 1e9, x1 = -1e9, y1 = -1e9, far = 1;
      for (const q of c.poly) { x0 = Math.min(x0, q[0]); y0 = Math.min(y0, q[1]); x1 = Math.max(x1, q[0]); y1 = Math.max(y1, q[1]); far = Math.max(far, Math.hypot(q[0] - c.x, q[1] - c.y)); }
      const seg = c.poly;
      for (let j = Math.floor(y0 / (S * 0.866)); j * S * 0.866 < y1; j++) for (let i = Math.floor(x0 / S); i * S < x1; i++) {
        const x = (i + (j & 1) * 0.5) * S, y = j * S * 0.866, dc = Math.hypot(x - c.x, y - c.y);
        if (dc < R0 + 5 || !inPoly(seg, x, y)) continue;
        let de = 1e9;
        for (let k = 0; k < seg.length; k++) { const a = seg[k], b = seg[(k + 1) % seg.length], ux = b[0] - a[0], uy = b[1] - a[1], u = Math.max(0, Math.min(1, ((x - a[0]) * ux + (y - a[1]) * uy) / (ux * ux + uy * uy || 1))); de = Math.min(de, Math.hypot(x - a[0] - ux * u, y - a[1] - uy * u)); }
        if (de < 5.5) continue;
        const n = nz(x / 70, y / 70), edge = Math.min(1, (de - 5.5) / 26);
        D.add(x, y, (1.7 + n * 2.6) * (0.62 + 0.38 * edge) + (1 - dc / far) * 1.0, this.dotColor(t, n), 1);
      }
      this.range.push([from, D.n]);
    }
    // Caminos
    for (const c of cells) for (const e of c.adj) if (c.id < e.to) {
      const a = clearing(g.T(c.id).kind) + 8, b = clearing(g.T(e.to).kind) + 8, L = e.len;
      for (let q = a; q < L - b; q += e.sea ? 15 : 12) { const [x, y] = g.along(c.id, e.to, q / L); D.add(x, y, e.sea ? 1.8 : 1.7, e.sea ? this.pal.foam : this.pal.deep, e.sea ? 1 : 0.85); }
    }
    this.D = D; this.noise = nz;
    this.look = g.s.T.map((t) => t.owner);
    if (this.gl) {
      const gl = this.gl;
      gl.bindBuffer(gl.ARRAY_BUFFER, this.bMesh); gl.bufferData(gl.ARRAY_BUFFER, this.tri, gl.STATIC_DRAW);
      gl.bindBuffer(gl.ARRAY_BUFFER, this.bStatic); gl.bufferData(gl.ARRAY_BUFFER, D.a.subarray(0, D.n * STRIDE), gl.DYNAMIC_DRAW);
    }
    // Vecinos que deambulan
    this.folk = cells.map((c) => { const r = rng(c.id * 97 + 5), n = FOLK[g.T(c.id).kind], R = clearing(g.T(c.id).kind) - 5; return Array.from({ length: n }, () => { const q = Math.sqrt(r()) * R, a = r() * TAU; return { x: Math.cos(a) * q, y: Math.sin(a) * q, w: 3 + r() * 5, f: 0.25 + r() * 0.5, h: r() * TAU, s: 1.7 + r() * 0.9, l: r() }; }); });
  }
  // La conquista se extiende como una ola de color
  repaint(id) { this.anims = this.anims.filter((a) => a.id !== id); this.anims.push({ id, t: 0, done: false }); this.look[id] = this.g.T(id).owner; }
  stepAnims(dt) {
    for (const a of this.anims) {
      a.t += dt; const c = this.g.geo.cells[a.id], t = this.g.T(a.id), [f, e] = this.range[a.id], v = this.D.a, R = a.t * 170;
      a.done = R > 260;
      for (let i = f; i < e; i++) {
        const o = i * STRIDE, d = Math.hypot(v[o] - c.x, v[o + 1] - c.y);
        if (d > R) continue;
        const n = this.noise(v[o] / 70, v[o + 1] / 70), k = this.dotColor(t, n), w = a.done ? 0 : Math.max(0, 1 - (R - d) / 60), q = mix(k, WHITE, w * 0.7);
        v[o + 3] = q[0]; v[o + 4] = q[1]; v[o + 5] = q[2];
      }
      if (this.gl) { const gl = this.gl; gl.bindBuffer(gl.ARRAY_BUFFER, this.bStatic); gl.bufferSubData(gl.ARRAY_BUFFER, f * STRIDE * 4, v.subarray(f * STRIDE, e * STRIDE)); }
    }
    this.anims = this.anims.filter((a) => !a.done);
  }

  // ---------- Cámara ----------
  toWorld(px, py) { return [(px - this.w / 2) / this.cam.z + this.cam.x, (py - this.h / 2) / this.cam.z + this.cam.y]; }
  toScreen(x, y) { return [(x - this.cam.x) * this.cam.z + this.w / 2, (y - this.cam.y) * this.cam.z + this.h / 2]; }
  clampCam() { const c = this.cam; c.z = Math.max(this.minZ, Math.min(4, c.z)); const mx = Math.max(0, W / 2 - this.w / 2 / c.z + 120), my = Math.max(0, H / 2 - this.h / 2 / c.z + 260 / c.z); c.x = Math.max(W / 2 - mx, Math.min(W / 2 + mx, c.x)); c.y = Math.max(H / 2 - my, Math.min(H / 2 + my, c.y)); }
  pan(dx, dy) { this.goal = null; this.cam.x -= dx / this.cam.z; this.cam.y -= dy / this.cam.z; this.clampCam(); }
  zoomAt(px, py, k) { this.goal = null; const [x, y] = this.toWorld(px, py); this.cam.z = Math.max(this.minZ, Math.min(4, this.cam.z * k)); const [u, v] = this.toWorld(px, py); this.cam.x += x - u; this.cam.y += y - v; this.clampCam(); }
  focus(x, y, z = Math.max(0.85, this.cam.z), slow = 1) { this.goal = { x, y: y + (this.inset.bottom - this.inset.top) / 2 / z, z, k: 5 / slow }; this.vel.x = this.vel.y = 0; }
  focusT(id, z, slow) { const c = this.g.geo.cells[id]; this.focus(c.x, c.y, z, slow); }
  overview(slow = 1) { this.goal = { x: W / 2, y: H / 2 + (this.inset.bottom - this.inset.top) / 2 / this.minZ, z: this.minZ, k: 5 / slow }; }

  // ---------- Selección ----------
  pick(px, py) {
    const g = this.g; let best = null, bd = 26;
    for (const a of g.s.armies) { if (a.st === 'battle' || (a.o === BANDIT)) continue; const [x, y] = this.toScreen(...this.armyAt(a)), d = Math.hypot(x - px, y - py) - Math.min(14, this.armyR(units(a.u)) * this.cam.z * 0.5); if (d < bd && (a.o === PLAYER || d < 12)) { bd = d; best = { army: a.id }; } }
    if (best) return best;
    const [x, y] = this.toWorld(px, py); let t = null;
    for (const c of g.geo.cells) if (Math.hypot(c.x - x, c.y - y) < 260 && inPoly(c.poly, x, y)) { t = c.id; break; }
    if (t === null) { let m = 40 / this.cam.z; for (const c of g.geo.cells) { const d = Math.hypot(c.x - x, c.y - y); if (d < m) { m = d; t = c.id; } } }
    return t === null ? null : { terr: t };
  }
  armyR(n) { return 5.5 + Math.sqrt(Math.min(60, n)) * 3.1; }
  armyAt(a) {
    const [x, y] = this.g.armyPos(a);
    if (a.st === 'move' && a.pos > 0) return [x, y];
    const R = clearing(this.g.T(a.t).kind) + this.armyR(units(a.u)) + 7;
    const slot = a.o === BANDIT ? 2.95 : a.o === PLAYER ? -0.4 - this.slotOf(a) * 0.95 : 3.6 + this.slotOf(a) * 0.95;
    return [x + Math.cos(slot) * R, y + Math.sin(slot) * R];
  }
  slotOf(a) { let n = 0; const me = a.o === PLAYER; for (const b of this.g.s.armies) { if (b === a) break; if (b.o !== BANDIT && (b.o === PLAYER) === me && b.t === a.t && b.st !== 'dead' && !(b.st === 'move' && b.pos > 0)) n++; } return n; }

  // ---------- Cuadro ----------
  insignia(x, y, R, c, rank, ringA = 1) {
    const d = this.dyn, q = RANKS[rank];
    d.add(x, y, R, c);
    if (q.ring >= 1) d.add(x, y, R * 1.55, c, ringA, 1);
    if (q.ring >= 3) d.add(x, y, R * 1.95, c, ringA, 1);
    const n = q.pearls;
    for (let i = 0; i < n; i++) { const a = -Math.PI / 2 + (n === 1 ? 0 : (i / (n - 1) - 0.5) * Math.min(2.7, 0.55 * n)); const big = pearlBig(i, n) ? 1.18 : 0.82; d.add(x + Math.cos(a) * R * 2.45, y + Math.sin(a) * R * 2.45, R * 0.36 * big, c); }
  }
  cluster(x, y, u, c, seed, amp = 0.8) {
    const n = units(u), show = Math.max(1, Math.min(60, Math.round(n))), k = n > 0 ? show / n : 1, d = this.dyn, t = this.t;
    const list = [Math.round(u.c * k), Math.round(u.a * k), Math.round(u.l * k)]; list.push(Math.max(0, show - list[0] - list[1] - list[2]));
    let i = 0; const grow = 1 + Math.min(0.5, Math.max(0, n - 60) / 500), minR = 1.5 / this.cam.z, edge = mix(c, [0, 0, 0], 0.55);
    for (let ty = 3; ty >= 0; ty--) for (let j = 0; j < list[ty]; j++, i++) {
      const a = i * 2.39996 + seed, r = Math.sqrt(i + 0.4) * 3.7 * grow, w = Math.sin(t * 2.2 + i * 1.7 + seed) * amp;
      const px = x + Math.cos(a) * r + w, py = y + Math.sin(a) * r + Math.cos(t * 1.9 + i) * amp;
      const R = Math.max(minR, (ty === 0 ? 2.9 : 2.1) * grow);
      d.add(px, py, R + 0.8, edge, 0.9);
      if (ty === 1) d.add(px, py, R + 0.3, mix(c, WHITE, 0.35), 1, 1); // arqueros: aro
      else { d.add(px, py, R, c); if (ty === 2) d.add(px, py, R * 0.42, WHITE); if (ty === 0) d.add(px, py, R * 0.5, edge); }
    }
  }
  frame(dt, ui) {
    const g = this.g; if (!g) return;
    this.t += dt;
    const c = this.cam;
    if (this.goal) { const q = this.goal, k = 1 - Math.exp(-dt * q.k); c.x += (q.x - c.x) * k; c.y += (q.y - c.y) * k; c.z *= Math.pow(q.z / c.z, k); if (Math.abs(q.z - c.z) < 0.002 && Math.hypot(q.x - c.x, q.y - c.y) < 0.5) this.goal = null; }
    else if (Math.abs(this.vel.x) + Math.abs(this.vel.y) > 4) { this.cam.x -= (this.vel.x * dt) / c.z; this.cam.y -= (this.vel.y * dt) / c.z; const f = Math.exp(-dt * 4.5); this.vel.x *= f; this.vel.y *= f; this.clampCam(); }
    for (const t of g.s.T) if (this.look[t.id] !== t.owner) this.repaint(t.id);
    if (this.anims.length) this.stepAnims(dt);
    this.buildDyn(ui); this.draw(); this.text(ui, dt);
  }
  visible(x, y, m) { const c = this.cam; return Math.abs(x - c.x) < this.w / 2 / c.z + m && Math.abs(y - c.y) < this.h / 2 / c.z + m; }

  buildDyn(ui) {
    const g = this.g, d = this.dyn, z = this.cam.z, t = this.t, P = this.pal; d.n = 0;
    const detail = z > 0.42;
    // Territorio elegido y destinos posibles
    const outline = (id, col, a, sp = 9) => {
      const c = g.geo.cells[id]; let acc = 0;
      for (let i = 0; i < c.poly.length; i++) { const p = c.poly[i], q = c.poly[(i + 1) % c.poly.length], l = Math.hypot(q[0] - p[0], q[1] - p[1]); for (let s = sp - acc; s <= l; s += sp) d.add(p[0] + ((q[0] - p[0]) * s) / l, p[1] + ((q[1] - p[1]) * s) / l, Math.max(2.3, 1.5 / z), col, a); acc = (acc + l) % sp; }
    };
    if (ui.goalT !== undefined && ui.goalT !== null && ui.goalT !== ui.sel) outline(ui.goalT, GOLD, 0.45 + 0.4 * Math.sin(t * 3.4));
    if (ui.sel !== null && ui.sel !== undefined) outline(ui.sel, WHITE, 0.85 + 0.15 * Math.sin(t * 4));
    if (ui.from !== null && ui.from !== undefined) outline(ui.from, GOLD, 1);
    // Rutas de comercio
    for (const r of g.s.routes) {
      const path = this.routeLine(r), n = path.length;
      for (let i = 0; i < n; i++) d.add(path[i][0], path[i][1], Math.max(1.5, 1 / z), GOLD, r.blocked ? 0.2 : 0.55);
    }
    for (const line of ui.lines || []) for (const q of line.pts) d.add(q[0], q[1], Math.max(2.2, 1.5 / z), line.c === 'red' ? RED : WHITE, 0.55 + 0.45 * Math.sin(t * 5 - q[2] * 0.05));
    // Asentamientos
    for (const T of g.s.T) {
      const c = g.geo.cells[T.id]; if (!this.visible(c.x, c.y, 90)) continue;
      const R = clearing(T.kind), oc = this.ownerColor(T.owner), pup = T.owner > 0 && g.K(T.owner).puppet;
      d.add(c.x, c.y, R + 2.5, mix(P.land, oc, 0.35)); d.add(c.x, c.y, R, P.deep);
      if (T.sack > g.s.day && detail) for (let i = 0; i < 7; i++) { const q = (t * 0.35 + i / 7) % 1; d.add(c.x + Math.sin(i * 9 + t * 0.4) * R * 0.5, c.y - q * R * 1.5, 3 + q * 4, [0.35, 0.33, 0.33], (1 - q) * 0.5); }
      if (T.wall) { const n = Math.round((R * TAU) / (T.wall >= 3 ? 8 : T.wall === 2 ? 11 : 16)); for (let i = 0; i < n; i++) { const a = (i / n) * TAU; d.add(c.x + Math.cos(a) * (R + 3), c.y + Math.sin(a) * (R + 3), Math.max(2.4, 1.1 / z) + (T.wall >= 4 && i % 3 === 0 ? 1.4 : 0), mix(oc, WHITE, 0.45)); } }
      if (pup) for (let i = 0; i < 14; i++) { const a = (i / 14) * TAU + t * 0.2; d.add(c.x + Math.cos(a) * (R + 9), c.y + Math.sin(a) * (R + 9), 1.7, GOLD, 0.9); }
      const fight = g.battleAt(T.id);
      if (detail && !fight) {
        let gold = 0; for (const b of BKEYS) gold += T.biz[b] || 0;
        const f = this.folk[T.id], my = T.id === g.s.home, soft = mix(oc, WHITE, 0.25);
        for (let i = 0; i < f.length; i++) { const q = f[i], x = q.x + Math.sin(t * q.f + q.h) * q.w, y = q.y + Math.cos(t * q.f * 0.8 + q.h * 2) * q.w; if ((my || LORD[T.kind]) && Math.hypot(x, y) < 11) continue; const mine = i < gold && T.owner !== PLAYER; d.add(c.x + x, c.y + y, mine ? q.s + 0.7 : q.s, mine ? GOLD : mix(P.deep, soft, 0.45 + q.l * 0.4)); }
      }
      if (!fight) {
        const L = LORD[T.kind];
        if (L && T.id !== g.s.home) { const RR = Math.max(T.kind === 'capital' ? 6.4 : 4.2, 2.2 / z); d.add(c.x, c.y, RR * 2.1, P.deep); this.lord(c.x, c.y + (L[0] ? RR * 0.5 : 0), RR, oc, L); }
        else if (!detail && T.id !== g.s.home) d.add(c.x, c.y, Math.max(5, 1.8 / z), oc);
      }
    }
    // Tú
    if (!g.battleAt(g.s.home)) { const h = g.geo.cells[g.s.home], R = Math.max(5.4, 3.4 / z); d.add(h.x, h.y, R * 2.2, P.deep, 0.9); const pu = (t * 0.7) % 1; d.add(h.x, h.y, R * (1.6 + pu * 3), GOLD, (1 - pu) * 0.5, 1); this.insignia(h.x, h.y + (RANKS[g.s.p.rank].pearls ? R * 0.5 : 0), R, GOLD, g.s.p.rank); }
    // Batallas
    for (const b of g.s.battles) this.battle(b);
    // Caravanas
    if (z > 0.3) for (const r of g.s.routes) { if (r.blocked) continue; const n = r.lvl + 2, u = r.at0 ?? r.at, e = r.path[0] !== undefined && g.edge(u, r.path[0]); if (!e) continue; for (let i = 0; i < n; i++) { const s = r.pos - i * 7.5; if (s < 0) continue; const [x, y] = g.along(u, r.path[0], Math.min(1, s / e.len)), R = Math.max(i ? 2.5 : 3.1, (i ? 1.3 : 1.8) / z); d.add(x, y, R + 1.1, P.deep); d.add(x, y, R, i && r.qty ? WHITE : GOLD); } if (r.guard) { const [x, y] = g.along(u, r.path[0], Math.min(1, r.pos / e.len)); d.add(x, y, 7, GOLD, 0.7, 1); } }
    // Ejércitos
    for (const a of g.s.armies) {
      if (a.st === 'battle' || a.st === 'dead') continue; const n = units(a.u); if (n < 0.5) continue;
      const [x, y] = this.armyAt(a); if (!this.visible(x, y, 60)) continue;
      const R = this.armyR(n);
      d.add(x, y, R + 3.5, P.deep, 0.86);
      if (a.o === BANDIT) d.add(x, y, R + 5, RED, 0.55 + 0.25 * Math.sin(t * 3), 1);
      if (ui.army === a.id) for (let i = 0; i < 16; i++) { const q = (i / 16) * TAU + t * 0.7; d.add(x + Math.cos(q) * (R + 8), y + Math.sin(q) * (R + 8), Math.max(2, 1.3 / z), WHITE); }
      this.cluster(x, y, a.u, this.ownerColor(a.o), a.id, a.st === 'move' ? 1.3 : 0.6);
    }
  }
  lord(x, y, R, c, [n, ring]) {
    const d = this.dyn; d.add(x, y, R, c); if (ring > 1) d.add(x, y, R * 1.5, c, 1, 1);
    for (let i = 0; i < n; i++) { const a = -Math.PI / 2 + (n === 1 ? 0 : (i / (n - 1) - 0.5) * Math.min(2.7, 0.55 * n)); d.add(x + Math.cos(a) * R * 2.3, y + Math.sin(a) * R * 2.3, R * 0.34 * (pearlBig(i, n) ? 1.18 : 0.82), c); }
  }
  battle(b) {
    const g = this.g, d = this.dyn, t = this.t, c = g.geo.cells[b.t], A = g.side(b, 'a'), D = g.side(b, 'd');
    if (!this.visible(c.x, c.y, 120)) return;
    const push = Math.sin(t * 3.1) * 3, ra = this.armyR(units(A)), rd = this.armyR(units(D)), gap = 2;
    for (let i = 0; i < 30; i++) { const q = (i / 30) * TAU + t * 0.5; d.add(c.x + Math.cos(q) * 60, c.y + Math.sin(q) * 60, Math.max(2.6 + Math.sin(t * 6 + i) * 0.6, 1.4 / this.cam.z), RED); }
    this.cluster(c.x - ra - gap + push, c.y, A, this.ownerColor(b.A), b.id, 2.4);
    this.cluster(c.x + rd + gap + push, c.y, D, this.ownerColor(b.D), b.id + 9, 2.4);
    for (let i = 0; i < 9; i++) { const q = (t * 1.6 + i * 0.37) % 1, h = hash2(i, Math.floor(t * 1.6 + i * 0.37) + b.id); d.add(c.x + push + ((h % 40) - 20) * 0.6, c.y + (((h >> 8) % 60) - 30) * 0.9, 1 + q * 3.4, WHITE, (1 - q) * 0.95); }
  }
  routeLine(r) {
    const k = r.a + ':' + r.b + ':' + (r.path2 || '');
    if (r._k === k && r._l) return r._l;
    const p = this.g.tradePath(r.a, r.b) || [];
    const l = this.trace(r.a, p, 15);
    Object.defineProperty(r, '_l', { value: l, writable: true, enumerable: false, configurable: true }); Object.defineProperty(r, '_k', { value: k, writable: true, enumerable: false, configurable: true });
    return l;
  }
  trace(from, path, sp = 13) { const o = []; let u = from, acc = 0; for (const v of path) { const L = this.g.edge(u, v).len; for (let s = 0; s < L; s += sp) { const q = this.g.along(u, v, s / L); o.push([q[0], q[1], acc + s]); } acc += L; u = v; } return o; }

  draw() {
    const P = this.pal, c = this.cam, z = c.z * this.dpr, res = [this.cv.width, this.cv.height];
    if (!this.gl) return this.drawFlat();
    const gl = this.gl; gl.viewport(0, 0, res[0], res[1]); gl.clearColor(...P.sea, 1); gl.clear(gl.COLOR_BUFFER_BIT);
    gl.useProgram(this.pm); gl.uniform2f(this.lm.cam, c.x, c.y); gl.uniform2f(this.lm.res, res[0], res[1]); gl.uniform1f(this.lm.z, z); gl.uniform4f(this.lm.c, ...P.land, 1);
    gl.bindBuffer(gl.ARRAY_BUFFER, this.bMesh); gl.enableVertexAttribArray(this.lm.a_p); gl.vertexAttribPointer(this.lm.a_p, 2, gl.FLOAT, false, 0, 0); gl.drawArrays(gl.TRIANGLES, 0, this.tri.length / 2); gl.disableVertexAttribArray(this.lm.a_p);
    const L = this.ld; gl.useProgram(this.pd); gl.uniform2f(L.cam, c.x, c.y); gl.uniform2f(L.res, res[0], res[1]); gl.uniform1f(L.z, z); gl.uniform1f(L.t, this.t);
    const bind = () => { const B = STRIDE * 4; for (const [a, n, o] of [[L.a_p, 2, 0], [L.a_r, 1, 8], [L.a_c, 4, 12], [L.a_s, 1, 28]]) { gl.enableVertexAttribArray(a); gl.vertexAttribPointer(a, n, gl.FLOAT, false, B, o); } };
    gl.bindBuffer(gl.ARRAY_BUFFER, this.bStatic); bind(); gl.drawArrays(gl.POINTS, 0, this.D.n);
    gl.bindBuffer(gl.ARRAY_BUFFER, this.bDyn); gl.bufferData(gl.ARRAY_BUFFER, this.dyn.a.subarray(0, this.dyn.n * STRIDE), gl.DYNAMIC_DRAW); bind(); gl.drawArrays(gl.POINTS, 0, this.dyn.n);
  }
  // Respaldo sin WebGL: más lento, pero se juega
  drawFlat() {
    const x = this.flat, P = this.pal, z = this.cam.z * this.dpr, css = (c, a) => `rgba(${c.map((v) => Math.round(v * 255)).join(',')},${a})`;
    x.setTransform(1, 0, 0, 1, 0, 0); x.fillStyle = css(P.sea, 1); x.fillRect(0, 0, this.cv.width, this.cv.height);
    x.setTransform(z, 0, 0, z, this.cv.width / 2 - this.cam.x * z, this.cv.height / 2 - this.cam.y * z);
    x.fillStyle = css(P.land, 1); x.beginPath(); for (const c of this.g.geo.cells) { c.poly.forEach((p, i) => (i ? x.lineTo(p[0], p[1]) : x.moveTo(p[0], p[1]))); x.closePath(); } x.fill();
    for (const D of [this.D, this.dyn]) { const v = D.a; for (let i = 0; i < D.n; i++) { const o = i * STRIDE; if (!this.visible(v[o], v[o + 1], 60)) continue; const s = v[o + 7]; const k = css([v[o + 3], v[o + 4], v[o + 5]], v[o + 6]); x.beginPath(); x.arc(v[o], v[o + 1], v[o + 2], 0, TAU); if (s === 1) { x.strokeStyle = k; x.lineWidth = v[o + 2] * 0.26; x.stroke(); } else { x.fillStyle = k; x.fill(); } } }
  }

  // ---------- Textos ----------
  label(txt, size, color, bg, font = 'Grenze Gotisch', weight = 600) {
    const k = txt + size + color + bg + font; let e = this.labels.get(k);
    if (e) return e;
    const c = document.createElement('canvas'), x = c.getContext('2d'), f = `${weight} ${size * this.dpr}px "${font}"`; x.font = f;
    const pad = 5 * this.dpr, w = Math.ceil(x.measureText(txt).width + pad * 2), h = Math.ceil(size * this.dpr * 1.35 + pad); c.width = w; c.height = h;
    x.font = f; x.textBaseline = 'middle'; x.lineJoin = 'round'; x.lineWidth = 4.5 * this.dpr; x.strokeStyle = bg; x.strokeText(txt, pad, h / 2); x.fillStyle = color; x.fillText(txt, pad, h / 2);
    if (this.labels.size > 500) this.labels.clear();
    e = { c, w: w / this.dpr, h: h / this.dpr }; this.labels.set(k, e); return e;
  }
  put(e, x, y, a = 1) { const c = this.c2; c.globalAlpha = a; c.drawImage(e.c, Math.round((x - e.w / 2) * this.dpr), Math.round((y - e.h / 2) * this.dpr)); }
  float(t, txt, kind) { const c = this.g.geo.cells[t]; const near = this.floats.filter((f) => f.t === t && f.age < 0.5).length; this.floats.push({ t, x: c.x, y: c.y, txt, kind, age: -near * 0.35 }); if (this.floats.length > 30) this.floats.shift(); }
  text(ui, dt) {
    const x = this.c2, g = this.g, z = this.cam.z, bg = g.world.pal.deep; x.setTransform(1, 0, 0, 1, 0, 0); x.clearRect(0, 0, this.tx.width, this.tx.height);
    if (ui.quiet) return;
    const names = z > 0.5;
    for (const T of g.s.T) {
      const c = g.geo.cells[T.id]; if (!this.visible(c.x, c.y, 100)) continue;
      const [px, py] = this.toScreen(c.x, c.y), R = clearing(T.kind) * z, big = T.kind === 'capital' || T.id === g.s.home;
      const tag = ui.tags && ui.tags[T.id];
      if (tag) { this.put(this.label(tag.t, tag.hot ? 17 : 14, tag.hot ? COLORS.player : tag.bad ? '#ff8a78' : '#fffaf0', bg, 'Alegreya Sans', 700), px, py - R - 13); }
      if (names || big || T.id === ui.sel) { const s = big ? 18 : KINDS[T.kind].size > 2 ? 16 : 14; this.put(this.label(T.name, s, T.owner === PLAYER || T.id === g.s.home ? COLORS.player : '#fffaf0', bg), px, py + R + 13); }
    }
    for (const a of g.s.armies) { if (a.st === 'battle' || a.st === 'dead' || (z < 0.5 && a.o !== PLAYER && a.o !== BANDIT)) continue; const n = Math.ceil(units(a.u)); if (n < 1) continue; const [wx, wy] = this.armyAt(a); if (!this.visible(wx, wy, 40)) continue; const [px, py] = this.toScreen(wx, wy); this.put(this.label(String(n), 14, a.o === PLAYER ? COLORS.player : a.o === BANDIT ? '#ff8a78' : '#fffaf0', bg, 'Alegreya Sans', 700), px, py - this.armyR(n) * z - 9); }
    for (const b of g.s.battles) { const c = g.geo.cells[b.t], [px, py] = this.toScreen(c.x, c.y); if (!this.visible(c.x, c.y, 80) || z < 0.35) continue; this.put(this.label(Math.ceil(units(g.side(b, 'a'))) + ' vs ' + Math.ceil(units(g.side(b, 'd'))), 15, '#fffaf0', bg, 'Alegreya Sans', 700), px, py - 62 * z - 10); }
    for (const f of this.floats) { f.age += dt; if (f.age < 0) continue; const [px, py] = this.toScreen(f.x, f.y), q = f.age / 1.7; this.put(this.label(f.txt, 16, f.kind === 'gold' ? COLORS.player : f.kind === 'bad' ? '#ff8a78' : '#fffaf0', bg, 'Alegreya Sans', 700), px, py - 26 * z - q * 38, Math.max(0, 1 - q * q)); }
    this.floats = this.floats.filter((f) => f.age < 1.7); x.globalAlpha = 1;
  }
}
export { CARTS, UKEYS };
