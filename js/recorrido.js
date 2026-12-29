// Seguimiento al aire libre: filtra el GPS, calcula distancia, velocidad, pendiente, calorías
// y cuenta pasos con el acelerómetro. Sin acceso al DOM, para poder probarlo.
import { ACTIVIDADES, kcalTramo, zancada } from './energia.js';

const RT = 6371008.8, RAD = Math.PI / 180;
const med = (l) => { const s = [...l].sort((a, b) => a - b); return s[s.length >> 1]; };

export function distancia(a, b) {
  const dφ = (b.lat - a.lat) * RAD, dλ = (b.lng - a.lng) * RAD;
  const h = Math.sin(dφ / 2) ** 2 + Math.cos(a.lat * RAD) * Math.cos(b.lat * RAD) * Math.sin(dλ / 2) ** 2;
  return 2 * RT * Math.asin(Math.sqrt(h));
}

// Filtro de Kalman de un eje con estado posición + velocidad.
class Eje {
  constructor(x, r) { this.x = x; this.v = 0; this.a = r; this.b = 0; this.c = 25; }
  paso(z, r, dt, q) {
    this.x += this.v * dt;
    const { a, b, c } = this, q2 = q * q;
    const A = a + dt * (2 * b + dt * c) + q2 * dt ** 4 / 4, B = b + dt * c + q2 * dt ** 3 / 2, C = c + q2 * dt * dt;
    const s = A + r, k1 = A / s, k2 = B / s, y = z - this.x;
    this.x += k1 * y; this.v += k2 * y; this.a = (1 - k1) * A; this.b = (1 - k1) * B; this.c = C - k2 * B;
  }
}

export class Recorrido {
  constructor({ act, kg, alturaCm, modo = 'gps', inicio = Date.now() }) {
    Object.assign(this, { act, kg, alturaCm, modo, inicio });
    this.dist = 0; this.segMov = 0; this.vel = 0; this.velMax = 0; this.pend = null; this.alt = null;
    this.subida = 0; this.bajada = 0; this.kcal = 0; this.pasosMedidos = 0; this.pasosEst = 0;
    this.puntos = []; this.parciales = []; this.huecos = 0; this.descartados = 0;
    this._alts = []; this._perfil = []; this._saltos = 0;
  }

  get pasos() { return ACTIVIDADES[this.act].pasos ? Math.round(this.pasosMedidos > 20 ? this.pasosMedidos : this.pasosEst) : null; }
  get velMedia() { return this.segMov > 0 ? this.dist / this.segMov : 0; }

  // Olvida la última posición (al pausar) para no unir los dos puntos al reanudar.
  corta() { this._ult = null; this._ancla = null; this.vel = 0; this._corte = true; }

