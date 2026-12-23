// Animación del proceso real sobre la planta 3D: la cereza flota, sube por la banda, vibra en el
// secador y cae en la canasta; las personas llenan, pesan, ponen el cintillo y llevan los pallets
// al cuarto frío. La lógica está en src/sim/line.js; aquí solo se dibuja.

import * as THREE from 'three';
import { CSS2DObject } from 'three/addons/renderers/CSS2DRenderer.js';
import { LineSim, slotAt, PALLET_FULL, PENDING_MAX } from '../sim/line.js';
import { CrateField, palletMesh, CRATE_COLORS } from './crates.js';
import { makeWorker, poseWorker } from './worker.js';
import { mat, M } from './materials.js';
import { getType } from '../core/catalog.js';

const rad = (d) => (-(d || 0) * Math.PI) / 180;
/** Punto local de un objeto (x, y, z) en coordenadas de la planta. */
const at = (o, x, y, z) => {
  const a = rad(o.rotY);
  return new THREE.Vector3(o.x + x * Math.cos(a) + z * Math.sin(a), (o.y || 0) + y, o.z - x * Math.sin(a) + z * Math.cos(a));
};
const far = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);

/** Ubica los puestos de trabajo a partir de los equipos; null si la planta no tiene esta línea. */
export function linePoints(layout) {
  const objs = layout.objects;
  if (!layout.site?.crateFlow) return null;
  const by = (t) => objs.filter((o) => o.type === t);
  const washer = by('lavadora_burbujas')[0];
  const dryer = by('secador_aire')[0];
  const scale = by('bascula_columna')[0];
  const pallets = by('pallet_canastas');
  const pending = pallets.find((o) => /por pesar/i.test(o.name));
  const finca = pallets.find((o) => /por finca/i.test(o.name) && !/siguiente/i.test(o.name));
  const cold = by('cuarto_frio')[0];
  if (!washer || !dryer || !scale || !pending || !finca || !cold) return null;
  const xz = (v, extra = {}) => ({ x: v.x, z: v.z, ...extra });
  const drop = at(dryer, dryer.w / 2 + 0.43, 0, 0);
  const fill = xz(drop, { ry: rad(dryer.rotY) + Math.PI / 2 });
  // hacia el pallet por pesar se empuja la canasta llena; del otro lado espera la vacía
  const side = Math.sign(at(dryer, 0, 0, 1).z - dryer.z) || 1;
  const toPend = Math.sign(pending.z - fill.z) * side || -1;
  const aside = xz(at(dryer, dryer.w / 2 + 0.43, 0, toPend * 0.62), { ry: fill.ry });
  const staged = xz(at(dryer, dryer.w / 2 + 0.43, 0, -toPend * 0.62), { ry: fill.ry });
  const llenado = xz(at(dryer, dryer.w / 2 + 0.98, 0, 0), {});
  const face = (p, q) => Math.atan2(q.x - p.x, q.z - p.z);
  llenado.face = face(llenado, fill);
  const sacksObj = by('pallet_sacos').sort((a, b) => far(a, washer) - far(b, washer))[0];
  const head = at(washer, -washer.w * 0.38, 0, washer.d / 2 + 0.32);
  const sacks = sacksObj ? { x: sacksObj.x, z: sacksObj.z } : xz(at(washer, -washer.w / 2 - 0.9, 0, 0));
  const empties = by('canastas').filter((o) => o.role === 'supermercado').sort((a, b) => far(a, fill) - far(b, fill))[0] || by('canastas').sort((a, b) => far(a, fill) - far(b, fill))[0] || { x: staged.x, z: staged.z + 0.9 };
  const stock = by('canastas').filter((o) => o !== empties).sort((a, b) => far(a, fill) - far(b, fill))[0] || empties;
  const beside = (o, q, gap = 0.32) => {
    // del lado del objeto que queda más cerca del punto q
    const dx = q.x - o.x;
    const dz = q.z - o.z;
    const w = (o.w || 0.6) / 2 + gap;
    const d = (o.d || 0.4) / 2 + gap;
    return Math.abs(dx) / w > Math.abs(dz) / d ? { x: o.x + Math.sign(dx) * w, z: o.z + Math.max(-d, Math.min(d, dz)) * 0.4 } : { x: o.x + Math.max(-w, Math.min(w, dx)) * 0.4, z: o.z + Math.sign(dz || 1) * d };
  };
  const jackObj = by('estibador')[0];
  const jack = jackObj ? { x: jackObj.x, z: jackObj.z, ry: rad(jackObj.rotY) - Math.PI / 2, obj: jackObj } : { x: finca.x + 1.6, z: finca.z - 2, ry: Math.PI };
  const handle = { x: jack.x + Math.sin(jack.ry) * 1.05, z: jack.z + Math.cos(jack.ry) * 1.05 };
  const p = cold.params || {};
  const door = at(cold, p.doorX ?? 0, 0, cold.d / 2 + 0.75);
  const inside = at(cold, p.doorX ?? 0, 0, cold.d / 2 - 1.5);
  const pesaje = { x: (pending.x - pending.w / 2 + finca.x + finca.w / 2) / 2 - 0.35, z: pending.z };
  const pts = {
    washer,
    dryer,
    fill,
    aside,
    staged,
    llenado,
    sacks,
    sacksAt: beside({ ...(sacksObj || {}), x: sacks.x, z: sacks.z, w: 1.2, d: 1 }, head),
    head: xz(head, {}),
    tank: xz(at(washer, -washer.w * 0.38, 0, 0)),
    empties: { x: empties.x, z: empties.z },
    emptiesAt: beside(empties, llenado),
    stock: { x: stock.x, z: Math.max(stock.z - (stock.d || 0.4) / 2 + 0.3, Math.min(stock.z + (stock.d || 0.4) / 2 - 0.3, empties.z)) },
    pending: { x: pending.x, z: pending.z, ry: rad(pending.rotY), obj: pending },
    pendingFill: beside(pending, { x: llenado.x + 0.25, z: aside.z + (aside.z - pending.z) * 2 }),
    pendingAt: beside(pending, { x: finca.x - 2, z: pending.z }),
    scale: { x: scale.x, z: scale.z + 0.06, ry: rad(scale.rotY) + Math.PI / 2 },
    scaleObj: scale,
    scaleAt: { x: scale.x - scale.w / 2 - 0.33, z: scale.z + 0.05 },
    finca: { x: finca.x, z: finca.z, ry: rad(finca.rotY), obj: finca },
    fincaAt: beside(finca, { x: finca.x - 0.2, z: scale.z }),
    fincaJack: { x: finca.x + 2.0, z: finca.z },
    fincaFork: { x: finca.x + 0.35, z: finca.z, ry: Math.PI / 2 },
    jack,
    jackAt: handle,
    coldDoor: xz(door),
    coldIn: xz(inside),
    flotacion: { x: head.x, z: head.z, act: 'work' },
    pesaje,
    ayudante: { x: finca.x + 1.75, z: finca.z - 1.3 },
    apoyo: { x: finca.x + 1.7, z: finca.z - 2.6 }
  };
  pts.stockAt = beside({ ...stock, ...pts.stock, d: 0.4, w: stock.w }, { x: scale.x, z: pts.stock.z });
  pts.emptiesAt2 = { ...pts.emptiesAt };
  pts.flotacion.face = face(pts.flotacion, pts.tank);
  pts.pesaje.face = face(pts.pesaje, pts.scale);
  pts.ayudante.face = face(pts.ayudante, pts.finca);
  pts.apoyo.face = face(pts.apoyo, pts.finca);
  // recorrido de la cereza: agua → banda elevadora → secador → descarga → canasta
  const L = washer.w;
  const h = washer.h;
  const H = dryer.h;
  const lat = (o) => at(o, 0, 0, 1).sub(at(o, 0, 0, 0));
  const zw = lat(washer);
  const zd = lat(dryer);
  const table = H * 0.5 + 0.11;
  pts.cherry = [
    { p: at(washer, -L * 0.48, h * 0.55 + 0.27, 0), lat: zw, w: washer.d * 0.34, v: 0.16, water: true },
    { p: at(washer, L * 0.13, h * 0.55 + 0.27, 0), lat: zw, w: washer.d * 0.32, v: 0.28 },
    { p: at(washer, L * 0.44, h * 0.78 + L * 0.092 + 0.03, 0), lat: zw, w: washer.d * 0.28, v: 0.9 },
    { p: at(dryer, -dryer.w * 0.42, table, 0), lat: zd, w: dryer.d * 0.3, v: 0.2, shake: true },
    { p: at(dryer, dryer.w / 2, table, 0), lat: zd, w: dryer.d * 0.34, v: 0.5 },
    { p: at(dryer, dryer.w / 2 + 0.4, H * 0.42, 0), lat: zd, w: dryer.d * 0.15, v: 1.5, fall: true },
    { p: at(dryer, dryer.w / 2 + 0.43, 0.24, 0), lat: zd, w: 0.12, v: 1 }
  ];
  return pts;
}

