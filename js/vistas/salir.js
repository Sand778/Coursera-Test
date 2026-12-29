// Actividad al aire libre: GPS, pasos, velocidad, inclinación y calorías en vivo.
import { D, guarda, guardaSalida } from '../store.js';
import { ACTIVIDADES, ritmoTexto } from '../energia.js';
import { Recorrido, Podometro, gpx, simulador } from '../recorrido.js';
import { ANIM_SALIDA } from '../poses.js';
import { num, reloj, fechaISO, fechaCorta } from '../cuerpo.js';
import { $, $$, ICONO, figura, hoja, confirma, aviso, despierta, preparaAudio, pita, di, descarga, enMarco } from '../ui.js';
import { trazo, linea } from '../graficas.js';

let act = 'caminar', meta = { t: 'libre', v: 0 };
const METAS = { libre: ['Sin meta', []], dist: ['Distancia', [1, 2, 3, 5, 10, 20, 40], 'km'], seg: ['Tiempo', [10, 20, 30, 45, 60, 90], 'min'], kcal: ['Calorías', [100, 200, 300, 400, 500], 'kcal'] };
const km = (m, d = 2) => num(m / 1000, d);
const ritmo = (v) => (v > 0.4 ? reloj(1000 / v) : '–');
const pct = (i) => (i === null ? '–' : `${i > 0 ? '+' : ''}${num(i * 100)} %`);
export const enCurso = () => !!viva;
let viva = null;

export function salir(raiz, refresca) {
  const A = ACTIVIDADES[act];
  raiz.innerHTML = `<section class="heroe"><div class="escena"><canvas id="demo" aria-label="Figura: ${A.n}"></canvas></div>
    <div class="plan-top"><h1>Salir</h1><p>Mide distancia, velocidad, inclinación, pasos y calorías con los sensores del teléfono.</p>
      <fieldset><legend>Actividad</legend><div class="chips">${Object.entries(ACTIVIDADES).map(([k, a]) => `<label class="chip"><input type="radio" name="act" id="act-${k}" value="${k}" ${k === act ? 'checked' : ''}><span>${a.n}</span></label>`).join('')}</div></fieldset>
      <div class="ajuste"><label>Meta <select id="meta-t">${Object.entries(METAS).map(([k, m]) => `<option value="${k}" ${k === meta.t ? 'selected' : ''}>${m[0]}</option>`).join('')}</select></label>${meta.t === 'libre' ? '' : `<label>${METAS[meta.t][2] === 'km' ? 'Kilómetros' : METAS[meta.t][2] === 'min' ? 'Minutos' : 'Kcal'} <select id="meta-v">${METAS[meta.t][1].map((v) => `<option ${v === meta.v ? 'selected' : ''}>${v}</option>`).join('')}</select></label>`}</div>
      <button class="btn grande" id="ya">${ICONO.play} Empezar</button><button class="enlace" id="sim">Ver un recorrido simulado</button></div></section>
    <section class="grupo"><h2>Antes de salir</h2><div><ul class="lista"><li><b>Deja la pantalla encendida.</b> Una app web no puede usar el GPS con el teléfono bloqueado. Usa el modo bolsillo: apaga la imagen y evita toques.</li><li><b>Acepta los permisos.</b> Ubicación para el recorrido y movimiento para contar pasos.</li><li><b>Tu ruta no sale del teléfono.</b> No usamos mapas de terceros: dibujamos solo el trazado.</li><li>${A.pasos ? 'Las calorías usan tu peso, velocidad e inclinación. Los pasos se cuentan con el acelerómetro; si falla, se estiman con tu altura.' : 'Las calorías usan tu peso, velocidad e inclinación. En esta actividad no contamos pasos.'}</li></ul></div></section>`;
  figura($('#demo', raiz), null, { anim: ANIM_SALIDA[act] });
  $$('[name=act]', raiz).forEach((x) => { x.onchange = () => { act = x.value; refresca(); $(`#act-${act}`)?.focus(); }; });
  $('#meta-t', raiz).onchange = (e) => { const t = e.target.value; meta = { t, v: METAS[t][1][2] ?? 0 }; refresca(); $('#meta-t')?.focus(); };
  if ($('#meta-v', raiz)) $('#meta-v', raiz).onchange = (e) => { meta.v = +e.target.value; };
  $('#ya', raiz).onclick = () => empieza({ refresca }); $('#sim', raiz).onclick = () => empieza({ refresca, sim: true });
}

