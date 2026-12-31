// Cada pueblo tiene su propia lengua: sílabas distintas para ciudades, líderes y obras.
const ONSETS = [
  ['k', 't', 'r', 'n', 'm', 'h', 'ch'], ['l', 'v', 's', 'f', 'n', 'm', 'd'], ['b', 'd', 'g', 'z', 'r', 'k', 'gr', 'dr'],
  ['t', 'tl', 'x', 'c', 'm', 'n', 'p'], ['s', 'sh', 'n', 'y', 'm', 'k', 'r'], ['p', 'k', 't', 'l', 'm', 'w', 'n'],
  ['br', 'c', 'f', 'gw', 'll', 'm', 'r', 'th'], ['j', 'kh', 'm', 's', 'z', 'r', 'n'], ['v', 'sk', 'h', 'st', 'b', 'r', 'n'],
];
const VOWELS = [['a', 'i', 'u'], ['a', 'e', 'i', 'o'], ['a', 'o', 'u'], ['a', 'e', 'i', 'a', 'o'], ['a', 'e', 'ai', 'o'], ['a', 'i', 'o', 'ua'], ['e', 'i', 'y', 'a', 'o'], ['a', 'a', 'i', 'ou'], ['a', 'o', 'e', 'u']];
const CODAS = [['', '', 'k', 'n', 'r'], ['', '', 'n', 'l', 's'], ['', 'r', 'g', 'n', 'z'], ['', '', 'tl', 'n', 'c'], ['', '', '', 'n'], ['', '', ''], ['', 'n', 'r', 'd', 'll'], ['', 'm', 'r', 'd', 'f'], ['', 'r', 'n', 'ld', 'k']];
const CITY_SUF = ['', '', '', 'a', 'um', 'polis', 'gard', 'tepec', 'abad', 'heim', 'dor', 'mar', 'ur', 'is', 'an'];
const PEOPLE_SUF = ['i', 'os', 'es', 'ar', 'a', 'in', 'ari', 'ides', 'ecas', 'uk'];

const cap = s => s.charAt(0).toUpperCase() + s.slice(1);

export function makeLang(rng) {
  return {
    o: rng.int(0, ONSETS.length - 1), v: rng.int(0, VOWELS.length - 1), c: rng.int(0, CODAS.length - 1),
    cs: [rng.pick(CITY_SUF), rng.pick(CITY_SUF)], ps: rng.pick(PEOPLE_SUF),
  };
}
function word(rng, L, n) {
  let s = '';
  for (let i = 0; i < n; i++) {
    const last = i === n - 1;
    if (!(i === 0 && rng.chance(.2))) s += rng.pick(ONSETS[L.o]);
    s += rng.pick(VOWELS[L.v]);
    if (last || rng.chance(.3)) s += rng.pick(CODAS[L.c]);
  }
  return s.replace(/(.)\1\1/g, '$1$1').replace(/([^aeiouy]{2})[^aeiouy]{2,}/g, '$1');
}
export function peopleName(rng, L) {
  let r = word(rng, L, rng.int(1, 2));
  if (r.length < 3) r += word(rng, L, 1);
  r = r.replace(/[aeiouy]+$/, '');
  if (r.length < 2) r += 'or';
  return cap(r + L.ps);
}
export function cityName(rng, L) {
  let r = word(rng, L, 2);
  const suf = rng.pick(L.cs);
  if (suf && rng.chance(.55)) { r = r.replace(/[aeiouy]+$/, ''); r += suf; }
  if (r.length < 4) r += word(rng, L, 1);
  return cap(r.slice(0, 11));
}
export function personName(rng, L) { return cap(word(rng, L, rng.int(2, 3)).slice(0, 10)); }

export function landName(rng, big) {
  const L = makeLang(rng);
  let r = word(rng, L, rng.chance(.25) ? 3 : 2).replace(/[^aeiou]+$/, m => m.slice(0, 1));
  if (/[^aeiouy]$/.test(r)) r += rng.pick(['a', 'ia', 'ea', 'is']);
  return (big ? '' : rng.pick(['Isla ', 'Isla ', ''])) + cap(r.slice(0, 9));
}
export function worldName(rng) {
  const L = makeLang(rng);
  let r = word(rng, L, 2).replace(/[aeiouy]+$/, '');
  if (r.length < 2) r += 'ar';
  return cap(r.slice(0, 7) + rng.pick(['aia', 'ea', 'os', 'on', 'ara', 'eth', 'ur', 'ia']));
}

const LEADER_EPI = ['el Viejo', 'la Sabia', 'el Bravo', 'la Justa', 'el Manco', 'la Audaz', 'el Tuerto', 'la Piadosa', 'el Navegante', 'la Breve', 'el Constructor', 'la Implacable', 'el Risueño', 'la Vidente', 'el Zurdo', 'la Grande'];
const LEADER_TITLES = [['Jefe', 'Matriarca', 'Chamán'], ['Rey', 'Reina', 'Sumo sacerdote'], ['Cónsul', 'Emperatriz', 'Arconte'], ['Rey', 'Reina', 'Señor'], ['Gran duque', 'Reina', 'Príncipe'], ['Primer ministro', 'Reina', 'Presidente'], ['Presidenta', 'Presidente', 'Canciller'], ['Presidenta', 'Presidente', 'Coordinador'], ['Guardiana', 'Custodio', 'Voz del Consejo']];
const FEM = /^(Matriarca|Reina|Emperatriz|Presidenta|Guardiana|Voz)/;
export function leader(rng, L, era) {
  const t = rng.pick(LEADER_TITLES[era]);
  const f = FEM.test(t);
  let e = '';
  if (era < 5 && rng.chance(.5)) e = ' ' + rng.pick(LEADER_EPI.filter(x => x.startsWith(f ? 'la' : 'el')));
  return { title: t, name: personName(rng, L) + e };
}

const WORKS = [
  ['las pinturas de la cueva de {c}', 'la danza de la luna de {c}', 'la Venus de {p}'],
  ['la Epopeya de {p}', 'los himnos de {c}', 'la máscara dorada de {p}'],
  ['la tragedia «{p}»', 'los Diálogos de {p}', 'los mosaicos de {c}'],
  ['el Cantar de {p}', 'los vitrales de {c}', 'el Códice de {c}'],
  ['el retrato de {p}', 'la comedia «Los sueños de {p}»', 'el fresco de {c}'],
  ['la Sinfonía de {c}', 'la novela «{p}»', 'los paisajes de {p}'],
  ['la película «Noches de {c}»', 'el jazz de {c}', 'el mural de {p}'],
  ['el videojuego «{p}»', 'la serie «{c}»', 'el archivo abierto de {c}'],
  ['la ópera orbital «{p}»', 'el sueño compartido de {c}', 'la escultura de luz de {p}'],
];
export function workName(rng, L, era, city) {
  return rng.pick(WORKS[era]).replace('{c}', city).replace('{p}', personName(rng, L));
}
