// Lo que se ve en cada pantalla. Cada función devuelve { nombre, titulo, contenido, mapa }.
// `mapa` es lo que se le pide al plano: [estado, puntos que deben verse, acercamiento máximo].
import { chapa, fuerte, h, icono, oscuro } from "./dom.js";
import { Frases, distancia } from "./frases.js";
import { apertura, semana } from "./horario.js";
import { CATEGORIAS, SERVICIOS } from "./mall.js";
import { qrcode } from "../terceros/qrcode.mjs";

const SIN_CAMINO = 1e6;
const GIROS = {
  SALIDA: "recto", RECTO: "recto", IZQUIERDA: "izquierda", DERECHA: "derecha", LEVE_IZQUIERDA: "leve_izquierda",
  LEVE_DERECHA: "leve_derecha", VUELTA: "vuelta", ELEVADOR: "elevator", LLEGADA: "lugar",
};

const boton = (clase, i, texto, alTocar, extra = {}) =>
  h("button", { type: "button", class: clase, alTocar, ...extra }, i && icono(i), h("span", {}, texto));

const volver = (app, cambios) => h("button", {
  type: "button", class: "redondo", "aria-label": "Atrás", alTocar: () => app.atras(cambios),
}, icono("atras"));

const plural = (n, uno, varios) => `${n} ${n === 1 ? uno : varios}`;

/** La cabecera oscura con las líneas de colores. */
const cabeza = (atributos, ...hijos) => h("header", { ...atributos, class: `cabeza ${atributos.class ?? ""}` },
  h("div", { class: "mola", "aria-hidden": "true" }), ...hijos);

const fila = ([nombreIcono, color], titulo, detalle, alTocar, fin = icono("sigue")) =>
  h("li", {}, h("button", { type: "button", class: "fila", alTocar }, chapa(nombreIcono, color),
    h("span", { class: "textos" }, h("strong", {}, titulo), detalle && h("small", {}, detalle)), fin));

const filaLocal = (mall, l, alTocar, detalle = "") =>
  fila([l.cat, CATEGORIAS[l.cat][1]], l.name,
    [mall.nombrePiso(l.floor), l.unit && `Local ${l.unit}`, detalle].filter(Boolean).join(" · "), alTocar);

/** En una pantalla del mall es solo texto: quien tocara un enlace no tendría cómo volver. */
export const enlaceOsm = (app) => {
  const texto = "colaboradores de OpenStreetMap";
  return app.quiosco ? texto
    : h("a", { href: "https://www.openstreetmap.org/copyright", target: "_blank", rel: "noopener" }, texto);
};

const creditos = (app) => h("footer", {},
  h("p", {}, "Edificios y puntos: © ", enlaceOsm(app), ". Directorios: páginas públicas de cada mall."),
  h("p", {}, "RutaMall+ no está afiliada a los malls ni a las tiendas."));

const caja = (valor, alEscribir, pista) => h("label", { class: "buscar" }, icono("buscar"),
  h("input", {
    id: "buscar", type: "search", value: valor, placeholder: pista, "aria-label": pista, autocomplete: "off",
    autocapitalize: "off", spellcheck: "false", enterkeyhint: "search", alEscribir: (e) => alEscribir(e.target.value),
  }));

export function malls(app) {
  return {
    nombre: "malls",
    contenido: [
      cabeza({}, h("p", { class: "marca" }, "RutaMall+"), h("h1", {}, "¿En qué mall estás?"),
        h("p", {}, "Te llevamos a cualquier tienda por el camino más corto.")),
      h("ul", { class: "tarjetas" }, app.malls.map((m) =>
        fila(["tienda", m.color], m.name,
          [plural(m.stores, "local", "locales"), apertura(m.hours)?.texto].filter(Boolean).join(" · "),
          () => app.ve({ m: m.id })))),
      creditos(app),
    ],
  };
}

