# PlantaSigma 3D

Aplicación para **Windows** y **Android (APK)** que convierte imágenes de una planta (planos, croquis o fotos de áreas y procesos) en un **modelo 3D navegable**, permite **caminar** dentro de él, **mover, rotar y escalar** equipos en 3 ejes y **optimiza la distribución automáticamente siguiendo Six Sigma, de White Belt a Black Belt**, explicando por qué cada paso genera beneficio.

Está pensada para plantas de beneficio, trilla, tostión y empaque de **café** (incluye las equivalencias saco → latas → kg → cajas de 20 kg), pero sirve para cualquier proceso.

## Qué hace

| Módulo | Funciones |
|---|---|
| 🧠 **Análisis con IA** | Carga varias imágenes. Con una clave de **Claude** (Anthropic) reconoce equipos en fotos y planos, estima medidas y posiciones y arma el 3D. Sin clave: detecta recintos y equipos en **planos/croquis** localmente y entiende descripciones en texto («2 despulpadoras, 3 tanques…»). Agregar objetos **por foto** o **por descripción**. |
| 🧊 **Modelo 3D** | Equipos procedimentales (tolva, báscula, despulpadora, tanques, lavadora, secadora silo, marquesina, trilladora, zaranda, mesa densimétrica, tostadora, empacadora, estanterías, estibas con cajas/sacos, cuarto frío, laboratorio, baños, fuente de agua, extintores, montacargas…). Zonas por colores, pasillo con flechas, flujo de material animado, muelles de recepción y despacho. Vistas: 3D orbital, **caminar en primera persona** (WASD o joystick en el celular) y plano. |
| ✋ **Edición** | Seleccionar, mover, rotar (incluye **rotación en 3 ejes**), cambiar tamaño, duplicar, eliminar, deshacer/rehacer, ajuste a retícula, catálogo de objetos, propiedades (capacidad kg/h, personal mín./máx., «fijo»). |
| 📈 **Six Sigma por belts** | **White** (5S, pasillo, seguridad) → **Yellow** (SIPOC, espagueti, flujo en línea, 8 desperdicios) → **Green** (capacidad, cuello de botella, balanceo, buffer WIP, pasillos estándar, puntos de uso, PCC, Cp/Cpk) → **Black** (SLP, optimización tipo CRAFT / celda en U, AMEF/RPN, simulación de personal, DOE, slotting ABC, Kanban, plan de control). Cada belt reordena **solo lo que existe**, muestra flechas «mueve esto aquí», métricas antes/después y la justificación de cada paso. Los objetos que usted ubicó en un lugar concreto quedan **fijos** y se respetan. |
| 🛡️ **PCC y mejoras** | Puntos Críticos de Control (HACCP) según las etapas presentes (recepción, fermentación, secado, almacenamiento, empaque, cuarto frío…), con límites, monitoreo, acción correctiva, RPN y lista de chequeo diaria. Marcadores 3D de PCC y de **puntos de mejora** (solapes, pasillos obstruidos, retrocesos, cruces, extintores lejos, cuello de botella). **Equipos faltantes** (báscula, lavamanos, baño, extintores, botiquín…) con botón para agregarlos. |
| 👷 **Personal** | Simulación de 1 persona hasta el **máximo útil** calculado según equipos, espacio y recorrido. Producción kg/h, cuello de botella, asignación por etapa, curva producción vs. personal, punto óptimo y personas necesarias para la meta. Operarios articulados que hacen el trabajo real de la línea: vacían sacos, vigilan la flotación, cambian la canasta llena, la pesan a 20 kg, arman el pallet y lo llevan con el gato al cuarto frío, rodeando muros y equipos. |
| 📦 **Inventario por gavetas** | Cada lugar de la planta se abre en 3D: la **oficina** con gavetas (reactivos con el nivel de cada frasco, equipos de medición, muestreo, catación, muestras), la **bodega** con estantes (herramientas, limpieza, repuestos, equipos, canastas, pinturas), el **cuarto frío** con un pallet por finca y sus canastas de 20 kg, EPP y empaque. Se entra tocando el rótulo en la planta, caminando («📍 Ir a…») o desde el panel. Cada cosa tiene botones **Llegó · Usé · Se dañó · Se botó · Conté**, con cantidades rápidas y deshacer; lo que no hay queda como silueta roja en su puesto. **Contar todo** recorre una gaveta ítem por ítem. Lista de compras, vencimientos, dañados, historial de movimientos y CSV. |
| 🔗 **Conexiones** | Al registrar la llegada de un lote suben los sacos por procesar; al guardar sus resultados, las canastas entran al cuarto frío con su cintillo; un análisis de °Brix y pH descuenta los reactivos usados; las latas solicitadas descuentan las canastas ocupadas. Por texto o voz: «compré 2 frascos de buffer pH 7», «se dañó un termómetro», «boté 100 mL de KCl», «salieron 5 canastas», «¿qué hay que comprar?». |
| ☕ **Producción** | «Entraron 5 sacos» → 10 latas → 136 kg → **6 cajas de 20 kg + 1 caja de 16 kg**. Registro de recepciones, envíos a producción, producción y despachos; kg/hora real o estimado, pendiente por procesar, meta diaria, takt, gráficos por hora y por día, control de peso de cajas (Cp/Cpk) y nivel sigma por DPMO. Equivalencias editables (1 saco = 2 latas, 1 lata = 13,6 kg, 1 caja = 20 kg). **Lotes por finca**: canastas de 20 kg de cereza aprovechable esperadas (100 latas ≈ 65–68 canastas, editable y ajustable con el rendimiento real), **muestreo significativo** en gramos de cereza para prensar y medir °Brix y pH, y registro de resultados por lote. |
| 🕓 **Memoria / historial** | Todo se guarda en el dispositivo. Cada análisis, orden, edición y belt crea una versión: verla, compararla lado a lado (Windows), restaurarla o **reproducir la evolución** de la planta. |
| 🎤 **Voz y texto** | Barra de órdenes en español: «coloca una fuente de agua de 1x1 m en recepción», «en esta zona me gustaría colocar un baño de 3 x 2,5 m», «mueve la secadora 1 3 metros al este», «rota la despulpadora 2 90 grados», «muéstrame la planta green belt», «simula con 6 personas», «abre el cuarto frío». En Android usa el reconocimiento de voz del teléfono; en Windows, el dictado del sistema (**Windows + H**). Con clave de Claude se entienden órdenes libres. |

