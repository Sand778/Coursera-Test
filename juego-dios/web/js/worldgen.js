// Generación de mundos: continentes, montañas, clima, ríos y nombres.
import { W, H, B, isWater } from './data.js';
import { RNG, Noise, hashStr } from './rng.js';
import { landName, worldName } from './names.js';

export const WORLD_TYPES = [
  { id: 'azar', name: 'Sorpresa' },
  { id: 'continentes', name: 'Continentes' },
  { id: 'pangea', name: 'Pangea' },
  { id: 'archipielago', name: 'Archipiélago' },
  { id: 'dos', name: 'Dos mundos' },
  { id: 'interior', name: 'Mar interior' },
];
const N = W * H;
export const idx = (x, y) => y * W + x;
export const inb = (x, y) => x >= 0 && y >= 0 && x < W && y < H;
const DX = [1, -1, 0, 0, 1, 1, -1, -1], DY = [0, 0, 1, -1, 1, -1, 1, -1];
export const DIRS = { DX, DY };

function makeBlobs(rng, type) {
  const bl = [];
  const add = (x, y, r, w = 1) => bl.push({ x, y, rx: r * rng.range(.8, 1.35), ry: r * rng.range(.7, 1.05), a: rng.range(0, 3.14), w });
  const cx = W / 2, cy = H / 2;
  if (type === 'pangea') {
    const n = rng.int(5, 7), base = rng.range(0, 6.28);
    add(cx, cy, 24);
    for (let i = 0; i < n; i++) { const a = base + i / n * 6.28 + rng.range(-.3, .3); add(cx + Math.cos(a) * rng.range(16, 42), cy + Math.sin(a) * rng.range(12, 26), rng.range(13, 22)); }
  } else if (type === 'archipielago') {
    const n = rng.int(26, 36), pts = [];
    for (let i = 0, k = 0; i < 900 && k < n; i++) {
      const x = rng.range(13, W - 13), y = rng.range(11, H - 11);
      if (pts.every(p => Math.hypot(p.x - x, p.y - y) > 17)) { pts.push({ x, y }); add(x, y, rng.range(4, 8.5)); k++; }
    }
  } else if (type === 'dos') {
    for (const side of [0, 1]) {
      const bx = side ? W * .75 : W * .25, by = cy + rng.range(-8, 8), n = rng.int(3, 5);
      add(bx, by, rng.range(17, 22));
      for (let i = 0; i < n; i++) add(bx + rng.range(-20, 20), by + rng.range(-32, 32), rng.range(9, 16));
    }
  } else if (type === 'interior') {
    const n = rng.int(8, 10), gap = rng.range(0, 6.28);
    for (let i = 0; i < n; i++) { const a = gap + (i + .7) / (n + .9) * 6.28; add(cx + Math.cos(a) * rng.range(46, 56), cy + Math.sin(a) * rng.range(27, 34), rng.range(13, 19)); }
    for (let i = 0; i < 3; i++) add(cx + rng.range(-22, 22), cy + rng.range(-12, 12), rng.range(4, 7));
  } else {
    const n = rng.int(3, 6), pts = [];
    let tries = 0;
    while (pts.length < n && tries++ < 400) {
      const x = rng.range(26, W - 26), y = rng.range(20, H - 20);
      if (pts.every(p => Math.hypot(p.x - x, (p.y - y) * 1.25) > 168 / n + 8)) pts.push({ x, y });
    }
    for (const p of pts) {
      const r = rng.range(14, 23);
      add(p.x, p.y, r);
      const m = rng.int(1, 4);
      for (let i = 0; i < m; i++) { const a = rng.range(0, 6.28); add(p.x + Math.cos(a) * r * .95, p.y + Math.sin(a) * r * .9, r * rng.range(.4, .75)); }
    }
    const isl = rng.int(3, 8);
    for (let i = 0; i < isl; i++) add(rng.range(12, W - 12), rng.range(12, H - 12), rng.range(3.5, 7));
  }
  return bl;
}

