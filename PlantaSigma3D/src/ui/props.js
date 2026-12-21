// Panel de propiedades del objeto seleccionado (posición, rotación 3D, medidas, tipo,
// capacidad, personal, fijo, foto, notas) con acciones rápidas.
import { TYPES, getType, ALL_ZONES } from '../core/catalog.js';
import { warehouseById } from '../prod/inventory.js';
import { $, $$, h } from './dom.js';
import { specsHtml } from './specs.js';
import { openPhoto } from './plantPanel.js';
import { plantPhotos } from '../plants/plantTools.js';
import { Vector3 } from 'three';

export function renderProps(ctl, o, { live = false } = {}) {
  const box = $('#props');
  if (!o) {
    box.classList.add('hidden');
    box.innerHTML = '';
    return;
  }
  if (live && !box.classList.contains('hidden') && box.dataset.id === o.id) {
    // actualizar solo los números mientras se arrastra
    const set = (k, v) => {
      const inp = $(`[data-k="${k}"]`, box);
      if (inp && document.activeElement !== inp) inp.value = v;
    };
    ['x', 'z', 'y', 'rotY', 'rotX', 'rotZ', 'w', 'd', 'h'].forEach((k) => set(k, o[k] ?? 0));
    return;
  }
  const t = getType(o.type);
  const editable = ctl.isEditable();
  const wh = t.warehouse ? warehouseById[t.warehouse] : null;
  box.dataset.id = o.id;
  box.classList.remove('hidden');
  const num = (k, label, step = 0.25) => `<label class="field">${label}<input type="number" step="${step}" data-k="${k}" value="${o[k] ?? 0}" ${editable ? '' : 'disabled'}/></label>`;
  box.innerHTML = `
    <div class="ptitle"><b>${t.icon} ${h(o.name)}</b><button class="ghost" id="ppClose" aria-label="Cerrar">✕</button></div>
    ${!editable ? '<p class="small muted">Versión del historial (solo lectura).</p>' : ''}
    ${ctl.view !== 'base' && editable ? '<p class="small muted">Está editando la propuesta del belt. Para cambiar la planta real use «Adoptar» o edite en «Actual».</p>' : ''}
    <div class="row wrap" style="margin-bottom:8px">
      <button class="btn small" data-tool="translate">✥ Mover</button><button class="btn small" data-tool="rotate">⟳ Rotar</button><button class="btn small" data-tool="scale">⤡ Tamaño</button>
      <button class="btn small" id="ppRot90">↻ 90°</button><button class="btn small" id="ppFocus">⌖ Ver</button>
      ${wh ? `<button class="btn small primary" id="ppWh">${wh.icon} Entrar al almacén</button>` : ''}
    </div>
    <label class="field">Nombre<input type="text" data-k="name" value="${h(o.name)}" ${editable ? '' : 'disabled'}/></label>
    <div class="grid2" style="margin-top:6px">
      <label class="field">Tipo<select data-k="type" ${editable ? '' : 'disabled'}>${TYPES.map((x) => `<option value="${x.id}" ${x.id === o.type ? 'selected' : ''}>${x.icon} ${h(x.name)}</option>`).join('')}</select></label>
      <label class="field">Zona<select data-k="zone" ${editable ? '' : 'disabled'}>${ALL_ZONES.map((z) => `<option value="${z.id}" ${z.id === o.zone ? 'selected' : ''}>${h(z.name)}</option>`).join('')}</select></label>
    </div>
    <div class="grid3" style="margin-top:6px">${num('x', 'X (m)')}${num('z', 'Z (m)')}${num('y', 'Altura base')}</div>
    <div class="grid3" style="margin-top:6px">${num('rotY', 'Giro Y °', 15)}${num('rotX', 'Giro X °', 15)}${num('rotZ', 'Giro Z °', 15)}</div>
    <div class="grid3" style="margin-top:6px">${num('w', 'Ancho', 0.1)}${num('d', 'Fondo', 0.1)}${num('h', 'Alto', 0.1)}</div>
    <div class="grid3" style="margin-top:6px">${num('rate', 'kg/h', 10)}${num('crewMin', 'Pers. mín', 1)}${num('crewMax', 'Pers. máx', 1)}</div>
    <div class="grid2" style="margin-top:6px"><label class="field">Color<input type="color" data-k="color" value="${o.color || t.color}" ${editable ? '' : 'disabled'} style="height:34px;padding:2px"/></label>
    <label class="check" style="margin-top:16px"><input type="checkbox" data-k="fixed" ${o.fixed ? 'checked' : ''} ${editable ? '' : 'disabled'}/> 📌 Fijo (los belts no lo mueven)</label></div>
    <label class="field" style="margin-top:6px">Notas<textarea data-k="notes" ${editable ? '' : 'disabled'}>${h(o.notes || '')}</textarea></label>
    ${o.specs ? `<details class="card small" style="margin-top:6px" open><summary><b>⚙️ Ficha técnica (datos de placa)</b></summary>${specsHtml(o.specs)}</details>` : ''}
    ${o.photo ? `<img class="photo" src="${o.photo}" alt="Foto de referencia"/>` : ''}
    <p class="small muted">${o.userAdded ? 'Agregado por usted · ' : ''}Origen: ${h(o.source || 'manual')}${o.confidence != null ? ` · confianza IA ${Math.round(o.confidence * 100)} %` : ''}</p>
    <div class="row wrap"><button class="btn small" id="ppDup">⧉ Duplicar</button><button class="btn small danger" id="ppDel">🗑️ Eliminar</button></div>`;
  $('#ppClose', box).onclick = () => ctl.select(null);
  $$('[data-tool]', box).forEach((b) => (b.onclick = () => ctl.setTool(b.dataset.tool)));
  $('#ppFocus', box).onclick = () => ctl.viewer.flyTo(new Vector3(o.x, 0, o.z), ctl.nav.mode === 'walk' ? null : ctl.nav.orbit);
  $('#ppWh', box)?.addEventListener('click', () => ctl.openWarehouse(t.warehouse));
  $('#ppRot90', box).onclick = () => editable && ctl.updateSelected({ rotY: ((o.rotY || 0) + 90) % 360 });
  $('#ppDup', box).onclick = () => ctl.duplicateSelected();
  $('#ppDel', box).onclick = () => ctl.deleteSelected();
  $$('[data-pn]', box).forEach(
    (b) =>
      (b.onclick = async () => {
        const list = ctl.plantPhotos || (await plantPhotos(ctl.project));
        const ph = list.find((x) => x.builtin && String(x.n) === b.dataset.pn);
        if (ph) openPhoto(ctl, ph);
      })
  );
  $$('[data-k]', box).forEach((inp) => {
    inp.onchange = () => {
      const k = inp.dataset.k;
      let v = inp.type === 'checkbox' ? inp.checked : inp.type === 'number' ? parseFloat(inp.value) : inp.value;
      if (inp.type === 'number' && !Number.isFinite(v)) return;
      if (['w', 'd', 'h'].includes(k)) v = Math.max(0.1, v);
      const patch = { [k]: v };
      if (k === 'type') {
        const nt = getType(v);
        Object.assign(patch, { zone: nt.zone, rate: nt.rate, crewMin: nt.crew[0], crewMax: nt.crew[1], name: o.name.startsWith(t.name) || /detectad/i.test(o.name) ? nt.name : o.name, color: null, ...(['plano', 'ia', 'foto-ia', 'fotos'].includes(o.source) ? {} : { w: nt.w, d: nt.d, h: nt.h }) });
      }
      ctl.updateSelected(patch);
    };
  });
}
