// Animación de personal (operarios en sus puestos y personal de transporte caminando por
// el pasillo con sacos/cajas) y del flujo de material (cajas que avanzan por la ruta).

import * as THREE from 'three';
import { mat, M } from './materials.js';
import { stageGroups } from '../sigma/metrics.js';
import { footprint } from '../sigma/geometry.js';

const ROLE_COLORS = { operario: '#1e88e5', transporte: '#fb8c00', apoyo: '#8e24aa' };

function makeWorker(role, detail) {
  const g = new THREE.Group();
  const seg = detail === 'low' ? 6 : 10;
  const skin = mat('#c68e62', { rough: 0.8 });
  const pants = mat('#263238', { rough: 0.9 });
  const shirt = mat(ROLE_COLORS[role] || '#1e88e5', { rough: 0.8 });
  const vest = mat('#c6ff00', { rough: 0.6, emissive: '#2a3a00' });
  const helmet = mat(role === 'transporte' ? '#ff9800' : '#ffffff', { rough: 0.4 });
  const mk = (geo, m, x, y, z) => {
    const mesh = new THREE.Mesh(geo, m);
    mesh.position.set(x, y, z);
    mesh.castShadow = true;
    return mesh;
  };
  const hips = new THREE.Group();
  hips.position.y = 0.9;
  g.add(hips);
  const torso = mk(new THREE.BoxGeometry(0.42, 0.55, 0.24), shirt, 0, 0.32, 0);
  hips.add(torso);
  hips.add(mk(new THREE.BoxGeometry(0.44, 0.35, 0.26), vest, 0, 0.38, 0));
  const head = mk(new THREE.SphereGeometry(0.12, seg, seg), skin, 0, 0.74, 0);
  hips.add(head);
  hips.add(mk(new THREE.SphereGeometry(0.135, seg, seg / 2, 0, Math.PI * 2, 0, Math.PI / 2), helmet, 0, 0.78, 0));
  const limb = (w, h, m) => {
    const pivot = new THREE.Group();
    const mesh = mk(new THREE.BoxGeometry(w, h, w), m, 0, -h / 2, 0);
    pivot.add(mesh);
    return pivot;
  };
  const armL = limb(0.1, 0.55, shirt);
  armL.position.set(-0.27, 0.56, 0);
  const armR = limb(0.1, 0.55, shirt);
  armR.position.set(0.27, 0.56, 0);
  const legL = limb(0.14, 0.88, pants);
  legL.position.set(-0.11, 0, 0);
  const legR = limb(0.14, 0.88, pants);
  legR.position.set(0.11, 0, 0);
  hips.add(armL, armR, legL, legR);
  const load = new THREE.Mesh(new THREE.BoxGeometry(0.45, 0.3, 0.35), role === 'transporte' ? M.sack() : M.cardboard());
  load.position.set(0, 0.25, 0.32);
  load.visible = false;
  hips.add(load);
  g.userData = { armL, armR, legL, legR, load, hips, phase: Math.random() * 10 };
  return g;
}

export class People {
  constructor(viewer) {
    this.viewer = viewer;
    this.group = new THREE.Group();
    viewer.root.add(this.group);
    this.workers = [];
    this.enabled = true;
    this.speedFactor = 1;
    this.flowItems = null;
    viewer.onUpdate((dt, t) => this.update(dt, t));
  }

  clear() {
    for (const w of this.workers) this.group.remove(w.mesh);
    this.workers = [];
    if (this.flowItems) {
      this.group.remove(this.flowItems);
      this.flowItems.geometry.dispose();
      this.flowItems = null;
    }
  }

  /**
   * slots: [{ role, stage }] (de assignWorkers) · layout: { objects, site, aisle }
   * throughput: kg/h (velocidad del flujo de material)
   */
  setup(slots, layout, throughput = 300, maxWorkers = 40) {
    this.clear();
    if (!this.enabled) return;
    const detail = this.viewer.q.detail;
    const groups = stageGroups(layout.objects);
    const byStage = Object.fromEntries(groups.map((g) => [g.stage.id, g]));
    const aisle = layout.aisle;
    const aisleZ = aisle ? (aisle.z0 + aisle.z1) / 2 : layout.site.depth / 2;
    const horizontal = !aisle || aisle.x1 - aisle.x0 >= aisle.z1 - aisle.z0;
    const stagePts = groups.map((g) => this._accessPoint(g, aisle));
    const countPer = {};
    slots.slice(0, maxWorkers).forEach((s, i) => {
      const mesh = makeWorker(s.role, detail);
      this.group.add(mesh);
      const w = { mesh, role: s.role, stage: s.stage, t: Math.random(), dir: 1 };
      if (s.role === 'operario' && byStage[s.stage]) {
        const g = byStage[s.stage];
        const k = (countPer[s.stage] = (countPer[s.stage] || 0) + 1) - 1;
        const machine = g.objs[k % g.objs.length];
        const p = this._besideMachine(machine, aisle, k);
        mesh.position.set(p.x, 0, p.z);
        mesh.lookAt(machine.x, 0, machine.z);
        w.home = p;
      } else if (stagePts.length >= 2) {
        // transporte: recorre la ruta entre etapas por el pasillo
        const route = [];
        for (const p of stagePts) {
          const onAisle = horizontal ? { x: p.x, z: aisleZ } : { x: aisle ? (aisle.x0 + aisle.x1) / 2 : p.x, z: p.z };
          route.push(p, onAisle);
        }
        w.route = route;
        w.seg = Math.floor(Math.random() * (route.length - 1));
        w.t = Math.random();
        w.speed = 0.9 + Math.random() * 0.3;
      } else {
        mesh.position.set(layout.site.width / 2 + i, 0, layout.site.depth / 2);
      }
      this.workers.push(w);
    });
    // flujo de material: cajas que avanzan sobre la ruta
    const curve = this.viewer.flowCurve;
    if (curve) {
      const n = Math.min(40, Math.max(8, Math.round(throughput / 25)));
      const inst = new THREE.InstancedMesh(new THREE.BoxGeometry(0.32, 0.22, 0.26), M.sack(), n);
      inst.castShadow = false;
      inst.userData = { offsets: Array.from({ length: n }, (_, i) => i / n), speed: Math.max(0.01, Math.min(0.06, throughput / 12000)) };
      this.flowItems = inst;
      this.group.add(inst);
    }
  }

