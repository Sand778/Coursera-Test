// Diálogos: bienvenida, análisis de imágenes, proyectos, catálogo y foto sin IA.
import { TYPES, getType, makeObject, STAGES, AREAS, norm } from '../core/catalog.js';
import { demoSite, demoObjects } from '../core/demo.js';
import * as P from '../core/projects.js';
import { createBuiltinCopy } from '../plants/plantTools.js';
import { analyzePlantImages, describeApiError } from '../ai/claude.js';
import { processImage, looksLikeImage, averageColor } from '../ai/images.js';
import { analyzeFloorPlan, parsePlantDescription, layoutFromCounts } from '../ai/localAnalyzer.js';
import { resolveOverlaps, clampInside } from '../sigma/geometry.js';
import { $, $$, h, modal, toast, confirmDialog, promptDialog, fmtDate } from './dom.js';

export function openWelcome(ctl) {
  const real = !!ctl.project?.builtin;
  const m = modal({
    title: 'Bienvenido a PlantaSigma 3D',
    body: real
      ? `<p>Se abrió el <b>modelo 3D de su planta de café (Boquete)</b>, construido a partir de sus fotos y de su flujo: sacos en pallets → flotación con ozono → secador por aire → llenado y pesaje de canastas a 20 kg con cintillo por finca → cuarto frío.</p>
      <p class="small muted">Las medidas son estimadas desde las fotos. Mida con cinta el ancho y el largo y use «📐 Calibrar» en la pestaña Planta.</p>
      <button class="list-btn" data-w="walk">🚶 <span class="grow"><b>Recorrer la planta caminando</b><br/><span class="small muted">Desde el portón de entrada hasta la fermentación</span></span></button>
      <button class="list-btn" data-w="plant">📸 <span class="grow"><b>Fotos, recomendaciones y mejoras</b><br/><span class="small muted">Dónde poner lavamanos, EPP (fajas, arneses), herramientas… y qué mejorar</span></span></button>
      <button class="list-btn" data-w="white">📈 <span class="grow"><b>Ver la planta como White → Black Belt</b><br/><span class="small muted">Cada nivel reordena la sala de proceso y explica por qué</span></span></button>
      <button class="list-btn" data-w="analyze">📷 <span class="grow"><b>Crear otra planta desde imágenes</b><br/><span class="small muted">Planos, croquis o fotos (IA con Claude o análisis local)</span></span></button>`
      : `<p>Modele su planta en 3D a partir de imágenes analizadas por IA, recórrala caminando, mueva equipos y optimícela paso a paso con <b>Six Sigma (White → Black Belt)</b>.</p>
      <p class="small muted">Se abrió una <b>planta de demostración</b> (beneficio, trilla y empaque de café) para que pruebe todo de inmediato.</p>
      <button class="list-btn" data-w="analyze">📷 <span class="grow"><b>Crear mi planta desde imágenes</b><br/><span class="small muted">Planos, croquis o fotos de áreas y procesos (IA con Claude o análisis local de planos)</span></span></button>
      <button class="list-btn" data-w="describe">📝 <span class="grow"><b>Describir mi planta con texto</b><br/><span class="small muted">«2 despulpadoras, 3 tanques de fermentación, 1 secadora…»</span></span></button>
      <button class="list-btn" data-w="white">🏭 <span class="grow"><b>Explorar la planta de demostración</b><br/><span class="small muted">Pruebe los belts, el recorrido, el inventario y la producción</span></span></button>`,
    footer: []
  });
  m.root.querySelector('.body').insertAdjacentHTML('beforeend', '<p class="small muted">Consejo: pulse <b>White Belt</b> y luego <b>Yellow</b>, <b>Green</b> y <b>Black</b> en la barra superior para ver cómo se transforma la planta y por qué.</p>');
  m.root.addEventListener('click', (e) => {
    const b = e.target.closest('[data-w]');
    if (!b) return;
    m.close();
    if (b.dataset.w === 'analyze') openAnalysisModal(ctl);
    if (b.dataset.w === 'describe') openAnalysisModal(ctl, { focusDescription: true });
    if (b.dataset.w === 'white') ctl.applyBelt('white');
    if (b.dataset.w === 'walk') ctl.walkFromEntrance();
    if (b.dataset.w === 'plant') ctl.openTab('plant');
  });
}

