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
| 👷 **Personal** | Simulación de 1 persona hasta el **máximo útil** calculado según equipos, espacio y recorrido. Producción kg/h, cuello de botella, asignación por etapa, curva producción vs. personal, punto óptimo y personas necesarias para la meta. Operarios animados en sus puestos y personal de transporte caminando con sacos. |
| 📦 **Inventario 3D** | Almacenes interactivos: seguridad (EPP), herramientas, equipos de laboratorio, reactivos, cuarto frío (temperatura/humedad), materia prima y producto terminado. Se entra desde el panel o **caminando** hasta el almacén. Ajustes por botones, texto o voz («saca 2 cascos», «¿cuántos guantes hay?»); las unidades entran y salen animadas. Alertas de reposición y exportación CSV. |
| ☕ **Producción** | «Entraron 5 sacos» → 10 latas → 136 kg → **6 cajas de 20 kg + 1 caja de 16 kg**. Registro de recepciones, envíos a producción, producción y despachos; kg/hora real o estimado, pendiente por procesar, meta diaria, takt, gráficos por hora y por día, control de peso de cajas (Cp/Cpk) y nivel sigma por DPMO. Equivalencias editables (1 saco = 2 latas, 1 lata = 13,6 kg, 1 caja = 20 kg). |
| 🕓 **Memoria / historial** | Todo se guarda en el dispositivo. Cada análisis, orden, edición y belt crea una versión: verla, compararla lado a lado (Windows), restaurarla o **reproducir la evolución** de la planta. |
| 🎤 **Voz y texto** | Barra de órdenes en español: «coloca una fuente de agua de 1x1 m en recepción», «en esta zona me gustaría colocar un baño de 3 x 2,5 m», «mueve la secadora 1 3 metros al este», «rota la despulpadora 2 90 grados», «muéstrame la planta green belt», «simula con 6 personas», «abre el cuarto frío». En Android usa el reconocimiento de voz del teléfono; en Windows, el dictado del sistema (**Windows + H**). Con clave de Claude se entienden órdenes libres. |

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
src/three     escena 3D, modelos procedimentales, navegación, edición, personal animado, almacén 3D
src/sigma     métricas del layout, optimizador por belts, personal/capacidad, PCC, faltantes
src/ai        Claude (visión + salida estructurada), análisis local de planos, intérprete de órdenes, voz
src/prod      producción de café (unidades, cajas, estadísticas, Cp/Cpk) e inventario
src/ui        paneles, diálogos y propiedades
electron/     proceso principal de Windows
android/      proyecto nativo (Capacitor)
```

### Limitaciones conocidas

* El análisis local (sin IA) reconoce **planos y croquis**, no fotografías; para fotos se necesita la clave de Claude (se puede pegar directamente en la ventana de análisis) o describir la planta con texto. Las fotos se reducen una por una al cargarlas para no agotar la memoria del celular.
* Las capacidades (kg/h) por equipo son valores de referencia editables en Propiedades; ajústelas a sus equipos para que las estimaciones de producción y personal sean precisas.
* El APK es de depuración (firmado con clave de desarrollo): sirve para instalar directamente, no para publicar en Google Play.
