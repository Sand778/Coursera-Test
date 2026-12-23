// PlantaSigma 3D — controlador principal.
import './styles.css';
import * as THREE from 'three';
import { app as S, bus, platform, deepClone, fmt } from './core/state.js';
import { store, requestPersistence } from './core/store.js';
import { getType, makeObject, zoneOf, BELTS, beltById, TYPES, isPlumbing } from './core/catalog.js';
import { applyPlantConfig } from './plants/config.js';
import { seedBuiltinPlants, plantDef, hasUpdate, plantRecommendations, plantPhotos, originalLayout, updatePhoto } from './plants/plantTools.js';
import { demoSite, demoObjects } from './core/demo.js';
import * as P from './core/projects.js';
import { Viewer } from './three/scene3d.js';
import { Navigation } from './three/navigation.js';
import { Editor } from './three/editor.js';
import { People } from './three/people.js';
import { PlaceView } from './three/placeView.js';
import { PlaceChips } from './three/placeChips.js';
import { optimizeBelt } from './sigma/belts.js';
import { computeMetrics, stageGroups, diffMoves } from './sigma/metrics.js';
import { staffingModel, assignWorkers } from './sigma/staffing.js';
import { applicablePCC, pccAnchor } from './sigma/haccp.js';
import { missingEquipment, improvementPoints, suggestPosition } from './sigma/gaps.js';
import { footprint, snapToWall, reservedZone, pushOutOfZones } from './sigma/geometry.js';
import { parseCommand, commandContext, exampleCommands } from './ai/commands.js';
import { interpretCommand, describeApiError, analyzeItemPhoto, DEFAULT_MODEL } from './ai/claude.js';
import { processImage } from './ai/images.js';
import { dictate, stopDictation, voiceHelp } from './ai/voice.js';
import { WAREHOUSES, adjustItem, findItem, itemById, lowStock, withoutLots, STATE_LABEL, stockState } from './prod/inventory.js';
import { placeById, drawerById, drawerOfWarehouse, storageOf, placeAnchor } from './prod/places.js';
import { cherrySacks, coldStock } from './prod/stockLinks.js';
import { convert, describeConversion, makeEntry, unitLabel, kgPerUnit } from './prod/production.js';
import { $, $$, toast, modal, debounce, h, confirmDialog, promptDialog } from './ui/dom.js';
import { dayKey, shortDay, cratesFor, daySummary, findPendingOrder, receiveOrder, suggestColor } from './prod/orders.js';
import { addOrder } from './ui/ordersPanel.js';
import { registerBatch } from './ui/batchPanel.js';
import { renderPanel, TABS, showConversion } from './ui/panels.js';
import { renderPlaceSide, applyMove, addCrates, sendCrates, inventoryUI, COLD_HOURS } from './ui/inventoryPanel.js';
import { renderProps } from './ui/props.js';
import { openAnalysisModal, openWelcome, openProjectsModal, openCatalog, openPhotoTypeModal } from './ui/dialogs.js';
import { openPhoto } from './ui/plantPanel.js';

const QUALITY_ORDER = ['low', 'medium', 'high', 'ultra'];

class Controller {
  constructor() {
    this.project = null;
    this.inventory = null;
    this.production = null;
    this.versions = [];
    this.view = 'base';
    this.proposals = {};
    this.previewVersion = null;
    this.undoStack = [];
    this.redoStack = [];
    this.selection = null;
    this.activeTab = 'sigma';
    this.settings = { apiKey: '', model: DEFAULT_MODEL, effort: 'high', quality: 'auto', useAI: true };
    this.analytics = null;
    this.showMoves = true;
    this.lastFloorPoint = null;
    this.compareOn = false;
    this.platform = platform;
    this._dirty = new Set();
    this.autosave = debounce(() => this._flush(), 700);
    this._manualVersionTimer = null;
  }

  // ======================= Arranque =======================
  async init() {
    document.body.classList.toggle('mobile', platform.isMobile);
    const saved = await store.getSetting('settings', null);
    if (saved) Object.assign(this.settings, saved);
    requestPersistence();
    const quality = this.settings.quality === 'auto' ? (platform.isMobile ? 'low' : 'high') : this.settings.quality;
    this.viewer = new Viewer($('#canvasHost'), { quality, isMobile: platform.isMobile });
    this.viewer.autoQuality = this.settings.quality === 'auto';
    this.viewer.onFps = (fps) => this._onFps(fps);
    this.nav = new Navigation(this.viewer, { isMobile: platform.isMobile, joystickEl: $('#joystick') });
    this.editor = new Editor(this.viewer, this.nav, {
      isMobile: platform.isMobile,
      onSelect: (id) => this.select(id),
      onChange: (o) => o && this._renderPropsLive(o),
      onCommit: (o) => o && this._commitTransform(o),
      onPlace: (type, props) => this.addObject(type, props),
      onMarker: (m) => this.showMarker(m)
    });
    this.nav.onInteract = () => this.interact();
    this.people = new People(this.viewer, this.nav);
    this.placeChips = new PlaceChips(this.viewer, (id) => this.openPlace(id));
    this.viewer.onUpdate(() => this._walkProbe());
    this._buildChrome();
    this._bindKeys();

    // Plantas reales incluidas (modeladas desde fotos): se crean una sola vez y se abren al instante
    const seeded = await seedBuiltinPlants();
    if (seeded) {
      this.activeTab = 'plant';
      await this.openProject(seeded);
      $('#loading').classList.add('hidden');
      openWelcome(this);
      return;
    }
    const lastId = await store.getSetting('lastProject', null);
    let project = lastId ? await P.loadProject(lastId) : null;
    if (!project) {
      const list = await P.listProjects();
      project = list[0] ? await P.loadProject(list[0].id) : null;
    }
    if (!project) {
      project = await P.createProject({ name: 'Planta de demostración (café)', site: demoSite(), objects: demoObjects(), kind: 'demo', label: 'Planta de demostración' });
      await this.openProject(project);
      $('#loading').classList.add('hidden');
      openWelcome(this);
    } else {
      await this.openProject(project);
      $('#loading').classList.add('hidden');
    }
  }

  _onFps(fps) {
    $('#fpsBadge').textContent = `${Math.round(fps)} FPS · ${this.viewer.qualityName}`;
    if (!this.viewer.autoQuality) return;
    const i = QUALITY_ORDER.indexOf(this.viewer.qualityName);
    if (fps < 26 && i > 0 && !this.viewer.animating) {
      this._lowFps = (this._lowFps || 0) + 1;
      if (this._lowFps >= 2) {
        this._lowFps = 0;
        const q = QUALITY_ORDER[i - 1];
        this.viewer.setQuality(q);
        this.refresh3D();
        toast(`Calidad gráfica ajustada a «${q}» para mantener la fluidez.`, 'info', { timeout: 3000 });
      }
    } else this._lowFps = 0;
  }

  async openProject(project) {
    this.project = project;
    // cada planta tiene su propio orden de proceso (p. ej. Boquete: recepción → lavado → despulpado → fermentación)
    applyPlantConfig(project.site);
    this.plantPhotos = await plantPhotos(project);
    this.inventory = await P.loadInventory(project.id);
    this.production = await P.loadProduction(project.id);
    this.versions = await P.getVersions(project.id);
    this.proposals = {};
    this.view = 'base';
    this.previewVersion = null;
    this.undoStack = [];
    this.redoStack = [];
    this.selection = null;
    S.staff = project.staff || 4;
    $('#projName').textContent = project.name;
    this.viewer.clearCompare();
    this.compareOn = false;
    $('#tglCompare')?.classList.remove('on');
    this.viewer.setSite(project.site);
    this.viewer.clearObjects();
    this.refresh3D({ animate: false });
    this.nav.setMode(this.nav.mode === 'walk' ? 'walk' : 'orbit');
    this.viewer.frameSite(this.nav.orbit);
    this.renderBeltBar();
    this.renderTabs();
    this.renderPanel();
    // Planta incluida con un modelo más nuevo: se actualiza sola (el anterior queda en el Historial)
    if (hasUpdate(project)) {
      await this.upgradeBuiltin();
      toast(`Se actualizó el modelo de «${project.name}» a la versión ${project.builtinVersion}. La versión anterior queda en el Historial.`, 'ok', { timeout: 7000 });
    }
  }

  // ======================= Datos de la vista actual =======================
  isEditable() {
    return this.view !== 'version';
  }

  /** Arreglo de objetos editable de la vista actual. */
  editableObjects() {
    if (this.view === 'base') return this.project.base.objects;
    if (this.proposals[this.view]) return this.proposals[this.view].objects;
    return null;
  }

  current() {
    const p = this.project;
    if (this.view === 'version' && this.previewVersion) {
      const v = this.previewVersion;
      return { kind: 'version', objects: v.objects, aisle: v.aisle, zones: v.zones, site: v.site || p.site, steps: v.steps, label: v.label, belt: v.belt };
    }
    if (this.view !== 'base') {
      const prop = this.getProposal(this.view);
      return { kind: 'belt', objects: prop.objects, aisle: prop.aisle, zones: prop.zones, site: prop.site || p.site, steps: prop.steps, moves: prop.moves, belt: this.view, prop };
    }
    return { kind: 'base', objects: p.base.objects, aisle: p.base.aisle, zones: p.base.zones, site: p.site, belt: 'base' };
  }

  getProposal(belt) {
    if (!this.proposals[belt]) {
      this.proposals[belt] = optimizeBelt({ site: this.project.site, objects: this.project.base.objects, aisle: this.project.base.aisle }, belt, { staff: S.staff, production: this.production, inventory: this.inventory, recommendations: plantRecommendations(this.project) });
      this.proposals[belt]._fresh = true;
    }
    return this.proposals[belt];
  }

  invalidateProposals() {
    this.proposals = {};
  }

  computeAnalytics() {
    const cur = this.current();
    const layout = { site: cur.site, objects: cur.objects, aisle: cur.aisle };
    const metrics = computeMetrics(layout);
    const staff = staffingModel({ ...layout, metrics }, { demandKgH: this.production ? this.production.dailyTargetKg / (this.production.shiftHours || 8) : null });
    const pcc = applicablePCC(cur.objects);
    const missing = missingEquipment(cur.objects, cur.site);
    const issues = improvementPoints(layout, metrics, staff);
    if (S.staff > staff.maxUseful) S.staff = staff.maxUseful;
    if (S.staff < 1) S.staff = 1;
    this.analytics = { cur, layout, metrics, staff, pcc, missing, issues, throughput: staff.throughputFor(S.staff) };
    return this.analytics;
  }

