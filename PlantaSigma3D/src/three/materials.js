// Materiales compartidos y texturas procedimentales (sin archivos externos).
import * as THREE from 'three';

const cache = new Map();

/** Material PBR cacheado por parámetros (reduce cambios de shader y memoria). */
export function mat(color, { rough = 0.7, metal = 0.05, opacity = 1, emissive = null, side = THREE.FrontSide, map = null } = {}) {
  const key = `${color}|${rough}|${metal}|${opacity}|${emissive}|${side}|${map ? map.uuid : ''}`;
  let m = cache.get(key);
  if (!m) {
    m = new THREE.MeshStandardMaterial({ color: new THREE.Color(color), roughness: rough, metalness: metal, side, map });
    if (opacity < 1) {
      m.transparent = true;
      m.opacity = opacity;
      m.depthWrite = false;
    }
    if (emissive) {
      m.emissive = new THREE.Color(emissive);
      m.emissiveIntensity = 0.8;
    }
    cache.set(key, m);
  }
  return m;
}

export const M = {
  steel: () => mat('#b9c2c9', { rough: 0.35, metal: 0.75 }),
  darkSteel: () => mat('#4a5359', { rough: 0.45, metal: 0.6 }),
  black: () => mat('#22262a', { rough: 0.6, metal: 0.2 }),
  rubber: () => mat('#1b1d1f', { rough: 0.9, metal: 0 }),
  wood: () => mat('#a8794b', { rough: 0.85 }),
  cardboard: () => mat('#c9a06a', { rough: 0.9 }),
  sack: () => mat('#cdb48e', { rough: 1 }),
  coffee: () => mat('#5b3a21', { rough: 0.95 }),
  coffeeGreen: () => mat('#7c8a4a', { rough: 0.95 }),
  glass: () => mat('#9ad1ff', { rough: 0.1, metal: 0.1, opacity: 0.35 }),
  water: () => mat('#3f8fd8', { rough: 0.15, metal: 0.1, opacity: 0.7 }),
  white: () => mat('#eef1f3', { rough: 0.6 }),
  panel: () => mat('#f4f6f7', { rough: 0.5, metal: 0.1 }),
  red: () => mat('#d32f2f', { rough: 0.45, metal: 0.2 }),
  yellow: () => mat('#f9c02d', { rough: 0.5, metal: 0.1 }),
  orange: () => mat('#f57c00', { rough: 0.5, metal: 0.2 }),
  blue: () => mat('#1e5fa8', { rough: 0.5, metal: 0.2 }),
  green: () => mat('#2e7d32', { rough: 0.6 }),
  screen: () => mat('#0b3d2e', { rough: 0.2, emissive: '#1de9b6' }),
  light: () => mat('#fffde7', { rough: 0.3, emissive: '#fff59d' }),
  brick: () => mat('#9a4b32', { rough: 0.95 })
};

function canvasTex(size, draw, repeat = 1) {
  const c = document.createElement('canvas');
  c.width = c.height = size;
  const g = c.getContext('2d');
  draw(g, size);
  const t = new THREE.CanvasTexture(c);
  t.wrapS = t.wrapT = THREE.RepeatWrapping;
  t.repeat.set(repeat, repeat);
  t.colorSpace = THREE.SRGBColorSpace;
  t.anisotropy = 4;
  return t;
}

let floorTex = null;
/** Piso de concreto pulido con juntas cada 4 m (una textura cubre 4×4 m). */
export function concreteTexture() {
  if (floorTex) return floorTex;
  floorTex = canvasTex(512, (g, s) => {
    g.fillStyle = '#9aa0a3';
    g.fillRect(0, 0, s, s);
    const img = g.getImageData(0, 0, s, s);
    let seed = 1234567;
    const rnd = () => ((seed = (seed * 16807) % 2147483647) / 2147483647);
    for (let i = 0; i < img.data.length; i += 4) {
      const n = (rnd() - 0.5) * 18;
      img.data[i] += n;
      img.data[i + 1] += n;
      img.data[i + 2] += n;
    }
    g.putImageData(img, 0, 0);
    for (let k = 0; k < 40; k++) {
      g.fillStyle = `rgba(80,80,80,${0.03 + rnd() * 0.05})`;
      g.beginPath();
      g.arc(rnd() * s, rnd() * s, 10 + rnd() * 60, 0, Math.PI * 2);
      g.fill();
    }
    g.strokeStyle = 'rgba(60,60,60,0.55)';
    g.lineWidth = 3;
    g.strokeRect(0, 0, s, s);
    g.strokeStyle = 'rgba(60,60,60,0.15)';
    g.lineWidth = 1;
    for (let i = 1; i < 4; i++) {
      g.beginPath();
      g.moveTo((i * s) / 4, 0);
      g.lineTo((i * s) / 4, s);
      g.moveTo(0, (i * s) / 4);
      g.lineTo(s, (i * s) / 4);
      g.stroke();
    }
  });
  return floorTex;
}

let cbTex = null;
export function cardboardTexture() {
  if (cbTex) return cbTex;
  cbTex = canvasTex(128, (g, s) => {
    g.fillStyle = '#c9a06a';
    g.fillRect(0, 0, s, s);
    g.fillStyle = '#b58a55';
    g.fillRect(0, s * 0.45, s, s * 0.1);
    g.fillStyle = '#6b4a2b';
    g.font = 'bold 22px sans-serif';
    g.fillText('20 kg', s * 0.2, s * 0.35);
    g.strokeStyle = '#8d6a42';
    g.strokeRect(2, 2, s - 4, s - 4);
  });
  return cbTex;
}

/** Textura con texto (etiquetas, letreros). */
export function textTexture(text, { bg = '#1f2933', fg = '#ffffff', w = 512, h = 128, font = 'bold 56px system-ui, sans-serif' } = {}) {
  const c = document.createElement('canvas');
  c.width = w;
  c.height = h;
  const g = c.getContext('2d');
  g.fillStyle = bg;
  g.fillRect(0, 0, w, h);
  g.fillStyle = fg;
  g.font = font;
  g.textAlign = 'center';
  g.textBaseline = 'middle';
  g.fillText(text, w / 2, h / 2, w - 20);
  const t = new THREE.CanvasTexture(c);
  t.colorSpace = THREE.SRGBColorSpace;
  return t;
}

/** Icono circular para marcadores (PCC, mejoras). */
export function iconTexture(label, bg, fg = '#fff') {
  const s = 128;
  const c = document.createElement('canvas');
  c.width = c.height = s;
  const g = c.getContext('2d');
  g.beginPath();
  g.arc(s / 2, s / 2, s / 2 - 6, 0, Math.PI * 2);
  g.fillStyle = bg;
  g.fill();
  g.lineWidth = 8;
  g.strokeStyle = '#ffffff';
  g.stroke();
  g.fillStyle = fg;
  g.font = `bold ${label.length > 2 ? 38 : 64}px system-ui, sans-serif`;
  g.textAlign = 'center';
  g.textBaseline = 'middle';
  g.fillText(label, s / 2, s / 2 + 2);
  const t = new THREE.CanvasTexture(c);
  t.colorSpace = THREE.SRGBColorSpace;
  return t;
}
