// Interior 3D de cada lugar con inventario: gavetas que se abren en la oficina, bandejas que salen
// de los estantes en la bodega, el EPP y el empaque, y pallets por finca en el cuarto frío.
// Cada cosa se dibuja según lo que es (frasco con su nivel, garrafa, bolsa, herramienta, canasta…)
// y cada movimiento se ve: lo que llega cae en su sitio, lo que se usa baja de nivel, lo que se
// daña tiembla y lo que se bota vuela a la caneca. Solo se redibuja cuando algo cambia.

import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js';
import { CSS2DRenderer, CSS2DObject } from 'three/addons/renderers/CSS2DRenderer.js';
import { mat, textTexture } from './materials.js';
import { buildLook, box, cyl } from './itemLooks.js';
import { palletMesh } from './crates.js';
import { itemsIn, levelOf, stockState, isLot, summarize } from '../prod/inventory.js';
import { fmt, escapeHtml } from '../core/state.js';

const easeOut = (t) => 1 - (1 - t) ** 3;
const easeIO = (t) => (t < 0.5 ? 4 * t * t * t : 1 - (-2 * t + 2) ** 3 / 2);
const back = (t) => 1 + 2.2 * (t - 1) ** 3 + 1.2 * (t - 1) ** 2;
const V = (x, y, z) => new THREE.Vector3(x, y, z);
const COLORS = { no: '#e53935', bajo: '#ffb300', ok: '#43a047' };

export class PlaceView {
  constructor(container, { place, inventory, drawer, quality = 'medium', onDrawer, onItem }) {
    Object.assign(this, { container, place, inventory, drawer, onDrawer, onItem });
    this.low = quality === 'low';
    this.slots = new Map(); // gaveta -> { group, tray, open, size, cam, target, label, items }
    this.cells = new Map(); // ítem -> { group, look, label }
    this.tweens = new Set();
    this.dirty = 3;
    const r = new THREE.WebGLRenderer({ antialias: !this.low, powerPreference: 'high-performance' });
    r.setPixelRatio(Math.min(window.devicePixelRatio || 1, this.low ? 1.25 : 2));
    r.toneMapping = THREE.ACESFilmicToneMapping;
    r.shadowMap.enabled = !this.low;
    r.shadowMap.type = THREE.PCFShadowMap;
    container.appendChild(r.domElement);
    r.domElement.style.touchAction = 'none';
    this.renderer = r;
    this.labels = new CSS2DRenderer();
    this.labels.domElement.className = 'label-layer';
    container.appendChild(this.labels.domElement);

    const cold = place.id === 'cuarto_frio';
    this.scene = new THREE.Scene();
    this.scene.background = new THREE.Color(cold ? '#c9dfeb' : '#1f272e');
    if (cold) this.scene.fog = new THREE.Fog('#d5e8f3', 5, 18);
    const pm = new THREE.PMREMGenerator(r);
    this.scene.environment = pm.fromScene(new RoomEnvironment(), 0.04).texture;
    this.scene.environmentIntensity = cold ? 0.38 : 0.5;
    pm.dispose();
    this.camera = new THREE.PerspectiveCamera(45, 1, 0.05, 60);
    this.scene.add(new THREE.HemisphereLight(cold ? '#e3f4ff' : '#fff8ee', '#6a665f', cold ? 0.85 : 0.95));
    const sun = new THREE.DirectionalLight(cold ? '#eef9ff' : '#fff3df', cold ? 1.3 : 1.6);
    sun.position.set(2.5, 5, 4);
    sun.castShadow = r.shadowMap.enabled;
    sun.shadow.mapSize.set(1024, 1024);
    Object.assign(sun.shadow.camera, { left: -4, right: 4, top: 4, bottom: -4, near: 0.5, far: 14 });
    sun.shadow.bias = -0.0006;
    sun.shadow.normalBias = 0.02;
    this.scene.add(sun);
    this.controls = new OrbitControls(this.camera, r.domElement);
    Object.assign(this.controls, { enableDamping: true, dampingFactor: 0.09, enablePan: false, minDistance: 0.6, maxDistance: cold ? 9 : 5, maxPolarAngle: Math.PI * 0.49, minPolarAngle: 0.15 });
    this.controls.addEventListener('change', () => (this.dirty = Math.max(this.dirty, 2)));
    this.root = new THREE.Group();
    this.scene.add(this.root);

    if (place.style === 'gavetas') this._cabinet();
    else if (place.style === 'pallets') this._coldRoom();
    else this._shelves();
    this._bin();
    this.resize();
    this._bind();
    const s = this.slots.get(drawer);
    this.camera.position.copy(s.cam).add(V(0, 0.5, 1.4));
    this.controls.target.copy(this.home || s.target);
    this.setDrawer(drawer, true);
    this._last = performance.now();
    r.setAnimationLoop(() => this._loop());
    this.ro = new ResizeObserver(() => this.resize());
    this.ro.observe(container);
  }

