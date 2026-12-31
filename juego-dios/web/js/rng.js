// Azar determinista y ruido. Todo el mundo nace de una semilla.
export function hashStr(s) {
  let h = 2166136261;
  for (let i = 0; i < s.length; i++) { h ^= s.charCodeAt(i); h = Math.imul(h, 16777619); }
  return h >>> 0;
}

// Hash entero rápido para decoración por casilla (siempre igual para las mismas coordenadas).
export function hash2(x, y, s = 0) {
  let h = Math.imul(x, 374761393) ^ Math.imul(y, 668265263) ^ Math.imul(s, 1274126177);
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return (h ^ (h >>> 16)) >>> 0;
}
export const hashF = (x, y, s) => hash2(x, y, s) / 4294967296;

export class RNG {
  constructor(seed) { this.s = seed >>> 0; }
  next() {
    this.s = (this.s + 0x6D2B79F5) >>> 0;
    let t = this.s;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  }
  range(a, b) { return a + (b - a) * this.next(); }
  int(a, b) { return Math.floor(this.range(a, b + 1)); }
  chance(p) { return this.next() < p; }
  pick(arr) { return arr[Math.floor(this.next() * arr.length)]; }
  shuffle(arr) {
    for (let i = arr.length - 1; i > 0; i--) {
      const j = Math.floor(this.next() * (i + 1));
      const t = arr[i]; arr[i] = arr[j]; arr[j] = t;
    }
    return arr;
  }
  weighted(items, wf) {
    let sum = 0;
    const ws = items.map(it => { const w = Math.max(0, wf(it)); sum += w; return w; });
    if (sum <= 0) return this.pick(items);
    let r = this.next() * sum;
    for (let i = 0; i < items.length; i++) { r -= ws[i]; if (r <= 0) return items[i]; }
    return items[items.length - 1];
  }
}

// Ruido de gradiente 2D.
export class Noise {
  constructor(rng) {
    const p = [];
    for (let i = 0; i < 256; i++) p[i] = i;
    rng.shuffle(p);
    this.p = new Uint8Array(512);
    for (let i = 0; i < 512; i++) this.p[i] = p[i & 255];
    this.gx = new Float32Array(256); this.gy = new Float32Array(256);
    for (let i = 0; i < 256; i++) { const a = rng.next() * Math.PI * 2; this.gx[i] = Math.cos(a); this.gy[i] = Math.sin(a); }
  }
  at(x, y) {
    const X = Math.floor(x), Y = Math.floor(y), fx = x - X, fy = y - Y;
    const p = this.p, xi = X & 255, yi = Y & 255;
    const a = p[p[xi] + yi], b = p[p[xi + 1] + yi], c = p[p[xi] + yi + 1], d = p[p[xi + 1] + yi + 1];
    const u = fx * fx * fx * (fx * (fx * 6 - 15) + 10), v = fy * fy * fy * (fy * (fy * 6 - 15) + 10);
    const gx = this.gx, gy = this.gy;
    const n00 = gx[a] * fx + gy[a] * fy, n10 = gx[b] * (fx - 1) + gy[b] * fy;
    const n01 = gx[c] * fx + gy[c] * (fy - 1), n11 = gx[d] * (fx - 1) + gy[d] * (fy - 1);
    const l = n00 + (n10 - n00) * u, r = n01 + (n11 - n01) * u;
    return (l + (r - l) * v) * 1.5;
  }
  fbm(x, y, oct = 5, lac = 2, gain = 0.5) {
    let s = 0, a = 1, f = 1, m = 0;
    for (let i = 0; i < oct; i++) { s += a * this.at(x * f, y * f); m += a; a *= gain; f *= lac; }
    return s / m;
  }
  ridged(x, y, oct = 4) {
    let s = 0, a = 1, f = 1, m = 0;
    for (let i = 0; i < oct; i++) { const n = 1 - Math.abs(this.at(x * f, y * f)); s += a * n * n; m += a; a *= 0.5; f *= 2; }
    return s / m;
  }
}
