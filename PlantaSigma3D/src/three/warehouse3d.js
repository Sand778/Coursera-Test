// Vista interior 3D e interactiva de un almacén (EPP, herramientas, laboratorio, reactivos,
// cuarto frío, materia prima, producto terminado). Cada ítem del inventario ocupa un espacio
// en las estanterías y se dibujan tantas unidades como existencias (hasta un tope visual).
// Al agregar o retirar unidades, éstas "vuelan" desde/hacia la puerta.

import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js';
import { CSS2DRenderer, CSS2DObject } from 'three/addons/renderers/CSS2DRenderer.js';
import { mat, M, concreteTexture, cardboardTexture } from './materials.js';
import { escapeHtml } from '../core/state.js';

const BAY_W = 1.5;
const LEVELS = 4;
const LEVEL_H = 0.55;
const MAX_UNITS = 16;

const SHAPES = {
  box: () => new THREE.BoxGeometry(0.28, 0.22, 0.3),
  bottle: () => new THREE.CylinderGeometry(0.06, 0.07, 0.26, 10),
  sack: () => new THREE.CapsuleGeometry(0.11, 0.2, 3, 8),
  tool: () => new THREE.BoxGeometry(0.32, 0.06, 0.12),
  device: () => new THREE.BoxGeometry(0.26, 0.16, 0.22)
};

export class WarehouseView {
  constructor(container, { warehouse, items, cold = null, quality = 'medium', onItemClick }) {
    this.container = container;
    this.wh = warehouse;
    this.onItemClick = onItemClick;
    this.cold = cold;
    this.units = new Map(); // itemId -> [mesh]
    this.labelMap = new Map(); // itemId -> CSS2DObject
    this.anim = [];
    const r = new THREE.WebGLRenderer({ antialias: quality !== 'low', powerPreference: 'high-performance' });
    r.setPixelRatio(Math.min(window.devicePixelRatio || 1, quality === 'low' ? 1 : 1.5));
    r.setSize(container.clientWidth, container.clientHeight);
    r.toneMapping = THREE.ACESFilmicToneMapping;
    r.shadowMap.enabled = quality !== 'low';
    r.shadowMap.type = THREE.PCFShadowMap;
    container.appendChild(r.domElement);
    this.renderer = r;
    this.labels = new CSS2DRenderer();
    this.labels.setSize(container.clientWidth, container.clientHeight);
    this.labels.domElement.className = 'label-layer';
    container.appendChild(this.labels.domElement);

    this.scene = new THREE.Scene();
    this.scene.background = new THREE.Color(cold ? '#cfe8f7' : '#263038');
    if (cold) this.scene.fog = new THREE.Fog('#d8eefa', 6, 26);
    const pm = new THREE.PMREMGenerator(r);
    this.scene.environment = pm.fromScene(new RoomEnvironment(), 0.04).texture;
    this.scene.environmentIntensity = 0.5;
    pm.dispose();
    this.camera = new THREE.PerspectiveCamera(55, container.clientWidth / container.clientHeight, 0.05, 100);
    this.controls = new OrbitControls(this.camera, r.domElement);
    this.controls.enableDamping = true;
    this.controls.maxPolarAngle = Math.PI * 0.495;
    this.controls.minDistance = 1;
    this.controls.maxDistance = 25;
    this.scene.add(new THREE.HemisphereLight(cold ? '#e3f5ff' : '#fff8ee', '#5d5a55', 1.0));
    const sun = new THREE.DirectionalLight(cold ? '#e0f4ff' : '#ffffff', 1.6);
    sun.position.set(4, 8, 6);
    sun.castShadow = r.shadowMap.enabled;
    sun.shadow.mapSize.set(1024, 1024);
    sun.shadow.bias = -0.0006;
    sun.shadow.normalBias = 0.04;
    this.scene.add(sun);
    this.sun = sun;
    this.raycaster = new THREE.Raycaster();
    this.root = new THREE.Group();
    this.scene.add(this.root);
    this.geo = SHAPES[warehouse.shape || 'box']();
    this.itemMat = (color) => (warehouse.shape === 'box' && !cold ? mat('#c9a06a', { map: cardboardTexture(), rough: 0.9 }) : mat(color, { rough: 0.5, metal: 0.1 }));
    this._build(items);
    this._bind();
    this._last = performance.now();
    r.setAnimationLoop(() => this._loop());
    this.ro = new ResizeObserver(() => this.resize());
    this.ro.observe(container);
  }

  _layout(n) {
    const perRack = 3 * LEVELS; // 3 bahías × niveles
    const racks = Math.max(1, Math.ceil(n / perRack));
    const rows = Math.ceil(racks / 2);
    return { racks, rows, roomW: 3 * BAY_W * 2 + 3.6, roomD: rows * 3 + 3 };
  }

