// Pantalla de inicio: la rutina del día, ajustes rápidos y la semana.
import { D, guarda, MINUTOS, salidaGuardada, guardaSalida } from '../store.js';
import { semana, lunesDe, sesionExtra, sustituye, ESTILOS } from '../rutina.js';
import { POR_ID, MUSCULOS, porMitades } from '../ejercicios.js';
import { fechaISO, deISO, DIAS, fechaCorta, num, masDias } from '../cuerpo.js';
import { ACTIVIDADES } from '../energia.js';
import { $, $$, ICONO, figura, animacion, minis, mini, aviso } from '../ui.js';
import { ficha } from './ejercicios.js';
import { entrena } from '../entrenar.js';

let sel = null, turnoSel = null, ultimoHoy = null;
const TURNO = { manana: 'Mañana', tarde: 'Tarde', extra: 'Extra' };

export function dosis(x) {
  const e = POR_ID[x.id], s = x.seg;
  if (x.max) return `${s} s al máximo`;
  if (x.reps) return `${x.reps} repeticiones${e.lado ? ' por lado' : ''}`;
  return porMitades(e) ? `${Math.floor(s / 10) * 5} s por lado` : `${s} s${e.lado ? ' alternando' : ''}`;
}

function resumenBloque(b) {
  const p0 = b.pasos.find((x) => x.lista);
  if (p0) return p0.lista.map((y) => ({ id: y.id, t: p0.rondas ? `${p0.rondas.join(', ')} repeticiones${POR_ID[y.id].lado ? ' por lado' : ''}` : `${y.reps} repeticiones${POR_ID[y.id].lado ? ' por lado' : ''}` }));
  const m = new Map();
  for (const x of b.pasos) if (x.id) { const k = m.get(x.id); if (k) { if (x.serie !== 'práctica lenta') { k.n++; k.x = x; } } else m.set(x.id, { x, n: x.serie === 'práctica lenta' ? 0 : 1 }); }
  return [...m].map(([id, { x, n }]) => ({ id, t: x.emom ? `${dosis(x)} al empezar el minuto` : n > 1 ? `${n} × ${dosis(x)}` : dosis(x) }));
}

export function planDe(fecha) {
  const dias = semana(D.perfil, lunesDe(fecha), D.ajustes), d = dias.find((x) => x.fecha === fecha);
  d.sesiones = d.sesiones.map((s) => sustituye(s, D.ajustes[`${fecha}|${s.turno}`]?.sw, D.perfil));
  return { dias, d };
}