  // ======================= 3D =======================
  refresh3D({ animate = false } = {}) {
    const a = this.computeAnalytics();
    const cur = a.cur;
    this.viewer.setObjects(cur.objects, { animate });
    let zones = cur.zones;
    if (!zones && S.showZones) zones = stageGroups(cur.objects).map((g) => {
      let x0 = Infinity;
      let x1 = -Infinity;
      let z0 = Infinity;
      let z1 = -Infinity;
      for (const o of g.objs) {
        const f = footprint(o);
        x0 = Math.min(x0, f.x0);
        x1 = Math.max(x1, f.x1);
        z0 = Math.min(z0, f.z0);
        z1 = Math.max(z1, f.z1);
      }
      return { x0: x0 - 0.3, x1: x1 + 0.3, z0: z0 - 0.3, z1: z1 + 0.3, kind: 'stage', label: g.stage.name, color: g.stage.color };
    });
    this.viewer.setZones(zones || [], cur.aisle, S.showZones);
    this.viewer.setFlow(a.metrics.path, S.showFlow);
    this._setMarkers(a);
    this.viewer.setMoves(cur.kind === 'belt' && this.showMoves ? cur.moves || [] : [], true);
    if (this.viewer.labelsVisible) this.viewer.showLabels(true);
    this._setupPeople(a);
    this._syncStock3D();
    this.renderHUD();
    if (this.selection && !cur.objects.some((o) => o.id === this.selection)) this.select(null);
    else if (this.selection && this.isEditable() && this.toolMode !== 'select') this.editor.attach(this.selection);
  }

  _setupPeople(a) {
    a = a || this.analytics;
    this.people.enabled = S.animateStaff;
    if (!S.animateStaff) return this.people.clear();
    const { slots } = assignWorkers(a.staff, S.staff);
    // el cintillo de la animación es el de la finca que se está procesando hoy
    const lot = (this.production?.batches || []).reduce((n, b) => (b.color && (!n || b.ts > n.ts) ? b : n), null);
    this.people.setup(slots, a.layout, a.throughput, this.viewer.q.maxWorkers, { tie: lot?.color || null });
  }

  /** Rótulos de los lugares con inventario y canastas por finca dentro del cuarto frío. */
  _syncStock3D() {
    if (!this.inventory || !this.analytics) return;
    const objs = this.analytics.cur.objects;
    this.placeChips.sync(this.inventory, objs, S.showMarkers);
    this.people.setColdLots?.(coldStock(this.inventory).lots.map((l) => ({ crates: l.crates, tie: l.tie })), objs);
  }

  _setMarkers(a) {
    const list = [];
    if (S.showMarkers) for (const p of a.pcc) {
      const at = pccAnchor(p, a.cur.objects);
      if (at) list.push({ kind: 'pcc', icon: p.kind, color: p.kind === 'PCC' ? '#e53935' : '#f9a825', pos: { x: at.x, z: at.z, y: Math.max(2.4, at.y + 0.4) }, data: p, title: `${p.kind}: ${p.title}` });
    }
    if (S.showMarkers) for (const it of a.issues.slice(0, 20)) list.push({ kind: 'issue', icon: '!', color: it.severity === 'alta' ? '#ff5722' : it.severity === 'media' ? '#ffb300' : '#8bc34a', pos: { x: it.pos.x + 0.6, z: it.pos.z, y: Math.max(1.8, it.pos.y) }, data: it, title: it.title });
    if (S.showPhotoPins) for (const ph of this.plantPhotos || []) if (ph.x != null && ph.z != null) list.push({ kind: 'photo', icon: '📷', color: '#29b6f6', pos: { x: ph.x, z: ph.z, y: 1.7 }, data: ph, title: ph.title });
    if (S.showRecPins) for (const r of plantRecommendations(this.project)) if (!r.added) list.push({ kind: 'rec', icon: '＋', color: '#00e676', pos: { x: r.x, z: r.z, y: 2.1 }, data: r, title: r.name });
    this.viewer.setMarkers(list, true);
  }

  async refreshMarkers() {
    this.plantPhotos = await plantPhotos(this.project);
    if (this.analytics) this._setMarkers(this.analytics);
  }

  showMarker(m) {
    if (m.kind === 'photo') return openPhoto(this, m.data);
    if (m.kind === 'rec') return this.showRecommendation(m.data);
    if (m.kind === 'pcc') {
      const p = m.data;
      modal({
        title: `${p.kind} – ${p.title}`,
        body: `<dl class="kv"><dt>Peligro</dt><dd>${h(p.hazard)}</dd><dt>Límite crítico</dt><dd><b>${h(p.limit)}</b></dd><dt>Monitoreo</dt><dd>${h(p.monitoring)}</dd><dt>Frecuencia</dt><dd>${h(p.frequency)}</dd><dt>Responsable</dt><dd>${h(p.responsible)}</dd><dt>Acción correctiva</dt><dd>${h(p.corrective)}</dd><dt>Verificación</dt><dd>${h(p.verification)}</dd><dt>Registro</dt><dd>${h(p.record)}</dd><dt>AMEF</dt><dd>S ${p.S} × O ${p.O} × D ${p.D} = <b>RPN ${p.rpn}</b></dd></dl>`,
        footer: [{ label: 'Ver todos los PCC', run: (c) => (c(), this.openTab('pcc')) }, { label: 'Cerrar', kind: 'primary', run: (c) => c() }]
      });
    } else {
      const it = m.data;
      modal({
        title: it.title,
        body: `<p>${h(it.detail)}</p><p class="muted small">Severidad: ${h(it.severity)}</p>`,
        footer: [
          ...(it.ids?.length && this.isEditable() ? [{ label: 'Seleccionar', run: (c) => (c(), this.select(it.ids[0])) }] : []),
          { label: 'Optimizar (Black Belt)', run: (c) => (c(), this.applyBelt('black')) },
          { label: 'Cerrar', kind: 'primary', run: (c) => c() }
        ]
      });
    }
  }

  // ======================= Planta real (fotos, recomendaciones, calibración) =======================
  walkFromEntrance() {
    this.select(null);
    this.closeSheet();
    this.setNavMode('walk');
  }

  overview() {
    this.setNavMode('orbit');
    this.viewer.frameSite(this.nav.orbit);
  }

  viewFromPhoto(ph) {
    if (ph.x == null) return;
    this.select(null);
    this.closeSheet();
    if (this.nav.mode !== 'walk') this.setNavMode('walk');
    this.nav.setViewpoint(ph.x, ph.z, ph.yaw || 0);
    toast(`📷 ${ph.title}: así se ve desde donde se tomó la foto.`, 'info', { timeout: 3500 });
  }

  /** Posición y orientación actuales en modo caminar (para ubicar una foto). */
  currentViewpoint() {
    if (this.nav.mode !== 'walk') return null;
    const p = this.viewer.camera.position;
    const yaw = (((-this.nav.yaw * 180) / Math.PI) % 360 + 360) % 360;
    return { x: Math.round(p.x * 100) / 100, z: Math.round(p.z * 100) / 100, yaw: Math.round(yaw) };
  }

  showRecommendation(r) {
    if (!r) return;
    const t = getType(r.type);
    if (this.nav.mode === 'walk') this.overview();
    this.viewer.flyTo(new THREE.Vector3(r.x, 0.5, r.z), this.nav.orbit, { distance: 6, height: 6 });
    modal({
      title: `${t.icon} ${r.name}`,
      body: `<p>${h(r.reason)}</p><p class="small muted">${h(r.category)} · prioridad ${h(r.priority)}${r.belt ? ` · se incluye desde ${h(beltById[r.belt].name)}` : ''} · ubicación (${fmt(r.x)}; ${fmt(r.z)})</p>`,
      footer: [
        { label: 'Cerrar', run: (c) => c() },
        ...(r.added ? [] : [{ label: '＋ Agregar a la planta', kind: 'primary', run: (c) => (c(), this.addRecommendation(r)) }])
      ]
    });
  }

  addRecommendation(r, { silent = false, version = true } = {}) {
    if (!r || this.project.base.objects.some((o) => o.recId === r.id)) return silent ? null : toast('Ya está en la planta.', 'info');
    if (this.view !== 'base') this.setView('base', { animate: false });
    const o = this.addObject(r.type, { name: r.name, x: r.x, z: r.z, rotY: r.rotY || 0, w: r.w, d: r.d, h: r.h, y: r.y, notes: r.reason, source: 'recomendacion' }, { silent, version });
    if (o) {
      o.recId = r.id;
      const b = this.project.base.objects.find((x) => x.id === o.id);
      if (b) {
        b.recId = r.id;
        // un lavamanos o una fuente reserva su espacio: lo que estorbe se corre
        if (isPlumbing(b)) {
          this._applyPlumbingRules(this.project.base.objects, b, { snap: false, quiet: silent });
          this.refresh3D({ animate: true });
        }
      }
      this.invalidateProposals();
      this.markDirty('project');
    }
    if (!silent) {
      if (this.activeTab === 'plant') this.renderPanel();
      this.refreshMarkers();
    }
    return o;
  }

  /** Agrega a la planta actual todas las mejoras recomendadas que faltan (en su mejor ubicación). */
  async addAllRecommendations() {
    const recs = plantRecommendations(this.project).filter((r) => !r.added);
    if (!recs.length) return toast('Todas las mejoras recomendadas ya están en la planta.', 'info');
    if (this.view !== 'base') await this.setView('base', { animate: false });
    this._pushUndo('base');
    for (const r of recs) this.addRecommendation(r, { silent: true, version: false });
    // lo que quede invadiendo el espacio de lavamanos/fuentes se corre
    const zones = this.project.base.objects.filter((x) => isPlumbing(x)).map((x) => reservedZone(x, 0.5));
    const wa = this.project.site.workArea;
    for (const t of this.project.base.objects) {
      if (t.fixed || isPlumbing(t) || (t.y || 0) > 0.6 || ['control_plagas', 'pediluvio'].includes(t.type)) continue;
      const inWa = wa && t.x >= wa.x0 && t.x <= wa.x1 && t.z >= wa.z0 && t.z <= wa.z1;
      pushOutOfZones(t, zones, inWa ? { x0: wa.x0 + 0.05, x1: wa.x1 - 0.05, z0: wa.z0 + 0.05, z1: wa.z1 - 0.05 } : null);
    }
    this.invalidateProposals();
    this.refresh3D({ animate: true });
    await this._version('add', `Mejoras recomendadas agregadas (${recs.length})`);
    this.markDirty('project');
    if (this.activeTab === 'plant') this.renderPanel();
    this.refreshMarkers();
    toast(`Se agregaron ${recs.length} mejoras a la planta actual. Puede deshacer con ↶.`, 'ok', { timeout: 5000 });
  }