export const error = (reintenta) => ({
  nombre: "error",
  titulo: "Sin conexión",
  contenido: [cabeza({}, h("h1", {}, "No pudimos abrir los mapas"), h("p", {}, "Revisa tu internet y prueba otra vez.")),
    h("div", { class: "cuerpo" }, boton("sol", null, "Intentar otra vez", reintenta))],
});

export function inicio({ app, mall, origen }) {
  const cuantos = {};
  mall.stores.forEach((l) => (cuantos[l.cat] = (cuantos[l.cat] ?? 0) + 1));
  const categorias = Object.keys(cuantos).sort((a, b) => cuantos[b] - cuantos[a]);
  const atajos = ["wc", "atm", "elevator", "info"].filter((k) => mall.pois.some((p) => p.kind === k));
  return {
    nombre: "inicio",
    titulo: mall.name,
    contenido: [
      cabeza({},
        app.quiosco ? h("p", { class: "marca" }, mall.name)
          : h("button", { type: "button", class: "elige-mall", alTocar: () => app.ve({ m: null, p: null }) },
            h("span", {}, h("strong", {}, mall.name), h("small", {}, apertura(mall.hours)?.texto ?? "")), icono("abajo")),
        h("h1", {}, "¿A dónde quieres ir?"),
        origen && h("p", { class: "aqui" }, icono("lugar"), `Estás en ${origen.nombre}`),
        h("button", { type: "button", class: "buscar falso", alTocar: () => app.ve({ v: "lista", q: " " }) },
          icono("buscar"), "Busca una tienda o un producto")),
      h("nav", { class: "atajos", "aria-label": "Servicios" }, atajos.map((k) =>
        h("button", { type: "button", alTocar: () => app.ve({ v: "lista", s: k }) },
          chapa(k, SERVICIOS[k][1]), SERVICIOS[k][0]))),
      h("div", { class: "cuerpo" },
        boton("borde solo-movil", "mapa", "Ver el mapa", () => app.ve({ v: "mapa" })),
        h("h2", {}, "¿Qué buscas?"),
        h("div", { class: "fichas" }, categorias.map((c) =>
          h("button", { type: "button", alTocar: () => app.ve({ v: "lista", c }) }, chapa(c, CATEGORIAS[c][1]),
            CATEGORIAS[c][0], h("small", {}, String(cuantos[c])))))),
      creditos(app),
    ],
    mapa: [{ piso: origen?.piso, aqui: origen }, null],
  };
}

export function mapa({ app, mall, origen }) {
  return {
    nombre: "mapa",
    titulo: `Mapa de ${mall.name}`,
    contenido: [h("h1", { class: "oculto" }, `Mapa de ${mall.name}`), h("div", { class: "barra" }, volver(app, { v: null }),
      h("button", { type: "button", class: "buscar falso", alTocar: () => app.ve({ v: "lista", q: " " }) },
        icono("buscar"), "Busca una tienda"))],
    mapa: [{ piso: origen?.piso, aqui: origen }, null],
  };
}

/** Resultados de una búsqueda, una categoría o un servicio. Con un punto de partida, primero lo más cercano. */
export function lista({ app, mall, rutas, buscador, q, origen }) {
  const abre = (id) => app.ve({ a: id, v: null, q: null, c: null, s: null });
  if (q.s in SERVICIOS) return servicios({ app, mall, rutas, q, origen }, abre);
  const texto = (q.q ?? "").trim();
  const categoria = q.c in CATEGORIAS ? q.c : null;
  let l = buscador.buscar(texto, { categoria, limite: 200 });
  if (categoria && !texto && origen) l = porCercania(l, rutas, origen, (x) => [x.node, ...x.alt.map((a) => a.node)]);
  const pista = categoria ? `Buscar en ${CATEGORIAS[categoria][0]}` : "Busca una tienda o un producto";
  return {
    nombre: "lista",
    titulo: texto || (categoria ? CATEGORIAS[categoria][0] : "Buscar"),
    contenido: [
      h("h1", { class: "oculto" }, categoria ? CATEGORIAS[categoria][0] : "Buscar"),
      h("div", { class: "barra" }, volver(app, { v: null, q: null, c: null }),
        caja(texto, (t) => app.ve({ q: t || " " }, { reemplaza: true }), pista)),
      h("div", { class: "cuerpo" },
        h("p", { class: "cuenta", role: "status" }, l.length
          ? `${plural(l.length, "local", "locales")} en ${mall.short}`
          : `No encontramos «${texto}» en ${mall.short}. Prueba con otra palabra.`),
        h("ul", { class: "filas" }, l.map((x) => filaLocal(mall, x, () => abre(x.id))))),
    ],
    mapa: [{ piso: origen?.piso, categoria, aqui: origen }, null],
  };
}

