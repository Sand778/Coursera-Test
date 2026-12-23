// Personas y movimiento de material. En la planta de cereza corre la simulación del proceso real
// (process.js); en cualquier otra planta los operarios trabajan en sus puestos y el personal de
// transporte recorre la ruta entre etapas rodeando equipos y muros.

import * as THREE from 'three';
import { M } from './materials.js';
import { stageGroups } from '../sigma/metrics.js';
import { footprint } from '../sigma/geometry.js';
import { FloorGrid } from '../core/pathfind.js';
import { makeWorker, poseWorker } from './worker.js';
import { LineProcess, linePoints, walkBlocker } from './process.js';
import { CrateField, palletMesh, CRATE_COLORS } from './crates.js';
import { slotAt } from '../sim/line.js';

export class People {
  constructor(viewer, nav = null) {
    this.viewer = viewer;
    this.nav = nav;
    this.group = new THREE.Group();
    viewer.root.add(this.group);
    this.cold = new THREE.Group();
    viewer.root.add(this.cold);
    this.workers = [];
    this.enabled = true;
    this.speedFactor = 1;
    this.flowItems = null;
    this.process = null;
    viewer.onUpdate((dt, t) => this.update(dt, t));
  }

  clear() {
    for (const w of this.workers) this.group.remove(w.mesh);
    this.workers = [];
    this.process?.dispose();
    this.process = null;
    this._sig = null;
    this._clearFlow();
  }

  _clearFlow() {
    if (!this.flowItems) return;
    this.group.remove(this.flowItems);
    if (this.flowItems.userData.field) this.flowItems.userData.field.dispose();
    else {
      this.flowItems.geometry.dispose();
      this.flowItems.dispose();
    }
    this.flowItems = null;
  }

  /** Buscador de caminos por el piso libre, con memoria de los recorridos ya calculados. */
  _paths(layout) {
    const { site, objects } = layout;
    const cell = Math.max(0.2, Math.sqrt((site.width * site.depth) / 9000));
    const grid = new FloorGrid(site.width, site.depth, walkBlocker(objects, (x, z) => !!this.nav?.wallBlocked(x, z, 0.18)), cell);
    const memo = new Map();
    return (a, b) => {
      const key = [a.x, a.z, b.x, b.z].map((v) => Math.round(v * 4)).join();
      if (!memo.has(key)) {
        if (memo.size > 200) memo.clear();
        memo.set(key, grid.find(a, b));
      }
      const r = memo.get(key);
      return r ? [{ x: a.x, z: a.z }, ...r.slice(1).map((q) => ({ x: q.x, z: q.z }))] : null;
    };
  }

  /**
   * slots: [{ role, stage }] (de assignWorkers) · layout: { objects, site, aisle }
   * throughput: kg/h · tie: color del cintillo de la finca que se procesa
   */
  setup(slots, layout, throughput = 300, maxWorkers = 40, { tie = null } = {}) {
    if (!this.enabled) return this.clear();
    const points = linePoints(layout);
    if (points) {
      const perHour = Math.max(1, throughput / 20);
      const place = (o) => [o.x, o.z, o.rotY, o.w, o.d, o.h].map((v) => Math.round((v || 0) * 50)).join();
      // la simulación sigue donde iba mientras no cambien los puestos ni la cuadrilla
      const sig = `${this.viewer.q.detail}|${slots.length}|${Math.round(perHour)}|${tie}|${layout.objects.filter((o) => (o.y || 0) < 1.2).map(place).join(';')}`;
      if (this.process && sig === this._sig) return;
      this.clear();
      this._sig = sig;
      const path = this._paths(layout);
      this.process = new LineProcess(this.viewer, this.group, points, { staff: slots.length, perHour, tie, path: (a, b) => path(a, b) });
      this._flow(throughput, true);
      return;
    }
    this.clear();
    const detail = this.viewer.q.detail;
    const groups = stageGroups(layout.objects);
    const byStage = Object.fromEntries(groups.map((g) => [g.stage.id, g]));
    const aisle = layout.aisle;
    const aisleZ = aisle ? (aisle.z0 + aisle.z1) / 2 : layout.site.depth / 2;
    const horizontal = !aisle || aisle.x1 - aisle.x0 >= aisle.z1 - aisle.z0;
    const stagePts = groups.map((g) => this._accessPoint(g, aisle));
    let route = null;
    const makeRoute = () => {
      if (route) return route;
      const path = this._paths(layout);
      route = [stagePts[0]];
      for (let i = 1; i < stagePts.length; i++) {
        const a = stagePts[i - 1];
        const b = stagePts[i];
        const on = (p) => (horizontal ? { x: p.x, z: aisleZ } : { x: aisle ? (aisle.x0 + aisle.x1) / 2 : p.x, z: p.z });
        route.push(...(path(a, b) || [a, on(a), on(b), b]).slice(1));
      }
      return route;
    };
    const countPer = {};
    slots.slice(0, maxWorkers).forEach((s, i) => {
      const mesh = makeWorker(s.role, { seed: i, detail, shadows: this.viewer.q.shadows });
      this.group.add(mesh);
      const w = { mesh, role: s.role, stage: s.stage, walked: i * 0.37, speed: 0 };
      if (s.role === 'operario' && byStage[s.stage]) {
        const g = byStage[s.stage];
        const k = (countPer[s.stage] = (countPer[s.stage] || 0) + 1) - 1;
        const machine = g.objs[k % g.objs.length];
        const p = this._besideMachine(machine, aisle, k);
        mesh.position.set(p.x, 0, p.z);
        mesh.lookAt(machine.x, 0, machine.z);
      } else if (stagePts.length >= 2) {
        w.route = makeRoute();
        w.i = 1 + Math.floor((i * 7.3) % (w.route.length - 1));
        w.dir = 1;
        w.top = 0.95 + ((i * 37) % 10) * 0.03;
        w.loaded = true;
        const from = w.route[w.i - 1];
        mesh.position.set(from.x, 0, from.z);
        w.load = new THREE.Mesh(new THREE.CapsuleGeometry(0.15, 0.36, 4, 10), M.sack());
        w.load.rotation.z = Math.PI / 2;
        w.load.position.set(0, 1.02, 0.4);
        w.load.castShadow = this.viewer.q.shadows;
        mesh.add(w.load);
      } else mesh.position.set(layout.site.width / 2 + i * 0.7, 0, layout.site.depth / 2);
      this.workers.push(w);
    });
    this._flow(throughput);
  }

