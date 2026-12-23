// Intérprete local de órdenes en español (funciona sin internet). Convierte frases como
// "coloca una fuente de agua de 1x1 m en recepción", "mueve la secadora 3 metros al este",
// "rota la despulpadora 90 grados", "entraron 5 sacos", "saca 2 cascos del almacén de
// seguridad", "muéstrame la planta green belt" o "usa 6 personas" en acciones.
// Si no entiende la frase y hay clave de API, la aplicación consulta a Claude.

import { norm, findTypeInText, findZoneInText, getType, TYPES } from '../core/catalog.js';
import { parseQuantity, wordsToNumbers, parseNumber } from '../prod/production.js';
import { findItem, findWarehouseInText, withoutLots } from '../prod/inventory.js';
import { parseStockText } from '../prod/stockText.js';
import { placeInText } from '../prod/places.js';
import { ORDER_RX, parseOrderText, orderQuantity, parseDateText, parseFincaText } from '../prod/orders.js';

const RX = {
  add: /\b(coloca|colocar|coloque|agrega|agregar|agregue|anade|anadir|pon|poner|ponga|instala|instalar|ubica|ubicar|crea|crear|construye|construir|me gustaria (colocar|poner|tener|agregar|instalar)|quiero (colocar|poner|agregar|instalar|un|una|que haya)|necesito (un|una|colocar|poner)|falta (un|una)|incluye|incluir)\b/,
  move: /\b(mueve|mover|mueva|desplaza|desplazar|corre|correr|traslada|trasladar|lleva|llevar|reubica|reubicar|acerca|acercar|aleja|alejar)\b/,
  rotate: /\b(rota|rotar|rote|gira|girar|gire|voltea|voltear|orienta|orientar|inclina|inclinar)\b/,
  del: /\b(elimina|eliminar|elimine|quita|quitar|quite|borra|borrar|borre|retira|retirar|remueve|remover|desecha|desechar)\b/,
  resize: /\b(cambia el tamano|redimensiona|agranda|agrandar|achica|achicar|amplia|ampliar|reduce el tamano|que mida|tamano de)\b/,
  invIn: /\b(agrega|agregar|anade|anadir|ingresa|ingresar|suma|sumar|repone|reponer|compre|compramos|llegaron|entraron|recibimos|recibi|abastece)\b/,
  invOut: /\b(saca|sacar|saque|retira|retirar|usa|usar|use|consume|consumir|consumimos|gaste|gastamos|resta|restar|descuenta|descontar|entrega|entregar|entregue|salieron|despacha|baja|dar de baja)\b/,
  query: /\b(cuant[oa]s?|hay|inventario|existencias|stock|que tenemos|disponible)\b/,
  recep: /\b(entraron|entro|llegaron|llego|recibi|recibimos|recibio|ingresaron|ingreso|recepcion de)\b/,
  envio: /\b(envie|enviamos|envio|enviar|mande|mandamos|mandar|pase|pasamos|a produccion|para produccion)\b/,
  prod: /\b(se produjeron|produjimos|producimos|se empacaron|empacamos|se procesaron|procesamos|salieron de produccion|terminamos)\b/,
  desp: /\b(despachamos|despache|se despacharon|vendimos|cargamos el camion)\b/,
  convert: /\b(cuant[oa]s? (latas|sacos|kilos|kg|cajas) (son|hay en|equivalen)|convierte|convertir|equivale|equivalen|a cuanto)\b/,
  staff: /\b(\d+)\s*(personas?|operari[oa]s?|trabajador(es|as)?|emplead[oa]s?|colaborador(es|as)?)\b/,
  walk: /\b(caminar|camina|recorrer|recorrido|primera persona|pasear|pasearme)\b/,
  top: /\b(vista superior|vista de planta|desde arriba|plano 2d|vista en planta)\b/,
  orbit: /\b(vista aerea|vista general|orbital|vista 3d)\b/,
  open: /\b(abre|abrir|entra|entrar|ver|muestra|mostrar|ir)\b.*\b(almacen|bodega|cuarto frio|inventario)\b/,
  here: /\b(aqui|aca|esta zona|este lugar|este punto|ahi|alli)\b/
};

