// Aspecto 3D de cada cosa del inventario según su nombre y unidad: frascos y garrafas con su nivel
// real, bolsas y sacos, herramientas, equipos de medición, guantes, cascos, canastas de cereza…

import * as THREE from 'three';
import { mat } from './materials.js';
import { crateMesh } from './crates.js';
import { norm } from '../core/catalog.js';

const geo = new Map();
const G = (key, make) => {
  if (!geo.has(key)) geo.set(key, make());
  return geo.get(key);
};
const BOX = () => G('box', () => new THREE.BoxGeometry(1, 1, 1));
const CYL = () => G('cyl', () => new THREE.CylinderGeometry(1, 1, 1, 18));
const SPH = () => G('sph', () => new THREE.SphereGeometry(1, 16, 12));
const TOR = () => G('tor', () => new THREE.TorusGeometry(1, 0.32, 8, 22));
const CAP = () => G('cap', () => new THREE.CapsuleGeometry(1, 1.4, 4, 12));

const place = (m, x, y, z) => {
  m.position.set(x, y, z);
  m.castShadow = true;
  m.receiveShadow = true;
  return m;
};
export function box(w, h, d, material, x = 0, y = 0, z = 0) {
  const m = place(new THREE.Mesh(BOX(), material), x, y, z);
  m.scale.set(w, h, d);
  return m;
}
export function cyl(r, h, material, x = 0, y = 0, z = 0, facing = false) {
  const m = place(new THREE.Mesh(CYL(), material), x, y, z);
  m.scale.set(r, h, r);
  if (facing) m.rotation[facing === 'x' ? 'z' : 'x'] = Math.PI / 2; // acostado: a lo largo de x o de z
  return m;
}
const ball = (r, material, x, y, z, sy = 1) => {
  const m = place(new THREE.Mesh(SPH(), material), x, y, z);
  m.scale.set(r, r * sy, r);
  return m;
};
const ring = (r, material, x, y, z) => {
  const m = place(new THREE.Mesh(TOR(), material), x, y, z);
  m.scale.set(r, r, r);
  m.rotation.x = Math.PI / 2;
  return m;
};

// ---------------------------------------------------------------- Qué forma tiene cada cosa
const LIQ = [
  [/ph 4|buffer.*4/, '#ef5350'],
  [/ph 7|buffer.*7/, '#ffd54f'],
  [/ph 10|buffer.*10/, '#42a5f5'],
  [/kcl|almacenamiento/, '#b3e5fc'],
  [/hipoclorito|cloro/, '#fff59d'],
  [/amonio|desinfect/, '#80deea'],
  [/jabon|detergente|desengras/, '#7e57c2'],
  [/alcohol/, '#e1f5fe'],
  [/jugo|cereza/, '#c62828'],
  [/pintura|sellador/, '#fafafa'],
  [/agua/, '#81d4fa']
];
const RULES = [
  [/canasta/, 'crate'],
  [/tubos? falcon|\btubos?\b/, 'tube'],
  [/\bvasos?\b|precipitado/, 'glass'],
  [/\btazas?\b/, 'cup'],
  [/cuchara/, 'spoon'],
  [/casco/, 'helmet'],
  [/bota|zapato/, 'boot'],
  [/guante/, 'glove'],
  [/gafa|lente/, 'goggles'],
  [/auditiv|orejera/, 'muffs'],
  [/chaleco|delantal|chaqueta|faja|arnes/, 'cloth'],
  [/tapaboca|cofia|gorro|paquete|sobre|levadura/, 'pack'],
  [/escoba|trapeador|pala|rastrillo|recogedor|cepillo/, 'broom'],
  [/martillo/, 'hammer'],
  [/taladro|engrasadora|pistola/, 'drill'],
  [/llave|destornill|alicate|juego/, 'wrench'],
  [/refractometro/, 'refracto'],
  [/phmetro|multimetro|medidor|termometro|registrador|orp/, 'meter'],
  [/balanza|bascula/, 'scale'],
  [/tostador|molino|prensa|hidrolavadora|bomba|chiller|enfriador|equipo|tanque/, 'machine'],
  [/escalera/, 'ladder'],
  [/carretilla/, 'cart'],
  [/cintillo/, 'ties'],
  [/manguera|rollo|cinta|papel|etiqueta|extension/, 'roll'],
  [/membrana|cartucho|filtro/, 'cartridge'],
  [/barril|bidon/, 'drum'],
  [/cilindro|gas/, 'gas'],
  [/saco|fique/, 'sack'],
  [/bolsa/, 'pack'],
  [/caja|carton/, 'box']
];