  /** Reemplaza la planta base (calibración, restaurar, actualización por fotos) guardando versión. */
  async replaceBase({ site, objects, kind, label }) {
    this._pushUndo('base');
    if (site) this.project.site = site;
    this.project.base.objects = objects;
    this.project.base.aisle = null;
    this.project.base.zones = null;
    applyPlantConfig(this.project.site);
    this.invalidateProposals();
    this.view = 'base';
    this.previewVersion = null;
    this.viewer.setSite(this.project.site);
    this.viewer.clearObjects();
    this.refresh3D({ animate: false });
    await this._version(kind, label);
    this.markDirty('project');
    await this._flush();
    await this.refreshMarkers();
    this.renderBeltBar();
    this.renderPanel();
    toast(label, 'ok');
  }

  async applyPhotoUpdate({ additions, updates, removals, observations, photos, chosen }) {
    const objs = deepClone(this.project.base.objects);
    const byId = Object.fromEntries(objs.map((o) => [o.id, o]));
    for (const u of updates) {
      const o = byId[u.id];
      if (!o) continue;
      for (const k of ['x', 'z', 'rotY', 'w', 'd', 'h']) if (u[k] != null && Number.isFinite(u[k])) o[k] = u[k];
      if (u.name) o.name = u.name;
      o.notes = [o.notes, `Actualizado con foto: ${u.reason}`].filter(Boolean).join(' · ');
    }
    const removeIds = new Set(removals.map((r) => r.id));
    const kept = objs.filter((o) => !removeIds.has(o.id));
    for (const a of additions) kept.push(makeObject(a.type, { name: a.name, x: a.x, z: a.z, rotY: a.rotY, w: a.w, d: a.d, h: a.h, source: 'foto-ia', confidence: a.confidence, notes: a.evidence, userAdded: true }));
    if (observations.length) {
      const nums = chosen.map((c) => c.title).join(', ');
      this.project.observations = [...(this.project.observations || []), ...observations.map((o) => ({ ...o, id: `obs_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 6)}`, source: `IA · fotos ${nums}` }))];
    }
    // ubicar y marcar las fotos analizadas
    for (let i = 0; i < chosen.length; i++) {
      const ph = chosen[i];
      const loc = photos.find((x) => Math.round(x.index) === i + 1);
      const { src, thumb, builtin, ...rec } = ph;
      void src;
      void thumb;
      void builtin;
      rec.analyzed = true;
      if (loc && rec.x == null) Object.assign(rec, { x: loc.x, z: loc.z, yaw: loc.yaw, title: rec.title || loc.title, area: rec.area || loc.area });
      await updatePhoto(rec);
    }
    const n = additions.length + updates.length + removals.length;
    await this.replaceBase({ objects: kept, kind: 'fotos', label: `Actualizada con ${chosen.length} foto(s) nueva(s): ${n} cambio(s)` });
  }

  async upgradeBuiltin() {
    const def = plantDef(this.project);
    if (!def) return;
    const r = originalLayout(this.project);
    // se conserva lo que agregó el usuario; las recomendaciones agregadas pasan a su nueva ubicación
    const recs = Object.fromEntries(plantRecommendations(this.project).map((x) => [x.id, x]));
    const inVoid = (o) => (r.site.voids || []).some((v) => o.x > v.x0 && o.x < v.x1 && o.z > v.z0 && o.z < v.z1);
    const mine = deepClone(this.project.base.objects.filter((o) => o.source !== 'fotos' && !['hidrolavadora', 'manguera'].includes(o.type)));
    for (const o of mine) {
      const rec = o.recId && recs[o.recId];
      if (rec) Object.assign(o, { x: rec.x, z: rec.z, rotY: rec.rotY || 0 });
      else if (inVoid(o)) {
        // quedó afuera (p. ej. la sala ahora es más angosta): se trae al borde más cercano del área de trabajo
        const wa = r.site.workArea || { x0: 0, z0: 0, x1: r.site.width, z1: r.site.depth };
        const cl = (v, a, b) => Math.min(Math.max(v, a), Math.max(a, b));
        o.x = cl(o.x, wa.x0 + o.w / 2 + 0.45, wa.x1 - o.w / 2 - 0.45);
        o.z = cl(o.z, wa.z0 + o.d / 2 + 0.45, wa.z1 - o.d / 2 - 0.45);
      }
    }
    this.project.builtinVersion = def.version;
    this.project.description = def.description;
    if (r.site.crew) {
      S.staff = r.site.crew.recommended;
      this.project.staff = S.staff;
    }
    await this.replaceBase({ site: r.site, objects: [...r.objects, ...mine], kind: 'fotos', label: `Modelo actualizado a la versión ${def.version}` });
  }

  // ======================= Vistas / belts =======================
  async setView(view, { animate = true } = {}) {
    if (view !== 'version') this.previewVersion = null;
    this.view = view;
    if (view !== 'base' && view !== 'version') this.getProposal(view);
    this.editor.detach();
    this.refresh3D({ animate });
    this.renderBeltBar();
    this.renderPanel();
  }

  async applyBelt(belt) {
    if (belt === 'base') return this.setView('base');
    const prop = this.getProposal(belt);
    const fresh = prop._fresh;
    prop._fresh = false;
    this.showMoves = true;
    await this.setView(belt);
    clearTimeout(this._movesTimer);
    this._movesTimer = setTimeout(() => {
      if (this.view === belt && this.showMoves) {
        this.showMoves = false;
        this.viewer.setMoves([], false);
        if (this.activeTab === 'sigma') this.renderPanel();
      }
    }, 20000);
    if (fresh) {
      const label = `${beltById[belt].name}: propuesta automática`;
      const v = await P.addVersion(this.project, { kind: 'belt', label, belt, objects: prop.objects, site: prop.site, aisle: prop.aisle, zones: prop.zones, steps: prop.steps });
      this.versions.push(v);
    }
    const ma = prop.metricsAfter;
    const mb = prop.metricsBefore;
    toast(`${beltById[belt].name}: índice ${fmt(mb.score)} → ${fmt(ma.score)} · recorrido ${fmt(mb.travel)} → ${fmt(ma.travel)} m · ${prop.moves.length} movimientos. Revise cada paso en «Six Sigma».`, 'ok', { timeout: 6500 });
    if (this.activeTab !== 'sigma') this.openTab('sigma', !platform.isMobile);
  }

  async adoptProposal() {
    const cur = this.current();
    if (cur.kind !== 'belt' && cur.kind !== 'version') return;
    const ok = await confirmDialog('Adoptar como planta real', `La distribución «${cur.kind === 'belt' ? beltById[cur.belt].name : cur.label}» pasará a ser la planta actual (base). El historial conserva la versión anterior.`, 'Adoptar');
    if (!ok) return;
    this._pushUndo('base');
    this.project.base.objects = deepClone(cur.objects).map((o) => {
      if (o.proposed) {
        delete o.proposed;
        o.userAdded = true;
      }
      return o;
    });
    this.project.base.aisle = cur.aisle ? deepClone(cur.aisle) : null;
    this.project.base.zones = cur.zones ? deepClone(cur.zones) : null;
    if (cur.site) this.project.site = deepClone(cur.site);
    this.invalidateProposals();
    await this._version('adopt', `Adoptada: ${cur.kind === 'belt' ? beltById[cur.belt].name : cur.label}`);
    this.markDirty('project');
    await this.setView('base', { animate: false });
    toast('La propuesta ahora es la planta actual. Puede seguir mejorando desde aquí.', 'ok');
  }

  async previewVersionById(id) {
    const v = this.versions.find((x) => x.id === id);
    if (!v) return;
    this.previewVersion = v;
    await this.setView('version');
    toast(`Viendo versión: ${v.label}`, 'info', { timeout: 2500 });
  }

  async restoreVersion(id) {
    const v = this.versions.find((x) => x.id === id);
    if (!v) return;
    this._pushUndo('base');
    this.project.base.objects = deepClone(v.objects);
    this.project.base.aisle = v.aisle ? deepClone(v.aisle) : null;
    this.project.base.zones = v.zones ? deepClone(v.zones) : null;
    this.invalidateProposals();
    await this._version('restore', `Restaurada: ${v.label}`);
    this.markDirty('project');
    await this.setView('base');
  }

  async playEvolution() {
    if (!this.versions.length) return;
    const list = this.versions.slice(-25);
    toast(`Reproduciendo la evolución de la planta (${list.length} versiones)…`, 'info', { timeout: 3000 });
    for (const v of list) {
      this.previewVersion = v;
      this.view = 'version';
      this.refresh3D({ animate: true });
      this.renderBeltBar();
      $('#hint').classList.remove('hidden');
      $('#hint').textContent = `${new Date(v.ts).toLocaleString('es-CO')} · ${v.label}${v.metrics ? ` · índice ${fmt(v.metrics.score)}` : ''}`;
      await new Promise((r) => setTimeout(r, 2300));
    }
    $('#hint').classList.add('hidden');
    await this.setView('base');
  }

  toggleCompare(force) {
    this.compareOn = force ?? !this.compareOn;
    $('#tglCompare')?.classList.toggle('on', this.compareOn);
    $('#compareLabels').classList.toggle('hidden', !this.compareOn);
    if (!this.compareOn) return this.viewer.clearCompare();
    const cur = this.current();
    let left;
    let label;
    if (cur.kind === 'base') {
      const first = this.versions[0];
      left = first ? first.objects : cur.objects;
      label = first ? `Inicio: ${first.label}` : 'Planta actual';
    } else {
      left = this.project.base.objects;
      label = 'Planta actual';
    }
    $('#cmpLeft').textContent = label;
    $('#cmpRight').textContent = cur.kind === 'belt' ? beltById[cur.belt].name : cur.kind === 'version' ? cur.label : 'Planta actual';
    this.viewer.setCompare(left, label);
  }

  // ======================= Edición =======================
  _pushUndo(view = this.view) {
    const objs = view === 'base' ? this.project.base.objects : this.proposals[view]?.objects;
    if (!objs) return;
    this.undoStack.push({ view, objects: deepClone(objs), aisle: view === 'base' ? deepClone(this.project.base.aisle) : null });
    if (this.undoStack.length > 60) this.undoStack.shift();
    this.redoStack = [];
  }

