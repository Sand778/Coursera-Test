// Pestaña «Planta»: la planta real modelada desde fotos. Galería con punto de vista en 3D, fotos
// nuevas para actualizar el modelo (con IA o a mano), recomendaciones de ubicación (lavamanos,
// EPP, herramientas…), mejoras observadas por nivel de belt y calibración con medidas reales.

import { app as S, fmt } from '../core/state.js';
import { beltById, getType } from '../core/catalog.js';
import { $, $$, h, modal, toast, confirmDialog } from './dom.js';
import { processImage, looksLikeImage } from '../ai/images.js';
import { updatePlantFromPhotos, describeApiError } from '../ai/claude.js';
import { specsHtml } from './specs.js';
import { linePower, batchEnergy } from '../prod/energy.js';
import { plantDef, hasUpdate, plantRecommendations, plantObservations, plantPhotos, savePhoto, updatePhoto, deletePhoto, scaleLayout, originalLayout } from '../plants/plantTools.js';

const PRIO = { alta: 'alta', media: 'media', baja: 'baja' };
const beltTag = (b) => (b && beltById[b] ? `<span class="tag belt-tag" style="background:${beltById[b].color};color:${beltById[b].text}">${h(beltById[b].short)}</span>` : '');

export async function panelPlant(ctl, el) {
  const p = ctl.project;
  const def = plantDef(p);
  const photos = await plantPhotos(p);
  ctl.plantPhotos = photos;
  if (ctl.project !== p || ctl.activeTab !== 'plant') return;
  const recs = plantRecommendations(p);
  const obs = plantObservations(p);
  const c = p.calib || { sx: 1, sz: 1 };
  const calibrated = Math.abs(c.sx - 1) > 0.001 || Math.abs(c.sz - 1) > 0.001;
  const objs = ctl.current().objects;
  const equip = objs.filter((o) => o.specs);
  const pw = linePower(objs);
  const kgH = ctl.analytics?.throughput || 0;
  const en = batchEnergy(1000, kgH, pw.kw, ctl.production?.units?.kwhPrice || 0);
  const byBelt = ['white', 'yellow', 'green', 'black'].map((b) => ({ b, list: obs.filter((o) => o.belt === b) })).filter((g) => g.list.length);
  el.innerHTML = `
    <h3>🏠 ${h(p.name)}</h3>
    <div class="card small">
      ${def ? `<p>${h(def.description)}</p><p class="muted">Modelo 3D construido a partir de <b>${def.photos.length} fotos</b> de la planta. Medidas <b>estimadas</b> con referencias de las fotos (puertas, losetas, estibas, canastas) ${calibrated ? `y <b>calibradas</b> con sus medidas (ancho × ${fmt(c.sx, 3)}, largo × ${fmt(c.sz, 3)})` : '· aún sin calibrar con cinta métrica'}.</p>` : '<p class="muted">Agregue fotos de esta planta para documentarla y actualizar el modelo 3D con IA.</p>'}
      <p class="muted">Planta de ${fmt(p.site.width)} × ${fmt(p.site.depth)} m · ${p.base.objects.length} objetos${p.site.rooms ? ` · ${p.site.rooms.filter((r) => r.name !== 'Exterior').length} recintos` : ''}.</p>
      <div class="row wrap">
        <button class="btn primary" id="plWalk">🚶 Recorrer desde la entrada</button>
        <button class="btn" id="plTop">🗺️ Vista general</button>
        ${p.site.walls ? `<button class="btn" id="plCut">${ctl.viewer.wallCut ? '🧱 Ver muros completos' : '✂️ Cortar muros'}</button>` : ''}
        <button class="btn" id="plCal">📐 Calibrar medidas</button>
        ${def ? '<button class="btn" id="plReset">↺ Modelo original</button>' : ''}
      </div>
      ${hasUpdate(p) ? `<div class="card" style="margin-top:8px;border-color:#ffb300"><b>Hay una versión nueva del modelo (v${def.version}).</b><p class="muted">Se actualizan muros y equipos de las fotos; lo que usted agregó se conserva.</p><button class="btn primary small" id="plUpgrade">⬆ Actualizar al modelo nuevo</button></div>` : ''}
    </div>

    ${equip.length ? `<h4>⚙️ Equipos de la línea (datos de placa)</h4>
    <div class="card small">
      <div class="metric-grid"><div class="metric"><small>Potencia instalada</small><b>${fmt(pw.kw, 1)} kW</b></div><div class="metric"><small>Corriente a ${pw.voltage} V${pw.single ? ' (1 fase)' : ''}</small><b>${fmt(pw.amps, 0)}–${fmt(pw.ampsPF, 0)} A</b></div><div class="metric"><small>Línea</small><b>${fmt(kgH, 0)} kg/h</b></div><div class="metric"><small>Energía por canasta</small><b>${fmt(en.kwhPerCrate, 2)} kWh</b></div><div class="metric"><small>Energía por tonelada</small><b>${fmt(en.kwh, 1)} kWh</b></div>${en.costPerCrate != null ? `<div class="metric"><small>Costo por canasta</small><b>${fmt(en.costPerCrate, 3)} USD</b></div>` : ''}</div>
      <p class="muted">Con los dos equipos a plena potencia. La corriente va de ${fmt(pw.amps, 0)} A (carga resistiva) a ${fmt(pw.ampsPF, 0)} A (motores con factor de potencia 0,8): conviene que un electricista confirme que el circuito y el breaker la soportan. La capacidad de la línea es la del equipo o puesto más lento (pestaña Personal); el costo por canasta aparece al poner el precio del kWh en Producción.</p>
      ${equip.map((o) => `<details class="card small"><summary><b>${getType(o.type).icon} ${h(o.name)}</b> <span class="muted">· ${h(o.specs.model || '')} · ${fmt(o.specs.powerKw || 0, 1)} kW · capacidad usada ${fmt(o.rate || 0, 0)} kg/h</span></summary>${specsHtml(o.specs)}<button class="btn small" data-eq="${h(o.id)}">⌖ Ver en 3D</button></details>`).join('')}
    </div>` : ''}

    <h4>📸 Fotos de la planta (${photos.length})</h4>
    <div class="card small">
      <label class="row"><input type="checkbox" id="plPins" ${S.showPhotoPins ? 'checked' : ''}/> Mostrar dónde se tomó cada foto (📷 en el 3D)</label>
      <div class="photo-grid">${photos.map((ph) => `<button class="photo-th" data-ph="${h(ph.id)}" title="${h(ph.title || '')}"><img loading="lazy" src="${h(ph.thumb || ph.src)}" alt="" onerror="this.replaceWith(Object.assign(document.createElement('span'),{className:'ph-missing',textContent:'📷'}))"/><span>${ph.builtin ? ph.n : '＋'} · ${h(ph.title || 'Foto')}</span></button>`).join('')}</div>
      <div class="row wrap" style="margin-top:8px">
        <button class="btn" id="plAddPh">📷 Agregar fotos</button>
        <button class="btn primary" id="plAI">🤖 Actualizar la planta con fotos nuevas</button>
      </div>
      <p class="muted">Toque una foto para verla y saltar a ese punto de vista en el 3D. Las fotos nuevas se guardan en este dispositivo; con IA (Claude) se comparan con el modelo y se proponen cambios que usted revisa antes de aplicar.</p>
    </div>

    ${recs.length ? `<h4>📍 Mejoras propias: dónde colocar cada cosa</h4>
    <div class="card small"><p class="muted">Lo que le falta a la planta (lavamanos, bebedero, extintores, botiquín, control de plagas, EPP…), ubicado según el espacio disponible. Cada belt las incluye en su propuesta a partir del nivel indicado.</p>
      <p class="muted">🚰 <b>Lavamanos y fuentes de agua llevan tubería</b>: van siempre en una pared y su espacio queda reservado; ni los belts ni usted al mover equipos o canastas pueden invadirlo. Si los arrastra, se pegan a la pared más cercana.</p>
      <div class="row wrap"><button class="btn primary" id="plAddAll" ${recs.every((r) => r.added) ? 'disabled' : ''}>＋ Agregar todas las mejoras a la planta (${recs.filter((r) => !r.added).length})</button></div>
      <label class="row"><input type="checkbox" id="plRecPins" ${S.showRecPins ? 'checked' : ''}/> Mostrar las recomendaciones en el 3D (＋)</label></div>
    ${recs.map((r) => `<div class="card small rec ${r.added ? 'done' : ''}"><div class="row"><span class="grow"><b>${getType(r.type).icon} ${h(r.name)}</b></span><span class="tag ${PRIO[r.priority] || ''}">${h(r.priority)}</span>${beltTag(r.belt)}</div>
      <div class="muted">${h(r.category)}${getType(r.type).plumbing ? ' · 🚰 en pared, espacio reservado' : ''}${r.bestLabel ? ` · ubicación elegida: ${h(r.bestLabel)}` : ''}</div><p>${h(r.reason)}</p>
      <div class="row"><button class="btn small" data-rv="${h(r.id)}">👁 Ver</button>${r.added ? '<span class="tag baja">✓ Agregado</span>' : `<button class="btn small primary" data-ra="${h(r.id)}">＋ Agregar a la planta</button>`}</div></div>`).join('')}` : ''}

    ${byBelt.length ? `<h4>🔧 Qué mejorar (observado en las fotos)</h4>
    ${byBelt.map((g) => `<div class="card small"><div class="row"><b class="grow">${h(beltById[g.b].name)}</b>${beltTag(g.b)}</div>
      ${g.list.map((o) => `<div class="obs"><b>${h(o.title)}</b> <span class="muted">· ${h(o.category)}</span><div>${h(o.action)}</div>${o.photos?.length ? `<div class="row wrap">${o.photos.map((n) => `<button class="chip-btn" data-pn="${n}">📷 ${n}</button>`).join('')}</div>` : ''}</div>`).join('')}
      <button class="btn small" data-belt="${g.b}">Ver la planta en ${h(beltById[g.b].name)}</button></div>`).join('')}` : ''}

    <h4>🔄 Cómo seguir actualizando la planta</h4>
    <div class="card small"><ol>
      <li>Tome fotos nuevas (áreas que falten, equipos nuevos o cambios) y súbalas con <b>📷 Agregar fotos</b>.</li>
      <li>Con la clave de Claude, pulse <b>🤖 Actualizar la planta</b>: la IA compara las fotos con el modelo y propone mover, agregar o quitar equipos; usted aprueba cada cambio.</li>
      <li>Sin IA: ubique la foto parándose en el mismo punto en modo caminar y agregue o mueva los equipos con <b>＋</b> o escribiendo órdenes.</li>
      <li>Mida con cinta el ancho y el largo de la planta y use <b>📐 Calibrar</b> para que todo quede a escala real.</li>
      <li>Cada cambio queda en el <b>Historial</b> y los belts lo tienen en cuenta.</li>
    </ol></div>`;

  $('#plWalk', el).onclick = () => ctl.walkFromEntrance();
  $('#plTop', el).onclick = () => ctl.overview();
  if ($('#plCut', el))
    $('#plCut', el).onclick = () => {
      ctl.viewer.setWallCut(!ctl.viewer.wallCut);
      panelPlant(ctl, el);
    };
  $('#plCal', el).onclick = () => openCalibration(ctl);
  if ($('#plReset', el)) $('#plReset', el).onclick = () => resetOriginal(ctl);
  if ($('#plUpgrade', el)) $('#plUpgrade', el).onclick = () => ctl.upgradeBuiltin();
  $('#plPins', el).onchange = (e) => {
    S.showPhotoPins = e.target.checked;
    ctl.refreshMarkers();
  };
  if ($('#plRecPins', el))
    $('#plRecPins', el).onchange = (e) => {
      S.showRecPins = e.target.checked;
      ctl.refreshMarkers();
    };
  $('#plAddPh', el).onclick = () => openAddPhotos(ctl);
  if ($('#plAddAll', el)) $('#plAddAll', el).onclick = () => ctl.addAllRecommendations();
  $('#plAI', el).onclick = () => openAIUpdate(ctl);
  el.onclick = (e) => {
    const t = e.target.closest('button');
    if (!t) return;
    if (t.dataset.ph) openPhoto(ctl, photos.find((x) => x.id === t.dataset.ph));
    else if (t.dataset.pn) openPhoto(ctl, photos.find((x) => x.builtin && String(x.n) === t.dataset.pn));
    else if (t.dataset.eq) {
      const o = objs.find((x) => x.id === t.dataset.eq);
      if (o) ctl.select(o.id);
    } else if (t.dataset.rv) ctl.showRecommendation(recs.find((r) => r.id === t.dataset.rv));
    else if (t.dataset.ra) ctl.addRecommendation(recs.find((r) => r.id === t.dataset.ra));
    else if (t.dataset.belt) ctl.applyBelt(t.dataset.belt);
  };
}

