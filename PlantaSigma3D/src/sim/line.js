// Simulación de la línea de cereza (sin gráficos): qué hace cada persona y dónde está cada canasta.
// Flujo de la planta: se abren los sacos en la flotación → la cereza sube por la banda → cruza el
// secador → cae en la canasta → quien llena la empuja y pone otra → pasa al pallet por pesar → se
// pesa a 20 kg y se le pone el cintillo de la finca → pallet de la finca → cuarto frío.
// El tiempo va acelerado (5×) para que se vea el ciclo; las proporciones entre tareas se mantienen.

export const CRATE = { w: 0.58, h: 0.29, d: 0.39, step: 0.31, palletH: 0.15 };
export const PALLET_FULL = 12; // canastas por pallet en la animación (3 pisos de 4)
export const PENDING_MAX = 8;
const TIME = 5;
const HAND_Y = 0.86;

/** Posición de la canasta n dentro de un pallet (4 por piso: 2 × 2). */
export function palletSlot(n) {
  const l = Math.floor(n / 4);
  const k = n % 4;
  return { x: (k % 2 ? 1 : -1) * 0.3, y: CRATE.palletH + l * CRATE.step, z: (k < 2 ? -1 : 1) * 0.205 };
}

/** La misma posición en coordenadas de la planta para un pallet { x, z, ry }. */
export function slotAt(p, n) {
  const s = palletSlot(n);
  const c = Math.cos(p.ry || 0);
  const k = Math.sin(p.ry || 0);
  return { x: p.x + s.x * c + s.z * k, y: s.y, z: p.z - s.x * k + s.z * c, ry: p.ry || 0 };
}

/** Qué tareas hace cada persona según cuántas hay (con 4: tres puestos fijos y un ayudante). */
export function rolesFor(n) {
  const all = ['fill', 'pour', 'weigh', 'move', 'restock'];
  if (n <= 1) return [{ name: 'Todo el proceso', jobs: all, home: 'llenado' }];
  if (n === 2) return [{ name: 'Flotación y pallets', jobs: ['pour', 'move', 'restock'], home: 'flotacion' }, { name: 'Llenado y pesaje', jobs: ['fill', 'weigh'], home: 'llenado' }];
  if (n === 3) return [{ name: 'Flotación y pallets', jobs: ['pour', 'move', 'restock'], home: 'flotacion' }, { name: 'Llenado de canastas', jobs: ['fill'], home: 'llenado' }, { name: 'Pesaje y cintillo', jobs: ['weigh'], home: 'pesaje' }];
  const out = [{ name: 'Flotación con ozono', jobs: ['pour'], home: 'flotacion' }, { name: 'Llenado de canastas', jobs: ['fill'], home: 'llenado' }, { name: 'Pesaje y cintillo', jobs: ['weigh'], home: 'pesaje' }, { name: 'Ayudante general', jobs: ['move', 'restock'], home: 'ayudante' }];
  while (out.length < n) out.push({ name: 'Ayudante de apoyo', jobs: ['restock', 'move', 'weigh', 'pour'], home: 'apoyo' });
  return out;
}

const dist = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const turn = (from, to, k) => {
  let d = to - from;
  d = Math.atan2(Math.sin(d), Math.cos(d));
  return from + d * k;
};

