// Paneles laterales (o de hoja inferior en celular).
import { Vector3 } from 'three';
import { app as S, fmt, deepClone } from '../core/state.js';
import { BELTS, beltById, getType, STAGES, zoneOf } from '../core/catalog.js';
import { WAREHOUSES, warehouseById, lowStock, adjustItem, inventoryCSV, addNewItem } from '../prod/inventory.js';
import { convert, describeConversion, makeEntry, productionStats, boxCapability, entryLabel, unitLabel, sigmaFromDPMO, DEFAULT_UNITS } from '../prod/production.js';
import { describeMove } from '../sigma/metrics.js';
import { suggestPosition } from '../sigma/gaps.js';
import { $, $$, h, toast, modal, drawChart, fmtDate, download, confirmDialog } from './dom.js';
import { openAnalysisModal, openCatalog } from './dialogs.js';
import { testKey, describeApiError, DEFAULT_MODEL } from '../ai/claude.js';
import { exportProject, importProject, deleteVersion } from '../core/projects.js';
import { voiceSupport } from '../ai/voice.js';
import { panelPlant } from './plantPanel.js';
import { batchCardHtml, bindBatchCard } from './batchPanel.js';
import { ordersCardHtml, bindOrdersCard } from './ordersPanel.js';
import { inventoryDetailHtml, bindInventoryDetail, openItemModal } from './inventoryDetail.js';
import { exportHaccpWord } from './haccpExport.js';

export const TABS = [
  { id: 'plant', icon: '🏠', short: 'Planta', name: 'Planta real: fotos, recomendaciones y mejoras' },
  { id: 'analysis', icon: '🧠', short: 'IA', name: 'Análisis con IA e imágenes' },
  { id: 'sigma', icon: '📈', short: 'Six Sigma', name: 'Optimización Six Sigma' },
  { id: 'pcc', icon: '🛡️', short: 'PCC', name: 'PCC, mejoras y faltantes' },
  { id: 'staff', icon: '👷', short: 'Personal', name: 'Personal y capacidad' },
  { id: 'inventory', icon: '📦', short: 'Inventario', name: 'Inventario y almacenes 3D' },
  { id: 'production', icon: '☕', short: 'Producción', name: 'Producción de café' },
  { id: 'history', icon: '🕓', short: 'Historial', name: 'Historial (memoria)' },
  { id: 'settings', icon: '⚙️', short: 'Ajustes', name: 'Ajustes' }
];

const BELT_INFO = {
  white: { focus: '5S y seguridad básica', text: 'Clasificar, ordenar, limpiar, estandarizar y sostener. Retira lo innecesario, alinea equipos, despeja el pasillo y ubica extintores.' },
  yellow: { focus: 'Mapa de proceso y desperdicios', text: 'SIPOC, diagrama de espagueti y los 8 desperdicios. Ordena las etapas en la secuencia del proceso para eliminar transporte y retrocesos.' },
  green: { focus: 'DMAIC con datos', text: 'Capacidad, cuello de botella, balanceo de línea, buffer, pasillos estándar, puntos de uso, PCC y capacidad del proceso (Cp/Cpk).' },
  black: { focus: 'Optimización avanzada', text: 'Matriz SLP, optimización matemática (CRAFT/celda en U), AMEF, simulación de personal, DOE, slotting ABC, Kanban y plan de control.' }
};

export function renderPanel(ctl, el, tab) {
  const fn = { plant: panelPlant, analysis: panelAnalysis, sigma: panelSigma, pcc: panelPCC, staff: panelStaff, inventory: panelInventory, production: panelProduction, history: panelHistory, settings: panelSettings }[tab] || panelSigma;
  el.scrollTop = 0;
  fn(ctl, el);
}

function metricBox(label, before, after, lowerIsBetter = true, unit = '') {
  const d = after - before;
  const good = lowerIsBetter ? d < 0 : d > 0;
  const cls = Math.abs(d) < 1e-6 ? '' : good ? 'good' : 'bad';
  return `<div class="metric"><small>${h(label)}</small><b>${fmt(after)}${unit}</b> <span class="delta ${cls}">${Math.abs(d) < 1e-6 ? '' : `${d > 0 ? '▲' : '▼'} ${fmt(Math.abs(d))}`}</span><div class="muted small">antes ${fmt(before)}${unit}</div></div>`;
}

// ---------------------------------------------------------------- IA
function panelAnalysis(ctl, el) {
  const p = ctl.project;
  const an = p.analysis;
  const ai = !!ctl.settings.apiKey;
  const byStage = STAGES.map((s) => ({ s, n: p.base.objects.filter((o) => zoneOf(o) === s.id).length })).filter((x) => x.n);
  el.innerHTML = `
    <h3>🧠 Modelado 3D desde imágenes</h3>
    <div class="card">
      <p class="small">Cargue <b>planos, croquis o fotos</b> de la planta y de sus procesos. ${ai ? 'Claude (IA) reconocerá los equipos, estimará medidas y posiciones y construirá el modelo 3D.' : 'Sin clave de API se analizan <b>planos/croquis</b> localmente y se puede describir la planta con texto. Para reconocer equipos en <b>fotografías</b>, agregue su clave de Claude en Ajustes.'}</p>
      <div class="row wrap"><button class="btn primary" id="anNew">📷 Analizar imágenes / plano</button><button class="btn" id="anPhoto">➕ Agregar objeto por foto</button><button class="btn" id="anCat">＋ Catálogo</button></div>
      <p class="small muted" style="margin-top:8px">Estado IA: ${ai ? `<span class="tag baja">Claude activo · ${h(ctl.settings.model)}</span>` : '<span class="tag media">Modo local (sin clave)</span>'}</p>
    </div>
    <div class="card">
      <b>Agregar por descripción</b>
      <p class="small muted">Escriba lo que quiere en la barra inferior o dicte por voz: «en esta zona me gustaría colocar un baño de 3 x 2,5 m», «coloca una fuente de agua junto a la oficina». Lo agregado queda guardado en la memoria y se tendrá en cuenta en todos los belts.</p>
    </div>
    <h4>Planta actual</h4>
    <div class="card small"><dl class="kv"><dt>Nave</dt><dd>${p.site.width} × ${p.site.depth} m (${fmt(p.site.width * p.site.depth, 0)} m²), alto ${p.site.height} m</dd><dt>Objetos</dt><dd>${p.base.objects.length} (${p.base.objects.filter((o) => o.userAdded).length} agregados por usted)</dd><dt>Etapas</dt><dd>${byStage.map((x) => `${h(x.s.name)} (${x.n})`).join(' · ') || '—'}</dd></dl></div>
    ${an ? `<h4>Resultado del análisis</h4><div class="card small">${an.processDescription ? `<p>${h(an.processDescription)}</p>` : ''}${an.images?.length ? `<div class="thumbs">${an.images.map((s) => `<img src="${s}" alt="imagen analizada"/>`).join('')}</div>` : ''}${an.observations?.length ? `<b>Observaciones</b><ul>${an.observations.map((o) => `<li>${h(o)}</li>`).join('')}</ul>` : ''}${an.wastes?.length ? `<b>Desperdicios detectados</b><ul>${an.wastes.map((o) => `<li>${h(o)}</li>`).join('')}</ul>` : ''}${an.notes?.length ? `<ul>${an.notes.map((o) => `<li>${h(o)}</li>`).join('')}</ul>` : ''}</div>` : ''}`;
  $('#anNew', el).onclick = () => openAnalysisModal(ctl);
  $('#anPhoto', el).onclick = () => $('#filePhoto').click();
  $('#anCat', el).onclick = () => openCatalog(ctl);
}

