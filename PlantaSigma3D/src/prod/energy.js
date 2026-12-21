// Datos de placa de los equipos de la línea: potencia instalada, corriente aproximada y energía
// por hora, por canasta y por lote (finca) según la capacidad de la línea.

const f = (n, d = 1) => Number(n).toLocaleString('es-CO', { maximumFractionDigits: d });

/** Equipos con datos de placa (potencia) en la planta. */
export function lineEquipment(objects = []) {
  return objects.filter((o) => o.specs && o.specs.powerKw > 0);
}

/** Potencia instalada de la línea y corriente aproximada a la tensión de placa. */
export function linePower(objects = []) {
  const items = lineEquipment(objects).map((o) => ({ id: o.id, name: o.name, kw: o.specs.powerKw, model: o.specs.model, voltage: o.specs.voltage || 220, phases: o.specs.phases || 1, capacityKgH: o.specs.capacityKgH || null }));
  const kw = items.reduce((a, i) => a + i.kw, 0);
  const voltage = items[0]?.voltage || 220;
  const single = items.every((i) => i.phases === 1);
  // monofásico: I = P / V; con factor de potencia 0,8 (motores) la corriente sube un 25 %
  const div = single ? voltage : voltage * Math.sqrt(3);
  return { kw, items, voltage, single, amps: (kw * 1000) / div, ampsPF: (kw * 1000) / (div * 0.8) };
}

/** Tiempo de línea y energía para procesar `kg` a `kgPerHour` con `kw` instalados. */
export function batchEnergy(kg, kgPerHour, kw, price = 0, kgPerCrate = 20) {
  const hours = kgPerHour > 0 ? kg / kgPerHour : 0;
  const kwh = hours * kw;
  return {
    hours,
    kwh,
    kwhPerCrate: kgPerHour > 0 ? (kw * kgPerCrate) / kgPerHour : 0,
    kwhPerKg: kgPerHour > 0 ? kw / kgPerHour : 0,
    cost: price > 0 ? kwh * price : null,
    costPerCrate: price > 0 && kgPerHour > 0 ? ((kw * kgPerCrate) / kgPerHour) * price : null
  };
}

export function describeEnergy(e, power, kgPerHour, price = 0) {
  const t = e.hours >= 1 ? `${f(e.hours, 1)} h` : `${Math.round(e.hours * 60)} min`;
  return `Tiempo de línea ≈ ${t} a ${f(kgPerHour, 0)} kg/h · energía ≈ ${f(e.kwh, 1)} kWh (${f(power.kw, 1)} kW: ${power.items.map((i) => `${i.model} ${f(i.kw, 1)} kW`).join(' + ')})${e.cost != null ? ` · costo ≈ ${f(e.cost, 2)} USD` : ''}.`;
}