  // pos: { lat, lng, acc, alt, altAcc, t (ms) }. Devuelve true si el punto sirvió.
  agrega(pos) {
    const A = ACTIVIDADES[this.act], acc = Math.max(3, pos.acc ?? 15);
    if (acc > 35) { this.descartados++; return false; }
    if (!this._ult) return this._empieza(pos, acc);
    const dt = (pos.t - this._ult.t) / 1000; if (dt < 0.4) return false;
    const directo = distancia(this._ult, pos);
    if (dt > 15) { // hueco de señal o app en segundo plano: une en línea recta solo si es creíble
      const v = directo / dt; if (v > A.max && this._olvida()) return this._empieza(pos, acc);
      this.huecos++;
      if (v > 0.3 && v <= A.max) { this._suma(directo, dt, v); } else if (v <= 0.3) this.kcal += kcalTramo(this.act, this.kg, Math.min(dt, 600), 0, 0);
      return this._empieza(pos, acc);
    }
    if (directo / dt > A.max * 1.6 + acc / dt) { // salto imposible
      this.descartados++; if (++this._saltos < 5) return false;
      if (!this._olvida()) this.corta(); return this._empieza(pos, acc);
    }
    this._saltos = 0;
    const [zx, zy] = this._xy(pos), r = (acc * acc) / 2;
    this._x.paso(zx, r, dt, A.ruido); this._y.paso(zy, r, dt, A.ruido);
    const p = { x: this._x.x, y: this._y.x }, d = Math.hypot(p.x - this._ancla.x, p.y - this._ancla.y);
    const vk = Math.min(A.max, Math.hypot(this._x.v, this._y.v));
    // El teléfono (velocidad Doppler) o el podómetro pueden confirmar que la persona está parada.
    const parado = (Number.isFinite(pos.vel) && pos.vel < 0.25 && pos.vel >= 0) || (A.pasos && this.pasosMedidos > 40 && pos.t - (this._tPaso ?? 0) > 6000);
    // Solo cuenta desplazamiento cuando supera el ruido del GPS (ajustado con rutas simuladas).
    const umbral = Math.max(4, Math.min(20, acc * 1.5));
    if (parado) { if (d > acc) this._ancla = { ...p, t: this._ancla.t }; this._altura(pos, true); } else if (d > umbral) {
      const seg = (pos.t - this._ancla.t) / 1000;
      this._altura(pos);
      this._suma(d, Math.min(seg, Math.max(dt, d / 0.35)), d / seg);
      this._ancla = { ...p, t: pos.t };
      this._punto(pos.t);
    } else this._altura(pos, true);
    const quieto = parado || (pos.t - this._ancla.t) / 1000 > 4 + umbral / Math.min(1.5, 0.2 * A.max);
    const v = quieto ? 0 : vk; this.vel = this.vel ? this.vel + (v - this.vel) * 0.45 : v; if (this.vel < 0.3) this.vel = 0;
    if (!quieto && this.segMov > 10) this.velMax = Math.max(this.velMax, this.vel);
    if (quieto) this.kcal += kcalTramo(this.act, this.kg, dt, 0, 0);
    this._ult = { lat: pos.lat, lng: pos.lng, t: pos.t };
    return true;
  }

  // Si la primera posición del GPS salió muy errada, se descarta el arranque para no arruinar el trazado ni el desnivel.
  _olvida() {
    if (this.dist > 30) return false;
    this.puntos = []; this._o = undefined; this._alts = []; this._perfil = []; this._ref = undefined; this.alt = this.pend = null; this.subida = this.bajada = 0; return true;
  }

  _empieza(pos, acc) {
    this._o ??= { lat: pos.lat, lng: pos.lng, k: Math.cos(pos.lat * RAD) };
    const [x, y] = this._xy(pos);
    this._x = new Eje(x, acc * acc / 2); this._y = new Eje(y, acc * acc / 2);
    this._ult = { lat: pos.lat, lng: pos.lng, t: pos.t }; this._ancla = { x, y, t: pos.t }; this._saltos = 0;
    this._altura(pos); this._punto(pos.t); return true;
  }
  _xy(p) { return [(p.lng - this._o.lng) * RAD * RT * this._o.k, (p.lat - this._o.lat) * RAD * RT]; }
  _punto(t) {
    this.puntos.push({ x: Math.round(this._ancla.x * 10) / 10, y: Math.round(this._ancla.y * 10) / 10, t, d: Math.round(this.dist), a: this.alt === null ? null : Math.round(this.alt * 10) / 10, i: this.pend === null ? null : Math.round(this.pend * 1000) / 1000, c: this._corte ? 1 : 0 });
    this._corte = false;
  }

  _suma(d, seg, v) {
    const antes = Math.floor(this.dist / 1000);
    this.dist += d; this.segMov += seg; this.kcal += kcalTramo(this.act, this.kg, seg, v, this.pend ?? 0);
    if (ACTIVIDADES[this.act].pasos) this.pasosEst += d / zancada(this.act, this.alturaCm, v);
    if (Math.floor(this.dist / 1000) > antes) { const prev = this.parciales.reduce((s, x) => s + x, 0); this.parciales.push(Math.round(this.segMov - prev)); }
  }

