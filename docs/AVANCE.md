# Avance de RutaMall+

Para continuar: lee primero [`INSTRUCCIONES.md`](INSTRUCCIONES.md) y después esta hoja.

| Fase | Estado |
|---|---|
| 0 · Punto de partida | Lista |
| 1 · Ordenar sin cambiar el comportamiento | Lista |
| 2 · Errores y reglas | Lista |
| 3 · Configuración e interruptores | Lista |
| 4 · App pública nueva | Lista |
| 5 · App del Creador | Lista |
| 6 · Las piezas | Lista |
| 7 · Web y QR | Lista |
| 8 · Cierre | Pendiente |

## Fase 0 · Punto de partida

Medido sobre el commit `9333b02`, antes de tocar código:

| Qué | Resultado |
|---|---|
| Pruebas de la app | 48, todas pasan |
| `servidor/probar.sh` | Servidor correcto |
| `tools/test_actualizar.py` | Actualizador correcto |
| `tools/test_datos.py` | Datos correctos |
| APK de versión (ARM) | 21.964.002 bytes |
| Capturas | 37 pantallas guardadas para comparar en la fase 1 |

Los errores E1 a E11 del encargo siguen presentes en este punto.

## Fase 1 · Ordenar sin cambiar el comportamiento

- Módulos `:nucleo` y `:app`. El APK copia los mapas de `data/v1/` al compilar.
- Formato con Spotless y ktfmt; `./gradlew revisarFormato` lo exige en el CI.
- Una pantalla por archivo, agrupadas por función en `nucleo/.../pantallas/`.
- 48 pruebas en verde. De 37 capturas, 32 son idénticas y 5 cambian solo por la hora del día («abierto» o «cerrado», vencimiento del código) y por el QR, que es aleatorio.
- Se corrigió una carrera en el cierre de las pruebas de pantallas, que las dejaba colgadas de vez en cuando.
- Queda para la fase 4: un ViewModel por pantalla y bajar de 400 líneas `Local.kt` y `Ruta.kt`, porque esas pantallas se rehacen ahí.

## Fase 2 · Errores y reglas

| Error | Prueba que fallaba sin la corrección |
|---|---|
| E2, E3 | `tools/probar_firma.sh` |
| E4 | `ErroresTest`, `ReglasTest` y `servidor/prueba.sql` |
| E5, E6, E7, E8, E10 | `ErroresTest`; E5 y E7 también en `servidor/prueba.sql` |
| E9 | `MigracionesTest`: crea cada base vieja y la abre con la app de hoy |

Se comprobó quitando cada corrección por un momento y viendo fallar su prueba. E1 y E11 van en la fase 4, junto con las pantallas nuevas.

Pruebas: 62 de la app y 55 comprobaciones del servidor.

## Fase 3 · Configuración e interruptores

- `Configuraciones` busca en el servidor, luego en `data/v1/config.json` y si nada sirve queda la última buena. `ConfiguracionTest` cubre nueve archivos dañados.
- Servidor: `config_version` con historial, `config_publica`, `config_publicar`, `config_historial`, tablas `administrador` y `bitacora`, y roles de dueño y revisor.
- Con los puntos apagados, el servidor tampoco acepta facturas ni canjes, aunque alguien lo llame directamente.
- Pruebas: 68 de la app y 74 comprobaciones del servidor.

## Fase 4 · App pública nueva

- Modo invitado (E1): se abre, se elige el mall y se entra. `InvitadoTest` comprueba que una persona sin cuenta llega a la primera indicación en 4 toques.
- La cuenta se pide solo para opinar, usar una oferta, registrar una factura o administrar un local. Dice para qué y devuelve a lo que se estaba haciendo.
- Cuatro pestañas, ficha y ruta en el orden del encargo. Un ViewModel por pantalla; `Estado.kt` ya no existe (E11).
- Textos en `strings.xml`. Inicio, Mapa, Ruta y Ficha también están en inglés, con la voz en inglés.
- Accesibilidad revisada por pruebas: letra al 200 % sin cortes, 48 dp, nombres para TalkBack y contraste AA en claro y oscuro.
- Baños, cajeros, escaleras y entradas tienen un identificador fijo, que usarán los códigos QR.
- Pruebas: 83 de la app. En 1.200 rutas de muestra solo cambió la frase de llegada.

