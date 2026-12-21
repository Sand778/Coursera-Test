// Genera el plan de PCC y PC de la planta Boquete en Word desde la línea de comandos:
//   node scripts/haccp-docx.mjs salida.docx
import { writeFileSync } from 'node:fs';
import * as D from 'docx';
import { builtinById, buildPlant } from '../src/plants/index.js';
import { applyPlantConfig } from '../src/plants/config.js';
import { staffingModel } from '../src/sigma/staffing.js';
import { buildHaccpDoc } from '../src/prod/haccpDoc.js';

const out = process.argv[2] || 'Plan_PCC_PC_Planta_Boquete.docx';
const def = builtinById.boquete;
applyPlantConfig(def.site);
const { site, objects } = buildPlant(def);
const staff = def.site.crew?.recommended || 4;
const kgH = staffingModel({ site, objects }, staff).throughputFor(staff);
const doc = buildHaccpDoc(D, { plan: def.haccp, plantName: 'Planta de beneficio de cereza – Boquete', objects, kgH, crew: def.site.crew });
writeFileSync(out, await D.Packer.toBuffer(doc));
console.log('ok', out, Math.round(kgH), 'kg/h');
