// Navegación: vista orbital, vista superior (plano) y recorrido a pie en primera persona.
// En celular el recorrido usa un joystick virtual (mover) y arrastre (mirar).

import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import { footprint } from '../sigma/geometry.js';
import { getType } from '../core/catalog.js';
import { hitsWall } from './architecture.js';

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
      this.yaw -= (e.clientX - lx) * s;
      this.pitch = THREE.MathUtils.clamp(this.pitch - (e.clientY - ly) * s, -1.2, 1.2);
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
      this.joy.x = dx / R;
      this.joy.y = dy / R;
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
    const site = this.viewer.site || { width: 40, depth: 24 };
    if (mode === 'walk') {
      this.orbit.enabled = false;
      // empezar en el muelle de recepción mirando hacia adentro
      const dIn = site.dockIn || { x: 0, z: site.depth / 2 };
      const p = new THREE.Vector3(Math.max(1.2, Math.min(site.width - 1.2, dIn.x + (dIn.x < 1 ? 1.5 : -1.5))), EYE, Math.max(1.2, Math.min(site.depth - 1.2, dIn.z)));
      this.camera.position.copy(this._free(p));
      this.yaw = dIn.x < 1 ? -Math.PI / 2 : dIn.x > site.width - 1 ? Math.PI / 2 : dIn.z < 1 ? Math.PI : 0;
      this.pitch = -0.05;
      this.camera.fov = this.isMobile ? 70 : 65;
    } else {
      this.orbit.enabled = true;
      this.camera.fov = 55;
      if (mode === 'top') {
        this.orbit.minPolarAngle = 0;
        this.orbit.maxPolarAngle = 0.001;
        this.orbit.enableRotate = false;
        const c = new THREE.Vector3(site.width / 2, 0, site.depth / 2);
        this.orbit.target.copy(c);
        this.camera.position.set(c.x, Math.max(site.width, site.depth) * 1.15, c.z + 0.01);
      } else {
        this.orbit.minPolarAngle = 0;
        this.orbit.maxPolarAngle = Math.PI * 0.49;
        this.orbit.enableRotate = true;
        if (prev !== 'orbit') this.viewer.frameSite(this.orbit);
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

  _blocked(x, z) {
    const site = this.viewer.site;
    if (!site) return false;
    const r = 0.3;
    if (x < r || z < r || x > site.width - r || z > site.depth - r) return true;
    if (this.viewer.wallColliders && hitsWall(this.viewer.wallColliders, x, z, r)) return true;
    for (const v of site.voids || []) if (x > v.x0 && x < v.x1 && z > v.z0 && z < v.z1) return true;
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
    if (this.keys.has('KeyQ')) this.yaw += dt * 1.6;
    if (this.keys.has('KeyE') && !this.onInteract) this.yaw -= dt * 1.6;
    const sp = this.speed * (run ? 2.2 : 1);
    const want = new THREE.Vector3().addScaledVector(fwd, mz).addScaledVector(right, mx);
    if (want.lengthSq() > 1) want.normalize();
    this.vel.lerp(want.multiplyScalar(sp), Math.min(1, dt * 10));
    const p = this.camera.position;
    const nx = p.x + this.vel.x * dt;
    const nz = p.z + this.vel.z * dt;
    if (!this._blocked(nx, p.z)) p.x = nx;
    if (!this._blocked(p.x, nz)) p.z = nz;
    // pequeño balanceo al caminar
    const moving = this.vel.length() > 0.2;
    this._bob = (this._bob || 0) + (moving ? dt * 9 : 0);
    p.y = EYE + (moving ? Math.sin(this._bob) * 0.03 : 0);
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
    this.yaw = -THREE.MathUtils.degToRad(yawDeg);
    this.pitch = THREE.MathUtils.degToRad(pitchDeg);
    this.vel.set(0, 0, 0);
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