  undo() {
    const e = this.undoStack.pop();
    if (!e) return toast('Nada que deshacer.');
    const target = e.view === 'base' ? this.project.base : this.proposals[e.view];
    if (!target) return;
    this.redoStack.push({ view: e.view, objects: deepClone(target.objects) });
    target.objects = e.objects;
    if (e.view === 'base') this.invalidateProposals();
    this.markDirty('project');
    if (this.view !== e.view) this.setView(e.view, { animate: true });
    else this.refresh3D({ animate: true });
    this.renderPanel();
  }

  redo() {
    const e = this.redoStack.pop();
    if (!e) return toast('Nada que rehacer.');
    const target = e.view === 'base' ? this.project.base : this.proposals[e.view];
    if (!target) return;
    this.undoStack.push({ view: e.view, objects: deepClone(target.objects) });
    target.objects = e.objects;
    if (e.view === 'base') this.invalidateProposals();
    this.markDirty('project');
    this.refresh3D({ animate: true });
    this.renderPanel();
  }

  /** Aplica una modificación a los objetos editables de la vista actual. */
  mutate(fn, { animate = true, version = null } = {}) {
    if (!this.isEditable()) {
      toast('Está viendo una versión del historial. Restáurela o vuelva a la planta actual para editar.', 'warn');
      return false;
    }
    const objs = this.editableObjects();
    if (!objs) return false;
    this._pushUndo();
    fn(objs);
    if (this.view === 'base') {
      this.invalidateProposals();
      this.markDirty('project');
    }
    this.refresh3D({ animate });
    if (version) this._version(version.kind || 'edit', version.label);
    this.renderPanel();
    return true;
  }

  _commitTransform(o) {
    const objs = this.editableObjects();
    const i = objs?.findIndex((x) => x.id === o.id);
    if (i == null || i < 0) return;
    this._pushUndo();
    objs[i] = { ...objs[i], ...o };
    this._applyPlumbingRules(objs, objs[i]);
    this.viewer.updateObject(objs[i]);
    this.editor.attach(o.id);
    if (this.view === 'base') {
      this.invalidateProposals();
      this.markDirty('project');
      clearTimeout(this._manualVersionTimer);
      this._manualVersionTimer = setTimeout(() => this._version('edit', 'Edición manual'), 15000);
    }
    this.computeAnalytics();
    this.renderHUD();
    this._renderPropsLive(objs[i]);
  }

  /**
   * Lavamanos y fuentes de agua llevan tubería: al moverlos se pegan a la pared más cercana, y
   * cualquier otro objeto que caiga en su espacio reservado se corre lo mínimo para dejarlo libre.
   */
  _applyPlumbingRules(objs, moved, { snap = true, quiet = false } = {}) {
    const site = this.current().site;
    if (isPlumbing(moved) && snap) {
      const snap = snapToWall(moved, site);
      if (snap) {
        Object.assign(moved, { x: snap.x, z: snap.z, rotY: snap.rotY, rotX: 0, rotZ: 0, y: 0 });
        this.viewer.updateObject(moved);
        toast(`${moved.name}: pegado a la pared (lleva tubería). Su espacio queda reservado.`, 'info', { timeout: 3500 });
      } else toast(`${moved.name} lleva tubería: ubíquelo junto a una pared.`, 'warn', { timeout: 4000 });
    }
    const zones = objs.filter((x) => isPlumbing(x) && (x.y || 0) < 0.6).map((x) => reservedZone(x, 0.5));
    const wa = site.workArea;
    const bounds = wa ? { x0: wa.x0 + 0.05, x1: wa.x1 - 0.05, z0: wa.z0 + 0.05, z1: wa.z1 - 0.05 } : { x0: 0.05, x1: site.width - 0.05, z0: 0.05, z1: site.depth - 0.05 };
    const targets = isPlumbing(moved) ? objs.filter((x) => !x.fixed && !isPlumbing(x) && (x.y || 0) < 0.6 && !['control_plagas', 'pediluvio'].includes(x.type)) : [moved];
    const pushed = [];
    for (const t of targets) {
      if (isPlumbing(t) || t.fixed) continue;
      const inB = (x) => x.x >= bounds.x0 && x.x <= bounds.x1 && x.z >= bounds.z0 && x.z <= bounds.z1;
      if (pushOutOfZones(t, zones, inB(t) ? bounds : null)) {
        this.viewer.updateObject(t);
        pushed.push(t.name);
      }
    }
    if (pushed.length && !quiet) toast(`Espacio reservado para lavamanos/fuentes: se corrió ${pushed.slice(0, 3).join(', ')}${pushed.length > 3 ? '…' : ''}.`, 'info', { timeout: 4000 });
  }

  updateSelected(patch, { rebuild = true } = {}) {
    const objs = this.editableObjects();
    const o = objs?.find((x) => x.id === this.selection);
    if (!o) return;
    this.mutate((list) => {
      const t = list.find((x) => x.id === o.id);
      Object.assign(t, patch);
    }, { animate: false });
    if (rebuild) this.select(o.id);
  }

  select(id) {
    this.selection = id;
    this.viewer.select(id);
    if (id && this.isEditable() && this.toolMode !== 'select') this.editor.attach(id);
    else this.editor.detach();
    const o = id ? this.current().objects.find((x) => x.id === id) : null;
    renderProps(this, o);
  }

  _renderPropsLive(o) {
    if (o.id === this.selection) renderProps(this, o, { live: true });
  }

  setTool(mode) {
    this.toolMode = mode;
    $$('#toolbar [data-tool]').forEach((b) => b.classList.toggle('on', b.dataset.tool === mode));
    if (mode === 'select') this.editor.detach();
    else {
      this.editor.setMode(mode);
      if (this.selection && this.isEditable()) this.editor.attach(this.selection);
    }
  }

  addObject(type, props = {}, { silent = false, version = true } = {}) {
    const t = getType(type);
    const objs = this.editableObjects();
    if (!objs) return null;
    let pos = { x: props.x, z: props.z };
    if (pos.x == null || pos.z == null) pos = suggestPosition(type, this.current().objects, this.current().site);
    const same = objs.filter((o) => o.type === type).length;
    const o = makeObject(type, { ...props, x: pos.x, z: pos.z, userAdded: true, source: props.source || 'usuario', name: props.name || (same ? `${t.name} ${same + 1}` : t.name) });
    // Las adiciones del usuario siempre se guardan en la planta base (memoria), aunque se esté viendo un belt.
    const addToBase = this.view !== 'base';
    if (addToBase) {
      this.project.base.objects.push(deepClone(o));
      const belt = this.view;
      this.invalidateProposals();
      this.markDirty('project');
      this.getProposal(belt);
      this.refresh3D({ animate: true });
    } else {
      this.mutate((list) => list.push(o));
    }
    if (version) this._version('add', `Agregado: ${o.name}${o.fixed ? ' (ubicación fija)' : ''}`);
    if (!silent) toast(`${t.icon} ${o.name} agregado${o.fixed ? ' en la ubicación indicada (se respetará en las optimizaciones)' : ''}.`, 'ok');
    this.select(o.id);
    return o;
  }

  duplicateSelected() {
    const o = this.current().objects.find((x) => x.id === this.selection);
    if (!o) return;
    this.addObject(o.type, { ...o, id: undefined, x: o.x + 1, z: o.z + 1, name: `${o.name} (copia)`, fixed: false });
  }

  deleteSelected() {
    const id = this.selection;
    const o = this.current().objects.find((x) => x.id === id);
    if (!o) return;
    this.select(null);
    if (this.view !== 'base') {
      // eliminar también de la planta base para que persista
      this.project.base.objects = this.project.base.objects.filter((x) => x.id !== id);
      this.invalidateProposals();
      this.markDirty('project');
      this.refresh3D({ animate: true });
    } else this.mutate((list) => list.splice(list.findIndex((x) => x.id === id), 1));
    this._version('delete', `Eliminado: ${o.name}`);
    toast(`${o.name} eliminado.`, 'info', { action: { label: 'Deshacer', run: () => this.undo() } });
  }

  // ======================= Persistencia =======================
  markDirty(what) {
    this._dirty.add(what);
    this.autosave();
  }

  async _flush() {
    const d = [...this._dirty];
    this._dirty.clear();
    this.project.staff = S.staff;
    if (d.includes('project')) await P.saveProject(this.project);
    if (d.includes('inventory')) await P.saveInventory(this.inventory);
    if (d.includes('production')) await P.saveProduction(this.production);
  }

  async _version(kind, label) {
    clearTimeout(this._manualVersionTimer);
    const b = this.project.base;
    const v = await P.addVersion(this.project, { kind, label, belt: 'base', objects: b.objects, aisle: b.aisle, zones: b.zones });
    this.versions.push(v);
    if (this.activeTab === 'history') this.renderPanel();
    return v;
  }

  async saveSettings() {
    await store.setSetting('settings', this.settings);
  }

  // ======================= Comandos (texto / voz) =======================
  async execute(text) {
    text = (text || '').trim();
    if (!text) return;
    const ctx = { objects: this.current().objects, selectedId: this.selection, inventory: this.inventory };
    const r = parseCommand(text, ctx);
    if (r.understood) return this.runActions(r.actions, text);
    if (this.settings.apiKey && this.settings.useAI) {
      const t = toast('Consultando a Claude para interpretar la orden…', 'info', { timeout: 30000 });
      try {
        const res = await interpretCommand(this.settings.apiKey, { text, context: commandContext({ ...this.project, base: { objects: this.current().objects } }, this.inventory, this.production), model: this.settings.model });
        t.remove();
        const acts = res.actions.map((a) => this._normalizeAIAction(a));
        if (res.reply) toast(res.reply, 'info');
        return this.runActions(acts, text);
      } catch (e) {
        t.remove();
        return toast(`No se pudo interpretar con IA: ${describeApiError(e)}`, 'err');
      }
    }
    toast(`No entendí la orden. Pruebe, por ejemplo:\n• ${exampleCommands().slice(0, 5).join('\n• ')}\n(Con una clave de API en Ajustes, Claude interpreta órdenes libres.)`, 'warn', { timeout: 9000 });
  }

  _normalizeAIAction(a) {
    const out = { ...a };
    for (const k of Object.keys(out)) if (out[k] === null) delete out[k];
    const objs = this.current().objects;
    if (a.target) {
      const t = objs.find((o) => o.name.toLowerCase() === a.target.toLowerCase()) || objs.find((o) => o.name.toLowerCase().includes(a.target.toLowerCase()));
      out.target = t?.id;
    }
    if (a.action === 'inventory_adjust' || a.action === 'inventory_query') {
      const hit = a.item ? findItem(withoutLots(this.inventory), a.item, a.warehouse || null) || findItem(withoutLots(this.inventory), a.item) : null;
      out.item = hit?.item.id || null;
      out.warehouse = hit?.warehouseId || a.warehouse;
    }
    return out;
  }

