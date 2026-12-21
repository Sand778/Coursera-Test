// Modelos 3D más fieles de los equipos vistos en la planta de Boquete (fotos de referencia).
// Cada función recibe el objeto de planta `o` (w × d × h en metros) y un constructor `b`.

import * as THREE from 'three';
import { mat, M } from './materials.js';

const texCache = new Map();
function canvasTex(key, w, h, draw) {
  if (texCache.has(key)) return texCache.get(key);
  const c = document.createElement('canvas');
  c.width = w;
  c.height = h;
  draw(c.getContext('2d'), w, h);
  const t = new THREE.CanvasTexture(c);
  t.colorSpace = THREE.SRGBColorSpace;
  t.anisotropy = 4;
  texCache.set(key, t);
  return t;
}

/** Cara de canasta cosechera con ranuras de ventilación. */
function crateTex(color) {
  return canvasTex(`crate-${color}`, 128, 80, (g, w, h) => {
    g.fillStyle = color;
    g.fillRect(0, 0, w, h);
    g.fillStyle = 'rgba(0,0,0,0.55)';
    for (let r = 0; r < 3; r++) for (let i = 0; i < 12; i++) g.fillRect(8 + i * 9.6, 22 + r * 18, 4.5, 13);
    g.fillStyle = 'rgba(0,0,0,0.7)';
    g.beginPath();
    g.roundRect?.(w / 2 - 18, 5, 36, 10, 5);
    g.fill();
    g.strokeStyle = 'rgba(255,255,255,0.15)';
    g.strokeRect(1, 1, w - 2, h - 2);
  });
}

function labelTex(text, sub, bg = '#d9dfe3', fg = '#222') {
  return canvasTex(`lbl-${text}-${sub}`, 256, 128, (g, w, h) => {
    g.fillStyle = bg;
    g.fillRect(0, 0, w, h);
    g.fillStyle = fg;
    g.textAlign = 'center';
    g.font = 'bold 34px Georgia, serif';
    g.fillText(text, w / 2, 44);
    g.font = 'bold 22px system-ui, sans-serif';
    g.fillText(sub, w / 2, 92);
  });
}

function controlFaceTex() {
  return canvasTex('ctrl-face', 256, 512, (g, w, h) => {
    const grd = g.createLinearGradient(0, 0, w, h);
    grd.addColorStop(0, '#d7dde1');
    grd.addColorStop(0.5, '#b8c1c7');
    grd.addColorStop(1, '#cfd6da');
    g.fillStyle = grd;
    g.fillRect(0, 0, w, h);
    for (let r = 0; r < 3; r++)
      for (let c = 0; c < 5; c++) {
        const x = 20 + c * 46;
        const y = 30 + r * 95;
        g.fillStyle = '#111';
        g.fillRect(x, y, 34, 30);
        g.fillStyle = '#ff5252';
        g.fillRect(x + 6, y + 8, 22, 8);
        g.fillStyle = '#555';
        g.beginPath();
        g.arc(x + 17, y + 50, 6, 0, Math.PI * 2);
        g.fill();
        g.beginPath();
        g.arc(x + 17, y + 70, 6, 0, Math.PI * 2);
        g.fill();
      }
    g.fillStyle = '#ffd600';
    g.beginPath();
    g.arc(w / 2, 335, 16, 0, Math.PI * 2);
    g.fill();
    g.fillStyle = '#d50000';
    g.beginPath();
    g.arc(w / 2, 335, 10, 0, Math.PI * 2);
    g.fill();
    for (let c = 0; c < 3; c++) {
      g.fillStyle = '#1b1b1b';
      g.fillRect(28 + c * 70, 380, 56, 34);
      g.fillStyle = '#69f0ae';
      g.fillRect(34 + c * 70, 388, 44, 12);
    }
  });
}

function tileTex(color, grout = '#f0ece4', n = 4) {
  return canvasTex(`tile-${color}-${n}`, 256, 256, (g, w, h) => {
    g.fillStyle = grout;
    g.fillRect(0, 0, w, h);
    const s = w / n;
    for (let i = 0; i < n; i++)
      for (let j = 0; j < n; j++) {
        g.fillStyle = color;
        g.fillRect(i * s + 2, j * s + 2, s - 4, s - 4);
      }
  });
}

const steel = () => mat('#c9d1d6', { rough: 0.28, metal: 0.85 });
const steelDark = () => mat('#8e989e', { rough: 0.35, metal: 0.8 });
const motorGrey = () => mat('#b0b8bd', { rough: 0.45, metal: 0.6 });
const blowerBlack = () => mat('#1c1c1c', { rough: 0.55, metal: 0.3 });
const beltBlue = () => mat('#1565c0', { rough: 0.55, metal: 0.05 });
const beltGreen = () => mat('#2e9d4f', { rough: 0.55 });
const panelBlueGrey = () => mat('#c6d4de', { rough: 0.4, metal: 0.2 });

