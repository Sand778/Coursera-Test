// El mismo cálculo de la app (Rutas.kt e Instrucciones.kt), traducido paso a paso.
// web/pruebas/rutas.test.mjs compara los dos con cientos de rutas: si cambias uno, cambia el otro.

export const Giro = {
  SALIDA: "SALIDA", RECTO: "RECTO", IZQUIERDA: "IZQUIERDA", DERECHA: "DERECHA", LEVE_IZQUIERDA: "LEVE_IZQUIERDA",
  LEVE_DERECHA: "LEVE_DERECHA", VUELTA: "VUELTA", ESCALERA_SUBE: "ESCALERA_SUBE", ESCALERA_BAJA: "ESCALERA_BAJA",
  ELEVADOR: "ELEVADOR", LLEGADA: "LLEGADA",
};

const ANDANDO = 0, ELECTRICA = 1, ELEVADOR = 2, FIJA = 3;
// costo en metros equivalentes: el elevador penaliza la espera; las escaleras fijas, el esfuerzo
const COSTO = { [ELECTRICA]: 22, [ELEVADOR]: 48, [FIJA]: 30 };
const ESPERA = { [ANDANDO]: 0, [ELECTRICA]: 25, [ELEVADOR]: 50, [FIJA]: 25 };

const { hypot, atan2, abs, PI, round } = Math;

function normal(v) {
  while (v > PI) v -= 2 * PI;
  while (v < -PI) v += 2 * PI;
  return v;
}

function clasifica(d) {
  const g = (d * 180) / PI;
  if (abs(g) < 28) return Giro.RECTO;
  if (abs(g) > 155) return Giro.VUELTA;
  if (g > 55) return Giro.IZQUIERDA;
  if (g > 0) return Giro.LEVE_IZQUIERDA;
  return g < -55 ? Giro.DERECHA : Giro.LEVE_DERECHA;
}

/** Saca siempre el menor, y desempata igual que java.util.PriorityQueue: así las dos apps eligen el mismo camino. */
class Cola {
  #q = [];

  mete(costo, nodo) {
    const q = this.#q;
    let k = q.length;
    while (k > 0) {
      const padre = (k - 1) >>> 1;
      if (costo >= q[padre][0]) break;
      q[k] = q[padre];
      k = padre;
    }
    q[k] = [costo, nodo];
  }

  saca() {
    const q = this.#q;
    const r = q[0];
    const x = q.pop();
    const n = q.length;
    if (n > 0) {
      let k = 0;
      while (k < n >>> 1) {
        let h = 2 * k + 1;
        if (h + 1 < n && q[h][0] > q[h + 1][0]) h++;
        if (x[0] <= q[h][0]) break;
        q[k] = q[h];
        k = h;
      }
      q[k] = x;
    }
    return r;
  }

  get vacia() {
    return this.#q.length === 0;
  }
}

export class Rutas {
  constructor(mall) {
    this.mall = mall;
    this.ady = mall.nodes.map(() => []);
    for (const [a, b, tipo] of mall.edges) {
      const d = hypot(mall.nodes[a][1] - mall.nodes[b][1], mall.nodes[a][2] - mall.nodes[b][2]);
      const costo = tipo === ANDANDO ? d : COSTO[tipo] ?? 30;
      this.ady[a].push({ a: b, tipo, costo });
      this.ady[b].push({ a, tipo, costo });
    }
  }

