// Inventario por gavetas y estantes: tarjetas que se tocan para anotar qué pasó (llegó, se usó,
// se dañó, se botó, se contó), agregar cosas con sugerencias, contar una gaveta completa, lista de
// compras, movimientos con deshacer y el cuarto frío por finca. Lo usan la pestaña «Inventario»,
// el interior 3D de cada lugar (placeView.js) y las órdenes por texto o voz.

import { fmt } from '../core/state.js';
import { norm } from '../core/catalog.js';
import { PLACES, placeById, drawerById, storageOf } from '../prod/places.js';
import { REASONS, STATE_LABEL, addNewItem, daysLeft, daysToExpire, inferKind, inventoryCSV, isDurable, isLot, itemById, itemsIn, itemsInPlace, levelOf, lowStock, moveItem, movementsCSV, movementSummary, removeItem, shoppingList, stockState, summarize, undoMove, updateItem } from '../prod/inventory.js';
import { coldStock, cratesIn, cratesOut, reagentsFor, useReagents } from '../prod/stockLinks.js';
import { batchSummary } from '../prod/batches.js';
import { $, $$, h, toast, modal, fmtDate, confirmDialog } from './dom.js';
import { saveBlob } from './saveFile.js';
import { COLORS, colorName, dot } from './batchPanel.js';

export const COLD_HOURS = 48; // tiempo máximo propuesto en el cuarto frío (PCC-2)

const ui = { q: '', filter: null, drawer: null, open: null, reason: null };
export const inventoryUI = ui;

const q2 = (v) => fmt(v, v % 1 && Math.abs(v) < 100 ? 2 : 0);
const isLiquid = (it) => (it.kind || inferKind(it.unit)) === 'liquido';
const isSolid = (it) => (it.kind || inferKind(it.unit)) === 'solido';
const stColor = { no: '#e53935', bajo: '#ffb300', ok: '#43a047' };

// ---------------------------------------------------------------- Movimientos
/** Avisa a la app de un cambio del inventario (guardar, vista 3D, rótulos) y ofrece deshacer. */
export function applyMove(ctl, itemId, reason, amount, opts = {}) {
  const r = moveItem(ctl.inventory, itemId, reason, amount, opts);
  if (!r) return null;
  ctl.inventoryChanged({ item: r.item, reason, delta: r.delta });
  const R = REASONS[reason];
  const it = r.item;
  const st = stockState(it);
  const what = reason === 'conteo' ? `hay ${q2(it.qty)} ${it.unit}` : `${r.delta > 0 ? '+' : ''}${q2(r.delta)} ${it.unit} → quedan ${q2(it.qty)} ${it.unit}`;
  const extra = r.missing ? ` (solo había ${q2(-r.delta)})` : '';
  const warn = !isLot(it) && st !== 'ok' && (r.delta < 0 || reason === 'conteo');
  toast(`${R.icon} ${it.name}: ${what}${extra}${warn ? ` · ⚠️ ${STATE_LABEL[st].toLowerCase()}` : ''}`, warn ? 'warn' : 'ok', { timeout: 5000, action: { label: 'Deshacer', run: () => undoAndRefresh(ctl, r.mov.id) } });
  return r;
}

export function undoAndRefresh(ctl, movId) {
  const m = undoMove(ctl.inventory, movId);
  if (!m) return toast('Ese movimiento ya no se puede deshacer.', 'warn');
  const hit = itemById(ctl.inventory, m.itemId);
  ctl.inventoryChanged({ item: hit?.item || null, reason: 'deshacer', delta: -m.delta });
  toast(`Se deshizo: ${m.name}.`, 'info', { timeout: 2500 });
}

// ---------------------------------------------------------------- Tarjeta de un ítem
/** Motivos que tienen sentido para cada cosa. */
function reasonsFor(it) {
  if (it.unit === 'canastas' && it.drawer === 'cf_canastas') return ['entrada', 'despacho', 'descarte', 'conteo'];
  if (isDurable(it)) return ['compra', 'dano', 'descarte', 'conteo'];
  return ['compra', 'uso', 'dano', 'descarte', 'conteo'];
}

function quickAmounts(it, reason) {
  const pack = it.pack?.size;
  const sets = { mL: [10, 20, 50, 100], L: [0.5, 1, 2, 5], gal: [0.5, 1, 2], g: [10, 50, 100], kg: [0.5, 1, 5, 10], canastas: [1, 5, 10, 20] };
  let list = sets[it.unit] || (it.qty > 150 ? [10, 50, 100] : [1, 2, 5, 10]);
  const out = list.map((n) => ({ n, label: `${q2(n)} ${it.unit === 'und' ? '' : it.unit}`.trim() }));
  if (pack && REASONS[reason].sign > 0) out.unshift({ n: pack, label: `1 ${it.pack.name} (${q2(pack)} ${it.unit})` });
  if (REASONS[reason].sign < 0 && it.qty > 0) out.push({ n: it.qty, label: `Todo (${q2(it.qty)})` });
  return out;
}

const defaultAmount = (it, reason) => (reason === 'conteo' ? it.qty : isLiquid(it) || isSolid(it) ? '' : 1);

function badges(ctl, it) {
  const b = [];
  const st = stockState(it);
  const left = daysToExpire(it);
  if (it.tie || it.batchId) {
    const hrs = it.since ? (Date.now() - it.since) / 3600000 : null;
    if (it.drawer === 'cf_canastas' && hrs != null) b.push(`<span class="tag ${hrs > COLD_HOURS ? 'alta' : ''}">🕓 ${hrs < 1 ? 'recién' : hrs < 48 ? `${Math.round(hrs)} h` : `${Math.round(hrs / 24)} días`} en frío</span>`);
  } else b.push(`<span class="tag" style="color:${stColor[st]};border-color:${stColor[st]}66">${STATE_LABEL[st]}</span>`);
  if (left != null) b.push(`<span class="tag ${left < 0 ? 'alta' : left <= 30 ? 'media' : ''}">${left < 0 ? 'Vencido' : left <= 60 ? `Vence en ${left} d` : `Vence ${h(it.expires)}`}</span>`);
  if (it.damaged > 0) b.push(`<span class="tag media">🔨 ${q2(it.damaged)} dañado${it.damaged === 1 ? '' : 's'}</span>`);
  if (!it.countedAt && !isLot(it)) b.push('<span class="tag" title="Cantidad de ejemplo: toque y elija «Conté» para poner la real">sin contar</span>');
  const d = daysLeft(ctl.inventory, it);
  if (d != null) b.push(`<span class="tag">alcanza ~${d} d</span>`);
  return b.join(' ');
}