export class LineProcess {
  constructor(viewer, group, points, { staff, perHour, tie, path }) {
    this.viewer = viewer;
    this.p = points;
    this.tie = tie || points.finca.obj.params?.tie || '#fdd835';
    this.group = new THREE.Group();
    group.add(this.group);
    const low = viewer.q.detail === 'low';
    this.sim = new LineSim({ points, workers: staff, perHour, path });
    this.meshes = this.sim.workers.map((w) => {
      const m = makeWorker('proceso', { seed: w.id, detail: viewer.q.detail, shadows: viewer.q.shadows });
      this.group.add(m);
      return m;
    });
    // canastas: quietas por pallet + las que se mueven
    this.crates = new CrateField(PENDING_MAX + PALLET_FULL * 2 + 4 + staff * 3, { shadows: viewer.q.shadows });
    this.group.add(this.crates.group);
    this.pallets = [palletMesh(points.pending.obj.w, points.pending.obj.d), palletMesh(points.finca.obj.w, points.finca.obj.d), palletMesh()];
    this.pallets[0].position.set(points.pending.x, 0, points.pending.z);
    this.pallets[0].rotation.y = points.pending.ry;
    this.pallets[1].position.set(points.finca.x, 0, points.finca.z);
    this.pallets[1].rotation.y = points.finca.ry;
    this.group.add(...this.pallets);
    // sacos que se cargan
    this.sacks = this.sim.workers.map(() => {
      const s = new THREE.Mesh(new THREE.CapsuleGeometry(0.15, 0.38, 4, 10), M.sack());
      s.castShadow = viewer.q.shadows;
      s.visible = false;
      this.group.add(s);
      return s;
    });
    this._cherries(low ? 90 : viewer.q.detail === 'medium' ? 240 : 420);
    this._bubbles(low ? 0 : 26);
    // chorro del saco al vaciarse
    this.stream = new THREE.Mesh(new THREE.CylinderGeometry(0.035, 0.07, 1, 8), mat('#8e1414', { rough: 0.5 }));
    this.stream.visible = false;
    this.group.add(this.stream);
    const el = document.createElement('div');
    el.className = 'scale-tag';
    this.tag = new CSS2DObject(el);
    this.tag.position.set(points.scale.x, (points.scaleObj.h || 1.1) + 0.28, points.scale.z);
    this.tag.visible = false;
    this.group.add(this.tag);
    // lo que la animación dibuja en vivo se oculta del modelo fijo mientras corre
    this.hidden = new Set([points.pending.obj.id, points.finca.obj.id]);
    this.t = 0;
    this.update(0);
  }