export class LineSim {
  /**
   * points: posiciones de la línea (ver linePoints en three/process.js)
   * perHour: canastas por hora reales de la cuadrilla · path(a, b) → lista de puntos {x, z}
   */
  constructor({ points, workers = 4, perHour = 45, path = (a, b) => [a, b], random = Math.random }) {
    Object.assign(this, { p: points, path, random });
    this.fillTime = Math.max(12, Math.min(45, 3600 / Math.max(1, perHour) / TIME));
    this.tank = 0.8;
    this.fill = 0.35;
    this.staged = true;
    this.aside = false;
    this.pending = 2;
    this.finca = 5;
    this.away = 0; // canastas sobre el pallet que va en el gato
    this.scale = null; // { kg, ok }
    this.empties = 8;
    this.jack = null; // { x, z, ry } mientras se usa
    this.busy = {};
    this.done = 0; // canastas pesadas
    this.stored = 0; // canastas llevadas al cuarto frío
    this.running = true;
    const extra = {};
    this.workers = rolesFor(workers).map((r, i) => {
      const h = points[r.home];
      const k = (extra[r.home] = (extra[r.home] || 0) + 1) - 1;
      const home = { ...h, x: h.x + (k % 3) * 0.55, z: h.z + Math.floor(k / 3) * 0.6 };
      return { id: i, role: r, home, x: home.x, z: home.z, ry: home.face ?? 0, speed: 0, walked: i * 0.4, carry: null, steps: [], act: null, k: 0, bend: 0, wait: i * 0.35 };
    });
  }

  // ---------------------------------------------------------------- Tareas
  _job(w) {
    const p = this.p;
    const can = (j) => w.role.jobs.includes(j) && !this.busy[j];
    const go = (pt) => ({ go: pt });
    const act = (name, secs, o = {}) => ({ act: name, secs, ...o });
    const start = (j, steps) => {
      this.busy[j] = w.id + 1;
      return [...steps, { end: j }];
    };
    if (can('fill') && this.fill >= 0.86 && this.staged && this.pending < PENDING_MAX)
      return start('fill', [
        go(p.llenado),
        { until: () => this.fill >= 1, act: 'watch', face: p.fill },
        act('push', 0.7, { face: p.fill, onEnd: () => { this.aside = true; this.fill = 0; this.staged = false; } }),
        act('pick', 0.7, { face: p.aside, y: 0, begin: () => { this.aside = false; w.carry = { kind: 'crate', full: 1, from: { ...p.aside, y: 0 } }; } }),
        go(p.pendingFill),
        act('place', 0.7, { face: p.pending, to: () => slotAt(p.pending, this.pending), onEnd: () => { this.pending += 1; w.carry = null; } }),
        go(p.emptiesAt),
        act('pick', 0.6, { face: p.empties, y: 0.6, begin: () => { this.empties = Math.max(0, this.empties - 1); w.carry = { kind: 'crate', full: 0, from: { ...p.empties, y: 0.9 } }; } }),
        go(p.llenado),
        act('place', 0.6, { face: p.staged, to: () => ({ ...p.staged, y: 0 }), onEnd: () => { this.staged = true; w.carry = null; } })
      ]);
    const pour = () =>
      start('pour', [
        go(p.sacksAt),
        act('pick', 0.8, { face: p.sacks, y: 0.5, begin: () => (w.carry = { kind: 'sack', from: { ...p.sacks, y: 0.6 } }) }),
        go(p.head),
        act('pour', 2.4, { face: p.tank, onEnd: () => { this.tank = Math.min(1, this.tank + 0.5); w.carry = null; } })
      ]);
    if (can('pour') && this.tank < 0.22) return pour();
    if (can('weigh') && this.pending > 0 && !this.scale && this.finca < PALLET_FULL && !(w.role.jobs.includes('fill') && this.fill > 0.72))
      return start('weigh', [
        go(p.pendingAt),
        act('pick', 0.7, { face: p.pending, y: 0.3, begin: () => { this.pending -= 1; w.carry = { kind: 'crate', full: 0.93 + this.random() * 0.1, from: slotAt(p.pending, this.pending) }; } }),
        go(p.scaleAt),
        act('place', 0.6, { face: p.scale, to: () => ({ ...p.scale, y: 0.13 }), onEnd: () => { this.scale = { kg: 19.2 + this.random() * 1.7, full: w.carry.full, tied: false }; w.carry = null; } }),
        act('weigh', 2, { face: p.scale, tick: (k) => { this.scale.kg += (20 - this.scale.kg) * Math.min(1, k * k * 0.25); if (k > 0.6) { this.scale.kg = 20; this.scale.full = 0.96; this.scale.tied = true; } } }),
        act('pick', 0.6, { face: p.scale, y: 0.2, begin: () => { this.scale = null; w.carry = { kind: 'crate', full: 0.96, tied: true, from: { ...p.scale, y: 0.13 } }; } }),
        go(p.fincaAt),
        act('place', 0.7, { face: p.finca, to: () => slotAt(p.finca, this.finca), onEnd: () => { this.finca += 1; this.done += 1; w.carry = null; } })
      ]);
    if (can('move') && this.finca >= PALLET_FULL)
      return start('move', [
        go(p.jackAt),
        act('grab', 0.5, { onEnd: () => { this.jack = { ...p.jack }; w.carry = { kind: 'jack' }; } }),
        go(p.fincaJack),
        act('load', 1.3, { to: () => p.fincaFork, onEnd: () => { this.away = this.finca; this.finca = 0; } }),
        go(p.coldDoor),
        go(p.coldIn),
        act('unload', 0.9, { onEnd: () => { this.stored += this.away; this.away = 0; } }),
        go(p.coldDoor),
        go(p.jackAt),
        act('park', 0.9, { to: () => p.jack, onEnd: () => { this.jack = null; w.carry = null; } })
      ]);
    if (can('restock') && this.empties <= 4)
      return start('restock', [
        go(p.stockAt),
        act('pick', 0.8, { face: p.stock, y: 0.8, begin: () => (w.carry = { kind: 'stack', from: { ...p.stock, y: 1 } }) }),
        go(p.emptiesAt2),
        act('place', 0.8, { face: p.empties, to: () => ({ ...p.empties, y: 1 }), onEnd: () => { this.empties += 4; w.carry = null; } })
      ]);
    if (can('pour') && this.tank < 0.5) return pour();
    return null;
  }

