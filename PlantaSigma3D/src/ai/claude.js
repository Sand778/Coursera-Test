// Integración con Claude (API de Anthropic) para:
//  1) analizar fotos/planos de la planta y devolver un layout 3D estructurado,
//  2) identificar un equipo a partir de una foto,
//  3) interpretar órdenes en lenguaje natural cuando el intérprete local no las entiende.
// La clave de API la escribe el usuario en Ajustes y se guarda solo en este dispositivo.

import Anthropic from '@anthropic-ai/sdk';
import { betaJSONSchemaOutputFormat } from '@anthropic-ai/sdk/helpers/beta/json-schema';
import { TYPES, ALL_ZONES } from '../core/catalog.js';
import { WAREHOUSES } from '../prod/inventory.js';

export const DEFAULT_MODEL = 'claude-opus-5-5';
const FALLBACK_BETA = 'server-side-fallback-2026-07-01';

const TYPE_IDS = TYPES.map((t) => t.id);
const ZONE_IDS = ALL_ZONES.map((z) => z.id);
const num = { type: 'number' };
const nnum = { anyOf: [{ type: 'number' }, { type: 'null' }] };
const nstr = { anyOf: [{ type: 'string' }, { type: 'null' }] };

export function makeClient(apiKey) {
  return new Anthropic({ apiKey, dangerouslyAllowBrowser: true, maxRetries: 2, timeout: 240000 });
}

/** Llama a la API con salida estructurada; si el parámetro de respaldo no es aceptado, reintenta sin él. */
async function structured(client, { model, effort, system, content, schema, maxTokens = 16000 }) {
  const base = {
    model: model || DEFAULT_MODEL,
    max_tokens: maxTokens,
    system,
    output_config: { effort: effort || 'high', format: betaJSONSchemaOutputFormat(schema) },
    messages: [{ role: 'user', content }]
  };
  let msg;
  try {
    msg = await client.beta.messages.parse({ ...base, betas: [FALLBACK_BETA], fallbacks: 'default' });
  } catch (e) {
    if (e instanceof Anthropic.BadRequestError && /fallback/i.test(e.message || '')) msg = await client.beta.messages.parse(base);
    else throw e;
  }
  if (msg.stop_reason === 'refusal') throw new Error('Claude no pudo procesar esta solicitud (rechazo por políticas de uso).');
  if (msg.stop_reason === 'max_tokens') throw new Error('La respuesta de Claude fue demasiado larga; intente con menos imágenes.');
  if (!msg.parsed_output) throw new Error('Claude no devolvió un resultado válido.');
  return msg.parsed_output;
}

export function describeApiError(e) {
  if (e instanceof Anthropic.AuthenticationError) return 'La clave de API no es válida. Revísela en Ajustes.';
  if (e instanceof Anthropic.PermissionDeniedError) return 'La clave de API no tiene permiso para este modelo.';
  if (e instanceof Anthropic.NotFoundError) return 'Modelo no encontrado. Revise el modelo en Ajustes.';
  if (e instanceof Anthropic.RateLimitError) return 'Límite de uso alcanzado; espere un momento e intente de nuevo.';
  if (e instanceof Anthropic.APIConnectionError) return 'Sin conexión con la API de Claude. Verifique internet.';
  if (e instanceof Anthropic.APIError) return `Error de la API (${e.status}): ${e.message}`;
  return e?.message || String(e);
}

const LAYOUT_SCHEMA = {
  type: 'object',
  additionalProperties: false,
  required: ['site', 'objects', 'observations', 'wastes', 'processDescription'],
  properties: {
    site: {
      type: 'object',
      additionalProperties: false,
      required: ['width', 'depth', 'height'],
      properties: { width: num, depth: num, height: num }
    },
    objects: {
      type: 'array',
      items: {
        type: 'object',
        additionalProperties: false,
        required: ['type', 'name', 'x', 'z', 'w', 'd', 'h', 'rotY', 'zone', 'confidence', 'evidence'],
        properties: {
          type: { type: 'string', enum: TYPE_IDS },
          name: { type: 'string' },
          x: num,
          z: num,
          w: num,
          d: num,
          h: num,
          rotY: num,
          zone: { type: 'string', enum: ZONE_IDS },
          confidence: num,
          evidence: { type: 'string' }
        }
      }
    },
    observations: { type: 'array', items: { type: 'string' } },
    wastes: { type: 'array', items: { type: 'string' } },
    processDescription: { type: 'string' }
  }
};

