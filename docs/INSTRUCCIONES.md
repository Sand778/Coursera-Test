# RutaMall+ · Instrucciones de construcción para Claude Code

Este archivo es el encargo completo. Léelo entero antes de tocar código y trabaja por fases, en orden.

- **Repositorio:** `Sand778/Coursera-Test`
- **Rama de partida:** `claude/vigilant-euler-j6rvre` (commit `9333b02`). Si tu sesión abre otra rama, créala a partir de esta. No partas de `master`: ahí no está la app.
- **Resultado:** dos apps Android que comparten el mismo núcleo, más una versión web ligera.
  1. **RutaMall+**, para el público.
  2. **RutaMall+ Creador**, solo para los dueños: probar, verificar, ajustar y publicar.

---

## 1. Reglas de trabajo

1. **No inventes datos.** Nada de tiendas, precios, fotos, logos, teléfonos, ofertas ni estadísticas falsas en la app pública. Si falta un dato, construye la función, déjala apagada o vacía y anótalo en `docs/PENDIENTES.md`.
2. **No te detengas por lo que falta.** La lista de la sección 11 dice qué no se puede hacer todavía. Sáltalo y sigue.
3. **Sin contenido no hay sección.** El público nunca ve «próximamente», pantallas vacías de relleno ni botones que no hacen nada.
4. **Decide tú los detalles menores.** Escoge la opción más simple, anótala en `docs/DECISIONES.md` en una línea y continúa. Pregunta solo si algo no se puede deshacer.
5. **No rompas lo que funciona.** Hoy hay 48 pruebas de la app, más las de `servidor/probar.sh`, `tools/test_actualizar.py` y `tools/test_datos.py`. Todas deben seguir pasando al final de cada fase. Si una regla cambia a propósito, actualiza su prueba y explícalo en el commit.
6. **Commits pequeños, en español y por tema.** Separa los cambios de formato de los cambios de comportamiento.
7. **No hagas merge a `master`, no publiques en tiendas, no borres ramas ni envíes mensajes a nadie.** Al final abre un pull request en borrador.
8. **Nunca subas claves.** El repositorio es público. La clave `service_role` de Supabase no va en ninguna app, tampoco en la del Creador.
9. **Conserva el español** en nombres de código, textos y comentarios, como está ahora.
10. **Deja rastro para continuar.** Copia este archivo a `docs/INSTRUCCIONES.md` y lleva el avance en `docs/AVANCE.md`: fase, qué quedó hecho, qué falta. Si la sesión se corta, la siguiente empieza leyendo esos dos.

---

## 2. Cómo está la app hoy

Kotlin y Jetpack Compose, un solo módulo `:app`, 2,486 líneas de Kotlin, minSdk 26, targetSdk 36, Room, WorkManager, ML Kit y ZXing. Servidor opcional en Supabase (`servidor/esquema.sql`). Mapas en `data/v1/`, que la app descarga sola.

| Parte | Archivo |
|---|---|
| Navegación y pestañas | `ui/Principal.kt` |
| Estado único de toda la app | `ui/Estado.kt` |
| Pantallas | `ui/pantallas/` (`Inicio`, `Mapa`, `Ruta`, `Local`, `Puntos`, `Cuenta`, `Acceso`) |
| Dibujo del plano | `ui/mapa/Plano.kt` |
| Cálculo de rutas | `rutas/Rutas.kt`, `rutas/Ubicacion.kt` |
| Puntos, cupones y códigos | `puntos/Puntos.kt`, `puntos/Programa.kt` |
| Lectura de facturas | `puntos/LectorFactura.kt` |
| Base local | `datos/BaseDatos.kt` (versión 1) |
| Cliente del servidor | `servidor/Servidor.kt`, `servidor/Sincronizador.kt` |
| Reglas del servidor | `servidor/esquema.sql`, pruebas en `servidor/prueba.sql` |

Hay 1,354 locales: Albrook 657, Multiplaza 312, Metromall 216, Altaplaza 141 y Soho 28.

### Errores y riesgos encontrados: corrígelos