  #dijkstra(desde, accesible, meta) {
    const n = this.ady.length;
    const dist = new Float64Array(n).fill(Infinity);
    const prev = new Int32Array(n).fill(-1);
    const q = new Cola();
    for (const i of desde) {
      dist[i] = 0;
      q.mete(0, i);
    }
    while (!q.vacia) {
      const [d, u] = q.saca();
      if (d > dist[u]) continue;
      if (meta.has(u)) return { dist, prev, fin: u };
      for (const e of this.ady[u]) {
        if (accesible && (e.tipo === ELECTRICA || e.tipo === FIJA)) continue;
        const nd = d + e.costo;
        if (nd < dist[e.a] - 1e-9) {
          dist[e.a] = nd;
          prev[e.a] = u;
          q.mete(nd, e.a);
        }
      }
    }
    return { dist, prev, fin: -1 };
  }

  /** Cuánto cuesta llegar a cada nodo, para ordenar «lo más cercano». */
  costos(desde, accesible = false) {
    return this.#dijkstra(desde.nodos, accesible, new Set()).dist;
  }

  #tipo(a, b) {
    let m = null;
    for (const e of this.ady[a.nodo]) if (e.a === b.nodo && (!m || e.costo < m.costo)) m = e;
    return m.tipo;
  }

  /** La ruta más corta, o nulo. `accesible` evita las escaleras: solo elevadores. */
  calcular(origen, destino, accesible = false) {
    const { prev, fin } = this.#dijkstra(origen.nodos, accesible, new Set(destino.nodos));
    if (fin < 0) return null;
    const puntos = [];
    for (let u = fin; u !== -1; u = prev[u]) {
      const [piso, x, y] = this.mall.nodes[u];
      puntos.unshift({ piso, x, y, nodo: u });
    }
    const acumulado = [0];
    let espera = 0;
    for (let i = 1; i < puntos.length; i++) {
      const a = puntos[i - 1], b = puntos[i], tipo = this.#tipo(a, b);
      acumulado[i] = acumulado[i - 1] + (tipo === ANDANDO ? hypot(b.x - a.x, b.y - a.y) : 0);
      espera += ESPERA[tipo] ?? 0;
    }
    const otra = this.mall.porId.get(destino.localId)?.alt.find((a) => a.node === fin);
    const llega = otra ? { ...destino, x: otra.x, y: otra.y, piso: otra.floor } : destino;
    const armado = new Instrucciones(this.mall, puntos, acumulado, (a, b) => this.#tipo(a, b)).armar(origen, llega);
    const largo = acumulado.at(-1);
    const segundos = round(largo / 1.15) + espera;
    return {
      puntos, acumulado, ...armado, metros: round(largo), segundos,
      minutos: Math.max(1, Math.ceil(segundos / 60)), origen, destino: llega,
    };
  }
}

/** Convierte los puntos en pocos pasos claros: une curvas del mismo pasillo y giros muy seguidos. */
class Instrucciones {
  constructor(mall, p, ac, tipo) {
    Object.assign(this, { mall, p, ac, tipo, pasos: [], tramos: [], usadas: new Set() });
  }