async function pideMovimiento() {
  if (typeof DeviceMotionEvent === 'undefined') return false;
  try { if (typeof DeviceMotionEvent.requestPermission === 'function') return (await DeviceMotionEvent.requestPermission()) === 'granted'; return true; } catch { return false; }
}

async function empieza({ refresca, sim = false, soloPasos = false }) {
  if (viva) return; preparaAudio(); const A = ACTIVIDADES[act], conPasos = A.pasos && !sim && (await pideMovimiento());
  const r = new Recorrido({ act, kg: D.perfil.pesoKg, alturaCm: D.perfil.alturaCm, modo: soloPasos ? 'pasos' : 'gps' });
  const est = { corre: true, seg: 0, ant: performance.now(), senal: soloPasos || sim ? 'ok' : 'busca', acc: null, km: 0, meta: false, lecturas: 0, guardado: 0 }; viva = est;
  despierta(true);
  const d = document.createElement('dialog'); d.className = 'sesion salida'; d.setAttribute('aria-label', A.n);
  const dato = (id, n) => `<div><b id="${id}">–</b><span>${n}</span></div>`;
  d.innerHTML = `<header><p id="v-est" role="status"></p><button class="btn mini-b" id="v-bol">${ICONO.candado} Bolsillo</button><button class="icono" id="v-voz"></button></header>
    <div class="v-cuerpo"><div class="v-graf"><canvas id="v-cv" aria-label="Trazado del recorrido"></canvas><div class="s-fig" id="v-fig"><canvas id="v-m" aria-hidden="true"></canvas></div><p class="v-ley" id="v-ley" hidden><i class="sube"></i>Sube <i class="llano"></i>Llano <i class="baja"></i>Baja</p></div>
    <div class="v-num"><p class="v-gran"><b id="v-dist">0.00</b> km</p><div class="v-meta" id="v-meta" hidden><i></i></div>
      <div class="v-datos">${dato('v-tiempo', 'Tiempo')}${dato('v-vel', act === 'correr' ? 'Ritmo /km' : 'km/h')}${dato('v-kcal', 'Kcal')}${A.pasos ? dato('v-pasos', 'Pasos') : dato('v-max', 'Máx. km/h')}${dato('v-pend', 'Inclinación')}${dato('v-sub', 'Desnivel +')}</div><p id="v-ritmo"></p></div></div>
    <div class="s-pie"><div class="s-ctl"><button class="btn sec" id="v-fin">Terminar</button><button class="icono principal" id="v-play"></button></div></div>
    <div class="bolsillo" id="bol" hidden><p id="b-dist"></p><p id="b-tiempo"></p><button id="b-sale">Mantén pulsado para volver</button></div>`;
  document.body.append(d); d.showModal(); const q = (s) => $(s, d), fig = figura(q('#v-m'), null, { anim: ANIM_SALIDA[act] });
  const habla = (t) => { if (D.op.voz) di(t); };
  let reloj1, gps, sigue = true, modo, pod, alMover;

  const estado = () => {
    q('#v-est').textContent = sim ? 'Recorrido simulado: no se guarda' : !est.corre ? 'En pausa' : r.modo === 'pasos' ? 'Contando pasos, sin GPS' : est.senal === 'busca' ? (est.acc ? `Señal muy débil (± ${num(est.acc)} m). Sal a cielo abierto.` : 'Buscando señal GPS') : est.senal === 'debil' ? `Señal GPS débil (± ${num(est.acc)} m)` : `GPS listo (± ${num(est.acc)} m)`;
    q('#v-play').innerHTML = est.corre ? ICONO.pausa : ICONO.play; q('#v-play').setAttribute('aria-label', est.corre ? 'Pausar' : 'Seguir'); d.classList.toggle('quieta', !est.corre);
    q('#v-voz').innerHTML = D.op.voz ? ICONO.voz : ICONO.mudo; q('#v-voz').setAttribute('aria-label', D.op.voz ? 'Silenciar voz' : 'Activar voz');
  };
  const pinta = () => {
    const v = r.vel; q('#v-dist').textContent = km(r.dist); q('#v-tiempo').textContent = reloj(est.seg); q('#v-vel').textContent = act === 'correr' ? ritmo(v) : num(v * 3.6, 1); q('#v-kcal').textContent = num(r.kcal);
    if (A.pasos) q('#v-pasos').textContent = num(r.pasos); else q('#v-max').textContent = num(r.velMax * 3.6, 1);
    q('#v-pend').textContent = pct(r.pend); q('#v-sub').textContent = r.alt === null ? '–' : `${num(r.subida)} m`;
    q('#v-ritmo').textContent = est.senal === 'busca' ? '' : `${ritmoTexto(act, v)}${r.pend > 0.03 ? ', cuesta arriba' : r.pend < -0.03 ? ', cuesta abajo' : ''}${r.modo === 'gps' && r.alt === null && r.dist > 200 ? '. Tu teléfono no da altitud: calculo como terreno llano.' : ''}`;
    if (r.puntos.length > 2) { q('#v-fig').hidden = true; q('#v-ley').hidden = r.alt === null; trazo(q('#v-cv'), r.puntos, { vivo: true }); }
    q('#b-dist').textContent = `${km(r.dist)} km`; q('#b-tiempo').textContent = `${reloj(est.seg)}  ·  ${num(r.kcal)} kcal`;
    if (meta.t !== 'libre') { const f = meta.t === 'dist' ? r.dist / 1000 / meta.v : meta.t === 'seg' ? est.seg / 60 / meta.v : r.kcal / meta.v; q('#v-meta').hidden = false; q('#v-meta i').style.width = `${Math.min(100, f * 100)}%`; if (f >= 1 && !est.meta) { est.meta = true; pita(1320, 0.5); habla('¡Meta cumplida!'); aviso('Meta cumplida. Puedes seguir o terminar.'); } }
    if (r.parciales.length > est.km) { est.km = r.parciales.length; const s = r.parciales[est.km - 1]; pita(990, 0.25); habla(`Kilómetro ${est.km}. ${act === 'ciclismo' || act === 'patinar' ? `${num(3600 / s, 1)} kilómetros por hora` : `${Math.floor(s / 60)} minutos ${s % 60 ? `y ${s % 60} segundos` : ''}`}. ${num(r.kcal)} calorías.`); }
  };
  reloj1 = setInterval(() => {
    const a = performance.now(), dt = (a - est.ant) / 1000; est.ant = a; if (!est.corre) return;
    if (est.senal !== 'busca') est.seg += dt; r.reposo(Date.now());
    if (!sim && est.seg - est.guardado > 10) { est.guardado = est.seg; guardaSalida({ tipo: 'salida', fecha: fechaISO(), t: Date.now(), seg: Math.round(est.seg), ...r.resumen() }); }
    pinta();
  }, 1000);

  const para = () => { sigue = false; clearInterval(reloj1); clearInterval(modo); if (gps !== undefined) navigator.geolocation.clearWatch(gps); if (alMover) window.removeEventListener('devicemotion', alMover); fig.fin(); despierta(false); viva = null; };
  const falla = (cod) => {
    para(); d.close(); d.remove();
    const m = hoja(`<h2>${cod === 1 ? 'Sin permiso de ubicación' : 'No hay señal de ubicación'}</h2><p>${enMarco ? 'Esta vista previa bloquea el GPS. Abre la app en su propia página, desde el navegador del teléfono, para medir salidas reales.' : cod === 1 ? 'Permite la ubicación para este sitio en los ajustes del navegador y vuelve a intentarlo.' : 'Revisa que la ubicación del teléfono esté encendida y prueba a cielo abierto.'}</p><div class="fila">${conPasos ? '<button class="btn" id="f-pasos">Seguir solo con pasos</button>' : ''}<button class="btn sec" id="f-sim">Ver un recorrido simulado</button></div>`, { clase: 'chica' });
    if ($('#f-pasos', m)) $('#f-pasos', m).onclick = () => { m.close(); empieza({ refresca, soloPasos: true }); }; $('#f-sim', m).onclick = () => { m.close(); empieza({ refresca, sim: true }); };
  };
  if (sim) { const s = simulador(act, Date.now()); modo = setInterval(() => { if (!est.corre) return; for (let k = 0; k < 2; k++) r.agrega(s()); est.seg += 1.8; }, 200); aviso('Simulación a 10 veces la velocidad real.'); } else if (!soloPasos) {
    if (!navigator.geolocation) return falla(2);
    gps = navigator.geolocation.watchPosition((x) => {
      if (!sigue) return; const c = x.coords; est.acc = c.accuracy; est.senal = c.accuracy <= 35 ? 'ok' : est.lecturas ? 'debil' : 'busca'; if (c.accuracy <= 35) est.lecturas++;
      if (est.corre) r.agrega({ lat: c.latitude, lng: c.longitude, acc: c.accuracy, alt: c.altitude, altAcc: c.altitudeAccuracy, vel: c.speed, t: x.timestamp }); estado();
    }, (e) => { if (!sigue) return; if (e.code === 1 || !est.lecturas) falla(e.code); else { est.senal = 'debil'; estado(); } }, { enableHighAccuracy: true, maximumAge: 0, timeout: 30000 });
  }
  if (conPasos) { pod = new Podometro((n, t) => { if (est.corre) r.paso(n, t); }); alMover = (e) => { const a = e.accelerationIncludingGravity; if (a && a.x !== null) pod.lee(a.x, a.y, a.z, Date.now()); }; window.addEventListener('devicemotion', alMover); }

  const pausa = (v) => { est.corre = v; est.ant = performance.now(); if (!v) r.corta(); estado(); pinta(); };
  q('#v-play').onclick = () => pausa(!est.corre); q('#v-voz').onclick = () => { D.op.voz = !D.op.voz; guarda(); estado(); };
  const fin = async () => {
    const c = est.corre; pausa(false);
    if (!(await confirma('¿Terminar la salida?', sim ? 'Verás el resumen de la simulación.' : 'La guardamos en tu progreso.', 'Terminar', 'Seguir'))) { if (c) pausa(true); return; }
    para(); d.close(); d.remove(); guardaSalida(null);
    const x = { tipo: 'salida', fecha: fechaISO(), t: Date.now(), seg: Math.round(est.seg), ...r.resumen() };
    if (!sim && (x.dist > 30 || x.pasos > 40)) { D.historial.push(x); guarda(); refresca(); } else if (!sim) return aviso('Fue muy corta para guardarla.');
    resumenSalida(x, sim);
  };
  q('#v-fin').onclick = fin; d.addEventListener('cancel', (e) => { e.preventDefault(); if (q('#bol').hidden) fin(); });
  // modo bolsillo: fondo negro y salida con pulsación larga
  let pulso; const bol = q('#bol'), b = q('#b-sale');
  q('#v-bol').onclick = () => { bol.hidden = false; b.focus(); d.requestFullscreen?.().catch(() => {}); };
  const suelta = () => { clearTimeout(pulso); b.classList.remove('va'); }, abre = () => { suelta(); bol.hidden = true; if (document.fullscreenElement) document.exitFullscreen().catch(() => {}); q('#v-bol').focus(); };
  b.onpointerdown = () => { b.classList.add('va'); pulso = setTimeout(abre, 1200); }; b.onpointerup = b.onpointerleave = b.onpointercancel = suelta; b.oncontextmenu = (e) => e.preventDefault(); b.onkeydown = (e) => { if (e.key === 'Enter' && !e.repeat) abre(); };
  // Android puede cerrar el diálogo con el gesto de atrás: si la salida sigue, se vuelve a abrir.
  d.addEventListener('close', () => { if (sigue && d.isConnected) d.showModal(); });
  estado(); pinta();
}