function servicios({ app, mall, rutas, q, origen }, abre) {
  const [titulo, color] = SERVICIOS[q.s];
  let l = mall.pois.filter((p) => p.kind === q.s);
  if (origen) l = porCercania(l, rutas, origen, (x) => [x.node]);
  return {
    nombre: "lista",
    titulo,
    contenido: [
      h("div", { class: "barra" }, volver(app, { v: null, s: null }), h("h1", {}, titulo)),
      h("div", { class: "cuerpo" }, h("ul", { class: "filas" }, l.map((p) =>
        fila([p.kind, color], p.name, mall.nombrePiso(p.floor), () => abre(p.id))))),
    ],
    mapa: [{ piso: origen?.piso ?? l[0]?.floor, servicio: q.s, aqui: origen }, null],
  };
}

function porCercania(l, rutas, origen, nodos) {
  const costo = rutas.costos(origen);
  const c = new Map(l.map((x) => [x, Math.min(...nodos(x).map((n) => costo[n]))]));
  return [...l].sort((a, b) => c.get(a) - c.get(b));
}

const sitio = (url) => {
  try {
    const u = new URL(url);
    return u.protocol === "https:" ? u : null;
  } catch {
    return null;
  }
};

export function ficha({ app, mall, q, destino }) {
  const l = mall.porId.get(q.a);
  const p = mall.puntoPorId.get(q.a);
  const [tipo, tono, clave] = l ? [...CATEGORIAS[l.cat].slice(0, 2), l.cat] : [...SERVICIOS[p.kind].slice(0, 2), p.kind];
  const propio = l?.hours?.length === 7;
  const horario = propio ? l.hours : mall.hours;
  const web = l && !app.quiosco ? sitio(l.url) : null;
  return {
    nombre: "ficha",
    titulo: destino.nombre,
    contenido: [
      cabeza({ class: "de-color", color: fuerte(tono) }, volver(app, { a: null }),
        h("p", { class: "tipo" }, icono(clave), tipo), h("h1", {}, destino.nombre),
        h("p", {}, [mall.nombrePiso(destino.piso), l?.unit && `Local ${l.unit}`].filter(Boolean).join(" · ")),
        (l ?? p).conf === 1 && h("p", { class: "nota" }, "Ubicación aproximada en este piso")),
      h("div", { class: "cuerpo" },
        boton("sol", "llegar", "Cómo llegar", () => app.ve({ v: "origen" })),
        l && h("section", { class: "tarjeta" },
          h("h2", { class: "chico" }, icono("reloj"), propio ? "Horario" : "Horario general del mall"),
          h("dl", {}, semana(horario).flatMap(([d, t]) => [h("dt", {}, d), h("dd", {}, t)]))),
        l?.phone && !app.quiosco && h("a", { class: "fila", href: `tel:${l.phone.replace(/[^+\d]/g, "")}` },
          chapa("telefono", "#14804A"), h("span", { class: "textos" }, h("strong", {}, "Llamar"), h("small", {}, l.phone))),
        web && h("a", { class: "fila", href: web.href, target: "_blank", rel: "noopener nofollow" }, chapa("web", "#D93A2F"),
          h("span", { class: "textos" }, h("strong", {}, "Página web"),
            h("small", {}, web.hostname.replace(/^www\./, ""))))),
    ],
    mapa: [{ piso: destino.piso, elegido: q.a, marca: destino }, alrededor(destino), 7],
  };
}

