// Plan de PCC y PC: la lista que muestra la app y el documento Word que se genera.
import test from 'node:test';
import assert from 'node:assert/strict';
import { inflateRawSync } from 'node:zlib';
import * as D from 'docx';
import { buildPlant, builtinById } from '../src/plants/index.js';
import { applyPlantConfig } from '../src/plants/config.js';
import { applicablePCC } from '../src/sigma/haccp.js';
import { buildHaccpDoc, genericPlan, haccpFileName } from '../src/prod/haccpDoc.js';

const def = builtinById.boquete;
const reset = () => applyPlantConfig(null);

/** Texto de word/document.xml dentro del .docx (ZIP) sin dependencias extra. */
function documentXml(buf) {
  let i = 0;
  while ((i = buf.indexOf('PK\u0003\u0004', i, 'latin1')) >= 0) {
    const method = buf.readUInt16LE(i + 8);
    const size = buf.readUInt32LE(i + 18);
    const nameLen = buf.readUInt16LE(i + 26);
    const extra = buf.readUInt16LE(i + 28);
    const name = buf.toString('utf8', i + 30, i + 30 + nameLen);
    const start = i + 30 + nameLen + extra;
    if (name === 'word/document.xml') {
      const data = buf.subarray(start, start + size);
      return (method === 8 ? inflateRawSync(data) : data).toString('utf8');
    }
    i = start;
  }
  return '';
}

test('Boquete: la app muestra solo los 7 puntos del plan, en orden', () => {
  applyPlantConfig(def.site);
  const { objects } = buildPlant(def);
  const list = applicablePCC(objects);
  assert.deepEqual(
    list.map((p) => p.code),
    ['PC-1', 'PCC-1', 'PC-2', 'PC-3', 'PCC-2', 'PC-4', 'PC-5']
  );
  assert.equal(list.filter((p) => p.kind === 'PCC').length, 2);
  for (const p of list) {
    assert.ok(p.steps?.length >= 3, `${p.code} sin paso a paso`);
    assert.ok(p.limit && p.corrective && p.record, `${p.code} incompleto`);
    assert.ok(p.rpn > 0);
  }
  reset();
});

test('plantas sin plan propio siguen usando la biblioteca general', () => {
  reset();
  const { objects } = buildPlant(builtinById.boquete);
  const list = applicablePCC(objects);
  assert.ok(list.length > 0);
  assert.ok(list.every((p) => !String(p.code || '').startsWith('PC-4')));
});

test('el Word de Boquete trae todas las fichas, los prerrequisitos y los formatos', async () => {
  applyPlantConfig(def.site);
  const { objects } = buildPlant(def);
  const doc = buildHaccpDoc(D, { plan: def.haccp, plantName: 'Boquete', objects, kgH: 900, crew: def.site.crew });
  const xml = documentXml(await D.Packer.toBuffer(doc));
  for (const p of def.haccp.points) {
    assert.ok(xml.includes(p.code), `falta ${p.code}`);
    assert.ok(xml.includes(p.record.code), `falta el registro ${p.record.code}`);
  }
  for (const pr of def.haccp.prerequisites) assert.ok(xml.includes(pr.code), `falta ${pr.code}`);
  for (const code of ['R-08', 'R-09', 'R-10']) assert.ok(xml.includes(code), `falta ${code}`);
  assert.ok(xml.includes('PROPUESTO'));
  reset();
});

test('plan genérico: códigos por tipo y documento válido', async () => {
  const plan = genericPlan(
    [
      { kind: 'PCC', title: 'Lavado', hazard: 'h', limit: 'l', monitoring: 'm', frequency: 'f', responsible: 'r', corrective: 'c', verification: 'v', record: 'R' },
      { kind: 'PC', title: 'Pesaje', hazard: 'h', limit: 'l', monitoring: 'm', frequency: 'f', responsible: 'r', corrective: 'c', verification: 'v', record: 'R' },
      { kind: 'PCC', title: 'Frío', hazard: 'h', limit: 'l', monitoring: 'm', frequency: 'f', responsible: 'r', corrective: 'c', verification: 'v', record: 'R' }
    ],
    'Mi planta'
  );
  assert.deepEqual(plan.points.map((p) => p.code), ['PCC-1', 'PC-1', 'PCC-2']);
  const xml = documentXml(await D.Packer.toBuffer(buildHaccpDoc(D, { plan, plantName: 'Mi planta', objects: [] })));
  assert.ok(xml.includes('PCC-2') && xml.includes('R-99'));
  assert.equal(haccpFileName('Planta Boquete (modelo)'), 'Plan_PCC_PC_Planta_Boquete_modelo.docx');
});
