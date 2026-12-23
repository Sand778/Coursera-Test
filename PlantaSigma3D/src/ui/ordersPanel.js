// Tarjeta «Latas solicitadas»: lo que se espera recibir de cada finca, por día, con las canastas
// de 20 kg que se usarían y cuántas preparar; al llegar se registra como lote (batchPanel).

import { app as S, fmt } from '../core/state.js';
import { $, $$, h, toast, modal } from './dom.js';
import { unitLabel, convert } from '../prod/production.js';
import { dayKey, shortDay, niceTime, cratesFor, upsertOrder, receiveOrder, daySummary, groupOrders, weekRange, expectedVsReceived, cratesInModel, suggestColor, VARIETIES } from '../prod/orders.js';
import { coldStock } from '../prod/stockLinks.js';
import { COLORS, colorName, dot, registerBatch } from './batchPanel.js';

const UNITS = [
  ['lata', 'latas'],
  ['saco', 'sacos'],
  ['kg', 'kg']
];
const unitOpts = (sel) => UNITS.map(([v, l]) => `<option value="${v}" ${v === sel ? 'selected' : ''}>${l}</option>`).join('');
const colorOpts = (sel) => COLORS.map(([c, n]) => `<option value="${c}" ${c === sel ? 'selected' : ''}>${n}</option>`).join('');

/** Canastas libres: el conteo real (o lo que hay en el modelo 3D) menos las llenas en el cuarto frío. */
function cratesOwned(ctl) {
  const model = cratesInModel(ctl.current().objects);
  const own = ctl.production.cratesOwned;
  const real = Number.isFinite(own) && own > 0;
  const all = real ? own : model.total;
  const cold = ctl.inventory ? Math.ceil(coldStock(ctl.inventory).crates) : 0;
  return { model, all, cold, total: Math.max(0, all - cold), real };
}

/** Texto corto de las canastas de un pedido. */
function cratesLine(c) {
  return `≈ <b>${fmt(c.mean, 1)} canastas</b> de ${fmt(c.per)} kg (${fmt(c.min, 1)}–${fmt(c.max, 1)}): ${c.full} llenas${c.partialKg ? ` + 1 de ~${fmt(c.partialKg, 0)} kg` : ''} · <b>preparar ${c.prep}</b>`;
}

function orderCard(o, u, batches) {
  const c = cratesFor(o.latas, u);
  const r = o.received;
  const b = r ? batches.find((x) => x.id === r.batchId) : null;
  const diff = r ? r.latas - o.latas : 0;
  return `<div class="card small order" data-o="${o.id}" style="${r ? 'opacity:.85;border-color:#43a04788' : ''}">
    <div class="row"><b class="grow" style="font-size:15px">${dot(o.color)} ${h(o.finca)}${o.variety ? ` · ${h(o.variety)}` : ''}</b>${r ? '<span class="tag baja">✓ Recibido</span>' : ''}</div>
    <div class="muted">${fmt(o.latas, 1)} latas esperadas${o.unit !== 'lata' ? ` (${fmt(o.qty, 2)} ${h(unitLabel(o.unit, o.qty))})` : ''}${o.time ? ` · ${niceTime(o.time)}` : ''} · ${shortDay(o.date)} · cintillo ${h(colorName(o.color).toLowerCase())}</div>
    <div>${cratesLine(c)} · ${fmt(o.kg, 0)} kg</div>
    ${r ? `<div>Llegaron <b>${fmt(r.latas, 1)} latas</b> (${diff >= 0 ? '+' : ''}${fmt(diff, 1)} vs. lo esperado)${b?.results?.crates != null ? ` · salieron <b>${fmt(b.results.crates, 1)} canastas</b> (${b.results.crates - c.mean >= 0 ? '+' : ''}${fmt(b.results.crates - c.mean, 1)})` : ' · anote las canastas que salieron en «Lotes por finca»'}</div>` : ''}
    ${o.note ? `<div class="muted">${h(o.note)}</div>` : ''}
    <div class="row wrap" style="margin-top:4px">${r ? '' : `<button class="btn small primary" data-recv="${o.id}">✓ Llegó</button>`}<button class="btn small" data-delo="${o.id}" title="Quitar de la lista">✕</button></div>
  </div>`;
}