  // ---------------------------------------------------------------- Muebles
  _wall(color, floor, W = 7, H = 3.2) {
    const wall = new THREE.Mesh(new THREE.PlaneGeometry(W, H), mat(color, { rough: 0.95 }));
    wall.position.set(0, H / 2, -0.36);
    wall.receiveShadow = true;
    const fl = new THREE.Mesh(new THREE.PlaneGeometry(W, 6), mat(floor, { rough: 0.8 }));
    fl.rotation.x = -Math.PI / 2;
    fl.position.z = 2.4;
    fl.receiveShadow = true;
    this.root.add(wall, fl);
  }

  /** Mueble de oficina con gavetas: arriba las de uso diario, abajo las grandes. */
  _cabinet() {
    this._wall('#e8e4da', '#b9b2a4');
    const wood = mat('#b98a5a', { rough: 0.7 });
    const body = mat('#eceff1', { rough: 0.5 });
    const W = 2.08;
    const D = 0.62;
    const H = 1.08;
    // cuerpo hueco para ver las gavetas entrar y salir
    this.root.add(box(W, 0.04, D, body, 0, 0.1, 0), box(W, H, 0.02, body, 0, H / 2 + 0.08, -D / 2 + 0.01), box(0.03, H, D, body, -W / 2, H / 2 + 0.08, 0), box(0.03, H, D, body, W / 2, H / 2 + 0.08, 0), box(0.03, H, D, body, 0, H / 2 + 0.08, 0), box(W + 0.12, 0.05, D + 0.08, wood, 0, H + 0.11, 0.02));
    for (const sx of [-1, 1]) this.root.add(box(0.06, 0.09, 0.06, mat('#37474f'), sx * (W / 2 - 0.08), 0.045, 0.22));
    // sobre el mueble: el pHmetro y el refractómetro que se usan a diario
    this._deskTop(H + 0.135);
    const [a, b, c, d, e] = this.place.drawers;
    const front = (dr, x, y, h) => this._drawerSlot(dr, { x, y, h, w: W / 2 - 0.05, d: D - 0.08 });
    // izquierda: una mediana y una grande; derecha: mediana, mediana y pequeña
    front(a, -W / 4, 0.95, 0.42);
    front(c, -W / 4, 0.43, 0.61);
    front(b, W / 4, 0.95, 0.42);
    front(d, W / 4, 0.56, 0.35);
    front(e, W / 4, 0.25, 0.26);
    this.home = V(0, 0.75, 0.2);
  }

  _deskTop(y) {
    const g = new THREE.Group();
    const dark = mat('#263238', { rough: 0.5 });
    // pHmetro de mesa: base, pantalla y brazo con electrodo
    g.add(box(0.2, 0.04, 0.16, dark, -0.55, 0.02, 0), box(0.18, 0.1, 0.02, mat('#0b3d2e', { rough: 0.2, emissive: '#1de9b6' }), -0.55, 0.1, -0.04), cyl(0.008, 0.24, mat('#90a4ae'), -0.4, 0.12, -0.02), cyl(0.012, 0.14, mat('#80deea', { opacity: 0.7 }), -0.36, 0.13, 0.03), cyl(0.035, 0.07, mat('#e1f5fe', { opacity: 0.5 }), -0.36, 0.035, 0.03));
    // refractómetro y cuaderno de resultados
    const rf = cyl(0.018, 0.17, mat('#546e7a', { metal: 0.5, rough: 0.35 }), 0.15, 0.02, 0.06);
    rf.rotation.z = Math.PI / 2;
    g.add(rf, box(0.2, 0.012, 0.27, mat('#1565c0'), 0.6, 0.006, 0.02), box(0.18, 0.006, 0.25, mat('#fafafa'), 0.6, 0.015, 0.02));
    g.position.y = y;
    this.root.add(g);
  }

