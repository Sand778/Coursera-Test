// Ficha técnica (datos de placa) de un equipo: fabricante, modelo, serie, potencia, alimentación,
// capacidad de referencia y los motores que lo componen.
import { h } from './dom.js';

const f = (n, d = 2) => (typeof n === 'number' ? n.toLocaleString('es-CO', { maximumFractionDigits: d }) : n);
const power = (c) => (c.powerKw != null ? `${f(c.powerKw)} kW${c.powerLabel ? ` (${h(c.powerLabel)})` : ''}` : '');
const supply = (c) => [c.voltage ? `${h(String(c.voltage))} V` : '', c.hz ? `${c.hz} Hz` : '', c.phases ? (c.phases === 1 ? 'monofásico' : `${c.phases} fases`) : '', c.amps ? `${h(String(c.amps))} A` : ''].filter(Boolean).join(' · ');

export function specsHtml(s, { photos = true } = {}) {
  if (!s) return '';
  const rows = [
    ['Equipo', s.name],
    ['Fabricante', s.maker],
    ['Modelo', s.model],
    ['N.º de serie', s.serial],
    ['Fabricado', s.date],
    ['Potencia', power(s)],
    ['Alimentación', supply(s)],
    ['Capacidad de referencia', s.capacityKgH ? `${f(s.capacityKgH, 0)} kg/h` : 'no indicada en la placa'],
    ['Medidas de catálogo', s.size]
  ].filter((r) => r[1]);
  return `<div class="specs">
    <table class="tbl small"><tbody>${rows.map(([k, v]) => `<tr><td class="muted">${h(k)}</td><td>${k === 'Potencia' || k === 'Alimentación' ? v : h(String(v))}</td></tr>`).join('')}</tbody></table>
    ${s.capacityNote ? `<p class="small muted">${h(s.capacityNote)}</p>` : ''}
    ${s.components?.length ? `<b class="small">Motores y partes</b><ul class="small">${s.components.map((c) => `<li><b>${h(c.name)}</b>${c.count > 1 ? ` ×${c.count}` : ''}${c.model ? ` — ${h(c.model)}` : ''}${power(c) || supply(c) ? `<br/><span class="muted">${[power(c), supply(c), c.rpm ? `${f(c.rpm, 0)} rpm` : ''].filter(Boolean).join(' · ')}</span>` : ''}${c.extra ? `<br/><span class="muted">${h(c.extra)}</span>` : ''}</li>`).join('')}</ul>` : ''}
    ${photos && s.photos?.length ? `<div class="row wrap">${s.photos.map((n) => `<button class="chip-btn" data-pn="${n}">📷 Placa ${n}</button>`).join('')}</div>` : ''}
  </div>`;
}
