// Datos del juego: rangos, tropas, negocios, bienes, mundos y nombres.

export const PLAYER = 0;
export const FREE = -1;
export const BANDIT = -2;

// perlas = puntos de la corona que se dibuja sobre tu punto
export const RANKS = [
  { n: 'Campesino', sub: 'Un punto más en el campo', pearls: 0, ring: 0, renown: 0, fee: 0, cap: 6, routes: 1 },
  { n: 'Labrador', sub: 'Campesino de clase media', pearls: 0, ring: 1, renown: 8, fee: 30, cap: 14, routes: 1 },
  { n: 'Hacendado', sub: 'Campesino de alta economía', pearls: 0, ring: 2, renown: 24, fee: 90, cap: 28, routes: 2 },
  { n: 'Mercader', alt: 'Capitán', sub: 'Tu nombre se conoce en los mercados', altSub: 'Tu nombre se conoce en los cuarteles', pearls: 1, ring: 2, renown: 60, fee: 220, cap: 52, routes: 4 },
  { n: 'Barón', sub: 'Primer peldaño de la nobleza', pearls: 2, ring: 2, renown: 125, fee: 500, cap: 85, routes: 5 },
  { n: 'Vizconde', sub: 'Otros nobles te escriben cartas', pearls: 3, ring: 2, renown: 230, fee: 900, cap: 125, routes: 6 },
  { n: 'Conde', sub: 'Tu palabra pesa en la corte', pearls: 4, ring: 2, renown: 370, fee: 1500, cap: 180, routes: 7 },
  { n: 'Marqués', sub: 'Guardas las fronteras del reino', pearls: 5, ring: 2, renown: 540, fee: 2300, cap: 250, routes: 8 },
  { n: 'Duque', sub: 'Solo un punto brilla más que tú', pearls: 6, ring: 2, renown: 760, fee: 3400, cap: 340, routes: 9 },
  { n: 'Rey', sub: 'La corona es tuya', pearls: 7, ring: 3, renown: 1050, fee: 5000, cap: 480, routes: 10 },
];

export const UNITS = {
  m: { n: 'Milicia', pl: 'milicianos', atk: 1, hp: 1, cost: 8, up: 0.02, time: 0.7, rank: 0, d: 'Campesinos armados. Baratos.' },
  l: { n: 'Lanceros', pl: 'lanceros', atk: 1.6, hp: 1.9, cost: 18, up: 0.05, time: 1.1, rank: 1, d: 'Frenan a la caballería.' },
  a: { n: 'Arqueros', pl: 'arqueros', atk: 2.3, hp: 1.1, cost: 22, up: 0.06, time: 1.3, rank: 2, d: 'Castigan a los lanceros.' },
  c: { n: 'Caballería', pl: 'jinetes', atk: 3.7, hp: 3.2, cost: 56, up: 0.15, time: 2.2, rank: 4, d: 'Arrolla a los arqueros. Floja contra murallas.' },
};
export const UKEYS = ['m', 'l', 'a', 'c'];
// quién vence a quién: lanceros > caballería > arqueros > lanceros
export const COUNTER = { l: 'c', c: 'a', a: 'l' };

export const TACTICS = {
  carga: { n: 'Cargar', beats: 'flanco', d: 'Vence a Flanquear' },
  flanco: { n: 'Flanquear', beats: 'muro', d: 'Vence a Muro' },
  muro: { n: 'Muro', beats: 'carga', d: 'Vence a Cargar' },
};
export const TKEYS = ['carga', 'flanco', 'muro'];

export const GOODS = {
  trigo: { n: 'Trigo', base: 2.4, war: 1.35 },
  madera: { n: 'Madera', base: 3.2, war: 1.15 },
  sal: { n: 'Sal', base: 4.4, war: 1 },
  lana: { n: 'Lana', base: 5.4, war: 1 },
  hierro: { n: 'Hierro', base: 7.5, war: 1.5 },
  vino: { n: 'Vino', base: 9, war: 0.9 },
  especias: { n: 'Especias', base: 12, war: 0.8 },
};
export const GKEYS = Object.keys(GOODS);

export const KINDS = {
  tribu: { n: 'Tribu', size: 1, tax: 0.9, slots: 2, gar: 10, wall: 0, val: 150, fame: 6 },
  aldea: { n: 'Aldea', size: 1, tax: 1.1, slots: 4, gar: 9, wall: 0, val: 170, fame: 6 },
  pueblo: { n: 'Pueblo', size: 1.6, tax: 2.4, slots: 6, gar: 16, wall: 0, val: 360, fame: 10 },
  villa: { n: 'Villa', size: 2.4, tax: 4.2, slots: 8, gar: 25, wall: 1, val: 700, fame: 15 },
  fortaleza: { n: 'Fortaleza', size: 1.4, tax: 1.4, slots: 3, gar: 40, wall: 3, val: 900, fame: 24 },
  ciudad: { n: 'Ciudad', size: 4, tax: 8.5, slots: 12, gar: 42, wall: 2, val: 1700, fame: 28 },
  capital: { n: 'Capital', size: 5, tax: 13, slots: 14, gar: 70, wall: 3, val: 4000, fame: 60 },
};

