// Gráficas pequeñas en SVG y trazado de recorridos en canvas.
import { num } from './cuerpo.js';

const S = (t, a, h = '') => `<${t} ${Object.entries(a).map(([k, v]) => `${k}="${v}"`).join(' ')}>${h}</${t}>`;

function globo(caja, svg, pts, H, texto) {
  // Cruz y globo que siguen al dedo o al ratón y a las flechas del teclado.
  const g = document.createElement('div'); g.className = 'globo'; g.hidden = true; caja.append(g); const l = svg.querySelector('.cruz'); let k = -1;
  const ve = (i) => { k = i; const p = pts[i]; g.hidden = false; g.textContent = texto(i); const w = caja.clientWidth, a = g.offsetWidth; g.style.left = `${Math.max(0, Math.min(w - a, p[0] - a / 2))}px`; if (l) { l.setAttribute('x1', p[0]); l.setAttribute('x2', p[0]); l.style.opacity = 1; } };
  const no = () => { g.hidden = true; if (l) l.style.opacity = 0; };
  const cerca = (e) => { const x = e.clientX - svg.getBoundingClientRect().left; let m = 0; pts.forEach((p, i) => { if (Math.abs(p[0] - x) < Math.abs(pts[m][0] - x)) m = i; }); ve(m); };
  svg.addEventListener('pointermove', cerca); svg.addEventListener('pointerdown', cerca); svg.addEventListener('pointerleave', no); svg.addEventListener('blur', no);
  svg.addEventListener('focus', () => ve(k < 0 ? pts.length - 1 : k)); svg.addEventListener('keydown', (e) => { const d = { ArrowLeft: -1, ArrowRight: 1 }[e.key]; if (d) { e.preventDefault(); ve(Math.max(0, Math.min(pts.length - 1, k + d))); } });
}

function monta(caja, alto, dibuja) {
  let w0 = 0; const pinta = () => { const w = Math.floor(caja.clientWidth); if (!w || w === w0) return; w0 = w; caja.innerHTML = ''; dibuja(w, alto); };
  pinta(); const ro = new ResizeObserver(() => { if (!caja.isConnected) ro.disconnect(); else pinta(); }); ro.observe(caja);
}

function escala(min, max, n = 3) {
  if (max === min) { max += 1; min -= 1; } const b = (max - min) / n, p = 10 ** Math.floor(Math.log10(b)), s = [1, 2, 5, 10].map((x) => x * p).find((x) => x >= b), a = Math.floor(min / s) * s, r = [];
  for (let v = a; v < max + s * 0.999; v += s) r.push(Math.round(v * 1000) / 1000); return r;
}

// datos: [{ x: número, y: número, t: texto del globo, e: etiqueta del eje }]
export function linea(caja, datos, { alto = 170, area = false, cero = false, titulo, fmt = (v) => num(v) }) {
  monta(caja, alto, (w, h) => {
    const ys = datos.map((d) => d.y), tk = escala(cero ? 0 : Math.min(...ys), Math.max(...ys)), y0 = tk[0], y1 = tk[tk.length - 1], L = 40, R = 14, A = 10, B = 24;
    const x0 = datos[0].x, x1 = datos[datos.length - 1].x || 1, X = (v) => L + ((v - x0) / (x1 - x0 || 1)) * (w - L - R), Y = (v) => A + (1 - (v - y0) / (y1 - y0)) * (h - A - B);
    const p = datos.map((d) => [datos.length === 1 ? (L + w - R) / 2 : X(d.x), Y(d.y)]), ruta = p.map((q, i) => `${i ? 'L' : 'M'}${q[0].toFixed(1)} ${q[1].toFixed(1)}`).join(''), u = p[p.length - 1];
    const cada = Math.max(1, Math.ceil(datos.length / Math.max(2, Math.floor((w - L) / 78))));
    caja.innerHTML = S('svg', { width: w, height: h, role: 'img', tabindex: 0, 'aria-label': titulo }, tk.map((v) => S('line', { x1: L, x2: w - R, y1: Y(v), y2: Y(v), class: 'guia' }) + S('text', { x: L - 6, y: Y(v) + 4, 'text-anchor': 'end' }, fmt(v))).join('')
      + (area ? S('path', { d: `${ruta}L${u[0]} ${Y(y0)}L${p[0][0]} ${Y(y0)}Z`, class: 'area' }) : '') + S('line', { class: 'cruz', y1: A, y2: h - B, x1: 0, x2: 0 }) + S('path', { d: ruta, class: 'serie' })
      + (area ? '' : p.map((q, i) => (datos.length < 16 || i === p.length - 1 ? S('circle', { cx: q[0], cy: q[1], r: 4, class: 'punto' }) : '')).join(''))
      + datos.map((d, i) => (d.e && (datos.length - 1 - i) % cada === 0 ? S('text', { x: p[i][0], y: h - 6, 'text-anchor': p[i][0] > w - 40 ? 'end' : p[i][0] < L + 20 ? 'start' : 'middle' }, d.e) : '')).join(''));
    globo(caja, caja.querySelector('svg'), p, h, (i) => datos[i].t);
  });
}

