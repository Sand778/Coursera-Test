// Generación del mundo: celdas de Voronoi con costas irregulares, reinos, tribus y recursos.
import { rng, hash2, noise2 } from './rng.js';
import { KINDS, GKEYS, GOODS, FREE, MOODS } from './data.js';

export const W = 1500, H = 2000;

function clip(poly, tags, ax, ay, bx, by, tag) {
  // Conserva el semiplano más cercano a (ax,ay) que a (bx,by)
  const mx = (ax + bx) / 2, my = (ay + by) / 2, nx = bx - ax, ny = by - ay;
  const d = (p) => (p[0] - mx) * nx + (p[1] - my) * ny;
  const op = [], ot = [];
  for (let i = 0; i < poly.length; i++) {
    const p = poly[i], q = poly[(i + 1) % poly.length], dp = d(p), dq = d(q);
    if (dp <= 0) { op.push(p); ot.push(tags[i]); }
    if ((dp < 0 && dq > 0) || (dp > 0 && dq < 0)) {
      const t = dp / (dp - dq), x = [p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t];
      op.push(x);
      ot.push(dp < 0 ? tag : tags[i]);
    }
  }
  return [op, ot];
}

function voronoi(sites) {
  return sites.map((s, i) => {
    let poly = [[0, 0], [W, 0], [W, H], [0, H]], tags = [-1, -1, -1, -1];
    const near = sites.map((q, j) => [j, (q.x - s.x) ** 2 + (q.y - s.y) ** 2]).filter((e) => e[0] !== i).sort((a, b) => a[1] - b[1]);
    for (const [j, d2] of near) {
      let r2 = 0;
      for (const p of poly) r2 = Math.max(r2, (p[0] - s.x) ** 2 + (p[1] - s.y) ** 2);
      if (d2 > 4 * r2) break;
      [poly, tags] = clip(poly, tags, s.x, s.y, sites[j].x, sites[j].y, j);
    }
    return { poly, tags };
  });
}

function centroid(poly) {
  let a = 0, x = 0, y = 0;
  for (let i = 0; i < poly.length; i++) {
    const p = poly[i], q = poly[(i + 1) % poly.length], c = p[0] * q[1] - q[0] * p[1];
    a += c; x += (p[0] + q[0]) * c; y += (p[1] + q[1]) * c;
  }
  return a ? { x: x / (3 * a), y: y / (3 * a), area: Math.abs(a / 2) } : { x: poly[0][0], y: poly[0][1], area: 0 };
}

// Borde fractal; ambos vecinos obtienen exactamente los mismos puntos
function wiggle(p, q) {
  const flip = p[0] > q[0] || (p[0] === q[0] && p[1] > q[1]);
  const a = flip ? q : p, b = flip ? p : q;
  const len = Math.hypot(b[0] - a[0], b[1] - a[1]);
  const r = rng(hash2(Math.round((a[0] + b[0]) * 4), Math.round((a[1] + b[1]) * 4)));
  let pts = [a, b];
  const steps = len > 90 ? 4 : len > 40 ? 3 : len > 14 ? 2 : 0;
  for (let k = 0; k < steps; k++) {
    const o = [pts[0]];
    for (let i = 0; i < pts.length - 1; i++) {
      const u = pts[i], v = pts[i + 1], dx = v[0] - u[0], dy = v[1] - u[1], off = (r() - 0.5) * 0.3;
      o.push([(u[0] + v[0]) / 2 - dy * off, (u[1] + v[1]) / 2 + dx * off], v);
    }
    pts = o;
  }
  return flip ? pts.reverse() : pts;
}

export function inPoly(poly, x, y) {
  let c = false;
  for (let i = 0, j = poly.length - 1; i < poly.length; j = i++) {
    const a = poly[i], b = poly[j];
    if (a[1] > y !== b[1] > y && x < ((b[0] - a[0]) * (y - a[1])) / (b[1] - a[1]) + a[0]) c = !c;
  }
  return c;
}