  async runActions(actions, original = '') {
    for (const a of actions) {
      try {
        await this._run(a, original);
      } catch (e) {
        console.error(e);
        toast(`No se pudo ejecutar: ${e.message}`, 'err');
      }
    }
  }

  _spotNear(ref, w, d) {
    const probe = { w, d, rotY: 0 };
    const objs = this.current().objects;
    const site = this.current().site;
    for (let r = 0; r < 25; r += 0.5)
      for (let k = 0; k < 16; k++) {
        const x = ref.x + Math.cos((k / 16) * Math.PI * 2) * r;
        const z = ref.z + Math.sin((k / 16) * Math.PI * 2) * r;
        const f = footprint({ ...probe, x, z });
        if (f.x0 < 0.3 || f.z0 < 0.3 || f.x1 > site.width - 0.3 || f.z1 > site.depth - 0.3) continue;
        if (objs.every((o) => {
          const g = footprint(o);
          return !(f.x0 < g.x1 + 0.3 && f.x1 > g.x0 - 0.3 && f.z0 < g.z1 + 0.3 && f.z1 > g.z0 - 0.3);
        })) return { x: Math.round(x * 4) / 4, z: Math.round(z * 4) / 4 };
      }
    return { x: ref.x, z: ref.z };
  }

  async _run(a) {
    const objs = this.current().objects;
    const find = (id) => objs.find((o) => o.id === id);
    switch (a.action) {
      case 'add': {
        const t = getType(a.type);
        const w = a.w || t.w;
        const d = a.d || t.d;
        const props = { w, d, h: a.h || t.h, fixed: !!a.fixed, name: a.name || null, source: 'comando' };
        const count = Math.max(1, a.count || 1);
        if (a.here && !this.lastFloorPoint && !this.selection) {
          toast(`Toque en la planta el lugar donde desea colocar: ${t.name}.`, 'info', { timeout: 6000 });
          this._placementHint(t.name);
          this.editor.startPlacement(a.type, props, (type, pp) => {
            $('#hint').classList.add('hidden');
            this.addObject(type, { ...pp, fixed: true });
          });
          return;
        }
        for (let i = 0; i < count; i++) {
          let ref = null;
          if (a.x != null && a.z != null) ref = { x: a.x, z: a.z };
          else if (a.near) ref = find(a.near);
          else if (a.here) ref = this.lastFloorPoint || find(this.selection);
          else if (a.zone) {
            const zo = objs.filter((o) => zoneOf(o) === a.zone);
            if (zo.length) ref = zo.reduce((b, o) => (o.w * o.d > b.w * b.d ? o : b));
          }
          const pos = ref ? this._spotNear(ref, w, d) : suggestPosition(a.type, this.current().objects, this.current().site);
          this.addObject(a.type, { ...props, ...pos }, { silent: i < count - 1 });
        }
        return;
      }
      case 'move': {
        const o = find(a.target);
        if (!o) return toast('No encontré el objeto a mover.', 'warn');
        let nx = o.x + (a.dx || 0);
        let nz = o.z + (a.dz || 0);
        let fixed = o.fixed;
        if (a.x != null && a.z != null) [nx, nz, fixed] = [a.x, a.z, true];
        else if (a.near) {
          const n = find(a.near);
          if (n) ({ x: nx, z: nz } = this._spotNear(n, o.w, o.d));
          fixed = true;
        } else if (a.zone) {
          const zo = objs.filter((x) => zoneOf(x) === a.zone && x.id !== o.id);
          if (zo.length) {
            const big = zo.reduce((b, x) => (x.w * x.d > b.w * b.d ? x : b));
            ({ x: nx, z: nz } = this._spotNear(big, o.w, o.d));
          }
          fixed = true;
        }
        this.mutate((list) => Object.assign(list.find((x) => x.id === o.id), { x: nx, z: nz, fixed }), { version: { kind: 'command', label: `Movido: ${o.name}` } });
        this.select(o.id);
        return toast(`${o.name} movido a (${fmt(nx)}; ${fmt(nz)}).`, 'ok');
      }
      case 'rotate': {
        const o = find(a.target);
        if (!o) return toast('No encontré el objeto a rotar.', 'warn');
        const key = a.axis === 'x' ? 'rotX' : a.axis === 'z' ? 'rotZ' : 'rotY';
        this.mutate((list) => {
          const t = list.find((x) => x.id === o.id);
          t[key] = (((t[key] || 0) + (a.angle ?? 90)) % 360 + 360) % 360;
        }, { version: { kind: 'command', label: `Rotado: ${o.name}` } });
        this.select(o.id);
        return toast(`${o.name} rotado ${a.angle ?? 90}°.`, 'ok');
      }
      case 'delete': {
        if (!find(a.target)) return toast('No encontré el objeto a eliminar.', 'warn');
        this.selection = a.target;
        return this.deleteSelected();
      }
      case 'resize': {
        const o = find(a.target);
        if (!o) return;
        this.mutate((list) => Object.assign(list.find((x) => x.id === o.id), { w: a.w || o.w, d: a.d || o.d, h: a.h || o.h }), { version: { kind: 'command', label: `Redimensionado: ${o.name}` } });
        return toast(`${o.name}: ${a.w || o.w} × ${a.d || o.d} × ${a.h || o.h} m.`, 'ok');
      }
      case 'inventory_adjust': {
        if (!a.item) return toast('No encontré ese ítem en el inventario.', 'warn');
        const hit = itemById(this.inventory, a.item);
        if (!hit) return toast('No encontré ese ítem en el inventario.', 'warn');
        let qty = a.qty;
        if (qty == null) {
          // «botamos el KCl» sin decir cuánto: se pregunta
          const ans = await promptDialog(hit.item.name, `¿Cuánto? (${hit.item.unit}; hay ${fmt(hit.item.qty, 2)})`, String(hit.item.qty));
          qty = ans == null ? NaN : parseFloat(ans.replace(',', '.'));
          if (!Number.isFinite(qty)) return;
        }
        applyMove(this, a.item, a.reason || (qty >= 0 ? 'compra' : 'uso'), Math.abs(qty), { note: 'por texto o voz' });
        return;
      }
      case 'inventory_query': {
        if (a.item) {
          const it = itemById(this.inventory, a.item)?.item;
          if (!it) return toast('No encontré ese ítem en el inventario.', 'warn');
          const d = drawerById[it.drawer];
          const st = stockState(it);
          return toast(`${d.icon} ${it.name}: ${fmt(it.qty, 2)} ${it.unit} en ${placeById[d.place].name} › ${d.name}${it.min ? ` (mínimo ${fmt(it.min, 2)})` : ''}${st !== 'ok' ? ` ⚠️ ${STATE_LABEL[st].toLowerCase()}` : ''}.`, 'info', { timeout: 7000, action: { label: 'Ver', run: () => this.openPlace(d.place, d.id, it.id) } });
        }
        return this.openWarehouse(a.warehouse);
      }
      case 'crates_in': {
        const finca = a.finca || (await promptDialog('¿De qué finca son las canastas?', 'Finca', ''))?.trim();
        if (!finca) return toast('Sin finca no se guardaron las canastas.', 'warn');
        return addCrates(this, finca, a.qty);
      }
      case 'crates_out':
        return sendCrates(this, a.qty, a.finca || null);
      case 'low_query': {
        const low = lowStock(this.inventory).filter((l) => {
          const d = drawerById[l.item.drawer];
          return (!a.place || d?.place === a.place) && (!a.drawer || d?.id === a.drawer);
        });
        const where = a.place ? ` en ${a.drawer ? drawerById[a.drawer].name.toLowerCase() : placeById[a.place].name.toLowerCase()}` : '';
        const see = { label: 'Ver', run: () => (a.place ? this.openPlace(a.place, a.drawer || drawerById[low[0]?.item.drawer]?.id || null) : this.openTab('inventory')) };
        if (!low.length) return toast(`✅ No falta nada${where} según lo anotado.`, 'ok', { action: see });
        return toast(`🛒 Hay que reponer${where} (${low.length}): ${low.slice(0, 6).map((l) => `${l.item.name} (${l.item.qty > 0 ? `${l.item.qty === 1 ? 'queda' : 'quedan'} ${fmt(l.item.qty, 1)} ${l.item.unit}` : 'no hay'})`).join(', ')}${low.length > 6 ? '…' : ''}`, 'warn', { timeout: 10000, action: see });
      }
      case 'crates_query': {
        const c = coldStock(this.inventory);
        if (!c.crates) return toast('No hay canastas anotadas en el cuarto frío.', 'info', { action: { label: 'Ver', run: () => this.openPlace('cuarto_frio') } });
        const old = c.lots.filter((l) => l.hours > COLD_HOURS);
        return toast(`❄️ En el cuarto frío hay ${fmt(c.crates, 1)} canastas (${fmt(c.kg, 0)} kg): ${c.lots.slice(0, 5).map((l) => `${l.finca} ${fmt(l.crates, 1)}`).join(', ')}${c.lots.length > 5 ? '…' : ''}.${old.length ? ` ⚠️ ${old.map((l) => l.finca).join(', ')}: más de ${COLD_HOURS} h.` : ''}`, old.length ? 'warn' : 'info', { timeout: 9000, action: { label: 'Ver', run: () => this.openPlace('cuarto_frio') } });
      }
      case 'open_place':
        return this.openPlace(a.place, a.drawer || null);
      case 'go_to':
        return this.goTo(a.place);
      case 'production_order': {
        const finca = a.finca || (await promptDialog('¿De qué finca son las latas?', 'Finca', ''))?.trim();
        if (!finca) return toast('Sin finca no se agregó a la lista.', 'warn');
        addOrder(this, { finca, variety: a.variety || '', qty: a.qty, unit: a.unit || 'lata', date: a.date || dayKey(), time: a.time || '' });
        if (this.activeTab !== 'production') this.openTab('production', false);
        return;
      }
      case 'orders_query': {
        const d = a.date || dayKey();
        const list = (this.production.orders || []).filter((o) => o.date === d);
        if (!list.length) return toast(`No hay latas solicitadas para el ${shortDay(d)}.`, 'info', { action: { label: 'Ver lista', run: () => this.openTab('production') } });
        const sm = daySummary(list, this.production.units, this.analytics.throughput);
        return toast(`${shortDay(d)}: ${fmt(sm.latas, 1)} latas de ${list.length} finca(s) → ≈ ${fmt(sm.mean, 1)} canastas de ${fmt(this.production.units.kgPerCaja)} kg. Prepare ${sm.prep}.${sm.hours != null ? ` Línea ≈ ${fmt(sm.hours, 1)} h.` : ''}`, 'info', { timeout: 9000, action: { label: 'Ver lista', run: () => this.openTab('production') } });
      }
      case 'crates_for': {
        const u = this.production.units;
        const cv = convert(a.qty, a.unit || 'lata', u);
        const c = cratesFor(cv.latas, u);
        return toast(`${fmt(a.qty, 2)} ${unitLabel(a.unit || 'lata', a.qty)} = ${fmt(cv.latas, 1)} latas = ${fmt(cv.kg, 0)} kg → ≈ ${fmt(c.mean, 1)} canastas de ${fmt(u.kgPerCaja)} kg (${fmt(c.min, 1)}–${fmt(c.max, 1)}): ${c.full} llenas${c.partialKg ? ` + 1 de ~${fmt(c.partialKg, 0)} kg` : ''}. Prepare ${c.prep}.`, 'info', { timeout: 9000 });
      }
      case 'production_register': {
        const u = this.production.units;
        const c = convert(a.qty, a.unit, u);
        if (a.kind === 'recepcion' && a.finca) {
          // llegada de una finca: lote (con su recepción) y, si estaba en la lista, el pedido queda recibido
          const prod = this.production;
          prod.orders ||= [];
          const o = findPendingOrder(prod.orders, a.finca);
          const finca = o?.finca || a.finca;
          const b = registerBatch(this, { finca, color: o?.color || suggestColor(finca, dayKey(), prod.orders, prod.batches || []), qty: a.qty, unit: a.unit, note: o?.variety || '' });
          if (o) receiveOrder(o, b);
          this.markDirty('production');
          this._boxesArrival(c, a.kind);
          const d = o ? b.latas - o.latas : 0;
          toast(o ? `${finca}: llegaron ${fmt(b.latas, 1)} de ${fmt(o.latas, 1)} latas solicitadas (${d >= 0 ? '+' : ''}${fmt(d, 1)}) → ≈ ${fmt(b.expected.mean, 1)} canastas.` : `${finca} no estaba en la lista de latas solicitadas: quedó como lote sin pedido (≈ ${fmt(b.expected.mean, 1)} canastas).`, o ? 'ok' : 'warn', { timeout: 8000 });
          showConversion(this, c, a.kind);
          if (this.activeTab === 'production') this.renderPanel();
          return;
        }
        const e = makeEntry(a.kind, a.qty, a.unit, u);
        this.production.entries.push(e);
        this.markDirty('production');
        // reflejar en inventario
        if (a.kind === 'recepcion') {
          // en una planta de cereza lo que llega son sacos por procesar; en las demás, café en saco
          if (this.current().site.crateFlow) {
            cherrySacks(this.inventory, Math.round(c.sacos * 100) / 100, 'recepción');
            this.inventoryChanged({ item: null, reason: 'produccion', delta: c.sacos });
          } else this._invAddCoffee('materia_prima', /pergamino|sacos de cafe/i, c.sacos);
        }
        if (a.kind === 'produccion') this._invAddCoffee('producto_terminado', /20 kg/i, c.totalCajas);
        if (a.kind === 'despacho') this._invAddCoffee('producto_terminado', /20 kg/i, -c.totalCajas);
        this._boxesArrival(c, a.kind);
        showConversion(this, c, a.kind);
        if (this.activeTab === 'production') this.renderPanel();
        return;
      }
      case 'convert': {
        const c = convert(a.qty, a.unit || 'kg', this.production.units);
        return showConversion(this, c, null);
      }
      case 'set_staff': {
        const max = this.analytics.staff.maxUseful;
        S.staff = Math.max(1, Math.min(max, Math.round(a.staff)));
        this.markDirty('project');
        this.refresh3D();
        if (this.activeTab === 'staff') this.renderPanel();
        return toast(`Simulación con ${S.staff} persona(s): ≈ ${Math.round(this.analytics.throughput)} kg/h.${a.staff > max ? ` (El máximo útil para esta planta es ${max}.)` : ''}`, 'ok');
      }
      case 'apply_belt':
        return this.applyBelt(a.belt || 'black');
      case 'navigate':
        return this.setNavMode(a.mode || 'orbit');
      case 'open_warehouse':
        return this.openWarehouse(a.warehouse);
      case 'answer':
        return toast(a.text || '', 'info', { timeout: 8000 });
      default:
        return toast(`Acción no soportada: ${a.action}`, 'warn');
    }
  }