  _drawerSlot(dr, { x, y, h, w, d }) {
    const g = new THREE.Group();
    g.position.set(x, y, 0);
    const inner = mat('#cfd8dc', { rough: 0.7 });
    const face = mat(this.place.id === 'oficina' ? '#f5f1e8' : '#b0bec5', { rough: 0.55 }).clone();
    const fh = h - 0.03;
    g.add(box(w, 0.015, d, inner, 0, -h / 2 + 0.02, 0), box(0.012, h * 0.55, d, inner, -w / 2, -h / 2 + 0.02 + (h * 0.55) / 2, 0), box(0.012, h * 0.55, d, inner, w / 2, -h / 2 + 0.02 + (h * 0.55) / 2, 0), box(w, h * 0.55, 0.012, inner, 0, -h / 2 + 0.02 + (h * 0.55) / 2, -d / 2));
    const f = box(w + 0.02, fh, 0.025, face, 0, 0, d / 2 + 0.03);
    f.userData.drawer = dr.id;
    const handle = box(w * 0.32, 0.018, 0.03, mat('#607d8b', { metal: 0.7, rough: 0.3 }), 0, -fh * 0.2, d / 2 + 0.06);
    const plate = new THREE.Mesh(new THREE.PlaneGeometry(w * 0.62, w * 0.62 * 0.16), new THREE.MeshBasicMaterial({ map: textTexture(dr.short, { bg: '#ffffff', fg: '#263238', w: 512, h: 82, font: 'bold 50px system-ui, sans-serif' }), toneMapped: false }));
    plate.position.set(0, fh * 0.18, d / 2 + 0.0445);
    g.add(f, handle, plate);
    this.root.add(g);
    const items = new THREE.Group();
    items.position.set(0, -h / 2 + 0.03, 0);
    g.add(items);
    this._addSlot(dr, { group: g, moving: g, travel: d * 0.92, face, items, maxH: Math.min(0.3, h * 0.62), size: { w: w - 0.06, d: d - 0.06 }, cam: V(x * 0.85, y + 1.2, 1.3), target: V(x, y - 0.05, d * 0.86), dotAt: V(w / 2 - 0.09, fh * 0.18, d / 2 + 0.046) });
  }

  /** Estantería: cada gaveta es un nivel; el que se abre avanza hacia adelante. */
  _shelves() {
    const n = this.place.drawers.length;
    const cols = n > 3 ? 2 : 1;
    const rows = Math.ceil(n / cols);
    this._wall(this.place.id === 'bodega' ? '#d5cfc3' : '#dfe5e8', '#9e9a90');
    const W = 1.36;
    const D = 0.52;
    const LH = 0.62;
    const metal = mat('#90a4ae', { metal: 0.6, rough: 0.35 });
    const H = rows * LH + 0.25;
    for (let c = 0; c < cols; c++) {
      const cx = (c - (cols - 1) / 2) * (W + 0.1);
      for (const [sx, sz] of [[-1, -1], [1, -1], [-1, 1], [1, 1]]) this.root.add(box(0.035, H, 0.035, metal, cx + (sx * W) / 2, H / 2, (sz * D) / 2));
      this.root.add(box(W, 0.02, D, metal, cx, H - 0.02, 0));
    }
    this.place.drawers.forEach((dr, i) => {
      const c = i % cols;
      const rr = Math.floor(i / cols);
      const x = (c - (cols - 1) / 2) * (W + 0.1);
      const y = 0.16 + (rows - 1 - rr) * LH;
      const g = new THREE.Group();
      g.position.set(x, y, 0);
      const face = mat('#eceff1', { rough: 0.6 }).clone();
      const tray = box(W - 0.05, 0.025, D, mat('#b0bec5', { metal: 0.4, rough: 0.5 }), 0, 0, 0);
      const lip = box(W - 0.05, 0.075, 0.02, face, 0, 0.02, D / 2 + 0.01);
      tray.userData.drawer = dr.id;
      lip.userData.drawer = dr.id;
      const plate = new THREE.Mesh(new THREE.PlaneGeometry(0.46, 0.066), new THREE.MeshBasicMaterial({ map: textTexture(dr.short, { bg: '#ffffff', fg: '#263238', w: 512, h: 74, font: 'bold 46px system-ui, sans-serif' }), toneMapped: false }));
      plate.position.set(-W / 2 + 0.3, 0.02, D / 2 + 0.022);
      g.add(tray, lip, plate);
      this.root.add(g);
      const items = new THREE.Group();
      items.position.y = 0.014;
      g.add(items);
      this._addSlot(dr, { group: g, moving: g, travel: 0.3, face, items, maxH: 0.42, size: { w: W - 0.14, d: D - 0.08 }, cam: V(x * 0.94, y + 0.78, 1.58), target: V(x, y + 0.1, 0.3), dotAt: V(W / 2 - 0.11, 0.02, D / 2 + 0.024) });
    });
    this.home = V(0, H * 0.5, 0);
  }

