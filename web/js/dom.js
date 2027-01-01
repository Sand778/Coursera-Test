// Ayudas para armar la página. El texto entra siempre como texto: un nombre raro en los datos no puede meter código.
import { ICONOS } from "./iconos.js";

const SVG = "http://www.w3.org/2000/svg";

/** h("button", { class: "sol", alTocar: f }, "Cómo llegar") */
export function h(etiqueta, atributos = {}, ...hijos) {
  const e = document.createElement(etiqueta);
  for (const [k, v] of Object.entries(atributos)) {
    if (v === null || v === undefined || v === false) continue;
    if (k === "alTocar") e.addEventListener("click", v);
    else if (k === "alEscribir") e.addEventListener("input", v);
    else if (k === "color") e.style.setProperty("--color", v);
    else e.setAttribute(k, v === true ? "" : v);
  }
  e.append(...hijos.flat().filter((x) => x !== null && x !== undefined && x !== false));
  return e;
}

export function icono(nombre) {
  const s = document.createElementNS(SVG, "svg");
  s.setAttribute("viewBox", "0 0 24 24");
  s.setAttribute("aria-hidden", "true");
  const p = document.createElementNS(SVG, "path");
  p.setAttribute("d", ICONOS[nombre] ?? ICONOS.lugar);
  s.append(p);
  return s;
}

/** Un cuadrito de color con su ícono. */
export const chapa = (nombre, color) =>
  h("span", { class: `chapa${oscuro(color) ? "" : " clara"}`, color }, icono(nombre));

/** ¿Se lee el blanco encima? Contraste 3 o más, lo que piden las pautas WCAG para íconos y letras grandes. */
export function oscuro(hex, minimo = 3) {
  return 1.05 / (luz(hex) + 0.05) >= minimo;
}

function luz(hex) {
  const [r, g, b] = [1, 3, 5]
    .map((i) => parseInt(hex.slice(i, i + 2), 16) / 255)
    .map((v) => (v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4));
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

/** El color, oscurecido lo justo para leer texto blanco encima. */
export function fuerte(hex) {
  let c = hex;
  while (!oscuro(c, 4.5))
    c = "#" + [1, 3, 5].map((i) => Math.floor(parseInt(c.slice(i, i + 2), 16) * 0.94).toString(16).padStart(2, "0")).join("");
  return c;
}