## Planta real: «Planta Boquete» (modelo desde fotos)

La aplicación incluye el modelo 3D de una planta real de beneficio de cereza de café, reconstruido a partir de 60 fotos, 2 videos y la descripción del proceso: entrada con portón y ventana con reja, **cuarto frío** (puerta principal hacia la sala de proceso y puerta gris hacia la entrada), **pasillo** de 1,2 m que desemboca en la sala sin muro que sobresalga, **oficina** en un rincón pequeño justo después del quiebre del muro (nicho con prensa; mesón con pHmetro y refractómetro contra la pared y la silla mirando a la pared), baño con vestíbulo (puerta de madera; lavamanos, inodoro, ducha y ventanita), **sala de proceso** y, detrás de ella, la **bodega** (cortina de PVC, rampa y salida de emergencia). El cuarto frío está vacío, con piso de aluminio y la puerta gris al centro. Se abre sola la primera vez y las instalaciones anteriores se actualizan solas al modelo nuevo (el anterior queda en el Historial).

* **Flujo real (línea fija)**: los sacos llegan por el portón y se bajan en pallets → el gato los lleva por el pasillo a la **flotación con ozono**, donde se abren → la banda sube la cereza al **secador por aire**, pegado y perpendicular → al final del secador una persona **llena las canastas** → pallet a la izquierda → **pesaje a 20 kg** y **cintillo de color por finca** → **pallet por finca** → **cuarto frío**. Cada finca es un lote. La despulpadora está en la sala pero no es parte de esta línea; no hay zona de fermentación.
* **Línea al fondo de la sala**: la flotación y el secador están casi pegados a la pared de las ventanas, junto al filtro de azulejo azul y a ~2 m de la pared del fondo, al lado de la puerta de la bodega.
* **Bodega**: canastas guardadas, bidones, estantería de repuestos (accesorios inox, mangueras, membranas), hidrolavadora, calentador con cilindro de gas, barriles, lavavajillas, escaleras, mesa de trabajo y el tanque inox con sus chillers (guardados, no son parte de la línea). Cada belt la ordena: White baja las canastas a 7 de alto, despeja el camino a la salida y guarda ahí la escalera de la sala; Yellow marca zonas (canastas limpias, repuestos, lavado, taller, químicos aparte, equipos guardados); Green la lleva al inventario con mínimos; Black la conecta con el supermercado de canastas de quien llena (kanban). En el inventario hay un almacén «Bodega» con lo que se ve en las fotos.
* **Datos de placa**: flotación Tengsheng TS-X200E (2,6 kW, 220 V 60 Hz monofásico; soplador de burbujas PXG-0.75 de 0,75 kW, bomba de agua y generador de ozono) y secador Tengsheng TS-ZD15 (2,5 kW; 4 sopladores y 2 vibradores PT-MVE 200/1-40 de 1,8 kN). Se ven en Propiedades y en la pestaña Planta con las fotos de las placas. La capacidad de referencia es la que publica el fabricante (1000 kg/h para el TS-X200); con el pesaje como puesto más lento la línea queda en ~900 kg/h con 4 personas. Producción calcula, por lote, el tiempo de línea y la energía (5,1 kW instalados; ~0,11 kWh por canasta) y el costo si se pone el precio del kWh.
* **Flecha del flujo**: entra por el portón, va por el **pasillo** (sin pasar por el baño ni la oficina), recorre flotación, secado, llenado y pesaje, pallets por finca y cuarto frío, y vuelve a la entrada, que también es la **salida para cargar el camión a Panamá**.
* **Personal**: mínimo 3 personas constantes (flotación, llenado, pesaje) y 1 ayudante general (pallets, canastas vacías, cuarto frío y relevos); la simulación muestra la producción con 1, 2, 3 o 4 personas.
* **Pestaña 🏠 Planta**: galería de fotos (cada una con su **punto de vista en 3D**), recomendaciones de ubicación con botones *Ver* y *Agregar* (lavamanos de pedal, pediluvio, perchero de EPP con **fajas lumbares y arneses**, mesa de cintillos por finca, panel de herramientas, extintores, botiquín, casilleros, estación de limpieza, carrete para las mangueras del lavado, punto ecológico) y mejoras observadas en las fotos agrupadas por belt.
* **Belts**: en esta planta ordenan solo la **sala de proceso** y alrededor de la línea fija: puestos, puertas, oficina y paso de pallets quedan libres; cada nivel agrega los elementos que le corresponden y explica pasos propios de la planta (lavado fuera de producción, flujo en U, un lote = una finca, 3 + 1 personas, cambio rápido de finca, ergonomía con canastas de 20 kg).
* **Latas solicitadas (pestaña Producción)**: se anotan las latas pedidas a cada finca, con variedad, día, hora de recogida y color de cintillo (o por voz: «esperamos 20 latas de Finca X el miércoles a las 3:30 pm»). Para cada pedido y cada día calcula las **canastas de 20 kg que se usarían** (100 latas ≈ 65–68 canastas; 20 latas ≈ 13,3: 13 llenas + 1 de ~6 kg) y **cuántas preparar** (cada finca llena sus propias canastas), los kg, las horas de línea y si alcanzan las canastas de la planta (conteo real o el estimado del modelo 3D). La lista se ve como la de recepción: atrasados, para hoy, resto de la semana y más adelante. Con **✓ Llegó** se escribe lo que llegó de verdad y queda como lote de la finca (con su muestra para °Brix y pH); «entraron 18 latas de Finca X» hace lo mismo por voz. **Esperado contra recibido de la semana** compara lo que debía llegar hasta hoy con lo recibido, muestra lo que falta por llegar y los lotes que llegaron sin pedido. Consultas: «¿cuántas canastas necesito mañana?», «¿cuántas canastas son 80 latas?».
* **Plan de PCC y PC (Word)**: la pestaña **PCC** muestra los 7 puntos de la planta: **PCC-1** flotación con agua ozonizada, **PCC-2** cuarto frío, y **PC-1** recepción, **PC-2** secado y llenado, **PC-3** pesaje a 20 kg con cintillo, **PC-4** calidad del lote (°Brix/pH) y **PC-5** despacho. Cada uno trae el paso a paso. El botón **📄 Descargar plan de PCC y PC (Word)** genera el documento completo: cómo usarlo, alcance y equipo, diagrama de flujo, una ficha por punto (peligros, por qué se controla, límite crítico y operativo, qué se mide, equipos, antes de empezar, paso a paso, acción correctiva, verificación, seguridad y registro), 8 programas prerrequisito (agua, limpieza y desinfección, higiene, plagas, mantenimiento, calibración, químicos y residuos, trazabilidad y retiro), los valores por validar, datos de la planta, glosario y los formatos de registro R-01 a R-10 listos para imprimir. En Android se comparte con el menú del teléfono (WhatsApp, correo, Drive). El contenido está en `src/plants/boqueteHaccp.js`; desde la terminal: `node scripts/haccp-docx.mjs plan.docx`. Los límites marcados **PROPUESTO** se deben validar antes de usarlos como definitivos.
* **Mejoras propias**: lavamanos (entrada, oficina y línea), bebedero, extintores, botiquín, control de plagas, perchero de EPP, mesa de cintillos, panel de herramientas, tablero de producción y punto ecológico, ubicados según el espacio. Botón **＋ Agregar todas las mejoras** en la pestaña Planta (se puede deshacer).
* **Lavamanos y fuentes de agua (tubería)**: siempre en pared y con su espacio reservado. Ningún belt los mueve y nada puede invadir su espacio: si se mueve un equipo o una canasta encima, se corre lo mínimo; si se arrastra el lavamanos, se pega a la pared más cercana (sin tapar puertas). Black Belt compara las paredes posibles y elige la que deja el agua más cerca de los puestos.
* **Canastas solo junto al secado y al pesaje**, con un paso libre para caminar. Al recorrer la planta, las canastas, pallets y estibas **se atraviesan** (no detienen la cámara).
* **Canastas (los equipos no se mueven, las canastas sí)**: White las deja a máximo 6 de alto en carriles contra la pared; Yellow arma un supermercado de canastas vacías junto a quien llena (≈ 1 h de producción); Green lo baja a la altura de la cintura con reposición por señal (kanban) y carriles marcados; Black calcula el tamaño del supermercado y cada cuánto reponerlo con la producción real.
* **Medidas**: son estimadas con referencias de las fotos. Con **📐 Calibrar medidas** se escriben el ancho y el largo medidos con cinta y todo se ajusta a escala.