export function itemCardHtml(ctl, it) {
  const open = ui.open === it.id;
  const lv = levelOf(it);
  const st = stockState(it);
  const crates = it.drawer === 'cf_canastas' && it.unit === 'canastas';
  const packs = it.pack?.size && it.qty > 0 ? it.qty / it.pack.size : null;
  const sub = crates ? `${fmt(it.qty * 20, 0)} kg · cintillo ${h(colorName(it.tie || '#fdd835').toLowerCase())}` : packs ? `≈ ${fmt(packs, 1)} ${h(it.pack.name)}${packs > 1.05 ? 's' : ''}` : '';
  return `<div class="inv-item ${open ? 'open' : ''} st-${st}" data-item="${it.id}">
    <button class="inv-head" data-toggle aria-expanded="${open}">
      <span class="inv-name">${it.tie ? dot(it.tie) + ' ' : ''}${h(it.name)}<small>${badges(ctl, it)}</small></span>
      <span class="inv-qty"><b>${q2(it.qty)}</b> ${h(it.unit)}${sub ? `<small>${sub}</small>` : ''}</span>
    </button>
    ${isLot(it) ? '' : `<div class="gauge" title="Nivel respecto a la última compra"><i style="width:${lv.pct * 100}%;background:${stColor[st]}"></i>${lv.minPct > 0 ? `<u style="left:${lv.minPct * 100}%" title="Mínimo: ${q2(it.min)} ${h(it.unit)}"></u>` : ''}</div>`}
    ${open ? actionsHtml(ctl, it) : ''}
  </div>`;
}

function actionsHtml(ctl, it) {
  const r = ui.reason;
  const R = r && REASONS[r];
  const slider = r === 'conteo' && (isLiquid(it) || isSolid(it));
  return `<div class="inv-actions">
    <div class="reasons">${reasonsFor(it).map((x) => `<button data-reason="${x}" class="${x === r ? 'on' : ''}" style="--c:${REASONS[x].color}"><span>${REASONS[x].icon}</span>${REASONS[x].short}</button>`).join('')}</div>
    ${
      R
        ? `<div class="amount" style="--c:${R.color}">
        <div class="small muted">${r === 'conteo' ? '¿Cuánto hay de verdad?' : `${R.label}: ¿cuánto?`}</div>
        <div class="row"><button class="step-btn" data-step="-1" aria-label="Menos">−</button><input type="number" inputmode="decimal" step="any" min="0" data-amount value="${defaultAmount(it, r)}" placeholder="0"/><span class="unit">${h(it.unit)}</span><button class="step-btn" data-step="1" aria-label="Más">+</button></div>
        ${slider ? `<input type="range" data-slider min="0" max="1" step="0.05" value="${levelOf(it).pct}" aria-label="Nivel que queda"/><div class="chips">${[['Vacío', 0], ['¼', 0.25], ['Medio', 0.5], ['¾', 0.75], ['Lleno', 1]].map(([l, k]) => `<button data-n="${Math.round(levelOf(it).full * k * 100) / 100}">${l}</button>`).join('')}</div>` : r === 'conteo' ? '' : `<div class="chips">${quickAmounts(it, r).map((a) => `<button data-n="${a.n}">${h(a.label)}</button>`).join('')}</div>`}
        <input type="text" data-note placeholder="Nota (opcional): proveedor, factura, qué pasó…"/>
        <div class="row"><span class="grow preview" data-preview></span><button class="btn primary" data-apply>Guardar</button></div>
      </div>`
        : '<p class="small muted" style="margin:6px 0 0">Toque qué pasó.</p>'
    }
    ${it.damaged > 0 ? `<div class="row wrap small" style="margin-top:8px"><span class="grow">🔨 ${q2(it.damaged)} ${h(it.unit)} dañado(s) guardado(s)</span><button class="btn small" data-fix>🩹 Se reparó 1</button><button class="btn small" data-trash>🗑️ Botar 1</button></div>` : ''}
    <div class="row wrap inv-more"><button class="btn small" data-edit>✎ Datos</button><button class="btn small" data-hist>🕓 Movimientos</button>${it.location ? `<span class="small muted">📍 ${h(it.location)}</span>` : ''}${it.conc ? `<span class="small muted">${h(it.conc)}</span>` : ''}${it.lot ? `<span class="small muted">lote ${h(it.lot)}</span>` : ''}</div>
    ${it.notes ? `<div class="small muted">${h(it.notes)}</div>` : ''}
  </div>`;
}

/** Conecta las tarjetas de una lista. onOpen(it) avisa cuál se abrió (para enfocarla en 3D). */
export function bindItemCards(ctl, el, { onOpen = null } = {}) {
  const swap = (id) => {
    const node = el.querySelector(`[data-item="${CSS.escape(id)}"]`);
    const hit = itemById(ctl.inventory, id);
    if (!node || !hit) return;
    const t = document.createElement('template');
    t.innerHTML = itemCardHtml(ctl, hit.item);
    const next = t.content.firstElementChild;
    node.replaceWith(next);
    bindOne(next);
    return next;
  };
  const bindOne = (node) => {
    const id = node.dataset.item;
    const it = itemById(ctl.inventory, id)?.item;
    if (!it) return;
    $('[data-toggle]', node).onclick = () => {
      const prev = ui.open;
      ui.open = prev === id ? null : id;
      ui.reason = null;
      if (prev && prev !== id) swap(prev);
      const n = swap(id);
      if (ui.open) {
        n?.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
        onOpen?.(it);
      }
    };
    if (ui.open !== id) return;
    $$('[data-reason]', node).forEach((b) => (b.onclick = () => {
      ui.reason = ui.reason === b.dataset.reason ? null : b.dataset.reason;
      swap(id)?.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
    }));
    $('[data-edit]', node).onclick = () => openItemForm(ctl, { itemId: id });
    $('[data-hist]', node).onclick = () => openMovements(ctl, id);
    $('[data-fix]', node)?.addEventListener('click', () => applyMove(ctl, id, 'reparado', 1));
    $('[data-trash]', node)?.addEventListener('click', () => applyMove(ctl, id, 'descarte', 1, { from: 'danados', note: 'estaba dañado' }));
    const inp = $('[data-amount]', node);
    if (!inp) return;
    const slider = $('[data-slider]', node);
    const R = REASONS[ui.reason];
    const val = () => parseFloat(String(inp.value).replace(',', '.'));
    const paint = () => {
      const n = val();
      const ok = Number.isFinite(n) && (ui.reason === 'conteo' ? n >= 0 : n > 0);
      const after = !ok ? null : ui.reason === 'conteo' ? n : R.sign > 0 ? it.qty + n : Math.max(0, it.qty - n);
      $('[data-preview]', node).innerHTML = after == null ? '' : `${q2(it.qty)} → <b>${q2(after)}</b> ${h(it.unit)}${ui.reason !== 'conteo' && R.sign < 0 && n > it.qty ? ' <span style="color:#ffb300">(solo hay eso)</span>' : ''}`;
      $('[data-apply]', node).disabled = !ok;
      if (slider && ok) slider.value = Math.min(1, n / levelOf(it).full);
    };
    inp.oninput = paint;
    inp.onkeydown = (e) => e.key === 'Enter' && !$('[data-apply]', node).disabled && $('[data-apply]', node).click();
    if (slider) slider.oninput = () => {
      inp.value = Math.round(levelOf(it).full * slider.value * 100) / 100;
      paint();
    };
    const step = it.unit === 'mL' || it.unit === 'g' ? 10 : it.unit === 'L' || it.unit === 'kg' || it.unit === 'gal' ? 0.5 : 1;
    $$('[data-step]', node).forEach((b) => (b.onclick = () => {
      inp.value = Math.max(0, Math.round(((val() || 0) + step * +b.dataset.step) * 100) / 100);
      paint();
    }));
    $$('.chips [data-n]', node).forEach((b) => (b.onclick = () => {
      inp.value = b.dataset.n;
      paint();
    }));
    $('[data-apply]', node).onclick = () => {
      const n = val();
      const reason = ui.reason;
      const note = $('[data-note]', node).value.trim();
      ui.reason = null;
      ui.open = null;
      applyMove(ctl, id, reason, n, { note });
    };
    paint();
  };
  $$('[data-item]', el).forEach(bindOne);
}