// ---------------------------------------------------------------- Six Sigma
function panelSigma(ctl, el) {
  const cur = ctl.current();
  const a = ctl.analytics;
  const m = a.metrics;
  let html = `<h3>📈 Optimización Six Sigma</h3>
    <p class="small muted">Elija un nivel: la aplicación reordena automáticamente la planta (solo con lo que existe) y explica cada paso. Los niveles son acumulativos y respetan los objetos marcados como <b>fijos</b>.</p>`;
  html += BELTS.filter((b) => b.id !== 'base')
    .map((b) => {
      const info = BELT_INFO[b.id];
      const on = cur.kind === 'belt' && cur.belt === b.id;
      const prop = ctl.proposals[b.id];
      return `<div class="card belt-card ${on ? 'sel' : ''}" data-belt="${b.id}"><div class="swatch" style="background:${b.color}"></div><div class="grow"><b>${b.name}</b> <span class="muted small">· ${info.focus}</span><div class="small muted">${info.text}</div>${prop ? `<div class="small">Índice propuesto: <b>${fmt(prop.metricsAfter.score)}</b> · recorrido ${fmt(prop.metricsAfter.travel)} m</div>` : ''}</div><button class="btn small ${on ? 'primary' : ''}">${on ? 'Viendo' : 'Aplicar'}</button></div>`;
    })
    .join('');
  html += `<h4>Estado de la vista</h4>`;
  if (cur.kind === 'belt') {
    const prop = cur.prop;
    const mb = prop.metricsBefore;
    const ma = prop.metricsAfter;
    html += `<div class="metric-grid">${metricBox('Índice', mb.score, ma.score, false)}${metricBox('Recorrido m', mb.travel, ma.travel)}${metricBox('Retrocesos', mb.backtracks, ma.backtracks)}${metricBox('Cruces', mb.crossings, ma.crossings)}${metricBox('Solapes', mb.overlaps, ma.overlaps)}${metricBox('Extintores %', mb.extCoverage, ma.extCoverage, false)}</div>
      <div class="card small" style="margin-top:8px"><b>${h(ma.level)}</b>${ma.next?.length ? `<div class="muted">Para subir de nivel: ${ma.next.map(h).join(' · ')}</div>` : ''}</div>
      <div class="row wrap"><button class="btn primary" id="sgAdopt">✔ Adoptar como planta real</button>${ctl.platform.isMobile ? '' : '<button class="btn" id="sgCmp">⇆ Comparar antes/después</button>'}<button class="btn" id="sgMoves">${ctl.showMoves ? 'Ocultar' : 'Ver'} movimientos</button><button class="btn" id="sgBase">← Planta actual</button></div>
      <h4>Pasos y justificación (${prop.steps.length})</h4>`;
    let lastBelt = null;
    for (const [i, st] of prop.steps.entries()) {
      if (st.belt !== lastBelt) {
        html += `<div class="row" style="margin-top:10px"><span class="dot" style="width:12px;height:12px;border-radius:50%;background:${beltById[st.belt].color};border:1px solid #fff5"></span><b>${beltById[st.belt].name}</b>${st.belt !== cur.belt ? '<span class="muted small">(incluido)</span>' : ''}</div>`;
        lastBelt = st.belt;
      }
      html += `<div class="step" style="border-left-color:${beltById[st.belt].color === '#111111' ? '#90a4ae' : beltById[st.belt].color}" data-step="${i}"><div class="head"><span class="phase">${h(st.phase)} · ${h(st.tool)}</span>${st.moves?.length ? `<button class="btn small" data-showstep="${i}">👁 ${st.moves.length}</button>` : ''}</div><div class="title">${h(st.title)}</div><div class="what">${h(st.what)}</div>${st.impact ? `<div class="impact">${h(st.impact)}</div>` : ''}<div class="why">${h(st.why)}</div>${st.detail ? `<ul>${st.detail.map((d) => `<li>${h(d)}</li>`).join('')}</ul>` : ''}</div>`;
    }
    if (prop.moves.length) html += `<h4>Movimientos totales (${prop.moves.length})</h4><div class="card small"><ul style="margin:0;padding-left:16px">${prop.moves.slice(0, 40).map((mv) => `<li>${h(describeMove(mv))}</li>`).join('')}</ul></div>`;
  } else if (cur.kind === 'version') {
    html += `<div class="card"><b>Historial: ${h(cur.label)}</b><p class="small muted">Está viendo una versión guardada (solo lectura).</p><div class="row wrap"><button class="btn primary" id="sgRestore">↺ Restaurar como planta actual</button><button class="btn" id="sgBase">← Volver</button></div></div>`;
    if (cur.steps?.length) html += cur.steps.map((st) => `<div class="step"><div class="phase">${h(st.phase)} · ${h(st.tool)}</div><div class="title">${h(st.title)}</div><div class="what">${h(st.what)}</div><div class="why">${h(st.why)}</div></div>`).join('');
  } else {
    html += `<div class="metric-grid"><div class="metric"><small>Índice</small><b>${fmt(m.score)}</b></div><div class="metric"><small>Recorrido</small><b>${fmt(m.travel, 0)} m</b></div><div class="metric"><small>Retrocesos</small><b>${m.backtracks}</b></div><div class="metric"><small>Cruces</small><b>${m.crossings}</b></div><div class="metric"><small>Solapes</small><b>${m.overlaps}</b></div><div class="metric"><small>Desorden</small><b>${m.clutter.length}</b></div></div>
      <div class="card small" style="margin-top:8px"><b>${h(m.level.name)}</b>${m.level.next?.length ? `<div class="muted">Siguiente nivel: ${m.level.next.map(h).join(' · ')}</div>` : ''}<p class="muted" style="margin:6px 0 0">Comience con <b>White Belt</b> y avance nivel por nivel para ver cómo mejora la planta y por qué.</p></div>`;
  }
  el.innerHTML = html;
  $$('.belt-card', el).forEach((c) => (c.onclick = () => ctl.applyBelt(c.dataset.belt)));
  $('#sgAdopt', el)?.addEventListener('click', () => ctl.adoptProposal());
  $('#sgCmp', el)?.addEventListener('click', () => ctl.toggleCompare(true));
  $('#sgMoves', el)?.addEventListener('click', () => {
    ctl.showMoves = !ctl.showMoves;
    ctl.refresh3D();
    ctl.renderPanel();
  });
  $('#sgBase', el)?.addEventListener('click', () => ctl.setView('base'));
  $('#sgRestore', el)?.addEventListener('click', () => ctl.restoreVersion(ctl.previewVersion.id));
  $$('[data-showstep]', el).forEach((b) =>
    (b.onclick = (e) => {
      e.stopPropagation();
      const st = cur.prop.steps[+b.dataset.showstep];
      ctl.viewer.setMoves(st.moves, true);
      toast(`Mostrando los ${st.moves.length} movimientos del paso «${st.title}».`, 'info', { timeout: 3000 });
    })
  );
}

