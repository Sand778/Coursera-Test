# Calistenia en casa

Aplicación web para entrenar con el propio peso, sin equipo, y para registrar caminatas, carreras y salidas en bici con el GPS del teléfono. Está en español, funciona sin conexión y no necesita cuenta: todo se guarda en el dispositivo.

## Qué hace

- **Perfil.** Edad, altura (cm o m), peso (kg o lb) y cintura. Calcula IMC, relación cintura/altura, energía diaria, la parte del peso que se mueve en cada ejercicio y la separación de manos y pies.
- **Objetivos combinables.** Pecho, brazos, espalda, piernas, abdomen, reducir grasa abdominal, bajar de peso, fuerza, músculo, resistencia y elasticidad.
- **Rutina distinta cada día.** De 10 a 60 minutos, por la mañana, por la tarde o ambas. Estilos: según objetivos, intenso tipo CrossFit (AMRAP, EMOM, tabata, contrarreloj), circuito, series y suave. Respeta molestias, saltos y nivel, y se ajusta con lo que respondes al terminar.
- **64 ejercicios con demostración animada.** Se puede pausar, ver en cámara lenta y girar. Cada ficha trae pasos, error común, versión más fácil o difícil y un enlace a videos reales en YouTube.
- **Sesión guiada.** Cronómetro, voz, pitidos y pantalla encendida.
- **Salidas con GPS.** Caminar, correr, ciclismo, senderismo y patinar: distancia, velocidad o ritmo, inclinación, desnivel, pasos, calorías, tiempos por kilómetro, metas, trazado y exportación GPX.
- **Comida.** Menú diario con cantidades, preparación y por qué ayuda a tu meta. Admite dieta pescetariana, vegetariana y vegana, y seis alergias.
- **Progreso.** Minutos por semana, racha, peso e historial.

## Publicarla

Es un sitio estático, sin compilación. Con GitHub Pages activo, basta con que estos archivos estén en la rama publicada. El GPS y el sensor de movimiento solo funcionan con `https://`, que Pages ya da.

En el teléfono: Android, menú de Chrome → «Instalar aplicación». iPhone, Safari → Compartir → «Agregar a inicio».

Para probarla en un computador: `python3 -m http.server` y abre `http://localhost:8000`.

## Límites que conviene conocer

- Una app web **pierde el GPS si se bloquea el teléfono o se cambia de app**. El modo bolsillo deja la pantalla en negro y evita toques sin bloquearlo. Registrar con la pantalla apagada exigiría una app nativa.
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

JavaScript sin dependencias. `js/` tiene la lógica (`rutina`, `comida`, `recorrido`, `energia`, `cuerpo`), las animaciones (`figura`, `poses`) y las pantallas (`vistas/`). Pruebas: `npm test` (Node 22).

La tipografía Archivo se distribuye con licencia OFL (`fuentes/LICENCIA-OFL.txt`).
