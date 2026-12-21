// Plan HACCP de la planta Boquete: Puntos Críticos de Control (PCC), Puntos de Control (PC),
// programas prerrequisito y formatos de registro, explicados paso a paso para que cualquier
// persona de la planta los pueda aplicar. Es la fuente única del plan: la pestaña PCC de la app y
// el documento Word (botón «Descargar plan en Word») salen de aquí.
//
// Los valores marcados como PROPUESTOS se basan en referencias generales y en lo observado en la
// planta (fotos y datos de placa): hay que validarlos con el comprador, el laboratorio y el
// proveedor de los equipos antes de usarlos como límites definitivos (ver `validate`).

export const boqueteHaccp = {
  title: 'Plan de Puntos Críticos de Control (PCC) y Puntos de Control (PC)',
  plant: 'Planta de beneficio de cereza de café – Boquete',
  version: '1.0',
  scope:
    'Recepción de café en cereza (sacos por finca), flotación con agua ozonizada, secado por aire (escurrido), llenado y pesaje en canastas de 20 kg con cintillo de color por finca, almacenamiento en cuarto frío y despacho en camión hacia Panamá. Cada finca se procesa como un lote separado.',
  product:
    'Cereza de café fresca, lavada y escurrida, en canastas plásticas de 20 kg netos, refrigerada. No es un producto listo para consumo: el comprador la fermenta, la seca y la tuesta después.',
  units: '1 saco ≈ 2 latas · 1 lata ≈ 13,6 kg · 1 saco ≈ 27,2 kg · 1 canasta = 20 kg netos · 100 latas ≈ 65–68 canastas de cereza aprovechable (por confirmar con los registros de la planta).',
  team: [
    { role: 'Responsable de calidad (coordinador del plan)', tasks: 'Aprueba el plan, revisa los registros cada día, decide qué hacer con un lote cuando un PCC falla, organiza la verificación y la capacitación.' },
    { role: 'Operario de flotación', tasks: 'Recibe y abre los sacos, controla el agua ozonizada (PCC-1) y retira los flotes.' },
    { role: 'Operario de llenado', tasks: 'Recibe la cereza al final del secador, controla el escurrido (PC-2) y llena las canastas.' },
    { role: 'Operario de pesaje', tasks: 'Pesa cada canasta a 20 kg, pone el cintillo de la finca y arma el pallet (PC-3).' },
    { role: 'Ayudante general', tasks: 'Recepción y despacho (PC-1 y PC-5), traslado de pallets, cuarto frío (PCC-2), reposición de canastas y relevos.' }
  ],
  flow: [
    { step: 'Recepción de sacos por finca (portón)', code: 'PC-1' },
    { step: 'Traslado por el pasillo en pallet con el gato hidráulico', code: '' },
    { step: 'Apertura de sacos y vertido en la flotación con agua ozonizada', code: 'PCC-1' },
    { step: 'Banda elevadora → secador por aire con vibración (escurrido)', code: 'PC-2' },
    { step: 'Llenado de canastas al final del secador', code: 'PC-2' },
    { step: 'Pesaje a 20 kg y cintillo de color de la finca', code: 'PC-3' },
    { step: 'Pallet por finca', code: 'PC-3' },
    { step: 'Cuarto frío', code: 'PCC-2' },
    { step: 'Muestreo de calidad del lote (°Brix y pH del jugo)', code: 'PC-4' },
    { step: 'Despacho en camión hacia Panamá (puerta gris → portón)', code: 'PC-5' }
  ],
  howToRead: [
    'PCC (Punto Crítico de Control): etapa donde, si el control falla, el peligro llega al producto y ninguna etapa posterior de esta planta lo corrige. Tiene un límite crítico que NO se puede pasar y se registra siempre.',
    'PC (Punto de Control): etapa importante para la calidad, la trazabilidad o para prevenir problemas, pero cuyo peligro se controla también en otra etapa o con los programas prerrequisito.',
    'Límite crítico: el valor que separa lo aceptable de lo inaceptable en un PCC. Si se pasa, se aplica la acción correctiva de inmediato.',
    'Límite operativo (objetivo): el valor en el que se debe trabajar normalmente. Si se acerca al crítico, se ajusta antes de que haya una desviación.',
    'Cada punto tiene: qué se controla y por qué, el límite, qué se mide y con qué, cada cuánto, quién, el paso a paso, qué hacer si falla, cómo se verifica y en qué formato se anota.'
  ],
  points: [
    {
      id: 'pcc_recepcion', code: 'PC-1', kind: 'PC', zone: 'recepcion', order: 1,
      title: 'Recepción de cereza en sacos (lote por finca)',
      stage: 'Recepción (portón de entrada)',
      where: 'Entrada de la planta, junto al portón: los sacos se bajan del vehículo directamente a pallets limpios.',
      responsible: 'Ayudante general (recibe) · Responsable de calidad (decide si se rechaza)',
      hazards: [
        { type: 'Biológico', text: 'Cereza con moho, podrida o fermentada (riesgo de hongos que producen ocratoxina A y de defectos en la taza).' },
        { type: 'Físico', text: 'Piedras, palos, hojas, metal, plástico o restos de sacos.' },
        { type: 'Químico', text: 'Sacos o vehículo contaminados con combustible, agroquímicos u otros olores.' },
        { type: 'Calidad / trazabilidad', text: 'Cereza verde o sobremadura; sacos sin identificar o mezcla de fincas en un mismo lote.' }
      ],
      why: 'Es un PC y no un PCC: la flotación (PCC-1) separa flotes y materia extraña liviana y el cuarto frío (PCC-2) frena el crecimiento de hongos. Pero la recepción es el filtro de entrada: lo que se acepta aquí define la calidad del lote y es la base de la trazabilidad por finca.',
      criticalLimit: 'Se acepta solo si: cada saco está identificado con su finca; olor normal (sin vinagre, alcohol, moho ni combustible); sin moho visible; cereza madura ≥ 90 % en el conteo de 100 cerezas; tiempo desde la cosecha dentro de lo acordado con la finca (PROPUESTO: el mismo día, máximo 24 h).',
      operationalLimit: 'Madurez ≥ 95 %; descargar en menos de 15 minutos desde que llega el vehículo; los sacos nunca tocan el piso.',
      measure: ['Número de sacos por finca (y su conversión a latas y kg en la app)', 'Madurez: conteo de 100 cerezas tomadas al azar', 'Olor y aspecto (moho, fermento, insectos, materia extraña)', 'Hora de llegada y hora de cosecha que informa la finca'],
      equipment: ['Pallets limpios', 'Bandeja blanca para el conteo de cerezas', 'Formato R-01 o la app (Producción → Lotes por finca)', 'Cintillos de colores (un color por finca)'],
      frequency: 'Cada entrega de cada finca',
      before: ['Tener pallets limpios y secos en la zona de recepción.', 'Asignar un color de cintillo a la finca que llega (no repetir un color mientras haya canastas de otra finca con ese color en la planta).', 'Lavarse las manos y ponerse el EPP (botas, delantal, faja lumbar para cargar sacos).'],
      steps: [
        'Revise el vehículo antes de descargar: los sacos deben venir secos, sin olor a combustible ni a químicos y sin animales. Si algo está mal, no descargue y avise al responsable de calidad.',
        'Baje los sacos directamente a un pallet limpio, un pallet por finca. Nunca los ponga en el piso.',
        'Cuente los sacos y anote la finca, la fecha, la hora de llegada y la hora de cosecha que le informen.',
        'Tome cerezas de 3 sacos distintos (uno de arriba, uno del medio y uno de abajo del pallet) hasta juntar 100 cerezas en la bandeja blanca.',
        'Separe y cuente: maduras (rojo o amarillo intenso según la variedad), verdes, sobremaduras o secas, dañadas o con moho. Calcule % maduras = maduras ÷ 100 × 100.',
        'Huela un puñado de cerezas de cada saco abierto: deben oler a fruta fresca. Olor a vinagre, alcohol, moho o combustible = no conforme.',
        'Registre la llegada en la app (Producción → Lotes por finca → «Registrar llegada del lote»): la app calcula latas, kg, canastas esperadas y cuánta muestra tomar para °Brix y pH.',
        'Ponga en el pallet una etiqueta con la finca, la fecha, la hora y el color de cintillo.',
        'Decida con el responsable de calidad: aceptar, procesar aparte como lote «B» identificado, o rechazar.',
        'Lleve el pallet a la flotación en orden de llegada. Si no se procesa enseguida, déjelo a la sombra, ventilado y lejos del portón.'
      ],
      corrective: [
        'Si hay sacos con moho, olor a fermento o combustible: sepárelos del pallet, márquelos «NO CONFORME» y no los mezcle con el resto.',
        'Si la madurez es menor de 90 % o hay mucho daño: avise al responsable de calidad, que decide si se procesa aparte como lote B (con su propio cintillo y registro) o se rechaza.',
        'Si un saco no está identificado: no lo procese hasta confirmar la finca con el conductor o el productor.',
        'Anote la desviación, la causa y lo que se hizo en el formato R-10 y avise a la finca para que lo corrija en la próxima entrega.'
      ],
      verification: ['El responsable de calidad revisa y firma los registros de recepción cada día.', 'Cada semana se compara, por finca, los sacos recibidos con las canastas producidas (rendimiento real en la app).'],
      record: { code: 'R-01', name: 'Recepción de cereza por finca', columns: ['Fecha', 'Hora llegada', 'Finca', 'Color cintillo', 'Hora cosecha', 'Sacos', 'kg (app)', '% maduras', 'Olor / moho', 'Materia extraña', 'Decisión', 'Firma'] },
      S: 7, O: 4, D: 4
    },
    {
      id: 'pcc_lavado', code: 'PCC-1', kind: 'PCC', zone: 'lavado', order: 2,
      title: 'Flotación con agua ozonizada (desinfección de la cereza)',
      stage: 'Flotación (lavadora de burbujas Tengsheng TS-X200E)',
      where: 'Al fondo de la sala de proceso, a lo largo de la pared de las ventanas. Generador de ozono, bomba azul y soplador de burbujas montados en el mismo equipo.',
      responsible: 'Operario de flotación · Responsable de calidad (verifica)',
      hazards: [
        { type: 'Biológico', text: 'Bacterias, levaduras y hongos en la superficie de la cereza; contaminación cruzada entre fincas si el agua se reutiliza o no tiene ozono suficiente.' },
        { type: 'Químico', text: 'Restos de detergente o desinfectante si el equipo no se enjuagó; agua de mala calidad.' },
        { type: 'Físico', text: 'Flotes (cerezas vanas o brocadas), hojas y palos (se retiran en esta etapa).' },
        { type: 'Seguridad del personal', text: 'Ozono en el aire (irritante) y alto voltaje del generador en una zona mojada.' }
      ],
      why: 'Es un PCC: es la única etapa de esta planta que reduce la carga de microorganismos de la cereza. Después (secado, cuarto frío) no hay otra desinfección, y si el agua está sucia o sin ozono contamina todo el lote. Nota: el comprador tuesta el café más adelante, lo que reduce bacterias; si su auditor considera ese paso dentro del análisis, este punto puede manejarse como PC. Aquí se mantiene como PCC porque es la única desinfección dentro de esta planta.',
      criticalLimit: 'Agua de alimentación potable (de la ósmosis/filtro) Y potencial de oxidación-reducción (ORP) del agua de la flotación ≥ 650 mV durante toda la operación (PROPUESTO; referencia: ORP de 650 mV para eliminar E. coli en segundos, Suslow, Universidad de California, publicación ANR 8149). Si se usa un kit de ozono disuelto, el valor mínimo lo fija el fabricante del generador. Agua cambiada en cada cambio de finca.',
      operationalLimit: 'ORP 700–800 mV; agua sin turbidez visible; flotes retirados de forma continua; agua cambiada al menos cada 4 horas de trabajo aunque no cambie la finca (PROPUESTO).',
      measure: ['ORP del agua (mV) o ozono disuelto (mg/L)', 'Aspecto del agua (clara o turbia)', 'Hora de cada cambio de agua', 'Funcionamiento del generador de ozono, la bomba azul y el soplador gris'],
      equipment: ['Medidor de ORP (sonda ORP) o kit de ozono disuelto', 'Solución patrón de ORP para verificar el medidor', 'Malla o cedazo para retirar flotes', 'Caneca con tapa para los flotes', 'Formato R-02'],
      frequency: 'Antes de empezar, cada hora durante la operación, después de cada cambio de agua y en cada cambio de finca',
      before: ['Confirme que la flotación fue lavada y desinfectada al terminar el día anterior (R-08) y enjuagada con agua potable.', 'Revise que el soplador gris (IP44) y la bomba azul estén secos y sin agua encima, y que el tubo del generador de ozono no esté mojado.', 'Verifique el medidor de ORP con la solución patrón (debe leer el valor de la etiqueta ± 20 mV; PROPUESTO).'],
      steps: [
        'Llene la flotación con agua de la ósmosis/filtro hasta el nivel de trabajo.',
        'Encienda la bomba azul y el soplador gris (burbujas) y después el generador de ozono.',
        'Espere 10 minutos (PROPUESTO; ajústelo con sus mediciones) para que el agua tome ozono.',
        'Mida el ORP: sumerja la sonda en el agua lejos de las burbujas, espere a que la lectura se estabilice (30–60 s) y anótela. Si usa kit, tome la muestra en un vaso limpio y siga las instrucciones del kit.',
        'Si el ORP es ≥ 650 mV, anótelo en R-02 y empiece a verter la cereza de la finca. Si no, vaya a «qué hacer si falla».',
        'Abra los sacos sobre la flotación y vierta la cereza de forma pareja, sin desbordar el tanque. No ponga sacos ni las manos sucias dentro del agua.',
        'Retire los flotes con la malla de forma continua y échelos en la caneca con tapa (no al piso).',
        'Cada hora: mida el ORP, mire el agua y anótelo. Si el agua se pone turbia, cambie el agua antes de la hora.',
        'Al terminar una finca: deje pasar toda la cereza al secador, vacíe la flotación, enjuáguela con agua potable, vuelva a llenarla y repita la medición antes de empezar la siguiente finca.',
        'Al terminar el día: apague el generador de ozono, desconecte, vacíe y lave según el POES (R-08).'
      ],
      corrective: [
        'Si el ORP está por debajo de 650 mV o el agua está turbia: deje de verter cereza de inmediato.',
        'Revise que el generador de ozono esté encendido, que la bomba y el soplador funcionen y que el agua no esté sucia.',
        'Cambie el agua si está turbia y espere de nuevo el tiempo de ozonizado.',
        'Mida otra vez; reanude solo cuando el ORP sea ≥ 650 mV.',
        'La cereza procesada desde la última medición correcta se vuelve a pasar por la flotación (re-lavado) o se separa e identifica como «en espera» hasta que el responsable de calidad decida.',
        'Anote la desviación, la causa, la cantidad de cereza afectada y lo que se hizo en R-10. Si el generador falla, avise al proveedor (Tengsheng / servicio técnico).'
      ],
      verification: ['El responsable de calidad revisa y firma R-02 cada día.', 'Cada mes se verifica el medidor de ORP con solución patrón y se anota en R-09.', 'Al inicio de cada cosecha y cada 3 meses: análisis de laboratorio de la cereza lavada y del agua de la flotación (coliformes, E. coli, mohos y levaduras).', 'Mantenimiento del generador de ozono, la bomba y el soplador según el fabricante (programa de mantenimiento).'],
      safety: ['El ozono en el aire irrita los ojos y las vías respiratorias (límite de exposición de referencia 0,1 ppm, OSHA): mantenga la sala ventilada y no se incline sobre el tanque. Si el olor es fuerte, apague el generador y ventile.', 'El generador trabaja con alto voltaje: no lo moje, no lo abra y desconéctelo antes de limpiar.', 'No dirija la hidrolavadora hacia el soplador gris (IP44) ni hacia los motores.'],
      record: { code: 'R-02', name: 'Flotación: ORP / ozono y cambios de agua', columns: ['Fecha', 'Hora', 'Finca', 'ORP (mV) / ozono (mg/L)', 'Agua clara / turbia', 'Cambio de agua (sí/no)', 'Equipos OK', 'Acción si no cumple', 'Firma'] },
      S: 7, O: 4, D: 5
    },
    {
      id: 'pcc_secado', code: 'PC-2', kind: 'PC', zone: 'secado', order: 3,
      title: 'Secado por aire (escurrido) y llenado de canastas',
      stage: 'Secador vibratorio por aire Tengsheng TS-ZD15 y salida al llenado',
      where: 'Secador pegado y perpendicular a la flotación; la persona de llenado está al final, del lado oeste.',
      responsible: 'Operario de llenado',
      hazards: [
        { type: 'Biológico / calidad', text: 'Cereza con agua libre en la canasta: fermentación y mohos en el cuarto frío.' },
        { type: 'Físico', text: 'Tornillos o piezas que se aflojan con la vibración y caen a la cereza; fragmentos de canastas rotas.' },
        { type: 'Seguridad del personal', text: 'Partes en movimiento y motores en zona mojada.' }
      ],
      why: 'Es un PC: el agua libre favorece la fermentación, pero el cuarto frío (PCC-2) controla después el crecimiento de microorganismos. El escurrido protege la calidad y hace que el frío funcione mejor.',
      criticalLimit: 'No se considera límite crítico de inocuidad. Límite de control: la canasta llena no gotea (prueba de goteo); 4 sopladores y 2 vibradores funcionando; malla sin roturas; pernos de los vibradores apretados.',
      operationalLimit: 'Cereza con la superficie apenas húmeda; alimentación pareja desde la flotación; canastas limpias, enteras y sin agua al llenarlas.',
      measure: ['Prueba de goteo (cada 10 canastas)', 'Funcionamiento de sopladores y vibradores', 'Estado de la malla, de los pernos y de las canastas'],
      equipment: ['Canastas limpias y secas', 'Piso seco o una lámina para la prueba de goteo', 'Formato R-03'],
      frequency: 'Revisión del equipo al arrancar; prueba de goteo cada 10 canastas; revisión de pernos cada semana',
      before: ['Revise que la malla esté limpia y sin roturas y que no falten tornillos.', 'Encienda el secador y confirme que giran los 4 sopladores y vibran los 2 vibradores naranja.', 'Tenga a la mano el supermercado de canastas vacías limpias (a su derecha y atrás).'],
      steps: [
        'Coloque una canasta limpia, vacía y entera bajo la salida del secador.',
        'Llénela hasta el borde sin apretar la cereza.',
        'Cada 10 canastas haga la prueba de goteo: levante la canasta llena unos 10 cm sobre un piso seco y manténgala 10 segundos. Si caen gotas seguidas, no cumple.',
        'Empuje la canasta llena hacia el pallet de la izquierda (pallet por pesar) y ponga otra vacía enseguida para que no caiga cereza al piso.',
        'Si cae cereza al piso, no la recoja para el lote: va a la caneca de rechazos.',
        'Anote en R-03 las pruebas de goteo y cualquier falla del equipo.'
      ],
      corrective: [
        'Si una canasta gotea: devuelva esa cereza al inicio del secador o déjela escurrir sobre la malla, y avise para que la flotación alimente más despacio.',
        'Si un soplador o un vibrador no funciona: avise, reduzca la alimentación y no llene canastas mojadas hasta que se repare.',
        'Si falta un tornillo o hay una pieza suelta: detenga el secador, revise la cereza de las últimas canastas (separe las dudosas) y apriete o reponga la pieza antes de seguir.',
        'Anote la desviación en R-10.'
      ],
      verification: ['El responsable de calidad revisa R-03 cada día.', 'Cada semana: apriete de pernos de los vibradores y medición de la corriente (≤ 0,83 A por vibrador en Δ 220 V, según placa) en el programa de mantenimiento.'],
      safety: ['No meta las manos en la malla con el equipo encendido.', 'Los vibradores son trifásicos de 50 Hz y la planta es monofásica de 60 Hz: confirmar con el proveedor o un electricista cómo se alimentan.'],
      record: { code: 'R-03', name: 'Secado: prueba de goteo y equipos', columns: ['Fecha', 'Hora', 'Finca', 'N.º canasta probada', 'Gotea (sí/no)', 'Sopladores OK', 'Vibradores OK', 'Malla y pernos OK', 'Acción', 'Firma'] },
      S: 5, O: 4, D: 3
    },
    {
      id: 'pcc_empaque', code: 'PC-3', kind: 'PC', zone: 'empaque', order: 4,
      title: 'Pesaje a 20 kg y cintillo de color por finca (trazabilidad)',
      stage: 'Pesaje de cada canasta y armado del pallet por finca',
      where: 'Junto al pallet por pesar, a la izquierda de quien llena; pesa de canastas y mesa de cintillos.',
      responsible: 'Operario de pesaje',
      hazards: [
        { type: 'Calidad / legal', text: 'Canastas fuera de peso (se paga y se vende por peso).' },
        { type: 'Trazabilidad', text: 'Cintillo equivocado o faltante: mezcla de fincas y pérdida de la trazabilidad.' },
        { type: 'Físico', text: 'Canasta rota o sucia (fragmentos de plástico, suciedad).' },
        { type: 'Seguridad del personal', text: 'Levantar unas 45 canastas de 20 kg por hora (ergonomía).' }
      ],
      why: 'Es un PC (antes la app lo mostraba como PCC): el peso y el cintillo no controlan un peligro de inocuidad, pero son esenciales para pagar y vender bien y para poder retirar un lote por finca si hay un reclamo.',
      criticalLimit: '20,0 kg netos por canasta ± 0,2 kg (sin contar el peso de la canasta vacía); cintillo del color de la finca en cada canasta; canasta limpia y entera. La pesa debe pasar la verificación diaria con la pesa patrón.',
      operationalLimit: '20,0 ± 0,1 kg; pallets de máximo 6–7 canastas de alto; una sola finca por pallet.',
      measure: ['Peso neto de cada canasta (kg)', 'Color de cintillo', 'Estado de la canasta', 'Verificación de la pesa con la pesa patrón'],
      equipment: ['Pesa de canastas (verificada)', 'Pesa patrón de 20 kg (o 2 × 10 kg)', 'Cintillos del color de la finca', 'Planilla del lote o la app (Producción → registrar pesos)', 'Formato R-04'],
      frequency: 'Cada canasta; verificación de la pesa al empezar el día y cada cambio de finca',
      before: [
        'Verifique la pesa: póngala en cero, coloque la pesa patrón de 20 kg en el centro y lea. Debe marcar 20,00 kg ± 0,05 kg (PROPUESTO, según la resolución de su pesa). Anótelo en R-09.',
        'Determine la tara: pese 10 canastas vacías, saque el promedio y úselo como tara (o use el botón TARA de la pesa con una canasta vacía del mismo tipo).',
        'Tenga en la mesa los cintillos del color de la finca que se está procesando y retire los de otros colores.'
      ],
      steps: [
        'Tome la canasta llena del pallet por pesar doblando las rodillas, sin girar la espalda.',
        'Póngala centrada en la pesa y espere a que la lectura se quede quieta.',
        'Ajuste a 20,0 kg netos: quite o agregue cereza con las manos limpias (o con guantes) hasta quedar dentro de 20,0 ± 0,2 kg.',
        'Revise que la canasta esté entera y limpia; si está rota, pase la cereza a otra canasta.',
        'Ponga el cintillo del color de la finca en la canasta.',
        'Apílela en el pallet de la finca, entre la rodilla y el hombro, máximo 6–7 de alto, con las asas alineadas.',
        'Anote el peso (o el conteo de canastas) en la app o en R-04. Con los pesos la app calcula el Cp/Cpk del pesaje.',
        'Cuando el pallet esté completo, póngale la etiqueta de la finca (finca, fecha, número de canastas, color) y avise al ayudante para llevarlo al cuarto frío.'
      ],
      corrective: [
        'Canasta fuera de peso: ajústela antes de ponerle el cintillo. Nunca apile una canasta sin pesar.',
        'Si la pesa no pasa la verificación: deje de pesar, avise, revísela o cámbiela y vuelva a pesar todas las canastas pesadas desde la última verificación correcta.',
        'Si se encuentra un cintillo equivocado: separe el pallet, revise canasta por canasta y corrija; anote en R-10.',
        'Si hay dudas sobre a qué finca pertenece una canasta: sepárela como «sin identificar» y no la despache hasta aclararlo.'
      ],
      verification: ['Verificación diaria de la pesa con la pesa patrón (R-09).', 'Cada semana, Cp/Cpk de los pesos en la app (Producción): objetivo Cpk ≥ 1,33.', 'Calibración de la pesa por una empresa autorizada una vez al año (o lo que exija la autoridad de metrología).'],
      safety: ['Rotar los puestos de llenado y pesaje cada 2 horas; usar la faja lumbar como recordatorio de postura.'],
      record: { code: 'R-04', name: 'Pesaje y cintillos por finca', columns: ['Fecha', 'Finca', 'Color cintillo', 'Hora inicio', 'Verificación pesa (kg)', 'Tara (kg)', 'N.º canastas', 'Canastas ajustadas', 'kg totales', 'Firma'] },
      S: 6, O: 4, D: 3
    },
    {
      id: 'pcc_frio', code: 'PCC-2', kind: 'PCC', zone: 'cuarto_frio', order: 5,
      title: 'Cuarto frío: temperatura y tiempo de almacenamiento',
      stage: 'Almacenamiento refrigerado de los pallets por finca',
      where: 'Cuarto frío (panel aislado, piso de aluminio); puerta principal hacia la sala de proceso y puerta gris hacia la entrada.',
      responsible: 'Ayudante general · Responsable de calidad (verifica)',
      hazards: [
        { type: 'Biológico', text: 'Crecimiento de hongos (posible formación de ocratoxina A), levaduras y bacterias, y fermentación no deseada si la cereza se calienta o se guarda demasiado tiempo.' },
        { type: 'Calidad', text: 'Pérdida de frescura y defectos de taza.' },
        { type: 'Trazabilidad', text: 'Pallets sin identificar o mezcla de fincas.' }
      ],
      why: 'Es un PCC: es la etapa que controla el crecimiento de microorganismos entre el beneficio y el despacho. En esta planta no hay ninguna etapa posterior que elimine las micotoxinas que se formen; por eso la temperatura y el tiempo se controlan y se registran siempre.',
      criticalLimit: 'Temperatura del aire de la cámara ≤ 8 °C (PROPUESTO; el controlador marcaba 6,4 °C en las fotos) y tiempo máximo en cámara antes del despacho según lo acordado con el comprador (PROPUESTO: 48 horas). Si la temperatura pasa de 8 °C por más de 2 horas seguidas, el lote se evalúa antes de despacharlo.',
      operationalLimit: 'Temperatura del aire 4–6 °C; puerta cerrada siempre que no se esté cargando; pallets separados unos 10 cm de las paredes y sin tapar el evaporador; primero en entrar, primero en salir (PEPS).',
      measure: ['Temperatura del aire de la cámara (controlador y registrador de temperatura Elitech)', 'Hora de entrada y de salida de cada pallet', 'Orden e identificación de los pallets por finca'],
      equipment: ['Controlador de temperatura del cuarto frío', 'Registrador de datos de temperatura (Elitech) dentro de la cámara', 'Termómetro de referencia calibrado', 'Etiquetas de pallet', 'Formato R-05'],
      frequency: 'Al cargar cada pallet, cada 4 horas durante el día y al abrir la planta (lectura del registrador para la noche)',
      before: ['Confirme que la cámara está limpia, sin hielo en el evaporador y a 4–6 °C antes de cargar.', 'Coloque o revise el registrador Elitech a media altura, lejos de la puerta y del evaporador.'],
      steps: [
        'Lleve el pallet por finca completo con el gato hidráulico hasta la puerta del cuarto frío.',
        'Abra la puerta, entre el pallet y cierre la puerta enseguida (que no quede abierta mientras busca otro pallet).',
        'Ubique el pallet separado unos 10 cm de las paredes, sin tapar el evaporador, agrupado con los de la misma finca y detrás de los más antiguos (PEPS).',
        'Revise que el pallet tenga su etiqueta: finca, fecha, hora de entrada al frío, número de canastas y color de cintillo.',
        'Lea la temperatura del controlador y anótela en R-05 con la hora de entrada del pallet.',
        'Cada 4 horas lea y anote la temperatura. Al abrir la planta, revise en el registrador Elitech que la temperatura de la noche se mantuvo ≤ 8 °C.',
        'Antes de despachar, revise que ningún pallet pase el tiempo máximo acordado.'
      ],
      corrective: [
        'Si la temperatura pasa de 8 °C: cierre la puerta, revise que el equipo funcione (ventiladores, hielo en el evaporador, compresor) y no cargue más pallets hasta que baje.',
        'Mida la temperatura de la cereza en el centro de una canasta de cada finca con el termómetro de referencia.',
        'Si la temperatura estuvo > 8 °C por más de 2 horas seguidas: identifique los pallets afectados como «en evaluación»; el responsable de calidad revisa olor, aspecto, °Brix y pH (PC-4) y decide con el comprador si se despachan, se procesan aparte o se rechazan.',
        'Si el equipo no enfría: llame al técnico de refrigeración y, si la falla va a durar, adelante el despacho de los lotes más antiguos.',
        'Si un pallet pasó el tiempo máximo: no lo despache sin la decisión del responsable de calidad.',
        'Anote la desviación, el tiempo fuera de rango y la decisión en R-10.'
      ],
      verification: ['El responsable de calidad revisa R-05 y la gráfica del registrador cada día.', 'Cada mes se compara el controlador con un termómetro calibrado (diferencia ≤ 1 °C) y se anota en R-09.', 'Mantenimiento preventivo del equipo de frío según el técnico (limpieza de condensador y evaporador, revisión del empaque de la puerta).'],
      record: { code: 'R-05', name: 'Cuarto frío: temperatura y pallets', columns: ['Fecha', 'Hora', 'Temperatura aire (°C)', 'Pallet / finca', 'Entrada o salida', 'N.º canastas', 'Puerta cerrada (sí/no)', 'Acción', 'Firma'] },
      S: 7, O: 3, D: 3
    },
    {
      id: 'pc_calidad_lote', code: 'PC-4', kind: 'PC', zone: 'laboratorio', order: 6, always: true,
      title: 'Calidad del lote: °Brix y pH del jugo de la cereza',
      stage: 'Muestreo por finca y medición en la oficina (prensa, refractómetro y pHmetro)',
      where: 'La muestra se toma en la recepción; el jugo se mide en el escritorio de la oficina.',
      responsible: 'Responsable de calidad (o la persona entrenada que él designe)',
      hazards: [
        { type: 'Calidad', text: 'Cereza poco madura (°Brix bajo) o que empezó a fermentar (pH más bajo que lo normal de la finca): defectos de taza y menor precio.' }
      ],
      why: 'Es un PC de calidad: no controla un peligro de inocuidad, pero da el dato objetivo de madurez y frescura de cada finca y sirve para decidir qué hacer cuando un PCC falla (por ejemplo, después de una falla del cuarto frío).',
      criticalLimit: 'No hay límite de inocuidad. Los valores mínimos de °Brix y pH se definen con el comprador; mientras tanto, una caída del pH o del °Brix frente al promedio de la misma finca es una alerta.',
      operationalLimit: 'Dos lecturas por muestra que no difieran más de 0,2 °Brix y 0,05 de pH; instrumentos calibrados ese día.',
      measure: ['Gramos de cereza de la muestra (según la app)', '°Brix del jugo (2 lecturas)', 'pH del jugo (2 lecturas)'],
      equipment: ['Balanza de 0,1 g', 'Prensa manual', 'Vasos y tubos limpios', 'Refractómetro digital', 'pHmetro HANNA edge con buffers 4,01 y 7,01 (y 10,01)', 'Agua destilada y toallas de papel', 'Formato R-07 o la app (lote → resultados)'],
      frequency: 'Cada lote (finca) recibido',
      before: ['Calibre el pHmetro con los buffers 4,01 y 7,01 (pendiente aceptable 95–105 %); anótelo en R-09.', 'Ponga el refractómetro en cero con agua destilada.', 'Revise en la app cuántos gramos tomar: por ejemplo, 5 sacos → 150 g en 5 porciones de 30 g; 50 sacos → 160 g en 8 porciones de 20 g.'],
      steps: [
        'Tome la muestra en la recepción: el número de porciones que indique la app, cada una de un saco distinto elegido al azar (de arriba, del medio y del fondo del pallet).',
        'Junte las porciones en un recipiente limpio, mézclelas y pese el total en la balanza.',
        'Prense la muestra completa y recoja el jugo en un vaso limpio (deben salir unos 35–40 mL).',
        'Ponga unas gotas de jugo en el refractómetro, lea el °Brix, limpie con agua destilada y repita. Anote las dos lecturas.',
        'Enjuague el electrodo del pHmetro con agua destilada, séquelo sin frotar, sumérjalo en el jugo, espere a que la lectura se estabilice y anote. Repita con jugo nuevo.',
        'Anote los resultados en el lote de la app (Producción → Lotes por finca → resultados) o en R-07.',
        'Enjuague el electrodo y guárdelo en su solución de almacenamiento (KCl). Nunca en agua destilada.',
        'La muestra de jugo que no se use se descarta; la app guarda el registro en el almacén de Muestras.'
      ],
      corrective: [
        'Si las dos lecturas difieren más de lo permitido: limpie, vuelva a calibrar y repita la medición.',
        'Si el pHmetro marca error de electrodo o «contaminated»: limpie el electrodo con su solución de limpieza, use buffers frescos y recalibre.',
        'Si el °Brix o el pH de una finca caen claramente frente a su promedio: avise al responsable de calidad para revisar el lote antes de despacharlo.'
      ],
      verification: ['Cada semana el responsable de calidad revisa los resultados por finca en la app.', 'Buffers dentro de su fecha de vencimiento (Inventario → Reactivos).'],
      record: { code: 'R-07', name: 'Calidad por lote: °Brix y pH', columns: ['Fecha', 'Finca', 'Sacos', 'Muestra (g)', 'Porciones', '°Brix 1', '°Brix 2', 'pH 1', 'pH 2', 'Observaciones', 'Firma'] },
      S: 4, O: 4, D: 3
    },
    {
      id: 'pcc_despacho', code: 'PC-5', kind: 'PC', zone: 'despacho', order: 7, always: true,
      title: 'Despacho en camión hacia Panamá',
      stage: 'Carga de los pallets del cuarto frío al camión (puerta gris → portón)',
      where: 'Salida por la puerta gris del cuarto frío hacia la entrada y el portón.',
      responsible: 'Ayudante general · Responsable de calidad (libera el despacho)',
      hazards: [
        { type: 'Biológico / calidad', text: 'Calentamiento de la cereza durante la carga o el viaje.' },
        { type: 'Químico / físico', text: 'Vehículo sucio, con olores, químicos, combustible o animales.' },
        { type: 'Trazabilidad', text: 'Despacho de una finca equivocada o sin documentos.' }
      ],
      why: 'Es un PC: la temperatura del viaje y el estado del vehículo afectan la calidad, y el documento de despacho cierra la trazabilidad por finca.',
      criticalLimit: 'Vehículo limpio, seco, sin olores ni químicos y con la carga protegida del sol y la lluvia; cada pallet identificado con su finca y su documento; solo se despachan lotes liberados por el responsable de calidad.',
      operationalLimit: 'Carga en menos de 30 minutos con la puerta del cuarto frío abierta lo mínimo; vehículo refrigerado o salida en las horas más frescas (PROPUESTO para viajes largos).',
      measure: ['Lista de chequeo del vehículo', 'Temperatura de la cereza al cargar (una canasta por finca)', 'Fincas, canastas y kg despachados'],
      equipment: ['Lista de chequeo del vehículo', 'Termómetro de punzón', 'Remisión o guía de despacho', 'Formato R-06'],
      frequency: 'Cada despacho',
      before: ['Revise el vehículo con la lista de chequeo (limpio, seco, sin olores, sin químicos ni animales, con lona o cubierta).', 'Prepare la remisión: fincas, colores de cintillo, número de canastas, kg, fecha y hora de entrada al frío de cada pallet.'],
      steps: [
        'Confirme con el responsable de calidad qué lotes están liberados (ningún lote «en evaluación»).',
        'Saque los pallets por la puerta gris en orden PEPS, cerrando la puerta entre viajes.',
        'Mida la temperatura en el centro de una canasta de cada finca y anótela.',
        'Cargue sin aplastar: canastas alineadas, sin pasar la altura segura, separando las fincas.',
        'Cubra la carga y revise que la remisión coincida con lo cargado (fincas, canastas y kg).',
        'Registre la salida en la app (Producción → movimiento «despacho») y firme R-06 junto con el conductor.'
      ],
      corrective: [
        'Vehículo no apto: no cargue; pida otro vehículo o que lo limpien, y anótelo.',
        'Si lo cargado no coincide con la remisión: descargue y corrija antes de que salga el camión.',
        'Si la cereza está a más de 8 °C al cargar: avise al responsable de calidad antes de despachar.'
      ],
      verification: ['El responsable de calidad revisa R-06 y compara cada semana lo despachado con el inventario y la producción por finca.'],
      record: { code: 'R-06', name: 'Despacho', columns: ['Fecha', 'Hora', 'Vehículo / placa', 'Vehículo OK', 'Finca', 'Canastas', 'kg', 'Temp. cereza (°C)', 'Remisión', 'Firma conductor', 'Firma planta'] },
      S: 5, O: 3, D: 3
    }
  ],
  prerequisites: [
    {
      code: 'PPR-1', title: 'Agua potable (filtro y ósmosis)',
      goal: 'Que el agua de la flotación, del lavado de equipos y del lavado de manos sea potable.',
      steps: ['El agua de la flotación sale del filtro/ósmosis: revise cada día que el equipo de agua esté encendido y sin fugas.', 'Cambie cartuchos y membranas cuando lo indique el fabricante o la presión del equipo.', 'Tome muestras de agua para laboratorio al inicio de la cosecha y cada 6 meses (coliformes totales y E. coli: ausencia en 100 mL).', 'Si el agua no cumple, no la use para la flotación hasta corregirlo y anote la acción.'],
      record: 'Análisis de laboratorio y cambios de cartucho (archivo de mantenimiento)'
    },
    {
      code: 'PPR-2', title: 'Limpieza y desinfección (POES)',
      goal: 'Equipos, canastas y pisos limpios antes de empezar, al cambiar de finca y al terminar el día.',
      steps: [
        'Equipos (flotación, banda, secador): apagar y desconectar, retirar restos de cereza, lavar con agua y detergente, cepillar, enjuagar con agua potable, desinfectar con la solución indicada y enjuagar si la etiqueta lo pide.',
        'Solución desinfectante con hipoclorito de sodio al 5 %: 4 mL por litro de agua da unos 200 mg/L (ppm). Siga siempre la etiqueta del producto que use (hipoclorito o amonio cuaternario).',
        'Canastas: lavar con agua y detergente, cepillar, enjuagar, desinfectar y dejar escurrir boca abajo en un lugar limpio. Las canastas sucias nunca se apilan con las limpias.',
        'Pisos y canal de drenaje: barrer los restos, lavar con detergente, desinfectar y dejar sin charcos. La hidrolavadora no se dirige a los motores ni al soplador gris.',
        'Al cambiar de finca: vaciar y enjuagar la flotación, limpiar la salida del secador y retirar los cintillos del color anterior.',
        'Anotar cada limpieza en R-08 con la hora, quién la hizo y el producto usado.'
      ],
      record: 'R-08 Limpieza y desinfección'
    },
    {
      code: 'PPR-3', title: 'Higiene y salud del personal',
      goal: 'Que las personas no contaminen la cereza.',
      steps: [
        'Lavado de manos al entrar, después del baño, después de comer, de tocar basura o el piso y al volver a la línea: mojar, enjabonar, frotar al menos 20 segundos (palmas, dorsos, entre los dedos y uñas), enjuagar y secar con toalla de papel.',
        'EPP en la sala: cofia o gorra, botas limpias (pasar por el pediluvio), delantal impermeable; faja lumbar para cargar.',
        'Sin joyas, relojes ni objetos personales en la sala; las pertenencias van en los casilleros de la entrada.',
        'No comer, beber (salvo agua en el lugar destinado) ni fumar en la sala de proceso.',
        'Quien tenga diarrea, vómito, fiebre o heridas infectadas en las manos avisa y no trabaja con la cereza ese día; las heridas pequeñas se cubren con curita y guante.',
        'El baño se limpia y desinfecta cada día y debe tener jabón, toallas de papel, papelera con tapa y papel higiénico.'
      ],
      record: 'Capacitaciones firmadas y control de limpieza del baño (R-08)'
    },
    {
      code: 'PPR-4', title: 'Control de plagas',
      goal: 'Evitar roedores, insectos y aves dentro de la planta.',
      steps: ['Estaciones de cebo numeradas en el perímetro (pared oeste, esquina del fondo, pared de las ventanas, entrada y bodega) según el plano de estaciones.', 'Revisión cada 15 días (o según la empresa de control de plagas autorizada) con su registro.', 'Puertas cerradas, cortinas de PVC en buen estado, sin acumular sacos, cartón ni restos de cereza.', 'Si se ve una plaga o rastros: avisar, limpiar la zona y revisar la cereza cercana.'],
      record: 'Informe de la empresa de control de plagas y plano de estaciones'
    },
    {
      code: 'PPR-5', title: 'Mantenimiento de equipos (datos de placa)',
      goal: 'Que los equipos funcionen dentro de sus valores de placa y no suelten piezas.',
      steps: ['Diario: los equipos arrancan sin ruidos raros; el soplador gris y el generador de ozono secos; la banda elevadora centrada.', 'Semanal: apriete de pernos de los vibradores; corriente del soplador ≤ 6,0 A y de cada vibrador ≤ 0,83 A (Δ 220 V), medida por un electricista o técnico.', 'Potencia instalada de la línea: flotación 2,6 kW + secador 2,5 kW = 5,1 kW a 220 V monofásico (≈ 23–29 A): el circuito, el breaker, la tierra y la protección diferencial deben estar revisados por un electricista.', 'Después de cualquier reparación: limpiar y desinfectar el equipo antes de procesar y revisar que no queden tornillos ni herramientas.'],
      record: 'Bitácora de mantenimiento por equipo (horas de operación, fallas, repuestos)'
    },
    {
      code: 'PPR-6', title: 'Calibración y verificación de instrumentos',
      goal: 'Que las mediciones de los PCC y PC sean confiables.',
      steps: ['Pesa: verificación diaria con pesa patrón de 20 kg; calibración anual por empresa autorizada.', 'Controlador del cuarto frío y registrador Elitech: comparación mensual con termómetro calibrado (diferencia ≤ 1 °C).', 'pHmetro: calibración cada día de uso con buffers 4,01 y 7,01 (pendiente 95–105 %); buffers dentro de su vencimiento.', 'Refractómetro: cero con agua destilada cada día de uso.', 'Medidor de ORP: verificación mensual con solución patrón.'],
      record: 'R-09 Calibración y verificación de instrumentos'
    },
    {
      code: 'PPR-7', title: 'Químicos y residuos',
      goal: 'Que ningún químico ni residuo toque la cereza.',
      steps: ['Detergentes, desinfectantes, pinturas y solventes en un gabinete propio, rotulado, en la bodega y lejos de las canastas, mangueras de grado alimenticio y accesorios inox.', 'Cada químico con su etiqueta original y su hoja de seguridad; nunca en envases de bebida.', 'Flotes, pulpa y cereza del piso en canecas con tapa; se sacan de la planta cada día al punto ecológico exterior.'],
      record: 'Inventario de químicos (app → Inventario → Reactivos)'
    },
    {
      code: 'PPR-8', title: 'Trazabilidad y retiro de producto',
      goal: 'Poder saber de qué finca, fecha y pallet viene cada canasta, y retirarla si hay un problema.',
      steps: ['Lote = finca + fecha de recepción; un color de cintillo por finca mientras haya canastas de esa finca en la planta.', 'Los registros R-01 a R-07 se enlazan por finca y fecha (la app guarda el lote con su conversión, muestra y resultados).', 'Simulacro de retiro cada 6 meses: elegir un lote despachado y encontrar, en menos de 2 horas, la finca, los sacos recibidos, las canastas producidas, los registros de PCC y el camión en que salió.'],
      record: 'Informe del simulacro de retiro'
    }
  ],
  extraForms: [
    { code: 'R-08', name: 'Limpieza y desinfección', columns: ['Fecha', 'Hora', 'Área / equipo', 'Motivo (inicio, cambio de finca, cierre)', 'Producto y dosis', 'Responsable', 'Verificó'] },
    { code: 'R-09', name: 'Calibración y verificación de instrumentos', columns: ['Fecha', 'Instrumento', 'Patrón usado', 'Valor esperado', 'Valor leído', 'Cumple (sí/no)', 'Acción', 'Firma'] },
    { code: 'R-10', name: 'Desviaciones y acciones correctivas', columns: ['Fecha', 'Hora', 'PCC / PC', 'Qué pasó (valor medido)', 'Lote / finca afectada', 'Acción inmediata', 'Causa', 'Decisión sobre el producto', 'Responsable', 'Verificó'] }
  ],
  validate: [
    { what: 'ORP mínimo del agua de la flotación (PCC-1)', proposed: '≥ 650 mV (objetivo 700–800 mV)', how: 'Medir con el generador funcionando y confirmar con el fabricante del generador y con análisis microbiológico de la cereza lavada.' },
    { what: 'Tiempo de ozonizado antes de empezar', proposed: '10 minutos', how: 'Medir el ORP cada 2 minutos desde el encendido durante 3 días y fijar el tiempo real.' },
    { what: 'Frecuencia de cambio de agua de la flotación', proposed: 'Cada cambio de finca y al menos cada 4 horas', how: 'Ver cuánto tarda el agua en ponerse turbia o en bajar el ORP con la carga real.' },
    { what: 'Temperatura máxima del cuarto frío (PCC-2)', proposed: '≤ 8 °C (objetivo 4–6 °C)', how: 'Acordar con el comprador; revisar la gráfica del registrador Elitech.' },
    { what: 'Tiempo máximo en cuarto frío', proposed: '48 horas', how: 'Acordar con el comprador según su proceso (fermentación, secado).' },
    { what: 'Tiempo máximo desde la cosecha hasta la recepción', proposed: 'El mismo día (máximo 24 h)', how: 'Acordar con cada finca.' },
    { what: 'Tolerancia de verificación de la pesa', proposed: '20,00 kg ± 0,05 kg con la pesa patrón', how: 'Según la resolución de la pesa y lo que exija la autoridad de metrología.' },
    { what: 'Capacidad real de la línea', proposed: '~900 kg/h con 4 personas (flotación y secador: 1000 kg/h de referencia del fabricante)', how: 'Cronometrar un lote: kg recibidos ÷ horas de línea; ajustar en la app (Propiedades de cada equipo).' }
  ],
  glossary: [
    ['HACCP', 'Análisis de Peligros y Puntos Críticos de Control: método para prevenir que un alimento cause daño.'],
    ['PCC', 'Punto Crítico de Control: etapa donde el control es indispensable y ninguna etapa posterior de la planta corrige una falla.'],
    ['PC', 'Punto de Control: etapa que se controla por calidad, trazabilidad o prevención, pero no es crítica para la inocuidad.'],
    ['Límite crítico', 'Valor que no se puede pasar en un PCC.'],
    ['ORP', 'Potencial de oxidación-reducción del agua, en milivoltios (mV): indica cuánto poder desinfectante tiene el agua con ozono.'],
    ['Ozono', 'Gas desinfectante que el generador mezcla con el agua de la flotación; se descompone solo en oxígeno.'],
    ['°Brix', 'Porcentaje de azúcares disueltos en el jugo de la cereza: indica la madurez.'],
    ['pH', 'Acidez del jugo: si baja frente a lo normal de la finca, la cereza puede haber empezado a fermentar.'],
    ['PEPS', 'Primero en entrar, primero en salir.'],
    ['POES', 'Procedimientos Operativos Estandarizados de Saneamiento (limpieza y desinfección).'],
    ['Tara', 'Peso de la canasta vacía que se descuenta para obtener el peso neto.'],
    ['Cp / Cpk', 'Índices de capacidad del proceso de pesaje: dicen si las canastas salen dentro de 20 ± 0,2 kg de forma consistente.']
  ],
  references: [
    'Codex Alimentarius, CXC 1-1969: Principios generales de higiene de los alimentos (sistema HACCP y programas prerrequisito).',
    'Suslow, T. V. Oxidation-Reduction Potential (ORP) for Water Disinfection Monitoring, Control, and Documentation. Universidad de California, ANR, publicación 8149.',
    'OSHA: límite de exposición permisible para el ozono en el aire, 0,1 ppm (8 horas).',
    'Datos de placa de los equipos: flotación Tengsheng TS-X200E (2,6 kW), secador Tengsheng TS-ZD15 (2,5 kW), soplador POPULA PXG-0.75, vibradores PUTIAN PT-MVE 200/1-40.'
  ]
};

/** Lista de PCC/PC para la app (campos que usa la pestaña PCC). */
export function haccpForApp(plan = boqueteHaccp) {
  const j = (a) => (Array.isArray(a) ? a.join(' ') : a || '');
  return plan.points.map((p) => ({
    id: p.id,
    code: p.code,
    zone: p.zone,
    kind: p.kind,
    order: p.order,
    always: !!p.always,
    title: `${p.code} · ${p.title}`,
    hazard: p.hazards.map((x) => `${x.type}: ${x.text}`).join(' '),
    limit: p.criticalLimit,
    monitoring: p.measure.join('; '),
    frequency: p.frequency,
    responsible: p.responsible,
    corrective: j(p.corrective),
    verification: j(p.verification),
    record: `${p.record.code} ${p.record.name}`,
    steps: p.steps,
    why: p.why,
    S: p.S,
    O: p.O,
    D: p.D
  }));
}