// ---------------------------------------------------------------- Gavetas
const badge = (s) => (s.alerts ? `<em class="${s.no || s.vence ? 'bad' : ''}">${s.alerts}</em>` : '');

function drawerButton(ctl, d, on) {
  const items = itemsIn(ctl.inventory, d.id);
  const s = summarize(items);
  const n = d.crates ? `${q2(coldStock(ctl.inventory).crates)} canastas` : `${s.n} ${s.n === 1 ? 'cosa' : 'cosas'}`;
  return `<button class="drawer ${on ? 'on' : ''}" data-drawer="${d.id}" title="${h(d.name)}"><span class="ic">${d.icon}</span><span class="nm">${h(d.short)}</span><small>${n}</small>${badge(s)}</button>`;
}

/** Contenido de una gaveta: las cosas y los botones para agregar o contar. */
function drawerBody(ctl, drawerId) {
  const d = drawerById[drawerId];
  if (d.crates) return coldHtml(ctl);
  const items = itemsIn(ctl.inventory, drawerId).sort((a, b) => ({ no: 0, bajo: 1, ok: 2 })[stockState(a)] - { no: 0, bajo: 1, ok: 2 }[stockState(b)] || a.name.localeCompare(b.name, 'es'));
  return `<div class="row wrap" style="margin-bottom:8px"><button class="btn primary" data-add="${drawerId}">＋ Agregar aquí</button>${items.length ? `<button class="btn" data-count="${drawerId}">🔢 Contar todo</button>` : ''}</div>
    ${items.length ? items.map((it) => itemCardHtml(ctl, it)).join('') : '<p class="small muted">Vacío. Toque «Agregar aquí» para anotar lo que guarda en este lugar.</p>'}`;
}

function bindDrawerBody(ctl, el, opts) {
  $$('[data-add]', el).forEach((b) => (b.onclick = () => openItemForm(ctl, { drawerId: b.dataset.add })));
  $$('[data-count]', el).forEach((b) => (b.onclick = () => openCount(ctl, b.dataset.count)));
  bindCold(ctl, el);
  bindItemCards(ctl, el, opts);
}

// ---------------------------------------------------------------- Cuarto frío
function coldHtml(ctl) {
  const inv = ctl.inventory;
  const c = coldStock(inv, ctl.production?.units?.kgPerCaja || 20);
  const cr = inv.coldRoom;
  const last = cr.readings?.[0];
  const hot = last && last.c > cr.maxC;
  const fincas = [...new Set([...(ctl.production?.orders || []).map((o) => o.finca), ...(ctl.production?.batches || []).map((b) => b.finca), ...c.lots.map((l) => l.finca)])].sort((a, b) => a.localeCompare(b, 'es'));
  const old = c.lots.filter((l) => l.hours > COLD_HOURS);
  return `<div class="cold-sum"><div><b>${q2(c.crates)}</b><small>canastas</small></div><div><b>${fmt(c.kg, 0)}</b><small>kg</small></div><div><b>${c.lots.length}</b><small>${c.lots.length === 1 ? 'finca' : 'fincas o lotes'}</small></div><div class="${hot ? 'bad' : ''}"><b>${last ? `${fmt(last.c, 1)} °C` : '—'}</b><small>${last ? fmtDate(last.ts) : 'sin lectura'}</small></div></div>
    ${old.length ? `<div class="card small" style="border-color:#e5393588">⚠️ ${old.map((l) => h(l.finca)).join(', ')}: más de ${COLD_HOURS} h en frío. Despáchelas primero (límite propuesto en el PCC-2).</div>` : ''}
    <div class="card cold-form">
      <b>📥 Entraron canastas</b>
      <datalist id="cfFincas">${fincas.map((f) => `<option value="${h(f)}">`).join('')}</datalist>
      <div class="grid2"><label class="field">Finca<input type="text" id="cfFinca" list="cfFincas" placeholder="Nombre de la finca"/></label><label class="field">Canastas de 20 kg<input type="number" id="cfIn" min="0" step="any" inputmode="decimal" placeholder="0"/></label></div>
      <div class="ties" role="radiogroup" aria-label="Color de cintillo">${COLORS.map(([v, n], i) => `<button data-tie="${v}" class="${i ? '' : 'on'}" title="${n}" aria-label="Cintillo ${n}" style="background:${v}"></button>`).join('')}</div>
      <button class="btn primary" id="cfAdd">Guardar entrada</button>
    </div>
    ${c.lots.length ? `<div class="card cold-form"><b>🚚 Salieron canastas</b><div class="row"><input type="number" id="cfOut" min="0" step="any" inputmode="decimal" placeholder="¿Cuántas?"/><button class="btn" id="cfSend">Guardar salida</button></div><p class="small muted">Salen primero las más viejas${c.oldest ? ` (ahora: ${h(c.oldest.finca)})` : ''}. Para sacar de una sola finca, toque su tarjeta.</p></div>` : ''}
    ${c.lots.map((l) => itemCardHtml(ctl, l.item)).join('') || '<p class="small muted">No hay canastas anotadas. Al guardar las canastas de un lote en Producción entran solas con el color de su cintillo.</p>'}
    ${itemsIn(inv, 'cf_canastas').filter((i) => i.unit !== 'canastas').map((i) => itemCardHtml(ctl, i)).join('')}
    <div class="card cold-form"><b>🌡️ Temperatura del cuarto frío</b><div class="row"><input type="number" id="cfTemp" step="0.1" inputmode="decimal" placeholder="Lectura en °C"/><button class="btn" id="cfTempSave">Anotar</button></div>
      <p class="small muted">Máximo ${fmt(cr.maxC, 1)} °C · objetivo ${fmt(cr.setpointC, 1)} °C.${cr.readings?.length > 1 ? ` Últimas: ${cr.readings.slice(0, 5).map((r) => `${fmt(r.c, 1)}°`).join(', ')}.` : ''}</p>
      <details class="small"><summary>Cambiar los límites</summary><div class="grid2"><label class="field">Objetivo (°C)<input type="number" id="cfSet" step="0.5" value="${cr.setpointC}"/></label><label class="field">Máximo (°C)<input type="number" id="cfMax" step="0.5" value="${cr.maxC}"/></label></div></details></div>`;
}

