// Tablas del juego: eras, tecnologías, biomas, valores culturales, maravillas y poderes.
export const W = 176, H = 112;

export const ERAS = [
  { id: 'piedra', name: 'Edad de Piedra', short: 'Piedra', yearsPerTick: 8 },
  { id: 'bronce', name: 'Edad de Bronce', short: 'Bronce', yearsPerTick: 2.3 },
  { id: 'clasica', name: 'Edad Clásica', short: 'Clásica', yearsPerTick: 1.45 },
  { id: 'media', name: 'Edad Media', short: 'Media', yearsPerTick: 1 },
  { id: 'renacimiento', name: 'Renacimiento', short: 'Renac.', yearsPerTick: 0.37 },
  { id: 'industrial', name: 'Era Industrial', short: 'Industrial', yearsPerTick: 0.15 },
  { id: 'moderna', name: 'Era Moderna', short: 'Moderna', yearsPerTick: 0.076 },
  { id: 'digital', name: 'Era Digital', short: 'Digital', yearsPerTick: 0.08 },
  { id: 'futurista', name: 'Era Futurista', short: 'Futuro', yearsPerTick: 0.12 },
];

// Seis tecnologías por era. fx: modificadores acumulativos.
const T = (id, name, desc, fx = {}) => ({ id, name, desc, fx });
export const TECHS = [
  // Piedra
  T('fuego', 'El Fuego', 'Calor en la noche y comida cocida.', { food: .1 }),
  T('piedra', 'Herramientas de Piedra', 'Hachas, puntas y raspadores.', { mil: .1, prod: .05 }),
  T('lenguaje', 'El Lenguaje', 'Los relatos pasan de padres a hijos.', { cult: .15, sci: .05 }),
  T('rupestre', 'Arte Rupestre', 'Manos y bisontes en las cuevas.', { cult: .2 }),
  T('domesticar', 'Domesticación', 'Perros, cabras y bueyes.', { food: .15 }),
  T('agricultura', 'Agricultura', 'La semilla vuelve a la tierra.', { food: .35 }),
  // Bronce
  T('alfareria', 'Alfarería', 'Vasijas que guardan el grano.', { food: .1, cult: .05 }),
  T('rueda', 'La Rueda', 'Carros y los primeros caminos.', { prod: .1, speed: .15 }),
  T('escritura', 'La Escritura', 'La memoria se vuelve eterna.', { sci: .2, cult: .1 }),
  T('bronce', 'Forja del Bronce', 'Espadas que no se quiebran.', { mil: .25 }),
  T('navegacion', 'Navegación Costera', 'Barcas que siguen la orilla.', { sea: 1 }),
  T('irrigacion', 'Irrigación', 'Canales que doman los ríos.', { food: .2 }),
  // Clásica
  T('hierro', 'Forja del Hierro', 'Arados y armas más duras.', { mil: .25, food: .05 }),
  T('moneda', 'La Moneda', 'El comercio une a los pueblos.', { trade: .3, prod: .1 }),
  T('filosofia', 'Filosofía', 'Preguntas sobre los dioses y el ser.', { sci: .15, cult: .15 }),
  T('matematicas', 'Matemáticas', 'Los números describen el mundo.', { sci: .15, mil: .05 }),
  T('acueducto', 'Acueductos', 'Agua limpia para las ciudades.', { food: .15, health: .2 }),
  T('derecho', 'El Derecho', 'Leyes escritas para todos.', { stab: 12 }),
  // Media
  T('feudalismo', 'Feudalismo', 'Señores, vasallos y castillos.', { mil: .2, def: .3 }),
  T('molino', 'Molinos', 'El viento y el agua muelen el trigo.', { food: .15, prod: .1 }),
  T('brujula', 'La Brújula', 'El norte ya no se pierde.', { sea: 1, speed: .1 }),
  T('universidad', 'Universidades', 'Maestros y discípulos.', { sci: .25 }),
  T('gotico', 'Arquitectura Gótica', 'Piedra que quiere tocar el cielo.', { cult: .25, faith: .1 }),
  T('polvora', 'La Pólvora', 'El trueno en manos humanas.', { mil: .35 }),
  // Renacimiento
  T('imprenta', 'La Imprenta', 'Mil libros en el tiempo de uno.', { sci: .25, cult: .15 }),
  T('carabela', 'Carabelas', 'El océano deja de ser frontera.', { sea: 2, speed: .1 }),
  T('perspectiva', 'Arte y Perspectiva', 'El lienzo se vuelve ventana.', { cult: .3 }),
  T('banca', 'La Banca', 'Dinero que cruza mares.', { trade: .3, prod: .15 }),
  T('metodo', 'Método Científico', 'Dudar, medir y comprobar.', { sci: .3 }),
  T('astronomia', 'Astronomía', 'La tierra gira alrededor del sol.', { sci: .15 }),
  // Industrial
  T('vapor', 'Máquina de Vapor', 'El fuego mueve el hierro.', { prod: .3, speed: .15 }),
  T('ferrocarril', 'El Ferrocarril', 'Las ciudades se acercan.', { speed: .35, trade: .2 }),
  T('vacunas', 'Las Vacunas', 'La plaga pierde su filo.', { health: .4, food: .1 }),
  T('acero', 'Acero', 'Puentes, torres y cañones.', { mil: .25, prod: .15 }),
  T('electricidad', 'Electricidad', 'La noche se enciende.', { prod: .2, sci: .15 }),
  T('telegrafo', 'El Telégrafo', 'La palabra viaja por un cable.', { sci: .1, trade: .1 }),
  // Moderna
  T('automovil', 'El Automóvil', 'Motores en cada calle.', { speed: .3, prod: .1 }),
  T('aviacion', 'La Aviación', 'Los humanos aprenden a volar.', { mil: .3, air: 1 }),
  T('antibioticos', 'Antibióticos', 'Morir de una herida ya no es normal.', { health: .3, food: .15 }),
  T('television', 'Radio y Televisión', 'Una sola voz en todas las casas.', { cult: .3 }),
  T('nuclear', 'Energía Nuclear', 'El corazón del átomo, abierto.', { prod: .25, nuke: 1 }),
  T('cohetes', 'Cohetes', 'El primer paso fuera de la cuna.', { mil: .2, sci: .15 }),
  // Digital
  T('computadoras', 'Computadoras', 'Máquinas que calculan sin cansarse.', { sci: .3 }),
  T('internet', 'Internet', 'Todo el saber, en todas partes.', { sci: .25, cult: .2, trade: .2 }),
  T('satelites', 'Satélites', 'Ojos nuevos en el cielo.', { sci: .1, orbit: 1 }),
  T('solar', 'Energía Solar', 'Vivir de la luz.', { prod: .2, food: .1 }),
  T('genetica', 'Genética', 'El libro de la vida, legible.', { food: .25, health: .2 }),
  T('robotica', 'Robótica', 'Manos de metal, mente prestada.', { prod: .3, mil: .2 }),
  // Futurista
  T('fusion', 'Fusión Nuclear', 'Una estrella encerrada.', { prod: .4 }),
  T('ia', 'Mente Artificial', 'Han creado algo que piensa.', { sci: .4 }),
  T('nanomedicina', 'Nanomedicina', 'La enfermedad es un recuerdo.', { health: .5, food: .2 }),
  T('arcologias', 'Arcologías', 'Ciudades que son un solo edificio.', { food: .4 }),
  T('ascensor', 'Ascensor Espacial', 'Una cuerda hasta el cielo.', { prod: .2, orbit: 1 }),
  T('interestelar', 'Viaje Interestelar', 'Ellos también buscarán mundos.', { stars: 1 }),
];
export const TECH = {}; TECHS.forEach((t, i) => { t.idx = i; t.era = Math.floor(i / 6); TECH[t.id] = t; });