| # | Problema | Dónde | Qué hacer |
|---|---|---|---|
| E1 | Obliga a crear cuenta antes de ver el mapa | `Principal.kt`, `if (prefs.sesion == null)` | Modo invitado (sección 5) |
| E2 | La guía de firma pide `storeFile`, `storePassword`, `keyAlias` y `keyPassword`, pero Gradle lee `archivo`, `clave`, `alias` y `claveAlias` | `RUTAMALL.md` y `app/build.gradle.kts` | Unificar. Si falta una clave, mostrar un mensaje claro |
| E3 | La versión `release` usa en silencio la llave de desarrollo, que es pública. Cualquiera podría firmar una actualización falsa | `app/build.gradle.kts` | Sin `keystore.properties`, `release` solo compila con `-PfirmaDePrueba`, y el nombre del APK termina en `-prueba` |
| E4 | El cupón de fin de año llega a 50 % sin límite de dinero | `Puntos.aplicarCupon`, `validar_codigo` | Tope en centavos (sección 4) |
| E5 | Suman puntos facturas de tiendas que no son aliadas | `registrar_factura` | Opción `solo_aliados`, encendida |
| E6 | La app manda a revisión desde $2,000 y el servidor desde $200 | `LectorFactura.revisar`, tabla `config` | Un solo valor que salga de la configuración |
| E7 | `auto_aprobar` viene en `si`, aunque la propia guía dice ponerlo en `no` antes de abrir al público | `esquema.sql` | Valor inicial `no` |
| E8 | Las promos se consultan con la hora en que se abrió la app. Una que empieza después no aparece hasta reiniciar | `Estado.promos` | Refrescar cada minuto y al volver a la app |
| E9 | La base local no tiene migraciones | `BaseDatos.kt` | Escribir `Migration` por versión y probarlas. Nunca borrar los datos del usuario |
| E10 | La base local solo agrega comercios; si el servidor quita uno, se queda en el teléfono | `Sincronizador.traer` | Reemplazar la copia, como ya se hace con las reseñas |
| E11 | El público ve coordenadas, nivel de precisión y el interruptor «Mostrar ejemplos» | `Local.kt`, `Cuenta.kt` | Pasarlo a la app del Creador |

---

## 3. Estructura nueva

```
:nucleo    biblioteca Android compartida: datos, mapas, rutas, puntos, servidor, cuentas, tema y componentes
:app       RutaMall+ (público)            applicationId com.rutamall.app       (no cambiarlo)
:creador   RutaMall+ Creador (dueños)     applicationId com.rutamall.creador
web/       versión web ligera que lee los mismos mapas
```

- La app pública **no contiene** pantallas ni llamadas de administración. Así, aunque alguien la desarme, no encuentra cómo administrar.
- Las dos se pueden instalar a la vez en el mismo teléfono. El ícono del Creador lleva otro color de fondo y su nombre dice «Creador».
- El nombre visible pasa a ser **RutaMall+**. El paquete interno sigue igual para no perder instalaciones.
- El CI (`.github/workflows/app.yml`) compila y prueba los dos APK.

### Cómo se actualiza la app pública desde la del Creador

Hay dos tipos de cambio. Explícalo igual en `RUTAMALL.md`:

| Cambio | Cómo llega al público |
|---|---|
| Textos, orden del inicio, funciones encendidas, reglas de puntos, precios de planes, anuncios, posiciones de locales | Al tocar **Publicar** en el Creador. No hay que instalar nada |
| Pantallas o funciones nuevas de código | Con una versión nueva de la app. Llega apagada, se prueba en el Creador y luego se enciende |

**Cada función nueva nace detrás de un interruptor** (`funciones` en la configuración): apagada en el canal `publico` y encendida en `pruebas`.

### Configuración remota

Crea `Configuracion` en `:nucleo`, con este orden de búsqueda:

1. Servidor, si está activo: `config_publica(canal)`.
2. Archivo `data/v1/config.json`, descargado igual que los mapas desde `DATOS_URL`.
3. Copia incluida en el APK.

Si lo descargado no es válido, se queda la última configuración buena. Las claves desconocidas se ignoran. El canal `pruebas` solo lo pueden leer los dueños y revisores.