// ---------------------------------------------------------------- Visor de foto
export function openPhoto(ctl, ph) {
  if (!ph) return;
  const located = ph.x != null && ph.z != null;
  const m = modal({
    title: `${ph.builtin ? `Foto ${ph.n}` : 'Foto agregada'} · ${ph.title || ''}`,
    body: `<div class="photo-view"><img src="${h(ph.src)}" alt="" onerror="this.replaceWith(Object.assign(document.createElement('p'),{className:'muted',textContent:'Esta compilación no incluye la imagen (las fotos reales no se suben al repositorio público). El punto de vista en 3D sí está disponible.'}))"/></div>
      <p class="small muted">${h(ph.area || '')}${located ? ` · tomada desde (${fmt(ph.x)}; ${fmt(ph.z)}) mirando al ${compass(ph.yaw)}` : ' · sin ubicar en la planta'}</p>
      ${ph.note ? `<p class="small">${h(ph.note)}</p>` : ''}`,
    footer: [
      ...(located ? [{ label: '🚶 Ver este punto de vista en 3D', kind: 'primary', run: (c) => (c(), ctl.viewFromPhoto(ph)) }] : []),
      ...(!ph.builtin
        ? [
            { label: '📍 Ubicar donde estoy (modo caminar)', run: async (c) => {
                const v = ctl.currentViewpoint();
                if (!v) return toast('Entre en modo caminar y párese donde se tomó la foto, mirando en la misma dirección.', 'warn', { timeout: 5000 });
                Object.assign(ph, v);
                const { src, thumb, builtin, ...rec } = ph;
                void src;
                void thumb;
                void builtin;
                await updatePhoto(rec);
                c();
                toast('Foto ubicada en la planta.', 'ok');
                ctl.renderPanel();
                ctl.refreshMarkers();
              } },
            { label: '🗑 Eliminar', kind: 'danger', run: async (c) => {
                if (!(await confirmDialog('Eliminar foto', 'Se eliminará esta foto de la planta (el modelo 3D no cambia).', 'Eliminar', 'danger'))) return;
                await deletePhoto(ph.id);
                c();
                ctl.renderPanel();
                ctl.refreshMarkers();
              } }
          ]
        : []),
      { label: 'Cerrar', run: (c) => c() }
    ],
    wide: true
  });
  void m;
}

