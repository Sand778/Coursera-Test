// Globo giratorio en pixel-art para la portada, la creación del mundo y el final.
import { W, H, B, isWater } from './data.js';
import { RNG, Noise, hashF } from './rng.js';
const COL = { 0: '#143057', 1: '#1d4a78', 2: '#3a83a8', 3: '#dfecf4', 4: '#ead6a0', 5: '#84b152', 6: '#c8b35b', 7: '#e6c380', 8: '#4a7c3f', 9: '#2f7443', 10: '#5b8570', 11: '#a8b39c', 12: '#f2f7fa', 13: '#94a254', 14: '#857c75', 15: '#e8eef4', 16: '#557653', 17: '#685852', 18: '#e2571f' };
const C = []; for (const k in COL) C[k] = [1, 3, 5].map(i => parseInt(COL[k].slice(i, i + 2), 16));
export class Globe {
  constructor(cv, r = 88) {
    this.cv = cv; this.r = r; const s = this.s = r * 2 + 18; cv.width = cv.height = s; this.g = cv.getContext('2d'); this.img = this.g.createImageData(s, s); this.rot = 0;
    const n = new Noise(new RNG(77)); this.cl = new Float32Array(256 * 128);
    for (let y = 0; y < 128; y++) for (let x = 0; x < 256; x++) { const a = x / 256 * 6.283, q = Math.cos((y / 128 - .5) * 3.14); this.cl[y * 256 + x] = (n.fbm(Math.cos(a) * q * 2.1 + 9, y * .07 + Math.sin(a) * .9, 5) + n.fbm(Math.sin(a) * q * 2.3 + 31, y * .075 + 7 + Math.cos(a) * .8, 5)) * .62; }
    this.map = []; const c = s / 2;
    for (let y = 0; y < s; y++) for (let x = 0; x < s; x++) { const u = (x + .5 - c) / r, v = (y + .5 - c) / r, d = u * u + v * v; if (d >= 1) { this.map.push(null); continue; } const z = Math.sqrt(1 - d), lat = Math.asin(v), lon = Math.atan2(u, z); this.map.push([lon / 6.283, Math.min(H - 1, Math.floor((lat / Math.PI + .5) * H)), (-u * .55 - v * .5 + z * .75), z]); }
  }
  setWorld(w) { this.w = w; }
  draw(dt) {
    if (!this.w) return; this.rot = (this.rot + dt * .035) % 1;
    const { s, map, w, r } = this, D = this.img.data, bi = w.biome, el = w.elev, c = s / 2, lights = this.lights; let o = 0;
    for (let i = 0; i < map.length; i++, o += 4) {
      const m = map[i];
      if (!m) { const x = i % s, y = (i / s) | 0, d = Math.hypot(x + .5 - c, y + .5 - c) - r; const a = d < 6 && (-(x - c) * .55 - (y - c) * .5) / r > -.35 ? (d < 2 ? 150 : d < 4 ? 80 : 34) : 0; D[o] = 120; D[o + 1] = 190; D[o + 2] = 235; D[o + 3] = a; continue; }
      let lo = (m[0] + this.rot) % 1; if (lo < 0) lo += 1; const x = Math.floor(lo * W), t = m[1] * W + x, b = bi[t]; let col = C[b];
      const px = i % s, py = (i / s) | 0, bay = ((px + py * 2) & 3) / 4 * .16;
      let l = m[2] + bay - .06; const nx = x < W - 1 ? el[t + 1] : 0; if (!isWater(b)) l += (el[t] - nx) * 1.1;
      l = l > .82 ? 1.08 : l > .55 ? 1 : l > .3 ? .8 : l > .1 ? .56 : l > -.08 ? .34 : .2;
      let cx = Math.floor(((m[0] + this.rot * 1.35 + 2) % 1) * 256), cv = this.cl[Math.floor(m[1] / H * 127) * 256 + cx], rr = col[0], gg = col[1], bb = col[2];
      if (cv > .17) { rr = 245; gg = 249; bb = 253; } else if (cv > .12 && ((px + py) & 1)) { rr = (rr + 245) / 2; gg = (gg + 249) / 2; bb = (bb + 253) / 2; }
      rr *= l; gg *= l; bb = bb * l + (l < .5 ? 14 : 0);
      if (lights && l < .5 && lights[t] && cv < .17) { rr = 255; gg = 214; bb = 120; }
      D[o] = rr; D[o + 1] = gg; D[o + 2] = bb; D[o + 3] = 255;
    }
    this.g.putImageData(this.img, 0, 0);
  }
}
export function paintStars(cv) {
  const w = cv.width = Math.ceil(innerWidth / 2), h = cv.height = Math.ceil(innerHeight / 2), g = cv.getContext('2d'); g.fillStyle = '#0b0d1c'; g.fillRect(0, 0, w, h);
  const n = new Noise(new RNG(5)); for (let y = 0; y < h; y += 2) for (let x = 0; x < w; x += 2) { const v = n.fbm(x * .008 + y * .004, y * .012, 4) + hashF(x, y, 2) * .16; if (v > .16) { g.fillStyle = v > .34 ? '#251f4a' : v > .25 ? '#1b1a3c' : '#12142c'; g.fillRect(x, y, 2, 2); } }
  for (let i = 0; i < w * h / 420; i++) { const x = hashF(i, 1, 1) * w | 0, y = hashF(i, 2, 1) * h | 0, k = hashF(i, 3, 1); g.fillStyle = k > .94 ? '#ffe9b0' : k > .8 ? '#cfe0ff' : k > .4 ? '#7d88b5' : '#474f78'; g.fillRect(x, y, 1, 1); if (k > .97) { g.fillRect(x - 1, y, 3, 1); g.fillRect(x, y - 1, 1, 3); } }
}
