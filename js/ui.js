// Utilidades de interfaz.
import { Figura, prepara, dibuja, tiempoClave } from './figura.js';
import { ANIM } from './poses.js';
import { POR_ID } from './ejercicios.js';
import { nativo } from './nativo.js';

export const $ = (s, r = document) => r.querySelector(s);
export const $$ = (s, r = document) => [...r.querySelectorAll(s)];

const T = (d) => `<svg viewBox="0 0 24 24" aria-hidden="true">${d}</svg>`;
export const ICONO = {
  hoy: T('<path d="M13 3 5 13.5h6L10 21l8.5-11H12z"/>'),
  ejercicios: T('<circle cx="19" cy="8.2" r="2"/><path d="M2.5 17.5 16 10.5M15 11l1 7M9 14l-1 3.5M2 19.5h20"/>'),
  salir: T('<circle cx="6" cy="18.5" r="2"/><circle cx="18" cy="5.5" r="2"/><path d="M8 18.5h7a3.5 3.5 0 0 0 0-7H9a3 3 0 0 1 0-6h7"/>'),
  comida: T('<path d="M3 11h18a9 9 0 0 1-6 8.5V21H9v-1.500A9 9 0 0 1 3 11zM8 8c0-2 2-2 2-4M13 8c0-2 2-2 2-4"/>'),
  progreso: T('<path d="M4 20V11M10 20V5M16 20v-7M21.500 20h-19"/>'),
  perfil: T('<circle cx="12" cy="8" r="3.600"/><path d="M4.500 20.500c.8-4 3.700-6 7.500-6s6.700 2 7.500 6"/>'),
  play: T('<path class="r" d="M7 4.500v15l12.500-7.500z"/>'), pausa: T('<path class="r" d="M6.500 4.500h4v15h-4zM13.500 4.500h4v15h-4z"/>'),
  sig: T('<path class="r" d="M5 5v14l10-7zM16.500 5h3v14h-3z"/>'), ant: T('<path class="r" d="M19 5v14L9 12zM4.500 5h3v14h-3z"/>'),
  voz: T('<path d="M4 9.500v5h3.500L12 18.500v-13L7.500 9.500zM15.500 9a4.200 4.200 0 0 1 0 6M18 6.500a8 8 0 0 1 0 11"/>'), mudo: T('<path d="M4 9.500v5h3.500L12 18.500v-13L7.500 9.500zM16 9.500l5 5M21 9.500l-5 5"/>'),
  giro: T('<path d="M20 12a8 4 0 1 1-4-3.500M16 5v3.500h-3.500"/>'), cerrar: T('<path d="m6 6 12 12M18 6 6 18"/>'), cambia: T('<path d="M4 9h13l-3.500-3.500M20 15H7l3.500 3.500"/>'),
  ok: T('<path d="m5 12.500 4.500 4.500L19 7.500"/>'), atras: T('<path d="M15 5l-7 7 7 7"/>'), delante: T('<path d="m9 5 7 7-7 7"/>'), basura: T('<path d="M5 7h14M10 7V4.500h4V7M7 7l1 13h8l1-13"/>'),
  candado: T('<path d="M6 11h12v9H6zM8.500 11V8a3.500 3.500 0 0 1 7 0v3"/>'), info: T('<circle cx="12" cy="12" r="8.500"/><path d="M12 11v5M12 8v.1"/>'), mas: T('<path d="M12 5v14M5 12h14"/>'),
};

// ---- figuras ----
export const animacion = (id) => ANIM[id];
export function figura(canvas, id, op = {}) { return new Figura(canvas, op.anim ?? ANIM[id], { musculos: op.anim ? [] : POR_ID[id].m, ...op }); }

// Miniaturas: un solo cuadro, dibujado cuando entra en pantalla y reutilizado.
const listas = new Map();
function pintaMini(cv) {
  const id = cv.dataset.mini, w = 176, h = 132, k = `${id}`;
  if (!listas.has(k)) {
    const o = document.createElement('canvas'); o.width = w; o.height = h; const pr = prepara(ANIM[id]);
    dibuja(o.getContext('2d'), w, h, pr, tiempoClave(pr), pr.cam[0], pr.cam[1], POR_ID[id].m); listas.set(k, o);
  }
  cv.width = w; cv.height = h; cv.getContext('2d').drawImage(listas.get(k), 0, 0);
}
const ojo = new IntersectionObserver((es) => es.forEach((e) => { if (e.isIntersecting) { ojo.unobserve(e.target); pintaMini(e.target); } }), { rootMargin: '200px' });
export const minis = (r) => $$('canvas[data-mini]', r).forEach((c) => ojo.observe(c));
export const mini = (id) => `<canvas class="mini" data-mini="${id}" aria-hidden="true"></canvas>`;

