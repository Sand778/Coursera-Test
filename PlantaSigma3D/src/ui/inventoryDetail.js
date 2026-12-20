// Inventario en detalle: cada ítem con tipo (sólido, líquido o unidades), cantidad y unidad,
// mínimo, lote, vencimiento, concentración, ubicación y notas. Incluye reactivos y muestras.

import { $, $$, h, modal, toast } from './dom.js';
import { WAREHOUSES, warehouseById, KINDS, inferKind, addNewItem, updateItem, expiringSoon } from '../prod/inventory.js';

const kindName = Object.fromEntries(KINDS.map((k) => [k.id, k.name]));
const kindIcon = { solido: '🧂', liquido: '💧', unidad: '📦' };

export function inventoryDetailHtml(ctl, whId) {
  const inv = ctl.inventory;
  const items = inv.warehouses[whId] || [];
  const exp = expiringSoon(inv, 30);
  return `
    <h4>📋 Inventario en detalle</h4>
    <div class="row wrap"><select id="idWh" class="grow">${WAREHOUSES.map((w) => `<option value="${w.id}" ${w.id === whId ? 'selected' : ''}>${w.icon} ${h(w.name)}</option>`).join('')}</select><button class="btn primary" id="idAdd">＋ Agregar ítem</button></div>
    <div class="tbl-wrap"><table class="tbl small" style="margin-top:6px"><thead><tr><th>Ítem</th><th class="num">Cantidad</th><th class="num">Mín.</th><th>Lote · vence</th><th></th></tr></thead><tbody>
    ${
      items.length
        ? items
            .map(
              (it) => `<tr><td><b style="color:${it.qty <= it.min ? '#ff8a80' : 'inherit'}">${h(it.name)}</b>${it.conc ? `<div class="muted">${h(it.conc)}</div>` : ''}${it.location ? `<div class="muted">📍 ${h(it.location)}</div>` : ''}${it.notes ? `<div class="muted">${h(it.notes)}</div>` : ''}</td>
          <td class="num" style="white-space:nowrap">${it.qty} ${h(it.unit)}<div class="muted">${kindIcon[it.kind || inferKind(it.unit)]} ${h(kindName[it.kind || inferKind(it.unit)].toLowerCase())}</div></td><td class="num">${it.min}</td>
          <td>${h(it.lot || '—')}${it.expires ? `<div class="muted">${h(it.expires)}</div>` : ''}</td>
          <td><button class="btn small" data-ied="${it.id}">✎</button></td></tr>`
            )
            .join('')
        : '<tr><td colspan="5" class="muted">Sin ítems en este almacén.</td></tr>'
    }
    </tbody></table></div>
    ${exp.length ? `<div class="card small" style="border-color:#ffb300;margin-top:6px"><b>Vencen pronto o están vencidos</b><ul>${exp.map((e) => `<li>${warehouseById[e.warehouseId].icon} ${h(e.item.name)} — ${e.daysLeft < 0 ? `vencido hace ${-e.daysLeft} día(s)` : `vence en ${e.daysLeft} día(s)`}</li>`).join('')}</ul></div>` : ''}`;
}

export function bindInventoryDetail(ctl, el, onChange) {
  $('#idWh', el).onchange = (e) => {
    ctl._invDetailWh = e.target.value;
    onChange();
  };
  $('#idAdd', el).onclick = () => openItemModal(ctl, $('#idWh', el).value, null, onChange);
  $$('[data-ied]', el).forEach((b) => (b.onclick = () => openItemModal(ctl, $('#idWh', el).value, b.dataset.ied, onChange)));
}