// ---------------------------------------------------------------- PCC
function panelPCC(ctl, el) {
  const a = ctl.analytics;
  const today = new Date().toISOString().slice(0, 10);
  const chk = (ctl.project.checklist ||= {})[today] || {};
  const done = a.pcc.filter((p) => chk[p.id]).length;
  el.innerHTML = `
    <h3>🛡️ Puntos Críticos de Control</h3>
    <p class="small muted">Según los equipos presentes (HACCP). Los marcadores <span class="tag pcc">PCC</span> y <span class="tag pc">PC</span> aparecen en 3D sobre cada etapa.</p>
    <div class="card small"><b>📄 Plan de PCC y PC en Word</b><p class="muted">Documento para imprimir y capacitar: cada PCC y PC con su peligro, límite, qué se mide, paso a paso, qué hacer si falla, verificación, programas prerrequisito y formatos de registro listos para llenar. ${ctl.analytics.pcc.filter((p) => p.kind === 'PCC').length} PCC · ${ctl.analytics.pcc.filter((p) => p.kind !== 'PCC').length} PC.</p><button class="btn primary" id="pccWord">📄 Descargar plan de PCC y PC (Word)</button></div>
    <div class="card"><div class="row"><b class="grow">Lista de chequeo de hoy (${today})</b><span>${done}/${a.pcc.length}</span></div><div class="progress" style="margin-top:6px"><i style="width:${a.pcc.length ? (done / a.pcc.length) * 100 : 0}%"></i></div></div>
    ${a.pcc
      .map(
        (p) => `<details class="card"><summary class="row"><input type="checkbox" data-chk="${p.id}" ${chk[p.id] ? 'checked' : ''} title="Verificado hoy"/><span class="tag ${p.kind === 'PCC' ? 'pcc' : 'pc'}">${p.kind}</span><b class="grow">${h(p.title)}</b><span class="small muted">RPN ${p.rpn}</span></summary>
      <dl class="kv small" style="margin-top:8px"><dt>Peligro</dt><dd>${h(p.hazard)}</dd><dt>Límite</dt><dd><b>${h(p.limit)}</b></dd><dt>Monitoreo</dt><dd>${h(p.monitoring)} (${h(p.frequency)})</dd><dt>Responsable</dt><dd>${h(p.responsible)}</dd><dt>Corrección</dt><dd>${h(p.corrective)}</dd><dt>Verificación</dt><dd>${h(p.verification)}</dd><dt>Registro</dt><dd>${h(p.record)}</dd></dl>${p.why ? `<p class="small muted">${h(p.why)}</p>` : ''}${p.steps?.length ? `<b class="small">Paso a paso</b><ol class="small">${p.steps.map((st) => `<li>${h(st)}</li>`).join('')}</ol>` : ''}</details>`
      )
      .join('')}
    <h4>Puntos de mejora detectados (${a.issues.length})</h4>
    ${a.issues.length ? a.issues.slice(0, 30).map((it, i) => `<button class="list-btn" data-issue="${i}"><span class="tag ${it.severity}">${it.severity}</span><span class="grow"><b>${h(it.title)}</b><br/><span class="small muted">${h(it.detail)}</span></span>📍</button>`).join('') : '<div class="card small">Sin problemas detectados en esta vista. 👍</div>'}
    <h4>Equipos o elementos faltantes (${a.missing.length})</h4>
    <p class="small muted">No se agregan solos: usted decide. Al agregarlos quedan en la memoria y los belts los tendrán en cuenta.</p>
    ${a.missing.map((mi, i) => `<div class="card"><div class="row"><span style="font-size:20px">${getType(mi.type).icon}</span><div class="grow"><b>${h(mi.name)}</b>${mi.count ? ` × ${mi.count}` : ''} <span class="tag ${mi.priority}">${mi.priority}</span><div class="small muted">${h(mi.why)}</div><div class="small muted">Referencia: ${h(mi.norm)}</div></div></div><div class="row" style="margin-top:6px"><button class="btn small primary" data-addmiss="${i}">Agregar automáticamente</button><button class="btn small" data-placemiss="${i}">Ubicar yo mismo</button></div></div>`).join('') || '<div class="card small">No falta nada esencial. ✅</div>'}`;
  $('#pccWord', el).onclick = () => exportHaccpWord(ctl);
  $$('[data-chk]', el).forEach((c) =>
    (c.onclick = (e) => {
      e.stopPropagation();
      (ctl.project.checklist[today] ||= {})[c.dataset.chk] = c.checked;
      ctl.markDirty('project');
      ctl.renderPanel();
    })
  );
  $$('[data-issue]', el).forEach((b) =>
    (b.onclick = () => {
      const it = a.issues[+b.dataset.issue];
      ctl.viewer.flyTo(new Vector3(it.pos.x, 0, it.pos.z), ctl.nav.mode === 'walk' ? null : ctl.nav.orbit);
      if (it.ids?.length && ctl.isEditable()) ctl.select(it.ids[0]);
      if (ctl.platform.isMobile) ctl.closeSheet();
    })
  );
  $$('[data-addmiss]', el).forEach((b) =>
    (b.onclick = () => {
      const mi = a.missing[+b.dataset.addmiss];
      const n = mi.count || 1;
      for (let i = 0; i < n; i++) {
        const pos = suggestPosition(mi.type, ctl.current().objects, ctl.current().site);
        ctl.addObject(mi.type, { ...pos, fixed: false, source: 'sugerencia' }, { silent: i < n - 1 });
      }
    })
  );
  $$('[data-placemiss]', el).forEach((b) =>
    (b.onclick = () => {
      const mi = a.missing[+b.dataset.placemiss];
      if (ctl.platform.isMobile) ctl.closeSheet();
      ctl.startPlacement(mi.type, { fixed: true, source: 'sugerencia' });
    })
  );
}

