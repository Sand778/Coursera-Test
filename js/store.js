// Todo se guarda solo en este dispositivo (localStorage). Nada se envía a ningún servidor.
import { OBJETIVOS } from './cuerpo.js';
import { ESTILOS } from './rutina.js';
import { DIETAS, ALERGIAS } from './comida.js';
import { ACTIVIDADES } from './energia.js';

const CLAVE = 'calistenia.v1', SALIDA = 'calistenia.salida';
const vacio = () => ({ perfil: null, borrador: null, ajustes: {}, comida: {}, historial: [], pesos: [], op: { voz: true, sonido: true } });

let mem = {};
const lee = (k) => { try { return localStorage.getItem(k); } catch { return mem[k] ?? null; } };
const pon = (k, v) => { try { v === null ? localStorage.removeItem(k) : localStorage.setItem(k, v); return true; } catch { mem[k] = v; return false; } };

export const LIMITES = { rodillas: 'Rodillas', munecas: 'Muñecas', lumbar: 'Espalda baja', hombros: 'Hombros', saltos: 'No puedo saltar (vecinos, impacto)' };

export const perfilNuevo = () => ({
  edad: 30, sexo: '', alturaCm: 170, pesoKg: 70, cinturaCm: 0, uPeso: 'kg', uAltura: 'cm', nivel: 1, objetivos: [], limites: [], alerta: false,
  dias: [1, 2, 3, 5, 6], turno: 'manana', minManana: 30, minTarde: 30, estilo: 'auto', dieta: 'todo', alergias: [], ajuste: 1,
});

// Valida lo que se lee del disco o de una copia de seguridad.
const n = (x, a, b, d) => { x = Number(x); return Number.isFinite(x) ? Math.max(a, Math.min(b, x)) : d; };
const l = (x, ok) => (Array.isArray(x) ? [...new Set(x)].filter((y) => ok.includes(y)) : []);
const uno = (x, ok, d) => (ok.includes(x) ? x : d);
export function limpiaPerfil(p) {
  if (!p || typeof p !== 'object') return null;
  const b = perfilNuevo();
  const r = {
    edad: Math.round(n(p.edad, 14, 95, b.edad)), sexo: uno(p.sexo, ['mujer', 'hombre', 'otro'], 'otro'), alturaCm: n(p.alturaCm, 120, 220, b.alturaCm), pesoKg: n(p.pesoKg, 30, 250, b.pesoKg),
    cinturaCm: n(p.cinturaCm, 0, 200, 0), uPeso: uno(p.uPeso, ['kg', 'lb'], 'kg'), uAltura: uno(p.uAltura, ['cm', 'm'], 'cm'), nivel: uno(p.nivel, [1, 2, 3], 1),
    objetivos: l(p.objetivos, Object.keys(OBJETIVOS)), limites: l(p.limites, Object.keys(LIMITES)), alerta: !!p.alerta, dias: l(p.dias, [0, 1, 2, 3, 4, 5, 6]),
    turno: uno(p.turno, ['manana', 'tarde', 'ambos'], 'manana'), minManana: uno(p.minManana, MINUTOS, 30), minTarde: uno(p.minTarde, MINUTOS, 30),
    estilo: uno(p.estilo, Object.keys(ESTILOS), 'auto'), dieta: uno(p.dieta, Object.keys(DIETAS), 'todo'), alergias: l(p.alergias, Object.keys(ALERGIAS)), ajuste: n(p.ajuste, 0.6, 1.6, 1), ejemplo: !!p.ejemplo,
  };
  if (r.cinturaCm && r.cinturaCm < 40) r.cinturaCm = 0;
  if (!r.objetivos.length) r.objetivos = ['fuerza']; if (!r.dias.length) r.dias = b.dias;
  return r;
}
export const MINUTOS = [10, 15, 20, 30, 45, 60];

