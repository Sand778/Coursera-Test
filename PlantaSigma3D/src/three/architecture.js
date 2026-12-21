// Arquitectura de una planta real: muros con vanos (puertas, ventanas, portón enrollable,
// puerta de vidrio), salas con nombre, piso cerámico, canal de drenaje, parches de piso,
// zonas exteriores, cielo raso (visible al caminar) y decoración de muros (azulejo).

import * as THREE from 'three';
import { CSS2DObject } from 'three/addons/renderers/CSS2DRenderer.js';
import { mat } from './materials.js';

const texCache = {};
function tex(key, size, draw, repeatX = 1, repeatY = 1) {
  let t = texCache[key];
  if (!t) {
    const c = document.createElement('canvas');
    c.width = c.height = size;
    draw(c.getContext('2d'), size);
    t = new THREE.CanvasTexture(c);
    t.wrapS = t.wrapT = THREE.RepeatWrapping;
    t.colorSpace = THREE.SRGBColorSpace;
    t.anisotropy = 8;
    texCache[key] = t;
  }
  const r = t.clone();
  r.needsUpdate = true;
  r.repeat.set(repeatX, repeatY);
  return r;
}

/** Cerámica crema de 40 × 40 cm con boquilla (una textura = 1,6 m). */
export function tileFloorTexture(W, D) {
  return tex(
    'tilefloor',
    512,
    (g, s) => {
      g.fillStyle = '#7d7466';
      g.fillRect(0, 0, s, s);
      let seed = 99;
      const rnd = () => ((seed = (seed * 16807) % 2147483647) / 2147483647);
      const n = 4;
      const cs = s / n;
      for (let i = 0; i < n; i++)
        for (let j = 0; j < n; j++) {
          const v = 228 + Math.floor((rnd() - 0.5) * 14);
          g.fillStyle = `rgb(${v},${v - 8},${v - 26})`;
          g.fillRect(i * cs + 2, j * cs + 2, cs - 4, cs - 4);
          for (let k = 0; k < 30; k++) {
            g.fillStyle = `rgba(150,130,100,${rnd() * 0.12})`;
            g.fillRect(i * cs + rnd() * cs, j * cs + rnd() * cs, 2 + rnd() * 6, 2 + rnd() * 6);
          }
        }
    },
    W / 1.6,
    D / 1.6
  );
}

function grateTexture(len) {
  return tex(
    'grate',
    128,
    (g, s) => {
      g.fillStyle = '#151515';
      g.fillRect(0, 0, s, s);
      g.fillStyle = '#3a3a3a';
      for (let i = 0; i < 8; i++) g.fillRect(4, i * 16 + 3, s - 8, 9);
    },
    1,
    len / 0.25
  );
}

function rollerTexture(w, h) {
  return tex(
    'roller',
    128,
    (g, s) => {
      for (let i = 0; i < 16; i++) {
        g.fillStyle = i % 2 ? '#8f989e' : '#b4bcc1';
        g.fillRect(0, i * 8, s, 8);
      }
    },
    w,
    h / 1.2
  );
}

function ceilingTexture(w, d) {
  return tex(
    'ceiling',
    256,
    (g, s) => {
      g.fillStyle = '#c7cdd1';
      g.fillRect(0, 0, s, s);
      g.fillStyle = '#f4f6f7';
      const n = 4;
      const cs = s / n;
      for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) g.fillRect(i * cs + 2, j * cs + 2, cs - 4, cs - 4);
    },
    w / 2.4,
    d / 2.4
  );
}

/**
 * Construye la arquitectura. Devuelve { group, wallMaterials, colliders, ceilings }.
 * site.walls: [{ a:[x,z], b:[x,z], t, h, kind, openings:[{ at, w, h, sill, kind, bars }] }]
 */
