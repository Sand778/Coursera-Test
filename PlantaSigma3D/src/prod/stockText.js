// Órdenes de inventario por texto o voz con su motivo: «compramos 2 frascos de buffer 7»,
// «se dañó el refractómetro», «botamos 100 ml de KCl», «quedan 3 rollos de papel toalla»,
// «se acabó el detergente», «metimos 14 canastas de La Esperanza al cuarto frío».

import { norm } from '../core/catalog.js';
import { wordsToNumbers, parseNumber } from './production.js';
import { findItem, withoutLots } from './inventory.js';
import { convertUnit } from './stockLinks.js';
import { placeInText } from './places.js';

const RX = {
  falta: /\b(se (nos )?(acabo|acabaron|termino|terminaron)|ya no (hay|queda|quedan)|no (hay|queda|quedan) (mas )?)\b/,
  reparado: /\b(repar(e|o|amos|aron|ada|ado|adas|ados)|arregl(e|o|amos|aron|ada|ado))\b/,
  descarte: /\b(bot(e|o|amos|aron|ar|ado|ada)|tir(e|amos|aron)|desech(e|o|amos|aron|ar)|descart(e|o|amos|aron|ar)|se (vencio|vencieron|derramo|derramaron|perdio|perdieron))\b/,
  dano: /\b(se (nos )?(dano|danaron|rompio|rompieron|quebro|quebraron|averio|averiaron|partio|partieron)|(rompi|quebre|dane|rompimos|quebramos|danamos))\b/,
  compra: /\b(compr(e|o|amos|aron|ar)|adquirimos|llego|llegaron|trajeron|recibi|recibimos|repusimos|repuse|surtimos)\b/,
  uso: /\b(us(e|o|amos|aron)|se (uso|usaron|gasto|gastaron)|gast(e|amos|aron)|consumimos)\b/,
  conteo: /\b(quedan?|quedaron|conte|contamos|(solo|ahora) hay|en total hay|tenemos|hay)\b/
};
// palabras que por sí solas no identifican un ítem (podrían ser café)
const GENERIC = /^(cafe|sacos?|cajas?|latas?|canastas?|bolsas?|kilos?|kilogramos?|gramos?|litros?|mililitros?|agua|cuarto|frio|bodega|oficina|equipos?|muestras?|frascos?|paquetes?|rollos?|unidades|productos?|limpieza|verde|geisha|para|como|unos?|unas?|del?|las?|los|que|con|hay|quedan?)$/;

const UNITS = [
  [/^(ml|mililitros?|cc)\b/, 'mL'],
  [/^(l|lt|lts|litros?)\b/, 'L'],
  [/^(gal|galon|galones)\b/, 'gal'],
  [/^(mg|miligramos?)\b/, 'mg'],
  [/^(kg|kgs|kilos?|kilogramos?)\b/, 'kg'],
  [/^(g|gr|grs|gramos?)\b/, 'g'],
  [/^(lb|lbs|libras?)\b/, 'lb'],
  [/^(frascos?|botellas?|tarros?|envases?|garrafas?|pimpinas?|bidones|galones|bultos?|paquetes?|cajas?)\b/, 'envase']
];

/** Cantidad y unidad de una frase de inventario, sin confundir «pH 7», «70 %» o «buffer 4». */
export function stockQuantity(text) {
  const raw = String(text).replace(/\d+(?:[.,]\d+)?\s*%/g, ' ');
  const t = wordsToNumbers(raw)
    .replace(/\b(buffers?|bufers?)\s+(de\s+)?(ph\s+)?\d+(?:[.,]\d+)?/g, ' ')
    .replace(/\bph\s+(de\s+)?\d+(?:[.,]\d+)?/g, ' ')
    .replace(/\b(un|una)\s+(?=(frasco|botella|tarro|envase|garrafa|galon|litro|rollo|paquete|caja|par)\b)/g, '1 ');
  const m = t.match(/(?:^|[^a-z0-9.,])(\d+(?:[.,]\d+)?)\s*([a-z]*)/);
  if (!m) return null;
  const qty = parseNumber(m[1]);
  if (qty == null) return null;
  const u = UNITS.find(([rx]) => rx.test(m[2]));
  return { qty, unit: u ? u[1] : null };
}

/** Pasa la cantidad hablada a la unidad del ítem («2 frascos» → 1000 mL, «medio litro» → 500 mL). */
export function toItemUnit(q, it) {
  if (!q) return null;
  if (!q.unit) return q.qty;
  if (q.unit === 'envase') return it.pack?.size ? q.qty * it.pack.size : q.qty;
  const c = convertUnit(q.qty, q.unit, it.unit);
  return c == null ? q.qty : c;
}

