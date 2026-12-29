// Alimentos (por 100 g de porción comestible, valores aproximados de tablas USDA) y menús.
// k kcal · p proteína · c carbohidrato · g grasa · f fibra · u [gramos, singular, plural] · x etiquetas para filtrar
// por: razón según la meta (grasa = bajar grasa · musculo = fuerza y músculo · resistencia · elasticidad)

const A = (n, k, p, c, g, f, o = {}) => ({ n, k, p, c, g, f, x: [], por: {}, ...o });
export const ALIMENTOS = {
  pollo: A('pechuga de pollo cocida', 165, 31, 0, 3.6, 0, { x: ['carne'], por: { musculo: 'El pollo aporta mucha proteína con poca grasa: es el material para reparar el músculo que entrenaste.', grasa: 'El pollo llena mucho para las calorías que tiene, y su proteína cuida tu músculo mientras bajas grasa.' } }),
  pavo: A('pechuga de pavo', 135, 28, 0, 2, 0, { x: ['carne'], por: { musculo: 'El pavo da proteína completa y magra para recuperar el músculo.', grasa: 'El pavo es proteína magra: sacia y suma pocas calorías.' } }),
  res: A('carne de res magra cocida', 190, 28, 0, 8, 0, { x: ['carne'], por: { musculo: 'La carne magra trae proteína, creatina natural y hierro, útiles para esfuerzos de fuerza.', resistencia: 'Su hierro ayuda a llevar oxígeno a los músculos en esfuerzos largos.' } }),
  atun: A('atún al agua escurrido', 116, 26, 0, 1, 0, { x: ['pescado'], por: { musculo: 'El atún es casi pura proteína: ayuda a alcanzar tu meta diaria.', grasa: 'El atún al agua tiene mucha proteína y casi nada de grasa.' } }),
  salmon: A('salmón cocido', 206, 22, 0, 12, 0, { x: ['pescado'], por: { elasticidad: 'El salmón aporta omega 3 y proteína, que apoyan la recuperación de músculos y tendones tras estirar.', musculo: 'El salmón une proteína completa y omega 3 para recuperarte mejor.', grasa: 'Las grasas del salmón sacian y sustituyen bien a carnes más grasas.' } }),
  pescado: A('pescado blanco cocido', 118, 25, 0, 2, 0, { x: ['pescado'], por: { grasa: 'El pescado blanco es de las proteínas con menos calorías: comes un buen plato y mantienes el déficit.', musculo: 'Su proteína se digiere fácil y ayuda a reconstruir músculo.' } }),
  sardinas: A('sardinas escurridas', 208, 25, 0, 11, 0, { x: ['pescado'], por: { elasticidad: 'Las sardinas dan omega 3, calcio y vitamina D para huesos y tejidos.', musculo: 'Las sardinas suman proteína y vitamina D, que participa en la función muscular.' } }),
  huevo: A('huevo', 155, 12.6, 1.1, 10.6, 0, { u: [50, 'huevo', 'huevos'], x: ['huevo'], por: { musculo: 'El huevo tiene proteína de muy buena calidad, rica en leucina, que activa la reparación muscular.', grasa: 'Desayunar o cenar huevo sacia y ayuda a picar menos después.' } }),
  tofu: A('tofu firme', 144, 17, 3, 8.7, 2, { x: ['soya'], por: { musculo: 'El tofu es proteína vegetal completa y además aporta calcio.', grasa: 'El tofu da proteína y volumen con pocas calorías.' } }),
  soyaTex: A('soya texturizada hidratada', 110, 16, 11, 0.5, 5.5, { x: ['soya'], por: { musculo: 'La soya texturizada es la proteína vegetal más concentrada para construir músculo.', grasa: 'Mucha proteína y fibra con casi nada de grasa.' } }),
  edamame: A('edamame cocido', 121, 12, 9, 5, 5, { x: ['soya'], por: { grasa: 'El edamame junta proteína y fibra, la combinación que más sacia.', musculo: 'El edamame suma proteína completa entre comidas.' } }),
  lentejas: A('lentejas cocidas', 116, 9, 20, 0.4, 7.9, { por: { grasa: 'Las lentejas tienen fibra y proteína: se digieren lento y te mantienen satisfecho.', resistencia: 'Las lentejas liberan energía despacio y aportan hierro para transportar oxígeno.', musculo: 'Las lentejas suman proteína y carbohidrato para rendir y recuperar.' } }),
  garbanzos: A('garbanzos cocidos', 164, 8.9, 27, 2.6, 7.6, { por: { grasa: 'La fibra de los garbanzos frena el hambre durante horas.', resistencia: 'Los garbanzos dan energía estable, sin subidas y bajadas.', musculo: 'Los garbanzos combinan proteína vegetal y carbohidrato para entrenar con fuerza.' } }),
  frijoles: A('frijoles negros cocidos', 132, 8.9, 24, 0.5, 8.7, { por: { grasa: 'Los frijoles son de los alimentos con más fibra: sacian y cuidan tu digestión.', resistencia: 'Los frijoles recargan energía de forma gradual y aportan magnesio y potasio.', musculo: 'Frijoles con maíz o arroz forman una proteína completa.' } }),
  yogur: A('yogur griego natural', 73, 10, 3.9, 1.9, 0, { x: ['lacteo'], por: { musculo: 'El yogur griego da caseína, una proteína de absorción lenta que alimenta el músculo por horas.', grasa: 'El yogur griego tiene el doble de proteína que el normal: sacia con pocas calorías.', elasticidad: 'Su calcio y proteína mantienen huesos y tejidos que soportan los estiramientos.' } }),
  queso: A('queso fresco bajo en grasa', 98, 12, 4, 3.8, 0, { x: ['lacteo'], por: { musculo: 'El queso fresco aporta proteína lenta y calcio.', grasa: 'Es de los quesos con menos calorías y más proteína.' } }),
  bebidaSoya: A('bebida de soya sin azúcar', 38, 3.3, 2, 1.8, 0.4, { x: ['soya'], por: { musculo: 'Es la bebida vegetal con más proteína.' } }),
  avena: A('avena en hojuelas (en seco)', 379, 13, 68, 6.5, 10, { x: ['gluten'], por: { resistencia: 'La avena libera energía poco a poco: ideal antes de moverte.', grasa: 'La avena tiene beta-glucanos, una fibra que alarga la saciedad.', musculo: 'La avena recarga el glucógeno, el combustible de las series.' } }),
  arroz: A('arroz integral cocido', 123, 2.7, 26, 1, 1.6, { por: { resistencia: 'El arroz integral llena tus reservas de glucógeno, el combustible del esfuerzo largo.', musculo: 'El arroz repone la energía de las series para que la proteína se use en reparar.' } }),
  papa: A('papa cocida con piel', 87, 1.9, 20, 0.1, 1.8, { por: { grasa: 'La papa cocida es de los alimentos que más sacian por caloría.', resistencia: 'La papa repone glucógeno y potasio, que pierdes al sudar.', musculo: 'La papa da energía para entrenar fuerte y potasio para contraer bien el músculo.' } }),
  camote: A('camote cocido', 90, 2, 21, 0.2, 3.3, { por: { resistencia: 'El camote da energía sostenida y vitamina A.', grasa: 'El camote es dulce, tiene fibra y pocas calorías: calma el antojo.', musculo: 'El camote recarga energía después de las series.' } }),
  platano: A('plátano cocido', 116, 0.8, 31, 0.2, 2.3, { por: { resistencia: 'El plátano aporta carbohidrato y potasio para esfuerzos largos.', musculo: 'El plátano da la energía que necesitan tus series.' } }),
  yuca: A('yuca cocida', 150, 1.2, 36, 0.3, 1.7, { por: { resistencia: 'La yuca es carbohidrato denso: buena recarga antes o después de salir.', musculo: 'La yuca aporta energía para entrenar con intensidad.' } }),
  quinoa: A('quinoa cocida', 120, 4.4, 21, 1.9, 2.8, { por: { resistencia: 'La quinoa da carbohidrato lento, hierro y magnesio.', musculo: 'La quinoa tiene todos los aminoácidos esenciales, algo raro en un grano.', grasa: 'La quinoa sacia más que el arroz blanco por su proteína y fibra.' } }),
  pan: A('pan integral', 247, 13, 41, 3.4, 7, { u: [35, 'rebanada', 'rebanadas'], x: ['gluten'], por: { resistencia: 'El pan integral da energía rápida de usar y con fibra.', grasa: 'La versión integral triplica la fibra del pan blanco.' } }),
  tortilla: A('tortilla de maíz', 218, 5.7, 45, 2.9, 6.3, { u: [25, 'tortilla', 'tortillas'], por: { resistencia: 'La tortilla de maíz aporta carbohidrato y calcio.', grasa: 'La tortilla de maíz tiene porción fija: es fácil controlar la cantidad.' } }),
  pasta: A('pasta integral cocida', 149, 6, 30, 1.7, 3.9, { x: ['gluten'], por: { resistencia: 'La pasta integral carga tus reservas de energía para esfuerzos largos.', musculo: 'La pasta repone el glucógeno que gastan las series.' } }),
  banana: A('banana', 89, 1.1, 23, 0.3, 2.6, { u: [115, 'banana', 'bananas'], por: { resistencia: 'La banana da energía rápida y potasio, justo antes o después de salir.' } }),
  manzana: A('manzana', 52, 0.3, 14, 0.2, 2.4, { u: [170, 'manzana', 'manzanas'], por: { grasa: 'La manzana entera obliga a masticar y su pectina sacia.' } }),
  fresas: A('fresas', 32, 0.7, 7.7, 0.3, 2, { por: { elasticidad: 'Las fresas tienen vitamina C, necesaria para fabricar colágeno en tendones y ligamentos.', grasa: 'Las fresas son dulces y tienen muy pocas calorías.' } }),
  naranja: A('naranja', 47, 0.9, 12, 0.1, 2.4, { u: [140, 'naranja', 'naranjas'], por: { elasticidad: 'La naranja da vitamina C para formar colágeno, la base de tendones y ligamentos.', resistencia: 'La naranja hidrata y aporta azúcar natural.' } }),
  papaya: A('papaya', 43, 0.5, 11, 0.3, 1.7, { por: { elasticidad: 'La papaya cubre tu vitamina C del día, clave para el colágeno.', grasa: 'La papaya tiene mucho volumen y pocas calorías.' } }),
  pina: A('piña', 50, 0.5, 13, 0.1, 1.4, { por: { elasticidad: 'La piña aporta vitamina C y manganeso para tejidos y articulaciones.' } }),
  kiwi: A('kiwi', 61, 1.1, 15, 0.5, 3, { u: [75, 'kiwi', 'kiwis'], por: { elasticidad: 'El kiwi tiene más vitamina C que la naranja: ayuda a formar colágeno.' } }),
  aguacate: A('aguacate (palta)', 160, 2, 8.5, 14.7, 6.7, { por: { elasticidad: 'El aguacate da grasas buenas y vitamina E, que protege las células.', grasa: 'Un poco de aguacate hace la comida más saciante.' } }),
  aceite: A('aceite de oliva', 884, 0, 0, 100, 0, { u: [5, 'cucharadita', 'cucharaditas'], por: { elasticidad: 'El aceite de oliva aporta grasas antiinflamatorias.' } }),
  almendras: A('almendras', 579, 21, 22, 50, 12.5, { x: ['nueces'], por: { elasticidad: 'Las almendras tienen magnesio y vitamina E, que ayudan al músculo a relajarse y recuperarse.', musculo: 'Las almendras suman energía y magnesio para contraer el músculo.' } }),
  nueces: A('nueces', 654, 15, 14, 65, 6.7, { x: ['nueces'], por: { elasticidad: 'Las nueces son una fuente vegetal de omega 3.' } }),
  mani: A('crema de maní natural', 590, 25, 20, 50, 6, { x: ['nueces'], u: [16, 'cucharada', 'cucharadas'], por: { musculo: 'La crema de maní concentra energía y proteína en poca cantidad.' } }),
  chia: A('semillas de chía', 486, 17, 42, 31, 34, { u: [12, 'cucharada', 'cucharadas'], por: { grasa: 'La chía absorbe agua y forma un gel que alarga la saciedad.', elasticidad: 'La chía aporta omega 3 vegetal.', resistencia: 'La chía ayuda a retener agua y mantenerte hidratado.' } }),
  calabaza: A('semillas de calabaza', 559, 30, 11, 49, 6, { por: { musculo: 'Las semillas de calabaza dan proteína, zinc y magnesio.', elasticidad: 'Su magnesio participa en la relajación del músculo.', resistencia: 'Aportan hierro y magnesio, que se gastan con el sudor.' } }),
  hummus: A('hummus', 166, 8, 14, 9.6, 6, { por: { grasa: 'El hummus reemplaza salsas y quesos con más fibra y menos calorías.' } }),
  brocoli: A('brócoli cocido', 35, 2.4, 7, 0.4, 3.3, { por: { grasa: 'El brócoli llena el plato con muy pocas calorías.', elasticidad: 'El brócoli tiene vitaminas C y K para tejidos y huesos.' } }),
  espinaca: A('espinaca', 23, 2.9, 3.6, 0.4, 2.2, { por: { resistencia: 'La espinaca tiene nitratos naturales, que mejoran el flujo de sangre al músculo.', elasticidad: 'La espinaca da magnesio, que ayuda a relajar el músculo.' } }),
  ensalada: A('ensalada de hojas, tomate y pepino', 18, 1, 3.7, 0.2, 1.4, { por: { grasa: 'La ensalada suma volumen casi sin calorías: come este plato primero.' } }),
  pimiento: A('pimiento (morrón)', 31, 1, 6, 0.3, 2.1, { por: { elasticidad: 'El pimiento rojo es de los alimentos con más vitamina C, necesaria para el colágeno.' } }),
  zanahoria: A('zanahoria', 38, 0.9, 9, 0.2, 2.8, { por: { grasa: 'La zanahoria es crujiente, dulce y con mucha fibra.' } }),
  remolacha: A('remolacha cocida', 44, 1.7, 10, 0.2, 2, { por: { resistencia: 'La remolacha es rica en nitratos, que ayudan a gastar menos oxígeno a la misma velocidad.' } }),
  calabacin: A('calabacín', 17, 1.2, 3.1, 0.3, 1, { por: { grasa: 'El calabacín da volumen al plato con casi cero calorías.' } }),
};