function landScore(shape, nz, x, y) {
  const u = x / W - 0.5, v = y / H - 0.5, n = nz(x / 260, y / 260);
  const edge = Math.max(Math.abs(u), Math.abs(v)) * 2;
  if (shape === 'islas') return n - Math.max(0, edge - 0.72) * 1.6;
  if (shape === 'fiordos') return n * 0.75 + 0.34 - Math.hypot(u * 1.35, v * 1.1) * 0.75 - Math.max(0, edge - 0.8);
  return n * 0.5 + 0.62 - Math.hypot(u * 1.5, v * 1.25) * 0.95 - Math.max(0, edge - 0.8);
}

function buildGeo(world, seed) {
  const r = rng(seed), nz = noise2(seed % 9973);
  const cols = 8, rows = 11, sites = [];
  for (let j = 0; j < rows; j++) for (let i = 0; i < cols; i++) {
    sites.push({ x: ((i + 0.5 + (r() - 0.5) * 0.85) / cols) * W, y: ((j + 0.5 + (r() - 0.5) * 0.85) / rows) * H });
  }
  let vor = voronoi(sites);
  for (let k = 0; k < 2; k++) {
    vor.forEach((c, i) => { const m = centroid(c.poly); sites[i] = { x: sites[i].x * 0.35 + m.x * 0.65, y: sites[i].y * 0.35 + m.y * 0.65 }; });
    vor = voronoi(sites);
  }
  const want = world.shape === 'islas' ? 36 : world.shape === 'fiordos' ? 48 : 46;
  const cand = sites.map((s, i) => ({ i, edge: vor[i].tags.includes(-1), v: landScore(world.shape, nz, s.x, s.y) }))
    .filter((c) => !c.edge).sort((a, b) => b.v - a.v);
  let landSet = new Set(cand.slice(0, want).map((c) => c.i));

  if (world.shape !== 'islas') {
    // Fuera islotes sueltos: se cambian por celdas pegadas a la masa principal
    const comp = components(landSet, vor);
    comp.sort((a, b) => b.length - a.length);
    const main = new Set(comp[0]);
    for (const c of comp.slice(1)) if (c.length >= 3) c.forEach((x) => main.add(x));
    for (const c of cand) {
      if (main.size >= want) break;
      if (!main.has(c.i) && vor[c.i].tags.some((t) => main.has(t))) main.add(c.i);
    }
    landSet = main;
  } else {
    // Archipiélago: se rompen las masas de más de seis territorios
    let guard = 0;
    while (guard++ < 40) {
      const big = components(landSet, vor).find((c) => c.length > 7);
      if (!big) break;
      const cut = big.map((i) => [i, vor[i].tags.filter((t) => landSet.has(t)).length + r() * 0.8]).sort((a, b) => b[1] - a[1])[0][0];
      landSet.delete(cut);
    }
    // Se repone lo cortado con islas nuevas, sin volver a fundir masas grandes
    for (const c of cand) {
      if (landSet.size >= want) break;
      if (landSet.has(c.i)) continue;
      landSet.add(c.i);
      if (components(landSet, vor).some((q) => q.length > 7 && q.includes(c.i))) landSet.delete(c.i);
    }
  }

  const ids = [...landSet], idx = new Map(ids.map((s, i) => [s, i]));
  const cells = ids.map((si, i) => {
    const { poly, tags } = vor[si], pts = [], edges = [];
    for (let k = 0; k < poly.length; k++) {
      const p = poly[k], q = poly[(k + 1) % poly.length], w = wiggle(p, q);
      edges.push({ to: idx.has(tags[k]) ? idx.get(tags[k]) : -1, pts: w });
      for (let m = 0; m < w.length - 1; m++) pts.push(w[m]);
    }
    const c = centroid(pts);
    return { id: i, x: c.x, y: c.y, area: c.area, poly: pts, edges, adj: [], coast: edges.some((e) => e.to < 0) };
  });
  for (const c of cells) for (const e of c.edges) {
    if (e.to < 0) continue;
    const a = e.pts[0], b = e.pts[e.pts.length - 1];
    if (Math.hypot(a[0] - b[0], a[1] - b[1]) < 22) continue;
    if (!c.adj.some((n) => n.to === e.to)) {
      const m = e.pts[Math.floor(e.pts.length / 2)], o = cells[e.to];
      c.adj.push({ to: e.to, mx: m[0], my: m[1], sea: false, len: Math.hypot(m[0] - c.x, m[1] - c.y) + Math.hypot(m[0] - o.x, m[1] - o.y) });
    }
  }
  // simetría por si un borde corto se filtró de un lado
  for (const c of cells) c.adj = c.adj.filter((n) => cells[n.to].adj.some((m) => m.to === c.id));

  // Rutas marítimas: cortas entre costas, y las necesarias para que nadie quede aislado
  const link = (a, b) => {
    const d = Math.hypot(a.x - b.x, a.y - b.y), k = r() < 0.5 ? 1 : -1;
    const mx = (a.x + b.x) / 2 - ((b.y - a.y) / d) * d * 0.16 * k, my = (a.y + b.y) / 2 + ((b.x - a.x) / d) * d * 0.16 * k;
    a.adj.push({ to: b.id, mx, my, sea: true, len: d * 1.1 });
    b.adj.push({ to: a.id, mx, my, sea: true, len: d * 1.1 });
  };
  const compOf = () => {
    const c = new Array(cells.length).fill(-1);
    let n = 0;
    for (const s of cells) {
      if (c[s.id] >= 0) continue;
      const st = [s.id]; c[s.id] = n;
      while (st.length) for (const e of cells[st.pop()].adj) if (c[e.to] < 0) { c[e.to] = n; st.push(e.to); }
      n++;
    }
    return { c, n };
  };
  for (let g = 0; g < 60; g++) {
    const { c, n } = compOf();
    if (n <= 1) break;
    let best = null;
    for (const a of cells) for (const b of cells) if (c[a.id] !== c[b.id]) {
      const d = Math.hypot(a.x - b.x, a.y - b.y);
      if (!best || d < best.d) best = { a, b, d };
    }
    link(best.a, best.b);
  }
  if (world.shape !== 'continente') {
    const pairs = [];
    for (const a of cells) for (const b of cells) if (a.id < b.id && a.coast && b.coast && !a.adj.some((e) => e.to === b.id)) {
      const d = Math.hypot(a.x - b.x, a.y - b.y);
      if (d < world.seaRange) pairs.push([a, b, d]);
    }
    pairs.sort((p, q) => p[2] - q[2]);
    for (const [a, b] of pairs) {
      if (a.adj.filter((e) => e.sea).length >= 3 || b.adj.filter((e) => e.sea).length >= 3) continue;
      if (crossesLand(cells, a, b)) continue;
      link(a, b);
    }
  }
  return { W, H, cells, world, seed };
}

