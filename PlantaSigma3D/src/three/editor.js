// Edición directa en 3D: seleccionar, mover, rotar en 3 ejes, escalar (cambiar dimensiones)
// con ajuste a retícula, y colocar nuevos objetos tocando el piso.

import * as THREE from 'three';
import { TransformControls } from 'three/addons/controls/TransformControls.js';
import { buildModel, disposeModel } from './models.js';
import { getType } from '../core/catalog.js';

export class Editor {
  constructor(viewer, nav, { onSelect, onChange, onCommit, onPlace, onMarker, isMobile = false }) {
    this.viewer = viewer;
    this.nav = nav;
    this.onSelect = onSelect;
    this.onChange = onChange;
    this.onCommit = onCommit;
    this.onPlace = onPlace;
    this.onMarker = onMarker;
    this.isMobile = isMobile;
    this.enabled = true;
    this.snap = true;
    this.full3D = false;
    this.mode = 'translate';
    this.placing = null;
    const tc = new TransformControls(viewer.camera, viewer.renderer.domElement);
    tc.setSize(isMobile ? 1.35 : 0.9);
    tc.addEventListener('dragging-changed', (e) => {
      nav.orbit.enabled = !e.value && nav.mode !== 'walk';
      if (!e.value && this.attachedId) this.onCommit?.(this._readBack());
      this.dragging = e.value;
    });
    tc.addEventListener('objectChange', () => {
      if (!this.attachedId) return;
      this.viewer.refreshSelection();
      this.onChange?.(this._readBack());
    });
    this.tc = tc;
    viewer.root.add(tc.getHelper());
    this._applySnap();
    this._applyAxes();
    this._bindPointer();
  }

  _applySnap() {
    this.tc.setTranslationSnap(this.snap ? 0.25 : null);
    this.tc.setRotationSnap(this.snap ? THREE.MathUtils.degToRad(15) : null);
    this.tc.setScaleSnap(this.snap ? 0.05 : null);
  }

  _applyAxes() {
    const tr = this.mode === 'translate';
    const rot = this.mode === 'rotate';
    this.tc.showX = rot ? this.full3D : true;
    this.tc.showZ = rot ? this.full3D : true;
    this.tc.showY = tr ? this.full3D : true;
  }

  setMode(mode) {
    this.mode = mode;
    this.tc.setMode(mode);
    this._applyAxes();
  }

  setSnap(on) {
    this.snap = on;
    this._applySnap();
  }

  setFull3D(on) {
    this.full3D = on;
    this._applyAxes();
  }

  attach(id) {
    this.attachedId = id;
    const g = id ? this.viewer.groupOf(id) : null;
    if (g && this.enabled) {
      this.tc.attach(g);
      this._startScale = g.scale.clone();
    } else this.tc.detach();
  }

  detach() {
    this.attachedId = null;
    this.tc.detach();
  }

  /** Lee la transformación del grupo 3D y la convierte a datos de planta. */
  _readBack() {
    const g = this.viewer.groupOf(this.attachedId);
    const e = this.viewer.objects.get(this.attachedId);
    if (!g || !e) return null;
    const o = { ...e.data };
    o.x = Math.round(g.position.x * 100) / 100;
    o.z = Math.round(g.position.z * 100) / 100;
    o.y = Math.max(0, Math.round(g.position.y * 100) / 100);
    g.position.y = o.y;
    const r = new THREE.Euler().setFromQuaternion(g.quaternion, 'YXZ');
    o.rotY = Math.round(((-THREE.MathUtils.radToDeg(r.y) % 360) + 360) % 360);
    o.rotX = Math.round(THREE.MathUtils.radToDeg(r.x));
    o.rotZ = Math.round(THREE.MathUtils.radToDeg(r.z));
    if (this.mode === 'scale' && (g.scale.x !== 1 || g.scale.y !== 1 || g.scale.z !== 1)) {
      o.w = Math.max(0.1, Math.round(o.w * g.scale.x * 100) / 100);
      o.h = Math.max(0.1, Math.round(o.h * g.scale.y * 100) / 100);
      o.d = Math.max(0.1, Math.round(o.d * g.scale.z * 100) / 100);
      if (!this.dragging) g.scale.set(1, 1, 1);
    }
    return o;
  }