// ---------------------------------------------------------------- Personal
function panelStaff(ctl, el) {
  const a = ctl.analytics;
  const sm = a.staff;
  const alloc = sm.allocation(S.staff);
  const prod = ctl.production;
  const demand = prod.dailyTargetKg / (prod.shiftHours || 8);
  el.innerHTML = `
    <h3>👷 Personal y capacidad</h3>
    <div class="card">
      <div class="row"><b class="grow">Personas en la simulación</b><b style="font-size:22px">${S.staff}</b></div>
      <input type="range" id="stSlider" min="1" max="${sm.maxUseful}" value="${S.staff}" step="1"/>
      <div class="row small muted"><span class="grow">Mínimo: 1</span><span>Máximo útil: ${sm.maxUseful}</span></div>
      ${sm.crew ? `<div class="small" style="margin-top:6px">Para operar la línea de forma constante: <b>${sm.crew.min} personas</b>; recomendado <b>${sm.crew.recommended}</b>.${S.staff < sm.crew.min ? ' <span style="color:#ff8a80">Con menos de ' + sm.crew.min + ' personas los puestos se turnan y la línea se detiene a ratos.</span>' : ''}</div><ul class="small crew">${sm.crew.roles.map((r, i) => `<li class="${i < S.staff ? 'on' : ''}"><b>${i + 1}. ${h(r.name)}</b>: ${h(r.text)}</li>`).join('')}</ul>` : ''}
      <div class="row wrap" style="margin-top:6px"><button class="btn small" id="stOpt">Óptimo (${sm.optimal})</button>${sm.minForDemand ? `<button class="btn small" id="stDem">Para la meta (${sm.minForDemand})</button>` : ''}<label class="check"><input type="checkbox" id="stAnim" ${S.animateStaff ? 'checked' : ''}/> Animar personal</label></div>
    </div>
    <div class="metric-grid"><div class="metric"><small>Producción</small><b>${fmt(alloc.X, 0)}</b> kg/h</div><div class="metric"><small>Por turno (${prod.shiftHours} h)</small><b>${fmt(alloc.X * prod.shiftHours, 0)}</b> kg</div><div class="metric"><small>${h(ctl.project.site.boxName || 'Cajas')} de 20 kg / turno</small><b>${fmt((alloc.X * prod.shiftHours) / prod.units.kgPerCaja, 0)}</b></div><div class="metric"><small>kg/h por persona</small><b>${fmt(alloc.X / S.staff, 0)}</b></div><div class="metric"><small>Capacidad máx.</small><b>${fmt(sm.Xmax, 0)}</b> kg/h</div><div class="metric"><small>Meta</small><b>${fmt(demand, 0)}</b> kg/h</div></div>
    <div class="card small" style="margin-top:8px"><b>Restricción actual:</b> ${h(alloc.bottleneck?.name || '—')}. ${alloc.bottleneck?.id === 'mano_obra' ? 'Agregar personal aumenta la producción.' : 'Más personal ya no aumenta la producción: hay que mejorar esa etapa.'}</div>
    <h4>Curva producción vs. personal</h4>
    <canvas class="chart" id="stChart"></canvas>
    <h4>Asignación sugerida</h4>
    <table class="tbl"><thead><tr><th>Etapa</th><th class="num">Capacidad kg/h</th><th class="num">Personas</th><th class="num">Uso</th></tr></thead><tbody>
    ${alloc.rows.map((r) => `<tr><td>${h(r.name)}</td><td class="num">${fmt(r.C, 0)}</td><td class="num">${r.people.toFixed(1)}</td><td class="num">${Math.round(r.util * 100)}%</td></tr>`).join('')}
    <tr><td>${sm.crew ? 'Ayudante: pallets, canastas vacías, cuarto frío y relevos' : 'Transporte de material'}</td><td class="num">—</td><td class="num">${alloc.transport.toFixed(1)}</td><td class="num"></td></tr></tbody></table>
    <p class="small muted">Valores fraccionarios = personas polivalentes que rotan entre puestos. El transporte depende del recorrido del layout (${fmt(a.metrics.travel, 0)} m) y de si hay estibador, montacargas o bandas. Optimizar con los belts reduce el personal de transporte.</p>
    <h4>Velocidad de la animación</h4><input type="range" id="stSpeed" min="0.25" max="3" step="0.25" value="${ctl.people.speedFactor}"/>`;
  const sl = $('#stSlider', el);
  sl.oninput = () => {
    S.staff = +sl.value;
    ctl.computeAnalytics();
    ctl.renderHUD();
  };
  sl.onchange = () => {
    ctl.markDirty('project');
    ctl.refresh3D();
    ctl.renderPanel();
  };
  $('#stOpt', el).onclick = () => ctl.runActions([{ action: 'set_staff', staff: sm.optimal }]);
  $('#stDem', el)?.addEventListener('click', () => ctl.runActions([{ action: 'set_staff', staff: sm.minForDemand }]));
  $('#stAnim', el).onchange = (e) => {
    S.animateStaff = e.target.checked;
    ctl.refresh3D();
  };
  $('#stSpeed', el).oninput = (e) => (ctl.people.speedFactor = +e.target.value);
  requestAnimationFrame(() =>
    drawChart($('#stChart', el), { series: [{ data: sm.curve.map((p) => p.x), color: '#00bcd4' }, ...(demand ? [{ data: sm.curve.map(() => demand), color: '#ff7043' }] : [])], labels: sm.curve.map((p) => p.n), highlight: S.staff - 1, yLabel: 'kg/h (azul) · meta (naranja)' })
  );
}

// ---------------------------------------------------------------- Inventario
function panelInventory(ctl, el) {
  const inv = ctl.inventory;
  const low = lowStock(inv);
  const present = new Set(ctl.current().objects.map((o) => getType(o.type).warehouse).filter(Boolean));
  el.innerHTML = `
    <h3>📦 Inventario virtual</h3>
    <p class="small muted">Entre a cada almacén en 3D (o camine por la planta y acérquese). También por texto/voz: «saca 2 cascos», «agrega 10 tazas de catación», «¿cuántos guantes hay?».</p>
    ${WAREHOUSES.map((w) => {
      const items = inv.warehouses[w.id] || [];
      const nLow = items.filter((i) => i.qty <= i.min).length;
      return `<button class="list-btn" data-wh="${w.id}"><span style="font-size:22px">${w.icon}</span><span class="grow"><b>${h(w.name)}</b><br/><span class="small muted">${items.length} ítems · ${nLow ? `<span style="color:#ff8a80">${nLow} por reponer</span>` : 'OK'}${present.has(w.id) ? ' · en la planta' : ' · <span style="color:#ffe082">no ubicado en 3D</span>'}</span></span>🧊</button>`;
    }).join('')}
    ${inventoryDetailHtml(ctl, ctl._invDetailWh || 'reactivos')}
    <h4>Por reponer (${low.length})</h4>
    ${low.length ? `<table class="tbl"><tbody>${low.map((l) => `<tr><td>${warehouseById[l.warehouseId].icon} ${h(l.item.name)}</td><td class="num">${l.item.qty} / mín ${l.item.min} ${h(l.item.unit)}</td></tr>`).join('')}</tbody></table>` : '<div class="card small">Todo con existencias suficientes. ✅</div>'}
    <h4>Cuarto frío</h4>
    <div class="grid2"><label class="field">Temperatura objetivo (°C)<input type="number" id="cfT" value="${inv.coldRoom.setpointC}" step="0.5"/></label><label class="field">Humedad relativa (%)<input type="number" id="cfH" value="${inv.coldRoom.humidity}" step="1"/></label></div>
    <h4>Movimientos recientes</h4>
    ${inv.log.length ? `<table class="tbl"><tbody>${inv.log.slice(0, 12).map((l) => `<tr><td class="small muted">${fmtDate(l.ts)}</td><td>${h(l.name)}</td><td class="num" style="color:${l.delta >= 0 ? '#69f0ae' : '#ff8a80'}">${l.delta > 0 ? '+' : ''}${l.delta}</td></tr>`).join('')}</tbody></table>` : '<p class="small muted">Sin movimientos.</p>'}
    <div class="row wrap" style="margin-top:10px"><button class="btn" id="invCsv">⬇ Exportar inventario (CSV)</button></div>`;
  $$('[data-wh]', el).forEach((b) => (b.onclick = () => ctl.openWarehouse(b.dataset.wh)));
  bindInventoryDetail(ctl, el, () => {
    const y = el.scrollTop;
    ctl.renderPanel();
    el.scrollTop = y;
  });
  $('#cfT', el).onchange = (e) => {
    inv.coldRoom.setpointC = +e.target.value;
    ctl.markDirty('inventory');
  };
  $('#cfH', el).onchange = (e) => {
    inv.coldRoom.humidity = +e.target.value;
    ctl.markDirty('inventory');
  };
  $('#invCsv', el).onclick = () => download(`inventario-${ctl.project.name}.csv`, '\ufeff' + inventoryCSV(inv), 'text/csv;charset=utf-8');
}

