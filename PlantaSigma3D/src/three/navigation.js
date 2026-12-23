// Navegación: vista orbital, vista superior (plano) y recorrido a pie en primera persona.
// En celular el recorrido usa un joystick virtual (mover) y arrastre (mirar).

import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import { footprint } from '../sigma/geometry.js';
import { getType } from '../core/catalog.js';
import { hitsWall } from './architecture.js';
import { FloorGrid } from '../core/pathfind.js';

const EYE = 1.65;

export class Navigation {
  constructor(viewer, { isMobile = false, joystickEl = null } = {}) {
    this.viewer = viewer;
    this.camera = viewer.camera;
    this.dom = viewer.renderer.domElement;
    this.isMobile = isMobile;
    this.mode = 'orbit';
    this.orbit = new OrbitControls(this.camera, this.dom);
    this.orbit.enableDamping = true;
    this.orbit.dampingFactor = 0.08;
    this.orbit.maxPolarAngle = Math.PI * 0.49;
    this.orbit.minDistance = 2;
    this.orbit.maxDistance = 160;
    this.orbit.screenSpacePanning = false;
    this.orbit.touches = { ONE: THREE.TOUCH.ROTATE, TWO: THREE.TOUCH.DOLLY_PAN };
    this.keys = new Set();
    this.yaw = 0;
    this.pitch = 0;
    this.vel = new THREE.Vector3();
    this.joy = { x: 0, y: 0, active: false };
    this.joystickEl = joystickEl;
    this.collide = true;
    this.speed = 1.6;
    // mirada suavizada: yaw/pitch siguen a lo que pide la mano
    this.wantYaw = 0;
    this.wantPitch = 0;
    this.route = null;
    this._ring = this._makeRing();
    this._bind();
    viewer.onUpdate((dt) => this.update(dt));
  }

  _bind() {
    window.addEventListener('keydown', (e) => {
      if (e.target.closest('input, textarea, select, [contenteditable]')) return;
      this.keys.add(e.code);
    });
    window.addEventListener('keyup', (e) => this.keys.delete(e.code));
    window.addEventListener('blur', () => this.keys.clear());
    // al tocar la vista manda la persona: se detiene el movimiento automático de la cámara
    const stop = () => this.mode !== 'walk' && this.viewer.stopCamera();
    this.dom.addEventListener('pointerdown', stop);
    this.dom.addEventListener('wheel', stop, { passive: true });
    // mirar arrastrando (recorrido)
    let dragging = false;
    let lx = 0;
    let ly = 0;
    let pid = null;
    this.dom.addEventListener('pointerdown', (e) => {
      if (this.mode !== 'walk') return;
      if (this.isMobile && this.joystickEl && e.clientX < window.innerWidth * 0.4 && e.clientY > window.innerHeight * 0.45) return;
      dragging = true;
      pid = e.pointerId;
      lx = e.clientX;
      ly = e.clientY;
    });
    window.addEventListener('pointermove', (e) => {
      if (!dragging || e.pointerId !== pid) return;
      const s = this.isMobile ? 0.005 : 0.0035;
      this.wantYaw -= (e.clientX - lx) * s;
      this.wantPitch = THREE.MathUtils.clamp(this.wantPitch - (e.clientY - ly) * s, -1.2, 1.2);
      // girar la vista a mano no cancela el recorrido, pero deja de orientar la mirada
      if (this.route && Math.abs(e.clientX - lx) > 1) this.route.free = true;
      lx = e.clientX;
      ly = e.clientY;
    });
    window.addEventListener('pointerup', (e) => {
      if (e.pointerId === pid) dragging = false;
    });
    if (this.joystickEl) this._bindJoystick(this.joystickEl);
  }