## Fase 5 · App del Creador

- Módulo `:creador` con Hoy, Malls, Comercial, Pruebas y Ajustes. Usa las mismas pantallas del público en «Ver como», con una base de datos aparte.
- `PuntaAPuntaTest` hace lo que pide la fase: corrige Metromall, exporta, corre `construir_datos.py` y abre el resultado con el descargador de la app pública. El mapa publicado es igual al que se veía en el Creador.
- Servidor: funciones `admin_*`, cada una con su permiso. `servidor/prueba.sql` llama a todas como persona sin permiso, como revisor y como dueño: 148 comprobaciones.
- La app pública no tiene llamadas de administración. La única que comparte es `revisar_factura`, con la que un comercio confirma las compras de su propio local.
- El generador de códigos QR de Malls va en la fase 7, y el calendario de Comercial (destacados, campañas, avisos, empleos) en la fase 6, junto con esas piezas.
- Pruebas: 135 en total, 52 de ellas del Creador.
- Revisado en un emulador con Android 11: las cinco secciones abren sin errores y usa 78 MB de memoria.

## Fase 6 · Las piezas

- Las 24 piezas de la sección 7 están hechas, menos la web y los QR, que van en la fase 7. En el canal público siguen apagadas, salvo reseñas, precios y QR.
- Cada pieza se crea en el Creador con vista previa. En **Pruebas → Una muestra de todo** se cargan ejemplos de todas, marcados EJEMPLO.
- `InvitadoTest` llena la app con contenido de cada pieza y comprueba que, apagadas, no aparece ninguna.
- El mismo espacio no se vende dos veces: lo impiden el teléfono y el servidor, con una restricción en la base de datos.
- Una campaña no se publica sin la autorización y su número. Antes de registrar una compra, la app dice qué datos recibirá el mall.
- Medición: totales por día, sin usuario ni código del teléfono, y solo si la persona acepta. Los reportes no dicen cifras menores de 10.
- Hoy también pide revisar fichas, fotos y contenido reportado. Comercial suma calendario, paquete de apertura, campañas, códigos por cobrar, reporte del mall y estudio de mercado.
- Se corrigió de paso: los enlaces a un local no comprobaban que existiera, y el calendario de Comercial decía «Libre» mientras cargaba.
- Las pruebas de pantallas se detenían a veces por una carrera de Robolectric al abrir imágenes. Ahora se abre una antes de empezar; 14 repeticiones seguidas sin fallas.
- Pruebas: 181 en total y 260 comprobaciones del servidor.

## Fase 7 · Web y QR

- `web/`: buscar, plano por piso, ruta paso a paso, sin escaleras, y modo para pantallas del mall. Construida y probada; no publicada.
- La app deja sus respuestas en `CasosWebTest` y Node las compara: 500 rutas (100 por mall, 125 sin escaleras, 297 con cambio de piso) y 177 búsquedas, todas iguales, con las mismas frases. Se comprobó que la comparación falla si se cambia un solo número del cálculo.
- 12 pruebas en un navegador de verdad (Chromium): recorrido completo, enlaces, letra al 200 %, teclado, sin internet, datos con código malicioso, QR leído y regreso a los 60 segundos. La revisión con axe no encontró problemas. Falta verla en un iPhone: no hay uno aquí.
- Letreros: un PDF con una hoja por entrada, elevador y escalera (110 en los cinco malls). Cada código se dibuja, se gira un poco y se lee.
- Al probarlos apareció una falla que también tenía el código de los cupones: los anillos de la marca confundían al lector. Se corrigió en los dos y el lector de la app ahora hace varios intentos.
- La app abre `rutamall://aqui`, fija el punto de partida y pregunta a dónde ir. También se puede escanear desde el inicio.

