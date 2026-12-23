// Canastas cosecheras de 20 kg dibujadas por instancias (muchas a la vez con pocas llamadas a la
// tarjeta gráfica): cuerpo calado abierto arriba, cereza a su nivel y cintillo de la finca.
// Las usan el cuarto frío, el interior 3D y la simulación de la línea.

import * as THREE from 'three';
import { mat } from './materials.js';
import { CRATE, palletSlot } from '../sim/line.js';

export const CRATE_COLORS = ['#37474f', '#1f6b3a', '#37474f', '#b3261e'];

let shared = null;
function parts() {
  if (shared) return shared;
  const tex = (w, h, draw) => {
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    draw(c.getContext('2d'), w, h);
    const t = new THREE.CanvasTexture(c);
    t.colorSpace = THREE.SRGBColorSpace;
    t.anisotropy = 4;
    return t;
  };
  const wall = tex(128, 80, (g, w, h) => {
    g.fillStyle = '#ffffff';
    g.fillRect(0, 0, w, h);
    g.fillStyle = 'rgba(0,0,0,0.6)';
    for (let r = 0; r < 3; r++) for (let i = 0; i < 12; i++) g.fillRect(8 + i * 9.6, 24 + r * 18, 4.5, 13);
    g.fillRect(w / 2 - 18, 6, 36, 10);
    g.strokeStyle = 'rgba(0,0,0,0.25)';
    g.lineWidth = 3;
    g.strokeRect(1, 1, w - 2, h - 2);
  });
  // cuerpo sin tapa
  const body = new THREE.BoxGeometry(CRATE.w, CRATE.h, CRATE.d).toNonIndexed();
  const pos = body.attributes.position;
  const nor = body.attributes.normal;
  const uv = body.attributes.uv;
  const keep = [];
  for (let i = 0; i < pos.count; i += 3) if (nor.getY(i) < 0.5) keep.push(i, i + 1, i + 2);
  const pick = (a, n) => new THREE.Float32BufferAttribute(keep.flatMap((i) => Array.from({ length: n }, (_, k) => a.array[i * n + k])), n);
  const open = new THREE.BufferGeometry();
  open.setAttribute('position', pick(pos, 3));
  open.setAttribute('normal', pick(nor, 3));
  open.setAttribute('uv', pick(uv, 2));
  open.translate(0, CRATE.h / 2, 0);
  body.dispose();
  // cereza: superficie levemente abombada
  const fill = new THREE.PlaneGeometry(CRATE.w - 0.03, CRATE.d - 0.03, 6, 4);
  fill.rotateX(-Math.PI / 2);
  const fp = fill.attributes.position;
  for (let i = 0; i < fp.count; i++) fp.setY(i, 0.03 * (1 - (2 * fp.getX(i) / CRATE.w) ** 2) * (1 - (2 * fp.getZ(i) / CRATE.d) ** 2) + ((i * 7919) % 13) * 0.0006);
  fill.computeVertexNormals();
  const tie = new THREE.BoxGeometry(0.11, 0.05, CRATE.d + 0.014);
  tie.translate(0, CRATE.h - 0.055, 0);
  shared = {
    open,
    fill,
    tie,
    bodyMat: new THREE.MeshStandardMaterial({ map: wall, roughness: 0.7, side: THREE.DoubleSide }),
    fillMat: new THREE.MeshStandardMaterial({ map: cherryTexture(), roughness: 0.45 }),
    tieMat: new THREE.MeshStandardMaterial({ roughness: 0.45 })
  };
  return shared;
}

let cherryTex = null;
/** Textura de cerezas maduras (con algunas pintonas), sin archivos externos. */
export function cherryTexture() {
  if (cherryTex) return cherryTex;
  const c = document.createElement('canvas');
  c.width = c.height = 128;
  const g = c.getContext('2d');
  g.fillStyle = '#3d0a0a';
  g.fillRect(0, 0, 128, 128);
  let s = 11;
  const rnd = () => ((s = (s * 9301 + 49297) % 233280) / 233280);
  for (let i = 0; i < 260; i++) {
    const x = rnd() * 128;
    const y = rnd() * 128;
    const r = 5 + rnd() * 2.5;
    const col = rnd() < 0.08 ? '#c77d1e' : ['#8e1414', '#a31919', '#b71c1c', '#7a1010'][Math.floor(rnd() * 4)];
    for (const [ox, oy] of [[0, 0], [128, 0], [-128, 0], [0, 128], [0, -128]]) {
      g.fillStyle = col;
      g.beginPath();
      g.arc(x + ox, y + oy, r, 0, 7);
      g.fill();
      g.fillStyle = 'rgba(255,210,200,0.45)';
      g.beginPath();
      g.arc(x + ox - r * 0.3, y + oy - r * 0.35, r * 0.22, 0, 7);
      g.fill();
    }
  }
  cherryTex = new THREE.CanvasTexture(c);
  cherryTex.wrapS = cherryTex.wrapT = THREE.RepeatWrapping;
  cherryTex.colorSpace = THREE.SRGBColorSpace;
  cherryTex.anisotropy = 4;
  return cherryTex;
}