// Biomas
export const B = { HONDO: 0, OCEANO: 1, COSTA: 2, HIELO: 3, PLAYA: 4, PRADERA: 5, SABANA: 6, DESIERTO: 7, BOSQUE: 8, SELVA: 9, TAIGA: 10, TUNDRA: 11, NIEVE: 12, COLINA: 13, MONTANA: 14, PICO: 15, PANTANO: 16, YERMO: 17, LAVA: 18 };
export const BIOMES = [
  { name: 'Océano profundo', food: 0, cost: 1 }, { name: 'Océano', food: .1, cost: 1 }, { name: 'Aguas costeras', food: .45, cost: 1 }, { name: 'Hielo marino', food: 0, cost: 3 },
  { name: 'Playa', food: .5, cost: 1.1 }, { name: 'Pradera', food: 1.3, cost: 1 }, { name: 'Sabana', food: .95, cost: 1 }, { name: 'Desierto', food: .15, cost: 1.7 },
  { name: 'Bosque', food: .9, cost: 1.5 }, { name: 'Selva', food: .8, cost: 2 }, { name: 'Taiga', food: .55, cost: 1.6 }, { name: 'Tundra', food: .3, cost: 1.6 },
  { name: 'Nieve', food: .05, cost: 2.4 }, { name: 'Colinas', food: .7, cost: 1.8 }, { name: 'Montaña', food: .2, cost: 4 }, { name: 'Pico nevado', food: 0, cost: 7 },
  { name: 'Pantano', food: .6, cost: 2 }, { name: 'Yermo', food: .05, cost: 1.4 }, { name: 'Lava', food: 0, cost: 9 },
];
export const isWater = b => b <= 3;

