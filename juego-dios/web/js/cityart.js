// Ciudades, maravillas y unidades en pixel-art. Se generan una vez y se guardan en caché.
import { TS } from './terrain.js';
import { CIV_COLORS } from './data.js';
import { RNG } from './rng.js';

const mk = (w, h) => { const c = document.createElement('canvas'); c.width = w; c.height = h; return c; };
export function shade(h, k) { const n = i => Math.max(0, Math.min(255, Math.round(parseInt(h.slice(i, i + 2), 16) * k))).toString(16).padStart(2, '0'); return '#' + n(1) + n(3) + n(5); }
const COUNT = [4, 7, 11, 16, 22, 30, 39, 50, 62];
const CW = 150, CH = 150, CX = 75, CY = 92;
export const CITY = { CW, CH, CX, CY };

const GROUND = ['#8d7449', '#a98a58', '#b5a27c', '#8f8067', '#b09a78', '#6e645c', '#7d7f85', '#6b7484', '#aeb9cc'];

function house(g, x, y, era, r, col) {
  const R = (a, b, w, h, c) => { g.fillStyle = c; g.fillRect(x + a, y + b, w, h); };
  const v = r.next();
  if (era === 0) {
    if (v < .5) { R(1, -5, 1, 1, '#5b4028'); R(1, -4, 2, 1, '#d2a873'); R(0, -3, 3, 1, '#c1935d'); R(0, -2, 4, 1, '#c1935d'); R(-1, -1, 5, 1, '#a87a47'); R(3, -2, 1, 2, '#83592f'); R(1, -1, 1, 1, '#2c1d14'); return 5; }
    R(0, -4, 3, 1, '#d8b873'); R(-1, -3, 5, 1, '#c9a35c'); R(-1, -2, 5, 1, '#8d6a42'); R(-1, -1, 5, 1, '#7a5a38'); R(1, -2, 1, 2, '#2c1d14'); return 5;
  }
  if (era === 1) {
    const h = v < .3 ? 5 : 4, w = v > .7 ? 6 : 5;
    R(0, -h, w, h, '#d6ab70'); R(w - 1, -h, 1, h, '#a67c48'); R(0, -h, w, 1, '#efd2a0'); R(1, -2, 1, 2, '#4a3222'); if (w > 5) R(3, -3, 1, 1, '#6b4a30'); return w;
  }
  if (era === 2) {
    const w = v > .6 ? 6 : 5, rc = v < .15 ? col : '#c65f3f';
    R(0, -3, w, 3, '#efe7d6'); R(w - 1, -3, 1, 3, '#c7bba1'); R(0, -5, w - 1, 1, shade(rc, 1.18)); R(-1, -4, w + 1, 1, rc); R(1, -2, 1, 2, '#5a4a3f'); return w;
  }
  if (era === 3) {
    const w = 5, rc = v < .2 ? col : v < .6 ? '#8d4436' : '#5f6d80';
    R(0, -3, w, 3, '#e4d8ba'); R(0, -3, 1, 3, '#6d4c33'); R(w - 1, -3, 1, 3, '#6d4c33'); R(2, -3, 1, 1, '#6d4c33'); R(2, -2, 1, 2, '#3a2a22');
    R(1, -6, 3, 1, shade(rc, 1.2)); R(0, -5, 5, 1, rc); R(-1, -4, 7, 1, shade(rc, .82)); return w;
  }
  if (era === 4) {
    const w = v > .5 ? 6 : 5, h = 4 + (v * 10 & 1), wc = ['#f2ddb2', '#e9c79a', '#dcae88', '#f3ead4'][(v * 97 | 0) & 3], rc = v < .15 ? col : '#c4593b';
    R(0, -h, w, h, wc); R(w - 1, -h, 1, h, shade(wc, .8)); R(-1, -h - 1, w + 1, 1, shade(rc, .85)); R(0, -h - 2, w - 1, 1, rc);
    for (let a = 1; a < w - 1; a += 2) { R(a, -h + 1, 1, 1, '#4d5c73'); } R(1, -2, 1, 2, '#5a3c2b'); return w;
  }
  if (era === 5) {
    if (v < .2) { R(0, -4, 8, 4, '#8a4537'); R(0, -5, 2, 1, '#5a5a63'); R(3, -5, 2, 1, '#5a5a63'); R(6, -5, 2, 1, '#5a5a63'); R(1, -3, 1, 1, '#f3c867'); R(3, -3, 1, 1, '#f3c867'); R(5, -3, 1, 1, '#f3c867'); R(6, -10, 2, 6, '#6d352b'); R(6, -10, 2, 1, '#b8a28f'); g._em.push([x + 6, y - 11, 'smoke']); return 8; }
    const w = 5, h = 5 + (v * 13 & 1), wc = v < .6 ? '#a25442' : '#b58a6a';
    R(0, -h, w, h, wc); R(w - 1, -h, 1, h, shade(wc, .72)); R(0, -h - 1, w, 1, '#4c4d57'); R(1, -h + 1, 1, 1, '#f3c867'); R(3, -h + 1, 1, 1, '#53424a'); R(1, -h + 3, 1, 1, '#53424a'); R(3, -h + 3, 1, 1, '#f3c867'); return w;
  }
  const tower = (w, h, wc, win, lit, top) => {
    R(0, -h, w, h, wc); R(w - 1, -h, 1, h, shade(wc, .74)); R(0, -h, w, 1, top);
    for (let b = -h + 2; b < -1; b += 2) for (let a = 1; a < w - 1; a += 2) R(a, b, 1, 1, r.next() < .35 ? lit : win);
  };
  if (era === 6) {
    const f = g._far;
    if (f > .62 && v < .6) { const wc = ['#e8e2d4', '#d3a58c', '#c3cdd3'][(v * 77 | 0) % 3]; R(0, -3, 5, 3, wc); R(-1, -4, 7, 1, '#7b4a42'); R(0, -5, 5, 1, '#94594d'); R(1, -2, 1, 1, '#ffe39a'); R(3, -2, 1, 2, '#4d4a52'); return 6; }
    tower(v > .5 ? 6 : 5, 6 + Math.floor((1 - f) * 11 * r.next()) + (v * 3 | 0), ['#c9ccd2', '#b3bac4', '#d6cdbb', '#a9a4a0'][(v * 77 | 0) & 3], '#566479', '#ffe08a', '#e6e8ec'); return 6;
  }
  if (era === 7) {
    const f = g._far, h = 5 + Math.floor((1 - f) * 16 * (.4 + .6 * r.next())) + (v * 4 | 0), w = v > .45 ? 6 : 5;
    tower(w, h, ['#5f8dbd', '#4a7099', '#8fb0c9', '#6b7fa8'][(v * 77 | 0) & 3], '#2c4a70', '#c4f1ff', '#bfe3f7'); if (v < .22 && h > 9) { R(2, -h - 3, 1, 3, '#aab4c4'); R(2, -h - 3, 1, 1, '#ff5a52'); } if (f > .7 && v > .7) R(1, -h, 3, 1, '#58b86a'); return w;
  }
  const f = g._far, h = 5 + Math.floor((1 - f) * 21 * (.35 + .65 * r.next()));
  if (v < .28 || h < 8) { R(0, -2, 7, 2, '#dfe6f2'); R(1, -4, 5, 2, '#bff4f2'); R(2, -5, 3, 1, '#e9ffff'); R(5, -4, 1, 2, '#82c8d6'); R(0, -1, 7, 1, '#98a6c4'); if (v < .12) R(2, -3, 3, 1, '#7ed98c'); return 7; }
  const w = 5, gl = v < .55 ? '#5ff0ee' : v < .8 ? '#c79bff' : '#ffd479';
  R(0, -h + 1, w, h - 1, '#eef2f9'); R(1, -h, w - 2, 1, '#ffffff'); R(w - 1, -h + 1, 1, h - 1, '#aab7d3'); R(2, -h + 2, 1, h - 3, gl);
  if (v > .7) { R(-1, -h + 4, w + 2, 1, '#c5d0e6'); R(-1, -h + 5, w + 2, 1, gl); } return w;
}