export const BIZ = {
  granja: { n: 'Granja', cost: 20, y: 0.7, rank: 0, pts: 0.4, d: 'Ingreso modesto y seguro.' },
  taller: { n: 'Taller', cost: 80, y: 2.2, rank: 1, pts: 1, d: 'Telares y carpintería.' },
  taberna: { n: 'Taberna', cost: 170, y: 3.6, rank: 2, pts: 2, d: 'Da ingreso y oídos: suma influencia.' },
  herreria: { n: 'Herrería', cost: 240, y: 3.2, rank: 2, pts: 1.2, d: 'Cada una abarata tus tropas un 6 %.' },
  almacen: { n: 'Almacén', cost: 420, y: 5, rank: 3, pts: 2.4, d: 'Las rutas que pasan por aquí rinden +25 %.' },
  banco: { n: 'Banco', cost: 1100, y: 15, rank: 4, pts: 6, min: 2.4, d: 'Los reyes te deben dinero. Mucha influencia.' },
};
export const BKEYS = Object.keys(BIZ);

export const CARTS = [
  { n: 'Mula', cap: 5, cost: 35, speed: 40 },
  { n: 'Carro', cap: 13, cost: 130, speed: 42 },
  { n: 'Caravana', cap: 34, cost: 480, speed: 42 },
  { n: 'Convoy', cap: 80, cost: 1600, speed: 40 },
];

export const ACTS = {
  cosecha: { n: 'Trabajar la tierra', rank: 0, d: 'Ganas unas monedas cada día.' },
  patrulla: { n: 'Patrullar los caminos', rank: 0, d: 'Ganas renombre y hay menos asaltos.' },
  entrenar: { n: 'Entrenar a tus tropas', rank: 1, d: 'Tus soldados golpean más fuerte.' },
  supervisar: { n: 'Supervisar negocios', rank: 2, d: 'Tus negocios rinden +20 %.' },
  regatear: { n: 'Regatear en los mercados', rank: 2, d: 'Tus rutas rinden +20 %.' },
  torneo: { n: 'Competir en torneos', rank: 3, d: 'Cuesta oro y da renombre cada día.' },
  cortejar: { n: 'Frecuentar una corte', rank: 3, d: 'Cuesta oro y da influencia en un reino.' },
  gobernar: { n: 'Gobernar tus tierras', rank: 4, d: 'Más impuestos y menos descontento.' },
};
export const AKEYS = Object.keys(ACTS);

export const TAXES = [
  { n: 'Bajos', mult: 0.65, unrest: -0.35 },
  { n: 'Justos', mult: 1, unrest: 0 },
  { n: 'Altos', mult: 1.45, unrest: 0.55 },
];

export const MOODS = {
  belicoso: { n: 'Belicoso', aggr: 1.6, bribe: 0.8, d: 'Busca guerra a la menor excusa.' },
  codicioso: { n: 'Codicioso', aggr: 1, bribe: 1.5, d: 'Su consejo se compra barato.' },
  prudente: { n: 'Prudente', aggr: 0.55, bribe: 1, d: 'Solo pelea si va a ganar.' },
  orgulloso: { n: 'Orgulloso', aggr: 1.1, bribe: 0.6, d: 'No olvida un insulto ni acepta migajas.' },
  traicionero: { n: 'Traicionero', aggr: 1.3, bribe: 1.2, d: 'Rompe treguas cuando le conviene.' },
};

// Esmaltes heráldicos: oro (tú), gules, azur, sinople, púrpura, rosa
export const COLORS = {
  player: '#f6b92f',
  free: '#a99b84',
  bandit: '#17110f',
  kings: ['#ea4a3d', '#4b93ff', '#43bd72', '#b377f2', '#f58bb4'],
};