// Rol de cada ingrediente: P proteína, C carbohidrato, G grasa (se escalan); V fijo.
const C = (id, t, n, i, prep) => ({ id, t, n, i, prep });
export const COMIDAS = [
  C('d1', 'desayuno', 'Avena con yogur, banana y almendras', [['avena', 50, 'C'], ['yogur', 170, 'P'], ['banana', 115, 'V'], ['almendras', 12, 'G']], 'Cocina la avena con agua, deja entibiar y mezcla con el yogur. Fruta y almendras encima.'),
  C('d2', 'desayuno', 'Huevos revueltos con espinaca y tortillas', [['huevo', 100, 'P'], ['espinaca', 60, 'V'], ['tortilla', 75, 'C'], ['aguacate', 40, 'G']], 'Saltea la espinaca un minuto, añade los huevos y remueve. Sirve con las tortillas calientes.'),
  C('d3', 'desayuno', 'Tostadas de pavo y aguacate con naranja', [['pan', 70, 'C'], ['pavo', 80, 'P'], ['aguacate', 45, 'G'], ['naranja', 140, 'V']], 'Tuesta el pan, unta el aguacate y pon el pavo en láminas.'),
  C('d4', 'desayuno', 'Yogur griego con fresas, avena y chía', [['yogur', 230, 'P'], ['fresas', 150, 'V'], ['avena', 35, 'C'], ['chia', 12, 'G']], 'Mezcla todo la noche anterior y guárdalo en la nevera.'),
  C('d5', 'desayuno', 'Revuelto de tofu y pimiento con tortillas', [['tofu', 150, 'P'], ['pimiento', 80, 'V'], ['tortilla', 75, 'C'], ['aguacate', 35, 'G']], 'Desmenuza el tofu y saltéalo con el pimiento, sal y cúrcuma o comino.'),
  C('d6', 'desayuno', 'Avena con bebida de soya, manzana y maní', [['avena', 55, 'C'], ['bebidaSoya', 300, 'P'], ['manzana', 170, 'V'], ['mani', 16, 'G']], 'Cuece la avena en la bebida de soya. Añade manzana en cubos y la crema de maní.'),
  C('d7', 'desayuno', 'Frijoles con tortillas, queso fresco y piña', [['frijoles', 120, 'C'], ['queso', 100, 'P'], ['tortilla', 50, 'C'], ['pina', 120, 'V']], 'Calienta los frijoles, sirve con el queso y las tortillas. La piña de postre.'),
  C('d8', 'desayuno', 'Plátano cocido con huevos y papaya', [['platano', 130, 'C'], ['huevo', 100, 'P'], ['papaya', 180, 'V'], ['aceite', 3, 'G']], 'Hierve el plátano 15 minutos. Haz los huevos a la plancha con poco aceite.'),
  C('d9', 'desayuno', 'Bol de quinoa con kiwi, chía y semillas', [['quinoa', 180, 'C'], ['kiwi', 150, 'V'], ['calabaza', 28, 'P'], ['chia', 12, 'G']], 'Usa quinoa ya cocida, caliéntala con canela y agrega el resto.'),
  C('d10', 'desayuno', 'Garbanzos salteados con camote y espinaca', [['garbanzos', 150, 'P'], ['camote', 130, 'C'], ['espinaca', 70, 'V'], ['aceite', 5, 'G']], 'Dora los garbanzos con el camote cocido en cubos y agrega la espinaca al final.'),

  C('a1', 'almuerzo', 'Pollo a la plancha con arroz y brócoli', [['pollo', 140, 'P'], ['arroz', 170, 'C'], ['brocoli', 150, 'V'], ['aceite', 7, 'G']], 'Marca el pollo 5 minutos por lado. Brócoli al vapor con limón.'),
  C('a2', 'almuerzo', 'Lentejas guisadas con arroz y zanahoria', [['lentejas', 260, 'P'], ['arroz', 110, 'C'], ['zanahoria', 100, 'V'], ['ensalada', 120, 'V'], ['aceite', 8, 'G']], 'Guisa las lentejas con zanahoria, ajo y comino. Ensalada aparte con limón: su vitamina C ayuda a absorber el hierro.'),
  C('a3', 'almuerzo', 'Salmón con papas y espinaca', [['salmon', 140, 'P'], ['papa', 230, 'C'], ['espinaca', 100, 'V'], ['aceite', 4, 'G']], 'Salmón a la plancha con la piel hacia abajo. Papas cocidas y espinaca salteada.'),
  C('a4', 'almuerzo', 'Bol de quinoa, garbanzos, pimiento y aguacate', [['garbanzos', 160, 'P'], ['quinoa', 150, 'C'], ['pimiento', 100, 'V'], ['ensalada', 100, 'V'], ['aguacate', 60, 'G']], 'Todo frío en un bol con limón, sal y cilantro.'),
  C('a5', 'almuerzo', 'Res salteada con camote y ensalada', [['res', 130, 'P'], ['camote', 220, 'C'], ['ensalada', 180, 'V'], ['aceite', 5, 'G']], 'Corta la carne en tiras y saltea a fuego alto 3 minutos.'),
  C('a6', 'almuerzo', 'Pescado blanco con yuca y ensalada', [['pescado', 170, 'P'], ['yuca', 150, 'C'], ['ensalada', 180, 'V'], ['aceite', 8, 'G']], 'Pescado al horno con ajo y limón, 12 minutos. Yuca hervida.'),
  C('a7', 'almuerzo', 'Pasta integral con atún y calabacín', [['atun', 130, 'P'], ['pasta', 190, 'C'], ['calabacin', 150, 'V'], ['aceite', 9, 'G']], 'Saltea el calabacín, añade tomate, el atún y la pasta cocida.'),
  C('a8', 'almuerzo', 'Boloñesa de soya con arroz', [['soyaTex', 200, 'P'], ['arroz', 160, 'C'], ['pimiento', 80, 'V'], ['ensalada', 120, 'V'], ['aceite', 10, 'G']], 'Hidrata la soya, saltéala con tomate, pimiento y orégano.'),
  C('a9', 'almuerzo', 'Tofu salteado con arroz y brócoli', [['tofu', 200, 'P'], ['arroz', 160, 'C'], ['brocoli', 160, 'V'], ['aceite', 4, 'G']], 'Seca el tofu, dóralo en cubos y agrega el brócoli con jengibre.'),
  C('a10', 'almuerzo', 'Tacos de pollo y frijoles', [['pollo', 110, 'P'], ['frijoles', 100, 'C'], ['tortilla', 75, 'C'], ['ensalada', 120, 'V'], ['aguacate', 50, 'G']], 'Deshebra el pollo, calienta los frijoles y arma los tacos.'),

  C('c1', 'cena', 'Tortilla de calabacín con papa', [['huevo', 150, 'P'], ['calabacin', 150, 'V'], ['papa', 150, 'C'], ['ensalada', 100, 'V']], 'Saltea calabacín y papa cocida, agrega el huevo batido y cuaja a fuego bajo.'),
  C('c2', 'cena', 'Sopa de lentejas con camote', [['lentejas', 250, 'P'], ['camote', 120, 'C'], ['espinaca', 60, 'V'], ['aceite', 8, 'G']], 'Hierve todo con cebolla y ajo. Tritura la mitad para que quede cremosa.'),
  C('c3', 'cena', 'Pescado al horno con verduras y papa', [['pescado', 170, 'P'], ['papa', 170, 'C'], ['pimiento', 100, 'V'], ['calabacin', 120, 'V'], ['aceite', 8, 'G']], 'Todo en la misma bandeja, 20 minutos a 200 °C.'),
  C('c4', 'cena', 'Ensalada tibia de garbanzos y aguacate', [['garbanzos', 190, 'P'], ['pimiento', 100, 'V'], ['ensalada', 180, 'V'], ['aguacate', 60, 'G'], ['quinoa', 60, 'C']], 'Dora los garbanzos con pimentón y sírvelos sobre la ensalada.'),
  C('c5', 'cena', 'Pavo con ensalada tibia de papa', [['pavo', 140, 'P'], ['papa', 200, 'C'], ['ensalada', 180, 'V'], ['aceite', 9, 'G']], 'Papa cocida en cubos con mostaza, ensalada y pavo a la plancha.'),
  C('c6', 'cena', 'Tofu con verduras y quinoa', [['tofu', 180, 'P'], ['quinoa', 130, 'C'], ['calabacin', 120, 'V'], ['zanahoria', 80, 'V'], ['aceite', 3, 'G']], 'Saltea las verduras a fuego alto y agrega el tofu dorado.'),
  C('c7', 'cena', 'Sardinas con pan integral y ensalada', [['sardinas', 110, 'P'], ['pan', 70, 'C'], ['ensalada', 220, 'V']], 'Tuesta el pan, pon las sardinas con limón y acompaña con la ensalada.'),
  C('c8', 'cena', 'Tacos de frijoles, calabacín y aguacate', [['frijoles', 200, 'P'], ['tortilla', 75, 'C'], ['calabacin', 150, 'V'], ['aguacate', 50, 'G']], 'Saltea el calabacín con comino, mezcla con los frijoles y arma los tacos.'),
  C('c9', 'cena', 'Sopa de pollo con verduras y papa', [['pollo', 130, 'P'], ['papa', 180, 'C'], ['zanahoria', 100, 'V'], ['calabacin', 100, 'V'], ['aceite', 6, 'G']], 'Hierve el pollo con las verduras 25 minutos y deshébralo.'),
  C('c10', 'cena', 'Ensalada de remolacha, edamame y quinoa', [['edamame', 170, 'P'], ['remolacha', 130, 'V'], ['quinoa', 120, 'C'], ['ensalada', 100, 'V'], ['calabaza', 12, 'G']], 'Mezcla todo con limón y aceite. Puedes dejarla lista el día anterior.'),
  C('c11', 'cena', 'Picadillo de soya con papa', [['soyaTex', 190, 'P'], ['papa', 180, 'C'], ['zanahoria', 80, 'V'], ['aceite', 9, 'G']], 'Saltea la soya hidratada con tomate, zanahoria y papa cocida.'),

  C('m1', 'merienda', 'Yogur griego con fresas', [['yogur', 200, 'P'], ['fresas', 120, 'V']], 'Listo en un minuto. Canela si quieres más sabor.'),
  C('m2', 'merienda', 'Manzana con crema de maní', [['manzana', 170, 'V'], ['mani', 16, 'P']], 'Corta la manzana en gajos y unta.'),
  C('m3', 'merienda', 'Banana con almendras', [['banana', 115, 'V'], ['almendras', 15, 'P']], 'Buena 45 minutos antes de entrenar.'),
  C('m4', 'merienda', 'Zanahoria con hummus', [['zanahoria', 130, 'V'], ['hummus', 60, 'P']], 'Corta la zanahoria en bastones.'),
  C('m5', 'merienda', 'Queso fresco con piña', [['queso', 120, 'P'], ['pina', 130, 'V']], 'Piña fresca, no en almíbar.'),
  C('m6', 'merienda', 'Huevo cocido con naranja', [['huevo', 50, 'P'], ['naranja', 140, 'V']], 'Hierve varios huevos y tenlos listos en la nevera.'),
  C('m7', 'merienda', 'Edamame con limón', [['edamame', 130, 'P'], ['kiwi', 75, 'V']], 'Cinco minutos en agua hirviendo, sal y limón. El kiwi de postre.'),
  C('m8', 'merienda', 'Garbanzos crujientes', [['garbanzos', 90, 'P'], ['naranja', 140, 'V']], 'Hornéalos con pimentón 25 minutos a 200 °C.'),
  C('m9', 'merienda', 'Naranja con semillas de calabaza', [['naranja', 140, 'V'], ['calabaza', 18, 'P']], 'Tuesta las semillas dos minutos en la sartén.'),
];