### Cómo seguir actualizando la planta

1. **Desde la app**: pestaña Planta → *📷 Agregar fotos* (se guardan en el dispositivo). Con la clave de Claude, *🤖 Actualizar la planta con fotos nuevas* compara las fotos con el modelo y propone mover, agregar o quitar equipos; usted aprueba cada cambio y queda una versión en el Historial. Sin IA, párese en el mismo punto en modo caminar y use *Ubicar donde estoy* para la foto; luego agregue o mueva equipos con ＋ o con órdenes.
2. **Desde el código**: el modelo está en `src/plants/boquete.js` (muros con vanos, recintos, zonas libres, equipos, puntos de vista de las fotos, recomendaciones y observaciones). Edite el archivo, suba `BOQUETE_VERSION` y recompile: la app ofrece *⬆ Actualizar al modelo nuevo* y conserva lo que el usuario agregó. Para otra planta, copie el archivo y regístrelo en `src/plants/index.js`.
3. **Fotos dentro de la app**: las copias reducidas van en `public/plantas/boquete/NN.jpg` y `NN-t.jpg` (miniatura). Esa carpeta y `referencias/` **no se suben al repositorio** (es público); el modelo 3D y los puntos de vista funcionan igual sin las imágenes.

### Edición Windows vs. Android

