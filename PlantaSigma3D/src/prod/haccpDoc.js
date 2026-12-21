// Documento Word (.docx) del plan de PCC y PC de la planta: fichas paso a paso, programas
// prerrequisito, valores por validar y formatos de registro listos para imprimir.
// Recibe la librería `docx` como parámetro para funcionar igual en el navegador (import dinámico)
// y en Node (script de generación).

import { sampleFor } from './batches.js';
import { linePower } from './energy.js';

const LETTER = { width: 12240, height: 15840 };
const MARGIN = 1080; // 0,75 in
const CW = LETTER.width - 2 * MARGIN; // ancho útil vertical
const CWL = LETTER.height - 2 * MARGIN; // ancho útil horizontal
const FONT = 'Arial';
const RED = 'B71C1C';
const BLUE = '0D47A1';
const GREY = '5F6B73';

const f = (n, d = 1) => Number(n).toLocaleString('es-CO', { maximumFractionDigits: d });

/** Plan genérico a partir de los PCC/PC que la app detecta (para plantas sin plan propio). */
export function genericPlan(pccList, plantName) {
  const seen = {};
  const codeOf = (kind) => `${kind}-${(seen[kind] = (seen[kind] || 0) + 1)}`;
  return {
    title: 'Plan de Puntos Críticos de Control (PCC) y Puntos de Control (PC)',
    plant: plantName,
    version: '1.0',
    scope: 'Etapas de la planta en las que la aplicación detectó equipos (según el modelo 3D).',
    product: 'Café en la forma en que lo procesa la planta.',
    team: [{ role: 'Responsable de calidad', tasks: 'Aprueba el plan, revisa los registros y decide sobre los lotes con desviaciones.' }],
    flow: pccList.map((p) => ({ step: p.title, code: p.kind })),
    howToRead: ['PCC: etapa donde el control es indispensable para la inocuidad. PC: etapa que se controla por calidad o prevención.', 'Cada punto indica el peligro, el límite, cómo se monitorea, qué hacer si falla, cómo se verifica y dónde se registra.'],
    points: pccList.map((p, i) => ({
      code: codeOf(p.kind),
      kind: p.kind,
      title: p.title,
      stage: p.title,
      where: '',
      responsible: p.responsible,
      hazards: [{ type: 'Peligro', text: p.hazard }],
      why: p.kind === 'PCC' ? 'Etapa donde una falla no se corrige más adelante en la planta.' : 'Etapa que se controla por calidad o prevención.',
      criticalLimit: p.limit,
      operationalLimit: '',
      measure: [p.monitoring],
      equipment: [],
      frequency: p.frequency,
      before: [],
      steps: p.steps || [p.monitoring],
      corrective: [p.corrective],
      verification: [p.verification],
      record: { code: `R-${String(i + 1).padStart(2, '0')}`, name: p.record, columns: ['Fecha', 'Hora', 'Lote', 'Valor medido', 'Cumple (sí/no)', 'Acción', 'Firma'] }
    })),
    prerequisites: [],
    extraForms: [{ code: 'R-99', name: 'Desviaciones y acciones correctivas', columns: ['Fecha', 'Hora', 'PCC / PC', 'Qué pasó', 'Lote afectado', 'Acción', 'Responsable', 'Verificó'] }],
    validate: [],
    glossary: [],
    references: ['Codex Alimentarius, CXC 1-1969: Principios generales de higiene de los alimentos.']
  };
}

/**
 * Construye el documento. data = { plan, plantName, objects, kgH, crew, date }.
 * Devuelve un `Document` de la librería docx.
 */
