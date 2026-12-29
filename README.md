# Calistenia en casa

Aplicación para Android (APK) y web para entrenar con el propio peso, sin equipo, y para registrar caminatas, carreras y salidas en bici con el GPS del teléfono. Está en español, funciona sin conexión y no necesita cuenta: todo se guarda en el dispositivo.

## Qué hace

- **Perfil.** Edad, altura (cm o m), peso (kg o lb) y cintura. Calcula IMC, relación cintura/altura, energía diaria, la parte del peso que se mueve en cada ejercicio y la separación de manos y pies.
- **Objetivos combinables.** Pecho, brazos, espalda, piernas, abdomen, reducir grasa abdominal, bajar de peso, fuerza, músculo, resistencia y elasticidad.
- **Rutina distinta cada día.** De 10 a 60 minutos, por la mañana, por la tarde o ambas. Estilos: según objetivos, intenso tipo CrossFit (AMRAP, EMOM, tabata, contrarreloj), circuito, series y suave. Respeta molestias, saltos y nivel, y se ajusta con lo que respondes al terminar.
- **64 ejercicios con demostración animada.** Se puede pausar, ver en cámara lenta y girar. Cada ficha trae pasos, error común, versión más fácil o difícil y un enlace a videos reales en YouTube.
- **Sesión guiada.** Cronómetro, voz, pitidos y pantalla encendida.
- **Salidas con GPS.** Caminar, correr, ciclismo, senderismo y patinar: distancia, velocidad o ritmo, inclinación, desnivel, pasos, calorías, tiempos por kilómetro, metas, trazado y exportación GPX.
- **Comida.** Menú diario con cantidades, preparación y por qué ayuda a tu meta. Admite dieta pescetariana, vegetariana y vegana, y seis alergias.
- **Progreso.** Minutos por semana, racha, peso e historial.

## App de Android

`android/` contiene la app nativa. Muestra la misma interfaz, incluida dentro del APK, y le añade lo que un navegador no permite:

- **Mide con el teléfono bloqueado**, con un servicio en primer plano y una notificación con el avance y el botón de pausa.
- Usa el **sensor de pasos** del teléfono, o el acelerómetro si no lo tiene.
- Usa el **barómetro**, si existe, para medir mejor la inclinación.
- Habla con la voz de Android en español.
- **No pide permiso de internet**: los datos no pueden salir del teléfono.

Requiere Android 8 o posterior y «Android System WebView» 108 o posterior.

### Compilar

Hacen falta JDK 17 o posterior y el SDK de Android (plataforma 36), con `ANDROID_HOME` apuntando a él.

```sh
cd android
./gradlew testDebugUnitTest lintDebug   # pruebas y revisión
./gradlew assembleRelease               # app/build/outputs/apk/release/
```

Para firmar, crea `android/llave.properties` con `archivo`, `alias` y `clave`. Sin él, el APK sale sin firmar y no se puede instalar. La llave **no se sube al repositorio**: `android/.gitignore` la excluye. Android solo acepta una actualización firmada con la misma llave que la versión instalada, y con un `versionCode` mayor.

## Publicar la versión web

Es un sitio estático, sin compilación. Con GitHub Pages activo, basta con que estos archivos estén en la rama publicada. El GPS y el sensor de movimiento solo funcionan con `https://`, que Pages ya da.

En el teléfono: Android, menú de Chrome → «Instalar aplicación». iPhone, Safari → Compartir → «Agregar a inicio».

Para probarla en un computador: `python3 -m http.server` y abre `http://localhost:8000`.

## Límites que conviene conocer

- La versión web **pierde el GPS si se bloquea el teléfono o se cambia de app**. El modo bolsillo deja la pantalla en negro y evita toques sin bloquearlo. La app de Android no tiene ese límite, aunque algunas marcas cierran las apps en segundo plano si no se les quita la restricción de batería.
- La inclinación depende de que el teléfono informe la altitud. Si no lo hace, se calcula como terreno llano y se avisa.
- Pasos, calorías e inclinación son **estimaciones**. El seguimiento está probado con recorridos y sensores simulados, no con salidas reales.
- Las demostraciones son animaciones, no videos de personas.
- No reemplaza a un médico ni a un nutricionista.

## De dónde salen los números

| Dato | Método |
| --- | --- |
| Metabolismo basal | Mifflin-St Jeor |
| Calorías de la calistenia | MET × peso × tiempo. Calistenia ligera 2.8, moderada 3.8 y vigorosa 7.5 ([Compendium 2024](https://pacompendium.com/)) |
| Caminar y correr | [Ecuaciones ACSM](https://rdrr.io/cran/whippr/man/acsm_vo2.html) con velocidad y pendiente |
| Ciclismo | Potencia estimada por rodadura, pendiente y aire, con una bici de 13 kg |
| Peso en la flexión | 64 % normal y 49 % con rodillas ([Ebben et al.](https://ojs.ub.uni-konstanz.de/cpa/article/view/4457)) |
| Proteína para fuerza | Desde 1.6 g/kg ([Morton et al., 2018](https://pubmed.ncbi.nlm.nih.gov/28698222/)) |
| Cintura / altura | Menos de 0.5 ([NICE NG246](https://www.nice.org.uk/guidance/NG246/chapter/identifying-and-assessing-overweight-obesity-and-central-adiposity)) |

Sin contrastar con la fuente original: el ajuste cuesta abajo (basado en Minetti, 2002), las proporciones corporales del maniquí, los MET de los estiramientos y los valores nutricionales de los alimentos, que son aproximados.

## Código

JavaScript y Java sin dependencias. `js/` tiene la lógica (`rutina`, `comida`, `recorrido`, `energia`, `cuerpo`), las animaciones (`figura`, `poses`) y las pantallas (`vistas/`). `js/nativo.js` es el puente con Android. Pruebas: `npm test` (Node 22).

La tipografía Archivo se distribuye con licencia OFL (`fuentes/LICENCIA-OFL.txt`).
