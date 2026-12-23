// Tarjeta «Lotes por finca»: registra la llegada de cada finca (sacos → latas → kg), calcula las
// canastas de 20 kg esperadas de cereza aprovechable, la muestra de cereza en gramos para prensar
// y medir °Brix y pH, y guarda los resultados (también en el almacén de Muestras).

import { fmt } from '../core/state.js';
import { $, $$, h, toast, fmtDate, confirmDialog } from './dom.js';
import { unitLabel, makeEntry } from '../prod/production.js';
import { makeBatch, sampleFor, expectedCrates, describeExpected, batchSummary, observedYield, SAMPLING_DEFAULTS } from '../prod/batches.js';
import { convert } from '../prod/production.js';
import { addNewItem, updateItem } from '../prod/inventory.js';
import { cherrySacks, storeBatch } from '../prod/stockLinks.js';
import { openReagentUse } from './inventoryPanel.js';
import { linePower, batchEnergy, describeEnergy } from '../prod/energy.js';

export const COLORS = [
  ['#fdd835', 'Amarillo'],
  ['#e53935', 'Rojo'],
  ['#1e88e5', 'Azul'],
  ['#43a047', 'Verde'],
  ['#8e24aa', 'Morado'],
  ['#fb8c00', 'Naranja'],
  ['#ffffff', 'Blanco'],
  ['#212121', 'Negro']
];
export const colorName = (c) => (COLORS.find((x) => x[0] === c) || [c, c])[1];
export const dot = (c) => `<span class="dot" style="display:inline-block;width:12px;height:12px;border-radius:50%;background:${c};border:1px solid #fff5;vertical-align:-1px"></span>`;

/**
 * Registra la llegada de un lote de una finca (también como recepción en los registros).
 * Devuelve el lote creado.
 */
export function registerBatch(ctl, { finca, color, qty, unit, note = '' }) {
  const prod = ctl.production;
  prod.batches ||= [];
  prod.sampling = { ...SAMPLING_DEFAULTS, ...(prod.sampling || {}) };
  const b = makeBatch({ finca, color, qty, unit, note }, prod.units, prod.sampling);
  prod.batches.push(b);
  prod.entries.push(makeEntry('recepcion', qty, unit, prod.units, { note: `Lote ${finca} (cintillo ${colorName(b.color).toLowerCase()})` }));
  // los sacos quedan «por procesar» en el inventario hasta guardar las canastas que salieron
  if (ctl.inventory) {
    b.sacksIn = Math.round(b.sacos * 100) / 100;
    cherrySacks(ctl.inventory, b.sacksIn, `llegó ${finca}`);
    ctl.markDirty('inventory');
  }
  ctl.markDirty('production');
  return b;
}

/** Canastas de un lote que siguen en el cuarto frío. */
const coldLeft = (ctl, b) => (ctl.inventory?.warehouses.cuarto_frio || []).find((i) => i.batchId === b.id)?.qty || 0;

