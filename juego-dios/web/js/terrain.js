// Pinta el mundo como pixel-art: un único lienzo de W*TS x H*TS que se repinta por casillas al cambiar.
import { W, H, B, isWater } from './data.js';
import { RNG, Noise, hash2, hashF } from './rng.js';
export const TS = 12;

const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
// Cuatro tonos por bioma: sombra, medio-oscuro, medio, luz.
const RAMP = {
  [B.PLAYA]: ['#c9ab72', '#dcc288', '#ead6a0', '#f4e6bb'],
  [B.PRADERA]: ['#5d8a3f', '#719f48', '#84b152', '#9cc463'],
  [B.SABANA]: ['#a08a41', '#b69f4d', '#c8b35b', '#d9c671'],
  [B.DESIERTO]: ['#c79a55', '#d9b06a', '#e6c380', '#f1d699'],
  [B.BOSQUE]: ['#3d6b38', '#4a7c3f', '#578c47', '#679c51'],
  [B.SELVA]: ['#235c38', '#2c6d40', '#367d47', '#458f50'],
  [B.TAIGA]: ['#456b59', '#527b65', '#618b72', '#769d82'],
  [B.TUNDRA]: ['#7e8c78', '#93a08a', '#a8b39c', '#bfc8b2'],
  [B.NIEVE]: ['#b4c6d8', '#cfdde8', '#e6eff4', '#ffffff'],
  [B.COLINA]: ['#6f7f3e', '#85944a', '#9aa757', '#b2bc6b'],
  [B.MONTANA]: ['#605a59', '#78706c', '#918880', '#aea598'],
  [B.PICO]: ['#8c94a6', '#b3bdcb', '#dbe4ec', '#ffffff'],
  [B.PANTANO]: ['#3f5c47', '#4b6b4e', '#597a55', '#6d8c5f'],
  [B.YERMO]: ['#43383a', '#554746', '#685852', '#7d6c61'],
  [B.LAVA]: ['#4a1d1d', '#8f2a1c', '#e2571f', '#ffb52e'],
};
const LAND = []; for (const k in RAMP) LAND[k] = RAMP[k].map(hex);
const SEA = ['#12284a', '#163257', '#1b3e66', '#214c77', '#285c88', '#317099', '#3f88a8', '#5aa7b6'].map(hex);
const FOAM = hex('#a9ddd6'), ICE = ['#a9c4d8', '#c8dbe7', '#e3eef4', '#f7fbfd'].map(hex);
const RIVER = [hex('#2f6f9b'), hex('#4a93b8')];
const BAYER = [0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5].map(v => (v + .5) / 16);

const mk = (w, h) => { const c = document.createElement('canvas'); c.width = w; c.height = h; return c; };