**Sin servidor, el público entra solo como invitado.** Hoy, sin servidor, las reseñas, los precios, las promos y los puntos se guardan en un solo teléfono y nadie más los ve. En la app pública esas funciones no aparecen hasta que haya servidor, aunque estén encendidas, y tampoco se ofrece crear cuenta. Quedan el mapa, el buscador, las rutas, los favoritos y «Mi auto». En el Creador sí funcionan en modo local, para probarlas.

Valores iniciales:

```json
{
  "esquema": 1,
  "version": 1,
  "version_minima_app": 1,
  "funciones": {
    "resenas": true, "precios": true, "qr_ubicacion": true,
    "promos": false, "puntos": false, "medicion": false, "fichas_fotos": false,
    "destacados": false, "anuncios": false, "parada_sugerida": false,
    "avisos_favoritos": false, "avisos_mall": false, "campanas": false,
    "empleos": false, "locales_disponibles": false, "beneficios_banco": false
  },
  "puntos": {
    "puntos_por_dolar": 10, "puntos_por_dolar_descuento": 1000, "solo_aliados": true,
    "cupon_tope_porcentaje": 50, "cupon_tope_por_valor": true,
    "auto_aprobar": false, "revisar_desde_centavos": 20000,
    "facturas_por_dia": 15, "aporte_fondo_pct": 1.0, "comision_pct": 0.5
  },
  "planes": [
    { "id": "basico", "nombre": "Básico", "centavos_mes": 0 },
    { "id": "impulso", "nombre": "Impulso", "centavos_mes": 2500 },
    { "id": "destacado", "nombre": "Destacado", "centavos_mes": 7500 }
  ],
  "codigo_usado_centavos": 50,
  "parte_mall_pct": 20,
  "inicio": ["buscador", "atajos", "ofertas", "categorias", "favoritos", "recientes"],
  "textos": {}
}
```

Ningún precio, porcentaje ni regla de negocio va escrito en el código: todo sale de aquí.

---

## 4. Reglas de puntos

La regla actual devuelve 10 % de cada compra (1 centavo = 1 punto, 1,000 puntos = $1). Los dueños no han decidido todavía si se queda. Por eso:

1. **El programa sale apagado** para el público (`funciones.puntos = false`). Las promociones y sus códigos funcionan sin él.
2. Convierte las reglas fijas de `Puntos.kt` en una clase `ReglaPuntos` que se recibe como parámetro. Mantén el cálculo como función pura.
3. El Creador permite escoger entre dos ajustes ya preparados, o editar cada valor:
   - **Actual:** 100 puntos por dólar, devuelve 10 %.
   - **Sostenible** (valor inicial): 10 puntos por dólar, devuelve 1 %.
4. **Cupón con tope:** nunca descuenta más que el valor en dinero de los puntos sobrantes. Con 5,000 puntos sobrantes, el cupón dice 5 % y descuenta $5 como máximo. Guarda `tope_centavos` en `cupon` y `canje`, y aplícalo en el teléfono y en `validar_codigo`. Muestra el tope al cliente y al cajero.
5. **Solo aliados:** con `solo_aliados`, una factura de una tienda no aliada se rechaza con un mensaje claro y amable.
6. **Libro del fondo** (`fondo_movimiento`): cada factura aprobada anota lo que debe la tienda (aporte y comisión), y cada canje anota lo que se le reconoce a la tienda que dio el descuento. Es solo un registro: la app no mueve dinero.
7. Un cambio de regla **no modifica puntos ya ganados**.
8. Prueba las dos reglas: $100 dan 10,000 puntos ($10) con la actual y 1,000 puntos ($1) con la sostenible.

---

## 5. App pública: simple y ordenada

**Principio:** cada cosa vive en un solo lugar. Hoy las promociones salen en Inicio, en su pestaña y en la ficha; los servicios, en Inicio y en Mapa; los puntos, en Inicio, en su pestaña y en la ficha.

### Navegación

| Pestaña | Para qué | Contiene |
|---|---|---|
| **Inicio** | «¿A dónde quieres ir?» | Selector de mall, buscador, 4 atajos (Baños, Cajeros, Elevadores, Mi auto), ofertas si hay, categorías, favoritos y recientes |
| **Mapa** | Ver y tocar | Plano, pisos, filtros y mi ubicación |
| **Ofertas** | Ahorrar | Lista por mall. La pestaña solo aparece con `promos` encendido |
| **Mi cuenta** | Lo mío | Códigos activos, puntos y cupones si están encendidos, mis facturas, favoritos, «Tengo un local» y Ajustes |