export function batchCardHtml(ctl) {
  const prod = ctl.production;
  prod.batches ||= [];
  prod.sampling = { ...SAMPLING_DEFAULTS, ...(prod.sampling || {}) };
  const u = prod.units;
  const sp = prod.sampling;
  const obs = observedYield(prod.batches);
  const list = [...prod.batches].reverse().slice(0, 20);
  const pw = linePower(ctl.current().objects);
  const kgH = ctl.analytics?.throughput || 0;
  const energyOf = (kg) => (pw.kw > 0 && kgH > 0 ? batchEnergy(kg, kgH, pw.kw, u.kwhPrice || 0) : null);
  return `
    <h4>🧺 Lotes por finca (canastas esperadas y muestreo)</h4>
    <div class="card small">
      <p class="muted">Cada finca es un lote. Al registrar la llegada se calcula cuántas canastas de ${fmt(u.kgPerCaja)} kg de cereza aprovechable deberían salir (100 latas ≈ ${fmt(u.canastasPor100LatasMin)}–${fmt(u.canastasPor100LatasMax)} canastas) y cuántos gramos de cereza tomar para prensar y medir °Brix y pH.</p>
      <div class="grid2">
        <label class="field">Finca<input type="text" id="btFinca" list="fincaList" placeholder="Nombre de la finca"/></label>
        <label class="field">Color de cintillo<select id="btColor">${COLORS.map(([c, n]) => `<option value="${c}">${n}</option>`).join('')}</select></label>
        <label class="field">Cantidad<input type="number" id="btQty" value="5" min="0" step="any"/></label>
        <label class="field">Unidad<select id="btUnit"><option value="saco">sacos</option><option value="lata">latas</option><option value="kg">kg</option></select></label>
      </div>
      <input type="text" id="btNote" placeholder="Nota (variedad, recolector, hora de llegada…)" style="margin-top:6px"/>
      <div id="btPreview" class="card" style="margin-top:8px"></div>
      <button class="btn primary" id="btAdd">Registrar llegada del lote</button>
      <span class="muted">También queda como recepción en los registros.</span>
    </div>
    ${obs ? `<div class="card small">Rendimiento real con ${obs.n} lote(s): <b>${fmt(obs.per100, 1)} canastas por cada 100 latas</b> (referencia actual ${fmt(u.canastasPor100LatasMin)}–${fmt(u.canastasPor100LatasMax)}). <button class="btn small" id="btUseObs">Usar como referencia</button></div>` : ''}
    ${
      list.length
        ? list
            .map((b) => {
              const sm = batchSummary(b);
              const r = b.results || {};
              return `<div class="card small batch" data-b="${b.id}">
          <div class="row"><b class="grow">${dot(b.color)} ${h(b.finca)}</b><span class="muted">${fmtDate(b.ts)}</span></div>
          <div>${fmt(b.qty, 2)} ${h(unitLabel(b.unit, b.qty))} = ${fmt(b.latas, 1)} latas = ${fmt(b.kg, 1)} kg · cintillo ${h(colorName(b.color))}</div>
          <div>Canastas esperadas: <b>≈ ${fmt(b.expected.mean, 1)}</b> (${fmt(b.expected.min, 1)}–${fmt(b.expected.max, 1)}) · descarte ≈ ${fmt(b.expected.discardKg, 1)} kg</div>
          ${(() => {
            const e = energyOf(b.kg);
            return e ? `<div>Línea: ≈ ${fmt(e.hours, 1)} h · ${fmt(e.kwh, 1)} kWh${e.cost != null ? ` · ${fmt(e.cost, 2)} USD` : ''}</div>` : '';
          })()}
          <div>Muestra: <b>${fmt(b.sample.total, 0)} g</b> en ${b.sample.increments} porciones de ~${fmt(b.sample.perIncrement, 0)} g (${b.sample.increments} sacos distintos) → ~${fmt(b.sample.juiceMl, 0)} mL de jugo</div>
          ${b.note ? `<div class="muted">${h(b.note)}</div>` : ''}
          <div class="grid2" style="margin-top:6px">
            <label class="field">°Brix (lectura 1 y 2)<span class="row"><input type="number" step="0.1" data-k="brix0" value="${r.brix?.[0] ?? ''}"/><input type="number" step="0.1" data-k="brix1" value="${r.brix?.[1] ?? ''}"/></span></label>
            <label class="field">pH (lectura 1 y 2)<span class="row"><input type="number" step="0.01" data-k="ph0" value="${r.ph?.[0] ?? ''}"/><input type="number" step="0.01" data-k="ph1" value="${r.ph?.[1] ?? ''}"/></span></label>
            <label class="field">Canastas de 20 kg que salieron<input type="number" step="0.5" data-k="crates" value="${r.crates ?? ''}"/></label>
            <label class="field">Gramos de muestra tomados<input type="number" step="1" data-k="sampleG" value="${r.sampleG ?? ''}"/></label>
          </div>
          <label class="check small"><input type="checkbox" data-k="cold" ${b.stored != null || r.crates == null ? 'checked' : ''}/> ❄️ Las canastas entran al cuarto frío con su cintillo</label>
          ${b.stored ? `<div class="small"><button class="chip-btn" data-cold="${b.id}">❄️ ${fmt(coldLeft(ctl, b), 1)} de ${fmt(b.stored, 1)} canastas siguen en el cuarto frío · ver</button></div>` : ''}
          <div class="row wrap"><button class="btn small primary" data-save="${b.id}">Guardar resultados</button><button class="btn small" data-reag="${b.id}">🧪 Descontar reactivos</button><button class="btn small" data-delb="${b.id}">✕</button>
          ${sm.brix != null || sm.ph != null || sm.realCrates != null ? `<span class="muted">${sm.brix != null ? `°Brix ${fmt(sm.brix, 1)} · ` : ''}${sm.ph != null ? `pH ${fmt(sm.ph, 2)} · ` : ''}${sm.realCrates != null ? `${fmt(sm.realCrates, 1)} canastas (${sm.diff >= 0 ? '+' : ''}${fmt(sm.diff, 1)} vs. esperado · ${fmt(sm.yieldPer100, 1)} por 100 latas)` : ''}</span>` : ''}</div>
        </div>`;
            })
            .join('')
        : '<p class="small muted">Sin lotes registrados.</p>'
    }
    <details class="card small"><summary>Parámetros del muestreo y del rendimiento</summary>
      <div class="grid2" style="margin-top:6px">
        <label class="field">Canastas por 100 latas (mínimo)<input type="number" step="0.5" id="bpMin" value="${u.canastasPor100LatasMin}"/></label>
        <label class="field">Canastas por 100 latas (máximo)<input type="number" step="0.5" id="bpMax" value="${u.canastasPor100LatasMax}"/></label>
        <label class="field">σ del °Brix entre cerezas<input type="number" step="0.1" id="bpSdB" value="${sp.sdBrix}"/></label>
        <label class="field">Error aceptado (°Brix)<input type="number" step="0.1" id="bpEB" value="${sp.marginBrix}"/></label>
        <label class="field">σ del pH entre cerezas<input type="number" step="0.01" id="bpSdP" value="${sp.sdPH}"/></label>
        <label class="field">Error aceptado (pH)<input type="number" step="0.01" id="bpEP" value="${sp.marginPH}"/></label>
        <label class="field">Peso de una cereza (g)<input type="number" step="0.1" id="bpCg" value="${sp.cherryG}"/></label>
        <label class="field">Jugo por gramo al prensar (mL/g)<input type="number" step="0.01" id="bpJy" value="${sp.juiceYield}"/></label>
        <label class="field">Jugo necesario (mL)<input type="number" step="1" id="bpJn" value="${sp.juiceNeedMl}"/></label>
        <label class="field">Porciones mínimas (sacos)<input type="number" step="1" id="bpInc" value="${sp.minIncrements}"/></label>
      </div>
      <p class="muted">Con sus propias mediciones (varias cerezas medidas por separado) puede ajustar σ y la muestra se recalcula sola. 95 % de confianza.</p>
    </details>`;
}