const BELT_WORDS = [
  ['white', /\b(white|blanco|blanca)\b/],
  ['yellow', /\b(yellow|amarillo|amarilla)\b/],
  ['green', /\b(green|verde)\b/],
  ['black', /\b(black|negro|negra)\b/],
  ['base', /\b(planta actual|original|como esta|sin optimizar|planta real)\b/]
];

const DIRS = {
  izquierda: [-1, 0], oeste: [-1, 0], derecha: [1, 0], este: [1, 0],
  norte: [0, -1], arriba: [0, -1], adelante: [0, -1], fondo: [0, -1],
  sur: [0, 1], abajo: [0, 1], atras: [0, 1], frente: [0, 1]
};

/** Dimensiones: "de 3x2", "3 x 2,5 m", "3 por 2 metros", "de 2 metros de alto". */
export function parseDims(t) {
  const out = {};
  const m = t.match(/(\d+(?:[.,]\d+)?)\s*(?:m|mts|metros?)?\s*(?:x|×|por)\s*(\d+(?:[.,]\d+)?)(?:\s*(?:m|mts|metros?)?\s*(?:x|×|por)\s*(\d+(?:[.,]\d+)?))?/);
  if (m) {
    out.w = parseNumber(m[1]);
    out.d = parseNumber(m[2]);
    if (m[3]) out.h = parseNumber(m[3]);
  }
  const hh = t.match(/(\d+(?:[.,]\d+)?)\s*(?:m|metros?)?\s*de\s*(alto|altura)|(?:alto|altura)\s*(?:de)?\s*(\d+(?:[.,]\d+)?)/);
  if (hh) out.h = parseNumber(hh[1] || hh[3]);
  const side = t.match(/(\d+(?:[.,]\d+)?)\s*(?:m|metros?)\s*(?:de lado|cuadrad[oa]s?)/);
  if (side && !out.w) out.w = out.d = parseNumber(side[1]);
  const m2 = t.match(/(\d+(?:[.,]\d+)?)\s*(?:m2|metros cuadrados)/);
  if (m2 && !out.w) out.w = out.d = Math.sqrt(parseNumber(m2[1]));
  return out;
}

/** Busca un objeto existente mencionado en el texto (por nombre o por tipo). */
export function findObjectInText(t, objects, selectedId = null) {
  const nt = norm(t);
  if (/\b(este|esta|esto|eso|ese|esa|seleccionad[oa])\b/.test(nt) && selectedId) {
    const sel = objects.find((o) => o.id === selectedId);
    if (sel) return sel;
  }
  // nombre exacto ("despulpadora 2")
  let best = null;
  let bestLen = 0;
  for (const o of objects) {
    const n = norm(o.name);
    if (n.length > 3 && nt.includes(n) && n.length > bestLen) {
      best = o;
      bestLen = n.length;
    }
  }
  if (best) return best;
  const type = findTypeInText(nt);
  if (type) {
    const same = objects.filter((o) => o.type === type.id);
    const num = nt.match(new RegExp(`${norm(type.kw[0])}\\w*\\s*(\\d+)`));
    if (num) {
      const k = parseInt(num[1], 10);
      const byName = same.find((o) => norm(o.name).endsWith(` ${k}`));
      if (byName) return byName;
      if (same[k - 1]) return same[k - 1];
    }
    if (selectedId && same.some((o) => o.id === selectedId)) return same.find((o) => o.id === selectedId);
    return same[0] || null;
  }
  return null;
}

function parseLocation(t, objects, selectedId) {
  const loc = {};
  const xy = t.match(/\b(?:posicion|coordenadas?|en)\s*\(?\s*x?\s*=?\s*(\d+(?:[.,]\d+)?)\s*[,;y]\s*z?\s*=?\s*(\d+(?:[.,]\d+)?)\s*\)?/);
  if (xy) {
    loc.x = parseNumber(xy[1]);
    loc.z = parseNumber(xy[2]);
  }
  const near = t.match(/\b(?:junto a|junto al|al lado de|al lado del|cerca de|cerca del|frente a|frente al|detras de|detras del|enseguida de)\s+(?:la |el |los |las )?(.+?)(?:\s+(?:de|con)\s+\d|$|,|\.)/);
  if (near) {
    const target = findObjectInText(near[1], objects, selectedId);
    if (target) loc.near = target.id;
  }
  const zone = findZoneInText(t.replace(/fuente de agua|almacen de seguridad|almacen de herramientas/g, ''));
  if (zone && !loc.near) loc.zone = zone;
  if (RX.here.test(t)) loc.here = true;
  for (const [w, [dx, dz]] of Object.entries(DIRS)) if (new RegExp(`\\b(al|a la|hacia el|hacia la|en el|en la)\\s+${w}\\b`).test(t) && /\bde la (planta|nave|bodega)\b/.test(t)) loc.side = [dx, dz];
  return loc;
}