export function hoy(raiz, refresca) {
  const hoyF = fechaISO(); if (ultimoHoy !== hoyF) { sel = null; turnoSel = null; ultimoHoy = hoyF; }
  sel ??= hoyF; const { dias, d } = planDe(sel), p = D.perfil;
  if (!d.sesiones.some((s) => s.turno === turnoSel)) turnoSel = d.sesiones.length > 1 && new Date().getHours() >= 13 && sel === hoyF ? 'tarde' : d.sesiones[0]?.turno ?? null;
  const s = d.sesiones.find((x) => x.turno === turnoSel), hecho = (f, t) => D.historial.some((h) => h.tipo === 'rutina' && h.fecha === f && (!t || h.turno === t));
  const nom = sel === hoyF ? 'Hoy' : sel === masDias(hoyF, 1) ? 'Mañana' : sel === masDias(hoyF, -1) ? 'Ayer' : DIAS[deISO(sel).getDay()].replace(/^./, (c) => c.toUpperCase());
  const rota = s ? s.principales : ['nino', 'gatoVaca', 'mariposa'], pend = salidaGuardada(), clave = `${sel}|${turnoSel}`, aj = D.ajustes[clave] ?? {};

  raiz.innerHTML = `
    ${pend && pend.segMov > 60 ? `<div class="banda"><p><b>La app se cerró durante una salida.</b> ${ACTIVIDADES[pend.act].n}, ${num(pend.dist / 1000, 2)} km.</p><button class="btn" id="rec-si">Guardarla</button><button class="btn sec" id="rec-no">Descartar</button></div>` : ''}
    ${p.ejemplo ? '<div class="banda"><p><b>Estás viendo un perfil de ejemplo.</b> 1.72 m, 74 kg, con pecho, grasa abdominal y elasticidad.</p><a class="btn" href="#perfil">Poner mis datos</a></div>' : ''}
    <section class="heroe">
      <div class="escena"><canvas id="demo" aria-label="Demostración de los ejercicios del día"></canvas><p id="demo-n"></p></div>
      <div class="plan-top"><p class="cuando">${nom}, ${fechaCorta(sel)}</p>
        ${d.sesiones.length > 1 ? `<div class="chips">${d.sesiones.map((x) => `<label class="chip"><input type="radio" name="turno" id="t-${x.turno}" value="${x.turno}" ${x.turno === turnoSel ? 'checked' : ''}><span>${TURNO[x.turno]}</span></label>`).join('')}</div>` : ''}
        ${s ? `<h1>${s.titulo}</h1><p class="datos"><b>${s.mins} min</b><b>≈ ${num(s.kcal)} kcal</b>${s.ligero ? '<b>Día de carga baja</b>' : ''}</p>
          <p class="musc">${s.musculos.map((m, i) => `<span class="${i < 2 ? 'fuerte' : ''}">${MUSCULOS[m]}</span>`).join('')}</p>
          <button class="btn grande" id="empezar">${ICONO.play} ${hecho(sel, s.turno) ? 'Repetir rutina' : 'Empezar'}</button>
          <div class="ajuste"><label>Duración <select id="aj-min">${MINUTOS.map((m) => `<option value="${m}" ${m === s.mins ? 'selected' : ''}>${m === 60 ? '1 hora' : `${m} min`}</option>`).join('')}</select></label>
          <label>Estilo <select id="aj-est">${Object.entries(ESTILOS).map(([k, e]) => `<option value="${k}" ${k === s.estilo ? 'selected' : ''}>${e.n}</option>`).join('')}</select></label>
          <button class="btn sec" id="otra">${ICONO.cambia} Otra rutina</button></div>`
    : `<h1>Día de descanso</h1><p>El músculo crece y se repara hoy, no mientras entrenas. Camina 20 o 30 minutos si te apetece, o haz una sesión corta para soltar el cuerpo.</p><div class="fila"><button class="btn grande" id="extra">${ICONO.play} Movilidad, 10 min</button><a class="btn sec" href="#salir">Salir a caminar</a></div>`}
      </div>
    </section>
    <nav class="semana" aria-label="Semana">${dias.map((x) => `<button data-dia="${x.fecha}" class="${x.fecha === sel ? 'sel' : ''} ${x.sesiones.length ? '' : 'libre'}" ${x.fecha === sel ? 'aria-current="date"' : ''}><span>${DIAS[deISO(x.fecha).getDay()].slice(0, 3)} ${deISO(x.fecha).getDate()}</span><b>${x.sesiones[0]?.titulo ?? 'Descanso'}</b>${hecho(x.fecha) ? `<i class="listo">${ICONO.ok}<span class="oculto">Hecho</span></i>` : ''}</button>`).join('')}</nav>
    ${s ? `<div class="bloques">${s.bloques.map((b, i) => `<section class="bloque"><header><h2>${b.n}</h2><span>${Math.round(b.pasos.reduce((t, x) => t + x.seg, 0) / 60)} min</span><p>${b.d}</p></header><ul>${resumenBloque(b).map((x) => `<li><button class="linea" data-ej="${x.id}" data-dosis="${x.t}" data-b="${i}">${mini(x.id)}<span><b>${POR_ID[x.id].n}</b>${x.t}</span></button></li>`).join('')}</ul></section>`).join('')}</div>` : ''}`;

  minis(raiz);
  const fig = figura($('#demo', raiz), rota[0]); let i = 0; const rot = () => { $('#demo-n', raiz).textContent = POR_ID[rota[i]].n; }; rot();
  const tic = setInterval(() => { if (!fig.cv.isConnected) return clearInterval(tic); if (!fig.activo) return; i = (i + 1) % rota.length; fig.pon(animacion(rota[i]), POR_ID[rota[i]].m); rot(); }, 5600);

  const pon = (c) => { D.ajustes[clave] = { ...aj, ...c }; guarda(); refresca(); };
  $$('[name=turno]', raiz).forEach((x) => { x.onchange = () => { turnoSel = x.value; refresca(); }; });
  $$('[data-dia]', raiz).forEach((x) => { x.onclick = () => { sel = x.dataset.dia; refresca(); $('.heroe')?.scrollIntoView({ block: 'start', behavior: 'instant' }); }; });
  if (s) {
    $('#empezar', raiz).onclick = () => entrena(s, refresca);
    $('#aj-min', raiz).onchange = (e) => pon({ mins: +e.target.value, sw: {} });
    $('#aj-est', raiz).onchange = (e) => pon({ estilo: e.target.value, sw: {} });
    $('#otra', raiz).onclick = () => { pon({ sal: (aj.sal ?? 0) + 1, sw: {} }); aviso('Rutina nueva para este día.'); };
    $$('[data-ej]', raiz).forEach((b) => { b.onclick = () => ficha(b.dataset.ej, { dosis: b.dataset.dosis, cambio: (id) => { const sw = { ...(aj.sw ?? {}) }; delete sw[id]; sw[b.dataset.ej] = id; pon({ sw }); aviso(`Ahora harás ${POR_ID[id].n.toLowerCase()}.`); } }); });
  } else $('#extra', raiz).onclick = () => entrena({ ...sesionExtra(p, sel), turno: 'extra', titulo: 'Movilidad de descanso' }, refresca);
  if ($('#rec-si', raiz)) {
    $('#rec-si', raiz).onclick = () => { D.historial.push({ ...pend, tipo: 'salida' }); guardaSalida(null); guarda(); refresca(); aviso('Salida guardada en tu progreso.'); };
    $('#rec-no', raiz).onclick = () => { guardaSalida(null); refresca(); };
  }
}
