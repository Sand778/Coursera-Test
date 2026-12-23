// Lugares físicos donde se guarda el inventario y sus gavetas, estantes o puestos.
// El inventario se guarda por almacén (inventory.js), pero quien usa la app lo ve como en la
// planta: entra a la oficina, abre una gaveta y encuentra lo que hay. Cada gaveta sabe a qué
// almacén pertenece lo que se guarda en ella (wid).

import { norm } from '../core/catalog.js';

const S = (name, unit, extra = {}) => ({ name, unit, ...extra }); // sugerencias al agregar (sin cantidades inventadas)

export const PLACES = [
  {
    id: 'oficina', name: 'Oficina', icon: '🔬', style: 'gavetas', color: '#00acc1', slot: 'gaveta',
    text: 'Reactivos, equipos de medición y muestras: donde se miden °Brix y pH.',
    drawers: [
      { id: 'of_reactivos', wid: 'reactivos', name: 'Reactivos y soluciones', short: 'Reactivos', icon: '🧪', unit: 'mL', suggest: [S('Solución buffer pH 4,01', 'mL', { pack: { name: 'frasco', size: 500 } }), S('Solución buffer pH 7,01', 'mL', { pack: { name: 'frasco', size: 500 } }), S('Solución buffer pH 10,01', 'mL', { pack: { name: 'frasco', size: 500 } }), S('Solución de almacenamiento del electrodo (KCl)', 'mL', { pack: { name: 'frasco', size: 230 } }), S('Agua destilada', 'L', { pack: { name: 'garrafa', size: 5 } }), S('Alcohol al 70 %', 'L'), S('Solución de sacarosa para calibrar (°Brix)', 'mL')] },
      { id: 'of_medicion', wid: 'laboratorio', name: 'Equipos de medición', short: 'Medición', icon: '📟', unit: 'und', durable: true, suggest: [S('pHmetro', 'und'), S('Electrodo de pH de repuesto', 'und'), S('Refractómetro (°Brix)', 'und'), S('Balanza de 0,1 g (muestras)', 'und'), S('Termómetro digital', 'und'), S('Registrador de temperatura', 'und'), S('Medidor de ORP / ozono', 'und'), S('Pilas de repuesto', 'und')] },
      { id: 'of_muestreo', wid: 'laboratorio', name: 'Material de muestreo', short: 'Muestreo', icon: '🥼', unit: 'und', suggest: [S('Tubos Falcon 50 mL', 'und'), S('Vasos de precipitado 50 mL', 'und'), S('Prensa manual para muestras', 'und'), S('Goteros', 'und'), S('Bolsas para muestras', 'und'), S('Toallas de papel sin pelusa', 'paquetes'), S('Etiquetas', 'rollos')] },
      { id: 'of_catacion', wid: 'laboratorio', name: 'Tueste y catación', short: 'Catación', icon: '☕', unit: 'und', suggest: [S('Tazas de catación', 'und'), S('Cucharas de catación', 'und'), S('Tostador de muestras', 'und'), S('Molino de catación', 'und')] },
      { id: 'of_muestras', wid: 'muestras', name: 'Muestras de cereza y jugo', short: 'Muestras', icon: '🧫', unit: 'g', suggest: [S('Muestra de cereza', 'g'), S('Jugo de cereza', 'mL')] }
    ]
  },
  {
    id: 'bodega', name: 'Bodega', icon: '🏚️', style: 'estantes', color: '#607d8b', slot: 'estante',
    text: 'Herramientas, limpieza, repuestos, equipos guardados y canastas vacías.',
    drawers: [
      { id: 'bo_herramientas', wid: 'herramientas', name: 'Herramientas', short: 'Herramientas', icon: '🔧', unit: 'und', durable: true, suggest: [S('Juego de llaves combinadas', 'juegos'), S('Destornilladores', 'juegos'), S('Alicate', 'und'), S('Taladro', 'und'), S('Multímetro', 'und'), S('Cinta métrica', 'und'), S('Llave de tubo', 'und'), S('Extensión eléctrica', 'und')] },
      { id: 'bo_limpieza', wid: 'limpieza', name: 'Productos de limpieza', short: 'Limpieza', icon: '🧴', unit: 'L', suggest: [S('Hipoclorito de sodio', 'L', { conc: '5 %' }), S('Detergente industrial', 'kg'), S('Desengrasante', 'L'), S('Amonio cuaternario', 'L'), S('Jabón líquido para manos', 'L'), S('Papel toalla', 'rollos'), S('Bolsas de basura', 'paquetes'), S('Escobas', 'und'), S('Trapeadores', 'und'), S('Cepillos', 'und')] },
      { id: 'bo_repuestos', wid: 'bodega', name: 'Repuestos y accesorios', short: 'Repuestos', icon: '⚙️', unit: 'und', suggest: [S('Membrana de ósmosis', 'und'), S('Cartucho de sedimento', 'und'), S('Manguera de grado alimenticio', 'rollos'), S('Abrazaderas clamp', 'und'), S('Válvula inox', 'und'), S('Empaques', 'und'), S('Fusibles', 'und')] },
      { id: 'bo_equipos', wid: 'bodega', name: 'Equipos guardados', short: 'Equipos', icon: '🧰', unit: 'und', durable: true, suggest: [S('Hidrolavadora', 'und'), S('Escalera', 'und'), S('Chiller', 'und'), S('Bomba de agua', 'und'), S('Ventilador', 'und')] },
      { id: 'bo_canastas', wid: 'bodega', name: 'Canastas y recipientes', short: 'Canastas', icon: '🧺', unit: 'canastas', suggest: [S('Canastas cosecheras vacías (limpias)', 'canastas'), S('Estibas plásticas', 'und'), S('Bidones plásticos', 'und'), S('Barriles de 200 L', 'und')] },
      { id: 'bo_pinturas', wid: 'bodega', name: 'Pinturas y químicos', short: 'Pinturas', icon: '🎨', unit: 'gal', suggest: [S('Pintura', 'gal'), S('Sellador', 'gal'), S('Solvente', 'gal'), S('Gas para el calentador', 'und')] }
    ]
  },
  {
    id: 'cuarto_frio', name: 'Cuarto frío', icon: '❄️', style: 'pallets', color: '#4fc3f7', slot: 'zona',
    text: 'Canastas de 20 kg por finca, con su cintillo, y lo demás que va en frío.',
    drawers: [
      { id: 'cf_canastas', wid: 'cuarto_frio', name: 'Canastas de 20 kg por finca', short: 'Canastas', icon: '🧺', unit: 'canastas', crates: true, suggest: [] },
      { id: 'cf_otros', wid: 'cuarto_frio', name: 'Otros productos en frío', short: 'Otros', icon: '🧊', unit: 'kg', suggest: [S('Muestras de café verde', 'kg'), S('Reactivos refrigerados', 'mL')] }
    ]
  },
  {
    id: 'epp', name: 'EPP y seguridad', icon: '🦺', style: 'estantes', color: '#fbc02d', slot: 'estante',
    text: 'Protección personal: cabeza, manos, cuerpo, espalda y pies.',
    drawers: [
      { id: 'ep_cabeza', wid: 'seguridad', name: 'Cabeza, cara y oídos', short: 'Cabeza', icon: '⛑️', unit: 'und', suggest: [S('Cofias / gorros', 'paquetes'), S('Tapabocas', 'cajas'), S('Gafas de seguridad', 'und'), S('Protectores auditivos', 'und'), S('Cascos de seguridad', 'und')] },
      { id: 'ep_manos', wid: 'seguridad', name: 'Manos y cuerpo', short: 'Manos y cuerpo', icon: '🧤', unit: 'pares', suggest: [S('Guantes de nitrilo', 'pares'), S('Guantes térmicos (cuarto frío)', 'pares'), S('Delantales impermeables', 'und'), S('Chaquetas para el cuarto frío', 'und')] },
      { id: 'ep_pies', wid: 'seguridad', name: 'Espalda, pies y alturas', short: 'Espalda y pies', icon: '🥾', unit: 'und', suggest: [S('Fajas lumbares', 'und'), S('Botas de caucho antideslizantes', 'pares'), S('Arnés de seguridad', 'und'), S('Botiquín (repuestos)', 'und')] }
    ]
  },
  {
    id: 'empaque', name: 'Sacos, empaque y producto', icon: '📦', style: 'estantes', color: '#ffb74d', slot: 'estante',
    text: 'Sacos que llegan, empaque, cintillos y producto listo.',
    drawers: [
      { id: 'em_cafe', wid: 'materia_prima', name: 'Café recibido', short: 'Café', icon: '🎒', unit: 'sacos', suggest: [S('Sacos de cereza por procesar', 'sacos'), S('Sacos de café pergamino seco', 'sacos')] },
      { id: 'em_insumos', wid: 'materia_prima', name: 'Empaque y cintillos', short: 'Empaque', icon: '🏷️', unit: 'und', suggest: [S('Cintillos amarillos', 'und'), S('Cintillos rojos', 'und'), S('Cintillos azules', 'und'), S('Sacos de fique vacíos', 'und'), S('Bolsas herméticas (GrainPro)', 'und'), S('Etiquetas', 'rollos')] },
      { id: 'em_pt', wid: 'producto_terminado', name: 'Producto terminado', short: 'Terminado', icon: '📦', unit: 'cajas', suggest: [S('Cajas café tostado', 'cajas'), S('Cajas café verde', 'cajas')] }
    ]
  }
];