  /** Cuarto frío: panel blanco, difusor, un pallet por finca y un estante para lo demás. */
  _coldRoom() {
    const panel = mat('#f4f8fa', { rough: 0.45, metal: 0.1 });
    const seam = mat('#cfdbe2', { rough: 0.6 });
    const W = 5.2;
    const D = 4.2;
    const H = 2.7;
    const fl = new THREE.Mesh(new THREE.PlaneGeometry(W, D), mat('#b7c4cb', { rough: 0.6 }));
    fl.rotation.x = -Math.PI / 2;
    fl.receiveShadow = true;
    this.root.add(fl, box(W, H, 0.08, panel, 0, H / 2, -D / 2), box(0.08, H, D, panel, -W / 2, H / 2, 0), box(0.08, H, D, panel, W / 2, H / 2, 0));
    for (let i = -2; i <= 2; i++) this.root.add(box(0.012, H, 0.01, seam, i * 1.03, H / 2, -D / 2 + 0.046));
    // difusor con dos ventiladores
    const ev = new THREE.Group();
    ev.add(box(1.5, 0.42, 0.4, mat('#eceff1', { metal: 0.3, rough: 0.4 }), 0, 0, 0));
    this.fans = [];
    for (const sx of [-0.38, 0.38]) {
      ev.add(cyl(0.17, 0.02, mat('#37474f'), sx, 0, 0.2, true));
      const fan = new THREE.Group();
      for (let k = 0; k < 4; k++) {
        const bl = box(0.05, 0.14, 0.008, mat('#90a4ae'), 0, 0.07, 0);
        const piv = new THREE.Group();
        piv.rotation.z = (k * Math.PI) / 2;
        piv.add(bl);
        fan.add(piv);
      }
      fan.position.set(sx, 0, 0.216);
      ev.add(fan);
      this.fans.push(fan);
    }
    ev.position.set(0, 2.32, -D / 2 + 0.26);
    this.root.add(ev);
    const [crates, other] = this.place.drawers;
    const g = new THREE.Group();
    this.root.add(g);
    const items = new THREE.Group();
    g.add(items);
    this._addSlot(crates, { group: g, moving: null, travel: 0, face: null, items, size: { w: W, d: D }, cam: V(0.35, 2.05, 4.1), target: V(0, 0.8, -0.5), labelAt: null, crates: true });
    // estante lateral
    const sg = new THREE.Group();
    sg.position.set(W / 2 - 0.36, 0.95, 0.75);
    sg.rotation.y = -Math.PI / 2;
    const steel = mat('#b0bec5', { metal: 0.6, rough: 0.35 });
    const tray = box(1.3, 0.025, 0.46, steel, 0, 0, 0);
    tray.userData.drawer = other.id;
    for (const [sx, sz] of [[-1, -1], [1, -1], [-1, 1], [1, 1]]) sg.add(box(0.03, 1.5, 0.03, steel, sx * 0.65, -0.2, sz * 0.23));
    sg.add(tray);
    this.root.add(sg);
    const oi = new THREE.Group();
    oi.position.y = 0.014;
    sg.add(oi);
    this._addSlot(other, { group: sg, moving: null, travel: 0, face: null, items: oi, size: { w: 1.2, d: 0.42 }, cam: V(0.55, 1.75, 1.2), target: V(W / 2 - 0.4, 1.05, 0.75), labelAt: V(0, 0.55, 0) });
    this.home = V(0, 0.6, 0);
  }

  _addSlot(dr, s) {
    const slot = { ...s, id: dr.id, def: dr, open: 0, z0: s.moving?.position.z || 0 };
    if (s.labelAt) {
      const el = document.createElement('button');
      el.className = 'slot-chip';
      el.onclick = () => this.onDrawer?.(dr.id);
      slot.chip = new CSS2DObject(el);
      slot.chip.position.copy(s.labelAt);
      s.group.add(slot.chip);
    }
    if (s.dotAt) {
      // punto de color en el frente: ámbar si algo se acaba, rojo si falta o está vencido
      slot.dot = new THREE.Mesh(new THREE.CircleGeometry(0.026, 24), new THREE.MeshBasicMaterial({ color: '#ffb300', toneMapped: false }));
      slot.dot.position.copy(s.dotAt);
      s.group.add(slot.dot);
    }
    this.slots.set(dr.id, slot);
    this._chip(slot);
  }