export const DIETAS = { todo: 'Como de todo', pescetariana: 'Pescado, sin carne', vegetariana: 'Vegetariana', vegana: 'Vegana' };
export const ALERGIAS = { lacteo: 'Lácteos', gluten: 'Gluten', nueces: 'Frutos secos y maní', huevo: 'Huevo', pescado: 'Pescado', soya: 'Soya' };
const VETO = { todo: [], pescetariana: ['carne'], vegetariana: ['carne', 'pescado'], vegana: ['carne', 'pescado', 'huevo', 'lacteo'] };
export const TIEMPOS = { desayuno: 'Desayuno', almuerzo: 'Almuerzo', merienda: 'Merienda', merienda2: 'Segunda merienda', cena: 'Cena' };
// Con metas altas de energía se reparte en cinco comidas para que las porciones sigan siendo razonables.
const reparte = (kcal) => (kcal > 2500 ? { desayuno: 0.24, almuerzo: 0.3, merienda: 0.11, merienda2: 0.1, cena: 0.25 } : { desayuno: 0.27, almuerzo: 0.34, merienda: 0.11, cena: 0.28 });

export const permitida = (c, p) => { const v = [...VETO[p.dieta], ...p.alergias]; return c.i.every(([a]) => !ALIMENTOS[a].x.some((t) => v.includes(t))); };
export const opciones = (tipo, p) => COMIDAS.filter((c) => c.t === tipo && permitida(c, p));