export const DRAWERS = PLACES.flatMap((p) => p.drawers.map((d) => ({ ...d, place: p.id })));
export const placeById = Object.fromEntries(PLACES.map((p) => [p.id, p]));
export const drawerById = Object.fromEntries(DRAWERS.map((d) => [d.id, d]));

/** Primera gaveta de cada almacén (para abrir «el almacén de reactivos» y caer en su lugar). */
export const drawerOfWarehouse = (wid) => DRAWERS.find((d) => d.wid === wid) || null;

const CLEANING = /hipoclorito|\bcloro\b|amonio|detergente|\bjabon|desinfectante|desengras|limpiador|escoba|trapeador|recogedor|haragan|cepillo|papel toalla|bolsas de basura|esponja/;

/** Gaveta que le corresponde a un ítem por su nombre y el almacén donde está guardado. */
export function guessDrawer(name, wid) {
  const n = norm(name);
  const has = (rx) => rx.test(n);
  if (wid === 'limpieza') return 'bo_limpieza';
  if (['reactivos', 'herramientas'].includes(wid) && has(CLEANING)) return 'bo_limpieza';
  switch (wid) {
    case 'seguridad':
      if (has(/casco|gafa|lente|tapaboca|mascarilla|respirador|auditiv|tapon|cofia|gorro|careta/)) return 'ep_cabeza';
      if (has(/bota|zapato|arnes|linea de vida|faja|lumbar|botiquin/)) return 'ep_pies';
      return 'ep_manos';
    case 'herramientas':
      return 'bo_herramientas';
    case 'laboratorio':
      if (has(/tostador|molino|catacion|\btaza|cuchara/)) return 'of_catacion';
      if (has(/falcon|vaso|\btubo|pipeta|probeta|prensa|zaranda|filtro|frasco|jeringa|gotero|bolsa|toalla|etiqueta/)) return 'of_muestreo';
      return 'of_medicion';
    case 'reactivos':
      return 'of_reactivos';
    case 'muestras':
      return 'of_muestras';
    case 'cuarto_frio':
      return has(/canasta/) ? 'cf_canastas' : 'cf_otros';
    case 'materia_prima':
      return has(/vaci|bolsa|grainpro|hermetic|cintillo|etiqueta/) ? 'em_insumos' : 'em_cafe';
    case 'producto_terminado':
      return has(/vaci|carton/) ? 'em_insumos' : 'em_pt';
    case 'bodega':
      if (has(CLEANING)) return 'bo_limpieza';
      if (has(/pintura|sellador|solvente|thinner|barniz|cilindro de gas/)) return 'bo_pinturas';
      if (has(/canasta|bidon|barril|estiba|balde|recipiente/)) return 'bo_canastas';
      if (has(/hidrolavadora|escalera|chiller|enfriador|tanque|bomba|ventilador|lavavajilla|calentador|equipo/)) return 'bo_equipos';
      return 'bo_repuestos';
    default:
      return 'bo_repuestos';
  }
}

