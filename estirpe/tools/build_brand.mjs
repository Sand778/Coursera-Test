// Emblema original de Estirpe (arbol y raices en espejo, diez marcas): icono, splash y logotipo.
import fs from 'fs'; import path from 'path'; import {createRequire} from 'module';
const nm = process.argv[2], req = createRequire(path.join(nm, 'x.js')), {Resvg} = req('@resvg/resvg-js'); const root = path.join(path.dirname(new URL(import.meta.url).pathname), '..');
let seed = 7; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
function branch(x, y, a, len, w, d, up, out, tips) {
  const x2 = x + Math.cos(a) * len, y2 = y + Math.sin(a) * len * 1.0, mx = (x + x2) / 2 + Math.cos(a + Math.PI / 2) * len * .10 * (rnd() - .5) * 2, my = (y + y2) / 2;
  const nx = Math.cos(a + Math.PI / 2), ny = Math.sin(a + Math.PI / 2), w2 = w * .66; out.push(`M${x + nx * w},${y + ny * w} Q${mx + nx * w * .8},${my + ny * w * .8} ${x2 + nx * w2},${y2 + ny * w2} L${x2 - nx * w2},${y2 - ny * w2} Q${mx - nx * w * .8},${my - ny * w * .8} ${x - nx * w},${y - ny * w} Z`);
  if (d === 0) { tips.push([x2, y2]); return; }
  const n = d > 2 ? 4 : (d > 1 ? 3 : 2); for (let i = 0; i < n; i++) { const sp = n === 4 ? .66 : n === 3 ? .50 : .52; branch(x2, y2, a + (i - (n - 1) / 2) * sp + (rnd() - .5) * .10, len * (d > 2 ? 1.02 : .70 + rnd() * .08), w2, d - 1, up, out, tips); }
}
export function emblem(bg = true) {
  const up = [], ut = [], dn = [], dt = []; seed = 7; branch(256, 268, -Math.PI / 2, 58, 17, 3, true, up, ut); seed = 7; branch(256, 262, Math.PI / 2, 46, 17, 3, false, dn, dt);
  let ticks = ''; for (let i = 0; i < 10; i++) { const a = -Math.PI / 2 + i * Math.PI / 5, c = Math.cos(a), s = Math.sin(a); ticks += `<path d="M${256 + c * 214},${256 + s * 214} L${256 + c * 236},${256 + s * 236}" stroke="#e9bd63" stroke-width="10" stroke-linecap="round"/>`; }
  const leaves = ut.map(([x, y]) => `<circle cx="${x}" cy="${y}" r="8" fill="#ffe0a0"/>`).join('') + dt.map(([x, y]) => `<circle cx="${x}" cy="${y}" r="4" fill="#b5452c"/>`).join('');
  return `<defs><linearGradient id="g" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffe3a3"/><stop offset=".55" stop-color="#d9a441"/><stop offset="1" stop-color="#8c5a1e"/></linearGradient><radialGradient id="b" cx=".5" cy=".42" r=".75"><stop offset="0" stop-color="#4a1d14"/><stop offset=".6" stop-color="#24110c"/><stop offset="1" stop-color="#0d0806"/></radialGradient><linearGradient id="r" gradientUnits="userSpaceOnUse" x1="0" y1="262" x2="0" y2="450"><stop offset="0" stop-color="#c98b34"/><stop offset="1" stop-color="#8a3220"/></linearGradient><linearGradient id="u" gradientUnits="userSpaceOnUse" x1="0" y1="90" x2="0" y2="270"><stop offset="0" stop-color="#ffe3a3"/><stop offset="1" stop-color="#d08f33"/></linearGradient></defs>
  ${bg ? '<rect x="6" y="6" width="500" height="500" rx="92" fill="url(#b)"/><rect x="13" y="13" width="486" height="486" rx="86" fill="none" stroke="#7d6237" stroke-width="3"/>' : ''}<circle cx="256" cy="256" r="200" fill="none" stroke="url(#g)" stroke-width="7"/><circle cx="256" cy="256" r="187" fill="none" stroke="#d9a441" stroke-opacity=".35" stroke-width="2"/>${ticks}<path d="M84,266 H428" stroke="#d9a441" stroke-opacity=".6" stroke-width="3"/><path d="${dn.join(' ')}" fill="url(#r)"/><path d="${up.join(' ')}" fill="url(#u)"/>${leaves}`;
}
const png = (svg, w) => new Resvg(svg, {fitTo: {mode: 'width', value: w}, font: {loadSystemFonts: false, fontFiles: fs.existsSync(root + '/tools/fonts/title.ttf') ? [root + '/tools/fonts/title.ttf'] : [], defaultFontFamily: 'Cinzel'}}).render().asPng();
if (process.argv[1].endsWith('build_brand.mjs')) {
  const sq = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">${emblem()}</svg>`, bare = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">${emblem(false)}</svg>`;
  fs.writeFileSync(root + '/assets/icon.png', png(sq, 512)); fs.writeFileSync(root + '/assets/emblem.png', png(bare, 512)); fs.mkdirSync(root + '/build', {recursive: true}); fs.writeFileSync(root + '/build/icon_1024.png', png(sq, 1024));
  fs.writeFileSync(root + '/assets/splash.png', png(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1280 720"><rect width="1280" height="720" fill="#0b0908"/><g transform="translate(496,190) scale(.5625)">${emblem(false)}</g></svg>`, 1280));
}