export const macros = (items) => items.reduce((s, { id, gr }) => { const a = ALIMENTOS[id], q = gr / 100; return { k: s.k + a.k * q, p: s.p + a.p * q, c: s.c + a.c * q, g: s.g + a.g * q, f: s.f + a.f * q }; }, { k: 0, p: 0, c: 0, g: 0, f: 0 });

function redondea(id, gr) {
  const u = ALIMENTOS[id].u;
  if (u) { const paso = u[0] >= 100 ? 1 : ['huevo', 'tortilla'].includes(id) ? 1 : 0.5; return Math.max(paso, Math.round(gr / u[0] / paso) * paso) * u[0]; }
  const q = gr >= 100 ? 10 : 5; return Math.max(q, Math.round(gr / q) * q);
}

// Ajusta las porciones para acercarse a las calorías y proteína de esa comida.
export function sirve(c, kcal, prot) {
  const items = c.i.map(([id, gr, rol]) => ({ id, gr, rol }));
  const de = (r) => items.filter((x) => x.rol === r), esc = (l, k) => l.forEach((x) => { x.gr *= k; });
  const lim = (x, a, b) => Math.max(a, Math.min(b, x));
  const solo = c.t === 'merienda';
  if (solo) { const v = macros(de('V')).k, q = macros(de('P')).k; esc(de('P'), lim((kcal - v) / q, 0.6, 3)); } else {
    const otros = macros(items.filter((x) => x.rol !== 'P')).p, pp = macros(de('P')).p;
    esc(de('P'), lim((prot - otros) / pp, 0.7, kcal > 850 ? 2.1 : 1.75));
    for (let i = 0; i < 2; i++) { const falta = kcal - macros(items).k, kc = macros(de('C')).k; if (kc) esc(de('C'), lim(1 + falta / kc, i ? 0.8 : 0.35, i ? 1.25 : 2.8)); }
    const falta = kcal - macros(items).k, kg = macros(de('G')).k; if (kg) esc(de('G'), lim(1 + falta / kg, 0.5, 2.5));
  }
  items.forEach((x) => { x.gr = redondea(x.id, x.gr); });
  return { ...c, items, m: macros(items) };
}

