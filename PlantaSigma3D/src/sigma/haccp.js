// Puntos Críticos de Control (PCC, metodología HACCP) y Puntos de Control (PC) típicos de
// una planta de beneficio, trilla, tostión y empaque de café. Solo se activan los que
// corresponden a etapas/equipos presentes en la planta. Incluye valores de AMEF (S, O, D)
// para el análisis de riesgo del nivel Black Belt.

import { zoneOf } from '../core/catalog.js';

export const PCC_LIBRARY = [
  {
    id: 'pcc_recepcion', zone: 'recepcion', kind: 'PC', title: 'Recepción de café',
    hazard: 'Café con humedad alta, moho (riesgo de ocratoxina A), materias extrañas o mezcla de lotes.',
    limit: 'Pergamino seco: humedad 10–12 %. Cereza: ≥ 90 % madura, sin olor a moho ni fermento. Lote identificado.',
    monitoring: 'Medidor de humedad y prueba de olor/visual a cada lote; pesaje en báscula.',
    frequency: 'Cada lote recibido', responsible: 'Recepcionista / control de calidad',
    corrective: 'Segregar el lote, re-secar o rechazar; registrar proveedor y causa.',
    verification: 'Revisión semanal de registros y calibración mensual del medidor de humedad.',
    record: 'Formato de recepción (lote, proveedor, kg, humedad, defectos)', S: 7, O: 5, D: 4
  },
  {
    id: 'pcc_fermentacion', zone: 'fermentacion', kind: 'PCC', title: 'Control de fermentación',
    hazard: 'Sobrefermentación (defecto vinagre/fermento) y crecimiento microbiano no deseado.',
    limit: 'pH final 4,0–4,5; temperatura de la masa ≤ 25 °C; tiempo según protocolo (12–36 h).',
    monitoring: 'pH, °Brix y temperatura de cada tanque.',
    frequency: 'Cada 4 horas', responsible: 'Operario de fermentación',
    corrective: 'Lavar inmediatamente al alcanzar el pH objetivo; si se excede, separar como lote de menor calidad.',
    verification: 'Catación del lote y revisión de curvas de pH.',
    record: 'Bitácora de fermentación por tanque', S: 8, O: 5, D: 4
  },
  {
    id: 'pcc_lavado', zone: 'lavado', kind: 'PC', title: 'Agua de lavado',
    hazard: 'Contaminación microbiológica o química por agua no potable.',
    limit: 'Agua potable; cloro residual libre 0,3–2,0 mg/L.',
    monitoring: 'Medición de cloro residual y pH del agua.',
    frequency: 'Diario', responsible: 'Operario de lavado',
    corrective: 'Suspender el lavado y usar agua tratada; re-lavar el lote afectado.',
    verification: 'Análisis de laboratorio del agua (trimestral).',
    record: 'Registro de calidad del agua', S: 6, O: 3, D: 4
  },
  {
    id: 'pcc_secado', zone: 'secado', kind: 'PCC', title: 'Secado del café',
    hazard: 'Formación de ocratoxina A por secado lento/incompleto; granos sobresecados o quemados.',
    limit: 'Humedad final 10–12 %; aire de secado mecánico ≤ 50 °C; inicio del secado < 24 h tras el lavado.',
    monitoring: 'Humedad del grano y temperatura del aire en cada secadora/marquesina.',
    frequency: 'Cada 2 horas', responsible: 'Operario de secado',
    corrective: 'Ajustar temperatura o tiempo; re-secar hasta 10–12 %; segregar lotes con defectos.',
    verification: 'Verificación del medidor de humedad contra método de estufa (mensual).',
    record: 'Curva de secado por lote', S: 9, O: 4, D: 3
  },
  {
    id: 'pcc_almacen_mp', zone: 'almacen_mp', kind: 'PCC', title: 'Almacenamiento de pergamino',
    hazard: 'Re-humectación, plagas, moho y absorción de olores.',
    limit: 'Humedad relativa 60–70 %; temperatura < 25 °C; estibas a ≥ 15 cm del piso y ≥ 30 cm de muros; sin químicos cerca.',
    monitoring: 'Termohigrómetro y revisión visual de plagas.',
    frequency: 'Diario', responsible: 'Bodeguero',
    corrective: 'Ventilar/deshumidificar, reubicar estibas, activar control de plagas.',
    verification: 'Auditoría mensual de bodega.',
    record: 'Registro de condiciones de bodega', S: 7, O: 4, D: 5
  },
  {
    id: 'pcc_trilla', zone: 'trilla', kind: 'PC', title: 'Trilla y materias extrañas',
    hazard: 'Piedras, metales u otros cuerpos extraños en el café verde.',
    limit: '0 cuerpos extraños por lote.',
    monitoring: 'Imán/separador y revisión de muestra.',
    frequency: 'Cada lote', responsible: 'Operario de trilla',
    corrective: 'Re-procesar el lote por el separador; revisar el equipo.',
    verification: 'Inspección semanal del imán y del equipo.',
    record: 'Registro de trilla', S: 7, O: 3, D: 4
  },
  {
    id: 'pcc_clasificacion', zone: 'clasificacion', kind: 'PC', title: 'Clasificación y defectos',
    hazard: 'Granos defectuosos (negros, vinagres, brocados) fuera de especificación.',
    limit: 'Según especificación del cliente (p. ej. ≤ 5 defectos por 350 g para especial).',
    monitoring: 'Análisis físico de muestra (malla, defectos).',
    frequency: 'Cada lote', responsible: 'Control de calidad',
    corrective: 'Re-seleccionar; ajustar zaranda/mesa densimétrica.',
    verification: 'Catación y análisis físico del laboratorio.',
    record: 'Análisis físico por lote', S: 6, O: 5, D: 3
  },
  {
    id: 'pcc_tostion', zone: 'tostion', kind: 'PCC', title: 'Tostión',
    hazard: 'Sobretueste o tostión incompleta; riesgo de incendio en la tostadora.',
    limit: 'Temperatura final del grano según perfil (≈ 200–230 °C); enfriamiento < 4 min.',
    monitoring: 'Sonda de temperatura y registro de perfil de tueste.',
    frequency: 'Cada bache', responsible: 'Tostador',
    corrective: 'Descartar/reclasificar el bache; revisar quemador y extractor.',
    verification: 'Colorimetría y catación diaria.',
    record: 'Perfil de tueste por bache', S: 8, O: 3, D: 3
  },
  {
    id: 'pcc_empaque', zone: 'empaque', kind: 'PCC', title: 'Peso, sellado y trazabilidad',
    hazard: 'Cajas fuera de peso (20 kg), sellado deficiente o lote sin identificar.',
    limit: 'Peso 20 kg ± 0,2 kg; sellado hermético; etiqueta con lote y fecha.',
    monitoring: 'Báscula verificada en cada caja; inspección del sello.',
    frequency: 'Cada caja', responsible: 'Operario de empaque',
    corrective: 'Ajustar el peso, re-sellar o re-etiquetar; retener el lote.',
    verification: 'Calibración de la báscula con pesas patrón (semanal) y carta de control X̄-R.',
    record: 'Registro de pesos por caja', S: 6, O: 5, D: 3
  },
  {
    id: 'pcc_frio', zone: 'cuarto_frio', kind: 'PC', title: 'Cuarto frío',
    hazard: 'Pérdida de frescura o condensación por temperatura/humedad fuera de rango.',
    limit: 'Temperatura en el punto de ajuste ± 2 °C; HR 50–60 %.',
    monitoring: 'Termohigrómetro con registro continuo.',
    frequency: 'Continuo / revisión cada turno', responsible: 'Bodeguero',
    corrective: 'Revisar el equipo de frío; trasladar producto si la falla supera 2 h.',
    verification: 'Mantenimiento preventivo mensual del equipo.',
    record: 'Registro de temperatura del cuarto frío', S: 6, O: 3, D: 2
  },
  {
    id: 'pcc_despacho', zone: 'despacho', kind: 'PC', title: 'Despacho',
    hazard: 'Despacho de lote equivocado o en vehículo no apto (olores, humedad).',
    limit: 'Lote y cantidad = orden; vehículo limpio, seco y sin olores.',
    monitoring: 'Lista de chequeo de cargue.',
    frequency: 'Cada despacho', responsible: 'Jefe de bodega',
    corrective: 'Detener el cargue y corregir la orden/vehículo.',
    verification: 'Conciliación de inventario semanal.',
    record: 'Remisión y lista de chequeo', S: 5, O: 3, D: 3
  }
];