  _invAddCoffee(whId, rx, qty) {
    const it = (this.inventory.warehouses[whId] || []).find((i) => rx.test(i.name));
    if (!it || !qty) return;
    adjustItem(this.inventory, whId, it.id, Math.round(qty * 100) / 100, 'producción');
    this.inventoryChanged({ item: it, reason: 'produccion', delta: qty });
  }

  /** Animación 3D: las cajas de 20 kg aparecen en el muelle de recepción. */
  _boxesArrival(c, kind) {
    const site = this.current().site;
    const dock = kind === 'despacho' ? site.dockOut || { x: site.width, z: site.depth / 2 } : site.dockIn || { x: 0, z: site.depth / 2 };
    const g = new THREE.Group();
    const n = Math.min(60, c.totalCajas);
    const geo = new THREE.BoxGeometry(0.4, 0.3, 0.3);
    const matFull = new THREE.MeshStandardMaterial({ color: '#c9a06a', roughness: 0.9 });
    const matPart = new THREE.MeshStandardMaterial({ color: '#ffb74d', roughness: 0.9, transparent: true, opacity: 0.8 });
    const inward = dock.x < 1 ? 1 : dock.x > site.width - 1 ? -1 : 0;
    const items = [];
    for (let i = 0; i < n; i++) {
      const partial = i === n - 1 && c.restoKg > 0;
      const m = new THREE.Mesh(geo, partial ? matPart : matFull);
      const col = i % 4;
      const row = Math.floor(i / 4) % 3;
      const lay = Math.floor(i / 12);
      const tx = dock.x + inward * (1.6 + row * 0.45);
      const tz = dock.z - 0.7 + col * 0.45;
      const ty = 0.15 + lay * 0.31;
      m.position.set(tx, ty + 6 + i * 0.15, tz);
      m.castShadow = true;
      g.add(m);
      items.push({ m, ty, t: -i * 0.05 });
    }
    this.viewer.extraGroup.add(g);
    let life = 0;
    const off = this.viewer.onUpdate((dt) => {
      life += dt;
      for (const it of items) {
        it.t += dt;
        if (it.t > 0) it.m.position.y = Math.max(it.ty, it.m.position.y - dt * 9);
      }
      if (life > 14) {
        this.viewer.extraGroup.remove(g);
        geo.dispose();
        off();
      }
    });
    this.viewer.flyTo(new THREE.Vector3(dock.x + inward * 2, 0, dock.z), this.nav.mode === 'walk' ? null : this.nav.orbit, { distance: 9, height: 6 });
  }

  // ======================= Voz =======================
  async startVoice() {
    const btn = $('#btnMic');
    if (btn.classList.contains('rec')) {
      stopDictation();
      return;
    }
    btn.classList.add('rec');
    const inp = $('#cmdInput');
    try {
      const text = await dictate({ onPartial: (t) => (inp.value = t) });
      btn.classList.remove('rec');
      if (text) {
        inp.value = text;
        await this.execute(text);
        inp.value = '';
      }
    } catch (e) {
      btn.classList.remove('rec');
      toast(voiceHelp(e), 'warn', { timeout: 8000 });
      inp.focus();
    }
  }

  // ======================= Lugares con inventario (gavetas, estantes, cuarto frío) =======================
  /** Abre un lugar en 3D. from = mueble de la planta desde el que se entra (para acercar la cámara). */
  openPlace(placeId, drawerId = null, itemId = null, from = null) {
    const p = placeById[placeId];
    if (!p) return;
    const drawer = drawerId && drawerById[drawerId]?.place === placeId ? drawerId : p.drawers[0].id;
    inventoryUI.open = itemId;
    inventoryUI.reason = null;
    if (this.placeState?.place === placeId && this.placeView) {
      this.placeState = { place: placeId, drawer };
      this.placeView.setDrawer(drawer);
      renderPlaceSide(this);
      if (itemId) this.placeView.focusItem(itemId);
      return;
    }
    this.closePlace({ back: false });
    this.closeSheet();
    this.placeState = { place: placeId, drawer };
    const show = () => {
      if (this.placeState?.place !== placeId || this.placeView) return;
      const ov = $('#whOverlay');
      ov.classList.remove('hidden');
      ov.style.setProperty('--pc', p.color);
      $('#whTitle').textContent = `${p.icon} ${p.name}`;
      this.viewer.renderer.setAnimationLoop(null);
      this.placeView = new PlaceView($('#whCanvas'), {
        place: p,
        inventory: this.inventory,
        drawer: this.placeState.drawer,
        quality: this.viewer.qualityName === 'low' ? 'low' : 'medium',
        onDrawer: (id) => this.openPlace(placeId, id),
        onItem: (id) => {
          const it = itemById(this.inventory, id)?.item;
          if (it) this.openPlace(placeId, it.drawer, id);
        }
      });
      renderPlaceSide(this);
      this._placeInfo();
      if (itemId) this.placeView.focusItem(itemId);
    };
    // desde la vista 3D la cámara se acerca al mueble y después se abre
    const anchor = from || placeAnchor(placeId, this.current().objects);
    if (anchor && this.nav.mode === 'orbit' && !this.compareOn) {
      const cam = this.viewer.camera.position.clone();
      this._beforePlace = { cam, target: this.nav.orbit.target.clone() };
      this.viewer.flyTo(new THREE.Vector3(anchor.x, 0.8, anchor.z), this.nav.orbit, { distance: 2.6, height: 2.8, duration: 0.55 });
      setTimeout(show, 480);
    } else show();
  }

  /** Compatibilidad: abrir por almacén («abre el almacén de seguridad»). */
  openWarehouse(whId, itemId = null) {
    const it = itemId ? itemById(this.inventory, itemId)?.item : null;
    const d = it ? drawerById[it.drawer] : drawerOfWarehouse(whId);
    if (d) this.openPlace(d.place, d.id, itemId);
  }