// Qué lugar y qué gaveta abre cada objeto de la planta 3D
const BY_TYPE = {
  meson_lab: ['oficina', 'of_medicion'],
  nicho_lab: ['oficina', 'of_reactivos'],
  laboratorio: ['oficina', 'of_medicion'],
  almacen_reactivos: ['oficina', 'of_reactivos'],
  cuarto_frio: ['cuarto_frio', 'cf_canastas'],
  almacen_epp: ['epp', 'ep_cabeza'],
  perchero_epp: ['epp', 'ep_manos'],
  almacen_herramientas: ['bodega', 'bo_herramientas'],
  estanteria_alambre: ['bodega', 'bo_repuestos'],
  estacion_limpieza: ['bodega', 'bo_limpieza'],
  balde_trapeador: ['bodega', 'bo_limpieza'],
  hidrolavadora: ['bodega', 'bo_equipos'],
  escalera: ['bodega', 'bo_equipos'],
  chiller: ['bodega', 'bo_equipos'],
  pinturas: ['bodega', 'bo_pinturas'],
  bidones: ['bodega', 'bo_canastas'],
  almacen_mp: ['empaque', 'em_cafe'],
  almacen_pt: ['empaque', 'em_pt'],
  sacos_pila: ['empaque', 'em_insumos'],
  cintillos: ['empaque', 'em_insumos']
};
const BY_ROLE = {
  bod_mesa1: ['bodega', 'bo_herramientas'],
  bod_mesa2: ['bodega', 'bo_herramientas'],
  bod_repisa_pinturas: ['bodega', 'bo_pinturas'],
  bod_canastas: ['bodega', 'bo_canastas'],
  bod_repisa1: ['bodega', 'bo_canastas'],
  bod_repisa2: ['bodega', 'bo_canastas'],
  bod_barriles: ['bodega', 'bo_canastas']
};