/** Panel lateral dentro de la vista 3D del almacén. */
export function renderWarehouseSide(ctl, whId, itemId = null) {
  const side = $('#whSide');
  const items = ctl.inventory.warehouses[whId] || [];
  const w = warehouseById[whId];
  side.innerHTML = `<h3>${w.icon} ${h(w.name)}</h3>
    <p class="small muted">Toque una caja o etiqueta en 3D para seleccionar el ítem. Al sumar o restar, las unidades entran o salen por la puerta.</p>
    <table class="tbl"><thead><tr><th>Ítem</th><th class="num">Cant.</th><th></th></tr></thead><tbody>
    ${items.map((it) => `<tr class="${it.id === itemId ? 'sel' : ''}" style="${it.id === itemId ? 'background:#00bcd41a' : ''}"><td><a href="#" data-focus="${it.id}" style="color:${it.qty <= it.min ? '#ff8a80' : 'inherit'}">${h(it.name)}</a><div class="small muted">${h(it.unit)} · mín ${it.min}${it.lot ? ` · lote ${h(it.lot)}` : ''}${it.expires ? ` · vence ${h(it.expires)}` : ''}</div></td><td class="num">${it.qty}</td><td><div class="qty-ctl"><button data-d="-1" data-it="${it.id}">−</button><button data-d="1" data-it="${it.id}">+</button></div></td></tr>`).join('')}
    </tbody></table>
    <h4>Ajuste rápido</h4>
    <div class="row"><select id="whItem" class="grow">${items.map((it) => `<option value="${it.id}" ${it.id === itemId ? 'selected' : ''}>${h(it.name)}</option>`).join('')}</select><input type="number" id="whQty" value="1" style="width:80px"/></div>
    <div class="row" style="margin-top:6px"><button class="btn" id="whOut">− Retirar</button><button class="btn primary" id="whIn">+ Ingresar</button></div>
    <h4>Nuevo ítem o detalles</h4>
    <div class="row wrap"><button class="btn" id="niAdd">＋ Agregar ítem detallado</button>${itemId ? '<button class="btn" id="niEdit">✎ Editar el seleccionado</button>' : ''}</div>
    <p class="small muted">Sólidos (g, kg), líquidos (mL, L) o unidades, con lote, vencimiento, concentración y ubicación.</p>`;
  const apply = (id, d) => {
    const it = adjustItem(ctl.inventory, whId, id, d, 'manual');
    ctl.markDirty('inventory');
    ctl._whRefresh();
    renderWarehouseSide(ctl, whId, id);
    if (it.qty <= it.min) toast(`⚠️ ${it.name}: quedan ${it.qty} ${it.unit} (mínimo ${it.min}). Reponer.`, 'warn', { timeout: 3500 });
  };
  $$('[data-it]', side).forEach((b) => (b.onclick = () => apply(b.dataset.it, +b.dataset.d)));
  $$('[data-focus]', side).forEach((a) =>
    (a.onclick = (e) => {
      e.preventDefault();
      ctl.whView?.focusItem(a.dataset.focus);
      renderWarehouseSide(ctl, whId, a.dataset.focus);
    })
  );
  $('#whIn', side).onclick = () => apply($('#whItem', side).value, Math.abs(+$('#whQty', side).value || 1));
  $('#whOut', side).onclick = () => apply($('#whItem', side).value, -Math.abs(+$('#whQty', side).value || 1));
  $('#niAdd', side).onclick = () => openItemModal(ctl, whId, null, () => renderWarehouseSide(ctl, whId));
  $('#niEdit', side)?.addEventListener('click', () => openItemModal(ctl, whId, itemId, () => renderWarehouseSide(ctl, whId, itemId)));
}

// ---------------------------------------------------------------- Producción
function boxesHtml(c, max = 80) {
  const full = Math.min(c.cajasCompletas, max);
  let s = '<div class="boxes">';
  for (let i = 0; i < full; i++) s += '<div class="bx" title="Caja completa"><span>20</span></div>';
  if (c.cajasCompletas > max) s += `<div class="small muted">+${c.cajasCompletas - max} más</div>`;
  if (c.restoKg > 0) s += `<div class="bx partial" title="Caja parcial: ${fmt(c.restoKg, 2)} kg"><i style="height:${(c.restoKg / (c.restoKg + c.kgParaCompletarUltima)) * 100}%"></i><span>${fmt(c.restoKg, 1)}</span></div>`;
  return s + '</div>';
}

export function showConversion(ctl, c, kind) {
  const u = ctl.production.units;
  const lines = describeConversion(c, u);
  modal({
    title: kind ? `${entryLabel(kind)} registrada` : 'Conversión de café',
    body: `<div class="metric-grid"><div class="metric"><small>Sacos</small><b>${fmt(c.sacos, 2)}</b></div><div class="metric"><small>Latas</small><b>${fmt(c.latas, 2)}</b></div><div class="metric"><small>Kilogramos</small><b>${fmt(c.kg, 2)}</b></div><div class="metric"><small>Cajas completas</small><b>${c.cajasCompletas}</b></div><div class="metric"><small>Caja parcial</small><b>${c.restoKg > 0 ? `${fmt(c.restoKg, 2)} kg` : '—'}</b></div><div class="metric"><small>Total cajas</small><b>${c.totalCajas}</b></div></div>
      <p>${lines.map(h).join('<br/>')}</p>${boxesHtml(c)}
      <p class="small muted">Equivalencias usadas: 1 saco = ${u.latasPerSaco} latas · 1 lata = ${fmt(u.kgPerLata, 2)} kg · 1 caja = ${fmt(u.kgPerCaja, 2)} kg (editable en Producción).</p>`,
    footer: [
      ...(kind ? [] : [{ label: 'Registrar como recepción', run: (cl) => (cl(), ctl.runActions([{ action: 'production_register', kind: 'recepcion', qty: c.qty, unit: c.unit }])) }]),
      { label: 'Aceptar', kind: 'primary', run: (cl) => cl() }
    ]
  });
}