/** PCC aplicables a la planta (según las zonas presentes). */
// PCC propios de la planta abierta (reemplazan a los de la biblioteca con el mismo id).
let plantPCC = {};
let plantOnly = false;
export function setPlantPCC(list, { only = false } = {}) {
  plantPCC = Object.fromEntries((list || []).map((p) => [p.id, p]));
  plantOnly = !!only && !!list?.length;
}

export function applicablePCC(objects) {
  const zones = new Set(objects.map(zoneOf));
  // empaque también aplica si hay producto terminado con cajas
  if (zones.has('almacen_pt')) zones.add('empaque');
  const lib = plantOnly ? [] : PCC_LIBRARY.map((p) => (plantPCC[p.id] ? { ...p, ...plantPCC[p.id] } : p));
  // puntos propios de la planta (los que no reemplazan a uno de la biblioteca, o todos si la planta
  // define su propio plan)
  const own = Object.values(plantPCC)
    .filter((p) => plantOnly || !PCC_LIBRARY.some((l) => l.id === p.id))
    .map((p) => ({ S: 5, O: 3, D: 3, ...(PCC_LIBRARY.find((l) => l.id === p.id) || {}), ...p }));
  return [...lib, ...own]
    .filter((p) => p.always || zones.has(p.zone))
    .sort((a, b) => (a.order ?? 99) - (b.order ?? 99))
    .map((p) => ({ ...p, rpn: p.S * p.O * p.D }));
}

/** Posición en la planta del marcador de un PCC (centroide de los equipos de su zona). */
export function pccAnchor(pcc, objects) {
  const objs = objects.filter((o) => zoneOf(o) === pcc.zone || (pcc.zone === 'empaque' && zoneOf(o) === 'almacen_pt'));
  if (!objs.length) return null;
  const main = objs.reduce((a, b) => (b.w * b.d * b.h > a.w * a.d * a.h ? b : a));
  return { x: main.x, z: main.z, y: main.h + 0.9, objectId: main.id };
}
