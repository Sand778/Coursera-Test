// Modelos 3D procedimentales de cada tipo de equipo. Se construyen con primitivas y luego
// se fusionan por material (pocas llamadas de dibujo → fluido en celulares y en GPUs de
// gama baja). El nivel de detalle ('low' | 'medium' | 'high') controla segmentos y extras.

import * as THREE from 'three';
import { mergeGeometries } from 'three/addons/utils/BufferGeometryUtils.js';
import { getType } from '../core/catalog.js';
import { M, mat, cardboardTexture } from './materials.js';
import { PLANT_BUILDERS } from './modelsPlant.js';

class Builder {
  constructor(detail) {
    this.group = new THREE.Group();
    this.detail = detail;
    this.seg = detail === 'low' ? 10 : detail === 'medium' ? 18 : 28;
  }
  add(geo, material, x, y, z, r = {}) {
    const m = new THREE.Mesh(geo, material);
    m.position.set(x, y, z);
    if (r.rx) m.rotation.x = r.rx;
    if (r.ry) m.rotation.y = r.ry;
    if (r.rz) m.rotation.z = r.rz;
    this.group.add(m);
    return m;
  }
  box(w, h, d, material, x = 0, y = 0, z = 0, r) {
    return this.add(new THREE.BoxGeometry(Math.max(0.01, w), Math.max(0.01, h), Math.max(0.01, d)), material, x, y + h / 2, z, r);
  }
  /** caja centrada en y (sin desplazar a la base) */
  boxc(w, h, d, material, x, y, z, r) {
    return this.add(new THREE.BoxGeometry(Math.max(0.01, w), Math.max(0.01, h), Math.max(0.01, d)), material, x, y, z, r);
  }
  cyl(rt, rb, h, material, x = 0, y = 0, z = 0, r = {}, seg = this.seg) {
    return this.add(new THREE.CylinderGeometry(rt, rb, h, r.seg || seg), material, x, y, z, r);
  }
  sphere(rad, material, x, y, z, seg = this.seg) {
    return this.add(new THREE.SphereGeometry(rad, seg, Math.max(6, seg / 2)), material, x, y, z);
  }
  legs(w, d, h, material, inset = 0.08, t = 0.06) {
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) this.box(t, h, t, material, sx * (w / 2 - inset), 0, sz * (d / 2 - inset));
  }
  hasHigh() {
    return this.detail === 'high';
  }
  notLow() {
    return this.detail !== 'low';
  }
}

let _diamondTex = null;
/** Lámina de aluminio con relieve de diamante (piso del cuarto frío). */
function diamondTexture() {
  if (_diamondTex) return _diamondTex;
  const c = document.createElement('canvas');
  c.width = c.height = 64;
  const g = c.getContext('2d');
  g.fillStyle = '#c9cfd3';
  g.fillRect(0, 0, 64, 64);
  g.strokeStyle = '#eef2f4';
  g.lineWidth = 3;
  for (let i = 0; i < 4; i++) for (let k = 0; k < 4; k++) {
    const x = i * 16 + (k % 2) * 8;
    const y = k * 16;
    g.beginPath();
    if ((i + k) % 2) { g.moveTo(x + 2, y + 10); g.lineTo(x + 10, y + 4); } else { g.moveTo(x + 2, y + 4); g.lineTo(x + 10, y + 10); }
    g.stroke();
  }
  _diamondTex = new THREE.CanvasTexture(c);
  _diamondTex.wrapS = _diamondTex.wrapT = THREE.RepeatWrapping;
  _diamondTex.repeat.set(10, 14);
  return _diamondTex;
}

const tint = (o, fallback) => o.color || getType(o.type).color || fallback;