  _bindPointer() {
    const dom = this.viewer.renderer.domElement;
    let down = null;
    dom.addEventListener('pointerdown', (e) => {
      down = { x: e.clientX, y: e.clientY, t: performance.now() };
    });
    dom.addEventListener('pointermove', (e) => {
      if (this.placing) this._movePlacement(e);
      else if (!this.isMobile && !this.dragging && this.nav.mode !== 'walk' && e.buttons === 0) {
        const hit = this.viewer.pickObject(e);
        this.viewer.hover(hit?.id || null);
        dom.style.cursor = hit ? 'pointer' : '';
      }
    });
    dom.addEventListener('pointerup', (e) => {
      if (!down) return;
      const moved = Math.hypot(e.clientX - down.x, e.clientY - down.y);
      const quick = performance.now() - down.t < 450;
      down = null;
      if (moved > 6 || !quick || this.dragging) return;
      if (this.placing) return this._confirmPlacement(e);
      const marker = this.viewer.pickMarker(e);
      if (marker) return this.onMarker?.(marker);
      const hit = this.viewer.pickObject(e);
      // caminando: tocar el piso lleva hasta ese punto
      if (this.nav.mode === 'walk') {
        const f = this.viewer.pickFloor(e);
        const cam = this.viewer.camera.position;
        const reach = f ? f.distanceTo(cam) : Infinity;
        const solid = hit && !getType(this.viewer.objects.get(hit.id)?.data.type).room ? hit.point.distanceTo(cam) : Infinity;
        if (reach < 25 && reach < solid + 0.05 && !this.viewer.wallInFront(e, reach) && this.nav.walkTo({ x: f.x, z: f.z })) return;
      }
      this.onSelect?.(hit?.id || null, hit);
    });
  }

  // -------- Colocación de objetos nuevos --------
  startPlacement(typeId, props = {}, onDone) {
    this.cancelPlacement();
    const t = getType(typeId);
    const o = { id: '__ghost', type: typeId, w: props.w ?? t.w, d: props.d ?? t.d, h: props.h ?? t.h, rotY: props.rotY || 0, x: 0, z: 0, color: props.color || null };
    const ghost = buildModel(o, 'low');
    ghost.traverse((m) => {
      if (m.isMesh) {
        m.material = m.material.clone();
        m.material.transparent = true;
        m.material.opacity = 0.55;
        m.material.depthWrite = false;
      }
    });
    const ring = new THREE.Mesh(new THREE.PlaneGeometry(o.w + 0.3, o.d + 0.3), new THREE.MeshBasicMaterial({ color: '#00e5ff', transparent: true, opacity: 0.25, depthWrite: false }));
    ring.rotation.x = -Math.PI / 2;
    ring.position.y = 0.02;
    const g = new THREE.Group();
    g.add(ghost, ring);
    g.rotation.y = THREE.MathUtils.degToRad(-(o.rotY || 0));
    g.visible = false;
    this.viewer.extraGroup.add(g);
    this.placing = { typeId, props, group: g, onDone, o };
  }

  rotatePlacement(deg = 90) {
    if (!this.placing) return;
    this.placing.o.rotY = (this.placing.o.rotY + deg) % 360;
    this.placing.group.rotation.y = THREE.MathUtils.degToRad(-this.placing.o.rotY);
  }

  _movePlacement(e) {
    const p = this.viewer.pickFloor(e);
    if (!p) return;
    const s = this.snap ? 0.25 : 0.01;
    this.placing.group.position.set(Math.round(p.x / s) * s, 0, Math.round(p.z / s) * s);
    this.placing.group.visible = true;
  }

  _confirmPlacement(e) {
    this._movePlacement(e);
    const { typeId, props, group, onDone, o } = this.placing;
    const pos = group.position.clone();
    this.cancelPlacement();
    const placed = { ...props, x: pos.x, z: pos.z, rotY: o.rotY };
    (onDone || this.onPlace)?.(typeId, placed);
  }

  cancelPlacement() {
    if (!this.placing) return;
    this.viewer.extraGroup.remove(this.placing.group);
    disposeModel(this.placing.group);
    this.placing = null;
  }
}