export const TRAITS = [
  { id: 'guerrera', name: 'Guerrera', icon: 'espada', desc: 'Ejércitos más fuertes y vecinos nerviosos.', fx: { mil: .3, aggr: .35, stab: -3 } },
  { id: 'pacifica', name: 'Pacífica', icon: 'paloma', desc: 'Prefiere pactar. Mucha estabilidad.', fx: { mil: -.1, aggr: -.4, stab: 10 } },
  { id: 'comerciante', name: 'Comerciante', icon: 'moneda', desc: 'Caravanas ricas y amistades útiles.', fx: { trade: .5, prod: .15, aggr: -.1 } },
  { id: 'sabia', name: 'Sabia', icon: 'libro', desc: 'Descubre tecnologías más deprisa.', fx: { sci: .3 } },
  { id: 'devota', name: 'Devota', icon: 'templo', desc: 'Su fe en ti no se apaga.', fx: { faith: .4, devo: 12 } },
  { id: 'artistica', name: 'Artística', icon: 'mascara', desc: 'Su cultura atrae a otros pueblos.', fx: { cult: .5 } },
  { id: 'navegante', name: 'Navegante', icon: 'barco', desc: 'Se hace a la mar antes que nadie.', fx: { sea: 1, speed: .15, trade: .1 } },
  { id: 'agricola', name: 'Agrícola', icon: 'trigo', desc: 'Campos fértiles, grandes familias.', fx: { food: .2 } },
  { id: 'colonizadora', name: 'Colonizadora', icon: 'huellas', desc: 'Siempre quiere ver qué hay más allá.', fx: { expand: .6, stab: -3 } },
  { id: 'constructora', name: 'Constructora', icon: 'columna', desc: 'Murallas firmes y maravillas antes.', fx: { prod: .25, def: .3, wonder: .5 } },
];
export const TRAIT = {}; TRAITS.forEach(t => { TRAIT[t.id] = t; });

export const WONDERS = [
  { id: 'circulo', name: 'Círculo de Piedra', era: 0, cost: 60, fx: { faith: .15 } },
  { id: 'cuevas', name: 'Santuario de las Cuevas', era: 0, cost: 85, fx: { cult: .15 } },
  { id: 'piramide', name: 'Gran Pirámide', era: 1, cost: 160, fx: { stab: 6 } },
  { id: 'jardines', name: 'Jardines Colgantes', era: 1, cost: 200, fx: { food: .1 } },
  { id: 'faro', name: 'El Gran Faro', era: 2, cost: 300, fx: { trade: .2 }, coast: true },
  { id: 'anfiteatro', name: 'Gran Anfiteatro', era: 2, cost: 340, fx: { cult: .2 } },
  { id: 'catedral', name: 'Catedral del Alba', era: 3, cost: 480, fx: { faith: .25 } },
  { id: 'muralla', name: 'La Ciudadela Eterna', era: 3, cost: 520, fx: { def: .4 } },
  { id: 'cupula', name: 'La Cúpula Dorada', era: 4, cost: 680, fx: { cult: .25 } },
  { id: 'observatorio', name: 'Observatorio Celeste', era: 4, cost: 720, fx: { sci: .15 } },
  { id: 'torre', name: 'Torre de Acero', era: 5, cost: 900, fx: { cult: .15, trade: .1 } },
  { id: 'coloso', name: 'Coloso de la Libertad', era: 6, cost: 1150, fx: { stab: 10 }, coast: true },
  { id: 'colisionador', name: 'Anillo de Partículas', era: 7, cost: 1450, fx: { sci: .25 } },
  { id: 'ascensorE', name: 'Escalera al Cielo', era: 8, cost: 1800, fx: { sci: .2, prod: .2 } },
];
export const WONDER = {}; WONDERS.forEach(w => { WONDER[w.id] = w; });

