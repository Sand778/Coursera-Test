// Bienvenida por pasos y edición completa del perfil.
import { D, guarda, perfilNuevo, limpiaPerfil, LIMITES, MINUTOS, exporta, importa, borraTodo } from '../store.js';
import { OBJETIVOS, LB, imc, rangoImc, ica, pesoRango, num, peso, altura, nutricion, minutosSemana } from '../cuerpo.js';
import { ESTILOS, reparto } from '../rutina.js';
import { DIETAS, ALERGIAS } from '../comida.js';
import { NIVELES } from '../ejercicios.js';
import { $, $$, chips, figura, aviso, confirma, descarga, enMarco, animacion } from '../ui.js';
import { POR_ID } from '../ejercicios.js';
import { nativo } from '../nativo.js';

const DIA = { 1: 'L', 2: 'M', 3: 'X', 4: 'J', 5: 'V', 6: 'S', 0: 'D' }, DIAL = { 1: 'lunes', 2: 'martes', 3: 'miércoles', 4: 'jueves', 5: 'viernes', 6: 'sábado', 0: 'domingo' };
const r1 = (x) => Math.round(x * 10) / 10;

const campo = (id, et, v, u, extra = '') => `<label class="campo" for="${id}"><span>${et}</span><span class="caja"><input id="${id}" name="${id}" inputmode="decimal" autocomplete="off" value="${v}" ${extra}>${u}</span></label>`;
const unidades = (id, ops, sel) => `<select id="${id}" name="${id}" aria-label="Unidad">${ops.map((o) => `<option ${o === sel ? 'selected' : ''}>${o}</option>`).join('')}</select>`;

const SECC = [
  ['Tus medidas', 'Con ellas calculamos tu energía, la carga real de cada ejercicio y las distancias entre manos y pies.', (p) => `
    <div class="campos">
      ${campo('edad', 'Edad', p.edad, '<i>años</i>')}
      <fieldset class="campo"><legend>Sexo biológico</legend>${chips('sexo', { mujer: 'Mujer', hombre: 'Hombre', otro: 'Prefiero no decir' }, p.sexo, 'radio')}</fieldset>
      ${campo('altura', 'Altura', p.uAltura === 'm' ? (p.alturaCm / 100).toFixed(2) : r1(p.alturaCm), unidades('uAltura', ['cm', 'm'], p.uAltura))}
      ${campo('peso', 'Peso', r1(p.uPeso === 'lb' ? p.pesoKg / LB : p.pesoKg), unidades('uPeso', ['kg', 'lb'], p.uPeso))}
      ${campo('cintura', 'Cintura <em>(opcional)</em>', p.cinturaCm || '', '<i>cm</i>', 'placeholder="a la altura del ombligo"')}
    </div><div id="lectura" class="lectura" aria-live="polite"></div>`],
  ['Qué quieres mejorar', 'Elige una o varias. La app reparte el tiempo entre ellas.', (p) => `${chips('objetivos', OBJETIVOS, p.objetivos)}<div id="mezcla" aria-live="polite"></div>`],
  ['Cuándo y cuánto', 'Puedes cambiar cualquier día suelto después.', (p) => `
    <fieldset><legend>¿En qué momento del día?</legend>${chips('turno', { manana: 'Mañana', tarde: 'Tarde', ambos: 'Mañana y tarde' }, p.turno, 'radio')}</fieldset>
    <fieldset data-si="manana"><legend>Minutos por la mañana</legend>${chips('minManana', Object.fromEntries(MINUTOS.map((m) => [m, m === 60 ? '1 hora' : `${m} min`])), p.minManana, 'radio')}</fieldset>
    <fieldset data-si="tarde"><legend>Minutos por la tarde</legend>${chips('minTarde', Object.fromEntries(MINUTOS.map((m) => [m, m === 60 ? '1 hora' : `${m} min`])), p.minTarde, 'radio')}</fieldset>
    <fieldset><legend>Días de entrenamiento</legend><div class="chips dias">${[1, 2, 3, 4, 5, 6, 0].map((d) => `<label class="chip"><input type="checkbox" name="dias" id="dias-${d}" value="${d}" aria-label="${DIAL[d]}" ${p.dias.includes(d) ? 'checked' : ''}><span>${DIA[d]}</span></label>`).join('')}</div></fieldset>
    <fieldset><legend>Estilo</legend><div class="tarjetas">${Object.entries(ESTILOS).map(([k, e]) => `<label class="opcion"><input type="radio" name="estilo" id="estilo-${k}" value="${k}" ${p.estilo === k ? 'checked' : ''}><span><b>${e.n}</b>${e.d}</span></label>`).join('')}</div></fieldset>
    <fieldset><legend>Tu nivel hoy</legend><div class="tarjetas">${[[1, 'Empiezo o llevo tiempo sin entrenar'], [2, 'Hago 10 flexiones y 20 sentadillas seguidas'], [3, 'Hago 25 flexiones y burpees sin problema']].map(([k, t]) => `<label class="opcion"><input type="radio" name="nivel" id="nivel-${k}" value="${k}" ${p.nivel === k ? 'checked' : ''}><span><b>${NIVELES[k]}</b>${t}</span></label>`).join('')}</div></fieldset>`],
  ['Cuidados y comida', 'Quitamos los ejercicios y alimentos que no te convienen.', (p) => `
    <fieldset><legend>¿Tienes molestias o límites?</legend>${chips('limites', LIMITES, p.limites)}</fieldset>
    <label class="opcion aviso-salud"><input type="checkbox" name="alerta" id="alerta" ${p.alerta ? 'checked' : ''}><span><b>Tengo una condición del corazón, presión alta sin controlar, dolor en el pecho, diabetes con medicación, una lesión reciente o estoy embarazada</b>Pide el visto bueno de un médico antes de empezar. Si la marcas, bajamos la intensidad y no recortamos calorías.</span></label>
    <fieldset><legend>¿Cómo comes?</legend>${chips('dieta', DIETAS, p.dieta, 'radio')}</fieldset>
    <fieldset><legend>Alergias o alimentos que evitas</legend>${chips('alergias', ALERGIAS, p.alergias)}</fieldset>`],
];