function panelProduction(ctl, el) {
  const prod = ctl.production;
  const u = prod.units;
  const st = productionStats(prod, ctl.analytics.throughput);
  const weights = prod.entries.flatMap((e) => e.weights || []);
  const cap = boxCapability(weights, u);
  const unitOpts = ['saco', 'lata', 'kg', 'caja', 'arroba', 'carga', 'ton'].map((x) => `<option value="${x}">${unitLabel(x, 2)}</option>`).join('');
  el.innerHTML = `
    <h3>☕ Producción de café</h3>
    ${ordersCardHtml(ctl)}
    <div class="card"><b>Conversor rápido</b>
      <div class="row" style="margin-top:6px"><input type="number" id="cvQty" value="5" min="0" step="any" style="width:110px"/><select id="cvUnit">${unitOpts}</select><button class="btn" id="cvGo">Convertir</button></div>
      <div id="cvOut" class="small" style="margin-top:6px"></div>
    </div>
    <div class="card"><b>Registrar movimiento</b>
      <div class="grid2" style="margin-top:6px"><select id="rgKind"><option value="recepcion">Recepción (entra café)</option><option value="envio">Envío a producción</option><option value="produccion">Producción terminada</option><option value="despacho">Despacho</option><option value="merma">Merma / rechazo</option></select><div class="row"><input type="number" id="rgQty" value="1" step="any"/><select id="rgUnit">${unitOpts}</select></div></div>
      <input type="text" id="rgNote" placeholder="Nota (lote, proveedor…)" style="margin-top:6px"/>
      <button class="btn primary" id="rgGo" style="margin-top:6px">Registrar</button>
      <p class="small muted" style="margin:6px 0 0">También por voz o texto: «entraron 5 sacos», «envié 12 cajas a producción», «se produjeron 300 kg».</p>
    </div>
    ${batchCardHtml(ctl)}
    <h4>Hoy</h4>
    <div class="metric-grid"><div class="metric"><small>Recibido</small><b>${fmt(st.recibidoHoy, 0)}</b> kg</div><div class="metric"><small>Enviado a prod.</small><b>${fmt(st.enviadoHoy, 0)}</b> kg</div><div class="metric"><small>Producido</small><b>${fmt(st.producidoHoy, 0)}</b> kg</div><div class="metric"><small>kg/hora</small><b>${fmt(st.kgH, 0)}</b><div class="small muted">${st.kgHReal ? 'real' : 'estimado (layout + personal)'}</div></div><div class="metric"><small>Stock MP</small><b>${fmt(st.stockMP, 0)}</b> kg</div><div class="metric"><small>Pendiente</small><b>${st.horasParaProcesar != null ? `${fmt(st.horasParaProcesar, 1)} h` : '—'}</b><div class="small muted">${fmt(st.pendiente, 0)} kg por procesar</div></div></div>
    ${st.cumplimientoMeta != null ? `<div class="card small" style="margin-top:8px">Meta diaria ${fmt(prod.dailyTargetKg, 0)} kg · cumplimiento ${Math.round(st.cumplimientoMeta * 100)} % <div class="progress" style="margin-top:4px"><i style="width:${Math.min(100, st.cumplimientoMeta * 100)}%"></i></div>Takt: ${st.taktMinPorCaja ? fmt(st.taktMinPorCaja, 1) : '—'} min por caja de ${u.kgPerCaja} kg</div>` : ''}
    <h4>Producción por hora (hoy)</h4><canvas class="chart" id="pdHour"></canvas>
    <h4>Últimos 7 días</h4><canvas class="chart" id="pdDays"></canvas>
    <h4>Registros</h4>
    ${prod.entries.length ? `<table class="tbl"><thead><tr><th>Fecha</th><th>Tipo</th><th class="num">Cantidad</th><th class="num">kg</th><th class="num">Cajas</th><th></th></tr></thead><tbody>${[...prod.entries].reverse().slice(0, 25).map((e) => `<tr><td class="small">${fmtDate(e.ts)}</td><td>${h(entryLabel(e.type))}${e.note ? `<div class="small muted">${h(e.note)}</div>` : ''}</td><td class="num">${fmt(e.qty, 2)} ${h(unitLabel(e.unit, e.qty))}</td><td class="num">${fmt(e.kg, 1)}</td><td class="num">${e.boxes}</td><td><button class="btn small" data-del="${e.id}">✕</button></td></tr>`).join('')}</tbody></table>` : '<p class="small muted">Sin registros todavía.</p>'}
    <h4>Control de peso de cajas (Cp / Cpk)</h4>
    <div class="card small">Escriba pesos reales de cajas separados por espacios o «;» (objetivo ${u.kgPerCaja} ± ${u.boxTolerance} kg).
      <textarea id="wtIn" placeholder="20,05 19,98 20,1 …"></textarea><button class="btn" id="wtGo">Agregar pesos</button>
      ${cap ? `<div class="metric-grid" style="margin-top:8px"><div class="metric"><small>n</small><b>${cap.n}</b></div><div class="metric"><small>Media</small><b>${cap.mean.toFixed(2)}</b></div><div class="metric"><small>Desv.</small><b>${cap.sd.toFixed(3)}</b></div><div class="metric"><small>Cp</small><b>${Number.isFinite(cap.cp) ? cap.cp.toFixed(2) : '∞'}</b></div><div class="metric"><small>Cpk</small><b style="color:${cap.cpk >= 1.33 ? '#69f0ae' : '#ff8a80'}">${Number.isFinite(cap.cpk) ? cap.cpk.toFixed(2) : '∞'}</b></div><div class="metric"><small>Nivel σ</small><b>${cap.sigmaLevel.toFixed(1)}</b></div></div><canvas class="chart" id="pdW"></canvas>` : ''}
    </div>
    <h4>Defectos (nivel sigma del proceso)</h4>
    <div class="grid2"><label class="field">Unidades defectuosas<input type="number" id="dfU" value="${prod.defects.units}"/></label><label class="field">Oportunidades totales<input type="number" id="dfO" value="${prod.defects.opportunities}"/></label></div>
    <p class="small">DPMO: <b>${fmt((prod.defects.units / Math.max(1, prod.defects.opportunities)) * 1e6, 0)}</b> → nivel sigma ≈ <b>${sigmaFromDPMO((prod.defects.units / Math.max(1, prod.defects.opportunities)) * 1e6).toFixed(2)} σ</b></p>
    <h4>Equivalencias y metas</h4>
    <div class="grid2">
      <label class="field">kg por lata<input type="number" step="0.1" id="uL" value="${u.kgPerLata}"/></label>
      <label class="field">Latas por saco<input type="number" step="0.1" id="uS" value="${u.latasPerSaco}"/></label>
      <label class="field">kg por caja<input type="number" step="0.5" id="uC" value="${u.kgPerCaja}"/></label>
      <label class="field">Tolerancia caja ± kg<input type="number" step="0.05" id="uT" value="${u.boxTolerance}"/></label>
      <label class="field">kg por arroba<input type="number" step="0.1" id="uA" value="${u.kgPerArroba}"/></label>
      <label class="field">kg por carga<input type="number" step="1" id="uG" value="${u.kgPerCarga}"/></label>
      <label class="field">Meta diaria (kg)<input type="number" step="10" id="mD" value="${prod.dailyTargetKg}"/></label>
      <label class="field">Horas por turno<input type="number" step="0.5" id="mH" value="${prod.shiftHours}"/></label>
      <label class="field">Precio de la energía (USD/kWh)<input type="number" step="0.01" min="0" id="uE" value="${u.kwhPrice || 0}"/></label>
    </div>
    <button class="btn small" id="uReset" style="margin-top:6px">Restaurar equivalencias (saco = 2 latas, lata = 13,6 kg, caja = 20 kg)</button>`;
  bindOrdersCard(ctl, el);
  bindBatchCard(ctl, el);
  const cv = () => {
    const c = convert(+$('#cvQty', el).value || 0, $('#cvUnit', el).value, u);
    $('#cvOut', el).innerHTML = describeConversion(c, u).map(h).join('<br/>') + boxesHtml(c, 40);
  };
  $('#cvGo', el).onclick = cv;
  $('#cvQty', el).oninput = cv;
  $('#cvUnit', el).onchange = cv;
  cv();
  $('#rgGo', el).onclick = () => {
    const kind = $('#rgKind', el).value;
    const qty = +$('#rgQty', el).value;
    if (!(qty > 0)) return toast('Escriba una cantidad mayor que cero.', 'warn');
    const note = $('#rgNote', el).value.trim();
    ctl.runActions([{ action: 'production_register', kind, qty, unit: $('#rgUnit', el).value }]).then(() => {
      if (note) {
        prod.entries[prod.entries.length - 1].note = note;
        ctl.markDirty('production');
        ctl.renderPanel();
      }
    });
  };
  $$('[data-del]', el).forEach((b) =>
    (b.onclick = () => {
      prod.entries = prod.entries.filter((e) => e.id !== b.dataset.del);
      ctl.markDirty('production');
      ctl.renderPanel();
    })
  );
  $('#wtGo', el).onclick = () => {
    const ws = $('#wtIn', el).value.split(/[\s;]+/).map((x) => parseFloat(x.replace(',', '.'))).filter((x) => Number.isFinite(x) && x > 0);
    if (!ws.length) return toast('Escriba al menos un peso.', 'warn');
    prod.entries.push({ ...makeEntry('produccion', 0, 'kg', u), qty: 0, kg: 0, boxes: 0, note: `${ws.length} pesos de control`, weights: ws });
    ctl.markDirty('production');
    ctl.renderPanel();
  };
  const num = (id, key, obj = u) =>
    ($(`#${id}`, el).onchange = (e) => {
      const v = parseFloat(e.target.value);
      if (Number.isFinite(v) && v > 0) {
        obj[key] = v;
        ctl.markDirty('production');
        ctl.computeAnalytics();
        ctl.renderPanel();
      }
    });
  num('uL', 'kgPerLata');
  num('uS', 'latasPerSaco');
  num('uC', 'kgPerCaja');
  num('uT', 'boxTolerance');
  num('uA', 'kgPerArroba');
  num('uG', 'kgPerCarga');
  $('#uE', el).onchange = (e) => {
    u.kwhPrice = Math.max(0, parseFloat(e.target.value) || 0);
    ctl.markDirty('production');
    ctl.renderPanel();
  };
  num('mD', 'dailyTargetKg', prod);
  num('mH', 'shiftHours', prod);
  $('#dfU', el).onchange = (e) => {
    prod.defects.units = Math.max(0, +e.target.value || 0);
    ctl.markDirty('production');
    ctl.renderPanel();
  };
  $('#dfO', el).onchange = (e) => {
    prod.defects.opportunities = Math.max(1, +e.target.value || 1);
    ctl.markDirty('production');
    ctl.renderPanel();
  };
  $('#uReset', el).onclick = () => {
    Object.assign(u, DEFAULT_UNITS);
    ctl.markDirty('production');
    ctl.renderPanel();
  };
  requestAnimationFrame(() => {
    drawChart($('#pdHour', el), { type: 'bar', series: [{ data: st.byHour, color: '#00bcd4' }], labels: st.byHour.map((_, i) => i), yLabel: 'kg producidos' });
    drawChart($('#pdDays', el), { series: [{ data: st.byDay.map((d) => d.recepcion), color: '#ff7043' }, { data: st.byDay.map((d) => d.produccion), color: '#69f0ae' }], labels: st.byDay.map((d) => new Date(d.day).toLocaleDateString('es-CO', { weekday: 'short' })), yLabel: 'kg recibidos (naranja) · producidos (verde)' });
    if (cap && $('#pdW', el)) drawChart($('#pdW', el), { series: [{ data: weights.slice(-40), color: '#00bcd4' }, { data: weights.slice(-40).map(() => cap.usl), color: '#e53935' }, { data: weights.slice(-40).map(() => cap.lsl), color: '#e53935' }, { data: weights.slice(-40).map(() => u.kgPerCaja), color: '#69f0ae' }], labels: weights.slice(-40).map((_, i) => i + 1), yLabel: 'peso por caja (kg)' });
  });
}