// datos: [{ e: etiqueta, v: [a, b], t: texto }], dos series apiladas
export function barras(caja, datos, { alto = 180, titulo, meta }) {
  monta(caja, alto, (w, h) => {
    const mx = Math.max(meta ?? 0, 30, ...datos.map((d) => d.v[0] + d.v[1])), tk = escala(0, Math.max(mx, (meta ?? 0) * 1.15)), y1 = tk[tk.length - 1], L = 40, A = 12, B = 24, paso = (w - L) / datos.length, an = Math.min(24, paso * 0.6), Y = (v) => A + (1 - v / y1) * (h - A - B);
    const pts = [], base = Y(0), bar = (x, a, b, c, tope) => { const t = Y(b), hh = Y(a) - t; if (hh < 0.5) return ''; const r = tope ? Math.min(4, hh) : 0; return S('path', { class: c, d: `M${x} ${t + hh}V${t + r}Q${x} ${t} ${x + r} ${t}H${x + an - r}Q${x + an} ${t} ${x + an} ${t + r}V${t + hh}Z` }); };
    const cuerpo = datos.map((d, i) => { const x = L + paso * i + (paso - an) / 2, [a, b] = d.v; pts.push([x + an / 2, 0]); const sep = a && b ? 2 * y1 / (h - A - B) : 0; return bar(x, 0, a, 's1', !b) + bar(x, a + sep, a + b + sep, 's2', true) + S('text', { x: x + an / 2, y: h - 6, 'text-anchor': 'middle' }, d.e); }).join('');
    caja.innerHTML = S('svg', { width: w, height: h, role: 'img', tabindex: 0, 'aria-label': titulo }, tk.map((v) => S('line', { x1: L, x2: w, y1: Y(v), y2: Y(v), class: 'guia' }) + S('text', { x: L - 6, y: Y(v) + 4, 'text-anchor': 'end' }, num(v))).join('') + cuerpo + S('line', { x1: L, x2: w, y1: base, y2: base, class: 'eje' })
      + (meta ? S('line', { x1: L, x2: w, y1: Y(meta), y2: Y(meta), class: 'meta' }) + S('text', { x: w - 2, y: Y(meta) - 5, 'text-anchor': 'end', class: 'meta-t' }, `tu plan: ${num(meta)} min`) : ''));
    globo(caja, caja.querySelector('svg'), pts, h, (i) => datos[i].t);
  });
}

// Recorrido visto desde arriba. Colores según pendiente: sube, llano, baja.
export const PEND = { sube: '#ff6b3f', llano: '#ffffff', baja: '#8fb4ff' };
export function trazo(cv, puntos, { vivo = false } = {}) {
  const r = cv.getBoundingClientRect(), d = Math.min(2.5, devicePixelRatio || 1), w = r.width * d, h = r.height * d; if (!w) return;
  cv.width = w; cv.height = h; const c = cv.getContext('2d'); if (!puntos.length) return;
  const xs = puntos.map((p) => p.x), ys = puntos.map((p) => p.y), x0 = Math.min(...xs), x1 = Math.max(...xs), y0 = Math.min(...ys), y1 = Math.max(...ys);
  const m = 26 * d, k = Math.min((w - 2 * m) / Math.max(60, x1 - x0), (h - 2 * m - 18 * d) / Math.max(60, y1 - y0)), X = (p) => w / 2 + (p.x - (x0 + x1) / 2) * k, Y = (p) => h / 2 - 9 * d - (p.y - (y0 + y1) / 2) * k;
  c.lineCap = c.lineJoin = 'round';
  const pasa = (ancho, color) => { for (let i = 1; i < puntos.length; i++) { if (puntos[i].c) continue; const a = puntos[i - 1], b = puntos[i]; c.beginPath(); c.moveTo(X(a), Y(a)); c.lineTo(X(b), Y(b)); c.lineWidth = ancho * d; c.strokeStyle = color(b); c.stroke(); } };
  pasa(9, () => '#1539a3'); pasa(4.5, (p) => (p.i > 0.02 ? PEND.sube : p.i < -0.02 ? PEND.baja : PEND.llano));
  const pto = (p, col, t) => { c.beginPath(); c.arc(X(p), Y(p), t * d, 0, 7); c.fillStyle = col; c.fill(); c.lineWidth = 3 * d; c.strokeStyle = '#1539a3'; c.stroke(); };
  pto(puntos[0], '#fff', 6); pto(puntos[puntos.length - 1], '#ff6b3f', vivo ? 9 : 7);
  // escala
  const metros = [10, 20, 50, 100, 200, 500, 1000, 2000, 5000, 10000].find((x) => x * k > 46 * d) ?? 10000; c.fillStyle = '#fff'; c.fillRect(m * 0.6, h - m * 0.6, metros * k, 2 * d); c.font = `600 ${12 * d}px Archivo, sans-serif`; c.fillText(metros >= 1000 ? `${metros / 1000} km` : `${metros} m`, m * 0.6, h - m * 0.6 - 6 * d);
}
