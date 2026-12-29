// Biblioteca de ejercicios: solo peso corporal, suelo y pared.
// g: grupo · m: músculos · nv: nivel 1-3 · salto: impacto · ev: molestias que lo descartan
// u: 'reps' | 'seg' · lado: se hace por lado · r: repeticiones (o segundos) de referencia, nivel intermedio
// spr: segundos por repetición (cada lado cuenta) · met: gasto · carga: fracción del peso corporal que mueves
// med: ajuste según las medidas de la persona (h en cm)

const cm = (x) => `${Math.round(x)} cm`;
const HOMBROS = 0.259, CADERA = 0.191, MUSLO = 0.245, BRAZO = 0.332;
const manos = (k, txt) => (h) => `Separa las manos unos ${cm(h * HOMBROS * k)}${txt}.`;
const pies = (k, txt) => (h) => `Separa los pies unos ${cm(h * HOMBROS * k)}${txt}.`;
const paso = (k) => (h) => `Da un paso de unos ${cm(h * k)}: así las dos rodillas quedan cerca de 90°.`;

const E = (id, n, g, m, nv, x) => ({ id, n, g, m, nv, u: 'reps', r: 10, spr: 3, met: 5, ev: [], ...x });

export const EJERCICIOS = [
  // ---------- empuje ----------
  E('flexionPared', 'Flexión en la pared', 'empuje', ['pecho', 'hombros', 'triceps'], 1, { r: 15, spr: 3, met: 3.8, dificil: 'flexionRodillas', otro: 'lagartija o plancha de pecho en la pared',
    pasos: ['Párate frente a la pared con los brazos estirados y las manos a la altura del pecho.', 'Dobla los codos y acerca el pecho a la pared con el cuerpo recto.', 'Empuja hasta estirar los brazos.'], error: 'Sacar la cadera hacia atrás. Aprieta el abdomen y muévete en bloque.', med: (h) => `Coloca los pies a unos ${cm(h * BRAZO * 1.15)} de la pared.` }),
  E('flexionRodillas', 'Flexión con rodillas apoyadas', 'empuje', ['pecho', 'triceps', 'hombros'], 1, { r: 12, met: 3.8, carga: 0.49, ev: ['munecas', 'hombros'], facil: 'flexionPared', dificil: 'flexion', otro: 'lagartija de rodillas',
    pasos: ['Apoya rodillas y manos, con el cuerpo recto de la cabeza a las rodillas.', 'Baja el pecho hacia el suelo con los codos a unos 45° del cuerpo.', 'Empuja el suelo hasta estirar los brazos.'], error: 'Dejar la cadera arriba. Llévala adelante hasta formar una línea.', med: manos(1.25, ', un poco más que tus hombros') }),
  E('flexion', 'Flexión de pecho', 'empuje', ['pecho', 'triceps', 'hombros', 'abdomen'], 2, { r: 12, met: 7.5, carga: 0.64, ev: ['munecas', 'hombros'], facil: 'flexionRodillas', dificil: 'flexionDiamante', otro: 'lagartija, plancha, push-up',
    pasos: ['Manos bajo los hombros y cuerpo recto de cabeza a talones.', 'Baja hasta que el pecho quede a un puño del suelo.', 'Empuja fuerte y vuelve arriba sin perder la línea.'], error: 'Hundir la espalda baja. Si ocurre, pasa a la versión de rodillas.', med: manos(1.25, ', un poco más que tus hombros') }),
  E('flexionAncha', 'Flexión con manos abiertas', 'empuje', ['pecho', 'hombros'], 2, { r: 10, met: 7.5, carga: 0.64, ev: ['munecas', 'hombros'], facil: 'flexionRodillas', dificil: 'flexionArquera', otro: 'lagartija abierta, wide push-up',
    pasos: ['Coloca las manos bastante más abiertas que los hombros.', 'Baja el pecho entre las manos, con control.', 'Sube apretando el pecho como si quisieras juntar las manos.'], error: 'Abrir los codos en línea con los hombros. Mantenlos algo más atrás.', med: manos(1.7, '') }),
  E('flexionDiamante', 'Flexión diamante', 'empuje', ['triceps', 'pecho'], 3, { r: 8, met: 7.5, carga: 0.64, ev: ['munecas', 'hombros'], facil: 'flexion', otro: 'lagartija cerrada, diamond push-up',
    pasos: ['Junta las manos bajo el pecho formando un rombo con los dedos.', 'Baja con los codos cerca de las costillas.', 'Empuja hasta estirar los brazos.'], error: 'Abrir los codos hacia los lados: carga la muñeca y el hombro.' }),
  E('flexionArquera', 'Flexión arquera', 'empuje', ['pecho', 'triceps', 'hombros'], 3, { r: 5, spr: 3, lado: true, met: 7.5, carga: 0.64, ev: ['munecas', 'hombros'], facil: 'flexionAncha', otro: 'archer push-up',
    pasos: ['Abre mucho las manos y separa un poco los pies.', 'Baja hacia una mano mientras el otro brazo queda estirado.', 'Empuja al centro y cambia de lado.'], error: 'Girar la cadera. Mantén el ombligo mirando al suelo.', med: manos(2.2, '') }),
  E('flexionPica', 'Flexión en pica', 'empuje', ['hombros', 'triceps'], 2, { r: 8, met: 6, carga: 0.55, ev: ['munecas', 'hombros'], facil: 'flexionRodillas', dificil: 'flexionHindu', otro: 'pike push-up, flexión en V',
    pasos: ['Levanta la cadera hasta formar una V invertida.', 'Dobla los codos y lleva la cabeza hacia el suelo, por delante de las manos.', 'Empuja hasta volver a la V.'], error: 'Convertirla en una flexión normal. La cadera se queda arriba todo el tiempo.' }),
  E('flexionHindu', 'Flexión hindú', 'empuje', ['hombros', 'pecho', 'triceps', 'espalda'], 3, { r: 8, spr: 4.5, met: 7.5, ev: ['munecas', 'hombros', 'lumbar'], facil: 'flexionPica', otro: 'dive bomber, dand',
    pasos: ['Empieza en V invertida con pies separados.', 'Baja y desliza el pecho cerca del suelo hacia adelante.', 'Termina con el pecho arriba y la cadera baja; vuelve a la V.'], error: 'Ir deprisa. Es un movimiento continuo y controlado.' }),
  E('fondosSuelo', 'Fondos de tríceps en el suelo', 'empuje', ['triceps', 'hombros'], 1, { r: 12, spr: 2.6, met: 3.8, ev: ['munecas', 'hombros'], dificil: 'flexionDiamante', otro: 'dips en el suelo, cangrejo',
    pasos: ['Siéntate con las manos detrás, dedos hacia los pies, y levanta la cadera.', 'Dobla los codos hacia atrás bajando el cuerpo.', 'Estira los brazos apretando el tríceps.'], error: 'Mover solo la cadera. El trabajo está en doblar y estirar los codos.' }),
  // ---------- espalda ----------
  E('superman', 'Superman', 'tiron', ['lumbar', 'gluteos', 'espalda'], 1, { r: 12, spr: 3.3, met: 3.8, dificil: 'nadador', otro: 'extensión lumbar en el suelo',
    pasos: ['Acuéstate boca abajo con los brazos adelante.', 'Levanta a la vez brazos, pecho y piernas.', 'Aguanta un segundo arriba y baja despacio.'], error: 'Levantar la barbilla. Mira al suelo para cuidar el cuello.' }),
  E('nadador', 'Nadador', 'tiron', ['espalda', 'lumbar', 'gluteos'], 1, { r: 12, spr: 1.5, lado: true, met: 4, facil: 'superman', dificil: 'angelInverso', otro: 'swimmers',
    pasos: ['Boca abajo, levanta el pecho y las piernas.', 'Sube un brazo y la pierna contraria.', 'Alterna sin parar, como si nadaras.'], error: 'Balancear el tronco. Solo se mueven brazos y piernas.' }),
  E('angelInverso', 'Ángel inverso', 'tiron', ['espalda', 'hombros', 'lumbar'], 2, { r: 8, spr: 4.5, met: 4, ev: ['hombros'], facil: 'superman', otro: 'reverse snow angel',
    pasos: ['Boca abajo, despega el pecho y las manos del suelo.', 'Lleva los brazos en arco desde la cabeza hasta la cadera.', 'Regresa por el mismo camino sin tocar el suelo.'], error: 'Doblar los codos para que sea más fácil.' }),
  E('jalonSuelo', 'Jalón boca abajo', 'tiron', ['espalda', 'biceps', 'lumbar'], 1, { r: 10, spr: 3, met: 4, dificil: 'angelInverso', otro: 'prone lat pull, W boca abajo',
    pasos: ['Boca abajo, pecho despegado y brazos adelante.', 'Tira de los codos hacia las costillas hasta formar una W.', 'Junta los omóplatos un segundo y vuelve a estirar.'], error: 'Encoger los hombros hacia las orejas.' }),
  E('remoCodos', 'Remo de codos boca arriba', 'tiron', ['espalda', 'hombros'], 2, { r: 12, spr: 3, met: 3.8, facil: 'jalonSuelo', otro: 'reverse push-up con codos',
    pasos: ['Boca arriba, rodillas dobladas y codos apoyados junto al cuerpo.', 'Clava los codos en el suelo y levanta el pecho.', 'Aprieta la espalda un segundo y baja lento.'], error: 'Empujar con la cabeza. El cuello va relajado.' }),
  // ---------- piernas ----------
  E('sentadilla', 'Sentadilla', 'piernas', ['cuadriceps', 'gluteos', 'isquios'], 1, { r: 15, met: 5, facil: 'sentadillaPared', dificil: 'sentadillaSalto', otro: 'squat',
    pasos: ['Pies al ancho de hombros, puntas un poco hacia afuera.', 'Lleva la cadera atrás y abajo como si te sentaras.', 'Sube empujando el suelo con todo el pie.'], error: 'Dejar que las rodillas se junten. Empújalas hacia afuera.', med: pies(1, ', el ancho de tus hombros') }),
  E('sentadillaPared', 'Sentadilla isométrica en pared', 'piernas', ['cuadriceps', 'gluteos'], 1, { u: 'seg', r: 35, met: 3.8, dificil: 'sentadilla', otro: 'silla en la pared, wall sit',
    pasos: ['Apoya la espalda en la pared y baja hasta quedar «sentado».', 'Rodillas sobre los tobillos, muslos paralelos al suelo.', 'Aguanta respirando normal.'], error: 'Apoyar las manos en los muslos con fuerza para descargar.', med: (h) => `Pon los talones a unos ${cm(h * MUSLO)} de la pared (el largo de tu muslo).` }),
  E('sumo', 'Sentadilla sumo', 'piernas', ['aductores', 'gluteos', 'cuadriceps'], 1, { r: 14, spr: 3.2, met: 5, facil: 'sentadilla', otro: 'sentadilla abierta',
    pasos: ['Abre bastante los pies con las puntas hacia afuera.', 'Baja recto con el pecho alto.', 'Sube apretando glúteos y cara interna del muslo.'], error: 'Inclinar el tronco adelante. Piensa en bajar como un ascensor.', med: pies(1.75, '') }),
  E('zancadaAtras', 'Zancada hacia atrás', 'piernas', ['cuadriceps', 'gluteos', 'isquios'], 1, { r: 8, spr: 2.6, lado: true, met: 5, facil: 'sentadilla', dificil: 'zancadaSalto', otro: 'desplante, estocada, lunge',
    pasos: ['De pie, da un paso largo hacia atrás.', 'Baja hasta que la rodilla de atrás casi toque el suelo.', 'Empuja con el pie de adelante y vuelve.'], error: 'Dar un paso corto: la rodilla de adelante se va muy lejos del pie.', med: paso(0.48) }),
  E('zancadaLateral', 'Zancada lateral', 'piernas', ['aductores', 'gluteos', 'cuadriceps'], 2, { r: 8, spr: 2.6, lado: true, met: 5, ev: ['rodillas'], facil: 'sumo', otro: 'desplante lateral, cossack',
    pasos: ['Da un paso amplio hacia un lado.', 'Dobla esa pierna llevando la cadera atrás; la otra queda estirada.', 'Empuja para volver al centro.'], error: 'Levantar el talón de la pierna que trabaja.', med: paso(0.5) }),
  E('sentadillaSalto', 'Sentadilla con salto', 'piernas', ['cuadriceps', 'gluteos', 'pantorrillas'], 2, { r: 10, spr: 2, met: 7.5, salto: true, ev: ['rodillas'], facil: 'sentadilla', dificil: 'zancadaSalto', otro: 'jump squat',
    pasos: ['Baja a media sentadilla con los brazos atrás.', 'Salta extendiendo todo el cuerpo.', 'Cae suave, rodillas dobladas, y repite.'], error: 'Caer con las piernas rígidas. Aterriza sin hacer ruido.', med: pies(1, '') }),
  E('zancadaSalto', 'Zancada con salto', 'piernas', ['cuadriceps', 'gluteos', 'pantorrillas'], 3, { r: 8, spr: 1.4, lado: true, met: 7.5, salto: true, ev: ['rodillas'], facil: 'zancadaAtras', otro: 'jumping lunge',
    pasos: ['Empieza abajo, en zancada.', 'Salta y cambia las piernas en el aire.', 'Aterriza en zancada con control.'], error: 'Inclinar el tronco. Mantén el pecho sobre la cadera.' }),
  E('pistola', 'Sentadilla a una pierna', 'piernas', ['cuadriceps', 'gluteos'], 3, { r: 4, spr: 4, lado: true, met: 6, ev: ['rodillas'], facil: 'zancadaAtras', otro: 'pistol squat',
    pasos: ['Párate en una pierna con la otra estirada al frente.', 'Baja despacio con los brazos adelante para equilibrar.', 'Sube sin apoyar la otra pierna.'], error: 'Dejarse caer al final. Si pasa, baja solo hasta donde controles.' }),
  E('puenteGluteo', 'Puente de glúteos', 'piernas', ['gluteos', 'isquios', 'lumbar'], 1, { r: 15, spr: 3, met: 3.8, dificil: 'puenteUnaPierna', otro: 'elevación de cadera, hip thrust en el suelo',
    pasos: ['Boca arriba, rodillas dobladas y pies apoyados.', 'Sube la cadera hasta alinear rodillas, cadera y hombros.', 'Aprieta un segundo y baja despacio.'], error: 'Arquear la espalda baja. Sube con el glúteo, no con la espalda.', med: (h) => `Acerca los talones a unos ${cm(h * 0.17)} del glúteo.` }),
  E('puenteUnaPierna', 'Puente a una pierna', 'piernas', ['gluteos', 'isquios'], 2, { r: 8, spr: 3, lado: true, met: 4.5, facil: 'puenteGluteo', otro: 'single leg bridge',
    pasos: ['Desde el puente, estira una pierna hacia arriba.', 'Sube la cadera con la pierna apoyada.', 'Baja sin que la cadera se incline.'], error: 'Dejar caer un lado de la cadera.' }),
  E('talones', 'Elevación de talones', 'piernas', ['pantorrillas'], 1, { r: 20, spr: 2.3, met: 3.5, otro: 'pantorrillas, calf raise',
    pasos: ['De pie, con los pies al ancho de la cadera.', 'Sube todo lo posible sobre la punta de los pies.', 'Aguanta arriba y baja en dos segundos.'], error: 'Rebotar. La bajada lenta es la mitad del ejercicio.', med: (h) => `Pies separados unos ${cm(h * CADERA)}.` }),
  E('pesoMuerto1P', 'Peso muerto a una pierna', 'piernas', ['isquios', 'gluteos', 'lumbar'], 2, { r: 8, spr: 3.6, lado: true, met: 4, ev: ['lumbar'], facil: 'puenteGluteo', otro: 'balanza, single leg deadlift',
    pasos: ['Párate en una pierna con la rodilla un poco doblada.', 'Inclina el tronco mientras la otra pierna sube atrás.', 'Vuelve arriba apretando el glúteo.'], error: 'Abrir la cadera. Las dos puntas de la cadera miran al suelo.' }),
  // ---------- abdomen ----------
  E('plancha', 'Plancha alta', 'abdomen', ['abdomen', 'hombros', 'gluteos'], 2, { u: 'seg', r: 40, met: 3.8, carga: 0.64, ev: ['munecas'], facil: 'planchaAntebrazo', dificil: 'toquesHombro', otro: 'plancha con brazos estirados, high plank',
    pasos: ['Manos bajo los hombros y brazos estirados.', 'Aprieta abdomen y glúteos: cuerpo en línea recta.', 'Respira sin perder la posición.'], error: 'Dejar caer la cadera o levantarla demasiado.' }),
  E('planchaAntebrazo', 'Plancha con antebrazos', 'abdomen', ['abdomen', 'hombros'], 1, { u: 'seg', r: 35, met: 3.8, ev: ['hombros'], dificil: 'plancha', otro: 'plank',
    pasos: ['Apoya los antebrazos con los codos bajo los hombros.', 'Levanta rodillas y cadera hasta quedar recto.', 'Lleva el ombligo hacia adentro y aguanta.'], error: 'Aguantar la respiración. Exhala largo.' }),
  E('planchaLateral', 'Plancha lateral con elevación', 'abdomen', ['oblicuos', 'abdomen', 'gluteos'], 2, { r: 8, spr: 2.6, lado: true, met: 3.8, ev: ['hombros'], facil: 'planchaAntebrazo', otro: 'side plank',
    pasos: ['De lado, apoya el antebrazo con el codo bajo el hombro.', 'Sube la cadera hasta quedar en línea recta.', 'Baja la cadera un poco y vuelve a subir.'], error: 'Rotar el pecho hacia el suelo.' }),
  E('bichoMuerto', 'Bicho muerto', 'abdomen', ['abdomen', 'flexcadera'], 1, { r: 8, spr: 2.8, lado: true, met: 3.8, dificil: 'hollow', otro: 'dead bug',
    pasos: ['Boca arriba, brazos al techo y rodillas a 90°.', 'Baja un brazo atrás y la pierna contraria a la vez.', 'Vuelve al centro y cambia.'], error: 'Despegar la espalda baja del suelo. Baja menos la pierna.' }),
  E('pajaroPerro', 'Pájaro-perro', 'abdomen', ['lumbar', 'gluteos', 'abdomen'], 1, { r: 8, spr: 3, lado: true, met: 3.5, ev: ['munecas'], dificil: 'oso', otro: 'bird dog, cuadrupedia cruzada',
    pasos: ['Apoya manos y rodillas, espalda plana.', 'Estira un brazo y la pierna contraria.', 'Aguanta un segundo y cambia de lado.'], error: 'Arquear la espalda por subir demasiado la pierna.' }),
  E('bicicleta', 'Abdominal bicicleta', 'abdomen', ['oblicuos', 'abdomen', 'flexcadera'], 2, { r: 12, spr: 1.4, lado: true, met: 4.5, ev: ['lumbar'], facil: 'bichoMuerto', otro: 'bicycle crunch',
    pasos: ['Boca arriba, manos junto a las sienes.', 'Lleva un codo hacia la rodilla contraria mientras estiras la otra pierna.', 'Cambia de lado de forma continua.'], error: 'Tirar del cuello con las manos.' }),
  E('elevacionPiernas', 'Elevación de piernas', 'abdomen', ['abdomen', 'flexcadera'], 2, { r: 10, spr: 3.5, met: 3.8, ev: ['lumbar'], facil: 'bichoMuerto', dificil: 'hollow', otro: 'leg raises',
    pasos: ['Boca arriba, piernas estiradas y manos junto a la cadera.', 'Sube las piernas hasta la vertical.', 'Baja despacio sin tocar el suelo.'], error: 'Arquear la espalda al bajar. Baja solo hasta donde siga pegada.' }),
  E('hollow', 'Barco hueco', 'abdomen', ['abdomen', 'flexcadera'], 3, { u: 'seg', r: 30, met: 4.5, ev: ['lumbar'], facil: 'bichoMuerto', otro: 'hollow hold',
    pasos: ['Boca arriba, pega la espalda baja al suelo.', 'Despega hombros, brazos y piernas.', 'Aguanta formando una curva suave.'], error: 'Perder el contacto de la espalda baja. Sube un poco las piernas.' }),
  E('girosRusos', 'Giros rusos', 'abdomen', ['oblicuos', 'abdomen'], 2, { r: 12, spr: 1.3, lado: true, met: 4.5, ev: ['lumbar'], facil: 'bichoMuerto', otro: 'russian twist',
    pasos: ['Siéntate con el tronco inclinado atrás y rodillas dobladas.', 'Gira el pecho y lleva las manos a un lado.', 'Pasa por el centro y gira al otro lado.'], error: 'Mover solo los brazos. Gira las costillas.' }),
  E('toquesHombro', 'Plancha con toque de hombros', 'abdomen', ['abdomen', 'hombros', 'oblicuos'], 2, { r: 10, spr: 1.4, lado: true, met: 5, ev: ['munecas', 'hombros'], facil: 'plancha', otro: 'shoulder taps',
    pasos: ['Plancha alta con los pies algo separados.', 'Toca un hombro con la mano contraria.', 'Alterna sin que la cadera se balancee.'], error: 'Mover la cadera de lado a lado. Separa más los pies.' }),
  // ---------- cardio ----------
  E('jumpingJacks', 'Saltos de tijera', 'cardio', ['pantorrillas', 'hombros', 'cuadriceps'], 1, { r: 35, spr: 0.95, met: 7.5, salto: true, ev: ['rodillas'], facil: 'pasoLateral', dificil: 'rodillasAltas', otro: 'jumping jacks, payasos, polichinelas',
    pasos: ['De pie, con pies juntos y brazos abajo.', 'Salta abriendo piernas y subiendo los brazos.', 'Vuelve saltando a la posición inicial.'], error: 'Caer con los talones. Usa la punta del pie.' }),
  E('pasoLateral', 'Tijera sin salto', 'cardio', ['hombros', 'gluteos', 'cuadriceps'], 1, { r: 16, spr: 1.15, lado: true, met: 4.5, dificil: 'jumpingJacks', otro: 'step jack, jumping jack sin impacto',
    pasos: ['De pie, da un paso a un lado y sube los brazos.', 'Vuelve al centro bajando los brazos.', 'Alterna los lados a buen ritmo.'], error: 'Hacerlo sin ganas: estira del todo los brazos arriba.' }),
  E('rodillasAltas', 'Rodillas arriba', 'cardio', ['flexcadera', 'cuadriceps', 'pantorrillas'], 2, { r: 25, spr: 0.75, lado: true, met: 8, salto: true, ev: ['rodillas'], facil: 'marcha', otro: 'skipping, high knees',
    pasos: ['Corre en el sitio.', 'Lleva cada rodilla a la altura de la cadera.', 'Mueve los brazos al ritmo.'], error: 'Echar el cuerpo hacia atrás.' }),
  E('marcha', 'Marcha en el sitio', 'cardio', ['flexcadera', 'cuadriceps'], 1, { r: 20, spr: 1.1, lado: true, met: 3.8, dificil: 'rodillasAltas', otro: 'caminar en el lugar',
    pasos: ['Camina sin avanzar, con la espalda alta.', 'Sube cada rodilla hasta donde te sea cómodo.', 'Balancea el brazo contrario.'], error: 'Arrastrar los pies. Levanta bien cada rodilla.' }),
  E('burpee', 'Burpee con flexión', 'cardio', ['pecho', 'cuadriceps', 'abdomen', 'hombros'], 3, { r: 8, spr: 4, met: 9, salto: true, ev: ['rodillas', 'munecas', 'hombros', 'lumbar'], facil: 'burpeeSuave', otro: 'burpee completo',
    pasos: ['Agáchate, apoya las manos y salta a plancha.', 'Haz una flexión y salta con los pies hacia las manos.', 'Ponte de pie con un salto y brazos arriba.'], error: 'Hundir la cadera al caer en plancha.' }),
  E('burpeeSuave', 'Burpee caminado', 'cardio', ['cuadriceps', 'abdomen', 'hombros'], 1, { r: 7, spr: 5.5, met: 6, ev: ['munecas', 'lumbar'], dificil: 'burpee', otro: 'burpee sin salto, sin impacto',
    pasos: ['Agáchate y apoya las manos en el suelo.', 'Lleva un pie atrás y luego el otro hasta la plancha.', 'Regresa caminando y ponte de pie con los brazos arriba.'], error: 'Doblar la espalda para bajar. Dobla las rodillas.' }),
  E('patinadores', 'Patinadores', 'cardio', ['gluteos', 'cuadriceps', 'aductores'], 2, { r: 12, spr: 1.25, lado: true, met: 7.5, salto: true, ev: ['rodillas'], facil: 'zancadaAtras', otro: 'skater jumps',
    pasos: ['Salta de lado y cae en una sola pierna.', 'La otra pierna cruza por detrás.', 'Salta al otro lado con impulso de brazos.'], error: 'Caer con la rodilla hacia adentro.', med: paso(0.5) }),
  E('boxeo', 'Boxeo de sombra', 'cardio', ['hombros', 'oblicuos', 'triceps'], 1, { r: 25, spr: 0.8, lado: true, met: 5.5, otro: 'shadow boxing, jab y recto',
    pasos: ['Un pie adelante, rodillas sueltas y manos en la cara.', 'Lanza un golpe con cada mano girando el tronco.', 'Regresa siempre a la guardia.'], error: 'Bloquear el codo al golpear. Déjalo un poco doblado.' }),
  E('escaladores', 'Escaladores', 'cardio', ['abdomen', 'flexcadera', 'hombros'], 2, { r: 18, spr: 0.95, lado: true, met: 8, ev: ['munecas'], facil: 'marcha', otro: 'mountain climbers',
    pasos: ['Colócate en plancha alta.', 'Lleva una rodilla hacia el pecho.', 'Cambia de pierna rápido, como si corrieras.'], error: 'Subir la cadera. Mantén la espalda plana.' }),
  E('oso', 'Paso del oso', 'cardio', ['abdomen', 'cuadriceps', 'hombros'], 2, { r: 10, spr: 1.3, lado: true, met: 6, ev: ['munecas'], facil: 'pajaroPerro', otro: 'bear crawl en el sitio',
    pasos: ['Apoya manos y puntas de los pies, rodillas a un palmo del suelo.', 'Adelanta una mano y el pie contrario.', 'Regresa y cambia, sin mover la espalda.'], error: 'Levantar la cadera. Imagina un vaso de agua en la espalda.' }),
  E('oruga', 'Oruga', 'cardio', ['abdomen', 'isquios', 'hombros'], 2, { r: 6, spr: 6, met: 5, ev: ['munecas'], facil: 'pinzaPie', otro: 'inchworm',
    pasos: ['De pie, baja las manos al suelo.', 'Camina con las manos hasta la plancha.', 'Regresa caminando con las manos y ponte de pie.'], error: 'Doblar mucho las rodillas al bajar.' }),
  // ---------- movilidad (dinámica) ----------
  E('gatoVaca', 'Gato y vaca', 'movilidad', ['espalda', 'lumbar', 'abdomen'], 1, { u: 'seg', r: 40, met: 2.5, ev: ['munecas'], otro: 'cat-cow',
    pasos: ['Apoya manos y rodillas.', 'Inhala: baja el vientre y mira al frente.', 'Exhala: redondea la espalda y mira tu ombligo.'], error: 'Moverte solo con el cuello. Mueve toda la columna.' }),
  E('circulosBrazos', 'Círculos de brazos', 'movilidad', ['hombros'], 1, { u: 'seg', r: 35, met: 2.8, otro: 'rotación de hombros',
    pasos: ['De pie, abre los brazos en cruz.', 'Dibuja círculos cada vez más grandes.', 'A la mitad, cambia de dirección.'], error: 'Encoger los hombros.' }),
  E('rotacionToracica', 'Rotación de espalda', 'movilidad', ['espalda', 'oblicuos', 'hombros'], 1, { u: 'seg', r: 40, lado: true, met: 2.5, ev: ['munecas'], otro: 'enhebrar la aguja, rotación torácica',
    pasos: ['En cuatro apoyos, pasa un brazo por debajo del cuerpo.', 'Ábrelo hacia el techo siguiendo la mano con la mirada.', 'Repite lento y cambia de lado.'], error: 'Girar la cadera. Solo gira el pecho.' }),
  E('mejorEstiramiento', 'Zancada con giro', 'movilidad', ['flexcadera', 'espalda', 'aductores'], 2, { u: 'seg', r: 45, lado: true, met: 3, ev: ['munecas'], otro: 'world’s greatest stretch',
    pasos: ['Da una zancada larga y apoya las manos junto al pie.', 'Abre un brazo hacia el techo girando el pecho.', 'Vuelve a apoyar y cambia de lado.'], error: 'Dejar caer la rodilla de atrás sin control.' }),
  E('angelPared', 'Ángel en la pared', 'movilidad', ['espalda', 'hombros'], 1, { u: 'seg', r: 40, met: 2.5, otro: 'wall slides',
    pasos: ['Apoya espalda, cabeza y brazos en la pared.', 'Desliza los brazos hacia arriba.', 'Baja hasta formar una W sin despegarte.'], error: 'Arquear la espalda baja para subir más.' }),
  E('cuclillas', 'Cuclillas profundas', 'movilidad', ['aductores', 'gluteos', 'pantorrillas'], 1, { u: 'seg', r: 40, met: 2.8, ev: ['rodillas'], otro: 'sentadilla profunda sostenida, malasana',
    pasos: ['Baja a cuclillas con los talones apoyados.', 'Junta las manos y empuja las rodillas con los codos.', 'Balancéate suave de lado a lado.'], error: 'Levantar los talones. Abre más los pies.', med: pies(1.2, '') }),
  E('inclinacionLateral', 'Inclinación lateral', 'movilidad', ['oblicuos', 'espalda'], 1, { u: 'seg', r: 40, lado: true, met: 2.3, otro: 'flexión lateral de pie',
    pasos: ['De pie, con los pies separados.', 'Sube un brazo e inclínate al lado contrario.', 'Respira ahí y cambia.'], error: 'Inclinarte hacia adelante. Muévete como entre dos paredes.' }),
  // ---------- estiramientos ----------
  E('cobra', 'Cobra', 'estira', ['abdomen', 'flexcadera'], 1, { u: 'seg', r: 35, met: 2.3, ev: ['lumbar', 'munecas'], otro: 'bhujangasana',
    pasos: ['Boca abajo, manos junto al pecho.', 'Estira los brazos hasta donde la cadera siga en el suelo.', 'Abre el pecho y respira.'], error: 'Forzar la espalda baja. Dobla los codos si molesta.' }),
  E('perroAbajo', 'Perro boca abajo', 'estira', ['isquios', 'pantorrillas', 'espalda'], 1, { u: 'seg', r: 40, met: 2.5, ev: ['munecas', 'hombros'], otro: 'downward dog',
    pasos: ['Desde la plancha, lleva la cadera arriba y atrás.', 'Empuja el suelo con las manos y estira la espalda.', 'Acerca un talón al suelo y luego el otro.'], error: 'Redondear la espalda por estirar las piernas. Dobla un poco las rodillas.' }),
  E('nino', 'Postura del niño', 'estira', ['espalda', 'gluteos', 'hombros'], 1, { u: 'seg', r: 40, met: 2, ev: ['rodillas'], otro: 'balasana',
    pasos: ['Siéntate sobre los talones.', 'Lleva el pecho al suelo con los brazos adelante.', 'Respira hacia la espalda.'], error: 'Tensar los hombros. Deja caer el peso.' }),
  E('flexorCadera', 'Estiramiento de cadera en zancada', 'estira', ['flexcadera', 'cuadriceps'], 1, { u: 'seg', r: 50, lado: true, met: 2.3, ev: ['rodillas'], otro: 'flexor de cadera, psoas',
    pasos: ['Apoya una rodilla en el suelo y el otro pie adelante.', 'Empuja la cadera hacia adelante.', 'Sube el brazo del lado de la rodilla apoyada.'], error: 'Arquear la espalda. Mete el ombligo antes de avanzar.' }),
  E('mariposa', 'Mariposa', 'estira', ['aductores', 'lumbar'], 1, { u: 'seg', r: 45, met: 2, otro: 'baddha konasana',
    pasos: ['Siéntate y junta las plantas de los pies.', 'Deja caer las rodillas a los lados.', 'Inclínate adelante con la espalda larga.'], error: 'Rebotar con las rodillas.' }),
  E('pinzaSentada', 'Pinza sentada', 'estira', ['isquios', 'lumbar'], 1, { u: 'seg', r: 45, met: 2, ev: ['lumbar'], otro: 'flexión adelante sentado',
    pasos: ['Siéntate con las piernas estiradas.', 'Inclínate desde la cadera hacia los pies.', 'Con cada exhalación baja un poco más.'], error: 'Tirar de los pies encorvando la espalda.' }),
  E('pinzaPie', 'Pinza de pie', 'estira', ['isquios', 'pantorrillas'], 1, { u: 'seg', r: 40, met: 2.3, ev: ['lumbar'], otro: 'tocar los pies',
    pasos: ['De pie, dobla el cuerpo desde la cadera.', 'Deja colgar cabeza y brazos.', 'Dobla un poco las rodillas si tira demasiado.'], error: 'Forzar para tocar el suelo.' }),
  E('pechoPared', 'Estiramiento de pecho en pared', 'estira', ['pecho', 'hombros', 'biceps'], 1, { u: 'seg', r: 50, lado: true, met: 2, ev: ['hombros'], otro: 'apertura de pecho',
    pasos: ['De lado a la pared, apoya la mano a la altura del hombro.', 'Gira el cuerpo hacia el lado contrario.', 'Mantén y cambia de brazo.'], error: 'Subir el hombro hacia la oreja.' }),
  E('cuadricepsPie', 'Cuádriceps de pie', 'estira', ['cuadriceps', 'flexcadera'], 1, { u: 'seg', r: 50, lado: true, met: 2.3, ev: ['rodillas'], otro: 'talón al glúteo',
    pasos: ['De pie, lleva un talón al glúteo y sujétalo.', 'Junta las rodillas y mete la cadera.', 'Usa la pared si pierdes el equilibrio.'], error: 'Abrir la rodilla hacia afuera.' }),
  E('figura4', 'Figura 4 boca arriba', 'estira', ['gluteos', 'aductores'], 1, { u: 'seg', r: 50, lado: true, met: 2, otro: 'piriforme, estiramiento de glúteo',
    pasos: ['Boca arriba, cruza un tobillo sobre la rodilla contraria.', 'Abraza el muslo y acércalo al pecho.', 'Mantén y cambia de pierna.'], error: 'Levantar la cabeza y tensar el cuello.' }),
];

