// Medidas, energía diaria y objetivos nutricionales.

export const LB = 0.45359237;

export const OBJETIVOS = {
  pecho: { n: 'Trabajar pecho', f: 1, areas: ['empuje'], m: ['pecho'] },
  brazos: { n: 'Brazos y hombros', f: 1, areas: ['empuje'], m: ['triceps', 'hombros', 'biceps'] },
  espalda: { n: 'Espalda y postura', f: 1, areas: ['tiron'], m: ['espalda', 'lumbar'] },
  piernas: { n: 'Piernas y glúteos', f: 1, areas: ['piernas'], m: ['cuadriceps', 'gluteos', 'isquios'] },
  abdomen: { n: 'Abdomen firme', f: 0.8, c: 0.2, areas: ['abdomen'], m: ['abdomen', 'oblicuos'] },
  grasa: { n: 'Reducir grasa abdominal', c: 0.8, f: 0.5 },
  peso: { n: 'Bajar de peso', c: 0.8, f: 0.5 },
  fuerza: { n: 'Aumentar fuerza', f: 1.2 },
  musculo: { n: 'Ganar músculo', f: 1.2 },
  resistencia: { n: 'Más resistencia', c: 1.2 },
  elasticidad: { n: 'Más elasticidad', e: 1.1 },
};

export const tiene = (p, ...o) => o.some((x) => p.objetivos.includes(x));

export const imc = (p) => p.pesoKg / (p.alturaCm / 100) ** 2;
export function rangoImc(v) {
  if (v < 18.5) return 'por debajo del rango habitual';
  if (v < 25) return 'en el rango habitual';
  if (v < 30) return 'por encima del rango habitual';
  return 'bastante por encima del rango habitual';
}
// Relación cintura-altura. NICE recomienda mantenerla por debajo de 0.5.
export const ica = (p) => (p.cinturaCm ? p.cinturaCm / p.alturaCm : null);
export const pesoRango = (p) => [18.5, 24.9].map((k) => k * (p.alturaCm / 100) ** 2);

// Tasa metabólica basal, Mifflin-St Jeor.
export const tmb = (p) => 10 * p.pesoKg + 6.25 * p.alturaCm - 5 * p.edad + ({ hombre: 5, mujer: -161 }[p.sexo] ?? -78);

export const minutosSemana = (p) => p.dias.length * ((p.turno !== 'tarde' ? p.minManana : 0) + (p.turno !== 'manana' ? p.minTarde : 0));

export function gastoDiario(p) {
  const min = minutosSemana(p);
  const f = 1.35 + Math.min(0.35, (min / 420) * 0.35);
  return tmb(p) * f;
}

export const sinSaltos = (p) => p.limites.includes('saltos') || p.limites.includes('rodillas') || p.alerta || p.edad >= 60 || imc(p) >= 32;

export function nutricion(p) {
  const v = imc(p), gasto = gastoDiario(p), base = tmb(p);
  const bajar = tiene(p, 'grasa', 'peso'), subir = tiene(p, 'musculo', 'fuerza'), res = tiene(p, 'resistencia');
  let k = 1, nota = '';
  if (p.edad < 18) nota = 'Eres menor de edad: no calculamos déficit de calorías. Consulta con tu familia y un profesional antes de cambiar tu dieta.';
  else if (p.alerta) nota = 'Marcaste una condición de salud o embarazo: mostramos calorías de mantenimiento. Ajusta tu dieta con un profesional.';
  else if (v < 18.5) { k = 1.1; nota = bajar ? 'Tu peso ya es bajo para tu altura, así que no recomendamos bajar más. El plan busca que ganes masa de forma saludable.' : 'Tu peso es bajo para tu altura: el plan incluye algo más de energía.'; }
  else if (bajar) {
    k = subir ? 0.88 : 0.82;
    if (v < 21) { k = 0.94; nota = 'Tu peso ya es saludable: usamos un recorte pequeño y más proteína para cuidar el músculo.'; }
  } else if (tiene(p, 'musculo')) k = 1.1; else if (subir) k = 1.05;
  let kcal = Math.max(gasto * k, gasto - 600);
  if (k < 1) kcal = Math.max(kcal, base, p.sexo === 'mujer' ? 1200 : 1400);
  kcal = Math.round(kcal / 10) * 10;
  // Con IMC alto la proteína se calcula sobre un peso de referencia, no sobre el total.
  const ref = v > 27 ? 25 * (p.alturaCm / 100) ** 2 + 0.25 * (p.pesoKg - 25 * (p.alturaCm / 100) ** 2) : p.pesoKg;
  const gkg = p.alerta || p.edad < 18 ? 1.2 : bajar ? 1.8 : subir || p.objetivos.some((o) => OBJETIVOS[o].f === 1) ? 1.6 : res ? 1.4 : 1.2;
  const prot = Math.round(Math.min(ref * gkg, (kcal * 0.32) / 4));
  const grasa = Math.round((kcal * (res && !bajar ? 0.26 : 0.29)) / 9);
  const carb = Math.round((kcal - prot * 4 - grasa * 9) / 4);
  return {
    kcal, prot, grasa, carb, fibra: Math.round((kcal / 1000) * 14), agua: Math.round(Math.min(3.7, Math.max(1.6, p.pesoKg * 0.033)) * 10) / 10,
    gasto: Math.round(gasto / 10) * 10, dif: Math.round((kcal - gasto) / 10) * 10 || 0, gkg, nota, bajar: bajar && k < 1, subir: k > 1,
  };
}

// ---- formato ----
export const num = (x, d = 0) => Number(x).toLocaleString('es-419', { minimumFractionDigits: d, maximumFractionDigits: d, useGrouping: true });
export const peso = (kg, p, d = 1) => (p?.uPeso === 'lb' ? `${num(kg / LB, d)} lb` : `${num(kg, d)} kg`);
export const altura = (c, p) => (p?.uAltura === 'm' ? `${num(c / 100, 2)} m` : `${num(c)} cm`);
export const reloj = (s) => { s = Math.max(0, Math.round(s)); const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = String(s % 60).padStart(2, '0'); return h ? `${h}:${String(m).padStart(2, '0')}:${x}` : `${m}:${x}`; };
// Fecha local, nunca UTC.
export const fechaISO = (d = new Date()) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
export const deISO = (s) => { const [a, m, d] = s.split('-').map(Number); return new Date(a, m - 1, d, 12); };
export const masDias = (s, n) => { const d = deISO(s); d.setDate(d.getDate() + n); return fechaISO(d); };
export const DIAS = ['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado'];
export const MESES = ['ene', 'feb', 'mar', 'abr', 'may', 'jun', 'jul', 'ago', 'sep', 'oct', 'nov', 'dic'];
export const fechaCorta = (s) => { const d = deISO(s); return `${d.getDate()} ${MESES[d.getMonth()]}`; };
