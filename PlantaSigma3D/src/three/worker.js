// Persona de la planta con cuerpo articulado (codos y rodillas), cofia y delantal en el proceso,
// y casco en transporte. Cada pieza es una sola malla con color por vértice para que varias
// personas a la vez sean livianas. pose() mezcla caminar, cargar, agacharse, vaciar y pesar.

import * as THREE from 'three';
import { mergeGeometries } from 'three/addons/utils/BufferGeometryUtils.js';

let material = null;
const cache = new Map();
const SKIN = ['#c68e62', '#a8714a', '#d9a679', '#8d5a3a'];
const SHIRT = { operario: '#eceff1', transporte: '#fb8c00', apoyo: '#8e24aa', proceso: '#eceff1' };

const paint = (g, color, x = 0, y = 0, z = 0, sx = 1, sy = 1, sz = 1, rx = 0) => {
  const geo = g;
  if (rx) geo.rotateX(rx);
  geo.scale(sx, sy, sz);
  geo.translate(x, y, z);
  const c = new THREE.Color(color);
  const n = geo.attributes.position.count;
  const a = new Float32Array(n * 3);
  for (let i = 0; i < n; i++) a.set([c.r, c.g, c.b], i * 3);
  geo.setAttribute('color', new THREE.BufferAttribute(a, 3));
  geo.deleteAttribute('uv');
  return geo;
};
const merge = (list) => mergeGeometries(list, false);

function parts(role, seed, detail) {
  const key = `${role}|${seed % 4}|${detail}`;
  if (cache.has(key)) return cache.get(key);
  const low = detail === 'low';
  const rs = low ? 8 : 14;
  const skin = SKIN[seed % 4];
  const shirt = SHIRT[role] || SHIRT.operario;
  const hygienic = role === 'proceso';
  const cap = (r, l) => new THREE.CapsuleGeometry(r, l, low ? 3 : 5, low ? 8 : 12);
  const sph = (r) => new THREE.SphereGeometry(r, rs, Math.ceil(rs * 0.7));
  const bx = (w, h, d) => new THREE.BoxGeometry(w, h, d);
  const pants = '#37474f';
  const boot = hygienic ? '#fafafa' : '#212121';
  const torso = [
    paint(cap(0.17, 0.26), shirt, 0, 0.3, 0, 1.12, 1, 0.7),
    paint(cap(0.15, 0.06), pants, 0, 0.03, 0, 1.1, 0.8, 0.8),
    paint(new THREE.CylinderGeometry(0.055, 0.06, 0.1, rs), skin, 0, 0.57, 0),
    paint(sph(0.105), skin, 0, 0.7, 0.005, 0.95, 1.15, 1),
    ...(hygienic ? [] : [paint(sph(0.018), skin, 0, 0.69, 0.104)])
  ];
  if (hygienic) {
    // cofia, tapabocas y delantal impermeable
    torso.push(paint(new THREE.SphereGeometry(0.122, rs, rs, 0, Math.PI * 2, 0, Math.PI * 0.5), '#b3e5fc', 0, 0.715, -0.012, 1, 1.05, 1), paint(sph(0.078), '#4fc3f7', 0, 0.672, 0.046, 1.0, 0.68, 0.9), paint(sph(0.011), '#1b1b1b', -0.036, 0.722, 0.095), paint(sph(0.011), '#1b1b1b', 0.036, 0.722, 0.095), paint(cap(0.168, 0.2), '#1565c0', 0, 0.27, 0.022, 1.08, 1, 0.7), paint(new THREE.CylinderGeometry(0.165, 0.2, 0.42, rs, 1, true, -1.25, 2.5), '#1565c0', 0, -0.06, 0.02, 1.05, 1, 0.78));
  } else {
    torso.push(paint(new THREE.SphereGeometry(0.13, rs, rs, 0, Math.PI * 2, 0, Math.PI * 0.5), role === 'transporte' ? '#ff9800' : '#ffffff', 0, 0.725, 0, 1, 1, 1.08), paint(new THREE.CylinderGeometry(0.135, 0.135, 0.012, rs), role === 'transporte' ? '#ff9800' : '#ffffff', 0, 0.728, 0.035, 1, 1, 1.1), paint(cap(0.176, 0.12), '#c6ff00', 0, 0.36, 0, 1.12, 1, 0.72), paint(bx(0.405, 0.035, 0.262), '#eceff1', 0, 0.3, 0));
  }
  const glove = hygienic ? '#4fc3f7' : '#37474f';
  const out = {
    torso: merge(torso),
    upper: merge([paint(cap(0.05, 0.2), shirt, 0, -0.13, 0)]),
    fore: merge([paint(cap(0.04, 0.19), hygienic ? shirt : skin, 0, -0.12, 0), paint(sph(0.047), glove, 0, -0.27, 0.008, 0.85, 1.2, 1)]),
    thigh: merge([paint(cap(0.077, 0.29), pants, 0, -0.21, 0)]),
    shin: merge([paint(cap(0.06, 0.2), hygienic ? boot : pants, 0, -0.17, 0), paint(cap(0.052, 0.11), boot, 0, -0.425, 0.045, 1, 0.92, 1, Math.PI / 2)])
  };
  cache.set(key, out);
  return out;
}