  _cherries(n) {
    const P = this.p.cherry;
    const seg = [];
    let s = 0;
    for (let i = 0; i < P.length - 1; i++) {
      const len = P[i].p.distanceTo(P[i + 1].p);
      seg.push({ s0: s, s1: (s += len / P[i].v), a: P[i], b: P[i + 1] });
    }
    this.seg = seg;
    this.span = s; // segundos de punta a punta
    const g = new THREE.IcosahedronGeometry(0.024, 1);
    this.ch = new THREE.InstancedMesh(g, new THREE.MeshStandardMaterial({ roughness: 0.35 }), n);
    this.ch.frustumCulled = false;
    this.ch.castShadow = false;
    const c = new THREE.Color();
    let r = 7;
    const rnd = () => ((r = (r * 9301 + 49297) % 233280) / 233280);
    this.cs = Array.from({ length: n }, (_, i) => {
      this.ch.setColorAt(i, c.set(rnd() < 0.07 ? '#d08a2a' : ['#9b1c1c', '#b71c1c', '#7f1212', '#c62828'][Math.floor(rnd() * 4)]));
      return { u: ((i + rnd()) / n) * this.span, off: rnd() * 2 - 1, k: 0.8 + rnd() * 0.45, ph: rnd() * 6.28 };
    });
    this.group.add(this.ch);
  }