### Dónde queda cada cosa

| Hoy | Queda solo en |
|---|---|
| Pestaña Puntos | Mi cuenta → Mis puntos |
| Registrar factura, en 3 lugares | Mi cuenta → Mis puntos, y el botón de la ficha del local |
| Tema, voz, evitar escaleras, actualizar mapas, fuentes | Mi cuenta → Ajustes |
| Evitar escaleras | Además, como botón dentro de la pantalla de ruta |
| Mostrar ejemplos, coordenadas, nivel de precisión | App del Creador |
| Mi comercio | Mi cuenta → Tengo un local |

### Modo invitado (E1)

- Al abrir, la persona elige el mall, o se sugiere el más cercano si da permiso de ubicación, y entra directo.
- Buscar, mapa, rutas, ofertas, «Mi auto» y favoritos funcionan **sin cuenta**.
- La cuenta se pide solo al opinar, usar un código, registrar una factura o administrar un local. Se explica en una línea para qué, y al terminar se vuelve a lo que estaba haciendo.
- Al crear la cuenta se conservan los favoritos del invitado.

### Ficha del local

Orden fijo de arriba hacia abajo:

1. Nombre, piso, pasillo y si está abierto.
2. Botón grande **Cómo llegar**, con minutos y metros si se sabe el punto de partida.
3. Oferta vigente, si hay.
4. Tres pestañas: **Información** (horario, teléfono, web, fotos), **Precios** y **Opiniones** (reseñas y preguntas juntas).
5. Menú «⋮»: compartir y «¿Está mal ubicado?».

Si la posición es aproximada, di solo «Ubicación aproximada en este piso».

### Ruta

- El primer paso pregunta «¿Dónde estás?»: usar GPS, escanear un QR, elegir una tienda que se ve cerca o elegir una entrada.
- Una indicación grande a la vez, con flecha, distancia y botón Siguiente. Los demás pasos quedan plegados.
- Al llegar: «Llegaste a [local]» y la oferta del local si tiene.

### Lenguaje y accesibilidad

- Frases cortas, sin términos técnicos. Un botón principal por pantalla.
- Áreas táctiles de 48 dp o más, contraste AA, TalkBack en todas las pantallas y texto al 200 % sin cortes.
- Mensajes de error que digan qué hacer.
- Todos los textos en `strings.xml`, para poder traducir después. Deja el inglés listo solo para Inicio, Mapa, Ruta y Ficha.

---

## 6. App del Creador

Su inicio responde a una pregunta: «¿Qué tengo que atender hoy?». Cinco secciones:

### 6.1 Hoy
Solicitudes de comercios, facturas dudosas, fotos por aprobar, posiciones propuestas por usuarios, contenido reportado, cobros vencidos y avisos técnicos (mapa desactualizado, actualización semanal fallida). Cada tarjeta se resuelve con un toque: aprobar, rechazar o ver.

### 6.2 Malls
- Lista de malls con avance: locales verificados en sitio, aproximados y sin categoría.
- **Ficha editable:** nombre, categoría, piso, número, horario, teléfono y web, con «abrió» y «cerró».
- **Editor de mapa:** arrastrar un local a su lugar, cambiarlo de piso, agregar o mover baños, cajeros, elevadores, escaleras y entradas.
- **Modo recorrido:** lista los locales por pasillo para caminar el mall y marcar «está bien», «moverlo» o «ya no existe». Funciona sin internet y guarda el avance. Empieza por Metromall: 216 locales, 7 aún aproximados.
- **Generador de QR** «Usted está aquí» (sección 8).

### 6.3 Comercial
- **Locales aliados:** solicitud, estado, plan, vigencia y contacto.
- **Calendario de destacados y anuncios,** que impide vender dos veces el mismo espacio.
- **Campañas, avisos del mall, empleos y locales disponibles:** crear, previsualizar, publicar y terminar.
- **Cobros:** registro manual de lo cobrado y lo pendiente, con fecha y nota.
- **Estado de cuenta por mall:** total cobrado, parte del mall según `parte_mall_pct` y exportación a CSV y PDF.