export function classify(w, i) {
  const x = i % W, y = (i / W) | 0;
  const e = w.elev[i], t = w.temp[i], m = w.moist[i];
  const lat = Math.abs(y / (H - 1) * 2 - 1);
  if (e < 0) {
    if (t < .1 && lat > .86) return B.HIELO;
    return e < -.42 ? B.HONDO : e < -.13 ? B.OCEANO : B.COSTA;
  }
  if (w.scar[i] === 1) return B.YERMO;
  if (w.scar[i] === 2) return B.LAVA;
  if (e > .8) return B.PICO;
  if (e > .6) return t < .22 ? B.PICO : B.MONTANA;
  if (t < .13) return B.NIEVE;
  if (t < .24) return m > .5 && e < .5 ? B.TAIGA : B.TUNDRA;
  if (e > .44) return B.COLINA;
  if (e < .035 && t > .3) {
    for (let d = 0; d < 4; d++) { const nx = x + DX[d], ny = y + DY[d]; if (inb(nx, ny) && w.elev[idx(nx, ny)] < 0) return B.PLAYA; }
  }
  if (t < .42) return m > .46 ? B.TAIGA : B.PRADERA;
  if (t > .7) {
    if (m < .33) return B.DESIERTO;
    if (m < .52) return B.SABANA;
    if (m > .78 && e < .1) return B.PANTANO;
    return m > .6 ? B.SELVA : B.SABANA;
  }
  if (m < .24) return B.DESIERTO;
  if (m < .36) return B.SABANA;
  if (m > .82 && e < .09) return B.PANTANO;
  return m > .55 ? B.BOSQUE : B.PRADERA;
}

export function traceRiver(w, start, rng, w0 = 1) {
  // Baja por la pendiente; si queda atrapado, talla un paso por el vecino más bajo.
  const path = [start], seen = new Set(path);
  let cur = start, guard = 0;
  while (guard++ < 220) {
    const x = cur % W, y = (cur / W) | 0;
    let best = -1, be = 1e9;
    for (let d = 0; d < 4; d++) {
      const nx = x + DX[d], ny = y + DY[d];
      if (!inb(nx, ny)) continue;
      const n = idx(nx, ny);
      if (seen.has(n)) continue;
      let touch = 0;
      for (let q = 0; q < 4; q++) { const ax = nx + DX[q], ay = ny + DY[q]; if (inb(ax, ay) && seen.has(idx(ax, ay))) touch++; }
      if (touch > 1) continue;
      const e = w.elev[n] + (rng.next() * .035);
      if (e < be) { be = e; best = n; }
    }
    if (best < 0) return null;
    path.push(best); seen.add(best);
    if (w.elev[best] < 0 || w.river[best]) break;
    cur = best;
  }
  if (guard >= 220 || path.length < 5) return null;
  let min = 9;
  for (let k = 0; k < path.length; k++) {
    const i = path[k];
    if (w.elev[i] < 0) break;
    if (w.elev[i] > min) w.elev[i] = Math.max(.012, min - .002);
    min = Math.min(min, w.elev[i]);
    if (k + 1 < path.length && !w.river[i]) {
      const n = path[k + 1], dx = n % W - i % W, dy = ((n / W) | 0) - ((i / W) | 0);
      const dir = dx === 1 ? 1 : dx === -1 ? 2 : dy === 1 ? 3 : 4;
      const width = Math.min(3, w0 + Math.floor(k / 11));
      w.river[i] = dir | (width << 3);
      for (let ay = -1; ay <= 1; ay++) for (let ax = -1; ax <= 1; ax++) {
        const X = i % W + ax, Y = ((i / W) | 0) + ay;
        if (inb(X, Y)) { const j = idx(X, Y); w.moist[j] = Math.min(1, w.moist[j] + .055); }
      }
    }
  }
  return path;
}