  /** Cajas que avanzan sobre la flecha del flujo (solo en la vista general). */
  _flow(throughput, crates = false) {
    this._clearFlow();
    if (!this.viewer.flowCurve) return;
    if (crates) {
      const f = new CrateField(14, { shadows: false });
      this.flowItems = f.group;
      f.group.userData = { field: f, offsets: Array.from({ length: 14 }, (_, i) => i / 14), speed: 0.012 };
      this.group.add(f.group);
      return;
    }
    const n = Math.min(40, Math.max(8, Math.round(throughput / 25)));
    const inst = new THREE.InstancedMesh(new THREE.BoxGeometry(0.32, 0.22, 0.26), M.sack(), n);
    inst.frustumCulled = false;
    inst.userData = { offsets: Array.from({ length: n }, (_, i) => i / n), speed: Math.max(0.01, Math.min(0.06, throughput / 12000)) };
    this.flowItems = inst;
    this.group.add(inst);
  }

  /** Dibuja dentro del cuarto frío las canastas que dice el inventario, un pallet por finca. */
  setColdLots(lots, objects) {
    const room = objects.find((o) => o.type === 'cuarto_frio');
    const sig = JSON.stringify([lots, room && [room.x, room.z, room.w, room.d, room.rotY, room.y], this.viewer.q.shadows]);
    if (sig === this._coldSig) return;
    this._coldSig = sig;
    this.coldCrates?.dispose();
    this.coldCrates = null;
    this.cold.traverse((m) => m.userData.own && m.geometry.dispose());
    this.cold.clear();
    if (!room || !lots.length) return;
    const p = room.params || {};
    // pallets contra los muros largos, dejando libre el paso entre las dos puertas
    const doors = [{ x: p.doorX ?? 0, z: room.d / 2 }];
    if (p.rearDoorX != null) doors.push({ x: p.rearDoorX, z: -room.d / 2 });
    const spots = [];
    for (const sx of [1, -1])
      for (let z = -room.d / 2 + 0.55; z < room.d / 2 - 0.45; z += 0.95) {
        const x = sx * (room.w / 2 - 0.72);
        if (doors.some((q) => Math.abs(q.x - x) < 1.05 && Math.abs(q.z - z) < 1.3)) continue;
        spots.push({ x, z });
      }
    const a = (-(room.rotY || 0) * Math.PI) / 180;
    const world = (s) => ({ x: room.x + s.x * Math.cos(a) + s.z * Math.sin(a), z: room.z - s.x * Math.sin(a) + s.z * Math.cos(a), ry: a });
    // si hay más lotes que puestos, los pallets se arman más altos (hasta 6 pisos)
    const per = Math.ceil(lots.reduce((n, l) => n + Math.ceil(l.crates / 20), 0) > spots.length ? 24 : 20);
    const put = [];
    let k = 0;
    for (const l of lots)
      for (let left = Math.ceil(l.crates - 1e-6), n = 0; left > 0 && k < spots.length; left -= per, k++) {
        const at = world(spots[k]);
        const m = palletMesh(1.2, 0.85);
        m.position.set(at.x, (room.y || 0) + 0.02, at.z);
        m.rotation.y = at.ry;
        this.cold.add(m);
        for (let c = 0; c < Math.min(per, left); c++, n++) put.push({ ...slotAt(at, c), full: Math.min(1, l.crates - n), tie: l.tie || '#fdd835', color: CRATE_COLORS[c % 4] });
      }
    if (!put.length) return;
    this.coldCrates = new CrateField(put.length, { shadows: false });
    put.forEach((c, i) => this.coldCrates.set(i, { ...c, y: c.y + (room.y || 0) + 0.02 }));
    this.coldCrates.flush();
    this.cold.add(this.coldCrates.group);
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
    // en la comparación antes/después solo se ven los objetos; con cuadros lentos no se dan saltos
    const step = Math.min(dt, 0.066) * this.speedFactor;
    if (this.process) {
      this.process.hideTags = !!this.viewer.compare;
      this.process.update(step);
    }
    for (const w of this.workers) {
      const m = w.mesh;
      if (w.route) this._walk(w, step);
      poseWorker(m, { speed: w.speed, walked: w.walked, carry: w.load?.visible ? 'sack' : null, act: w.route ? null : 'work' }, t * this.speedFactor, step);
    }
    this._moveFlow(t);
  }