function center(g, x, y, era, lv, col, r) {
  const R = (a, b, w, h, c) => { g.fillStyle = c; g.fillRect(x + a, y + b, w, h); };
  const big = lv >= 3;
  if (era === 0) { R(-3, 0, 7, 1, '#6d6a66'); R(-1, -1, 3, 1, '#5b3a22'); g._em.push([x, y - 2, 'fire']); return 6; }
  if (era === 1) { const n = big ? 4 : 3; for (let k = 0; k < n; k++) { const w = 13 - k * 3 - (big ? 0 : 2); R(-(w >> 1), -2 - k * 2, w, 2, '#cf9f62'); R(-(w >> 1), -2 - k * 2, w, 1, '#ebca92'); R((w >> 1), -2 - k * 2, 1, 2, '#98703f'); } R(0, -n * 2 - 1, 1, n * 2 + 1, '#8c653a'); return n * 2 + 1; }
  if (era === 2) { R(-6, -1, 13, 1, '#d8cdb5'); R(-5, -2, 11, 1, '#f3ecdc'); for (let a = -5; a <= 5; a += 2) { R(a, -6, 1, 4, '#fbf6ea'); } R(-4, -5, 9, 3, '#9f8f7a'); for (let a = -5; a <= 5; a += 2) R(a, -6, 1, 4, '#fbf6ea'); R(-6, -7, 13, 1, '#efe7d6'); R(-4, -8, 9, 1, '#e2d8c2'); R(-2, -9, 5, 1, '#efe7d6'); return 10; }
  if (era === 3) { R(-6, -6, 13, 6, '#a7a39c'); R(-6, -6, 13, 1, '#c4c0b8'); for (const a of [-7, 5]) { R(a, -9, 3, 9, '#b7b3ab'); R(a + 2, -9, 1, 9, '#837f79'); R(a, -10, 1, 1, '#b7b3ab'); R(a + 2, -10, 1, 1, '#837f79'); } R(-2, -11, 5, 11, '#bcb8b0'); R(2, -11, 1, 11, '#837f79'); R(-1, -13, 3, 1, col); R(-2, -12, 5, 1, shade(col, .8)); R(-1, -3, 3, 3, '#3a2c26'); R(0, -8, 1, 2, '#3a3a44'); return 14; }
  if (era === 4) { R(-7, -5, 15, 5, '#f0dfbd'); R(7, -5, 1, 5, '#c5b08a'); R(-7, -6, 15, 1, '#c4593b'); for (let a = -5; a <= 5; a += 2) R(a, -4, 1, 2, '#5b6a82'); R(-3, -8, 7, 2, '#f7ecd2'); R(-3, -11, 7, 3, shade(col, .95)); R(-2, -12, 5, 1, shade(col, 1.15)); R(-1, -13, 3, 1, shade(col, 1.3)); R(0, -15, 1, 2, '#f2c14e'); return 15; }
  if (era === 5) { R(-6, -7, 13, 7, '#b9a183'); R(6, -7, 1, 7, '#8c7760'); R(-6, -8, 13, 1, '#4c5260'); for (let a = -5; a <= 5; a += 2) { R(a, -6, 1, 1, '#f3c867'); R(a, -3, 1, 1, '#4e4650'); } R(-2, -15, 5, 15, '#cbb391'); R(2, -15, 1, 15, '#94805f'); R(-1, -13, 3, 3, '#fbf4dd'); R(0, -12, 1, 1, '#332f3a'); R(-2, -16, 5, 1, '#3f6b61'); R(-1, -17, 3, 1, '#4f8577'); R(0, -19, 1, 2, '#4f8577'); return 19; }
  if (era === 6) { for (const [a, w, h] of [[-5, 11, 9], [-4, 9, 16], [-2, 5, 22]]) { R(a, -h, w, h, '#d5d0c4'); R(a + w - 1, -h, 1, h, '#a39d90'); R(a, -h, w, 1, '#efeade'); } for (let b = -20; b < -1; b += 2) for (let a = -1; a <= 1; a += 2) R(a, b, 1, 1, r.next() < .5 ? '#ffe08a' : '#5d6b80'); for (let b = -14; b < -1; b += 2) { R(-3, b, 1, 1, '#5d6b80'); R(3, b, 1, 1, '#ffe08a'); } R(0, -27, 1, 5, '#8f96a3'); return 27; }
  if (era === 7) { R(-4, -20, 8, 20, '#3f6a9a'); R(3, -20, 1, 20, '#2b4d76'); R(-3, -25, 6, 5, '#5486bb'); R(-2, -28, 4, 3, '#79a9d6'); for (let b = -24; b < -1; b += 2) for (let a = -3; a <= 1; a += 2) R(a, b, 1, 1, r.next() < .5 ? '#d2f4ff' : '#274566'); R(0, -34, 1, 6, '#c9d3e0'); R(0, -34, 1, 1, '#ff5a52'); R(-4, -10, 8, 1, col); return 34; }
  R(-2, -34, 5, 34, '#f4f6fb'); R(2, -34, 1, 34, '#a9b5d2'); R(-3, -8, 7, 8, '#dfe5f1'); R(-4, -3, 9, 3, '#cfd8ea'); R(-1, -38, 3, 4, '#ffffff'); R(0, -43, 1, 5, '#5ff0ee'); R(0, -33, 1, 26, '#5ff0ee');
  R(-6, -26, 13, 1, '#c5d0e6'); R(-7, -25, 15, 1, shade(col, 1.15)); R(-6, -24, 13, 1, '#93a1c2'); R(-5, -16, 11, 1, '#c5d0e6'); R(-5, -15, 11, 1, '#5ff0ee'); return 43;
}