// ---- hoja (diálogo) ----
export function hoja(html, { clase = '', alCerrar } = {}) {
  const d = document.createElement('dialog'); d.className = `hoja ${clase}`;
  d.innerHTML = `<button class="icono cierra" aria-label="Cerrar">${ICONO.cerrar}</button><div class="cuerpo">${html}</div>`;
  document.body.append(d);
  const cierra = () => d.close();
  d.addEventListener('close', () => { alCerrar?.(); d.remove(); });
  d.addEventListener('click', (e) => { if (e.target === d || e.target.closest('.cierra')) cierra(); });
  d.showModal(); d.querySelector('.cuerpo').scrollTop = 0; return d;
}
export function confirma(titulo, texto, si, no = 'Cancelar') {
  return new Promise((ok) => {
    let r = false;
    const d = hoja(`<h2>${titulo}</h2><p>${texto}</p><div class="fila"><button class="btn" data-si>${si}</button><button class="btn sec" data-no>${no}</button></div>`, { clase: 'chica', alCerrar: () => ok(r) });
    $('[data-si]', d).onclick = () => { r = true; d.close(); }; $('[data-no]', d).onclick = () => d.close();
  });
}
let tt;
export function aviso(txt) {
  let a = $('#aviso'); if (!a) { a = document.createElement('div'); a.id = 'aviso'; a.role = 'status'; document.body.append(a); }
  // Un <dialog> modal tapa todo lo demás: el aviso va dentro del que esté abierto.
  ($$('dialog[open]').pop() ?? document.body).append(a); a.textContent = txt; a.classList.add('ve'); clearTimeout(tt); tt = setTimeout(() => a.classList.remove('ve'), 3200);
}

export const chips = (nombre, ops, sel, tipo = 'checkbox') => `<div class="chips" role="group">${Object.entries(ops).map(([k, v]) => `<label class="chip"><input type="${tipo}" name="${nombre}" value="${k}" id="${nombre}-${k}" ${(Array.isArray(sel) ? sel.map(String).includes(k) : String(sel) === k) ? 'checked' : ''}><span>${v.n ?? v}</span></label>`).join('')}</div>`;

// ---- pantalla encendida, sonido y voz ----
let lock = null, quiere = false;
export async function despierta(si) {
  if (nativo) { nativo.pantalla(si); return si; }
  quiere = si;
  try { if (si && !lock && document.visibilityState === 'visible') { lock = await navigator.wakeLock.request('screen'); lock.addEventListener('release', () => { lock = null; }); } else if (!si && lock) { await lock.release(); lock = null; } } catch { lock = null; }
  return !!lock;
}
document.addEventListener('visibilitychange', () => { if (quiere && document.visibilityState === 'visible') despierta(true); });

let ac;
export function preparaAudio() { try { ac ??= new (window.AudioContext || window.webkitAudioContext)(); ac.resume(); } catch { ac = null; } }
export function pita(f = 880, dur = 0.12, vol = 0.18) {
  if (!ac || ac.state !== 'running') return;
  const o = ac.createOscillator(), g = ac.createGain(), t = ac.currentTime; o.frequency.value = f; o.type = 'triangle';
  g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(vol, t + 0.01); g.gain.exponentialRampToValueAtTime(0.001, t + dur); o.connect(g).connect(ac.destination); o.start(t); o.stop(t + dur + 0.02);
}
export function di(txt) {
  if (nativo) return nativo.di(txt);
  try { const s = window.speechSynthesis; if (!s) return; s.cancel(); const u = new SpeechSynthesisUtterance(txt); const v = s.getVoices().filter((x) => x.lang.toLowerCase().startsWith('es')); u.voice = v.find((x) => x.localService) ?? v[0] ?? null; u.lang = u.voice?.lang ?? 'es-ES'; u.rate = 1.03; s.speak(u); } catch { /* sin voz */ }
}
export const calla = () => { if (nativo) return nativo.calla(); try { window.speechSynthesis?.cancel(); } catch { /* sin voz */ } };
export const descarga = (nombre, txt, tipo) => { if (nativo) return nativo.guarda(nombre, tipo, txt); const a = document.createElement('a'); a.href = URL.createObjectURL(new Blob([txt], { type: tipo })); a.download = nombre; document.body.append(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 5000); };
export const enMarco = (() => { try { return window.self !== window.top; } catch { return true; } })();