function bindCold(ctl, el) {
  if (!$('#cfAdd', el)) return;
  const num = (id) => parseFloat(String($(id, el)?.value || '').replace(',', '.'));
  let tie = COLORS[0][0];
  const pickTie = (v) => {
    tie = v;
    $$('[data-tie]', el).forEach((b) => b.classList.toggle('on', b.dataset.tie === v));
  };
  $$('[data-tie]', el).forEach((b) => (b.onclick = () => pickTie(b.dataset.tie)));
  $('#cfFinca', el).oninput = (e) => {
    const f = norm(e.target.value);
    const known = [...(ctl.production?.orders || []), ...(ctl.production?.batches || [])].reverse().find((o) => norm(o.finca) === f);
    if (known?.color) pickTie(known.color);
  };
  $('#cfAdd', el).onclick = () => {
    const n = num('#cfIn');
    const finca = $('#cfFinca', el).value.trim();
    if (!finca) return toast('Escriba el nombre de la finca.', 'warn');
    if (!(n > 0)) return toast('Escriba cuántas canastas entraron.', 'warn');
    addCrates(ctl, finca, n, tie);
  };
  $('#cfSend', el)?.addEventListener('click', () => {
    const n = num('#cfOut');
    if (!(n > 0)) return toast('Escriba cuántas canastas salieron.', 'warn');
    sendCrates(ctl, n);
  });
  $('#cfTempSave', el).onclick = () => {
    const c = num('#cfTemp');
    if (!Number.isFinite(c)) return toast('Escriba la temperatura que marca el termómetro.', 'warn');
    const cr = ctl.inventory.coldRoom;
    cr.readings.unshift({ ts: Date.now(), c });
    if (cr.readings.length > 400) cr.readings.length = 400;
    ctl.inventoryChanged({ item: null, reason: 'temperatura', delta: 0 });
    if (c > cr.maxC) toast(`⚠️ ${fmt(c, 1)} °C supera el máximo de ${fmt(cr.maxC, 1)} °C. Cierre la puerta, revise el equipo y siga la acción correctiva del PCC-2.`, 'err', { timeout: 9000 });
    else toast(`Temperatura anotada: ${fmt(c, 1)} °C. Está bien.`, 'ok');
  };
  const lim = (id, key) => ($(id, el).onchange = () => {
    const v = num(id);
    if (Number.isFinite(v)) {
      ctl.inventory.coldRoom[key] = v;
      ctl.inventoryChanged({ item: null, reason: 'temperatura', delta: 0 });
    }
  });
  lim('#cfSet', 'setpointC');
  lim('#cfMax', 'maxC');
}

/** Entran canastas de una finca (panel, texto o voz). */
export function addCrates(ctl, finca, crates, tie = null) {
  const known = [...(ctl.production?.orders || []), ...(ctl.production?.batches || [])].reverse().find((o) => norm(o.finca) === norm(finca));
  const item = cratesIn(ctl.inventory, { finca: known?.finca || finca, crates, tie: tie || known?.color || COLORS[0][0] });
  const mov = ctl.inventory.log[0].id;
  ctl.inventoryChanged({ item, reason: 'entrada', delta: crates });
  const c = coldStock(ctl.inventory);
  toast(`📥 ${item.name}: entraron ${q2(crates)} canastas (${fmt(crates * 20, 0)} kg). En el cuarto frío hay ${q2(c.crates)}.`, 'ok', { timeout: 6000, action: { label: 'Deshacer', run: () => undoAndRefresh(ctl, mov) } });
}

/** Salen canastas: las más viejas primero o solo las de una finca. */
export function sendCrates(ctl, crates, finca = null) {
  const r = cratesOut(ctl.inventory, crates, { finca });
  if (!r.out) return toast(finca ? `No hay canastas de ${finca} en el cuarto frío.` : 'No hay canastas anotadas en el cuarto frío.', 'warn');
  ctl.inventoryChanged({ item: null, reason: 'despacho', delta: -r.out });
  const c = coldStock(ctl.inventory);
  toast(`🚚 Salieron ${q2(r.out)} canastas: ${r.taken.map((t) => `${t.finca} ${q2(t.crates)}`).join(', ')}. Quedan ${q2(c.crates)}.${r.missing ? ` (faltaron ${q2(r.missing)}: no había más)` : ''}`, r.missing ? 'warn' : 'ok', {
    timeout: 7000,
    action: {
      label: 'Deshacer',
      run: () => {
        for (const t of r.taken) undoMove(ctl.inventory, t.movId);
        ctl.inventoryChanged({ item: null, reason: 'deshacer', delta: r.out });
      }
    }
  });
}

// ---------------------------------------------------------------- Pestaña «Inventario»
const FILTERS = [
  ['no', 'No hay', '⛔', (it) => !isLot(it) && stockState(it) === 'no'],
  ['bajo', 'Por acabarse', '⚠️', (it) => !isLot(it) && stockState(it) === 'bajo'],
  ['vence', 'Por vencer', '📅', (it) => (daysToExpire(it) ?? 999) <= 30],
  ['danados', 'Dañados', '🔨', (it) => it.damaged > 0],
  ['sinContar', 'Sin contar', '🔢', (it) => !it.countedAt && !isLot(it)]
];

const allItems = (inv) => PLACES.flatMap((p) => p.drawers.flatMap((d) => itemsIn(inv, d.id).map((it) => ({ it, d, p }))));

function resultsHtml(ctl) {
  const f = FILTERS.find((x) => x[0] === ui.filter);
  const words = norm(ui.q).split(' ').filter(Boolean);
  const hits = allItems(ctl.inventory).filter(({ it, d, p }) => (!f || f[3](it)) && (!words.length || words.every((w) => norm(`${it.name} ${it.lot || ''} ${it.notes || ''} ${d.name} ${p.name}`).includes(w))));
  if (!hits.length) return `<p class="small muted">${words.length ? `No encontré «${h(ui.q)}».` : 'Nada en esta lista. ✅'}</p>${words.length ? `<button class="btn" data-addq>＋ Agregar «${h(ui.q)}»</button>` : ''}`;
  let last = null;
  return hits
    .map(({ it, d, p }) => {
      const head = last === d.id ? '' : `<div class="small muted inv-where">${p.icon} ${h(p.name)} › ${h(d.name)} <button class="chip-btn" data-go="${d.id}">Ver en 3D</button></div>`;
      last = d.id;
      return head + itemCardHtml(ctl, it);
    })
    .join('');
}

