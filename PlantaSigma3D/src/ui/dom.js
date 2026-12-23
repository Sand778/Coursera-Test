// Utilidades de interfaz: selección de elementos, avisos, modales, gráficos y descargas.
import { escapeHtml } from '../core/state.js';

export const $ = (sel, root = document) => root.querySelector(sel);
export const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];
export const h = escapeHtml;

export function toast(msg, kind = 'info', { timeout = 4500, action = null } = {}) {
  const box = $('#toasts');
  const t = document.createElement('div');
  t.className = `toast ${kind}`;
  t.textContent = msg;
  if (action) {
    const b = document.createElement('button');
    b.className = 'btn small';
    b.textContent = action.label;
    b.onclick = () => {
      action.run();
      t.remove();
    };
    t.appendChild(b);
  }
  box.appendChild(t);
  // en el celular solo cabe el último aviso sin tapar la planta
  const max = innerWidth <= 900 ? 1 : 3;
  while (box.children.length > max) box.firstChild.remove();
  setTimeout(() => t.remove(), timeout);
  return t;
}

/** Modal genérico. Devuelve { root, close, body }. */
export function modal({ title, body = '', footer = null, onClose = null, wide = false }) {
  const back = document.createElement('div');
  back.className = 'modal-back';
  back.innerHTML = `<div class="modal" style="${wide ? 'width:min(1000px,100%)' : ''}" role="dialog" aria-modal="true"><header><h2>${h(title)}</h2><button class="ghost" data-x aria-label="Cerrar">✕</button></header><div class="body"></div>${footer !== null ? '<footer></footer>' : ''}</div>`;
  const bodyEl = back.querySelector('.body');
  if (typeof body === 'string') bodyEl.innerHTML = body;
  else bodyEl.appendChild(body);
  const close = () => {
    back.remove();
    onClose?.();
  };
  back.querySelector('[data-x]').onclick = close;
  back.addEventListener('pointerdown', (e) => {
    if (e.target === back) back._downOnBack = true;
  });
  back.addEventListener('click', (e) => {
    if (e.target === back && back._downOnBack) close();
    back._downOnBack = false;
  });
  if (footer !== null) {
    const f = back.querySelector('footer');
    for (const b of footer) {
      const btn = document.createElement('button');
      btn.className = `btn ${b.kind || ''}`;
      btn.textContent = b.label;
      btn.onclick = () => b.run?.(close, back);
      f.appendChild(btn);
    }
  }
  $('#modalRoot').appendChild(back);
  return { root: back, body: bodyEl, close };
}

export function confirmDialog(title, text, okLabel = 'Aceptar', kind = 'primary') {
  return new Promise((resolve) => {
    modal({
      title,
      body: `<p>${h(text)}</p>`,
      footer: [
        { label: 'Cancelar', run: (c) => (c(), resolve(false)) },
        { label: okLabel, kind, run: (c) => (c(), resolve(true)) }
      ],
      onClose: () => resolve(false)
    });
  });
}

export function promptDialog(title, label, value = '') {
  return new Promise((resolve) => {
    const m = modal({
      title,
      body: `<label class="field">${h(label)}<input type="text" id="pd_in" value="${h(value)}" /></label>`,
      footer: [
        { label: 'Cancelar', run: (c) => (c(), resolve(null)) },
        { label: 'Aceptar', kind: 'primary', run: (c) => (c(), resolve($('#pd_in').value.trim())) }
      ],
      onClose: () => resolve(null)
    });
    const inp = m.body.querySelector('#pd_in');
    inp.focus();
    inp.select();
    inp.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') {
        m.close();
        resolve(inp.value.trim());
      }
    });
  });
}

export function download(name, data, mime = 'application/octet-stream') {
  const blob = data instanceof Blob ? data : new Blob([data], { type: mime });
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = name;
  document.body.appendChild(a);
  a.click();
  setTimeout(() => {
    URL.revokeObjectURL(a.href);
    a.remove();
  }, 1500);
}

export function dataUrlToBlob(url) {
  const [head, b64] = url.split(',');
  const mime = head.match(/:(.*?);/)[1];
  const bin = atob(b64);
  const arr = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) arr[i] = bin.charCodeAt(i);
  return new Blob([arr], { type: mime });
}

/** Gráfico de líneas/barras simple en canvas (sin dependencias). */
export function drawChart(canvas, { series, labels = [], type = 'line', yLabel = '', highlight = null, colors = ['#00bcd4', '#ff7043', '#69f0ae', '#fdd835'] }) {
  const dpr = Math.min(2, window.devicePixelRatio || 1);
  const W = canvas.clientWidth || 320;
  const H = canvas.clientHeight || 150;
  canvas.width = W * dpr;
  canvas.height = H * dpr;
  const g = canvas.getContext('2d');
  g.scale(dpr, dpr);
  g.clearRect(0, 0, W, H);
  const pad = { l: 38, r: 8, t: 10, b: 20 };
  const all = series.flatMap((s) => s.data);
  const max = Math.max(1, ...all) * 1.1;
  const n = Math.max(...series.map((s) => s.data.length));
  const x = (i) => pad.l + ((W - pad.l - pad.r) * (type === 'bar' ? i + 0.5 : i)) / Math.max(1, type === 'bar' ? n : n - 1);
  const y = (v) => H - pad.b - ((H - pad.t - pad.b) * v) / max;
  g.strokeStyle = '#2a3540';
  g.fillStyle = '#8b9aa8';
  g.font = '10px system-ui';
  g.lineWidth = 1;
  for (let k = 0; k <= 4; k++) {
    const v = (max * k) / 4;
    g.beginPath();
    g.moveTo(pad.l, y(v));
    g.lineTo(W - pad.r, y(v));
    g.stroke();
    g.fillText(v >= 1000 ? `${(v / 1000).toFixed(1)}k` : v.toFixed(v < 10 ? 1 : 0), 4, y(v) + 3);
  }
  const step = Math.ceil(labels.length / 8);
  labels.forEach((lb, i) => {
    if (i % step === 0) g.fillText(String(lb), x(i) - 6, H - 5);
  });
  series.forEach((s, si) => {
    g.strokeStyle = s.color || colors[si % colors.length];
    g.fillStyle = s.color || colors[si % colors.length];
    if (type === 'bar') {
      const bw = ((W - pad.l - pad.r) / n / series.length) * 0.8;
      s.data.forEach((v, i) => g.fillRect(x(i) - (bw * series.length) / 2 + si * bw, y(v), bw - 1, H - pad.b - y(v)));
    } else {
      g.lineWidth = 2;
      g.beginPath();
      s.data.forEach((v, i) => (i ? g.lineTo(x(i), y(v)) : g.moveTo(x(i), y(v))));
      g.stroke();
      s.data.forEach((v, i) => {
        g.beginPath();
        g.arc(x(i), y(v), highlight === i ? 5 : 2.5, 0, Math.PI * 2);
        g.fill();
      });
    }
  });
  if (yLabel) {
    g.fillStyle = '#8b9aa8';
    g.fillText(yLabel, pad.l + 4, pad.t + 8);
  }
}

export function fmtDate(ts) {
  return new Date(ts).toLocaleString('es-CO', { dateStyle: 'short', timeStyle: 'short' });
}

export function debounce(fn, ms) {
  let t = null;
  return (...a) => {
    clearTimeout(t);
    t = setTimeout(() => fn(...a), ms);
  };
}