/** Diálogo de análisis: imágenes + descripción → modelo 3D. */
export function openAnalysisModal(ctl, { focusDescription = false } = {}) {
  const items = []; // imágenes ya procesadas (reducidas)
  const failed = [];
  let queue = Promise.resolve();
  let pending = 0;
  const keyNow = () => ($('#azKey', m.body)?.value.trim() || ctl.settings.apiKey) && ctl.settings.useAI !== false;
  const m = modal({
    title: 'Crear modelo 3D desde imágenes',
    wide: true,
    body: `
      <div class="dropzone" id="azDrop"><p>📷 Arrastre aquí planos, croquis o fotos de la planta y de sus procesos<br/><span class="small">o</span></p><div class="row" style="justify-content:center"><button class="btn" id="azPick">Elegir imágenes</button><button class="btn" id="azCam">Tomar foto</button></div><input type="file" id="azFiles" accept="image/*" multiple hidden/><input type="file" id="azCamIn" accept="image/*" capture="environment" hidden/><div class="thumbs" id="azThumbs"></div></div>
      <label class="field" style="margin-top:10px">Descripción (opcional): qué hay, medidas, zonas…<textarea id="azDesc" placeholder="Ej.: nave de 40 x 25 m. Hay una tolva y una báscula en recepción, 2 despulpadoras, 3 tanques de fermentación, una lavadora, 2 secadoras tipo silo, una trilladora, zaranda, mesa densimétrica, empacadora y cuarto frío."></textarea></label>
      <div class="grid3" style="margin-top:8px"><label class="field">Ancho nave (m)<input type="number" id="azW" placeholder="auto"/></label><label class="field">Profundidad (m)<input type="number" id="azD" placeholder="auto"/></label><label class="field">Alto (m)<input type="number" id="azH" value="6"/></label></div>
      <label class="field" style="margin-top:8px">Nombre del proyecto<input type="text" id="azName" value="Mi planta"/></label>
      <div class="row wrap" style="margin-top:8px"><label class="check"><input type="radio" name="azMode" value="new" checked/> Crear proyecto nuevo</label><label class="check"><input type="radio" name="azMode" value="merge"/> Agregar a la planta actual</label></div>
      ${ctl.settings.apiKey && ctl.settings.useAI !== false
        ? `<div class="card small" style="margin-top:10px">🧠 Se usará <b>Claude (${h(ctl.settings.model)})</b> para reconocer equipos, medidas y posiciones en todas las imágenes.</div>`
        : `<div class="card small" style="margin-top:10px">💻 <b>Modo local</b>: sin IA se reconocen <b>planos o croquis dibujados</b> y la descripción en texto. Para que se reconozcan los equipos en <b>fotografías</b> se necesita la IA (Claude).
           <details id="azKeyBox" style="margin-top:8px"><summary><b>🔑 Tengo una clave de Claude: analizar las fotos con IA</b></summary>
           <label class="field" style="margin-top:6px">Clave de API de Anthropic (se guarda solo en este dispositivo)<input type="password" id="azKey" placeholder="sk-ant-…" autocomplete="off"/></label>
           <p class="muted" style="margin:6px 0 0">Se crea en console.anthropic.com → API Keys. Cada análisis consume créditos de su cuenta de Anthropic.</p></details></div>`}
      <div id="azStatus" class="small" style="margin-top:8px"></div>`,
    footer: [
      { label: 'Cancelar', run: (c) => c() },
      { label: 'Analizar y generar 3D', kind: 'primary', run: () => run() }
    ]
  });
  const body = m.body;
  const status = (s, focus = false) => {
    const el = $('#azStatus', body);
    el.innerHTML = s;
    if (focus) el.scrollIntoView({ behavior: 'smooth', block: 'center' });
  };
  const spin = '<div class="spinner" style="width:20px;height:20px;border-width:3px;display:inline-block;vertical-align:middle;margin-right:6px"></div>';
  const summary = () => {
    let s = items.length ? `✅ ${items.length} imagen(es) lista(s).` : '';
    if (failed.length) s += `<div style="color:#ff8a80;margin-top:4px">⚠️ ${failed.length} no se pudieron leer y se omitirán:<br/>${failed.map(h).join('<br/>')}</div>`;
    status(s);
  };

  // Cada imagen se procesa de a una al elegirla: se reduce y se libera el original
  // (las fotos de celular completas agotan la memoria si se abren todas juntas).
  const addFiles = (list) => {
    const arr = [...list].filter((f) => looksLikeImage(f) || !f.type);
    if (!arr.length) return;
    pending += arr.length;
    queue = queue.then(async () => {
      for (const f of arr) {
        status(`${spin}Preparando imagen ${items.length + failed.length + 1} de ${items.length + failed.length + pending}…`);
        try {
          const p = await processImage(f);
          items.push(p);
          $('#azThumbs', body).insertAdjacentHTML('beforeend', `<img src="${p.thumbUrl}" alt="${h(f.name)}"/>`);
        } catch (e) {
          failed.push(e.message);
          $('#azThumbs', body).insertAdjacentHTML('beforeend', `<div class="thumb-bad" title="${h(e.message)}">⚠️<span>${h(f.name || 'imagen')}</span></div>`);
        }
        pending--;
        await new Promise((r) => setTimeout(r, 0));
      }
      summary();
    });
  };
  $('#azPick', body).onclick = () => $('#azFiles', body).click();
  $('#azCam', body).onclick = () => $('#azCamIn', body).click();
  $('#azFiles', body).onchange = (e) => {
    addFiles(e.target.files);
    e.target.value = '';
  };
  $('#azCamIn', body).onchange = (e) => {
    addFiles(e.target.files);
    e.target.value = '';
  };
  const drop = $('#azDrop', body);
  drop.addEventListener('dragover', (e) => {
    e.preventDefault();
    drop.classList.add('over');
  });
  drop.addEventListener('dragleave', () => drop.classList.remove('over'));
  drop.addEventListener('drop', (e) => {
    e.preventDefault();
    drop.classList.remove('over');
    addFiles(e.dataTransfer.files);
  });
  if (focusDescription) setTimeout(() => $('#azDesc', body).focus(), 50);

  let busy = false;
  async function run() {
    if (busy) return;
    busy = true;
    try {
      if (pending) status(`${spin}Terminando de preparar las imágenes…`);
      await queue;
      const desc = $('#azDesc', body).value.trim();
      if (!items.length && !desc) {
        busy = false;
        summary();
        return toast(failed.length ? 'Ninguna imagen se pudo leer. Pruebe con fotos en JPG o agregue una descripción.' : 'Agregue al menos una imagen o una descripción.', 'warn', { timeout: 7000 });
      }
      const inlineKey = $('#azKey', body)?.value.trim();
      if (inlineKey) {
        ctl.settings.apiKey = inlineKey;
        ctl.settings.useAI = true;
        await ctl.saveSettings();
      }
      const site = { width: +$('#azW', body).value || 0, depth: +$('#azD', body).value || 0, height: +$('#azH', body).value || 6 };
      const mode = body.querySelector('input[name="azMode"]:checked').value;
      const thumbs = items.slice(0, 8).map((p) => p.thumbUrl);
      let result;
      if (keyNow()) {
        status(`${spin}Claude está analizando ${items.length} imagen(es) (puede tardar 1–3 minutos; no cierre esta ventana)…`);
        const r = await analyzePlantImages(ctl.settings.apiKey, { images: items, description: desc, site: site.width ? site : null, model: ctl.settings.model, effort: ctl.settings.effort });
        const S2 = { width: site.width || Math.max(8, Math.round(r.site.width)), depth: site.depth || Math.max(6, Math.round(r.site.depth)), height: site.height || r.site.height || 6 };
        const objects = r.objects.map((o) => makeObject(o.type, { name: o.name, x: o.x, z: o.z, w: Math.max(0.2, o.w), d: Math.max(0.2, o.d), h: Math.max(0.1, o.h), rotY: o.rotY || 0, zone: o.zone, confidence: o.confidence, notes: o.evidence, source: 'ia' }));
        if (!objects.length) {
          busy = false;
          return status(`<span style="color:#ffe082">Claude no identificó equipos en estas imágenes. ${h(r.processDescription || '')} Agregue fotos más amplias de cada área o una descripción.</span>`, true);
        }
        result = { site: S2, objects, analysis: { observations: r.observations, wastes: r.wastes, processDescription: r.processDescription, images: thumbs, notes: failed } };
      } else {
        status(`${spin}Analizando localmente…`);
        let S2 = { ...site };
        const objects = [];
        const notes = [...failed];
        let photos = 0;
        for (const p of items) {
          const r = await analyzeFloorPlan(p.small, S2);
          if (r.isPhoto) photos++;
          else {
            notes.push(...r.notes);
            S2 = r.site;
            objects.push(...r.objects);
          }
        }
        if (photos) notes.push(`${photos} imagen(es) son fotografías: sin IA se guardan como referencia, pero no se reconocen sus equipos.`);
        if (!S2.width) {
          S2.width = 40;
          S2.depth = 25;
        }
        const dm = desc.match(/(\d+(?:[.,]\d+)?)\s*(?:m|metros)?\s*(?:x|por)\s*(\d+(?:[.,]\d+)?)/i);
        if (dm && !site.width) {
          S2.width = parseFloat(dm[1].replace(',', '.'));
          S2.depth = parseFloat(dm[2].replace(',', '.'));
        }
        if (desc) {
          const counts = parsePlantDescription(desc);
          if (counts.length) {
            objects.push(...layoutFromCounts(counts, S2));
            notes.push(`De la descripción se identificaron: ${counts.map((c) => `${c.count} × ${getType(c.type).name}`).join(', ')}.`);
          }
        }
        if (!objects.length) {
          busy = false;
          status(`<div class="card" style="border-color:#fbc02d;margin:0"><b>${photos ? `Sus ${photos} imágenes son fotografías.` : 'No se detectaron equipos.'}</b><br/>Sin la IA, la aplicación solo reconoce <b>planos o croquis dibujados</b>. Tiene dos opciones:<br/>1) <b>Analizar las fotos con IA:</b> abra «🔑 Tengo una clave de Claude» (arriba), pegue su clave y pulse otra vez «Analizar y generar 3D». Sus fotos no se pierden.<br/>2) <b>Sin IA:</b> escriba en «Descripción» qué equipos hay y las medidas de la nave (p. ej. «nave de 20 x 12 m, 2 despulpadoras, 1 trilladora, 1 empacadora, laboratorio, cuarto frío») y pulse otra vez «Analizar». Las fotos quedan guardadas como referencia.</div>`, true);
          const kb = $('#azKeyBox', body);
          if (kb) kb.open = true;
          return;
        }
        result = { site: S2, objects, analysis: { observations: [], wastes: [], processDescription: '', images: thumbs, notes } };
      }
      for (const o of result.objects) clampInside(o, result.site, 0.2);
      resolveOverlaps(result.objects, result.site, { gap: 0.2, iterations: 120, margin: 0.2 });
      result.site.dockIn = { x: 0, z: result.site.depth / 2 };
      result.site.dockOut = { x: result.site.width, z: result.site.depth / 2 };
      m.close();
      await reviewDetected(ctl, result, { name: $('#azName', body)?.value || 'Mi planta', mode });
    } catch (e) {
      console.error(e);
      busy = false;
      status(`<span style="color:#ff8a80">${h(describeApiError(e))}</span>`, true);
    }
  }
}