* **Windows**: calidad gráfica alta por defecto (sombras suaves, más detalle), comparación **antes/después lado a lado**, barra de herramientas completa, atajos de teclado y etiquetas. Pensada para equipos con 16–32 GB de RAM y GPU de gama baja (GT 710/730, GT 1030 o gráficos integrados): la calidad se ajusta sola si baja la fluidez.
* **Android**: interfaz táctil con hoja inferior, joystick para caminar y calidad liviana.

## Instalar

* **Windows**: ejecute `PlantaSigma3D-Setup-<versión>.exe` (o descomprima `PlantaSigma3D-Windows-<versión>.zip` y abra `PlantaSigma 3D.exe`). Como el instalador no está firmado, Windows SmartScreen puede advertir: «Más información → Ejecutar de todas formas».
* **Android**: copie el archivo `.apk` al teléfono y ábralo (permita «instalar apps de origen desconocido»). Requiere Android 8.0 o superior.

### IA (opcional)

Ajustes → *Inteligencia artificial*: pegue su clave de API de Anthropic (console.anthropic.com). Se guarda solo en el dispositivo; las imágenes se envían a la API únicamente cuando usted ejecuta un análisis. Modelo por defecto: `claude-opus-5-5` (con respaldo automático del servidor si el modelo rechaza una solicitud).