function crossesLand(cells, a, b) {
  for (let k = 1; k < 10; k++) {
    const x = a.x + ((b.x - a.x) * k) / 10, y = a.y + ((b.y - a.y) * k) / 10;
    for (const c of cells) if (c !== a && c !== b && Math.hypot(c.x - x, c.y - y) < 140 && inPoly(c.poly, x, y)) return true;
  }
  return false;
}

function components(set, vor) {
  const seen = new Set(), out = [];
  for (const s of set) {
    if (seen.has(s)) continue;
    const st = [s], c = []; seen.add(s);
    while (st.length) {
      const u = st.pop(); c.push(u);
      for (const t of vor[u].tags) if (set.has(t) && !seen.has(t)) { seen.add(t); st.push(t); }
    }
    out.push(c);
  }
  return out;
}

export function hops(geo, from) {
  const d = new Array(geo.cells.length).fill(Infinity), q = [from];
  d[from] = 0;
  for (let i = 0; i < q.length; i++) for (const e of geo.cells[q[i]].adj) if (d[e.to] === Infinity) { d[e.to] = d[q[i]] + 1; q.push(e.to); }
  return d;
}

export function garrisonFor(kind, f, r) {
  const n = KINDS[kind].gar * f;
  if (kind === 'tribu') return { m: Math.round(n * 0.5), l: Math.round(n * 0.2), a: Math.round(n * 0.3), c: 0 };
  if (kind === 'aldea') return { m: Math.round(n), l: 0, a: 0, c: 0 };
  if (kind === 'pueblo') return { m: Math.round(n * 0.75), l: Math.round(n * 0.25), a: 0, c: 0 };
  const a = 0.25 + (r ? r() * 0.1 : 0.05);
  return { m: Math.round(n * 0.35), l: Math.round(n * (0.65 - a)), a: Math.round(n * a), c: 0 };
}