/** Revisión de lo detectado antes de crear el modelo. */
async function reviewDetected(ctl, result, { name, mode }) {
  const objs = result.objects;
  const m = modal({
    title: `Se detectaron ${objs.length} elementos`,
    wide: true,
    body: `<p class="small muted">Revise y corrija el tipo si hace falta (puede cambiarlo después en Propiedades). Nave: ${result.site.width} × ${result.site.depth} m.</p>
      <table class="tbl"><thead><tr><th></th><th>Nombre</th><th>Tipo</th><th class="num">Medidas (m)</th><th class="num">Confianza</th></tr></thead><tbody>
      ${objs.map((o, i) => `<tr><td><input type="checkbox" data-keep="${i}" checked/></td><td>${h(o.name)}${o.notes ? `<div class="small muted">${h(o.notes)}</div>` : ''}</td><td><select data-type="${i}">${TYPES.map((t) => `<option value="${t.id}" ${t.id === o.type ? 'selected' : ''}>${t.icon} ${h(t.name)}</option>`).join('')}</select></td><td class="num">${o.w.toFixed(1)} × ${o.d.toFixed(1)} × ${o.h.toFixed(1)}</td><td class="num">${o.confidence != null ? `${Math.round(o.confidence * 100)} %` : '—'}</td></tr>`).join('')}
      </tbody></table>`,
    footer: [
      { label: 'Cancelar', run: (c) => c() },
      {
        label: mode === 'merge' ? 'Agregar a la planta' : 'Crear modelo 3D',
        kind: 'primary',
        run: async (close, root) => {
          const keep = [];
          objs.forEach((o, i) => {
            if (!root.querySelector(`[data-keep="${i}"]`).checked) return;
            const nt = root.querySelector(`[data-type="${i}"]`).value;
            if (nt !== o.type) {
              const t = getType(nt);
              keep.push({ ...o, type: nt, zone: t.zone, rate: t.rate, crewMin: t.crew[0], crewMax: t.crew[1], name: /detectad/i.test(o.name) ? t.name : o.name });
            } else keep.push(o);
          });
          close();
          if (mode === 'merge') {
            for (const o of keep) ctl.project.base.objects.push({ ...o, userAdded: true });
            ctl.invalidateProposals();
            ctl.markDirty('project');
            await ctl._version('analysis', `Análisis agregado (${keep.length} elementos)`);
            await ctl.setView('base');
            toast(`${keep.length} elementos agregados a la planta.`, 'ok');
          } else {
            const p = await P.createProject({ name, site: result.site, objects: keep, analysis: result.analysis, kind: 'analysis', label: 'Análisis inicial de imágenes' });
            await ctl.openProject(p);
            toast('Modelo 3D creado. Ahora pruebe White Belt → Black Belt en la barra superior.', 'ok', { timeout: 7000 });
          }
          ctl.openTab('analysis', false);
        }
      }
    ]
  });
  void m;
}