const alrededor = (p, m = 30) => [[p.x - m, p.y - m], [p.x + m, p.y + m]];

/** ¿Desde dónde sales? Una tienda que tengas al frente o una entrada. */
export function origen({ app, mall, buscador, q, destino }) {
  const sale = (id) => app.ve({ p: id, v: null, q: null }, { reemplaza: true });
  const texto = (q.q ?? "").trim();
  const entradas = mall.pois.filter((p) => p.kind === "exit");
  const l = texto ? buscador.buscar(texto, { limite: 30 }).filter((x) => x.id !== q.a) : [];
  return {
    nombre: "origen",
    titulo: "¿Dónde estás?",
    contenido: [
      h("div", { class: "barra" }, volver(app, { v: null, q: null }), h("h1", {}, "¿Dónde estás?")),
      h("div", { class: "cuerpo" },
        caja(texto, (t) => app.ve({ q: t }, { reemplaza: true }), "Una tienda que tengas al frente"),
        texto ? [
          !l.length && h("p", { role: "status" }, `No encontramos «${texto}». Prueba con otra tienda cercana.`),
          h("ul", { class: "filas" }, l.map((x) => filaLocal(mall, x, () => sale(x.id)))),
        ] : [
          h("h2", {}, "En una entrada"),
          h("ul", { class: "filas" }, entradas.map((p) =>
            fila(["exit", SERVICIOS.exit[1]], p.name, mall.nombrePiso(p.floor), () => sale(p.id)))),
        ]),
    ],
    mapa: [{ piso: entradas[0]?.floor, servicio: "exit", marca: destino }, null],
  };
}