  _bubbles(n) {
    if (!n) return;
    this.bub = new THREE.InstancedMesh(new THREE.IcosahedronGeometry(0.02, 1), mat('#ffffff', { opacity: 0.55, rough: 0.1 }), n);
    this.bub.frustumCulled = false;
    this.bs = Array.from({ length: n }, () => ({ x: Math.random(), z: Math.random() * 2 - 1, t: Math.random() }));
    this.group.add(this.bub);
  }

  update(dt) {
    const sim = this.sim;
    if (dt) sim.update(dt);
    this.t += dt;
    const p = this.p;
    // el modelo se reconstruye al editar: se vuelve a ocultar lo que se dibuja en vivo
    for (const id of this.hidden) this._show(id, false);
    if (p.jack.obj) this._show(p.jack.obj.id, !sim.jack);
    sim.workers.forEach((w, i) => {
      const m = this.meshes[i];
      m.position.set(w.x, 0, w.z);
      m.rotation.y = w.ry;
      poseWorker(m, { speed: w.speed, walked: w.walked, carry: w.carry?.kind || null, act: w.act, k: w.k, y: w.y }, this.t, dt || 0.2);
    });
    this._drawCrates();
    this._drawJack();
    this._drawCherries(sim.running ? dt : 0);
    if (this.bub) this._drawBubbles(dt);
    const s = sim.scale;
    this.tag.visible = !!s && !this.hideTags;
    if (s) {
      const txt = `${s.kg.toFixed(1).replace('.', ',')} kg${s.tied ? ' ✓' : ''}`;
      if (this.tag.element.textContent !== txt) {
        this.tag.element.textContent = txt;
        this.tag.element.classList.toggle('ok', s.tied);
      }
    }
  }

  _show(id, on) {
    const e = this.viewer.objects.get(id);
    if (e && e.group.visible !== on) e.group.visible = on;
  }

