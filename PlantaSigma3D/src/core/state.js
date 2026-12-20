// Estado global de la aplicación y bus de eventos.

const target = new EventTarget();

export const bus = {
  on(name, fn) {
    const h = (e) => fn(e.detail);
    target.addEventListener(name, h);
    return () => target.removeEventListener(name, h);
  },
  emit(name, detail) {
    target.dispatchEvent(new CustomEvent(name, { detail }));
  }
};

const ua = globalThis.navigator?.userAgent || '';
const coarse = typeof matchMedia === 'function' && matchMedia('(pointer: coarse)').matches;
const isCapacitor = !!(globalThis.Capacitor && globalThis.Capacitor.isNativePlatform && globalThis.Capacitor.isNativePlatform());
const isElectron = /Electron/i.test(ua);
const isMobileUA = /Android|iPhone|iPad|iPod|Mobile/i.test(ua);
const smallScreen = globalThis.screen ? Math.min(screen.width, screen.height) < 820 : false;

export const platform = {
  isElectron,
  isCapacitor,
  isMobile: isCapacitor || isMobileUA || (coarse && smallScreen),
  isWindows: /Windows/i.test(ua),
  get edition() {
    return this.isMobile ? 'movil' : 'escritorio';
  }
};

export const app = {
  project: null, // proyecto activo (ver projects.js)
  view: 'base', // 'base' | 'white' | 'yellow' | 'green' | 'black' | 'preview'
  displayed: [], // objetos que se están mostrando en 3D
  selection: null, // id del objeto seleccionado
  previewVersion: null, // versión del historial que se está previsualizando
  staff: 4,
  animateStaff: true,
  showLabels: false,
  showFlow: true,
  showZones: true,
  showMarkers: true,
  showPhotoPins: false,
  showRecPins: false,
  quality: 'auto'
};

export function deepClone(v) {
  return v == null ? v : JSON.parse(JSON.stringify(v));
}

export function round(v, d = 2) {
  const p = 10 ** d;
  return Math.round((Number(v) || 0) * p) / p;
}

export function fmt(v, d = 1) {
  return Number(v || 0).toLocaleString('es-CO', { maximumFractionDigits: d, minimumFractionDigits: 0 });
}

export function escapeHtml(s) {
  return String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
}