## Desarrollo

Requisitos: Node.js 24+ y, para el APK, JDK 21 y Android SDK 37.

```bash
cd PlantaSigma3D
npm install
npm run dev          # navegador en http://localhost:5173
npm test             # pruebas del optimizador, intérprete y conversiones
npm run electron     # aplicación de escritorio
npm run dist:win     # instalador de Windows en release/ (en Windows)
npm run dist:win:linux  # desde Linux: ZIP portable + instalador con makensis nativo
npm run android:apk  # APK en android/app/build/outputs/apk/debug/
```

El flujo de GitHub Actions `.github/workflows/plantasigma-build.yml` genera ambos instaladores (Actions → *Run workflow*).

### Estructura

```
src/core      catálogo de equipos y etapas, memoria (IndexedDB), proyectos y versiones
src/three     escena 3D, arquitectura (muros, vanos, recintos), modelos procedimentales, navegación, edición, personas y línea animadas, gavetas y estantes 3D
src/sim       simulación de la línea (canastas, pallets y tareas de cada persona)
src/sigma     métricas del layout, optimizador por belts, personal/capacidad, PCC, faltantes
src/ai        Claude (visión + salida estructurada), análisis local de planos, intérprete de órdenes, voz
src/prod      producción de café (unidades, cajas, estadísticas, Cp/Cpk), lotes por finca y muestreo, inventario
src/plants    plantas reales modeladas desde fotos (Boquete), calibración y fotos
src/ui        paneles, diálogos, propiedades y pestaña Planta
electron/     proceso principal de Windows
android/      proyecto nativo (Capacitor)
```

### Limitaciones conocidas

* El análisis local (sin IA) reconoce **planos y croquis**, no fotografías; para fotos se necesita la clave de Claude (se puede pegar directamente en la ventana de análisis) o describir la planta con texto. Las fotos se reducen una por una al cargarlas para no agotar la memoria del celular.
* El muestreo usa una variación supuesta entre cerezas (σ ≈ 1,5 °Brix y 0,15 de pH) y un rendimiento de jugo de 0,25 mL por gramo; son editables en *Parámetros del muestreo* y conviene ajustarlos con datos propios. El rendimiento de 65–68 canastas por 100 latas también es provisional.
* Las cantidades iniciales del inventario son de ejemplo y aparecen como «sin contar» hasta que se cuentan con **Contar todo**.
* Las capacidades (kg/h) por equipo son valores de referencia editables en Propiedades; ajústelas a sus equipos para que las estimaciones de producción y personal sean precisas.
* El APK es de depuración (firmado con clave de desarrollo): sirve para instalar directamente, no para publicar en Google Play.