// Devuelve la geometría (se regenera con la semilla) y el estado inicial (lo que se guarda).
export function makeWorld(world, seed) {
  const geo = buildGeo(world, seed), r = rng(seed ^ 0x5bd1e995), n = geo.cells.length;
  const K = world.kings;

  // Capitales alejadas entre sí
  const dist = (a, b) => Math.hypot(geo.cells[a].x - geo.cells[b].x, geo.cells[a].y - geo.cells[b].y);
  let caps = [], bestScore = -1;
  for (let t = 0; t < 60; t++) {
    const c = [r.int(0, n - 1)];
    while (c.length < K) {
      let b = 0, bs = -1;
      for (let i = 0; i < n; i++) { const s = Math.min(...c.map((q) => dist(i, q))) * (geo.cells[i].adj.length > 2 ? 1 : 0.6); if (s > bs) { bs = s; b = i; } }
      c.push(b);
    }
    let m = Infinity;
    for (let i = 0; i < K; i++) for (let j = 0; j < i; j++) m = Math.min(m, dist(c[i], c[j]));
    if (m > bestScore) { bestScore = m; caps = c; }
  }
  const owner = new Array(n).fill(FREE), quota = Math.round((n * (1 - world.free)) / K);
  caps.forEach((c, i) => { owner[c] = i + 1; });
  const cnt = new Array(K + 1).fill(1);
  for (let round = 0; round < quota - 1; round++) for (let k = 1; k <= K; k++) {
    let best = -1, bs = Infinity;
    for (let i = 0; i < n; i++) {
      if (owner[i] !== FREE || !geo.cells[i].adj.some((e) => owner[e.to] === k)) continue;
      const s = dist(i, caps[k - 1]) * (0.8 + r() * 0.4);
      if (s < bs) { bs = s; best = i; }
    }
    if (best >= 0) { owner[best] = k; cnt[k]++; }
  }

  // Tipos de asentamiento
  const kind = new Array(n).fill('aldea');
  for (let k = 1; k <= K; k++) {
    const cap = caps[k - 1], mine = [];
    for (let i = 0; i < n; i++) if (owner[i] === k && i !== cap) mine.push(i);
    kind[cap] = 'capital';
    const border = r.shuffle(mine.filter((i) => geo.cells[i].adj.some((e) => owner[e.to] !== k)));
    if (border.length > 1) kind[border[0]] = 'fortaleza';
    const rest = r.shuffle(mine.filter((i) => kind[i] !== 'fortaleza'));
    ['ciudad', 'villa', 'pueblo', 'aldea', 'pueblo', 'aldea', 'villa', 'aldea', 'pueblo', 'aldea'].forEach((q, j) => { if (rest[j] !== undefined) kind[rest[j]] = q; });
    if (!rest.some((i) => kind[i] === 'aldea') && rest.length) kind[rest[rest.length - 1]] = 'aldea';
  }
  for (let i = 0; i < n; i++) if (owner[i] === FREE) kind[i] = r() < world.tribes ? 'tribu' : r.pick(['aldea', 'aldea', 'pueblo', 'pueblo', 'villa']);

  // Hogar: aldea de un reino con tierra libre y comercio cerca
  let home = -1, hs = -Infinity;
  for (let i = 0; i < n; i++) {
    if (kind[i] !== 'aldea' || owner[i] === FREE) continue;
    const d = hops(geo, i);
    let s = r() * 0.5 + Math.min(4, geo.cells[i].adj.length) * 0.4;
    for (let j = 0; j < n; j++) {
      if (owner[j] === FREE && d[j] <= 2) s += d[j] === 1 ? 1.6 : 0.5;
      if (d[j] === 1 && KINDS[kind[j]].size > 1.5) s += 0.6;
    }
    if (s > hs) { hs = s; home = i; }
  }
  if (home < 0) { home = owner.findIndex((o, i) => o > 0 && kind[i] !== 'capital'); kind[home] = 'aldea'; }

  // Nombres
  const names = r.shuffle(world.names.split(',')), used = new Set(), name = new Array(n);
  const kn = world.kn.slice(0, K);
  kn.forEach((q, i) => { const short = q.replace(/^\S+ de /, ''); name[caps[i]] = short; used.add(short); });
  let ni = 0;
  for (let i = 0; i < n; i++) if (!name[i]) { while (used.has(names[ni % names.length]) && ni < names.length) ni++; name[i] = names[ni % names.length]; used.add(name[i]); ni++; }

  // Recursos: cada lugar produce uno o dos bienes y ansía otros dos
  const T = geo.cells.map((c, i) => {
    const ki = kind[i], prodPool = ki === 'tribu' ? ['especias', 'madera', 'lana', 'sal'] : ki === 'aldea' ? ['trigo', 'lana', 'madera', 'sal', 'vino'] : ki === 'ciudad' || ki === 'capital' ? ['vino', 'hierro', 'especias'] : ['hierro', 'vino', 'lana', 'sal', 'madera', 'trigo'];
    const prod = r.shuffle(prodPool).slice(0, ki === 'aldea' || ki === 'tribu' ? 1 : 2);
    const want = r.shuffle(GKEYS.filter((g) => !prod.includes(g))).slice(0, ki === 'aldea' || ki === 'tribu' ? 2 : 3);
    const px = {};
    for (const g of GKEYS) px[g] = prod.includes(g) ? 0.6 : want.includes(g) ? 1.6 : 0.95 + r() * 0.15;
    return {
      id: i, name: name[i], kind: ki, owner: owner[i], gar: garrisonFor(ki, owner[i] === FREE ? 0.9 + r() * 0.4 : 0.9 + r() * 0.3, r),
      wall: KINDS[ki].wall, unrest: 0, prod, want, px, biz: {}, sack: 0,
    };
  });
  if (!T[home].prod.includes('trigo')) { T[home].px[T[home].prod[0]] = 1; T[home].prod = ['trigo']; T[home].want = T[home].want.filter((g) => g !== 'trigo'); T[home].px.trigo = 0.6; }
  // Que siempre haya un vecino con hambre de lo que produce tu aldea
  const nb = geo.cells[home].adj.map((e) => T[e.to]).sort((a, b) => KINDS[b.kind].size - KINDS[a.kind].size)[0];
  nb.prod = nb.prod.filter((g) => g !== 'trigo'); if (!nb.prod.length) nb.prod = ['sal'];
  nb.px[nb.prod[0]] = 0.6; if (!nb.want.includes('trigo')) nb.want.push('trigo'); nb.px.trigo = 1.65;

  const moods = r.shuffle(Object.keys(MOODS));
  const kings = [null];
  for (let k = 1; k <= K; k++) kings.push({
    id: k, name: kn[k - 1], short: kn[k - 1].replace(/^\S+ de /, ''), art: kn[k - 1].split(' ')[0], cap: caps[k - 1], color: k - 1, mood: moods[(k - 1) % moods.length],
    gold: 250, alive: true, rel: 0, inf: 0, tariff: 0.12, puppet: false, debt: 0, debtDay: 0, cd: {}, think: r() * 6, exhaust: 0,
  });
  kings[owner[home]].rel = 10; kings[owner[home]].tariff = 0.05;
  return { geo, T, K: kings, home, liege: owner[home] };
}

export { GOODS };