const aNum = (v) => parseFloat(String(v).replace(',', '.').replace(/[^\d.]/g, ''));
// Lee el formulario. Acepta «1,72», «1.72 m» o «172» aunque la unidad elegida sea otra.
export function interpretaAltura(v, u) { const x = aNum(v); if (!Number.isFinite(x)) return NaN; if (x > 0.9 && x < 2.5) return x * 100; if (x >= 100 && x <= 230) return x; return u === 'm' ? x * 100 : x; }
function leeForm(f, p) {
  const q = { ...p }, uno = (n) => f.elements[n]?.value, varios = (n) => $$(`[name="${n}"]:checked`, f).map((x) => x.value);
  const hay = (n) => !!f.elements[n];
  if (hay('edad')) {
    q.uAltura = uno('uAltura'); q.uPeso = uno('uPeso'); q.edad = Math.round(aNum(uno('edad'))); q.alturaCm = interpretaAltura(uno('altura'), q.uAltura);
    q.pesoKg = aNum(uno('peso')) * (q.uPeso === 'lb' ? LB : 1); q.cinturaCm = aNum(uno('cintura')) || 0; q.sexo = $('[name=sexo]:checked', f)?.value ?? '';
  }
  if (hay('objetivos')) q.objetivos = varios('objetivos');
  if (hay('turno')) { q.turno = uno('turno'); q.minManana = +uno('minManana'); q.minTarde = +uno('minTarde'); q.dias = varios('dias').map(Number); q.estilo = uno('estilo'); q.nivel = +uno('nivel'); }
  if (hay('dieta')) { q.limites = varios('limites'); q.alerta = f.elements.alerta.checked; q.dieta = uno('dieta'); q.alergias = varios('alergias'); }
  return q;
}
function errores(q) {
  const e = {};
  if (!(q.edad >= 14 && q.edad <= 95)) e.edad = q.edad < 14 ? 'Esta app es para mayores de 14 años.' : 'Escribe tu edad en años.';
  if (!(q.alturaCm >= 120 && q.alturaCm <= 220)) e.altura = 'Escribe una altura entre 1.20 y 2.20 m.';
  if (!(q.pesoKg >= 30 && q.pesoKg <= 250)) e.peso = 'Escribe un peso entre 30 y 250 kg (66 a 551 lb).';
  if (q.cinturaCm && !(q.cinturaCm >= 40 && q.cinturaCm <= 200)) e.cintura = 'La cintura va en centímetros, entre 40 y 200.';
  if (!q.sexo) e.sexo = 'Elige una opción: cambia el cálculo de energía.';
  if (!q.objetivos.length) e.objetivos = 'Elige al menos un objetivo.';
  if (!q.dias.length) e.dias = 'Elige al menos un día.';
  return e;
}
const DE = [['edad', 'altura', 'peso', 'cintura', 'sexo'], ['objetivos'], ['dias'], []];