export function drawWonder(g, id, x, y) {
  const R = (a, b, w, h, c) => { g.fillStyle = c; g.fillRect(x + a, y + b, w, h); };
  const tri = (hw, h, c1, c2, by = 0) => { for (let k = 0; k < h; k++) { const w = Math.round(hw * (1 - k / h)); R(-w, by - k - 1, w + 1, 1, c1); R(1, by - k - 1, w, 1, c2); } };
  switch (id) {
    case 'circulo': for (const [a, b, h] of [[-8, 0, 5], [-5, -3, 4], [-1, -4, 4], [3, -3, 4], [7, 0, 5], [-5, 3, 6], [0, 4, 6], [5, 3, 6]]) { R(a, b - h, 2, h, '#b4b3ad'); R(a + 1, b - h, 1, h, '#7f7e7a'); } R(-5, -8, 6, 1, '#cfcec8'); R(-1, -9, 6, 1, '#cfcec8'); R(-5, -4, 7, 1, '#dddcd6'); break;
    case 'cuevas': tri(10, 9, '#8d8076', '#6b6059'); R(-3, -5, 6, 5, '#2a2022'); R(-2, -6, 4, 1, '#2a2022'); R(-7, -3, 1, 1, '#d1523f'); R(-6, -4, 1, 1, '#d1523f'); R(5, -3, 2, 1, '#d1523f'); R(5, -5, 1, 1, '#d1523f'); g._em && g._em.push([x, y - 1, 'fire']); break;
    case 'piramide': tri(13, 14, '#ecca86', '#bd9552'); R(0, -14, 1, 2, '#fff0b8'); for (let k = 3; k < 13; k += 3) R(-Math.round(13 * (1 - k / 14)), -k, Math.round(13 * (1 - k / 14)), 1, '#d9b46f'); R(-2, -3, 2, 3, '#5a4128'); break;
    case 'jardines': for (let k = 0; k < 4; k++) { const w = 21 - k * 5; R(-(w >> 1), -3 - k * 3, w, 3, '#c9a067'); R(-(w >> 1), -4 - k * 3, w, 1, '#5fae4b'); for (let a = 0; a < w; a += 3) R(-(w >> 1) + a, -3 - k * 3, 1, 2, '#3f8a45'); } R(2, -12, 1, 12, '#7fdbe0'); R(-3, -15, 5, 2, '#4f9a48'); break;
    case 'faro': R(-4, -3, 9, 3, '#d9cdb4'); R(-3, -10, 7, 7, '#efe6d2'); R(3, -10, 1, 7, '#bdb096'); R(-2, -16, 5, 6, '#f6efdf'); R(2, -16, 1, 6, '#bdb096'); R(-1, -19, 3, 3, '#ffcf5a'); R(-2, -20, 5, 1, '#a9684a'); R(0, -22, 1, 2, '#a9684a'); g._em && g._em.push([x, y - 18, 'glow']); break;
    case 'anfiteatro': R(-9, -7, 19, 7, '#dcc9a3'); R(-10, -5, 21, 4, '#dcc9a3'); for (const b of [-6, -3]) for (let a = -8; a <= 8; a += 2) R(a, b, 1, 2, '#7c654a'); R(-8, -10, 17, 3, '#c9b48b'); R(-6, -9, 13, 2, '#e8d5a5'); R(-9, -8, 19, 1, '#f0e2c1'); break;
    case 'catedral': R(-4, -9, 9, 9, '#cfc8ba'); for (const a of [-7, 4]) { R(a, -14, 4, 14, '#dcd5c7'); R(a + 3, -14, 1, 14, '#9d9688'); R(a + 1, -19, 2, 5, '#56657c'); R(a, -15, 4, 1, '#56657c'); R(a + 1, -21, 1, 2, '#56657c'); R(a + 1, -11, 1, 3, '#4b5670'); } R(-1, -8, 3, 3, '#7fb5e8'); R(0, -7, 1, 1, '#e86a6a'); R(-1, -3, 3, 3, '#4a382f'); R(-3, -11, 7, 2, '#6a7a92'); break;
    case 'muralla': R(-11, -7, 23, 7, '#9f9a91'); R(-11, -7, 23, 1, '#c2bdb3'); for (const a of [-12, -4, 4, 10]) { R(a, -12, 4, 12, '#b2ada3'); R(a + 3, -12, 1, 12, '#77736c'); R(a, -13, 1, 1, '#b2ada3'); R(a + 2, -13, 1, 1, '#b2ada3'); } R(-1, -18, 6, 18, '#bdb8ae'); R(4, -18, 1, 18, '#77736c'); R(1, -4, 2, 4, '#3a2f2a'); break;
    case 'cupula': R(-8, -6, 17, 6, '#f3e7cd'); R(8, -6, 1, 6, '#cbbd9c'); for (let a = -6; a <= 6; a += 3) R(a, -5, 1, 3, '#64738c'); R(-5, -9, 11, 3, '#f9f0dc'); R(-5, -13, 11, 4, '#e6b13e'); R(-4, -15, 9, 2, '#f0c55b'); R(-2, -17, 5, 2, '#f9dd8a'); R(4, -13, 2, 4, '#b98427'); R(0, -20, 1, 3, '#fff0b8'); break;
    case 'observatorio': R(-7, -6, 15, 6, '#d9cfc0'); R(7, -6, 1, 6, '#aba08e'); R(-5, -11, 11, 5, '#5d7f8f'); R(-3, -13, 7, 2, '#7ba0ae'); R(0, -13, 2, 6, '#1f2b3d'); R(2, -15, 1, 2, '#d8a54a'); R(3, -17, 1, 2, '#d8a54a'); R(-5, -4, 1, 2, '#4d5a70'); R(4, -4, 1, 2, '#4d5a70'); break;
    case 'torre': for (let k = 0; k < 28; k++) { const w = Math.round(8 * Math.pow(1 - k / 28, 2.1)); R(-w, -k - 1, 1, 1, '#5b5f6e'); R(w, -k - 1, 1, 1, '#41444f'); if (k % 2) R(-w, -k - 1, w * 2 + 1, 1, k % 4 === 1 ? '#6d7282' : 'rgba(80,84,98,.55)'); } R(-6, -6, 13, 1, '#8a90a2'); R(-3, -13, 7, 1, '#8a90a2'); R(0, -32, 1, 4, '#5b5f6e'); break;
    case 'coloso': R(-5, -5, 11, 5, '#b9ab93'); R(-4, -8, 9, 3, '#cfc2aa'); R(-2, -17, 5, 9, '#6fae97'); R(2, -17, 1, 9, '#4d8673'); R(-1, -20, 3, 3, '#86c4ad'); R(-2, -21, 5, 1, '#86c4ad'); R(3, -23, 1, 7, '#6fae97'); R(2, -25, 3, 2, '#ffcf5a'); g._em && g._em.push([x + 3, y - 25, 'glow']); break;
    case 'colisionador': for (let k = 0; k < 40; k++) { const a = k / 40 * 6.283; R(Math.round(Math.cos(a) * 12), Math.round(Math.sin(a) * 7) - 6, 2, 2, k % 5 ? '#7d8ba6' : '#5ff0ee'); } R(-3, -9, 7, 5, '#cfd6e2'); R(-3, -9, 7, 1, '#f2f5fa'); R(-1, -7, 3, 1, '#5ff0ee'); g._em && g._em.push([x, y - 6, 'ring']); break;
    case 'ascensorE': R(-6, -3, 13, 3, '#cdd6e8'); R(-4, -6, 9, 3, '#e8edf6'); R(-2, -9, 5, 3, '#f8fafd'); R(0, -72, 1, 64, 'rgba(190,240,255,.8)'); R(-1, -34, 3, 4, '#ffffff'); R(-1, -58, 3, 3, '#9beef0'); g._em && g._em.push([x, y - 9, 'lift']); break;
  }
}