  _drawCrates() {
    const { sim, p, crates: f } = this;
    let i = 0;
    const put = (pos, full, tie, color) => f.set(i++, { ...pos, y: pos.y || 0, full, tie: tie ? this.tie : null, color: color || CRATE_COLORS[i % 4] });
    put(p.fill, sim.fill, false, CRATE_COLORS[0]);
    if (sim.staged) put(p.staged, 0, false, CRATE_COLORS[1]);
    if (sim.aside) put(p.aside, 1, false, CRATE_COLORS[0]);
    for (let n = 0; n < PENDING_MAX; n++) if (n < sim.pending) put(slotAt(p.pending, n), 1, false, CRATE_COLORS[n % 4]);
    for (let n = 0; n < sim.finca; n++) put(slotAt(p.finca, n), 0.96, true, CRATE_COLORS[n % 4]);
    if (sim.scale) put({ ...p.scale, y: 0.13 }, sim.scale.full, sim.scale.tied, CRATE_COLORS[2]);
    if (sim.away && sim.jack) {
      const on = this._onJack();
      for (let n = 0; n < sim.away; n++) {
        const s = slotAt(on, n);
        put({ ...s, y: s.y + 0.06 }, 0.96, true, CRATE_COLORS[n % 4]);
      }
    }
    sim.workers.forEach((w, n) => {
      const c = sim.carried(w);
      const kind = w.carry?.kind;
      const sack = this.sacks[n];
      sack.visible = kind === 'sack' && !!c;
      if (kind === 'crate' && c) put(c, w.carry.full, w.carry.tied, CRATE_COLORS[n % 4]);
      else if (kind === 'stack' && c) for (let q = 0; q < 3; q++) put({ ...c, y: c.y - 0.12 + q * 0.13 }, 0, false, CRATE_COLORS[q]);
      else if (sack.visible) {
        const pour = w.act === 'pour' ? Math.sin(w.k * Math.PI) : 0;
        sack.position.set(c.x + Math.sin(w.ry) * pour * 0.2, c.y + 0.16 + pour * 0.22, c.z + Math.cos(w.ry) * pour * 0.2);
        sack.rotation.set(0, w.ry, Math.PI / 2 - pour * 0.0, 'YXZ');
        sack.rotateZ(0);
        sack.scale.set(1 - (w.act === 'pour' ? w.k * 0.45 : 0), 1, 0.8);
        this.stream.visible = pour > 0.35;
        if (this.stream.visible) {
          const top = sack.position.y - 0.05;
          const bottom = p.washer.h * 0.55 + 0.27;
          this.stream.scale.set(1, Math.max(0.05, top - bottom), 1);
          this.stream.position.set(sack.position.x + Math.sin(w.ry) * 0.16, (top + bottom) / 2, sack.position.z + Math.cos(w.ry) * 0.16);
        }
      }
    });
    if (!sim.workers.some((w) => w.act === 'pour')) this.stream.visible = false;
    const last = this._used || 0;
    this._used = i;
    for (; i < last; i++) f.hide(i);
    f.flush();
  }

  _onJack() {
    const j = this.sim.jack;
    return { x: j.x - Math.sin(j.ry) * 0.35, z: j.z - Math.cos(j.ry) * 0.35, ry: j.ry + Math.PI / 2 };
  }

  _drawJack() {
    const j = this.sim.jack;
    if (j && !this.jackMesh) {
      const e = this.p.jack.obj && this.viewer.objects.get(this.p.jack.obj.id);
      if (e) {
        this.jackMesh = new THREE.Group();
        const c = e.group.clone(true);
        c.position.set(0, 0, 0);
        c.rotation.set(0, Math.PI / 2, 0); // la manija del modelo (−x) queda hacia adelante
        c.scale.setScalar(1);
        c.visible = true;
        this.jackMesh.add(c);
        this.group.add(this.jackMesh);
      }
    }
    if (this.jackMesh) {
      this.jackMesh.visible = !!j;
      if (j) {
        this.jackMesh.position.set(j.x, 0, j.z);
        this.jackMesh.rotation.y = j.ry;
      }
    }
    const pm = this.pallets[2];
    pm.visible = !!(j && this.sim.away);
    if (pm.visible) {
      const o = this._onJack();
      pm.position.set(o.x, 0.06, o.z);
      pm.rotation.y = o.ry;
    }
  }