### 6.4 Pruebas
El laboratorio. Nada de lo que se hace aquí llega al público.

- **Ver como:** invitado, cliente, comercio aliado o comercio pendiente.
- **Simular:** ubicación en cualquier punto del plano, fecha y hora (fin de año, oferta por vencer), sin internet y texto grande.
- **Probar rutas** entre dos puntos, y una revisión automática que recorre todos los locales y lista los inalcanzables o con rutas raras.
- **Probar una factura** con foto y ver qué leyó y por qué la aprobó o la mandó a revisión.
- **Probar un código** de punta a punta: crearlo como cliente y validarlo como comercio en el mismo teléfono.
- **Datos de ejemplo:** cargar y borrar, siempre marcados EJEMPLO. Reutiliza `Ejemplos.kt`, que sale de la app pública.
- **Encender funciones** solo en este teléfono.

### 6.5 Ajustes
- **Configuración en tres pasos:** Borrador → Pruebas → Público. Antes de publicar se muestra qué cambió, se exige una nota y se pide confirmar.
- **Historial** con «Volver a esta versión».
- **Calculadora de puntos:** muestra cuánto se devuelve y quién lo paga con la regla elegida.
- **Dueños y revisores,** y **bitácora** de quién hizo qué y cuándo.

### 6.6 Acceso solo para dueños

- **La seguridad está en el servidor, no en la app.** Tabla `administrador (usuario_id, rol, creado)` con roles `DUENO` y `REVISOR`. Ninguna app puede escribir en ella de forma directa.
- Toda función de administración empieza con `perform public.exige_dueno();`, sigue el patrón actual (`security definer set search_path = ''`) y anota en `bitacora`.
- El primer dueño se agrega a mano en el editor SQL. Documenta el comando en `docs/SERVIDOR.md` con `TU-CORREO` como ejemplo; no escribas correos reales.
- Un `DUENO` puede agregar o quitar revisores. Un `REVISOR` aprueba y verifica, pero no publica configuración, no ve cobros ni cambia roles. No se puede quitar al último dueño.
- Quien entre sin ser dueño ve «Esta cuenta no tiene acceso» y nada más.
- La app se bloquea al abrir y tras 5 minutos, con huella o PIN del teléfono.

### 6.7 Modo local: debe servir hoy, sin servidor

Todavía no hay proyecto de Supabase. Sin servidor, el Creador trabaja contra la base del teléfono, con un aviso fijo: «Modo local: nada de esto llega al público».

**Exportar cambios** genera un archivo con la configuración y las correcciones de mapa, listo para el repositorio:
- `data/v1/config.json`
- `tools/fuentes/correcciones.json`, con `id`, `piso`, `x`, `y` y fecha de verificación de cada local

`tools/construir_datos.py` todavía no lee ese archivo: hay que agregarlo. Aplícalo **después** de calcular las demás posiciones, para que ninguna lo mueva, y vuelve a unir el local al pasillo más cercano. Usa la precisión 4, «corregida en sitio», que la app ya conoce (`Mall.conCorrecciones` en `datos/Mapas.kt`). Ese programa solo maneja niveles 1 a 3 y fallaría al escribir `locales_gps.csv`; agrega el 4. La actualización semanal no debe borrar correcciones.

Así, los dueños ya pueden caminar Metromall, corregir posiciones y publicarlas con un commit.

---

## 7. Las 24 piezas

«Hacer ahora» es lo que se construye en este encargo. «Queda esperando» no se hace: va a `docs/PENDIENTES.md`.

### Ya funcionan: conservar y pulir

| Pieza | Hacer ahora |
|---|---|
| Promociones (%, $, 2x1, regalo) | Editar y duplicar una promoción, vista previa y límite de 1 al mes en el plan Básico |
| Código validado en caja | «Validar código» como lo primero que ve el comercio. Cada código de promoción usado anota su cobro según `codigo_usado_centavos` |
| Lista de precios oficial | Ordenar, editar y separar por secciones |
| Preguntas de clientes | La respuesta del local sale con la insignia «Del local» |

### A medias: terminar