function dayHeader(date, orders, u, kgH, owned, label) {
  const d = daySummary(orders, u, kgH);
  const fits = d.prep <= owned.total;
  return `<div class="row" style="margin-top:10px"><b class="grow">${label}</b>${label === shortDay(date) ? '' : `<span class="muted">${shortDay(date)}</span>`}</div>
    <div class="small" style="margin:2px 0 4px">${fmt(d.latas, 1)} latas · ${fmt(d.kg, 0)} kg · ≈ ${fmt(d.mean, 1)} canastas · <b>preparar ${d.prep}</b>${d.hours != null ? ` · línea ≈ ${fmt(d.hours, 1)} h con ${S.staff} persona(s)` : ''}${orders.length > 1 ? ` · ${orders.length} fincas` : ''}
    <span style="color:${fits ? '#69f0ae' : '#ff8a80'}">${fits ? `· alcanzan (hay ${owned.total})` : `· ⚠️ faltan ${d.prep - owned.total} canastas (hay ${owned.total})`}</span></div>`;
}

export function ordersCardHtml(ctl) {
  const prod = ctl.production;
  prod.orders ||= [];
  prod.batches ||= [];
  const u = prod.units;
  const today = dayKey();
  const kgH = ctl.analytics?.throughput || 0;
  const owned = cratesOwned(ctl);
  const g = groupOrders(prod.orders, today);
  const wk = weekRange(today);
  const cmp = expectedVsReceived(prod.orders, prod.batches, wk.from, wk.to, u, today);
  const pendingWeek = prod.orders.filter((o) => !o.received && o.date >= today && o.date <= wk.to);
  const pw = daySummary(pendingWeek, u, kgH);
  const fincas = [...new Set([...prod.orders.map((o) => o.finca), ...prod.batches.map((b) => b.finca)])].sort((a, b) => a.localeCompare(b, 'es'));
  const block = (groups, labelOf) => groups.map(({ date, orders }) => dayHeader(date, orders, u, kgH, owned, labelOf(date)) + orders.map((o) => orderCard(o, u, prod.batches)).join('')).join('');
  return `
    <datalist id="fincaList">${fincas.map((f) => `<option value="${h(f)}">`).join('')}</datalist>
    <datalist id="varietyList">${VARIETIES.map((v) => `<option value="${h(v)}">`).join('')}</datalist>
    <h4>📋 Latas solicitadas (lo que se espera recibir)</h4>
    <div class="card small">
      <p class="muted">Anote las latas que pidió a cada finca y el día. La app calcula cuántas canastas de ${fmt(u.kgPerCaja)} kg se usarían (100 latas ≈ ${fmt(u.canastasPor100LatasMin)}–${fmt(u.canastasPor100LatasMax)} canastas) y cuántas tener limpias. Cada finca llena sus propias canastas, por eso la última de cada finca puede ir a medias.</p>
      <div class="grid2">
        <label class="field">Finca<input type="text" id="orFinca" list="fincaList" placeholder="Nombre de la finca"/></label>
        <label class="field">Variedad<input type="text" id="orVar" list="varietyList" value="Geisha"/></label>
        <label class="field">Cantidad solicitada<input type="number" id="orQty" value="20" min="0" step="any"/></label>
        <label class="field">Unidad<select id="orUnit">${unitOpts('lata')}</select></label>
        <label class="field">Fecha<input type="date" id="orDate" value="${today}"/></label>
        <label class="field">Hora (recogida o llegada)<input type="time" id="orTime"/></label>
        <label class="field">Color de cintillo<select id="orColor">${colorOpts(suggestColor('', today, prod.orders, prod.batches))}</select></label>
        <label class="field">Nota<input type="text" id="orNote" placeholder="Opcional"/></label>
      </div>
      <div id="orPreview" class="card" style="margin-top:8px"></div>
      <button class="btn primary" id="orAdd">＋ Agregar a la lista</button>
      <p class="small muted" style="margin:6px 0 0">También por voz o texto: «esperamos 20 latas de Finca X el miércoles a las 3:30 pm», «¿cuántas canastas necesito mañana?», «¿cuántas canastas son 80 latas?».</p>
    </div>
    ${
      pendingWeek.length
        ? `<div class="metric-grid"><div class="metric"><small>Por llegar esta semana</small><b>${fmt(pw.latas, 1)}</b> latas</div><div class="metric"><small>Cereza</small><b>${fmt(pw.kg, 0)}</b> kg</div><div class="metric"><small>Canastas ≈</small><b>${fmt(pw.mean, 1)}</b><div class="small muted">${fmt(pw.min, 1)}–${fmt(pw.max, 1)}</div></div><div class="metric"><small>Línea</small><b>${pw.hours != null ? fmt(pw.hours, 1) : '—'}</b> h<div class="small muted">${S.staff} persona(s)</div></div></div>`
        : ''
    }
    ${g.overdue.length ? `<h4 style="color:#ffb74d">Atrasados (no han llegado)</h4>${block(g.overdue, () => 'Atrasado')}` : ''}
    <h4>Para hoy</h4>
    ${g.today.length ? block(g.today, () => 'Hoy') : '<p class="small muted">No hay latas solicitadas para hoy.</p>'}
    ${g.week.length ? `<h4>Resto de la semana</h4>${block(g.week, (d) => shortDay(d))}` : ''}
    ${g.later.length ? `<h4>Más adelante</h4>${block(g.later, (d) => shortDay(d))}` : ''}
    <button class="btn" id="orUnplanned" style="margin-top:8px">＋ Llegó algo que no está en la lista</button>
    <details class="card small"><summary><b>📊 Esperado contra recibido de la semana</b> <span class="muted">(${shortDay(wk.from)} – ${shortDay(wk.to)})</span></summary>
      ${
        cmp.rows.length
          ? `<div class="metric-grid" style="margin-top:6px"><div class="metric"><small>Esperado hasta hoy</small><b>${fmt(cmp.expected, 1)}</b> latas</div><div class="metric"><small>Recibido de lo pedido</small><b>${fmt(cmp.received, 1)}</b> latas<div class="small muted">${cmp.pct != null ? Math.round(cmp.pct * 100) + ' % de cumplimiento' : ''}</div></div><div class="metric"><small>Diferencia</small><b style="color:${cmp.diff >= 0 ? '#69f0ae' : '#ff8a80'}">${cmp.diff >= 0 ? '+' : ''}${fmt(cmp.diff, 1)}</b>${cmp.overdue ? `<div class="small muted">${cmp.overdue} sin llegar</div>` : ''}</div><div class="metric"><small>Por llegar</small><b>${fmt(cmp.laterLatas, 1)}</b> latas<div class="small muted">${cmp.laterOrders} pedido(s)</div></div>${cmp.unplanned ? `<div class="metric"><small>Sin pedido</small><b>${fmt(cmp.unplannedLatas, 1)}</b> latas<div class="small muted">${cmp.unplanned} lote(s)</div></div>` : ''}</div>
        <table class="tbl" style="margin-top:6px"><thead><tr><th>Día</th><th>Finca</th><th class="num">Esperado</th><th class="num">Recibido</th><th class="num">Dif.</th><th class="num">≈ Canastas</th><th class="num">Reales</th></tr></thead><tbody>${cmp.rows
          .map(
            (r) =>
              `<tr><td class="small" style="white-space:nowrap">${shortDay(r.date).split(' ').slice(0, 2).join(' ')}</td><td>${dot(r.color)} ${h(r.finca)}${r.kind === 'sin pedido' ? ' <span class="tag media">sin pedido</span>' : ''}</td><td class="num">${r.expected ? fmt(r.expected, 1) : '—'}</td><td class="num">${r.received != null ? fmt(r.received, 1) : '<span class="muted">pendiente</span>'}</td><td class="num">${r.diff != null ? (r.diff >= 0 ? '+' : '') + fmt(r.diff, 1) : '—'}</td><td class="num">${r.cratesExpected != null ? fmt(r.cratesExpected, 1) : '—'}</td><td class="num">${r.cratesReal != null ? fmt(r.cratesReal, 1) : '—'}</td></tr>`
          )
          .join('')}</tbody></table>`
          : '<p class="small muted">Todavía no hay pedidos ni lotes esta semana.</p>'
      }
    </details>
    <details class="card small"><summary>Canastas disponibles en la planta</summary>
      <label class="field" style="margin-top:6px">Canastas que tiene la planta (conteo real)<input type="number" id="orOwned" min="0" step="1" value="${owned.real ? owned.all : ''}" placeholder="${owned.model.total}"/></label>
      <p class="muted">${owned.real ? `Se usa su conteo: ${owned.all} canastas.` : `Sin conteo real se usa lo que hay en el modelo 3D: ≈ ${owned.model.total} (${owned.model.empty} vacías en columnas y ${owned.model.full} llenas en pallets).`} ${owned.cold ? `❄️ ${owned.cold} están llenas en el cuarto frío, así que quedan <b>${owned.total} libres</b>.` : 'Las que entren al cuarto frío se restan solas.'}</p>
    </details>`;
}