export function buildArchitecture(site, { labels = true } = {}) {
  const group = new THREE.Group();
  const H = site.height || 3.1;
  const wallMaterials = [];
  const colliders = [];
  const ceilings = new THREE.Group();
  ceilings.visible = false;
  group.add(ceilings);

  const wallMat = (color) => {
    const m = new THREE.MeshStandardMaterial({ color, roughness: 0.88, metalness: 0.02, side: THREE.DoubleSide });
    wallMaterials.push(m);
    return m;
  };
  const mExt = wallMat('#eef1f3');
  const mInt = wallMat('#f4f6f7');
  const mBase = wallMat('#e3d6bd');
  const mFrame = wallMat('#5d4a36');
  const mAlu = wallMat('#b0b8bd');
  const glass = new THREE.MeshStandardMaterial({ color: '#bfe3f5', roughness: 0.05, metalness: 0.1, transparent: true, opacity: 0.32, side: THREE.DoubleSide, depthWrite: false });
  wallMaterials.push(glass);
  const mWood = wallMat('#4a3122');
  const mCurtain = wallMat('#7a6e5c');
  const mBlack = wallMat('#1f2326');
  const pvcMat = new THREE.MeshStandardMaterial({ color: '#cfe8f3', roughness: 0.15, metalness: 0.05, transparent: true, opacity: 0.38, side: THREE.DoubleSide, depthWrite: false });
  wallMaterials.push(pvcMat);
  const rollerMats = [];

  const piece = (len, h, t, m, cx, cy, cz, ang) => {
    const mesh = new THREE.Mesh(new THREE.BoxGeometry(Math.max(0.01, len), Math.max(0.01, h), t), m);
    mesh.position.set(cx, cy, cz);
    mesh.rotation.y = ang;
    mesh.castShadow = true;
    mesh.receiveShadow = true;
    group.add(mesh);
    return mesh;
  };

  for (const wl of site.walls || []) {
    const [ax, az] = wl.a;
    const [bx, bz] = wl.b;
    const dx = bx - ax;
    const dz = bz - az;
    const L = Math.hypot(dx, dz);
    if (L < 0.01) continue;
    const ux = dx / L;
    const uz = dz / L;
    const ang = -Math.atan2(dz, dx);
    const t = wl.t || (wl.kind === 'exterior' ? 0.2 : 0.15);
    const h = wl.h || H;
    const m = wl.kind === 'exterior' ? mExt : mInt;
    const at = (s) => [ax + ux * s, az + uz * s];
    const ops = [...(wl.openings || [])].sort((p, q) => p.at - q.at);
    let cur = 0;
    const solid = (s0, s1) => {
      if (s1 - s0 < 0.01) return;
      const [cx, cz] = at((s0 + s1) / 2);
      piece(s1 - s0, h, t, m, cx, h / 2, cz, ang);
      piece(s1 - s0, 0.12, t + 0.02, mBase, cx, 0.06, cz, ang);
    };
    for (const op of ops) {
      solid(cur, op.at);
      const s0 = op.at;
      const s1 = op.at + op.w;
      const [cx, cz] = at((s0 + s1) / 2);
      const sill = op.sill || 0;
      const oh = Math.min(op.h || 2.1, h - sill);
      if (sill > 0) piece(op.w, sill, t, m, cx, sill / 2, cz, ang);
      if (sill + oh < h - 0.01) piece(op.w, h - sill - oh, t, m, cx, sill + oh + (h - sill - oh) / 2, cz, ang);
      // relleno del vano
      const kind = op.kind || 'opening';
      if (kind === 'window' || kind === 'transom') {
        piece(op.w, oh, 0.02, glass, cx, sill + oh / 2, cz, ang);
        for (const sgn of [-1, 1]) {
          const [fx, fz] = at((s0 + s1) / 2 + (sgn * op.w) / 2);
          piece(0.05, oh, t + 0.02, mAlu, fx, sill + oh / 2, fz, ang);
        }
        piece(op.w, 0.05, t + 0.02, mAlu, cx, sill, cz, ang);
        piece(op.w, 0.05, t + 0.02, mAlu, cx, sill + oh, cz, ang);
        const nb = op.bars ? Math.max(2, Math.round(op.w / 0.25)) : kind === 'window' ? 2 : 1;
        for (let i = 1; i < nb; i++) {
          const [fx, fz] = at(s0 + (i * op.w) / nb);
          piece(0.025, oh, 0.03, mAlu, fx, sill + oh / 2, fz, ang);
        }
        if (op.bars) for (let j = 1; j < 4; j++) piece(op.w, 0.025, 0.03, mAlu, cx, sill + (j * oh) / 4, cz, ang);
      } else if (kind === 'door') {
        piece(op.w - 0.06, oh - 0.03, 0.04, mWood, cx, (oh - 0.03) / 2, cz, ang);
        for (const sgn of [-1, 1]) {
          const [fx, fz] = at((s0 + s1) / 2 + (sgn * op.w) / 2);
          piece(0.06, oh, t + 0.04, mFrame, fx, oh / 2, fz, ang);
        }
        piece(op.w + 0.12, 0.06, t + 0.04, mFrame, cx, oh, cz, ang);
      } else if (kind === 'glassdoor') {
        piece(op.w - 0.1, oh - 0.1, 0.02, glass, cx, oh / 2, cz, ang);
        for (const sgn of [-1, 1]) {
          const [fx, fz] = at((s0 + s1) / 2 + (sgn * op.w) / 2);
          piece(0.07, oh, t + 0.04, mFrame, fx, oh / 2, fz, ang);
        }
        piece(op.w, 0.07, t + 0.04, mFrame, cx, oh, cz, ang);
        piece(op.w, 0.05, 0.05, mFrame, cx, oh * 0.45, cz, ang);
        if (op.curtain) {
          const nx = -uz;
          const nz = ux;
          const off = (t / 2 + 0.08) * (op.curtainSide || 1);
          piece(op.w * 0.55, oh, 0.05, mCurtain, cx + nx * off + ux * op.w * 0.22, oh / 2, cz + nz * off + uz * op.w * 0.22, ang);
        }
      } else if (kind === 'pvc') {
        // cortina de tiras de PVC transparentes colgadas de un riel
        const n = Math.max(3, Math.round(op.w / 0.2));
        for (let i = 0; i < n; i++) {
          const [fx, fz] = at(s0 + ((i + 0.5) * op.w) / n);
          piece(op.w / n - 0.012, oh - 0.05, 0.004, pvcMat, fx, (oh - 0.05) / 2 + 0.03, fz, ang);
        }
        piece(op.w, 0.06, t + 0.04, mBlack, cx, oh - 0.03, cz, ang);
      } else if (kind === 'frame') {
        // vano abierto con marco negro (paso de personas y del gato)
        for (const sgn of [-1, 1]) {
          const [fx, fz] = at((s0 + s1) / 2 + (sgn * op.w) / 2);
          piece(0.07, oh, t + 0.04, mBlack, fx, oh / 2, fz, ang);
        }
        piece(op.w + 0.14, 0.07, t + 0.04, mBlack, cx, oh, cz, ang);
      } else if (kind === 'roller') {
        const rm = new THREE.MeshStandardMaterial({ map: rollerTexture(op.w, oh), roughness: 0.5, metalness: 0.5, side: THREE.DoubleSide });
        rollerMats.push(rm);
        wallMaterials.push(rm);
        piece(op.w, oh, 0.05, rm, cx, oh / 2, cz, ang);
        piece(op.w + 0.1, 0.3, t + 0.15, mAlu, cx, oh + 0.15, cz, ang);
      }
      cur = s1;
    }
    solid(cur, L);
    colliders.push({ ax, az, bx, bz, t, openings: ops.filter((o) => ['door', 'glassdoor', 'opening', 'pvc', 'frame'].includes(o.kind || 'opening') && !(o.sill > 0)).map((o) => [o.at, o.at + o.w]) });
  }

  // zonas exteriores (fuera del edificio)
  for (const v of site.voids || []) {
    const pl = new THREE.Mesh(new THREE.PlaneGeometry(v.x1 - v.x0, v.z1 - v.z0), mat('#4b5a45', { rough: 1 }));
    pl.rotation.x = -Math.PI / 2;
    pl.position.set((v.x0 + v.x1) / 2, 0.004, (v.z0 + v.z1) / 2);
    pl.receiveShadow = true;
    group.add(pl);
  }
  // parches de cemento / epóxico en el piso
  for (const p of site.patches || []) {
    const pl = new THREE.Mesh(new THREE.PlaneGeometry(p.x1 - p.x0, p.z1 - p.z0), mat(p.color || '#8c8f8f', { rough: 0.95 }));
    pl.rotation.x = -Math.PI / 2;
    pl.position.set((p.x0 + p.x1) / 2, p.y ?? 0.005, (p.z0 + p.z1) / 2);
    pl.receiveShadow = true;
    group.add(pl);
  }
  // canales de drenaje con rejilla y borde epóxico
  for (const dr of site.drains || []) {
    const alongZ = dr.z1 - dr.z0 >= dr.x1 - dr.x0;
    const len = alongZ ? dr.z1 - dr.z0 : dr.x1 - dr.x0;
    const wid = alongZ ? dr.x1 - dr.x0 : dr.z1 - dr.z0;
    const border = new THREE.Mesh(new THREE.PlaneGeometry(alongZ ? wid + 0.5 : len, alongZ ? len : wid + 0.5), mat('#b8952e', { rough: 0.4, metal: 0.1 }));
    border.rotation.x = -Math.PI / 2;
    border.position.set((dr.x0 + dr.x1) / 2, 0.006, (dr.z0 + dr.z1) / 2);
    group.add(border);
    const grate = new THREE.Mesh(new THREE.PlaneGeometry(alongZ ? wid : len, alongZ ? len : wid), new THREE.MeshStandardMaterial({ map: grateTexture(len), roughness: 0.6, metalness: 0.4 }));
    grate.rotation.x = -Math.PI / 2;
    if (!alongZ) grate.rotation.z = Math.PI / 2;
    grate.position.set((dr.x0 + dr.x1) / 2, 0.008, (dr.z0 + dr.z1) / 2);
    group.add(grate);
  }
  // decoración de muros (azulejo, letreros)
  for (const dc of site.decor || []) {
    if (dc.kind === 'tiles') {
      const len = Math.hypot(dc.b[0] - dc.a[0], dc.b[1] - dc.a[1]);
      const m = new THREE.Mesh(new THREE.BoxGeometry(len, dc.y1 - dc.y0, 0.02), mat(dc.color || '#1e63b5', { rough: 0.25, metal: 0.1 }));
      m.position.set((dc.a[0] + dc.b[0]) / 2, (dc.y0 + dc.y1) / 2, (dc.a[1] + dc.b[1]) / 2);
      m.rotation.y = -Math.atan2(dc.b[1] - dc.a[1], dc.b[0] - dc.a[0]);
      group.add(m);
    } else if (dc.kind === 'pvc') {
      // cortina de tiras de PVC sin muro (encierra una zona); se puede atravesar
      const len = Math.hypot(dc.b[0] - dc.a[0], dc.b[1] - dc.a[1]);
      const ang = -Math.atan2(dc.b[1] - dc.a[1], dc.b[0] - dc.a[0]);
      const hh = dc.h || 2.6;
      const n = Math.max(3, Math.round(len / 0.2));
      for (let i = 0; i < n; i++) {
        const f = (i + 0.5) / n;
        piece(len / n - 0.012, hh, 0.004, pvcMat, dc.a[0] + (dc.b[0] - dc.a[0]) * f, hh / 2 + 0.05, dc.a[1] + (dc.b[1] - dc.a[1]) * f, ang);
      }
      piece(len, 0.05, 0.05, mBlack, (dc.a[0] + dc.b[0]) / 2, hh + 0.08, (dc.a[1] + dc.b[1]) / 2, ang);
    } else if (dc.kind === 'sign') {
      const el = document.createElement('div');
      el.className = 'sign-label';
      el.textContent = dc.text;
      const lab = new CSS2DObject(el);
      lab.position.set(dc.x, dc.y || 2.2, dc.z);
      group.add(lab);
    }
  }
  // salas: nombre y cielo raso
  for (const r of site.rooms || []) {
    if (labels && r.label !== false) {
      const el = document.createElement('div');
      el.className = 'room-label';
      el.textContent = r.name;
      const lab = new CSS2DObject(el);
      lab.position.set(r.lx ?? (r.x0 + r.x1) / 2, 0.06, r.lz ?? (r.z0 + r.z1) / 2);
      group.add(lab);
    }
    if (r.ceiling) {
      const w = r.x1 - r.x0;
      const d = r.z1 - r.z0;
      const c = new THREE.Mesh(new THREE.PlaneGeometry(w, d), (() => { const t = ceilingTexture(w, d); return new THREE.MeshStandardMaterial({ map: t, emissive: '#ffffff', emissiveMap: t, emissiveIntensity: 0.55, roughness: 0.6, side: THREE.DoubleSide }); })());
      c.rotation.x = Math.PI / 2;
      c.position.set((r.x0 + r.x1) / 2, r.ceiling, (r.z0 + r.z1) / 2);
      ceilings.add(c);
      const nl = Math.max(1, Math.round((w * d) / 14));
      for (let i = 0; i < nl; i++) {
        const lx = r.x0 + ((i % Math.ceil(Math.sqrt(nl))) + 0.5) * (w / Math.ceil(Math.sqrt(nl)));
        const lz = r.z0 + (Math.floor(i / Math.ceil(Math.sqrt(nl))) + 0.5) * (d / Math.ceil(nl / Math.ceil(Math.sqrt(nl))));
        const disc = new THREE.Mesh(new THREE.CircleGeometry(0.16, 20), mat('#ffffff', { rough: 0.2, emissive: '#fffde7' }));
        disc.rotation.x = Math.PI / 2;
        disc.position.set(lx, r.ceiling - 0.01, lz);
        ceilings.add(disc);
      }
    }
  }
  return { group, wallMaterials, colliders, ceilings };
}

/** ¿El punto (x, z) choca con algún muro? (r = radio de la persona) */
export function hitsWall(colliders, x, z, r = 0.3) {
  for (const c of colliders) {
    const dx = c.bx - c.ax;
    const dz = c.bz - c.az;
    const L2 = dx * dx + dz * dz;
    let s = ((x - c.ax) * dx + (z - c.az) * dz) / L2;
    s = Math.max(0, Math.min(1, s));
    const px = c.ax + dx * s;
    const pz = c.az + dz * s;
    if (Math.hypot(x - px, z - pz) > r + c.t / 2) continue;
    const along = s * Math.sqrt(L2);
    if (c.openings.some(([s0, s1]) => along > s0 + 0.1 && along < s1 - 0.1)) continue;
    return true;
  }
  return false;
}
