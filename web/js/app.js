// Arranque y navegación. Todo el estado vive en la dirección: así cada pantalla se puede compartir y «atrás» funciona.
//   ?m=metromall              un mall
//   &p=<punto>&a=<destino>    de dónde a dónde: el id de un servicio (como exit-1-1) o de un local
//   &v=lista|origen|mapa      qué se muestra;  &q=, &c= y &s= filtran la lista por texto, categoría o servicio
//   &e=1                      sin escaleras
//   &pantalla=1               para las pantallas táctiles del mall
import { Buscador } from "./buscador.js";
import { h, icono } from "./dom.js";
import { Mall, lugarDeLocal, lugarDePunto } from "./mall.js";
import { Plano } from "./plano.js";
import { Rutas } from "./rutas.js";
import * as vistas from "./vistas.js";
import { puntosDe } from "./vistas.js";

const $ = (id) => document.getElementById(id);
const DATOS = new URL(document.querySelector("meta[name=datos]").content, location.href);
const SEGUNDOS_QUIETO = 60;
const AVISO_ANTES = 10;

const app = {
  malls: [],
  abiertos: new Map(),
  quiosco: false,
  urlBase: "",

  /** Lo que dice la dirección. */
  get q() {
    return Object.fromEntries(new URLSearchParams(location.search));
  },

  /** Cambia la dirección y redibuja. Un valor nulo quita ese dato; `reemplaza` no deja huella en «atrás». */
  ve(cambios, { reemplaza = false } = {}) {
    const q = new URLSearchParams(location.search);
    for (const [k, v] of Object.entries(cambios)) v === null || v === "" ? q.delete(k) : q.set(k, v);
    history[reemplaza ? "replaceState" : "pushState"]({ propia: true }, "", `?${q}`);
    dibuja({ foco: !reemplaza });
  },

  atras(cambios) {
    // si se llegó por un enlace no hay a dónde volver dentro de la página
    if (history.state?.propia && !app.quiosco) history.back();
    else app.ve(cambios);
  },

  avisa(texto) {
    $("aviso").textContent = texto;
    clearTimeout(app.reloj);
    app.reloj = setTimeout(() => ($("aviso").textContent = ""), 6000);
  },

  plano: null,
  muestraPlano(estado, puntos, max) {
    actual = estado;
    app.plano.muestra(estado);
    botonesDePiso();
    app.plano.encuadra(puntos, max);
  },
};

let actual = {};

async function lee(archivo) {
  const r = await fetch(new URL(archivo, DATOS));
  if (!r.ok) throw new Error(`${archivo}: ${r.status}`);
  return r.json();
}

async function abre(id) {
  if (!app.abiertos.has(id)) {
    const mall = new Mall(await lee(app.malls.find((m) => m.id === id).file));
    app.abiertos.set(id, {
      mall, rutas: new Rutas(mall), buscador: new Buscador(mall.stores),
      /** El local o el servicio con ese id, como extremo de una ruta. */
      lugar(x) {
        if (mall.porId.has(x)) return lugarDeLocal(mall.porId.get(x));
        return mall.puntoPorId.has(x) ? lugarDePunto(mall.puntoPorId.get(x)) : null;
      },
    });
  }
  return app.abiertos.get(id);
}

let turno = 0;

async function dibuja({ foco = true } = {}) {
  const mio = ++turno;
  const q = app.q;
  app.quiosco = q.pantalla === "1";
  document.documentElement.classList.toggle("pantalla", app.quiosco);
  let vista;
  try {
    if (!app.malls.length) {
      const [lista, config] = await Promise.all([lee("manifest.json"), lee("config.json").catch(() => ({}))]);
      app.malls = lista.malls;
      app.urlBase = /^https:\/\//.test(config.url_base ?? "") ? config.url_base : "";
    }
    if (!app.malls.some((m) => m.id === q.m)) {
      if (q.m) app.avisa("No conocemos ese mall. Escoge uno de la lista.");
      vista = vistas.malls(app);
    } else {
      const a = await abre(q.m);
      if (mio !== turno) return;
      app.plano.abre(a.mall);
      vista = elige(a, q);
    }
  } catch (e) {
    console.error(e);
    vista = vistas.error(() => dibuja());
  }
  if (mio !== turno) return;
  const { nombre, titulo, contenido, mapa } = vista;
  document.body.dataset.vista = nombre;
  document.title = titulo ? `${titulo} · RutaMall+` : "RutaMall+";
  const panel = $("panel");
  const escribiendo = panel.contains(document.activeElement) && document.activeElement.id === "buscar";
  panel.replaceChildren(...contenido);
  $("mapa").hidden = !mapa;
  $("creditos").replaceChildren("© ", vistas.enlaceOsm(app));
  if (mapa) {
    $("plano").setAttribute("aria-label", `Plano de ${app.plano.mall.name}. Usa la búsqueda para encontrar un local.`);
    app.muestraPlano(...mapa);
  }
  if (escribiendo || (foco && nombre === "lista" && "q" in q && !app.quiosco)) enfocaBusqueda();
  else if (foco) {
    panel.scrollTop = 0;
    scrollTo(0, 0);
    panel.focus({ preventScroll: true });
  }
}