export function bindOrdersCard(ctl, el) {
  const prod = ctl.production;
  const u = prod.units;
  let colorTouched = false;
  const preview = () => {
    const qty = +$('#orQty', el).value || 0;
    const unit = $('#orUnit', el).value;
    const cv = convert(qty, unit, u);
    const c = cratesFor(cv.latas, u);
    const kgH = ctl.analytics?.throughput || 0;
    $('#orPreview', el).innerHTML = `<div><b>${unit === 'lata' ? '' : `${fmt(qty, 2)} ${h(unitLabel(unit, qty))} = `}${fmt(cv.latas, 1)} latas = ${fmt(cv.sacos, 1)} sacos = ${fmt(cv.kg, 0)} kg</b></div><div>${cratesLine(c)}</div><div class="muted">Descarte estimado en el flote: ${fmt(c.discardKg, 0)} kg${kgH > 0 ? ` · línea ≈ ${fmt(cv.kg / kgH, 1)} h con ${S.staff} persona(s)` : ''}</div>`;
  };
  const autoColor = () => {
    if (colorTouched) return;
    $('#orColor', el).value = suggestColor($('#orFinca', el).value, $('#orDate', el).value, prod.orders, prod.batches);
  };
  ['#orQty', '#orUnit'].forEach((id) => $(id, el).addEventListener('input', preview));
  $('#orUnit', el).addEventListener('change', preview);
  $('#orFinca', el).addEventListener('input', autoColor);
  $('#orDate', el).addEventListener('change', autoColor);
  $('#orColor', el).addEventListener('change', () => (colorTouched = true));
  preview();

  $('#orAdd', el).onclick = () => {
    const finca = $('#orFinca', el).value.trim();
    if (!finca) return toast('Escriba el nombre de la finca.', 'warn');
    const qty = +$('#orQty', el).value;
    if (!(qty > 0)) return toast('Escriba cuántas latas se solicitaron.', 'warn');
    const data = { finca, variety: $('#orVar', el).value.trim(), qty, unit: $('#orUnit', el).value, date: $('#orDate', el).value || dayKey(), time: $('#orTime', el).value, color: $('#orColor', el).value, note: $('#orNote', el).value.trim() };
    addOrder(ctl, data);
  };

  $$('[data-recv]', el).forEach((btn) => (btn.onclick = () => openReceive(ctl, btn.dataset.recv)));
  $$('[data-delo]', el).forEach(
    (btn) =>
      (btn.onclick = () => {
        prod.orders = prod.orders.filter((o) => o.id !== btn.dataset.delo);
        ctl.markDirty('production');
        ctl.renderPanel();
      })
  );
  $('#orUnplanned', el).onclick = () => {
    const f = $('#btFinca', el);
    f?.scrollIntoView({ behavior: 'smooth', block: 'center' });
    setTimeout(() => f?.focus(), 350);
    toast('Registre el lote abajo, en «Lotes por finca»: quedará como «sin pedido» en el esperado contra recibido.', 'info', { timeout: 6000 });
  };
  $('#orOwned', el).onchange = (e) => {
    const v = parseInt(e.target.value, 10);
    prod.cratesOwned = Number.isFinite(v) && v > 0 ? v : null;
    ctl.markDirty('production');
    ctl.renderPanel();
  };
}

