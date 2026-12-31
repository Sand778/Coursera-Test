// Decisiones. Cada evento: prep(g) devuelve su contexto o null si ahora no aplica.
// Opción: { t: texto, h: pista, cost: oro, do: efecto → texto del resultado }
import { PLAYER, KINDS, UKEYS, GOODS } from './data.js';

const tot = (u) => u.m + u.l + u.a + u.c;
// El oro de los eventos crece con tu rango
const G = (g, x) => { const r = g.s.p.rank; return Math.max(1, Math.round(x * (1 + r * 0.7 + r * r * 0.3))); };
const anyKing = (g, f = () => true) => { const a = g.aliveKings().filter((k) => !k.puppet && f(k)); return a.length ? g.r.pick(a) : null; };
const give = (g, k, n) => { g.musterArmy().u[k] += n; };
const later = (g, d, id, ctx = {}) => g.s.sched.push({ d: g.s.dayN + d, id, ctx });
const R = (g) => g.s.p.rank;

export const EVENTS = {
  recaudador: {
    icon: 'oro', w: 3, once: true, title: 'El recaudador',
    prep: (g) => (R(g) <= 2 && g.s.p.liege ? { k: g.s.p.liege } : null),
    text: () => 'El recaudador del rey golpea tu puerta. Dice que debes un impuesto que ya pagaste.',
    opts: (g, c) => [
      { t: 'Pagar otra vez', cost: G(g, 14), h: 'Mejor relación', do: () => { g.rel(c.k, 8); return 'Pagaste dos veces. El recaudador anotó tu nombre en la lista de los que no dan problemas.'; } },
      { t: 'Negarte delante de todos', h: 'Renombre, peor relación', do: () => { g.fame(3); g.rel(c.k, -8); return 'La aldea entera te oyó decir que no. Mañana lo contarán en tres pueblos.'; } },
      { t: 'Pagarle para que cobre al vecino', cost: G(g, 6), h: 'Pierdes honor', do: () => { g.honor(-9); g.gold(G(g, 12)); return 'Tu vecino pagó por los dos. Compró pan fiado toda la semana.'; } },
    ],
  },
  herido: {
    icon: 'espada', w: 3, once: true, title: 'Un desertor herido',
    prep: (g) => (R(g) <= 3 ? {} : null),
    text: () => 'Un soldado sangra en tu granero. Huyó de una batalla y pide agua.',
    opts: (g) => [
      { t: 'Curarlo y esconderlo', cost: G(g, 9), h: 'Quizá te lo agradezca', do: () => { g.honor(7); later(g, 38, 'herido2'); return 'Tardó nueve días en caminar. Se fue de noche, sin despedirse.'; } },
      { t: 'Quedarte con su espada', h: 'Oro, pierdes honor', do: () => { g.honor(-9); g.gold(G(g, 16)); return 'La espada valía más que tu casa. El soldado, por lo visto, no.'; } },
      { t: 'Entregarlo a la guardia', h: 'Mejor relación', do: () => { if (g.s.p.liege) g.rel(g.s.p.liege, 10); g.honor(-3); return 'Te dieron las gracias y una palmada. A él se lo llevaron atado.'; } },
    ],
  },
  herido2: {
    icon: 'espada', w: 0, title: 'El desertor vuelve',
    text: () => 'El soldado que curaste regresa con compañeros. Dice que solo ha conocido a una persona que valga la pena seguir.',
    opts: (g) => [
      { t: 'Darles un lugar en tus filas', h: '+6 lanceros', do: () => { give(g, 'l', 6); g.fame(3); return 'Seis lanceros montan guardia en tu puerta. No han preguntado por la paga.'; } },
      { t: 'Pedirles que protejan la aldea', h: 'Honor y renombre', do: () => { g.honor(8); g.fame(8); return 'Los caminos de tu aldea son los más tranquilos de la comarca, y todos saben por qué.'; } },
    ],
  },
  sequia: {
    icon: 'trigo', w: 3, cool: 260, title: 'Sequía',
    prep: (g) => (g.s.day > 40 ? {} : null),
    text: () => 'Lleva dos meses sin llover. El trigo sube de precio cada mañana y tú tienes el granero lleno.',
    opts: (g) => [
      { t: 'Vender caro', h: 'Mucho oro, pierdes honor', do: () => { g.s.flags.drought = g.s.day + 45; g.gold(G(g, 45)); g.honor(-12); return 'Vendiste cada saco al triple. Hay quien ya no te saluda.'; } },
      { t: 'Repartir el grano', cost: G(g, 15), h: 'Honor y renombre', do: () => { g.s.flags.drought = g.s.day + 30; g.honor(12); g.fame(6 + R(g) * 3); return 'Nadie murió de hambre en tu aldea. Las madres enseñan tu nombre a sus hijos.'; } },
      { t: 'Guardarlo para tus tropas', h: 'Tus tropas mejoran', do: () => { g.s.flags.drought = g.s.day + 40; g.s.p.train = Math.min(100, g.s.p.train + 18); return 'Tus soldados comieron bien mientras los demás ayunaban. Lo recordarán ellos y los demás.'; } },
    ],
  },
  feria: {
    icon: 'comercio', w: 3, cool: 200, title: 'Feria de otoño',
    prep: () => ({}),
    text: (g) => 'Mercaderes de medio mundo levantan sus toldos cerca de ' + g.T(g.s.home).name + '. Durará tres días.',
    opts: (g) => [
      { t: 'Poner un puesto', cost: G(g, 18), h: 'Puede salir bien o mal', do: () => { if (g.r() < 0.72) { g.gold(G(g, 48)); g.fame(2); return 'Al segundo día no quedaba nada que vender. Volviste con la bolsa pesada.'; } g.gold(G(g, 6)); return 'Llovió los tres días. Recuperaste apenas para el camino.'; } },
      { t: 'Retar al campeón de lucha', h: 'Renombre si ganas', do: () => { if (g.r() < 0.5) { g.fame(6 + R(g) * 2); return 'Cayó de espaldas y la feria entera gritó tu nombre.'; } g.fame(1); return 'Perdiste dos dientes, pero aguantaste más que nadie. Algo es algo.'; } },
      { t: 'Invitar vino y escuchar', cost: G(g, 6), h: 'Influencia', do: () => { const k = anyKing(g); if (k) { g.inf(k.id, 7); return 'Un escribano borracho te contó cómo funciona de verdad la corte de ' + k.short + '.'; } return 'Oíste muchas historias y ninguna útil.'; } },
    ],
  },
  extorsion: {
    icon: 'calavera', w: 3, cool: 170, title: 'Una oferta de los caminos',
    prep: (g) => (g.s.routes.length ? {} : null),
    text: () => 'Un encapuchado te ofrece protección para tus carros. Los asaltos los hace él, claro.',
    opts: (g) => [
      { t: 'Pagarle', cost: G(g, 16), h: 'Se van los bandidos', do: () => { g.honor(-3); for (const a of g.s.armies) if (a.o === -2 && a.st === 'idle') a.st = 'dead'; return 'Los caminos amanecieron vacíos. Volverá a cobrar, como todos.'; } },
      { t: 'Rechazarlo', h: 'Renombre y más bandidos', do: () => { g.fame(4); const nb = g.geo.cells[g.s.home].adj.map((e) => e.to).filter((i) => !g.camp(i) && !g.battleAt(i)); if (nb.length) { const n = 3 + R(g) * 4; g.s.armies.push({ id: g.s.nextId++, o: -2, t: g.r.pick(nb), path: [], pos: 0, u: { m: n, l: R(g), a: R(g), c: 0 }, tac: 'flanco', st: 'idle' }); } return 'Escupió en el suelo y se fue. Esa noche hubo fogatas en el monte.'; } },
      { t: 'Contratarlo', cost: G(g, 24), h: '+8 milicianos, pierdes honor', do: () => { give(g, 'm', 8); g.honor(-7); return 'Ahora roban para ti. La diferencia es pequeña, pero está de tu lado.'; } },
    ],
  },
  noble: {
    icon: 'oro', w: 3, cool: 240, title: 'Un noble sin dinero',
    prep: (g) => (R(g) >= 1 ? {} : null),
    text: () => 'Un noble arruinado te pide un préstamo en voz muy baja. Le tiemblan las manos y lleva guantes remendados.',
    opts: (g) => [
      { t: 'Prestarle', cost: G(g, 35), h: 'Volverá… o no', do: () => { later(g, 45, 'noble2', { n: G(g, 35), ok: g.r() < 0.72 }); return 'Firmó con una letra preciosa. Eso no garantiza nada.'; } },
      { t: 'Prestarle a cambio de su voto', cost: G(g, 35), h: 'Influencia', do: () => { const k = g.s.p.liege || anyKing(g)?.id; if (k) g.inf(k, 12); return 'No verás ese oro, pero en el consejo hay una mano que se levanta cuando tú quieres.'; } },
      { t: 'Reírte y contarlo', h: 'Renombre, pierdes honor', do: () => { g.fame(4); g.honor(-6); return 'La taberna rio toda la noche. El noble vendió su caballo y desapareció.'; } },
    ],
  },
  noble2: {
    icon: 'oro', w: 0, title: 'El noble y su deuda',
    text: (g, c) => (c.ok ? 'El noble regresa con guantes nuevos. Trae tu oro y algo más.' : 'El noble no aparece. Su casa está vacía y dejó una nota: «Lo siento de verdad».'),
    opts: (g, c) => (c.ok
      ? [{ t: 'Cobrar con intereses', h: '+' + Math.round(c.n * 2) + ' de oro', do: () => { g.gold(c.n * 2); return 'Contaste cada moneda delante de él. Estaban todas.'; } },
        { t: 'Cobrar solo lo prestado', h: 'Honor e influencia', do: () => { g.gold(c.n); g.honor(8); const k = g.s.p.liege || anyKing(g)?.id; if (k) g.inf(k, 9); return 'Te abrazó. Ese abrazo vale una silla en la corte.'; } }]
      : [{ t: 'Olvidarlo', h: 'Honor', do: () => { g.honor(3); return 'Hay deudas que cuestan más de cobrar que de perder.'; } },
        { t: 'Quedarte con su casa', h: 'Oro, pierdes honor', do: () => { g.gold(c.n * 0.8); g.honor(-6); return 'Vendiste los muebles, las puertas y las ventanas.'; } }]),
  },
  gremio: {
    icon: 'comercio', w: 3, once: true, title: 'El gremio de mercaderes',
    prep: (g) => (R(g) >= 3 ? {} : null),
    text: () => 'El gremio te cita a medianoche. Proponen fijar los precios entre todos. Nadie tendría que enterarse.',
    opts: (g) => [
      { t: 'Aceptar el pacto', h: 'Rutas +12 % siempre, pierdes honor', do: () => { g.s.p.tradeMult += 0.12; g.honor(-8); return 'Doce manos se estrecharon en la oscuridad. Desde hoy, el precio lo pones tú.'; } },
      { t: 'Comprar el gremio', cost: G(g, 90), h: 'Rutas +25 % siempre', do: () => { g.s.p.tradeMult += 0.25; g.fame(8); return 'Entraste como invitado y saliste como dueño de la mesa.'; } },
      { t: 'Denunciarlos', h: 'Mejor relación con los reinos', do: () => { for (const k of g.aliveKings()) { g.rel(k.id, 12); g.inf(k.id, 4); } g.honor(6); return 'Hubo juicios y multas. Los reyes te consideran útil, que es casi un cariño.'; } },
    ],
  },
  boda: {
    icon: 'anillo', w: 3, cool: 400, title: 'Una alianza de sangre',
    prep: (g) => { const k = R(g) >= 4 && !g.s.flags.wed && anyKing(g, (q) => q.rel > -30 && !g.atWar(PLAYER, q.id)); return k ? { k: k.id } : null; },
    text: (g, c) => 'La casa real de ' + g.K(c.k).short + ' te ofrece matrimonio. Los demás reinos miran con atención.',
    opts: (g, c) => [
      { t: 'Aceptar', cost: G(g, 25), h: 'Mucha influencia, los demás desconfían', do: () => { g.s.flags.wed = c.k; g.rel(c.k, 35); g.inf(c.k, 24); for (const k of g.aliveKings()) if (k.id !== c.k) g.rel(k.id, -8); return 'Tres días de campanas. Ahora comes en la mesa donde se reparte el mundo.'; } },
      { t: 'Pedir una dote enorme', h: 'Oro, peor relación', do: () => { g.gold(G(g, 60)); g.rel(c.k, -6); g.s.flags.wed = c.k; g.inf(c.k, 8); return 'Pagaron. En la boda nadie te sostuvo la mirada.'; } },
      { t: 'Rechazar con respeto', h: 'Renombre', do: () => { g.fame(5); g.rel(c.k, -5); return 'Dijiste que tu corona, si llega, no será prestada.'; } },
    ],
  },
  llamada: {
    icon: 'escudo', w: 0, title: 'Tu rey te llama a la guerra',
    valid: (g, c) => g.s.p.liege && g.K(c.k).alive && g.atWar(g.s.p.liege, c.k) && !g.atWar(PLAYER, c.k),
    text: (g, c) => g.K(g.s.p.liege).short + ' pelea contra ' + g.K(c.k).short + '. Un mensajero espera tu respuesta sin bajarse del caballo.',
    opts: (g, c) => [
      { t: 'Ir a la guerra', h: 'Guerra con ' + g.K(c.k).short + ', renombre', do: () => { g.startWar(PLAYER, c.k); g.rel(g.s.p.liege, 20); g.inf(g.s.p.liege, 8); g.fame(6); g.gold(G(g, 15)); return 'Te mandaron un estandarte y algo de oro. Lo demás corre por tu cuenta.'; } },
      { t: 'Pagar para no ir', cost: G(g, 16), h: 'Sin cambios', do: () => { g.K(g.s.p.liege).gold += G(g, 16); g.rel(g.s.p.liege, 4); return 'Tu oro irá a la guerra en tu lugar. No suele volver.'; } },
      { t: 'Negarte', h: 'Peor relación', do: () => { g.rel(g.s.p.liege, -18); g.inf(g.s.p.liege, -6); return 'El mensajero repitió tu respuesta en voz alta, para no olvidarla.'; } },
    ],
  },
  paga: {
    icon: 'espada', w: 3, cool: 160, title: 'Murmullos en el campamento',
    prep: (g) => (tot(g.troops()) >= 18 ? {} : null),
    text: () => 'Tus soldados dicen que la sopa es agua y que la paga llega tarde. Tienen razón en las dos cosas.',
    opts: (g) => [
      { t: 'Pagar un extra', cost: G(g, 14), h: 'Tropas mejor entrenadas', do: () => { g.s.p.train = Math.min(100, g.s.p.train + 22); return 'Esa noche cantaron. Cantan mal, pero pelean mejor.'; } },
      { t: 'Prometer botín', h: 'A veces funciona', do: () => { if (g.r() < 0.55) { g.s.p.train = Math.min(100, g.s.p.train + 10); return 'Te creyeron. Ahora más vale que haya botín.'; } for (const a of g.myArmies()) if (a.st === 'idle') for (const k of UKEYS) a.u[k] = Math.round(a.u[k] * 0.9); return 'Uno se rio, y luego otro. Al alba faltaba la décima parte del campamento.'; } },
      { t: 'Castigar al que habló', h: 'Disciplina, pierdes honor', do: () => { g.honor(-10); g.s.p.train = Math.min(100, g.s.p.train + 14); return 'Hubo silencio. No era respeto, pero se le parece.'; } },
    ],
  },
  peste: {
    icon: 'calavera', w: 2, cool: 320, title: 'Peste',
    prep: (g) => { const t = g.s.T.filter((q) => (q.owner === PLAYER || g.bizIn(q) > 1) && !g.battleAt(q.id)); return g.s.day > 90 && t.length ? { t: g.r.pick(t).id } : null; },
    text: (g, c) => 'Hay fiebre en ' + g.T(c.t).name + '. Empezó en el puerto de los curtidores y ya toca dos barrios.',
    opts: (g, c) => [
      { t: 'Cerrar las puertas', h: 'Menos ingresos un tiempo, honor', do: () => { g.T(c.t).sack = g.s.day + 30; g.honor(6); return 'Un mes sin mercado ni campanas. Al abrir, casi todos seguían allí.'; } },
      { t: 'Pagar médicos', cost: G(g, 22), h: 'Renombre y honor', do: () => { g.fame(7); g.honor(8); return 'La fiebre se fue antes que los médicos. En la plaza pintaron un punto dorado.'; } },
      { t: 'No detener el comercio', h: 'Riesgo de descontento, pierdes honor', do: () => { g.honor(-9); g.T(c.t).unrest = Math.min(100, g.T(c.t).unrest + 35); g.gold(G(g, 10)); return 'El mercado siguió abierto, y el cementerio también.'; } },
    ],
  },
  revuelta: {
    icon: 'mano', w: 4, cool: 150, title: 'Campesinos en la puerta',
    prep: (g) => { const t = g.lands().filter((q) => q.unrest > 25); return g.lands().length >= 2 && t.length ? { t: t.sort((a, b) => b.unrest - a.unrest)[0].id } : null; },
    text: (g, c) => 'En ' + g.T(c.t).name + ' los campesinos rodean tu granero. Uno grita que tú también tuviste las manos sucias.',
    opts: (g, c) => [
      { t: 'Abrir el granero', cost: G(g, 12), h: 'Baja mucho el descontento, honor', do: () => { g.T(c.t).unrest = 0; g.honor(10); g.fame(3); return 'Comieron, y alguno lloró. El que gritaba te dio la mano sin limpiársela.'; } },
      { t: 'Hablar con ellos', h: 'Baja algo el descontento', do: () => { g.T(c.t).unrest = Math.max(0, g.T(c.t).unrest - 25); g.honor(3); return 'Hablaron hasta la noche. Prometiste cosas y tendrás que cumplir algunas.'; } },
      { t: 'Mandar a la guardia', h: 'Orden inmediato, pierdes mucho honor', do: () => { g.T(c.t).unrest = 5; g.honor(-18); g.fame(-2); return 'La plaza quedó en silencio. Hay manchas que la lluvia no se lleva.'; } },
    ],
  },
  espia: {
    icon: 'ojo', w: 3, cool: 180, title: 'Un espía en tu casa',
    prep: (g) => { const k = R(g) >= 3 && anyKing(g); return k ? { k: k.id } : null; },
    text: (g, c) => 'Encuentran a un espía de ' + g.K(c.k).short + ' copiando tus cuentas. No parece asustado.',
    opts: (g, c) => [
      { t: 'Pagarle el doble', cost: G(g, 18), h: 'Influencia', do: () => { g.inf(c.k, 13); return 'Ahora copia las cuentas de su rey, con la misma letra pequeña y ordenada.'; } },
      { t: 'Devolverlo con una carta', h: 'Mejor relación', do: () => { g.rel(c.k, 16); g.honor(4); return 'La carta decía: «Pregunten, yo contesto». Dicen que el rey se rio.'; } },
      { t: 'Ahorcarlo en la frontera', h: 'Renombre, peor relación', do: () => { g.fame(6); g.rel(c.k, -20); g.honor(-8); return 'Nadie volvió a tocar tus cuentas. Nadie volvió a escribirte tampoco.'; } },
    ],
  },
  heredero: {
    icon: 'corona', w: 3, cool: 300, title: 'El heredero enfermo',
    prep: (g) => { const k = R(g) >= 5 && anyKing(g, (q) => q.inf >= 25); return k ? { k: k.id } : null; },
    text: (g, c) => 'El heredero de ' + g.K(c.k).short + ' no se levanta de la cama. Tienes el oro para un buen médico. También conoces a uno malo.',
    opts: (g, c) => [
      { t: 'Enviar al buen médico', cost: G(g, 24), h: 'Influencia y relación', do: () => { g.inf(c.k, 16); g.rel(c.k, 25); g.honor(6); return 'A la semana pidió sopa. El rey te llama amigo y lo dice delante de testigos.'; } },
      { t: 'Enviar al malo', cost: G(g, 12), h: 'Mucha influencia o un desastre', do: () => { g.honor(-20); if (g.r() < 0.6) { g.inf(c.k, 32); return 'El trono quedó sin futuro claro. En ese hueco cabes tú.'; } g.inf(c.k, -25); g.rel(c.k, -60); return 'El médico habló antes de que lo colgaran. Dijo tu nombre completo.'; } },
      { t: 'No intervenir', h: 'Nada cambia', do: () => 'Sobrevivió. A veces la gente simplemente se cura.' },
    ],
  },
  mapa: {
    icon: 'mapa', w: 2, cool: 300, title: 'Un mapa viejo',
    prep: (g) => (R(g) >= 1 ? {} : null),
    text: () => 'Un marinero vende un mapa con una cruz. Jura que es auténtico y le falta una oreja, lo que ayuda a creerle.',
    opts: (g) => [
      { t: 'Pagar una expedición', cost: G(g, 24), h: 'Todo o nada', do: () => { const x = g.r(); if (x < 0.45) { g.gold(G(g, 85)); g.fame(6); return 'Había un cofre. ¡De verdad había un cofre!'; } if (x < 0.7) { g.fame(8); return 'No había tesoro, sino las ruinas de una ciudad con tu mismo punto tallado en la puerta.'; } return 'Volvieron flacos y con una piedra. El marinero ya no estaba en el puerto.'; } },
      { t: 'Venderle el mapa a otro', cost: G(g, 5), h: 'Ganancia segura', do: () => { g.gold(G(g, 16)); g.honor(-2); return 'Un barón lo compró por el triple. Aún escribe preguntando por dónde se cava.'; } },
      { t: 'Seguir de largo', do: () => 'El marinero encogió los hombros y buscó a alguien con más imaginación.' },
    ],
  },
  templo: {
    icon: 'templo', w: 3, cool: 220, title: 'El templo pide ayuda',
    prep: () => ({}),
    text: () => 'El techo del templo se cae. Los monjes recorren las casas con un cuenco casi vacío.',
    opts: (g) => [
      { t: 'Pagar el techo', cost: G(g, 22), h: 'Renombre y honor', do: () => { g.fame(5 + R(g) * 3); g.honor(8); return 'Grabaron tu nombre en una viga. Arriba, donde solo lo ven las palomas y los carpinteros.'; } },
      { t: 'Dar unas monedas', cost: G(g, 4), h: 'Un poco de honor', do: () => { g.honor(2); return 'El cuenco sonó. Te bendijeron con la misma sonrisa que a todos.'; } },
      { t: 'Ofrecerles un préstamo', h: 'Oro más tarde, pierdes honor', do: () => { g.gold(G(g, 9)); g.honor(-7); return 'Ahora hasta las velas pagan interés.'; } },
    ],
  },
  rival: {
    icon: 'comercio', w: 3, cool: 260, title: 'Otro mercader en tu mercado',
    prep: (g) => (g.s.routes.length >= 2 && R(g) >= 2 ? {} : null),
    text: () => 'Alguien vende lo mismo que tú, más barato y a diez pasos de tu puesto.',
    opts: (g) => [
      { t: 'Bajar precios hasta hundirlo', cost: G(g, 26), h: 'Rutas +8 % siempre', do: () => { g.s.p.tradeMult += 0.08; return 'Aguantó dos meses. Tú podías aguantar tres.'; } },
      { t: 'Proponerle una sociedad', h: 'Oro y rutas +3 %', do: () => { g.s.p.tradeMult += 0.03; g.gold(G(g, 12)); g.honor(3); return 'Resultó ser simpático. Y contaba mejor que tú.'; } },
      { t: 'Quemar su almacén', h: 'Rutas +10 %, pierdes mucho honor', do: () => { if (g.r() < 0.65) { g.s.p.tradeMult += 0.1; g.honor(-15); return 'Fue un accidente. Eso dijiste, y nadie preguntó dos veces.'; } g.honor(-15); g.gold(-G(g, 30)); if (g.s.p.liege) g.rel(g.s.p.liege, -20); return 'Te vieron. Pagaste la multa y también el almacén.'; } },
    ],
  },
  dosbandos: {
    icon: 'hierro', w: 5, cool: 170, title: 'Hierro para dos reyes',
    prep: (g) => {
      if (R(g) < 3) return null; const ks = g.aliveKings();
      for (const a of ks) for (const b of ks) if (a.id < b.id && g.atWar(a.id, b.id) && !g.atWar(PLAYER, a.id) && !g.atWar(PLAYER, b.id)) return { a: a.id, b: b.id };
      return null;
    },
    text: (g, c) => g.K(c.a).short + ' y ' + g.K(c.b).short + ' están en guerra. Los dos te piden hierro, y ninguno sabe del otro.',
    opts: (g, c) => [
      { t: 'Vender a ' + g.K(c.a).short, h: 'Oro e influencia', do: () => { g.gold(G(g, 30)); g.inf(c.a, 11); g.rel(c.a, 10); g.rel(c.b, -10); g.K(c.a).gold += 150; return 'Sus espadas llevan tu marca en la empuñadura, muy pequeña.'; } },
      { t: 'Vender a ' + g.K(c.b).short, h: 'Oro e influencia', do: () => { g.gold(G(g, 30)); g.inf(c.b, 11); g.rel(c.b, 10); g.rel(c.a, -10); g.K(c.b).gold += 150; return 'El carro llegó de noche. Te pagaron en monedas sin acuñar.'; } },
      { t: 'Vender a los dos', h: 'Doble oro. Si se enteran…', do: () => { g.gold(G(g, 62)); g.honor(-10); g.K(c.a).gold += 120; g.K(c.b).gold += 120; if (g.r() < 0.35) { g.rel(c.a, -25); g.rel(c.b, -25); g.inf(c.a, -8); g.inf(c.b, -8); return 'Un herrero comparó dos espadas rotas en el mismo campo. Las dos eran tuyas.'; } g.inf(c.a, 9); g.inf(c.b, 9); return 'La guerra durará más. Tú, mientras tanto, cuentas monedas de dos colores.'; } },
    ],
  },
  carta: {
    icon: 'carta', w: 3, cool: 200, title: 'Una carta sin firma',
    prep: (g) => { const k = R(g) >= 3 && anyKing(g, (q) => q.inf < 75); return k ? { k: k.id } : null; },
    text: (g, c) => 'Un ministro de ' + g.K(c.k).short + ' ofrece los secretos de su rey. No firma, pero dejó una mancha de vino que reconoces.',
    opts: (g, c) => [
      { t: 'Comprar los secretos', cost: G(g, 20), h: 'Mucha influencia', do: () => { g.inf(c.k, 15); return 'Ahora sabes qué teme el rey y a qué hora lo teme.'; } },
      { t: 'Chantajear al ministro', h: 'Oro e influencia, pierdes honor', do: () => { g.honor(-8); g.gold(G(g, 18)); g.inf(c.k, 6); return 'Paga el primer día de cada mes, puntual y pálido.'; } },
      { t: 'Avisar al rey', h: 'Mejor relación, honor', do: () => { g.rel(c.k, 24); g.honor(6); return 'El ministro ya no es ministro. Su silla sigue vacía y el rey la mira cuando te habla.'; } },
    ],
  },
  aprendiz: {
    icon: 'tu', w: 3, once: true, title: 'Un punto pequeño',
    prep: (g) => (R(g) >= 2 ? {} : null),
    text: () => 'Una criatura descalza te sigue desde hace días. Dice que quiere aprender a ser como tú.',
    opts: (g) => [
      { t: 'Enseñarle a contar', cost: G(g, 6), h: 'Dará frutos', do: () => { g.honor(6); later(g, 90, 'aprendiz2', { w: 'oro' }); return 'Aprendió a sumar en una tarde. A restar le costó más: no le gustaba perder.'; } },
      { t: 'Enseñarle la espada', cost: G(g, 6), h: 'Dará frutos', do: () => { g.honor(4); later(g, 90, 'aprendiz2', { w: 'espada' }); return 'El palo era más alto que ella. No lo soltó en todo el invierno.'; } },
      { t: 'Mandarla a casa', do: () => { g.honor(-3); return 'Dijo que no tenía. Cuando volteaste, ya no estaba.'; } },
    ],
  },
  aprendiz2: {
    icon: 'tu', w: 0, title: 'La aprendiz creció',
    text: (g, c) => (c.w === 'oro' ? 'La criatura descalza lleva ahora tres libros de cuentas y ha encontrado dinero que ni sabías que tenías.' : 'La criatura descalza manda ahora a gente que le dobla la edad. Ninguno discute.'),
    opts: (g, c) => (c.w === 'oro'
      ? [{ t: 'Dejarla al mando de las cuentas', h: 'Rutas +12 % siempre', do: () => { g.s.p.tradeMult += 0.12; return 'Desde entonces, tus carros nunca salen vacíos.'; } }, { t: 'Darle su propio negocio', h: 'Mucho honor y renombre', do: () => { g.honor(14); g.fame(12); return 'Le puso tu nombre al negocio. Le pediste que lo cambiara, y no quiso.'; } }]
      : [{ t: 'Nombrarla capitana', h: 'Reclutar cuesta 10 % menos', do: () => { g.s.p.hiredCut += 0.1; return 'La siguen por menos paga que a ti. No preguntes por qué.'; } }, { t: 'Darle una compañía', h: '+12 lanceros, +6 arqueros', do: () => { give(g, 'l', 12); give(g, 'a', 6); return 'Formó a dieciocho en silencio, con un solo gesto de la mano.'; } }]),
  },
  profecia: {
    icon: 'estrella', w: 2, once: true, title: 'La profecía',
    prep: (g) => (g.s.day > 50 && R(g) < 7 ? {} : null),
    text: () => 'Una anciana ciega dice en la plaza que un punto de barro llevará corona. Todos se giran a mirarte.',
    opts: (g) => [
      { t: 'Pagarle para que lo repita', cost: G(g, 12), h: 'Renombre, el rey desconfía', do: () => { g.fame(12 + R(g) * 3); if (g.s.p.liege) g.rel(g.s.p.liege, -14); return 'En un mes lo cantaban los niños. En dos, lo discutía el consejo del rey.'; } },
      { t: 'Reírte con todos', h: 'Honor', do: () => { g.honor(5); g.fame(3); return 'Te reíste fuerte. La anciana también, un poco después que los demás.'; } },
      { t: 'Hacerla callar', h: 'Mejor relación, pierdes honor', do: () => { g.honor(-8); if (g.s.p.liege) g.rel(g.s.p.liege, 10); return 'No volvió a la plaza. La frase, sin embargo, sí.'; } },
    ],
  },
  pozo: {
    icon: 'gota', w: 3, cool: 200, title: 'Dos pueblos y un pozo',
    prep: (g) => { const L = g.lands(); if (L.length < 2) return null; const a = g.r.pick(L), b = g.r.pick(L.filter((x) => x !== a)); return { a: a.id, b: b.id }; },
    text: (g, c) => g.T(c.a).name + ' y ' + g.T(c.b).name + ' reclaman el mismo pozo. Te piden que decidas de quién es el agua.',
    opts: (g, c) => [
      { t: 'De ' + g.T(c.a).name, h: 'Uno contento, otro no', do: () => { g.T(c.a).unrest = Math.max(0, g.T(c.a).unrest - 25); g.T(c.b).unrest += 18; return 'En ' + g.T(c.a).name + ' brindaron con agua. En el otro pueblo no brindó nadie.'; } },
      { t: 'De ' + g.T(c.b).name, h: 'Uno contento, otro no', do: () => { g.T(c.b).unrest = Math.max(0, g.T(c.b).unrest - 25); g.T(c.a).unrest += 18; return 'Pusieron una cerca alrededor del pozo. Luego, un guardia.'; } },
      { t: 'Cavar otro', cost: G(g, 14), h: 'Todos contentos', do: () => { g.T(c.a).unrest = Math.max(0, g.T(c.a).unrest - 20); g.T(c.b).unrest = Math.max(0, g.T(c.b).unrest - 20); g.honor(6); g.fame(4); return 'A los once metros salió agua. Resulta que la solución era una pala.'; } },
    ],
  },
  asesino: {
    icon: 'daga', w: 3, cool: 280, title: 'Una sombra en tu cuarto',
    prep: (g) => { const k = R(g) >= 5 && g.aliveKings().filter((q) => !q.puppet).sort((a, b) => a.rel - b.rel)[0]; return k && k.rel < 0 ? { k: k.id } : null; },
    text: (g, c) => 'Despiertas con un cuchillo en el cuello. Lo manda ' + g.K(c.k).short + '. La mano que lo sostiene es muy joven.',
    opts: (g, c) => [
      { t: 'Ofrecerle el doble', cost: G(g, 25), h: 'Influencia', do: () => { g.inf(c.k, 16); g.fame(4); return 'Bajó el cuchillo. Mandaste al rey un guante vacío, y entendió el mensaje.'; } },
      { t: 'Pelear', h: 'Renombre o una herida grave', do: () => { if (g.r() < 0.6) { g.fame(14); return 'Tiraste la lámpara y luego al asesino. La cicatriz te queda bien.'; } g.s.p.train = Math.max(0, g.s.p.train - 30); g.gold(-G(g, 18)); return 'Sobreviviste por poco. Pasaste un mes en cama pagando médicos.'; } },
      { t: 'Hablarle de tu aldea', h: 'Honor', do: () => { g.honor(10); if (g.r() < 0.6) { give(g, 'l', 5); return 'Era de un pueblo como el tuyo. Al amanecer pidió trabajo, él y sus cuatro hermanos.'; } return 'Escuchó hasta el final y saltó por la ventana sin decir nada.'; } },
    ],
  },
  embargo: {
    icon: 'comercio', w: 3, cool: 240, title: 'Embargo',
    prep: (g) => { const k = R(g) >= 2 && anyKing(g, (q) => q.rel < 25 && g.s.routes.some((r) => g.T(r.a).owner === q.id || g.T(r.b).owner === q.id)); return k ? { k: k.id } : null; },
    text: (g, c) => g.K(c.k).short + ' sube los aranceles solo para ti. El documento está muy bien sellado.',
    opts: (g, c) => [
      { t: 'Pagar por debajo de la mesa', cost: G(g, 18), h: 'Todo sigue igual, influencia', do: () => { g.inf(c.k, 8); return 'El sello se rompió con la misma facilidad con que se puso.'; } },
      { t: 'Aceptar los aranceles', h: 'Pagas más en ese reino', do: () => { g.K(c.k).tariff = Math.min(0.35, g.K(c.k).tariff + 0.1); return 'Cada carro paga más. Lo apuntas todo, con fecha.'; } },
      { t: 'Pasar de contrabando', h: 'Oro ahora, riesgo', do: () => { g.gold(G(g, 20)); g.honor(-5); if (g.r() < 0.4) { g.rel(c.k, -22); g.K(c.k).tariff = Math.min(0.35, g.K(c.k).tariff + 0.1); return 'Encontraron la sal dentro de los ataúdes. No les hizo gracia.'; } return 'Tres carros de heno muy pesado cruzaron la frontera sin preguntas.'; } },
    ],
  },
  mercenarios: {
    icon: 'escudo', w: 3, cool: 200, title: 'Una compañía sin dueño',
    prep: (g) => (R(g) >= 3 && tot(g.troops()) + 14 < g.cap() ? {} : null),
    text: () => 'Una compañía de mercenarios acampa cerca. Su último señor murió debiéndoles tres meses.',
    opts: (g) => [
      { t: 'Contratarlos a todos', cost: G(g, 30), h: '+10 lanceros, +8 arqueros', do: () => { give(g, 'l', 10); give(g, 'a', 8); return 'Cobraron por adelantado. Aprenden rápido, por lo menos en eso.'; } },
      { t: 'Contratar solo a los jinetes', cost: G(g, 20), h: '+6 jinetes', do: () => { give(g, 'c', 6); return 'Seis caballos cansados y seis jinetes que no hablan.'; } },
      { t: 'Darles de comer y despedirlos', cost: G(g, 5), h: 'Renombre', do: () => { g.fame(6); g.honor(3); return 'Comieron sin hacer ruido. En el siguiente pueblo hablaron de ti.'; } },
    ],
  },
  paz: {
    icon: 'mano', w: 0, title: 'Bandera blanca',
    valid: (g, c) => g.K(c.k).alive && g.atWar(PLAYER, c.k),
    text: (g, c) => g.K(c.k).short + ' está cansado de pelear contigo. Un jinete trae una bandera blanca y una bolsa.',
    opts: (g, c) => [
      { t: 'Aceptar la paz', h: '+' + G(g, 22) + ' de oro', do: () => { g.gold(G(g, 22)); g.endWar(PLAYER, c.k, 150); g.rel(c.k, 20); return 'Se firmó sobre un tambor, porque nadie encontró una mesa.'; } },
      { t: 'Exigir influencia en su corte', h: 'Influencia', do: () => { g.endWar(PLAYER, c.k, 120); g.inf(c.k, 25); return 'Tu enviado ocupa ahora la tercera silla del consejo. La que está cerca del oído del rey.'; } },
      { t: 'Seguir la guerra', h: 'Renombre', do: () => { g.fame(4); g.K(c.k).exhaust *= 0.6; return 'El jinete se fue con la bandera doblada bajo el brazo.'; } },
    ],
  },
  conquista: {
    icon: 'bandera', w: 0, title: '', silent: true,
    dyn: (g, c) => g.T(c.t).name + ' ha caído',
    text: () => 'Las puertas están abiertas y todos esperan tu primera orden.',
    opts: (g, c) => { const t = g.T(c.t), S = KINDS[t.kind]; return [
      { t: 'Gobernar con justicia', h: 'Honor, descontento normal', do: () => { g.honor(4); t.unrest = 25; return ''; } },
      { t: 'Saquear', h: '+' + Math.round(S.val * 0.45) + ' de oro, pierdes honor', do: () => { g.gold(S.val * 0.45, t.id); g.honor(-10); t.unrest = 60; t.sack = g.s.day + 40; return ''; } },
      { t: 'Bajarles los impuestos', cost: Math.round(S.val * 0.12), h: 'Sin descontento, renombre', do: () => { g.honor(7); g.fame(3); t.unrest = 0; return ''; } },
    ]; },
  },
};

export function pickEvent(g) {
  const s = g.s, pool = [];
  for (const id of Object.keys(EVENTS)) {
    const e = EVENTS[id];
    if (!e.w || !e.prep) continue;
    const last = s.lastEv[id];
    if (last !== undefined && (e.once || s.day - last < (e.cool || 200))) continue;
    const ctx = e.prep(g);
    if (ctx) pool.push({ id, ctx, w: last === undefined ? e.w * 1.6 : e.w });
  }
  if (!pool.length) return null;
  let x = g.r() * pool.reduce((n, q) => n + q.w, 0);
  for (const q of pool) { x -= q.w; if (x <= 0) return q; }
  return pool[pool.length - 1];
}
export { GOODS };