  _bindJoystick(el) {
    const knob = el.querySelector('.knob');
    let id = null;
    let cx = 0;
    let cy = 0;
    const R = 50;
    el.addEventListener('pointerdown', (e) => {
      id = e.pointerId;
      const r = el.getBoundingClientRect();
      cx = r.left + r.width / 2;
      cy = r.top + r.height / 2;
      el.setPointerCapture(id);
      this.joy.active = true;
      move(e);
    });
    const move = (e) => {
      if (e.pointerId !== id) return;
      let dx = e.clientX - cx;
      let dy = e.clientY - cy;
      const l = Math.hypot(dx, dy);
      if (l > R) {
        dx = (dx / l) * R;
        dy = (dy / l) * R;
      }
      knob.style.transform = `translate(${dx}px, ${dy}px)`;
      // zona muerta al centro y respuesta progresiva: despacio cerca, rápido al borde
      const n = Math.min(1, l / R);
      const k = n < 0.12 ? 0 : (((n - 0.12) / 0.88) ** 1.5) / Math.max(n, 1e-3);
      this.joy.x = (dx / R) * k;
      this.joy.y = (dy / R) * k;
    };
    el.addEventListener('pointermove', move);
    const end = (e) => {
      if (e.pointerId !== id) return;
      id = null;
      this.joy = { x: 0, y: 0, active: false };
      knob.style.transform = '';
    };
    el.addEventListener('pointerup', end);
    el.addEventListener('pointercancel', end);
  }

  setMode(mode) {
    const prev = this.mode;
    this.mode = mode;
    this.stopWalk();
    const site = this.viewer.site || { width: 40, depth: 24 };
    if (mode === 'walk') {
      this.orbit.enabled = false;
      // empezar en el muelle de recepción mirando hacia adentro
      const dIn = site.dockIn || { x: 0, z: site.depth / 2 };
      const p = new THREE.Vector3(Math.max(1.2, Math.min(site.width - 1.2, dIn.x + (dIn.x < 1 ? 1.5 : -1.5))), EYE, Math.max(1.2, Math.min(site.depth - 1.2, dIn.z)));
      this.viewer.stopCamera();
      this.camera.position.copy(this._free(p));
      this.vel.set(0, 0, 0);
      this.yaw = this.wantYaw = dIn.x < 1 ? -Math.PI / 2 : dIn.x > site.width - 1 ? Math.PI / 2 : dIn.z < 1 ? Math.PI : 0;
      this.pitch = this.wantPitch = -0.05;
      this.camera.fov = this.isMobile ? 70 : 65;
    } else {
      this.orbit.enabled = true;
      this.camera.fov = 55;
      if (mode === 'top') {
        this.orbit.minPolarAngle = 0;
        this.orbit.enableRotate = false;
        const c = new THREE.Vector3(site.width / 2, 0, site.depth / 2);
        const up = new THREE.Vector3(c.x, Math.max(site.width, site.depth) * 1.15, c.z + 0.01);
        // la vista superior sube la cámara con suavidad; los límites de ángulo se fijan al llegar
        this.orbit.maxPolarAngle = Math.PI * 0.49;
        if (prev === 'orbit') this.viewer.moveCamera(up, c, this.orbit, 0.8, () => this.mode === 'top' && (this.orbit.maxPolarAngle = 0.001));
        else {
          this.viewer.stopCamera();
          this.orbit.target.copy(c);
          this.camera.position.copy(up);
          this.orbit.maxPolarAngle = 0.001;
        }
      } else {
        this.orbit.minPolarAngle = 0;
        this.orbit.maxPolarAngle = Math.PI * 0.49;
        this.orbit.enableRotate = true;
        if (prev === 'walk' && this.orbit.target) {
          // sale volando desde donde se estaba parado
          const f = this.camera.position;
          this.orbit.target.set(f.x - Math.sin(this.yaw) * 2.5, 0.8, f.z - Math.cos(this.yaw) * 2.5);
          this.viewer.frameSite(this.orbit, { animate: true });
        } else if (prev !== 'orbit') this.viewer.frameSite(this.orbit, { animate: true });
      }
      this.orbit.update();
    }
    this.camera.updateProjectionMatrix();
  }

  /** Busca un punto libre cercano (para no aparecer dentro de un equipo). */
  _free(p) {
    if (!this._blocked(p.x, p.z)) return p;
    for (let r = 0.5; r < 12; r += 0.5)
      for (let a = 0; a < 12; a++) {
        const x = p.x + Math.cos((a / 12) * Math.PI * 2) * r;
        const z = p.z + Math.sin((a / 12) * Math.PI * 2) * r;
        if (!this._blocked(x, z)) return new THREE.Vector3(x, p.y, z);
      }
    return p;
  }