/** Agrega (o actualiza) un pedido y avisa con las canastas. Usado por la tarjeta y por voz/texto. */
export function addOrder(ctl, data) {
  const prod = ctl.production;
  prod.orders ||= [];
  const u = prod.units;
  const color = data.color || suggestColor(data.finca, data.date, prod.orders, prod.batches);
  const { order, updated } = upsertOrder(prod.orders, { ...data, color }, u);
  ctl.markDirty('production');
  const c = cratesFor(order.latas, u);
  toast(`${updated ? 'Actualizado' : 'Agregado'}: ${order.finca} · ${fmt(order.latas, 1)} latas para el ${shortDay(order.date)} → ≈ ${fmt(c.mean, 1)} canastas (preparar ${c.prep}).`, 'ok', { timeout: 6000 });
  ctl.renderPanel();
  return order;
}

/** Registrar la llegada de un pedido: cuánto llegó de verdad → lote de la finca. */
export function openReceive(ctl, orderId) {
  const prod = ctl.production;
  const u = prod.units;
  const o = prod.orders.find((x) => x.id === orderId);
  if (!o) return;
  const c = cratesFor(o.latas, u);
  const m = modal({
    title: `Llegó: ${o.finca}`,
    body: `<p>Esperadas: <b>${fmt(o.latas, 1)} latas</b> (≈ ${fmt(c.mean, 1)} canastas). Escriba lo que llegó de verdad.</p>
      <div class="grid2">
        <label class="field">Cantidad que llegó<input type="number" id="rcQty" value="${o.qty}" min="0" step="any"/></label>
        <label class="field">Unidad<select id="rcUnit">${unitOpts(o.unit)}</select></label>
        <label class="field">Color de cintillo<select id="rcColor">${colorOpts(o.color)}</select></label>
        <label class="field">Nota<input type="text" id="rcNote" value="${h([o.variety, o.note].filter(Boolean).join(' · '))}"/></label>
      </div>
      <div id="rcPrev" class="card small" style="margin-top:8px"></div>`,
    footer: [
      { label: 'Cancelar', run: (cl) => cl() },
      {
        label: 'Registrar llegada',
        kind: 'primary',
        run: (cl, root) => {
          const qty = +$('#rcQty', root).value;
          if (!(qty > 0)) return toast('Escriba la cantidad que llegó.', 'warn');
          const b = registerBatch(ctl, { finca: o.finca, color: $('#rcColor', root).value, qty, unit: $('#rcUnit', root).value, note: $('#rcNote', root).value.trim() });
          receiveOrder(o, b);
          o.color = b.color;
          ctl.markDirty('production');
          cl();
          const d = b.latas - o.latas;
          toast(`${o.finca}: llegaron ${fmt(b.latas, 1)} latas (${d >= 0 ? '+' : ''}${fmt(d, 1)} vs. lo esperado) → ≈ ${fmt(b.expected.mean, 1)} canastas · muestra de ${fmt(b.sample.total, 0)} g.`, 'ok', { timeout: 7000 });
          ctl.renderPanel();
        }
      }
    ]
  });
  const prev = () => {
    const cv = convert(+$('#rcQty', m.root).value || 0, $('#rcUnit', m.root).value, u);
    const cc = cratesFor(cv.latas, u);
    const d = cv.latas - o.latas;
    $('#rcPrev', m.root).innerHTML = `${fmt(cv.latas, 1)} latas = ${fmt(cv.kg, 0)} kg (${d >= 0 ? '+' : ''}${fmt(d, 1)} latas vs. lo esperado)<br/>${cratesLine(cc)}`;
  };
  $('#rcQty', m.root).addEventListener('input', prev);
  $('#rcUnit', m.root).addEventListener('change', prev);
  prev();
}