function lectura(q) {
  if (!(q.alturaCm >= 120 && q.alturaCm <= 220 && q.pesoKg >= 30 && q.pesoKg <= 250)) return '';
  const v = imc(q), c = ica(q), [a, b] = pesoRango(q);
  if (q.edad < 18) return `<p>IMC ${num(v, 1)}. En menores de 18 años el IMC se interpreta con tablas por edad, así que aquí no lo clasificamos.</p>`;
  return `<p><b>IMC ${num(v, 1)}</b>, ${rangoImc(v)}. Para ${altura(q.alturaCm, q)}, el rango habitual va de ${peso(a, q, 0)} a ${peso(b, q, 0)}. No distingue músculo de grasa.</p>${c && c > 0.25 && c < 1.2 ? `<p><b>Cintura / altura ${num(c, 2)}</b>. ${c < 0.5 ? 'Está por debajo de 0.5, lo recomendado.' : `Lo recomendado es menos de 0.5: para ti, menos de ${num(q.alturaCm / 2)} cm.`}</p>` : ''}`;
}
function mezcla(o) {
  if (!o.length) return '<p class="pista">Por ejemplo: fuerza y elasticidad, o grasa abdominal y resistencia.</p>';
  const r = reparto(o), n = { f: 'Fuerza', c: 'Cardio', e: 'Elasticidad' }, l = Object.entries(r).filter(([, v]) => v > 0.01);
  return `<div class="mezcla">${l.map(([k, v]) => `<div class="m-${k}" style="flex:${v}"><b>${Math.round(v * 100)} %</b>${n[k]}</div>`).join('')}</div>${o.includes('grasa') ? '<p class="pista">Los abdominales fortalecen, pero no queman la grasa que tienen encima. Tu plan combina fuerza, cardio y comida, que es lo que reduce la cintura.</p>' : ''}`;
}

function engancha(f, alCambiar) {
  const ref = () => {
    const q = leeForm(f, D.borrador ?? D.perfil ?? perfilNuevo());
    if ($('#lectura', f)) $('#lectura', f).innerHTML = lectura(q); if ($('#mezcla', f)) $('#mezcla', f).innerHTML = mezcla(q.objetivos);
    $$('[data-si]', f).forEach((x) => { x.hidden = !(q.turno === 'ambos' || q.turno === x.dataset.si); }); alCambiar?.(q);
  };
  let u = { uAltura: f.elements.uAltura?.value, uPeso: f.elements.uPeso?.value };
  f.addEventListener('change', (e) => {
    // Al cambiar de unidad se convierte el número escrito.
    if (e.target.name === 'uAltura') { const c = interpretaAltura(f.elements.altura.value, u.uAltura); if (c) f.elements.altura.value = e.target.value === 'm' ? (c / 100).toFixed(2) : r1(c); u.uAltura = e.target.value; }
    if (e.target.name === 'uPeso') { const x = aNum(f.elements.peso.value); if (x) f.elements.peso.value = r1(e.target.value === 'lb' ? x / LB : x * LB); u.uPeso = e.target.value; }
    ref();
  });
  f.addEventListener('input', (e) => { if (e.target.type !== 'radio' && e.target.type !== 'checkbox') ref(); });
  ref();
}
function pintaErrores(f, e, cuales) {
  $$('.error', f).forEach((x) => x.remove()); let primero;
  for (const k of cuales) if (e[k]) { const c = f.elements[k]; const n = c?.closest ? c : c?.[0] ?? $(`[name=${k}]`, f); const caja = n.closest('.campo, fieldset, .chips'); const p = document.createElement('p'); p.className = 'error'; p.id = `err-${k}`; p.role = 'alert'; p.textContent = e[k]; caja.append(p); primero ??= n; }
  primero?.focus(); return !primero;
}