export class Terrain {
  constructor(world) {
    this.w = world;
    this.cv = mk(W * TS, H * TS);
    this.g = this.cv.getContext('2d');
    const r = new RNG(world.seed ^ 0x51ab), n = new Noise(r);
    // Ruido de detalle en mosaico 256x256.
    this.d1 = new Float32Array(65536); this.d2 = new Float32Array(65536);
    for (let y = 0; y < 256; y++) for (let x = 0; x < 256; x++) {
      const u = x / 256, v = y / 256, q = (a, b, f) => n.at(a * f, b * f);
      // Mezcla los bordes para que el mosaico no se note.
      const mix = (f, o) => { const A = q(u + o, v, f), Bv = q(u - 1 + o, v, f), C = q(u + o, v - 1, f), D = q(u - 1 + o, v - 1, f); const su = u * u * (3 - 2 * u), sv = v * v * (3 - 2 * v); return (A * (1 - su) + Bv * su) * (1 - sv) + (C * (1 - su) + D * su) * sv; };
      this.d1[y << 8 | x] = mix(26, 3) * .65 + mix(58, 9) * .45;
      this.d2[y << 8 | x] = mix(22, 31) * .7 + mix(50, 47) * .5;
    }
    this.sprites = makeFeatureSprites();
    this.dirty = new Set();
  }
  elevAt(px, py) {
    const fx = Math.max(0, Math.min(W - 1.001, (px + .5) / TS - .5)), fy = Math.max(0, Math.min(H - 1.001, (py + .5) / TS - .5));
    const x = fx | 0, y = fy | 0, u = fx - x, v = fy - y, i = y * W + x, E = this.w.elev;
    const a = E[i] + (E[i + 1] - E[i]) * u, b = E[i + W] + (E[i + W + 1] - E[i + W]) * u;
    return a + (b - a) * v;
  }
  // Pinta el suelo de una región en píxeles.
  ground(x0, y0, w, h) {
    const img = this.g.createImageData(w, h), D = img.data, { d1, d2 } = this, wd = this.w, M = 2;
    const ew = w + M * 2, eh = h + M * 2, eb = new Float32Array(ew * eh);
    for (let y = 0; y < eh; y++) for (let x = 0; x < ew; x++) {
      const X = x + x0 - M, Y = y + y0 - M;
      const base = this.elevAt(X, Y), n = d1[(Y & 255) << 8 | (X & 255)];
      const amp = base > -.05 && base < .08 ? .04 : .055;
      eb[y * ew + x] = base + n * amp;
    }
    let o = 0;
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++, o += 4) {
      const X = x + x0, Y = y + y0, k = (y + M) * ew + x + M, e = eb[k], bay = BAYER[(Y & 3) << 2 | (X & 3)];
      const n1 = d1[(Y & 255) << 8 | (X & 255)], n2 = d2[(Y & 255) << 8 | (X & 255)];
      let c;
      const tx = Math.max(0, Math.min(W - 1, Math.floor((X + n1 * 24) / TS))), ty = Math.max(0, Math.min(H - 1, Math.floor((Y + n2 * 24) / TS)));
      let b = wd.biome[ty * W + tx];
      if (e < 0) {
        if (b === B.HIELO) { const q = Math.max(0, Math.min(3, Math.floor(1.7 + (n1 + n2) * 1.6 + bay * .7))); c = ICE[q]; }
        else {
          const depth = Math.min(1, -e * 1.45), q = 7.1 - Math.pow(depth, .55) * 7.6 + n2 * .5;
          c = SEA[Math.max(0, Math.min(7, Math.floor(q + .25 + bay * .5)))];
          if (e > -.012) c = FOAM;
        }
      } else {
        if (isWater(b)) { const i2 = Math.min(H - 1, (Y / TS) | 0) * W + Math.min(W - 1, (X / TS) | 0); b = wd.biome[i2]; if (isWater(b)) b = B.PLAYA; }
        const s = eb[k - 2 * ew - 2] - eb[k + 2 * ew + 2];   // luz desde el noroeste
        const steep = b === B.MONTANA || b === B.PICO ? 13 : b === B.COLINA ? 13 : 9;
        let q = 1.75 - s * steep + n2 * .7 + (bay - .5) * .42;
        if (e < .008) q -= .5;
        c = LAND[b][Math.max(0, Math.min(3, Math.floor(q + .5)))];
        if (b === B.LAVA) c = LAND[b][Math.max(0, Math.min(3, Math.floor(1.2 + (n1 + n2) * 2.6)))];
      }
      D[o] = c[0]; D[o + 1] = c[1]; D[o + 2] = c[2]; D[o + 3] = 255;
    }
    this.g.putImageData(img, x0, y0);
  }
  riverPt(i) { const x = i % W, y = (i / W) | 0; return [x * TS + 6 + Math.round((hashF(x, y, 7) - .5) * 9), y * TS + 6 + Math.round((hashF(x, y, 8) - .5) * 9)]; }
  line(x0, y0, x1, y1, wd, col) {
    const g = this.g; g.fillStyle = col;
    const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)), o = wd >> 1;
    for (let i = 0; i <= n; i++) g.fillRect(Math.round(x0 + (x1 - x0) * i / (n || 1)) - o, Math.round(y0 + (y1 - y0) * i / (n || 1)) - o, wd, wd);
  }
  features(tx0, ty0, tx1, ty1) {
    const w = this.w;
    tx0 = Math.max(0, tx0); ty0 = Math.max(0, ty0); tx1 = Math.min(W - 1, tx1); ty1 = Math.min(H - 1, ty1);
    // Ríos
    for (let pass = 0; pass < 2; pass++) for (let y = ty0; y <= ty1; y++) for (let x = tx0; x <= tx1; x++) {
      const i = y * W + x, r = w.river[i];
      if (!r || w.elev[i] < 0) continue;
      const d = r & 7, n = i + (d === 1 ? 1 : d === 2 ? -1 : d === 3 ? W : -W), wd = (r >> 3) + 1;
      const a = this.riverPt(i), b = this.riverPt(n);
      if (pass === 0) this.line(a[0], a[1], b[0], b[1], wd + 1, w.biome[i] === B.NIEVE || w.biome[i] === B.TUNDRA ? '#8fb6cc' : '#2f6b8f');
      else this.line(a[0], a[1], b[0], b[1], Math.max(1, wd - 1), w.temp[i] < .13 ? '#d8ebf4' : '#4b95bb');
    }
    // Campos
    for (let y = ty0; y <= ty1; y++) for (let x = tx0; x <= tx1; x++) { const i = y * W + x; if (w.impr[i]) this.farm(x, y, w.impr[i]); }
    // Caminos
    for (let pass = 0; pass < 2; pass++) for (let y = ty0; y <= ty1; y++) for (let x = tx0; x <= tx1; x++) { const i = y * W + x; if (w.road[i]) this.roadTile(x, y, i, pass); }
    // Bosques y montañas, de arriba abajo
    for (let y = ty0; y <= ty1; y++) for (let x = tx0; x <= tx1; x++) {
      const i = y * W + x;
      if (w.impr[i] || w.elev[i] < 0) continue;
      this.deco(x, y, i, w.biome[i]);
    }
  }
  deco(x, y, i, b) {
    const S = this.sprites, w = this.w, h = hash2(x, y, 3), px = x * TS, py = y * TS;
    const put = (s, ox, oy) => { const c = s[hash2(x * 7 + ox, y * 7 + oy, 5) % s.length]; this.g.drawImage(c, Math.round(px + ox - c.width / 2), Math.round(py + oy - c.height)); };
    const road = w.road[i] || w.river[i];
    const jit = (a, s) => ((h >>> s) % (a * 2 + 1)) - a;
    if (b === B.PICO) put(w.temp[i] < .2 || w.elev[i] > .8 ? S.peak : S.mount, 6 + jit(1, 2), 13);
    else if (b === B.MONTANA) { if (!road) put(S.mount, 6 + jit(2, 2), 13 + jit(1, 5)); }
    else if (b === B.COLINA) { if (!road && h % 3) put(S.hill, 6 + jit(2, 2), 9 + jit(2, 5)); }
    else if (b === B.BOSQUE) { const s = w.temp[i] < .5 ? S.mixed : S.oak; if (!road) { put(s, 3 + jit(1, 1), 7 + jit(1, 4)); put(s, 9 + jit(1, 7), 9 + jit(1, 9)); if (h % 3) put(s, 5 + jit(2, 12), 12); } else if (h % 2) put(s, 2, 6); }
    else if (b === B.SELVA) { if (!road) { put(S.jungle, 3 + jit(1, 1), 7 + jit(1, 4)); put(S.jungle, 9 + jit(1, 7), 8 + jit(1, 9)); put(S.jungle, 6 + jit(2, 12), 12); } else if (h % 2) put(S.jungle, 2, 7); }
    else if (b === B.TAIGA) { if (!road) { put(S.pine, 3 + jit(1, 1), 8 + jit(1, 4)); if (h % 4) put(S.pine, 9 + jit(1, 7), 11 + jit(1, 9)); } }
    else if (b === B.SABANA) { if (!road && h % 5 === 0) put(S.acacia, 6 + jit(3, 3), 9 + jit(2, 6)); }
    else if (b === B.DESIERTO) { if (!road && h % 9 === 0) put(S.cactus, 6 + jit(3, 3), 9 + jit(2, 6)); else if (h % 11 === 1) put(S.rock, 6 + jit(3, 3), 8); }
    else if (b === B.PRADERA) { if (!road && h % 9 === 0) put(S.oak, 6 + jit(3, 3), 9 + jit(2, 6)); }
    else if (b === B.TUNDRA) { if (!road && h % 8 === 0) put(S.rock, 6 + jit(3, 3), 8); }
    else if (b === B.NIEVE) { if (!road && h % 8 === 0) put(S.snowpine, 6 + jit(3, 3), 10); }
    else if (b === B.PANTANO) { if (!road) { put(S.reed, 4 + jit(2, 3), 8 + jit(2, 6)); if (h % 3 === 0) put(S.jungle, 8, 10); } }
    else if (b === B.YERMO) { if (h % 3 === 0) put(S.dead, 6 + jit(3, 3), 9 + jit(2, 6)); }
  }
  farm(x, y, lv) {
    const g = this.g, px = x * TS, py = y * TS, h = hash2(x, y, 11), hor = h & 1;
    const pal = lv >= 9 ? [['#9fe3e6', '#6cc4cf'], ['#b9f0cf', '#7fd8a4']] : lv >= 6 ? [['#d9bd4e', '#b8993a'], ['#7fae44', '#668f37'], ['#93bd52', '#719a3f']] : [['#d8b85a', '#b5923f'], ['#a3ad4c', '#838d3c'], ['#c2a04c', '#9f7f3a']];
    const c = pal[(h >>> 3) % pal.length], pal2 = pal[(h >>> 5) % pal.length];
    const m = lv >= 6 ? 0 : 1;
    g.fillStyle = c[0]; g.fillRect(px + m, py + m, TS - 1 - m, TS - 1 - m);
    g.fillStyle = c[1];
    if (hor) for (let k = 1 + m; k < TS - 2; k += 3) g.fillRect(px + m, py + k, TS - 1 - m, 1);
    else for (let k = 1 + m; k < TS - 2; k += 3) g.fillRect(px + k, py + m, 1, TS - 1 - m);
    if (h % 3 === 0) { g.fillStyle = pal2[0]; const s = 6; g.fillRect(px + (h & 2 ? m : 5), py + m, s, s); g.fillStyle = pal2[1]; for (let k = 1; k < s; k += 2) g.fillRect(px + (h & 2 ? m : 5), py + m + k, s, 1); }
  }
  roadTile(x, y, i, pass) {
    const w = this.w, lv = w.road[i];
    if (w.elev[i] < 0) return;
    const col = pass === 0 ? ['', '#7d6240', '#6f675c', '#3d3a3d', '#34363f', '#3c3f63'][lv] : ['', '#a9875a', '#a49b8b', '#8a7f78', '#6d7180', '#7fe9f2'][lv];
    const wd = pass === 0 ? (lv >= 3 ? 3 : 2) : 1;
    const cx = x * TS + 6, cy = y * TS + 6;
    let any = false;
    for (const [dx, dy] of [[1, 0], [0, 1], [1, 1], [-1, 1], [-1, 0], [0, -1], [-1, -1], [1, -1]]) {
      const X = x + dx, Y = y + dy;
      if (X < 0 || Y < 0 || X >= W || Y >= H) continue;
      const j = Y * W + X;
      if (!w.road[j] || w.elev[j] < 0) continue;
      if (dx && dy && (w.road[y * W + X] || w.road[Y * W + x])) continue;
      any = true;
      this.line(cx, cy, cx + dx * 6, cy + dy * 6, wd, col);
      if (lv === 3 && pass === 1) { this.g.fillStyle = '#c9bfae'; this.g.fillRect(cx + dx * 3 - 1, cy + dy * 3 - 1, 1, 1); }
    }
    if (!any) { this.g.fillStyle = col; this.g.fillRect(cx - 1, cy - 1, wd, wd); }
  }
  *paintAll() {
    const rows = 8;
    for (let y = 0; y < H; y += rows) { this.ground(0, y * TS, W * TS, Math.min(rows, H - y) * TS); yield (y + rows) / H * .8; }
    this.features(0, 0, W - 1, H - 1);
    this.dirty.clear();
    yield 1;
  }
  mark(i) { this.dirty.add(i); }
  flush(max = 24) {
    let n = 0;
    for (const i of this.dirty) {
      this.dirty.delete(i);
      const x = i % W, y = (i / W) | 0;
      const x0 = Math.max(0, x - 1), y0 = Math.max(0, y - 2), x1 = Math.min(W - 1, x + 1), y1 = Math.min(H - 1, y + 1);
      this.ground(x0 * TS, y0 * TS, (x1 - x0 + 1) * TS, (y1 - y0 + 1) * TS);
      const g = this.g;
      g.save(); g.beginPath(); g.rect(x0 * TS, y0 * TS, (x1 - x0 + 1) * TS, (y1 - y0 + 1) * TS); g.clip();
      this.features(x0 - 1, y0 - 1, x1 + 1, y1 + 2);
      g.restore();
      if (++n >= max) break;
    }
    return n;
  }
}

