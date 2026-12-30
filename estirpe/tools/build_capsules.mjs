// Compone las imagenes de tienda de Steam y Epic a partir de build/arte_*.png, y los iconos de los logros.
// Uso: node tools/build_capsules.mjs   (necesita Playwright; antes hay que generar el arte con tools/key_art.tscn)
import fs from 'fs'; import path from 'path'; import {createRequire} from 'module';
const root = path.resolve(path.dirname(new URL(import.meta.url).pathname), '..'), {chromium} = createRequire('/')('playwright');
const b64 = f => fs.readFileSync(path.join(root, f)).toString('base64'), img = f => `data:image/png;base64,${b64(f)}`;
const A = {ancho: img('build/arte_ancho.png'), calle: img('build/arte_calle.png'), detalle: img('build/arte_detalle.png')}, EM = img('assets/emblem.png'), FT = `@font-face{font-family:T;src:url(data:font/woff2;base64,${b64('assets/fonts/title.woff2')});font-weight:400 900}`;
// [archivo, ancho, alto, arte, posicion del arte, tamano del titulo, alineacion, transparente, sin subtitulo]
const L = [
  ['steam/cabecera_920x430', 920, 430, 'detalle', '50% 70%', 104, 'tl'], ['steam/capsula_pequena_462x174', 462, 174, 'detalle', '40% 92%', 74, 'c', 0, 1], ['steam/capsula_principal_1232x706', 1232, 706, 'detalle', '50% 60%', 138, 'tl'], ['steam/capsula_vertical_748x896', 748, 896, 'calle', '50% 100%', 124, 't'],
  ['steam/biblioteca_600x900', 600, 900, 'calle', '40% 100%', 100, 't'], ['steam/biblioteca_cabecera_920x430', 920, 430, 'detalle', '50% 70%', 104, 'tl'], ['steam/biblioteca_hero_3840x1240', 3840, 1240, 'ancho', '50% 50%', 0, ''], ['steam/biblioteca_logo_1280x480', 1280, 480, '', '', 214, 'logo', 1],
  ['steam/fondo_pagina_1438x810', 1438, 810, 'detalle', '50% 60%', 0, 'dark'], ['epic/horizontal_2560x1440', 2560, 1440, 'detalle', '50% 50%', 280, 'tl'], ['epic/vertical_1200x1600', 1200, 1600, 'calle', '50% 100%', 200, 't'], ['epic/logo_1280x480', 1280, 480, '', '', 214, 'logo', 1]];
const br = await chromium.launch(), pg = await br.newPage({deviceScaleFactor: 1});
for (const [f, w, h, art, pos, fs_, al, tr, nosub] of L) {
  const title = fs_ ? `<div class="w ${al}"><div class="t" style="font-size:${fs_}px">ESTIRPE</div>${nosub ? '' : `<div class="s" style="font-size:${fs_ * .245}px">DIEZ MILENIOS</div>`}</div>` : '';
  const dusk = 'radial-gradient(ellipse 60% 62% at 96% 34%,rgba(255,186,96,.62),rgba(255,150,80,.22) 55%,transparent 80%),linear-gradient(180deg,rgba(36,22,66,.90),rgba(92,40,74,.66) 22%,rgba(196,92,66,.34) 40%,transparent 58%)';
  const sh = {tl: dusk, t: 'linear-gradient(180deg,rgba(30,20,62,.88),rgba(80,38,78,.62) 20%,rgba(206,104,70,.34) 40%,transparent 56%)', c: 'radial-gradient(ellipse 72% 80% at 50% 50%,rgba(26,12,30,.80),rgba(40,16,34,.42) 65%,rgba(60,24,40,.12))', dark: 'linear-gradient(180deg,rgba(14,10,12,.55),rgba(14,10,12,.80))'}[al] ?? (art ? dusk : 'none');
  await pg.setViewportSize({width: w, height: h});
  await pg.setContent(`<style>${FT}*{margin:0;box-sizing:border-box}body{width:${w}px;height:${h}px;position:relative;overflow:hidden;background:transparent}.v,.a{position:absolute;inset:0}.a{${art ? `background:url(${A[art]}) ${pos}/cover;filter:saturate(1.22) contrast(1.07)` : ''}}.v{background:${sh}}
  .w{position:absolute;font-family:T;text-align:center;line-height:1}.tl{left:${w * .045}px;top:${h * .09}px}.t.t{} .w.t{left:0;right:0;top:${h * .055}px}.c,.logo{inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center}
  .w>.t{font-weight:800;letter-spacing:.035em;margin-right:-.035em;background:linear-gradient(180deg,#fff3cf 8%,#f3c869 48%,#c07f2c 78%,#f0c875 100%);-webkit-background-clip:text;color:transparent;filter:drop-shadow(0 ${fs_ * .022}px ${fs_ * .012}px rgba(30,10,4,.95)) drop-shadow(0 0 ${fs_ * .16}px rgba(20,8,6,.75))}
  .s{margin-top:.55em;font-weight:600;letter-spacing:.40em;margin-right:-.40em;color:#fbe7bd;text-shadow:0 .06em .10em rgba(20,8,6,.95),0 0 .7em rgba(20,8,6,.9)}</style><div class="a"></div><div class="v"></div>${title}`);
  await pg.evaluate(() => document.fonts.ready); await pg.screenshot({path: path.join(root, 'store_kit/arte', f + '.png'), omitBackground: !!tr});
}
// logros: conseguido y bloqueado, con los identificadores y textos que usa el juego
const src = fs.readFileSync(path.join(root, 'src/platform/platform.gd'), 'utf8'), re = /\["([A-Z0-9]+)","([a-z0-9-]+)","([^"|]*)\|([^"]*)","([^"|]*)\|([^"]*)"\]/g, rows = [['API_NAME', 'nombre_es', 'nombre_en', 'descripcion_es', 'descripcion_en', 'icono', 'icono_bloqueado']]; await pg.setViewportSize({width: 256, height: 256});
for (const [, id, ic, ne, nn, de, dn] of src.slice(0, src.indexOf('const PACKS')).matchAll(re)) {
  const i = img(`assets/icons/${ic}.png`); rows.push([id, ne, nn, de, dn, id + '.png', id + '_no.png']);
  for (const on of [1, 0]) { await pg.setContent(`<style>*{margin:0}body{width:256px;height:256px;background:${on ? 'radial-gradient(circle at 50% 36%,#7a2a1c,#2a110c 78%)' : 'radial-gradient(circle at 50% 36%,#33302e,#141211 78%)'};display:grid;place-items:center}div{width:164px;height:164px;background:${on ? 'linear-gradient(180deg,#fff0c4,#e3ad4c 60%,#b87a2a)' : '#6b6560'};-webkit-mask:url(${i}) center/contain no-repeat;mask:url(${i}) center/contain no-repeat}body:after{content:"";position:absolute;inset:7px;border:4px solid ${on ? '#d9a441' : '#4a4541'};border-radius:20px}</style><div></div>`); await pg.screenshot({path: path.join(root, 'store_kit/logros', id + (on ? '' : '_no') + '.png')}); }
}
fs.writeFileSync(path.join(root, 'store_kit/logros/logros.csv'), '\ufeff' + rows.map(r => r.map(x => `"${x.replace(/"/g, '""')}"`).join(',')).join('\n') + '\n'); console.log('imagenes', L.length, 'logros', rows.length - 1); await br.close();
