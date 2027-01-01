// El plano de un piso, dibujado en un lienzo. Se mueve con el dedo, el ratón, la rueda o las flechas.
import { ICONOS } from "./iconos.js";
import { CATEGORIAS, SERVICIOS } from "./mall.js";
import { area } from "./rutas.js";

const CLARO = {
  fondo: "#E4EAF6", edificio: "#F6F8FD", borde: "#B9C5DE", suelo: "#FFFFFF", vacio: "#DDE4F1", texto: "#101B3B",
  halo: "#FFFFFF", mezcla: 0.22,
};
const OSCURO = {
  fondo: "#0A1024", edificio: "#141E3E", borde: "#33426F", suelo: "#22305C", vacio: "#1A2548", texto: "#FFFFFF",
  halo: "#0A1024", mezcla: 0.38,
};
const COBALTO = "#2546E0", SOL = "#FFC531", CORAL = "#D93A2F", TURQUESA = "#00786D";
const MAX_ZOOM = 40;

function camino(puntos, p = new Path2D()) {
  for (let i = 0; i < puntos.length; i += 2) i ? p.lineTo(puntos[i], puntos[i + 1]) : p.moveTo(puntos[0], puntos[1]);
  p.closePath();
  return p;
}

function mezcla(hex, otro, t) {
  const c = (h, i) => parseInt(h.slice(i, i + 2), 16);
  return `rgb(${[1, 3, 5].map((i) => Math.round(c(hex, i) * (1 - t) + c(otro, i) * t)).join()})`;
}

function dentro(l, x, y) {
  let si = false;
  for (let i = 0, j = l.length - 2; i < l.length; j = i, i += 2)
    if (l[i + 1] > y !== l[j + 1] > y && x < ((l[j] - l[i]) * (y - l[i + 1])) / (l[j + 1] - l[i + 1]) + l[i]) si = !si;
  return si;
}