/** { place, drawer } que se abre desde un objeto de la planta, o null si no guarda inventario. */
export function storageOf(o) {
  if (!o) return null;
  const hit = BY_ROLE[o.role] || BY_TYPE[o.type];
  return hit ? { place: hit[0], drawer: hit[1] } : null;
}

// Punto de la planta que representa cada lugar (para su rótulo y para «ir a…»), por orden de preferencia
const ANCHORS = {
  oficina: ['meson_lab', 'nicho_lab', 'laboratorio', 'almacen_reactivos'],
  bodega: ['estanteria_alambre', 'almacen_herramientas'],
  cuarto_frio: ['cuarto_frio'],
  epp: ['perchero_epp', 'almacen_epp'],
  empaque: ['almacen_pt', 'almacen_mp', 'sacos_pila', 'cintillos']
};
export function placeAnchor(placeId, objects = []) {
  for (const type of ANCHORS[placeId] || []) {
    const o = objects.find((x) => x.type === type);
    if (o) return o;
  }
  return null;
}

// Lugares que se pueden abrir (gavetas) o a los que se puede caminar
const PLACE_WORDS = [
  ['oficina', 'of_reactivos', /\b(reactivos?|soluciones)\b/],
  ['oficina', 'of_medicion', /\b(oficina|gavetas?|equipos de medicion|laboratorio)\b/],
  ['bodega', 'bo_herramientas', /\bherramientas?\b/],
  ['bodega', 'bo_limpieza', /\b(productos? de (limpieza|aseo)|limpieza)\b/],
  ['bodega', null, /\bbodega\b/],
  ['cuarto_frio', 'cf_canastas', /\b(cuarto frio|camara fria)\b/],
  ['epp', null, /\b(epp|proteccion personal)\b/]
];
export const placeInText = (t) => {
  const p = PLACE_WORDS.find(([, , rx]) => rx.test(t));
  return p ? { place: p[0], drawer: p[1] } : null;
};