  // Altitud suavizada; la pendiente es la recta que mejor ajusta los últimos ~100 m.
  _altura(pos, soloLeer = false) {
    if (pos.alt === null || pos.alt === undefined || (pos.altAcc ?? 10) > 25) return;
    this._alts.push(pos.alt); if (this._alts.length > 7) this._alts.shift();
    const m = med(this._alts); this.alt = this.alt === null ? m : this.alt + (m - this.alt) * 0.25;
    if (this._ref === undefined) { this._ref = this.alt; }
    const umbral = (pos.altAcc ?? 10) <= 5 ? 3 : 5;
    if (this.alt - this._ref > umbral) { this.subida += this.alt - this._ref; this._ref = this.alt; } else if (this._ref - this.alt > umbral) { this.bajada += this._ref - this.alt; this._ref = this.alt; }
    if (soloLeer) return;
    const ventana = this.act === 'ciclismo' || this.act === 'patinar' ? 180 : 100;
    this._perfil.push([this.dist, this.alt]);
    while (this._perfil.length > 2 && this.dist - this._perfil[0][0] > ventana) this._perfil.shift();
    const P = this._perfil, largo = P[P.length - 1][0] - P[0][0]; if (P.length < 5 || largo < ventana * 0.45) return;
    const mx = P.reduce((s, q) => s + q[0], 0) / P.length, my = P.reduce((s, q) => s + q[1], 0) / P.length;
    let a = 0, b = 0; for (const [x, y] of P) { a += (x - mx) * (y - my); b += (x - mx) ** 2; }
    this.pend = b ? Math.max(-0.35, Math.min(0.35, a / b)) : 0;
  }

  // Pasos detectados por el acelerómetro. En modo «pasos» también mueven la distancia y las calorías.
  paso(n, t) {
    this.pasosMedidos += n; this._tPaso = t;
    if (this.modo !== 'pasos') return;
    const dt = this._tp && t - this._tp < 3000 ? (t - this._tp) / 1000 : n * 0.55; this._tp = t;
    const cad = n / Math.max(0.2, dt); let v = cad * zancada(this.act, this.alturaCm); v = cad * zancada(this.act, this.alturaCm, v);
    this.vel = this.vel ? this.vel + (v - this.vel) * 0.2 : v; this.velMax = Math.max(this.velMax, this.vel);
    this._suma(n * zancada(this.act, this.alturaCm, v), dt, v);
  }
  reposo(t) { if (this.modo === 'pasos' && this._tp && t - this._tp > 3000) this.vel = 0; }

  resumen(fin = Date.now()) {
    const p = this.puntos, salto = Math.max(1, Math.ceil(p.length / 400));
    return {
      act: this.act, modo: this.modo, inicio: this.inicio, fin, dist: Math.round(this.dist), segMov: Math.round(this.segMov), kcal: Math.round(this.kcal),
      pasos: this.pasos, medidos: this.pasosMedidos > 20, velMedia: this.velMedia, velMax: this.velMax, subida: Math.round(this.subida), bajada: Math.round(this.bajada),
      conAltura: this.alt !== null, parciales: this.parciales, huecos: this.huecos, o: this._o ? { lat: this._o.lat, lng: this._o.lng } : null,
      puntos: p.filter((q, i) => i % salto === 0 || i === p.length - 1 || q.c),
    };
  }
}

// Podómetro: picos de aceleración con ritmo regular.
export class Podometro {
  constructor(alPaso) { this.al = alPaso; this.g = null; this.s = 0; this.pico = 2; this.ult = 0; this.cola = 0; this.sube = false; }
  lee(x, y, z, t) {
    const m = Math.hypot(x, y, z); if (!Number.isFinite(m)) return;
    if (this.g === null) { this.g = m; this.t = t; return; }
    const dt = Math.min(0.2, Math.max(0.001, (t - this.t) / 1000)); this.t = t;
    this.g += (m - this.g) * Math.min(1, dt / 0.9); this.s += (m - this.g - this.s) * Math.min(1, dt / 0.055);
    this.pico = Math.max(1.4, this.pico * (1 - dt * 0.35)); this.pico = Math.max(this.pico, Math.min(12, this.s));
    const u = Math.max(0.75, this.pico * 0.42);
    if (!this.sube && this.s > u) {
      this.sube = true; const d = t - this.ult; if (d < 240) return;
      // Hacen falta 5 pasos con ritmo humano antes de empezar a contar.
      const regular = d < 1500 && (!this.d || Math.abs(d - this.d) < this.d * 0.5);
      this.cola = regular ? this.cola + 1 : d < 1500 ? Math.min(this.cola, 2) : 1; this.d = d < 1500 ? d : 0; this.ult = t;
      if (this.cola === 5) this.al(5, t); else if (this.cola > 5) this.al(1, t);
    } else if (this.s < u * 0.35) this.sube = false;
  }
}