export class Plano {
  /** `alTocar` recibe el id de un local o de un servicio; `derecha` dice cuánto tapan los botones de ese lado. */
  constructor(lienzo, { alTocar, derecha }) {
    this.derecha = derecha;
    this.lienzo = lienzo;
    this.k = lienzo.getContext("2d");
    this.alTocar = alTocar;
    this.oscuro = matchMedia("(prefers-color-scheme: dark)");
    this.quieto = matchMedia("(prefers-reduced-motion: reduce)");
    this.iconos = Object.fromEntries(Object.entries(ICONOS).map(([n, d]) => [n, new Path2D(d)]));
    this.anchos = new Map();
    this.vista = { cx: 0, cy: 0, zoom: 1 };
    this.estado = {};
    this.oscuro.addEventListener("change", () => this.pinta());
    new ResizeObserver(() => this.#mide()).observe(lienzo);
    document.fonts?.ready.then(() => {
      this.anchos.clear();
      this.pinta();
    });
    this.#gestos();
  }

  abre(mall) {
    if (this.mall === mall) return;
    this.mall = mall;
    this.pisos = new Map(mall.floors.map((f) => [f.id, this.#prepara(f)]));
    this.piso = mall.floors.find((f) => f.id >= 1)?.id ?? mall.floors[0].id;
    this.centrado = null;
  }

  #prepara(f) {
    const formas = this.mall.stores
      .flatMap((l) => [l, ...l.alt.map((a) => ({ ...l, ...a, otra: true }))])
      .filter((l) => l.floor === f.id)
      .map((l) => ({ l, camino: camino(l.poly), area: area(l.poly) }))
      .sort((a, b) => b.area - a.area);
    const vacios = new Path2D();
    f.blocks.forEach((b) => camino(b, vacios));
    const suelos = f.walk.map((w) => {
      const p = camino(w.ext);
      (w.holes ?? []).forEach((a) => camino(a, p));
      return p;
    });
    return {
      contorno: camino(f.outline), esquinas: f.outline, vacios, suelos, formas, rotulos: f.labels ?? [],
      servicios: this.mall.pois.filter((p) => p.floor === f.id),
    };
  }

  /** Cambia lo que se ve: { piso, elegido, servicio, categoria, ruta, paso, aqui } */
  muestra(estado) {
    this.estado = estado;
    if (estado.piso !== undefined) this.piso = estado.piso;
    this.#anima();
    this.pinta();
  }

  /** Acerca el plano a estos puntos [x, y] o, sin ellos, a todo el piso. */
  encuadra(puntos, max = 9) {
    this.centrado = { puntos, max };
    const { ancho, alto } = this;
    if (!ancho || !alto || !this.mall) return;
    const l = puntos ?? pares(this.pisos.get(this.piso).esquinas);
    const xs = l.map((p) => p[0]), ys = l.map((p) => p[1]);
    const x0 = Math.min(...xs), x1 = Math.max(...xs), y0 = Math.min(...ys), y1 = Math.max(...ys);
    const aire = Math.min(56, ancho * 0.08);
    // a la derecha van los botones de piso: la ruta no debe quedar debajo
    const botones = this.derecha?.() ?? 0;
    const zoom = Math.min(
      max, (ancho - botones - 2 * aire) / Math.max(1, x1 - x0), (alto - 2 * aire) / Math.max(1, y1 - y0),
    );
    this.#vuela({ cx: (x0 + x1) / 2 + botones / 2 / zoom, cy: (y0 + y1) / 2, zoom });
  }

  acerca(factor, x = this.ancho / 2, y = this.alto / 2) {
    const antes = this.#aMetros(x, y);
    this.vista.zoom = Math.min(MAX_ZOOM, Math.max(0.3, this.vista.zoom * factor));
    const ahora = this.#aMetros(x, y);
    this.vista.cx += antes.x - ahora.x;
    this.vista.cy += antes.y - ahora.y;
    this.centrado = null;
    this.pinta();
  }

  #vuela(fin) {
    const ini = { ...this.vista };
    const t0 = performance.now();
    cancelAnimationFrame(this.vuelo);
    if (this.quieto.matches || !this.yaSeVio) {
      this.yaSeVio = true;
      this.vista = fin;
      this.pinta();
      return;
    }
    const paso = (ahora) => {
      const t = Math.min(1, (ahora - t0) / 450);
      const s = 1 - (1 - t) ** 3;
      this.vista = {
        cx: ini.cx + (fin.cx - ini.cx) * s, cy: ini.cy + (fin.cy - ini.cy) * s, zoom: ini.zoom * (fin.zoom / ini.zoom) ** s,
      };
      this.pinta();
      if (t < 1) this.vuelo = requestAnimationFrame(paso);
    };
    this.vuelo = requestAnimationFrame(paso);
  }

  #mide() {
    const r = this.lienzo.getBoundingClientRect();
    if (!r.width || !r.height) return;
    this.ancho = r.width;
    this.alto = r.height;
    this.dpr = Math.min(3, devicePixelRatio || 1);
    this.lienzo.width = Math.round(r.width * this.dpr);
    this.lienzo.height = Math.round(r.height * this.dpr);
    if (this.centrado) {
      this.yaSeVio = false;
      this.encuadra(this.centrado.puntos, this.centrado.max);
    }
    this.#dibuja();
  }

  #aPantalla(x, y) {
    const { cx, cy, zoom } = this.vista;
    return { x: (x - cx) * zoom + this.ancho / 2, y: (cy - y) * zoom + this.alto / 2 };
  }