const BUILDERS = {
  scale(o, b) {
    const { w, d } = o;
    b.box(w, 0.1, d, M.darkSteel(), 0, 0, 0);
    b.box(w * 0.96, 0.02, d * 0.96, mat('#7b858c', { rough: 0.4, metal: 0.6 }), 0, 0.1, 0);
    b.cyl(0.03, 0.03, 1.1, M.steel(), w / 2 - 0.1, 0.55, -d / 2 + 0.1);
    b.box(0.35, 0.25, 0.12, mat(tint(o), { rough: 0.5 }), w / 2 - 0.1, 1.05, -d / 2 + 0.1);
    b.box(0.25, 0.12, 0.02, M.screen(), w / 2 - 0.1, 1.12, -d / 2 + 0.17);
  },
  hopper(o, b) {
    const { w, d, h } = o;
    const top = h * 0.5;
    b.legs(w * 0.85, d * 0.85, h * 0.55, M.darkSteel(), 0.05, 0.1);
    const g = b.add(new THREE.CylinderGeometry(Math.max(w, d) * 0.62, 0.25, top, 4, 1, true), mat(tint(o), { rough: 0.4, metal: 0.6, side: THREE.DoubleSide }), 0, h * 0.55 + top / 2, 0);
    g.rotation.y = Math.PI / 4;
    b.box(w * 0.9, 0.08, d * 0.9, M.darkSteel(), 0, h - 0.04, 0);
    b.box(0.35, 0.5, 0.35, M.steel(), 0, h * 0.35, 0);
  },
  pulper(o, b) {
    const { w, d, h } = o;
    b.legs(w * 0.9, d * 0.9, h * 0.35, M.darkSteel());
    b.box(w * 0.85, h * 0.35, d * 0.8, mat(tint(o), { rough: 0.45, metal: 0.3 }), 0, h * 0.35, 0);
    b.cyl(d * 0.32, d * 0.32, w * 0.7, M.steel(), 0, h * 0.62, 0, { rz: Math.PI / 2 });
    const hp = b.add(new THREE.CylinderGeometry(d * 0.5, d * 0.18, h * 0.3, 4, 1, true), mat('#9e9e9e', { metal: 0.6, rough: 0.4, side: THREE.DoubleSide }), -w * 0.15, h * 0.85, 0);
    hp.rotation.y = Math.PI / 4;
    b.cyl(0.16, 0.16, 0.4, M.blue(), w * 0.42, h * 0.45, d * 0.25, { rz: Math.PI / 2 });
    b.box(0.6, 0.06, d * 0.5, M.steel(), w * 0.55, h * 0.3, 0, { rz: -0.4 });
  },
  tank(o, b) {
    const { w, d, h } = o;
    const r = Math.min(w, d) / 2 - 0.05;
    b.legs(r * 1.3, r * 1.3, 0.35, M.steel(), 0.05);
    b.cyl(0.12, r, 0.3, M.steel(), 0, 0.45, 0);
    b.cyl(r, r, h - 0.7, mat(tint(o), { rough: 0.25, metal: 0.85 }), 0, 0.6 + (h - 0.7) / 2, 0);
    b.cyl(r * 1.02, r * 1.02, 0.06, M.steel(), 0, h - 0.07, 0);
    b.add(new THREE.CircleGeometry(r * 0.98, b.seg), M.coffee(), 0, h - 0.2, 0, { rx: -Math.PI / 2 });
    if (b.notLow()) {
      b.cyl(0.03, 0.03, 0.5, M.steel(), r + 0.05, 0.35, 0);
      b.box(0.12, 0.08, 0.06, M.screen(), r + 0.02, 1.0, 0);
    }
  },
  washer(o, b) {
    const { w, d, h } = o;
    b.legs(w * 0.95, d * 0.9, h * 0.5, M.darkSteel());
    b.box(w, h * 0.5, d, mat(tint(o), { rough: 0.4, metal: 0.4 }), 0, h * 0.5, 0);
    b.box(w * 0.92, 0.02, d * 0.8, M.water(), 0, h * 0.92, 0);
    b.cyl(0.05, 0.05, w * 0.9, M.steel(), 0, h + 0.1, 0, { rz: Math.PI / 2 });
    b.cyl(0.15, 0.15, 0.35, M.blue(), w / 2 + 0.1, h * 0.55, 0, { rz: Math.PI / 2 });
  },
  dryer(o, b) {
    const { w, d, h } = o;
    const r = Math.min(w, d) / 2 - 0.1;
    b.box(w, 0.6, d, M.darkSteel(), 0, 0, 0);
    b.cyl(r, r, h * 0.55, mat(tint(o), { rough: 0.4, metal: 0.5 }), 0, 0.6 + h * 0.275, 0);
    b.cyl(0.25, r, h * 0.25, M.steel(), 0, 0.6 + h * 0.55 + h * 0.125, 0);
    b.cyl(0.25, 0.25, 0.4, M.darkSteel(), 0, h - 0.2, 0);
    b.cyl(0.3, 0.3, w * 0.4, M.steel(), w * 0.35, 0.9, 0, { rz: Math.PI / 2 });
    if (b.notLow()) {
      for (let i = 0; i < 6; i++) b.box(0.4, 0.03, 0.03, M.yellow(), -r - 0.1, 0.8 + i * (h * 0.12), 0.25);
      b.box(0.03, h * 0.75, 0.03, M.yellow(), -r - 0.28, 0.6, 0.25);
      b.box(0.03, h * 0.75, 0.03, M.yellow(), -r + 0.1, 0.6, 0.25);
    }
  },
  greenhouse(o, b) {
    const { w, d, h } = o;
    for (const sx of [-1, 1]) for (let i = 0; i <= 3; i++) b.box(0.08, h * 0.6, 0.08, M.steel(), sx * (w / 2 - 0.05), 0, -d / 2 + (i * d) / 3);
    const roof = b.add(new THREE.CylinderGeometry(w / 2, w / 2, d, b.seg, 1, true, -Math.PI / 2, Math.PI), mat('#e3f2fd', { rough: 0.2, opacity: 0.35, side: THREE.DoubleSide }), 0, h * 0.6, 0, { rx: Math.PI / 2 });
    roof.scale.set(1, 1, (h * 0.4) / (w / 2));
    const beds = 3;
    for (let i = 0; i < beds; i++) {
      const bw = (w * 0.8) / beds;
      const x = -w * 0.4 + bw * (i + 0.5);
      b.legs(bw * 0.85, d * 0.9, 0.7, M.wood(), 0.05, 0.05);
      b.box(bw * 0.85, 0.06, d * 0.9, M.wood(), x, 0.7, 0);
      b.box(bw * 0.8, 0.04, d * 0.85, M.coffee(), x, 0.76, 0);
      b.group.children.slice(-6, -2).forEach((m) => (m.position.x += x));
    }
  },
  furnace(o, b) {
    const { w, d, h } = o;
    b.box(w, h * 0.55, d, M.brick(), 0, 0, 0);
    b.box(w * 0.4, h * 0.2, 0.05, M.black(), 0, h * 0.1, d / 2 + 0.01);
    b.cyl(0.18, 0.2, h * 0.6, M.darkSteel(), w * 0.25, h * 0.55 + h * 0.3, -d * 0.2);
  },
  huller(o, b) {
    const { w, d, h } = o;
    b.box(w * 0.8, h * 0.5, d * 0.8, mat(tint(o), { rough: 0.45, metal: 0.4 }), 0, 0, 0);
    const hp = b.add(new THREE.CylinderGeometry(d * 0.4, d * 0.12, h * 0.25, 4, 1, true), mat('#8a959c', { rough: 0.4, metal: 0.5, side: THREE.DoubleSide }), -w * 0.15, h * 0.62, 0);
    hp.rotation.y = Math.PI / 4;
    b.cyl(0.25, 0.25, h * 0.35, M.steel(), w * 0.32, h * 0.65, -d * 0.2);
    b.cyl(0.25, 0.05, h * 0.2, M.steel(), w * 0.32, h * 0.38, -d * 0.2);
    b.box(0.4, 0.06, 0.25, M.steel(), w * 0.45, h * 0.25, d * 0.2, { rz: -0.5 });
    b.cyl(0.18, 0.18, 0.4, M.blue(), -w * 0.4, h * 0.2, d * 0.3, { rz: Math.PI / 2 });
  },
  sieve(o, b) {
    const { w, d, h } = o;
    b.legs(w * 0.9, d * 0.9, h * 0.6, M.darkSteel());
    b.boxc(w * 0.95, 0.15, d * 0.9, mat(tint(o), { rough: 0.5, metal: 0.3 }), 0, h * 0.7, 0, { rz: 0.12 });
    b.boxc(w * 0.9, 0.02, d * 0.8, mat('#c5cfd6', { rough: 0.3, metal: 0.7 }), 0, h * 0.79, 0, { rz: 0.12 });
    b.cyl(0.14, 0.14, 0.3, M.blue(), -w * 0.4, h * 0.45, d * 0.35, { rz: Math.PI / 2 });
  },
  gravity(o, b) {
    const { w, d, h } = o;
    b.box(w * 0.7, h * 0.55, d * 0.6, mat(tint(o), { rough: 0.5, metal: 0.3 }), 0, 0, 0);
    b.boxc(w, 0.08, d, mat('#d0d6da', { rough: 0.35, metal: 0.6 }), 0, h * 0.75, 0, { rz: 0.08, rx: 0.06 });
    b.box(0.5, 0.3, 0.3, M.steel(), -w * 0.4, h * 0.75, 0);
    b.cyl(0.2, 0.2, 0.3, M.blue(), w * 0.3, h * 0.3, d * 0.35, { rx: Math.PI / 2 });
  },
  sortTable(o, b) {
    const { w, d, h } = o;
    b.legs(w, d, h * 0.9, M.steel());
    b.box(w, 0.08, d, M.steel(), 0, h * 0.9, 0);
    b.box(w * 0.95, 0.02, d * 0.5, M.rubber(), 0, h * 0.98, 0);
    b.box(w * 0.9, 0.02, d * 0.45, M.coffeeGreen(), 0, h * 1.0, 0);
    if (b.notLow()) {
      for (const sx of [-1, 1]) b.box(0.04, 1.2, 0.04, M.steel(), sx * w * 0.45, h, 0);
      b.box(w * 0.95, 0.05, 0.15, M.light(), 0, h + 1.2, 0);
    }
  },
  roaster(o, b) {
    const { w, d, h } = o;
    b.box(w * 0.6, h * 0.45, d * 0.7, mat(tint(o), { rough: 0.5, metal: 0.3 }), -w * 0.15, 0, 0);
    b.cyl(d * 0.32, d * 0.32, w * 0.55, M.black(), -w * 0.15, h * 0.62, 0, { rz: Math.PI / 2 });
    b.cyl(0.03, 0.03, 0.01, M.steel(), 0, 0, 0);
    b.cyl(d * 0.3, d * 0.3, 0.15, M.steel(), w * 0.3, h * 0.35, 0);
    b.cyl(0.12, 0.12, h * 0.6, M.darkSteel(), -w * 0.35, h * 0.95, -d * 0.2);
    const hp = b.add(new THREE.CylinderGeometry(0.3, 0.1, 0.35, 4, 1, true), mat('#9e9e9e', { metal: 0.6, rough: 0.4, side: THREE.DoubleSide }), -w * 0.1, h * 0.92, 0);
    hp.rotation.y = Math.PI / 4;
    b.box(0.25, 0.18, 0.03, M.screen(), w * 0.1, h * 0.35, d * 0.36);
  },
  grinder(o, b) {
    const { w, d, h } = o;
    b.box(w * 0.7, h * 0.6, d * 0.7, mat(tint(o), { rough: 0.5, metal: 0.3 }), 0, 0, 0);
    b.cyl(w * 0.35, 0.08, h * 0.3, M.glass(), 0, h * 0.78, 0);
  },
  packer(o, b) {
    const { w, d, h } = o;
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.box(0.08, h, 0.08, M.steel(), sx * (w / 2 - 0.05), 0, sz * (d / 2 - 0.05));
    b.box(w, 0.08, d, M.steel(), 0, h - 0.08, 0);
    b.box(w * 0.7, h * 0.35, d * 0.6, mat(tint(o), { rough: 0.4, metal: 0.3 }), 0, h * 0.5, 0);
    b.cyl(w * 0.3, 0.08, h * 0.2, M.steel(), 0, h * 0.4, 0);
    b.box(w * 0.6, 0.1, d * 0.6, M.darkSteel(), 0, 0.3, 0);
    b.box(0.5, 0.35, 0.4, M.cardboard(), 0, 0.4, 0);
    b.box(0.3, 0.2, 0.03, M.screen(), w / 2 - 0.2, h * 0.6, d / 2 + 0.01);
  },
  table(o, b) {
    const { w, d, h } = o;
    b.legs(w, d, h - 0.05, M.steel());
    b.box(w, 0.05, d, mat(tint(o, '#a1887f'), { rough: 0.7 }), 0, h - 0.05, 0);
    if (b.notLow()) b.box(0.4, 0.3, 0.3, M.cardboard(), w * 0.2, h, 0);
  },
  conveyor(o, b) {
    const { w, d, h } = o;
    const n = Math.max(2, Math.round(w / 1.2));
    for (let i = 0; i < n; i++) {
      const x = -w / 2 + 0.1 + (i * (w - 0.2)) / (n - 1);
      for (const sz of [-1, 1]) b.box(0.05, h - 0.1, 0.05, M.darkSteel(), x, 0, sz * (d / 2 - 0.05));
    }
    for (const sz of [-1, 1]) b.box(w, 0.12, 0.05, mat(tint(o), { metal: 0.4, rough: 0.5 }), 0, h - 0.12, sz * (d / 2 - 0.03));
    b.box(w * 0.98, 0.03, d * 0.85, M.rubber(), 0, h - 0.05, 0);
    if (b.notLow()) for (let i = 0; i < 4; i++) b.box(0.35, 0.25, 0.3, M.cardboard(), -w / 2 + 0.5 + i * (w / 4), h - 0.02, 0);
  },
  rack(o, b) {
    const { w, d, h } = o;
    const bays = Math.max(1, Math.round(w / 1.4));
    for (let i = 0; i <= bays; i++) {
      const x = -w / 2 + (i * w) / bays;
      for (const sz of [-1, 1]) b.box(0.07, h, 0.07, M.orange(), x, 0, sz * (d / 2 - 0.04));
    }
    const levels = Math.max(2, Math.round(h / 0.75));
    for (let l = 0; l < levels; l++) {
      const y = 0.12 + (l * (h - 0.2)) / levels;
      for (const sz of [-1, 1]) b.box(w, 0.08, 0.05, M.blue(), 0, y, sz * (d / 2 - 0.04));
      b.box(w, 0.025, d * 0.95, M.wood(), 0, y + 0.08, 0);
      if (b.notLow())
        for (let i = 0; i < bays; i++) {
          const x = -w / 2 + ((i + 0.5) * w) / bays;
          if ((i + l) % 3 !== 2) b.box((w / bays) * 0.7, 0.4, d * 0.75, l % 2 ? M.sack() : mat('#c9a06a', { map: cardboardTexture(), rough: 0.9 }), x, y + 0.11, 0);
        }
    }
  },
  pallet(o, b) {
    const { w, d } = o;
    for (const sz of [-1, 0, 1]) b.box(w, 0.08, 0.12, M.wood(), 0, 0, sz * (d / 2 - 0.08));
    for (let i = 0; i < 5; i++) b.box(0.12, 0.025, d, M.wood(), -w / 2 + 0.08 + (i * (w - 0.16)) / 4, 0.08, 0);
  },
  palletBoxes(o, b) {
    BUILDERS.pallet(o, b);
    const cw = 0.4;
    const cd = 0.3;
    const ch = 0.3;
    const nx = Math.max(1, Math.floor(o.w / cw));
    const nz = Math.max(1, Math.floor(o.d / cd));
    const ny = Math.max(1, Math.floor((o.h - 0.12) / ch));
    const m = mat('#c9a06a', { map: cardboardTexture(), rough: 0.9 });
    for (let y = 0; y < ny; y++) for (let i = 0; i < nx; i++) for (let k = 0; k < nz; k++) b.box(cw * 0.96, ch * 0.97, cd * 0.96, m, -o.w / 2 + cw * (i + 0.5), 0.105 + y * ch, -o.d / 2 + cd * (k + 0.5));
  },
  palletSacks(o, b) {
    BUILDERS.pallet(o, b);
    const ny = Math.max(1, Math.floor((o.h - 0.12) / 0.25));
    for (let y = 0; y < ny; y++)
      for (let i = 0; i < 2; i++)
        for (let k = 0; k < 2; k++) {
          const geo = new THREE.CapsuleGeometry(0.16, 0.38, 4, b.detail === 'low' ? 6 : 10);
          const m = b.add(geo, y % 2 ? M.sack() : mat('#bfa57d', { rough: 1 }), -o.w / 4 + (i * o.w) / 2, 0.24 + y * 0.25, -o.d / 4 + (k * o.d) / 2, { rz: Math.PI / 2 });
          m.scale.set(1, 1, 0.55);
          if (y % 2) m.rotation.y = Math.PI / 2;
        }
  },
  junk(o, b) {
    const { w, d, h } = o;
    let s = [...o.id].reduce((a, c) => a + c.charCodeAt(0), 0);
    const rnd = () => ((s = (s * 9301 + 49297) % 233280) / 233280);
    for (let i = 0; i < 7; i++) {
      const sw = 0.2 + rnd() * w * 0.4;
      const sh = 0.1 + rnd() * h * 0.6;
      const sd = 0.2 + rnd() * d * 0.4;
      b.box(sw, sh, sd, mat(['#6d6d6d', '#8d6e63', '#546e7a', '#9e9e9e'][i % 4], { rough: 0.9 }), (rnd() - 0.5) * (w - sw), 0, (rnd() - 0.5) * (d - sd), { ry: rnd() * 3 });
    }
  },
  walls(o, b, wallMat, opts = {}) {
    const { w, d, h } = o;
    const t = 0.1;
    const door = Math.min(opts.doorWidth || 1.1, w * 0.6);
    const dx = Math.max(-w / 2 + door / 2 + t, Math.min(w / 2 - door / 2 - t, opts.doorX ?? 0));
    // muro con hueco de puerta en una cara (z = ±d/2)
    const face = (z, cx, withDoor, panel) => {
      if (!withDoor) return b.box(w, h, t, wallMat, 0, 0, z);
      const left = cx - door / 2 + w / 2;
      const right = w / 2 - (cx + door / 2);
      if (left > 0.01) b.box(left, h, t, wallMat, -w / 2 + left / 2, 0, z);
      if (right > 0.01) b.box(right, h, t, wallMat, w / 2 - right / 2, 0, z);
      b.box(door, Math.max(0.05, h - 2.1), t, wallMat, cx, 2.1, z);
      if (panel) b.box(door * 0.95, 2.05, 0.06, panel, cx, 0, z + (z > 0 ? 0.03 : -0.03));
    };
    face(d / 2 - t / 2, dx, true, opts.doorPanel);
    const rear = opts.rearDoorX != null;
    face(-d / 2 + t / 2, opts.rearDoorX ?? 0, rear, opts.rearPanel || opts.doorPanel);
    b.box(t, h, d, wallMat, -w / 2 + t / 2, 0, 0);
    b.box(t, h, d, wallMat, w / 2 - t / 2, 0, 0);
    b.box(w, 0.02, d, mat('#cfd8dc', { rough: 0.8 }), 0, 0, 0);
  },
  coldRoom(o, b) {
    const { w, d, h } = o;
    const p = o.params || {};
    const doorX = p.doorX ?? 0;
    BUILDERS.walls(o, b, mat(p.panelColor || '#f5f7f8', { rough: 0.3, metal: 0.15 }), { doorX, rearDoorX: p.rearDoorX, doorPanel: mat('#f2f4f5', { rough: 0.35, metal: 0.2 }), rearPanel: mat('#b8c0c5', { rough: 0.35, metal: 0.3 }) });
    b.box(w, 0.1, d, mat('#eceff1', { rough: 0.4 }), 0, h, 0);
    b.box(1.2, 0.45, 0.5, M.steel(), 0, h + 0.1, -d * 0.2);
    // controlador de temperatura sobre la puerta y manija
    b.box(0.45, 0.35, 0.12, M.white(), doorX + 0.75, 2.25, d / 2 + 0.06);
    b.box(0.14, 0.06, 0.01, mat('#d50000', { rough: 0.3, emissive: '#ff1744' }), doorX + 0.75, 2.4, d / 2 + 0.125);
    b.box(0.12, 0.2, 0.05, M.darkSteel(), doorX + 0.35, 1.0, d / 2 + 0.06);
    if (p.rearDoorX != null) b.box(0.2, 0.05, 0.05, M.darkSteel(), p.rearDoorX + 0.3, 1.05, -d / 2 - 0.06);
    // piso de aluminio antideslizante (lámina de diamante), luz de techo y luz de emergencia
    if (p.floor === 'diamond') b.box(w - 0.16, 0.015, d - 0.16, mat('#c9cfd3', { rough: 0.3, metal: 0.85, map: diamondTexture() }), 0, 0.004, 0);
    if (p.lights) {
      b.box(0.22, 0.06, 0.22, M.light(), 0, h - 0.08, 0);
      if (p.rearDoorX != null) {
        b.box(0.36, 0.12, 0.09, M.white(), p.rearDoorX, 2.2, -d / 2 + 0.1);
        for (const sx of [-1, 1]) b.box(0.08, 0.06, 0.03, M.light(), p.rearDoorX + sx * 0.1, 2.24, -d / 2 + 0.16);
      }
    }
    if (b.notLow() && !p.empty) {
      b.box(0.9, 1.8, 0.5, M.steel(), -w / 2 + 0.6, 0.05, -d / 2 + 0.4);
      b.box(1.2, 0.8, 0.9, M.cardboard(), w / 2 - 0.8, 0.05, -d / 2 + 0.6);
    }
  },
  lab(o, b) {
    const { w, d } = o;
    BUILDERS.walls({ ...o, h: Math.min(o.h, 2.6) }, b, mat('#e0f7fa', { rough: 0.6, opacity: 0.85 }));
    b.box(w * 0.8, 0.9, 0.6, M.white(), 0, 0, -d / 2 + 0.4);
    b.box(w * 0.8, 0.04, 0.62, M.black(), 0, 0.9, -d / 2 + 0.4);
    if (b.notLow()) {
      for (let i = 0; i < 5; i++) b.cyl(0.05, 0.04, 0.08, M.white(), -w * 0.3 + i * 0.25, 0.98, -d / 2 + 0.4);
      b.box(0.35, 0.25, 0.3, M.darkSteel(), w * 0.25, 0.94, -d / 2 + 0.4);
      b.box(1.2, 0.9, 0.8, M.white(), 0, 0, d * 0.05);
      b.box(0.6, 1.8, 0.45, M.steel(), w / 2 - 0.45, 0, 0);
    }
  },
  office(o, b) {
    const { w, d } = o;
    BUILDERS.walls({ ...o, h: Math.min(o.h, 2.6) }, b, mat('#ede7f6', { rough: 0.7, opacity: 0.85 }));
    b.box(1.4, 0.75, 0.7, M.wood(), 0, 0, -d * 0.15);
    b.box(0.5, 0.35, 0.05, M.black(), 0, 0.75, -d * 0.25);
    b.box(0.5, 0.5, 0.5, M.black(), 0, 0, d * 0.1);
    if (b.notLow()) b.box(0.45, 1.9, 0.5, M.steel(), -w / 2 + 0.35, 0, -d / 2 + 0.35);
  },
  bathroom(o, b) {
    const { w, d } = o;
    BUILDERS.walls({ ...o, h: Math.min(o.h, 2.5) }, b, mat('#e8f5e9', { rough: 0.6 }), { doorPanel: mat('#a5d6a7', { rough: 0.6 }) });
    b.box(0.4, 0.45, 0.6, M.white(), -w / 4, 0, -d / 2 + 0.4);
    b.box(0.4, 0.45, 0.6, M.white(), w / 4, 0, -d / 2 + 0.4);
    b.box(0.6, 0.85, 0.45, M.white(), w / 2 - 0.4, 0, d * 0.1);
  },
  lockers(o, b) {
    const { w, d } = o;
    BUILDERS.walls({ ...o, h: Math.min(o.h, 2.5) }, b, mat('#dcedc8', { rough: 0.6, opacity: 0.85 }));
    const n = Math.max(2, Math.floor((w - 0.4) / 0.4));
    for (let i = 0; i < n; i++) b.box(0.38, 1.8, 0.45, i % 2 ? M.blue() : mat('#2a6bb5', { rough: 0.5, metal: 0.3 }), -w / 2 + 0.3 + i * 0.4, 0, -d / 2 + 0.35);
    b.box(w * 0.6, 0.45, 0.35, M.wood(), 0, 0, d * 0.05);
  },
  storeRoom(o, b) {
    const { w, d } = o;
    BUILDERS.walls({ ...o, h: Math.min(o.h, 3) }, b, mat(tint(o), { rough: 0.8, opacity: 0.9 }), { doorPanel: null });
    const pal = { w: 1.2, d: 1, h: 1.2, id: o.id + 'p' };
    const sub = new Builder(b.detail);
    for (let i = 0; i < Math.max(1, Math.floor((w - 0.5) / 1.4)); i++) {
      for (let k = 0; k < Math.max(1, Math.floor((d - 1.6) / 1.2)); k++) {
        const sb = new Builder(b.detail);
        (o.type === 'almacen_pt' ? BUILDERS.palletBoxes : BUILDERS.palletSacks)(pal, sb);
        sb.group.position.set(-w / 2 + 0.85 + i * 1.4, 0, -d / 2 + 0.75 + k * 1.2);
        sub.group.add(sb.group);
      }
    }
    b.group.add(sub.group);
  },
  cabinet(o, b) {
    const { w, d, h } = o;
    b.box(w, h, d, mat(tint(o), { rough: 0.5, metal: 0.3 }), 0, 0, 0);
    b.box(0.02, h * 0.9, 0.01, M.black(), 0, h * 0.05, d / 2 + 0.005);
    b.box(w * 0.9, 0.18, 0.01, M.white(), 0, h * 0.82, d / 2 + 0.006);
    if (b.notLow()) for (const sx of [-1, 1]) b.box(0.03, 0.2, 0.03, M.steel(), sx * 0.08, h * 0.5, d / 2 + 0.02);
  },
  toolboard(o, b) {
    const { w, d, h } = o;
    b.box(w, h * 0.45, d, mat(tint(o), { rough: 0.5, metal: 0.4 }), 0, 0, 0);
    b.box(w, h * 0.55, 0.04, mat('#eceff1', { rough: 0.8 }), 0, h * 0.45, -d / 2 + 0.05);
    if (b.notLow()) {
      for (let i = 0; i < 8; i++) {
        const x = -w / 2 + 0.2 + (i % 4) * (w / 4);
        const y = h * 0.55 + Math.floor(i / 4) * h * 0.22;
        b.box(0.05, 0.3, 0.03, i % 3 ? M.red() : M.darkSteel(), x, y, -d / 2 + 0.09, { rz: (i % 2) * 0.6 });
      }
    }
  },
  fountain(o, b) {
    const { w, d, h } = o;
    b.box(w * 0.8, h * 0.8, d * 0.8, M.steel(), 0, 0, 0);
    b.box(w, 0.12, d, mat(tint(o), { rough: 0.3, metal: 0.4 }), 0, h * 0.8, 0);
    b.cyl(0.03, 0.03, 0.15, M.steel(), 0, h * 0.92 + 0.07, 0);
    if (b.notLow()) b.cyl(0.13, 0.13, 0.35, M.water(), 0, h + 0.2, 0);
  },
  sink(o, b) {
    const { w, d, h } = o;
    b.legs(w, d, h * 0.85, M.steel());
    b.box(w, 0.15, d, M.steel(), 0, h * 0.85, 0);
    b.box(w * 0.8, 0.02, d * 0.6, M.water(), 0, h * 0.95, 0);
    for (const sx of [-1, 1]) b.cyl(0.02, 0.02, 0.3, M.steel(), sx * w * 0.25, h + 0.1, -d * 0.35);
    b.box(0.25, 0.3, 0.1, M.white(), 0, h + 0.2, -d / 2 + 0.05);
  },
  extinguisher(o, b) {
    b.box(0.35, 0.04, 0.2, M.darkSteel(), 0, 0.25, -0.1);
    b.cyl(0.09, 0.09, 0.55, M.red(), 0, 0.55, 0);
    b.sphere(0.09, M.red(), 0, 0.83, 0, 10);
    b.cyl(0.03, 0.03, 0.1, M.black(), 0, 0.93, 0);
    b.box(0.12, 0.02, 0.03, M.black(), 0.05, 0.98, 0);
    b.box(0.3, 0.3, 0.01, mat('#ffffff', { rough: 0.5 }), 0, 1.4, -0.12);
    b.box(0.2, 0.2, 0.012, M.red(), 0, 1.45, -0.115);
  },
  firstAid(o, b) {
    const { w, d, h } = o;
    b.box(0.06, h * 0.6, 0.06, M.steel(), 0, 0, -d / 2 + 0.05);
    b.box(w, h * 0.4, d * 0.6, M.white(), 0, h * 0.6, 0);
    b.box(w * 0.5, 0.08, 0.01, M.red(), 0, h * 0.78, d * 0.3 + 0.01);
    b.box(0.08, h * 0.2, 0.01, M.red(), 0, h * 0.7, d * 0.3 + 0.01);
  },
  shower(o, b) {
    const { w, h } = o;
    b.cyl(0.04, 0.04, h, M.yellow(), -w / 2 + 0.1, h / 2, 0);
    b.cyl(0.03, 0.03, w * 0.6, M.yellow(), -w / 2 + 0.1 + w * 0.3, h - 0.05, 0, { rz: Math.PI / 2 });
    b.cyl(0.18, 0.05, 0.1, M.yellow(), w * 0.1, h - 0.15, 0);
    b.cyl(0.15, 0.15, 0.05, M.green(), -w / 2 + 0.1, 1.1, 0.2);
    b.box(w, 0.02, w, mat('#ffeb3b', { rough: 0.6, opacity: 0.6 }), 0, 0, 0);
  },
  compressor(o, b) {
    const { w, d, h } = o;
    b.cyl(d * 0.35, d * 0.35, w * 0.9, mat(tint(o), { rough: 0.4, metal: 0.5 }), 0, d * 0.4, 0, { rz: Math.PI / 2 });
    b.box(w * 0.4, h * 0.35, d * 0.5, M.blue(), 0, d * 0.7, 0);
    if (b.notLow()) b.box(0.5, 0.7, 0.15, M.darkSteel(), w * 0.3, h * 0.5, -d / 2 + 0.08);
  },
  forklift(o, b) {
    const { w, d, h } = o;
    b.box(w * 0.6, 0.6, d * 0.9, mat(tint(o), { rough: 0.45, metal: 0.3 }), -w * 0.1, 0.25, 0);
    b.box(w * 0.18, 0.7, d * 0.9, M.darkSteel(), -w * 0.42, 0.25, 0);
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.cyl(0.25, 0.25, 0.2, M.rubber(), sx * w * 0.25 - w * 0.05, 0.25, sz * (d / 2 - 0.1), { rx: Math.PI / 2 });
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.box(0.05, h - 0.85, 0.05, M.black(), -w * 0.1 + sx * w * 0.2, 0.85, sz * d * 0.38);
    b.box(w * 0.45, 0.05, d * 0.8, M.black(), -w * 0.1, h, 0);
    b.box(0.25, 0.45, 0.35, M.black(), -w * 0.2, 0.85, 0);
    for (const sz of [-1, 1]) b.box(0.08, h * 0.9, 0.08, M.darkSteel(), w * 0.22, 0, sz * d * 0.25);
    for (const sz of [-1, 1]) b.box(w * 0.4, 0.05, 0.1, M.darkSteel(), w * 0.42, 0.08, sz * d * 0.25);
  },
  palletJack(o, b) {
    const { w, d } = o;
    for (const sz of [-1, 1]) b.box(w * 0.75, 0.08, 0.16, M.orange(), w * 0.1, 0.04, sz * d * 0.3);
    b.box(0.25, 0.25, d * 0.8, M.orange(), -w * 0.35, 0.05, 0);
    b.cyl(0.02, 0.02, 1.1, M.black(), -w * 0.42, 0.75, 0, { rz: 0.3 });
    b.box(0.05, 0.05, 0.3, M.black(), -w * 0.58, 1.25, 0);
  },
  bins(o, b) {
    const { w, d, h } = o;
    const cols = ['#2e7d32', '#1565c0', '#616161'];
    cols.forEach((c, i) => {
      const x = -w / 2 + (w / 3) * (i + 0.5);
      b.box(w / 3 - 0.06, h * 0.9, d * 0.9, mat(c, { rough: 0.6 }), x, 0, 0);
      b.box(w / 3 - 0.04, 0.06, d * 0.95, mat(c, { rough: 0.5 }), x, h * 0.9, 0);
    });
  },
  generic(o, b) {
    const { w, d, h } = o;
    b.box(w * 0.95, h * 0.85, d * 0.95, mat(tint(o), { rough: 0.5, metal: 0.3 }), 0, 0, 0);
    b.box(w * 0.5, h * 0.15, d * 0.5, M.darkSteel(), 0, h * 0.85, 0);
    if (b.notLow()) b.box(0.3, 0.2, 0.02, M.screen(), w * 0.25, h * 0.6, d * 0.48);
  }
};