  _chip(slot) {
    const s = summarize(itemsIn(this.inventory, slot.id));
    if (slot.dot) {
      slot.dot.visible = s.alerts > 0;
      slot.dot.material.color.set(s.no || s.vence ? '#e53935' : '#ffb300');
    }
    if (!slot.chip) return;
    slot.chip.element.innerHTML = `${slot.def.icon} ${escapeHtml(slot.def.short)}${s.alerts ? ` <em class="${s.no || s.vence ? 'bad' : ''}">${s.alerts}</em>` : ''}`;
    slot.chip.element.setAttribute('aria-label', `Abrir ${slot.def.name}`);
  }

  _bin() {
    const g = new THREE.Group();
    const cold = this.place.id === 'cuarto_frio';
    g.add(cyl(0.15, 0.4, mat('#455a64', { rough: 0.6 }), 0, 0.2, 0), cyl(0.16, 0.03, mat('#e53935', { rough: 0.5 }), 0, 0.41, 0));
    g.position.copy(cold ? V(-2.2, 0, 1.5) : V(this.place.drawers.length > 3 ? 1.75 : 1.15, 0, 0.35));
    this.root.add(g);
    this.bin = g;
  }

  // ---------------------------------------------------------------- Contenido
  /** Dibuja lo que hay en una gaveta, repartido en casillas. */
  _fill(slot) {
    for (const [id, c] of this.cells) {
      if (c.slot !== slot.id) continue;
      slot.items.remove(c.group);
      this._disposeCell(c);
      this.cells.delete(id);
    }
    if (slot.crates) return this._fillPallets(slot);
    const items = itemsIn(this.inventory, slot.id);
    if (!items.length) return;
    const { w, d } = slot.size;
    const cols = Math.max(1, Math.min(items.length, Math.round(Math.sqrt((items.length * w) / d) * 0.82) || 1));
    const rows = Math.ceil(items.length / cols);
    const cw = w / cols;
    const cd = d / rows;
    items.forEach((it, i) => {
      const r = Math.floor(i / cols);
      const inRow = Math.min(cols, items.length - r * cols);
      const g = new THREE.Group();
      g.position.set((i % cols - (inRow - 1) / 2) * cw, 0, (r - (rows - 1) / 2) * cd);
      slot.items.add(g);
      const look = buildLook(it, { w: Math.min(0.66, cw * 0.86), d: Math.min(0.46, cd * 0.86), maxH: slot.maxH || 0.4, level: it.unit === 'mL' || it.unit === 'L' || it.unit === 'gal' || it.unit === 'g' || it.unit === 'kg' ? levelOf(it).pct : 1 });
      g.add(look.group);
      this._tag(g, it);
      this.cells.set(it.id, { group: g, look, slot: slot.id, label: this._label(g, it, look.h + 0.03) });
    });
  }

  /** Un pallet por lote de finca, con las canastas apiladas y su cintillo. */
  _fillPallets(slot) {
    const lots = itemsIn(this.inventory, slot.id);
    const all = lots.map((it) => ({ it, pallets: Math.max(1, Math.ceil(it.qty / 20)) }));
    const spots = [];
    // al fondo cuatro pallets; adelante tres, para dejar libre el estante
    for (let r = 0; r < 3; r++) for (let c = 0; c < (r ? 3 : 4); c++) spots.push([-1.9 + c * 1.27, -1.5 + r * 1.12]);
    if (!all.length) {
      // sin canastas anotadas se ven los pallets listos para recibir
      const g = new THREE.Group();
      for (const [x, z] of spots.slice(0, 3)) {
        const p = palletMesh();
        p.position.set(x, 0, z);
        g.add(p);
      }
      slot.items.add(g);
      this.cells.set('_vacio', { group: g, look: null, slot: slot.id, label: { visible: false, element: document.createElement('i') } });
    }
    let k = 0;
    for (const { it, pallets } of all) {
      const g = new THREE.Group();
      slot.items.add(g);
      let left = it.unit === 'canastas' ? it.qty : 0;
      let first = null;
      for (let p = 0; p < pallets && k < spots.length; p++, k++) {
        const [x, z] = spots[k];
        first ||= [x, z];
        const n = Math.min(20, left);
        left -= n;
        const look = buildLook({ ...it, qty: n }, { pallet: true });
        look.group.position.set(x, 0, z);
        g.add(look.group);
      }
      this._tag(g, it);
      if (!first) continue;
      const lab = this._label(g, it, 0);
      const levels = Math.ceil(Math.min(20, it.qty) / 4);
      lab.position.set(first[0], 0.24 + levels * 0.31, first[1]);
      this.cells.set(it.id, { group: g, look: null, slot: slot.id, label: lab, at: V(first[0], 0.5, first[1]) });
    }
  }