export async function openProjectsModal(ctl) {
  const list = await P.listProjects();
  const m = modal({
    title: 'Proyectos',
    body: `<div class="row wrap" style="margin-bottom:10px"><button class="btn primary" data-a="new">📷 Nuevo desde imágenes</button><button class="btn" data-a="boquete">🏠 Planta Boquete (modelo original)</button><button class="btn" data-a="demo">🏭 Nueva planta de demostración</button><button class="btn" data-a="empty">⬜ Planta vacía</button></div>
      ${list.map((p) => `<div class="card ${p.id === ctl.project.id ? 'sel' : ''}"><div class="row"><div class="grow"><b>${h(p.name)}</b><div class="small muted">${p.base.objects.length} objetos · ${p.site.width} × ${p.site.depth} m · actualizado ${fmtDate(p.updated)}</div></div><button class="btn small" data-open="${p.id}">Abrir</button><button class="btn small" data-ren="${p.id}">✎</button><button class="btn small danger" data-del="${p.id}">✕</button></div></div>`).join('')}`,
    footer: []
  });
  m.root.addEventListener('click', async (e) => {
    const t = e.target.closest('button');
    if (!t) return;
    if (t.dataset.a === 'new') {
      m.close();
      openAnalysisModal(ctl);
    } else if (t.dataset.a === 'boquete') {
      m.close();
      await ctl._flush();
      const p = await createBuiltinCopy('boquete');
      await ctl.openProject(p);
      ctl.openTab('plant');
    } else if (t.dataset.a === 'demo') {
      m.close();
      await ctl._flush();
      const p = await P.createProject({ name: 'Planta de demostración (café)', site: demoSite(), objects: demoObjects(), kind: 'demo', label: 'Planta de demostración' });
      await ctl.openProject(p);
    } else if (t.dataset.a === 'empty') {
      const name = await promptDialog('Planta vacía', 'Nombre del proyecto', 'Nueva planta');
      if (!name) return;
      m.close();
      const p = await P.createProject({ name, site: { width: 30, depth: 20, height: 6, dockIn: { x: 0, z: 10 }, dockOut: { x: 30, z: 10 } }, objects: [], kind: 'manual', label: 'Planta vacía' });
      await ctl.openProject(p);
      toast('Agregue equipos con «＋», por foto o escribiendo órdenes.', 'info');
    } else if (t.dataset.open) {
      m.close();
      await ctl._flush();
      await ctl.openProject(await P.loadProject(t.dataset.open));
    } else if (t.dataset.ren) {
      const p = await P.loadProject(t.dataset.ren);
      const name = await promptDialog('Renombrar proyecto', 'Nombre', p.name);
      if (!name) return;
      p.name = name;
      await P.saveProject(p);
      if (p.id === ctl.project.id) {
        ctl.project.name = name;
        $('#projName').textContent = name;
      }
      m.close();
      openProjectsModal(ctl);
    } else if (t.dataset.del) {
      if (t.dataset.del === ctl.project.id) return toast('No puede eliminar el proyecto abierto. Abra otro primero.', 'warn');
      if (!(await confirmDialog('Eliminar proyecto', 'Se eliminará el proyecto con todo su historial, inventario y producción.', 'Eliminar', 'danger'))) return;
      await P.deleteProject(t.dataset.del);
      m.close();
      openProjectsModal(ctl);
    }
  });
}

