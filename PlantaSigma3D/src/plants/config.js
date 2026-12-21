// Aplica la configuración propia de la planta abierta: orden y nombres de las etapas del flujo y
// puntos de control (PCC) adaptados a su proceso. Plantas sin configuración usan los estándar.
import { applyStageOrder } from '../core/catalog.js';
import { setPlantPCC } from '../sigma/haccp.js';

export function applyPlantConfig(site) {
  applyStageOrder(site?.stageOrder || null, { names: site?.stageNames || null, only: !!site?.stageOnly });
  setPlantPCC(site?.pcc || null, { only: !!site?.pccOnly });
}
