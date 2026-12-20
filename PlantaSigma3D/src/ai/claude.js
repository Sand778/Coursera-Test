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

const ACTION_SCHEMA = {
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
        required: ['action', 'type', 'count', 'target', 'name', 'zone', 'x', 'z', 'dx', 'dz', 'angle', 'axis', 'w', 'd', 'h', 'fixed', 'qty', 'unit', 'warehouse', 'item', 'kind', 'belt', 'staff', 'mode', 'text'],
        properties: {
          action: { type: 'string', enum: ['add', 'move', 'rotate', 'delete', 'resize', 'inventory_adjust', 'inventory_query', 'production_register', 'convert', 'set_staff', 'apply_belt', 'navigate', 'open_warehouse', 'answer'] },
          type: { enum: [...TYPE_IDS, null] },
          count: nnum,
          target: nstr,
          name: nstr,
          zone: { enum: [...ZONE_IDS, null] },
          x: nnum,
          z: nnum,
          dx: nnum,
          dz: nnum,
          angle: nnum,
          axis: { enum: ['x', 'y', 'z', null] },
          w: nnum,
          d: nnum,
          h: nnum,
          fixed: { anyOf: [{ type: 'boolean' }, { type: 'null' }] },
          qty: nnum,
          unit: { enum: ['saco', 'lata', 'kg', 'caja', 'arroba', 'carga', 'ton', 'g', 'lb', 'und', null] },
          warehouse: { enum: [...WAREHOUSES.map((w) => w.id), null] },
          item: nstr,
          kind: { enum: ['recepcion', 'envio', 'produccion', 'despacho', 'merma', null] },
          belt: { enum: ['base', 'white', 'yellow', 'green', 'black', null] },
          staff: nnum,
          mode: { enum: ['walk', 'orbit', 'top', null] },
          text: nstr
        }
      }
    }
  }
};

/** Interpreta una orden en lenguaje natural y devuelve acciones estructuradas. */
export async function interpretCommand(apiKey, { text, context, model }) {
  const client = makeClient(apiKey);
  const system = `Eres el asistente de una aplicación de modelado 3D y Six Sigma para una planta de café. Convierte la orden del usuario (español) en acciones.
Coordenadas en metros: x hacia el este, z hacia el sur, origen en la esquina noroeste. dx/dz son desplazamientos relativos (este = +dx, sur = +dz).
Conversión de café: 1 saco ≈ 2 latas; 1 lata ≈ 13,6 kg; cada caja = 20 kg (el usuario puede cambiarlo).
Si el usuario pide colocar algo en un lugar concreto, pon fixed=true para que las optimizaciones lo respeten.
"target" es el nombre de un objeto existente. Rellena con null todo campo que no aplique. Responde en "reply" con una frase breve en español.`;
  const content = [{ type: 'text', text: `Estado actual (JSON):\n${JSON.stringify(context)}\n\nOrden del usuario: "${text}"` }];
  return structured(client, { model, effort: 'low', system, content, schema: ACTION_SCHEMA, maxTokens: 8000 });
}

/** Verifica que la clave funcione con una solicitud mínima. */
export async function testKey(apiKey, model) {
  const client = makeClient(apiKey);
  const r = await client.messages.create({ model: model || DEFAULT_MODEL, max_tokens: 64, output_config: { effort: 'low' }, messages: [{ role: 'user', content: 'Responde solo: OK' }] });
  return r.content.filter((b) => b.type === 'text').map((b) => b.text).join('');
}

/** Redimensiona una imagen (File/Blob) a JPEG base64 de lado máximo maxSide. */
export async function fileToImagePayload(file, maxSide = 1568, quality = 0.85) {
  const bmp = await createImageBitmap(file);
  const scale = Math.min(1, maxSide / Math.max(bmp.width, bmp.height));
  const w = Math.round(bmp.width * scale);
  const h = Math.round(bmp.height * scale);
  const c = document.createElement('canvas');
  c.width = w;
  c.height = h;
  c.getContext('2d').drawImage(bmp, 0, 0, w, h);
  const dataUrl = c.toDataURL('image/jpeg', quality);
  return { mediaType: 'image/jpeg', data: dataUrl.split(',')[1], dataUrl, width: w, height: h, bitmap: bmp, label: file.name || '' };
}