  closePlace({ back = true } = {}) {
    if (this.placeView) {
      this.placeView.dispose();
      this.placeView = null;
      this.viewer.renderer.setAnimationLoop(this.viewer._loop);
    }
    const had = !!this.placeState;
    this.placeState = null;
    $('#whOverlay').classList.add('hidden');
    $('#whSide').innerHTML = '';
    if (back && this._beforePlace) this.viewer.moveCamera(this._beforePlace.cam, this._beforePlace.target, this.nav.orbit, 0.6);
    this._beforePlace = null;
    if (had && this.activeTab === 'inventory') this._renderPanelKeepScroll();
  }

  _placeInfo() {
    const st = this.placeState;
    if (!st) return;
    const low = lowStock(this.inventory).filter((l) => drawerById[l.item.drawer]?.place === st.place).length;
    let s = low ? `⚠️ ${low} por reponer` : '✅ Nada por reponer';
    if (st.place === 'cuarto_frio') {
      const r = this.inventory.coldRoom.readings?.[0];
      const c = coldStock(this.inventory);
      s = `${fmt(c.crates, 1)} canastas · ${fmt(c.kg, 0)} kg${r ? ` · 🌡️ ${fmt(r.c, 1)} °C` : ''}`;
    }
    $('#whInfo').textContent = s;
  }

  /** Todo cambio del inventario pasa por aquí: guardar, animar el lugar abierto y refrescar rótulos y paneles. */
  inventoryChanged(change = {}) {
    this.markDirty('inventory');
    this._syncStock3D();
    if (this.placeState) {
      const it = change.item && itemById(this.inventory, change.item.id)?.item;
      if (it && drawerById[it.drawer].place === this.placeState.place && it.drawer !== this.placeState.drawer) {
        this.placeState.drawer = it.drawer;
        this.placeView?.setDrawer(it.drawer);
      }
      this.placeView?.sync(change);
      renderPlaceSide(this);
      this._placeInfo();
    } else if (['inventory', 'production'].includes(this.activeTab)) this._renderPanelKeepScroll();
    if (this.selection) renderProps(this, this.current().objects.find((o) => o.id === this.selection));
  }

  _renderPanelKeepScroll() {
    const el = $('#panel');
    const y = el.scrollTop;
    this.renderPanel();
    el.scrollTop = y;
  }

  /** Lista de lugares a los que se puede ir caminando. */
  openGoMenu() {
    const objs = this.current().objects;
    const list = Object.values(placeById).filter((p) => placeAnchor(p.id, objs));
    const extra = [['entrada', '🚪', 'Entrada'], ['linea', '🍒', 'Línea de flotación y secado'], ['bano', '🚻', 'Baño']].filter(([id]) => this._goTarget(id));
    const m = modal({ title: '🚶 Ir a…', body: [...extra.map(([id, ic, n]) => [id, ic, n]), ...list.map((p) => [p.id, p.icon, p.name])].map(([id, ic, n]) => `<button class="list-btn" data-to="${id}">${ic} ${h(n)}</button>`).join(''), footer: null });
    $$('[data-to]', m.root).forEach((b) => (b.onclick = () => {
      m.close();
      this.goTo(b.dataset.to);
    }));
  }

  _goTarget(id) {
    const objs = this.current().objects;
    const site = this.current().site;
    if (id === 'entrada') return site.dockIn ? { x: site.dockIn.x, z: site.dockIn.z, w: 0.1, d: 0.1 } : null;
    if (id === 'linea') return objs.find((o) => o.type === 'lavadora_burbujas') || null;
    if (id === 'bano') return objs.find((o) => ['bano', 'inodoro', 'sanitario'].includes(o.type)) || null;
    return placeAnchor(id, objs);
  }

  /** Camina hasta un lugar por el camino libre más corto (sin atravesar muros ni equipos). */
  goTo(id) {
    const o = this._goTarget(id);
    if (!o) return toast('Ese lugar no está en esta planta.', 'warn');
    this.select(null);
    this.closeSheet();
    if (this.placeState) this.closePlace({ back: false });
    if (this.nav.mode !== 'walk') this.setNavMode('walk', { quiet: true });
    if (!this.nav.walkTo(o)) toast('No encontré un camino libre hasta allá.', 'warn');
  }

  // ======================= Navegación =======================
  setNavMode(mode, { quiet = false } = {}) {
    this.nav.setMode(mode);
    this.viewer.setWalkMode(mode === 'walk');
    document.body.classList.toggle('walking', mode === 'walk');
    $$('#viewModes button').forEach((b) => b.classList.toggle('on', b.dataset.mode === mode));
    const walk = mode === 'walk';
    $('#joystick').classList.toggle('hidden', !(walk && platform.isMobile));
    $('#btnGo').classList.toggle('hidden', !walk);
    if (walk) {
      this.editor.detach();
      if (!quiet) toast(platform.isMobile ? 'Joystick para caminar, arrastre para mirar, o toque el piso para ir hasta allá. Cerca de un mueble aparece el botón para abrirlo.' : 'W A S D o flechas para caminar, arrastre para mirar, clic en el piso para ir hasta allá, Shift para correr, E para abrir gavetas.', 'info', { timeout: 6000 });
    } else $('#walkActions').classList.add('hidden');
  }

  _walkProbe() {
    if (this.nav.mode !== 'walk') return;
    this._probeT = (this._probeT || 0) + 1;
    if (this._probeT % 15) return;
    const o = this.nav.nearestInFront(3.2);
    const btn = $('#btnInteract');
    const box = $('#walkActions');
    if (!o) {
      box.classList.add('hidden');
      this._nearObj = null;
      return;
    }
    this._nearObj = o;
    const t = getType(o.type);
    const st = storageOf(o);
    box.classList.remove('hidden');
    btn.textContent = !st ? `${t.icon} Ver: ${o.name}` : st.place === 'oficina' ? '🗄️ Abrir gavetas de la oficina' : st.place === 'cuarto_frio' ? '❄️ Entrar al cuarto frío' : `${drawerById[st.drawer].icon} Abrir: ${drawerById[st.drawer].name}`;
  }

  interact() {
    const o = this._nearObj;
    if (!o) return;
    const st = storageOf(o);
    if (st) this.openPlace(st.place, st.drawer, null, o);
    else this.select(o.id);
  }