  _build(items) {
    const { racks, roomW, roomD } = this._layout(items.length);
    this.roomW = roomW;
    this.roomD = roomD;
    const tex = concreteTexture().clone();
    tex.needsUpdate = true;
    tex.repeat.set(roomW / 4, roomD / 4);
    const floor = new THREE.Mesh(new THREE.PlaneGeometry(roomW, roomD), new THREE.MeshStandardMaterial({ map: tex, roughness: 0.7, color: this.cold ? '#eaf6ff' : '#ffffff' }));
    floor.rotation.x = -Math.PI / 2;
    floor.receiveShadow = true;
    this.root.add(floor);
    const wallM = mat(this.cold ? '#f4fbff' : '#cfd8dc', { rough: 0.6, side: THREE.BackSide });
    const room = new THREE.Mesh(new THREE.BoxGeometry(roomW, 3.2, roomD), wallM);
    room.position.y = 1.6;
    this.root.add(room);
    // puerta y franja
    const door = new THREE.Mesh(new THREE.BoxGeometry(1.4, 2.2, 0.06), mat(this.wh.color, { rough: 0.5, metal: 0.2 }));
    door.position.set(0, 1.1, roomD / 2 - 0.04);
    this.root.add(door);
    this.doorPos = new THREE.Vector3(0, 1, roomD / 2 - 0.6);
    const stripe = new THREE.Mesh(new THREE.PlaneGeometry(1.6, roomD - 1), mat('#ffd600', { rough: 0.7, opacity: 0.35 }));
    stripe.rotation.x = -Math.PI / 2;
    stripe.position.y = 0.01;
    this.root.add(stripe);
    if (this.cold) {
      const evap = new THREE.Mesh(new THREE.BoxGeometry(1.6, 0.5, 0.6), M.steel());
      evap.position.set(0, 2.7, -roomD / 2 + 0.4);
      this.root.add(evap);
    }
    // estanterías: dos filas enfrentadas por pasillo central
    this.slots = [];
    const orange = M.orange();
    const blue = M.blue();
    const shelf = M.wood();
    for (let k = 0; k < racks; k++) {
      const side = k % 2 ? 1 : -1;
      const row = Math.floor(k / 2);
      const x = racks === 1 ? 0 : side * (1.0 + (3 * BAY_W) / 2);
      const z = -roomD / 2 + 1.6 + row * 3;
      const g = new THREE.Group();
      g.position.set(x, 0, z);
      for (let b = 0; b <= 3; b++) {
        for (const sz of [-0.3, 0.3]) {
          const up = new THREE.Mesh(new THREE.BoxGeometry(0.06, LEVELS * LEVEL_H + 0.3, 0.06), orange);
          up.position.set(-1.5 * BAY_W + b * BAY_W, (LEVELS * LEVEL_H + 0.3) / 2, sz);
          up.castShadow = true;
          g.add(up);
        }
      }
      for (let l = 0; l < LEVELS; l++) {
        const y = 0.15 + l * LEVEL_H;
        const s = new THREE.Mesh(new THREE.BoxGeometry(3 * BAY_W, 0.03, 0.62), shelf);
        s.position.set(0, y, 0);
        s.receiveShadow = true;
        g.add(s);
        for (const sz of [-0.31, 0.31]) {
          const beam = new THREE.Mesh(new THREE.BoxGeometry(3 * BAY_W, 0.06, 0.04), blue);
          beam.position.set(0, y - 0.03, sz);
          g.add(beam);
        }
        for (let b = 0; b < 3; b++) this.slots.push({ rack: k, x: x + (-BAY_W + b * BAY_W), y: y + 0.02, z, side });
      }
      this.root.add(g);
    }
    // ordenar espacios: niveles medios primero (ergonomía: lo más usado a la altura de la cintura)
    const pref = [1, 2, 0, 3];
    this.slots.sort((a, b) => a.rack - b.rack || pref.indexOf(Math.round((a.y - 0.17) / LEVEL_H)) - pref.indexOf(Math.round((b.y - 0.17) / LEVEL_H)) || a.x - b.x);
    const zMid = -roomD / 2 + 1.6 + ((Math.ceil(racks / 2) - 1) * 3) / 2;
    this.camera.position.set(0.01, 2.4, roomD / 2 - 0.4);
    this.controls.target.set(0, 0.9, zMid);
    this.camera.fov = 62;
    this.camera.updateProjectionMatrix();
    this.controls.update();
    this.setItems(items, false);
  }

