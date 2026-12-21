// Botón «Descargar plan de PCC y PC en Word»: arma el documento con el plan propio de la planta
// (o con los PCC/PC que detecta la app) y lo guarda o comparte.
import { toast } from './dom.js';
import { saveBlob } from './saveFile.js';
import { plantDef } from '../plants/plantTools.js';
import { buildHaccpDoc, genericPlan, haccpFileName } from '../prod/haccpDoc.js';

export async function exportHaccpWord(ctl) {
  const t = toast('Preparando el documento Word…', 'info', { timeout: 20000 });
  try {
    const D = await import('docx');
    const def = plantDef(ctl.project);
    const plan = def?.haccp || genericPlan(ctl.analytics.pcc, ctl.project.name);
    const doc = buildHaccpDoc(D, {
      plan,
      plantName: ctl.project.name,
      objects: ctl.current().objects,
      kgH: ctl.analytics?.throughput || 0,
      crew: ctl.project.site?.crew || null
    });
    const blob = await D.Packer.toBlob(doc);
    t.remove();
    const how = await saveBlob(ctl, haccpFileName(ctl.project.name), blob, 'application/vnd.openxmlformats-officedocument.wordprocessingml.document');
    toast(how === 'share' ? 'Documento listo: elija dónde guardarlo o con qué abrirlo.' : 'Documento Word descargado.', 'ok');
  } catch (e) {
    t.remove();
    toast(`No se pudo generar el Word: ${e.message}`, 'err', { timeout: 8000 });
  }
}