| Pieza | Hacer ahora | Queda esperando |
|---|---|---|
| Ficha verificada | Descripción, WhatsApp, Instagram, logo y hasta 5 fotos que sube el local. Comprimir a 1600 px, quitar la ubicación de la foto y revisar en el Creador antes de mostrar | Fotos y logos. No los descargues de internet |
| Puntos para clientes | Toda la sección 4 | Decisión de los dueños y tiendas aliadas |
| Mapa oficial para la web y pantallas del mall | `web/` (sección 8) | Dominio y permiso del mall |
| Registro de facturas para campañas | Campaña con mall, fechas, monto por boleto y locales participantes. Cuenta boletos y exporta CSV. Solo se publica si el dueño confirma la autorización de la Junta de Control de Juegos y escribe su número. **La app no sortea** | Campaña real y autorización |

### Por construir

| Pieza | Hacer ahora | Queda esperando |
|---|---|---|
| Reporte del local | Vistas, rutas pedidas, llegadas y códigos usados por semana y mes, comparados con el periodo anterior | Visitas reales |
| Primer lugar en la categoría | Un espacio por categoría y mall, con etiqueta **Anuncio**. Nunca por encima de una búsqueda por nombre exacto | Clientes |
| Pin destacado | Pin más visible con etiqueta al tocarlo, sin tapar otros locales | Clientes |
| Aviso a quienes lo tienen en favoritos | Notificación local con WorkManager, sin Firebase. Solo con permiso de la persona, 1 al mes por local, 2 por semana por persona, entre 9 a. m. y 8 p. m. | Firebase, si luego se quieren avisos al instante |
| Parada sugerida en la ruta | Una por ruta, solo si desvía 30 m o menos, con etiqueta Anuncio y opción de ocultar | Clientes |
| Paquete de apertura | Activa 14 días de destacado, un aviso y la insignia «Nuevo» | Clientes |
| Aviso de empleo | Puesto, requisitos, contacto y vencimiento a 30 días | Vacantes reales |
| QR «Usted está aquí» | Sección 8 | Imprimir y pegar con permiso del mall |
| Reporte del mall | Búsquedas, categorías, rutas, horas y lo que la gente busca y no encuentra. Solo totales | Visitas reales |
| Avisos del mall | Evento, cierre u horario especial, con fecha de fin | Textos del mall |
| Locales disponibles | Ubicación, metros cuadrados y contacto, visibles en el mapa | Datos del mall |
| Anuncio de inicio | Un espacio por mall y semana, con imagen, texto y destino | Anunciantes |
| Patrocinio de categoría | «Presentado por…» en la lista de esa categoría | Anunciantes |
| Patrocinio de servicio | Igual, en Cajeros o Mi auto | Anunciantes |
| Beneficio de banco | Condiciones, vigencia y locales donde aplica. La app no pide datos de tarjetas | Acuerdo con un banco |
| Estudio de mercado | Exportación de totales anónimos por categoría y periodo | Visitas reales |

Todo lo pagado lleva la palabra **Anuncio** visible. Las reseñas no se venden, no se ordenan por pago y el local no puede borrarlas; solo puede reportarlas.

---

## 8. Web, QR y pantallas

**Web** (`web/`, sin servidor propio, con JavaScript simple):
- Lee los mismos `data/v1/*.json`. Permite buscar, ver el plano por piso y trazar la ruta.
- Funciona en iPhone y en teléfonos sin la app instalada. Es la solución para iPhone mientras no exista una app propia.
- El cálculo de rutas debe dar lo mismo que `Rutas.kt`. Genera casos de prueba desde Kotlin y compáralos en JavaScript: al menos 200 rutas repartidas entre los cinco malls.
- `?m=metromall&p=<punto>&a=<local>` abre una ruta ya armada.
- `?pantalla=1` es el modo para pantallas del mall: botones grandes, vuelve al inicio tras 60 segundos y muestra un QR para llevarse la ruta al celular.
- Créditos visibles a OpenStreetMap. Constrúyela y pruébala; no la publiques.