export function buildHaccpDoc(D, data) {
  const { Document, Paragraph, TextRun, Table, TableRow, TableCell, WidthType, ShadingType, AlignmentType, HeadingLevel, LevelFormat, BorderStyle, PageBreak, PageOrientation, Footer, Header, PageNumber, TableLayoutType, LineRuleType } = D;
  const AUTO = LineRuleType?.AUTO || 'auto';
  const plan = data.plan;
  const date = data.date || new Date().toLocaleDateString('es-PA', { year: 'numeric', month: 'long', day: 'numeric' });
  let listInstance = 0;

  // ---------- ayudas ----------
  const runs = (text, base = {}) => {
    // **negrita** simple
    const parts = String(text ?? '').split('**');
    return parts.map((t, i) => new TextRun({ text: t, bold: base.bold || i % 2 === 1, color: base.color, size: base.size, italics: base.italics, font: FONT }));
  };
  const P = (text, opts = {}) => new Paragraph({ children: runs(text, opts), spacing: { after: opts.after ?? 120, before: opts.before ?? 0 }, alignment: opts.align, keepNext: opts.keepNext });
  const H1 = (text) => new Paragraph({ heading: HeadingLevel.HEADING_1, children: [new TextRun({ text, font: FONT })] });
  const H2 = (text) => new Paragraph({ heading: HeadingLevel.HEADING_2, children: [new TextRun({ text, font: FONT })] });
  const H3 = (text) => new Paragraph({ heading: HeadingLevel.HEADING_3, children: [new TextRun({ text, font: FONT })] });
  const bullets = (items) => (items || []).filter(Boolean).map((t) => new Paragraph({ numbering: { reference: 'bullets', level: 0 }, children: runs(t), spacing: { after: 60 } }));
  const numbered = (items) => {
    const inst = ++listInstance;
    return (items || []).filter(Boolean).map((t) => new Paragraph({ numbering: { reference: 'steps', level: 0, instance: inst }, children: runs(t), spacing: { after: 80 } }));
  };
  const callout = (label, text, color, fill) =>
    new Paragraph({
      children: [new TextRun({ text: `${label}  `, bold: true, color, font: FONT }), ...runs(text)],
      shading: { type: ShadingType.CLEAR, color: 'auto', fill },
      border: { left: { style: BorderStyle.SINGLE, size: 24, color, space: 8 } },
      spacing: { before: 80, after: 120 },
      indent: { left: 160, right: 80 }
    });
  const cell = (content, width, opts = {}) =>
    new TableCell({
      width: { size: width, type: WidthType.DXA },
      shading: opts.fill ? { type: ShadingType.CLEAR, color: 'auto', fill: opts.fill } : undefined,
      margins: { top: 60, bottom: 60, left: 100, right: 100 },
      children: (Array.isArray(content) ? content : [content]).map((c) => (c instanceof Paragraph ? c : new Paragraph({ children: runs(c, { bold: opts.bold, size: opts.size, color: opts.color }), spacing: { after: 0 } })))
    });
  const table = (header, rows, widths, { headFill = 'E8EEF2', size = 18 } = {}) => {
    const total = widths.reduce((a, b) => a + b, 0);
    return new Table({
      width: { size: total, type: WidthType.DXA },
      columnWidths: widths,
      layout: TableLayoutType.FIXED,
      rows: [
        ...(header ? [new TableRow({ tableHeader: true, children: header.map((hd, i) => cell(hd, widths[i], { bold: true, fill: headFill, size })) })] : []),
        ...rows.map((r) => new TableRow({ cantSplit: true, children: r.map((c, i) => cell(c ?? '', widths[i], { size })) }))
      ]
    });
  };
  const split = (total, parts) => {
    // reparte el ancho total en columnas proporcionales a `parts`
    const sum = parts.reduce((a, b) => a + b, 0);
    const w = parts.map((p) => Math.floor((total * p) / sum));
    w[w.length - 1] += total - w.reduce((a, b) => a + b, 0);
    return w;
  };
  const gap = () => new Paragraph({ children: [], spacing: { after: 120 } });
  const pageBreak = () => new Paragraph({ children: [new PageBreak()] });
  const kindColor = (k) => (k === 'PCC' ? RED : BLUE);
  const kindFill = (k) => (k === 'PCC' ? 'FDECEA' : 'E3F2FD');

  const points = [...plan.points].sort((a, b) => (a.order ?? 99) - (b.order ?? 99));
  const pccs = points.filter((p) => p.kind === 'PCC');
  const pcs = points.filter((p) => p.kind !== 'PCC');
  const forms = [...points.map((p) => p.record).filter(Boolean), ...(plan.extraForms || [])].sort((a, b) => a.code.localeCompare(b.code));

  // ---------- portada ----------
  const cover = [
    new Paragraph({ children: [], spacing: { before: 2400 } }),
    new Paragraph({ children: [new TextRun({ text: plan.title, bold: true, size: 48, font: FONT, color: '1A2B36' })], spacing: { after: 240, line: 300, lineRule: AUTO } }),
    new Paragraph({ children: [new TextRun({ text: data.plantName || plan.plant, size: 32, font: FONT, color: GREY })], spacing: { after: 480 } }),
    P(`**${pccs.length} PCC** (Puntos Críticos de Control) · **${pcs.length} PC** (Puntos de Control) · ${(plan.prerequisites || []).length} programas prerrequisito · ${forms.length} formatos de registro`),
    P(`Versión ${plan.version || '1.0'} · ${date}`, { color: GREY }),
    gap(),
    callout('Importante:', 'los valores marcados como PROPUESTO deben validarse con el comprador, el laboratorio y el proveedor de los equipos antes de usarse como límites definitivos (ver la sección «Valores por validar»). Este plan debe revisarlo y firmarlo el responsable de calidad de la planta.', 'E65100', 'FFF3E0'),
    gap(),
    table(null, [['Elaboró', ''], ['Revisó', ''], ['Aprobó (responsable de calidad)', ''], ['Fecha de aprobación', '']], split(CW, [1, 2]), { size: 20 }),
    pageBreak()
  ];

  // ---------- contenido (índice simple) ----------
  const toc = [
    H1('Contenido'),
    ...numbered(['Cómo usar este documento', 'Alcance, producto y equipo responsable', 'Diagrama de flujo con los puntos de control', 'Resumen de PCC y PC', ...points.map((p) => `${p.code} · ${p.title}`), 'Programas prerrequisito', 'Valores por validar', 'Datos de la planta usados en este plan', 'Glosario y referencias', 'Anexo: formatos de registro para imprimir']),
    pageBreak()
  ];

  // ---------- secciones generales ----------
  const intro = [
    H1('1. Cómo usar este documento'),
    ...bullets(plan.howToRead),
    P('Regla de oro: **si un PCC no cumple su límite crítico, se detiene la etapa, se corrige y se decide qué pasa con el producto afectado antes de seguir.** Todo se anota.', { before: 120 }),
    H1('2. Alcance, producto y equipo responsable'),
    H3('Alcance'),
    P(plan.scope),
    H3('Producto'),
    P(plan.product),
    ...(plan.units ? [H3('Unidades de la planta'), P(plan.units)] : []),
    H3('Equipo responsable'),
    table(['Rol', 'Qué hace en este plan'], (plan.team || []).map((t) => [t.role, t.tasks]), split(CW, [1, 2.4])),
    gap(),
    H1('3. Diagrama de flujo con los puntos de control'),
    P('La cereza sigue siempre este orden. Las etapas con código son puntos de control de este plan.'),
    table(['N.º', 'Etapa', 'Control'], (plan.flow || []).map((s, i) => [String(i + 1), s.step, s.code || '—']), split(CW, [0.5, 5, 1.2])),
    gap(),
    H1('4. Resumen de PCC y PC'),
    table(['Código', 'Punto', 'Límite crítico / de control', 'Frecuencia', 'Registro'], points.map((p) => [`**${p.code}**`, p.title, p.criticalLimit, p.frequency, `${p.record.code} ${p.record.name}`]), split(CW, [0.9, 2, 3.6, 1.8, 1.5]), { size: 16 }),
    pageBreak()
  ];

  // ---------- fichas ----------
  const fichas = [];
  points.forEach((p, i) => {
    fichas.push(
      H1(`${5 + i}. ${p.code} · ${p.title}`),
      new Paragraph({ children: [new TextRun({ text: p.kind === 'PCC' ? 'PUNTO CRÍTICO DE CONTROL (PCC)' : 'PUNTO DE CONTROL (PC)', bold: true, color: kindColor(p.kind), font: FONT, size: 22 })], spacing: { after: 160 } }),
      table(null, [['**Etapa**', p.stage], ['**Dónde**', p.where], ['**Responsable**', p.responsible], ['**Frecuencia**', p.frequency]].filter((r) => r[1]), split(CW, [1, 3.2]), { size: 20 }),
      H2('Qué peligros se controlan'),
      ...bullets(p.hazards.map((x) => `**${x.type}:** ${x.text}`)),
      H2(p.kind === 'PCC' ? '¿Por qué es un PCC?' : '¿Por qué es un PC?'),
      P(p.why),
      H2('Límites'),
      callout(p.kind === 'PCC' ? 'Límite crítico:' : 'Límite de control:', p.criticalLimit, kindColor(p.kind), kindFill(p.kind)),
      ...(p.operationalLimit ? [callout('Objetivo de trabajo:', p.operationalLimit, '2E7D32', 'E8F5E9')] : []),
      H2('Qué se mide'),
      ...bullets(p.measure),
      ...(p.equipment?.length ? [H2('Equipos y materiales'), ...bullets(p.equipment)] : []),
      ...(p.before?.length ? [H2('Antes de empezar'), ...numbered(p.before)] : []),
      H2('Paso a paso'),
      ...numbered(p.steps),
      H2('Qué hacer si no cumple (acción correctiva)'),
      ...numbered(p.corrective),
      H2('Verificación (cómo se comprueba que el control funciona)'),
      ...bullets(p.verification),
      ...(p.safety?.length ? [H2('Seguridad de las personas'), ...bullets(p.safety)] : []),
      H2('Registro'),
      P(`Formato **${p.record.code} – ${p.record.name}** (anexo). Se llena en el momento, con tinta, sin borrones; los errores se tachan con una línea y se firma.`),
      pageBreak()
    );
  });

  // ---------- prerrequisitos, validar, datos ----------
  let n = 5 + points.length;
  const prereq = [];
  if (plan.prerequisites?.length) {
    prereq.push(H1(`${n++}. Programas prerrequisito`), P('Son las condiciones básicas de higiene y operación que sostienen el plan. Sin ellos, los PCC no son suficientes.'));
    for (const r of plan.prerequisites) prereq.push(H2(`${r.code} · ${r.title}`), P(`**Objetivo:** ${r.goal}`), ...numbered(r.steps), P(`**Registro:** ${r.record}`, { color: GREY }));
    prereq.push(pageBreak());
  }
  if (plan.validate?.length) {
    prereq.push(H1(`${n++}. Valores por validar`), P('Estos valores son propuestas iniciales. Deben confirmarse con mediciones en la planta, con el comprador, el laboratorio o el fabricante del equipo, y actualizarse en este plan y en la aplicación.'), table(['Qué', 'Valor propuesto', 'Cómo validarlo'], plan.validate.map((v) => [v.what, v.proposed, v.how]), split(CW, [1.6, 1.4, 2.6])), gap());
  }
  // datos de la planta (equipos con placa, capacidad, personal, muestreo)
  const objs = data.objects || [];
  const equip = objs.filter((o) => o.specs);
  const pw = linePower(objs);
  const dataSec = [H1(`${n++}. Datos de la planta usados en este plan`)];
  if (equip.length) {
    dataSec.push(H3('Equipos de la línea (datos de placa)'), table(['Equipo', 'Modelo', 'Potencia', 'Alimentación', 'Capacidad de referencia'], equip.map((o) => [o.name, `${o.specs.maker ? o.specs.maker.replace(/ \(.*\)/, '') + ' ' : ''}${o.specs.model || ''}`, `${f(o.specs.powerKw)} kW`, `${o.specs.voltage} V · ${o.specs.hz} Hz · ${o.specs.phases === 1 ? '1 fase' : `${o.specs.phases} fases`}`, o.specs.capacityKgH ? `${f(o.specs.capacityKgH, 0)} kg/h` : 'no publicada']), split(CW, [2, 2, 1, 1.6, 1.4]), { size: 16 }), P(`Potencia instalada: **${f(pw.kw)} kW** a ${pw.voltage} V (≈ ${f(pw.amps, 0)}–${f(pw.ampsPF, 0)} A).`, { before: 80 }));
  }
  if (data.kgH) dataSec.push(P(`Capacidad de la línea calculada por la aplicación: **${f(data.kgH, 0)} kg/h** (≈ ${f(data.kgH / 20, 0)} canastas de 20 kg por hora) con el personal configurado.`));
  if (data.crew?.roles?.length) dataSec.push(H3('Personal'), ...bullets(data.crew.roles.map((r) => `**${r.name}:** ${r.text}`)));
  const s5 = sampleFor({ units: 5 });
  const s50 = sampleFor({ units: 50 });
  dataSec.push(H3('Muestreo de cereza para °Brix y pH (calculado por la aplicación)'), table(['Sacos del lote', 'Muestra total', 'Porciones', 'Jugo aproximado'], [['5', `${s5.total} g`, `${s5.increments} × ~${s5.perIncrement} g`, `~${f(s5.juiceMl, 0)} mL`], ['50', `${s50.total} g`, `${s50.increments} × ~${s50.perIncrement} g`, `~${f(s50.juiceMl, 0)} mL`]], split(CW, [1, 1, 1.4, 1.2])), P(s5.why, { color: GREY, before: 80 }));

  const tail = [];
  if (plan.glossary?.length) tail.push(H1(`${n++}. Glosario y referencias`), table(['Término', 'Significado'], plan.glossary, split(CW, [1, 3.4])), gap());
  if (plan.references?.length) tail.push(H3('Referencias'), ...bullets(plan.references));

  // ---------- anexo: formatos (horizontal) ----------
  const formSec = [H1('Anexo: formatos de registro para imprimir'), P('Imprima las hojas necesarias. Cada fila es un registro. Al final del día el responsable de calidad revisa y firma.')];
  forms.forEach((fm, i) => {
    const cols = fm.columns;
    const widths = split(CWL, cols.map((c) => (/(Firma|Acción|Observaciones|Qué pasó|Decisión|Causa)/.test(c) ? 1.5 : /^(Fecha|Hora)$/.test(c) ? 0.8 : 1)));
    formSec.push(
      ...(i ? [pageBreak()] : []),
      H2(`${fm.code} – ${fm.name}`),
      P(`Planta: ${data.plantName || plan.plant}          Mes / año: ____________          Hoja N.º ____`, { size: 18 }),
      table(cols, Array.from({ length: 14 }, () => cols.map(() => ' ')), widths, { size: 16 }),
      P('Revisó (responsable de calidad): ______________________   Fecha: ____________', { before: 160, size: 18 })
    );
  });

  // ---------- documento ----------
  const header = new Header({ children: [new Paragraph({ alignment: AlignmentType.RIGHT, children: [new TextRun({ text: `${data.plantName || plan.plant} · Plan de PCC y PC`, size: 16, color: GREY, font: FONT })] })] });
  const footer = new Footer({ children: [new Paragraph({ alignment: AlignmentType.CENTER, children: [new TextRun({ children: ['Página ', PageNumber.CURRENT, ' de ', PageNumber.TOTAL_PAGES], size: 16, color: GREY, font: FONT })] })] });
  const portrait = { page: { size: LETTER, margin: { top: MARGIN, bottom: MARGIN, left: MARGIN, right: MARGIN } } };
  const landscape = { page: { size: { ...LETTER, orientation: PageOrientation.LANDSCAPE }, margin: { top: MARGIN, bottom: MARGIN, left: MARGIN, right: MARGIN } } };

  return new Document({
    creator: 'PlantaSigma 3D',
    title: `${plan.title} – ${data.plantName || plan.plant}`,
    description: 'Plan HACCP: PCC, PC, programas prerrequisito y formatos de registro',
    styles: {
      default: { document: { run: { font: FONT, size: 22 }, paragraph: { spacing: { line: 276, lineRule: AUTO } } } },
      paragraphStyles: [
        { id: 'Heading1', name: 'Heading 1', basedOn: 'Normal', next: 'Normal', quickFormat: true, run: { font: FONT, size: 32, bold: true, color: '1A2B36' }, paragraph: { spacing: { before: 240, after: 160 }, keepNext: true, outlineLevel: 0 } },
        { id: 'Heading2', name: 'Heading 2', basedOn: 'Normal', next: 'Normal', quickFormat: true, run: { font: FONT, size: 26, bold: true, color: '00695C' }, paragraph: { spacing: { before: 200, after: 100 }, keepNext: true, outlineLevel: 1 } },
        { id: 'Heading3', name: 'Heading 3', basedOn: 'Normal', next: 'Normal', quickFormat: true, run: { font: FONT, size: 23, bold: true, color: '37474F' }, paragraph: { spacing: { before: 160, after: 80 }, keepNext: true, outlineLevel: 2 } }
      ]
    },
    numbering: {
      config: [
        { reference: 'bullets', levels: [{ level: 0, format: LevelFormat.BULLET, text: '•', alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: 540, hanging: 270 } } } }] },
        { reference: 'steps', levels: [{ level: 0, format: LevelFormat.DECIMAL, text: '%1.', alignment: AlignmentType.LEFT, style: { paragraph: { indent: { left: 540, hanging: 360 } } } }] }
      ]
    },
    sections: [
      { properties: portrait, children: cover },
      { properties: portrait, headers: { default: header }, footers: { default: footer }, children: [...toc, ...intro, ...fichas, ...prereq, ...dataSec, ...tail] },
      { properties: landscape, headers: { default: header }, footers: { default: footer }, children: formSec }
    ]
  });
}

/** Nombre de archivo sugerido. */
export function haccpFileName(plantName) {
  const clean = String(plantName || 'planta')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/[^\w]+/g, '_')
    .replace(/^_|_$/g, '');
  return `Plan_PCC_PC_${clean}.docx`;
}
