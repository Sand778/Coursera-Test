import test from 'node:test';
import assert from 'node:assert/strict';
import { Recorrido, Podometro, distancia, gpx, simulador } from '../js/recorrido.js';
import { metSalida, kcalMet } from '../js/energia.js';

let s = 7; const az = () => { s = (s * 16807) % 2147483647; return s / 2147483647; };
const gauss = () => Math.sqrt(-2 * Math.log(az())) * Math.cos(2 * Math.PI * az());
const M = 180 / Math.PI / 6371008.8;
// Error de GPS realista: correlacionado en el tiempo, no ruido blanco.
function ruta({ v, seg, acc = 6, pend = () => 0, curva = 0, conAlt = true, t0 = 0 }) {
  const l = []; let x = 0, y = 0, a = 100, r = 0.4, ex = 0, ey = 0, ea = 0;
  for (let i = 0; i <= seg; i++) {
    ex = ex * 0.93 + gauss() * acc * 0.18; ey = ey * 0.93 + gauss() * acc * 0.18; ea = ea * 0.95 + gauss() * 0.5;
    l.push({ lat: 9 + (y + ey) * M, lng: -79.5 + (x + ex) * M / Math.cos(9 * Math.PI / 180), acc, alt: conAlt ? a + ea : null, altAcc: 5, t: t0 + i * 1000 });
    r += curva; x += v * Math.cos(r); y += v * Math.sin(r); a += v * pend(i);
  }
  return l;
}
const corre = (act, pts, o = {}) => { const r = new Recorrido({ act, kg: 70, alturaCm: 170, inicio: 0, ...o }); pts.forEach((p) => r.agrega(p)); return r; };
const cerca = (a, b, tol, m) => assert.ok(Math.abs(a - b) <= Math.abs(b) * tol, `${m}: ${a} esperado ${b}`);

test('distancia, velocidad y calorías en llano para cada actividad', () => {
  for (const [act, v] of [['caminar', 1.4], ['correr', 3], ['ciclismo', 6.5], ['senderismo', 1.1], ['patinar', 4]]) {
    const r = corre(act, ruta({ v, seg: 1800, curva: 0.004 }));
    cerca(r.dist, v * 1800, 0.06, `${act} distancia`); cerca(r.velMedia, v, 0.08, `${act} velocidad media`);
    cerca(r.kcal, kcalMet(metSalida(act, v, 0, 70), 70, 1800), 0.12, `${act} kcal`);
    assert.equal(r.parciales.length, Math.floor(r.dist / 1000));
  }
});

test('quieto no suma distancia', () => {
  const r = corre('caminar', ruta({ v: 0, seg: 1200, acc: 10 }));
  assert.ok(r.dist < 250, `sumó ${r.dist.toFixed(0)} m sin más ayuda que la posición`);
  const d = corre('caminar', ruta({ v: 0, seg: 1200, acc: 10 }).map((p) => ({ ...p, vel: 0 })));
  assert.ok(d.dist < 1, `con velocidad Doppler sumó ${d.dist}`); assert.equal(d.vel, 0); assert.ok(d.kcal > 20 && d.kcal < 45, `${d.kcal}`);
});

test('pendiente, desnivel y su efecto en las calorías', () => {
  const sube = corre('caminar', ruta({ v: 1.3, seg: 900, pend: () => 0.08 })), baja = corre('caminar', ruta({ v: 1.3, seg: 900, pend: () => -0.08 })), llano = corre('caminar', ruta({ v: 1.3, seg: 900 }));
  assert.ok(Math.abs(sube.pend - 0.08) < 0.035, `pendiente ${sube.pend}`); cerca(sube.subida, 1.3 * 900 * 0.08, 0.15, 'subida'); assert.ok(sube.bajada < 8);
  assert.ok(sube.kcal > llano.kcal * 1.5 && baja.kcal < llano.kcal, `${sube.kcal} ${llano.kcal} ${baja.kcal}`);
  assert.ok(llano.subida < 25, `llano sube ${llano.subida}`);
  const sin = corre('caminar', ruta({ v: 1.3, seg: 300, conAlt: false })); assert.equal(sin.pend, null); assert.equal(sin.resumen().conAltura, false);
});