const FECHA = /^\d{4}-\d{2}-\d{2}$/;
function limpiaHistorial(h) {
  if (!Array.isArray(h)) return [];
  return h.filter((x) => x && FECHA.test(x.fecha) && ['rutina', 'salida'].includes(x.tipo)).map((x) => {
    const c = { tipo: x.tipo, fecha: x.fecha, t: n(x.t, 0, 1e14, 0), seg: n(x.seg, 0, 2e5, 0), kcal: n(x.kcal, 0, 2e4, 0) };
    if (x.tipo === 'rutina') return { ...c, titulo: String(x.titulo ?? 'Rutina').replace(/[<>&"']/g, '').slice(0, 60), turno: uno(x.turno, ['manana', 'tarde', 'extra'], 'manana'), sens: uno(x.sens, ['facil', 'bien', 'duro'], null), completa: x.completa !== false };
    return {
      ...c, act: uno(x.act, Object.keys(ACTIVIDADES), 'caminar'), modo: uno(x.modo, ['gps', 'pasos'], 'gps'), dist: n(x.dist, 0, 1e6, 0), segMov: n(x.segMov, 0, 2e5, 0), pasos: x.pasos === null || x.pasos === undefined ? null : n(x.pasos, 0, 1e6, 0), medidos: !!x.medidos,
      velMedia: n(x.velMedia, 0, 60, 0), velMax: n(x.velMax, 0, 60, 0), subida: n(x.subida, 0, 1e4, 0), bajada: n(x.bajada, 0, 1e4, 0), conAltura: !!x.conAltura, huecos: n(x.huecos, 0, 1e4, 0), inicio: n(x.inicio, 0, 1e14, 0), fin: n(x.fin, 0, 1e14, 0),
      parciales: Array.isArray(x.parciales) ? x.parciales.map((y) => n(y, 0, 1e5, 0)).slice(0, 500) : [], o: x.o && Number.isFinite(x.o.lat) && Number.isFinite(x.o.lng) ? { lat: x.o.lat, lng: x.o.lng } : null,
      puntos: Array.isArray(x.puntos) ? x.puntos.slice(0, 900).filter((q) => q && Number.isFinite(q.x) && Number.isFinite(q.y)).map((q) => ({ x: q.x, y: q.y, t: n(q.t, 0, 1e14, 0), d: n(q.d, 0, 1e6, 0), a: Number.isFinite(q.a) ? q.a : null, i: Number.isFinite(q.i) ? q.i : null, c: q.c ? 1 : 0 })) : [],
    };
  });
}
function limpia(d) {
  const b = vacio(); if (!d || typeof d !== 'object') return b;
  const obj = (o, f) => Object.fromEntries(Object.entries(o && typeof o === 'object' ? o : {}).filter(([k]) => /^\d{4}-\d{2}-\d{2}\|\w+$/.test(k)).map(([k, v]) => [k, f(v)]).filter(([, v]) => v !== null));
  return {
    perfil: d.perfil ? limpiaPerfil(d.perfil) : null, borrador: d.borrador && typeof d.borrador === 'object' ? { ...limpiaPerfil(d.borrador), sexo: d.borrador.sexo ? uno(d.borrador.sexo, ['mujer', 'hombre', 'otro'], '') : '', objetivos: l(d.borrador.objetivos, Object.keys(OBJETIVOS)) } : null,
    ajustes: obj(d.ajustes, (v) => (v && typeof v === 'object' ? { ...(MINUTOS.includes(v.mins) && { mins: v.mins }), ...(ESTILOS[v.estilo] && { estilo: v.estilo }), sal: Math.round(n(v.sal, 0, 1e6, 0)), sw: Object.fromEntries(Object.entries(v.sw ?? {}).filter(([a, c]) => /^\w+$/.test(a) && /^\w+$/.test(c))) } : null)),
    comida: obj(d.comida, (v) => Math.round(n(v, 0, 1e6, 0))), historial: limpiaHistorial(d.historial),
    pesos: Array.isArray(d.pesos) ? d.pesos.filter((x) => x && FECHA.test(x.fecha)).map((x) => ({ fecha: x.fecha, kg: n(x.kg, 30, 250, 70) })).sort((a, c) => a.fecha.localeCompare(c.fecha)) : [],
    op: { voz: d.op?.voz !== false, sonido: d.op?.sonido !== false },
  };
}

let datos; try { datos = limpia(JSON.parse(lee(CLAVE) ?? 'null')); } catch { datos = vacio(); }
export const D = datos;
export let persiste = true;

export function guarda() {
  // Descarta ajustes de días pasados y, si falta espacio, los trazados más viejos.
  const hoy = new Date(); hoy.setDate(hoy.getDate() - 15);
  const lim = `${hoy.getFullYear()}-${String(hoy.getMonth() + 1).padStart(2, '0')}-${String(hoy.getDate()).padStart(2, '0')}`;
  for (const o of [D.ajustes, D.comida]) for (const k of Object.keys(o)) if (k.slice(0, 10) < lim) delete o[k];
  persiste = pon(CLAVE, JSON.stringify(D));
  if (!persiste) for (const h of D.historial) { if (h.puntos?.length) { h.puntos = []; if ((persiste = pon(CLAVE, JSON.stringify(D)))) break; } }
  return persiste;
}
export const exporta = () => JSON.stringify({ app: 'calistenia-en-casa', version: 1, ...D, borrador: null }, null, 1);
export function importa(txt) {
  const j = JSON.parse(txt); if (j?.app !== 'calistenia-en-casa' || !j.perfil) throw new Error('formato');
  Object.assign(D, limpia(j)); guarda();
}
export function borraTodo() { Object.assign(D, vacio()); pon(CLAVE, null); pon(SALIDA, null); }

export const salidaGuardada = () => { try { const j = JSON.parse(lee(SALIDA) ?? 'null'); return j ? limpiaHistorial([j])[0] ?? null : null; } catch { return null; } };
export const guardaSalida = (r) => pon(SALIDA, r ? JSON.stringify(r) : null);