function compass(yaw) {
  const d = ['norte', 'noreste', 'este', 'sureste', 'sur', 'suroeste', 'oeste', 'noroeste'];
  return d[Math.round((((yaw || 0) % 360) + 360) % 360 / 45) % 8];
}

// ---------------------------------------------------------------- Agregar fotos
function openAddPhotos(ctl) {
  const rooms = (ctl.project.site.rooms || []).map((r) => r.name);
  const m = modal({
    title: 'Agregar fotos de la planta',
    body: `<p class="small">Fotos nuevas de áreas, equipos o cambios. Se guardan reducidas en este dispositivo.</p>
      <label class="field">Área ${rooms.length ? `<select id="apArea"><option value="">(sin indicar)</option>${rooms.map((r) => `<option>${h(r)}</option>`).join('')}</select>` : '<input id="apArea" placeholder="p. ej. sala de proceso"/>'}</label>
      <label class="field">Nota (opcional)<input id="apNote" placeholder="Qué muestra o qué cambió"/></label>
      <input type="file" id="apFiles" accept="image/*" multiple/>
      <div id="apStatus" class="small muted"></div><div class="thumbs" id="apThumbs"></div>`,
    footer: [{ label: 'Cerrar', run: (c) => c() }]
  });
  $('#apFiles', m.body).onchange = async (e) => {
    const files = [...e.target.files].filter(looksLikeImage);
    let ok = 0;
    for (const f of files) {
      $('#apStatus', m.body).textContent = `Procesando ${ok + 1} de ${files.length}…`;
      try {
        const img = await processImage(f, { maxSide: 1600, quality: 0.8, thumbSide: 360 });
        await savePhoto(ctl.project, { dataUrl: img.dataUrl, thumbUrl: img.thumbUrl, title: f.name.replace(/\.[^.]+$/, ''), area: $('#apArea', m.body).value, note: $('#apNote', m.body).value.trim() });
        $('#apThumbs', m.body).insertAdjacentHTML('beforeend', `<img src="${img.thumbUrl}" alt=""/>`);
        ok++;
      } catch {
        $('#apThumbs', m.body).insertAdjacentHTML('beforeend', '<span class="thumb-bad">⚠️</span>');
      }
    }
    $('#apStatus', m.body).innerHTML = `${ok} foto(s) guardada(s).${ctl.settings.apiKey ? ' Ahora puede pulsar <b>🤖 Actualizar la planta</b> para que la IA las compare con el modelo.' : ' Ubíquelas en el 3D desde la galería (modo caminar → «Ubicar donde estoy»).'}`;
    ctl.renderPanel();
    ctl.refreshMarkers();
  };
}