export function openCatalog(ctl) {
  const groups = [...STAGES.map((s) => ({ id: s.id, name: s.name })), ...AREAS.map((a) => ({ id: a.id, name: a.name }))];
  const m = modal({
    title: 'Agregar objeto',
    wide: true,
    body: `<input type="text" id="catSearch" placeholder="Buscar (ej. báscula, baño, extintor)…"/><div id="catList" style="margin-top:10px"></div>`,
    footer: []
  });
  const render = (q = '') => {
    const nq = norm(q);
    const html = groups
      .map((g) => {
        const items = TYPES.filter((t) => t.zone === g.id && (!nq || norm(t.name).includes(nq) || t.kw.some((k) => norm(k).includes(nq))));
        if (!items.length) return '';
        return `<h4>${h(g.name)}</h4><div class="catalog">${items.map((t) => `<button data-type="${t.id}"><span class="ic">${t.icon}</span>${h(t.name)}<span class="small muted">${t.w}×${t.d}×${t.h} m</span></button>`).join('')}</div>`;
      })
      .join('');
    $('#catList', m.body).innerHTML = html || '<p class="muted">Sin resultados.</p>';
  };
  render();
  $('#catSearch', m.body).oninput = (e) => render(e.target.value);
  m.root.addEventListener('click', (e) => {
    const b = e.target.closest('[data-type]');
    if (!b) return;
    m.close();
    if (ctl.platform.isMobile) ctl.closeSheet();
    ctl.startPlacement(b.dataset.type, { fixed: true });
  });
}