export const PLANT_BUILDERS = {
  // Estación de control de plagas (cebadero) negra con tapa y etiqueta numerada
  baitStation(o, b) {
    const { w, d, h } = o;
    b.box(w, h * 0.8, d, mat('#263238', { rough: 0.6 }), 0, 0, 0);
    b.box(w * 1.02, h * 0.2, d * 1.02, mat('#37474f', { rough: 0.5 }), 0, h * 0.8, 0);
    b.box(w * 0.5, h * 0.35, 0.005, mat('#ffeb3b', { rough: 0.5 }), 0, h * 0.25, d / 2 + 0.003);
  },

  // Tablero visual (pizarra blanca) con gráfico de producción y columnas por finca
  whiteboard(o, b) {
    const { w, d, h } = o;
    b.box(w, h, d * 0.5, mat('#90a4ae', { rough: 0.4, metal: 0.4 }), 0, 0, -d * 0.25);
    b.add(
      new THREE.PlaneGeometry(w * 0.94, h * 0.9),
      mat('#ffffff', {
        rough: 0.3,
        map: canvasTex('board-prod', 256, 180, (g, W, H) => {
          g.fillStyle = '#ffffff';
          g.fillRect(0, 0, W, H);
          g.fillStyle = '#263238';
          g.font = 'bold 18px system-ui, sans-serif';
          g.fillText('PRODUCCIÓN POR FINCA', 10, 22);
          g.strokeStyle = '#90a4ae';
          g.beginPath();
          g.moveTo(14, 160);
          g.lineTo(240, 160);
          g.moveTo(14, 160);
          g.lineTo(14, 40);
          g.stroke();
          const cols = ['#e53935', '#fdd835', '#1e88e5', '#43a047', '#8e24aa'];
          cols.forEach((c, i) => {
            g.fillStyle = c;
            const hh = 30 + ((i * 37) % 90);
            g.fillRect(28 + i * 42, 160 - hh, 26, hh);
          });
          g.strokeStyle = '#ff7043';
          g.setLineDash([6, 4]);
          g.beginPath();
          g.moveTo(14, 80);
          g.lineTo(240, 80);
          g.stroke();
        })
      }),
      0,
      h / 2,
      0.004
    );
  },

  // Generador de ozono en la pared: gabinete blanco con display y tubo hacia la flotación
  ozoneUnit(o, b) {
    const { w, d, h } = o;
    b.box(w, h, d, mat('#f5f7f8', { rough: 0.35 }), 0, 0, 0);
    b.add(new THREE.PlaneGeometry(w * 0.8, h * 0.35), mat('#ffffff', { rough: 0.5, map: labelTex('O₃', 'OZONO', '#1e88e5', '#ffffff') }), 0, h * 0.68, d / 2 + 0.002);
    b.box(w * 0.4, h * 0.12, 0.01, mat('#00e5ff', { rough: 0.3, emissive: '#00838f' }), 0, h * 0.3, d / 2);
    b.cyl(0.015, 0.015, 1.2, mat('#e0f7fa', { rough: 0.3, opacity: 0.8 }), w * 0.3, -0.6, 0.05);
  },

  // Pallet plástico con canastas de cereza (20 kg c/u); cintillo de color por finca en cada canasta
  palletCrates(o, b) {
    const { w, d, h } = o;
    const pm = mat('#1d1f21', { rough: 0.6 });
    b.box(w, 0.04, d, pm, 0, 0.11, 0);
    for (const sx of [-1, 0, 1]) for (const sz of [-1, 0, 1]) b.box(0.14, 0.11, 0.14, pm, sx * (w / 2 - 0.1), 0, sz * (d / 2 - 0.1));
    const levels = Math.max(0, Math.round((h - 0.15) / 0.31));
    const palette = o.params?.palette || ['#2f3a40', '#1f6b3a', '#2f3a40', '#c62828'];
    const mats = palette.map((c) => mat('#ffffff', { rough: 0.7, map: crateTex(c) }));
    const cherry = mat('#8e1b1b', { rough: 0.6 });
    const tie = o.params?.tie ? mat(o.params.tie, { rough: 0.4, emissive: o.params.tie, emissiveIntensity: 0.25 }) : null;
    const nx = Math.max(1, Math.floor(w / 0.6));
    const nz = Math.max(1, Math.floor(d / 0.4));
    let k = 0;
    for (let l = 0; l < levels; l++)
      for (let i = 0; i < nx; i++)
        for (let j = 0; j < nz; j++) {
          const x = -w / 2 + 0.3 + i * 0.6 + (w - nx * 0.6) / 2;
          const z = -d / 2 + 0.2 + j * 0.4 + (d - nz * 0.4) / 2;
          const y = 0.15 + l * 0.31;
          b.box(0.58, 0.3, 0.39, mats[k++ % mats.length], x, y, z);
          if (l === levels - 1) b.box(0.52, 0.02, 0.33, cherry, x, y + 0.27, z);
          if (tie) b.box(0.08, 0.04, 0.41, tie, x + 0.2, y + 0.24, z);
        }
  },

  // Mesa de cintillos por finca: carretes de colores y registro de lotes
  tieStation(o, b) {
    const { w, d, h } = o;
    b.legs(w, d, h - 0.04, M.darkSteel(), 0.04, 0.04);
    b.box(w, 0.04, d, mat('#b0bec5', { rough: 0.4, metal: 0.5 }), 0, h - 0.04, 0);
    const colors = ['#e53935', '#fdd835', '#1e88e5', '#43a047', '#8e24aa', '#fb8c00'];
    colors.forEach((c, i) => b.cyl(0.04, 0.04, 0.05, mat(c, { rough: 0.5 }), -w / 2 + 0.07 + i * ((w - 0.14) / (colors.length - 1)), h + 0.025, -d * 0.25));
    b.box(0.22, 0.01, 0.3, M.white(), w * 0.2, h, d * 0.12);
    b.box(0.2, 0.02, 0.05, M.black(), w * 0.2, h + 0.01, d * 0.12 - 0.13);
  },

  // Lavadora de burbujas: tina inox con banda azul que sube al final y caja de control
  bubbleWasher(o, b) {
    const { w, d, h } = o;
    const L = w;
    b.box(L * 0.92, h * 0.55, d * 0.95, panelBlueGrey(), -L * 0.04, 0.12, 0);
    b.legs(L * 0.9, d * 0.9, 0.12, steelDark(), 0.05, 0.06);
    b.box(L * 0.95, 0.05, d, steel(), -L * 0.02, h * 0.55 + 0.12, 0);
    for (const sz of [-1, 1]) b.box(L * 0.95, 0.22, 0.04, steel(), -L * 0.02, h * 0.55 + 0.12, sz * (d / 2 - 0.02));
    b.box(L * 0.75, 0.02, d * 0.75, M.water(), -L * 0.12, h * 0.55 + 0.25, 0);
    b.box(L * 0.7, 0.02, d * 0.6, beltBlue(), -L * 0.12, h * 0.55 + 0.2, 0);
    // tramo inclinado de salida
    const incl = b.boxc(L * 0.35, 0.04, d * 0.6, beltBlue(), L * 0.3, h * 0.78, 0, { rz: 0.55 });
    void incl;
    b.boxc(L * 0.36, 0.03, 0.04, beltGreen(), L * 0.3, h * 0.8, d * 0.3, { rz: 0.55 });
    b.boxc(L * 0.36, 0.03, 0.04, beltGreen(), L * 0.3, h * 0.8, -d * 0.3, { rz: 0.55 });
    // capota y caja de control
    b.box(L * 0.18, 0.45, d * 0.85, steel(), L * 0.41, h * 0.7, 0);
    b.box(0.5, 0.42, 0.25, steel(), L * 0.3, h * 0.62, d / 2 + 0.1);
    b.box(0.42, 0.06, 0.01, mat('#2e7d32', { rough: 0.4, emissive: '#1b5e20' }), L * 0.3, h * 0.88, d / 2 + 0.23);
    b.cyl(0.04, 0.04, 0.02, M.red(), L * 0.22, h * 0.72, d / 2 + 0.235, { rx: Math.PI / 2 });
    // tuberías
    b.cyl(0.03, 0.03, 0.5, steel(), L * 0.1, h * 0.92, d * 0.25);
    b.cyl(0.03, 0.03, d * 0.7, steel(), L * 0.1, h * 0.65, 0, { rx: Math.PI / 2 });
  },

  // Mesa de escurrido con 4 sopladores centrífugos y motovibrador naranja
  airDryer(o, b) {
    const { w, d, h } = o;
    for (const sx of [-0.45, 0, 0.45]) for (const sz of [-1, 1]) b.box(0.05, h * 0.5, 0.05, steel(), sx * w, 0, sz * (d / 2 - 0.05));
    b.box(w, 0.08, d, steel(), 0, h * 0.5, 0);
    b.box(w * 0.98, 0.015, d * 0.85, mat('#9fa8ad', { rough: 0.5, metal: 0.6 }), 0, h * 0.5 + 0.08, 0);
    for (const sz of [-1, 1]) b.box(w, 0.04, 0.04, steel(), 0, h * 0.72, sz * (d / 2 - 0.05));
    const n = 4;
    for (let i = 0; i < n; i++) {
      const x = -w * 0.38 + (i * w * 0.76) / (n - 1);
      b.cyl(0.22, 0.22, 0.2, blowerBlack(), x, h * 0.86, -d * 0.12, { rx: Math.PI / 2 });
      b.cyl(0.12, 0.12, 0.28, motorGrey(), x, h * 0.86, d * 0.16, { rx: Math.PI / 2 });
      b.box(0.08, 0.12, 0.05, M.red(), x + 0.12, h * 0.8, -d * 0.12);
    }
    b.cyl(0.11, 0.11, 0.32, M.orange(), -w * 0.42, h * 0.62, d * 0.42, { rz: Math.PI / 2 });
    b.box(0.55, 0.32, 0.2, steel(), w * 0.25, h * 0.75, d / 2 + 0.05);
    b.box(0.5, 0.05, 0.01, mat('#43a047', { rough: 0.4 }), w * 0.25, h * 0.98, d / 2 + 0.155);
    // tolva de descarga
    b.boxc(0.5, 0.03, d * 0.7, steel(), w / 2 + 0.2, h * 0.48, 0, { rz: -0.35 });
  },

  // Despulpadora Bendig DPH-3 (pequeña, tolva inox con letrero)
  pulperSmall(o, b) {
    const { w, d, h } = o;
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.box(0.04, h * 0.45, 0.04, steel(), sx * w * 0.38, 0, sz * d * 0.38);
    b.box(w * 0.85, h * 0.35, d * 0.7, steel(), 0, h * 0.42, -d * 0.05);
    const hp = b.add(new THREE.CylinderGeometry(w * 0.62, w * 0.36, h * 0.25, 4, 1, true), mat('#d0d7db', { rough: 0.3, metal: 0.85, side: THREE.DoubleSide }), 0, h * 0.88, -d * 0.05);
    hp.rotation.y = Math.PI / 4;
    hp.scale.set(1, 1, 0.75);
    b.add(new THREE.PlaneGeometry(w * 0.7, h * 0.14), mat('#ffffff', { rough: 0.6, map: labelTex('DESPULPADOR', 'BENDIG · DPH-3') }), 0, h * 0.9, d * 0.22, { rx: -0.35 });
    b.boxc(w * 0.6, 0.03, d * 0.55, steel(), 0, h * 0.33, d * 0.38, { rx: 0.35 });
    b.cyl(0.11, 0.11, 0.3, mat('#1565c0', { rough: 0.5, metal: 0.3 }), w * 0.45, h * 0.35, -d * 0.2, { rz: Math.PI / 2 });
    b.box(w * 0.7, h * 0.2, d * 0.5, mat('#b0bec5', { rough: 0.4, metal: 0.6 }), 0, 0.1, -d * 0.1);
  },

  // Báscula de plataforma azul con columna e indicador digital
  platformScale(o, b) {
    const { w, d, h } = o;
    b.box(w, 0.07, d, mat('#1e88e5', { rough: 0.35, metal: 0.3 }), 0, 0.04, 0);
    b.box(w * 1.02, 0.02, d * 1.02, steel(), 0, 0.11, 0);
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.cyl(0.03, 0.03, 0.04, M.black(), sx * w * 0.42, 0.02, sz * d * 0.42);
    b.cyl(0.02, 0.02, h - 0.2, steel(), 0, (h - 0.2) / 2 + 0.1, -d / 2 + 0.05);
    b.box(0.3, 0.2, 0.08, steel(), 0, h - 0.1, -d / 2 + 0.05);
    b.box(0.22, 0.06, 0.01, M.screen(), 0, h - 0.03, -d / 2 + 0.095);
    b.box(0.14, 0.05, 0.01, mat('#ff9800', { rough: 0.5 }), 0.03, h - 0.1, -d / 2 + 0.095);
  },

  // Fermentador vertical de acero inoxidable con patas, tapa abombada y válvulas
  fermenterTall(o, b) {
    const { w, h } = o;
    const r = w / 2 - 0.05;
    for (let i = 0; i < 4; i++) {
      const a = (i / 4) * Math.PI * 2 + Math.PI / 4;
      b.box(0.06, 0.45, 0.06, steel(), Math.cos(a) * r * 0.8, 0, Math.sin(a) * r * 0.8);
    }
    b.cyl(0.08, r, 0.3, steel(), 0, 0.6, 0);
    b.cyl(r, r, h - 1.0, mat('#d5dce0', { rough: 0.18, metal: 0.92 }), 0, 0.75 + (h - 1.0) / 2, 0);
    b.cyl(r * 0.25, r, 0.25, steel(), 0, h - 0.13, 0);
    b.cyl(0.18, 0.18, 0.08, steelDark(), 0, h, 0);
    b.cyl(0.06, 0.06, 0.2, steel(), r + 0.06, 1.2, 0, { rz: Math.PI / 2 });
    b.cyl(0.06, 0.06, 0.2, steel(), r + 0.06, h - 0.6, 0, { rz: Math.PI / 2 });
    b.box(0.05, h * 0.55, 0.03, mat('#e0f2f1', { rough: 0.2, opacity: 0.6 }), -r - 0.02, 0.9, 0);
  },

  chiller(o, b) {
    const { w, d, h } = o;
    b.box(w, h * 0.85, d, mat('#ece6d6', { rough: 0.5, metal: 0.1 }), 0, 0.08, 0);
    b.add(new THREE.PlaneGeometry(w * 0.85, h * 0.5), mat('#4a4a4a', { rough: 0.7, map: tileTex('#5c5c5c', '#2b2b2b', 12) }), 0, h * 0.4, d / 2 + 0.005);
    for (const sx of [-1, 1]) {
      b.cyl(w * 0.18, w * 0.18, 0.05, M.black(), sx * w * 0.22, h * 0.95, 0);
      b.cyl(w * 0.05, w * 0.05, 0.06, motorGrey(), sx * w * 0.22, h * 0.97, 0);
    }
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.cyl(0.04, 0.04, 0.08, M.black(), sx * w * 0.42, 0.04, sz * d * 0.4, { rx: Math.PI / 2 });
  },

  roSystem(o, b) {
    const { w, d, h } = o;
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.box(0.04, h, 0.04, steel(), sx * (w / 2 - 0.03), 0, sz * (d / 2 - 0.03));
    b.box(w, 0.04, d, steel(), 0, 0.15, 0);
    b.box(w * 0.9, h * 0.42, 0.05, steel(), 0, h * 0.52, d / 2 - 0.03);
    for (let i = 0; i < 6; i++) b.cyl(0.035, 0.035, 0.02, mat(i < 3 ? '#fafafa' : '#43a047', { rough: 0.3 }), -w * 0.3 + (i % 3) * w * 0.3, h * (0.85 - Math.floor(i / 3) * 0.12), d / 2 + 0.01, { rx: Math.PI / 2 });
    for (let i = 0; i < 4; i++) b.box(0.06, 0.06, 0.02, i % 2 ? M.red() : mat('#43a047', { rough: 0.4 }), -w * 0.3 + i * w * 0.2, h * 0.62, d / 2 + 0.01);
    for (let i = 0; i < 3; i++) b.cyl(0.07, 0.07, 0.5, mat('#1565c0', { rough: 0.3, opacity: 0.85 }), -w * 0.3 + i * 0.22, 0.45, -d * 0.1);
    b.cyl(0.06, 0.06, w * 0.9, M.white(), 0, h * 0.35, -d * 0.25, { rz: Math.PI / 2 });
    b.cyl(0.06, 0.06, w * 0.9, M.white(), 0, h * 0.28, -d * 0.25, { rz: Math.PI / 2 });
  },

  softener(o, b) {
    const { w, d, h } = o;
    b.cyl(0.17, 0.17, h * 0.85, mat('#d9c9a3', { rough: 0.6 }), -w * 0.22, h * 0.425, 0);
    b.cyl(0.1, 0.1, 0.18, M.black(), -w * 0.22, h * 0.9, 0);
    b.box(0.36, h * 0.55, 0.36, M.white(), w * 0.2, 0, 0);
    b.cyl(0.15, 0.15, 0.04, mat('#37474f', { rough: 0.5 }), w * 0.2, h * 0.57, 0);
    b.cyl(0.015, 0.015, 0.5, mat('#90a4ae', { rough: 0.5 }), 0, h * 0.75, 0, { rz: Math.PI / 2 });
    void d;
  },

  controlPanel(o, b) {
    const { w, d, h } = o;
    b.box(w * 1.05, 0.12, d * 1.1, M.white(), 0, 0, 0);
    b.box(w, h - 0.12, d, mat('#c7cfd4', { rough: 0.22, metal: 0.9 }), 0, 0.12, 0);
    b.add(new THREE.PlaneGeometry(w * 0.92, h * 0.8), mat('#ffffff', { rough: 0.35, metal: 0.4, map: controlFaceTex() }), 0, h * 0.55, d / 2 + 0.003);
    b.box(0.05, 0.18, 0.04, M.red(), w / 2 + 0.03, h * 0.55, d * 0.2);
    for (let i = 0; i < 3; i++) b.cyl(0.04, 0.04, 1.2, mat('#cfd8dc', { rough: 0.4, metal: 0.7 }), -w * 0.25 + i * w * 0.25, h + 0.6, -d * 0.2);
  },

  // Columnas de canastas cosecheras (negras, verdes y rojas) apiladas
  crates(o, b) {
    const { w, d, h } = o;
    const cw = 0.6;
    const cd = 0.4;
    const ch = 0.31;
    const cols = Math.max(1, Math.round(w / cw));
    const rows = Math.max(1, Math.round(d / cd));
    const levels = Math.max(1, Math.round(h / ch));
    let s = [...String(o.id)].reduce((a, c) => a + c.charCodeAt(0), 7);
    const rnd = () => ((s = (s * 9301 + 49297) % 233280) / 233280);
    const palette = o.params?.palette || ['#2f3a40', '#2f3a40', '#1f6b3a', '#2f3a40', '#1f6b3a', '#c62828'];
    const mats = palette.map((c) => mat('#ffffff', { rough: 0.7, map: crateTex(c) }));
    const tops = palette.map((c) => mat(c, { rough: 0.7 }));
    for (let i = 0; i < cols; i++)
      for (let k = 0; k < rows; k++) {
        const lv = Math.max(1, levels - (o.params?.ragged ? Math.floor(rnd() * 3) : 0));
        for (let l = 0; l < lv; l++) {
          const ci = Math.floor(rnd() * palette.length);
          const x = -w / 2 + cw * (i + 0.5);
          const z = -d / 2 + cd * (k + 0.5);
          b.box(cw * 0.97, ch * 0.96, cd * 0.97, mats[ci], x, l * ch, z);
          if (l === lv - 1) b.box(cw * 0.9, 0.01, cd * 0.9, tops[ci], x, l * ch + ch * 0.96, z);
        }
      }
  },

  plasticPallets(o, b) {
    const { w, d, h } = o;
    const n = Math.max(1, o.params?.count ?? Math.round(h / 0.15));
    const pm = mat('#1d1f21', { rough: 0.6 });
    for (let i = 0; i < n; i++) {
      b.box(w, 0.04, d, pm, 0, i * 0.15 + 0.11, 0);
      for (const sx of [-1, 0, 1]) for (const sz of [-1, 0, 1]) b.box(0.14, 0.11, 0.14, pm, sx * (w / 2 - 0.1), i * 0.15, sz * (d / 2 - 0.1));
    }
    if (o.params?.topCrates) {
      const rm = mat('#ffffff', { rough: 0.7, map: crateTex('#e53935') });
      for (let l = 0; l < o.params.topCrates; l++) b.boxc(0.6, 0.28, 0.42, rm, 0.1, n * 0.15 + 0.16 + l * 0.27, 0, { rx: l % 2 ? 0.05 : -0.05 });
    }
  },

  pressureWasher(o, b) {
    const { w, d, h } = o;
    b.box(w * 0.8, h * 0.55, d * 0.7, mat('#ffa000', { rough: 0.45 }), 0, 0.1, 0);
    b.box(w * 0.6, h * 0.12, d * 0.5, M.black(), 0, h * 0.55 + 0.1, 0);
    for (const sx of [-1, 1]) b.cyl(0.09, 0.09, 0.05, M.black(), sx * w * 0.42, 0.09, -d * 0.2, { rz: Math.PI / 2 });
    b.box(0.03, h * 0.35, 0.03, M.black(), -w * 0.25, h * 0.62, -d * 0.3);
    b.box(0.03, h * 0.35, 0.03, M.black(), w * 0.25, h * 0.62, -d * 0.3);
    b.box(w * 0.55, 0.03, 0.03, M.black(), 0, h * 0.97, -d * 0.3);
    b.cyl(0.07, 0.07, 0.18, M.white(), w * 0.1, h * 0.75, d * 0.1);
  },

  hose(o, b) {
    const { w, d } = o;
    const hm = mat('#c62828', { rough: 0.6 });
    let s = [...String(o.id)].reduce((a, c) => a + c.charCodeAt(0), 3);
    const rnd = () => ((s = (s * 9301 + 49297) % 233280) / 233280);
    for (let k = 0; k < 3; k++) {
      const pts = [];
      for (let i = 0; i <= 10; i++) pts.push(new THREE.Vector3((rnd() - 0.5) * w, 0.02, (rnd() - 0.5) * d));
      const curve = new THREE.CatmullRomCurve3(pts);
      b.add(new THREE.TubeGeometry(curve, 60, 0.012, 5, false), hm, 0, 0, 0);
    }
    const pts = [];
    for (let i = 0; i <= 8; i++) pts.push(new THREE.Vector3((rnd() - 0.5) * w, 0.015, (rnd() - 0.5) * d));
    b.add(new THREE.TubeGeometry(new THREE.CatmullRomCurve3(pts), 40, 0.008, 5, false), M.black(), 0, 0, 0);
  },

  hoseReel(o, b) {
    const { w, d, h } = o;
    b.box(w, 0.04, d * 0.4, M.darkSteel(), 0, h * 0.2, -d * 0.3);
    b.cyl(h * 0.33, h * 0.33, d * 0.6, mat('#ff7043', { rough: 0.5 }), 0, h * 0.55, 0, { rx: Math.PI / 2 });
    b.cyl(h * 0.25, h * 0.25, d * 0.5, mat('#c62828', { rough: 0.6 }), 0, h * 0.55, 0, { rx: Math.PI / 2 });
    void w;
  },

  ladder(o, b) {
    const { w, d, h } = o;
    const lm = mat('#e65100', { rough: 0.5 });
    for (const sz of [-1, 1]) {
      b.boxc(0.05, h, 0.03, lm, -w * 0.4, h / 2, sz * d * 0.2, { rx: sz * 0.12 });
      b.boxc(0.05, h, 0.03, lm, w * 0.4, h / 2, sz * d * 0.2, { rx: sz * 0.12 });
    }
    for (let i = 1; i < 5; i++) b.box(w * 0.8, 0.03, 0.09, mat('#b0bec5', { rough: 0.4, metal: 0.6 }), 0, (i * h) / 5.5, -d * 0.18 + (i * d * 0.03));
    b.box(w * 0.9, 0.06, d * 0.35, M.black(), 0, h - 0.06, 0);
  },

  rollerMill(o, b) {
    const { w, d, h } = o;
    b.box(w, 0.04, d, M.darkSteel(), 0, h * 0.45, 0);
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.box(0.04, h * 0.45, 0.04, M.darkSteel(), sx * w * 0.45, 0, sz * d * 0.45);
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.boxc(0.04, h * 0.3, 0.04, steel(), sx * w * 0.25, h * 0.62, sz * d * 0.22, { rz: sx * 0.15 });
    b.box(w * 0.45, h * 0.13, d * 0.38, steel(), 0, h * 0.75, 0);
    for (const sx of [-1, 1]) b.cyl(0.05, 0.05, 0.02, M.white(), sx * 0.08, h * 0.81, d * 0.2, { rx: Math.PI / 2 });
    const hp = b.add(new THREE.CylinderGeometry(w * 0.55, w * 0.25, h * 0.12, 4, 1, true), mat('#d0d7db', { rough: 0.3, metal: 0.85, side: THREE.DoubleSide }), 0, h * 0.94, 0);
    hp.rotation.y = Math.PI / 4;
    b.cyl(0.08, 0.08, 0.25, mat('#455a64', { rough: 0.5 }), w * 0.3, h * 0.78, 0, { rz: Math.PI / 2 });
  },

  cart(o, b) {
    const { w, d, h } = o;
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) {
      b.box(0.03, h - 0.1, 0.03, steel(), sx * (w / 2 - 0.04), 0.08, sz * (d / 2 - 0.04));
      b.cyl(0.04, 0.04, 0.03, mat('#ff6f00', { rough: 0.5 }), sx * (w / 2 - 0.04), 0.04, sz * (d / 2 - 0.04), { rz: Math.PI / 2 });
    }
    b.box(w, 0.03, d, steel(), 0, h - 0.03, 0);
    b.box(w, 0.02, d, steel(), 0, 0.3, 0);
    b.box(w * 0.75, 0.22, d * 0.9, mat('#e53935', { rough: 0.6 }), 0, h, 0);
  },

  stool(o, b) {
    const { w, d, h } = o;
    const wd = mat('#3e2723', { rough: 0.7 });
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.box(0.04, h * 0.65, 0.04, wd, sx * w * 0.4, 0, sz * d * 0.4);
    b.box(w, 0.04, d, wd, 0, h * 0.65, 0);
    b.box(w, 0.3, 0.03, wd, 0, h * 0.68, -d * 0.45);
    b.box(w * 0.85, 0.03, 0.03, wd, 0, h * 0.25, d * 0.4);
  },

  sackPile(o, b) {
    const { w, d } = o;
    const cols = ['#fbc02d', '#f9a825', '#eeeeee'];
    for (let i = 0; i < 4; i++) {
      const m = b.add(new THREE.CapsuleGeometry(0.17, 0.35, 4, 8), mat(cols[i % 3], { rough: 0.95 }), -w / 4 + (i % 2) * (w / 2), 0.17 + Math.floor(i / 2) * 0.28, (i % 3) * 0.05 - d * 0.05, { rz: Math.PI / 2 });
      m.scale.set(1, 1, 0.6);
    }
  },

  labBench(o, b) {
    const { w, d, h } = o;
    b.box(w, h - 0.05, 0.04, mat('#d7c3a5', { map: tileTex('#d9c6a6', '#efe6d5', 6), rough: 0.5 }), 0, 0, -d / 2 + 0.02);
    b.box(w, 0.04, d, mat('#9aa4ab', { rough: 0.35, metal: 0.7 }), 0, h - 0.04, 0);
    for (const sx of [-1, 1]) b.boxc(0.04, 0.4, 0.04, M.darkSteel(), sx * w * 0.42, h - 0.3, -d * 0.1, { rx: 0.7 });
    // equipos sobre el mesón
    b.box(0.2, 0.25, 0.08, M.black(), w * 0.15, h, -d * 0.05);
    b.box(0.17, 0.12, 0.01, M.screen(), w * 0.15, h + 0.1, -d * 0.05 + 0.045);
    b.box(0.06, 0.35, 0.06, M.black(), w * 0.28, h, -d * 0.2);
    b.box(0.25, 0.08, 0.12, M.white(), -w * 0.05, h, d * 0.1);
    b.box(0.25, 0.3, 0.2, mat('#eceff1', { rough: 0.5 }), -w * 0.32, h, -d * 0.15);
    for (let i = 0; i < 3; i++) b.cyl(0.015, 0.015, 0.11, mat('#e3f2fd', { rough: 0.2, opacity: 0.7 }), w * 0.02 + i * 0.06, h + 0.055, d * 0.28);
    b.cyl(0.05, 0.05, 0.18, M.white(), w * 0.4, h + 0.09, d * 0.05);
    b.box(0.16, 0.2, 0.16, mat('#f5f5f5', { rough: 0.3, opacity: 0.9 }), -w * 0.18, h, -d * 0.2);
  },

  labNiche(o, b) {
    const { w, d, h } = o;
    const tm = mat('#d7c3a5', { map: tileTex('#d9c6a6', '#efe6d5', 3), rough: 0.5 });
    b.box(w, h * 0.55, 0.04, tm, 0, 0.9, -d / 2 + 0.02);
    for (const sx of [-1, 1]) b.box(0.04, h * 0.55, d, tm, sx * (w / 2 - 0.02), 0.9, 0);
    b.box(w, 0.04, d, mat('#9aa4ab', { rough: 0.35, metal: 0.7 }), 0, 0.9, 0);
    b.box(w, 0.9, 0.03, mat('#2b2b2b', { rough: 0.8 }), 0, 0, -d / 2 + 0.05);
    // estructura metálica superior
    const fm = M.black();
    b.box(w, 0.05, 0.05, fm, 0, h - 0.05, d / 2 - 0.03);
    for (let i = 0; i < 4; i++) b.box(0.04, 0.04, d, fm, -w / 2 + (i + 0.5) * (w / 4), h - 0.05, 0);
    b.box(0.05, h - 0.9, 0.05, fm, 0, 0.94, -d / 2 + 0.06);
    // prensa manual roja y objetos
    b.box(0.2, 0.03, 0.2, M.red(), -w * 0.05, 0.94, 0);
    for (const sx of [-1, 1]) b.box(0.025, 0.25, 0.025, mat('#9e9e9e', { rough: 0.4, metal: 0.6 }), -w * 0.05 + sx * 0.08, 0.94, 0);
    b.box(0.2, 0.03, 0.05, M.red(), -w * 0.05, 1.18, 0);
    b.cyl(0.075, 0.075, 0.13, steel(), -w * 0.05, 1.03, 0);
    b.cyl(0.01, 0.01, 0.3, steel(), -w * 0.05, 1.3, 0);
    b.box(0.25, 0.08, 0.18, M.white(), w * 0.28, 0.94, d * 0.05);
    b.box(0.2, 0.08, 0.14, mat('#1565c0', { rough: 0.5 }), w * 0.3, 1.02, d * 0.05);
    b.cyl(0.04, 0.04, 0.22, mat('#e3f2fd', { rough: 0.2, opacity: 0.7 }), w * 0.12, 1.05, d * 0.2);
    b.box(0.22, 0.06, 0.16, M.black(), -w * 0.35, 0.94, d * 0.1);
    b.box(0.18, 0.22, 0.25, mat('#c9a06a', { rough: 0.9 }), w * 0.2, 0.05, 0);
  },

  firePanel(o, b) {
    const { w, d, h } = o;
    b.box(w, h, d, M.red(), 0, 0, 0);
    b.box(w * 0.5, h * 0.95, 0.01, mat('#9e9e9e', { rough: 0.5, metal: 0.4 }), 0, h * 0.025, d / 2 + 0.002);
    b.box(w * 0.32, h * 0.45, 0.012, mat('#263238', { rough: 0.2, emissive: '#102027' }), 0, h * 0.42, d / 2 + 0.006);
  },

  acUnit(o, b) {
    const { w, d, h } = o;
    b.box(w, h, d, mat('#f7f7f7', { rough: 0.35 }), 0, 0, 0);
    b.box(w * 0.9, 0.03, 0.02, mat('#263238', { rough: 0.6 }), 0, h * 0.12, d / 2);
    b.box(0.03, 0.03, 0.01, mat('#00e5ff', { rough: 0.3, emissive: '#00bcd4' }), w * 0.35, h * 0.7, d / 2 + 0.005);
  },

  // Recinto de fermentación delimitado por cortinas de tiras de PVC transparentes
  pvcEnclosure(o, b) {
    const { w, d, h } = o;
    const pvc = mat('#cfe8f3', { rough: 0.1, metal: 0.05, opacity: 0.28, side: THREE.DoubleSide });
    const frame = mat('#9aa4ab', { rough: 0.4, metal: 0.6 });
    const strips = (len, cx, cz, alongX) => {
      const n = Math.max(2, Math.round(len / 0.3));
      for (let i = 0; i < n; i++) {
        const off = -len / 2 + (i + 0.5) * (len / n);
        b.add(new THREE.PlaneGeometry(len / n - 0.02, h - 0.1), pvc, alongX ? cx + off : cx, (h - 0.1) / 2, alongX ? cz : cz + off, alongX ? {} : { ry: Math.PI / 2 });
      }
    };
    strips(w, 0, d / 2, true);
    strips(d, -w / 2, 0, false);
    strips(d, w / 2, 0, false);
    b.box(w, 0.06, 0.06, frame, 0, h - 0.06, d / 2);
    for (const sx of [-1, 1]) b.box(0.06, 0.06, d, frame, sx * w / 2, h - 0.06, 0);
    b.box(w, 0.04, d, mat('#b0bec5', { rough: 0.3, metal: 0.6, opacity: 0.5 }), 0, h, 0);
    b.box(w, 0.01, d, mat('#a7b3ba', { rough: 0.9 }), 0, 0.005, 0);
  },

  footbath(o, b) {
    const { w, d, h } = o;
    b.box(w, h, d, mat('#37474f', { rough: 0.6 }), 0, 0, 0);
    b.box(w * 0.9, 0.01, d * 0.85, mat('#26c6da', { rough: 0.2, opacity: 0.75 }), 0, h, 0);
  },

  eppRack(o, b) {
    const { w, d, h } = o;
    b.box(w, h * 0.06, 0.04, M.yellow(), 0, h * 0.9, -d / 2 + 0.02);
    b.box(w, h * 0.92, 0.03, mat('#eceff1', { rough: 0.7 }), 0, 0, -d / 2 + 0.015);
    const items = ['#212121', '#212121', '#c6ff00', '#fdd835', '#1565c0', '#212121'];
    items.forEach((c, i) => {
      const x = -w / 2 + 0.12 + i * ((w - 0.24) / (items.length - 1));
      b.cyl(0.01, 0.01, 0.08, M.steel(), x, h * 0.86, -d / 2 + 0.08, { rx: Math.PI / 2 });
      b.box(0.16, i < 2 ? 0.28 : 0.45, 0.05, mat(c, { rough: 0.7 }), x, h * (i < 2 ? 0.62 : 0.5), -d / 2 + 0.11);
    });
    b.box(w, 0.04, d, M.wood(), 0, h * 0.35, 0);
    for (let i = 0; i < 4; i++) b.box(0.22, 0.12, 0.28, mat(i % 2 ? '#212121' : '#fafafa', { rough: 0.6 }), -w / 2 + 0.2 + i * 0.28, 0, 0);
  },

  cleaningBoard(o, b) {
    const { w, d, h } = o;
    b.box(w, h * 0.9, 0.03, mat('#e3f2fd', { rough: 0.6 }), 0, 0.1, -d / 2 + 0.015);
    const cols = ['#c62828', '#1565c0', '#2e7d32', '#fdd835'];
    cols.forEach((c, i) => {
      const x = -w / 2 + 0.18 + i * ((w - 0.36) / 3);
      b.box(0.02, h * 0.8, 0.02, M.steel(), x, 0.05, -d / 2 + 0.07);
      b.box(0.18, 0.2, 0.06, mat(c, { rough: 0.8 }), x, 0.05, -d / 2 + 0.08);
      b.box(0.12, 0.05, 0.05, mat('#fdd835', { rough: 0.5 }), x, h * 0.85, -d / 2 + 0.08);
    });
  },

  lockerBank(o, b) {
    const { w, d, h } = o;
    const n = Math.max(2, Math.round(w / 0.4));
    for (let i = 0; i < n; i++) {
      const x = -w / 2 + (i + 0.5) * (w / n);
      b.box(w / n - 0.01, h, d, mat(i % 2 ? '#1e5fa8' : '#2a6bb5', { rough: 0.5, metal: 0.3 }), x, 0, 0);
      b.box(0.02, 0.1, 0.01, M.black(), x + w / n / 3, h * 0.55, d / 2 + 0.005);
    }
  },

  // ---------- Baño ----------
  toilet(o, b) {
    const { w, d } = o;
    const wh = mat('#fafafa', { rough: 0.25, metal: 0.05 });
    b.box(w * 0.95, 0.38, 0.18, wh, 0, 0.42, -d / 2 + 0.09); // tanque
    b.box(w, 0.04, 0.2, wh, 0, 0.8, -d / 2 + 0.1);
    b.box(0.07, 0.025, 0.02, M.steel(), w * 0.3, 0.72, -d / 2 + 0.19);
    b.cyl(0.11, 0.14, 0.38, wh, 0, 0.19, d * 0.08);
    const bowl = b.cyl(w * 0.5, w * 0.4, 0.06, wh, 0, 0.41, d * 0.12);
    bowl.scale.set(1, 1, 1.25);
    const seat = b.cyl(w * 0.52, w * 0.52, 0.025, mat('#f5f5f5', { rough: 0.4 }), 0, 0.45, d * 0.12);
    seat.scale.set(1, 1, 1.25);
    b.box(w * 0.9, 0.4, 0.02, mat('#f5f5f5', { rough: 0.4 }), 0, 0.46, -d / 2 + 0.22, { rx: -0.25 }); // tapa levantada
    if (b.notLow()) b.cyl(0.06, 0.06, 0.1, mat('#ffffff', { rough: 0.9 }), -w * 0.3, 0.87, -d / 2 + 0.08, { rz: Math.PI / 2 }); // papel
  },

  pedestalSink(o, b) {
    const { w, d, h } = o;
    const wh = mat('#fafafa', { rough: 0.25, metal: 0.05 });
    b.cyl(0.08, 0.11, 0.68, wh, 0, 0.34, -d * 0.1);
    const basin = b.cyl(w / 2, w * 0.38, 0.17, wh, 0, 0.76, 0);
    basin.scale.set(1, 1, (d / w) * 1.05);
    b.cyl(w * 0.4, w * 0.4, 0.02, mat('#e0e0e0', { rough: 0.3 }), 0, 0.85, 0.02);
    b.cyl(0.015, 0.015, 0.18, M.steel(), 0, 0.92, -d / 2 + 0.06);
    b.box(0.03, 0.03, 0.12, M.steel(), 0, 0.98, -d / 2 + 0.11);
    // espejo con marco blanco
    b.box(w * 0.95, 0.6, 0.03, mat('#f2efe6', { rough: 0.6 }), 0, h - 0.62, -d / 2 + 0.015);
    b.box(w * 0.75, 0.46, 0.01, mat('#cfe3ee', { rough: 0.05, metal: 0.9 }), 0, h - 0.55, -d / 2 + 0.035);
  },

  showerStall(o, b) {
    const { w, d, h } = o;
    // plato con bordillo de cemento y azulejo beige hasta media altura
    b.box(w, 0.1, d, mat('#9e9e9e', { rough: 0.9 }), 0, 0, 0);
    b.box(w, 1.25, 0.02, mat('#e8dcc0', { map: tileTex('#e6d8bb', '#f5efe2', 4), rough: 0.4 }), 0, 0.1, -d / 2 + 0.01);
    b.box(w, 0.08, 0.021, mat('#5b8fd1', { rough: 0.4 }), 0, 1.35, -d / 2 + 0.012); // cenefa de flores
    // puertas corredizas de vidrio verde con marco bronce
    const glass = mat('#3fbfa0', { rough: 0.25, metal: 0.1, opacity: 0.6 });
    const frame = mat('#6d5a3e', { rough: 0.4, metal: 0.6 });
    b.box(w * 0.52, h - 0.15, 0.02, glass, -w * 0.24, 0.12, d / 2 - 0.03);
    b.box(w * 0.52, h - 0.15, 0.02, glass, w * 0.2, 0.12, d / 2 - 0.07);
    b.box(w, 0.04, 0.08, frame, 0, h - 0.04, d / 2 - 0.05);
    for (const sx of [-1, 1]) b.box(0.04, h, 0.08, frame, sx * (w / 2 - 0.02), 0, d / 2 - 0.05);
    b.cyl(0.05, 0.05, 0.02, M.steel(), 0, 1.9, -d / 2 + 0.12, { rx: Math.PI / 2 });
  },

  mopBucket(o, b) {
    const { w, d } = o;
    b.box(w, 0.32, d, M.yellow(), 0, 0.06, 0);
    b.box(w * 0.4, 0.22, d * 0.9, mat('#f9a825', { rough: 0.5 }), w * 0.28, 0.38, 0);
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.cyl(0.03, 0.03, 0.05, M.black(), sx * w * 0.4, 0.03, sz * d * 0.4);
    // manguera roja enrollada encima
    for (let i = 0; i < 4; i++) {
      const t = b.add(new THREE.TorusGeometry(0.17 - i * 0.012, 0.014, 6, 24), mat('#c62828', { rough: 0.6 }), -w * 0.05, 0.4 + i * 0.03, 0, { rx: Math.PI / 2 });
      t.rotation.z = i * 0.4;
    }
    b.cyl(0.012, 0.012, 1.3, mat('#90a4ae', { rough: 0.3, metal: 0.6 }), -w * 0.2, 0.75, 0, { rz: 0.5 });
    b.box(0.5, 0.02, 0.12, mat('#1565c0', { rough: 0.6 }), -w * 0.55, 0.01, 0);
  },

  // ---------- Bodega ----------
  drums(o, b) {
    const { w, d, h } = o;
    const gm = mat('#8d969b', { rough: 0.55 });
    const nx = Math.max(1, Math.round(w / 0.38));
    const nz = Math.max(1, Math.round(d / 0.38));
    const lv = h > 0.8 ? 2 : 1;
    for (let i = 0; i < nx; i++) for (let k = 0; k < nz; k++) for (let l = 0; l < lv; l++) {
      if (l === 1 && (i + k) % 2) continue;
      const x = -w / 2 + (i + 0.5) * (w / nx);
      const z = -d / 2 + (k + 0.5) * (d / nz);
      const y0 = l * 0.55;
      b.cyl(0.17, 0.17, 0.48, gm, x, y0 + 0.24, z);
      b.cyl(0.11, 0.11, 0.06, M.black(), x, y0 + 0.51, z);
    }
  },

  barrels(o, b) {
    const { w, d, h } = o;
    const n = Math.max(1, Math.round(w / 0.6));
    for (let i = 0; i < n; i++) {
      const x = -w / 2 + (i + 0.5) * (w / n);
      b.cyl(0.29, 0.29, h, mat(i % 2 ? '#1565c0' : '#1e88e5', { rough: 0.45 }), x, h / 2, 0);
      b.cyl(0.3, 0.3, 0.03, mat('#0d47a1', { rough: 0.5 }), x, h * 0.35, 0);
      b.cyl(0.3, 0.3, 0.03, mat('#0d47a1', { rough: 0.5 }), x, h * 0.7, 0);
    }
    void d;
  },

  boiler(o, b) {
    const { w, d, h } = o;
    b.cyl(w * 0.45, w * 0.45, h * 0.72, mat('#37474f', { rough: 0.5, metal: 0.2 }), 0, h * 0.36, 0);
    b.cyl(w * 0.46, w * 0.46, 0.04, mat('#90a4ae', { rough: 0.4, metal: 0.5 }), 0, h * 0.72, 0);
    b.box(w * 0.42, h * 0.2, d * 0.4, mat('#e64a19', { rough: 0.4 }), -w * 0.08, h * 0.74, 0); // quemador
    b.box(w * 0.42, 0.06, d * 0.4, mat('#bdbdbd', { rough: 0.4, metal: 0.5 }), -w * 0.08, h * 0.74, 0);
    b.cyl(0.035, 0.035, 0.4, steel(), w * 0.25, h * 0.8, d * 0.2, { rz: Math.PI / 2 });
    if (b.notLow()) b.cyl(0.16, 0.16, 0.85, mat('#9e9e9e', { rough: 0.4, metal: 0.4 }), -w * 0.62, 0.43, -d * 0.2); // cilindro de gas
  },

  dishwasher(o, b) {
    const { w, d, h } = o;
    b.box(w, h * 0.68, d, steel(), 0, 0.12, 0);
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.box(0.04, 0.12, 0.04, steelDark(), sx * (w / 2 - 0.04), 0, sz * (d / 2 - 0.04));
    b.box(w * 0.9, 0.06, 0.01, mat('#29b6f6', { rough: 0.3 }), 0, h * 0.72, d / 2 + 0.005);
    b.box(w * 0.85, h * 0.25, 0.01, steelDark(), 0, h * 0.4, d / 2 + 0.006);
    b.cyl(0.2, 0.2, h * 0.28, mat('#fdd835', { rough: 0.4 }), 0.04, h * 0.8 + h * 0.14, 0); // tanque dosificador amarillo
    b.cyl(0.05, 0.05, 0.03, M.red(), 0.04, h * 1.09, 0);
  },

  wallShelf(o, b) {
    const { w, d, h } = o;
    const fm = mat('#263238', { rough: 0.6, metal: 0.4 });
    b.box(w, 0.04, d, fm, 0, 0, 0);
    for (const sx of [-1, 1]) b.boxc(0.04, 0.4, 0.04, fm, sx * (w / 2 - 0.1), -0.18, -d / 2 + 0.03);
    if (!b.notLow()) return;
    const n = Math.max(1, Math.floor(w / 0.6));
    const cols = ['#37474f', '#2e7d32', '#37474f', '#1b5e20'];
    for (let i = 0; i < n; i++) b.box(0.52, Math.min(h, 0.32), Math.min(d, 0.38), mat(cols[i % 4], { rough: 0.7, map: crateTex(cols[i % 4]) }), -w / 2 + 0.3 + i * (w / n), 0.04, 0);
  },

  wireRack(o, b) {
    const { w, d, h } = o;
    const ch = mat('#c9d1d6', { rough: 0.25, metal: 0.9 });
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) b.cyl(0.013, 0.013, h, ch, sx * (w / 2 - 0.02), h / 2, sz * (d / 2 - 0.02));
    const lv = [0.12, 0.6, 1.08, h - 0.04];
    for (const y of lv) b.box(w, 0.02, d, mat('#b0bec5', { rough: 0.35, metal: 0.8, opacity: 0.85 }), 0, y, 0);
    if (!b.notLow()) return;
    // mangueras azules de grado alimenticio, caja de membranas y accesorios inox
    for (let i = 0; i < 3; i++) b.add(new THREE.TorusGeometry(0.26, 0.03, 8, 24), mat('#1e88e5', { rough: 0.5 }), -w * 0.12, 0.68 + i * 0.06, 0, { rx: Math.PI / 2 });
    b.box(w * 0.8, 0.12, 0.18, M.cardboard(), w * 0.05, 1.1, 0);
    for (let i = 0; i < 5; i++) b.cyl(0.025, 0.025, w * 0.7, steel(), 0, h + 0.02 + (i % 2) * 0.05, -d * 0.3 + i * 0.12, { rz: Math.PI / 2 });
    b.box(w * 0.55, 0.28, d * 0.85, mat('#263238', { rough: 0.6 }), w * 0.18, 0.14, 0);
    b.box(0.25, 0.25, 0.25, mat('#cfd8dc', { rough: 0.5, metal: 0.3 }), -w * 0.3, 0.14, 0);
  },

  paintCans(o, b) {
    const { w, d } = o;
    const cols = ['#1a237e', '#c62828', '#eceff1', '#1a237e', '#455a64'];
    for (let i = 0; i < 5; i++) {
      const x = -w / 2 + 0.12 + (i % 3) * ((w - 0.24) / 2);
      const z = i < 3 ? -d * 0.2 : d * 0.25;
      b.cyl(0.09, 0.09, 0.19, mat(cols[i], { rough: 0.5, metal: 0.3 }), x, 0.095, z);
      b.cyl(0.092, 0.092, 0.015, M.steel(), x, 0.19, z);
    }
    b.cyl(0.16, 0.15, 0.36, M.white(), w * 0.35, 0.18, d * 0.15);
  },

  utilitySink(o, b) {
    const { w, d, h } = o;
    b.cyl(Math.min(w, d) * 0.42, Math.min(w, d) * 0.42, h * 0.8, mat('#1976d2', { rough: 0.45 }), -w * 0.15, h * 0.4, 0);
    b.box(w * 0.75, 0.2, d * 0.85, steel(), w * 0.05, h * 0.8, 0);
    b.box(w * 0.6, 0.02, d * 0.65, steelDark(), w * 0.05, h * 0.995, 0);
    for (const sx of [-1, 1]) b.box(0.03, h * 0.8, 0.03, steel(), w * 0.05 + sx * w * 0.35, 0, d * 0.35);
    b.cyl(0.015, 0.015, 0.25, M.steel(), w * 0.05, h + 0.12, -d * 0.35);
    b.box(0.06, 0.18, 0.04, mat('#c62828', { rough: 0.8 }), w * 0.4, h * 0.6, d * 0.4);
  }
};