export function panelInventory(ctl, el) {
  const inv = ctl.inventory;
  const sum = summarize(allItems(inv).map((x) => x.it));
  el.innerHTML = `
    <h3>📦 Inventario</h3>
    <div class="inv-search"><input type="search" id="invQ" placeholder="🔎 Buscar: buffer, escoba, taladro…" value="${h(ui.q)}" autocomplete="off"/></div>
    <div class="inv-tiles">${FILTERS.map(([id, label, icon]) => `<button data-filter="${id}" class="${ui.filter === id ? 'on' : ''} ${sum[id] && id !== 'sinContar' ? 'has' : ''}"><b>${sum[id]}</b><span>${icon} ${label}</span></button>`).join('')}</div>
    <div id="invBody"></div>
    <div class="row wrap" style="margin:12px 0"><button class="btn primary" id="invAdd">＋ Agregar algo</button><button class="btn" id="invShop">🛒 Lista de compras${lowStock(inv).length ? ` (${lowStock(inv).length})` : ''}</button><button class="btn" id="invMov">🕓 Movimientos</button><button class="btn" id="invCsv">⬇ Excel (CSV)</button></div>
    <p class="small muted">También puede escribir o dictar: «compramos 2 frascos de buffer 7», «se dañó el refractómetro», «botamos 100 mL de KCl», «quedan 3 escobas», «metimos 14 canastas de … al cuarto frío».</p>`;
  const body = $('#invBody', el);
  const paint = () => {
    if (ui.q || ui.filter) {
      body.innerHTML = resultsHtml(ctl);
      bindItemCards(ctl, body);
      $$('[data-go]', body).forEach((b) => (b.onclick = () => ctl.openPlace(drawerById[b.dataset.go].place, b.dataset.go)));
      $('[data-addq]', body)?.addEventListener('click', () => openItemForm(ctl, { name: ui.q }));
      return;
    }
    body.innerHTML = PLACES.map((p) => {
      const on = p.drawers.find((d) => d.id === ui.drawer);
      return `<section class="place" style="--pc:${p.color}"><header><span class="ic">${p.icon}</span><span class="grow"><b>${h(p.name)}</b><small>${h(p.text)}</small></span><button class="btn small" data-enter="${p.id}">🧊 Entrar</button></header>
        <div class="drawers ${p.style}">${p.drawers.map((d) => drawerButton(ctl, d, d.id === ui.drawer)).join('')}</div>
        ${on ? `<div class="drawer-body" data-body="${on.id}">${drawerBody(ctl, on.id)}</div>` : ''}</section>`;
    }).join('');
    $$('[data-enter]', body).forEach((b) => (b.onclick = () => ctl.openPlace(b.dataset.enter, ui.drawer && drawerById[ui.drawer].place === b.dataset.enter ? ui.drawer : null)));
    $$('[data-drawer]', body).forEach((b) => (b.onclick = () => {
      ui.drawer = ui.drawer === b.dataset.drawer ? null : b.dataset.drawer;
      ui.open = null;
      paint();
      if (ui.drawer) $(`[data-drawer="${ui.drawer}"]`, body)?.closest('.place').scrollIntoView({ block: 'nearest', behavior: 'smooth' });
    }));
    const open = $('.drawer-body', body);
    if (open) bindDrawerBody(ctl, open);
  };
  paint();
  const inp = $('#invQ', el);
  inp.oninput = () => {
    ui.q = inp.value.trim();
    ui.open = null;
    paint();
  };
  $$('[data-filter]', el).forEach((b) => (b.onclick = () => {
    ui.filter = ui.filter === b.dataset.filter ? null : b.dataset.filter;
    ui.open = null;
    $$('[data-filter]', el).forEach((x) => x.classList.toggle('on', x.dataset.filter === ui.filter));
    paint();
  }));
  $('#invAdd', el).onclick = () => openItemForm(ctl, { drawerId: ui.drawer });
  $('#invShop', el).onclick = () => openShopping(ctl);
  $('#invMov', el).onclick = () => openMovements(ctl);
  $('#invCsv', el).onclick = () => saveBlob(ctl, 'inventario.csv', new Blob(['\ufeff' + inventoryCSV(inv)], { type: 'text/csv;charset=utf-8' }), 'text/csv').catch(() => {});
}

// ---------------------------------------------------------------- Dentro de un lugar en 3D
/** Panel junto a la vista 3D: gavetas del lugar y lo que hay en la que está abierta. */
export function renderPlaceSide(ctl) {
  const side = $('#whSide');
  const st = ctl.placeState;
  if (!st) return;
  const p = placeById[st.place];
  const d = drawerById[st.drawer];
  const top = side.scrollTop;
  side.innerHTML = `<div class="drawers inline">${p.drawers.map((x) => drawerButton(ctl, x, x.id === st.drawer)).join('')}</div>
    <h3 style="margin:10px 0 8px">${d.icon} ${h(d.name)}</h3>
    <div class="drawer-body">${drawerBody(ctl, d.id)}</div>
    ${st.place === 'oficina' ? officeHtml(ctl) : ''}`;
  $$('.drawers [data-drawer]', side).forEach((b) => (b.onclick = () => ctl.openPlace(st.place, b.dataset.drawer)));
  bindDrawerBody(ctl, $('.drawer-body', side), { onOpen: (it) => ctl.placeView?.focusItem(it.id) });
  if (st.place === 'oficina') bindOffice(ctl, side);
  side.scrollTop = st.keepScroll ? top : 0;
  st.keepScroll = true;
}

/** Últimos análisis de °Brix y pH junto a las gavetas de la oficina. */
function officeHtml(ctl) {
  const done = [...(ctl.production?.batches || [])].reverse().filter((b) => b.results?.brix?.length || b.results?.ph?.length);
  const wait = [...(ctl.production?.batches || [])].reverse().filter((b) => !b.results?.brix?.length && !b.results?.ph?.length);
  return `<h4>🧫 Análisis de °Brix y pH</h4>
    ${done.length ? `<table class="tbl"><thead><tr><th>Lote</th><th class="num">°Brix</th><th class="num">pH</th></tr></thead><tbody>${done.slice(0, 6).map((b) => {
      const s = batchSummary(b);
      return `<tr><td>${dot(b.color)} ${h(b.finca)}<div class="small muted">${fmtDate(b.ts)}</div></td><td class="num">${s.brix != null ? fmt(s.brix, 1) : '—'}</td><td class="num">${s.ph != null ? fmt(s.ph, 2) : '—'}</td></tr>`;
    }).join('')}</tbody></table>` : '<p class="small muted">Todavía no hay resultados anotados.</p>'}
    <div class="row wrap" style="margin-top:8px"><button class="btn" id="ofUse">🧪 Descontar una medición</button><button class="btn" id="ofBatches">${wait.length ? `Anotar resultados (${wait.length} por medir)` : 'Ver los lotes'}</button></div>`;
}
function bindOffice(ctl, side) {
  $('#ofUse', side).onclick = () => openReagentUse(ctl);
  $('#ofBatches', side).onclick = () => {
    ctl.closePlace();
    ctl.openTab('production');
    setTimeout(() => $('#panel .batch')?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 80);
  };
}