export const POR_ID = Object.fromEntries(EJERCICIOS.map((e) => [e.id, e]));
export const MUSC_ANIM = Object.fromEntries(EJERCICIOS.map((e) => [e.id, e.m]));

export const GRUPOS = {
  empuje: 'Pecho y brazos', tiron: 'Espalda', piernas: 'Piernas y glúteos', abdomen: 'Abdomen',
  cardio: 'Cardio', movilidad: 'Movilidad', estira: 'Estiramientos',
};
export const NIVELES = { 1: 'Principiante', 2: 'Intermedio', 3: 'Avanzado' };
export const MUSCULOS = {
  pecho: 'Pecho', espalda: 'Espalda', hombros: 'Hombros', triceps: 'Tríceps', biceps: 'Bíceps', abdomen: 'Abdomen', oblicuos: 'Oblicuos',
  lumbar: 'Espalda baja', gluteos: 'Glúteos', cuadriceps: 'Cuádriceps', isquios: 'Isquiotibiales', aductores: 'Aductores',
  pantorrillas: 'Pantorrillas', flexcadera: 'Flexores de cadera',
};

export const videoReal = (e) => `https://www.youtube.com/results?search_query=${encodeURIComponent(`${e.n} ejercicio técnica correcta`)}`;

// Primero un lado completo y luego el otro. El resto de los que tienen `lado` alternan en cada repetición.
export const porMitades = (e) => !!e.lado && (e.u === 'seg' || ['pistola', 'puenteUnaPierna', 'pesoMuerto1P', 'planchaLateral'].includes(e.id));