export function makeWorker(role = 'operario', { seed = 0, detail = 'medium', shadows = true } = {}) {
  material ||= new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.78, metalness: 0.02, side: THREE.DoubleSide });
  const P = parts(role, seed, detail);
  const mk = (geo) => {
    const m = new THREE.Mesh(geo, material);
    m.castShadow = shadows;
    return m;
  };
  const pivot = (parent, x, y, geo) => {
    const g = new THREE.Group();
    g.position.set(x, y, 0);
    g.add(mk(geo));
    parent.add(g);
    return g;
  };
  const root = new THREE.Group();
  const k = 0.96 + (seed % 5) * 0.02;
  root.scale.setScalar(k);
  const hips = new THREE.Group();
  hips.position.y = 0.93;
  root.add(hips);
  const torso = new THREE.Group();
  torso.add(mk(P.torso));
  hips.add(torso);
  const j = { hips, torso };
  for (const [s, n] of [[-1, 'L'], [1, 'R']]) {
    j[`up${n}`] = pivot(torso, s * 0.225, 0.47, P.upper);
    j[`fo${n}`] = pivot(j[`up${n}`], 0, -0.265, P.fore);
    j[`th${n}`] = pivot(hips, s * 0.09, 0, P.thigh);
    j[`sh${n}`] = pivot(j[`th${n}`], 0, -0.435, P.shin);
  }
  root.userData = { j, seed, cur: null };
  return root;
}

/**
 * Lleva el cuerpo a la postura del momento, con transición suave.
 * st: { speed, walked, carry: null|'crate'|'sack'|'stack'|'jack', act, k, y } · t: segundos
 */
export function poseWorker(mesh, st, t, dt) {
  const { j, seed } = mesh.userData;
  const amp = Math.min(1, (st.speed || 0) / 1.0);
  const ph = ((st.walked || 0) / 1.3) * Math.PI * 2;
  const s = Math.sin(ph);
  const c = Math.cos(ph);
  const breathe = Math.sin(t * 1.7 + seed) * 0.02;
  const o = {
    hipY: 0.93 + (Math.abs(c) * 0.025 - 0.012) * amp,
    lean: 0.05 * amp,
    yaw: s * 0.09 * amp + Math.sin(t * 0.5 + seed * 2) * 0.12 * (1 - amp),
    thL: -s * 0.52 * amp,
    thR: s * 0.52 * amp,
    shL: Math.max(0, c) * 0.95 * amp + 0.04,
    shR: Math.max(0, -c) * 0.95 * amp + 0.04,
    upL: s * 0.42 * amp + breathe,
    upR: -s * 0.42 * amp - breathe,
    foL: -0.22 - 0.25 * amp,
    foR: -0.22 - 0.25 * amp,
    out: 0.08
  };
  const holding = st.carry && st.carry !== 'jack';
  if (holding) {
    Object.assign(o, { upL: -0.55, upR: -0.55, foL: -1.15, foR: -1.15, lean: -0.06, yaw: s * 0.05 * amp, out: 0.02 });
  } else if (st.carry === 'jack') {
    Object.assign(o, { upR: 0.75, foR: -0.15, lean: 0.12 * amp + 0.02 });
  }
  const e = Math.sin(Math.min(1, st.k || 0) * Math.PI);
  if (st.act === 'pick' || st.act === 'place') {
    // cuanto más abajo está la canasta, más se doblan las rodillas (levantar con las piernas)
    const low = Math.max(0, Math.min(1, 1 - (st.y ?? 0.5) / 0.85)) * e;
    o.hipY -= 0.36 * low;
    o.thL = o.thR = -1.15 * low;
    o.shL = o.shR = 1.75 * low;
    o.lean = 0.5 * low + 0.12 * e;
    o.upL = o.upR = -0.55 - 0.35 * e;
    o.foL = o.foR = -1.15 + 0.85 * e;
  } else if (st.act === 'pour') {
    o.upL = o.upR = -0.55 - 0.75 * e;
    o.foL = o.foR = -1.15 + 0.25 * e;
    o.lean = 0.18 * e;
  } else if (st.act === 'push') {
    o.lean = 0.55 * e;
    o.hipY -= 0.12 * e;
    o.thL = -0.5 * e;
    o.shL = 0.7 * e;
    o.thR = 0.25 * e;
    o.upL = o.upR = -0.75 * e - 0.2;
    o.foL = o.foR = -0.2;
  } else if (st.act === 'weigh') {
    const q = Math.sin(t * 6);
    Object.assign(o, { lean: 0.32, upL: -0.75 + q * 0.12, upR: -0.75 - q * 0.12, foL: -0.45, foR: -0.45 });
  } else if (st.act === 'work') {
    const q = Math.sin(t * 2.1 + seed);
    Object.assign(o, { lean: 0.14, upL: -0.6 + q * 0.18, upR: -0.6 - q * 0.18, foL: -0.75 - q * 0.12, foR: -0.75 + q * 0.12 });
  } else if (['grab', 'load', 'unload', 'park'].includes(st.act)) {
    Object.assign(o, { lean: 0.12, upR: -0.6 + 0.3 * e, foR: -0.5 });
  }
  const u = mesh.userData;
  if (!u.cur) u.cur = { ...o };
  const k = 1 - Math.exp(-dt * 13);
  // al caminar las piernas siguen el paso sin retraso para que los pies no patinen
  for (const n in o) u.cur[n] += (o[n] - u.cur[n]) * (amp > 0.5 && /^(th|sh)/.test(n) ? Math.min(1, k * 2.2) : k);
  const q = u.cur;
  j.hips.position.y = q.hipY;
  j.torso.rotation.set(q.lean, q.yaw, 0);
  j.thL.rotation.x = q.thL;
  j.thR.rotation.x = q.thR;
  j.shL.rotation.x = q.shL;
  j.shR.rotation.x = q.shR;
  j.upL.rotation.set(q.upL - q.lean, 0, -q.out);
  j.upR.rotation.set(q.upR - q.lean, 0, q.out);
  j.foL.rotation.x = q.foL;
  j.foR.rotation.x = q.foR;
}