export const WORLDS = [
  {
    id: 'valdoro', n: 'Valdoro', d: 'Un gran valle repartido entre cuatro reinos. El mejor lugar para empezar.', tag: 'Equilibrado',
    kings: 4, free: 0.34, tribes: 0.4, shape: 'continente', trade: 1, aggr: 1, seaRange: 300,
    pal: { sea: '#0d3536', land: '#17494a', deep: '#092526', foam: '#2b6665' },
    kn: ['Reino de Almenar', 'Reino de Cordelia', 'Reino de Montrueno', 'Reino de Vegaluna', 'Reino de Sotoalto'],
    names: 'Robledal,Peñalba,Fuenteseca,Valdehierro,Ribanova,Tres Encinas,Almenar,Sotillo,Campoviejo,Hontanar,Lobera,Villaclara,Puente Hondo,Castroalto,Molinares,Las Eras,Torrequemada,Riofrío,Zarzal,Montrueno,Cordelia,Vegaluna,Pinares,Arroyo Pardo,Cuatro Vientos,Mirabuena,Trigueros,Olmeda,Barrancas,Santa Brasa,Colmenar,La Quebrada,Los Tejos,Aguasal,Encinar,Berrocal,Navalperal,Cierzo,Brezales,Horcajo,Malpaso,Cerro Gordo,Valverde,Carrizal,Peñafiel,Altozano,Romeral,Las Nieves,Garganta,Herrumbre,Dehesa,Montecillo,Piedrahúta,Rastrojal,Fresneda,Vado Largo,Corral Negro,Umbría,Solana,Retamar',
  },
  {
    id: 'islas', n: 'Las Mil Islas', d: 'Reinos separados por agua. Los barcos mandan y el comercio rinde más.', tag: 'Paraíso del mercader',
    kings: 3, free: 0.4, tribes: 0.35, shape: 'islas', trade: 1.25, aggr: 0.75, seaRange: 420,
    pal: { sea: '#0c2c54', land: '#1c4a7a', deep: '#081f3d', foam: '#2f669f' },
    kn: ['Corona de Marabal', 'Corona de Isla Mayor', 'Corona de Tresvelas', 'Corona de Coralina'],
    names: 'Cala Honda,Marabal,Isla Mayor,Tresvelas,Coralina,Puerto Sal,Bahía Mansa,Los Escollos,Punta Gaviota,Caleta Roja,Arrecife,Buenaventura,El Fondeadero,Isla Ceniza,Las Hermanas,Faro Viejo,Rompeolas,Boca Chica,Mar de Fondo,Ensenada,Tortuguero,Palmar,Ancla Rota,Santelmo,Barlovento,Sotavento,Perla Negra,Costa Brava,Manglar,La Marea,Isla Muda,Dos Aguas,Brisa Larga,Pescadores,Salitre,El Naufragio,Cabo Frío,Playa Honda,Las Conchas,Remolino,Isla Sola,Vela Blanca,Estrecho,Madreperla,Cangrejera,El Astillero,Aguamar,Puerto Quieto,Isla Verde,Corriente',
  },
  {
    id: 'kahr', n: 'Arenas de Kahr', d: 'Pocas coronas y muchas tribus orgullosas. Quien las una mandará aquí.', tag: 'Tierra de tribus',
    kings: 3, free: 0.56, tribes: 0.8, shape: 'continente', trade: 1.1, aggr: 1.1, seaRange: 300,
    pal: { sea: '#3b1a2c', land: '#6a3240', deep: '#2a1120', foam: '#834457' },
    kn: ['Trono de Kahr', 'Trono de Azarbán', 'Trono de Ishtamar', 'Trono de Orán-Dur'],
    names: 'Kahr,Azarbán,Ishtamar,Orán-Dur,Pozo Amargo,Dunas Rojas,Sal Blanca,Tamarindo,Las Agujas,Piedra Sol,Oasis Hondo,Zahorán,Médano,Siete Pozos,Viento Seco,Harabá,Cobre Viejo,Mirzal,Espejismo,La Sed,Palmera Sola,Tashir,Ocre,Barjana,Khemis,Puerta de Arena,Nadir,Al Borde,Zarzamira,Escorpión,Datilera,Luna Baja,Uzmar,Cráneo,Sombra Larga,Ruzafa,Safran,Quemada,Dos Lunas,Jaramir,Polvareda,Lanza Rota,El Silencio,Beduar,Cenizal,Tierra Agria,Vasija,Mazarí,Hondonada,Ultrasol',
  },
  {
    id: 'norr', n: 'Hielo de Norr', d: 'Cinco reinos fuertes y poca comida. En invierno mantener un ejército cuesta el doble.', tag: 'Difícil',
    kings: 5, free: 0.24, tribes: 0.6, shape: 'fiordos', trade: 0.95, aggr: 1.3, seaRange: 320, winter: true,
    pal: { sea: '#262b4a', land: '#414a72', deep: '#1a1e36', foam: '#5a648f' },
    kn: ['Reino de Hielmar', 'Reino de Skarn', 'Reino de Vetra', 'Reino de Ulfgard', 'Reino de Brannholt'],
    names: 'Hielmar,Skarn,Vetra,Ulfgard,Brannholt,Nieve Vieja,Colmillo,Fiordo Gris,Lobo Blanco,Tormund,Aguas Negras,Helada,Orvik,Cuervos,Piedra Azul,Escarcha,Dromen,Última Hoguera,Halvard,Abeto Solo,Risco,Sigrun,Valle Mudo,Hueso Largo,Knarr,Ventisca,Osera,Trondal,Lago Duro,Norrheim,Garra,Eldvik,Paso Ciego,Runa Rota,Bruma,Askel,Témpano,Vigía,Fenrir,Turbera,Isbren,Cumbre Sola,Hrafnes,Cala Helada,Musgo,Grimstad,Invernal,Thorsal,Dos Cuernos,Aurora',
  },
];

export const SEASONS = ['Primavera', 'Verano', 'Otoño', 'Invierno'];
export const SEASON_LEN = 60;