export function findLands(w, rng) {
  // Etiqueta masas de tierra y conserva los nombres ya dados.
  const lab = new Int16Array(N), old = w.lands || [], oldLab = w.landId;
  let id = 0;
  const lands = [null], st = [];
  for (let s = 0; s < N; s++) {
    if (lab[s] || w.elev[s] < 0) continue;
    id++;
    const L = { id, size: 0, sx: 0, sy: 0, votes: {} };
    st.push(s); lab[s] = id;
    while (st.length) {
      const c = st.pop(), x = c % W, y = (c / W) | 0;
      L.size++; L.sx += x; L.sy += y;
      if (oldLab && oldLab[c]) L.votes[oldLab[c]] = (L.votes[oldLab[c]] || 0) + 1;
      for (let d = 0; d < 8; d++) {
        const nx = x + DX[d], ny = y + DY[d];
        if (!inb(nx, ny)) continue;
        const n = idx(nx, ny);
        if (!lab[n] && w.elev[n] >= 0) { lab[n] = id; st.push(n); }
      }
    }
    lands.push(L);
  }
  const used = new Set();
  for (const L of lands.slice(1).sort((a, b) => b.size - a.size)) {
    // Punto de la masa más cercano a su centroide, para colocar el rótulo sobre tierra.
    const mx = L.sx / L.size, my = L.sy / L.size;
    let bd = 1e9;
    L.cx = mx; L.cy = my;
    if (L.size > 24) for (let i = 0; i < N; i++) if (lab[i] === L.id) { const d = (i % W - mx) ** 2 + (((i / W) | 0) - my) ** 2; if (d < bd) { bd = d; L.cx = i % W; L.cy = (i / W) | 0; } }
    const v = Object.entries(L.votes).sort((a, b) => b[1] - a[1])[0];
    const prev = v && old[v[0]] && old[v[0]].name;
    if (prev && !used.has(prev)) L.name = prev;
    else if (L.size > 24) L.name = landName(rng, L.size > 260);
    else L.name = '';
    if (L.name) used.add(L.name);
    L.big = L.size > 260;
    delete L.votes; delete L.sx; delete L.sy;
  }
  w.landId = lab; w.lands = lands;
}