export function cantidad({ id, gr }) {
  const a = ALIMENTOS[id];
  if (a.u) {
    const n = gr / a.u[0], ent = Math.floor(n), med = n - ent >= 0.4;
    const t = `${ent || ''}${med ? (ent ? ' ½' : '½') : ''} ${n > 1 ? a.u[2] : a.u[1]}`.trim();
    return ['cucharadita', 'cucharada', 'rebanada'].includes(a.u[1]) ? `${t} (${Math.round(gr)} g)` : t;
  }
  return id === 'bebidaSoya' ? `${gr} ml` : `${gr} g`;
}
export const unidadPropia = (id) => ['huevo', 'tortilla', 'banana', 'manzana', 'naranja', 'kiwi'].includes(id);

export function metasComida(o) {
  const m = [];
  if (o.some((x) => ['grasa', 'peso'].includes(x))) m.push('grasa');
  if (o.some((x) => ['fuerza', 'musculo', 'pecho', 'brazos', 'espalda', 'piernas', 'abdomen'].includes(x))) m.push('musculo');
  if (o.includes('resistencia')) m.push('resistencia');
  if (o.includes('elasticidad')) m.push('elasticidad');
  return m;
}
export const META_TXT = { grasa: 'Bajar grasa', musculo: 'Fuerza y músculo', resistencia: 'Resistencia', elasticidad: 'Elasticidad' };