/** Formulario para agregar o editar un ítem con todos sus datos. */
export function openItemModal(ctl, whId, itemId = null, onDone = null) {
  const inv = ctl.inventory;
  const it = itemId ? inv.warehouses[whId]?.find((i) => i.id === itemId) : null;
  const kind = it?.kind || (whId === 'reactivos' ? 'liquido' : whId === 'muestras' ? 'solido' : 'unidad');
  const unitOpts = (k, sel) => KINDS.find((x) => x.id === k).units.map((u) => `<option ${u === sel ? 'selected' : ''}>${u}</option>`).join('');
  const m = modal({
    title: it ? `Editar: ${it.name}` : `Nuevo ítem · ${warehouseById[whId].name}`,
    body: `<div class="grid2">
      <label class="field">Almacén<select id="imWh">${WAREHOUSES.map((w) => `<option value="${w.id}" ${w.id === whId ? 'selected' : ''}>${w.icon} ${h(w.name)}</option>`).join('')}</select></label>
      <label class="field">Nombre<input id="imName" value="${h(it?.name || '')}" placeholder="p. ej. Solución buffer pH 7"/></label>
      <label class="field">Tipo<select id="imKind">${KINDS.map((k) => `<option value="${k.id}" ${k.id === kind ? 'selected' : ''}>${kindIcon[k.id]} ${k.name}</option>`).join('')}</select></label>
      <label class="field">Unidad<select id="imUnit">${unitOpts(kind, it?.unit)}</select></label>
      <label class="field">Cantidad<input id="imQty" type="number" step="any" value="${it?.qty ?? 0}"/></label>
      <label class="field">Mínimo (para reponer)<input id="imMin" type="number" step="any" value="${it?.min ?? 0}"/></label>
      <label class="field">Lote<input id="imLot" value="${h(it?.lot || '')}"/></label>
      <label class="field">Vence<input id="imExp" type="date" value="${h(it?.expires || '')}"/></label>
      <label class="field">Concentración / especificación<input id="imConc" value="${h(it?.conc || '')}" placeholder="p. ej. KCl 3,5 M · 70 % v/v · pH 7,01"/></label>
      <label class="field">Ubicación<input id="imLoc" value="${h(it?.location || '')}" placeholder="p. ej. nicho de la oficina"/></label>
    </div>
    <label class="field">Notas<textarea id="imNotes" rows="2">${h(it?.notes || '')}</textarea></label>`,
    footer: [
      ...(it ? [{ label: '🗑 Eliminar', kind: 'danger', run: (c) => {
            inv.warehouses[whId] = inv.warehouses[whId].filter((x) => x.id !== it.id);
            ctl.markDirty('inventory');
            c();
            onDone?.();
          } }] : []),
      { label: 'Cancelar', run: (c) => c() },
      { label: 'Guardar', kind: 'primary', run: (c) => {
          const name = $('#imName', m.body).value.trim();
          if (!name) return toast('Escriba el nombre del ítem.', 'warn');
          const data = {
            name,
            kind: $('#imKind', m.body).value,
            unit: $('#imUnit', m.body).value,
            qty: Math.max(0, parseFloat($('#imQty', m.body).value) || 0),
            min: Math.max(0, parseFloat($('#imMin', m.body).value) || 0),
            lot: $('#imLot', m.body).value.trim(),
            expires: $('#imExp', m.body).value,
            conc: $('#imConc', m.body).value.trim(),
            location: $('#imLoc', m.body).value.trim(),
            notes: $('#imNotes', m.body).value.trim()
          };
          const target = $('#imWh', m.body).value;
          if (it && target === whId) updateItem(inv, whId, it.id, data);
          else {
            if (it) inv.warehouses[whId] = inv.warehouses[whId].filter((x) => x.id !== it.id);
            addNewItem(inv, target, data.name, data.qty, data.unit, data.min, data);
          }
          ctl.markDirty('inventory');
          ctl._whRefresh?.();
          c();
          toast(`${name}: ${data.qty} ${data.unit} guardado.`, 'ok');
          onDone?.();
        } }
    ]
  });
  $('#imKind', m.body).onchange = (e) => ($('#imUnit', m.body).innerHTML = unitOpts(e.target.value));
}