/** Descuenta los reactivos de una jornada de medición; recuerda las cantidades que usa la planta. */
export function openReagentUse(ctl, note = '') {
  const prod = ctl.production;
  const list = reagentsFor(ctl.inventory, prod.reagentUse || {});
  if (!list.length) return toast('No encontré buffers ni reactivos en la gaveta de la oficina.', 'warn');
  modal({
    title: '🧪 Descontar una medición de °Brix y pH',
    body: `<p class="small muted">Lo que se gastó en esta medición. Las cantidades son editables y la app las recuerda para la próxima.</p>
      <table class="tbl"><tbody>${list.map((r, i) => `<tr><td>${h(r.label)}<div class="small muted">hay ${q2(r.item.qty)} ${h(r.item.unit)}</div></td><td style="width:140px"><span class="row"><input type="number" min="0" step="any" data-u="${i}" value="${r.qty}"/><span>${h(r.unit)}</span></span></td></tr>`).join('')}</tbody></table>`,
    footer: [
      { label: 'Cancelar', run: (c) => c() },
      {
        label: 'Descontar',
        kind: 'primary',
        run: (c, root) => {
          prod.reagentUse = {};
          const use = list.map((r, i) => {
            const qty = Math.max(0, parseFloat($(`[data-u="${i}"]`, root).value) || 0);
            prod.reagentUse[r.key] = qty;
            return { itemId: r.item.id, qty, unit: r.unit };
          });
          const moves = useReagents(ctl.inventory, use, note || 'medición de °Brix y pH');
          ctl.markDirty('production');
          c();
          if (!moves.length) return;
          ctl.inventoryChanged({ item: moves[0].item, reason: 'uso', delta: moves[0].delta });
          const low = moves.filter((m) => stockState(m.item) !== 'ok');
          toast(`Descontado de la gaveta: ${moves.length} cosas.${low.length ? ` ⚠️ Por reponer: ${low.map((m) => m.item.name).join(', ')}.` : ''}`, low.length ? 'warn' : 'ok', {
            timeout: 6000,
            action: {
              label: 'Deshacer',
              run: () => {
                for (const m of moves) undoMove(ctl.inventory, m.mov.id);
                ctl.inventoryChanged({ item: moves[0].item, reason: 'deshacer', delta: 0 });
              }
            }
          });
        }
      }
    ]
  });
}

// ---------------------------------------------------------------- Agregar o editar
/** Formulario corto: dónde, qué y cuánto. Lo demás (lote, vencimiento…) queda plegado. */
export function openItemForm(ctl, { drawerId = null, itemId = null, name = '' } = {}) {
  const inv = ctl.inventory;
  const hit = itemId ? itemById(inv, itemId) : null;
  const it = hit?.item || null;
  let drawer = it?.drawer || drawerId || 'of_reactivos';
  if (drawerById[drawer]?.crates && !it) drawer = 'cf_otros';
  let pack = it?.pack || null;
  const units = ['und', 'mL', 'L', 'gal', 'g', 'kg', 'pares', 'rollos', 'paquetes', 'cajas', 'juegos', 'sacos', 'canastas', 'sobres'];
  const unitOpts = (sel) => [...new Set([sel, ...units].filter(Boolean))].map((u) => `<option ${u === sel ? 'selected' : ''}>${h(u)}</option>`).join('');
  const m = modal({
    title: it ? `Datos de ${it.name}` : 'Agregar al inventario',
    body: `
      <div class="small muted">1 · ¿Dónde se guarda?</div>
      <div class="where">${PLACES.map((p) => `<div><small>${p.icon} ${h(p.name)}</small>${p.drawers.filter((d) => !d.crates || it?.drawer === d.id).map((d) => `<button data-w="${d.id}">${d.icon} ${h(d.short)}</button>`).join('')}</div>`).join('')}</div>
      <div class="small muted" style="margin-top:10px">2 · ¿Qué es?</div>
      <div class="chips" id="ifSug"></div>
      <input type="text" id="ifName" placeholder="Nombre" value="${h(it?.name || name)}" style="margin-top:6px"/>
      <div class="small muted" style="margin-top:10px">3 · ¿Cuánto hay?</div>
      <div class="row"><input type="number" id="ifQty" min="0" step="any" inputmode="decimal" placeholder="Cantidad" value="${it ? it.qty : ''}"/><select id="ifUnit">${unitOpts(it?.unit || 'und')}</select></div>
      <div class="chips" id="ifPack"></div>
      <label class="field" style="margin-top:10px">Avisarme cuando quede menos de (opcional)<input type="number" id="ifMin" min="0" step="any" inputmode="decimal" value="${it?.min || ''}" placeholder="0"/></label>
      <details style="margin-top:10px" ${it && (it.lot || it.expires || it.conc) ? 'open' : ''}><summary>Más datos: lote, vencimiento, concentración…</summary>
        <div class="grid2" style="margin-top:8px">
          <label class="field">Vence<input type="date" id="ifExp" value="${h(it?.expires || '')}"/></label>
          <label class="field">Lote<input type="text" id="ifLot" value="${h(it?.lot || '')}"/></label>
          <label class="field">Concentración o especificación<input type="text" id="ifConc" value="${h(it?.conc || '')}"/></label>
          <label class="field">Lugar exacto<input type="text" id="ifLoc" value="${h(it?.location || '')}"/></label>
          <label class="field">Envase (nombre)<input type="text" id="ifPn" value="${h(pack?.name || '')}" placeholder="frasco, garrafa…"/></label>
          <label class="field">Contenido por envase<input type="number" id="ifPs" min="0" step="any" value="${pack?.size || ''}"/></label>
        </div>
        <label class="field" style="margin-top:8px">Notas<input type="text" id="ifNotes" value="${h(it?.notes || '')}"/></label>
      </details>`,
    footer: [
      ...(it
        ? [{
            label: 'Quitar de la lista',
            kind: 'danger',
            run: async (c) => {
              if (!(await confirmDialog('Quitar del inventario', `«${it.name}» dejará de aparecer. Si solo se acabó, use «Conté» y ponga 0: así la app avisa que falta.`, 'Quitar', 'danger'))) return;
              const mov = removeItem(inv, it.id);
              c();
              ctl.inventoryChanged({ item: null, reason: 'descarte', delta: 0 });
              toast(`${it.name} salió de la lista.`, 'info', { timeout: 6000, action: { label: 'Deshacer', run: () => undoAndRefresh(ctl, mov.id) } });
            }
          }]
        : []),
      { label: 'Cancelar', run: (c) => c() },
      {
        label: 'Guardar',
        kind: 'primary',
        run: (c, root) => {
          const v = (id) => $(id, root).value.trim();
          const num = (id) => {
            const n = parseFloat(v(id).replace(',', '.'));
            return Number.isFinite(n) ? n : null;
          };
          const nm = v('#ifName');
          const qty = num('#ifQty');
          if (!nm) return toast('Escriba o elija qué es.', 'warn');
          if (qty == null || qty < 0) return toast('Escriba cuánto hay (0 si no hay).', 'warn');
          const unit = $('#ifUnit', root).value;
          const ps = num('#ifPs');
          const data = { name: nm, unit, kind: inferKind(unit), min: num('#ifMin') || 0, expires: v('#ifExp'), lot: v('#ifLot'), conc: v('#ifConc'), location: v('#ifLoc'), notes: v('#ifNotes'), pack: ps > 0 ? { name: v('#ifPn') || 'envase', size: ps } : null };
          if (it) updateItem(inv, hit.warehouseId, it.id, { ...data, qty, drawer });
          else {
            // si ya existe en esa gaveta con el mismo nombre y unidad, se suma en vez de duplicarse
            const twin = itemsIn(inv, drawer).find((x) => norm(x.name) === norm(nm) && x.unit === unit);
            if (twin) {
              c();
              applyMove(ctl, twin.id, 'compra', qty);
              return;
            }
          }
          const saved = it || addNewItem(inv, drawerById[drawer].wid, nm, qty, unit, data.min, { ...data, drawer });
          c();
          if (ctl.placeState && drawerById[drawer].place === ctl.placeState.place) ctl.placeState.drawer = drawer;
          else ui.drawer = drawer;
          ctl.inventoryChanged({ item: saved, reason: it ? 'conteo' : 'nuevo', delta: it ? 0 : qty });
          toast(`${it ? 'Guardado' : '✨ Agregado'}: ${saved.name}, ${q2(saved.qty)} ${saved.unit} en ${placeById[drawerById[drawer].place].name} › ${drawerById[drawer].name}.`, 'ok');
        }
      }
    ]
  });
  const root = m.root;
  const packChips = () => {
    const ps = parseFloat($('#ifPs', root).value);
    const unit = $('#ifUnit', root).value;
    $('#ifPack', root).innerHTML = ps > 0 ? [1, 2, 3, 5].map((n) => `<button data-q="${n * ps}">${n} ${h($('#ifPn', root).value || 'envase')}${n > 1 ? 's' : ''} (${q2(n * ps)} ${h(unit)})</button>`).join('') : '';
    $$('#ifPack [data-q]', root).forEach((b) => (b.onclick = () => ($('#ifQty', root).value = b.dataset.q)));
  };
  const paint = () => {
    $$('[data-w]', root).forEach((b) => b.classList.toggle('on', b.dataset.w === drawer));
    const d = drawerById[drawer];
    const have = new Set(itemsIn(inv, drawer).map((x) => norm(x.name)));
    $('#ifSug', root).innerHTML = it ? '' : d.suggest.filter((s) => !have.has(norm(s.name))).map((s) => `<button data-s="${d.suggest.indexOf(s)}">${h(s.name)}</button>`).join('');
    $$('#ifSug [data-s]', root).forEach((b) => (b.onclick = () => {
      const s = d.suggest[+b.dataset.s];
      $('#ifName', root).value = s.name;
      $('#ifUnit', root).innerHTML = unitOpts(s.unit);
      $('#ifConc', root).value = s.conc || '';
      $('#ifPn', root).value = s.pack?.name || '';
      $('#ifPs', root).value = s.pack?.size || '';
      packChips();
      $('#ifQty', root).focus();
    }));
    if (!it && !$('#ifName', root).value) $('#ifUnit', root).innerHTML = unitOpts(d.unit);
  };
  $$('[data-w]', root).forEach((b) => (b.onclick = () => {
    drawer = b.dataset.w;
    paint();
  }));
  for (const id of ['#ifPs', '#ifPn', '#ifUnit']) $(id, root).addEventListener('input', packChips);
  paint();
  packChips();
  $(`[data-w="${drawer}"]`, root)?.scrollIntoView({ block: 'nearest' });
}