  _tag(g, it) {
    g.traverse((m) => m.isMesh && (m.userData.item = it.id));
  }

  _label(g, it, y) {
    const el = document.createElement('button');
    const st = isLot(it) ? 'ok' : stockState(it);
    el.className = `item-chip st-${st}`;
    const name = it.name.length > 26 ? `${it.name.slice(0, 24)}…` : it.name;
    el.innerHTML = `<b>${fmt(it.qty, it.qty % 1 ? 1 : 0)} ${escapeHtml(it.unit)}</b><span>${escapeHtml(name)}</span>`;
    el.style.setProperty('--sc', it.tie || COLORS[st]);
    el.onclick = () => this.onItem?.(it.id);
    const l = new CSS2DObject(el);
    l.position.y = y;
    l.center.set(0.5, 1);
    g.add(l);
    return l;
  }

  _disposeCell(c) {
    c.group.traverse((m) => {
      if (m.isCSS2DObject) m.element.remove();
      if (m.isInstancedMesh) m.dispose();
      if (m.userData.own) m.geometry?.dispose();
    });
  }

  // ---------------------------------------------------------------- Abrir, enfocar y actualizar
  setDrawer(id, first = false) {
    const next = this.slots.get(id);
    if (!next) return;
    const prev = this.slots.get(this.drawer);
    this.drawer = id;
    for (const s of this.slots.values()) {
      const target = s === next ? 1 : 0;
      if (s.chip) s.chip.element.classList.toggle('on', s === next);
      if (s.face) s.face.emissive.set(s === next ? this.place.color : '#000000').multiplyScalar(s === next ? 0.12 : 0);
      if (s === next) this._fill(s);
      if (s.moving && (first || s.open !== target)) {
        const from = s.open;
        this._tween(first ? 0.75 : 0.5, (k) => {
          s.open = from + (target - from) * easeOut(k);
          s.moving.position.z = s.z0 + s.open * s.travel;
        }, () => target === 0 && this.drawer !== s.id && this._clear(s), first ? 0.25 : target ? 0.12 : 0);
      } else if (prev === s && s !== next && !s.moving && !s.crates) this._showLabels(s, false);
      this._showLabels(s, s === next);
    }
    this._cam(next.cam, next.target, first ? 1.0 : 0.65);
  }

  _showLabels(slot, on) {
    for (const c of this.cells.values()) if (c.slot === slot.id) c.label.visible = on;
    this.dirty = 2;
  }

  _clear(slot) {
    for (const [id, c] of [...this.cells]) {
      if (c.slot !== slot.id) continue;
      slot.items.remove(c.group);
      this._disposeCell(c);
      this.cells.delete(id);
    }
  }

  /** Acerca la cámara a una cosa y la resalta. */
  focusItem(id) {
    const c = this.cells.get(id);
    for (const [k, x] of this.cells) x.label.element.classList.toggle('sel', k === id);
    if (!c) return;
    const s = this.slots.get(c.slot);
    // con la gaveta aún abriéndose se calcula dónde quedará
    const p = c.at ? c.at.clone() : c.group.getWorldPosition(V(0, 0, 0));
    if (s.moving) p.z += (1 - s.open) * s.travel;
    const dir = s.cam.clone().sub(s.target);
    this._cam(p.clone().add(dir.multiplyScalar(0.68)), p, 0.55);
    if (!c.at) this._pulse(c.group);
  }

  _pulse(g) {
    this._tween(0.5, (k) => g.scale.setScalar(1 + Math.sin(k * Math.PI) * 0.14), () => g.scale.setScalar(1));
  }