/** ¿El texto nombra de verdad este ítem? (no solo «café», «sacos» o «canastas») */
export function namesItem(text, it) {
  const n = norm(it.name);
  if (/\b(ph|buffers?|bufers?)\s+(de\s+)?(ph\s+)?\d/.test(text) && /buffer/.test(n)) return true;
  return norm(text)
    .split(' ')
    .some((w) => w.length > 2 && !GENERIC.test(w) && n.split(' ').some((x) => x.startsWith(w.replace(/(es|s)$/, '')) && w.replace(/(es|s)$/, '').length > 2));
}

const fincaIn = (raw, tail) => {
  const m = String(raw).match(new RegExp(`canastas?\\s+(?:de|del)\\s+(?:la finca\\s+|finca\\s+)?(.+?)(?:\\s+(?:${tail}).*)?[.!]?$`, 'i'));
  const f = m?.[1]?.replace(/\s+(al|a la|en el|del|desde el)\s+cuarto.*$/i, '').trim();
  return f && !/^(20|veinte|caf[eé]|cuarto|fr[ií]o)/i.test(f) ? f : null;
};

/** Devuelve una acción de inventario ({ action, … }) o null si la frase no es de inventario. */
export function parseStockText(text, inventory) {
  if (!inventory) return null;
  const t = wordsToNumbers(text);
  const question = /[¿?]/.test(text) || /\bcuant[oa]s?\b/.test(t);

  // Lista de compras: «¿qué falta en la bodega?», «¿qué hay que comprar?», «¿qué se está acabando?»
  const where = placeInText(t);
  if (/\b((hay|tengo|tenemos) que|falta|faltan|toca|debo|debemos|necesito|necesitamos) (por )?(comprar|reponer|pedir)\b|\bse (nos )?(esta|estan) (acabando|terminando|agotando)\b|\bpor acabarse\b/.test(t) || (where && /\bque (cosas? )?(nos |me )?(falta|faltan|hace falta)\b/.test(t))) return { action: 'low_query', place: where?.place || null, drawer: where?.drawer || null };

  // Canastas con cereza: están en el cuarto frío, salvo que se diga que son vacías o de otro lugar
  const cold = /\b(cuarto frio|camara|al frio|en frio)\b/.test(t);
  const empty = /\b(vaci[ao]s?|limpi[ao]s?|suci[ao]s?|cosecher[ao]s?|bodega|rot[ao]s?|nuev[ao]s?)\b/.test(t);
  if (/\bcanastas?\b/.test(t) && (cold || !empty)) {
    if (question) return cold ? { action: 'crates_query' } : null;
    const q = stockQuantity(text);
    if (q) {
      if ((cold || fincaIn(text, 'al?|en el|para')) && /\b(met(i|imos|ieron)|entr(o|aron|amos)|guard(e|amos|aron)|pas(e|amos|aron)|llev(e|amos|aron)|coloc(amos|aron))\b/.test(t)) return { action: 'crates_in', qty: q.qty, finca: fincaIn(text, 'al?|en el|para') };
      if (/\b(sac(amos|aron|a|ar)|saque|sali(o|eron)|despach(e|amos|aron)|se fueron|carg(amos|aron))\b/.test(t)) return { action: 'crates_out', qty: q.qty, finca: fincaIn(text, 'del?|para|a') };
    }
  }
  if (question) return null;
  const hit = findItem(withoutLots(inventory), t);
  if (!hit || !namesItem(t, hit.item)) return null;
  // «llegaron 20 latas de Las Botas» es café de una finca, no un par de botas
  if (/\blatas?\b/.test(t) || (/\b(sacos?|bultos?)\b/.test(t) && !/\bsaco/.test(norm(hit.item.name)))) return null;
  const base = { action: 'inventory_adjust', warehouse: hit.warehouseId, item: hit.item.id };
  if (RX.falta.test(t)) return { ...base, reason: 'conteo', qty: 0 };
  const q = stockQuantity(text);
  const n = toItemUnit(q, hit.item);
  for (const reason of ['reparado', 'descarte', 'dano', 'compra', 'uso']) {
    if (!RX[reason].test(t)) continue;
    // «se dañó el refractómetro» = 1; para líquidos sin cantidad se pregunta cuánto
    if (n == null && hit.item.kind !== 'unidad') return { ...base, reason, qty: null };
    return { ...base, reason, qty: n ?? 1 };
  }
  if (RX.conteo.test(t) && n != null) return { ...base, reason: 'conteo', qty: n };
  return null;
}
