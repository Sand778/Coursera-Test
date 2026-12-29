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
  const sh = {tl: 'radial-gradient(ellipse 78% 74% at 24% 16%,rgba(14,8,14,.80),rgba(14,8,14,.42) 52%,transparent 82%)', t: 'linear-gradient(180deg,rgba(12,8,18,.62),rgba(12,8,18,.25) 32%,transparent 46%)', c: 'radial-gradient(ellipse 70% 75% at 50% 50%,rgba(14,8,14,.84),rgba(14,8,14,.45) 65%,rgba(14,8,14,.15))', dark: 'linear-gradient(180deg,rgba(14,10,12,.55),rgba(14,10,12,.80))'}[al] ?? 'none';
  await pg.setViewportSize({width: w, height: h});
  await pg.setContent(`<style>${FT}*{margin:0;box-sizing:border-box}body{width:${w}px;height:${h}px;position:relative;overflow:hidden;${art ? `background:url(${A[art]}) ${pos}/cover` : 'background:transparent'}}.v{position:absolute;inset:0;background:${sh}}
  .w{position:absolute;font-family:T;text-align:center;line-height:1}.tl{left:${w * .045}px;top:${h * .09}px}.t.t{} .w.t{left:0;right:0;top:${h * .055}px}.c,.logo{inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center}
  .w>.t{font-weight:800;letter-spacing:.035em;margin-right:-.035em;background:linear-gradient(180deg,#fff3cf 8%,#f3c869 48%,#c07f2c 78%,#f0c875 100%);-webkit-background-clip:text;color:transparent;filter:drop-shadow(0 ${fs_ * .022}px ${fs_ * .012}px rgba(30,10,4,.95)) drop-shadow(0 0 ${fs_ * .16}px rgba(20,8,6,.75))}
  .s{margin-top:.55em;font-weight:600;letter-spacing:.40em;margin-right:-.40em;color:#fbe7bd;text-shadow:0 .06em .10em rgba(20,8,6,.95),0 0 .7em rgba(20,8,6,.9)}</style><div class="v"></div>${title}`);
  await pg.evaluate(() => document.fonts.ready); await pg.screenshot({path: path.join(root, 'store_kit/arte', f + '.png'), omitBackground: !!tr});
}
// logros: conseguido y bloqueado, con los identificadores y textos que usa el juego
const src = fs.readFileSync(path.join(root, 'src/platform/platform.gd'), 'utf8'), re = /\["([A-Z0-9]+)","([a-z0-9-]+)","([^"|]*)\|([^"]*)","([^"|]*)\|([^"]*)"\]/g, rows = [['API_NAME', 'nombre_es', 'nombre_en', 'descripcion_es', 'descripcion_en', 'icono', 'icono_bloqueado']]; await pg.setViewportSize({width: 256, height: 256});
for (const [, id, ic, ne, nn, de, dn] of src.slice(0, src.indexOf('const PACKS')).matchAll(re)) {
  const i = img(`assets/icons/${ic}.png`); rows.push([id, ne, nn, de, dn, id + '.png', id + '_no.png']);
  for (const on of [1, 0]) { await pg.setContent(`<style>*{margin:0}body{width:256px;height:256px;background:${on ? 'radial-gradient(circle at 50% 36%,#7a2a1c,#2a110c 78%)' : 'radial-gradient(circle at 50% 36%,#33302e,#141211 78%)'};display:grid;place-items:center}div{width:164px;height:164px;background:${on ? 'linear-gradient(180deg,#fff0c4,#e3ad4c 60%,#b87a2a)' : '#6b6560'};-webkit-mask:url(${i}) center/contain no-repeat;mask:url(${i}) center/contain no-repeat}body:after{content:"";position:absolute;inset:7px;border:4px solid ${on ? '#d9a441' : '#4a4541'};border-radius:20px}</style><div></div>`); await pg.screenshot({path: path.join(root, 'store_kit/logros', id + (on ? '' : '_no') + '.png')}); }
}
fs.writeFileSync(path.join(root, 'store_kit/logros/logros.csv'), '\ufeff' + rows.map(r => r.map(x => `"${x.replace(/"/g, '""')}"`).join(',')).join('\n') + '\n'); console.log('imagenes', L.length, 'logros', rows.length - 1); await br.close();