export const CIV_COLORS = ['#e0483e', '#3f8fe0', '#f0b429', '#9b5fd6', '#2fb39a', '#f07fb0', '#ef7f2c', '#7cc242', '#5560d8', '#c9384f', '#38c3e6', '#d9d2c0', '#a8743f', '#c2e05a', '#8a93a6', '#d84fd0'];
export const EMBLEMS = ['sol', 'luna', 'ola', 'monte', 'arbol', 'ojo', 'espiral', 'estrella', 'llama', 'rombo', 'rayo', 'cuerno'];

// Poderes divinos. target: tile | city | civ | civ2 | brush | exodo
const P = (id, cat, name, icon, cost, target, hint, desc, x = {}) => Object.assign({ id, cat, name, icon, cost, target, hint, desc }, x);
export const CATS = [
  { id: 'crear', name: 'Crear', icon: 'cuna' },
  { id: 'tierra', name: 'Tierra', icon: 'monte' },
  { id: 'milagros', name: 'Milagros', icon: 'halo' },
  { id: 'saber', name: 'Saber', icon: 'libro' },
  { id: 'guerra', name: 'Guerra', icon: 'espada' },
  { id: 'castigos', name: 'Castigos', icon: 'rayo' },
];
export const POWERS = [
  P('civ', 'crear', 'Nuevo pueblo', 'cuna', 25, 'tile', 'Toca una tierra libre para dar vida a un pueblo', 'Crea una civilización y elige su nombre y sus valores.'),
  P('exodo', 'crear', 'Éxodo', 'huellas', 15, 'exodo', 'Toca la ciudad de donde saldrán los colonos', 'Guía a un grupo de colonos hasta la tierra que elijas.'),
  P('natal', 'crear', 'Fertilidad', 'bebe', 12, 'city', 'Toca una ciudad para llenarla de niños', 'La población crece muy deprisa durante un tiempo.'),
  P('maravilla', 'crear', 'Maravilla', 'columna', 60, 'city', 'Toca la ciudad que levantará una maravilla', 'Inspira la construcción inmediata de una maravilla de su época.'),

  P('elevar', 'tierra', 'Elevar tierra', 'subir', .5, 'brush', 'Arrastra para levantar la tierra', 'Saca islas del mar o une continentes.', { good: 0 }),
  P('hundir', 'tierra', 'Hundir tierra', 'bajar', .5, 'brush', 'Arrastra para hundir la tierra bajo el mar', 'Abre canales y separa pueblos.', { good: 0 }),
  P('montana', 'tierra', 'Montañas', 'monte', .6, 'brush', 'Arrastra para alzar una cordillera', 'Murallas naturales entre pueblos.', { good: 0 }),
  P('bosque', 'tierra', 'Bosques', 'arbol', .3, 'brush', 'Arrastra para sembrar bosques', 'La vida vuelve donde no la había.', { good: 1 }),
  P('pradera', 'tierra', 'Tierra fértil', 'trigo', .5, 'brush', 'Arrastra para volver fértil la tierra', 'Convierte desiertos y yermos en praderas.', { good: 1 }),
  P('rio', 'tierra', 'Manantial', 'gota', 10, 'tile', 'Toca una tierra alta para que nazca un río', 'El agua buscará su camino hasta el mar.', { good: 1 }),

  P('lluvia', 'milagros', 'Lluvia sagrada', 'lluvia', 8, 'city', 'Toca una ciudad para que llueva sobre sus campos', 'Acaba con la sequía y multiplica las cosechas.', { good: 1 }),
  P('sanar', 'milagros', 'Sanación', 'corazon', 14, 'city', 'Toca una ciudad enferma', 'Cura la plaga en la ciudad y sus alrededores.', { good: 2 }),
  P('profeta', 'milagros', 'Profeta', 'profeta', 22, 'city', 'Toca la ciudad donde nacerá el profeta', 'Recorrerá las ciudades encendiendo la fe.', { good: 1 }),
  P('dorada', 'milagros', 'Edad de oro', 'corona', 40, 'civ', 'Toca un pueblo para bendecirlo', 'Todo florece: ciencia, cultura, comida y paz interior.', { good: 3 }),
  P('aurora', 'milagros', 'Señal celeste', 'halo', 30, 'none', '', 'El cielo se enciende y todos los pueblos creen.', { good: 1 }),

  P('inspirar', 'saber', 'Inspiración', 'bombilla', 18, 'civ', 'Toca un pueblo para regalarle un descubrimiento', 'Aprende al instante la siguiente tecnología.', { good: 1 }),
  P('revelar', 'saber', 'Revelación', 'ojo', 75, 'civ', 'Toca un pueblo para llevarlo a la siguiente era', 'Completa la era actual de un solo golpe.', { good: 2 }),
  P('olvido', 'saber', 'Olvido', 'olvido', 15, 'civ', 'Toca un pueblo para que olvide lo aprendido', 'Pierde sus dos últimas tecnologías.', { evil: 1 }),
  P('oscura', 'saber', 'Edad oscura', 'eclipse', 45, 'civ', 'Toca un pueblo para hundirlo en la oscuridad', 'Retrocede una era entera y cae en el caos.', { evil: 3 }),
  P('musa', 'saber', 'Musa', 'mascara', 14, 'civ', 'Toca un pueblo para inspirar a sus artistas', 'Un gran salto cultural y una obra inmortal.', { good: 1 }),
  P('valores', 'saber', 'Moldear valores', 'balanza', 20, 'civ', 'Toca un pueblo para cambiar su forma de ser', 'Elige los valores que guían su cultura.', { good: 0 }),

  P('bendecir', 'guerra', 'Bendecir ejércitos', 'espada', 18, 'civ', 'Toca el pueblo cuyos ejércitos quieres bendecir', 'Sus soldados luchan con mucha más fuerza.', { good: 0 }),
  P('escudo', 'guerra', 'Escudo divino', 'escudo', 20, 'city', 'Toca una ciudad para protegerla', 'Nada puede tomarla ni dañarla por un tiempo.', { good: 1 }),
  P('heroe', 'guerra', 'Héroe', 'casco', 30, 'city', 'Toca la ciudad donde nacerá el héroe', 'Un campeón que defiende a su pueblo y lidera sus guerras.', { good: 1 }),
  P('discordia', 'guerra', 'Discordia', 'discordia', 16, 'civ2', 'Toca el primer pueblo', 'Dos pueblos se declaran la guerra.', { evil: 1 }),
  P('paz', 'guerra', 'Imponer paz', 'paloma', 20, 'civ2', 'Toca el primer pueblo', 'Dos pueblos firman la paz de inmediato.', { good: 2 }),
  P('alianza', 'guerra', 'Alianza sagrada', 'manos', 28, 'civ2', 'Toca el primer pueblo', 'Dos pueblos quedan unidos por un juramento.', { good: 1 }),

  P('rayo', 'castigos', 'Rayo', 'rayo', 5, 'tile', 'Toca donde quieras que caiga el rayo', 'Golpea un ejército o asusta a una ciudad.', { evil: .5 }),
  P('sequia', 'castigos', 'Sequía', 'solseco', 14, 'city', 'Toca una ciudad para secar sus campos', 'El hambre llega despacio.', { evil: 1 }),
  P('plaga', 'castigos', 'Plaga', 'calavera', 22, 'city', 'Toca la ciudad donde empezará la plaga', 'Se contagia a las ciudades cercanas.', { evil: 2 }),
  P('terremoto', 'castigos', 'Terremoto', 'grieta', 25, 'tile', 'Toca el centro del terremoto', 'Derrumba ciudades y levanta colinas.', { evil: 2 }),
  P('diluvio', 'castigos', 'Diluvio', 'ola', 30, 'tile', 'Toca la costa que quieres castigar', 'Una ola gigante arrasa todo lo que está bajo.', { evil: 2 }),
  P('volcan', 'castigos', 'Volcán', 'volcan', 38, 'tile', 'Toca donde nacerá el volcán', 'Fuego ahora; tierra muy fértil después.', { evil: 2 }),
  P('meteoro', 'castigos', 'Meteorito', 'meteoro', 55, 'tile', 'Toca el lugar del impacto', 'Deja un cráter donde había historia.', { evil: 4 }),
];
export const POWER = {}; POWERS.forEach(p => { POWER[p.id] = p; });

export const SPEEDS = [0, 1, 3, 8];
export const TICKS_PER_SEC = 5;