export function bindBatchCard(ctl, el) {
  const prod = ctl.production;
  const u = prod.units;
  const sp = prod.sampling;
  const preview = () => {
    const qty = +$('#btQty', el).value || 0;
    const unit = $('#btUnit', el).value;
    const c = convert(qty, unit, u);
    const e = expectedCrates(c.latas, u);
    const s = sampleFor({ units: Math.max(1, Math.round(c.sacos)), unitName: 'sacos' }, sp);
    const pw = linePower(ctl.current().objects);
    const kgH = ctl.analytics?.throughput || 0;
    const en = pw.kw > 0 && kgH > 0 ? describeEnergy(batchEnergy(c.kg, kgH, pw.kw, u.kwhPrice || 0), pw, kgH, u.kwhPrice || 0) : '';
    $('#btPreview', el).innerHTML = `<div>${unit === 'saco' ? '' : `${fmt(qty, 2)} ${h(unitLabel(unit, qty))} = `}<b>${fmt(c.sacos, 1)} sacos = ${fmt(c.latas, 1)} latas = ${fmt(c.kg, 1)} kg</b></div><div>${h(describeExpected(e))}</div>${en ? `<div>${h(en)}</div>` : ''}<div style="margin-top:4px"><b>Muestra:</b> ${h(s.text)}</div><div class="muted" style="margin-top:4px">${h(s.why)}</div>`;
  };
  ['#btQty', '#btUnit'].forEach((id) => ($(id, el).oninput = preview));
  $('#btUnit', el).onchange = preview;
  preview();
  $('#btAdd', el).onclick = () => {
    const qty = +$('#btQty', el).value;
    if (!(qty > 0)) return toast('Escriba la cantidad que llegó.', 'warn');
    const finca = $('#btFinca', el).value.trim();
    if (!finca) return toast('Escriba el nombre de la finca.', 'warn');
    const unit = $('#btUnit', el).value;
    const b = registerBatch(ctl, { finca, color: $('#btColor', el).value, qty, unit, note: $('#btNote', el).value.trim() });
    toast(`Lote ${finca}: ≈ ${fmt(b.expected.mean, 1)} canastas esperadas · muestra de ${fmt(b.sample.total, 0)} g.`, 'ok', { timeout: 5000 });
    ctl.renderPanel();
  };
  $('#btUseObs', el)?.addEventListener('click', () => {
    const o = observedYield(prod.batches);
    if (!o) return;
    u.canastasPor100LatasMin = Math.round((o.per100 - 1.5) * 10) / 10;
    u.canastasPor100LatasMax = Math.round((o.per100 + 1.5) * 10) / 10;
    ctl.markDirty('production');
    ctl.renderPanel();
  });
  $$('[data-save]', el).forEach(
    (btn) =>
      (btn.onclick = () => {
        const b = prod.batches.find((x) => x.id === btn.dataset.save);
        const card = btn.closest('[data-b]');
        const val = (k) => {
          const v = parseFloat(String($(`[data-k="${k}"]`, card).value).replace(',', '.'));
          return Number.isFinite(v) ? v : null;
        };
        b.results = {
          brix: [val('brix0'), val('brix1')].filter((v) => v != null),
          ph: [val('ph0'), val('ph1')].filter((v) => v != null),
          crates: val('crates'),
          sampleG: val('sampleG')
        };
        // la muestra queda en el almacén de Muestras con sus resultados
        const sm = batchSummary(b);
        if (b.results.sampleG) {
          const inv = ctl.inventory;
          const name = `Muestra de cereza – ${b.finca} (${new Date(b.ts).toLocaleDateString('es-CO')})`;
          const notes = [sm.brix != null ? `°Brix ${fmt(sm.brix, 1)}` : '', sm.ph != null ? `pH ${fmt(sm.ph, 2)}` : '', `cintillo ${colorName(b.color).toLowerCase()}`].filter(Boolean).join(' · ');
          const existing = (inv.warehouses.muestras || []).find((i) => i.batchId === b.id);
          if (existing) updateItem(inv, 'muestras', existing.id, { qty: b.results.sampleG, notes });
          else addNewItem(inv, 'muestras', name, b.results.sampleG, 'g', 0, { kind: 'solido', lot: b.finca, notes, location: 'Cuarto frío / oficina', batchId: b.id });
        }
        // las canastas entran al cuarto frío; si se corrige el número, solo se mueve la diferencia
        let moved = 0;
        if ($('[data-k="cold"]', card).checked && b.results.crates != null) moved = storeBatch(ctl.inventory, b, b.results.crates).delta;
        ctl.markDirty('production');
        ctl.inventoryChanged({ item: null, reason: 'entrada', delta: moved });
        toast(`Resultados de ${b.finca} guardados.${moved > 0 ? ` ❄️ ${fmt(moved, 1)} canastas entraron al cuarto frío.` : moved < 0 ? ` ❄️ Se corrigieron ${fmt(-moved, 1)} canastas en el cuarto frío.` : ''}${b.results.sampleG ? ' La muestra quedó en la gaveta de Muestras.' : ''}`, 'ok', {
          timeout: 7000,
          action: b.results.ph.length || b.results.brix.length ? { label: 'Descontar reactivos', run: () => openReagentUse(ctl, `medición de ${b.finca}`) } : null
        });
      })
  );
  $$('[data-delb]', el).forEach(
    (btn) =>
      (btn.onclick = async () => {
        const b = prod.batches.find((x) => x.id === btn.dataset.delb);
        const cold = coldLeft(ctl, b);
        if (cold > 0 && !(await confirmDialog('Borrar el lote', `Se borra el registro de ${b.finca}. Sus ${fmt(cold, 1)} canastas siguen en el cuarto frío; si ya salieron, anótelo allá.`, 'Borrar', 'danger'))) return;
        const at = prod.batches.indexOf(b);
        const order = (prod.orders || []).find((o) => o.received?.batchId === b.id);
        const received = order?.received;
        prod.batches.splice(at, 1);
        if (order) delete order.received; // el pedido vuelve a la lista de lo que se espera
        const back = b.sacksIn && !b.sacksOut ? b.sacksIn : 0;
        if (back) cherrySacks(ctl.inventory, -back, `se borró el lote ${b.finca}`);
        ctl.markDirty('production');
        ctl.inventoryChanged({ item: null, reason: 'produccion', delta: -back });
        ctl.renderPanel();
        toast(`Lote de ${b.finca} borrado.`, 'info', {
          timeout: 6000,
          action: {
            label: 'Deshacer',
            run: () => {
              prod.batches.splice(at, 0, b);
              if (order) order.received = received;
              if (back) cherrySacks(ctl.inventory, back, `se recuperó el lote ${b.finca}`);
              ctl.markDirty('production');
              ctl.inventoryChanged({ item: null, reason: 'produccion', delta: back });
              ctl.renderPanel();
            }
          }
        });
      })
  );
  $$('[data-reag]', el).forEach((btn) => (btn.onclick = () => openReagentUse(ctl, `medición de ${prod.batches.find((x) => x.id === btn.dataset.reag)?.finca || ''}`)));
  $$('[data-cold]', el).forEach((btn) => (btn.onclick = () => ctl.openPlace('cuarto_frio', 'cf_canastas', (ctl.inventory.warehouses.cuarto_frio || []).find((i) => i.batchId === btn.dataset.cold)?.id)));
  const num = (id, obj, key) =>
    ($(id, el).onchange = (e) => {
      const v = parseFloat(e.target.value);
      if (Number.isFinite(v) && v > 0) {
        obj[key] = v;
        ctl.markDirty('production');
        ctl.renderPanel();
      }
    });
  num('#bpMin', u, 'canastasPor100LatasMin');
  num('#bpMax', u, 'canastasPor100LatasMax');
  num('#bpSdB', sp, 'sdBrix');
  num('#bpEB', sp, 'marginBrix');
  num('#bpSdP', sp, 'sdPH');
  num('#bpEP', sp, 'marginPH');
  num('#bpCg', sp, 'cherryG');
  num('#bpJy', sp, 'juiceYield');
  num('#bpJn', sp, 'juiceNeedMl');
  num('#bpInc', sp, 'minIncrements');
}