  _face(w, pt, dt) {
    if (pt) w.ry = turn(w.ry, Math.atan2(pt.x - w.x, pt.z - w.z), 1 - Math.exp(-dt * 9));
  }

  _walk(w, target, dt) {
    if (!w.route || w.goal !== target) {
      const pts = this.path(w, target) || [w, target];
      w.route = pts.slice(1);
      const last = w.route[w.route.length - 1];
      if (!last || dist(last, target) > 0.05) w.route.push({ x: target.x, z: target.z });
      w.goal = target;
    }
    const heavy = w.carry ? (w.carry.kind === 'jack' ? (this.away ? 0.75 : 0.95) : 0.95) : 1.2;
    // arranca y frena con suavidad
    const remain = dist(w, w.route[0]) + w.route.slice(1).reduce((s, q, i) => s + dist(q, w.route[i]), 0);
    const want = Math.min(heavy, 0.35 + remain * 2.2);
    w.speed += (want - w.speed) * (1 - Math.exp(-dt * 6));
    let step = w.speed * dt;
    while (w.route.length && step > 0) {
      const n = w.route[0];
      const d = dist(w, n);
      const m = Math.min(step, d);
      if (d > 1e-4) {
        w.x += ((n.x - w.x) / d) * m;
        w.z += ((n.z - w.z) / d) * m;
        w.walked += m;
        w.ry = turn(w.ry, Math.atan2(n.x - w.x, n.z - w.z), d > 0.02 ? 1 - Math.exp(-dt * 8) : 0);
      }
      step -= m;
      if (d - m < 1e-3) w.route.shift();
      else break;
    }
    if (!w.route.length) {
      w.route = null;
      w.goal = null;
      return true;
    }
    return false;
  }

  /** El gato va detrás de quien lo hala, como un remolque. */
  _tow(w) {
    const j = this.jack;
    const L = 1.05;
    let dx = w.x - j.x;
    let dz = w.z - j.z;
    const d = Math.hypot(dx, dz) || 1;
    dx /= d;
    dz /= d;
    j.x = w.x - dx * L;
    j.z = w.z - dz * L;
    j.ry = Math.atan2(dx, dz);
  }