  /** Muros, vacíos y bordes del terreno (sin contar equipos). */
  wallBlocked(x, z, r = 0.3) {
    const site = this.viewer.site;
    if (!site) return false;
    if (x < r || z < r || x > site.width - r || z > site.depth - r) return true;
    if (this.viewer.wallColliders && hitsWall(this.viewer.wallColliders, x, z, r)) return true;
    for (const v of site.voids || []) if (x > v.x0 && x < v.x1 && z > v.z0 && z < v.z1) return true;
    return false;
  }

  _blocked(x, z) {
    // entre muebles se pasa de lado, como en el vestíbulo y el baño
    if (this.wallBlocked(x, z, 0.26)) return true;
    const r = 0.2;
    if (!this.collide) return false;
    for (const e of this.viewer.objects.values()) {
      const o = e.data;
      const t = getType(o.type);
      // se pisan estibas vacías, se entra a cuartos y se atraviesan canastas y pallets (no estorban al recorrer)
      if (o.h < 0.3 || t.room || t.passable) continue;
      const f = footprint(o);
      if (x > f.x0 - r && x < f.x1 + r && z > f.z0 - r && z < f.z1 + r) return true;
    }
    return false;
  }

  update(dt) {
    if (this.mode !== 'walk') {
      this.orbit.update();
      if (this.mode === 'orbit' && this.keys.size) this._orbitKeys(dt);
      return;
    }
    const fwd = new THREE.Vector3(-Math.sin(this.yaw), 0, -Math.cos(this.yaw));
    const right = new THREE.Vector3(-fwd.z, 0, fwd.x);
    const run = this.keys.has('ShiftLeft') || this.keys.has('ShiftRight');
    let mx = 0;
    let mz = 0;
    if (this.keys.has('KeyW') || this.keys.has('ArrowUp')) mz += 1;
    if (this.keys.has('KeyS') || this.keys.has('ArrowDown')) mz -= 1;
    if (this.keys.has('KeyA') || this.keys.has('ArrowLeft')) mx -= 1;
    if (this.keys.has('KeyD') || this.keys.has('ArrowRight')) mx += 1;
    if (this.joy.active) {
      mz -= this.joy.y;
      mx += this.joy.x;
    }
    if (this.keys.has('KeyQ')) this.wantYaw += dt * 1.6;
    if (this.keys.has('KeyE') && !this.onInteract) this.wantYaw -= dt * 1.6;
    const sp = this.speed * (run ? 2.2 : 1);
    const want = new THREE.Vector3().addScaledVector(fwd, mz).addScaledVector(right, mx);
    if (want.lengthSq() > 1) want.normalize();
    want.multiplyScalar(sp);
    if (this.route) {
      if (mx || mz) this.stopWalk();
      else this._follow(want, dt);
    }
    // acelera y frena como una persona: arranca rápido y se detiene sin patinar
    this.vel.lerp(want, 1 - Math.exp(-dt * (want.lengthSq() > 0.01 ? 7 : 11)));
    const ease = 1 - Math.exp(-dt * 18);
    this.yaw += (this.wantYaw - this.yaw) * ease;
    this.pitch += (this.wantPitch - this.pitch) * ease;
    const p = this.camera.position;
    const nx = p.x + this.vel.x * dt;
    const nz = p.z + this.vel.z * dt;
    const stuck = this._blocked(p.x, p.z); // si algo quedó encima, se deja salir
    if (stuck || !this._blocked(nx, p.z)) p.x = nx;
    else this.vel.x *= 0.5;
    if (stuck || !this._blocked(p.x, nz)) p.z = nz;
    else this.vel.z *= 0.5;
    // balanceo ligado a la distancia: crece y se apaga con la velocidad
    const v = this.vel.length();
    this._bob = (this._bob || 0) + v * dt * 5.2;
    p.y = EYE + Math.sin(this._bob) * 0.022 * Math.min(1, v / 1.4);
    this._ring.visible && (this._ring.material.opacity = 0.45 + Math.sin(performance.now() / 180) * 0.25);
    const look = new THREE.Vector3(p.x - Math.sin(this.yaw) * Math.cos(this.pitch), p.y + Math.sin(this.pitch), p.z - Math.cos(this.yaw) * Math.cos(this.pitch));
    this.camera.lookAt(look);
  }