  #aMetros(x, y) {
    const { cx, cy, zoom } = this.vista;
    return { x: cx + (x - this.ancho / 2) / zoom, y: cy - (y - this.alto / 2) / zoom };
  }

  pinta() {
    this.pedido ??= requestAnimationFrame(() => {
      this.pedido = null;
      this.#dibuja();
    });
  }

  /** Solo la línea de la ruta se mueve, y solo si la persona no pidió menos movimiento. */
  #anima() {
    clearInterval(this.reloj);
    if (this.estado.ruta && !this.quieto.matches) this.reloj = setInterval(() => document.hidden || this.pinta(), 50);
  }

  #dibuja() {
    if (!this.mall || !this.ancho) return;
    const { k, vista, estado } = this;
    const d = this.pisos.get(this.piso);
    const col = this.oscuro.matches ? OSCURO : CLARO;
    const z = vista.zoom;
    k.setTransform(this.dpr, 0, 0, this.dpr, 0, 0);
    k.fillStyle = col.fondo;
    k.fillRect(0, 0, this.ancho, this.alto);
    k.save();
    k.translate(this.ancho / 2 - vista.cx * z, this.alto / 2 + vista.cy * z);
    k.scale(z, -z);
    k.lineJoin = k.lineCap = "round";
    k.fillStyle = col.edificio;
    k.fill(d.contorno);
    k.strokeStyle = col.borde;
    k.lineWidth = 1.6 / z;
    k.stroke(d.contorno);
    k.fillStyle = col.vacio;
    k.fill(d.vacios);
    k.fillStyle = col.suelo;
    d.suelos.forEach((s) => k.fill(s, "evenodd"));
    for (const f of d.formas) {
      const elegida = f.l.id === estado.elegido;
      const fuera = estado.categoria && f.l.cat !== estado.categoria;
      k.fillStyle = mezcla(CATEGORIAS[f.l.cat][1], col.edificio, elegida ? 0 : fuera ? 0.84 : col.mezcla);
      k.fill(f.camino);
      k.strokeStyle = elegida ? col.texto : col.suelo;
      k.lineWidth = (elegida ? 3 : 1.2) / z;
      k.stroke(f.camino);
    }
    k.restore();
    const ocupado = [];
    if (estado.ruta) this.#ruta(col);
    this.#rotulos(d, col, ocupado);
    this.#marcas();
  }

  #rotulos(d, col, ocupado) {
    const { k, vista, estado } = this;
    const z = vista.zoom;
    const letra = Math.max(12, parseFloat(getComputedStyle(document.documentElement).fontSize) * 0.75);
    const choca = (r) => ocupado.some((o) => o[0] < r[2] && o[2] > r[0] && o[1] < r[3] && o[3] > r[1]);
    const fuera = (s) => s.x < -40 || s.y < -40 || s.x > this.ancho + 40 || s.y > this.alto + 40;
    const ancho = (t) => {
      if (!this.anchos.has(t)) {
        k.font = "700 100px Figtree, sans-serif";
        this.anchos.set(t, k.measureText(t).width / 100);
      }
      return this.anchos.get(t);
    };
    const texto = (t, s, tam) => {
      const w = ancho(t) * tam;
      const r = [s.x - w / 2 - 3, s.y - tam * 0.62, s.x + w / 2 + 3, s.y + tam * 0.62];
      if (choca(r)) return false;
      ocupado.push(r);
      k.font = `700 ${tam}px Figtree, sans-serif`;
      k.textAlign = "center";
      k.lineJoin = "round";
      k.lineWidth = tam * 0.28;
      k.strokeStyle = col.halo;
      k.strokeText(t, s.x, s.y + tam * 0.35);
      k.fillStyle = col.texto;
      k.fillText(t, s.x, s.y + tam * 0.35);
      return true;
    };
    const elegida = d.formas.find((f) => f.l.id === estado.elegido);
    if (elegida) texto(elegida.l.name, this.#aPantalla(elegida.l.x, elegida.l.y), letra * 1.25);
    for (const p of d.servicios) {
      const pedido = p.kind === estado.servicio || p.id === estado.elegido;
      const s = this.#aPantalla(p.x, p.y);
      if (fuera(s) || !(pedido || z > 1.35 || (p.kind === "exit" && z > 0.7))) continue;
      const r = (letra / 12) * (pedido ? 14 : z > 2.4 ? 10 : 8);
      const caja = [s.x - r - 2, s.y - r - 2, s.x + r + 2, s.y + r + 2];
      if (!pedido && choca(caja)) continue;
      ocupado.push(caja);
      this.#chapa(s, p.kind, SERVICIOS[p.kind]?.[1] ?? "#7A4B12", r, col);
    }
    for (const f of d.formas) {
      if (f === elegida || (estado.categoria && f.l.cat !== estado.categoria)) continue;
      const s = this.#aPantalla(f.l.x, f.l.y);
      const lado = Math.sqrt(f.area) * z;
      if (fuera(s) || (lado < 13 && !estado.categoria)) continue;
      if (ancho(f.l.name) * letra <= lado * 1.25 || (estado.categoria && z > 1.6) || z > 11)
        if (texto(f.l.name, s, letra)) continue;
      if (lado > 17 && !choca([s.x - 7, s.y - 7, s.x + 7, s.y + 7])) this.#icono(s, f.l.cat, 13, col.texto, 0.75);
    }
  }

  #icono(s, nombre, lado, color, opaco = 1) {
    const { k } = this;
    k.save();
    k.globalAlpha = opaco;
    k.translate(s.x - lado / 2, s.y - lado / 2);
    k.scale(lado / 24, lado / 24);
    k.fillStyle = color;
    k.fill(this.iconos[nombre] ?? this.iconos.lugar);
    k.restore();
  }

  #chapa(s, nombre, color, r, col) {
    const { k } = this;
    k.beginPath();
    k.arc(s.x, s.y, r + 1.8, 0, 7);
    k.fillStyle = col.halo;
    k.fill();
    k.beginPath();
    k.arc(s.x, s.y, r, 0, 7);
    k.fillStyle = color;
    k.fill();
    this.#icono(s, nombre, r * 1.24, "#FFFFFF");
  }

  #ruta(col) {
    const { k, estado } = this;
    const { puntos, acumulado } = estado.ruta;
    const paso = estado.paso;
    const g = 7;
    const trazo = (i, j, color, ancho, raya) => {
      k.beginPath();
      for (let n = i; n <= j; n++) {
        const s = this.#aPantalla(puntos[n].x, puntos[n].y);
        n === i ? k.moveTo(s.x, s.y) : k.lineTo(s.x, s.y);
      }
      k.strokeStyle = color;
      k.lineWidth = ancho;
      if (raya) {
        k.setLineDash([g * 0.2, g * 2.4]);
        k.lineDashOffset = this.quieto.matches ? 0 : -((performance.now() / 1100) % 1) * g * 2.6;
      }
      k.stroke();
      k.setLineDash([]);
    };
    k.lineCap = k.lineJoin = "round";
    for (let i = 0; i < puntos.length; i++) {
      if (puntos[i].piso !== this.piso) continue;
      let j = i;
      while (j + 1 < puntos.length && puntos[j + 1].piso === this.piso) j++;
      if (j > i) {
        trazo(i, j, col.halo, g * 1.85);
        trazo(i, j, COBALTO, g);
        // lo que ya se caminó queda en gris
        let h = i;
        while (paso && h < j && acumulado[h + 1] <= paso.desde + 0.01) h++;
        if (h > i) trazo(i, h, "#9AA7C4", g);
        if (h < j) trazo(h, j, SOL, g * 0.42, true);
      }
      i = j;
    }
  }

  #marcas() {
    const { k, estado } = this;
    const aqui = estado.aqui;
    if (aqui?.piso === this.piso) {
      const s = this.#aPantalla(aqui.x, aqui.y);
      for (const [r, c] of [[12, "#FFFFFF"], [8.5, TURQUESA]]) {
        k.beginPath();
        k.arc(s.x, s.y, r, 0, 7);
        k.fillStyle = c;
        k.fill();
      }
    }
    const fin = estado.ruta?.destino ?? estado.marca;
    if (fin && fin.piso === this.piso) {
      const s = this.#aPantalla(fin.x, fin.y);
      k.save();
      k.shadowColor = "rgba(0,0,0,.35)";
      k.shadowBlur = 5;
      this.#icono({ x: s.x, y: s.y - 19 }, "lugar", 46, "#FFFFFF");
      k.restore();
      this.#icono({ x: s.x, y: s.y - 19 }, "lugar", 40, CORAL);
    }
  }

  #toca(x, y) {
    const d = this.pisos.get(this.piso);
    const q = this.#aMetros(x, y);
    const lejos = (p) => {
      const s = this.#aPantalla(p.x, p.y);
      return Math.hypot(s.x - x, s.y - y);
    };
    const directa = d.formas.findLast((f) => dentro(f.l.poly, q.x, q.y));
    const cerca = d.servicios
      .filter((p) => this.vista.zoom > 1.35 || p.kind === this.estado.servicio)
      .sort((a, b) => lejos(a) - lejos(b))[0];
    if (cerca && lejos(cerca) < 20 && (!directa || directa.area > 60)) return this.alTocar(cerca.id);
    const f = directa ?? d.formas.filter((f) => lejos(f.l) < 20).sort((a, b) => lejos(a.l) - lejos(b.l))[0];
    if (f) this.alTocar(f.l.id);
  }

  #gestos() {
    const { lienzo } = this;
    const dedos = new Map();
    let movido = 0;
    const donde = (e) => {
      const r = lienzo.getBoundingClientRect();
      return { x: e.clientX - r.left, y: e.clientY - r.top };
    };
    lienzo.addEventListener("pointerdown", (e) => {
      lienzo.setPointerCapture(e.pointerId);
      if (!dedos.size) movido = 0;
      dedos.set(e.pointerId, donde(e));
      cancelAnimationFrame(this.vuelo);
    });
    lienzo.addEventListener("pointermove", (e) => {
      const antes = dedos.get(e.pointerId);
      if (!antes) return;
      const ahora = donde(e);
      const otro = [...dedos].find(([id]) => id !== e.pointerId)?.[1];
      // un dedo nunca está quieto del todo: hasta 6 puntos sigue siendo un toque
      movido = Math.max(movido, Math.hypot(ahora.x - antes.x, ahora.y - antes.y));
      if (movido < 6) return;
      const reparte = otro ? 2 : 1;
      this.vista.cx -= (ahora.x - antes.x) / reparte / this.vista.zoom;
      this.vista.cy += (ahora.y - antes.y) / reparte / this.vista.zoom;
      this.centrado = null;
      dedos.set(e.pointerId, ahora);
      if (otro) {
        const d0 = Math.hypot(antes.x - otro.x, antes.y - otro.y), d1 = Math.hypot(ahora.x - otro.x, ahora.y - otro.y);
        if (d0 > 1) this.acerca(d1 / d0, (ahora.x + otro.x) / 2, (ahora.y + otro.y) / 2);
      }
      this.pinta();
    });
    const suelta = (e) => {
      if (!dedos.delete(e.pointerId)) return;
      if (e.type === "pointerup" && movido < 6 && !dedos.size) {
        const s = donde(e);
        this.#toca(s.x, s.y);
      }
    };
    lienzo.addEventListener("pointerup", suelta);
    lienzo.addEventListener("pointercancel", suelta);
    lienzo.addEventListener("wheel", (e) => {
      e.preventDefault();
      const s = donde(e);
      this.acerca(Math.exp(-e.deltaY * (e.deltaMode ? 0.05 : 0.0016)), s.x, s.y);
    }, { passive: false });
    lienzo.addEventListener("keydown", (e) => {
      const m = 70 / this.vista.zoom;
      const mueve = { ArrowLeft: [-m, 0], ArrowRight: [m, 0], ArrowUp: [0, m], ArrowDown: [0, -m] }[e.key];
      if (mueve) {
        this.vista.cx += mueve[0];
        this.vista.cy += mueve[1];
        this.centrado = null;
        this.pinta();
      } else if (e.key === "+" || e.key === "=") this.acerca(1.4);
      else if (e.key === "-") this.acerca(1 / 1.4);
      else return;
      e.preventDefault();
    });
  }
}

const pares = (l) => Array.from({ length: l.length / 2 }, (_, i) => [l[2 * i], l[2 * i + 1]]);