  update(dt) {
    // llenado: la línea se detiene si la canasta está llena o se acaba la cereza en el agua
    this.running = this.fill < 1 && this.tank > 0.02;
    if (this.running) {
      this.fill = Math.min(1, this.fill + dt / this.fillTime);
      this.tank = Math.max(0, this.tank - dt / (this.fillTime * 5));
    }
    for (const w of this.workers) this._step(w, dt);
  }

  _step(w, dt) {
    if (w.wait > 0) w.wait -= dt;
    if (!w.steps.length) {
      w.act = null;
      if (w.wait <= 0) {
        const job = this._job(w);
        if (job) {
          w.steps = job;
          w.k = 0;
          w.route = null;
        }
      }
      if (!w.steps.length) {
        // sin tarea: vuelve a su puesto y vigila
        if (dist(w, w.home) > 0.06) this._walk(w, w.home, dt);
        else {
          w.speed *= Math.exp(-dt * 10);
          w.route = null;
          if (w.home.face != null) w.ry = turn(w.ry, w.home.face, 1 - Math.exp(-dt * 5));
          w.act = w.home.act || 'watch';
        }
        return;
      }
    }
    const s = w.steps[0];
    if (s.end) {
      this.busy[s.end] = 0;
      w.steps.shift();
      w.wait = 0.25;
      return;
    }
    if (s.go) {
      w.act = null;
      if (this._walk(w, s.go, dt)) w.steps.shift();
      if (w.carry?.kind === 'jack' && this.jack) this._tow(w);
      return;
    }
    w.speed *= Math.exp(-dt * 12);
    this._face(w, s.face, dt);
    w.act = s.act;
    if (s.until) {
      if (s.until()) w.steps.shift();
      return;
    }
    if (w.k === 0) {
      s.begin?.();
      w.to = s.to?.() || null;
      w.y = s.y ?? w.to?.y ?? 0.5;
      if (this.jack && w.to) w.from = { ...this.jack };
    }
    w.k = Math.min(1, w.k + dt / s.secs);
    s.tick?.(w.k);
    if (this.jack && w.to && (s.act === 'load' || s.act === 'park')) {
      const e = w.k * w.k * (3 - 2 * w.k);
      this.jack.x = w.from.x + (w.to.x - w.from.x) * e;
      this.jack.z = w.from.z + (w.to.z - w.from.z) * e;
      this.jack.ry = turn(w.from.ry, w.to.ry, e);
    }
    if (w.k >= 1) {
      s.onEnd?.();
      w.steps.shift();
      w.k = 0;
      w.to = null;
    }
  }

  /** Dónde está lo que lleva una persona: en las manos o en camino hacia/desde su sitio. */
  carried(w) {
    if (!w.carry || w.carry.kind === 'jack') return null;
    const hand = { x: w.x + Math.sin(w.ry) * 0.42, y: HAND_Y + (w.speed > 0.2 ? Math.abs(Math.sin(w.walked * 4.6)) * 0.02 : 0), z: w.z + Math.cos(w.ry) * 0.42, ry: w.ry };
    const e = w.k * w.k * (3 - 2 * w.k);
    if (w.act === 'pick' && w.carry.from) return blend(w.carry.from, hand, e);
    if (w.act === 'place' && w.to) return blend(hand, w.to, e);
    return hand;
  }
}

function blend(a, b, k) {
  // la canasta se levanta un poco antes de moverse, para no atravesar las demás
  const arc = Math.sin(k * Math.PI) * 0.12;
  let d = (b.ry || 0) - (a.ry || 0);
  d = Math.atan2(Math.sin(2 * d), Math.cos(2 * d)) / 2; // es simétrica: gira por el lado corto
  return { x: a.x + (b.x - a.x) * k, y: a.y + (b.y - a.y) * k + arc, z: a.z + (b.z - a.z) * k, ry: (a.ry || 0) + d * k };
}