Object.assign(BUILDERS, PLANT_BUILDERS);

/** Fusiona las mallas de un grupo por material (preserva transformaciones). */
function mergeByMaterial(group) {
  group.updateMatrixWorld(true);
  const inv = new THREE.Matrix4().copy(group.matrixWorld).invert();
  const buckets = new Map();
  group.traverse((m) => {
    if (!m.isMesh) return;
    const g = m.geometry.index ? m.geometry.clone() : m.geometry.clone();
    const mtx = new THREE.Matrix4().multiplyMatrices(inv, m.matrixWorld);
    g.applyMatrix4(mtx);
    for (const name of Object.keys(g.attributes)) if (!['position', 'normal', 'uv'].includes(name)) g.deleteAttribute(name);
    const key = m.material.uuid;
    if (!buckets.has(key)) buckets.set(key, { material: m.material, geos: [] });
    buckets.get(key).geos.push(g.index ? g : g);
  });
  const out = new THREE.Group();
  for (const { material, geos } of buckets.values()) {
    const indexed = geos.filter((g) => g.index);
    const nonIndexed = geos.filter((g) => !g.index);
    for (const list of [indexed, nonIndexed]) {
      if (!list.length) continue;
      const merged = list.length === 1 ? list[0] : mergeGeometries(list, false);
      if (!merged) continue;
      merged.computeBoundingSphere();
      const mesh = new THREE.Mesh(merged, material);
      mesh.castShadow = !material.transparent;
      mesh.receiveShadow = true;
      out.add(mesh);
    }
  }
  return out;
}

/** Construye el modelo 3D de un objeto de planta. Origen = centro de la base. */
export function buildModel(o, detail = 'medium') {
  const t = getType(o.type);
  const b = new Builder(detail);
  const fn = BUILDERS[t.model] || BUILDERS.generic;
  try {
    fn(o, b);
  } catch (e) {
    console.warn('Modelo con error, se usa genérico', o.type, e);
    b.group.clear();
    BUILDERS.generic(o, b);
  }
  const merged = mergeByMaterial(b.group);
  b.group.traverse((m) => m.isMesh && m.geometry.dispose());
  return merged;
}

export function disposeModel(group) {
  group.traverse((m) => {
    if (m.isMesh) m.geometry.dispose();
  });
}
