// Iconos pixel-art de 12x12 escritos como texto.
const PAL = { k: '#1d1a26', w: '#fbf7e6', g: '#f2c14e', G: '#c98a2b', o: '#e8853a', r: '#d1433f', d: '#8a2a35', b: '#4a90d9', n: '#274c86', c: '#7fdbe0', v: '#9a6bd1', V: '#5f3f94', p: '#eb8fb4', e: '#6cbc50', f: '#2f7a45', t: '#c4955a', u: '#7a5236', s: '#c3cad6', a: '#6d7587', y: '#ffe99a' };
const I = {
  cuna: '.....y....../..y..y..y.../...y.g.y..../.....g....../....gog...../...goyog..../...goyyog.../..gorywrog../..goryyrog../...grrrrg.../..uuuuuuuu../.uu.uuuu.uu.',
  huellas: '............/.uu......../uttu......../uttu..uu..../.uu..uttu.../..u..uttu.../......uu..../.uu...u...../uttu...uu.../uttu..uttu../.uu...uttu../.......uu...',
  bebe: '....tttt..../...tyyyyt.../..tyyyyyyt../..tykyykyt../..tyyyyyyt../..tpyrrypt../...tyyyyt.../..cccccccc../.cwwwwwwwwc./.cwcwwwwcwc./.cwwwwwwwwc./..cccccccc..',
  columna: '.wwwwwwwwww./.ssssssssss./..wswswsws../...wswsws.../...wswsws.../...wswsws.../...wswsws.../...wswsws.../...wswsws.../..wswswsws../.wwwwwwwwww./.aaaaaaaaaa.',
  subir: '.....g....../....ggg...../...ggggg..../..gg.g.gg.../.....g....../.....g....../...eeeee..../..eeeeeeee../.etteeettee./.ttuttttutt./cbbbbbbbbbbc/.bnbbnbbnbb.',
  bajar: '.....b....../.....b....../..bb.b.bb.../...bbbbb..../....bbb...../.....b....../ee.......ee./tee.....eett/ttte...ettut/uttcbbbcttuu/cbbbbbbbbbbc/.bnbbnbbnbb.',
  monte: '............/.....w....../....www...../....wsws..../...wssaa.w../...ssaaawwa./..sssaaassaa/..ssaaassaaa/.sssaasssaaa/.ssaaassaaaa/ssaaassaaaaa/eeffeeefffef',
  arbol: '....eee...../...eeeee..../..eeyeeef.../.eeyeeeeff../.eeeeeeeff../.feeeeffff../..ffefff..../....uu....../....uu..u.../....uuuu..../....uu....../..feuufef...',
  trigo: '.....g....../....gyg...../..g.gyg.g.../..gg.g.gg.../...gygyg..../..g..g..g.../..gg.g.gg.../...gygyg..../.....e....../..e..e..e.../...eeeee..../.....e......',
  gota: '.....c....../.....c....../....cbc...../....cbb...../...cbbbb..../..cwbbbbb.../..cwbbbbb.../..wbbbbbn.../..bbbbbbn.../...bbbbn..../....nnn...../............',
  lluvia: '....sss...../..sswwwss.../.swwwwwwwss./swwwwwwwwwws/ssswwwwsssss/.aaaaaaaaaa./............/..b...b...b./.b...b...b../...c...c..../..c...c...c./.c...c...c..',
  corazon: '............/..rr...rr.../.rprr.rrrr../rpprrrrrrrd./rprrrwrrrrd./rrrrwwwrrrd./rrrrrwrrrrd./.rrrrrrrrd../..rrrrrrd.../...rrrrd..../....rrd...../.....d......',
  profeta: '...gggggg.../..g......g../...gggggg.../....tyyt..../....tyyt..../....uttu..../...wwwwww.g./..wwwwwwwwg./..wswwwwswg./..wswwwwsg../...wswwsw.../...wswwsw...',
  corona: '............/.....r....../.g..ggg..g../.gg.gyg.gg../.gygyyygyg../.gyyyyyyyg../.gyyyryyyg../.gyrygyryg../.ggggggggg../.GGGGGGGGG../............/............',
  halo: '...gyyyyg.../..gy....yg../...gyyyyg.../............/..y..yy..y../...y.yy.y.../....wwww..../.yywwwwwwyy./....wwww..../...y.yy.y.../..y..yy..y../............',
  bombilla: '....gggg..../...gyyyyg.../..gywwyyyg../..gywyyyyg../..gyyyyyyg../..gyyoyoyg../...gyooyg.../....gyyg..../....ssss..../....aaaa..../....ssss..../.....aa.....',
  ojo: '............/...yyyyyy.../..y......y../...wwwwww.../..wwbbbbww../.wwbbkkbbww./wwwbkkwkbwww/.wwbbkkbbww./..wwbbbbww../...wwwwww.../..y.y..y.y../............',
  olvido: '.sssssss..../.swwwwwss.../.swaaawwss../.swwwwwwws../.swaaaaaws../.swwwww.w.../.swaa.w...w./.sww.w..w.../.sw.w..w..w./.s.w..w...../..w..w..w.../............',
  eclipse: '.....o....../..o.....o.../....ooo...../...okkko..../.o.kkkkk.o../..okkkkko.../..okkkkkoo../..okkkkko.../.o.kkkkk.o../...okkko..../..o.ooo.o.../.....o......',
  mascara: '............/.ggggg....../gyyyyyg...../gykykyg...../gyyyyygvvvv./gyrryygVvvvv/.gyyygVkvkvv/..ggg.Vvvvvv/......VvvVvv/......VvVvVv/.......Vvvv./............',
  balanza: '.....gg...../.gggggggggg./..g..GG..g../..g..GG..g../.g.g.GG.g.g./.g.g.GG.g.g./gggggGGggggg/.ooo.GG.ooo./.....GG...../.....GG...../...GGGGGG.../..gggggggg..',
  espada: '..........ss/.........sws/........sws./.......sws../......sws.../.....sws..../.g..sws...../.ggsws....../..ggs......./..uggg....../.uu..g....../uu..........',
  escudo: '.ssssssssss./.sbbbbggggs./.sbbbbggggs./.sbbwbgwggs./.sbwwwwwwgs./.sbbwbgwggs./.sggwgbwbbs./.sgggggbbbs./..sggggbbs../...sggbbs.../....sgbs..../.....ss.....',
  casco: '....rrrr..../...rrrrrr.../..rrssssr.../..rsswwss.../..sssssssg../.gssssssgg../.gskksskkg../.gskkgskkg../..sssgsssg../..ss.g.ss.../..ss...ss.../..s.....s...',
  discordia: '.r........r./rrr......rrr/.rrr....rrr./..rrr..rrr../...rrrrrr.../....dood..../....oyyo..../...rdoodr.../..rrr..rrr../.rrr....rrr./rrd......drr/.d........d.',
  paloma: '......ww..../.....wwkw.../..w..wwwwo../.wwwwwwww.../wwwwwwwww.../.wswwwwww.../..wswwwws.e./...sswws.ee./.....ss.ee../....w..e..../...ww......./............',
  manos: '............/............/bbb......rrr/bbbbt..trrrr/bbbttttttrrr/bbbtttttttrr/bbbttytttttr/bbbtttytttrr/.bb.ttttt.r./.....ttt..../............/............',
  rayo: '......ggg.../.....gyg..../....gyyg..../...gyyg...../..gyyygggg../..ggyyyyyg../....gyyyg.../....gyyg..../...gyyg...../...gyg....../..ggg......./..g.........',
  solseco: '...o..o..o../....gggg..../.o.gyyyyg.o./...gyyyyg.../.o.gyyyyg.o./....gggg..../...o..o..o../............/uttuttttuttu/ttkttktttktt/tktttktttttk/kttktttkttkt',
  calavera: '...wwwwww.../..wwwwwwww../.wwwwwwwwww./.wwkkwwkkww./.wkkkwwkkkw./.wwkkwwkkww./.wwwwkkwwww./..wwwwwwww../...swwwws.../...wkwkww.../...wkwkww.../....ssss....',
  grieta: 'eeeeekkeeeee/eeeekkeeeeee/ttttkktttttt/tttttkkttttt/ttttttkktttt/tttttkkkkttt/uuukkkuukkuu/uuukkuuuuuuu/uuuukkuuuuuu/uuuuukkuuuuu/uuuukkuuuuuu/uuukkuuuuuuu',
  ola: '............/....cccc..../..ccwwwwcc../.cwbbbbwwc../.cbbbb..wc.../cbbbb..c..../cbbbb......./bbbbbb....c./bbbbbbbcccbb/bnbbbbbbbbbb/bbbnbbnbbnbb/nbbbbbbbbbbn',
  volcan: '...a..aa..../....aa..a.../...a.oa...../....oyo...../...ayoya..../...aoroa..../..aauraaa.../..auaroaua../.aauaaraaaa./.auaaaoruaa./aauaaaaraaaa/uuuuuuuuuuuu',
  meteoro: '..........oy/.......o.oyo/......ooyyo./....ooyyoo../..ooyywoo.../.oaaawyo..../.aasaaao..../oaaaakao..../oakaaaao..../.aaasaa...../..aaaa....../............',
  moneda: '............/...gggggg.../..gyyyyyyg../.gyyGGGyyyg./.gyGyyyGyyg./.gyGyyyyyyg./.gyyGGGyyyg./.gyyyyyGyyg./.gyGyyyGyyg./.gyyGGGyyyg./..gGGGGGGg../...GGGGGG...',
  libro: '............/.uuuuuuuuuu./uwwwwwuwwwwu/uwaaawuwaawu/uwwwwwuwwwwu/uwaaawuwaaau/uwwwwwuwwwwu/uwaawwuwaawu/uwwwwwuwwwwu/uuuuuuuuuuuu/.....uu...../............',
  templo: '.....gg...../....gyyg..../...wwwwww.../..wwwwwwww../.wwwwwwwwww./.ssssssssss./..ws.ws.ws../..ws.ws.ws../..ws.ws.ws../..ws.ws.ws../.wwwwwwwwww./.aaaaaaaaaa.',
  barco: '.....u....../.....uwww.../..wwwuwwww../.wwwwuwwww../.wwwwuwww.../..wwwu....../.....u....../uuuuuuuuuuu./.uttttttttu./..uuuuuuu.../bcbbcbbbcbbb/.bnbbnbbnbb.',
  sol: '.....g....../.g...g...g../..g.....g.../....ggg...../...gyyyg..../gg.gyyyg.gg./...gyyyg..../....ggg...../..g.....g.../.g...g...g../.....g....../............',
  estrella: '.....y....../.....y....../....gyg...../....gyg...../yyyyyyyyyyy./.gyyyyyyyg../..gyyyyyg.../..gyyyyyg.../..gyygyyg.../.gyyg.gyyg../.gyg...gyg../............',
  fe: '.....y....../.....y....../....yw....../....ywy...../..y.ywwy..../..yyywwyy.../.yywwwwwyy../.yywwwwwyy../.gyywwwwyg../..gyywwyg.../...ggyyg..../............',
  gente: '............/..tt....tt../..tt.tt.tt../.rr..tt..bb./.rrr.gg.bbb./.rrrggggbbb./.rrrggggbbb./.rr.gggg.bb./..r.gggg.b../..r.g..g.b../..r.g..g.b../............',
  pergamino: '.tttttttttt./tyyyyyyyyytt/tuyyyyyyyyut/.tyuuuuuyyt./.tyyyyyyyyt./.tyuuuuyyyt./.tyyyyyyyyt./.tyuuuuuuyt./.tyyyyyyyyt./tyyyyyyyyyut/ttyyyyyyyytt/.tttttttttt.',
  menu: '............/............/.wwwwwwwwww./.wwwwwwwwww./............/.wwwwwwwwww./.wwwwwwwwww./............/.wwwwwwwwww./.wwwwwwwwww./............/............',
  pausa: '............/............/..www..www../..www..www../..www..www../..www..www../..www..www../..www..www../..www..www../..www..www../............/............',
  play1: '............/...ww......./...wwww...../...wwwwww.../...wwwwwww../...wwwwwwww./...wwwwwww../...wwwwww.../...wwww...../...ww......./............/............',
  play2: '............/............/.ww...ww..../.wwww.wwww../.wwwwwwwwww./.wwwwwwwwwww/.wwwwwwwwww./.wwww.wwww../.ww...ww..../............/............/............',
  play3: '............/............/w...w...w.../ww..ww..ww../www.www.www./wwwwwwwwwwww/www.www.www./ww..ww..ww../w...w...w.../............/............/............',
  capas: '............/.rrrrr.bbbb./.rddddrbnnb./.rddddrbnnnb/.rrddrbbnnnb/...rrbnnnnb./.gggggbbnnb./.gGGGGgbbb../.gGGGGGg..../..gGGGGg..../...gggg...../............',
  sonido: '............/.....w..w.../....ww...w../.wwwww.w..w./.wwwww..w.w./.wwwww..w.w./.wwwww..w.w./.wwwww.w..w./....ww...w../.....w..w.../............/............',
  mudo: '............/.....w....../....ww....../.wwwww.r..r./.wwwww..rr../.wwwww..rr../.wwwww.r..r./.wwwww....../....ww....../.....w....../............/............',
  cerrar: '............/............/..ww....ww../..www..www../...wwwwww.../....wwww..../....wwww..../...wwwwww.../..www..www../..ww....ww../............/............',
  dado: '............/..ssssssss../.swwwwwwwws./.swrwwwwrws./.swwwwwwwws./.swwwwwwwws./.swwwrrwwws./.swwwrrwwws./.swwwwwwwws./.swrwwwwrws./.swwwwwwwws./..ssssssss..',
  basura: '....ssss..../.ssssssssss./............/..ssssssss../..swswswss../..swswswss../..swswswss../..swswswss../..swswswss../..swswswss../...ssssss.../............',
  atras: '............/.....w....../....ww....../...www....../..wwwwwwww../.wwwwwwwww../..wwwwwwww../...www....../....ww....../.....w....../............/............',
  mano: '.....ww...../.....ww...../.....ww...../.....www..../..w..wwwww../..ww.wwwwww./...wwwwwwww./...wwwwwwww./....wwwwwww./....wwwwww../.....wwwww../............',
  listo: '............/..........e./.........ee./........ee../.......ee.../.e.....ee.../.ee...ee..../..ee.ee...../...eeee...../....ee....../............/............',
};
const EM = {
  sol: '...#.../.#...#./..###../#.###.#/..###../.#...#./...#...', luna: '..###../.##..../##...../##...../##...../.##..../..###..', ola: '......./.##..../#..#..#/....##./.##..../#..#..#/....##.',
  monte: '......./...#.../..###../..###../.#####./.##.##./###.###', arbol: '..###../.#####./.#####./..###../...#.../...#.../..###..', ojo: '......./..###../.#...#./#..#..#/.#...#./..###../.......',
  espiral: '.#####./#.....#/#.###.#/#.#.#.#/#.#..#./#..###./.##....', estrella: '...#.../...#.../#######/.#####./..###../.##.##./.#...#.', llama: '...#.../..##.../.##..#./.##.##./#####.#/##..###/.#####.',
  rombo: '...#.../..###../.##.##./##...##/.##.##./..###../...#...', rayo: '...###./..###../.###.../.#####./...##../..##.../..#....', cuerno: '#.....#/##...##/##...##/.##.##./..###../..###../...#...',
};
const cache = {};
export function iconCanvas(name) {
  if (cache[name]) return cache[name];
  const s = I[name] || I.estrella, c = document.createElement('canvas'); c.width = c.height = 12; const g = c.getContext('2d');
  s.split('/').forEach((r, y) => { for (let x = 0; x < Math.min(12, r.length); x++) { const q = PAL[r[x]]; if (q) { g.fillStyle = q; g.fillRect(x, y, 1, 1); } } });
  return cache[name] = c;
}
const urls = {};
export const iconURL = n => urls[n] || (urls[n] = iconCanvas(n).toDataURL());
export const icon = (n, cls = '') => `<img class="ic ${cls}" src="${iconURL(n)}" alt="" draggable="false">`;
export function emblemCanvas(name, color, bg) {
  const k = 'e' + name + color + (bg || ''); if (cache[k]) return cache[k];
  const c = document.createElement('canvas'), p = bg ? 2 : 0; c.width = c.height = 7 + p * 2; const g = c.getContext('2d');
  if (bg) { g.fillStyle = bg; g.fillRect(1, 0, 9, 11); g.fillRect(0, 1, 11, 9); }
  g.fillStyle = color; EM[name].split('/').forEach((r, y) => { for (let x = 0; x < 7; x++) if (r[x] === '#') g.fillRect(x + p, y + p, 1, 1); });
  return cache[k] = c;
}
export const emblem = (name, bg, cls = '') => { const k = 'u' + name + bg; const u = urls[k] || (urls[k] = emblemCanvas(name, lum(bg) > .62 ? '#1d1a26' : '#fffdf2', bg).toDataURL()); return `<img class="em ${cls}" src="${u}" alt="" draggable="false">`; };
export function lum(h) { return (parseInt(h.slice(1, 3), 16) * .3 + parseInt(h.slice(3, 5), 16) * .59 + parseInt(h.slice(5, 7), 16) * .11) / 255; }
export const ICONS = Object.keys(I), EMBLEM_IDS = Object.keys(EM);
