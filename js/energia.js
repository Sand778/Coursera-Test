// Gasto de energía. Todas las cifras son estimaciones de población, no mediciones.

// kcal brutas a partir de MET.
export const kcalMet = (met, kg, seg) => (met * 3.5 * kg / 200) * (seg / 60);

// Ajuste de coste por pendiente (Minetti et al., 2002), usado solo cuesta abajo y como proporción.
const poli = (c, i) => c.reduce((s, k) => s * i + k, 0);
const CW = [280.5, -58.7, -76.8, 51.9, 19.6, 2.5], CR = [155.4, -30.4, -43.3, 46.3, 19.5, 3.6];
const bajada = (c, i) => poli(c, Math.max(-0.35, i)) / poli(c, 0);

export const ACTIVIDADES = {
  caminar: { n: 'Caminar', pasos: true, max: 3.2, zancada: 0.414, meta: [3, 5], ruido: 0.42 },
  correr: { n: 'Correr', pasos: true, max: 9, zancada: 0.6, meta: [3, 5], ruido: 1.05 },
  ciclismo: { n: 'Ciclismo', pasos: false, max: 24, meta: [10, 20], ruido: 2.1 },
  senderismo: { n: 'Senderismo', pasos: true, max: 3.2, zancada: 0.4, meta: [5, 8], ruido: 0.42 },
  patinar: { n: 'Patinar', pasos: false, max: 14, meta: [5, 10], ruido: 1.4 },
};

// MET según actividad, velocidad (m/s) y pendiente (fracción, 0.05 = 5 %).
export function metSalida(act, v, i = 0, kg = 70) {
  if (v < 0.3) return 1.3;
  const m = v * 60; i = Math.max(-0.35, Math.min(0.35, i));
  if (act === 'caminar' || act === 'senderismo' || act === 'correr') {
    // Ecuaciones ACSM: caminar 0.1·v + 1.8·v·i + 3.5 ; correr 0.2·v + 0.9·v·i + 3.5 (ml/kg/min)
    const corre = act === 'correr' && v > 1.8;
    const [h, up, c] = corre ? [0.2, 0.9, CR] : [0.1, 1.8, CW];
    const mov = i >= 0 ? h * m + up * m * i : h * m * bajada(c, i);
    return (mov + 3.5) / 3.5 * (act === 'senderismo' ? 1.15 : 1);
  }
  if (act === 'ciclismo') {
    // Potencia: rodadura + pendiente + aire. Bici de 13 kg, postura erguida, 21 % de eficiencia.
    const M = kg + 13, W = Math.max(0, (0.008 * M * 9.81 * v + M * 9.81 * i * v + 0.5 * 1.2 * 0.5 * v ** 3) / 0.95);
    return Math.min(16, 1.5 + (W / 0.21) / (kg * 1.163));
  }
  // Patinar: aproximación lineal, algo mayor cuesta arriba.
  return Math.max(2, Math.min(14, 1.5 + v * 1.55 + Math.max(0, i) * 60));
}

export const kcalTramo = (act, kg, seg, v, i) => kcalMet(metSalida(act, v, i, kg), kg, seg);

// Longitud de zancada (un paso) en metros según altura, actividad y velocidad.
export function zancada(act, alturaCm, v = 0) {
  const h = alturaCm / 100;
  if (act === 'correr') return Math.max(0.42, Math.min(0.85, 0.3 + 0.1 * v)) * h;
  const base = ACTIVIDADES[act]?.zancada ?? 0.41;
  return (v > 0.4 ? Math.max(0.3, Math.min(0.5, base + (v - 1.35) * 0.09)) : base) * h;
}

export function ritmoTexto(act, v) {
  const k = v * 3.6;
  if (k < 1) return 'Sin movimiento';
  const t = {
    caminar: [[3.5, 'Paseo suave'], [5, 'Ritmo moderado'], [6.4, 'Ritmo vivo'], [99, 'Marcha rápida']],
    senderismo: [[2.5, 'Paso tranquilo'], [4, 'Buen paso'], [99, 'Paso fuerte']],
    correr: [[6.5, 'Caminata'], [8.5, 'Trote suave'], [11, 'Carrera moderada'], [14, 'Carrera rápida'], [99, 'Sprint']],
    ciclismo: [[15, 'Pedaleo suave'], [20, 'Ritmo moderado'], [26, 'Ritmo fuerte'], [99, 'Muy rápido']],
    patinar: [[12, 'Paseo'], [18, 'Ritmo moderado'], [99, 'Rápido']],
  }[act];
  return t.find(([x]) => k < x)[1];
}