  setItems(items, animate = true) {
    this.items = items;
    const seen = new Set();
    items.forEach((it, idx) => {
      const slot = this.slots[idx % this.slots.length];
      seen.add(it.id);
      let list = this.units.get(it.id);
      if (!list) {
        list = [];
        this.units.set(it.id, list);
      }
      const want = Math.min(MAX_UNITS, Math.max(0, Math.ceil(it.qty)));
      const low = it.qty <= it.min;
      const color = low ? '#e53935' : this.wh.color;
      // posiciones objetivo en la bahía (cuadrícula 4×2×2)
      const target = (i) => {
        const cx = (i % 4) - 1.5;
        const cz = Math.floor(i / 4) % 2 ? 0.14 : -0.14;
        const cy = Math.floor(i / 8);
        return new THREE.Vector3(slot.x + cx * 0.33, slot.y + 0.13 + cy * 0.24, slot.z + cz);
      };
      while (list.length < want) {
        const mesh = new THREE.Mesh(this.geo, this.itemMat(color));
        mesh.castShadow = true;
        mesh.userData.itemId = it.id;
        if (this.wh.shape === 'sack') mesh.rotation.z = Math.PI / 2;
        const tpos = target(list.length);
        if (animate) {
          mesh.position.copy(this.doorPos);
          this.anim.push({ mesh, from: this.doorPos.clone(), to: tpos, t: 0, remove: false });
        } else mesh.position.copy(tpos);
        this.root.add(mesh);
        list.push(mesh);
      }
      while (list.length > want) {
        const mesh = list.pop();
        mesh.userData.itemId = null;
        if (animate) this.anim.push({ mesh, from: mesh.position.clone(), to: this.doorPos.clone(), t: 0, remove: true });
        else this.root.remove(mesh);
      }
      for (const m of list) if (!this.wh.shape || this.wh.shape !== 'box' || this.cold) m.material = this.itemMat(color);
      // etiqueta
      let label = this.labelMap.get(it.id);
      if (!label) {
        const el = document.createElement('div');
        el.className = 'wh-label';
        label = new CSS2DObject(el);
        this.labelMap.set(it.id, label);
        this.root.add(label);
      }
      label.position.set(slot.x, slot.y + LEVEL_H - 0.08, slot.z + slot.side * -0.36);
      label.element.className = 'wh-label' + (low ? ' low' : '');
      label.element.innerHTML = `<b>${escapeHtml(it.name)}</b><span>${it.qty} ${escapeHtml(it.unit)}${low ? ' · reponer' : ''}</span>`;
      label.element.onclick = () => this.onItemClick?.(it);
      label.userData.itemId = it.id;
    });
    // ítems eliminados
    for (const [id, list] of this.units) {
      if (seen.has(id)) continue;
      for (const m of list) this.root.remove(m);
      this.units.delete(id);
    }
    for (const [id, label] of this.labelMap) {
      if (seen.has(id)) continue;
      this.root.remove(label);
      label.element.remove();
      this.labelMap.delete(id);
    }
  }

  focusItem(itemId) {
    const list = this.units.get(itemId);
    const idx = this.items.findIndex((i) => i.id === itemId);
    const slot = this.slots[idx % this.slots.length];
    if (!slot) return;
    const target = new THREE.Vector3(slot.x, slot.y + 0.2, slot.z);
    this.controls.target.copy(target);
    this.camera.position.set(slot.x, slot.y + 0.9, slot.z + (slot.side > 0 ? -2.2 : 2.2) * -1);
    this.controls.update();
    if (list?.length) {
      const m = list[list.length - 1];
      this.anim.push({ mesh: m, pulse: true, t: 0 });
    }
  }

  _bind() {
    const dom = this.renderer.domElement;
    let down = null;
    dom.addEventListener('pointerdown', (e) => (down = { x: e.clientX, y: e.clientY }));
    dom.addEventListener('pointerup', (e) => {
      if (!down || Math.hypot(e.clientX - down.x, e.clientY - down.y) > 6) return;
      const rect = dom.getBoundingClientRect();
      const v = new THREE.Vector2(((e.clientX - rect.left) / rect.width) * 2 - 1, -((e.clientY - rect.top) / rect.height) * 2 + 1);
      this.raycaster.setFromCamera(v, this.camera);
      const hit = this.raycaster.intersectObjects(this.root.children, false).find((h) => h.object.userData.itemId);
      if (hit) {
        const it = this.items.find((i) => i.id === hit.object.userData.itemId);
        if (it) this.onItemClick?.(it);
      }
    });
  }

  _loop() {
    const now = performance.now();
    const dt = Math.min(0.1, (now - this._last) / 1000);
    this._last = now;
    for (const a of this.anim) {
      a.t = Math.min(1, a.t + dt / 0.8);
      if (a.pulse) {
        const s = 1 + Math.sin(a.t * Math.PI * 4) * 0.25 * (1 - a.t);
        a.mesh.scale.setScalar(s);
        continue;
      }
      const k = a.t < 0.5 ? 2 * a.t * a.t : 1 - (-2 * a.t + 2) ** 2 / 2;
      a.mesh.position.lerpVectors(a.from, a.to, k);
      a.mesh.position.y += Math.sin(k * Math.PI) * 0.6;
      if (a.t >= 1 && a.remove) this.root.remove(a.mesh);
    }
    this.anim = this.anim.filter((a) => a.t < 1);
    this.controls.update();
    this.renderer.render(this.scene, this.camera);
    this.labels.render(this.scene, this.camera);
  }

  resize() {
    const w = this.container.clientWidth;
    const h = this.container.clientHeight;
    if (!w || !h) return;
    this.renderer.setSize(w, h);
    this.labels.setSize(w, h);
    this.camera.aspect = w / h;
    this.camera.updateProjectionMatrix();
  }

  dispose() {
    this.renderer.setAnimationLoop(null);
    this.ro.disconnect();
    for (const label of this.labelMap.values()) label.element.remove();
    this.renderer.dispose();
    this.renderer.domElement.remove();
    this.labels.domElement.remove();
  }
}