const cityCache = new Map();
// Reparte el coste: pocas ciudades nuevas por fotograma.
export const budget = { n: 0 };
export function citySprite(city, civ, terrain) {
  const col = CIV_COLORS[civ.color], era = civ.era, key = [city.lv, era, civ.color, city.wonders.join(), civ.m.sea > 0 ? 1 : 0].join('|');
  let c = cityCache.get(city.id);
  if (c && c.key === key) return c;
  if (budget.n <= 0) return c || null;
  budget.n--;
  const cv = mk(CW, CH), g = cv.getContext('2d'); g._em = [];
  const r = new RNG(city.seed), n = COUNT[city.lv], px0 = city.x * TS + 6, py0 = city.y * TS + 6;
  const land = (dx, dy) => terrain.elevAt(px0 + dx, py0 + dy) > .004;
  const sp = era >= 6 ? 4.7 : era === 0 ? 4.6 : 4.25, slots = [];
  for (let k = 1, a = r.next() * 6.28; slots.length < n && k < n * 2.4; k++) {
    const q = sp * Math.sqrt(k + 1.1), an = a + k * 2.39996, dx = Math.round(Math.cos(an) * q + r.range(-1, 1)), dy = Math.round(Math.sin(an) * q * .68 + r.range(-.7, .7));
    if (!land(dx, dy)) continue; slots.push({ dx, dy, k });
  }
  const rad = sp * Math.sqrt(n + 1), gc = GROUND[era];
  // Suelo
  g.fillStyle = gc;
  for (let dy = -Math.ceil(rad * .72) - 2; dy <= rad * .72 + 2; dy++) for (let dx = -Math.ceil(rad) - 2; dx <= rad + 2; dx++) {
    const d = (dx / (rad + 2)) ** 2 + (dy / (rad * .7 + 2)) ** 2; if (d > 1 || !land(dx, dy)) continue;
    const h = ((dx * 73856093) ^ (dy * 19349663) ^ city.seed) >>> 0; if (d > .72 && h % 3 === 0) continue;
    g.fillStyle = h % 7 === 0 ? shade(gc, .88) : h % 11 === 0 ? shade(gc, 1.1) : gc; g.fillRect(CX + dx, CY + dy, 1, 1);
  }
  const wall = (era >= 2 && era <= 4 && city.lv >= 3) || (era === 1 && city.lv >= 4), wx = rad + 3, wy = rad * .7 + 3;
  const wc = era === 1 ? '#b98d57' : era === 2 ? '#d5c8ab' : '#a19c93';
  const drawWall = front => { for (let k = 0; k < 90; k++) { const a = k / 90 * 6.283, s = Math.sin(a); if ((s > 0) !== front) continue; const dx = Math.round(Math.cos(a) * wx), dy = Math.round(s * wy); if (!land(dx, dy)) continue; const tw = k % 15 === 0; g.fillStyle = wc; g.fillRect(CX + dx - (tw ? 1 : 0), CY + dy - (tw ? 6 : 3), tw ? 3 : 2, tw ? 6 : 3); g.fillStyle = shade(wc, 1.2); g.fillRect(CX + dx - (tw ? 1 : 0), CY + dy - (tw ? 6 : 3), tw ? 3 : 2, 1); g.fillStyle = shade(wc, .72); g.fillRect(CX + dx + (tw ? 1 : 1), CY + dy - (tw ? 5 : 2), 1, tw ? 5 : 2); } };
  if (wall) drawWall(false);
  // Muelle
  if (civ.m.sea > 0 && city.lv >= 1) { let best = null; for (let k = 0; k < 16; k++) { const a = k / 16 * 6.283; for (let q = 6; q < rad + 11; q++) { const dx = Math.round(Math.cos(a) * q), dy = Math.round(Math.sin(a) * q * .7); if (!land(dx, dy)) { if (!best || q < best[0]) best = [q, a, dx, dy]; break; } } } if (best) { const [, a, dx, dy] = best; g.fillStyle = era >= 5 ? '#8c9098' : '#7d5b3a'; for (let q = -2; q < 7; q++) g.fillRect(CX + dx + Math.round(Math.cos(a) * q), CY + dy + Math.round(Math.sin(a) * q * .7), 2, 2); } }
  const items = slots.map(s => ({ y: s.dy, f: () => { const far = Math.min(1, Math.hypot(s.dx, s.dy / .68) / rad); g._far = far; const old = far > .55 && r.next() < .3 && era > 0 && era < 8 ? era - 1 : era; house(g, CX + s.dx - 2, CY + s.dy, old, r, col); } }));
  let top = 0; items.push({ y: 1, f: () => { g._far = 0; top = center(g, CX, CY + 2, era, city.lv, col, r); } });
  const wp = [[-rad - 8, 1], [rad + 8, 2], [0, rad * .7 + 13]];
  city.wonders.forEach((id, k) => { const [dx, dy] = wp[k % 3].map(Math.round); items.push({ y: dy, f: () => drawWonder(g, id, Math.max(16, Math.min(CW - 16, CX + dx)), CY + dy) }); });
  items.sort((a, b) => a.y - b.y).forEach(i => i.f());
  if (wall) drawWall(true);
  c = { key, cv, em: g._em.map(([x, y, k]) => [x - CX, y - CY, k]), top, rad };
  cityCache.set(city.id, c); return c;
}
export function clearCityCache() { cityCache.clear(); }