// ---------------------------------------------------------------- Actualizar con IA
async function openAIUpdate(ctl) {
  const mine = (await plantPhotos(ctl.project)).filter((x) => !x.builtin);
  if (!mine.length) return toast('Primero agregue fotos nuevas con «📷 Agregar fotos».', 'warn');
  if (!ctl.settings.apiKey || ctl.settings.useAI === false) return toast('Para comparar fotos con el modelo se necesita la clave de Claude (Ajustes). Sin IA, agregue o mueva equipos con ＋ o con órdenes.', 'warn', { timeout: 7000 });
  const m = modal({
    title: 'Actualizar la planta con fotos nuevas',
    body: `<p class="small">Elija las fotos a comparar con el modelo actual. La IA propone cambios y usted decide cuáles aplicar.</p>
      <div class="photo-grid">${mine.map((ph) => `<label class="photo-th sel"><input type="checkbox" data-id="${h(ph.id)}" ${ph.analyzed ? '' : 'checked'}/><img src="${h(ph.thumb)}" alt=""/><span>${h(ph.title || 'Foto')}${ph.analyzed ? ' · ya analizada' : ''}</span></label>`).join('')}</div>
      <label class="field">Indicaciones (opcional)<textarea id="aiNote" rows="2" placeholder="p. ej. «se instaló una segunda despulpadora junto a la lavadora»"></textarea></label>
      <div id="aiStatus" class="small muted"></div>`,
    footer: [
      { label: 'Cancelar', run: (c) => c() },
      { label: '🤖 Analizar', kind: 'primary', run: async (c, back) => {
          const btn = back.querySelector('footer .btn.primary');
          const ids = $$('input[type=checkbox]:checked', m.body).map((i) => i.dataset.id);
          const chosen = mine.filter((x) => ids.includes(x.id)).slice(0, 12);
          if (!chosen.length) return toast('Seleccione al menos una foto.', 'warn');
          btn.disabled = true;
          $('#aiStatus', m.body).textContent = `Analizando ${chosen.length} foto(s) con ${ctl.settings.model}… puede tardar un par de minutos.`;
          try {
            const images = chosen.map((ph) => ({ mediaType: 'image/jpeg', data: ph.src.split(',')[1], label: [ph.title, ph.area, ph.note].filter(Boolean).join(' · ') }));
            const r = await updatePlantFromPhotos(ctl.settings.apiKey, { images, site: ctl.project.site, objects: ctl.project.base.objects, note: $('#aiNote', m.body).value.trim(), model: ctl.settings.model, effort: ctl.settings.effort });
            c();
            reviewUpdate(ctl, r, chosen);
          } catch (e) {
            btn.disabled = false;
            $('#aiStatus', m.body).innerHTML = `<span style="color:#ff8a80">${h(describeApiError(e))}</span>`;
          }
        } }
    ]
  });
}

