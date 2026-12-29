// Arranque y navegación.
import { D, guarda, persiste } from './store.js';
import { $, $$, ICONO, aviso, enMarco } from './ui.js';
import { hoy } from './vistas/hoy.js';
import { ejercicios, ficha } from './vistas/ejercicios.js';
import { salir, reanuda } from './vistas/salir.js';
import { comida } from './vistas/comida.js';
import { progreso, registraPeso } from './vistas/progreso.js';
import { perfil, bienvenida } from './vistas/perfil.js';
import { nativo } from './nativo.js';

const VISTAS = { hoy: ['Hoy', hoy], ejercicios: ['Ejercicios', ejercicios], salir: ['Salir', salir], comida: ['Comida', comida], progreso: ['Progreso', progreso], perfil: ['Perfil', perfil] };
const raiz = $('#vista');
$('#nav').innerHTML = Object.entries(VISTAS).map(([k, [n]]) => `<a href="#${k}" data-v="${k}">${ICONO[k]}<span>${n}</span></a>`).join('');
$('#cab-perfil').insertAdjacentHTML('beforeend', ICONO.perfil);
const cual = () => { const v = location.hash.slice(1); return VISTAS[v] ? v : 'hoy'; };

function pinta(nueva) {
  const listo = !!D.perfil; document.body.classList.toggle('sin-perfil', !listo); raiz.className = ''; raiz.onclick = null;
  if (!listo) { bienvenida(raiz, () => { registraPeso(D.perfil.pesoKg); if (D.perfil.ejemplo) D.pesos = []; guarda(); if (cual() === 'hoy' && location.hash) pinta(true); else location.hash = 'hoy'; if (!persiste) aviso('Este navegador no guarda datos: se perderán al cerrar.'); }); return; }
  const v = cual(); raiz.className = `v-${v}`;
  $$('#nav a, #cab-perfil').forEach((a) => { if (a.hash === `#${v}`) a.setAttribute('aria-current', 'page'); else a.removeAttribute('aria-current'); });
  const y = scrollY, foco = document.activeElement?.id;
  if (v === 'perfil') perfil(raiz, (np) => { if (np || !D.pesos.length) registraPeso(D.perfil.pesoKg); guarda(); pinta(true); }); else VISTAS[v][1](raiz, () => pinta());
  if (v === 'ejercicios') raiz.onclick = (e) => { const b = e.target.closest('[data-ej]'); if (b) ficha(b.dataset.ej); };
  if (nueva) { scrollTo(0, 0); } else { scrollTo(0, y); if (foco && raiz.contains(document.getElementById(foco))) document.getElementById(foco).focus({ preventScroll: true }); }
}
addEventListener('hashchange', () => { $$('dialog[open]:not(.sesion)').forEach((d) => d.close()); pinta(true); if (D.perfil) raiz.focus({ preventScroll: true }); });
pinta(true);
// Al volver otro día, la pantalla de hoy se pone al día sola.
let dia = new Date().toDateString();
document.addEventListener('visibilitychange', () => { const h = new Date().toDateString(); if (document.visibilityState === 'visible' && h !== dia && !$('dialog[open]')) { dia = h; pinta(); } });

if (nativo) {
  // Botón o gesto de atrás: cierra lo que esté abierto, luego vuelve a Hoy y por último sale.
  window.alAtras = () => {
    const d = $$('dialog[open]').pop(); if (d) { if (d.dispatchEvent(new Event('cancel', { cancelable: true }))) d.close(); return true; }
    if (D.perfil && cual() !== 'hoy') { location.hash = 'hoy'; return true; } return false;
  };
  // Si Android cerró la interfaz pero la salida sigue midiendo, se retoma donde iba.
  if (nativo.activa()) { if (D.perfil) reanuda(() => pinta()); else nativo.termina(); }
}
if ('serviceWorker' in navigator && !nativo && !enMarco && (location.protocol === 'https:' || location.hostname === 'localhost')) navigator.serviceWorker.register('sw.js').catch(() => {});