// ---------------------------------------------------------------- Historial
function panelHistory(ctl, el) {
  const vs = [...ctl.versions].reverse();
  const icons = { analysis: '🧠', demo: '🏭', belt: '📈', adopt: '✔', add: '➕', delete: '🗑️', edit: '✋', command: '💬', restore: '↺', manual: '💾', fotos: '📸', calibracion: '📐' };
  el.innerHTML = `
    <h3>🕓 Historial de la planta</h3>
    <p class="small muted">Memoria interna: cada análisis, orden, edición y belt queda guardado para ver cómo cambió la planta con el tiempo.</p>
    <div class="row wrap"><button class="btn primary" id="hsPlay">▶ Reproducir evolución</button><button class="btn" id="hsSave">💾 Guardar versión ahora</button></div>
    <h4>Índice del layout en el tiempo</h4><canvas class="chart" id="hsChart"></canvas>
    <h4>Versiones (${vs.length})</h4>
    ${vs
      .map(
        (v) => `<div class="card ${ctl.previewVersion?.id === v.id ? 'sel' : ''}"><div class="row"><span style="font-size:18px">${icons[v.kind] || '•'}</span><div class="grow"><b>${h(v.label)}</b><div class="small muted">${fmtDate(v.ts)} · ${v.objects.length} objetos${v.metrics ? ` · índice ${fmt(v.metrics.score)} · ${fmt(v.metrics.travel, 0)} m` : ''}</div></div>${v.belt && v.belt !== 'base' ? `<span class="dot" style="width:12px;height:12px;border-radius:50%;background:${beltById[v.belt]?.color};border:1px solid #fff5"></span>` : ''}</div>
      <div class="row wrap" style="margin-top:6px"><button class="btn small" data-view="${v.id}">👁 Ver</button><button class="btn small" data-restore="${v.id}">↺ Restaurar</button>${ctl.platform.isMobile ? '' : `<button class="btn small" data-cmp="${v.id}">⇆ Comparar</button>`}<button class="btn small danger" data-delv="${v.id}">✕</button></div></div>`
      )
      .join('')}`;
  $('#hsPlay', el).onclick = () => ctl.playEvolution();
  $('#hsSave', el).onclick = async () => {
    await ctl._version('manual', 'Versión guardada manualmente');
    toast('Versión guardada.', 'ok');
  };
  $$('[data-view]', el).forEach((b) => (b.onclick = () => ctl.previewVersionById(b.dataset.view)));
  $$('[data-restore]', el).forEach((b) => (b.onclick = () => ctl.restoreVersion(b.dataset.restore)));
  $$('[data-cmp]', el).forEach((b) =>
    (b.onclick = () => {
      const v = ctl.versions.find((x) => x.id === b.dataset.cmp);
      ctl.compareOn = true;
      $('#tglCompare')?.classList.add('on');
      $('#compareLabels').classList.remove('hidden');
      $('#cmpLeft').textContent = v.label;
      $('#cmpRight').textContent = 'Vista actual';
      ctl.viewer.setCompare(v.objects, v.label);
    })
  );
  $$('[data-delv]', el).forEach((b) =>
    (b.onclick = async () => {
      if (!(await confirmDialog('Eliminar versión', '¿Eliminar esta versión del historial?', 'Eliminar', 'danger'))) return;
      await deleteVersion(b.dataset.delv);
      ctl.versions = ctl.versions.filter((x) => x.id !== b.dataset.delv);
      ctl.renderPanel();
    })
  );
  const pts = ctl.versions.filter((v) => v.metrics);
  requestAnimationFrame(() => drawChart($('#hsChart', el), { series: [{ data: pts.map((v) => v.metrics.score), color: '#69f0ae' }], labels: pts.map((_, i) => i + 1), yLabel: 'índice (0-100)' }));
}

