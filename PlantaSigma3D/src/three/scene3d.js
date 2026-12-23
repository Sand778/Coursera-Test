// Visor 3D principal: escena, iluminación, piso, muros, equipos, zonas, flujo, marcadores,
// etiquetas, transiciones animadas, comparación lado a lado y calidad adaptativa.

import * as THREE from 'three';
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js';
import { CSS2DRenderer, CSS2DObject } from 'three/addons/renderers/CSS2DRenderer.js';
import { buildModel, disposeModel } from './models.js';
import { concreteTexture, mat, iconTexture } from './materials.js';
import { getType } from '../core/catalog.js';
import { buildArchitecture, hitsWall, tileFloorTexture } from './architecture.js';

export const QUALITY = {
  low: { pixelRatio: 1, shadows: false, shadowSize: 0, detail: 'low', antialias: false, env: false, maxWorkers: 12 },
  medium: { pixelRatio: 1.25, shadows: true, shadowSize: 1024, detail: 'medium', antialias: true, env: true, maxWorkers: 24 },
  high: { pixelRatio: 1.5, shadows: true, shadowSize: 2048, detail: 'high', antialias: true, env: true, maxWorkers: 40 },
  ultra: { pixelRatio: 2, shadows: true, shadowSize: 4096, detail: 'high', antialias: true, env: true, maxWorkers: 60 }
};

const ease = (t) => (t < 0.5 ? 4 * t * t * t : 1 - (-2 * t + 2) ** 3 / 2);

// Qué rótulo gana cuando dos se enciman
const LABEL_PRIORITY = [['scale-tag', 9], ['place-chip', 8], ['obj-label', 6], ['dock-label', 5], ['redtag', 4], ['sign-label', 3], ['room-label', 2], ['zone-label', 1]];

export class Viewer {
  constructor(container, { quality = 'medium', isMobile = false } = {}) {
    this.container = container;
    this.isMobile = isMobile;
    this.qualityName = quality;
    this.q = QUALITY[quality] || QUALITY.medium;
    this.updaters = new Set();
    this.objects = new Map(); // id -> { group, data, sig }
    this.transitions = [];
    this.markers = [];
    this.site = null;
    this.compare = null;
    this._last = performance.now();
    this._elapsed = 0;
    this.fps = 60;
    this._frames = 0;
    this._fpsTime = 0;
    this.autoQuality = true;
    this.labelsVisible = false;
    this.wallCut = true;
    this.cutPlane = new THREE.Plane(new THREE.Vector3(0, -1, 0), 1.3);
    this.arch = null;
    this.wallColliders = null;
    this._init();
  }

  _init() {
    const r = new THREE.WebGLRenderer({ antialias: this.q.antialias, powerPreference: 'high-performance', preserveDrawingBuffer: false, alpha: false });
    r.setPixelRatio(Math.min(window.devicePixelRatio || 1, this.q.pixelRatio));
    r.setSize(this.container.clientWidth, this.container.clientHeight);
    r.toneMapping = THREE.ACESFilmicToneMapping;
    r.toneMappingExposure = 1.05;
    r.shadowMap.enabled = this.q.shadows;
    r.shadowMap.type = THREE.PCFShadowMap;
    r.setScissorTest(false);
    r.localClippingEnabled = true;
    this.container.appendChild(r.domElement);
    r.domElement.style.touchAction = 'none';
    this.renderer = r;

    const lr = new CSS2DRenderer();
    lr.setSize(this.container.clientWidth, this.container.clientHeight);
    lr.domElement.className = 'label-layer';
    this.container.appendChild(lr.domElement);
    this.labelRenderer = lr;

    this.scene = new THREE.Scene();
    this.scene.background = new THREE.Color('#1a2129');
    this.scene.fog = new THREE.Fog('#1a2129', 90, 220);
    this.camera = new THREE.PerspectiveCamera(55, this.container.clientWidth / this.container.clientHeight, 0.1, 500);
    this.camera.position.set(-10, 30, 45);

    this.hemi = new THREE.HemisphereLight('#e8f1ff', '#4b4236', 1.1);
    this.scene.add(this.hemi);
    this.sun = new THREE.DirectionalLight('#fff6e5', 2.2);
    this.sun.position.set(30, 50, 20);
    this.sun.castShadow = this.q.shadows;
    if (this.q.shadows) {
      this.sun.shadow.mapSize.set(this.q.shadowSize, this.q.shadowSize);
      this.sun.shadow.bias = -0.0004;
      this.sun.shadow.normalBias = 0.03;
    }
    this.scene.add(this.sun);
    this.scene.add(this.sun.target);
    if (this.q.env) this._setEnv();

    this.root = new THREE.Group();
    this.scene.add(this.root);
    this.siteGroup = new THREE.Group();
    this.zoneGroup = new THREE.Group();
    this.flowGroup = new THREE.Group();
    this.markerGroup = new THREE.Group();
    this.moveGroup = new THREE.Group();
    this.objGroup = new THREE.Group();
    this.extraGroup = new THREE.Group();
    this.root.add(this.siteGroup, this.zoneGroup, this.flowGroup, this.objGroup, this.markerGroup, this.moveGroup, this.extraGroup);

    // Selección
    this.selBox = new THREE.LineSegments(new THREE.EdgesGeometry(new THREE.BoxGeometry(1, 1, 1)), new THREE.LineBasicMaterial({ color: '#00e5ff', depthTest: false, transparent: true }));
    this.selBox.renderOrder = 10;
    this.selBox.visible = false;
    this.root.add(this.selBox);
    this.hoverBox = new THREE.LineSegments(new THREE.EdgesGeometry(new THREE.BoxGeometry(1, 1, 1)), new THREE.LineBasicMaterial({ color: '#ffffff', transparent: true, opacity: 0.5, depthTest: false }));
    this.hoverBox.visible = false;
    this.root.add(this.hoverBox);

    this.raycaster = new THREE.Raycaster();
    this.ro = new ResizeObserver(() => this.resize());
    this.ro.observe(this.container);
    this._loop = this._loop.bind(this);
    this.renderer.setAnimationLoop(this._loop);
  }