export function gpx(r) {
  const k = Math.cos(r.o.lat * RAD), iso = (t) => new Date(t).toISOString();
  let xml = `<?xml version="1.0" encoding="UTF-8"?>\n<gpx version="1.1" creator="Calistenia en casa" xmlns="http://www.topografix.com/GPX/1/1">\n<trk><name>${ACTIVIDADES[r.act].n}</name><trkseg>\n`;
  r.puntos.forEach((p, i) => {
    if (p.c && i) xml += '</trkseg><trkseg>\n';
    xml += `<trkpt lat="${(r.o.lat + p.y / RT / RAD).toFixed(6)}" lon="${(r.o.lng + p.x / RT / k / RAD).toFixed(6)}">${p.a === null ? '' : `<ele>${p.a}</ele>`}<time>${iso(p.t)}</time></trkpt>\n`;
  });
  return `${xml}</trkseg></trk></gpx>\n`;
}

// Recorrido de prueba para ver la pantalla sin salir ni dar permiso de ubicación.
export function simulador(act, t0) {
  const v0 = { caminar: 1.45, correr: 2.9, ciclismo: 6.2, senderismo: 1.15, patinar: 4 }[act];
  const R = (v0 * 420) / (2 * Math.PI), X = (a) => R * (Math.cos(a) * 1.25 - 1.25 + 0.22 * Math.sin(3 * a)), Y = (a) => R * (Math.sin(a) * 0.85 + 0.16 * Math.sin(2 * a));
  let a = 0, t = t0, n = 0;
  return () => {
    const v = v0 * (1 + 0.15 * Math.sin(n / 40)); t += 1000; n++;
    // Avanza el ángulo lo justo para recorrer v metros sobre la curva.
    a += v / (Math.hypot(X(a + 1e-4) - X(a), Y(a + 1e-4) - Y(a)) / 1e-4); const x = X(a), y = Y(a);
    return { lat: 4.6 + y / RT / RAD, lng: -74.08 + x / RT / RAD / Math.cos(4.6 * RAD), acc: 6, alt: 60 + v0 * 9 * (1 - Math.cos(a * 1)), altAcc: 4, t };
  };
}

// Tiempo de la salida sin contar pausas. Guarda horas, no sumas, para que valga aunque la app se duerma.
export class Cronometro {
  constructor() { this.previo = 0; this.desde = null; this.pausado = false; this.listo = false; }
  inicia(t) { if (this.listo) return; this.listo = true; if (!this.pausado) this.desde = t; }
  pausa(t) { if (this.pausado) return; this.pausado = true; if (this.desde !== null) { this.previo += Math.max(0, t - this.desde); this.desde = null; } }
  sigue(t) { if (!this.pausado) return; this.pausado = false; if (this.listo) this.desde = t; }
  seg(t) { return (this.previo + (this.desde === null ? 0 : Math.max(0, t - this.desde))) / 1000; }
}

// Aplica una línea de la bitácora de Android: lugar (g), pasos (p), pausa (c) o seguir (r).
export function aplica(r, crono, [tipo, t, ...x]) {
  if (tipo === 'c') { crono.pausa(t); r.corta(); }
  if (tipo === 'r') crono.sigue(t);
  if (tipo === 'p' && !crono.pausado) r.paso(x[0], t);
  if (tipo === 'g') {
    const [lat, lng, acc, alt, altAcc, vel] = x;
    if (acc <= 35) crono.inicia(t);
    if (!crono.pausado) r.agrega({ lat, lng, acc, alt, altAcc: altAcc ?? undefined, vel, t });
  }
}