// Hasta dos razones, una por meta, de alimentos distintos.
export function razones(c, metas) {
  const r = [], usados = new Set();
  for (const m of metas) { const it = c.items.find((x) => ALIMENTOS[x.id].por[m] && !usados.has(x.id)); if (it) { usados.add(it.id); r.push({ meta: m, t: ALIMENTOS[it.id].por[m] }); } }
  if (!r.length) { const it = c.items.find((x) => Object.keys(ALIMENTOS[x.id].por).length); const [m, t] = Object.entries(ALIMENTOS[it.id].por)[0]; r.push({ meta: m, t }); }
  return r.slice(0, 2);
}

const dia0 = Date.UTC(2024, 0, 1);
// cambios: { 'fecha|tipo': n } avanza n opciones. Días seguidos dan platos distintos si hay más de una opción.
export function menu(p, nut, fecha, cambios = {}) {
  const [a, m, d] = fecha.split('-').map(Number), n = Math.round((Date.UTC(a, m - 1, d) - dia0) / 864e5);
  const metas = metasComida(p.objetivos);
  const PARTE = reparte(nut.kcal);
  let restK = nut.kcal, restP = nut.prot, resto = 1;
  // La merienda se fija primero porque es la que menos se puede ajustar.
  const listo = {};
  for (const t of ['merienda', 'merienda2', 'desayuno', 'cena', 'almuerzo']) {
    if (!PARTE[t]) continue;
    const l = opciones(t === 'merienda2' ? 'merienda' : t, p);
    if (!l.length) { resto -= PARTE[t]; continue; }
    const L = l.length, paso = L < 6 ? 1 : [3, 4, 5].find((x) => L % x) ?? 1;
    const mov = (t === 'merienda2' ? 1 + (L > 4) : 0) + (cambios[`${fecha}|${t}`] ?? 0), f = PARTE[t] / resto;
    // Entre tres platos seguidos de la rueda se queda el que mejor cumple la proteína y las metas.
    // El paso de un día a otro es de 3 o más, así que dos días seguidos no coinciden.
    const ventana = L >= paso + 3 && paso >= 3 && !t.startsWith('merienda') ? 3 : 1;
    const op = Array.from({ length: ventana }, (_, i) => sirve(l[(((n * paso + i) % L) + L) % L], restK * f, restP * f));
    const nota = (c) => Math.min(1, c.m.p / (restP * f || 1)) * 3 - Math.abs(c.m.k - restK * f) / (restK * f) * 2 + puntos(c, metas) * 0.12;
    let s = op.reduce((x, y) => (nota(y) > nota(x) ? y : x));
    if (mov) s = sirve(l[(((l.findIndex((c) => c.id === s.id) + mov) % L) + L) % L], restK * f, restP * f);
    restK -= s.m.k; restP = Math.max(0, restP - s.m.p); resto -= PARTE[t]; listo[t] = { ...s, tiempo: t, por: razones(s, metas), hay: L };
  }
  const comidas = Object.keys(TIEMPOS).filter((t) => listo[t]).map((t) => listo[t]);
  return { comidas, total: macros(comidas.flatMap((c) => c.items)) };
}
const puntos = (c, metas) => c.i.reduce((s, [id]) => s + metas.filter((m) => ALIMENTOS[id].por[m]).length, 0);