export function ruta({ app, mall, rutas, q, origen, destino }) {
  const sinEscaleras = q.e === "1";
  const r = rutas.calcular(origen, destino, sinEscaleras);
  const cambia = !app.quiosco || app.fijo !== q.p;
  const arriba = cabeza({ class: "viaje" }, volver(app, { a: null }),
    h("h1", { class: "oculto" }, `De ${origen.nombre} a ${destino.nombre}`),
    h("p", {}, h("small", {}, "Estás en"), h("strong", {}, origen.nombre),
      cambia && h("button", { type: "button", class: "enlace", alTocar: () => app.ve({ v: "origen" }) }, "Cambiar")),
    h("p", {}, h("small", {}, "Vas a"), h("strong", {}, destino.nombre)));
  const escaleras = h("button", {
    type: "button", class: "borde", "aria-pressed": String(sinEscaleras),
    alTocar: () => app.ve({ e: sinEscaleras ? null : "1" }, { reemplaza: true }),
  }, icono("sin_escaleras"), h("span", {}, "Sin escaleras"));
  if (!r)
    return {
      nombre: "ruta", titulo: "Sin camino",
      contenido: [arriba, h("div", { class: "cuerpo" },
        h("p", {}, sinEscaleras ? "No hay un camino sin escaleras." : "No encontramos un camino."),
        sinEscaleras ? escaleras : null)],
      mapa: [{ piso: destino.piso, marca: destino }, alrededor(destino), 7],
    };

  const frases = new Frases(mall, r);
  const cambios = r.pasos.filter((p) => p.medio).length;
  let n = 0;
  const pasos = r.pasos.map((p, i) =>
    h("li", {}, h("button", { type: "button", class: "paso", alTocar: () => muestra(i) },
      h("span", { class: "giro" }, icono(iconoDe(p))),
      h("span", { class: "textos" }, h("strong", {}, frases.completa(p)), frases.detalle(p) && h("small", {}, frases.detalle(p))))));
  const anterior = boton("borde", null, "Anterior", () => muestra(n - 1));
  const siguiente = boton("sol", null, "Siguiente", () => muestra(n + 1));
  const pinta = () => {
    pasos.forEach((li, i) => {
      li.firstChild.toggleAttribute("aria-current", i === n);
      li.classList.toggle("hecho", i < n);
    });
    anterior.disabled = n === 0;
    siguiente.disabled = n === r.pasos.length - 1;
  };
  const muestra = (i) => {
    n = i;
    pinta();
    const p = r.pasos[i];
    const tramo = r.puntos.filter((k, j) => r.acumulado[j] >= p.desde - 0.01 && r.acumulado[j] <= p.hasta + 0.01 && k.piso === p.piso);
    app.muestraPlano(estado(i), tramo.length > 1 ? tramo.map((k) => [k.x, k.y]) : alrededor(p, 14), 8);
    pasos[i].scrollIntoView({ block: "nearest" });
  };
  const estado = (i) => ({ piso: r.pasos[i].piso, ruta: r, paso: r.pasos[i], aqui: origen, elegido: destino.localId });
  pinta();
  return {
    nombre: "ruta",
    titulo: `A ${destino.nombre}`,
    contenido: [arriba, h("div", { class: "cuerpo" },
      h("div", { class: "resumen" },
        h("p", {}, h("strong", {}, `${r.minutos} min`),
          h("small", {}, `${distancia(r.metros)} a pie${cambios ? ` · ${plural(cambios, "cambio", "cambios")} de piso` : ""}`)),
        escaleras),
      mall.porId.get(destino.localId)?.conf === 1 &&
        h("p", { class: "nota" }, icono("info"), "Ubicación aproximada en este piso. Busca el rótulo al llegar."),
      app.quiosco && paraLlevar(app, q),
      h("div", { class: "mueve" }, anterior, siguiente),
      h("ol", { class: "pasos", "aria-label": "Pasos" }, pasos))],
    mapa: [estado(0), puntosDe(r, r.pasos[0].piso) ?? alrededor(r.pasos[0]), 7],
  };
}

/** Lo que debe verse de la ruta en un piso, con el lugar de llegada si queda ahí. */
export function puntosDe(ruta, piso) {
  const l = [...ruta.puntos, ruta.destino].filter((p) => p.piso === piso).map((p) => [p.x, p.y]);
  return l.length > 1 ? l : null;
}

const iconoDe = (p) =>
  p.medio ? { ELEVADOR: "elevator", ESCALERA_FIJA: "stairs", ESCALERA_ELECTRICA: "escalator" }[p.medio] : GIROS[p.giro];

/** El QR que abre esta misma ruta en el teléfono. */
function paraLlevar(app, q) {
  const u = new URL(app.urlBase || location.origin + location.pathname);
  u.search = new URLSearchParams({ m: q.m, p: q.p, a: q.a, ...(q.e ? { e: q.e } : {}) });
  const c = qrcode(0, "M");
  c.addData(u.href);
  c.make();
  const n = c.getModuleCount();
  let d = "";
  for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) if (c.isDark(y, x)) d += `M${x + 4} ${y + 4}h1v1h-1z`;
  const s = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  s.setAttribute("viewBox", `0 0 ${n + 8} ${n + 8}`);
  s.setAttribute("role", "img");
  s.setAttribute("aria-label", "Código QR con esta ruta");
  s.setAttribute("shape-rendering", "crispEdges");
  const t = document.createElementNS(s.namespaceURI, "path");
  t.setAttribute("d", d);
  s.append(t);
  return h("section", { class: "llevar", "data-enlace": u.href }, s,
    h("p", {}, h("strong", {}, "Llévate la ruta"), h("small", {}, "Apunta la cámara de tu teléfono al código.")));
}
