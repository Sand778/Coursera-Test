// Qué comer hoy, cuánto y por qué ayuda a la meta.
import { D, guarda } from '../store.js';
import { nutricion, fechaISO, masDias, deISO, DIAS, fechaCorta, num, OBJETIVOS } from '../cuerpo.js';
import { menu, estrategia, cantidad, unidadPropia, ALIMENTOS, TIEMPOS, META_TXT, DIETAS } from '../comida.js';
import { $, $$, ICONO, aviso } from '../ui.js';

let sel = null, ultimo = null;
const lista = (a) => (a.length < 2 ? a.join('') : `${a.slice(0, -1).join(', ')} y ${a[a.length - 1]}`);

export function comida(raiz, refresca) {
  const hoyF = fechaISO(); if (ultimo !== hoyF) { sel = hoyF; ultimo = hoyF; }
  const p = D.perfil, n = nutricion(p), m = menu(p, n, sel, D.comida), T = n.prot * 4 + n.carb * 4 + n.grasa * 9;
  const nom = sel === hoyF ? 'Hoy' : sel === masDias(hoyF, 1) ? 'Mañana' : DIAS[deISO(sel).getDay()].replace(/^./, (c) => c.toUpperCase());
  const mac = [['p', 'Proteína', n.prot, 4, m.total.p], ['c', 'Carbohidrato', n.carb, 4, m.total.c], ['g', 'Grasa', n.grasa, 9, m.total.g]];
  raiz.innerHTML = `<header class="titulo"><h1>Comida para tu meta</h1><p>${lista(p.objetivos.map((o) => OBJETIVOS[o].n.toLowerCase())).replace(/^./, (c) => c.toUpperCase())}.${p.dieta === 'todo' ? '' : ` Dieta: ${DIETAS[p.dieta].toLowerCase()}.`}</p></header>
    ${n.nota ? `<div class="banda"><p>${n.nota}</p></div>` : ''}
    <section class="energia"><div class="e-kcal"><b>${num(n.kcal)}</b><span>kcal al día${n.dif ? `, ${num(Math.abs(n.dif))} ${n.dif < 0 ? 'menos' : 'más'} de las que gastas` : ', lo mismo que gastas'}</span></div>
      <div class="e-mac"><div class="e-barra" aria-hidden="true">${mac.map(([k, , g, f]) => `<i class="mk-${k}" style="flex:${(g * f) / T}"></i>`).join('')}</div>
      <dl>${mac.map(([k, t, g]) => `<div><dt><i class="mk-${k}"></i>${t}</dt><dd>${num(g)} g</dd></div>`).join('')}<div><dt>Fibra</dt><dd>${n.fibra} g</dd></div><div><dt>Agua</dt><dd>${num(n.agua, 1)} L</dd></div></dl></div></section>
    <section class="grupo"><h2>Por qué este plan</h2><div class="porques">${estrategia(p, n).map(([a, b]) => `<div><h3>${a}</h3><p>${b}</p></div>`).join('')}</div></section>
    <div class="dia-nav"><button class="icono" id="d-ant" aria-label="Día anterior" ${sel <= hoyF ? 'disabled' : ''}>${ICONO.atras}</button><h2>${nom}, ${fechaCorta(sel)}</h2><button class="icono" id="d-sig" aria-label="Día siguiente" ${sel >= masDias(hoyF, 13) ? 'disabled' : ''}>${ICONO.delante}</button></div>
    <div class="platos">${m.comidas.map((c) => `<article class="plato"><header><p>${TIEMPOS[c.tiempo]}</p><h3>${c.n}</h3><p class="datos"><b>${num(c.m.k)} kcal</b><b>${num(c.m.p)} g de proteína</b></p></header>
      <ul>${c.items.map((x) => `<li>${unidadPropia(x.id) ? `<b>${cantidad(x)}</b>` : `<b>${cantidad(x)}</b> de ${ALIMENTOS[x.id].n}`}</li>`).join('')}</ul>
      <div><p>${c.prep}</p>${c.por.map((r) => `<p class="porque"><b>${META_TXT[r.meta]}.</b> ${r.t}</p>`).join('')}${c.hay > 1 ? `<button class="btn mini-b" data-cambia="${c.tiempo}">${ICONO.cambia} Cambiar plato</button>` : ''}</div></article>`).join('')}</div>
    <p class="suma">Total del día: <b>${num(m.total.k)} kcal</b>, ${num(m.total.p)} g de proteína, ${num(m.total.c)} g de carbohidrato, ${num(m.total.g)} g de grasa y ${num(m.total.f)} g de fibra.</p>
    <p class="pista">Las cantidades son orientativas y no reemplazan a un nutricionista. Si tienes diabetes, enfermedad renal, embarazo o antecedentes de trastornos alimentarios, consulta antes de cambiar tu dieta. El peso es el del alimento como aparece en la lista: ya cocido o en seco cuando lo dice, crudo si no.</p>`;
  const mueve = (k) => { sel = masDias(sel, k); refresca(); $('.dia-nav')?.scrollIntoView({ block: 'start' }); };
  $('#d-ant', raiz).onclick = () => mueve(-1); $('#d-sig', raiz).onclick = () => mueve(1);
  $$('[data-cambia]', raiz).forEach((b) => { b.onclick = () => { const t = b.dataset.cambia, k = `${sel}|${t}`, y = scrollY; D.comida[k] = (D.comida[k] ?? 0) + 1; guarda(); refresca(); scrollTo(0, y); $(`[data-cambia=${t}]`)?.focus({ preventScroll: true }); aviso('Plato cambiado. Ajustamos las porciones.'); }; });
}
