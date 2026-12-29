// Biblioteca y ficha de cada ejercicio.
import { D } from '../store.js';
import { EJERCICIOS, POR_ID, GRUPOS, NIVELES, MUSCULOS, videoReal } from '../ejercicios.js';
import { peso } from '../cuerpo.js';
import { $, $$, ICONO, figura, animacion, hoja, minis, mini } from '../ui.js';

const plano = (s) => s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
let filtro = { q: '', g: 'todos', nv: 0 };

export function ejercicios(raiz) {
  raiz.innerHTML = `<header class="titulo"><h1>Ejercicios</h1><p>${EJERCICIOS.length} movimientos sin equipo. Toca uno para ver cómo se hace.</p></header>
    <div class="filtros"><label class="buscar"><span class="oculto">Buscar ejercicio</span><input id="buscar" type="search" placeholder="Buscar: lagartija, glúteos, plancha" value=""></label>
      <div class="chips desliza">${[['todos', 'Todos'], ...Object.entries(GRUPOS)].map(([k, n]) => `<label class="chip"><input type="radio" name="g" id="g-${k}" value="${k}" ${filtro.g === k ? 'checked' : ''}><span>${n}</span></label>`).join('')}</div>
      <div class="chips">${[[0, 'Cualquier nivel'], ...Object.entries(NIVELES)].map(([k, n]) => `<label class="chip"><input type="radio" name="nv" id="nv-${k}" value="${k}" ${filtro.nv === +k ? 'checked' : ''}><span>${n}</span></label>`).join('')}</div></div>
    <ul class="rejilla" id="rejilla"></ul>`;
  $('#buscar', raiz).value = filtro.q;
  const pinta = () => {
    const pal = plano(filtro.q).split(/\s+/).filter(Boolean);
    const l = EJERCICIOS.filter((e) => (filtro.g === 'todos' || e.g === filtro.g) && (!filtro.nv || e.nv === filtro.nv) && pal.every((w) => plano(`${e.n} ${e.otro ?? ''} ${GRUPOS[e.g]} ${e.m.map((m) => MUSCULOS[m]).join(' ')}`).includes(w)));
    $('#rejilla', raiz).innerHTML = l.map((e) => `<li><button class="ficha-ej" data-ej="${e.id}">${mini(e.id)}<b>${e.n}</b><span>${e.m.slice(0, 2).map((m) => MUSCULOS[m]).join(', ')}</span><span>${NIVELES[e.nv]}</span></button></li>`).join('') || '<li class="vacio"><p>No hay ejercicios con esos filtros. Prueba con otro nombre o quita un filtro.</p></li>';
    minis(raiz);
  };
  pinta();
  $('#buscar', raiz).oninput = (e) => { filtro.q = e.target.value; pinta(); };
  $$('[name=g]', raiz).forEach((x) => { x.onchange = () => { filtro.g = x.value; pinta(); }; });
  $$('[name=nv]', raiz).forEach((x) => { x.onchange = () => { filtro.nv = +x.value; pinta(); }; });
}

export const controles = `<div class="mandos"><button class="icono" data-fig="pausa" aria-label="Pausar o reanudar la demostración">${ICONO.pausa}</button><button class="btn mini-b" data-fig="lento" aria-pressed="false">Lento</button><button class="btn mini-b" data-fig="giro">${ICONO.giro} Girar</button></div>`;
export function enganchaFig(r, fig) {
  const pon = () => { $('[data-fig=pausa]', r).innerHTML = fig.activo ? ICONO.pausa : ICONO.play; }; pon();
  $('[data-fig=pausa]', r).onclick = () => { fig.alterna(); pon(); };
  $('[data-fig=lento]', r).onclick = (e) => { const l = fig.vel === 1; fig.vel = l ? 0.4 : 1; e.currentTarget.setAttribute('aria-pressed', l); };
  $('[data-fig=giro]', r).onclick = () => { let n = 0; const p = () => { fig.gira(3.75); if (++n < 12) requestAnimationFrame(p); }; p(); };
}

// cambio: función opcional (idNuevo) => void, para sustituirlo en la rutina del día.
export function ficha(id, { dosis = '', cambio } = {}) {
  const d = hoja('<div id="fe"></div>', { clase: 'ficha' }); let fig;
  const pinta = (x) => {
    const e = POR_ID[x], p = D.perfil, orig = x === id;
    const var_ = [['facil', 'Más fácil'], ['dificil', 'Más difícil']].filter(([k]) => e[k]);
    $('#fe', d).innerHTML = `<div class="escena"><canvas id="fig" aria-label="Demostración animada de ${e.n}"></canvas>${controles}</div>
      <div class="texto"><h2>${e.n}</h2><p class="pista">${e.otro ? `También: ${e.otro}. ` : ''}${NIVELES[e.nv]}.</p>${orig && dosis ? `<p class="dosis">${dosis}</p>` : ''}
      <p class="musc">${e.m.map((m, i) => `<span class="${i < 2 ? 'fuerte' : ''}">${MUSCULOS[m]}</span>`).join('')}</p>
      <ol class="instr">${e.pasos.map((s) => `<li>${s}</li>`).join('')}</ol>
      <p class="fallo"><b>Error común.</b> ${e.error}</p>
      ${p && (e.med || e.carga) ? `<div class="para-ti"><b>Con tus medidas</b>${e.med ? `<p>${e.med(p.alturaCm)}</p>` : ''}${e.carga ? `<p>Empujas unos ${peso(p.pesoKg * e.carga, p, 0)}: cerca del ${Math.round(e.carga * 100)} % de tu peso.</p>` : ''}</div>` : ''}
      <div class="fila">${var_.map(([k, t]) => `<button class="btn sec" data-var="${e[k]}">${t}: ${POR_ID[e[k]].n}</button>`).join('')}${!orig && cambio ? '<button class="btn" data-usar>Usar este en mi rutina</button>' : ''}</div>
      <p><a href="${videoReal(e)}" target="_blank" rel="noopener">Ver videos con una persona real en YouTube</a></p></div>`;
    fig?.fin(); fig = figura($('#fig', d), x); enganchaFig(d, fig);
    $$('[data-var]', d).forEach((b) => { b.onclick = () => { pinta(b.dataset.var); $('.cuerpo', d).scrollTop = 0; }; });
    const u = $('[data-usar]', d); if (u) u.onclick = () => { cambio(x); d.close(); };
  };
  pinta(id); d.addEventListener('close', () => fig?.fin()); return d;
}
export { animacion };
