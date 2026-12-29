// Semana, racha, peso e historial.
import { D, guarda } from '../store.js';
import { progresoSemana, lunesDe, racha } from '../rutina.js';
import { ACTIVIDADES } from '../energia.js';
import { fechaISO, masDias, deISO, DIAS, fechaCorta, num, peso, reloj, minutosSemana, LB, imc, pesoRango } from '../cuerpo.js';
import { $, $$, ICONO, aviso, confirma } from '../ui.js';
import { barras, linea } from '../graficas.js';
import { resumenSalida } from './salir.js';

let cuantos = 12;
const TURNO = { manana: 'mañana', tarde: 'tarde', extra: 'extra' };
const min = (l) => Math.round(l.reduce((s, h) => s + (h.tipo === 'salida' ? h.segMov : h.seg), 0) / 60);

export function registraPeso(kg) { const f = fechaISO(); D.pesos = [...D.pesos.filter((x) => x.fecha !== f), { fecha: f, kg }].sort((a, b) => a.fecha.localeCompare(b.fecha)); }

export function progreso(raiz, refresca) {
  const p = D.perfil, H = D.historial, hoyF = fechaISO(), sem = progresoSemana(p, hoyF, H), meta = minutosSemana(p), hechos = min(sem), r = racha(H, p.dias, hoyF), pasos = sem.reduce((s, h) => s + (h.pasos ?? 0), 0), dist = sem.reduce((s, h) => s + (h.dist ?? 0), 0);
  const l0 = lunesDe(hoyF), semanas = Array.from({ length: 8 }, (_, i) => { const a = masDias(l0, -7 * (7 - i)), b = masDias(a, 7), l = H.filter((h) => h.fecha >= a && h.fecha < b); return { a, casa: min(l.filter((h) => h.tipo === 'rutina')), fuera: min(l.filter((h) => h.tipo === 'salida')) }; });
  const orden = H.map((h, i) => ({ h, i })).sort((a, b) => b.h.fecha.localeCompare(a.h.fecha) || b.h.t - a.h.t), u = p.uPeso, val = (kg) => (u === 'lb' ? kg / LB : kg), W = D.pesos, [ra, rb] = pesoRango(p);
  raiz.innerHTML = `<header class="titulo"><h1>Progreso</h1></header>
    <section class="semana-res"><p class="gran"><b>${num(hechos)}</b> de ${num(meta)} min esta semana</p><div class="v-meta"><i style="width:${Math.min(100, (hechos / (meta || 1)) * 100)}%"></i></div>
      <div class="cifras"><div><b>${r}</b><span>${r === 1 ? 'día seguido' : 'días seguidos'} cumpliendo</span></div><div><b>${num(sem.reduce((s, h) => s + h.kcal, 0))}</b><span>kcal en ejercicio</span></div><div><b>${num(dist / 1000, 1)}</b><span>km al aire libre</span></div><div><b>${num(pasos)}</b><span>pasos en salidas</span></div></div></section>
    <section class="grupo"><h2>Minutos por semana</h2><div>${H.length ? `<div class="graf" id="g-sem"></div><p class="leyenda"><i class="s1"></i>En casa <i class="s2"></i>Al aire libre</p>
      <details><summary>Ver como tabla</summary><table><thead><tr><th>Semana del</th><th>En casa</th><th>Al aire libre</th></tr></thead><tbody>${semanas.map((s) => `<tr><td>${fechaCorta(s.a)}</td><td>${s.casa} min</td><td>${s.fuera} min</td></tr>`).join('')}</tbody></table></details>` : '<p class="vacio">Aquí verás tus minutos cuando termines la primera rutina o salida.</p><a class="btn" href="#hoy">Ir a la rutina de hoy</a>'}</div></section>
    <section class="grupo"><h2>Peso</h2><div><form id="f-peso" class="fila"><label class="campo" for="kg"><span>Peso de hoy</span><span class="caja"><input id="kg" inputmode="decimal" autocomplete="off" placeholder="${num(val(p.pesoKg), 1)}"><i>${u}</i></span></label><button class="btn">Guardar</button></form>
      ${W.length > 1 ? '<div class="graf" id="g-peso"></div>' : ''}<p class="pista">${W.length > 1 ? `Desde el ${fechaCorta(W[0].fecha)}: ${W[W.length - 1].kg === W[0].kg ? 'sin cambios' : `${W[W.length - 1].kg > W[0].kg ? '+' : '−'}${peso(Math.abs(W[W.length - 1].kg - W[0].kg), p)}`}. ` : 'Pésate una vez por semana, a la misma hora, para ver la tendencia. '}${p.edad >= 18 ? `IMC ${num(imc(p), 1)}; el rango habitual para tu altura es de ${peso(ra, p, 0)} a ${peso(rb, p, 0)}.` : ''}</p></div></section>
    <section class="grupo"><h2>Historial</h2><div>${orden.length ? `<ul class="historial">${orden.slice(0, cuantos).map(({ h, i }) => { const f = `${DIAS[deISO(h.fecha).getDay()].slice(0, 3)} ${fechaCorta(h.fecha)}`; return `<li>${h.tipo === 'salida' ? `<button class="linea" data-ver="${i}"><span><b>${ACTIVIDADES[h.act].n}, ${num(h.dist / 1000, 2)} km</b>${f}, ${reloj(h.segMov)}, ${num(h.kcal)} kcal${h.pasos ? `, ${num(h.pasos)} pasos` : ''}</span></button>` : `<div class="linea"><span><b>${h.titulo}</b>${f}${TURNO[h.turno] ? `, ${TURNO[h.turno]}` : ''}, ${Math.max(1, Math.round(h.seg / 60))} min, ${num(h.kcal)} kcal${h.completa ? '' : ', sin terminar'}</span></div>`}<button class="icono" data-quita="${i}" aria-label="Borrar ${h.tipo === 'salida' ? ACTIVIDADES[h.act].n : h.titulo} del ${f}">${ICONO.basura}</button></li>`; }).join('')}</ul>${orden.length > cuantos ? '<button class="btn sec" id="mas">Ver más</button>' : ''}` : '<p class="vacio">Todavía no hay actividades.</p>'}</div></section>`;
  if ($('#g-sem', raiz)) barras($('#g-sem', raiz), semanas.map((s, i) => ({ e: i === 7 ? 'Esta' : i % 2 ? fechaCorta(s.a) : '', v: [s.casa, s.fuera], t: `Semana del ${fechaCorta(s.a)}: ${s.casa} min en casa, ${s.fuera} min fuera` })), { titulo: 'Minutos de actividad de las últimas ocho semanas', meta });
  if ($('#g-peso', raiz)) linea($('#g-peso', raiz), W.map((x) => ({ x: +deISO(x.fecha), y: val(x.kg), e: fechaCorta(x.fecha), t: `${fechaCorta(x.fecha)}: ${peso(x.kg, p)}` })), { titulo: `Peso en ${u} a lo largo del tiempo`, fmt: (v) => num(v, v % 1 ? 1 : 0) });
  $('#f-peso', raiz).onsubmit = (e) => {
    e.preventDefault(); const v = parseFloat($('#kg', raiz).value.replace(',', '.')) * (u === 'lb' ? LB : 1);
    if (!(v >= 30 && v <= 250)) { aviso(`Escribe un peso entre ${peso(30, p, 0)} y ${peso(250, p, 0)}.`); return $('#kg', raiz).focus(); }
    if (!D.pesos.length) D.pesos.push({ fecha: masDias(hoyF, -1), kg: p.pesoKg }); registraPeso(v); D.perfil.pesoKg = v; guarda(); refresca(); aviso('Peso guardado. Ajustamos comida y calorías.');
  };
  $$('[data-ver]', raiz).forEach((b) => { b.onclick = () => resumenSalida(H[+b.dataset.ver]); });
  $$('[data-quita]', raiz).forEach((b) => { b.onclick = async () => { const x = H[+b.dataset.quita]; if (await confirma('¿Borrar esta actividad?', 'Se quita de tu historial y de los totales.', 'Borrar')) { H.splice(H.indexOf(x), 1); guarda(); refresca(); } }; });
  if ($('#mas', raiz)) $('#mas', raiz).onclick = () => { cuantos += 20; refresca(); };
}