function reviewUpdate(ctl, r, chosen) {
  const objs = ctl.project.base.objects;
  const byId = Object.fromEntries(objs.map((o) => [o.id, o]));
  const upd = r.updates.filter((u) => byId[u.id]);
  const rem = r.removals.filter((u) => byId[u.id] && !byId[u.id].fixed);
  const line = (key, i, html) => `<label class="row chk"><input type="checkbox" data-k="${key}" data-i="${i}" checked/><span class="grow">${html}</span></label>`;
  const m = modal({
    title: 'Cambios propuestos por la IA',
    body: `<p class="small">${h(r.summary)}</p>
      ${r.additions.length ? `<h4>Agregar (${r.additions.length})</h4>${r.additions.map((a, i) => line('a', i, `<b>${h(getType(a.type).icon)} ${h(a.name)}</b> en (${fmt(a.x)}; ${fmt(a.z)}) · ${fmt(a.w)}×${fmt(a.d)}×${fmt(a.h)} m<br/><span class="muted small">${h(a.evidence)} · confianza ${Math.round((a.confidence || 0) * 100)} %</span>`)).join('')}` : ''}
      ${upd.length ? `<h4>Corregir (${upd.length})</h4>${upd.map((u, i) => line('u', i, `<b>${h(byId[u.id].name)}</b>: ${[u.x != null || u.z != null ? `posición → (${fmt(u.x ?? byId[u.id].x)}; ${fmt(u.z ?? byId[u.id].z)})` : '', u.rotY != null ? `giro ${Math.round(u.rotY)}°` : '', u.w != null || u.d != null || u.h != null ? `medidas ${fmt(u.w ?? byId[u.id].w)}×${fmt(u.d ?? byId[u.id].d)}×${fmt(u.h ?? byId[u.id].h)} m` : '', u.name ? `nombre «${h(u.name)}»` : ''].filter(Boolean).join(' · ')}<br/><span class="muted small">${h(u.reason)}</span>`)).join('')}` : ''}
      ${rem.length ? `<h4>Quitar (${rem.length})</h4>${rem.map((u, i) => line('r', i, `<b>${h(byId[u.id].name)}</b><br/><span class="muted small">${h(u.reason)}</span>`)).join('')}` : ''}
      ${r.observations.length ? `<h4>Mejoras observadas (${r.observations.length})</h4>${r.observations.map((o, i) => line('o', i, `${beltTag(o.belt)} <b>${h(o.title)}</b> · ${h(o.category)}<br/><span class="small">${h(o.action)}</span>`)).join('')}` : ''}
      ${!r.additions.length && !upd.length && !rem.length ? '<p class="muted">La IA no encontró diferencias claras con el modelo actual.</p>' : ''}`,
    footer: [
      { label: 'Descartar', run: (c) => c() },
      { label: 'Aplicar seleccionados', kind: 'primary', run: async (c) => {
          const sel = (k) => $$(`input[data-k="${k}"]:checked`, m.body).map((i) => Number(i.dataset.i));
          await ctl.applyPhotoUpdate({
            additions: sel('a').map((i) => r.additions[i]),
            updates: sel('u').map((i) => upd[i]),
            removals: sel('r').map((i) => rem[i]),
            observations: sel('o').map((i) => r.observations[i]),
            photos: r.photos,
            chosen
          });
          c();
        } }
    ],
    wide: true
  });
}

