// La misma búsqueda de la app (Buscador.kt): ignora acentos, encuentra trozos y perdona errores de tecleo.
import { CATEGORIAS, normalizado } from "./mall.js";

function distancia(a, b, tope) {
  if (Math.abs(a.length - b.length) > tope) return tope + 1;
  let prev = Array.from({ length: b.length + 1 }, (_, i) => i);
  for (let i = 1; i <= a.length; i++) {
    const cur = [i];
    for (let j = 1; j <= b.length; j++)
      cur[j] = Math.min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
    prev = cur;
  }
  return prev[b.length];
}

const tolerancia = (s) => (s.length >= 7 ? 2 : 1);

export class Buscador {
  constructor(locales) {
    this.fichas = locales.map((l) => {
      const nombre = normalizado(l.name);
      const [titulo, , sinonimos] = CATEGORIAS[l.cat];
      const unidad = normalizado(l.unit);
      return {
        l, nombre, junto: nombre.replaceAll(" ", ""), palabras: nombre.split(" "),
        extra: [normalizado(titulo), sinonimos, normalizado(l.zone), unidad, unidad.replaceAll(" ", "")].join(" "),
      };
    });
  }

  buscar(texto, { categoria = null, limite = 80 } = {}) {
    const q = normalizado(texto);
    const base = this.fichas.filter((f) => !categoria || f.l.cat === categoria);
    const porNombre = (a, b) => (a.nombre < b.nombre ? -1 : a.nombre > b.nombre ? 1 : 0);
    if (!q) return base.sort(porNombre).slice(0, limite).map((f) => f.l);
    const junto = q.replaceAll(" ", "");
    const partes = q.split(" ");
    return base
      .map((f) => [puntaje(f, q, junto, partes), f])
      .filter(([p]) => p !== null)
      .sort(([p, a], [r, b]) => p - r || a.nombre.length - b.nombre.length || porNombre(a, b))
      .slice(0, limite)
      .map(([, f]) => f.l);
  }
}

function puntaje(f, q, junto, partes) {
  if (f.nombre === q || f.junto === junto) return 0;
  if (f.nombre.startsWith(q) || f.junto.startsWith(junto)) return 1;
  if (f.palabras.some((p) => p.startsWith(q))) return 2;
  if (junto.length >= 2 && f.junto.includes(junto)) return 3;
  if (partes.every((p) => f.nombre.includes(p))) return 4;
  const parecida = (p) => distancia(junto, p, 2) <= tolerancia(junto);
  if (junto.length >= 4 && (parecida(f.junto) || f.palabras.some((p) => p.length >= 4 && parecida(p)))) return 5;
  if (partes.every((p) => p.length >= 3 && (f.extra.includes(p) || f.nombre.includes(p)))) return 6;
  return null;
}