// ---------------------------------------------------------------- Contar una gaveta
/** Conteo guiado: una cosa a la vez, con botones grandes. */
export function openCount(ctl, drawerId) {
  const items = itemsIn(ctl.inventory, drawerId);
  const d = drawerById[drawerId];
  if (!items.length) return;
  let i = 0;
  let changed = 0;
  const m = modal({ title: `🔢 Contar: ${d.name}`, body: '<div id="ctBox"></div>', footer: null, onClose: () => changed && ctl.inventoryChanged({ item: null, reason: 'conteo', delta: 0 }) });
  const box = $('#ctBox', m.root);
  const next = () => {
    i += 1;
    paint();
  };
  const save = (n) => {
    if (!Number.isFinite(n) || n < 0) return toast('Escriba cuánto hay.', 'warn');
    moveItem(ctl.inventory, items[i].id, 'conteo', n, { note: 'conteo de la gaveta' });
    ctl.markDirty('inventory');
    changed += 1;
    next();
  };
  const paint = () => {
    if (i >= items.length) {
      box.innerHTML = `<div class="count-done"><div style="font-size:40px">✅</div><b>Listo: ${changed} de ${items.length} contados.</b></div><div class="row" style="justify-content:center;margin-top:12px"><button class="btn primary" id="ctEnd">Cerrar</button></div>`;
      $('#ctEnd', box).onclick = m.close;
      return;
    }
    const it = items[i];
    const lv = levelOf(it);
    const frac = isLiquid(it) || isSolid(it);
    box.innerHTML = `<div class="progress"><i style="width:${(i / items.length) * 100}%"></i></div>
      <p class="small muted">${i + 1} de ${items.length}</p>
      <h3 style="margin:4px 0">${h(it.name)}</h3>
      <p class="small muted">La app tiene ${q2(it.qty)} ${h(it.unit)}${it.countedAt ? `, contado ${fmtDate(it.countedAt)}` : ' (sin contar todavía)'}.</p>
      <div class="row"><button class="step-btn" data-s="-1">−</button><input type="number" id="ctN" min="0" step="any" inputmode="decimal" value="${it.qty}" style="font-size:22px;text-align:center"/><span>${h(it.unit)}</span><button class="step-btn" data-s="1">+</button></div>
      ${frac ? `<div class="chips">${[['Vacío', 0], ['¼', 0.25], ['Medio', 0.5], ['¾', 0.75], ['Lleno', 1]].map(([l, k]) => `<button data-n="${Math.round(lv.full * k * 100) / 100}">${l}</button>`).join('')}</div>` : ''}
      <div class="row wrap" style="margin-top:14px"><button class="btn" id="ctSkip">Saltar</button><span class="grow"></span><button class="btn" id="ctSame">✓ Está igual</button><button class="btn primary" id="ctSave">Guardar y seguir</button></div>`;
    const inp = $('#ctN', box);
    const st = it.unit === 'mL' || it.unit === 'g' ? 10 : frac ? 0.5 : 1;
    $$('[data-s]', box).forEach((b) => (b.onclick = () => (inp.value = Math.max(0, Math.round(((parseFloat(inp.value) || 0) + st * +b.dataset.s) * 100) / 100))));
    $$('[data-n]', box).forEach((b) => (b.onclick = () => (inp.value = b.dataset.n)));
    inp.onkeydown = (e) => e.key === 'Enter' && save(parseFloat(inp.value));
    $('#ctSkip', box).onclick = next;
    $('#ctSame', box).onclick = () => save(it.qty);
    $('#ctSave', box).onclick = () => save(parseFloat(String(inp.value).replace(',', '.')));
  };
  paint();
}