const CATALOG_TEXT = TYPES.map((t) => `- ${t.id}: ${t.name} (≈ ${t.w}×${t.d}×${t.h} m, zona ${t.zone})`).join('\n');

const ANALYSIS_SYSTEM = `Eres un ingeniero industrial experto en plantas de beneficio, trilla, tostión y empaque de café y en Lean Six Sigma.
Recibes una o varias imágenes (planos, croquis o fotografías de áreas y procesos) de UNA planta y debes reconstruir su distribución en planta como datos para un modelo 3D.

Sistema de coordenadas (metros): origen en la esquina noroeste de la nave; x crece hacia el este (ancho), z crece hacia el sur (profundidad). Cada objeto se ubica por el centro de su huella (x, z), con w = medida a lo largo de x, d = a lo largo de z, h = alto, y rotY en grados (0, 90, 180 o 270 normalmente).

Reglas:
- Incluye SOLO lo que realmente se ve en las imágenes o lo que el usuario describe. No inventes equipos.
- Usa el tipo del catálogo que mejor corresponda; si es maquinaria desconocida usa "generico" con un nombre descriptivo.
- Estima medidas con referencias visibles (persona ≈ 1,7 m, puerta ≈ 2,1 m, saco ≈ 0,7 × 0,45 m, estiba ≈ 1,2 × 1,0 m). Si el plano tiene escala o cotas, úsalas.
- Si varias imágenes muestran áreas distintas, intégralas en una sola nave coherente respetando la secuencia del proceso que se observe.
- Respeta la ubicación relativa real (aunque sea desordenada): el objetivo es modelar la planta tal como está, no optimizarla.
- Evita que los objetos se superpongan y que salgan de la nave (site.width × site.depth).
- confidence: 0 a 1 según qué tan seguro estás del tipo y la posición. evidence: qué viste que lo justifica (breve).
- observations: hallazgos útiles (estado, orden, seguridad, BPM). wastes: desperdicios Lean visibles (TIMWOODS).
- processDescription: descripción breve del proceso observado, en español.

Catálogo de tipos:
${CATALOG_TEXT}`;

/** Analiza imágenes de la planta y devuelve { site, objects, observations, wastes, processDescription }. */
export async function analyzePlantImages(apiKey, { images, description = '', site = null, model, effort }) {
  const client = makeClient(apiKey);
  const content = [];
  images.forEach((img, i) => {
    content.push({ type: 'text', text: `Imagen ${i + 1}${img.label ? ` – ${img.label}` : ''}:` });
    content.push({ type: 'image', source: { type: 'base64', media_type: img.mediaType, data: img.data } });
  });
  const dims = site?.width ? `Dimensiones de la nave indicadas por el usuario: ${site.width} m de ancho (x) × ${site.depth} m de profundidad (z) × ${site.height || 6} m de alto. Úsalas.` : 'El usuario no indicó las dimensiones de la nave: estímalas a partir de las imágenes.';
  content.push({ type: 'text', text: `${dims}\nDescripción del usuario: ${description || '(ninguna)'}\nDevuelve la distribución de la planta.` });
  return structured(client, { model, effort: effort || 'high', system: ANALYSIS_SYSTEM, content, schema: LAYOUT_SCHEMA });
}