**QR «Usted está aquí»:**
- El Creador genera un QR por entrada, elevador y escalera, y una hoja PDF para imprimir con el nombre del punto.
- Contiene `<url_base>?m=…&p=…` si hay dominio en la configuración; si no, `rutamall://aqui?m=…&p=…`.
- Al escanearlo, la app fija el punto de partida y pregunta a dónde quiere ir la persona.
- Un código desconocido o de otro mall muestra un mensaje claro, sin cerrar la app.

---

## 9. Servidor

Amplía `servidor/esquema.sql` sin perder datos y de modo que se pueda volver a ejecutar, como ahora. Sigue sus mismas reglas: RLS en todas las tablas, todo revocado por defecto y cambios solo por funciones.

| Tabla | Para qué | Quién la lee |
|---|---|---|
| `administrador` | Dueños y revisores | Solo dueños |
| `bitacora` | Quién hizo qué | Solo dueños |
| `config_version` | Configuración por canal, con nota y autor | Público: solo la publicada |
| `ficha_local`, `foto_local` | Datos y fotos del local | Público: solo lo aprobado |
| `suscripcion` | Plan de cada local y vigencia | El local y los dueños |
| `espacio` | Destacados, anuncios y patrocinios por fecha | Público: solo lo vigente |
| `publicacion` | Avisos del mall, empleos, locales disponibles y beneficios | Público: solo lo vigente |
| `campana`, `boleto` | Campañas y participaciones | Cada quien lo suyo |
| `favorito` | Solo de quien aceptó recibir avisos | Cada quien lo suyo |
| `evento_dia` | Totales anónimos por día | El local lo suyo; los dueños todo |
| `cobro`, `fondo_movimiento` | Registro de cobros y fondo de puntos | El local lo suyo; los dueños todo |
| `reporte_contenido` | Reseñas o fotos reportadas | Revisores y dueños |

- Una restricción en la base impide que dos destacados del mismo mall y categoría se crucen en fechas.
- `posiciones_confirmadas` da prioridad a la posición fijada por un dueño.
- Agrega a `servidor/prueba.sql` una prueba por cada función nueva: el dueño puede, el revisor solo lo suyo, el comercio solo su local, el cliente no y el visitante sin cuenta tampoco.

### Medición y privacidad

- La medición está apagada hasta que la persona acepte. Pregunta una sola vez, con botones iguales: «Permitir» y «No, gracias». Se puede cambiar en Ajustes.
- Eventos: vio un local, pidió ruta, llegó, vio una oferta, usó un código, buscó una categoría, buscó algo que no existe, vio o tocó un anuncio, escaneó un QR.
- **Sin identificar a nadie:** no se envía usuario, correo, recorrido, coordenadas ni identificador del teléfono. Se suman en el teléfono y se envían totales por día.
- Un reporte no muestra cifras con menos de 10 eventos: dice «Menos de 10».
- Agrega «Descargar mis datos» junto a «Borrar mi cuenta».
- Escribe un borrador de aviso de privacidad en `docs/PRIVACIDAD.md`, marcado «Borrador: debe revisarlo un abogado (Ley 81 de 2019)».

---

## 10. Pulir el código

Hoy hay líneas de hasta 1,008 caracteres y pantallas enteras en pocas líneas. Funciona, pero cuesta cambiarlo.

- **Formato:** ktlint o Spotless en el proyecto y en el CI. Máximo 120 caracteres por línea y una instrucción por línea.
- **Archivos:** una pantalla por archivo, de unas 400 líneas como máximo. Divide las pantallas grandes en componentes con nombre.
- **Estado:** reparte `Estado.kt` en un ViewModel por pantalla. Lo compartido (mall abierto, sesión, configuración) va en repositorios de `:nucleo`.
- **Organización por función:** `inicio/`, `mapa/`, `ruta/`, `local/`, `ofertas/`, `cuenta/`, `comercio/`.
- **Sin repetidos:** botones, tarjetas, encabezados, vacíos y errores salen de `ui/comun`. Borra lo que no se use.
- **Errores:** evita `!!` donde pueda fallar y no ocultes fallos con `runCatching` sin dejar registro.
- **Rendimiento:** leer los mapas fuera del hilo principal, no redibujar el plano completo al mover la cámara y cargar solo el mall abierto. Mide antes y después el arranque, el tamaño del APK y la fluidez del mapa de Albrook, y anótalo en `docs/AVANCE.md`. No afirmes mejoras sin medirlas.
- **Comentarios** solo donde expliquen un porqué.