  #rumbo(i, j) {
    return atan2(this.p[j].y - this.p[i].y, this.p[j].x - this.p[i].x);
  }

  armar(origen, destino) {
    const { p, ac } = this;
    this.usadas.add(destino.nombre).add(origen.nombre);
    let ini = 0, primero = true, giro = Giro.SALIDA, deEspaldas = false;
    const lado = this.#ladoAlSalir(origen);
    if (lado) {
      giro = lado;
      deEspaldas = true;
    }
    const cerrar = (fin) => {
      if (round(ac[fin] - ac[ini]) >= 2 || primero) {
        this.tramos.push({ giro, ini, fin, deEspaldas });
        primero = false;
      }
      deEspaldas = false;
      ini = fin;
    };
    let i = 0;
    while (i < p.length - 1) {
      if (p[i + 1].piso !== p[i].piso) {
        if (i > ini || (primero && ac[i] > 0)) cerrar(i);
        this.#vaciar();
        i = this.#cambioDePiso(i);
        primero = false;
        ini = i;
        giro = Giro.RECTO;
        deEspaldas = false;
        continue;
      }
      // el rumbo se mide con unos 6 m de tolerancia para no anunciar curvas pequeñas
      if (i + 2 < p.length && p[i + 2].piso === p[i + 1].piso) {
        const d = normal(this.#rumbo(i + 1, this.#adelante(i + 1)) - this.#rumbo(this.#atras(i + 1), i + 1));
        const g = clasifica(d);
        if (g !== Giro.RECTO && ac[i + 1] - ac[ini] >= 4) {
          cerrar(i + 1);
          giro = g;
        }
      }
      i++;
    }
    if (ini < p.length - 1 || primero) cerrar(p.length - 1);
    this.#vaciar();
    const u = p.at(-1);
    this.pasos.push({ giro: Giro.LLEGADA, metros: 0, piso: u.piso, desde: ac.at(-1), hasta: ac.at(-1), x: u.x, y: u.y });
    return { pasos: this.pasos, lado: this.#ladoAlLlegar(destino) };
  }

  #ladoAlSalir(o) {
    const { p } = this;
    if (!o.localId || p.length < 2 || p[1].piso !== p[0].piso) return null;
    if (hypot(p[0].x - o.x, p[0].y - o.y) <= 1.5) return null;
    const v = normal(this.#rumbo(0, this.#adelante(0)) - atan2(p[0].y - o.y, p[0].x - o.x));
    if (abs(v) < 0.6 || abs(v) > 2.6) return null;
    return v > 0 ? Giro.IZQUIERDA : Giro.DERECHA;
  }

  #ladoAlLlegar(d) {
    const { p } = this;
    const u = p.at(-1);
    let k = p.length - 2;
    while (k >= 0 && !(p[k].piso === u.piso && hypot(u.x - p[k].x, u.y - p[k].y) >= 1)) k--;
    if (k < 0 || hypot(d.y - u.y, d.x - u.x) <= 2) return null;
    const v = normal(atan2(d.y - u.y, d.x - u.x) - atan2(u.y - p[k].y, u.x - p[k].x));
    if (abs(v) < 0.45 || abs(v) > 2.7) return null;
    return v > 0 ? Giro.IZQUIERDA : Giro.DERECHA;
  }

  #cambioDePiso(i) {
    const { p, ac } = this;
    const t = this.tipo(p[i], p[i + 1]);
    let j = i + 1;
    while (j < p.length - 1 && p[j + 1].piso !== p[j].piso && this.tipo(p[j], p[j + 1]) === t) j++;
    const medio = t === ELEVADOR ? "ELEVADOR" : t === FIJA ? "ESCALERA_FIJA" : "ESCALERA_ELECTRICA";
    const giro =
      medio === "ELEVADOR" ? Giro.ELEVADOR : p[j].piso > p[i].piso ? Giro.ESCALERA_SUBE : Giro.ESCALERA_BAJA;
    this.pasos.push({
      giro, metros: 0, piso: p[i].piso, desde: ac[i], hasta: ac[j], x: p[i].x, y: p[i].y, medio, pisoNuevo: p[j].piso,
    });
    return j;
  }

  #emitir(t) {
    const { ac } = this;
    const metros = round(ac[t.fin] - ac[t.ini]);
    const a = this.p[t.ini];
    const referencia = this.#referencia(ac[t.ini], ac[t.fin], a.piso);
    if (referencia) this.usadas.add(referencia);
    this.pasos.push({
      giro: t.giro, metros, piso: a.piso, desde: ac[t.ini], hasta: ac[t.fin], x: a.x, y: a.y,
      pasillo: metros >= 2 ? this.#pasilloEn(t.ini, t.fin) : null, referencia, deEspaldas: t.deEspaldas,
    });
  }

  #vaciar() {
    const { tramos, ac } = this;
    let k = 1;
    while (k < tramos.length) {
      const a = tramos[k - 1], t = tramos[k];
      const leve = t.giro === Giro.LEVE_DERECHA || t.giro === Giro.LEVE_IZQUIERDA || t.giro === Giro.RECTO;
      if (leve) {
        const pasillo = this.#pasilloEn(t.ini, t.fin);
        if (pasillo !== null && pasillo === this.#pasilloEn(a.fin - 1, a.fin)) {
          tramos[k - 1] = { ...a, fin: t.fin };
          tramos.splice(k, 1);
          continue;
        }
      }
      if (k + 1 < tramos.length && ac[t.fin] - ac[t.ini] < 8) {
        const [s] = tramos.splice(k + 1, 1);
        const g = clasifica(normal(this.#rumbo(s.ini, this.#adelante(s.ini)) - this.#rumbo(this.#atras(t.ini), t.ini)));
        if (g === Giro.RECTO) {
          tramos[k - 1] = { ...a, fin: s.fin };
          tramos.splice(k, 1);
        } else tramos[k] = { giro: g, ini: t.ini, fin: s.fin, deEspaldas: false };
        continue;
      }
      k++;
    }
    tramos.forEach((t) => this.#emitir(t));
    tramos.length = 0;
  }

  #atras(i) {
    const { p, ac } = this;
    let k = i - 1;
    while (k > 0 && ac[i] - ac[k] < 6 && p[k - 1].piso === p[i].piso) k--;
    return k;
  }

  #adelante(i) {
    const { p, ac } = this;
    let k = i + 1;
    while (k < p.length - 1 && ac[k] - ac[i] < 6 && p[k + 1].piso === p[i].piso) k++;
    return k;
  }

  #pasilloEn(a, b) {
    const { p } = this;
    if (a >= b) return null;
    const lineas = this.mall.floors.find((f) => f.id === p[a].piso)?.lines;
    if (!lineas?.length) return null;
    const largo = new Map();
    for (let k = a; k < b; k++) {
      const mx = (p[k].x + p[k + 1].x) / 2, my = (p[k].y + p[k + 1].y) / 2;
      let cerca = null, m = Infinity;
      for (const l of lineas) {
        const d = aLinea(l.pts, mx, my);
        if (d < m) {
          m = d;
          cerca = l;
        }
      }
      if (m <= 4) largo.set(cerca.name, (largo.get(cerca.name) ?? 0) + hypot(p[k + 1].x - p[k].x, p[k + 1].y - p[k].y));
    }
    let mejor = null;
    for (const [n, v] of largo) if (mejor === null || v > largo.get(mejor)) mejor = n;
    return mejor;
  }

  /** La tienda más grande que se ve a mitad del tramo, para dar confianza. Solo locales con posición fiable. */
  #referencia(desde, hasta, piso) {
    const { p, ac } = this;
    if (hasta - desde < 25) return null;
    const nodos = p.filter((k, i) => k.piso === piso && ac[i] >= desde + 6 && ac[i] <= hasta - 3);
    if (!nodos.length) return null;
    let mejor = null, mayor = -1;
    for (const l of this.mall.stores) {
      if (l.conf < 2 || l.kiosk || this.usadas.has(l.name)) continue;
      const e = l.floor === piso ? l : l.alt.find((a) => a.floor === piso);
      if (!e || !nodos.some((k) => k.nodo === e.node || hypot(k.x - e.x, k.y - e.y) < 22)) continue;
      const a = area(l.poly);
      if (a > mayor) {
        mayor = a;
        mejor = l;
      }
    }
    return mejor?.name ?? null;
  }
}

function aLinea(l, x, y) {
  let m = Number.MAX_VALUE;
  for (let i = 0; i < l.length / 2 - 1; i++) {
    const ax = l[2 * i], ay = l[2 * i + 1];
    const dx = l[2 * i + 2] - ax, dy = l[2 * i + 3] - ay;
    const t = Math.min(1, Math.max(0, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy + 1e-9)));
    m = Math.min(m, hypot(ax + t * dx - x, ay + t * dy - y));
  }
  return m;
}

/** En la app las esquinas son números de 32 bits; se redondea igual para que gane la misma tienda. */
export function area(l) {
  const f = Math.fround;
  const n = l.length / 2;
  let s = 0;
  for (let i = 0; i < n; i++) {
    const j = (i + 1) % n;
    s += f(f(f(l[2 * i]) * f(l[2 * j + 1])) - f(f(l[2 * j]) * f(l[2 * i + 1])));
  }
  return abs(s) / 2;
}