  _orbitKeys(dt) {
    const t = this.orbit.target;
    const cam = this.camera.position;
    const fwd = new THREE.Vector3().subVectors(t, cam).setY(0).normalize();
    const right = new THREE.Vector3(-fwd.z, 0, fwd.x);
    const v = new THREE.Vector3();
    if (this.keys.has('KeyW') || this.keys.has('ArrowUp')) v.add(fwd);
    if (this.keys.has('KeyS') || this.keys.has('ArrowDown')) v.sub(fwd);
    if (this.keys.has('KeyA') || this.keys.has('ArrowLeft')) v.sub(right);
    if (this.keys.has('KeyD') || this.keys.has('ArrowRight')) v.add(right);
    if (v.lengthSq() === 0) return;
    v.normalize().multiplyScalar(dt * 12);
    t.add(v);
    cam.add(v);
  }

  /** Coloca la cámara en un punto de vista (como una foto: posición y dirección en grados). */
  setViewpoint(x, z, yawDeg, pitchDeg = -4) {
    if (this.mode !== 'walk') this.setMode('walk');
    this.camera.position.set(x, EYE, z);
    // yaw de la foto: 0° = mirando al norte (-z), 90° = al este (+x)
    this.stopWalk();
    this.yaw = this.wantYaw = -THREE.MathUtils.degToRad(yawDeg);
    this.pitch = this.wantPitch = THREE.MathUtils.degToRad(pitchDeg);
    this.vel.set(0, 0, 0);
  }

  // ---------------------------------------------------------------- Caminar hasta un lugar
  _makeRing() {
    const m = new THREE.Mesh(new THREE.RingGeometry(0.2, 0.28, 36), new THREE.MeshBasicMaterial({ color: '#00e5ff', transparent: true, opacity: 0.6, depthWrite: false, side: THREE.DoubleSide }));
    m.rotation.x = -Math.PI / 2;
    m.visible = false;
    this.viewer.root.add(m);
    return m;
  }

  stopWalk() {
    this.route = null;
    this._ring.visible = false;
  }

  /** Camina solo hasta un objeto o punto { x, z }, rodeando muros y equipos. Devuelve false si no hay paso. */
  walkTo(goal, { onArrive = null } = {}) {
    const site = this.viewer.site;
    if (this.mode !== 'walk' || !site) return false;
    const p = this.camera.position;
    const grid = new FloorGrid(site.width, site.depth, (x, z) => this._blocked(x, z), Math.max(0.2, Math.sqrt((site.width * site.depth) / 9000)));
    const isObj = goal.w != null;
    let to = { x: goal.x, z: goal.z };
    let room = false;
    if (isObj) {
      room = !!getType(goal.type).room;
      // a un cuarto se entra; frente a un mueble se para mirándolo, a una distancia cómoda
      if (!room) {
        const f = footprint(goal);
        const go = grid.reach(p);
        let best = Infinity;
        for (let x = f.x0 - 1.5; x <= f.x1 + 1.5; x += grid.cell)
          for (let z = f.z0 - 1.5; z <= f.z1 + 1.5; z += grid.cell) {
            if (!go({ x, z }) || this.viewer.wallBetween(x, z, goal.x, goal.z, f)) continue;
            const gap = Math.hypot(Math.max(f.x0 - x, 0, x - f.x1), Math.max(f.z0 - z, 0, z - f.z1));
            const aside = Math.min(Math.abs(x - goal.x) / (f.x1 - f.x0 + 0.1), Math.abs(z - goal.z) / (f.z1 - f.z0 + 0.1));
            const score = Math.abs(gap - 0.75) + aside + Math.hypot(x - p.x, z - p.z) * 0.04;
            if (score < best) {
              best = score;
              to = { x, z };
            }
          }
      }
    }
    const pts = grid.find(p, to);
    if (!pts) return false;
    const end = pts[pts.length - 1];
    if (!isObj && Math.hypot(end.x - to.x, end.z - to.z) > 1.2) return false;
    if (!this._blocked(to.x, to.z)) pts.push({ x: to.x, z: to.z });
    this.route = { pts: pts.slice(1), look: isObj && !room ? { x: goal.x, y: (goal.y || 0) + (goal.h || 1) * 0.5, z: goal.z } : null, onArrive, stuck: 0, free: false };
    const last = this.route.pts[this.route.pts.length - 1];
    this._ring.position.set(last.x, 0.03, last.z);
    this._ring.visible = true;
    return true;
  }