  _accessPoint(g, aisle) {
    const r = { x0: Infinity, x1: -Infinity, z0: Infinity, z1: -Infinity };
    for (const o of g.objs) {
      const f = footprint(o);
      r.x0 = Math.min(r.x0, f.x0);
      r.x1 = Math.max(r.x1, f.x1);
      r.z0 = Math.min(r.z0, f.z0);
      r.z1 = Math.max(r.z1, f.z1);
    }
    const cx = (r.x0 + r.x1) / 2;
    if (!aisle) return { x: cx, z: r.z1 + 0.6 };
    const az = (aisle.z0 + aisle.z1) / 2;
    return { x: cx, z: az < (r.z0 + r.z1) / 2 ? r.z0 - 0.5 : r.z1 + 0.5 };
  }

  _besideMachine(o, aisle, k) {
    const f = footprint(o);
    const az = aisle ? (aisle.z0 + aisle.z1) / 2 : o.z + 5;
    const side = az > o.z ? 1 : -1;
    const z = side > 0 ? f.z1 + 0.45 : f.z0 - 0.45;
    const x = o.x + ((k % 3) - 1) * 0.7;
    return { x, z };
  }

  update(dt, t) {
    if (!this.workers.length && !this.flowItems) return;
    const sp = this.speedFactor;
    for (const w of this.workers) {
      const u = w.mesh.userData;
      if (w.route) {
        const a = w.route[w.seg];
        const b = w.route[w.seg + 1];
        const len = Math.max(0.1, Math.hypot(b.x - a.x, b.z - a.z));
        w.t += (dt * w.speed * sp) / len;
        if (w.t >= 1) {
          w.t = 0;
          w.seg += 1;
          if (w.seg >= w.route.length - 1) {
            w.route = [...w.route].reverse();
            w.seg = 0;
            w.loaded = !w.loaded;
          }
        }
        const x = a.x + (b.x - a.x) * w.t;
        const z = a.z + (b.z - a.z) * w.t;
        w.mesh.position.set(x, 0, z);
        w.mesh.rotation.y = Math.atan2(b.x - a.x, b.z - a.z);
        const s = Math.sin((t + u.phase) * 7 * sp);
        u.legL.rotation.x = s * 0.6;
        u.legR.rotation.x = -s * 0.6;
        u.load.visible = !!w.loaded || w.seg % 4 < 2;
        u.armL.rotation.x = u.load.visible ? -1.1 : -s * 0.5;
        u.armR.rotation.x = u.load.visible ? -1.1 : s * 0.5;
        u.hips.position.y = 0.9 + Math.abs(s) * 0.03;
      } else {
        // operario trabajando en su puesto
        const s = Math.sin((t + u.phase) * 3 * sp);
        u.armL.rotation.x = -0.7 + s * 0.35;
        u.armR.rotation.x = -0.7 - s * 0.35;
        u.legL.rotation.x = 0;
        u.legR.rotation.x = 0;
        u.hips.rotation.y = Math.sin((t + u.phase) * 0.6) * 0.25;
      }
    }
    const fi = this.flowItems;
    const curve = this.viewer.flowCurve;
    // los paquetes que recorren el flujo solo se ven con el flujo visible (no al caminar: atravesarían muros)
    if (fi) fi.visible = !this.viewer.walkMode && this.viewer.flowGroup.visible;
    if (fi && curve && fi.visible) {
      const m = new THREE.Matrix4();
      const q = new THREE.Quaternion();
      const up = new THREE.Vector3(0, 1, 0);
      fi.userData.offsets.forEach((off, i) => {
        const tt = (off + t * fi.userData.speed * sp) % 1;
        const p = curve.getPointAt(tt);
        const tan = curve.getTangentAt(tt);
        q.setFromAxisAngle(up, Math.atan2(tan.x, tan.z));
        m.compose(new THREE.Vector3(p.x, 0.62, p.z), q, new THREE.Vector3(1, 1, 1));
        fi.setMatrixAt(i, m);
      });
      fi.instanceMatrix.needsUpdate = true;
    }
  }
}