export function resumenSalida(x, sim = false) {
  const A = ACTIVIDADES[x.act], cuesta = x.conAltura && x.puntos.filter((p) => p.a !== null).length > 5;
  const d = hoja(`<div class="escena"><canvas id="r-cv" aria-label="Trazado del recorrido"></canvas>${x.conAltura ? '<p class="v-ley"><i class="sube"></i>Sube <i class="llano"></i>Llano <i class="baja"></i>Baja</p>' : ''}</div>
    <div class="texto"><h2>${A.n}, ${km(x.dist)} km</h2><p class="pista">${sim ? 'Recorrido simulado, no se guardó.' : fechaCorta(x.fecha)}${x.huecos ? ` Hubo ${x.huecos} ${x.huecos === 1 ? 'corte' : 'cortes'} de señal: esos tramos se unieron en línea recta.` : ''}</p>
      <div class="cifras">${[[reloj(x.seg), 'Tiempo total'], [reloj(x.segMov), 'En movimiento'], [num(x.kcal), 'Kcal'], x.pasos === null ? null : [num(x.pasos), x.medidos ? 'Pasos contados' : 'Pasos estimados'], x.act === 'correr' ? [ritmo(x.velMedia), 'Ritmo medio /km'] : [num(x.velMedia * 3.6, 1), 'Media km/h'], [num(x.velMax * 3.6, 1), 'Máxima km/h'], x.conAltura ? [`${num(x.subida)} m`, 'Subida'] : null, x.conAltura ? [`${num(x.bajada)} m`, 'Bajada'] : null].filter(Boolean).map(([a, b]) => `<div><b>${a}</b><span>${b}</span></div>`).join('')}</div>
      ${cuesta ? '<h3>Altitud del recorrido (m)</h3><div class="graf" id="r-alt"></div>' : ''}
      ${x.parciales.length ? `<h3>Tiempo por kilómetro</h3><div class="parciales">${x.parciales.map((s, i) => `<div><span>${i + 1}</span><i style="width:${(Math.min(...x.parciales) / s) * 72}%"></i><b>${reloj(s)}</b></div>`).join('')}</div>` : ''}
      ${!sim && x.o && !enMarco ? '<div class="fila"><button class="btn sec" id="r-gpx">Descargar GPX</button></div>' : ''}</div>`, { clase: 'ficha' });
  requestAnimationFrame(() => {
    if (x.puntos.length) trazo($('#r-cv', d), x.puntos); else { $('#r-cv', d).closest('.escena').remove(); }
    if (cuesta) linea($('#r-alt', d), x.puntos.filter((p) => p.a !== null).map((p, i, l) => ({ x: p.d, y: p.a, t: `${km(p.d)} km: ${num(p.a)} m${p.i === null ? '' : `, ${pct(p.i)}`}`, e: i === 0 || i === l.length - 1 || i === l.length >> 1 ? `${km(p.d, 1)} km` : '' })), { area: true, alto: 130, titulo: `Altitud a lo largo de ${km(x.dist)} kilómetros` });
  });
  $('#r-gpx', d)?.addEventListener('click', () => descarga(`${A.n.toLowerCase()}-${x.fecha}.gpx`, gpx(x), 'application/gpx+xml'));
}
