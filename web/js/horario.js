// Abierto o cerrado según la hora de Panamá, que nunca cambia de horario: siempre UTC−5.
const DIAS = ["lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"];

export function hora(min) {
  const h = Math.floor(min / 60), m = min % 60;
  const reloj = `${h % 12 || 12}${m ? `:${String(m).padStart(2, "0")}` : ""}`;
  // con espacios que no se cortan: «a. m.» nunca queda partido en dos líneas
  return `${reloj}\u00a0${h < 12 ? "a.\u00a0m." : "p.\u00a0m."}`;
}

export function apertura(horario, ahora = Date.now()) {
  if (horario?.length !== 7) return null;
  const d = new Date(ahora - 5 * 3_600_000);
  const dia = (d.getUTCDay() + 6) % 7;
  const min = d.getUTCHours() * 60 + d.getUTCMinutes();
  const hoy = horario[dia];
  if (hoy && min >= hoy[0] && min < hoy[1]) {
    const quedan = hoy[1] - min;
    return { abierto: true, texto: quedan <= 60 ? `Abierto · cierra en ${quedan} min` : `Abierto · cierra ${hora(hoy[1])}` };
  }
  if (hoy && min < hoy[0]) return { abierto: false, texto: `Cerrado · abre ${hora(hoy[0])}` };
  for (let i = 1; i <= 7; i++) {
    const h = horario[(dia + i) % 7];
    if (h) return { abierto: false, texto: `Cerrado · abre ${i === 1 ? "mañana" : DIAS[(dia + i) % 7]} ${hora(h[0])}` };
  }
  return { abierto: false, texto: "Cerrado" };
}

/** Junta los días seguidos con el mismo horario. */
export function semana(horario) {
  if (horario?.length !== 7) return [];
  const filas = [];
  for (let i = 0; i < 7; ) {
    let j = i;
    while (j < 6 && String(horario[j + 1]) === String(horario[i])) j++;
    const dias = i === j ? DIAS[i] : `${DIAS[i]} a ${DIAS[j]}`;
    const h = horario[i];
    filas.push([dias[0].toUpperCase() + dias.slice(1), h ? `${hora(h[0])} – ${hora(h[1])}` : "Cerrado"]);
    i = j + 1;
  }
  return filas;
}
