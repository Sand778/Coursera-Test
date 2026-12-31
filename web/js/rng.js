// Generador pseudoaleatorio con semilla: el mismo mundo siempre sale igual.
// Las sumas van por mitades de 16 bits: ningún paso sale de 32 bits con signo, así que
// el resultado no depende de cómo recorte cada motor los números grandes.
const add32 = (x, y) => {
  const lo = (x & 0xffff) + (y & 0xffff);
  return (((x >>> 16) + (y >>> 16) + (lo >>> 16)) << 16) | (lo & 0xffff);
};
export function rng(seed) {
  let a = seed > 2147483647 ? seed - 4294967296 : seed | 0;
  const r = () => {
    a = add32(a, 0x6d2b79f5);
    let t = Math.imul(a ^ (a >>> 15), a | 1);
    t ^= add32(t, Math.imul(t ^ (t >>> 7), t | 61));
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
  r.state = () => a;
  r.range = (lo, hi) => lo + (hi - lo) * r();
  r.int = (lo, hi) => Math.floor(lo + (hi - lo + 1) * r());
  r.pick = (arr) => arr[Math.floor(r() * arr.length)];
  r.chance = (p) => r() < p;
  r.shuffle = (arr) => {
    const o = arr.slice();
    for (let i = o.length - 1; i > 0; i--) {
      const j = Math.floor(r() * (i + 1));
      [o[i], o[j]] = [o[j], o[i]];
    }
    return o;
  };
  return r;
}

export function hash2(x, y) {
  let h = Math.imul(x | 0, 374761393) ^ Math.imul(y | 0, 668265263);
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return (h ^ (h >>> 16)) >>> 0;
}

// Ruido suave de valores, 0..1
export function noise2(seed) {
  const v = (i, j) => hash2(i * 7 + seed, j * 13 - seed) / 4294967296;
  const f = (t) => t * t * (3 - 2 * t);
  const n = (x, y) => {
    const i = Math.floor(x), j = Math.floor(y), u = f(x - i), w = f(y - j);
    const a = v(i, j), b = v(i + 1, j), c = v(i, j + 1), d = v(i + 1, j + 1);
    return a + (b - a) * u + (c - a) * w + (a - b - c + d) * u * w;
  };
  return (x, y) => n(x, y) * 0.62 + n(x * 2.1 + 9, y * 2.1 - 4) * 0.27 + n(x * 4.3, y * 4.3) * 0.11;
}