  _drawCherries(dt) {
    const m = this._m || (this._m = new THREE.Matrix4());
    const v = this._v || (this._v = new THREE.Vector3());
    const q = this._q || (this._q = new THREE.Quaternion());
    const sc = this._s || (this._s = new THREE.Vector3());
    const amount = this.sim.tank;
    this.cs.forEach((c, i) => {
      c.u = (c.u + dt) % this.span;
      let k = 0;
      while (k < this.seg.length - 1 && c.u > this.seg[k].s1) k++;
      const s = this.seg[k];
      const e = (c.u - s.s0) / (s.s1 - s.s0);
      const w = s.a.w + (s.b.w - s.a.w) * e;
      v.lerpVectors(s.a.p, s.b.p, s.a.fall ? e : e);
      if (s.a.fall) v.y = s.a.p.y + (s.b.p.y - s.a.p.y) * e * e;
      v.x += (s.a.lat.x + (s.b.lat.x - s.a.lat.x) * e) * c.off * w;
      v.z += (s.a.lat.z + (s.b.lat.z - s.a.lat.z) * e) * c.off * w;
      let show = 1;
      if (s.a.water) {
        v.y += Math.sin(this.t * 3 + c.ph) * 0.012;
        v.x += Math.sin(this.t * 0.9 + c.ph) * 0.03;
        // con menos cereza en el agua se ven menos frutos flotando
        show = (i % 10) / 10 < amount + 0.12 ? 1 : 0;
      } else if (s.a.shake && dt) v.y += Math.abs(Math.sin(this.t * 22 + c.ph)) * 0.014;
      m.compose(v, q, sc.setScalar(c.k * show));
      this.ch.setMatrixAt(i, m);
    });
    this.ch.instanceMatrix.needsUpdate = true;
  }

  _drawBubbles(dt) {
    const { washer } = this.p;
    const m = this._m;
    this.bs.forEach((b, i) => {
      b.t += dt * 1.1;
      if (b.t >= 1) Object.assign(b, { t: 0, x: Math.random(), z: Math.random() * 2 - 1 });
      const v = at(washer, washer.w * (-0.46 + b.x * 0.55), washer.h * 0.55 + 0.265, b.z * washer.d * 0.34);
      const k = Math.sin(b.t * Math.PI) * (0.7 + (i % 4) * 0.35);
      m.makeScale(k, k * 0.6, k).setPosition(v);
      this.bub.setMatrixAt(i, m);
    });
    this.bub.instanceMatrix.needsUpdate = true;
  }

  dispose() {
    for (const id of this.hidden) this._show(id, true);
    if (this.p.jack.obj) this._show(this.p.jack.obj.id, true);
    this.tag.element.remove();
    this.crates.dispose();
    this.ch.geometry.dispose();
    this.ch.material.dispose();
    this.ch.dispose();
    this.bub?.geometry.dispose();
    this.bub?.dispose();
    this.stream.geometry.dispose();
    for (const s of this.sacks) s.geometry.dispose();
    for (const pl of this.pallets) pl.traverse((m) => m.isMesh && m.geometry.dispose());
    this.group.removeFromParent();
  }
}

/** Obstáculos para caminar: equipos y también pallets y canastas (no se pisan ni se atraviesan). */
export function walkBlocker(objects, extra) {
  const boxes = objects
    .filter((o) => (o.y || 0) < 1.2 && o.h >= 0.3 && !getType(o.type).room)
    .map((o) => {
      const s = Math.abs(Math.sin(rad(o.rotY)));
      const c = Math.abs(Math.cos(rad(o.rotY)));
      const w = o.w * c + o.d * s;
      const d = o.w * s + o.d * c;
      return [o.x - w / 2, o.x + w / 2, o.z - d / 2, o.z + d / 2];
    });
  const r = 0.2;
  return (x, z) => extra(x, z) || boxes.some((b) => x > b[0] - r && x < b[1] + r && z > b[2] - r && z < b[3] + r);
}