export function generateWorld(opts) {
  const seedText = String(opts.seed);
  const rng = new RNG(hashStr(seedText + '|' + (opts.type || 'azar')));
  let type = opts.type || 'azar';
  if (type === 'azar') type = rng.pick(['continentes', 'continentes', 'continentes', 'pangea', 'archipielago', 'dos', 'interior']);
  const n1 = new Noise(rng), n2 = new Noise(rng), n3 = new Noise(rng);
  const w = {
    seed: hashStr(seedText), seedText, type,
    elev: new Float32Array(N), temp: new Float32Array(N), moist: new Float32Array(N),
    biome: new Uint8Array(N), river: new Uint8Array(N), scar: new Uint8Array(N), fert: new Uint8Array(N),
    impr: new Uint8Array(N), road: new Uint8Array(N), own: new Uint16Array(N),
  };
  const blobs = makeBlobs(rng, type);
  const raw = new Float32Array(N);
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const wx = x + n1.fbm(x * .035, y * .035, 3) * 15, wy = y + n1.fbm(x * .035 + 40, y * .035 + 40, 3) * 15;
    let m = 0;
    for (const b of blobs) {
      const dx = wx - b.x, dy = wy - b.y, c = Math.cos(b.a), s = Math.sin(b.a);
      const u = (dx * c + dy * s) / b.rx, v = (-dx * s + dy * c) / b.ry, d = Math.sqrt(u * u + v * v);
      if (d < 1.7) { const q = 1 - d / 1.7; m = Math.max(m, m * .55 + q * b.w); }
    }
    const f = n2.fbm(x * .055, y * .055, 5);
    const ex = Math.min(wx, W - 1 - wx, x + 3, W + 2 - x) / 15, ey = Math.min(wy, H - 1 - wy, y + 2, H + 1 - y) / 11;
    const edge = Math.max(0, Math.min(1, ex)) * Math.max(0, Math.min(1, ey));
    raw[idx(x, y)] = m * 1.05 + f * .5 - (1 - edge) * .95 - (x < 3 || y < 3 || x > W - 4 || y > H - 4 ? 1 : 0);
  }
  const sorted = Float32Array.from(raw).sort();
  const seaOpt = { bajo: .47, medio: .37, alto: .27 }[opts.sea || 'medio'];
  const landFrac = seaOpt * (type === 'archipielago' ? .62 : type === 'interior' ? .95 : 1);
  const sea = sorted[Math.floor(N * (1 - landFrac))], hi = sorted[N - 1], lo = sorted[0];
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const i = idx(x, y);
    let e = raw[i] - sea;
    if (e >= 0) {
      e /= hi - sea;
      const inland = Math.min(1, e * 3.2);
      const r = n3.ridged(x * .038 + 9, y * .038 + 9, 4);
      const belt = Math.max(0, n1.fbm(x * .022 + 77, y * .022 + 77, 2) + .22);
      const mt = Math.max(0, r - .58) * 2.5 * belt * 2.3 * inland;
      e = .004 + Math.pow(e, 1.25) * .42 + mt * .85 + Math.max(0, n2.fbm(x * .12 + 5, y * .12 + 5, 3)) * .22 * inland;
      w.elev[i] = Math.min(1, e);
    } else w.elev[i] = Math.max(-1, e / (sea - lo) * 2.4 - .004);
  }
  // Distancia al mar para la humedad.
  const dist = new Int16Array(N).fill(-1), q = [];
  for (let i = 0; i < N; i++) if (w.elev[i] < 0) { dist[i] = 0; q.push(i); }
  for (let h = 0; h < q.length; h++) {
    const c = q[h], x = c % W, y = (c / W) | 0;
    for (let d = 0; d < 4; d++) { const nx = x + DX[d], ny = y + DY[d]; if (inb(nx, ny)) { const n = idx(nx, ny); if (dist[n] < 0) { dist[n] = dist[c] + 1; q.push(n); } } }
  }
  const cl = { frio: -.17, templado: 0, calido: .15 }[opts.climate || 'templado'];
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const i = idx(x, y), lat = Math.abs(y / (H - 1) * 2 - 1), e = Math.max(0, w.elev[i]);
    w.temp[i] = Math.max(0, Math.min(1, 1.03 - Math.pow(lat, 1.45) * 1.02 + n3.fbm(x * .04 + 3, y * .04 + 3, 3) * .16 - e * .34 + cl));
    const band = lat > .2 && lat < .48 ? -.13 : lat < .16 ? .15 : 0;
    w.moist[i] = Math.max(0, Math.min(1, .63 + n1.fbm(x * .042 + 120, y * .042 + 60, 4) * .66 + band - Math.min(.22, dist[i] * .013)));
  }
  // Ríos
  const src = [];
  for (let i = 0; i < N; i++) if (w.elev[i] > .33 && w.moist[i] > .28 && w.temp[i] > .14) src.push(i);
  rng.shuffle(src);
  let made = 0;
  const heads = [];
  for (const s of src) {
    if (made >= 34) break;
    if (heads.some(h => Math.hypot(h % W - s % W, ((h / W) | 0) - ((s / W) | 0)) < 9)) continue;
    if (w.river[s]) continue;
    if (traceRiver(w, s, rng)) { heads.push(s); made++; }
  }
  for (let i = 0; i < N; i++) w.biome[i] = classify(w, i);
  // Algunos volcanes dormidos en las cordilleras.
  w.volcanoes = [];
  const peaks = [];
  for (let i = 0; i < N; i++) if (w.biome[i] === B.PICO || w.biome[i] === B.MONTANA) peaks.push(i);
  rng.shuffle(peaks);
  for (const p of peaks) { if (w.volcanoes.length >= 5) break; if (w.volcanoes.every(v => Math.hypot(v % W - p % W, (v / W | 0) - (p / W | 0)) > 26)) w.volcanoes.push(p); }
  findLands(w, rng);
  w.name = worldName(rng);
  return w;
}

export function reclassifyAround(w, i, r = 1) {
  const x = i % W, y = (i / W) | 0, ch = [];
  for (let ay = -r; ay <= r; ay++) for (let ax = -r; ax <= r; ax++) {
    const X = x + ax, Y = y + ay;
    if (!inb(X, Y)) continue;
    const j = idx(X, Y), b = classify(w, j);
    if (b !== w.biome[j]) { w.biome[j] = b; }
    ch.push(j);
  }
  return ch;
}
export { isWater, N };