// ---------------------------------------------------------------- Calibración
function openCalibration(ctl) {
  const p = ctl.project;
  const wa = p.site.workArea;
  const m = modal({
    title: '📐 Calibrar con medidas reales',
    body: `<p class="small">Mida con cinta métrica y escriba las medidas reales. Muros, recintos y posiciones se ajustan en proporción; las medidas de los equipos no cambian.</p>
      <label class="field">Ancho total, de oeste a este (estimado ${fmt(p.site.width)} m)${wa ? ' — p. ej. de la pared de las canastas a la pared de las ventanas' : ''}<input id="calW" type="number" step="0.01" min="1" value="${p.site.width}"/></label>
      <label class="field">Largo total, de norte a sur (estimado ${fmt(p.site.depth)} m)${wa ? ' — del portón de entrada a la pared del fondo' : ''}<input id="calD" type="number" step="0.01" min="1" value="${p.site.depth}"/></label>
      <p class="small muted" id="calInfo"></p>`,
    footer: [
      { label: 'Cancelar', run: (c) => c() },
      { label: 'Aplicar', kind: 'primary', run: async (c) => {
          const W = Number($('#calW', m.body).value);
          const D = Number($('#calD', m.body).value);
          if (!(W > 1 && D > 1)) return toast('Escriba medidas válidas en metros.', 'warn');
          const sx = W / p.site.width;
          const sz = D / p.site.depth;
          if (Math.abs(sx - 1) < 0.002 && Math.abs(sz - 1) < 0.002) return c();
          if (sx < 0.5 || sx > 2 || sz < 0.5 || sz > 2) return toast('La diferencia es muy grande (más del doble): revise que la medida sea la de toda la planta.', 'warn', { timeout: 6000 });
          const r = scaleLayout(p.site, p.base.objects, sx, sz);
          const cc = p.calib || { sx: 1, sz: 1 };
          p.calib = { sx: cc.sx * sx, sz: cc.sz * sz };
          await ctl.replaceBase({ site: r.site, objects: r.objects, kind: 'calibracion', label: `Calibrada con medidas reales (${fmt(W)} × ${fmt(D)} m)` });
          c();
        } }
    ]
  });
  const upd = () => {
    const sx = Number($('#calW', m.body).value) / p.site.width;
    const sz = Number($('#calD', m.body).value) / p.site.depth;
    $('#calInfo', m.body).textContent = `Factor: ancho × ${fmt(sx, 3)} · largo × ${fmt(sz, 3)}`;
  };
  $('#calW', m.body).oninput = upd;
  $('#calD', m.body).oninput = upd;
  upd();
}

async function resetOriginal(ctl) {
  if (!(await confirmDialog('Volver al modelo original', 'La planta actual vuelve a quedar como en las fotos (con su calibración). Los cambios actuales quedan guardados en el Historial.', 'Restaurar'))) return;
  const r = originalLayout(ctl.project);
  await ctl.replaceBase({ site: r.site, objects: r.objects, kind: 'restore', label: 'Modelo original desde fotos' });
}