// ---------------------------------------------------------------- Lista de compras
export function openShopping(ctl) {
  const body = document.createElement('div');
  modal({ title: '🛒 Lista de compras', body, footer: null });
  const paint = () => {
    const list = shoppingList(ctl.inventory);
    if (!list.length) return (body.innerHTML = '<p>No falta nada: todo está por encima de su mínimo. ✅</p>');
    const line = (x) => (x.packs ? `${x.packs} ${x.item.pack.name}${x.packs > 1 ? 's' : ''} (${q2(x.buy)} ${x.item.unit})` : `${q2(x.buy)} ${x.item.unit}`);
    body.innerHTML = `<p class="small muted">Lo que no hay o está por acabarse. Cuando llegue, toque «Llegó» y se suma solo.</p>
      ${list.map((x, i) => `<div class="shop"><span class="grow"><b>${h(x.item.name)}</b><small>quedan ${q2(x.item.qty)} ${h(x.item.unit)} · mínimo ${q2(x.item.min)}</small></span><span class="row"><input type="number" min="0" step="any" data-b="${i}" value="${x.buy}" aria-label="Cantidad"/><span>${h(x.item.unit)}</span><button class="btn small primary" data-got="${i}">✓ Llegó</button></span></div>`).join('')}
      <div class="row wrap" style="margin-top:12px"><button class="btn" id="shCopy">📋 Copiar</button><button class="btn" id="shSend">📤 Enviar</button></div>`;
    $$('[data-got]', body).forEach((b) => (b.onclick = () => {
      const x = list[+b.dataset.got];
      const n = parseFloat($(`[data-b="${b.dataset.got}"]`, body).value);
      if (!(n > 0)) return toast('Escriba cuánto llegó.', 'warn');
      applyMove(ctl, x.item.id, 'compra', n, { note: 'lista de compras' });
      paint();
    }));
    const text = `Lista de compras\n${list.map((x) => `- ${x.item.name}: ${line(x)}`).join('\n')}`;
    $('#shCopy', body).onclick = async () => {
      try {
        await navigator.clipboard.writeText(text);
        toast('Lista copiada.', 'ok');
      } catch {
        toast('No se pudo copiar; use «Enviar».', 'warn');
      }
    };
    $('#shSend', body).onclick = () => shareText(ctl, 'Lista de compras', text);
  };
  paint();
}

async function shareText(ctl, title, text) {
  try {
    if (ctl.platform?.isCapacitor) {
      const { Share } = await import('@capacitor/share');
      return await Share.share({ title, text, dialogTitle: title });
    }
    if (navigator.share) return await navigator.share({ title, text });
  } catch {
    return; // la persona cerró el menú de compartir
  }
  await saveBlob(ctl, 'lista-de-compras.txt', new Blob([text], { type: 'text/plain;charset=utf-8' }), 'text/plain');
}

// ---------------------------------------------------------------- Movimientos
export function openMovements(ctl, itemId = null) {
  const body = document.createElement('div');
  const it = itemId ? itemById(ctl.inventory, itemId)?.item : null;
  modal({ title: it ? `🕓 ${it.name}` : '🕓 Movimientos del inventario', body, footer: null });
  let reason = null;
  const paint = () => {
    const inv = ctl.inventory;
    const base = inv.log.filter((l) => !itemId || l.itemId === itemId);
    const list = base.filter((l) => !reason || l.reason === reason).slice(0, 120);
    const sm = movementSummary({ log: base }, 30);
    const kinds = Object.keys(REASONS).filter((r) => sm[r]);
    body.innerHTML = `${kinds.length ? `<div class="chips"><button data-r="" class="${reason ? '' : 'on'}">Todos</button>${kinds.map((r) => `<button data-r="${r}" class="${reason === r ? 'on' : ''}">${REASONS[r].icon} ${REASONS[r].short} (${sm[r]})</button>`).join('')}</div><p class="small muted">Entre paréntesis, los de los últimos 30 días.</p>` : ''}
      ${list.length ? list.map((l) => {
        const R = REASONS[l.reason] || REASONS.conteo;
        const n = l.reason === 'conteo' ? `hay ${q2(l.qty)}` : l.reason === 'traslado' ? '' : `${l.delta > 0 ? '+' : ''}${q2(l.delta)}`;
        return `<div class="mov ${l.undone ? 'undone' : ''}"><span class="ic" style="color:${R.color}">${R.icon}</span><span class="grow">${it ? h(R.label) : `<b>${h(l.name)}</b>`}<small>${it ? '' : `${h(R.label)} · `}${fmtDate(l.ts)}${l.note ? ` · ${h(l.note)}` : ''}${l.undone ? ' · deshecho' : ''}</small></span><span class="num">${n} ${n ? h(l.unit || '') : ''}</span>${!l.undone && l.id && (l.before || l.removed || ['nuevo', 'traslado'].includes(l.reason)) ? `<button class="btn small" data-undo="${l.id}" title="Deshacer">↶</button>` : ''}</div>`;
      }).join('') : '<p class="small muted">Sin movimientos todavía.</p>'}
      ${it ? '' : '<div class="row" style="margin-top:12px"><button class="btn" id="mvCsv">⬇ Excel (CSV)</button></div>'}`;
    $$('[data-r]', body).forEach((b) => (b.onclick = () => {
      reason = b.dataset.r || null;
      paint();
    }));
    $$('[data-undo]', body).forEach((b) => (b.onclick = () => {
      undoAndRefresh(ctl, b.dataset.undo);
      paint();
    }));
    $('#mvCsv', body)?.addEventListener('click', () => saveBlob(ctl, 'movimientos-inventario.csv', new Blob(['\ufeff' + movementsCSV(inv)], { type: 'text/csv;charset=utf-8' }), 'text/csv').catch(() => {}));
  };
  paint();
}

// ---------------------------------------------------------------- Desde un objeto de la planta
/** Resumen de lo que guarda un mueble de la planta, para la ficha del objeto. */
export function storageSummaryHtml(ctl, o) {
  const st = storageOf(o);
  if (!st || !ctl.inventory) return '';
  const p = placeById[st.place];
  const s = summarize(itemsInPlace(ctl.inventory, st.place));
  const c = st.place === 'cuarto_frio' ? coldStock(ctl.inventory) : null;
  return `<button class="list-btn" id="ppStore"><span style="font-size:20px">${p.icon}</span><span class="grow"><b>${st.place === 'oficina' ? 'Abrir las gavetas' : st.place === 'cuarto_frio' ? 'Entrar al cuarto frío' : `Abrir ${h(p.name.toLowerCase())}`}</b><br/><span class="small muted">${c ? `${q2(c.crates)} canastas · ${fmt(c.kg, 0)} kg` : `${s.n} cosas${s.no + s.bajo ? ` · <span style="color:#ff8a80">${s.no + s.bajo} por reponer</span>` : ''}`}</span></span>›</button>`;
}