  /** Refleja un movimiento del inventario con su animación. change = { item, reason, delta } */
  sync({ item = null, reason = '', delta = 0 } = {}) {
    const slot = this.slots.get(this.drawer);
    const old = item && this.cells.get(item.id);
    const fromLevel = old?.look?.level;
    // copia de una unidad para la animación de lo que sale
    let ghost = null;
    if (item && !slot.crates && delta < 0 && old) {
      const src = old.look.unit?.();
      if (src) {
        old.group.getWorldPosition(src.position);
        ghost = src;
      }
    }
    this._fill(slot);
    for (const s of this.slots.values()) this._chip(s);
    const c = item && this.cells.get(item.id);
    if (c && !slot.crates) {
      if (c.look.setLevel && fromLevel != null) {
        const to = c.look.level;
        c.look.setLevel(fromLevel);
        this._tween(0.8, (k) => c.look.setLevel(fromLevel + (to - fromLevel) * easeIO(k)));
      }
      if (delta > 0 || reason === 'nuevo') {
        const y = c.look.group.position.y;
        this._tween(0.55, (k) => (c.look.group.position.y = y + (1 - back(k)) * 0.45));
        this._ring(c.group, '#69f0ae');
      } else if (reason === 'conteo') this._ring(c.group, '#ce93d8');
      else if (reason === 'dano') {
        this._tween(0.6, (k) => (c.look.group.rotation.z = Math.sin(k * 38) * 0.12 * (1 - k)), () => (c.look.group.rotation.z = 0));
        this._ring(c.group, '#ff8f00');
      } else if (delta < 0) this._ring(c.group, '#4fc3f7');
    } else if (c && slot.crates) {
      if (delta > 0) this._tween(0.6, (k) => (c.group.position.y = (1 - back(k)) * 0.7));
      else this._pulse(c.group);
    }
    if (ghost && ['dano', 'descarte'].includes(reason)) this._toBin(ghost);
    else if (ghost && delta < 0) this._lift(ghost);
    this.dirty = 3;
  }

  _ring(g, color) {
    const m = new THREE.Mesh(new THREE.RingGeometry(0.07, 0.085, 40), new THREE.MeshBasicMaterial({ color, transparent: true, side: THREE.DoubleSide, depthWrite: false }));
    m.rotation.x = -Math.PI / 2;
    m.position.y = 0.012;
    g.add(m);
    this._tween(0.8, (k) => {
      m.scale.setScalar(1 + k * 1.8);
      m.material.opacity = 1 - k;
    }, () => {
      g.remove(m);
      m.geometry.dispose();
      m.material.dispose();
    });
  }

  /** Lo que se bota o se daña hace un arco hasta la caneca. */
  _toBin(ghost) {
    this.scene.add(ghost);
    const a = ghost.position.clone();
    const b = this.bin.position.clone().setY(0.42);
    this._tween(0.95, (k) => {
      ghost.position.lerpVectors(a, b, k);
      ghost.position.y = a.y + (b.y - a.y) * k + Math.sin(k * Math.PI) * 0.55;
      ghost.rotation.set(k * 5, k * 3, 0);
      ghost.scale.setScalar(1 - k * 0.35);
    }, () => {
      this.scene.remove(ghost);
      this._tween(0.35, (k) => (this.bin.scale.y = 1 + Math.sin(k * Math.PI) * 0.12), () => (this.bin.scale.y = 1));
    });
  }

  _lift(ghost) {
    this.scene.add(ghost);
    const y = ghost.position.y;
    this._tween(0.55, (k) => {
      ghost.position.y = y + easeOut(k) * 0.35;
      ghost.scale.setScalar(1 - k * 0.85);
    }, () => this.scene.remove(ghost));
  }

  // ---------------------------------------------------------------- Cámara y ciclo
  _cam(pos, target, dur) {
    this._camTween && this.tweens.delete(this._camTween);
    const p0 = this.camera.position.clone();
    const t0 = this.controls.target.clone();
    // en pantallas verticales hay que alejarse para que quepa el ancho de la gaveta
    const k0 = Math.max(1, 1.15 / Math.max(0.35, this.camera.aspect));
    const goal = target.clone().add(pos.clone().sub(target).multiplyScalar(Math.min(1.75, k0)));
    this._camTween = this._tween(dur, (k) => {
      const e = easeIO(k);
      this.camera.position.lerpVectors(p0, goal, e);
      this.controls.target.lerpVectors(t0, target, e);
    });
  }

  _tween(duration, step, done = null, delay = 0) {
    const tw = { t: -delay, duration, step, done };
    this.tweens.add(tw);
    return tw;
  }