// --- Sprites de naturaleza, dibujados como texto ---
const PAL = {
  k: '#1f3325', a: '#2f5a33', b: '#3f7a3d', c: '#5b9a4a', d: '#7fb95a', t: '#5a3f2a', T: '#7a5836',
  p: '#234a40', q: '#2f6152', r: '#437a66', s: '#eef5f7', S: '#c3d5e2',
  1: '#4b4648', 2: '#655e5e', 3: '#81786f', 4: '#a39a8c', 5: '#c4bba9',
  j: '#174a31', J: '#23683f', l: '#369050', L: '#5cb566', y: '#8f8a3a', Y: '#b3ab4b', g: '#5f8f45', x: '#3c332f', X: '#57493f',
};
const F = {
  oak: ['.bcc./bccdc/abccc/aabcb/.aba./..t..', '..cd./.bccd/abccc/aabbb/.aaa./..t..', '.cd./bccd/abcc/.ab./.t..'],
  mixed: ['.bcc./bccdc/abccc/aabcb/.aba./..t..', '..r../.qrr./.qqr./pqqrr/.ppq./..t..', '..cd./.bccd/abccc/aabbb/.aaa./..t..'],
  pine: ['..r../..r../.qrr./.pqr./pqqrr/ppqqr/..t..', '..r../.qr../.qrr./pqqr./ppqrr/..t..', '.r./.qr/pqr/pqq/.t.'],
  snowpine: ['..s../.sSs./.qSs./pqqSs/.ppq./..t..', '.s./sSs/pqS/pqq/.t.'],
  jungle: ['.lL.L/JlLlL/jJllL/jjJlJ/.jjJ./..t..', '..lLL./.JlLlL/jJJllL/.jjJJ./..tt..', 'lL.L/JlLl/jJJl/.jj./.t..'],
  acacia: ['.yYYy./yyYYYy/.kyyk./..tT../...t..', '.yYy./yyYYy/..t../..t..'],
  cactus: ['..g./g.g./ggg./..gg/..g./..g.', '.g./.gg/gg./.g.'],
  rock: ['.45./2344/1223', '.5./344/123'],
  hill: ['..dcc.../.cddccb./bccccbba', '...dc.../.cdccb../bcccbbba', '..dc./.cccb/bcbba'],
  reed: ['g.g.d/g.dgd/ggggg', '.g.g/gdgg/gggg'],
  dead: ['x...x/.x.x./..xx./..X..', '.x../xx.x/.xx./.X..'],
  mount: [
    '......5......./.....454....../....44432...../...4544322..../..454433221.../.45443332211../4544333222111./.333322221111.',
    '.......5....../......443...../...5.44332..../..44344322.../.4543433221.../45443333221111/.3333222211111',
    '.....5......../....444......./...45432.5..../..4443324432../.45433224332.../4443322433221./.33322233221111',
  ],
  peak: [
    '......s......./.....sss....../....sssSS...../...sssSS2S..../..s4sS33221.../.4544333S211../4544333222111./.333322221111.',
    '.......s....../......sSS...../...s.ssSS..../..sSssS332.../.4s4s333221.../45443333221111/.3333222211111',
  ],
};
function makeFeatureSprites() {
  const out = {};
  for (const k in F) out[k] = F[k].map(s => spriteFrom(s, PAL));
  // Las colinas usan los verdes apagados del bioma.
  out.hill = F.hill.map(s => spriteFrom(s, { a: '#5f6d35', b: '#76853f', c: '#96a350', d: '#b8c26c' }));
  return out;
}
export function spriteFrom(str, pal) {
  const rows = str.split('/'), w = Math.max(...rows.map(r => r.length)), c = mk(w, rows.length), g = c.getContext('2d');
  rows.forEach((r, y) => { for (let x = 0; x < r.length; x++) { const col = pal[r[x]]; if (col) { g.fillStyle = col; g.fillRect(x, y, 1, 1); } } });
  return c;
}