  // ======================= Interfaz =======================
  _buildChrome() {
    // belts
    const bar = $('#beltBar');
    bar.innerHTML = BELTS.map((b) => `<button class="belt-btn" data-belt="${b.id}" title="${h(b.name)}"><span class="dot" style="background:${b.color}"></span><span class="label">${h(b.short)}</span></button>`).join('');
    bar.addEventListener('click', (e) => {
      const b = e.target.closest('[data-belt]');
      if (b) this.applyBelt(b.dataset.belt);
    });
    $$('#viewModes button').forEach((b) => (b.onclick = () => this.setNavMode(b.dataset.mode)));
    const tg = (id, key, fn) => {
      const el = $(id);
      if (!el) return;
      el.onclick = () => {
        S[key] = !S[key];
        el.classList.toggle('on', S[key]);
        fn?.();
      };
    };
    tg('#tglLabels', 'showLabels', () => this.viewer.showLabels(S.showLabels));
    tg('#tglFlow', 'showFlow', () => (this.viewer.flowGroup.visible = S.showFlow));
    tg('#tglZones', 'showZones', () => this.refresh3D());
    tg('#tglMarkers', 'showMarkers', () => {
      if (!this.analytics) return;
      this._setMarkers(this.analytics);
      this._syncStock3D();
    });
    $('#tglCompare').onclick = () => this.toggleCompare();
    // herramientas
    this.toolMode = 'select';
    $$('#toolbar [data-tool]').forEach((b) => (b.onclick = () => this.setTool(b.dataset.tool)));
    $('#btnAdd').onclick = () => openCatalog(this);
    $('#btnAddPhoto').onclick = () => $('#filePhoto').click();
    $('#filePhoto').onchange = (e) => this.addFromPhoto(e.target.files[0]).finally(() => (e.target.value = ''));
    $('#btnDuplicate').onclick = () => this.duplicateSelected();
    $('#btnDelete').onclick = () => this.deleteSelected();
    $('#btnUndo').onclick = () => this.undo();
    $('#btnRedo').onclick = () => this.redo();
    $('#btnSnap').onclick = (e) => {
      this.editor.setSnap(!this.editor.snap);
      e.currentTarget.classList.toggle('on', this.editor.snap);
    };
    $('#btn3D').onclick = (e) => {
      this.editor.setFull3D(!this.editor.full3D);
      e.currentTarget.classList.toggle('on', this.editor.full3D);
      toast(this.editor.full3D ? 'Rotación y movimiento en los 3 ejes activados.' : 'Rotación solo sobre el piso (eje vertical).');
    };
    $('#btnSaveVersion').onclick = async () => {
      await this._version('manual', 'Versión guardada manualmente');
      toast('Versión guardada en el historial.', 'ok');
    };
    $('#btnShot').onclick = () => {
      const url = this.viewer.screenshot();
      const a = document.createElement('a');
      a.href = url;
      a.download = `planta-${Date.now()}.png`;
      a.click();
    };
    $('#btnFrame').onclick = () => (this.nav.mode === 'walk' ? this.setNavMode('orbit') : this.viewer.frameSite(this.nav.orbit, { animate: true }));
    $('#btnProject').onclick = () => openProjectsModal(this);
    // comandos
    const inp = $('#cmdInput');
    const send = async () => {
      const v = inp.value;
      inp.value = '';
      await this.execute(v);
    };
    $('#btnSend').onclick = send;
    inp.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') send();
    });
    $('#btnMic').onclick = () => this.startVoice();
    $('#btnExamples').onclick = () =>
      modal({
        title: 'Ejemplos de órdenes (escritas o por voz)',
        body: `<p class="muted small">Haga clic en un ejemplo para ejecutarlo.</p>${exampleCommands().map((c) => `<button class="list-btn" data-ex="${h(c)}">💬 ${h(c)}</button>`).join('')}`,
        footer: []
      }).root.addEventListener('click', (e) => {
        const b = e.target.closest('[data-ex]');
        if (b) {
          b.closest('.modal-back').remove();
          this.execute(b.dataset.ex);
        }
      });
    $('#btnInteract').onclick = () => this.interact();
    $('#whBack').onclick = () => this.closePlace();
    $('#btnGo').onclick = () => this.openGoMenu();
    // recordar el punto del piso tocado (para órdenes "aquí / en esta zona")
    this.viewer.renderer.domElement.addEventListener('pointerup', (e) => {
      if (this.nav.mode === 'walk' || this.editor.placing) return;
      const p = this.viewer.pickFloor(e);
      if (p && !this.viewer.pickObject(e)) this.lastFloorPoint = { x: p.x, z: p.z };
    });
    $('#sheetBackdrop').onclick = () => this.closeSheet();
    window.addEventListener('beforeunload', () => this._flush());
    if (platform.isCapacitor) this._bindAndroidBack();
    document.addEventListener('visibilitychange', () => document.hidden && this._flush());
  }

  /** Botón «atrás» de Android: cierra almacén, modales, hojas o el recorrido antes de salir. */
  async _bindAndroidBack() {
    try {
      const { App } = await import('@capacitor/app');
      App.addListener('backButton', async () => {
        const modalBack = document.querySelector('#modalRoot .modal-back:last-child');
        if (modalBack) return modalBack.querySelector('[data-x]')?.click();
        if (this.placeState) return this.closePlace();
        if (this.editor.placing) {
          this.editor.cancelPlacement();
          return $('#hint').classList.add('hidden');
        }
        if ($('#sidepanel').classList.contains('open')) return this.closeSheet();
        if (this.selection) return this.select(null);
        if (this.nav.mode === 'walk') return this.setNavMode('orbit');
        await this._flush();
        App.minimizeApp();
      });
      App.addListener('pause', () => this._flush());
    } catch (e) {
      console.warn('Plugin App no disponible', e);
    }
  }

  _placementHint(name) {
    const hint = $('#hint');
    hint.classList.remove('hidden');
    hint.innerHTML = `Toque el piso para colocar <b>${h(name)}</b>. <button class="btn small" id="hintRot">⟳ Girar</button> <button class="btn small" id="hintCancel">Cancelar</button>`;
    $('#hintRot').onclick = () => this.editor.rotatePlacement(90);
    $('#hintCancel').onclick = () => {
      this.editor.cancelPlacement();
      hint.classList.add('hidden');
    };
  }

  startPlacement(type, props = {}) {
    const t = getType(type);
    this._placementHint(t.name);
    this.editor.startPlacement(type, props, (ty, pp) => {
      $('#hint').classList.add('hidden');
      this.addObject(ty, { ...props, ...pp, fixed: props.fixed ?? true });
    });
  }

  async addFromPhoto(file) {
    if (!file) return;
    let img;
    try {
      img = await processImage(file, { maxSide: 1024 });
    } catch (e) {
      return toast(e.message, 'err', { timeout: 8000 });
    }
    const thumb = img;
    if (this.settings.apiKey && this.settings.useAI) {
      const t = toast('Claude está identificando el objeto de la foto…', 'info', { timeout: 60000 });
      try {
        const r = await analyzeItemPhoto(this.settings.apiKey, { image: img, model: this.settings.model });
        t.remove();
        toast(`Detectado: ${r.name} (${getType(r.type).name}), ${r.w} × ${r.d} × ${r.h} m. Toque la planta para ubicarlo.`, 'ok', { timeout: 7000 });
        this.startPlacement(r.type, { name: r.name, w: r.w, d: r.d, h: r.h, color: /^#[0-9a-f]{6}$/i.test(r.color) ? r.color : null, notes: r.notes, photo: thumb.thumbUrl, source: 'foto-ia' });
        return;
      } catch (e) {
        t.remove();
        toast(`IA no disponible (${describeApiError(e)}). Elija el tipo manualmente.`, 'warn');
      }
    }
    openPhotoTypeModal(this, thumb);
  }

  renderBeltBar() {
    const v = this.view === 'version' ? null : this.view;
    $$('#beltBar [data-belt]').forEach((b) => b.classList.toggle('on', b.dataset.belt === v));
  }

  renderHUD() {
    const a = this.analytics;
    if (!a) return;
    const cur = a.cur;
    const belt = cur.kind === 'version' ? null : beltById[cur.belt];
    const m = a.metrics;
    const alerts = a.issues.filter((i) => i.severity === 'alta').length;
    $('#hud').innerHTML = `
      <div class="chip belt-chip"><span class="dot" style="width:12px;height:12px;border-radius:50%;background:${belt ? belt.color : '#00bcd4'}"></span>${h(cur.kind === 'version' ? `Historial: ${cur.label}` : belt.name)}${cur.kind === 'belt' ? ' <span class="tag">propuesta</span>' : ''}</div>
      <div class="chip"><small>Índice layout</small><b>${fmt(m.score)}</b></div>
      <div class="chip opt"><small>Nivel</small><b style="font-size:12px">${h(m.level.name.replace('Nivel ', ''))}</b></div>
      <div class="chip"><small>Recorrido</small><b>${fmt(m.travel, 0)} m</b></div>
      <div class="chip"><small>Producción</small><b>${fmt(a.throughput, 0)} kg/h</b></div>
      <div class="chip opt"><small>Personal</small><b>${S.staff} / ${a.staff.maxUseful}</b></div>
      <div class="chip opt"><small>Alertas</small><b style="color:${alerts ? '#ff8a80' : '#69f0ae'}">${alerts}</b></div>`;
  }

  renderTabs() {
    const tabs = $('#tabs');
    tabs.innerHTML = TABS.map((t) => `<button data-tab="${t.id}" class="${t.id === this.activeTab ? 'on' : ''}" title="${h(t.name)}">${t.icon} ${h(t.short)}</button>`).join('');
    tabs.onclick = (e) => {
      const b = e.target.closest('[data-tab]');
      if (b) this.openTab(b.dataset.tab);
    };
    const mn = $('#mobileNav');
    const mobileTabs = [{ id: '__3d', icon: '🧊', short: '3D' }, ...TABS.filter((t) => ['plant', 'sigma', 'pcc', 'staff', 'inventory', 'production'].includes(t.id)), { id: '__more', icon: '☰', short: 'Más' }];
    mn.innerHTML = mobileTabs.map((t) => `<button data-mtab="${t.id}"><span class="ic">${t.icon}</span>${h(t.short)}</button>`).join('');
    mn.onclick = (e) => {
      const b = e.target.closest('[data-mtab]');
      if (!b) return;
      const id = b.dataset.mtab;
      if (id === '__3d') return this.closeSheet();
      if (id === '__more') {
        const m = modal({
          title: 'Más opciones',
          body: TABS.filter((t) => ['analysis', 'history', 'settings'].includes(t.id)).map((t) => `<button class="list-btn" data-go="${t.id}">${t.icon} ${h(t.name)}</button>`).join('') + '<button class="list-btn" data-go="__catalog">＋ Agregar objeto del catálogo</button><button class="list-btn" data-go="__projects">📁 Proyectos</button><button class="list-btn" data-go="__labels">🏷️ Mostrar/ocultar etiquetas</button>',
          footer: []
        });
        m.root.addEventListener('click', (ev) => {
          const g = ev.target.closest('[data-go]');
          if (!g) return;
          m.close();
          if (g.dataset.go === '__catalog') openCatalog(this);
          else if (g.dataset.go === '__projects') openProjectsModal(this);
          else if (g.dataset.go === '__labels') {
            S.showLabels = !S.showLabels;
            this.viewer.showLabels(S.showLabels);
          } else this.openTab(g.dataset.go);
        });
        return;
      }
      this.openTab(id);
    };
  }

  openTab(id, focus = true) {
    this.activeTab = id;
    $$('#tabs [data-tab]').forEach((b) => b.classList.toggle('on', b.dataset.tab === id));
    $$('#mobileNav [data-mtab]').forEach((b) => b.classList.toggle('on', b.dataset.mtab === id));
    if (platform.isMobile && focus) {
      $('#sidepanel').classList.add('open');
      $('#sheetBackdrop').classList.remove('hidden');
    }
    this.renderPanel();
  }

  closeSheet() {
    $('#sidepanel').classList.remove('open');
    $('#sheetBackdrop').classList.add('hidden');
    $$('#mobileNav [data-mtab]').forEach((b) => b.classList.toggle('on', b.dataset.mtab === '__3d'));
  }

  renderPanel() {
    if (!this.project) return;
    if (!this.analytics) this.computeAnalytics();
    renderPanel(this, $('#panel'), this.activeTab);
  }

  _bindKeys() {
    window.addEventListener('keydown', (e) => {
      if (e.target.closest('input, textarea, select')) return;
      const top = document.querySelector('#modalRoot .modal-back:last-child');
      if (top) {
        if (e.key === 'Escape') top.querySelector('[data-x]')?.click();
        return;
      }
      if (this.placeState) {
        if (e.key === 'Escape') this.closePlace();
        return;
      }
      const k = e.key.toLowerCase();
      if ((e.ctrlKey || e.metaKey) && k === 'z') {
        e.preventDefault();
        return this.undo();
      }
      if ((e.ctrlKey || e.metaKey) && (k === 'y' || (e.shiftKey && k === 'z'))) {
        e.preventDefault();
        return this.redo();
      }
      if ((e.ctrlKey || e.metaKey) && k === 'd') {
        e.preventDefault();
        return this.duplicateSelected();
      }
      if (this.nav.mode === 'walk') {
        if (k === 'e') this.interact();
        if (k === 'escape') this.setNavMode('orbit');
        return;
      }
      if (k === 'delete' || k === 'supr') this.deleteSelected();
      else if (k === 'escape') {
        if (this.editor.placing) {
          this.editor.cancelPlacement();
          $('#hint').classList.add('hidden');
        } else this.select(null);
      } else if (k === 'v') this.setTool('select');
      else if (k === 'g') this.setTool('translate');
      else if (k === 'r') {
        if (this.editor.placing) this.editor.rotatePlacement(90);
        else this.setTool('rotate');
      } else if (k === 's' && !e.ctrlKey) this.setTool('scale');
      else if (k === 'f' && this.selection) {
        const o = this.current().objects.find((x) => x.id === this.selection);
        if (o) this.viewer.flyTo(new THREE.Vector3(o.x, 0, o.z), this.nav.orbit);
      } else if (k === '/' || k === 'enter') $('#cmdInput').focus();
    });
  }
}

const ctl = new Controller();
window.__plantasigma = ctl;
ctl.init().catch((e) => {
  console.error(e);
  $('#loading').innerHTML = `<p style="color:#ff8a80;max-width:520px;text-align:center">No se pudo iniciar la vista 3D: ${h(e.message)}.<br/>Verifique que su equipo tenga aceleración gráfica (WebGL) activa y los controladores de video actualizados.</p>`;
});

export { ctl, kgPerUnit, unitLabel, describeConversion, WAREHOUSES, TYPES, diffMoves, bus, platform };