  _aim(x, z, dt, rate) {
    const p = this.camera.position;
    let d = Math.atan2(-(x - p.x), -(z - p.z)) - this.wantYaw;
    d = Math.atan2(Math.sin(d), Math.cos(d));
    this.wantYaw += d * (1 - Math.exp(-dt * rate));
    return Math.abs(d);
  }

  _follow(want, dt) {
    const r = this.route;
    const p = this.camera.position;
    while (r.pts.length > 1 && Math.hypot(r.pts[0].x - p.x, r.pts[0].z - p.z) < 0.3) r.pts.shift();
    const n = r.pts[0];
    const d = n ? Math.hypot(n.x - p.x, n.z - p.z) : 0;
    if (!n || (r.pts.length === 1 && d < 0.12) || r.arrived) {
      // llegó: termina de girar hacia lo que se buscaba
      if (!r.arrived) {
        r.arrived = 0.001;
        this._ring.visible = false;
      }
      r.arrived += dt;
      if (r.look && !r.free) {
        this._aim(r.look.x, r.look.z, dt, 5);
        const pitch = Math.atan2(r.look.y - EYE, Math.max(0.6, Math.hypot(r.look.x - p.x, r.look.z - p.z)));
        this.wantPitch += (THREE.MathUtils.clamp(pitch, -0.7, 0.4) - this.wantPitch) * (1 - Math.exp(-dt * 5));
      }
      if (!r.look || r.free || r.arrived > 0.9) {
        const done = r.onArrive;
        this.stopWalk();
        done?.();
      }
      return;
    }
    const left = d + r.pts.slice(1).reduce((s, q, i) => s + Math.hypot(q.x - r.pts[i].x, q.z - r.pts[i].z), 0);
    const sp = Math.min(this.speed * (left > 8 ? 1.9 : 1.35), 0.35 + left * 1.6);
    want.set(((n.x - p.x) / d) * sp, 0, ((n.z - p.z) / d) * sp);
    if (!r.free) {
      const a = this._aim(n.x, n.z, dt, 3.5);
      // primero gira y después avanza
      if (a > 1.2) want.multiplyScalar(0.25);
      this.wantPitch += (-0.08 - this.wantPitch) * (1 - Math.exp(-dt * 2));
    }
    r.stuck = this.vel.length() < 0.08 ? r.stuck + dt : 0;
    if (r.stuck > 2.5) this.stopWalk();
  }

  /** Objeto más cercano frente a la cámara (para "entrar" a un almacén caminando). */
  nearestInFront(maxDist = 3.5) {
    if (this.mode !== 'walk') return null;
    const p = this.camera.position;
    const fwd = new THREE.Vector3(-Math.sin(this.yaw), 0, -Math.cos(this.yaw));
    let best = null;
    let bd = maxDist;
    for (const e of this.viewer.objects.values()) {
      const o = e.data;
      const f = footprint(o);
      const cx = Math.max(f.x0, Math.min(p.x, f.x1));
      const cz = Math.max(f.z0, Math.min(p.z, f.z1));
      const d = Math.hypot(cx - p.x, cz - p.z);
      const dir = new THREE.Vector3(o.x - p.x, 0, o.z - p.z).normalize();
      if (d < bd && dir.dot(fwd) > 0.3) {
        bd = d;
        best = o;
      }
    }
    return best;
  }
}