// --- Unidades ---
const U = {
  army0: '.k...k...k./.k...k...k./sk..sk..sk./CC..CC..CC./CC..CC..CC./u...u...u..', army2: '.r...r...r.k/.m...m...m.k/.s...s...s.k/WCk.WCk.WCk./WC..WC..WC../.u...u...u..',
  army3: '...m....m..k/...M....M..k/..CCk..CCk.k/.tCCt.tCCt../tttttttttttt/.t..t.t..t../.u..u.u..u..', army4: '.k...k...k../.k...k...k../.s.k.s.k.s.k/CCk.CCk.CCk./CCw.CCw.CCw./.n...n...n..',
  army5: '.v...v...v../.s.k.s.k.s.k/VVk.VVk.VVk./VV..VV..VV../.k...k...k..', army6: '....CC....../...VVVVkkkkk/..VVVVVV..../.VCVVVVVVV../.kakakakak../..kkkkkkk...', army8: '...wW......./..wCCw..ccc./.wwWWwwc..../..a..a....../.aa..aa...../cc..cc......',
  settler: '.t....t...../.s..t.s.uuu./.C..s.C.wwww/.C..C.C.wwww/.u..u.u.uuuu/.........k.k', settler6: '..wwwww...../.CCCCCwCC.../.CCCCCCCCC../..k...k.....',
  trader: '..t...uu..../..s..uuuu.t./..C.tttttst./..C..t.t..../..u..t.t....', trader2: '....wwww..../..t.wwwww.../..s.CCCCCtt./..C.uuuuuttt/.....k..kt.t', trader5: '.k........../.kk.CCC.CCC./.kkkCCCkCCC./akkkkkkkkkk./.k.k.k.k.k..', trader6: 'wwwww......./wwwwwCC...../CCCCCCCc..../CCCCCCCCC.../.k..k.k.....', trader8: '..wwwwww..../.wCCCCCCw.../.WWWWWWWW.../..c.cc.c....',
  prophet: '..ggg../.g...g./..ggg../...s.../..www.u/..www.u/.wwwwwu/.wwwwwu/..www..',
  hero: '..r.....k/.grr...m./.gsg..m../YCCCm..../YCCCu..../YYCC...../.u.u.....',
  boat0: '......../..t..t../uuuuuuuu/.tttttt.', boat1: '....u..../.CCCu..../.CCCuCC../.CCCuCC../....u..../uuuuuuuuu/.uuuuuuu.', boat3: '...w..w..../..www.www.../.wCCwwCCw.../..www.www.../...u..u..u./uuuuuuuuuuu/.uttttttttu/..uuuuuuuu.', boat5: '...k..k..../...C..C..../...k..k..../..wwwwwww../kkkkkkkkkkk/.rrrrrrrrr.', boat6: '.....w...../....www..../..CCwwwvv../aaaaaaaaaaa/.rrrrrrrrr.', boat8: '....ww...../..wwccww.../.wwwwwwwww./CCCCCCCCCCC/..c.ccc.c..',
};
const UP = { k: '#262330', u: '#6d4a30', t: '#a67a4b', s: '#e0ac7c', w: '#f6f3e8', W: '#b9c3d6', m: '#c5ccd8', M: '#8d95a5', r: '#c8463c', a: '#5a5f6d', n: '#2c3e66', v: '#5d6b3c', V: '#66743f', g: '#ffd95e', Y: '#e8a92f', c: '#5ff0ee' };
const unitCache = {};
export function unitSprite(u, civ, water) {
  const e = civ.era; let k;
  if (u.type === 'prophet') k = water ? 'boat0' : 'prophet';
  else if (water) k = e >= 8 ? 'boat8' : e >= 6 ? 'boat6' : e >= 5 ? 'boat5' : e >= 3 ? 'boat3' : e >= 1 ? 'boat1' : 'boat0';
  else if (u.hero) k = 'hero';
  else if (u.type === 'army') k = e >= 8 ? 'army8' : e >= 6 ? 'army6' : e >= 5 ? 'army5' : e >= 4 ? 'army4' : e >= 3 ? 'army3' : e >= 2 ? 'army2' : 'army0';
  else if (u.type === 'settler') k = e >= 6 ? 'settler6' : 'settler';
  else k = e >= 8 ? 'trader8' : e >= 6 ? 'trader6' : e >= 5 ? 'trader5' : e >= 2 ? 'trader2' : 'trader';
  const left = (u.dx || 0) < 0, key = k + civ.color + (left ? 'L' : 'R');
  if (unitCache[key]) return unitCache[key];
  const col = CIV_COLORS[civ.color], pal = Object.assign({}, UP, { C: col }), rows = U[k].split('/'), w = Math.max(...rows.map(r => r.length)), c = mk(w, rows.length), g = c.getContext('2d');
  if (left) { g.translate(w, 0); g.scale(-1, 1); }
  rows.forEach((r, y) => { for (let x = 0; x < r.length; x++) { const q = pal[r[x]]; if (q) { g.fillStyle = q; g.fillRect(x, y, 1, 1); } } });
  return unitCache[key] = c;
}