const UPDATE_SCHEMA = {
  type: 'object',
  additionalProperties: false,
  required: ['photos', 'updates', 'additions', 'removals', 'observations', 'summary'],
  properties: {
    photos: {
      type: 'array',
      items: {
        type: 'object',
        additionalProperties: false,
        required: ['index', 'title', 'area', 'x', 'z', 'yaw'],
        properties: { index: num, title: { type: 'string' }, area: { type: 'string' }, x: num, z: num, yaw: num }
      }
    },
    updates: {
      type: 'array',
      items: {
        type: 'object',
        additionalProperties: false,
        required: ['id', 'name', 'x', 'z', 'rotY', 'w', 'd', 'h', 'reason'],
        properties: { id: { type: 'string' }, name: nstr, x: nnum, z: nnum, rotY: nnum, w: nnum, d: nnum, h: nnum, reason: { type: 'string' } }
      }
    },
    additions: {
      type: 'array',
      items: {
        type: 'object',
        additionalProperties: false,
        required: ['type', 'name', 'x', 'z', 'rotY', 'w', 'd', 'h', 'confidence', 'evidence'],
        properties: { type: { type: 'string', enum: TYPE_IDS }, name: { type: 'string' }, x: num, z: num, rotY: num, w: num, d: num, h: num, confidence: num, evidence: { type: 'string' } }
      }
    },
    removals: {
      type: 'array',
      items: { type: 'object', additionalProperties: false, required: ['id', 'reason'], properties: { id: { type: 'string' }, reason: { type: 'string' } } }
    },
    observations: {
      type: 'array',
      items: {
        type: 'object',
        additionalProperties: false,
        required: ['title', 'action', 'category', 'belt'],
        properties: { title: { type: 'string' }, action: { type: 'string' }, category: { type: 'string' }, belt: { type: 'string', enum: ['white', 'yellow', 'green', 'black'] } }
      }
    },
    summary: { type: 'string' }
  }
};

const UPDATE_SYSTEM = `Eres un ingeniero industrial experto en plantas de café, BPM, seguridad industrial y Lean Six Sigma.
Ya existe un modelo 3D de una planta real (lista de recintos y objetos con sus coordenadas). El usuario envía FOTOS NUEVAS de esa misma planta para actualizar el modelo.

Coordenadas en metros: x crece de oeste a este, z de norte a sur; (x, z) es el centro de la huella; w = medida a lo largo de x, d = a lo largo de z, h = alto; rotY en grados. yaw de una foto: 0 = mirando al norte (−z), 90 = este (+x), 180 = sur, 270 = oeste.

Tareas:
1. photos: para cada foto, estima desde dónde se tomó (x, z, yaw), en qué recinto y un título corto.
2. updates: corrige posición, giro o medidas de objetos EXISTENTES (usa su id) solo si la foto lo muestra con claridad. Usa null en los campos que no cambian.
3. additions: agrega objetos que se ven en las fotos y NO están en el modelo (tipo del catálogo; "generico" si no hay uno adecuado). No dupliques objetos existentes.
4. removals: elimina un objeto solo si la foto muestra con claridad que ya no está en ese lugar.
5. observations: mejoras visibles (orden, BPM, SST, flujo) con la acción concreta y el nivel (white = 5S y seguridad básica, yellow = desperdicios y flujo, green = puntos de uso, control y BPM, black = cambios estructurales u optimización con datos).
6. summary: resumen breve en español de lo que cambió.
Sé conservador: es mejor no cambiar algo que cambiarlo sin evidencia. Mantén todo dentro de los recintos y sin superponer objetos.

Catálogo de tipos:
${CATALOG_TEXT}`;

