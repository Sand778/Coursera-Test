// Sesión guiada: demostración, tiempo, voz y sonidos.
import { D, guarda } from './store.js';
import { POR_ID, porMitades } from './ejercicios.js';
import { kcalPaso } from './rutina.js';
import { reloj, num, fechaISO } from './cuerpo.js';
import { $, $$, ICONO, figura, animacion, confirma, despierta, preparaAudio, pita, di, calla } from './ui.js';
import { dosis } from './vistas/hoy.js';
import { ficha } from './vistas/ejercicios.js';

export function entrena(plan, alTerminar) {
  preparaAudio(); despierta(true);
  const pasos = [{ t: 'descanso', seg: 10, b: 0, ini: true }]; plan.bloques.forEach((b, i) => b.pasos.forEach((x) => pasos.push({ ...x, b: i })));
  const kg = D.perfil.pesoKg;
  let i = -1, queda = 0, corre = true, antes = performance.now(), kcal = 0, activo = 0, fig, wod = null, fin = false, ult = null, hechos = 0;

  const d = document.createElement('dialog'); d.className = 'sesion'; d.setAttribute('aria-label', 'Entrenamiento');
  d.innerHTML = `<header><button class="icono" id="s-sale" aria-label="Terminar">${ICONO.cerrar}</button><p id="s-bloque"></p><button class="icono" id="s-voz"></button></header>
    <div class="avance" aria-hidden="true">${plan.bloques.map((b) => `<i style="flex:${b.pasos.reduce((s, x) => s + x.seg, 0)}"><b></b></i>`).join('')}</div>
    <div class="s-fig"><canvas id="s-cv"></canvas></div>
    <div class="s-txt"><p id="s-est"></p><h1 id="s-n"></h1><p id="s-dosis"></p><div id="s-lista"></div></div>
    <div class="s-pie"><p id="s-reloj" role="timer"></p><div class="s-ctl"><button class="icono" id="s-ant" aria-label="Anterior">${ICONO.ant}</button><button class="icono principal" id="s-play"></button><button class="icono" id="s-sig" aria-label="Siguiente">${ICONO.sig}</button></div><button class="btn mini-b" id="s-como">¿Cómo se hace?</button></div>`;
  document.body.append(d); d.showModal();
  const q = (s) => $(s, d);
  const habla = (t) => { if (D.op.voz) di(t); }, suena = (...a) => { if (D.op.sonido) pita(...a); };
  const pintaVoz = () => { const on = D.op.voz || D.op.sonido; q('#s-voz').innerHTML = on ? ICONO.voz : ICONO.mudo; q('#s-voz').setAttribute('aria-label', on ? 'Silenciar' : 'Activar sonido'); };
  const pintaPlay = () => { q('#s-play').innerHTML = corre ? ICONO.pausa : ICONO.play; q('#s-play').setAttribute('aria-label', corre ? 'Pausar' : 'Seguir'); d.classList.toggle('quieta', !corre); };
  const muestra = (id) => { if (ult === id) return; ult = id; const e = POR_ID[id]; q('#s-cv').setAttribute('aria-label', `Demostración de ${e.n}`); if (!fig) fig = figura(q('#s-cv'), id); else fig.pon(animacion(id), e.m); };
  const sigue = (k) => { for (let j = k + 1; j < pasos.length; j++) if (pasos[j].id || pasos[j].lista) return pasos[j]; return null; };

  function va(k) {
    if (k >= pasos.length) return termina();
    i = Math.max(0, k); const x = pasos[i], b = plan.bloques[x.b]; queda = x.seg; wod = null; let muestraId;
    q('#s-lista').innerHTML = ''; d.dataset.t = x.t;
    if (x.t === 'descanso') {
      const s = sigue(i), id = s ? s.id ?? s.lista[0].id : null, corto = x.seg <= 10 && !x.ini; muestraId = id;
      const nb = s && s.b !== x.b ? plan.bloques[s.b] : null;
      q('#s-est').textContent = x.ini ? 'Prepárate' : corto ? 'Cambio' : 'Descansa'; q('#s-n').textContent = s ? (s.lista ? plan.bloques[s.b].n : POR_ID[id].n) : 'Último descanso';
      q('#s-dosis').textContent = s ? (s.lista ? plan.bloques[s.b].d : `Sigue: ${dosis(s)}`) : '';
      const igual = pasos[i - 1]?.id === id; if (s && !(corto && igual)) habla(`${x.ini ? 'Empezamos con' : corto ? '' : 'Descansa. Sigue'} ${nb ? `${nb.n}. ` : ''}${POR_ID[id].n}${s.reps && !corto ? `, ${s.reps} repeticiones${POR_ID[id].lado ? ' por lado' : ''}` : ''}`);
    } else if (x.lista) {
      wod = { r: 0, j: 0 }; muestraId = x.lista[0].id; q('#s-est').textContent = b.n; pintaWod(x); suena(1175, 0.35);
      habla(`Vamos. ${x.lista.map((y) => `${x.rondas ? x.rondas[0] : y.reps} ${POR_ID[y.id].n}`).join('. ')}`);
    } else {
      const e = POR_ID[x.id]; muestraId = x.id; q('#s-est').textContent = [b.n, x.serie].filter(Boolean).join(', '); q('#s-n').textContent = e.n; q('#s-dosis').textContent = dosis(x); suena(1175, 0.3);
      if (pasos[i - 1]?.t !== 'descanso') habla(`${e.n}${x.reps ? `, ${x.reps} repeticiones` : ''}`);
    }
    if (muestraId) muestra(muestraId);
    q('#s-bloque').textContent = `${x.ini ? plan.titulo : b.n}`; pinta();
  }
  function pintaWod(x) {
    const y = x.lista[wod.j], n = x.rondas ? x.rondas[wod.r] : y.reps, e = POR_ID[y.id];
    q('#s-n').textContent = e.n; q('#s-dosis').textContent = `${n} repeticiones${e.lado ? ' por lado' : ''}`; muestra(y.id);
    q('#s-lista').innerHTML = `<ol class="wod">${x.lista.map((z, j) => `<li class="${j === wod.j ? 'ahora' : j < wod.j ? 'hecho' : ''}">${x.rondas ? x.rondas[wod.r] : z.reps} ${POR_ID[z.id].n}</li>`).join('')}</ol><button class="btn grande" id="s-hecho">Hecho, siguiente</button><p class="ronda">${x.rondas ? `Tanda ${wod.r + 1} de ${x.rondas.length}` : `Rondas completas: <b>${wod.r}</b>`}</p>`;
    q('#s-hecho').onclick = () => { suena(990, 0.1); if (++wod.j >= x.lista.length) { wod.j = 0; wod.r++; hechos = Math.max(hechos, wod.r); if (x.rondas && wod.r >= x.rondas.length) { habla('¡Terminaste!'); return va(i + 1); } habla(x.rondas ? `Tanda de ${x.rondas[wod.r]}` : `Ronda ${wod.r + 1}`); } pintaWod(x); };
  }
  function pinta() {
    const x = pasos[i]; q('#s-reloj').textContent = reloj(Math.ceil(queda));
    const hecho = pasos.slice(0, i).reduce((s, y) => (y.b === x.b && !y.ini ? s + y.seg : s), 0) + (x.ini ? 0 : x.seg - queda);
    $$('.avance i', d).forEach((s, k) => { s.firstChild.style.width = `${k < x.b ? 100 : k > x.b ? 0 : Math.min(100, (hecho / plan.bloques[k].pasos.reduce((a, y) => a + y.seg, 0)) * 100)}%`; });
  }
  const bucle = setInterval(() => {
    const ahora = performance.now(), dt = Math.min(2, (ahora - antes) / 1000); antes = ahora; if (!corre || fin) return;
    const x = pasos[i], c = Math.ceil(queda); queda -= dt; activo += dt; if (!x.ini) kcal += kcalPaso({ ...x, seg: dt }, kg);
    const n = Math.ceil(queda);
    if (n !== c) {
      if (n > 0 && n <= 3) suena(740, 0.09);
      if (x.id && porMitades(POR_ID[x.id]) && !x.reps && !x.max && n === Math.floor(x.seg / 2) && x.seg >= 24) { suena(990, 0.2); habla('Cambia de lado'); q('#s-dosis').textContent = 'Cambia de lado'; }
      if (x.seg >= 300 && [60].includes(n)) habla('Queda un minuto');
    }
    if (queda <= 0) va(i + 1); else pinta();
  }, 100);
  const oculta = () => { if (document.visibilityState === 'hidden' && corre && !fin) { corre = false; pintaPlay(); calla(); } }; document.addEventListener('visibilitychange', oculta);

  function limpia() { clearInterval(bucle); document.removeEventListener('visibilitychange', oculta); fig?.fin(); calla(); despierta(false); }
  function termina(completa = true) {
    fin = true; limpia(); suena(1320, 0.5);
    const reg = { tipo: 'rutina', fecha: fechaISO(), t: Date.now(), titulo: plan.titulo, turno: plan.turno, seg: Math.round(activo), kcal: Math.round(kcal), sens: null, completa };
    if (activo > 45) { D.historial.push(reg); guarda(); }
    if (completa) habla('Rutina terminada. Buen trabajo.');
    d.className = 'sesion final';
    d.innerHTML = `<div class="fin"><canvas id="f-cv" aria-hidden="true"></canvas><h1>${completa ? 'Rutina terminada' : 'Guardado hasta aquí'}</h1><p class="datos"><b>${reloj(activo)}</b> de trabajo <b>≈ ${num(kcal)} kcal</b>${hechos ? ` <b>${hechos} ${hechos === 1 ? 'ronda' : 'rondas'}</b>` : ''}</p>
      ${activo > 45 ? '<p>¿Cómo la sentiste? Con esto ajustamos las repeticiones de las próximas.</p><div class="fila"><button class="btn sec" data-s="facil">Fácil</button><button class="btn sec" data-s="bien">Justa</button><button class="btn sec" data-s="duro">Muy dura</button></div>' : ''}<button class="btn grande" id="f-ok">Volver al inicio</button></div>`;
    const g = figura($('#f-cv', d), 'jumpingJacks');
    $$('[data-s]', d).forEach((b) => { b.onclick = () => { const p = D.perfil, antesS = reg.sens; const v = { facil: 0.07, bien: 0, duro: -0.09 }; p.ajuste = Math.max(0.6, Math.min(1.6, p.ajuste + v[b.dataset.s] - (v[antesS] ?? 0))); reg.sens = b.dataset.s; guarda(); $$('[data-s]', d).forEach((x) => x.setAttribute('aria-pressed', x === b)); }; });
    $('#f-ok', d).onclick = () => { g.fin(); d.close(); };
    $('#f-ok', d).focus();
  }
  d.addEventListener('close', () => { if (!fin) { fin = true; limpia(); } d.remove(); alTerminar?.(); });
  const pausa = (v) => { corre = v ?? !corre; if (!corre) calla(); pintaPlay(); };
  const sale = async () => { if (fin) return d.close(); const c = corre; pausa(false); if (await confirma('¿Terminar la rutina?', activo > 45 ? 'Guardamos el tiempo y las calorías que llevas.' : 'Todavía no hay nada que guardar.', 'Terminar', 'Seguir entrenando')) { if (activo > 45) termina(false); else d.close(); } else if (c) pausa(true); };
  d.addEventListener('cancel', (e) => { e.preventDefault(); sale(); });
  q('#s-sale').onclick = sale; q('#s-play').onclick = () => { preparaAudio(); pausa(); };
  q('#s-sig').onclick = () => va(i + 1); q('#s-ant').onclick = () => { if (pasos[i].seg - queda > 4 || i === 0) return va(i); let k = i - 1; while (k > 0 && pasos[k].t === 'descanso') k--; va(k); };
  q('#s-voz').onclick = () => { const on = !(D.op.voz || D.op.sonido); D.op.voz = D.op.sonido = on; if (!on) calla(); guarda(); pintaVoz(); };
  q('#s-como').onclick = () => { const c = corre, f = fig.activo; pausa(false); fig.activo = false; const h = ficha(ult); h.addEventListener('close', () => { fig.activo = f; if (c && !fin) pausa(true); }); };
  pintaVoz(); pintaPlay(); va(0); q('#s-play').focus();
}