// ---------------------------------------------------------------- Ajustes
function panelSettings(ctl, el) {
  const s = ctl.settings;
  const p = ctl.project;
  const sideOf = (pt) => (!pt ? 'oeste' : pt.x <= 0.01 ? 'oeste' : pt.x >= p.site.width - 0.01 ? 'este' : pt.z <= 0.01 ? 'norte' : 'sur');
  const sides = ['oeste', 'este', 'norte', 'sur'].map((x) => `<option value="${x}">${x[0].toUpperCase() + x.slice(1)}</option>`).join('');
  el.innerHTML = `
    <h3>⚙️ Ajustes</h3>
    <h4>Inteligencia artificial (Claude)</h4>
    <div class="card">
      <p class="small muted">Para reconocer equipos en fotografías, identificar objetos por foto e interpretar órdenes libres se usa la API de Claude (Anthropic). Cree una clave en console.anthropic.com. La clave se guarda solo en este dispositivo y las imágenes se envían a la API únicamente cuando usted ejecuta un análisis.</p>
      <label class="field">Clave de API<input type="password" id="stKey" value="${h(s.apiKey)}" placeholder="sk-ant-…" autocomplete="off"/></label>
      <div class="grid2" style="margin-top:6px"><label class="field">Modelo<input type="text" id="stModel" value="${h(s.model)}"/></label><label class="field">Esfuerzo del análisis<select id="stEffort">${['low', 'medium', 'high', 'xhigh'].map((x) => `<option ${s.effort === x ? 'selected' : ''}>${x}</option>`).join('')}</select></label></div>
      <label class="check" style="margin-top:6px"><input type="checkbox" id="stUse" ${s.useAI ? 'checked' : ''}/> Usar IA cuando haya clave</label>
      <div class="row" style="margin-top:6px"><button class="btn primary" id="stSaveKey">Guardar</button><button class="btn" id="stTest">Probar conexión</button></div>
    </div>
    <h4>Gráficos</h4>
    <div class="card">
      <label class="field">Calidad<select id="stQ">${[['auto', 'Automática (recomendada)'], ['low', 'Baja (celulares / GPU integrada)'], ['medium', 'Media (GT 710/730, GT 1030)'], ['high', 'Alta (detallada)'], ['ultra', 'Ultra (GPU dedicada moderna)']].map(([v, t]) => `<option value="${v}" ${s.quality === v ? 'selected' : ''}>${t}</option>`).join('')}</select></label>
      <p class="small muted">Actual: ${h(ctl.viewer.qualityName)} · ${Math.round(ctl.viewer.fps)} FPS. En automático baja la calidad si la animación pierde fluidez.</p>
    </div>
    <h4>Nave de la planta</h4>
    <div class="card">
      <div class="grid3"><label class="field">Ancho (m)<input type="number" id="siW" value="${p.site.width}" step="0.5"/></label><label class="field">Profundidad (m)<input type="number" id="siD" value="${p.site.depth}" step="0.5"/></label><label class="field">Alto (m)<input type="number" id="siH" value="${p.site.height}" step="0.5"/></label></div>
      <div class="grid2" style="margin-top:6px"><label class="field">Muelle de recepción<select id="siIn">${sides}</select></label><label class="field">Muelle de despacho<select id="siOut">${sides}</select></label></div>
      <label class="field" style="margin-top:6px">Nombre del proyecto<input type="text" id="siName" value="${h(p.name)}"/></label>
      <button class="btn" id="siApply" style="margin-top:6px">Aplicar</button>
    </div>
    <h4>Datos</h4>
    <div class="row wrap"><button class="btn" id="dtExport">⬇ Exportar proyecto (JSON)</button><button class="btn" id="dtImport">⬆ Importar proyecto</button></div>
    <h4>Acerca de</h4>
    <div class="card small"><dl class="kv"><dt>Edición</dt><dd>${ctl.platform.isElectron ? 'Windows (escritorio)' : ctl.platform.isCapacitor ? 'Android (APK)' : ctl.platform.isMobile ? 'Navegador móvil' : 'Navegador de escritorio'}</dd><dt>Voz</dt><dd>${{ native: 'Reconocimiento nativo del teléfono', web: 'Web Speech API', none: 'Dictado del sistema (Windows + H)' }[voiceSupport()]}</dd><dt>Memoria</dt><dd>Local (IndexedDB) ${navigator.storage ? '· persistente' : ''}</dd><dt>Versión</dt><dd>PlantaSigma 3D 1.8.0</dd></dl></div>`;
  $('#siIn', el).value = sideOf(p.site.dockIn);
  $('#siOut', el).value = sideOf(p.site.dockOut);
  $('#stSaveKey', el).onclick = async () => {
    s.apiKey = $('#stKey', el).value.trim();
    s.model = $('#stModel', el).value.trim() || DEFAULT_MODEL;
    s.effort = $('#stEffort', el).value;
    s.useAI = $('#stUse', el).checked;
    await ctl.saveSettings();
    toast('Ajustes de IA guardados.', 'ok');
    ctl.renderPanel();
  };
  $('#stTest', el).onclick = async () => {
    const key = $('#stKey', el).value.trim();
    if (!key) return toast('Escriba la clave primero.', 'warn');
    const t = toast('Probando conexión con Claude…', 'info', { timeout: 20000 });
    try {
      const r = await testKey(key, $('#stModel', el).value.trim() || DEFAULT_MODEL);
      t.remove();
      toast(`Conexión correcta ✅ (${r.trim().slice(0, 40)})`, 'ok');
    } catch (e) {
      t.remove();
      toast(describeApiError(e), 'err', { timeout: 8000 });
    }
  };
  $('#stQ', el).onchange = async (e) => {
    s.quality = e.target.value;
    await ctl.saveSettings();
    ctl.viewer.autoQuality = s.quality === 'auto';
    ctl.viewer.setQuality(s.quality === 'auto' ? (ctl.platform.isMobile ? 'low' : 'high') : s.quality);
    ctl.refresh3D();
    ctl.renderPanel();
  };
  $('#siApply', el).onclick = () => {
    const W = Math.max(5, +$('#siW', el).value || p.site.width);
    const D = Math.max(5, +$('#siD', el).value || p.site.depth);
    const pt = (side) => (side === 'oeste' ? { x: 0, z: D / 2 } : side === 'este' ? { x: W, z: D / 2 } : side === 'norte' ? { x: W / 2, z: 0 } : { x: W / 2, z: D });
    p.site = { width: W, depth: D, height: Math.max(2.5, +$('#siH', el).value || p.site.height), dockIn: pt($('#siIn', el).value), dockOut: pt($('#siOut', el).value) };
    p.name = $('#siName', el).value.trim() || p.name;
    $('#projName').textContent = p.name;
    ctl.invalidateProposals();
    ctl.markDirty('project');
    ctl.viewer.setSite(p.site);
    ctl.refresh3D();
    toast('Nave actualizada.', 'ok');
  };
  $('#dtExport', el).onclick = async () => download(`${p.name.replace(/[^\w\- ]+/g, '')}.plantasigma.json`, JSON.stringify(await exportProject(p)), 'application/json');
  $('#dtImport', el).onclick = () => {
    const f = $('#fileImport');
    f.onchange = async () => {
      try {
        const data = JSON.parse(await f.files[0].text());
        const np = await importProject(data);
        await ctl.openProject(np);
        toast('Proyecto importado.', 'ok');
      } catch (e) {
        toast(`No se pudo importar: ${e.message}`, 'err');
      }
      f.value = '';
    };
    f.click();
  };
}

export { deepClone };