export function lookOf(it) {
  const n = norm(it.name);
  const liquid = LIQ.find(([rx]) => rx.test(n))?.[1];
  if (it.unit === 'mL') return { shape: 'bottle', color: liquid || '#90caf9' };
  if (it.unit === 'L') return { shape: 'jug', color: liquid || '#90caf9' };
  if (it.unit === 'gal') return { shape: 'can', color: liquid || '#ffcc80' };
  if (it.unit === 'g' || it.unit === 'kg') return { shape: 'bag', color: /cereza/.test(n) ? '#c62828' : /verde/.test(n) ? '#9ccc65' : /tostado|cafe/.test(n) ? '#5d4037' : liquid || '#d7ccc8' };
  const r = RULES.find(([rx]) => rx.test(n));
  return { shape: r ? r[1] : 'box', color: null };
}

// ---------------------------------------------------------------- Unidades
const steel = () => mat('#b0bec5', { metal: 0.65, rough: 0.35 });
const dark = () => mat('#37474f', { rough: 0.55 });
const wood = () => mat('#a1887f', { rough: 0.85 });

/** Una unidad de la forma pedida: { group, w, d, h } en metros (tamaño de exhibición). */
function unit(shape, color, seed = 0) {
  const g = new THREE.Group();
  const out = (w, d, h) => ({ group: g, w, d, h });
  switch (shape) {
    case 'crate': {
      g.add(crateMesh({ color: '#1565c0', full: false, scale: 0.42 }));
      return out(0.25, 0.17, 0.13);
    }
    case 'tube':
      g.add(cyl(0.013, 0.1, mat('#e3f2fd', { opacity: 0.6, rough: 0.2 }), 0, 0.055, 0), cyl(0.015, 0.016, mat('#1e88e5'), 0, 0.112, 0));
      return out(0.034, 0.034, 0.125);
    case 'glass':
      g.add(cyl(0.032, 0.07, mat('#e1f5fe', { opacity: 0.45, rough: 0.1 }), 0, 0.035, 0));
      return out(0.075, 0.075, 0.08);
    case 'cup':
      g.add(cyl(0.034, 0.045, mat('#fafafa', { rough: 0.35 }), 0, 0.024, 0), cyl(0.029, 0.004, mat('#4e342e'), 0, 0.047, 0));
      return out(0.08, 0.08, 0.055);
    case 'spoon':
      g.add(box(0.012, 0.005, 0.13, steel(), 0, 0.004, 0.01), ball(0.017, steel(), 0, 0.007, -0.062, 0.35));
      return out(0.036, 0.16, 0.02);
    case 'helmet': {
      const c = mat(['#fdd835', '#ffffff', '#ff7043'][seed % 3], { rough: 0.35 });
      const dome = place(new THREE.Mesh(G('dome', () => new THREE.SphereGeometry(1, 18, 10, 0, Math.PI * 2, 0, Math.PI / 2)), c), 0, 0.01, 0);
      dome.scale.set(0.075, 0.07, 0.09);
      g.add(dome, box(0.1, 0.008, 0.05, c, 0, 0.012, 0.09));
      return out(0.17, 0.22, 0.085);
    }
    case 'boot': {
      const c = mat('#263238', { rough: 0.6 });
      for (const s of [-1, 1]) g.add(cyl(0.03, 0.12, c, s * 0.038, 0.085, -0.02), box(0.058, 0.045, 0.13, c, s * 0.038, 0.023, 0.015), box(0.06, 0.01, 0.135, mat('#fbc02d'), s * 0.038, 0.005, 0.015));
      return out(0.16, 0.16, 0.15);
    }
    case 'glove':
      g.add(box(0.16, 0.06, 0.11, mat('#1e88e5', { rough: 0.7 }), 0, 0.03, 0), box(0.1, 0.004, 0.035, mat('#0d47a1'), 0, 0.062, 0), ball(0.022, mat('#4fc3f7', { rough: 0.6 }), 0, 0.068, 0, 0.7));
      return out(0.17, 0.12, 0.085);
    case 'goggles':
      for (const s of [-1, 1]) g.add(cyl(0.027, 0.02, mat('#b3e5fc', { opacity: 0.6, rough: 0.1 }), s * 0.032, 0.028, 0, true));
      g.add(box(0.13, 0.012, 0.012, dark(), 0, 0.05, 0));
      return out(0.14, 0.06, 0.06);
    case 'muffs':
      for (const s of [-1, 1]) g.add(cyl(0.03, 0.022, mat('#e53935', { rough: 0.5 }), s * 0.045, 0.031, 0, 'x'), cyl(0.024, 0.01, dark(), s * 0.031, 0.031, 0, 'x'));
      g.add(box(0.1, 0.007, 0.016, dark(), 0, 0.083, 0), box(0.007, 0.05, 0.016, dark(), -0.05, 0.06, 0), box(0.007, 0.05, 0.016, dark(), 0.05, 0.06, 0));
      return out(0.15, 0.07, 0.085);
    case 'cloth': {
      const c = mat(['#c6ff00', '#90a4ae', '#ffb74d', '#4db6ac'][seed % 4], { rough: 0.95 });
      g.add(box(0.17, 0.028, 0.13, c, 0, 0.014, 0), box(0.165, 0.004, 0.018, mat('#eceff1', { rough: 0.3 }), 0, 0.03, 0.03));
      return out(0.18, 0.14, 0.034);
    }
    case 'pack':
      g.add(box(0.13, 0.05, 0.09, mat('#e3f2fd', { rough: 0.35 }), 0, 0.025, 0), box(0.08, 0.052, 0.02, mat('#29b6f6'), 0, 0.026, 0));
      return out(0.14, 0.1, 0.055);
    case 'broom':
      g.add(box(0.014, 0.014, 0.34, wood(), 0, 0.02, 0), box(0.09, 0.03, 0.05, mat(['#43a047', '#e53935', '#1e88e5'][seed % 3], { rough: 0.9 }), 0, 0.018, -0.18));
      return out(0.1, 0.4, 0.04);
    case 'hammer':
      g.add(box(0.018, 0.018, 0.2, wood(), 0, 0.02, 0.02), box(0.08, 0.026, 0.026, steel(), 0, 0.022, -0.085));
      return out(0.09, 0.25, 0.04);
    case 'drill':
      g.add(box(0.045, 0.05, 0.13, mat('#00838f', { rough: 0.45 }), 0, 0.1, 0), box(0.034, 0.08, 0.04, mat('#00838f', { rough: 0.45 }), 0, 0.045, 0.035), box(0.05, 0.03, 0.07, dark(), 0, 0.015, 0.035), cyl(0.007, 0.07, steel(), 0, 0.1, -0.095, true));
      return out(0.07, 0.24, 0.14);
    case 'wrench':
      for (let i = 0; i < 5; i++) g.add(box(0.012, 0.008, 0.11 + i * 0.012, steel(), (i - 2) * 0.026, 0.006, 0), cyl(0.011, 0.009, steel(), (i - 2) * 0.026, 0.006, -0.06 - i * 0.006));
      return out(0.15, 0.2, 0.02);
    case 'refracto': {
      const b = cyl(0.016, 0.13, dark(), 0, 0.02, 0, true);
      g.add(b, cyl(0.021, 0.03, mat('#212121'), 0, 0.021, 0.07, true), box(0.03, 0.008, 0.045, mat('#b3e5fc', { opacity: 0.8 }), 0, 0.036, -0.055));
      return out(0.06, 0.2, 0.05);
    }
    case 'meter':
      g.add(box(0.07, 0.025, 0.14, mat('#fbc02d', { rough: 0.5 }), 0, 0.014, 0), box(0.052, 0.004, 0.04, mat('#0b3d2e', { emissive: '#1de9b6', rough: 0.2 }), 0, 0.028, -0.035), cyl(0.014, 0.008, dark(), 0, 0.03, 0.025));
      return out(0.09, 0.16, 0.04);
    case 'scale':
      g.add(box(0.17, 0.035, 0.18, mat('#eceff1', { rough: 0.4 }), 0, 0.018, 0), box(0.14, 0.008, 0.11, steel(), 0, 0.042, -0.025), box(0.07, 0.004, 0.025, mat('#0b3d2e', { emissive: '#1de9b6', rough: 0.2 }), 0, 0.037, 0.065));
      return out(0.19, 0.2, 0.05);
    case 'machine':
      g.add(box(0.17, 0.12, 0.15, mat(['#00897b', '#546e7a', '#ef6c00'][seed % 3], { rough: 0.5 }), 0, 0.075, 0), box(0.11, 0.05, 0.1, steel(), 0, 0.16, 0), cyl(0.016, 0.03, dark(), 0.05, 0.06, 0.085, true), box(0.18, 0.014, 0.16, dark(), 0, 0.008, 0));
      return out(0.2, 0.19, 0.19);
    case 'ladder':
      for (const s of [-1, 1]) g.add(box(0.012, 0.014, 0.36, mat('#ffa000'), s * 0.045, 0.01, 0));
      for (let i = -3; i <= 3; i++) g.add(box(0.09, 0.01, 0.014, steel(), 0, 0.01, i * 0.05));
      return out(0.12, 0.38, 0.025);
    case 'cart': {
      const t = box(0.14, 0.06, 0.17, mat('#2e7d32', { rough: 0.5 }), 0, 0.085, -0.02);
      t.rotation.x = 0.12;
      g.add(t, cyl(0.032, 0.02, mat('#212121'), 0, 0.032, -0.1));
      for (const s of [-1, 1]) g.add(box(0.01, 0.01, 0.16, wood(), s * 0.05, 0.07, 0.12));
      return out(0.16, 0.34, 0.13);
    }
    case 'ties': {
      const c = mat(color || '#fdd835', { rough: 0.5 });
      for (let i = -3; i <= 3; i++) g.add(box(0.006, 0.004, 0.17, c, i * 0.012, 0.004 + Math.abs(i) * 0.001, i * 0.003));
      g.add(box(0.1, 0.012, 0.014, mat('#eceff1'), 0, 0.008, 0));
      return out(0.11, 0.18, 0.02);
    }
    case 'roll':
      g.add(ring(0.055, mat(['#eceff1', '#4fc3f7', '#ffb74d'][seed % 3], { rough: 0.8 }), 0, 0.02, 0));
      return out(0.16, 0.16, 0.045);
    case 'cartridge':
      g.add(cyl(0.026, 0.2, mat('#fafafa', { rough: 0.5 }), 0, 0.1, 0), cyl(0.028, 0.012, mat('#1565c0'), 0, 0.2, 0), cyl(0.028, 0.012, mat('#1565c0'), 0, 0.006, 0));
      return out(0.07, 0.07, 0.21);
    case 'drum':
      g.add(cyl(0.065, 0.19, mat('#1565c0', { rough: 0.5 }), 0, 0.095, 0), cyl(0.067, 0.01, mat('#0d47a1'), 0, 0.06, 0), cyl(0.067, 0.01, mat('#0d47a1'), 0, 0.13, 0));
      return out(0.15, 0.15, 0.2);
    case 'gas':
      g.add(cyl(0.05, 0.17, mat('#c62828', { rough: 0.45 }), 0, 0.085, 0), ball(0.05, mat('#c62828', { rough: 0.45 }), 0, 0.17, 0, 0.6), cyl(0.012, 0.03, steel(), 0, 0.21, 0));
      return out(0.12, 0.12, 0.22);
    case 'sack': {
      const m = place(new THREE.Mesh(CAP(), mat('#cdb48e', { rough: 1 })), 0, 0.045, 0);
      m.scale.set(0.055, 0.045, 0.045);
      m.rotation.z = Math.PI / 2;
      g.add(m);
      return out(0.2, 0.1, 0.09);
    }
    case 'box':
    default:
      g.add(box(0.14, 0.1, 0.11, mat('#c9a06a', { rough: 0.9 }), 0, 0.05, 0), box(0.142, 0.012, 0.02, mat('#e6cfa6', { rough: 0.6 }), 0, 0.096, 0));
      return out(0.15, 0.12, 0.105);
  }
}