/**
 * Interpreta una frase. ctx = { objects, selectedId, inventory }.
 * Devuelve { actions: [...], understood: boolean }.
 */
export function parseCommand(text, ctx) {
  const t = wordsToNumbers(text);
  const actions = [];
  const objects = ctx.objects || [];

  // Belts
  if (/\b(belt|cinturon|cinta|nivel)\b/.test(t) || /\b(optimiza|optimizar|mejora la planta|reordena)\b/.test(t)) {
    for (const [id, rx] of BELT_WORDS) if (rx.test(t)) return { understood: true, actions: [{ action: 'apply_belt', belt: id }] };
    if (/\b(optimiza|optimizar|mejora la planta|reordena)\b/.test(t)) return { understood: true, actions: [{ action: 'apply_belt', belt: 'black' }] };
  }
  if (BELT_WORDS[4][1].test(t) && /\b(muestra|ver|vuelve|regresa|volver)\b/.test(t)) return { understood: true, actions: [{ action: 'apply_belt', belt: 'base' }] };

  // Ir caminando a un lugar: «llévame a la oficina», «vamos al cuarto frío»
  if (/\b(llevame|vamos|camina|caminar|caminemos)\b/.test(t) && /\b(a|al|hasta)\b/.test(t)) {
    const pl = placeInText(t);
    if (pl) return { understood: true, actions: [{ action: 'go_to', place: pl.place }] };
  }

  // Navegación
  if (RX.walk.test(t)) return { understood: true, actions: [{ action: 'navigate', mode: 'walk' }] };
  if (RX.top.test(t)) return { understood: true, actions: [{ action: 'navigate', mode: 'top' }] };
  if (RX.orbit.test(t)) return { understood: true, actions: [{ action: 'navigate', mode: 'orbit' }] };

  // Personal
  const st = t.match(RX.staff);
  if (st && /\b(con|usa|usar|pon|poner|asigna|asignar|trabajan|tenemos|hay|simula|simular|anima|animar)\b/.test(t) && !findItem(ctx.inventory || { warehouses: {} }, t)) return { understood: true, actions: [{ action: 'set_staff', staff: parseInt(st[1], 10) }] };

  // Inventario con motivo: «se dañó…», «compramos…», «botamos…», «quedan…», canastas del cuarto frío
  const stock = parseStockText(text, ctx.inventory);
  if (stock) return { understood: true, actions: [stock] };

  const qty = parseQuantity(t);
  const coffeeUnit = qty && ['saco', 'lata', 'kg', 'arroba', 'carga', 'ton', 'caja', 'lb'].includes(qty.unit);

  // Canastas: «¿cuántas canastas son 80 latas?», «¿cuántas canastas necesito mañana?»
  if (/\bcanastas?\b/.test(t) && /\b(cuant[oa]s?|necesit[a-z]*|prepar[a-z]*|usar[a-z]*|usan|usaria[a-z]*|salen|saldr[a-z]*|alcanz[a-z]*)\b/.test(t)) {
    const oq = orderQuantity(text);
    if (oq) return { understood: true, actions: [{ action: 'crates_for', qty: oq.qty, unit: oq.unit }] };
    const day = parseDateText(text);
    if (day || /\b(necesit[a-z]*|prepar[a-z]*|usar[a-z]*|usaria[a-z]*|alcanz[a-z]*)\b/.test(t)) return { understood: true, actions: [{ action: 'orders_query', date: day || null }] };
  }

  // Latas solicitadas (lo que se espera recibir): «esperamos 20 latas de X el miércoles»
  if (ORDER_RX.test(t) && !RX.recep.test(t)) {
    const o = parseOrderText(text);
    if (o) return { understood: true, actions: [{ action: 'production_order', ...o }] };
  }

  // Conversión
  if (RX.convert.test(t) && qty) return { understood: true, actions: [{ action: 'convert', qty: qty.qty, unit: qty.unit }] };

  // Producción (café)
  if (qty && coffeeUnit && /\b(cafe|sacos?|latas?|kg|kilos?|kilogramos?|cajas?|arrobas?|cargas?|toneladas?)\b/.test(t)) {
    const invHit = ctx.inventory ? findItem(withoutLots(ctx.inventory), t) : null;
    const strongItem = invHit && !/\b(cafe|sacos? de cafe|latas?)\b/.test(t) && !['saco', 'lata', 'kg'].includes(qty.unit);
    if (RX.envio.test(t)) return { understood: true, actions: [{ action: 'production_register', kind: 'envio', qty: qty.qty, unit: qty.unit }] };
    if (RX.prod.test(t)) return { understood: true, actions: [{ action: 'production_register', kind: 'produccion', qty: qty.qty, unit: qty.unit }] };
    if (RX.desp.test(t)) return { understood: true, actions: [{ action: 'production_register', kind: 'despacho', qty: qty.qty, unit: qty.unit }] };
    if (!strongItem && RX.recep.test(t)) {
      const finca = parseFincaText(text);
      return { understood: true, actions: [{ action: 'production_register', kind: 'recepcion', qty: qty.qty, unit: qty.unit, ...(finca ? { finca } : {}) }] };
    }
  }

  // Abrir almacén
  const wh = findWarehouseInText(t);
  if (RX.open.test(t) && wh && !RX.invIn.test(t) && !RX.invOut.test(t)) return { understood: true, actions: [{ action: 'open_warehouse', warehouse: wh }] };

  // Abrir gavetas: «abre las gavetas de la oficina», «muéstrame los reactivos»
  if (/\b(abre|abrir|entra|entrar|ver|veamos|muestra|muestrame|mostrar|revisar|revisa)\b/.test(t) && !qty) {
    const pl = placeInText(t);
    if (pl) return { understood: true, actions: [{ action: 'open_place', ...pl }] };
  }

  // Inventario
  if (ctx.inventory) {
    const hit = findItem(withoutLots(ctx.inventory), t, wh);
    if (hit) {
      const n = qty ? qty.qty : 1;
      if (RX.invOut.test(t) && qty) return { understood: true, actions: [{ action: 'inventory_adjust', warehouse: hit.warehouseId, item: hit.item.id, qty: -n }] };
      if (RX.invIn.test(t) && qty) return { understood: true, actions: [{ action: 'inventory_adjust', warehouse: hit.warehouseId, item: hit.item.id, qty: n }] };
      if (RX.query.test(t)) return { understood: true, actions: [{ action: 'inventory_query', warehouse: hit.warehouseId, item: hit.item.id }] };
    } else if (wh && RX.query.test(t)) return { understood: true, actions: [{ action: 'inventory_query', warehouse: wh, item: null }] };
  }

  // Edición de la planta
  const nt = norm(t);
  if (RX.rotate.test(nt)) {
    const target = findObjectInText(nt, objects, ctx.selectedId);
    if (target) {
      const ang = nt.match(/(-?\d+(?:[.,]\d+)?)\s*(?:grados|°|º)/);
      let angle = ang ? parseNumber(ang[1]) : 90;
      if (/\b(izquierda|antihorario|contrario)\b/.test(nt)) angle = -angle;
      const axis = /\b(inclina|inclinar|de lado|eje x|hacia adelante)\b/.test(nt) ? 'x' : /\beje z\b/.test(nt) ? 'z' : 'y';
      actions.push({ action: 'rotate', target: target.id, angle, axis });
      return { understood: true, actions };
    }
  }
  if (RX.move.test(nt)) {
    const target = findObjectInText(nt.replace(/\b(junto a|al lado de|cerca de).*/, ''), objects, ctx.selectedId);
    if (target) {
      const dist = nt.match(/(\d+(?:[.,]\d+)?)\s*(?:m|mts|metros?)\b/);
      let dx = 0;
      let dz = 0;
      for (const [w, [ex, ez]] of Object.entries(DIRS)) {
        if (new RegExp(`\\b${w}\\b`).test(nt)) {
          const d = dist ? parseNumber(dist[1]) : 1;
          dx = ex * d;
          dz = ez * d;
        }
      }
      const loc = parseLocation(nt, objects.filter((o) => o.id !== target.id), ctx.selectedId);
      actions.push({ action: 'move', target: target.id, dx, dz, ...loc });
      return { understood: true, actions };
    }
  }
  if (RX.resize.test(nt) || (/\b(mida|medidas?)\b/.test(nt) && findObjectInText(nt, objects, ctx.selectedId))) {
    const target = findObjectInText(nt, objects, ctx.selectedId);
    const dims = parseDims(nt);
    if (target && (dims.w || dims.h)) {
      actions.push({ action: 'resize', target: target.id, ...dims });
      return { understood: true, actions };
    }
  }
  if (RX.del.test(nt) && !RX.invOut.test(nt.replace(/\bretira|retirar\b/g, ''))) {
    const target = findObjectInText(nt, objects, ctx.selectedId);
    if (target) {
      actions.push({ action: 'delete', target: target.id });
      return { understood: true, actions };
    }
  }
  if (RX.add.test(nt) || /\b(me gustaria|quiero|necesito)\b/.test(nt)) {
    const type = findTypeInText(nt);
    if (type) {
      const cnt = nt.match(new RegExp(`(\\d+)\\s+(?:${type.kw.map((k) => norm(k).split(' ')[0]).join('|')})`));
      const count = cnt ? Math.min(20, parseInt(cnt[1], 10)) : 1;
      const dims = parseDims(nt);
      const loc = parseLocation(nt, objects, ctx.selectedId);
      const name = nt.match(/\b(?:llamad[oa]|nombre|que se llame)\s+["']?([a-z0-9ñ ]+?)["']?$/);
      actions.push({ action: 'add', type: type.id, count, ...dims, ...loc, name: name ? name[1] : null, fixed: !!(loc.here || loc.x != null || loc.near || loc.zone) });
      return { understood: true, actions };
    }
  }
  return { understood: false, actions: [] };
}

/** Contexto compacto del proyecto para enviarlo a Claude. */
export function commandContext(project, inventory, production) {
  return {
    planta: { ancho_m: project.site.width, profundidad_m: project.site.depth },
    objetos: project.base.objects.map((o) => ({ nombre: o.name, tipo: o.type, x: +o.x.toFixed(1), z: +o.z.toFixed(1), w: o.w, d: o.d })),
    tipos_disponibles: TYPES.map((t) => t.id),
    almacenes: inventory ? Object.fromEntries(Object.entries(inventory.warehouses).map(([k, v]) => [k, v.map((i) => `${i.name} (${i.qty} ${i.unit})`)])) : {},
    unidades: production?.units,
    latas_solicitadas_pendientes: (production?.orders || []).filter((o) => !o.received).map((o) => `${o.finca}: ${o.latas} latas el ${o.date}`)
  };
}

export function exampleCommands() {
  return [
    'Coloca una fuente de agua de 1x1 m en recepción',
    'En esta zona me gustaría colocar un baño de 3 x 2,5 metros',
    'Mueve la secadora 1 3 metros al este',
    'Rota la despulpadora 2 90 grados',
    'Entraron 5 sacos de café',
    'Esperamos 20 latas de Finca La Esperanza el miércoles a las 3:30 pm',
    '¿Cuántas canastas necesito mañana?',
    '¿Cuántas canastas son 80 latas?',
    'Envié 12 cajas a producción',
    '¿Cuántas latas son 400 kg?',
    'Compramos 2 frascos de buffer pH 7',
    'Se dañó el refractómetro',
    'Botamos 100 mL de KCl',
    'Quedan 3 escobas',
    'Metimos 14 canastas de Finca La Esperanza al cuarto frío',
    '¿Cuántas canastas hay en el cuarto frío?',
    'Abre las gavetas de la oficina',
    'Llévame a la bodega',
    'Saca 2 cascos del almacén de seguridad',
    '¿Cuántos guantes hay?',
    'Muéstrame la planta Green Belt',
    'Simula con 6 personas',
    'Quiero caminar por la planta',
    'Abre el cuarto frío'
  ];
}

export function typeLabel(id) {
  return getType(id).name;
}