  _setEnv() {
    const pm = new THREE.PMREMGenerator(this.renderer);
    this.scene.environment = pm.fromScene(new RoomEnvironment(), 0.04).texture;
    this.scene.environmentIntensity = 0.45;
    pm.dispose();
  }

  setQuality(name) {
    if (!QUALITY[name] || name === this.qualityName) return;
    const prevDetail = this.q.detail;
    this.qualityName = name;
    this.q = QUALITY[name];
    this.renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, this.q.pixelRatio));
    this.renderer.shadowMap.enabled = this.q.shadows;
    this.sun.castShadow = this.q.shadows;
    if (this.q.shadows) {
      this.sun.shadow.mapSize.set(this.q.shadowSize, this.q.shadowSize);
      this.sun.shadow.map?.dispose();
      this.sun.shadow.map = null;
    }
    if (this.q.env && !this.scene.environment) this._setEnv();
    if (!this.q.env) this.scene.environment = null;
    this.scene.traverse((m) => {
      if (m.material) m.material.needsUpdate = true;
    });
    if (prevDetail !== this.q.detail) {
      const data = [...this.objects.values()].map((e) => e.data);
      this.clearObjects();
      this.setObjects(data);
    }
    this.resize();
  }

  resize() {
    const w = this.container.clientWidth;
    const h = this.container.clientHeight;
    if (!w || !h) return;
    this.renderer.setSize(w, h);
    // al comparar, los rótulos son de la mitad derecha (la planta que se está viendo)
    this.labelRenderer.setSize(this.compare ? w / 2 : w, h);
    this.labelRenderer.domElement.style.left = this.compare ? '50%' : '0';
    this.camera.aspect = (this.compare ? w / 2 : w) / h;
    this.camera.updateProjectionMatrix();
  }

  onUpdate(fn) {
    this.updaters.add(fn);
    return () => this.updaters.delete(fn);
  }

  _loop() {
    const now = performance.now();
    const dt = Math.min(0.1, (now - this._last) / 1000);
    this._last = now;
    this._elapsed += dt;
    const t = this._elapsed;
    for (const fn of this.updaters) fn(dt, t);
    this._runTransitions(dt);
    this._animateMarkers(t);
    this._fadeWalls();
    const w = this.container.clientWidth;
    const h = this.container.clientHeight;
    if (this.compare) {
      const r = this.renderer;
      r.setScissorTest(true);
      // izquierda: comparación
      this.objGroup.visible = false;
      this.compare.group.visible = true;
      r.setViewport(0, 0, w / 2, h);
      r.setScissor(0, 0, w / 2, h);
      r.render(this.scene, this.camera);
      this.objGroup.visible = true;
      this.compare.group.visible = false;
      r.setViewport(w / 2, 0, w / 2, h);
      r.setScissor(w / 2, 0, w / 2, h);
      r.render(this.scene, this.camera);
      r.setScissorTest(false);
    } else {
      this.renderer.setViewport(0, 0, w, h);
      this.renderer.render(this.scene, this.camera);
    }
    this.labelRenderer.render(this.scene, this.camera);
    if (t - (this._declT || 0) > 0.18) {
      this._declT = t;
      this._declutter();
    }
    // FPS / calidad adaptativa
    this._frames++;
    this._fpsTime += dt;
    if (this._fpsTime >= 2) {
      this.fps = this._frames / this._fpsTime;
      this._frames = 0;
      this._fpsTime = 0;
      if (this.autoQuality && this.onFps) this.onFps(this.fps);
    }
  }

  // ---------------- Terreno ----------------
  setSite(site) {
    this.site = site;
    for (const c of [...this.siteGroup.children]) {
      this.siteGroup.remove(c);
      c.traverse?.((m) => m.geometry?.dispose());
    }
    const W = site.width;
    const D = site.depth;
    const H = site.height || 6;
    // terreno exterior
    const ground = new THREE.Mesh(new THREE.PlaneGeometry(W + 80, D + 80), mat('#3d4a3a', { rough: 1 }));
    ground.rotation.x = -Math.PI / 2;
    ground.position.set(W / 2, -0.02, D / 2);
    ground.receiveShadow = true;
    this.siteGroup.add(ground);
    // piso: cerámica (plantas reales) o concreto pulido
    let tex;
    if (site.floor === 'tile') tex = tileFloorTexture(W, D);
    else {
      tex = concreteTexture().clone();
      tex.needsUpdate = true;
      tex.repeat.set(W / 4, D / 4);
    }
    const floor = new THREE.Mesh(new THREE.PlaneGeometry(W, D), new THREE.MeshStandardMaterial({ map: tex, roughness: 0.75, metalness: 0.05 }));
    floor.rotation.x = -Math.PI / 2;
    floor.position.set(W / 2, 0, D / 2);
    floor.receiveShadow = true;
    floor.name = 'floor';
    this.floor = floor;
    this.siteGroup.add(floor);

    this.arch = null;
    this.wallColliders = null;
    if (site.walls?.length) {
      // planta real: muros interiores y exteriores con vanos, salas, drenajes, cielo raso
      this.arch = buildArchitecture(site);
      this.siteGroup.add(this.arch.group);
      // carteles (salida, extintor, evacuación): al caminar solo se ven de cerca
      this._walkLabels = [];
      this.arch.group.traverse((o) => o.isCSS2DObject && o.element.className === 'sign-label' && this._walkLabels.push(o));
      this.wallColliders = this.arch.colliders;
      this.walls = null;
      const dIn = site.dockIn || { x: 0, z: 0 };
      this._dockLabel(dIn, site.dockInLabel || 'ENTRADA', '#4f8cff');
      const dOut = site.dockOut;
      if (dOut && Math.hypot(dOut.x - dIn.x, dOut.z - dIn.z) > 1) this._dockLabel(dOut, site.dockOutLabel || 'SALIDA', '#f1c40f');
      this.applyWallCut();
    } else {
      // muros (se desvanecen cuando tapan la vista)
      const wallMat = () => new THREE.MeshStandardMaterial({ color: '#d7dde2', roughness: 0.85, transparent: true, opacity: 1 });
      const t = 0.25;
      const mk = (w, d, x, z, normal) => {
        const m = new THREE.Mesh(new THREE.BoxGeometry(w, H, d), wallMat());
        m.position.set(x, H / 2, z);
        m.castShadow = false;
        m.receiveShadow = true;
        m.userData.normal = normal;
        m.userData.center = new THREE.Vector3(x, H / 2, z);
        this.siteGroup.add(m);
        return m;
      };
      this.walls = [mk(W + t * 2, t, W / 2, -t / 2, new THREE.Vector3(0, 0, -1)), mk(W + t * 2, t, W / 2, D + t / 2, new THREE.Vector3(0, 0, 1)), mk(t, D, -t / 2, D / 2, new THREE.Vector3(-1, 0, 0)), mk(t, D, W + t / 2, D / 2, new THREE.Vector3(1, 0, 0))];
      // franja inferior de los muros
      const base = mat('#5f6b73', { rough: 0.8 });
      for (const [w, d, x, z] of [[W, 0.05, W / 2, 0.03], [W, 0.05, W / 2, D - 0.03], [0.05, D, 0.03, D / 2], [0.05, D, W - 0.03, D / 2]]) {
        const m = new THREE.Mesh(new THREE.BoxGeometry(w, 0.3, d), base);
        m.position.set(x, 0.15, z);
        this.siteGroup.add(m);
      }
      // muelles
      this._dock(site.dockIn || { x: 0, z: D / 2 }, 'RECEPCIÓN', '#4f8cff');
      this._dock(site.dockOut || { x: W, z: D / 2 }, 'DESPACHO', '#f1c40f');
    }
    // sol y sombras ajustadas al tamaño de la planta
    const s = this.sun.shadow.camera;
    const R = Math.max(W, D) * 0.75;
    s.left = -R;
    s.right = R;
    s.top = R;
    s.bottom = -R;
    s.near = 1;
    s.far = 200;
    s.updateProjectionMatrix();
    this.sun.position.set(W / 2 + 25, 60, D / 2 + 30);
    this.sun.target.position.set(W / 2, 0, D / 2);
  }

  _dockLabel(p, label, color) {
    const el = document.createElement('div');
    el.className = 'dock-label';
    el.textContent = label;
    el.style.borderColor = color;
    const lab = new CSS2DObject(el);
    lab.position.set(p.x, 3.4, p.z);
    lab.userData.dock = true;
    this.siteGroup.add(lab);
    (this._walkLabels ||= []).push(lab);
  }

  /** Muros cortados a ~1,3 m en vista 3D/plano (se ve el interior); completos al caminar. */
  applyWallCut() {
    if (!this.arch) return;
    const on = this.wallCut && !this.walkMode;
    for (const m of this.arch.wallMaterials) {
      m.clippingPlanes = on ? [this.cutPlane] : [];
      m.needsUpdate = true;
    }
    this.arch.ceilings.visible = !!this.walkMode;
  }

  setWallCut(on) {
    this.wallCut = on;
    this.applyWallCut();
  }

  _dock(p, label, color) {
    const W = this.site.width;
    const D = this.site.depth;
    const onX = p.x <= 0.01 || p.x >= W - 0.01;
    const g = new THREE.Group();
    const door = new THREE.Mesh(new THREE.BoxGeometry(onX ? 0.32 : 4, 4, onX ? 4 : 0.32), mat(color, { rough: 0.5, metal: 0.3 }));
    door.position.set(p.x, 2, p.z);
    g.add(door);
    const stripe = new THREE.Mesh(new THREE.PlaneGeometry(onX ? 3 : 4, onX ? 4 : 3), mat(color, { rough: 0.6, opacity: 0.35 }));
    stripe.rotation.x = -Math.PI / 2;
    stripe.position.set(onX ? (p.x < 1 ? 1.5 : W - 1.5) : p.x, 0.012, onX ? p.z : p.z < 1 ? 1.5 : D - 1.5);
    g.add(stripe);
    const el = document.createElement('div');
    el.className = 'dock-label';
    el.textContent = label;
    el.style.borderColor = color;
    const lab = new CSS2DObject(el);
    lab.position.set(p.x, 4.6, p.z);
    g.add(lab);
    this.siteGroup.add(g);
  }

  _fadeWalls() {
    if (!this.walls) return;
    const cam = this.camera.position;
    const inside = this.site && cam.x > 0 && cam.x < this.site.width && cam.z > 0 && cam.z < this.site.depth && cam.y < (this.site.height || 6);
    for (const w of this.walls) {
      const toCam = new THREE.Vector3().subVectors(cam, w.userData.center);
      const outside = toCam.dot(w.userData.normal) > 0;
      const target = inside ? 1 : outside ? 0.08 : 0.9;
      w.material.opacity += (target - w.material.opacity) * 0.15;
      w.material.depthWrite = w.material.opacity > 0.6;
      w.visible = w.material.opacity > 0.02;
    }
  }

  // ---------------- Objetos ----------------
  _sig(o) {
    return `${o.type}|${o.w}|${o.d}|${o.h}|${o.color || ''}|${this.q.detail}`;
  }

  _applyTransform(group, o) {
    group.position.set(o.x, o.y || 0, o.z);
    group.rotation.set(THREE.MathUtils.degToRad(o.rotX || 0), THREE.MathUtils.degToRad(-(o.rotY || 0)), THREE.MathUtils.degToRad(o.rotZ || 0), 'YXZ');
  }

  _makeEntry(o, parent = this.objGroup) {
    const model = buildModel(o, this.q.detail);
    const group = new THREE.Group();
    group.add(model);
    group.userData.objectId = o.id;
    model.traverse((m) => {
      if (m.isMesh) {
        m.userData.objectId = o.id;
        m.castShadow = m.castShadow && this.q.shadows;
      }
    });
    this._applyTransform(group, o);
    parent.add(group);
    return { group, data: { ...o }, sig: this._sig(o) };
  }

  /**
   * Sincroniza los objetos mostrados. Si animate=true, los objetos existentes se desplazan
   * suavemente desde su posición actual a la nueva (transición entre belts/versiones).
   */
  setObjects(objects, { animate = false, duration = 1.6 } = {}) {
    const ids = new Set(objects.map((o) => o.id));
    for (const [id, e] of this.objects) {
      if (!ids.has(id)) {
        this.objGroup.remove(e.group);
        disposeModel(e.group);
        this.objects.delete(id);
      }
    }
    this.transitions = [];
    let moved = 0;
    let grown = 0;
    for (const o of objects) {
      const e = this.objects.get(o.id);
      if (!e) {
        const ne = this._makeEntry(o);
        this.objects.set(o.id, ne);
        if (animate) {
          ne.group.scale.setScalar(0.01);
          this.transitions.push({ entry: ne, kind: 'grow', t: 0, delay: duration * 0.8 + (grown++ % 14) * 0.07, duration: 0.7 });
        }
        continue;
      }
      if (e.sig !== this._sig(o)) {
        this.objGroup.remove(e.group);
        disposeModel(e.group);
        const ne = this._makeEntry(o);
        this.objects.set(o.id, ne);
        continue;
      }
      const from = { x: e.group.position.x, y: e.group.position.y, z: e.group.position.z, ry: e.group.rotation.y, rx: e.group.rotation.x, rz: e.group.rotation.z };
      e.data = { ...o };
      if (animate && (Math.abs(from.x - o.x) > 0.01 || Math.abs(from.z - o.z) > 0.01 || Math.abs(from.ry + THREE.MathUtils.degToRad(o.rotY || 0)) > 0.01)) {
        this.transitions.push({ entry: e, kind: 'move', from, t: 0, delay: Math.min(1.1, moved++ * 0.06), duration });
      } else this._applyTransform(e.group, o);
    }
    this.refreshSelection();
  }

  clearObjects() {
    for (const e of this.objects.values()) {
      this.objGroup.remove(e.group);
      disposeModel(e.group);
    }
    this.objects.clear();
  }

  updateObject(o) {
    const e = this.objects.get(o.id);
    if (!e) return this.setObjects([...[...this.objects.values()].map((x) => x.data), o]);
    if (e.sig !== this._sig(o)) {
      this.objGroup.remove(e.group);
      disposeModel(e.group);
      this.objects.set(o.id, this._makeEntry(o));
    } else {
      e.data = { ...o };
      this._applyTransform(e.group, o);
    }
    this.refreshSelection();
    if (this.labelsVisible) this.showLabels(true);
  }

  _runTransitions(dt) {
    if (!this.transitions.length) return;
    let done = true;
    for (const tr of this.transitions) {
      // salen escalonados: se entiende qué va primero y qué llega después
      if (tr.delay > 0) {
        tr.delay -= dt;
        done = false;
        continue;
      }
      tr.t = Math.min(1, tr.t + dt / tr.duration);
      const k = ease(tr.t);
      const g = tr.entry.group;
      const o = tr.entry.data;
      if (tr.kind === 'grow') g.scale.setScalar(Math.max(0.01, 1 + 2.4 * (tr.t - 1) ** 3 + 1.4 * (tr.t - 1) ** 2));
      else {
        const toRy = THREE.MathUtils.degToRad(-(o.rotY || 0));
        let dRy = toRy - tr.from.ry;
        dRy = Math.atan2(Math.sin(dRy), Math.cos(dRy));
        g.position.set(tr.from.x + (o.x - tr.from.x) * k, (o.y || 0) + Math.sin(k * Math.PI) * 0.45, tr.from.z + (o.z - tr.from.z) * k);
        g.rotation.set(tr.from.rx + (THREE.MathUtils.degToRad(o.rotX || 0) - tr.from.rx) * k, tr.from.ry + dRy * k, tr.from.rz + (THREE.MathUtils.degToRad(o.rotZ || 0) - tr.from.rz) * k, 'YXZ');
      }
      if (tr.t < 1) done = false;
    }
    this.refreshSelection();
    if (done) {
      for (const tr of this.transitions) if (tr.kind === 'move') this._applyTransform(tr.entry.group, tr.entry.data);
      this.transitions = [];
      if (this.onTransitionEnd) this.onTransitionEnd();
    }
  }

  get animating() {
    return this.transitions.length > 0;
  }

  // ---------------- Selección / picking ----------------
  _boxFor(id, box) {
    const e = this.objects.get(id);
    if (!e) return false;
    const o = e.data;
    box.position.set(e.group.position.x, e.group.position.y + o.h / 2, e.group.position.z);
    box.rotation.copy(e.group.rotation);
    box.scale.set(o.w + 0.08, o.h + 0.08, o.d + 0.08);
    return true;
  }

  select(id) {
    this.selectedId = id;
    this.refreshSelection();
  }

  hover(id) {
    this.hoverId = id;
    this.hoverBox.visible = !!id && id !== this.selectedId && this._boxFor(id, this.hoverBox);
  }

  refreshSelection() {
    this.selBox.visible = !!this.selectedId && this._boxFor(this.selectedId, this.selBox);
  }

  _ndc(ev) {
    const rect = this.renderer.domElement.getBoundingClientRect();
    let x = (ev.clientX - rect.left) / rect.width;
    if (this.compare) x = x < 0.5 ? x * 2 : (x - 0.5) * 2;
    return new THREE.Vector2(x * 2 - 1, -((ev.clientY - rect.top) / rect.height) * 2 + 1);
  }

  pickObject(ev) {
    this.raycaster.setFromCamera(this._ndc(ev), this.camera);
    const hits = this.raycaster.intersectObjects(this.objGroup.children, true);
    for (const h of hits) {
      let n = h.object;
      while (n && !n.userData.objectId) n = n.parent;
      if (n) return { id: n.userData.objectId, point: h.point };
    }
    return null;
  }

  pickMarker(ev) {
    this.raycaster.setFromCamera(this._ndc(ev), this.camera);
    const hits = this.raycaster.intersectObjects(this.markerGroup.children, true);
    for (const h of hits) {
      let n = h.object;
      while (n && !n.userData.marker) n = n.parent;
      if (n) return n.userData.marker;
    }
    return null;
  }

  pickFloor(ev) {
    this.raycaster.setFromCamera(this._ndc(ev), this.camera);
    const p = new THREE.Vector3();
    const plane = new THREE.Plane(new THREE.Vector3(0, 1, 0), 0);
    return this.raycaster.ray.intersectPlane(plane, p) ? p : null;
  }

  /** ¿Hay un muro entre la cámara y el punto del piso que se tocó? */
  wallInFront(ev, reach) {
    if (!this.wallColliders) return false;
    this.raycaster.setFromCamera(this._ndc(ev), this.camera);
    const { origin: o, direction: d } = this.raycaster.ray;
    for (let s = 0.3; s < reach; s += 0.12) if (hitsWall(this.wallColliders, o.x + d.x * s, o.z + d.z * s, 0.02)) return true;
    return false;
  }

  /** ¿Hay un muro entre un punto del piso y un objeto? (se para justo antes de tocar el objeto) */
  wallBetween(x, z, gx, gz, f) {
    if (!this.wallColliders) return false;
    const n = Math.ceil(Math.hypot(gx - x, gz - z) / 0.1);
    for (let i = 1; i <= n; i++) {
      const px = x + ((gx - x) * i) / n;
      const pz = z + ((gz - z) * i) / n;
      if (px > f.x0 && px < f.x1 && pz > f.z0 && pz < f.z1) return false;
      if (hitsWall(this.wallColliders, px, pz, 0.01)) return true;
    }
    return false;
  }

  groupOf(id) {
    return this.objects.get(id)?.group || null;
  }

  // ---------------- Zonas, pasillo y flujo ----------------
  setZones(zones = [], aisle = null, visible = true) {
    for (const c of [...this.zoneGroup.children]) {
      this.zoneGroup.remove(c);
      c.traverse?.((m) => m.geometry?.dispose());
    }
    this.zoneGroup.visible = visible;
    for (const z of zones) {
      const w = z.x1 - z.x0;
      const d = z.z1 - z.z0;
      if (w <= 0 || d <= 0) continue;
      const fill = new THREE.Mesh(new THREE.PlaneGeometry(w, d), mat(z.color || '#888', { rough: 0.9, opacity: z.kind === 'buffer' ? 0.28 : 0.16 }));
      fill.rotation.x = -Math.PI / 2;
      fill.position.set((z.x0 + z.x1) / 2, 0.01, (z.z0 + z.z1) / 2);
      this.zoneGroup.add(fill);
      const pts = [new THREE.Vector3(z.x0, 0.015, z.z0), new THREE.Vector3(z.x1, 0.015, z.z0), new THREE.Vector3(z.x1, 0.015, z.z1), new THREE.Vector3(z.x0, 0.015, z.z1), new THREE.Vector3(z.x0, 0.015, z.z0)];
      const line = new THREE.Line(new THREE.BufferGeometry().setFromPoints(pts), new THREE.LineBasicMaterial({ color: z.color || '#888' }));
      this.zoneGroup.add(line);
      const compact = !this.site || w * d < this.site.width * this.site.depth * 0.18 || z.kind !== 'stage';
      if (z.label && compact) {
        const el = document.createElement('div');
        el.className = 'zone-label' + (z.kind === 'buffer' ? ' buffer' : z.kind === 'redtag' ? ' redtag' : '');
        el.textContent = z.label;
        el.style.color = z.color;
        const lab = new CSS2DObject(el);
        lab.position.set((z.x0 + z.x1) / 2, 0.05, z.z0 + 0.4);
        lab.visible = !this.walkMode;
        this.zoneGroup.add(lab);
      }
    }
    if (aisle) {
      const yel = mat('#ffd600', { rough: 0.6 });
      const L = aisle.x1 - aisle.x0;
      const Dd = aisle.z1 - aisle.z0;
      const horiz = L >= Dd;
      for (const s of [0, 1]) {
        const m = new THREE.Mesh(new THREE.PlaneGeometry(horiz ? L : 0.1, horiz ? 0.1 : Dd), yel);
        m.rotation.x = -Math.PI / 2;
        m.position.set(horiz ? (aisle.x0 + aisle.x1) / 2 : s ? aisle.x1 : aisle.x0, 0.02, horiz ? (s ? aisle.z1 : aisle.z0) : (aisle.z0 + aisle.z1) / 2);
        this.zoneGroup.add(m);
      }
      // flechas de circulación pintadas
      const n = Math.floor((horiz ? L : Dd) / 6);
      for (let i = 1; i < n; i++) {
        const ar = new THREE.Mesh(new THREE.ConeGeometry(0.35, 0.9, 3), mat('#ffffff', { rough: 0.7, opacity: 0.55 }));
        ar.rotation.set(-Math.PI / 2, 0, horiz ? -Math.PI / 2 : Math.PI);
        ar.scale.set(1, 1, 0.05);
        ar.position.set(horiz ? aisle.x0 + i * 6 : (aisle.x0 + aisle.x1) / 2, 0.025, horiz ? (aisle.z0 + aisle.z1) / 2 : aisle.z0 + i * 6);
        this.zoneGroup.add(ar);
      }
    }
  }

  setFlow(path, visible = true) {
    for (const c of [...this.flowGroup.children]) {
      this.flowGroup.remove(c);
      c.geometry?.dispose();
    }
    this._flowWanted = visible;
    this.flowGroup.visible = visible && !this.walkMode;
    if (!path || path.length < 2) return;
    const pts = path.map((p) => new THREE.Vector3(p.x, 0.35, p.z));
    const curve = new THREE.CatmullRomCurve3(pts, false, 'centripetal', 0.2);
    const tube = new THREE.Mesh(new THREE.TubeGeometry(curve, Math.max(32, pts.length * 12), 0.09, 6, false), mat('#ff7043', { rough: 0.4, emissive: '#ff3d00' }));
    this.flowGroup.add(tube);
    const n = Math.max(4, Math.floor(curve.getLength() / 3));
    for (let i = 1; i < n; i++) {
      const t = i / n;
      const p = curve.getPointAt(t);
      const tan = curve.getTangentAt(t);
      const cone = new THREE.Mesh(new THREE.ConeGeometry(0.22, 0.55, 8), mat('#ff7043', { rough: 0.4, emissive: '#ff3d00' }));
      cone.position.copy(p);
      cone.quaternion.setFromUnitVectors(new THREE.Vector3(0, 1, 0), tan);
      this.flowGroup.add(cone);
    }
    this.flowCurve = curve;
  }

  // ---------------- Marcadores (PCC, mejoras) ----------------
  setMarkers(list, visible = true) {
    for (const c of [...this.markerGroup.children]) {
      this.markerGroup.remove(c);
      c.traverse?.((m) => {
        m.geometry?.dispose();
        if (m.material?.map) m.material.map.dispose();
      });
    }
    this.markers = [];
    this.markerGroup.visible = visible;
    for (const mk of list) {
      const g = new THREE.Group();
      g.position.set(mk.pos.x, mk.pos.y, mk.pos.z);
      const spr = new THREE.Sprite(new THREE.SpriteMaterial({ map: iconTexture(mk.icon, mk.color), depthTest: false, transparent: true }));
      spr.scale.set(1.1, 1.1, 1);
      spr.renderOrder = 20;
      g.add(spr);
      const pole = new THREE.Mesh(new THREE.CylinderGeometry(0.025, 0.025, mk.pos.y, 6), new THREE.MeshBasicMaterial({ color: mk.color, transparent: true, opacity: 0.6 }));
      pole.position.y = -mk.pos.y / 2;
      g.add(pole);
      const ring = new THREE.Mesh(new THREE.RingGeometry(0.5, 0.65, 24), new THREE.MeshBasicMaterial({ color: mk.color, transparent: true, opacity: 0.6, side: THREE.DoubleSide }));
      ring.rotation.x = -Math.PI / 2;
      ring.position.y = -mk.pos.y + 0.03;
      g.add(ring);
      g.userData.marker = mk;
      g.userData.ring = ring;
      g.userData.phase = Math.random() * 6;
      this.markerGroup.add(g);
      this.markers.push(g);
    }
  }

  /**
   * Cuando varios rótulos caen uno encima de otro deja el más importante: los de inventario se
   * encogen al ícono y los demás se apagan hasta que haya espacio.
   */
  _declutter() {
    const rows = [];
    for (const el of this.labelRenderer.domElement.children) {
      if (el.style.display === 'none') continue;
      const m = /translate\(\s*(-?[\d.]+)px,\s*(-?[\d.]+)px\)/.exec(el.style.transform);
      if (!m) continue;
      const cls = el.classList;
      const key = el.textContent;
      if (el._key !== key) {
        // el tamaño solo se mide cuando cambia el texto
        cls.remove('mini');
        el._key = key;
        el._w = el.offsetWidth;
        el._h = el.offsetHeight;
      }
      const chip = cls.contains('place-chip');
      let p = LABEL_PRIORITY.find(([c]) => cls.contains(c))?.[1] ?? 3;
      if (!cls.contains('lbl-off') && !cls.contains('mini')) p += 0.5; // evita el parpadeo
      rows.push({ el, chip, p, x: +m[1], y: +m[2], w: el._w, h: el._h });
    }
    rows.sort((a, b) => b.p - a.p);
    const placed = [];
    const hits = (r, w) => placed.some((q) => Math.abs(q.x - r.x) < (q.w + w) / 2 && Math.abs(q.y - r.y) < (q.h + r.h) / 2 - 1);
    for (const r of rows) {
      let w = r.w;
      const hit = hits(r, w);
      if (r.chip) {
        r.el.classList.toggle('mini', hit);
        if (hit) w = 52;
      } else {
        r.el.classList.toggle('lbl-off', hit);
        if (hit) continue;
      }
      placed.push({ x: r.x, y: r.y, w, h: r.h });
    }
  }

  _animateMarkers(t) {
    const walk = this.walkMode;
    if (this._walkLabels?.length) {
      const cam = this.camera.position;
      const fwd = this._fwd || (this._fwd = new THREE.Vector3());
      this.camera.getWorldDirection(fwd);
      for (const l of this._walkLabels) {
        if (!walk) {
          l.visible = true;
          continue;
        }
        const dx = l.position.x - cam.x;
        const dz = l.position.z - cam.z;
        const d = Math.hypot(dx, dz);
        l.visible = !l.userData.dock && d < 7 && (dx * fwd.x + dz * fwd.z) / Math.max(d, 0.01) > 0.3;
      }
    }
    for (const g of this.markers) {
      // de cerca se achican para no tapar lo que señalan
      const k = walk ? 0.45 : Math.max(0.28, Math.min(1, this.camera.position.distanceTo(g.position) / 15));
      g.children[0].scale.set(1.1 * k, 1.1 * k, 1);
      g.visible = !walk || ['pcc', 'photo', 'rec'].includes(g.userData.marker.kind);
      const s = 1 + Math.sin(t * 3 + g.userData.phase) * 0.25;
      g.userData.ring.scale.set(s, s, s);
      g.children[0].position.y = Math.sin(t * 2 + g.userData.phase) * 0.12;
    }
  }

  // ---------------- Flechas de movimiento ("mueve esto aquí") ----------------
  setMoves(moves = [], visible = true) {
    this._movesWanted = visible;
    for (const c of [...this.moveGroup.children]) {
      this.moveGroup.remove(c);
      c.geometry?.dispose();
    }
    this.moveGroup.visible = visible && !this.walkMode;
    const lm = new THREE.LineDashedMaterial({ color: '#00e5ff', dashSize: 0.4, gapSize: 0.25, transparent: true, opacity: 0.9, depthTest: false });
    for (const m of moves) {
      if (m.distance < 0.3) continue;
      const a = new THREE.Vector3(m.from.x, 0.08, m.from.z);
      const b = new THREE.Vector3(m.to.x, 0.08, m.to.z);
      const mid = a.clone().add(b).multiplyScalar(0.5);
      mid.y = Math.min(4, 0.5 + m.distance * 0.15);
      const curve = new THREE.QuadraticBezierCurve3(a, mid, b);
      const line = new THREE.Line(new THREE.BufferGeometry().setFromPoints(curve.getPoints(24)), lm);
      line.computeLineDistances();
      line.renderOrder = 15;
      this.moveGroup.add(line);
      const ghost = new THREE.Mesh(new THREE.CircleGeometry(0.35, 16), new THREE.MeshBasicMaterial({ color: '#00e5ff', transparent: true, opacity: 0.35, depthTest: false }));
      ghost.rotation.x = -Math.PI / 2;
      ghost.position.copy(a);
      this.moveGroup.add(ghost);
      const tip = new THREE.Mesh(new THREE.ConeGeometry(0.2, 0.5, 8), new THREE.MeshBasicMaterial({ color: '#00e5ff', depthTest: false }));
      const tan = curve.getTangent(0.98);
      tip.position.copy(curve.getPoint(0.98));
      tip.quaternion.setFromUnitVectors(new THREE.Vector3(0, 1, 0), tan);
      tip.renderOrder = 16;
      this.moveGroup.add(tip);
    }
  }

  // ---------------- Etiquetas ----------------
  showLabels(on) {
    this.labelsVisible = on;
    for (const e of this.objects.values()) {
      if (e.label) {
        e.group.remove(e.label);
        e.label.element.remove();
        e.label = null;
      }
      if (on) {
        const el = document.createElement('div');
        el.className = 'obj-label';
        el.textContent = `${getType(e.data.type).icon} ${e.data.name}`;
        const lab = new CSS2DObject(el);
        lab.position.set(0, e.data.h + 0.4, 0);
        e.group.add(lab);
        e.label = lab;
      }
    }
  }

  // ---------------- Comparación lado a lado (escritorio) ----------------
  setCompare(objects, label = 'Antes') {
    this.clearCompare();
    if (!objects) return;
    const group = new THREE.Group();
    for (const o of objects) this._makeEntry(o, group);
    group.visible = false;
    this.root.add(group);
    this.compare = { group, label };
    this.resize();
  }

  clearCompare() {
    if (!this.compare) return;
    this.root.remove(this.compare.group);
    disposeModel(this.compare.group);
    this.compare = null;
    this.resize();
  }

  // ---------------- Cámara ----------------
  frameSite(controls, { animate = false } = {}) {
    if (!this.site) return;
    const { width: W, depth: D } = this.site;
    const c = new THREE.Vector3(W / 2, 0, D / 2);
    const aspect = this.camera.aspect || 1;
    const vfov = THREE.MathUtils.degToRad(this.camera.fov);
    const hfov = 2 * Math.atan(Math.tan(vfov / 2) * aspect);
    const R = 0.5 * Math.hypot(W, D);
    const dist = (R / Math.sin(Math.min(vfov, hfov) / 2)) * 0.9;
    // en vertical (celular) se mira a lo largo del eje largo para aprovechar la pantalla
    const dir = aspect < 1 ? new THREE.Vector3(W >= D ? -0.55 : 0.35, 0.95, W >= D ? 0.3 : 0.75) : new THREE.Vector3(-0.28, 0.85, 0.75);
    dir.normalize();
    const pos = c.clone().addScaledVector(dir, dist);
    if (animate) return this.moveCamera(pos, c, controls, 0.9);
    this.stopCamera();
    this.camera.position.copy(pos);
    if (controls) {
      controls.target.copy(c);
      controls.update();
    } else this.camera.lookAt(c);
  }

  setWalkMode(on) {
    this.walkMode = on;
    this.applyWallCut();
    this.flowGroup.visible = !on && this._flowWanted !== false;
    for (const c of this.zoneGroup.children) if (c.isCSS2DObject) c.visible = !on;
    this.moveGroup.visible = !on && this._movesWanted !== false;
  }

  /** Lleva la cámara a una posición mirando a un punto. Un movimiento nuevo reemplaza al anterior. */
  moveCamera(pos, target, controls, duration = 0.8, done = null) {
    this._camOff?.();
    const from = this.camera.position.clone();
    const fromT = controls ? controls.target.clone() : target.clone();
    const to = pos.clone();
    const toT = target.clone();
    let t = 0;
    const off = this.onUpdate((dt) => {
      t = Math.min(1, t + dt / Math.max(0.01, duration));
      const k = ease(t);
      this.camera.position.lerpVectors(from, to, k);
      if (controls) {
        controls.target.lerpVectors(fromT, toT, k);
        controls.update();
      } else this.camera.lookAt(toT);
      if (t >= 1) {
        off();
        if (this._camOff === off) this._camOff = null;
        done?.();
      }
    });
    this._camOff = off;
  }

  /** Detiene el movimiento automático de la cámara (al tocar la pantalla manda la persona). */
  stopCamera() {
    this._camOff?.();
    this._camOff = null;
  }

  flyTo(target, controls, { distance = 9, height = 6, duration = 1.0 } = {}) {
    const fromT = controls ? controls.target : target;
    const dir = new THREE.Vector3().subVectors(this.camera.position, fromT).setY(0).normalize();
    if (dir.lengthSq() < 0.01) dir.set(0, 0, 1);
    this.moveCamera(new THREE.Vector3(target.x + dir.x * distance, height, target.z + dir.z * distance), target, controls, duration);
  }

  screenshot() {
    this.renderer.render(this.scene, this.camera);
    return this.renderer.domElement.toDataURL('image/png');
  }

  dispose() {
    this.renderer.setAnimationLoop(null);
    this.ro.disconnect();
    this.renderer.dispose();
  }
}