// ---------------------------------------------------------------- Envases con nivel
const SHELL = { bottle: [0.036, 0.13], jug: [0.075, 0.2], can: [0.06, 0.12], bag: [0.075, 0.15] };

function vessel(shape, color) {
  const g = new THREE.Group();
  const [r, h] = SHELL[shape];
  let fill;
  if (shape === 'bag') {
    // bolsa transparente: el contenido baja con el nivel
    g.add(box(r * 1.9, h, r * 1.2, mat('#e3f2fd', { opacity: 0.28, rough: 0.2 }), 0, h / 2, 0), box(r * 1.9, 0.012, r * 0.4, mat('#29b6f6'), 0, h, 0));
    fill = box(r * 1.78, h, r * 1.08, mat(color, { rough: 0.95 }), 0, 0, 0);
  } else {
    const shell = shape === 'can' ? mat('#cfd8dc', { opacity: 0.4, metal: 0.4, rough: 0.3 }) : mat('#eceff1', { opacity: 0.3, rough: 0.12 });
    g.add(cyl(r, h, shell, 0, h / 2, 0));
    if (shape === 'bottle') g.add(cyl(r * 0.42, 0.025, shell, 0, h + 0.012, 0), cyl(r * 0.48, 0.02, mat('#263238'), 0, h + 0.032, 0), box(r * 1.5, h * 0.36, 0.002, mat('#fafafa', { rough: 0.8 }), 0, h * 0.45, r + 0.001));
    else if (shape === 'jug') g.add(cyl(r * 0.3, 0.03, mat('#1565c0'), 0, h + 0.015, 0), box(0.02, 0.09, 0.03, shell, r + 0.012, h * 0.7, 0));
    else g.add(cyl(r * 1.03, 0.01, steel(), 0, h, 0));
    fill = cyl(r * 0.92, h, mat(color, { rough: 0.25, opacity: shape === 'can' ? 1 : 0.92 }), 0, 0, 0);
  }
  fill.castShadow = false;
  g.add(fill);
  const base = fill.scale.y;
  const set = (k) => {
    const v = Math.max(0.0001, Math.min(1, k)) * 0.94;
    fill.scale.y = base * v;
    fill.position.y = (h * v) / 2 + 0.003;
    fill.visible = k > 0.001;
  };
  return { group: g, set, w: r * 2.2, d: r * 2.2, h: h + (shape === 'bottle' ? 0.045 : 0.03) };
}