/** Sin IA: el usuario elige el tipo del objeto fotografiado; la foto queda como referencia. */
export function openPhotoTypeModal(ctl, thumb) {
  const avg = averageColor(thumb.small);
  const m = modal({
    title: '¿Qué objeto es?',
    wide: true,
    body: `<div class="row"><img src="${thumb.thumbUrl}" style="width:140px;border-radius:8px" alt="foto"/><p class="small muted">Elija el tipo. La foto se guarda como referencia del objeto y su color se usa en el modelo. (Con una clave de Claude en Ajustes, la IA lo identifica sola.)</p></div><input type="text" id="ptSearch" placeholder="Buscar tipo…" style="margin-top:8px"/><div class="catalog" id="ptList" style="margin-top:8px"></div>`,
    footer: []
  });
  const render = (q = '') => {
    const nq = norm(q);
    $('#ptList', m.body).innerHTML = TYPES.filter((t) => !nq || norm(t.name).includes(nq) || t.kw.some((k) => norm(k).includes(nq)))
      .map((t) => `<button data-type="${t.id}"><span class="ic">${t.icon}</span>${h(t.name)}</button>`)
      .join('');
  };
  render();
  $('#ptSearch', m.body).oninput = (e) => render(e.target.value);
  m.root.addEventListener('click', (e) => {
    const b = e.target.closest('[data-type]');
    if (!b) return;
    m.close();
    ctl.startPlacement(b.dataset.type, { photo: thumb.thumbUrl, color: avg, source: 'foto', fixed: true });
  });
}