/** Compara fotos nuevas con el modelo actual y propone cambios { photos, updates, additions, removals, observations, summary }. */
export async function updatePlantFromPhotos(apiKey, { images, site, objects, note = '', model, effort }) {
  const client = makeClient(apiKey);
  const rooms = (site.rooms || []).map((r) => `- ${r.name}: x ${r.x0}–${r.x1}, z ${r.z0}–${r.z1}`).join('\n');
  const objs = objects.map((o) => `- ${o.id} | ${o.type} | ${o.name} | x ${o.x.toFixed(2)} z ${o.z.toFixed(2)} | ${o.w}×${o.d}×${o.h} m | rotY ${Math.round(o.rotY || 0)}${o.fixed ? ' | fijo' : ''}`).join('\n');
  const content = [{ type: 'text', text: `Planta: ${site.width} m (x) × ${site.depth} m (z).\nRecintos:\n${rooms || '(sin recintos definidos)'}\n\nObjetos actuales:\n${objs}` }];
  images.forEach((img, i) => {
    content.push({ type: 'text', text: `Foto nueva ${i + 1}${img.label ? ` – ${img.label}` : ''}:` });
    content.push({ type: 'image', source: { type: 'base64', media_type: img.mediaType, data: img.data } });
  });
  content.push({ type: 'text', text: `Nota del usuario: ${note || '(ninguna)'}\nDevuelve los cambios propuestos.` });
  return structured(client, { model, effort: effort || 'high', system: UPDATE_SYSTEM, content, schema: UPDATE_SCHEMA, maxTokens: 20000 });
}

const ITEM_SCHEMA = {
  type: 'object',
  additionalProperties: false,
  required: ['type', 'name', 'w', 'd', 'h', 'color', 'notes'],
  properties: { type: { type: 'string', enum: TYPE_IDS }, name: { type: 'string' }, w: num, d: num, h: num, color: { type: 'string' }, notes: { type: 'string' } }
};

/** Identifica un equipo u objeto en una foto para agregarlo a la planta. */
export async function analyzeItemPhoto(apiKey, { image, hint = '', model }) {
  const client = makeClient(apiKey);
  const content = [
    { type: 'image', source: { type: 'base64', media_type: image.mediaType, data: image.data } },
    { type: 'text', text: `Identifica el objeto principal de la foto para agregarlo al modelo 3D de una planta de café. Indicación del usuario: ${hint || '(ninguna)'}. color = color dominante en hexadecimal (#rrggbb). Medidas en metros.` }
  ];
  return structured(client, { model, effort: 'medium', system: `Eres un ingeniero industrial. Clasifica el objeto en uno de estos tipos y estima sus medidas reales.\n${CATALOG_TEXT}`, content, schema: ITEM_SCHEMA, maxTokens: 4000 });
}

// Campos posibles de una acción y su tipo. Se piden como lista {campo, valor} porque la API limita
// los campos «texto o nulo» de un esquema (máximo 16): así una acción solo trae lo que necesita.
const ACTION_FIELDS = {
  type: 'id', count: 'num', target: 'str', name: 'str', zone: 'id', x: 'num', z: 'num', dx: 'num', dz: 'num', angle: 'num', axis: 'str', w: 'num', d: 'num', h: 'num',
  fixed: 'bool', qty: 'num', unit: 'str', warehouse: 'id', item: 'str', reason: 'str', place: 'str', kind: 'str', belt: 'str', staff: 'num', mode: 'str', text: 'str',
  finca: 'str', variety: 'str', date: 'str', time: 'str'
};
const ACTIONS = ['add', 'move', 'rotate', 'delete', 'resize', 'inventory_adjust', 'inventory_query', 'crates_in', 'crates_out', 'crates_query', 'low_query', 'production_register', 'production_order', 'orders_query', 'crates_for', 'convert', 'set_staff', 'apply_belt', 'navigate', 'go_to', 'open_place', 'open_warehouse', 'answer'];

export const ACTION_SCHEMA = {
  type: 'object',
  additionalProperties: false,
  required: ['actions', 'reply'],
  properties: {
    reply: { type: 'string' },
    actions: {
      type: 'array',
      items: {
        type: 'object',
        additionalProperties: false,
        required: ['action', 'fields'],
        properties: {
          action: { type: 'string', enum: ACTIONS },
          fields: {
            type: 'array',
            items: {
              type: 'object',
              additionalProperties: false,
              required: ['field', 'value'],
              properties: { field: { type: 'string', enum: Object.keys(ACTION_FIELDS) }, value: { type: 'string' } }
            }
          }
        }
      }
    }
  }
};