const STACKS = new Set(['box', 'sack', 'crate', 'pack', 'cloth', 'roll', 'cup', 'glove']);

/**
 * Construye la exhibición de un ítem dentro de una casilla (w × d metros, altura maxH).
 * Devuelve { group, h, level, setLevel?, unit() } — unit() crea una copia para animarla.
 */
export function buildLook(it, { w = 0.3, d = 0.3, maxH = 0.3, level = 1, pallet = false } = {}) {
  const group = new THREE.Group();
  if (pallet) {
    group.add(crateMesh({ pallet: true, count: Math.max(0, it.qty), tie: it.tie || '#fdd835' }));
    return { group, h: 0.15 + Math.ceil(it.qty / 4) * 0.31, level: 1 };
  }
  const { shape, color } = lookOf(it);
  const make = () => {
    if (SHELL[shape]) {
      const v = vessel(shape, color);
      v.set(Math.max(0.15, level));
      return v.group;
    }
    return unit(shape, color).group;
  };
  if (SHELL[shape]) {
    // con presentación (frasco de 500 mL) se dibuja un frasco por envase; el último, a medias
    const size = it.pack?.size;
    const n = size ? Math.max(1, Math.min(6, Math.ceil(it.qty / size - 1e-6))) : 1;
    const probe = vessel(shape, color);
    const s = Math.min(1.25, (w / probe.w) * 0.95, (d / probe.d) * 0.95, maxH / probe.h);
    const cols = Math.max(1, Math.min(n, Math.floor(w / (probe.w * s * 0.62)) || 1));
    const rows = Math.ceil(n / cols);
    const k = n > 1 ? Math.min(s, w / (cols * probe.w), d / (rows * probe.d)) : s;
    const vs = Array.from({ length: n }, (_, i) => {
      const v = i ? vessel(shape, color) : probe;
      v.group.scale.setScalar(k);
      v.group.position.set(((i % cols) - (Math.min(cols, n) - 1) / 2) * probe.w * k, 0, (Math.floor(i / cols) - (rows - 1) / 2) * probe.d * k);
      group.add(v.group);
      return v;
    });
    const total = size ? it.qty / size : level;
    const setLevel = (lv) => vs.forEach((v, i) => v.set(size ? Math.max(0, Math.min(1, lv * (total / (level || 1)) - i)) : lv));
    const look = { group, h: probe.h * k, level, setLevel: (lv) => setLevel(lv), unit: () => scaled(make(), k) };
    setLevel(level);
    if (!(it.qty > 0)) fade(group);
    return look;
  }
  // por unidades: hasta 12 a la vista; las cajas y sacos se apilan, lo demás va en una sola capa
  const u0 = unit(shape, color);
  const flat = !STACKS.has(shape);
  const n = Math.max(1, Math.min(flat ? 8 : 12, Math.round(it.qty)));
  const s = Math.min(1.5, (w / u0.w) * 0.95, (d / u0.d) * 0.95, maxH / u0.h);
  let best = { k: 0 };
  for (let c = 1; c <= n; c++)
    for (let r = 1; r <= Math.ceil(n / c); r++) {
      const lay = Math.ceil(n / (c * r));
      if (lay > 1 && flat) continue;
      const k = Math.min(s, w / (c * u0.w), d / (r * u0.d), maxH / (lay * u0.h));
      // entre dos arreglos parecidos se prefiere el más bajo: se cuenta mejor de un vistazo
      const score = k * 0.86 ** (lay - 1);
      if (score > (best.score || 0) + 1e-6) best = { k, c, r, lay, score };
    }
  if (!best.k) best = { k: s, c: 1, r: 1, lay: 1 };
  for (let i = 0; i < Math.min(n, best.c * best.r * best.lay); i++) {
    const u = i ? unit(shape, color, i) : u0;
    const c = i % best.c;
    const r = Math.floor(i / best.c) % best.r;
    u.group.scale.setScalar(best.k);
    u.group.position.set((c - (best.c - 1) / 2) * u0.w * best.k, Math.floor(i / (best.c * best.r)) * u0.h * best.k, (r - (best.r - 1) / 2) * u0.d * best.k);
    group.add(u.group);
  }
  if (!(it.qty > 0)) fade(group);
  return { group, h: best.lay * u0.h * best.k, level: 1, unit: () => scaled(make(), best.k) };
}

const scaled = (g, k) => {
  const o = new THREE.Group();
  g.scale.setScalar(k);
  o.add(g);
  return o;
};

/** Silueta de lo que no hay: se ve el hueco que falta llenar. */
function fade(group) {
  const ghost = mat('#ff8a80', { opacity: 0.22, rough: 0.9 });
  group.traverse((m) => {
    if (m.isMesh) {
      m.material = ghost;
      m.castShadow = false;
    }
  });
}