const M4 = new THREE.Matrix4();
const Q = new THREE.Quaternion();
const E = new THREE.Euler();
const P = new THREE.Vector3();
const S = new THREE.Vector3();
const C = new THREE.Color();
const HIDE = new THREE.Matrix4().makeScale(0, 0, 0);

/** Conjunto de hasta `max` canastas; cada una se coloca con set(i, …). */
export class CrateField {
  constructor(max, { shadows = true } = {}) {
    const p = parts();
    this.max = max;
    this.group = new THREE.Group();
    this.body = new THREE.InstancedMesh(p.open, p.bodyMat, max);
    this.fill = new THREE.InstancedMesh(p.fill, p.fillMat, max);
    this.tie = new THREE.InstancedMesh(p.tie, p.tieMat, max);
    for (const m of [this.body, this.fill, this.tie]) {
      m.frustumCulled = false;
      m.receiveShadow = true;
      for (let i = 0; i < max; i++) {
        m.setMatrixAt(i, HIDE);
        m.setColorAt(i, C.set('#ffffff'));
      }
      this.group.add(m);
    }
    this.body.castShadow = shadows;
  }

  /** full: 0 a 1 (nivel de cereza) · tie: color del cintillo o null */
  set(i, { x, y = 0, z, ry = 0, color = CRATE_COLORS[i % CRATE_COLORS.length], full = 1, tie = null, k = 1 }) {
    if (i >= this.max) return;
    Q.setFromEuler(E.set(0, ry, 0));
    this.body.setMatrixAt(i, M4.compose(P.set(x, y, z), Q, S.setScalar(k)));
    this.body.setColorAt(i, C.set(color));
    this.fill.setMatrixAt(i, full > 0.02 ? M4.compose(P.set(x, y + (0.02 + full * 0.235) * k, z), Q, S.setScalar(k)) : HIDE);
    if (tie) {
      this.tie.setMatrixAt(i, M4.compose(P.set(x, y, z), Q, S.setScalar(k)));
      this.tie.setColorAt(i, C.set(tie));
    } else this.tie.setMatrixAt(i, HIDE);
    this.touched = true;
  }

  hide(i) {
    for (const m of [this.body, this.fill, this.tie]) m.setMatrixAt(i, HIDE);
    this.touched = true;
  }

  /** Envía los cambios a la tarjeta gráfica (una vez por cuadro). */
  flush() {
    if (!this.touched) return;
    this.touched = false;
    for (const m of [this.body, this.fill, this.tie]) {
      m.instanceMatrix.needsUpdate = true;
      if (m.instanceColor) m.instanceColor.needsUpdate = true;
    }
  }

  dispose() {
    this.group.removeFromParent();
    for (const m of [this.body, this.fill, this.tie]) m.dispose();
  }
}

/** Estiba plástica negra de 1,2 × 0,85 m. */
export function palletMesh(w = 1.2, d = 0.85) {
  const g = new THREE.Group();
  const pm = mat('#1d1f21', { rough: 0.6 });
  const add = (ww, hh, dd, x, y, z) => {
    const m = new THREE.Mesh(new THREE.BoxGeometry(ww, hh, dd), pm);
    m.position.set(x, y, z);
    m.receiveShadow = true;
    m.userData.own = true;
    g.add(m);
  };
  add(w, 0.04, d, 0, 0.13, 0);
  for (const sx of [-1, 0, 1]) add(0.12, 0.11, d, sx * (w / 2 - 0.08), 0.055, 0);
  return g;
}

/** Una canasta suelta o un pallet con `count` canastas (admite medias), como objeto independiente. */
export function crateMesh({ color = null, full = true, scale = 1, pallet = false, count = 1, tie = null } = {}) {
  const g = new THREE.Group();
  if (!pallet) {
    const f = new CrateField(1);
    f.set(0, { x: 0, z: 0, color: color || CRATE_COLORS[0], full: full ? 1 : 0, tie });
    f.flush();
    f.group.scale.setScalar(scale);
    g.add(f.group);
    return g;
  }
  g.add(palletMesh());
  const n = Math.ceil(count - 1e-6);
  if (n > 0) {
    const f = new CrateField(n);
    for (let i = 0; i < n; i++) f.set(i, { ...palletSlot(i), full: Math.min(1, count - i), tie });
    f.flush();
    g.add(f.group);
  }
  return g;
}