  _bind() {
    const ray = new THREE.Raycaster();
    let down = null;
    const dom = this.renderer.domElement;
    dom.addEventListener('pointerdown', (e) => {
      down = [e.clientX, e.clientY];
      if (this._camTween) this.tweens.delete(this._camTween);
    });
    dom.addEventListener('pointerup', (e) => {
      if (!down || Math.hypot(e.clientX - down[0], e.clientY - down[1]) > 8) return;
      const r = dom.getBoundingClientRect();
      ray.setFromCamera(new THREE.Vector2(((e.clientX - r.left) / r.width) * 2 - 1, -((e.clientY - r.top) / r.height) * 2 + 1), this.camera);
      for (const h of ray.intersectObjects(this.root.children, true)) {
        const u = h.object.userData;
        if (u.item) return this.onItem?.(u.item);
        if (u.drawer) return u.drawer !== this.drawer && this.onDrawer?.(u.drawer);
      }
    });
  }

  _loop() {
    const now = performance.now();
    const dt = Math.min(0.05, (now - this._last) / 1000);
    this._last = now;
    for (const tw of [...this.tweens]) {
      tw.t += dt;
      if (tw.t < 0) continue;
      const k = Math.min(1, tw.t / tw.duration);
      tw.step(k);
      if (k >= 1) {
        this.tweens.delete(tw);
        if (tw === this._camTween) this._camTween = null;
        tw.done?.();
      }
      this.dirty = 2;
    }
    this.controls.update();
    // los ventiladores del cuarto frío giran siempre, a menos cuadros en equipos modestos
    if (this.fans) {
      this._fanT = (this._fanT || 0) + dt;
      if (this._fanT > (this.low ? 0.066 : 0.033)) {
        for (const f of this.fans) f.rotation.z -= this._fanT * 9;
        this._fanT = 0;
        this.dirty = Math.max(this.dirty, 1);
      }
    }
    if (this.dirty <= 0) return;
    this.dirty -= 1;
    this.renderer.render(this.scene, this.camera);
    this._declutter();
    this.labels.render(this.scene, this.camera);
    this.frames = (this.frames || 0) + 1;
  }

  /** Sube los rótulos que se taparían entre sí (los de adelante quedan abajo). */
  _declutter() {
    const W = this.container.clientWidth;
    const H = this.container.clientHeight;
    const v = this._pv || (this._pv = V(0, 0, 0));
    const list = [];
    for (const c of this.cells.values()) {
      const l = c.label;
      if (!l.visible || !l.isObject3D) continue;
      const sel = l.element.classList.contains('sel');
      // el tamaño se mide una vez (y otra si cambia al seleccionarlo)
      if (!l._w || l._sel !== sel) Object.assign(l, { _w: l.element.offsetWidth, _h: l.element.offsetHeight, _sel: sel });
      if (!l._w) {
        this.dirty = 2;
        continue;
      }
      l.getWorldPosition(v).project(this.camera);
      list.push({ l, x: ((v.x + 1) / 2) * W, y: ((1 - v.y) / 2) * H });
    }
    list.sort((a, b) => b.y - a.y);
    const placed = [];
    for (const e of list) {
      const { _w: w, _h: h } = e.l;
      let y = e.y;
      for (let n = 0; n < 12; n++) {
        const hit = placed.find((q) => Math.abs(q.x - e.x) < (q.w + w) / 2 + 2 && y > q.y - q.h - 1 && y - h < q.y + 1);
        if (!hit) break;
        y = hit.y - hit.h - 2;
      }
      placed.push({ x: e.x, y, w, h });
      e.l.center.y = 1 + (e.y - y) / h;
    }
  }

  resize() {
    const w = this.container.clientWidth;
    const h = this.container.clientHeight;
    if (!w || !h) return;
    this.renderer.setSize(w, h);
    this.labels.setSize(w, h);
    this.camera.aspect = w / h;
    this.camera.updateProjectionMatrix();
    this.dirty = 3;
  }

  dispose() {
    this.renderer.setAnimationLoop(null);
    this.ro?.disconnect();
    this.controls.dispose();
    const shared = new Set();
    this.scene.traverse((m) => {
      if (m.isCSS2DObject) m.element.remove();
      if (m.geometry && !shared.has(m.geometry)) {
        shared.add(m.geometry);
        m.geometry.dispose();
      }
      if (m.isMesh && m.material?.map && m.material.isMeshBasicMaterial) m.material.map.dispose();
    });
    this.scene.environment?.dispose();
    this.renderer.dispose();
    this.renderer.forceContextLoss();
    this.renderer.domElement.remove();
    this.labels.domElement.remove();
  }
}