const MUESTRA = ['flexion', 'sentadilla', 'pajaroPerro', 'mejorEstiramiento', 'escaladores'];
export function bienvenida(raiz, listo) {
  D.borrador ??= perfilNuevo(); let paso = 0;
  raiz.innerHTML = `<div class="bienvenida"><section class="escena"><h1>Entrena en casa con tu propio peso</h1><canvas id="demo" aria-label="Figura que demuestra un ejercicio"></canvas><p id="demo-n"></p></section>
    <section class="alta"><form novalidate id="alta"><ol class="pasos">${SECC.map(() => '<li></li>').join('')}</ol><div id="seccion"></div><div class="fila pie"><button type="button" class="btn sec" id="volver">Atrás</button><button class="btn" id="seguir">Seguir</button></div></form><button class="enlace" id="ejemplo">Explorar con un perfil de ejemplo</button><p class="pista">Tus datos se guardan solo en este dispositivo.</p></section></div>`;
  const f = $('#alta', raiz), fig = figura($('#demo', raiz), MUESTRA[0]); let i = 0;
  const rot = () => { $('#demo-n', raiz).textContent = POR_ID[MUESTRA[i]].n; }; rot();
  const reloj = setInterval(() => { if (!raiz.contains(fig.cv)) return clearInterval(reloj); if (!fig.activo) return; i = (i + 1) % MUESTRA.length; fig.pon(animacion(MUESTRA[i]), POR_ID[MUESTRA[i]].m); rot(); }, 5200);
  const pinta = (foco) => {
    const [t, d, h] = SECC[paso]; $('#seccion', raiz).innerHTML = `<h2 tabindex="-1">${t}</h2><p class="pista">${d}</p>${h(D.borrador)}`;
    $$('.pasos li', raiz).forEach((x, k) => { x.className = k < paso ? 'hecho' : k === paso ? 'ahora' : ''; });
    $('#volver', raiz).hidden = paso === 0; $('#seguir', raiz).textContent = paso === 3 ? 'Crear mi plan' : 'Seguir';
    if (foco) { $('#seccion h2', raiz).focus({ preventScroll: true }); $('.alta', raiz).scrollIntoView({ block: 'start' }); }
  };
  pinta(); engancha(f, (q) => { D.borrador = q; guarda(); });
  const ref = () => f.dispatchEvent(new Event('change'));
  $('#volver', raiz).onclick = () => { paso--; pinta(true); ref(); };
  f.onsubmit = (e) => {
    e.preventDefault(); D.borrador = leeForm(f, D.borrador); if (!pintaErrores(f, errores(D.borrador), DE[paso])) return;
    if (paso < 3) { paso++; pinta(true); ref(); return; }
    D.perfil = limpiaPerfil(D.borrador); D.borrador = null; guarda(); listo();
  };
  $('#ejemplo', raiz).onclick = () => { D.perfil = limpiaPerfil({ ...perfilNuevo(), sexo: 'otro', alturaCm: 172, pesoKg: 74, cinturaCm: 88, nivel: 2, objetivos: ['pecho', 'grasa', 'elasticidad'], ejemplo: true }); D.borrador = null; guarda(); listo(); };
}

let instalar = null;
window.addEventListener('beforeinstallprompt', (e) => { e.preventDefault(); instalar = e; const b = $('#instalar'); if (b) b.hidden = false; });

export function perfil(raiz, listo) {
  const p = D.perfil, n = nutricion(p);
  raiz.innerHTML = `<header class="titulo"><h1>Tu perfil</h1><p>${minutosSemana(p)} minutos de entrenamiento por semana. Gasto estimado: ${num(n.gasto)} kcal al día.</p></header>
    <form novalidate id="ficha">${SECC.map(([t, d, h]) => `<section class="grupo"><h2>${t}</h2><p class="pista">${d}</p><div>${h(p)}</div></section>`).join('')}<div class="fila pie fija"><button class="btn">Guardar cambios</button></div></form>
    ${nativo ? '' : `<section class="grupo"><h2>En tu teléfono</h2><p class="pista">Instalada funciona sin conexión y se abre como cualquier app.</p><div><button class="btn sec" id="instalar" ${instalar ? '' : 'hidden'}>Instalar la app</button><p>Android: menú ⋮ de Chrome → «Instalar aplicación». iPhone: en Safari, Compartir → «Agregar a inicio».</p></div></section>`}
    <section class="grupo"><h2>Tus datos</h2><p class="pista">Viven solo en este dispositivo. Guarda una copia si vas a cambiar de teléfono.</p><div><div class="fila">${enMarco ? '' : '<button class="btn sec" id="exp">Descargar copia</button>'}<label class="btn sec" for="imp">Restaurar copia</label><input type="file" id="imp" accept="application/json,.json" class="oculto"><button class="btn sec" id="borra">Borrar todo</button></div></div></section>`;
  const f = $('#ficha', raiz); engancha(f);
  f.onsubmit = (e) => { e.preventDefault(); const q = leeForm(f, p); if (!pintaErrores(f, errores(q), DE.flat())) return; if (Math.abs(q.pesoKg - p.pesoKg) > 0.05) q.nuevoPeso = true; const np = q.nuevoPeso; D.perfil = limpiaPerfil({ ...q, ejemplo: false }); listo(np); aviso('Perfil guardado. Tu plan ya está al día.'); };
  if ($('#instalar', raiz)) $('#instalar', raiz).onclick = async () => { await instalar?.prompt(); instalar = null; };
  $('#exp', raiz)?.addEventListener('click', () => descarga('calistenia-copia.json', exporta(), 'application/json'));
  $('#imp', raiz).onchange = async (e) => { try { importa(await e.target.files[0].text()); listo(); aviso('Copia restaurada.'); } catch { aviso('Ese archivo no es una copia de esta app.'); } };
  $('#borra', raiz).onclick = async () => { if (await confirma('¿Borrar todos tus datos?', 'Se eliminan tu perfil, historial, recorridos y pesos de este dispositivo. No se puede deshacer.', 'Borrar todo')) { borraTodo(); location.hash = ''; location.reload(); } };
}