export function estrategia(p, nut) {
  const metas = metasComida(p.objetivos), r = [];
  if (nut.bajar) r.push(['Come un poco menos de lo que gastas', `Tu plan queda unas ${Math.abs(nut.dif)} kcal por debajo de tu gasto diario. Así el cuerpo usa grasa guardada. No se puede elegir de dónde sale: el abdomen baja junto con el resto.`]);
  else if (nut.subir) r.push(['Come un poco más de lo que gastas', `Son unas ${nut.dif} kcal extra al día para que haya energía con que construir músculo, sin acumular mucha grasa.`]);
  else r.push(['Mantén tu energía', 'Comes lo mismo que gastas: energía estable para entrenar y recuperar.']);
  if (metas.includes('musculo') || metas.includes('grasa')) r.push([`${nut.prot} g de proteína al día`, `Repártela en cada comida (unos ${Math.round(nut.prot * 0.3)} g en las principales). La proteína repara el músculo y es lo que más quita el hambre.`]);
  if (metas.includes('resistencia')) r.push([`${nut.carb} g de carbohidrato al día`, 'Es el combustible principal al correr o pedalear. Come la mayor parte unas 2-3 horas antes de salir y en la comida siguiente.']);
  if (metas.includes('elasticidad')) r.push(['Vitamina C, omega 3 y agua', 'La elasticidad se gana estirando, no comiendo. La comida ayuda a mantener sanos tendones y ligamentos: la vitamina C participa en formar colágeno.']);
  if (metas.includes('grasa')) r.push([`${nut.fibra} g de fibra`, 'Verdura, legumbre y fruta entera alargan la saciedad. Reduce refrescos, jugos y alcohol: suman calorías sin llenar.']);
  return r;
}