/** Convierte la lista {campo, valor} en una acción normal con números y sí/no de verdad. */
export function decodeAction({ action, fields = [] }) {
  const out = { action };
  for (const { field, value } of fields) {
    const kind = ACTION_FIELDS[field];
    const v = String(value ?? '').trim();
    if (!kind || v === '' || v === 'null') continue;
    if (kind === 'num') {
      const n = Number(v.replace(',', '.'));
      if (Number.isFinite(n)) out[field] = n;
    } else if (kind === 'bool') out[field] = /^(true|si|sí|1)$/i.test(v);
    else out[field] = v;
  }
  return out;
}

/** Interpreta una orden en lenguaje natural y devuelve acciones estructuradas. */
export async function interpretCommand(apiKey, { text, context, model }) {
  const client = makeClient(apiKey);
  const system = `Eres el asistente de una aplicación de modelado 3D y Six Sigma para una planta de café. Convierte la orden del usuario (español) en acciones.
Coordenadas en metros: x hacia el este, z hacia el sur, origen en la esquina noroeste. dx/dz son desplazamientos relativos (este = +dx, sur = +dz).
Conversión de café: 1 saco ≈ 2 latas; 1 lata ≈ 13,6 kg; cada caja = 20 kg (el usuario puede cambiarlo).
Si el usuario pide colocar algo en un lugar concreto, pon fixed=true para que las optimizaciones lo respeten.
Latas solicitadas a una finca (lo que se espera recibir): action=production_order con finca, variety, qty, unit, date (AAAA-MM-DD) y time (HH:MM, 24 h) si se dice. Llegada real de café: production_register con kind=recepcion (y finca si se dice). Canastas de 20 kg para una cantidad: crates_for con qty y unit. Canastas o latas esperadas para un día: orders_query con date.
Inventario: inventory_adjust con item (nombre del ítem), qty y reason: compra (se compró o llegó), uso, dano (se dañó), descarte (se botó o venció), reparado, conteo (qty = lo que hay en total). qty va positivo y en la unidad del ítem. Canastas de 20 kg del cuarto frío: crates_in y crates_out con qty y finca; crates_query para preguntar. low_query dice qué falta o qué hay que comprar (place opcional). open_place abre las gavetas de un lugar y go_to camina hasta él: place = oficina, bodega, cuarto_frio, epp o empaque.
Cada acción lleva en "fields" solo los campos que aplican, con el valor como texto (números con punto decimal; fixed = true o false).
type es uno de: ${TYPE_IDS.join(', ')}.
zone es uno de: ${ZONE_IDS.join(', ')}.
warehouse es uno de: ${WAREHOUSES.map((w) => w.id).join(', ')}.
axis: x, y o z. unit de café: saco, lata, kg, caja, arroba, carga, ton, g, lb o und. kind: recepcion, envio, produccion, despacho o merma. belt: base, white, yellow, green o black. mode: walk, orbit o top.
"target" es el nombre de un objeto existente. Responde en "reply" con una frase breve en español.`;
  const now = new Date();
  const hoy = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')} (${now.toLocaleDateString('es-CO', { weekday: 'long' })})`;
  const content = [{ type: 'text', text: `Hoy es ${hoy}.\nEstado actual (JSON):\n${JSON.stringify(context)}\n\nOrden del usuario: "${text}"` }];
  const res = await structured(client, { model, effort: 'low', system, content, schema: ACTION_SCHEMA, maxTokens: 8000 });
  return { reply: res.reply, actions: res.actions.map(decodeAction) };
}

/** Verifica que la clave funcione con una solicitud mínima. */
export async function testKey(apiKey, model) {
  const client = makeClient(apiKey);
  const r = await client.messages.create({ model: model || DEFAULT_MODEL, max_tokens: 64, output_config: { effort: 'low' }, messages: [{ role: 'user', content: 'Responde solo: OK' }] });
  return r.content.filter((b) => b.type === 'text').map((b) => b.text).join('');
}