---

## 11. Lo que NO se hace ahora

Anótalo en `docs/PENDIENTES.md` con tres columnas: qué falta, quién lo da y dónde se agrega cuando llegue.

| Falta | Quién lo da |
|---|---|
| Planos oficiales y directorios internos de los malls | Cada mall |
| Fotos, logos, menús, ofertas y contactos de los locales | Cada local |
| Posiciones exactas de 638 locales aproximados | Los dueños, con el modo recorrido |
| Proyecto de Supabase y sus claves | Los dueños |
| Acceso con Google y Facebook | Los dueños |
| Cobro en línea con Yappy o tarjeta | Los dueños. Por ahora, registro manual |
| Avisos instantáneos con Firebase | Los dueños |
| Dominio propio y publicación de la web | Los dueños |
| Llave de firma de producción y publicación en Google Play | Los dueños |
| App nativa de iPhone | Más adelante. La web cubre mientras tanto |
| Consulta de facturas a la DGI | Por investigar |
| Textos legales definitivos, contratos y registro de la marca | Un abogado |

---

## 12. Fases

Termina una antes de empezar la siguiente. Cada fase cierra con pruebas en verde, commit y `docs/AVANCE.md` al día.

**Fase 0 · Punto de partida.** Compila, corre todas las pruebas y guarda capturas de las pantallas actuales.
*Lista cuando:* sabes qué pasa y qué falla antes de cambiar nada.

**Fase 1 · Ordenar sin cambiar el comportamiento.** Módulos `:nucleo` y `:app`, formato y archivos divididos (sección 10).
*Lista cuando:* las 48 pruebas pasan y las capturas se ven igual.

**Fase 2 · Errores y reglas.** E2 a E10, reglas de puntos configurables y migraciones.
*Lista cuando:* cada error tiene una prueba que antes fallaba y ahora pasa.

**Fase 3 · Configuración e interruptores.** Archivo, servidor, canales y valores iniciales.
*Lista cuando:* cambiar `config.json` enciende una función sin reinstalar, y un archivo dañado no rompe la app.

**Fase 4 · App pública nueva.** Sección 5 completa, con modo invitado (E1) y E11.
*Lista cuando:* una persona sin cuenta abre la app, busca una tienda y empieza la ruta en 4 toques o menos, sin contar lo que escribe.

**Fase 5 · App del Creador.** Sección 6, primero en modo local y luego con servidor.
*Lista cuando:* sin servidor se puede recorrer Metromall, corregir un local, exportar y ver el cambio en la app pública. Una cuenta sin permiso no logra ninguna acción, ni llamando al servidor directamente.

**Fase 6 · Las piezas.** Sección 7, medición y tablas del servidor.
*Lista cuando:* cada pieza se crea en el Creador, se ve con datos de ejemplo y no aparece al público mientras esté apagada.

**Fase 7 · Web y QR.** Sección 8.
*Lista cuando:* la web y la app dan la misma ruta en los casos de prueba, y un QR impreso fija el punto de partida.

**Fase 8 · Cierre.** Accesibilidad, rendimiento, textos, documentación y repaso completo en los cinco malls.

---

## 13. Entrega final

1. Dos APK de prueba: `RutaMall+` y `RutaMall+ Creador`.
2. Capturas de las pantallas principales de las dos apps, en claro y oscuro.
3. `RUTAMALL.md` y `docs/SERVIDOR.md` al día, más una guía corta `docs/GUIA_CREADOR.md` para personas que no programan: cómo verificar un mall, aprobar un local, probar una función y publicarla.
4. `docs/PENDIENTES.md`, `docs/DECISIONES.md` y `docs/AVANCE.md`.
5. Pull request en borrador hacia `master`, sin hacer merge. Avisa que la actualización semanal de locales solo funciona cuando el proyecto esté en `master`.
6. Un resumen final de una página: qué quedó hecho, qué quedó apagado y por qué, qué no se pudo probar y los tres pasos siguientes para los dueños.

**Sé honesto en el resumen.** Si algo no se probó en un teléfono real o no se terminó, dilo.