test('ignora saltos imposibles, mala señal y une huecos creíbles', () => {
  const p = ruta({ v: 1.4, seg: 600 }); p[200] = { ...p[200], lat: p[200].lat + 0.02 }; p[300] = { ...p[300], acc: 120, lat: p[300].lat + 0.01 };
  cerca(corre('caminar', p).dist, 840, 0.08, 'con saltos');
  const h = ruta({ v: 1.4, seg: 900 }).filter((_, i) => i < 300 || i > 420), r = corre('caminar', h);
  cerca(r.dist, 1260, 0.08, 'con hueco'); assert.equal(r.huecos, 1);
});

test('pausar y mover no suma el tramo intermedio', () => {
  const r = new Recorrido({ act: 'correr', kg: 70, alturaCm: 170, inicio: 0 }), p = ruta({ v: 3, seg: 600 });
  p.slice(0, 200).forEach((x) => r.agrega(x)); r.corta(); p.slice(400).forEach((x) => r.agrega(x)); cerca(r.dist, 1200, 0.08, 'pausa');
});

test('pasos estimados por distancia', () => { const r = corre('caminar', ruta({ v: 1.4, seg: 1200 })); cerca(r.pasos, 1680 / 0.71, 0.08, 'pasos'); assert.equal(corre('ciclismo', ruta({ v: 6, seg: 100 })).pasos, null); });

const camina = (hz, seg, amp, extra = 0.25) => { const l = []; for (let i = 0; i < seg * 60; i++) { const t = i / 60, f = 2 * Math.PI * hz * t; l.push([gauss() * extra + 1.5, gauss() * extra + 2, 9.4 + amp * Math.max(-0.5, Math.sin(f)) + amp * 0.35 * Math.sin(2 * f + 1) + gauss() * extra, t * 1000]); } return l; };
test('el podómetro cuenta caminando y corriendo, y no cuenta en reposo', () => {
  for (const [hz, amp] of [[1.6, 2.2], [1.9, 3], [2.7, 8]]) { let n = 0; const p = new Podometro((k) => { n += k; }); camina(hz, 120, amp).forEach((a) => p.lee(...a)); cerca(n, hz * 120, 0.04, `${hz} Hz`); }
  let n = 0; const p = new Podometro((k) => { n += k; }); camina(1, 120, 0, 0.2).forEach((a) => p.lee(...a)); assert.equal(n, 0);
  // sacudidas sueltas
  const q = new Podometro((k) => { n += k; }); for (let i = 0; i < 60 * 60; i++) q.lee(0, 0, 9.8 + (i % 300 < 6 ? 9 : 0) + gauss() * 0.1, i * 1000 / 60); assert.equal(n, 0);
});

test('modo solo pasos calcula distancia, velocidad y calorías', () => {
  const r = new Recorrido({ act: 'caminar', kg: 70, alturaCm: 170, modo: 'pasos', inicio: 0 }); for (let i = 1; i <= 1800; i++) r.paso(1, i * 550);
  cerca(r.dist, 1800 * 0.69, 0.08, 'distancia'); cerca(r.vel, 1.27, 0.1, 'velocidad'); assert.ok(r.kcal > 40 && r.kcal < 80, `${r.kcal}`); assert.equal(r.pasos, 1800);
});

test('GPX y resumen', () => {
  const r = corre('correr', ruta({ v: 3, seg: 1800 })), x = r.resumen(1); assert.ok(x.puntos.length <= 402);
  const g = gpx(x), pts = [...g.matchAll(/lat="([-\d.]+)" lon="([-\d.]+)"/g)].map((m) => ({ lat: +m[1], lng: +m[2] }));
  let d = 0; for (let i = 1; i < pts.length; i++) d += distancia(pts[i - 1], pts[i]); cerca(d, x.dist, 0.03, 'gpx');
  const sim = simulador('caminar', 0), y = new Recorrido({ act: 'caminar', kg: 70, alturaCm: 170, inicio: 0 }); for (let i = 0; i < 400; i++) y.agrega(sim()); assert.ok(y.dist > 500 && y.pend !== null); assert.ok(y.velMedia > 1.2 && y.velMedia < 1.75, `velocidad simulada ${y.velMedia}`);
});