  /** Avanza por la ruta: gira con suavidad, frena en cada punta y ahí deja o toma la carga. */
  _walk(w, dt) {
    if (w.pause > 0) {
      w.pause -= dt;
      w.speed *= Math.exp(-dt * 8);
      return;
    }
    const m = w.mesh;
    const b = w.route[w.i];
    const dx = b.x - m.position.x;
    const dz = b.z - m.position.z;
    const d = Math.hypot(dx, dz);
    const end = w.i + w.dir < 0 || w.i + w.dir >= w.route.length;
    const want = end ? Math.min(w.top, 0.3 + d * 1.8) : w.top;
    w.speed += (want - w.speed) * (1 - Math.exp(-dt * 5));
    const go = Math.min(d, w.speed * dt);
    if (d > 1e-3) {
      m.position.x += (dx / d) * go;
      m.position.z += (dz / d) * go;
      let turn = Math.atan2(dx, dz) - m.rotation.y;
      turn = Math.atan2(Math.sin(turn), Math.cos(turn));
      m.rotation.y += turn * (1 - Math.exp(-dt * 7));
    }
    w.walked += go;
    if (d - go > 0.03) return;
    if (end) {
      w.dir *= -1;
      w.pause = 0.9;
      w.load.visible = !w.load.visible;
    }
    w.i += w.dir;
  }

  _moveFlow(t) {
    const fi = this.flowItems;
    const curve = this.viewer.flowCurve;
    // los paquetes que recorren el flujo solo se ven con el flujo visible (no al caminar: atravesarían muros)
    if (fi) fi.visible = !this.viewer.walkMode && this.viewer.flowGroup.visible;
    if (!fi || !curve || !fi.visible) return;
    const field = fi.userData.field;
    if (field) {
      fi.userData.offsets.forEach((off, i) => {
        const tt = (off + t * fi.userData.speed * this.speedFactor) % 1;
        const p = curve.getPointAt(tt);
        const tan = curve.getTangentAt(tt);
        // aparecen y desaparecen con suavidad en las puntas del recorrido
        field.set(i, { x: p.x, y: 0.5, z: p.z, ry: Math.atan2(tan.x, tan.z), full: 1, tie: this.process?.tie, k: 0.62 * Math.min(1, tt * 25, (1 - tt) * 25) + 0.001 });
      });
      return field.flush();
    }
    const m = this._m || (this._m = new THREE.Matrix4());
    fi.userData.offsets.forEach((off, i) => {
      const tt = (off + t * fi.userData.speed * this.speedFactor) % 1;
      const p = curve.getPointAt(tt);
      const tan = curve.getTangentAt(tt);
      m.makeRotationY(Math.atan2(tan.x, tan.z)).setPosition(p.x, 0.62, p.z);
      fi.setMatrixAt(i, m);
    });
    fi.instanceMatrix.needsUpdate = true;
  }
}