/** La pantalla que corresponde a la dirección. Los datos que ya no existen se avisan y se ignoran. */
function elige(a, q) {
  const origen = q.p ? a.lugar(q.p) : null;
  const destino = q.a ? a.lugar(q.a) : null;
  if (q.p && !origen) app.avisa("No conocemos ese punto. Busca una tienda que tengas al frente.");
  if (q.a && !destino) app.avisa("Ese lugar ya no está en el mapa.");
  const c = { app, ...a, q, origen, destino };
  if (q.v === "origen" && destino) return vistas.origen(c);
  if (origen && destino) return vistas.ruta(c);
  if (destino) return vistas.ficha(c);
  if (q.v === "lista") return vistas.lista(c);
  if (q.v === "mapa") return vistas.mapa(c);
  return vistas.inicio(c);
}

function enfocaBusqueda() {
  const b = $("buscar");
  b?.focus();
  b?.setSelectionRange(b.value.length, b.value.length);
}

const corto = (n) =>
  n.startsWith("Planta Baja") ? "PB" : n.startsWith("Planta Alta") ? "PA" : n.startsWith("Sótano") ? "S" : null;

function botonesDePiso() {
  const { mall, piso } = app.plano;
  const conRuta = new Set(actual.ruta?.puntos.map((p) => p.piso));
  const pone = (id) => {
    app.plano.piso = id;
    app.plano.encuadra(actual.ruta ? puntosDe(actual.ruta, id) : null);
    botonesDePiso();
    document.querySelector("#pisos [aria-checked=true]")?.focus();
  };
  $("pisos").replaceChildren(
    ...[...mall.floors].sort((a, b) => b.id - a.id).map((f) =>
      h("button", {
        type: "button", role: "radio", "aria-checked": String(f.id === piso), "aria-label": f.name, title: f.name,
        class: conRuta.has(f.id) ? "con-ruta" : null, alTocar: () => pone(f.id),
      }, corto(f.name) ?? `N${f.name.match(/\d/)?.[0] ?? { Primer: 1, Segundo: 2, Tercer: 3 }[f.name.split(" ")[0]] ?? f.id}`)),
  );
}

/** En una pantalla del mall, tras un minuto sin que nadie toque nada se vuelve al comienzo para la próxima persona. */
function vuelveSola() {
  let quieto = 0;
  const reinicia = () => {
    if (quieto > SEGUNDOS_QUIETO - AVISO_ANTES) $("aviso").textContent = "";
    quieto = 0;
  };
  for (const e of ["pointerdown", "keydown", "wheel"]) addEventListener(e, reinicia, { passive: true, capture: true });
  setInterval(() => {
    if (!app.quiosco) return;
    const { m, p, a, v } = app.q;
    if (!a && !v) return;
    quieto++;
    const faltan = SEGUNDOS_QUIETO - quieto;
    if (faltan <= 0) {
      quieto = 0;
      $("aviso").textContent = "";
      const q = new URLSearchParams({ pantalla: "1", m, ...(p && app.fijo === p ? { p } : {}) });
      history.replaceState({ propia: true }, "", `?${q}`);
      dibuja();
    } else if (faltan <= AVISO_ANTES) $("aviso").textContent = `Toca la pantalla para seguir aquí. Vuelve al inicio en ${faltan}…`;
  }, 1000);
}

app.plano = new Plano($("plano"), {
  alTocar: (id) => app.ve({ a: id, v: null, q: null, c: null, s: null }),
  derecha: () => $("pisos").offsetWidth,
});
// el punto con el que se abrió la página: en una pantalla del mall es donde está instalada
app.fijo = app.q.p ?? null;
$("controles").append(
  ...[["mas", "Acercar", () => app.plano.acerca(1.5)], ["menos", "Alejar", () => app.plano.acerca(1 / 1.5)],
    ["centrar", "Ver completo", () => app.plano.encuadra(actual.ruta ? puntosDe(actual.ruta, app.plano.piso) : null)]]
    .map(([i, t, f]) => h("button", { type: "button", "aria-label": t, title: t, alTocar: f }, icono(i))),
);
addEventListener("popstate", () => dibuja());
vuelveSola();
dibuja({ foco: false });
